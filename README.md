# Ride Hailing Platform

An event-driven ride-hailing backend built as a set of microservices. Each service uses hexagonal architecture and DDD, talks to the others through Kafka with Avro contracts in Schema Registry, and publishes events through a transactional outbox.

**Stack:** Java 25, Spring Boot 3.5, Spring Kafka, Apache Avro, Confluent Schema Registry, PostgreSQL, Flyway, Testcontainers, Docker Compose.

## Status

| Service | Role | Status |
|---|---|---|
| trip-service | Trip aggregate, saga orchestrator, REST API | Done |
| payment-service | Authorize, capture and void payments, ledger | Planned |
| pricing-service | Fare estimate and final fare | Planned |
| matching-service | Nearest-driver matching (Kafka Streams) | Planned |
| driver-service | Driver actions and location updates | Planned |
| rider-service | Rider profiles and saved payment methods | Planned |
| ride-view | CQRS read model from trip events | Planned |
| agent layer | Event-driven agents (Python, LangGraph) | Planned |

## Architecture patterns

- **Hexagonal architecture + DDD.** The domain and application layers depend on ports only. Adapters (REST, Kafka, JPA) sit outside.
- **Transactional outbox.** Domain events and saga commands are written to an `outbox_event` table in the same transaction as the state change. A relay publishes them to Kafka in order.
- **Saga orchestration.** trip-service drives the flow with commands and reacts to events, including compensation.
- **Idempotent consumers.** A `processed_message` table is written in the same transaction as the handler, so redelivered messages are skipped.
- **Dead-letter topics.** Messages that fail after retries, or that can never succeed, go to `<topic>.DLT` with the original Avro payload.
- **Schema-first contracts.** Each producer owns its Avro schemas. Subjects use `TopicRecordNameStrategy`.

## Run locally

Requirements: JDK 25, Maven, Docker.

```bash
docker compose up -d                       # Postgres, Kafka (KRaft), Schema Registry
mvn -pl trip-service spring-boot:run       # starts on :8080
```

Run the tests (they use Testcontainers and embedded Kafka, so Docker must be running):

```bash
mvn test -pl trip-service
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

## Repository layout

```
ride-hailing-platform/
├── docker-compose.yml        Postgres, Kafka, Schema Registry
├── docs/architecture/        hexagon diagram for each service
├── scripts/saga-sim.sh       simulates the other services' events
├── pom.xml                   parent POM
└── trip-service/
    └── src/main/java/com/ride/hailing/platform/trip/
        ├── domain/           aggregate, value objects, events
        ├── application/      ports and services
        ├── adapter/          REST, Kafka, JPA, outbox publishers
        └── infrastructure/   outbox relay, Avro catalog, config
```
## Known limitations

- **trip-service**
  - A failed outbox row (`failed_at` set) is never retried. It needs an alert and a replay path.
  - The re-match loop has no retry cap, and there is no timer for a driver who never accepts.
  - `processed_message` rows are never cleaned up.
  - The outbox relay assumes a single instance. Several instances would need `FOR UPDATE SKIP LOCKED`.
- **payment-service**
  - `PaymentGatewayPort.authorize` runs inside the database transaction, with `tripId` as the idempotency key. Moving the gateway call outside the transaction, with a pending state and reconciliation for orphaned holds, is the production hardening step. It avoids holding a transaction open during a network call and handles a rollback after the gateway approved.