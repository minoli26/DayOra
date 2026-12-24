# Refactoring report

The audit changed the structure only where a defect had its cause there. The modules, the database design and the
technology of the proposal stayed the same.

## What became simpler

| Before | Now | Benefit |
|---|---|---|
| Each feature refreshed its own list of pages after a change | One list, `COMBINED_KEYS` in [queryClient.ts](../../frontend/src/lib/queryClient.ts) | No forgotten page (F-20, F-34) |
| Two different connections to the AI, one without limits | One: `LlmGateway` | One place for limits, time-outs and usage (F-27) |
| Sessions were handled in three classes | [SessionService](../../backend/src/main/java/com/dayora/auth/service/SessionService.java) | Logout, password change and deletion end sessions in the same way (F-05) |
| Files were deleted by each feature | The database notes files that nobody uses; [DeletedFiles](../../backend/src/main/java/com/dayora/common/storage/DeletedFiles.java) deletes them | No forgotten file (F-21, F-37) |
| Checks of uploaded lecture files existed twice | One method, `requireNewUpload` | One rule for new and replaced files |
| The demo reset had its own way to delete an account | It uses the normal account deletion | One way to delete (F-43) |
| Marking of foreign text for the AI was different in each feature | [Untrusted](../../backend/src/main/java/com/dayora/ai/llm/Untrusted.java) | Same protection everywhere (F-32) |
| Budget progress for the life balance was calculated a second time | `BudgetService.usageOn` | Both pages show the same numbers (F-15) |
| The assistant service talked to the AI itself | [AssistantModel](../../backend/src/main/java/com/dayora/assistant/service/AssistantModel.java) does this, the service keeps the conversation | Two clear tasks |
| Text colours on coloured cards were chosen in each file | [tint.ts](../../frontend/src/lib/tint.ts) | Readable text everywhere (F-50) |

## Object-oriented design and patterns

The code already used suitable patterns. They were kept, and no pattern was added only to have one.

| Pattern | Where |
|---|---|
| Strategy | Insight rules: each rule is a class behind the interface `InsightRule`. A new rule needs no change in the engine |
| Observer (events) | Changes of transactions, tasks and calendar items inform other modules. New: `TransactionDeletingEvent` and `StudyItemDeletingEvent` run inside the same transaction, so both sides are saved or none |
| Adapter | `LlmGateway`, `OcrEngine`, `StorageService`, `EmbeddingModel` hide outside services |
| Facade | `CashFlowService` and `TodayService` combine several modules |
| Repository and Specification | Spring Data repositories, transaction filters |
| Decorator | `GuardedLlmGateway` adds limits and a cache around the AI connection |

**SOLID in short:** formulas are classes without a database (single responsibility, easy to test); new rules are added
without changing old ones (open/closed); services depend on interfaces for outside services (dependency inversion).
Modules use each other's services, not the repositories.

## Not changed, with reason

| Observation | Reason |
|---|---|
| `PlannerService`, `RecurringService` and `CalendarService` are long | They work and are tested. Splitting them just before a release brings more risk than benefit |
| A few frontend functions and endpoints are not used ([list](api-matrix.md#endpoints-without-a-screen)) | They belong to backlog items or cost nothing |
| Some queries run once per budget or goal | Measured: 22 ms, no benefit (F-23) |
