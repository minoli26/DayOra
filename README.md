# DayOra

[![CI](https://github.com/minoli26/DayOra/actions/workflows/ci.yml/badge.svg)](https://github.com/minoli26/DayOra/actions/workflows/ci.yml)

**Smart Personal Life Management System** - manage your money, organise your time, balance your life.

DayOra is a responsive web app for university students and young professionals living away from home. It can be
installed on a phone and works offline. It brings a budget manager, a study planner and a work/task manager together and
connects them through a Smart Life Balance Engine.

## What it does

| Area | Features | Epics |
|------|----------|-------|
| Money | Expenses and income, wallets, budgets with alerts, recurring bills, savings goals, shared expenses, reports, entry by text, voice or receipt photo | E02-E08 |
| Study | Semesters, timetable, assignments, exams, focus timer, lecture notes, quizzes and flashcards from your notes, progress and GPA | E09-E14 |
| Work and personal | Projects, task board, meetings, shifts, time tracking, to-dos, routines, habits, shopping list | E15-E17 |
| Together | One calendar with conflict check, reminders, push and email, Today page | E18-E20 |
| Smart Life Balance Engine | Insights, safe to spend, unusual expenses, automatic study planner, time and money, life balance score, assistant | E21-E27 |
| Everywhere | Offline use, dark mode, data download, account deletion | E28-E29 |

All 31 epics are built. What was checked and what is still open: [release decision](docs/audit/release-decision.md).

## Tech stack

Follows the project proposal (Section 10). See [docs/tech-stack.md](docs/tech-stack.md) for where each technology
is used.

| Layer | Technology |
|-------|------------|
| Frontend | React 18, TypeScript, Vite, Tailwind CSS, TanStack Query, Zustand, React Router, Recharts, FullCalendar |
| Backend | Java 21, Spring Boot 3.5, Spring Security + JWT (jjwt) + BCrypt, Spring Data JPA, Bean Validation, Spring Scheduler, Spring Cache |
| Data | PostgreSQL 16 + pgvector, Flyway, Redis, S3 (SeaweedFS in dev) |
| AI and analytics | Spring AI with Claude (optional), Tribuo, Apache Commons Math, Tesseract, Apache Tika / PDFBox, OpenPDF |
| Real-time and offline | WebSocket (STOMP), Web Push, Workbox, IndexedDB |
| Testing | JUnit 5, Mockito, Testcontainers, Vitest, React Testing Library, Playwright |
| DevOps | Docker, Docker Compose, GitHub Actions, AWS templates, OpenAPI / Swagger UI |

## Run everything with Docker

Requirements: Docker Desktop.

```bash
cp .env.example .env          # optional - defaults work for local use
docker compose up -d --build
docker compose exec dayora demo-seed   # optional: demo account demo@dayora.lk / Demo@2026
```

The whole project is **one image** (`dayora`) and one container: web app, API, PostgreSQL, Redis, file storage and
test inbox. Its data is in the volume `dayora_data`.

| URL | What |
|-----|------|
| <http://localhost:3000> | DayOra web app |
| <http://localhost:8091/swagger-ui.html> | API docs (dev profile) |
| <http://localhost:8026> | Mailpit - password reset emails land here |

## Settings

All settings have defaults for local use. Copy `.env.example` to `.env` to change them.

| Variable | Meaning |
|----------|---------|
| `DB_NAME`, `DB_USER`, `DB_PASSWORD` | Database login. Choose the password before the first start |
| `JWT_SECRET` | Key for the login tokens, at least 32 characters. **Always set your own outside of your computer** |
| `FRONTEND_URL`, `CORS_ALLOWED_ORIGINS` | Address of the web app |
| `S3_PUBLIC_ENDPOINT`, `S3_ACCESS_KEY`, `S3_SECRET_KEY`, `S3_BUCKET` | File storage; the browser must reach the address |
| `ANTHROPIC_API_KEY`, `DAYORA_AI_MODEL` | Optional. Without a key, built-in rules answer |
| `VAPID_PUBLIC_KEY`, `VAPID_PRIVATE_KEY` | Optional keys for push messages; made automatically |
| `RATE_LIMIT_REQUESTS`, `LOGIN_ATTEMPTS`, `TRUSTED_PROXY`, ... | Limits against abuse |
| `DB_POOL_SIZE`, `DB_CONNECTION_TIMEOUT_MS` | Database connections and waiting time |
| `SPRING_PROFILES_ACTIVE` | `dev` (with API docs) or `prod` |

## Develop locally

The container also provides the database, cache, file storage and mail for apps run from your IDE / terminal:

```bash
docker compose up -d
docker compose exec dayora supervisorctl stop backend   # only your own backend should run the scheduled jobs

# backend (Java 21 + Maven) - http://localhost:8080
cd backend && mvn spring-boot:run

# frontend (Node 22) - http://localhost:5173, proxies /api to :8080
cd frontend && npm install && npm run dev
```

## Tests

```bash
cd backend && mvn verify      # unit tests (*Test) + integration tests (*IT) with Testcontainers - needs Docker
cd frontend && npm run lint && npm run typecheck && npm test && npm run build
```

In the browser, with the container running (demo data loaded):

```bash
cd frontend
npx playwright install chromium firefox webkit
npx playwright test -c e2e/playwright.config.ts     # phone, tablet and desktop, offline, main flows
npx playwright test -c e2e/browsers.config.ts       # three browsers
```

CI runs the same commands on every push ([ci.yml](.github/workflows/ci.yml)). Each feature branch also has its own
workflow that runs only that epic's tests (see `.github/workflows/eXX-*.yml`).

## Project structure

```text
backend/                     Spring Boot modular monolith
  src/main/java/com/dayora/
    common/                  errors, security, storage, cache, clock (E00)
    auth/                    E01
    finance/transaction/     E02     finance/budget/  E03     finance/recurring/ E04
    finance/savings/         E05     finance/shared/  E06     finance/report/    E07
    finance/smartentry/      E08     study/  E09-E14, planner E24     work/  E15-E16     personal/  E17
    calendar/                E18     notification/  E19     today/  E20     insight/  E21     cashflow/  E22
    analytics/               E23     timemoney/  E25     balance/  E26     assistant/, ai/  E27     sync/  E28
    account/                 E29     evaluation/, demo/  reports and demo data
  src/main/resources/db/migration/   V1 to V36; never change a file that was already used
frontend/                    React app
  src/app/                   shell: router, layout, feature registry
  src/components/ui/         design system components
  src/features/<feature>/    one folder per epic; registers itself through module.tsx
docs/                        see below
deploy/, scripts/            AWS templates, backup, restore, load test
```

Features never edit shared files: each backend module is its own package plus its own Flyway migration, and each
frontend feature registers routes, menu items and dashboard widgets from its own `module.tsx`.

## Documentation

| Topic | Document |
|-------|----------|
| For users | [User guide](docs/user-guide.md) |
| Architecture, tables, API | [Architecture](docs/diagrams/architecture.md), [ER model](docs/er-model.md), [API](docs/api/README.md), [API standards](docs/api-standards.md) |
| How each feature and formula works | [Sprint 2](docs/sprint2/README.md), [Sprint 3](docs/sprint3/README.md), [Sprint 4](docs/sprint4), [evaluation of the forecasts](docs/evaluation/ml-evaluation.md) |
| Run it: update, rollback, restore, problems | [Operations guide](docs/operations.md), [AWS](deploy/aws/README.md) |
| Privacy | [Privacy and data retention](docs/privacy.md) |
| Final audit | [Release decision](docs/audit/release-decision.md), [audit](docs/audit/audit-report.md), [security](docs/audit/security-report.md), [tests](docs/audit/testing-report.md), [requirements](docs/audit/requirements-matrix.md) |

## Branches

`main` <- `development` <- `feature/E##-...`. See [CONTRIBUTING.md](CONTRIBUTING.md).
