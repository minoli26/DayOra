# E30 Analysis, testing and documentation

Branch `feature/E30-testing-documentation` · builds on all Sprint 4 epics (E12–E27).

| Item | What was done |
|------|---------------|
| E30-01 Integration tests | Each epic has its own Testcontainers tests (PostgreSQL + pgvector, Redis): `RagIT`/quiz tests (E12), flashcard tests (E13), `PlannerIT` (E24), `TimeMoneyIT` (E25), `LifeBalanceIT` (E26), `AssistantIT` (E27). New: `Sprint4FlowIT`, one flow across features: an assignment is planned and accepted (E24), the coming days get busier (E25), the assistant lists the deadline (E27) and Today shows the plan. |
| E30-02 Frontend tests | Vitest + Testing Library for every Sprint 4 page (`quizzes`, `flashcards`, `planner`, `time-money`, `life-balance`, `assistant`), with mocked API calls that must use the real `/api/...` paths. |
| E30-03 End-to-end tests | Playwright project `sprint4` (`frontend/e2e/sprint4.spec.ts`) against the Docker stack with demo data: make a study plan, time & money chart, life balance weights, ask the assistant, quizzes and Ask my notes. The Sprint 4 pages were added to the page list of the responsive and offline tests. |
| E30-04 Usability testing (SUS) | Protocol with seven tasks, consent, the ten SUS questions and the scoring script `scripts/sus-score.mjs` (per participant, mean, SD, 95% CI, adjective grade). See `docs/evaluation/usability-testing.md`. **The sessions have not been run yet**; no results are claimed. |
| E30-05 ML and forecast evaluation | `--evaluate` runner (`com.dayora.evaluation`): rolling-origin backtest of the daily spending forecast against two naive baselines, precision / recall / false-positive rate of the unusual-expense rule with injected anomalies, and the hold-out MAE of the busyness → spending model. Report on the demo data: `docs/evaluation/ml-evaluation.md`. |
| E30-06 Insight usefulness | The same report counts, per insight type, how many were shown, rated, rated useful, acted on and dismissed (all users, counts only). The SUS sessions add two open questions about the most and least useful suggestion. |
| E30-07 User guide and API documentation | `docs/user-guide.md`; `docs/api/README.md` with the Sprint 4 endpoints and `docs/api/openapi.json` exported from springdoc. |

**Run:** `docker compose run --rm backend --evaluate` (report for the demo account, read-only);
`npm run e2e -- --project=sprint4` (frontend folder, stack and demo data running);
`node scripts/sus-score.mjs docs/evaluation/sus-responses.csv`.

**CI:** `.github/workflows/e30-testing-documentation.yml` runs the integration and evaluation tests, the SUS self-test,
the Sprint 4 browser journeys on the Docker stack and uploads the evaluation report as an artifact.
