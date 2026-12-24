# DayOra API documentation (E30-07)

The REST API is documented with OpenAPI 3 (springdoc). With the container running (development profile
only; it is switched off in production):

- Interactive documentation: <http://localhost:8091/swagger-ui.html>
- Machine-readable specification: <http://localhost:8091/v3/api-docs>
- A copy of the specification is kept in [`openapi.json`](openapi.json); refresh it after API changes with
  `curl -s http://localhost:8091/v3/api-docs | python -m json.tool > docs/api/openapi.json`.

All endpoints except `/api/auth/**` and `/api/health` need `Authorization: Bearer <access token>` from
`POST /api/auth/login`. Errors follow the format in [`../api-standards.md`](../api-standards.md).

Every endpoint with its page, service and tables: [API matrix](../audit/api-matrix.md).

## Sprint 4 endpoints

| Epic | Endpoints |
|------|-----------|
| E12 Lecture notes and AI quiz | `POST /api/materials/{id}/index`, `GET /api/materials/indexes`, `POST /api/notes/search`, `POST /api/notes/ask`, `POST`/`GET /api/quizzes`, `GET /api/quizzes/overview`, `GET`/`DELETE /api/quizzes/{id}`, `POST /api/quizzes/{id}/attempts`, `GET /api/quiz-attempts[/{id}]`, `PUT /api/quiz-answers/{id}`, `GET /api/quizzes/weak-topics`, `GET /api/modules/{moduleId}/weak-topics` |
| E13 AI flashcards | `POST /api/decks/{id}/suggestions`, `POST /api/decks/{id}/cards/batch`, `GET /api/flashcards/reviews`, `POST /api/flashcards/review-session`; due reviews also in `GET /api/calendar` |
| E24 Study planner | `GET /api/planner`, `POST /api/planner/generate`, `POST /api/planner/replan`, `POST /api/planner/accept`, `PUT /api/planner/blocks/{id}`, `PUT /api/planner/blocks/{id}/lock`, `DELETE /api/planner/blocks/{id}`, `GET`/`PUT /api/planner/settings` |
| E25 Time & money | `GET /api/time-money`, `POST /api/time-money/reserve` |
| E26 Life balance | `GET /api/life-balance`, `PUT /api/life-balance/weights` |
| E27 Assistant | `GET /api/assistant`, `POST /api/assistant/chat`, `POST /api/assistant/chat/stream` (Server-Sent Events: `text`, `done`, `error`), `POST /api/assistant/actions/{id}/confirm`, `POST /api/assistant/actions/{id}/cancel`, `DELETE /api/assistant` |
