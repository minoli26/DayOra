# Tech stack vs. project proposal (section 10)

Every technology in the proposal, where it lives in the code, and the sprint that brings it in.

| Proposal component | Technology | Status | Where |
|--------------------|------------|--------|-------|
| Frontend | React 18 + TypeScript, Vite, Tailwind CSS | In use (S1) | `frontend/` |
| State and data | TanStack Query, Zustand | In use (S1) | `src/lib/queryClient.ts`, `src/stores/` |
| Calendar UI | FullCalendar (React) | In use (S1) | Bills calendar `features/recurring/pages/BillsPage.tsx`; unified calendar `features/calendar/` |
| Charts | Recharts | In use (S1) | Reports page `features/reports/` |
| PWA / offline | Workbox service worker, IndexedDB | In use (S3) | `src/features/offline/`, `vite.config.ts` |
| Backend | Java 21 + Spring Boot 3 | In use (S1) | `backend/` |
| Security | Spring Security + JWT (access + refresh), BCrypt | In use (S1) | `common/security`, `auth/` |
| Database | PostgreSQL + pgvector | In use (S1) | Flyway `db/migration`; `vector` extension used by the search in lecture notes `study/rag/index/ChunkStore` |
| Cache / jobs | Redis, Spring Scheduler | In use (S1) | `common/config/CacheConfig` (report cache), `finance/recurring/service/RecurringJobs` |
| AI integration | Spring AI + LLM API (Claude) | In use (S2) | `ai/llm/` for all features: expense entry, quizzes, flashcards, Ask my notes, assistant. On only when `ANTHROPIC_API_KEY` is set; without it built-in rules answer |
| ML / analytics | Smile or Tribuo, Apache Commons Math | In use (Commons Math S1, Tribuo S2) | Budget trend regression `finance/budget/service/BudgetSuggester`; E08-03 Tribuo naive Bayes category classifier `finance/smartentry/service/CategoryClassifier` |
| Document processing | Apache PDFBox / Tika, Tesseract OCR | In use (S2, S4) | E08-05 receipt OCR `finance/smartentry/ocr/TesseractCliOcrEngine` (Tesseract installed in the image); text of lecture files `study/rag/extract/TextExtractor`; type check of uploads `common/storage/FileTypes` |
| PDF export | OpenPDF | In use (S1) | `finance/report/ExportService` |
| Object storage | AWS S3 (SeaweedFS S3 API locally) | In use (S1) | `common/storage/StorageService` |
| Email | Spring Mail (Mailpit locally) | In use (S1) | Password reset `auth/service/AuthMailer` |
| Real-time | WebSocket (STOMP), Web Push API | In use (S3) | `notification/live/`, `notification/push/` |
| Testing | JUnit 5, Mockito, Testcontainers, Vitest, React Testing Library | In use (S1) | `backend/src/test`, `frontend/src/**/*.test.tsx` |
| Testing | Playwright (end-to-end, cross-browser) | In use (S3) | `frontend/e2e/` |
| DevOps | Docker, GitHub Actions | In use (S1) | `docker-compose.yml`, `.github/workflows/` |
| DevOps | AWS (ECS Fargate, RDS, S3) | Templates ready, not deployed | `deploy/aws/` |
| Documentation | OpenAPI / Swagger, Git + GitHub | In use (S1) | springdoc-openapi, `docs/` |

S1 to S4 is the sprint that brought it in.
