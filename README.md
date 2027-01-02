# Ride Hailing Platform

An event-driven ride-hailing backend built as a set of microservices. Each service uses hexagonal architecture and DDD, talks to the others through Kafka with Avro contracts in Schema Registry, and publishes events through a transactional outbox.

**Stack:** Java 25, Spring Boot 3.5, Spring Kafka, Apache Avro, Confluent Schema Registry, PostgreSQL, Flyway, Testcontainers, Docker Compose.

## Status

| Service | Role | Status |
|---|---|---|
| trip-service | Trip aggregate, saga orchestrator, REST API | Done |
| payment-service | Authorize, capture and void payments; double-entry ledger | Done (end-to-end run pending) |
| pricing-service | Fare estimate and final fare | Done (end-to-end run pending) |
| matching-service | Nearest-driver matching (Kafka Streams) | Planned |
| driver-service | Driver actions and location updates | Planned |
| rider-service | Rider profiles and payment methods | Planned |
| ride-view | CQRS read model from trip events | Planned |
| agent layer | Event-driven agents (Python, LangGraph) | Planned |

## Architecture patterns

- **Hexagonal architecture + DDD.** The domain and application layers depend on ports only. Adapters (REST, Kafka, JPA) sit outside.
- **Transactional outbox.** Domain events and saga commands are written to an `outbox_event` table in the same transaction as the state change. A relay publishes them to Kafka in order.
- **Saga orchestration.** trip-service drives the flow with commands and reacts to events, including compensation. Other services are participants: they consume commands and publish events.
- **Idempotent consumers.** A `processed_message` table is written in the same transaction as the handler, so redelivered messages are skipped.
- **Dead-letter topics.** Messages that fail after retries, or that can never succeed, go to `<topic>.DLT` with the original Avro payload.
- **Schema-first contracts.** Each producer owns its Avro schemas. Subjects use `TopicRecordNameStrategy`.

## Run locally

Requirements: JDK 25, Maven, Docker.

```bash
docker compose up -d                          # Postgres (trip, payment), Kafka (KRaft), Schema Registry
mvn -pl trip-service spring-boot:run          # starts on :8080
mvn -pl payment-service spring-boot:run       # starts on :8082
```

Run the tests. Integration tests use Testcontainers and embedded Kafka, so Docker must be running. Without Docker they are skipped, not failed.

```bash
mvn test -pl trip-service
mvn test -pl payment-service
```

## trip-service

![trip-service hexagon](docs/architecture/trip-service-hexagon.png)

### REST API

| Method | Path | Result |
|---|---|---|
| POST | `/api/v1/trips` | 201, `Location` header, `{ "tripId": "..." }` |
| GET | `/api/v1/trips/{tripId}` | Trip status, driver, fares, waypoints |
| POST | `/api/v1/trips/{tripId}/cancel` | 204, compensates payment and driver |

Errors use RFC 9457 `ProblemDetail`: 400 for validation, 404 for an unknown trip, 409 for an invalid state change.

### State machine

`REQUESTED → FARE_ESTIMATED → PAYMENT_AUTHORIZED → DRIVER_RESERVED → CONFIRMED → IN_PROGRESS → COMPLETED`

A driver rejection or timeout moves `DRIVER_RESERVED` back to `PAYMENT_AUTHORIZED` and triggers a new match. `CANCELLED` and `FAILED` are terminal.

### Saga flow

| Step | Incoming event | Trip does |
|---|---|---|
| 1 | `FareEstimated` (fare-events) | Stores the estimate, sends `AuthorizePayment` |
| 2 | `PaymentAuthorized` (payment-events) | Stores the authorization, sends `RequestDriverMatch` |
| 3 | `DriverReserved` (match-results) | Stores the driver |
| 4 | `DriverAccepted` (driver-events) | Confirms the trip |
| 5 | `DriverStartedTrip` (driver-events) | Starts the trip |
| 6 | `FinalFareCalculated` (fare-events) | Sends `CapturePayment` |
| 7 | `PaymentCaptured` (payment-events) | Completes the trip |

Failure paths: `PaymentFailed` fails the trip. `DriverRejected` releases the driver (`ReleaseReservation`) and sends a new `RequestDriverMatch`. Cancelling sends `VoidAuthorization` and `ReleaseReservation` when they apply.

### Topics

| Topic | Direction | Owner |
|---|---|---|
| `trip-events` | out | trip-service |
| `payment-commands` | out | trip-service |
| `match-commands` | out | trip-service |
| `fare-events`, `payment-events`, `match-results`, `driver-events` | in | other services |
| `<inbound topic>.DLT` | dead letters | trip-service |

### Data model

Flyway migrations in `src/main/resources/db/migration`: `trips`, `trip_waypoints`, `outbox_event` (ordered by `sequence_no`, with `published_at` and `failed_at`), `processed_message`.

### Try it

```bash
# 1. request a trip
curl -s -X POST localhost:8080/api/v1/trips -H 'Content-Type: application/json' \
  -d '{"riderId":"11111111-1111-1111-1111-111111111111","paymentMethodId":"22222222-2222-2222-2222-222222222222","waypoints":[{"latitude":12.9716,"longitude":77.5946},{"latitude":12.9352,"longitude":77.6245}]}'

# 2. play the other services with the simulation script
export TRIP=<tripId>
source scripts/saga-sim.sh
send fare-events    $DIR/FareEstimated.avsc    '"estimatedFareMinor":25000,"currency":"INR"'; sleep 3; status
send payment-events $DIR/PaymentAuthorized.avsc "\"authorizationId\":\"$AUTH\""; sleep 3; status
send match-results  $DIR/DriverReserved.avsc    "\"driverId\":\"$DRIVER\""; sleep 3; status
send driver-events  $DIR/DriverAccepted.avsc    "\"driverId\":\"$DRIVER\""; sleep 3; status
send driver-events  $DIR/DriverStartedTrip.avsc "\"driverId\":\"$DRIVER\""; sleep 3; status
send fare-events    $DIR/FinalFareCalculated.avsc '"finalFareMinor":27500,"currency":"INR"'; sleep 3; status
send payment-events $DIR/PaymentCaptured.avsc   '"capturedAmountMinor":27500,"currency":"INR"'; sleep 3; status
```

### Behaviour verified end to end

- The full saga reaches `COMPLETED`, with every event and command published in order.
- A duplicate `eventId` is processed once and then skipped.
- A late event for a finished trip is dead-lettered with its payload intact.
- A driver rejection releases the driver and re-matches.
- Cancelling a reserved trip voids the authorization and releases the driver.

### Schema Registry compatibility demo

```bash
SUBJ=trip-events-com.ride.hailing.platform.trip.events.TripRequested
SCHEMA=trip-service/src/main/resources/avro/events/TripRequested.avsc
CT="Content-Type: application/vnd.schemaregistry.v1+json"

# set BACKWARD compatibility for the subject
curl -s -X PUT -H "$CT" -d '{"compatibility":"BACKWARD"}' localhost:8081/config/$SUBJ

# breaking change: new required field with no default -> rejected
jq -c '.fields += [{"name":"vehicleType","type":"string"}]' $SCHEMA | jq -Rs '{schema: .}' \
  | curl -s -X POST -H "$CT" -d @- localhost:8081/compatibility/subjects/$SUBJ/versions/latest

# safe change: new field with a default -> accepted
jq -c '.fields += [{"name":"vehicleType","type":"string","default":"STANDARD"}]' $SCHEMA | jq -Rs '{schema: .}' \
  | curl -s -X POST -H "$CT" -d @- localhost:8081/compatibility/subjects/$SUBJ/versions/latest
```

The first check returns `{"is_compatible":false}` and the second `{"is_compatible":true}`.

## payment-service

![payment-service hexagon](docs/architecture/payment-service-hexagon.png)

A saga participant. It consumes commands from trip-service, talks to a payment gateway through a port, and publishes the outcome as events. It has no REST API yet.

### What it does

| Command (`payment-commands`) | Result | Event (`payment-events`) |
|---|---|---|
| `AuthorizePayment` | Gateway approves: payment `AUTHORIZED` | `PaymentAuthorized` |
| `AuthorizePayment` | Gateway declines: payment `FAILED` | `PaymentFailed` |
| `CapturePayment` | Amount within 120% of the authorization: `CAPTURED`, ledger posted | `PaymentCaptured` |
| `CapturePayment` | Amount above 120%: `FAILED` | `PaymentFailed` |
| `VoidAuthorization` | `VOIDED` (no-op if already `VOIDED` or `FAILED`) | none |

### State machine

`AUTHORIZED → CAPTURED | VOIDED | FAILED`. A declined authorization is created directly as `FAILED`. `CAPTURED`, `VOIDED` and `FAILED` are terminal.

The payment id doubles as the `authorizationId` sent to trip-service.

### Ledger

Authorizing is a hold and posts nothing. Capturing posts one balanced `LedgerTransaction`: debit `PSP_CLEARING`, credit `PLATFORM_REVENUE`, both for the captured amount. Money is stored as minor units plus a currency.

### Reliability

- **Idempotent commands.** The command's `commandId` is claimed in `processed_message` inside the handler's transaction. A redelivered command is skipped, and a failed handler does not burn the id.
- **One payment per trip.** `trip_id` is unique, and a second `AuthorizePayment` for the same trip is ignored.
- **Optimistic locking.** `payments.version` guards concurrent updates.
- **Transactional outbox.** Events go to `outbox_event` in the same transaction as the state change, and the relay publishes them in `sequence_no` order.
- **Retries and DLT.** Three retries with exponential backoff (1s, 2s, 4s). Malformed messages, unknown payments and invalid state changes skip the retries and go straight to `payment-commands.DLT`.

### Simulated gateway

`SimulatedPaymentGateway` declines with `CARD_DECLINED` when the payment method id starts with `00000000`, and approves everything else. The trip id is the idempotency key.

### Topics

| Topic | Direction | Owner |
|---|---|---|
| `payment-commands` | in | trip-service |
| `payment-events` | out | payment-service |
| `payment-commands.DLT` | dead letters | payment-service |

### Data model

Flyway migrations: `payments`, `ledger_transactions`, `ledger_entries`, `outbox_event`, `processed_message`.

### Run it

`payment-db` is in the root `docker-compose.yml` on port 5433 (`payment_db`, user `payment`). The service listens on `:8082`.

```bash
docker compose up -d
mvn -pl payment-service spring-boot:run
```

## pricing-service

![pricing-service hexagon](docs/architecture/pricing-service-hexagon.png)

A saga participant. It listens to events it doesn't own, calculates fares, and publishes the results to `fare-events`. It has no REST API.

### What it does

| Incoming event | Topic | Result | Event published (`fare-events`) |
|---|---|---|---|
| `TripRequested` | `trip-events` | Estimates the fare from the waypoints | `FareEstimated` |
| `DriverEndedTrip` | `driver-events` | Calculates the final fare from the actual distance and duration | `FinalFareCalculated` |

Every other event on those two topics is ignored.

### Fare model

`(base + perKm × km + perMinute × minutes) × surge`, rounded once at the end and never below the minimum fare. Money is stored as minor units plus a currency.

- **Estimate:** the straight-line (haversine) distance across the waypoints, at an assumed average speed (`pricing.estimate.average-speed-kmh`, default 25).
- **Final fare:** the actual distance and duration reported in `DriverEndedTrip`.
- **Rate card:** read from `pricing.rate-card.*` properties (defaults: ₹50 base, ₹12 per km, ₹2 per minute, ₹80 minimum, surge 1.0).

### State machine

`ESTIMATED → FINALIZED`. There is one fare per trip. A second `TripRequested` for the same trip is ignored, and so is a second `DriverEndedTrip` once the fare is finalized.

### Reliability

- **Idempotent consumer.** The event id is claimed in `processed_message` inside the handler's transaction.
- **Transactional outbox.** Fare events are written to `outbox_event` in the same transaction as the `trip_fares` write.
- **Retries and DLT.** Three retries with exponential backoff. Malformed messages and invalid state changes skip the retries and go straight to `<topic>.DLT`.
- **Optimistic locking** on `trip_fares.version`.

### Topics

| Topic | Direction | Owner |
|---|---|---|
| `trip-events` | in | trip-service |
| `driver-events` | in | driver-service |
| `fare-events` | out | pricing-service |
| `trip-events.DLT`, `driver-events.DLT` | dead letters | pricing-service |

### Data model

Flyway migrations: `trip_fares`, `outbox_event`, `processed_message`.

### Run it

`pricing-db` is in the root `docker-compose.yml` on port 5434. The service listens on `:8083`.

```bash
docker compose up -d
mvn -pl pricing-service spring-boot:run
```

## matching-service

Reserves a driver for a trip. Built on Kafka Streams with no database: state lives in RocksDB stores backed by changelog topics, and processing is `exactly_once_v2`, so the result record and the state changes commit in one Kafka transaction.

![matching-service hexagon](docs/architecture/matching-service-hexagon.png)

### What it does

| Input | From | Effect |
|---|---|---|
| `RequestDriverMatch` (match-commands) | trip | Find the nearest free driver, or queue the request |
| `ReleaseReservation` (match-commands) | trip | Free the driver and skip them for that trip |
| `DriverLocationUpdated` (driver-locations) | driver | Update the driver's last known position |
| `DriverEndedTrip` (driver-events) | driver | Free the driver and clear the trip's exclusions |

Output on `match-results`, keyed by trip id: `DriverReserved` or `MatchFailed`.

### Matching rules

- Nearest driver within 5 km whose location is at most 30 s old, not reserved, and not excluded for that trip.
- Ties go to the lowest driver id, so results are deterministic.
- A request with no driver is queued and retried every 5 s. After 60 s it fails with `MatchFailed` (`NO_DRIVER_AVAILABLE`).
- A duplicate command id is ignored. A request for a trip that is already reserved or pending is ignored.

### Design

- All input is re-keyed to one region key and repartitioned to one partition, so every decision is serialized and two trips can never take the same driver.
- Six state stores, one per port: driver locations, reservations by trip, reservations by driver, exclusions, pending matches, processed message ids (purged after 24 h).
- Malformed messages are logged and dropped. The stream keeps running.
- A processing bug stops the stream client instead of looping on one record.

### Tests

56 tests with no Docker: domain, application with fakes, state adapters, Avro mapping, message handler, and a full topology test using `TopologyTestDriver`.

### Limitations

- One region and one partition: no horizontal scale. Sharding by city is the next step.
- Each request scans all known drivers. Fine for this scale, not for a real fleet.
- A trip cancelled while matching sends no release, so a driver can stay reserved for a cancelled trip. Fixing this needs a cancel-match command from trip.
- trip does not handle `MatchFailed` yet.
- A driver who never answers is never released, since there is no reservation expiry.
- Malformed messages are dropped with a log line, with no dead-letter topic.
- Not yet run against a real broker. driver-service must exist first.

## Repository layout

```
ride-hailing-platform/
├── docker-compose.yml        Postgres (trip, payment), Kafka, Schema Registry
├── docs/architecture/        hexagon diagram for each service
├── scripts/saga-sim.sh       simulates the other services' events
├── pom.xml                   parent POM
├── trip-service/
│   └── src/main/java/com/ride/hailing/platform/trip/
│       ├── domain/           aggregate, value objects, events
│       ├── application/      ports and services
│       ├── adapter/          REST, Kafka, JPA, outbox publishers
│       └── infrastructure/   outbox relay, Avro catalog, config
└── payment-service/
    └── src/main/java/com/ride/hailing/platform/payment/
        ├── domain/           payment aggregate, ledger, events
        ├── application/      ports and PaymentService
        ├── adapter/          Kafka command listener, JPA, gateway, outbox publisher
        └── infrastructure/   outbox relay, Avro catalog, config
```

## Known limitations

**trip-service**
- Outbox rows that fail permanently (`failed_at` set) are never retried.
- The re-match loop has no retry cap, and there is no timer for a driver who never answers.
- `processed_message` rows are never cleaned up.
- The outbox relay assumes one running instance. Several instances would need `FOR UPDATE SKIP LOCKED`.

**payment-service**
- `PaymentGatewayPort.authorize` runs inside `@Transactional`, with the trip id as the idempotency key. In production, the PSP call should move outside the DB transaction, with a pending state and reconciliation. That avoids holding DB locks during network calls and handles orphaned holds cleanly.
- The ledger rule (debits equal credits) is enforced in the domain only, not by a DB constraint or trigger.
- A permanent Kafka send failure blocks the outbox relay on that row.
- The relay is single-instance and `processed_message` is never cleaned up, as in trip-service.
- Authorizations never expire, and there are no refunds.
- No REST API yet.