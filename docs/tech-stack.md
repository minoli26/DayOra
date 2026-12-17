# Tech stack vs. project proposal (section 10)

Every technology in the proposal, where it lives in the code, and the sprint that brings it in.

| Proposal component | Technology | Status | Where |
|--------------------|------------|--------|-------|
| Frontend | React 18 + TypeScript, Vite, Tailwind CSS | In use (S1) | `frontend/` |
| State and data | TanStack Query, Zustand | In use (S1) | `src/lib/queryClient.ts`, `src/stores/` |
| Calendar UI | FullCalendar (React) | In use (S1) | Bills calendar `features/recurring/pages/BillsPage.tsx`; unified calendar in S3 (E18) |
| Charts | Recharts | In use (S1) | Reports page `features/reports/` |
| PWA / offline | Workbox service worker, IndexedDB | Sprint 3 | E28 |
| Backend | Java 21 + Spring Boot 3 | In use (S1) | `backend/` |
| Security | Spring Security + JWT (access + refresh), BCrypt | In use (S1) | `common/security`, `auth/` |
| Database | PostgreSQL + pgvector | In use (S1) | Flyway `db/migration`; `vector` extension enabled in V1, used by RAG in S4 |
| Cache / jobs | Redis, Spring Scheduler | In use (S1) | `common/config/CacheConfig` (report cache), `finance/recurring/service/RecurringJobs` |
| AI integration | Spring AI + LLM API (Claude) | In use (S2); more in S4 | E08-02 fallback parser `finance/smartentry/ai/LlmExpenseParser` (`spring-ai-anthropic`, on only when `ANTHROPIC_API_KEY` is set); E12 RAG, E27 assistant in S4 |
| ML / analytics | Smile or Tribuo, Apache Commons Math | In use (Commons Math S1, Tribuo S2) | Budget trend regression `finance/budget/service/BudgetSuggester`; E08-03 Tribuo naive Bayes category classifier `finance/smartentry/service/CategoryClassifier` |
| Document processing | Apache PDFBox / Tika, Tesseract OCR | Tesseract in use (S2); PDFBox/Tika S4 | E08-05 receipt OCR `finance/smartentry/ocr/TesseractCliOcrEngine` (Tesseract installed in the backend image); E12-02 text extraction in S4 |
| PDF export | OpenPDF | In use (S1) | `finance/report/ExportService` |
| Object storage | AWS S3 (SeaweedFS S3 API locally) | In use (S1) | `common/storage/StorageService` |
| Email | Spring Mail (Mailpit locally) | In use (S1) | Password reset `auth/service/AuthMailer` |
| Real-time | WebSocket (STOMP), Web Push API | Sprint 3 | E19-05, E19-07 |
| Testing | JUnit 5, Mockito, Testcontainers, Vitest, React Testing Library | In use (S1) | `backend/src/test`, `frontend/src/**/*.test.tsx` |
| Testing | Playwright (end-to-end, cross-browser) | Sprint 3 / 4 | E29-07, E30-06 |
| DevOps | Docker, GitHub Actions | In use (S1) | `docker-compose.yml`, `.github/workflows/` |
| DevOps | AWS (EC2 / Elastic Beanstalk, RDS, S3) | Sprint 4 | E00-12 |
| Documentation | OpenAPI / Swagger, Git + GitHub | In use (S1) | springdoc-openapi, `docs/` |

Technologies are added in the sprint that first needs them, so the build never carries unused
dependencies (for example Spring AI needs an API key at start-up, so it is added together with the first AI
feature).
