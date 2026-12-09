# Event-Driven Load Testing with Apache Kafka

Pulse uses **Apache Kafka, Spring Boot 4, Java 21, and PostgreSQL** to coordinate asynchronous load test execution.

The event-driven architecture decouples API requests from workload execution and provides a foundation for future real-time monitoring and AI-powered analysis.

## Architecture Overview

```text
REST API
   |
   v
LoadTestRunService
   |
   v
PostgreSQL Transaction
   |
   +-- Load Test Run (PENDING)
   |
   +-- Transactional Outbox Event
               |
               v
       LoadTestOutboxPublisher
               |
               v
         Kafka Producer
               |
               v
     pulse.loadtest.requested
               |
               v
         Kafka Consumer
               |
               v
       Idempotency Check
               |
               v
        LoadTestWorker
               |
               v
        LoadTestEngine
               |
               v
      PostgreSQL (Results)
```

## Transactional Outbox Pattern

Pulse implements the **Transactional Outbox Pattern** to improve reliability when publishing load test execution requests.

When a test is scheduled, its event is stored in PostgreSQL within the same database transaction. A scheduled publisher periodically retrieves unpublished events and sends them to Kafka.

Once the Kafka broker acknowledges publication, the event is marked as published using the `published_at` field.

If Kafka becomes unavailable, pending events remain stored in PostgreSQL and are retried when connectivity is restored.

This mechanism provides durable event storage and supports **at-least-once delivery**, rather than exactly-once end-to-end execution.

## Idempotent Processing

Kafka messages may be delivered more than once.

To prevent duplicate load test executions, Pulse uses PostgreSQL pessimistic locking and controlled state transitions.

A consumer can claim a load test only when its status is `PENDING`. The execution then transitions to `RUNNING`.

Events referring to executions that have already started or completed are ignored.

## Technologies

- Java 21 and Spring Boot 4
- Apache Kafka 4.2.2
- Spring Kafka Producer and Consumer
- PostgreSQL 17
- Spring Data JPA and Hibernate
- Flyway database migrations
- Docker Compose
- Micrometer, Prometheus, and Grafana

## Local Configuration

The Kafka broker runs in Docker Compose using two listeners:

| Client | Kafka address |
|---|---|
| Spring Boot running on the host | `127.0.0.1:19092` |
| Applications running inside Docker | `kafka:29092` |

**Kafka topic:** `pulse.loadtest.requested`

To start the required services:

```bash
docker compose up -d postgres kafka
```

To run the application:

```bash
./mvnw spring-boot:run
```

To execute the automated test suite:

```bash
./mvnw clean test
```

## Validation Results

The following scenarios were successfully validated in the local development environment:

- Publishing Kafka events from Spring Boot.
- Receiving and processing events through a Kafka Consumer.
- Executing load tests asynchronously and persisting performance metrics.
- Ignoring duplicate events for completed executions.
- Preserving unpublished events during Kafka downtime.
- Automatically publishing pending events after Kafka recovery.
- Preventing concurrent claims of the same execution in an integration test.

The main automated test suite completed with **34 passing tests**, with an additional PostgreSQL concurrency integration test passing separately.

## Known Limitations

The current implementation is intended for local development and architectural validation.

The following capabilities are not yet implemented or fully validated:

- Automatic recovery of executions interrupted while in the `RUNNING` state.
- Coordination of Outbox publishers across multiple application instances.
- Dead-letter handling for malformed or permanently failing Kafka messages.
- Advanced retry policies, exponential backoff, and operational alerting.
- Dedicated execution workers for longer-running load tests.
- Complete validation of database transaction atomicity under failure conditions.

## Future Evolution — Pulse 2.0

Kafka provides an event-driven foundation for future capabilities, including continuous API monitoring, real-time performance analysis, AI-assisted diagnostics, and proactive security risk assessment.

The planned AI security module will correlate known vulnerabilities with available technical evidence, assess potential impact, and recommend mitigation measures without modifying customer applications.
