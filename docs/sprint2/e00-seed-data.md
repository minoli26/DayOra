# E00-11 Demo seed data

**Goal:** a believable student account with at least four months of history, so every screen and chart has
data to show during demos and the viva.

## How it works

- `DemoSeeder.reset()` deletes the demo user (all data cascades), registers it again, completes onboarding
  and runs every `SeedContributor` bean in `order()`.
- `SeedContext` carries the user id, today's date, the time zone, a seeded `Random` (same data on every run)
  and three **busy weeks** (9 and 3 weeks ago, 2 weeks ahead) that contributors use to make exam periods
  look busier.
- Contributors so far: finance 10, academic 20, assessments 30, progress 35, study 40, flashcards 45,
  work tasks 50, work time 55, personal 60.

## Running it

```bash
docker compose run --rm backend --demo-seed
```

Login: `demo@dayora.lk` / `Demo@2026`.

## Finance data (this epic)

- Daily breakfast, weekday bus fares and lunch, weekend outings, extra snacks, printing and rides in busy weeks.
- Allowance of Rs. 30,000 on the 1st, tutoring income on the 25th, electricity on the 10th.
- Recurring boarding fee (Rs. 12,000 on the 5th) and allowance.
- Budgets: overall Rs. 40,000, Food Rs. 16,000 with rollover, Transport Rs. 4,000, weekly Entertainment Rs. 2,500.
- Savings goal "Laptop fund" (Rs. 180,000) with two contributions.

## Also in this branch

- `WorkloadSource` interface (used by E16-05).
- Frontend registry `slots` and sidebar sections for Study, Work and Personal.

## Tests

- `SeedContextTest`: busy weeks and random helpers.
- `DemoSeedIT`: more than 300 transactions, history older than three months, budgets and goal exist, reset
  replaces the old user, and the demo user can log in.
