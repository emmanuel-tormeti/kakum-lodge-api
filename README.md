# Kakum Lodge: Cabins API

The Kakum Lodge cabins API, extended for the **Spring Web Fundamentals** applied lab. The front desk's endpoints work exactly as before. New endpoints let a guest book a cabin safely online: overlapping dates are refused, a retried request never creates a second booking, the price charged is recorded, every booking change is kept in a history, and a guest can check whether a cabin is free.

The front desk's POST and PUT do not check for overlapping dates; this is a known limit (see the [design note](docs/api-design.md#known-limits)).

It is a layered Spring Boot API (Spring Boot 4.1, JDK 21): controllers, services and repositories, request and response DTOs with validation, and a global error handler. Data is kept in memory, so a restart goes back to the seeded cabins and bookings.

## Running it

Needs JDK 21 and Maven (built and tested with Maven 3.10.1).

```bash
mvn spring-boot:run      # starts the API on http://localhost:8080
mvn test                 # runs the tests
```

The API description is at `http://localhost:8080/swagger-ui.html`, and the raw spec at `http://localhost:8080/v3/api-docs`. A copy is committed as [docs/openapi.json](docs/openapi.json); a test fails if it no longer matches the running API.

## Booking a cabin

Make one `Idempotency-Key` (a UUID) per booking attempt, and send the same key again if you retry that attempt:

```bash
KEY=$(uuidgen)
curl -i -X POST http://localhost:8080/api/cabins/3/bookings \
  -H 'Content-Type: application/json' \
  -H "Idempotency-Key: $KEY" \
  -d '{"checkIn":"2027-01-08","checkOut":"2027-01-11","guests":5,"guestName":"Nana Asante","phone":"0277001122"}'
```

The first call answers `201 Created`, with a `Location` header pointing at `/api/bookings/{id}` and the `totalPrice` in the body. The same call again creates nothing and returns the same answer with `Idempotent-Replayed: true`. Run the same `curl` again, without changing `KEY`, to see it.

## The endpoints

### Unchanged (the front desk's)

| Method | Path | What it does |
| --- | --- | --- |
| GET | `/api/cabins` | List the cabins |
| GET | `/api/cabins/{id}` | Fetch one cabin |
| POST | `/api/cabins` | Add a cabin |
| PUT | `/api/cabins/{id}` | Change a cabin |
| DELETE | `/api/cabins/{id}` | Remove a cabin |
| GET | `/api/bookings` | List bookings (optional `?cabinId=`) |
| GET | `/api/bookings/{id}` | Fetch one booking |
| POST | `/api/bookings` | Make a booking |
| PUT | `/api/bookings/{id}` | Change a booking |
| DELETE | `/api/bookings/{id}` | Cancel a booking |

### New

| Method | Path | What it does | Answers |
| --- | --- | --- | --- |
| POST | `/api/cabins/{cabinId}/bookings` | Book a cabin; requires an `Idempotency-Key` header | 201, 400, 404, 409, 422 |
| GET | `/api/booking-history/{bookingId}` | Every change to a booking, and the price charged | 200, 400, 404 |
| GET | `/api/cabins/{cabinId}/availability?checkIn=&checkOut=` | Whether a cabin is free, and the booked dates, with no guest data | 200, 400, 404 |

- **409:** the cabin is already booked for some of those nights.
- **422:** the `Idempotency-Key` was already used for a different request.
- Error answers use one body: `timestamp`, `status`, `error`, `message` and `fields`, which names each problem in a 400. Unreadable input, such as malformed JSON or a non-numeric id, keeps Spring's default body; see the [known limits](docs/api-design.md#known-limits).

## Documents

- [API design note](docs/api-design.md): the resources, status codes, what happens to the same request twice, and the known limits.
- [Design rationale](docs/design-rationale.md): why the retry mechanism, the status codes and the pricing are built this way, and the availability improvement.
- [Test note](docs/test-note.md): what the tests cover, the class that proves each part, and what they do not cover.
- [OpenAPI spec](docs/openapi.json): the API contract, exported from the running app.
