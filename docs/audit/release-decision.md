# Release decision

DayOra, end of the final sprint, 24 December 2026. Branch `feature/E30-production-readiness`.

## Decision: CONDITIONAL GO

**DayOra is ready for a demonstration and for a small test group on one server.** It may go live for the public only
after these conditions are met:

| # | Condition | Who | Rough effort for the team |
|---|---|---|---|
| 1 | Merge the branch and let GitHub Actions pass, including Firefox and Safari | Team | Some hours |
| 2 | Install it on AWS with a domain, HTTPS and mail (SES), then test registration, password reset, upload and backup there | Team, costs about 60 to 80 USD a month | 1 to 2 days, plus waiting for AWS |
| 3 | Test the assistant, quizzes and expense entry with a real AI key, or go live without a key (built-in answers) | Team | Half a day |
| 4 | Test on a real Android phone and an iPhone: install, push message, offline expense, voice | Team | Half a day |
| 5 | Usability test with 5 people and the survey (E30-07, E30-01) | Team | 2 to 3 days |

Conditions 1 to 3 are technical. Condition 5 is needed to complete the backlog; the project owner can decide to go live
before it.

## Release gates of the brief

| Gate | Met? |
|---|---|
| No open P0 or P1 | Yes |
| Core requirements meet their criteria | Yes, except the items that need people, AWS or devices ([matrix](requirements-matrix.md)) |
| Frontend and backend fit together | Yes ([API matrix](api-matrix.md)) |
| Money calculations checked independently | Yes: tests with amounts calculated by hand, and `JourneyIT` |
| User data is separated; login and rights | Yes |
| Create, read, change, delete | Yes |
| Database updates | Yes: empty database and existing data |
| Tests and builds | Yes locally; GitHub open |
| Main journeys from start to end | Yes in Chrome |
| Security risks solved or accepted | Solved or listed in the [security report](security-report.md); the project owner must accept the list |
| Backup, restore, going back | Yes locally; not on AWS |
| Production settings checked | Templates only |
| Documents | Yes |
| Limits written down | Yes, below |

## Readiness by area

| Area | Rating | Evidence |
|---|---|---|
| Functional completeness | Good | 183 items: 167 verified, 8 with a stand-in AI, 5 partly, 3 blocked, 0 missing |
| Frontend quality | Good | 251 tests, no lint or type errors, error messages per page |
| Backend quality | Good | 445 tests, clear modules |
| API integration | Good | 319 endpoints, no wrong call |
| Database integrity | Good | Exact amounts, foreign keys, 36 versions tested |
| Architecture | Good | Modular monolith as proposed; a few long services |
| Code quality | Good | See the [refactoring report](refactoring-report.md) |
| Security | Good, not tested from outside | [Security report](security-report.md) |
| Performance | Good; slow in the first minute after a start | [Performance report](performance-report.md) |
| Reliability | Good on one server | Outages, restart and parallel requests tested |
| UI/UX | Good; not tested with real users | 45 pages checked |
| Accessibility | Good | WCAG AA contrast, keyboard, labels; no test with screen-reader users |
| Testing | Good | 89 % of the backend lines; [testing report](testing-report.md) |
| AI and ML correctness | Limited | The daily forecast is better than simple averages; the weekly model is not always ([evaluation](../evaluation/ml-evaluation.md)). Real AI answers not tested |
| Deployment readiness | Limited | Docker tested; AWS never installed |
| Documentation | Good | Guides for users, operation, privacy, API and tables |

## Known limitations

**For users**

- **Shared bills:** if you pay a bill for the group, only your own share leaves your wallet (rule of the backlog). Until
  the others pay you back, your balance and safe to spend look higher than your real money. The group page now says so.
- A changed amount of an expense that belongs to a bill does not change the bill.
- Without an AI key the assistant, quizzes and notes use simpler built-in rules.
- Accuracy of reading receipts was not measured with real receipts.

**For the operator**

- `backup.sh` saves the database, not the uploaded files.
- A file that was uploaded but never attached to an entry stays in the storage.
- With several servers, live messages reach only users on the same server. Reports can be up to 10 minutes old if Redis
  fails just during a change.
- If an account is deleted while its insights are being calculated, the log shows a harmless database error.
- Making the bills of all users runs in one step; with very many users it should be split.
- The list of users for admins has no pages.
- Without a certificate the AWS template offers HTTP only. Do not use it like that.

## Remaining tasks

| Task | Importance | Rough effort for the team | Blocks the release? |
|---|---|---|---|
| Conditions 1 to 5 above | High | see above | Yes |
| Plan the change to Spring Boot 4 | High | 1 to 2 weeks | No, but soon: 3.5 gets no more free updates |
| Dependabot in GitHub | Medium | 1 hour | No |
| Backup of the uploaded files | Medium | 1 day | No on AWS (file versions), yes for a server of your own |
| Alarms on AWS ([suggestions](../operations.md#is-everything-running)) | Medium | 1 day | No |
| Narrow the rights of the AWS role | Medium | 1 day | Before real use |
| Collect ratings of insights (E30-09) and repeat the evaluation with real data | Medium | runs by itself for some weeks | No |
| Exact tracking of money lent in groups | Low, changes a rule | 1 week | No |
| Screens for the unused functions, or remove them | Low | 1 to 2 days | No |

## Changed files

48 new and 187 changed files, none removed. A file that belongs to several groups is listed once. For separate
commits, use the groups in this order; the last state is what was tested.

### Money and data

Bills, purchases, shares and goals are safe against parallel requests and deleted payments; reports are always current (F-01 to F-03, F-07, F-11 to F-13, F-26, F-54, F-56).

- **New (5)**
  - `backend tests …/finance/integrity`: MoneyIntegrityIT.java
  - `backend tests …/finance/report`: ReportCacheIT.java
  - `backend …/common/cache`: UserCacheVersions.java
  - `backend …/finance/transaction/event`: TransactionDeletingEvent.java
  - `backend/src/main/resources/db/migration`: V36__transaction_reference_indexes.sql
- **Changed (24)**
  - `backend tests …/finance/shared/service`: SplitMathTest.java
  - `backend tests …/finance/transaction`: TransactionIT.java
  - `backend tests …/personal`: PersonalIT.java
  - `backend …/cashflow`: CashFlowCache.java, CashFlowService.java
  - `backend …/finance/recurring/repository`: BillInstanceRepository.java
  - `backend …/finance/recurring/service`: Recurrence.java, RecurringService.java
  - `backend …/finance/report`: ReportCacheEvictor.java, ReportService.java
  - `backend …/finance/savings/repository`: SavingsGoalRepository.java
  - `backend …/finance/savings/service`: SavingsService.java
  - `backend …/finance/shared/repository`: SharedExpenseShareRepository.java
  - `backend …/finance/shared/service`: SharedExpenseService.java, SplitMath.java
  - `backend …/finance/transaction/domain`: Category.java
  - `backend …/finance/transaction/service`: TransactionService.java
  - `backend …/personal/repository`: PersonalTaskRepository.java, RoutineInstanceRepository.java, ShoppingItemRepository.java
  - `backend …/personal/service`: RoutineService.java, ShoppingService.java
  - `frontend …/features/personal`: module.tsx
  - `frontend …/features/personal/pages`: ListPage.tsx

### Login and security

Sessions end at once, tabs share a session, limits, clear errors, user isolation (F-04, F-05, F-08 to F-10, F-28, F-33, F-35, F-52, F-53, F-57).

- **New (10)**
  - `backend tests …/auth`: SessionSecurityIT.java
  - `backend tests …/common/api`: OutageTest.java
  - `backend tests …/common/security`: IsolationBodies.java, IsolationIT.java
  - `backend …/auth/service`: SessionService.java
  - `backend …/common/security`: RevokedSessions.java, SessionsRevoked.java
  - `backend …/notification/live`: LiveSessions.java
  - `backend/src/main/resources/db/migration`: V34__sessions.sql
  - `frontend …/features/auth`: session.test.ts
- **Changed (21)**
  - `backend tests …/auth/service`: JwtServiceTest.java
  - `backend tests …/common/security/limit`: RateLimitTest.java
  - `backend tests …/notification/live`: LiveUpdatesIT.java
  - `backend …/account`: AccountService.java
  - `backend …/auth/domain`: RefreshToken.java
  - `backend …/auth/repository`: PasswordResetTokenRepository.java, RefreshTokenRepository.java
  - `backend …/auth/service`: AuthMailer.java, AuthService.java, JwtService.java, ProfileService.java
  - `backend …/auth/web`: MeController.java
  - `backend …/common/api`: GlobalExceptionHandler.java
  - `backend …/common/config`: CacheConfig.java
  - `backend …/common/security`: AuthPrincipal.java, SecurityConfig.java
  - `backend …/notification/live`: StompAuthInterceptor.java, WebSocketConfig.java
  - `frontend …/features/auth`: AuthSessionProvider.tsx, session.ts
  - `frontend …/lib`: api.ts

### Files and operations

File types, deletion after saving, request ids, metrics, reminders with two servers, library updates, AWS mail, Docker (F-21, F-22, F-24, F-25, F-29, F-37, F-38, F-40, F-41, F-43, F-44, F-47 to F-49).

- **New (8)**
  - `backend tests …/common`: OperationsIT.java
  - `backend tests …/common/storage`: StoredFilesIT.java
  - `backend tests …/support`: FakeS3.java, OfficeFiles.java
  - `backend …/common/storage`: DeletedFiles.java, FileTypes.java
  - `backend …/common/web`: RequestIdFilter.java
  - `backend/src/main/resources/db/migration`: V35__stored_file_cleanup.sql
- **Changed (24)**
  - `.`: .env.example, Dockerfile, docker-compose.yml
  - `.github/workflows`: e00-cloud-deployment.yml
  - `backend`: pom.xml
  - `backend tests …/common`: PlatformIT.java
  - `backend tests …/demo`: DemoSeedIT.java
  - `backend tests …/study/material`: MaterialIT.java
  - `backend tests …/study/rag/extract`: TextExtractorTest.java
  - `backend …/common/config`: OpenApiConfig.java
  - `backend …/common/storage`: StorageConfig.java, StorageService.java
  - `backend …/demo`: DemoSeeder.java
  - `backend …/study/flashcard/service`: FlashcardService.java
  - `backend …/study/material/service`: MaterialService.java
  - `backend …/work/time/repository`: MeetingRepository.java
  - `backend/src/main/resources`: application-prod.yml, application-test.yml, application.yml
  - `deploy/aws`: README.md, app.yml
  - `frontend`: nginx.conf, package-lock.json, package.json

### Smart features

AI answers are used, streamed, limited and protected; planner and life balance rules (F-06, F-14 to F-17, F-27, F-30, F-32, F-36, F-39, F-42, F-45, F-55).

- **New (8)**
  - `backend tests …/ai`: AiFeaturesIT.java
  - `backend tests …/assistant`: AssistantAiIT.java
  - `backend tests …/support`: FakeClaude.java
  - `backend …/ai/llm`: Untrusted.java
  - `backend …/assistant/service`: AssistantModel.java
  - `backend …/assistant/web`: AnswerStream.java
  - `backend …/study/assessment/event`: StudyItemDeletingEvent.java
  - `frontend …/lib`: sse.ts
- **Changed (37)**
  - `backend tests …/ai/llm`: LlmGatewayTest.java
  - `backend tests …/balance`: LifeBalanceIT.java
  - `backend tests …/finance/smartentry`: SmartEntryIT.java
  - `backend tests …/finance/smartentry/ai`: LlmExpenseParserTest.java
  - `backend tests …/study/planner`: PlannerIT.java
  - `backend tests …/study/planner/engine`: GreedySchedulerTest.java
  - `backend tests …/study/rag`: RagIT.java
  - `backend tests …/study/rag/ask`: NotesAnswererTest.java
  - `backend …/ai/llm`: AiUsage.java, AnthropicLlmGateway.java
  - `backend …/assistant/service`: AssistantService.java
  - `backend …/assistant/tools`: AssistantToolbox.java, UserTools.java
  - `backend …/assistant/web`: AssistantController.java
  - `backend …/balance/math`: BalanceScore.java, WeekInputs.java
  - `backend …/balance/service`: BalanceInputs.java
  - `backend …/finance/budget/service`: BudgetService.java
  - `backend …/finance/smartentry/ai`: LlmExpenseParser.java
  - `backend …/finance/smartentry/service`: SmartEntryService.java
  - `backend …/study/assessment/service`: AssessmentService.java
  - `backend …/study/planner/engine`: GreedyScheduler.java
  - `backend …/study/planner/repository`: PlanBlockRepository.java
  - `backend …/study/planner/service`: PlannerService.java
  - `backend …/study/rag/ask`: NotesAnswerer.java
  - `backend …/study/rag/quiz/service`: AiQuizWriter.java, QuizService.java, ShortAnswerMarker.java
  - `docs/sprint4`: e27-ai-assistant.md
  - `frontend …/features/assistant`: api.ts, assistant.test.tsx, module.tsx
  - `frontend …/features/assistant/pages`: AssistantPage.tsx
  - `frontend …/features/life-balance`: api.ts, module.tsx
  - `frontend …/features/life-balance/components`: BalanceHero.tsx, HistoryChart.tsx

### Pages

Loading on demand, error messages, refreshed data, readable colours, delete buttons, note for the payer of a shared bill (F-18 to F-20, F-34, F-46, F-50, F-51).

- **New (5)**
  - `frontend …/app`: lazyPage.tsx
  - `frontend …/components/ui`: ErrorBoundary.test.tsx, ErrorBoundary.tsx
  - `frontend …/lib`: queryClient.test.ts, tint.ts
- **Changed (71)**
  - `frontend …/app`: AppLayout.tsx, areas.test.tsx, areas.ts, router.tsx
  - `frontend …/components/ui`: index.ts
  - `frontend …/features/account`: module.tsx
  - `frontend …/features/assessments`: assessments.test.tsx, module.tsx
  - `frontend …/features/assessments/components`: AssignmentCard.tsx, ExamCard.tsx
  - `frontend …/features/auth`: module.tsx
  - `frontend …/features/auth/components`: AuthLayout.tsx
  - `frontend …/features/auth/pages`: OnboardingPage.tsx, SettingsPage.tsx
  - `frontend …/features/budgets`: module.tsx
  - `frontend …/features/calendar`: module.tsx
  - `frontend …/features/flashcards`: module.tsx
  - `frontend …/features/flashcards/components`: DeckGrid.tsx, ReviewHero.tsx
  - `frontend …/features/flashcards/pages`: ReviewPage.tsx
  - `frontend …/features/insights`: module.tsx
  - `frontend …/features/materials`: module.tsx
  - `frontend …/features/notifications`: module.tsx
  - `frontend …/features/notifications/components`: NotificationBell.tsx
  - `frontend …/features/notifications/pages`: ClockPage.tsx
  - `frontend …/features/offline`: module.tsx
  - `frontend …/features/planner`: module.tsx
  - `frontend …/features/planner/components`: AddBlockModal.tsx, PlanHero.tsx, PriorityList.tsx, SettingsCard.tsx, WeekPreview.tsx
  - `frontend …/features/progress`: module.tsx
  - `frontend …/features/progress/components`: ModuleProgressCard.tsx
  - `frontend …/features/quizzes`: module.tsx
  - `frontend …/features/quizzes/pages`: QuizResultPage.tsx, QuizzesPage.tsx
  - `frontend …/features/recurring`: module.tsx
  - `frontend …/features/reports`: module.tsx
  - `frontend …/features/safe-to-spend`: module.tsx
  - `frontend …/features/savings`: module.tsx
  - `frontend …/features/shared`: module.tsx, shared.test.tsx
  - `frontend …/features/shared/pages`: GroupDetailPage.tsx
  - `frontend …/features/smart-entry`: module.tsx
  - `frontend …/features/study`: module.tsx, study.test.tsx
  - `frontend …/features/study-sessions`: module.tsx
  - `frontend …/features/study-sessions/components`: StudyLists.tsx
  - `frontend …/features/study/components`: SemesterModal.tsx
  - `frontend …/features/study/pages`: ModuleDetailPage.tsx, ModulesPage.tsx, TimetablePage.tsx
  - `frontend …/features/study/widgets`: TodayClassesWidget.tsx
  - `frontend …/features/time-money`: module.tsx
  - `frontend …/features/time-money/components`: HeavyWeekBanner.tsx, SpendingShifts.tsx, SummaryHero.tsx
  - `frontend …/features/today/widgets`: TimelineWidget.tsx
  - `frontend …/features/transactions`: module.tsx
  - `frontend …/features/transactions/components`: QuickAdd.tsx
  - `frontend …/features/transactions/pages`: TransactionsPage.tsx
  - `frontend …/features/work`: module.tsx
  - `frontend …/features/work-time`: module.tsx
  - `frontend …/features/work-time/pages`: WorkloadPage.tsx
  - `frontend …/features/work/components`: TaskViews.tsx
  - `frontend …/lib`: queryClient.ts
  - `frontend …/pages`: AreaPage.tsx, DashboardPage.tsx
  - `frontend/src`: App.tsx, index.css

### Tests over several modules

Personas and helpers for parallel requests.

- **New (2)**
  - `backend tests …`: JourneyIT.java
  - `backend tests …/support`: Parallel.java

### Documents

README, guides, formulas, API, ER model and these reports.

- **New (10)**
  - `docs`: operations.md, privacy.md
  - `docs/audit`: api-matrix.md, audit-report.md, performance-report.md, refactoring-report.md, release-decision.md, requirements-matrix.md, security-report.md, testing-report.md
- **Changed (10)**
  - `.`: README.md
  - `docs`: er-model.md, tech-stack.md
  - `docs/api`: README.md, openapi.json
  - `docs/diagrams`: architecture.md, class-diagram.md
  - `docs/evaluation`: ml-evaluation.md
  - `docs/sprint3`: e29-security-quality.md
  - `docs/sprint4`: e25-time-money-correlation.md
