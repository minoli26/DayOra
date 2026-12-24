# DayOra

[![CI](https://github.com/minoli26/DayOra/actions/workflows/ci.yml/badge.svg)](https://github.com/minoli26/DayOra/actions/workflows/ci.yml)

**Smart Personal Life Management System** - manage your money, organise your time, balance your life.

DayOra is a responsive web app (installable PWA later in Sprint 3) for university students and young
professionals living away from home. It brings a budget manager, a study planner and a work/task manager
together and connects them through a Smart Life Balance Engine.

## Sprint 1 scope (this code)

| Epic | What works |
|------|------------|
| E00 Project setup | Mono-repo, Spring Boot 3 / Java 21 backend, React 18 + TS + Vite + Tailwind frontend, PostgreSQL + pgvector with Flyway, Redis cache, S3-compatible storage (SeaweedFS locally), Docker Compose, GitHub Actions, design system |
| E30 Analysis | User survey kit, refined user stories, use case / class / sequence / architecture diagrams |
| E01 Auth & profile | Register, JWT login + refresh rotation, logout, password reset by email, protected routes, onboarding wizard, profile & theme settings, per-user data isolation, ADMIN role |
| E02 Transactions | Expenses & income, default Sri Lankan category tree, custom categories, edit/delete, filtered history grouped by day, wallets & transfers, one-tap favourites, receipt photos |
| E03 Budgets | Weekly/monthly budgets, progress colours, 50/80/100% alerts (in-app), rollover, suggested budgets |
| E04 Recurring | Recurring payments & income, auto-generated bills, mark paid, due-date reminders, upcoming list + calendar |
| E05 Savings goals | Goals, contribute/withdraw, required per month, on-track status |
| E06 Shared expenses | Roommate groups with email invites, equal/amount/percent splits, balances, simplified debts, settle up |
| E07 Reports | Category donut, trend with budget line, month comparison, 7x24 heatmap, income vs expense + savings rate, PDF and CSV export |

## Tech stack

Follows the project proposal (Section 10). See [docs/tech-stack.md](docs/tech-stack.md) for where each technology
is used and which sprint introduces the rest.

| Layer | Technology |
|-------|------------|
| Frontend | React 18, TypeScript, Vite, Tailwind CSS, TanStack Query, Zustand, React Router, Recharts, FullCalendar |
| Backend | Java 21, Spring Boot 3.5, Spring Security + JWT (jjwt) + BCrypt, Spring Data JPA, Bean Validation, Spring Scheduler, Spring Cache |
| Data | PostgreSQL 16 + pgvector, Flyway, Redis, S3 (SeaweedFS in dev) |
| Analytics | Apache Commons Math (trend regression), OpenPDF (PDF reports) |
| Testing | JUnit 5, Mockito, Testcontainers, Vitest, React Testing Library |
| DevOps | Docker, Docker Compose, GitHub Actions, OpenAPI / Swagger UI |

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
    notification/            in-app notifications (E03, extended in E19)
    study, work, personal, calendar, insight, ai   later sprints
  src/main/resources/db/migration/   V1 baseline, V2 auth, V3 transactions ... V7 shared
frontend/                    React app
  src/app/                   shell: router, layout, feature registry
  src/components/ui/         design system components
  src/features/<feature>/    one folder per epic; registers itself through module.tsx
docs/                        ER model, API standards, design system, diagrams, requirements
```

Features never edit shared files: each backend module is its own package plus its own Flyway migration, and each
frontend feature registers routes, menu items and dashboard widgets from its own `module.tsx`.

## Branches

`main` <- `development` <- `feature/E##-...`. Merge order for Sprint 1:
E00 -> E30 -> E01 -> E02 -> E03 -> E04 -> E05 -> E06 -> E07. See [CONTRIBUTING.md](CONTRIBUTING.md).
