# Contributing to DayOra

## Branching strategy

| Branch | Purpose |
|--------|---------|
| `main` | Released, demo-ready code. Protected - changes only through pull requests. |
| `development` | Integration branch for the current sprint. |
| `feature/E##-short-name` | One branch per epic, e.g. `feature/E02-transactions`. |
| `fix/short-name` | Bug fixes. |

Flow: create the feature branch from `development`, open a pull request back into `development`, merge
`development` into `main` at the end of each sprint review.

### Sprint 1 merge order

Each epic builds on the previous ones, so merge in this order:

1. `feature/E00-project-setup`
2. `feature/E30-analysis-docs`
3. `feature/E01-auth-profile`
4. `feature/E02-transactions`
5. `feature/E03-budgets`
6. `feature/E04-recurring-payments`
7. `feature/E05-savings-goals`
8. `feature/E06-shared-expenses`
9. `feature/E07-reports`

After a branch is merged, update the next branch from `development` (`git merge development`) so its CI runs
against the code it depends on. Epics only add new files, so these merges do not conflict.

## Commit messages

[Conventional Commits](https://www.conventionalcommits.org) with the backlog item id:

```text
feat(E02-01): record an expense with category and wallet
fix(E03-03): send each budget alert only once per period
test(E04-02): cover month-end due dates
docs(E30-02): add sequence diagram for login
chore(E00-07): cache Maven in CI
```

Types: `feat`, `fix`, `test`, `docs`, `refactor`, `chore`, `ci`, `perf`.

## Definition of Done (backlog section 2.6)

- [ ] All acceptance criteria met and demonstrated
- [ ] Merged through a reviewed pull request; CI is green
- [ ] Unit tests written (and integration tests for APIs); no failing tests
- [ ] API changes appear in OpenAPI (Swagger UI); database changes use a new Flyway migration
- [ ] UI works on mobile and desktop, in light and dark mode
- [ ] Data access is restricted to the logged-in user

## Code conventions

- Backend: one top-level package per module (`auth`, `finance.*`, ...). Modules use each other's **services** or
  Spring events, never each other's repositories. Every user-owned query filters by the current user id.
- Money is `BigDecimal` with 2 decimals; money logic is deterministic and unit-tested.
- Never edit a Flyway migration that has run - add a new `V{n}__description.sql`.
- Frontend: each feature lives in `src/features/<name>/` and plugs into the shell through `module.tsx`.
- No secrets in Git. Use `.env` (ignored) - see `.env.example`.
