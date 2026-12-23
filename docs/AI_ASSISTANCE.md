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

**Tool:** ChatGPT (OpenAI).

During the development of my assigned parts of the project, I used ChatGPT (OpenAI) as an AI-assisted development
and learning tool.

I used ChatGPT mainly for:

- Understanding Spring Boot, REST API, JWT authentication, React frontend, and related programming concepts.
- Troubleshooting and debugging errors encountered during development.
- Getting suggestions for implementing and structuring the Reservation Service.
- Improving the structure and user interface of the reservation frontend.
- Reviewing code and identifying possible issues.

ChatGPT was used as a supporting tool, not as a replacement for my own development decisions. I decided which
suggestions to use, modified the suggested solutions according to the project's requirements, and integrated the
final code into the project myself.

I also tested the implemented features and verified that the code worked correctly with the rest of the project.
The final implementation, technical decisions, testing, and integration of my assigned work were my
responsibility.

*Note:* the integration changes made later to the Reservation Service (by Student 1 with Claude Code) are listed
in [INTEGRATION.md](INTEGRATION.md#changes-made-to-student-2s-reservation-service).

## Student 3: Charging Service, Billing Service and charging/billing screens

**Tool:** Claude Code (Anthropic, model Claude Opus 5.5).

Summary: the AI proposed the design of the Charging and Billing services (session rules, locked tariff,
transactional outbox, idempotent consumer, dead-letter queue), wrote the code, tests, Dockerfiles and documents,
and ran the builds, tests and demos; the student decided the scope and the contracts and is responsible for
reviewing and explaining the work. On 2026-12-23 the AI (Claude Opus 5.6) also fixed two bugs in Student 2's
Reservation Service and connected it to Charging (see the later fixes in [INTEGRATION.md](INTEGRATION.md)).

Full disclosure: [charging-billing/ai-assistance.md](charging-billing/ai-assistance.md).
