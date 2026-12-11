# AI assistance disclosure

The project brief (section 12) allows AI tools as assistants, and asks the team to disclose significant AI
assistance, the tools used and the purpose. Each student wrote or approved their own section. Every student is
responsible for the submitted code and must be able to explain their part and the overall architecture.

## Student 1: Station Service, shared platform and integration

**Tool:** Claude Code (Anthropic, model Claude Opus 5.5), in the Claude desktop app, December 2026.

**What the AI did**

- Scaffolded and implemented Station Service (code, Flyway migrations, tests), the shared React shell and station
  screens, the Vite proxy and nginx routing, the Dockerfiles, Docker Compose, the GitHub Actions workflow and the
  documentation (README, STATION_API, SYSTEM_DESIGN, INTEGRATION, TEST_REPORT, DEMO).
- Integrated the three parts: made the compatibility changes to the Reservation Service, moved Student 2's and
  Student 3's screens into the shared frontend, applied Student 2's theme to the whole app, and wrote the
  end-to-end test `scripts/e2e-smoke.sh`. Every change to a teammate's code is listed in
  [INTEGRATION.md](INTEGRATION.md).
- Ran the builds, tests, Docker stack and browser checks, and fixed the failures it found
  ([TEST_REPORT.md](TEST_REPORT.md)).

**What the student decided:** scope, the contracts between services, public Station endpoints, routing through
nginx instead of a gateway service, the integration approach (minimal changes to Student 2's code, one shared
frontend, a separate integration branch), the dark theme, and when to commit, push and merge.

**How it was checked:** automated tests (all four services, frontend), GitHub Actions on every pull request,
the end-to-end test on the running Docker Compose stack, and manual walk-throughs in the browser.

## Student 2: Reservation Service and reservation screens

> **To complete (Student 2):** the brief asks for the tools used. Add the name of the AI tool(s) here, for
> example `**Tool:** <name>`.

During the development of my assigned parts of the project, I used AI-based tools as a supporting resource for
development and problem-solving.

AI assistance was used mainly for:

- Understanding Spring Boot, REST API, JWT authentication, and frontend concepts.
- Identifying and troubleshooting coding errors.
- Getting suggestions for implementation approaches and debugging.
- Improving the structure and user interface of the reservation frontend.
- Reviewing code and helping identify potential issues.

I remained responsible for the implementation, testing, integration, and final decisions regarding my assigned
work. I reviewed and tested the generated suggestions before incorporating them into the project and made the
necessary modifications to ensure that the code matched the project's requirements.

The final implementation and contribution to the project were completed and verified by me.

*Note:* the integration changes made later to the Reservation Service (by Student 1 with Claude Code) are listed
in [INTEGRATION.md](INTEGRATION.md#changes-made-to-student-2s-reservation-service).

## Student 3: Charging Service, Billing Service and charging/billing screens

**Tool:** Claude Code (Anthropic, model Claude Opus 5.5).

Summary: the AI proposed the design of the Charging and Billing services (session rules, locked tariff,
transactional outbox, idempotent consumer, dead-letter queue), wrote the code, tests, Dockerfiles and documents,
and ran the builds, tests and demos; the student decided the scope and the contracts and is responsible for
reviewing and explaining the work.

Full disclosure: [charging-billing/ai-assistance.md](charging-billing/ai-assistance.md).
