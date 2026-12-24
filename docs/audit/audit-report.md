# Technical audit report

DayOra, final sprint. Audit finished on 24 December 2026 on branch `feature/E30-production-readiness`, compared with
`development` (`2f6fe2c`).

## Result

| Severity | Found | Fixed | Open |
|---|---|---|---|
| P0 critical | 0 | - | - |
| P1 high | 11 | 11 | 0 |
| P2 medium | 37 | 37 | 0 |
| P3 low | 8 | 7 | 1, left on purpose (F-23) |

One more suspicion (F-31) was tested and is not a defect. Smaller points that were not changed are listed in
[Known limitations](release-decision.md#known-limitations).

The basic structure is good: separate modules, exact amounts for money, tested formulas, and queries limited to the
logged-in user. Most defects came from three causes:

1. **Two things at the same moment:** double clicks, two tabs or two servers.
2. **Old data:** saved results that were not refreshed after a change.
3. **Differences between tests and the real app:** the AI answer (F-36) and Word files (F-38) worked in the tests only.

## How it was checked

- All 31 epics and 183 items were compared with the code ([requirements matrix](requirements-matrix.md)).
- Every endpoint was compared with the frontend calls ([API matrix](api-matrix.md)).
- The app ran as a separate copy with its own data; load, failures, backup, restore and rollback were tried there.
- For most fixes a test was written first. It failed on the old code and passes now. "Evidence" names the test or the
  check by hand.

Line numbers point to the fixed code.

## P1: high

### F-01 · Paying a bill twice at the same moment recorded two expenses

| | |
|---|---|
| Severity, backlog, module | P1 · E04-04 · Bills |
| Where | [RecurringService.java:396](../../backend/src/main/java/com/dayora/finance/recurring/service/RecurringService.java#L396) |
| Actual | Several "Mark paid" requests at once each created an expense. |
| Expected | One payment, one expense. |
| Root cause | The status was read and changed without locking the row. |
| Impact | Wrong balance, budgets and reports. |
| Solution | The bill row is locked while it is paid or skipped. |
| Status | Fixed |
| Evidence | [MoneyIntegrityIT.java:87](../../backend/src/test/java/com/dayora/finance/integrity/MoneyIntegrityIT.java#L87) `payingABillSeveralTimesAtOnceRecordsOneExpense` |

### F-02 · Deleting the expense of a paid bill left the bill "Paid"

| | |
|---|---|
| Severity, backlog, module | P1 · E04-04, E22-01 · Bills, safe to spend |
| Where | [RecurringService.java:224](../../backend/src/main/java/com/dayora/finance/recurring/service/RecurringService.java#L224), [TransactionService.java:84](../../backend/src/main/java/com/dayora/finance/transaction/service/TransactionService.java#L84) |
| Actual | The money came back to the wallet, but the bill stayed paid. |
| Expected | The bill is open again and is counted in safe to spend. |
| Root cause | The database only emptied the link to the transaction. |
| Impact | Safe to spend was too high by the whole bill. |
| Solution | An event inside the same transaction opens the bill again. Shopping items and group shares are handled in the same way. |
| Status | Fixed |
| Evidence | [MoneyIntegrityIT.java:138](../../backend/src/test/java/com/dayora/finance/integrity/MoneyIntegrityIT.java#L138) `deletingTheExpenseOfAPaidBillMakesTheBillUnpaidAgain` |

### F-03 · Two clicks at once recorded a purchase or a share twice

| | |
|---|---|
| Severity, backlog, module | P1 · E17-05, E06-02 · Shopping, shared expenses |
| Where | [ShoppingService.java:177](../../backend/src/main/java/com/dayora/personal/service/ShoppingService.java#L177), [SharedExpenseService.java:269](../../backend/src/main/java/com/dayora/finance/shared/service/SharedExpenseService.java#L269) |
| Actual | Parallel requests created two expenses. |
| Expected | Exactly one expense. |
| Root cause | Same as F-01. |
| Impact | Double expenses. |
| Solution | The rows are locked. |
| Status | Fixed |
| Evidence | [MoneyIntegrityIT.java:98](../../backend/src/test/java/com/dayora/finance/integrity/MoneyIntegrityIT.java#L98) `buyingAShoppingItemSeveralTimesAtOnceRecordsOneExpense`, `recordingMyShareSeveralTimesAtOnceRecordsOneExpense` |

### F-04 · Two open tabs could sign the user out everywhere

| | |
|---|---|
| Severity, backlog, module | P1 · E01-02 · Login |
| Where | [session.ts:17](../../frontend/src/features/auth/session.ts#L17), [AuthService.java:108](../../backend/src/main/java/com/dayora/auth/service/AuthService.java#L108) |
| Actual | The second tab used a refresh token that was already used, which looks like a stolen token. |
| Expected | All tabs stay logged in. |
| Root cause | Each tab kept its own copy of the session. |
| Impact | Users lost their session without a reason. |
| Solution | Tabs share one session and take turns; the server locks the token. The check for stolen tokens stays. |
| Status | Fixed |
| Evidence | [session.test.ts:25](../../frontend/src/features/auth/session.test.ts#L25) `uses the tokens another tab already fetched`, [SessionSecurityIT.java:156](../../backend/src/test/java/com/dayora/auth/SessionSecurityIT.java#L156) `aRefreshTokenUsedTwiceAtTheSameMomentNeverGivesTwoSessions` |

### F-05 · Logging out did not end the access token

| | |
|---|---|
| Severity, backlog, module | P1 · E01-03, E29-01 · Login |
| Where | [RevokedSessions.java:60](../../backend/src/main/java/com/dayora/common/security/RevokedSessions.java#L60), [SessionService.java:56](../../backend/src/main/java/com/dayora/auth/service/SessionService.java#L56) |
| Actual | After logout, a password change or account deletion the token still worked for up to 15 minutes, also on the live connection. |
| Expected | Access ends at once. |
| Root cause | The token had no link to a session. |
| Impact | A copied token stayed usable. |
| Solution | The token carries a session id that is checked against ended sessions; live connections are closed (V34). |
| Status | Fixed |
| Evidence | [SessionSecurityIT.java:68](../../backend/src/test/java/com/dayora/auth/SessionSecurityIT.java#L68) `loggingOutEndsTheAccessTokenAtOnceButOnlyOfThatSession`, `deletingTheAccountEndsItsAccessToken` |

### F-06 · The assistant could repeat an outdated answer

| | |
|---|---|
| Severity, backlog, module | P1 · E27-03 · Assistant |
| Where | [AssistantService.java:194](../../backend/src/main/java/com/dayora/assistant/service/AssistantService.java#L194) |
| Actual | A saved answer was reused for up to 24 hours after transactions, bills or tasks had changed. |
| Expected | Answers match the current data. |
| Root cause | The key of the saved answer ignored most of the data. |
| Impact | Wrong money advice. |
| Solution | The key now covers all data that the tools read. |
| Status | Fixed |
| Evidence | [AssistantAiIT.java:76](../../backend/src/test/java/com/dayora/assistant/AssistantAiIT.java#L76) `theSavedAnswerIsUsedOnlyWhileTheDataIsTheSame` |

### F-07 · Reports could be wrong for 10 minutes after a change

| | |
|---|---|
| Severity, backlog, module | P1 · E07-01 · Reports |
| Where | [ReportCacheEvictor.java:29](../../backend/src/main/java/com/dayora/finance/report/ReportCacheEvictor.java#L29) |
| Actual | A report read while an expense was being saved was kept without that expense. Every change also emptied the reports of all users. |
| Expected | Reports show saved changes at once. |
| Root cause | The cache was emptied before the change was saved, and for everybody. |
| Impact | Wrong totals. |
| Solution | Emptied after the change is saved, for that user only. |
| Status | Fixed |
| Evidence | [ReportCacheIT.java:47](../../backend/src/test/java/com/dayora/finance/report/ReportCacheIT.java#L47) `aReportReadWhileAnExpenseIsBeingSavedIsNotKept`, `anotherPersonsExpenseDoesNotEmptyMyCache` |

### F-36 · With an AI key the assistant never used the AI answer

| | |
|---|---|
| Severity, backlog, module | P1 · E27-01 · Assistant |
| Where | [AnthropicLlmGateway.java:151](../../backend/src/main/java/com/dayora/ai/llm/AnthropicLlmGateway.java#L151) |
| Actual | The first part of the reply is empty thinking text, and only that part was read. The built-in rules answered instead. |
| Expected | The AI answer is shown. |
| Root cause | Only the first part of the reply was read; tests used a simpler reply. |
| Impact | The paid AI had no effect. |
| Solution | All parts are read. |
| Status | Fixed |
| Evidence | [AssistantAiIT.java:65](../../backend/src/test/java/com/dayora/assistant/AssistantAiIT.java#L65) `theAnswerIsReadAlsoWhenTheModelThinksFirst` |

### F-38 · Word and PowerPoint files could never be read in the shipped app

| | |
|---|---|
| Severity, backlog, module | P1 · E12-02 · Lecture notes |
| Where | [pom.xml:35](../../backend/pom.xml#L35) |
| Actual | Every such file failed. The tests passed. |
| Expected | Text is read. |
| Root cause | A test library pulled another library back to an old version. |
| Impact | Quizzes and questions did not work for these files. |
| Solution | Version fixed. |
| Status | Fixed |
| Evidence | [TextExtractorTest.java:32](../../backend/src/test/java/com/dayora/study/rag/extract/TextExtractorTest.java#L32) `readsWordAndPowerPointFiles`, and by hand in the built image |

### F-47 · Outdated libraries with known weaknesses

| | |
|---|---|
| Severity, backlog, module | P1 · E29-01 · Libraries |
| Where | [pom.xml:10](../../backend/pom.xml#L10) |
| Actual | 143 warnings, 67 of them critical or high. |
| Expected | No usable weakness. |
| Root cause | No updates since the start. |
| Impact | Security risk. |
| Solution | Spring Boot 3.5.16 and newer single libraries: 21 left. |
| Status | Fixed |
| Evidence | See the [security report](security-report.md) |

### F-48 · No mail server in the AWS templates

| | |
|---|---|
| Severity, backlog, module | P1 (AWS) · E01-04, E00-12 · AWS |
| Where | [app.yml:21](../../deploy/aws/app.yml#L21) |
| Actual | Nobody could reset a password there. |
| Expected | Mails are sent. |
| Root cause | Forgotten in the template. |
| Impact | Locked-out users. |
| Solution | Mail settings and instructions added. |
| Status | Fixed |
| Evidence | Template check (cfn-lint); not deployed |


## P2: medium

### F-08 · Wrong input gave a server error (500)

| | |
|---|---|
| Severity, backlog, module | P2 · E00-06 · API |
| Where | [GlobalExceptionHandler.java:118](../../backend/src/main/java/com/dayora/common/api/GlobalExceptionHandler.java#L118) |
| Actual | Conflicts, a wrong content type and similar mistakes answered 500. |
| Expected | 400, 409 or 415 with a clear message. |
| Root cause | No handlers for these cases. |
| Impact | Unclear messages, false alarms. |
| Solution | Handlers added. |
| Status | Fixed |
| Evidence | [SessionSecurityIT.java:171](../../backend/src/test/java/com/dayora/auth/SessionSecurityIT.java#L171) `badRequestsAreNeverServerErrors` |

### F-09 · The login time showed which emails have an account

| | |
|---|---|
| Severity, backlog, module | P2 · E01-02 · Login |
| Where | [AuthService.java:97](../../backend/src/main/java/com/dayora/auth/service/AuthService.java#L97) |
| Actual | Unknown emails were answered much faster. |
| Expected | Same time for both. |
| Root cause | The password check was skipped for unknown emails. |
| Impact | Accounts could be guessed. |
| Solution | A password check always runs. |
| Status | Fixed |
| Evidence | [SessionSecurityIT.java:164](../../backend/src/test/java/com/dayora/auth/SessionSecurityIT.java#L164) `anUnknownEmailTakesAsLongAsAWrongPassword` |

### F-10 · Older reset links worked after a reset

| | |
|---|---|
| Severity, backlog, module | P2 · E01-04 · Password reset |
| Where | [AuthService.java:159](../../backend/src/main/java/com/dayora/auth/service/AuthService.java#L159) |
| Actual | Another open link could change the password again. |
| Expected | A reset ends all links. |
| Root cause | Only the used link was closed. |
| Impact | An old mail could take over the account. |
| Solution | All links and sessions of the user end. |
| Status | Fixed |
| Evidence | [SessionSecurityIT.java:115](../../backend/src/test/java/com/dayora/auth/SessionSecurityIT.java#L115) `resettingThePasswordEndsEverySessionAndEveryOtherLink` |

### F-11 · Two withdrawals at once could overdraw a goal

| | |
|---|---|
| Severity, backlog, module | P2 · E05-02 · Savings |
| Where | [SavingsService.java:121](../../backend/src/main/java/com/dayora/finance/savings/service/SavingsService.java#L121) |
| Actual | The goal went below zero. |
| Expected | The second one is refused. |
| Root cause | No row lock. |
| Impact | Wrong savings and safe to spend. |
| Solution | The goal is locked. |
| Status | Fixed |
| Evidence | [MoneyIntegrityIT.java:123](../../backend/src/test/java/com/dayora/finance/integrity/MoneyIntegrityIT.java#L123) `withdrawalsAtTheSameMomentCannotOverdrawAGoal` |

### F-12 · A percent split of a tiny amount gave a negative share

| | |
|---|---|
| Severity, backlog, module | P2 · E06-02 · Shared expenses |
| Where | [SplitMath.java:61](../../backend/src/main/java/com/dayora/finance/shared/service/SplitMath.java#L61) |
| Actual | The last person got the rounding difference, which could be below zero. |
| Expected | Shares are never negative and add up to the total. |
| Root cause | Rounding was corrected on one person. |
| Impact | Wrong debts. |
| Solution | Leftover cents are shared out. |
| Status | Fixed |
| Evidence | [SplitMathTest.java:51](../../backend/src/test/java/com/dayora/finance/shared/service/SplitMathTest.java#L51) `percentSplitOfATinyAmountNeverGivesANegativeShare` |

### F-13 · Editing a recurring payment created a second bill for a paid month

| | |
|---|---|
| Severity, backlog, module | P2 · E04-01, E21-04 · Bills |
| Where | [RecurringService.java:117](../../backend/src/main/java/com/dayora/finance/recurring/service/RecurringService.java#L117), [Recurrence.java:49](../../backend/src/main/java/com/dayora/finance/recurring/service/Recurrence.java#L49) |
| Actual | A new due day asked for the same month again, and reserved money was dropped. |
| Expected | One bill per period; reservations stay. |
| Root cause | Bills were compared by date. |
| Impact | Double payment. |
| Solution | Bills are compared by period and changed instead of replaced. |
| Status | Fixed |
| Evidence | [MoneyIntegrityIT.java:157](../../backend/src/test/java/com/dayora/finance/integrity/MoneyIntegrityIT.java#L157) `movingTheDueDayAfterPayingDoesNotAskForTheSameMonthAgain`, `changingTheAmountKeepsMoneyReservedForTheBill` |

### F-14 · The planner said "did not fit" although short gaps were free

| | |
|---|---|
| Severity, backlog, module | P2 · E24-02 · Study planner |
| Where | [GreedyScheduler.java:50](../../backend/src/main/java/com/dayora/study/planner/engine/GreedyScheduler.java#L50) |
| Actual | Only full study blocks were tried. |
| Expected | Short free gaps are used first. |
| Root cause | One fixed block length. |
| Impact | False warnings before deadlines. |
| Solution | Shorter blocks down to 30 minutes. |
| Status | Fixed |
| Evidence | [GreedySchedulerTest.java:117](../../backend/src/test/java/com/dayora/study/planner/engine/GreedySchedulerTest.java#L117) `usesShortGapsBeforeSayingThatWorkDoesNotFit` |

### F-15 · Paying the rent once gave a budget score of 0 for that week

| | |
|---|---|
| Severity, backlog, module | P2 · E26-01 · Life balance |
| Where | [BalanceInputs.java:70](../../backend/src/main/java/com/dayora/balance/service/BalanceInputs.java#L70) |
| Actual | A monthly budget was divided by days. |
| Expected | A monthly budget is judged by the month. |
| Root cause | The limit was split evenly. |
| Impact | Misleading score. |
| Solution | Spending since the start of the month is compared with the whole limit. |
| Status | Fixed |
| Evidence | [LifeBalanceIT.java:64](../../backend/src/test/java/com/dayora/balance/LifeBalanceIT.java#L64) `aMonthlyBudgetIsJudgedByTheMonth` |

### F-16 · Two Confirm buttons for one expense

| | |
|---|---|
| Severity, backlog, module | P2 · E27-03 · Assistant |
| Where | [AssistantService.java:172](../../backend/src/main/java/com/dayora/assistant/service/AssistantService.java#L172) |
| Actual | When the AI failed after a proposal, the built-in rules proposed it again. |
| Expected | One proposal. |
| Root cause | Proposals were kept. |
| Impact | A user could record the expense twice. |
| Solution | Proposals are cleared first. |
| Status | Fixed |
| Evidence | [AssistantAiIT.java:98](../../backend/src/test/java/com/dayora/assistant/AssistantAiIT.java#L98) `aFailureAfterAProposalLeavesOneProposal` |

### F-17 · Missing requirement: answers did not appear while they are written

| | |
|---|---|
| Severity, backlog, module | P2 · E27-02 · Assistant |
| Where | [AnswerStream.java:27](../../backend/src/main/java/com/dayora/assistant/web/AnswerStream.java#L27), [sse.ts](../../frontend/src/lib/sse.ts) |
| Actual | The whole answer came at the end. |
| Expected | "Streaming responses" (E27-02). |
| Root cause | Never built. |
| Impact | Backlog item not met. |
| Solution | New streaming endpoint; the old one stays as a fallback. |
| Status | Fixed |
| Evidence | [AssistantAiIT.java:112](../../backend/src/test/java/com/dayora/assistant/AssistantAiIT.java#L112) `theAnswerArrivesInParts`; also checked through the web server |

### F-18 · An error on one page blanked the whole app

| | |
|---|---|
| Severity, backlog, module | P2 · E00-03 · App shell |
| Where | [ErrorBoundary.tsx](../../frontend/src/components/ui/ErrorBoundary.tsx) |
| Actual | White screen. |
| Expected | A message with "Try again"; the menu stays. |
| Root cause | No error boundary. |
| Impact | The app looked broken. |
| Solution | One boundary per page and per card. |
| Status | Fixed |
| Evidence | [ErrorBoundary.test.tsx:18](../../frontend/src/components/ui/ErrorBoundary.test.tsx#L18) `shows a message for a broken page and keeps the menu` |

### F-19 · All pages were loaded at the start

| | |
|---|---|
| Severity, backlog, module | P2 · E29-05 · App shell |
| Where | [lazyPage.tsx](../../frontend/src/app/lazyPage.tsx) |
| Actual | One file of 748 kB. |
| Expected | Only what is needed. |
| Root cause | No code splitting. |
| Impact | Slow first start on phones. |
| Solution | Pages load when opened: 308 kB at the start. |
| Status | Fixed |
| Evidence | Build output, see the [performance report](performance-report.md) |

### F-20 · Some pages showed old data without the live connection

| | |
|---|---|
| Severity, backlog, module | P2 · E20-01 · All pages |
| Where | [queryClient.ts:8](../../frontend/src/lib/queryClient.ts#L8) |
| Actual | For example, Today after a savings payment. |
| Expected | Every page is up to date after a change. |
| Root cause | Each feature refreshed only its own lists. |
| Impact | Contradicting numbers. |
| Solution | One shared list of combined views is refreshed after each change. |
| Status | Fixed |
| Evidence | [queryClient.test.ts:7](../../frontend/src/lib/queryClient.test.ts#L7) `marks every combined view as out of date` |

### F-21 · Files were deleted before the change was saved

| | |
|---|---|
| Severity, backlog, module | P2 · E00-10 · Files |
| Where | [DeletedFiles.java:15](../../backend/src/main/java/com/dayora/common/storage/DeletedFiles.java#L15) |
| Actual | If saving failed, the entry stayed without its file. |
| Expected | File and entry stay together. |
| Root cause | Deletion ran inside the transaction. |
| Impact | Lost lecture notes. |
| Solution | Files are deleted after saving, with repeats (V35). |
| Status | Fixed |
| Evidence | [StoredFilesIT.java:129](../../backend/src/test/java/com/dayora/common/storage/StoredFilesIT.java#L129) `aRolledBackDeleteKeepsTheFile` |

### F-22 · The file type sent by the browser was trusted

| | |
|---|---|
| Severity, backlog, module | P2 · E29-01 · Files |
| Where | [FileTypes.java:21](../../backend/src/main/java/com/dayora/common/storage/FileTypes.java#L21) |
| Actual | A program named as a PDF was accepted. |
| Expected | The content decides. |
| Root cause | No check of the content. |
| Impact | Unsafe files in storage. |
| Solution | The real type, size and folder are checked. |
| Status | Fixed |
| Evidence | [StoredFilesIT.java:75](../../backend/src/test/java/com/dayora/common/storage/StoredFilesIT.java#L75) `theContentDecidesNotTheClaimedType` |

### F-24 · Errors could not be traced, no metrics

| | |
|---|---|
| Severity, backlog, module | P2 · E00-06 · Operations |
| Where | [RequestIdFilter.java:22](../../backend/src/main/java/com/dayora/common/web/RequestIdFilter.java#L22), [application.yml:77](../../backend/src/main/resources/application.yml#L77) |
| Actual | Logs had no request number. |
| Expected | Every answer and log line has one; metrics for admins. |
| Root cause | Not built. |
| Impact | Slow error search. |
| Solution | Request id, metrics for admins only, JSON logs on AWS. |
| Status | Fixed |
| Evidence | [OperationsIT.java:37](../../backend/src/test/java/com/dayora/common/OperationsIT.java#L37) `everyAnswerHasARequestId`, `metricsAreForAdministrators` |

### F-25 · The image used the "latest" version of two programs

| | |
|---|---|
| Severity, backlog, module | P2 · E00-12 · Docker |
| Where | [Dockerfile:23](../../Dockerfile#L23) |
| Actual | Two builds could differ. |
| Expected | Repeatable builds. |
| Root cause | No fixed version. |
| Impact | Sudden failures. |
| Solution | Versions pinned. |
| Status | Fixed |
| Evidence | Image built and tested |

### F-27 · Reading expenses with AI avoided the daily limit

| | |
|---|---|
| Severity, backlog, module | P2 · E08-02, E27-05 · Smart entry |
| Where | [LlmExpenseParser.java:52](../../backend/src/main/java/com/dayora/finance/smartentry/ai/LlmExpenseParser.java#L52) |
| Actual | It had its own connection without a limit or time limit. |
| Expected | One limit for all AI features. |
| Root cause | Older code from sprint 2. |
| Impact | Uncontrolled cost. |
| Solution | It uses the shared AI gateway. |
| Status | Fixed |
| Evidence | [AiFeaturesIT.java:39](../../backend/src/test/java/com/dayora/ai/AiFeaturesIT.java#L39) `readingAnExpenseCountsAndLeavesTheDatabaseFree` |

### F-28 · Reset mails and password guesses were not limited enough

| | |
|---|---|
| Severity, backlog, module | P2 · E01-04, E29-02 · Login |
| Where | [AuthService.java:137](../../backend/src/main/java/com/dayora/auth/service/AuthService.java#L137) |
| Actual | One person could be flooded with mails; the current password could be guessed on the settings page. |
| Expected | Both limited. |
| Root cause | Only the login was limited. |
| Impact | Abuse. |
| Solution | Limits per person. |
| Status | Fixed |
| Evidence | [SessionSecurityIT.java:139](../../backend/src/test/java/com/dayora/auth/SessionSecurityIT.java#L139) `onePersonCannotBeFloodedWithResetEmails`, `guessingTheCurrentPasswordIsLimited` |

### F-29 · React Router had known weaknesses

| | |
|---|---|
| Severity, backlog, module | P2 · E29-01 · Libraries |
| Where | [package.json:31](../../frontend/package.json#L31) |
| Actual | 2 warnings in the shipped app. |
| Expected | 0. |
| Root cause | Old version. |
| Impact | Security risk. |
| Solution | Updated to version 7. |
| Status | Fixed |
| Evidence | `npm audit --omit=dev`: 0 |

### F-30 · AI and receipt reading kept a database connection for up to a minute

| | |
|---|---|
| Severity, backlog, module | P2 · E08-05, E12-04 · AI, receipts |
| Where | [SmartEntryService.java:115](../../backend/src/main/java/com/dayora/finance/smartentry/service/SmartEntryService.java#L115) |
| Actual | Ten slow requests stopped the whole app. |
| Expected | Connections are free while waiting. |
| Root cause | The wait was inside a transaction. |
| Impact | Outage under load. |
| Solution | The wait happens outside the transaction. |
| Status | Fixed |
| Evidence | [AiFeaturesIT.java:39](../../backend/src/test/java/com/dayora/ai/AiFeaturesIT.java#L39) `readingAnExpenseCountsAndLeavesTheDatabaseFree` |

### F-32 · Text in a lecture file could act as an instruction to the AI

| | |
|---|---|
| Severity, backlog, module | P2 · E12-07, E12-04 · Ask my notes, quizzes |
| Where | [Untrusted.java:9](../../backend/src/main/java/com/dayora/ai/llm/Untrusted.java#L9), [NotesAnswerer.java:101](../../backend/src/main/java/com/dayora/study/rag/ask/NotesAnswerer.java#L101) |
| Actual | Sources were not separated from the task; an invented source number was accepted. |
| Expected | Files are only data; sources exist. |
| Root cause | No marking. |
| Impact | Manipulated answers. |
| Solution | Sources are marked as data; answers with unknown sources are refused. |
| Status | Fixed |
| Evidence | [NotesAnswererTest.java:85](../../backend/src/test/java/com/dayora/study/rag/ask/NotesAnswererTest.java#L85) `textOfAFileCanNotPretendToBeAnInstruction` |

### F-35 · A busy server logged the user out

| | |
|---|---|
| Severity, backlog, module | P2 · E01-02 · Login |
| Where | [session.ts:31](../../frontend/src/features/auth/session.ts#L31) |
| Actual | "Too many requests" was handled like a wrong token. |
| Expected | The user stays logged in. |
| Root cause | Every error ended the session. |
| Impact | Lost work. |
| Solution | Only a clear "no" ends the session. |
| Status | Fixed |
| Evidence | [session.test.ts:40](../../frontend/src/features/auth/session.test.ts#L40) `stays logged in when the server is busy` |

### F-37 · Files of deleted modules stayed in storage

| | |
|---|---|
| Severity, backlog, module | P2 · E12-01, E29-03 · Files |
| Where | [V35__stored_file_cleanup.sql](../../backend/src/main/resources/db/migration/V35__stored_file_cleanup.sql) |
| Actual | Lecture files and card pictures were never deleted. |
| Expected | They are deleted with the module. |
| Root cause | The database deleted the rows directly. |
| Impact | Personal data kept without a reason. |
| Solution | The database notes such files and a job deletes them. |
| Status | Fixed |
| Evidence | [StoredFilesIT.java:100](../../backend/src/test/java/com/dayora/common/storage/StoredFilesIT.java#L100) `deletingAModuleOrSemesterRemovesItsFiles` |

### F-39 · The web server gave up before the AI

| | |
|---|---|
| Severity, backlog, module | P2 · E27-01 · Web server |
| Where | [nginx.conf:57](../../frontend/nginx.conf#L57) |
| Actual | It waited 60 s, the AI up to 180 s. |
| Expected | The server waits longer than the AI may take. |
| Root cause | The limits did not match. |
| Impact | Errors although an answer was coming. |
| Solution | AI 90 s in total, web server 120 s. |
| Status | Fixed |
| Evidence | [LlmGatewayTest.java:33](../../backend/src/test/java/com/dayora/ai/llm/LlmGatewayTest.java#L33) `allAttemptsTogetherStayWithinTheTimeLimit` |

### F-40 · When the file storage was down, the message was only "error 500"

| | |
|---|---|
| Severity, backlog, module | P2 · E00-10 · Files |
| Where | [GlobalExceptionHandler.java:136](../../backend/src/main/java/com/dayora/common/api/GlobalExceptionHandler.java#L136) |
| Actual | No time limit and no clear message. |
| Expected | 503 with a clear message; the rest works. |
| Root cause | Not handled. |
| Impact | Hanging pages. |
| Solution | Time limits and a message. |
| Status | Fixed |
| Evidence | [StoredFilesIT.java:122](../../backend/src/test/java/com/dayora/common/storage/StoredFilesIT.java#L122) `storageThatIsDownIsSaidPlainly`, and with storage switched off |

### F-41 · With two servers a reminder could be sent twice

| | |
|---|---|
| Severity, backlog, module | P2 · E19-02 · Reminders |
| Where | [MeetingRepository.java:22](../../backend/src/main/java/com/dayora/work/time/repository/MeetingRepository.java#L22) |
| Actual | Both servers found the same meeting or to-do. |
| Expected | One reminder. |
| Root cause | No lock between servers. |
| Impact | Double messages on AWS. |
| Solution | A server skips rows that another one is working on. |
| Status | Fixed |
| Evidence | [OperationsIT.java:60](../../backend/src/test/java/com/dayora/common/OperationsIT.java#L60) `twoServersSendAReminderOnce` |

### F-43 · The demo reset failed after shared bills were used

| | |
|---|---|
| Severity, backlog, module | P2 · E00-11 · Demo data |
| Where | [DemoSeeder.java:55](../../backend/src/main/java/com/dayora/demo/DemoSeeder.java#L55) |
| Actual | Database error. |
| Expected | The reset always works. |
| Root cause | The account was deleted in another way than normal accounts. |
| Impact | No demo possible. |
| Solution | It uses the normal account deletion. |
| Status | Fixed |
| Evidence | [DemoSeedIT.java:70](../../backend/src/test/java/com/dayora/demo/DemoSeedIT.java#L70) `resetsAfterSharedBillsWereUsed` |

### F-44 · The API documentation showed wrong fields

| | |
|---|---|
| Severity, backlog, module | P2 · E30-10 · API documentation |
| Where | [OpenApiConfig.java:34](../../backend/src/main/java/com/dayora/common/config/OpenApiConfig.java#L34) |
| Actual | Classes with the same short name replaced each other. |
| Expected | Right fields for each endpoint. |
| Root cause | Default naming. |
| Impact | Developers were misled. |
| Solution | Full names; 219 differences became 5 harmless ones. |
| Status | Fixed |
| Evidence | [API matrix](api-matrix.md) |

### F-45 · A deleted assignment kept its study blocks

| | |
|---|---|
| Severity, backlog, module | P2 · E24-04, E10-01 · Study planner |
| Where | [PlannerService.java:558](../../backend/src/main/java/com/dayora/study/planner/service/PlannerService.java#L558) |
| Actual | Blocks stayed in the plan and calendar. |
| Expected | They disappear. |
| Root cause | The planner was not told. |
| Impact | Wrong calendar. |
| Solution | An event removes the blocks. |
| Status | Fixed |
| Evidence | [PlannerIT.java:200](../../backend/src/test/java/com/dayora/study/planner/PlannerIT.java#L200) `deletingTheAssignmentRemovesItsPlanAndSessions` |

### F-49 · The document promised file versions, the template did not switch them on

| | |
|---|---|
| Severity, backlog, module | P2 · E29-04 · AWS |
| Where | [app.yml:101](../../deploy/aws/app.yml#L101) |
| Actual | Deleted files could not be brought back. |
| Expected | 30 days. |
| Root cause | Text and template differed. |
| Impact | Possible data loss. |
| Solution | Switched on. |
| Status | Fixed |
| Evidence | Template check; not deployed |

### F-50 · Much text had too little contrast

| | |
|---|---|
| Severity, backlog, module | P2 · E29-06 · Design |
| Where | [tint.ts:7](../../frontend/src/lib/tint.ts#L7) |
| Actual | 716 of 9,030 texts were below WCAG AA, mostly on coloured cards and in dark mode. |
| Expected | 4.5 : 1. |
| Root cause | Only the base colours were tested. |
| Impact | Hard to read. |
| Solution | Colours adjusted, same design. 18 of 8,882 are left: overlaps that the tool measures wrongly. |
| Status | Fixed |
| Evidence | Measurement of every page in both themes |

### F-51 · The dark mode button was forgotten after a refresh

| | |
|---|---|
| Severity, backlog, module | P2 · E01-07 · Design |
| Where | [AppLayout.tsx:102](../../frontend/src/app/AppLayout.tsx#L102) |
| Actual | The profile setting replaced it. |
| Expected | The choice stays. |
| Root cause | It was saved only in the browser. |
| Impact | Annoying. |
| Solution | It is saved in the profile too. |
| Status | Fixed |
| Evidence | Test "the light/dark button also saves the choice in the profile" |

### F-52 · Without Redis each page took 4 to 10 seconds

| | |
|---|---|
| Severity, backlog, module | P2 · E00-09 · Outages |
| Where | [CacheConfig.java:49](../../backend/src/main/java/com/dayora/common/config/CacheConfig.java#L49) |
| Actual | Every request waited for Redis, and for 30 s after its return. |
| Expected | The app works without the cache. |
| Root cause | No quick failure. |
| Impact | Unusable app. |
| Solution | Fails at once and reconnects within 2 s: 0.02 to 0.5 s. |
| Status | Fixed |
| Evidence | [OutageTest.java:68](../../backend/src/test/java/com/dayora/common/api/OutageTest.java#L68) `redisAwayFailsAtOnce`, and with Redis switched off |

### F-53 · Without the database a request waited 30 s and then said "500"

| | |
|---|---|
| Severity, backlog, module | P2 · E00-06 · Outages |
| Where | [GlobalExceptionHandler.java:144](../../backend/src/main/java/com/dayora/common/api/GlobalExceptionHandler.java#L144) |
| Actual | No useful message. |
| Expected | A quick, clear message. |
| Root cause | Default time limit. |
| Impact | Users did not know what to do. |
| Solution | 503 with a message after 5 s; recovers by itself. |
| Status | Fixed |
| Evidence | [OutageTest.java:57](../../backend/src/test/java/com/dayora/common/api/OutageTest.java#L57) `databaseAwayIsA503WithoutDetails`, and with the database switched off |

### F-54 · Deleting a large account took 6.8 seconds

| | |
|---|---|
| Severity, backlog, module | P2 · E29-05 · Database |
| Where | [V36__transaction_reference_indexes.sql](../../backend/src/main/resources/db/migration/V36__transaction_reference_indexes.sql) |
| Actual | Each deleted transaction searched whole tables. |
| Expected | Quick. |
| Root cause | Missing indexes on links to transactions. |
| Impact | Slow with real data. |
| Solution | Four indexes: 0.21 s. |
| Status | Fixed |
| Evidence | [OperationsIT.java:79](../../backend/src/test/java/com/dayora/common/OperationsIT.java#L79) `referencesToTransactionsAndWalletsAreIndexed` |

### F-56 · Today could miss the routines when it was opened twice at once on a new day

| | |
|---|---|
| Severity, backlog, module | P2 · E17-04, E20-01 · Routines, Today |
| Where | [RoutineInstanceRepository.java:24](../../backend/src/main/java/com/dayora/personal/repository/RoutineInstanceRepository.java#L24), [RoutineService.java:130](../../backend/src/main/java/com/dayora/personal/service/RoutineService.java#L130) |
| Actual | Both requests created the routine of the day; the second failed, and its page had no routines until it was refreshed. |
| Expected | Every page shows the routines. |
| Root cause | The day was created without protection against a second request. |
| Impact | Looks like lost routines; found in the server log of the last browser test. |
| Solution | The database creates the day only once, and both requests read it. |
| Status | Fixed |
| Evidence | [PersonalIT.java:111](../../backend/src/test/java/com/dayora/personal/PersonalIT.java#L111) `openingTodaySeveralTimesAtOnceShowsTheRoutineEveryTime` |


## P3: low

### F-23 · One database query per budget

| | |
|---|---|
| Severity, backlog, module | P3 · E03-02 · Budgets |
| Where | [BudgetService.java:96](../../backend/src/main/java/com/dayora/finance/budget/service/BudgetService.java#L96) |
| Actual | Several small queries. |
| Expected | - |
| Root cause | - |
| Impact | None measured. |
| Solution | Not changed: the list takes 22 ms, so a change has no benefit. |
| Status | Not changed |
| Evidence | Measurement in the performance report |

### F-26 · Searching for "50%" or "_" matched everything

| | |
|---|---|
| Severity, backlog, module | P3 · E02-05 · Transactions |
| Where | [TransactionService.java:226](../../backend/src/main/java/com/dayora/finance/transaction/service/TransactionService.java#L226) |
| Actual | Special characters were read as wildcards. |
| Expected | They are normal text. |
| Root cause | No escaping. |
| Impact | Confusing results. |
| Solution | Characters are escaped. |
| Status | Fixed |
| Evidence | [MoneyIntegrityIT.java:192](../../backend/src/test/java/com/dayora/finance/integrity/MoneyIntegrityIT.java#L192) `searchFindsNotesWithPercentAndUnderscore` |

### F-33 · Old login records were never deleted

| | |
|---|---|
| Severity, backlog, module | P3 · E01-02 · Login |
| Where | [RefreshTokenRepository.java:35](../../backend/src/main/java/com/dayora/auth/repository/RefreshTokenRepository.java#L35) |
| Actual | The table grew forever. |
| Expected | Old records are removed. |
| Root cause | No clean-up. |
| Impact | Slow growth. |
| Solution | Daily clean-up. |
| Status | Fixed |
| Evidence | Session tests |

### F-34 · After reserving money the goals page stayed old

| | |
|---|---|
| Severity, backlog, module | P3 · E25-06 · Time and money |
| Where | [HeavyWeekBanner.tsx:13](../../frontend/src/features/time-money/components/HeavyWeekBanner.tsx#L13) |
| Actual | Wrong names were refreshed. |
| Expected | Page is up to date. |
| Root cause | Typing mistake in names. |
| Impact | Confusing. |
| Solution | Right names. |
| Status | Fixed |
| Evidence | Page tests |

### F-42 · Waiting for the AI could slow down other work

| | |
|---|---|
| Severity, backlog, module | P3 · E27-01 · AI |
| Where | [AnthropicLlmGateway.java:39](../../backend/src/main/java/com/dayora/ai/llm/AnthropicLlmGateway.java#L39) |
| Actual | AI calls used the small thread pool that the whole program shares. |
| Expected | Own threads. |
| Root cause | Default setting. |
| Impact | Slower app during AI answers. |
| Solution | Own light threads. |
| Status | Fixed |
| Evidence | AI tests |

### F-46 · No button to delete a semester or an exam topic

| | |
|---|---|
| Severity, backlog, module | P3 · E09-01, E10-04 · Study |
| Where | [SemesterModal.tsx:18](../../frontend/src/features/study/components/SemesterModal.tsx#L18), [ExamCard.tsx:18](../../frontend/src/features/assessments/components/ExamCard.tsx#L18) |
| Actual | The server could do it, the page could not. Some buttons appeared only under a mouse. |
| Expected | Buttons that also work on a phone. |
| Root cause | Forgotten. |
| Impact | Mistakes could not be corrected. |
| Solution | Buttons with a clear question. |
| Status | Fixed |
| Evidence | Tests "says what is lost and deletes only after confirming", "removes a topic" |

### F-55 · The assistant wrote dates like 2027-01-01

| | |
|---|---|
| Severity, backlog, module | P3 · E27-03 · Assistant |
| Where | [AssistantToolbox.java:42](../../backend/src/main/java/com/dayora/assistant/tools/AssistantToolbox.java#L42) |
| Actual | Technical format. |
| Expected | "1 Jan 2027". |
| Root cause | Default format. |
| Impact | Less clear. |
| Solution | Date format changed. |
| Status | Fixed |
| Evidence | Backend test run |

### F-57 · The log showed an error when somebody closed a page while it was loading

| | |
|---|---|
| Severity, backlog, module | P3 · E00-06 · Operations |
| Where | [GlobalExceptionHandler.java:158](../../backend/src/main/java/com/dayora/common/api/GlobalExceptionHandler.java#L158) |
| Actual | "Unexpected error" with a long text. |
| Expected | No error. |
| Root cause | The case was not separated from real errors. |
| Impact | False alarms in monitoring. |
| Solution | Such cases are ignored. |
| Status | Fixed |
| Evidence | [OutageTest.java:51](../../backend/src/test/java/com/dayora/common/api/OutageTest.java#L51) `aBrowserThatLeftIsNotAnError` |


## Checked, no defect

### F-31 · Suspicion: many notes of other users could hide my own

| | |
|---|---|
| Severity, backlog, module | - · E12-07 · Ask my notes |
| Where | [RagIT.java:84](../../backend/src/test/java/com/dayora/study/rag/RagIT.java#L84) |
| Actual | Not confirmed with 4,000 foreign text parts. |
| Expected | - |
| Root cause | - |
| Impact | None. |
| Solution | No change; the test stays. |
| Status | Not a defect |
| Evidence | [RagIT.java:84](../../backend/src/test/java/com/dayora/study/rag/RagIT.java#L84) `notesOfOthersDoNotHideMine` |
