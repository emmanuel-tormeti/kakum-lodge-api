# Kakum Lodge: test note

What the tests prove, which class proves it, and what they do not cover. Test classes are under `src/test/java/com/kakum/lodge`.

## How to run them

`mvn test`

Last full run: Tests run: 265, Failures: 0, Errors: 0, Skipped: 0, BUILD SUCCESS.

There is no coverage tool in the build, so this note gives no coverage percentage. It lists what is tested instead.

## How the tests are split

| Group | Tests | Classes |
|---|---|---|
| Plain unit tests, no Spring: the logic, one class at a time | 120 | model: `StayTest` 13, `BookingFingerprintTest` 7. repository: `BookingRepositoryHistoryTest` 6, `BookingHistoryRepositoryTest` 4, `ChargedPriceRepositoryTest` 4. service: `CabinAvailabilityServiceTest` 27, `CabinBookingServiceTest` 17, `IdempotencyKeyValidatorTest` 15, `IdempotencyRecordsTest` 11, `NightlyRatePricingPolicyTest` 8, `BookingHistoryServiceTest` 5, `BookingWriteGuardTest` 3 |
| MockMvc: status codes, headers and error bodies over HTTP | 145 | `CabinBookingOverlapTest` 36, `CabinBookingRetryTest` 24, `OpenApiContractTest` 21, `CabinBookingApiTest` 20, `CabinAvailabilityApiTest` 8, `BookingBehaviourTest` 8, `CabinBehaviourTest` 5, `BookingHistoryApiTest` 5, `CabinBookingPriceTest` 4, and the starter's `BookingApiTest` 9 and `CabinApiTest` 5 |

## Happy path

- **New booking:** 201 with every field, the cabin taken from the path, and `Location: /api/bookings/{id}`, which then returns the same booking; it also appears in the cabin's list (`CabinBookingApiTest`).
- **Price:** nights × nightly rate, two decimals, rounded half up, across a year end (`NightlyRatePricingPolicyTest`); returned as 3600.00 in the 201 (`CabinBookingPriceTest`); recorded under the booking's id (`CabinBookingServiceTest`, `ChargedPriceRepositoryTest`) and kept after the booking is deleted (`ChargedPriceRepositoryTest`).
- **Back-to-back stays are allowed:** check-in on another guest's check-out day and the reverse, and the same nights in another cabin (`CabinBookingOverlapTest`, `StayTest`).
- **History:** created, updated and removed entries with a full snapshot, for seeded, front desk and new bookings (`BookingRepositoryHistoryTest`, `BookingHistoryRepositoryTest`); read over HTTP, including after the front desk deletes the booking (`BookingHistoryApiTest`); the charged price for an online booking and an explicit null for a front desk one (`BookingHistoryServiceTest`).
- **Availability:** free and booked answers, each overlap shape, back-to-back ranges as free, removed bookings no longer counted, ranges sorted, two overlapping front desk bookings both listed (`CabinAvailabilityServiceTest`); the 200 body compared strictly, with no guest name in it (`CabinAvailabilityApiTest`).
- **The old endpoints still work:** the starter's `BookingApiTest` and `CabinApiTest` pass unchanged, and `BookingBehaviourTest` and `CabinBehaviourTest` pin every field of an old cabin and booking response, their 404 bodies, and their default 400s.

## Each error path

- **400, body fields:** each invalid field is named in `fields` (`CabinBookingApiTest`).
- **400, the key:** missing, blank, and not a UUID (`CabinBookingApiTest`); every accepted and refused form, case included, and a very long key (`IdempotencyKeyValidatorTest`).
- **400, the guest count:** more guests than the cabin sleeps is refused and as many is accepted, named as `guests` (`CabinBookingServiceTest`, `CabinBookingApiTest`).
- **400, the dates:** check-out equal to or before check-in, named as `checkOut` (`CabinBookingApiTest`, `CabinAvailabilityServiceTest`).
- **400, availability parameters:** each date missing, blank or unreadable alone, and every pair of problems named together (`CabinAvailabilityServiceTest`, `CabinAvailabilityApiTest`).
- **404:** unknown cabin on create (`CabinBookingApiTest`) and on availability (`CabinAvailabilityApiTest`); unknown booking in the history (`BookingHistoryApiTest`, `BookingHistoryServiceTest`). The HTTP tests check the status and the standard message, such as "Cabin 99 not found".
- **409:** all five overlap shapes, against bookings made through the new endpoint and by the front desk, with the standard body and no other guest's data, and nothing stored; a deleted booking frees its nights (`CabinBookingOverlapTest`).
- **422:** the same key with a different body, and the original kept (`CabinBookingRetryTest`, `IdempotencyRecordsTest`, `CabinBookingServiceTest`).
- **The order of checks:** body, then key, then cabin, then dates on create (`CabinBookingApiTest`); under the lock, a reused key (422) before the guest count, and the guest count before the overlap (`CabinBookingServiceTest`); dates before overlap (`CabinBookingOverlapTest`); parameters, then cabin, then date order on availability (`CabinAvailabilityServiceTest`).
- **Nothing is written on a refusal:** no booking, price or key after a 400 (the guest count included), 404 or 409 (`CabinBookingApiTest`, `CabinBookingOverlapTest`, `CabinBookingServiceTest`).

## Retry safety

- **Exact retry:** gets the original 201, body and `Location`, with `Idempotent-Replayed: true`, and adds only one booking (`CabinBookingRetryTest`).
- **After a change or removal:** a retry after the front desk changes the booking still gets the original snapshot (`CabinBookingRetryTest`); after the booking is deleted, or the cabin is changed to sleep fewer guests, too (`CabinBookingServiceTest`, a unit test, not over HTTP).
- **Key case:** upper- and lower-case forms of a key are one key (`IdempotencyRecordsTest`).
- **Expiry:** still replayed one second before 24 hours, forgotten at exactly 24 hours, the configured retention used, and after expiry the same request is new (`IdempotencyRecordsTest`, with a test clock); that new request then gets a 409 from its own earlier booking (`CabinBookingServiceTest`).
- **Two copies at once:** two identical requests sent together create one booking, and both get the 201 (`CabinBookingRetryTest`). Two overlapping requests sent together let only one through (`CabinBookingOverlapTest`). Each runs 20 times.
- **The lock itself:** the overlap check refuses to run outside the lock, the lock is released when a write throws, and a second writer waits for the first (`BookingWriteGuardTest`). These are deterministic.
- **Experiments by hand, not in the repository:** with the lock removed, the overlapping-requests test failed in 10 of 20 runs; with the key lookup moved outside the lock, the identical-copies test failed in 13 of 20. Both passed 20 of 20 with the code as it is.

## The spec matches the behaviour

`OpenApiContractTest` checks the status codes of all 13 operations, the `ApiError` shape, the `Location`, `Idempotency-Key` and `Idempotent-Replayed` headers, the new schemas, and that `docs/openapi.json` matches the live `/v3/api-docs` (ignoring key order and servers).

## The @DirtiesContext convention

The starter's `BookingApiTest` and `CabinApiTest` use `@DirtiesContext(classMode = AFTER_EACH_TEST_METHOD)`. The data lives in memory inside the Spring context, so each test gets a fresh context and the same seeded bookings. I did not change the starter's tests or their setup, so I can show they still pass unchanged. My own classes that write data use the same setting, so every test starts from the seed. `CabinAvailabilityApiTest` and `OpenApiContractTest` only read, so they share one context. The cost is speed: a fresh context per test makes the suite slower.

## What is not covered

- **Unreadable input on the create endpoint:** malformed JSON, an unreadable date in the body, and a non-numeric cabin id are not tested there. They get Spring's default 400. A non-numeric id is tested on availability (`CabinAvailabilityApiTest`), history (`BookingHistoryApiTest`) and the old endpoints (`BookingBehaviourTest`).
- **The old POST and PUT accept overlapping dates:** this is a known limit (see the design note). I did not add a check to them.
- **More than one running instance:** the lock and the key records live in one process. Nothing tests two servers.
- **Restart:** everything is in memory, so a restart loses bookings, keys and history. Not tested.
- **The race is tested by chance:** the two concurrency tests send two requests together and repeat 20 times. A run can pass without the requests ever colliding. `BookingWriteGuardTest` is the deterministic proof that the lock works.
- **Expiry over HTTP:** tested only in unit tests with a test clock.
- **The cabin changing mid-request:** the cabin is read before the lock, so a cabin deleted, repriced or changed to sleep fewer guests at that moment is not covered. A retry after the cabin is deleted (it gets 404, not the replay) is not tested either.
- **Staged error reporting on create:** a request with several kinds of error learns about them one stage at a time (body, key, cabin, date order, then the guest count). The order is pinned (`CabinBookingApiTest`), but it is a known limit, not something the tests prove is right.
- **A stale price after an old PUT:** the old PUT does not reprice. The test pins that the original charge is kept (`BookingHistoryServiceTest`), which is the known limit, not a fix.
- **Load and performance:** none.
