# Architecture (E30-02)

Layered client-server architecture with a modular-monolith backend (proposal section 9).

```mermaid
flowchart TB
    subgraph Client [Presentation - React 18 + TypeScript]
        shell[App shell: router, layout, feature registry]
        features[Feature modules: auth, transactions, budgets, recurring, savings, shared, reports]
        state[TanStack Query cache + Zustand session]
        shell --> features --> state
    end

    subgraph Edge [Delivery]
        nginx[nginx: static files + /api reverse proxy]
    end

    subgraph API [API layer - Spring Boot 3, Java 21]
        sec[Spring Security: BearerTokenFilter + JWT, CORS, security headers]
        rest[REST controllers + Bean Validation + GlobalExceptionHandler]
        docs[OpenAPI / Swagger UI]
    end

    subgraph Business [Business layer - one package per module]
        auth[auth]
        fin[finance: transaction, budget, recurring, savings, shared, report]
        notif[notification]
        later[study, work, personal, calendar, insight, planner, balance, assistant, ai]
        events((Spring application events))
        jobs[Spring Scheduler jobs]
        fin --> events --> notif
        jobs --> fin
    end

    subgraph Data [Data layer]
        pg[(PostgreSQL 16 + pgvector, Flyway)]
        redis[(Redis cache)]
        s3[(S3 / SeaweedFS files)]
        mail[SMTP - Mailpit in dev]
    end

    Client -->|HTTPS JSON| nginx --> sec --> rest --> Business
    Client -->|presigned PUT/GET| s3
    Business --> pg
    Business --> redis
    Business --> s3
    auth --> mail
```

## Deployment (local and CI)

```mermaid
flowchart LR
    dev[Developer] -->|git push| gh[GitHub]
    gh --> ci[GitHub Actions: backend verify, frontend lint/test/build, docker build]
    subgraph compose [one container: dayora]
        fe[nginx + web app :3000] --> be[backend :8080]
        be --> db[(postgres :5432)]
        be --> rd[(redis :6379)]
        be --> mn[(seaweedfs :9000)]
        be --> mp[mailpit :8025]
    end
```

AWS (ECS Fargate, RDS, ElastiCache, S3) is described in [deploy/aws/README.md](../../deploy/aws/README.md). The
templates are ready but have not been deployed yet.

## Module rules

- Modules call each other through services (e.g. `TransactionQueries`, `UserDirectory`) or events, never through
  another module's repositories.
- Money logic lives in small pure classes (`BudgetMath`, `BudgetSuggester`, `Recurrence`, `GoalMath`,
  `SplitMath`) that are unit-tested without Spring.
- Frontend features register themselves through `src/features/<name>/module.tsx`, so adding a feature never edits
  the shell.
