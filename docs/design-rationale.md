# Kakum Lodge: design rationale

This explains why the booking API is built the way it is. What each endpoint does is in the [design note](api-design.md), and the generated contract is in [openapi.json](openapi.json).

## 1. The problem

Guests book online, often over a poor connection. When a response is lost, the guest's app sends the same booking again. The lodge needs three things: overlapping dates are refused clearly, the same request sent twice never creates a second booking, and the front desk's existing endpoints keep working exactly as before.

## 2. How retries work

The client creates one `Idempotency-Key` (a UUID) per booking attempt and sends it with every retry of that attempt. The first successful 201 is stored against the key, together with a fingerprint of the request (the cabin and the body). A retry with the same key and the same request writes nothing and gets the stored 201 back, with `Idempotent-Replayed: true`.

The overlap check alone is not enough. A retry would overlap its own first booking and get a 409, and the guest could not tell "you already have it" from "someone else took it".

The key lookup, the overlap check and the save all run under one lock. If two copies of a request arrive together, the second waits, then finds the key and gets the replay.

The replay is the original answer, even if the front desk later changed or removed the booking. The booking as it is now is at `Location`.

Keys are kept for 24 hours (`lodge.idempotency.retention`). After that the same request counts as new. If its earlier booking still holds those nights, it gets a 409.

The key must be a UUID, compared in lower case. A missing, blank or malformed key is a 400. Expiry is checked when a key is looked up, using an injected clock, so tests can move time forward instead of waiting.

## 3. Status codes

- **201** for a new booking, with `Location: /api/bookings/{id}`. A replay also gets 201, because it is the same answer to the same request. `Idempotent-Replayed: true` tells the two apart, so the client needs only one success path.
- **400** for a missing or bad field, key or query parameter. The `fields` in the body name each one.
- **404** for an unknown cabin or booking.
- **409** when the cabin is already booked for some of those nights. This depends on the lodge's state: other dates might work, or the same dates later.
- **422** when the key was already used for a different request. The request contradicts its own key, so sending it again can never succeed. The IETF Idempotency-Key draft uses 422 for this case. Keeping it apart from 409 means a client never mistakes "you reused a key" for "the cabin is taken".

The draft suggests 409 for a copy that arrives while the first is still running. Here that copy waits for the lock and gets the replay, so 409 has one meaning: the dates overlap.

## 4. Price and seasonal pricing

The price comes from a `PricingPolicy` interface. Today's `NightlyRatePricingPolicy` charges nights × the cabin's nightly rate, in Ghana cedis, with two decimals, rounded half up. The booking service only knows the interface, so it does not change when the pricing rule does.

A seasonal policy would be one new class used in place of the nightly one. It would take each night of the stay, use the rate for that night's season, and add them up. A stay that crosses a season boundary needs no special case.

The price is recorded when the booking is made, so a later rate change never rewrites what a guest was charged. The old PUT does not reprice. If the front desk changes the dates, the recorded price is then out of date. That is a known limit.

## 5. The improvement: availability

`GET /api/cabins/{cabinId}/availability?checkIn&checkOut` says whether a cabin is free for a range and lists the booked ranges that overlap it.

Business value: a guest can see whether a cabin is free before typing their name and phone, so fewer bookings end in a 409. The booked ranges show when the cabin frees up, so the guest can pick other dates instead of giving up. The front desk can answer "is cabin 3 free that week?" without scrolling through a list of every guest's details.

It shows only dates, with no name, phone or guest count. It only reads, so it does not wait for the booking lock. It uses the same overlap rule as the booking check (`Stay.overlaps`), so the two cannot disagree.

It is advice, not a hold. Another booking can take the nights between the "free" answer and the guest's booking. The 409 at booking time is the guarantee.

## 6. History

Every change to a booking is recorded, so a disputed stay can be reconstructed. I hooked the history into the booking repository, so every write is recorded whichever endpoint makes it, the front desk's included. Entries are never edited or removed. It is read at `GET /api/booking-history/{bookingId}`, so it still works after the booking is gone.

The last entry for a deleted booking is REMOVED, not CANCELLED. The old DELETE does not say why a booking was removed (a guest cancelled, or a mistake was corrected), so the history records what happened without guessing the reason.

## 7. What I left alone

The front desk's ten endpoints answer exactly as before, error bodies included. The starter's tests pass unchanged. They still do not check for overlapping dates, and unreadable input still gets Spring's default error body. The full list of limits is in the [design note](api-design.md#known-limits).

## 8. What production would look like

- **Key:** a database table with a unique constraint on the key, written with insert-on-conflict, so two servers cannot both claim it.
- **Overlap:** an exclusion constraint on each cabin's date ranges, with check-out excluded from the range, so the database refuses an overlap and back-to-back stays still fit.
- **Expiry:** a shared store that every server reads, with keys removed automatically after the retention period.
- **The lock:** today's lock covers only one running instance. With more than one server, the constraints above would do its job.
