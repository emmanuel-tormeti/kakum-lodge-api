# Kakum Lodge: book-a-cabin API design

**Principle:** existing endpoints behave as they do today, error bodies included; new behaviour lives on the new endpoints. Internally, existing writes now run under the shared lock and are recorded in the history, and their responses do not change.

## Decisions and trade-offs
1. The existing `POST` and `PUT` do not refuse overlapping dates. I left them alone so they are not disturbed; adding the shared check is one call in each.
2. Existing endpoints keep Spring's default body for malformed JSON, a bad date or a bad ID. The brief says they must stay exactly as they were.
3. The `Idempotency-Key` must be a UUID (8-4-4-4-12 hex, either case, compared in lower case). The IETF draft recommends a fixed, published format and a UUID. A missing, blank or malformed key returns 400 naming the header.

## Endpoints
| Verb and URI | Success | Errors |
|---|---|---|
| `POST /api/cabins/{cabinId}/bookings` (new) | 201 + `Location: /api/bookings/{id}` | 400, 404, 409, 422 |
| `GET /api/booking-history/{bookingId}` (new) | 200 | 400, 404 |
| `GET /api/cabins/{cabinId}/availability?checkIn&checkOut` (new, the improvement) | 200: free or not, booked ranges, no guest data | 400, 404 |
| The 10 existing endpoints | unchanged | unchanged |

New booking: body `checkIn`, `checkOut`, `guests`, `guestName`, `phone`; header `Idempotency-Key`, required, a UUID.

## Status codes
- **201** created, and also on a replay.
- **400** missing or bad field, a missing, blank or malformed key, check-out not after check-in, or more guests than the cabin sleeps. The error body names the field. Malformed JSON, an unreadable date in a body, and bad path IDs keep Spring's default body. An unreadable date in the availability query gets the standard `fields` body.
- **404** unknown cabin or booking.
- **409** the cabin is already booked for some of those nights. Checking in on another guest's check-out day is allowed.
- **422** the key was used for a different request. Kept distinct from the overlap 409.

## The same request twice
The client creates one key per booking attempt and reuses it on every retry.
- **Same key, same request:** nothing is written. The original 201, body and `Location` come back with `Idempotent-Replayed: true`. The replay returns the original snapshot, because it answers "what happened to my request"; the current state is at `Location`.
- **Same key, different request:** 422, nothing written.
- **After a failure** (400, 404, 409) no key is stored, so a retry is checked again.
- **A key older than 24 hours** counts as new, so the request is checked again.
- **Two copies at once:** one lock covers booking writes, so the second waits and then gets the replay.

## Price
New-endpoint bookings get a price (nights × `nightlyRate`, behind a `PricingPolicy` interface), returned as `totalPrice` in the 201 body and in a replay. The charge is recorded per booking id and shown in the history. Seasonal pricing would be another implementation. The old `GET` and list responses never show a price, and no old response changes.

---

# Appendix

## Detail
- **Lock:** one global lock covers all booking writes, including the existing ones. Reads take no lock. It is simple, and a lodge's write volume is small.
- **History:** the repository appends an entry on every write (created, updated, removed) with the time and a full copy of the booking. Entries are never edited or removed. It is read at `GET /api/booking-history/{bookingId}`, a separate resource, so it can still be read after a booking is removed.

## Known limits
- The front desk can still double-book or book more guests than a cabin sleeps, and a retry on the existing `POST` still creates a second booking.
- Front desk bookings have no charged price.
- The price of a new-endpoint booking appears in the 201, the replay and the history, never in the old `GET` or list. After a front desk change it stays what was charged at booking.
- Bookings, keys and history are in memory, so a restart loses them. Keys expire after 24 hours (`lodge.idempotency.retention`), checked when a key is next used, so an expired key stays in memory until a restart.
- The lock protects one running instance only.
- A retry after the cabin was deleted gets 404, not the replay. A retry after the booking was removed still gets the original 201; the `Location` now answers 404.
- The cabin is read before the lock, so a cabin deleted, repriced or changed to sleep fewer guests at that moment is not seen. A booking can then be accepted for more guests than the cabin now sleeps.
- The history does not record who made a change, and the two seeded bookings carry the startup time.
- Unknown routes, 405, 415, malformed JSON, an unreadable date in a body, and bad path IDs keep Spring's default error body. An unreadable date in the availability query gets the standard `fields` body.
- `GET /api/cabins/{id}/bookings`, and other methods on `/api/cabins/{id}/availability`, now answer 405 instead of 404, because those paths exist for another method.
- Availability is advice, not a hold: a booking made after a "free" answer can still get 409.
- On the create endpoint, field errors are reported in stages: body fields first, then the key, then the cabin, then the date order, then the guest count. A request with several kinds of error learns about them over successive attempts.
- The new `POST` does not compare dates with today, so a check-in date in the past is accepted.

## Worked traces
Start: booking 1 (cabin 2, 20-23 Dec) and booking 2 (cabin 1, 27-29 Dec), both unpriced. No keys. History: H1, H2.
Key `K`. Request `R`: cabin 3, 8-11 Jan 2027, 5 guests. Price: 3 × 1200.00 = 3600.00.

### (a) Simple retry
| Step | Response | Bookings | Key records | History |
|---|---|---|---|---|
| 1. `R` with `K` | 201, `/api/bookings/3` | 1, 2, **3** (8-11 Jan, 3600.00) | **K → snapshot of 3** | H1, H2, **H3 created** |
| 2. `R` with `K` again | same 201, `Idempotent-Replayed: true` | 1, 2, 3 | unchanged | unchanged |

### (b) Retry after the front desk changed the booking
| Step | Response | Bookings | Key records | History |
|---|---|---|---|---|
| 1. `R` with `K` | 201, `/api/bookings/3` | 1, 2, **3** (8-11 Jan, 3600.00) | **K → snapshot of 3** | H1, H2, **H3 created** |
| 2. `PUT /api/bookings/3`, check-out 12 Jan | 200 | 3 is now 8-12 Jan, still charged 3600.00 | unchanged | **H4 updated** |
| 3. `R` with `K` again | 201, 8-11 Jan, 3600.00, replayed | unchanged | unchanged | unchanged |

After step 3, `GET /api/bookings/3` shows 8-12 Jan.
