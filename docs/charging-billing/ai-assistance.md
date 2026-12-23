# AI assistance disclosure (Student 3)

## Tool

Claude Code (Anthropic, model Claude Opus 5.5), used in the desktop app on the student's own machine during the
Fall 2026 semester.

## What the AI did

* Proposed the design for the Charging and Billing services (session rules, locked tariff, transactional outbox,
  idempotent consumer, dead-letter queue) based on the project brief and the student's instructions.
* Wrote the code in `charging-service/`, `billing-service/`, `charging-billing-local/` and `charging-billing-ui/`,
  the unit and integration tests, the Dockerfiles, the local Compose file, the demo scripts and the documents in
  `docs/charging-billing/`. The last two folders were later replaced by the shared Compose file and `frontend/`.
* Ran the Maven builds and tests and fixed the failures it found (see [test-report.md](test-report.md)).
* Found and fixed two bugs in Student 2's Reservation Service on 2026-12-23 (model Claude Opus 5.6): overwriting a
  reservation through an `id` in the request, and double booking by simultaneous requests. Then connected Reservation
  to the `ChargingSessionCompleted` event and to the session status check before a cancel
  (see [INTEGRATION.md](../INTEGRATION.md#later-fixes-added-by-student-3-on-2026-12-23)).
* Looked up current library documentation (Spring Boot 4.2, Spring AMQP, Testcontainers) through the Context7
  documentation service instead of relying on memory.

## What the student decided

* The scope (Student 3: Charging, Billing, RabbitMQ flow, three React screens) and the provisional contracts:
  ports, `GET /api/reservations/{id}`, `CONFIRMED` status, `sub` as user ID, HS256 with `JWT_SECRET`,
  locked price, `SIMULATED_PAID`, JavaScript + Vite + React Router.
* That the Reservation Service and login are replaced by a local stub until Student 2's services exist.
* That nothing is pushed, deployed or created in the cloud without the student's approval.

## How the output was checked

* All backend tests were run locally (results in [test-report.md](test-report.md)); the demo token of the stub
  was verified with the same decoder the services use.
* At the student's request, the AI also installed Docker Desktop (per-user mode, from Docker's signed installer
  after checking its SHA256 hash), then ran the React lint and build, the Docker Compose stack, both demo scripts,
  the RabbitMQ Testcontainers tests and the React screens in a browser. Problems found there were fixed and are
  listed in the test report.
* Checks that still cannot run (the real Station and Reservation services) are listed as **not verified** in
  the test report rather than reported as passing.
* The student is responsible for reviewing the code, understanding it well enough to explain it in class, and
  re-running the tests and the demo before presenting.

## Limits

AI-generated code can contain mistakes that the tests do not cover. The provisional integration points
(Reservation API fields, JWT format) must be re-checked when Student 2 publishes the real contracts.
