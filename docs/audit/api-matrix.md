# API integration matrix

All 319 documented REST endpoints and the frontend code that calls them. The table is generated from the OpenAPI
description of the running backend and from the TypeScript sources, so it shows what the code does, not what was planned.

| Result | Count |
|---|---|
| Endpoints | 319 |
| Connected to the app | 301 |
| Not used by a screen | 18 |
| Frontend calls to an endpoint that does not exist | 0 |
| Wrong method, path or required parameter | 0 |

The assistant also streams its answers with `POST /api/assistant/chat/stream` (Server-Sent Events), and live updates
arrive over the WebSocket `/ws` (STOMP, only `/user/queue/...`).

## Field check

The first comparison of request and response fields gave **219 differences**. Almost all had one cause: classes with the
same short name overwrote each other in the OpenAPI document, so it showed the wrong fields (F-44, fixed). **5 harmless
ones remain:** two notification settings send a label and a description that the server ignores, one transaction type list
in smart entry allows `TRANSFER` although the server never returns it, and two project calls build their path from a
variable.

## Security of the endpoints

- **Public:** `/api/auth/**` and `/api/health`, plus the health checks. The API documentation is switched off in the
  production profile.
- **Admin role only:** `/api/admin/**` and `/actuator/**` (except health).
- **All others need a login.** The user always comes from the token, never from the request. Another user's item gives
  404. [IsolationIT](../../backend/src/test/java/com/dayora/common/security/IsolationIT.java) calls the endpoints without
  a login and with another user's ids.

## Endpoints without a screen

None of these is broken. They were kept because the backlog, administration or later work needs them; removing them is a
team decision.

| Endpoint | Why |
|---|---|
| `DELETE /api/files` | Backend only: as above |
| `GET /api/files/download-url` | Backend only: as above |
| `POST /api/files/presign-upload` | Backend only: general upload (E00-10); receipts and lecture files use their own endpoints |
| `GET /api/admin/users` | Backend only: administration, admin role only |
| `GET /api/goals/{id}` | Backend only: the page uses the list |
| `GET /api/assignments/{id}` | Backend only: the page uses the list |
| `GET /api/assignments/{id}/history` | Backend only: status history for reports; no screen yet |
| `PUT /api/materials/{id}` | Function exists, no screen uses it |
| `POST /api/notes/search` | Backend only: search without an answer; the page uses Ask my notes |
| `GET /api/modules/{moduleId}/weak-topics` | Backend only: the screens use the same data with a module filter on the quiz endpoint |
| `GET /api/quiz-attempts` | Function exists, no screen uses it |
| `GET /api/flashcards/due-count` | Function exists, no screen uses it |
| `GET /api/tasks/{id}` | Function exists, no screen uses it |
| `PUT /api/shopping-items/{id}` | Function exists, no screen uses it |
| `GET /api/calendar/alternatives` | Backend only: the conflict message already contains the alternatives |
| `DELETE /api/reminders/{id}` | Backend only: no screen deletes a single reminder yet |
| `POST /api/bill-reservations/{billId}` | Backend only: the insight card reserves money through its action endpoint |
| `GET /api/planner/settings` | Backend only: the planner page gets its settings with the plan |

## All endpoints

The services, repositories and tables are listed per controller, because its endpoints share them. A `?` marks an optional
parameter; `-` means none.

### E00 · [HealthController](../../backend/src/main/java/com/dayora/common/web/HealthController.java)

Services: AppClock  
Repositories: -  
Tables: -

| Endpoint | Parameters | Request | Response | Frontend function | Used in | Result |
|---|---|---|---|---|---|---|
| `GET /api/health` | - | - | object | ping | OfflineProvider | Connected |

### E00 · [StorageController](../../backend/src/main/java/com/dayora/common/storage/StorageController.java)

Services: StorageService  
Repositories: -  
Tables: -

| Endpoint | Parameters | Request | Response | Frontend function | Used in | Result |
|---|---|---|---|---|---|---|
| `DELETE /api/files` | key | - | - | - | - | Backend only: as above |
| `GET /api/files/download-url` | key | - | object | - | - | Backend only: as above |
| `POST /api/files/presign-upload` | - | StorageController.PresignUploadRequest | StorageService.PresignedUpload | - | - | Backend only: general upload (E00-10); receipts and lecture files use their own endpoints |

### E01 · [AuthController](../../backend/src/main/java/com/dayora/auth/web/AuthController.java)

Services: AuthService, LoginGuard  
Repositories: UserRepository, UserProfileRepository, RefreshTokenRepository, PasswordResetTokenRepository  
Tables: users, user_profiles, refresh_tokens, password_reset_tokens

| Endpoint | Parameters | Request | Response | Frontend function | Used in | Result |
|---|---|---|---|---|---|---|
| `POST /api/auth/forgot-password` | - | AuthDtos.ForgotPasswordRequest | - | authApi.forgotPassword | PasswordPages | Connected |
| `POST /api/auth/login` | - | AuthDtos.LoginRequest | AuthDtos.TokenResponse | authApi.login | LoginPage | Connected |
| `POST /api/auth/logout` | - | AuthDtos.RefreshRequest | - | authApi.logout | session | Connected |
| `POST /api/auth/refresh` | - | AuthDtos.RefreshRequest | AuthDtos.TokenResponse | authApi.refresh | session | Connected |
| `POST /api/auth/register` | - | AuthDtos.RegisterRequest | AuthDtos.TokenResponse | authApi.register | RegisterPage | Connected |
| `POST /api/auth/reset-password` | - | AuthDtos.ResetPasswordRequest | - | authApi.resetPassword | PasswordPages | Connected |

### E01 · [MeController](../../backend/src/main/java/com/dayora/auth/web/MeController.java)

Services: ProfileService, LoginGuard  
Repositories: UserRepository, UserProfileRepository  
Tables: users, user_profiles

| Endpoint | Parameters | Request | Response | Frontend function | Used in | Result |
|---|---|---|---|---|---|---|
| `GET /api/admin/users` | - | - | AuthDtos.AdminUserDto[] | - | - | Backend only: administration, admin role only |
| `GET /api/me` | - | - | AuthDtos.UserDto | authApi.me | OnboardingGuard, SettingsPage | Connected |
| `PUT /api/me/onboarding` | - | AuthDtos.OnboardingRequest | AuthDtos.UserDto | authApi.completeOnboarding | OnboardingPage | Connected |
| `PUT /api/me/password` | - | AuthDtos.ChangePasswordRequest | - | authApi.changePassword | SettingsPage | Connected |
| `PUT /api/me/profile` | - | AuthDtos.UpdateProfileRequest | AuthDtos.UserDto | ThemeToggle.toggle, AreaPage.switchOn.user, authApi.updateProfile | SettingsPage | Connected |

### E01 · [WorkTimeController](../../backend/src/main/java/com/dayora/work/time/web/WorkTimeController.java)

Services: ScheduleService, TimeService, WorkloadService  
Repositories: MeetingRepository, WorkShiftRepository, TimeEntryRepository, WorkloadSettingsRepository  
Tables: meetings, work_shifts, time_entries, workload_settings

| Endpoint | Parameters | Request | Response | Frontend function | Used in | Result |
|---|---|---|---|---|---|---|
| `GET /api/meetings` | from, to | - | ScheduleService.MeetingDto[] | workTimeApi.meetings | SchedulePage | Connected |
| `POST /api/meetings` | - | ScheduleService.MeetingRequest | ScheduleService.MeetingDto | workTimeApi.createMeeting | MeetingModal | Connected |
| `DELETE /api/meetings/{id}` | - | - | - | workTimeApi.removeMeeting | MeetingModal | Connected |
| `PUT /api/meetings/{id}` | - | ScheduleService.MeetingRequest | ScheduleService.MeetingDto | workTimeApi.updateMeeting | MeetingModal | Connected |

### E02 · [FinanceSetupController](../../backend/src/main/java/com/dayora/finance/transaction/web/FinanceSetupController.java)

Services: CategoryService, WalletService, FavouriteService, TransactionService  
Repositories: CategoryRepository, TransactionRepository, FavouriteRepository, WalletRepository  
Tables: categories, transactions, favourites, wallets

| Endpoint | Parameters | Request | Response | Frontend function | Used in | Result |
|---|---|---|---|---|---|---|
| `GET /api/categories` | includeHidden? | - | TransactionDtos.CategoryDto[] | txApi.categories, localCopy.[tree, wallets] | hooks | Connected |
| `POST /api/categories` | - | TransactionDtos.CategoryRequest | TransactionDtos.CategoryDto | txApi.createCategory | CategoriesPage | Connected |
| `DELETE /api/categories/{id}` | - | - | - | txApi.deleteCategory | CategoriesPage | Connected |
| `PATCH /api/categories/{id}` | - | TransactionDtos.CategoryUpdateRequest | TransactionDtos.CategoryDto | txApi.updateCategory | CategoriesPage | Connected |
| `GET /api/favourites` | - | - | TransactionDtos.FavouriteDto[] | txApi.favourites, offlineLayer.recover.list | hooks | Connected |
| `POST /api/favourites` | - | TransactionDtos.FavouriteRequest | TransactionDtos.FavouriteDto | txApi.createFavourite | QuickAdd | Connected |
| `POST /api/favourites/from-transaction/{transactionId}` | - | - | TransactionDtos.FavouriteDto | txApi.favouriteFromTransaction | TransactionsPage | Connected |
| `GET /api/favourites/suggestions` | - | - | TransactionDtos.FavouriteSuggestion[] | txApi.suggestions | QuickAdd | Connected |
| `DELETE /api/favourites/{id}` | - | - | - | txApi.deleteFavourite | QuickAdd | Connected |
| `POST /api/favourites/{id}/use` | - | - | TransactionDtos.TransactionDto | txApi.useFavourite | QuickAdd | Connected |
| `GET /api/wallets` | - | - | TransactionDtos.WalletSummary | txApi.wallets, localCopy.[tree, wallets] | hooks | Connected |
| `POST /api/wallets` | - | TransactionDtos.WalletRequest | TransactionDtos.WalletDto | txApi.createWallet | WalletsPage | Connected |
| `POST /api/wallets/transfer` | - | TransactionDtos.TransferRequest | TransactionDtos.TransactionDto | txApi.transfer | WalletsPage | Connected |
| `DELETE /api/wallets/{id}` | - | - | - | txApi.deleteWallet | WalletsPage | Connected |
| `PATCH /api/wallets/{id}` | - | TransactionDtos.WalletUpdateRequest | TransactionDtos.WalletDto | txApi.updateWallet | WalletsPage | Connected |

### E02 · [TransactionController](../../backend/src/main/java/com/dayora/finance/transaction/web/TransactionController.java)

Services: TransactionService, TransactionQueries, SyncService, AppClock  
Repositories: TransactionRepository, SyncReceiptRepository  
Tables: transactions, sync_receipts

| Endpoint | Parameters | Request | Response | Frontend function | Used in | Result |
|---|---|---|---|---|---|---|
| `GET /api/transactions` | from?, to?, categoryId?, type?, walletId?, minAmount?, maxAmount?, q?, page?, size? | - | TransactionDtos.TransactionPage | txApi.search | TransactionsPage | Connected |
| `POST /api/transactions` | clientId? | TransactionDtos.TransactionRequest | TransactionDtos.TransactionDto | txApi.create | TransactionForm | Connected |
| `GET /api/transactions/summary` | from, to | - | TransactionQueries.Totals | txApi.summary | MoneyWidget | Connected |
| `DELETE /api/transactions/{id}` | - | - | - | txApi.remove | TransactionsPage | Connected |
| `GET /api/transactions/{id}` | - | - | TransactionDtos.TransactionDto | txApi.get | FixExpense, ReceiptModal | Connected |
| `PUT /api/transactions/{id}` | - | TransactionDtos.TransactionRequest | TransactionDtos.TransactionDto | txApi.update | FixExpense, TransactionForm | Connected |
| `DELETE /api/transactions/{id}/receipt` | - | - | TransactionDtos.TransactionDto | txApi.removeReceipt | ReceiptModal | Connected |
| `PUT /api/transactions/{id}/receipt` | - | TransactionDtos.ReceiptAttachRequest | TransactionDtos.TransactionDto | txApi.attachReceipt | SmartEntryPage, ReceiptModal | Connected |
| `POST /api/transactions/{id}/receipt/upload-url` | - | TransactionDtos.ReceiptUploadRequest | StorageService.PresignedUpload | txApi.receiptUploadUrl | SmartEntryPage, ReceiptModal | Connected |

### E03 · [BudgetController](../../backend/src/main/java/com/dayora/finance/budget/web/BudgetController.java)

Services: BudgetService  
Repositories: BudgetRepository, BudgetAlertRepository  
Tables: budgets, budget_alerts

| Endpoint | Parameters | Request | Response | Frontend function | Used in | Result |
|---|---|---|---|---|---|---|
| `GET /api/budgets` | - | - | BudgetDtos.BudgetDto[] | budgetApi.list | BudgetsWidget, BudgetsPage, MoneyWidget | Connected |
| `POST /api/budgets` | - | BudgetDtos.BudgetRequest | BudgetDtos.BudgetDto | budgetApi.create | BudgetsPage | Connected |
| `GET /api/budgets/suggestions` | - | - | BudgetDtos.SuggestionDto[] | budgetApi.suggestions | BudgetsPage | Connected |
| `DELETE /api/budgets/{id}` | - | - | - | budgetApi.remove | BudgetsPage | Connected |
| `PATCH /api/budgets/{id}` | - | BudgetDtos.BudgetUpdateRequest | BudgetDtos.BudgetDto | budgetApi.update | BudgetsPage | Connected |

### E04 · [RecurringController](../../backend/src/main/java/com/dayora/finance/recurring/web/RecurringController.java)

Services: RecurringService  
Repositories: RecurringItemRepository, BillInstanceRepository  
Tables: recurring_items, bill_instances

| Endpoint | Parameters | Request | Response | Frontend function | Used in | Result |
|---|---|---|---|---|---|---|
| `GET /api/bills/calendar` | from, to | - | RecurringDtos.CalendarEventDto[] | recurringApi.calendar | BillsPage | Connected |
| `GET /api/bills/upcoming` | days? | - | RecurringDtos.UpcomingDto | recurringApi.upcoming | UpcomingBillsWidget, BillsPage | Connected |
| `POST /api/bills/{id}/settle` | - | RecurringDtos.SettleRequest | RecurringDtos.BillDto | recurringApi.settle | SettleModal | Connected |
| `POST /api/bills/{id}/skip` | - | - | RecurringDtos.BillDto | recurringApi.skip | SettleModal | Connected |
| `GET /api/recurring` | - | - | RecurringDtos.RecurringDto[] | recurringApi.list | BillsPage | Connected |
| `POST /api/recurring` | - | RecurringDtos.RecurringRequest | RecurringDtos.RecurringDto | recurringApi.create | RecurringForm, BillsSmartEntry | Connected |
| `GET /api/recurring/next-income` | - | - | RecurringDtos.NextIncomeDto | recurringApi.nextIncome | BillsPage | Connected |
| `DELETE /api/recurring/{id}` | - | - | - | recurringApi.remove | BillsPage | Connected |
| `PUT /api/recurring/{id}` | - | RecurringDtos.RecurringRequest | RecurringDtos.RecurringDto | recurringApi.update | RecurringForm | Connected |

### E05 · [SavingsController](../../backend/src/main/java/com/dayora/finance/savings/web/SavingsController.java)

Services: SavingsService  
Repositories: SavingsGoalRepository, GoalContributionRepository  
Tables: savings_goals, goal_contributions

| Endpoint | Parameters | Request | Response | Frontend function | Used in | Result |
|---|---|---|---|---|---|---|
| `GET /api/goals` | - | - | SavingsService.GoalDto[] | goalsApi.list | GoalsWidget, GoalsPage | Connected |
| `POST /api/goals` | - | SavingsService.GoalRequest | SavingsService.GoalDto | goalsApi.create | GoalsPage | Connected |
| `DELETE /api/goals/{id}` | - | - | - | goalsApi.remove | GoalsPage | Connected |
| `GET /api/goals/{id}` | - | - | SavingsService.GoalDto | - | - | Backend only: the page uses the list |
| `PUT /api/goals/{id}` | - | SavingsService.GoalRequest | SavingsService.GoalDto | goalsApi.update | GoalsPage | Connected |
| `GET /api/goals/{id}/contributions` | - | - | SavingsService.ContributionDto[] | goalsApi.history | GoalsPage | Connected |
| `POST /api/goals/{id}/contributions` | - | SavingsService.ContributionRequest | SavingsService.GoalDto | goalsApi.contribute | GoalsPage | Connected |
| `PUT /api/goals/{id}/image` | - | SavingsService.ImageAttachRequest | SavingsService.GoalDto | goalsApi.attachImage | GoalsPage | Connected |
| `POST /api/goals/{id}/image/upload-url` | - | SavingsService.ImageUploadRequest | StorageService.PresignedUpload | goalsApi.imageUploadUrl | GoalsPage | Connected |

### E06 · [SharedExpenseController](../../backend/src/main/java/com/dayora/finance/shared/web/SharedExpenseController.java)

Services: SharedExpenseService  
Repositories: ExpenseGroupRepository, GroupMemberRepository, SharedExpenseRepository, SharedExpenseShareRepository, SettlementRepository  
Tables: expense_groups, group_members, shared_expenses, shared_expense_shares, settlements

| Endpoint | Parameters | Request | Response | Frontend function | Used in | Result |
|---|---|---|---|---|---|---|
| `GET /api/groups` | - | - | SharedDtos.GroupSummaryDto[] | sharedApi.groups | GroupsPage | Connected |
| `POST /api/groups` | - | SharedDtos.CreateGroupRequest | SharedDtos.GroupDetailDto | sharedApi.create | GroupsPage | Connected |
| `GET /api/groups/invites` | - | - | SharedDtos.InviteDto[] | sharedApi.invites | GroupsPage | Connected |
| `POST /api/groups/invites/{memberId}/accept` | - | - | SharedDtos.GroupDetailDto | sharedApi.accept | GroupsPage | Connected |
| `POST /api/groups/invites/{memberId}/decline` | - | - | - | sharedApi.decline | GroupsPage | Connected |
| `GET /api/groups/{id}` | - | - | SharedDtos.GroupDetailDto | sharedApi.detail | GroupDetailPage | Connected |
| `POST /api/groups/{id}/expenses` | - | SharedDtos.SharedExpenseRequest | SharedDtos.GroupDetailDto | sharedApi.addExpense | GroupDetailPage | Connected |
| `POST /api/groups/{id}/expenses/{expenseId}/record-my-share` | - | SharedDtos.RecordShareRequest | SharedDtos.GroupDetailDto | sharedApi.recordMyShare | GroupDetailPage | Connected |
| `POST /api/groups/{id}/invites` | - | SharedDtos.InviteRequest | SharedDtos.MemberDto | sharedApi.invite | GroupDetailPage | Connected |
| `POST /api/groups/{id}/leave` | - | - | - | sharedApi.leave | GroupDetailPage | Connected |
| `POST /api/groups/{id}/settlements` | - | SharedDtos.SettleRequest | SharedDtos.GroupDetailDto | sharedApi.settle | GroupDetailPage | Connected |

### E07 · [ReportController](../../backend/src/main/java/com/dayora/finance/report/ReportController.java)

Services: ReportService, ExportService, UserDirectory, AppClock  
Repositories: UserRepository, UserProfileRepository  
Tables: users, user_profiles

| Endpoint | Parameters | Request | Response | Frontend function | Used in | Result |
|---|---|---|---|---|---|---|
| `GET /api/reports/by-category` | from?, to? | - | ReportDtos.CategoryReport | reportApi.byCategory | ReportsPage | Connected |
| `GET /api/reports/export/csv` | from?, to?, categoryId?, type?, walletId?, minAmount?, maxAmount?, q? | - | byte | reportApi.exportCsv | ReportsPage | Connected |
| `GET /api/reports/export/pdf` | from?, to? | - | byte | reportApi.exportPdf | ReportsPage | Connected |
| `GET /api/reports/heatmap` | from?, to?, categoryId? | - | ReportDtos.Heatmap | reportApi.heatmap | ReportsPage | Connected |
| `GET /api/reports/income-vs-expense` | months? | - | ReportDtos.CashflowReport | reportApi.cashflow | ReportsPage | Connected |
| `GET /api/reports/month-comparison` | month? | - | ReportDtos.MonthComparison | reportApi.monthComparison | ReportsPage | Connected |
| `GET /api/reports/trend` | from?, to?, granularity? | - | ReportDtos.TrendReport | reportApi.trend | ReportsPage | Connected |

### E08 · [SmartEntryController](../../backend/src/main/java/com/dayora/finance/smartentry/web/SmartEntryController.java)

Services: SmartEntryService  
Repositories: TransactionRepository, SmartEntryCorrectionRepository  
Tables: transactions, smart_entry_corrections

| Endpoint | Parameters | Request | Response | Frontend function | Used in | Result |
|---|---|---|---|---|---|---|
| `POST /api/smart-entry/confirm` | - | SmartEntryService.ConfirmRequest | TransactionDtos.TransactionDto | smartEntryApi.confirm | SmartEntryPage | Connected |
| `POST /api/smart-entry/parse` | - | SmartEntryService.ParseRequest | SmartEntryService.Suggestion | smartEntryApi.parse | BillsSmartEntry, SmartEntryPage | Connected |
| `POST /api/smart-entry/receipt` | - | object | SmartEntryService.Suggestion | smartEntryApi.receipt | SmartEntryPage | Connected |
| `GET /api/smart-entry/status` | - | - | SmartEntryService.Status | smartEntryApi.status | SmartEntryPage | Connected |

### E09 · [AcademicController](../../backend/src/main/java/com/dayora/study/academic/web/AcademicController.java)

Services: AcademicService  
Repositories: SemesterRepository, StudyModuleRepository, LectureSlotRepository  
Tables: semesters, study_modules, lecture_slots

| Endpoint | Parameters | Request | Response | Frontend function | Used in | Result |
|---|---|---|---|---|---|---|
| `DELETE /api/lecture-slots/{id}` | - | - | - | studyApi.removeSlot | SlotModal | Connected |
| `PUT /api/lecture-slots/{id}` | - | AcademicService.SlotRequest | AcademicService.SlotDto | studyApi.updateSlot | SlotModal | Connected |
| `GET /api/modules` | semesterId? | - | AcademicService.ModuleDto[] | studyApi.modules | AssignmentModal, ExamModal, DeckModal | Connected |
| `POST /api/modules` | - | AcademicService.ModuleRequest | AcademicService.ModuleDto | studyApi.createModule | ModuleForm | Connected |
| `DELETE /api/modules/{id}` | - | - | - | studyApi.removeModule | ModuleForm | Connected |
| `GET /api/modules/{id}` | - | - | AcademicService.ModuleDetailDto | studyApi.module | ModuleDetailPage, TimetablePage | Connected |
| `PUT /api/modules/{id}` | - | AcademicService.ModuleRequest | AcademicService.ModuleDto | studyApi.updateModule | ModuleForm | Connected |
| `POST /api/modules/{id}/slots` | - | AcademicService.SlotRequest | AcademicService.SlotDto | studyApi.addSlot | SlotModal | Connected |
| `GET /api/semesters` | - | - | AcademicService.SemesterDto[] | studyApi.semesters | SemesterModal | Connected |
| `POST /api/semesters` | - | AcademicService.SemesterRequest | AcademicService.SemesterDto | studyApi.createSemester | SemesterModal | Connected |
| `GET /api/semesters/active` | - | - | AcademicService.SemesterDto | studyApi.activeSemester | ModulesPage | Connected |
| `DELETE /api/semesters/{id}` | - | - | - | studyApi.removeSemester | SemesterModal | Connected |
| `PUT /api/semesters/{id}` | - | AcademicService.SemesterRequest | AcademicService.SemesterDto | studyApi.updateSemester | SemesterModal | Connected |
| `POST /api/semesters/{id}/activate` | - | - | AcademicService.SemesterDto | studyApi.activate | SemesterModal | Connected |
| `POST /api/semesters/{id}/archive` | - | - | AcademicService.SemesterDto | studyApi.archive | SemesterModal | Connected |
| `GET /api/timetable` | from, to | - | AcademicService.ClassDto[] | studyApi.timetable | TodayClassesWidget, TimetablePage | Connected |

### E09 · [MaterialController](../../backend/src/main/java/com/dayora/study/material/web/MaterialController.java)

Services: MaterialService  
Repositories: LectureMaterialRepository  
Tables: lecture_materials

| Endpoint | Parameters | Request | Response | Frontend function | Used in | Result |
|---|---|---|---|---|---|---|
| `POST /api/modules/{moduleId}/materials` | - | MaterialService.CreateRequest | MaterialService.MaterialDto | materialsApi.upload | MaterialsView, QuizGenerator | Connected |
| `POST /api/modules/{moduleId}/materials/upload-url` | - | MaterialService.UploadRequest | StorageService.PresignedUpload | materialsApi.replace.p, materialsApi.upload.p | MaterialsView, QuizGenerator | Connected |

### E10 · [AssessmentController](../../backend/src/main/java/com/dayora/study/assessment/web/AssessmentController.java)

Services: AssessmentService  
Repositories: AssignmentRepository, AssignmentStatusChangeRepository, AssignmentSubtaskRepository, ExamRepository, ExamTopicRepository  
Tables: assignments, assignment_status_log, assignment_subtasks, exams, exam_topics

| Endpoint | Parameters | Request | Response | Frontend function | Used in | Result |
|---|---|---|---|---|---|---|
| `DELETE /api/assignment-subtasks/{id}` | - | - | AssessmentService.AssignmentDto | assessmentApi.removeSubtask | AssignmentCard | Connected |
| `PUT /api/assignment-subtasks/{id}` | - | AssessmentService.SubtaskRequest | AssessmentService.AssignmentDto | assessmentApi.updateSubtask | AssignmentCard | Connected |
| `GET /api/assignments` | moduleId?, status? | - | AssessmentService.AssignmentDto[] | assessmentApi.assignments | AssessmentLists, SessionModal | Connected |
| `POST /api/assignments` | - | AssessmentService.AssignmentRequest | AssessmentService.AssignmentDto | assessmentApi.createAssignment | AssignmentModal | Connected |
| `DELETE /api/assignments/{id}` | - | - | - | assessmentApi.removeAssignment | AssignmentModal | Connected |
| `GET /api/assignments/{id}` | - | - | AssessmentService.AssignmentDto | - | - | Backend only: the page uses the list |
| `PUT /api/assignments/{id}` | - | AssessmentService.AssignmentRequest | AssessmentService.AssignmentDto | assessmentApi.updateAssignment | AssignmentModal | Connected |
| `POST /api/assignments/{id}/grade` | - | AssessmentService.GradeRequest | AssessmentService.AssignmentDto | assessmentApi.grade | AssignmentModal | Connected |
| `GET /api/assignments/{id}/history` | - | - | AssessmentService.StatusChangeDto[] | - | - | Backend only: status history for reports; no screen yet |
| `POST /api/assignments/{id}/status` | - | AssessmentService.StatusRequest | AssessmentService.AssignmentDto | assessmentApi.setStatus | AssignmentCard | Connected |
| `POST /api/assignments/{id}/subtasks` | - | AssessmentService.SubtaskRequest | AssessmentService.AssignmentDto | assessmentApi.addSubtask | AssignmentCard | Connected |
| `GET /api/deadlines` | days? | - | AssessmentService.DeadlineDto[] | assessmentApi.deadlines | DeadlinesWidget | Connected |
| `DELETE /api/exam-topics/{id}` | - | - | AssessmentService.ExamDto | assessmentApi.removeTopic | ExamCard | Connected |
| `PUT /api/exam-topics/{id}` | - | AssessmentService.TopicRequest | AssessmentService.ExamDto | assessmentApi.updateTopic | ExamCard | Connected |
| `GET /api/exams` | moduleId? | - | AssessmentService.ExamDto[] | assessmentApi.exams | AssessmentLists | Connected |
| `POST /api/exams` | - | AssessmentService.ExamRequest | AssessmentService.ExamDto | assessmentApi.createExam | ExamModal | Connected |
| `DELETE /api/exams/{id}` | - | - | - | assessmentApi.removeExam | ExamModal | Connected |
| `PUT /api/exams/{id}` | - | AssessmentService.ExamRequest | AssessmentService.ExamDto | assessmentApi.updateExam | ExamModal | Connected |
| `POST /api/exams/{id}/result` | - | AssessmentService.ExamResultRequest | AssessmentService.ExamDto | assessmentApi.result | ExamCard | Connected |
| `POST /api/exams/{id}/topics` | - | AssessmentService.TopicRequest | AssessmentService.ExamDto | assessmentApi.addTopic | ExamCard | Connected |

### E11 · [StudyController](../../backend/src/main/java/com/dayora/study/session/web/StudyController.java)

Services: StudyService  
Repositories: StudySessionRepository, StudyLogRepository, AssignmentRepository  
Tables: study_sessions, study_logs, assignments

| Endpoint | Parameters | Request | Response | Frontend function | Used in | Result |
|---|---|---|---|---|---|---|
| `GET /api/study-logs` | from?, to?, moduleId? | - | StudyService.LogDto[] | studySessionApi.logs | StudyLists | Connected |
| `POST /api/study-logs` | - | StudyService.LogRequest | StudyService.LogDto | studySessionApi.log | LogModal | Connected |
| `DELETE /api/study-logs/{id}` | - | - | - | studySessionApi.removeLog | LogModal | Connected |
| `PUT /api/study-logs/{id}` | - | StudyService.LogRequest | StudyService.LogDto | studySessionApi.updateLog | LogModal | Connected |
| `GET /api/study-sessions` | from, to | - | StudyService.SessionDto[] | studySessionApi.sessions | StudyLists | Connected |
| `POST /api/study-sessions` | - | StudyService.SessionRequest | StudyService.SessionDto | studySessionApi.plan | SessionModal | Connected |
| `DELETE /api/study-sessions/{id}` | - | - | - | studySessionApi.removeSession | SessionModal | Connected |
| `PUT /api/study-sessions/{id}` | - | StudyService.SessionRequest | StudyService.SessionDto | studySessionApi.update | SessionModal | Connected |
| `POST /api/study-sessions/{id}/skip` | - | - | StudyService.SessionDto | studySessionApi.skip | StudyLists | Connected |
| `GET /api/study-stats` | weeks? | - | StudyService.StatsDto | studySessionApi.stats | StudyWeekWidget, StudyStatsView | Connected |

### E12 · [MaterialController](../../backend/src/main/java/com/dayora/study/material/web/MaterialController.java)

Services: MaterialService  
Repositories: LectureMaterialRepository  
Tables: lecture_materials

| Endpoint | Parameters | Request | Response | Frontend function | Used in | Result |
|---|---|---|---|---|---|---|
| `GET /api/materials` | moduleId? | - | MaterialService.MaterialDto[] | materialsApi.list | GenerateCardsModal, MaterialsView, QuizGenerator | Connected |
| `DELETE /api/materials/{id}` | - | - | - | materialsApi.remove | MaterialsView | Connected |
| `PUT /api/materials/{id}` | - | MaterialService.UpdateRequest | MaterialService.MaterialDto | materialsApi.update | - | Function exists, no screen uses it |
| `PUT /api/materials/{id}/file` | - | MaterialService.ReplaceRequest | MaterialService.MaterialDto | materialsApi.replace | MaterialsView | Connected |
| `GET /api/materials/{id}/link` | - | - | MaterialService.LinkDto | materialsApi.link, materialsApi.openAt.{ url } | MaterialsView, SourceChip, AskNotesPage | Connected |

### E12 · [NotesController](../../backend/src/main/java/com/dayora/study/rag/web/NotesController.java)

Services: MaterialService, MaterialIndexer, ChunkStore, NotesAnswerer  
Repositories: LectureMaterialRepository  
Tables: lecture_materials

| Endpoint | Parameters | Request | Response | Frontend function | Used in | Result |
|---|---|---|---|---|---|---|
| `GET /api/materials/indexes` | moduleId? | - | ChunkStore.IndexInfo[] | materialsApi.indexes | GenerateCardsModal, MaterialsView, QuizGenerator | Connected |
| `POST /api/materials/{id}/index` | - | - | ChunkStore.IndexInfo | materialsApi.index | MaterialsView | Connected |
| `POST /api/notes/ask` | - | NotesAnswerer.AskRequest | NotesAnswerer.Answer | notesApi.ask | AskNotesPage | Connected |
| `POST /api/notes/search` | - | NotesController.SearchRequest | NotesAnswerer.SearchHit[] | - | - | Backend only: search without an answer; the page uses Ask my notes |

### E12 · [QuizController](../../backend/src/main/java/com/dayora/study/rag/web/QuizController.java)

Services: QuizService  
Repositories: QuizRepository, QuizQuestionRepository, QuizAttemptRepository, QuizAnswerRepository  
Tables: quizzes, quiz_questions, quiz_attempts, quiz_answers

| Endpoint | Parameters | Request | Response | Frontend function | Used in | Result |
|---|---|---|---|---|---|---|
| `GET /api/modules/{moduleId}/weak-topics` | - | - | QuizService.WeakTopic[] | - | - | Backend only: the screens use the same data with a module filter on the quiz endpoint |
| `PUT /api/quiz-answers/{id}` | - | QuizService.MarkRequest | QuizService.AttemptResult | quizApi.mark | QuizResultPage | Connected |
| `GET /api/quiz-attempts` | moduleId?, limit? | - | QuizService.AttemptSummary[] | quizApi.history | - | Function exists, no screen uses it |
| `GET /api/quiz-attempts/{id}` | - | - | QuizService.AttemptResult | quizApi.attempt | QuizResultPage | Connected |
| `GET /api/quizzes` | moduleId? | - | QuizService.QuizSummary[] | quizApi.list | QuizList | Connected |
| `POST /api/quizzes` | - | QuizService.GenerateRequest | QuizService.QuizView | quizApi.generate | QuizGenerator | Connected |
| `GET /api/quizzes/overview` | - | - | QuizService.Overview | quizApi.overview | QuizzesPage | Connected |
| `GET /api/quizzes/weak-topics` | moduleId? | - | QuizService.WeakTopic[] | quizApi.weakTopics | WeakTopicsCard | Connected |
| `DELETE /api/quizzes/{id}` | - | - | - | quizApi.remove | QuizList | Connected |
| `GET /api/quizzes/{id}` | - | - | QuizService.QuizView | quizApi.get | TakeQuizPage | Connected |
| `POST /api/quizzes/{id}/attempts` | - | QuizService.SubmitRequest | QuizService.AttemptResult | quizApi.submit | TakeQuizPage | Connected |

### E13 · [FlashcardAssistController](../../backend/src/main/java/com/dayora/study/flashcard/web/FlashcardAssistController.java)

Services: CardSuggester, ReviewPlanner, FlashcardService  
Repositories: DeckRepository, FlashcardRepository, FlashcardReviewRepository  
Tables: flashcard_decks, flashcards, flashcard_reviews

| Endpoint | Parameters | Request | Response | Frontend function | Used in | Result |
|---|---|---|---|---|---|---|
| `POST /api/decks/{id}/cards/batch` | - | CardSuggester.SaveRequest | CardSuggester.Saved | flashcardApi.saveBatch | GenerateCardsModal | Connected |
| `POST /api/decks/{id}/suggestions` | - | CardSuggester.SuggestRequest | CardSuggester.Suggestions | flashcardApi.suggest | GenerateCardsModal | Connected |
| `POST /api/flashcards/review-session` | - | - | ReviewPlanner.Planned | flashcardApi.planReview | ReviewHero, DueCardsWidget | Connected |
| `GET /api/flashcards/reviews` | - | - | FlashcardAssistController.ReviewOverview | flashcardApi.reviews | ReviewHero, DueCardsWidget | Connected |

### E13 · [FlashcardController](../../backend/src/main/java/com/dayora/study/flashcard/web/FlashcardController.java)

Services: FlashcardService  
Repositories: DeckRepository, FlashcardRepository, FlashcardReviewRepository  
Tables: flashcard_decks, flashcards, flashcard_reviews

| Endpoint | Parameters | Request | Response | Frontend function | Used in | Result |
|---|---|---|---|---|---|---|
| `GET /api/decks` | moduleId? | - | FlashcardService.DeckDto[] | flashcardApi.decks | DeckGrid | Connected |
| `POST /api/decks` | - | FlashcardService.DeckRequest | FlashcardService.DeckDto | flashcardApi.createDeck | DeckModal | Connected |
| `DELETE /api/decks/{id}` | - | - | - | flashcardApi.removeDeck | DeckModal | Connected |
| `GET /api/decks/{id}` | - | - | FlashcardService.DeckDto | flashcardApi.deck | DeckPage | Connected |
| `PUT /api/decks/{id}` | - | FlashcardService.DeckRequest | FlashcardService.DeckDto | flashcardApi.updateDeck | DeckModal | Connected |
| `GET /api/decks/{id}/cards` | - | - | FlashcardService.CardDto[] | flashcardApi.cards | DeckPage | Connected |
| `POST /api/decks/{id}/cards` | - | FlashcardService.CardRequest | FlashcardService.CardDto | flashcardApi.addCard | DeckPage | Connected |
| `GET /api/decks/{id}/review` | - | - | FlashcardService.CardDto[] | flashcardApi.due | ReviewPage | Connected |
| `GET /api/flashcards/due-count` | - | - | FlashcardService.DueCount | flashcardApi.dueCount | - | Function exists, no screen uses it |
| `DELETE /api/flashcards/{id}` | - | - | - | flashcardApi.removeCard | DeckPage | Connected |
| `PUT /api/flashcards/{id}` | - | FlashcardService.CardRequest | FlashcardService.CardDto | flashcardApi.updateCard | DeckPage | Connected |
| `PUT /api/flashcards/{id}/image` | - | FlashcardService.ImageRequest | FlashcardService.CardDto | flashcardApi.attachImage | DeckPage | Connected |
| `POST /api/flashcards/{id}/image/upload-url` | - | FlashcardService.ImageUploadRequest | StorageService.PresignedUpload | flashcardApi.imageUploadUrl | DeckPage | Connected |
| `POST /api/flashcards/{id}/review` | - | FlashcardService.ReviewRequest | FlashcardService.CardDto | flashcardApi.review | ReviewPage | Connected |

### E14 · [ProgressController](../../backend/src/main/java/com/dayora/study/progress/web/ProgressController.java)

Services: ProgressService  
Repositories: GradeBandRepository, ModuleResultRepository  
Tables: grade_scale, module_results

| Endpoint | Parameters | Request | Response | Frontend function | Used in | Result |
|---|---|---|---|---|---|---|
| `GET /api/gpa` | - | - | ProgressService.GpaSummary | progressApi.gpa | GpaWidget, GpaView | Connected |
| `POST /api/gpa/predict` | - | ProgressService.PredictRequest | ProgressService.Prediction | progressApi.predict | WhatIfView | Connected |
| `GET /api/grade-scale` | - | - | ProgressService.BandDto[] | progressApi.scale | GradeScaleModal, GpaView, WhatIfView | Connected |
| `PUT /api/grade-scale` | - | ProgressService.BandDto[] | ProgressService.BandDto[] | progressApi.saveScale | GradeScaleModal | Connected |
| `POST /api/grade-scale/reset` | - | - | ProgressService.BandDto[] | progressApi.resetScale | GradeScaleModal | Connected |
| `DELETE /api/modules/{id}/result` | - | - | - | progressApi.clearResult | GpaView | Connected |
| `PUT /api/modules/{id}/result` | - | ProgressService.ResultRequest | ProgressService.ModuleProgress | progressApi.setResult | GpaView | Connected |
| `GET /api/progress/modules` | - | - | ProgressService.ModuleProgress[] | progressApi.modules | ProgressPage | Connected |

### E15 · [WorkTaskController](../../backend/src/main/java/com/dayora/work/task/web/WorkTaskController.java)

Services: WorkTaskService  
Repositories: ProjectRepository, WorkTaskRepository  
Tables: projects, work_tasks

| Endpoint | Parameters | Request | Response | Frontend function | Used in | Result |
|---|---|---|---|---|---|---|
| `GET /api/projects` | archived? | - | WorkTaskService.ProjectDto[] | workApi.projects | TaskModal, TaskViews, ProjectsPage | Connected |
| `POST /api/projects` | - | WorkTaskService.ProjectRequest | WorkTaskService.ProjectDto | workApi.createProject | ProjectsPage | Connected |
| `DELETE /api/projects/{id}` | - | - | - | workApi.removeProject | ProjectsPage | Connected |
| `PUT /api/projects/{id}` | - | WorkTaskService.ProjectRequest | WorkTaskService.ProjectDto | workApi.updateProject | ProjectsPage | Connected |
| `POST /api/projects/{id}/archive` | - | - | WorkTaskService.ProjectDto | workApi (path built from a variable) | work pages | Connected |
| `POST /api/projects/{id}/unarchive` | - | - | WorkTaskService.ProjectDto | workApi (path built from a variable) | work pages | Connected |
| `GET /api/tasks` | projectId?, status?, priority?, tag?, q?, due?, sort? | - | WorkTaskService.TaskDto[] | workApi.tasks | WorkTasksWidget, TaskViews, TimeTracking | Connected |
| `POST /api/tasks` | - | WorkTaskService.TaskRequest | WorkTaskService.TaskDto | workApi.createTask | TaskModal | Connected |
| `DELETE /api/tasks/{id}` | - | - | - | workApi.removeTask | TaskModal | Connected |
| `GET /api/tasks/{id}` | - | - | WorkTaskService.TaskDto | workApi.task | - | Function exists, no screen uses it |
| `PUT /api/tasks/{id}` | - | WorkTaskService.TaskRequest | WorkTaskService.TaskDto | workApi.updateTask | TaskModal | Connected |
| `POST /api/tasks/{id}/done` | - | WorkTaskService.DoneRequest | WorkTaskService.TaskDto | workApi.setDone | TaskCard | Connected |
| `POST /api/tasks/{id}/move` | - | WorkTaskService.MoveRequest | WorkTaskService.TaskDto | workApi.move | TaskViews | Connected |
| `POST /api/tasks/{id}/quadrant` | - | WorkTaskService.QuadrantRequest | WorkTaskService.TaskDto | workApi.quadrant | TaskViews | Connected |
| `POST /api/tasks/{id}/subtasks` | - | WorkTaskService.SubtaskRequest | WorkTaskService.TaskDto | workApi.addSubtask | TaskCard | Connected |

### E16 · [WorkTimeController](../../backend/src/main/java/com/dayora/work/time/web/WorkTimeController.java)

Services: ScheduleService, TimeService, WorkloadService  
Repositories: MeetingRepository, WorkShiftRepository, TimeEntryRepository, WorkloadSettingsRepository  
Tables: meetings, work_shifts, time_entries, workload_settings

| Endpoint | Parameters | Request | Response | Frontend function | Used in | Result |
|---|---|---|---|---|---|---|
| `GET /api/shifts` | - | - | ScheduleService.ShiftDto[] | workTimeApi.shifts | SchedulePage | Connected |
| `POST /api/shifts` | - | ScheduleService.ShiftRequest | ScheduleService.ShiftDto | workTimeApi.createShift | ShiftModal | Connected |
| `DELETE /api/shifts/{id}` | - | - | - | workTimeApi.removeShift | ShiftModal | Connected |
| `PUT /api/shifts/{id}` | - | ScheduleService.ShiftRequest | ScheduleService.ShiftDto | workTimeApi.updateShift | ShiftModal | Connected |
| `GET /api/time-entries` | from, to | - | TimeService.EntryDto[] | workTimeApi.entries | TimeTracking | Connected |
| `POST /api/time-entries` | - | TimeService.EntryRequest | TimeService.EntryDto | workTimeApi.createEntry | TimeTracking | Connected |
| `GET /api/time-entries/running` | - | - | TimeService.EntryDto | workTimeApi.running | TimelineWidget, TimeTracking | Connected |
| `POST /api/time-entries/start` | - | TimeService.StartRequest | TimeService.EntryDto | workTimeApi.start | TimelineWidget, TimeTracking | Connected |
| `POST /api/time-entries/stop` | - | - | TimeService.EntryDto | workTimeApi.stop | TimelineWidget, TimeTracking | Connected |
| `DELETE /api/time-entries/{id}` | - | - | - | workTimeApi.removeEntry | TimeTracking | Connected |
| `PUT /api/time-entries/{id}` | - | TimeService.EntryRequest | TimeService.EntryDto | workTimeApi.updateEntry | TimeTracking | Connected |
| `GET /api/time-report` | from, to | - | TimeService.TimeReport | workTimeApi.report | EstimateReport | Connected |
| `GET /api/work-schedule` | from, to | - | ScheduleService.ScheduleItem[] | workTimeApi.schedule | SchedulePage | Connected |
| `GET /api/workload` | weekStart? | - | WorkloadService.WorkloadDto | workTimeApi.workload | WorkloadWidget, WorkloadPage | Connected |
| `PUT /api/workload/settings` | - | WorkloadService.SettingsRequest | WorkloadService.SettingsDto | workTimeApi.setLimit | WorkloadPage | Connected |

### E17 · [PersonalController](../../backend/src/main/java/com/dayora/personal/web/PersonalController.java)

Services: PersonalTaskService, RoutineService, HabitService, ShoppingService  
Repositories: PersonalTaskRepository, RoutineRepository, RoutineStepRepository, RoutineInstanceRepository, RoutineStepCheckRepository, HabitRepository, HabitCheckinRepository, ShoppingItemRepository  
Tables: personal_tasks, routines, routine_steps, routine_instances, routine_step_checks, habits, habit_checkins, shopping_items

| Endpoint | Parameters | Request | Response | Frontend function | Used in | Result |
|---|---|---|---|---|---|---|
| `GET /api/habits` | - | - | HabitService.HabitDto[] | personalApi.habits | TodayPersonalWidget, HabitsPage | Connected |
| `POST /api/habits` | - | HabitService.HabitRequest | HabitService.HabitDto | personalApi.createHabit | HabitsPage | Connected |
| `DELETE /api/habits/{id}` | - | - | - | personalApi.removeHabit | HabitsPage | Connected |
| `PUT /api/habits/{id}` | - | HabitService.HabitRequest | HabitService.HabitDto | personalApi.updateHabit | HabitsPage | Connected |
| `POST /api/habits/{id}/check` | - | HabitService.CheckRequest | HabitService.HabitDto | personalApi.check | HabitsPage | Connected |
| `GET /api/personal-tasks` | view? | - | PersonalTaskService.TaskDto[] | personalApi.tasks | PersonalTasksPage | Connected |
| `POST /api/personal-tasks` | - | PersonalTaskService.TaskRequest | PersonalTaskService.TaskDto | personalApi.createTask | PersonalTasksPage | Connected |
| `GET /api/personal-tasks/stats` | days? | - | PersonalTaskService.StatsDto | personalApi.stats | PersonalTasksPage | Connected |
| `DELETE /api/personal-tasks/{id}` | - | - | - | personalApi.removeTask | PersonalTasksPage | Connected |
| `PUT /api/personal-tasks/{id}` | - | PersonalTaskService.TaskRequest | PersonalTaskService.TaskDto | personalApi.updateTask | PersonalTasksPage | Connected |
| `POST /api/personal-tasks/{id}/done` | - | PersonalController.DoneRequest | PersonalTaskService.TaskDto | personalApi.setDone | PersonalTasksPage | Connected |
| `POST /api/routine-instances/{id}/steps/{stepId}` | - | RoutineService.CheckRequest | RoutineService.InstanceDto | personalApi.checkStep | RoutinesPage | Connected |
| `GET /api/routines` | - | - | RoutineService.RoutineDto[] | personalApi.routines | RoutinesPage | Connected |
| `POST /api/routines` | - | RoutineService.RoutineRequest | RoutineService.RoutineDto | personalApi.createRoutine | RoutinesPage | Connected |
| `GET /api/routines/today` | date? | - | RoutineService.InstanceDto[] | personalApi.today | TodayPersonalWidget, RoutinesPage | Connected |
| `DELETE /api/routines/{id}` | - | - | - | personalApi.removeRoutine | RoutinesPage | Connected |
| `PUT /api/routines/{id}` | - | RoutineService.RoutineRequest | RoutineService.RoutineDto | personalApi.updateRoutine | RoutinesPage | Connected |
| `GET /api/shopping-items` | - | - | ShoppingService.ItemDto[] | personalApi.shopping | ShoppingPage | Connected |
| `POST /api/shopping-items` | - | ShoppingService.ItemRequest | ShoppingService.ItemDto | personalApi.addItem | ShoppingPage | Connected |
| `DELETE /api/shopping-items/bought` | - | - | - | personalApi.clearBought | ShoppingPage | Connected |
| `DELETE /api/shopping-items/{id}` | - | - | - | personalApi.removeItem | ShoppingPage | Connected |
| `PUT /api/shopping-items/{id}` | - | ShoppingService.ItemRequest | ShoppingService.ItemDto | personalApi.updateItem | - | Function exists, no screen uses it |
| `POST /api/shopping-items/{id}/buy` | - | ShoppingService.BuyRequest | ShoppingService.ItemDto | personalApi.buy | ShoppingPage | Connected |
| `POST /api/shopping-items/{id}/unbuy` | - | - | ShoppingService.ItemDto | personalApi.unbuy | ShoppingPage | Connected |

### E17 · [PersonalListController](../../backend/src/main/java/com/dayora/personal/web/PersonalListController.java)

Services: PersonalListService  
Repositories: PersonalListRepository, PersonalListItemRepository  
Tables: personal_lists, personal_list_items

| Endpoint | Parameters | Request | Response | Frontend function | Used in | Result |
|---|---|---|---|---|---|---|
| `GET /api/lists` | - | - | PersonalListService.ListDto[] | personalApi.lists | lists, ListsPage | Connected |
| `POST /api/lists` | - | PersonalListService.ListRequest | PersonalListService.ListDto | personalApi.createList | ListModal | Connected |
| `DELETE /api/lists/{id}` | - | - | - | personalApi.removeList | ListPage | Connected |
| `GET /api/lists/{id}` | - | - | PersonalListService.ListDto | personalApi.list | ListPage | Connected |
| `PUT /api/lists/{id}` | - | PersonalListService.ListRequest | PersonalListService.ListDto | personalApi.updateList | ListModal | Connected |
| `GET /api/lists/{id}/items` | - | - | PersonalListService.ItemDto[] | personalApi.listItems | ListPage | Connected |
| `POST /api/lists/{id}/items` | - | PersonalListService.ItemRequest | PersonalListService.ItemDto | personalApi.addListItem | ListPage | Connected |
| `DELETE /api/lists/{id}/items/done` | - | - | - | personalApi.clearDoneItems | ListPage | Connected |
| `DELETE /api/lists/{id}/items/{itemId}` | - | - | - | personalApi.removeListItem | ListPage | Connected |
| `PUT /api/lists/{id}/items/{itemId}` | - | PersonalListService.ItemRequest | PersonalListService.ItemDto | personalApi.updateListItem | ListPage | Connected |

### E18 · [CalendarController](../../backend/src/main/java/com/dayora/calendar/web/CalendarController.java)

Services: CalendarService, CustomEventService  
Repositories: CalendarPreferenceRepository, CalendarConflictAlertRepository, CalendarEventRepository, CalendarEventExceptionRepository  
Tables: calendar_preferences, calendar_conflict_alerts, calendar_events, calendar_event_exceptions

| Endpoint | Parameters | Request | Response | Frontend function | Used in | Result |
|---|---|---|---|---|---|---|
| `GET /api/calendar/alternatives` | start, end, ignoreId? | - | FreeSlotFinder.Interval[] | - | - | Backend only: the conflict message already contains the alternatives |
| `GET /api/calendar/conflicts` | from, to | - | CalendarService.ClashDto[] | calendarApi.conflicts | CalendarPage | Connected |
| `POST /api/calendar/conflicts/check` | - | CalendarService.CheckRequest | CalendarService.CheckResult | calendarApi.check | CalendarPage | Connected |
| `POST /api/calendar/custom` | - | CustomEventService.EventRequest | CustomEventService.EventDto | calendarApi.createCustom | EventForm | Connected |
| `DELETE /api/calendar/custom/{id}` | occurrence?, scope? | - | - | calendarApi.deleteCustom | EventDetails | Connected |
| `GET /api/calendar/custom/{id}` | - | - | CustomEventService.EventDto | calendarApi.getCustom | EventDetails | Connected |
| `PUT /api/calendar/custom/{id}` | - | CustomEventService.EventRequest | CustomEventService.EventDto | calendarApi.updateCustom | EventForm | Connected |
| `GET /api/calendar/events` | from, to, filtered? | - | CalendarItem[] | calendarApi.events | CalendarPage | Connected |
| `GET /api/calendar/free-slots` | from, to, minMinutes?, buffer? | - | CalendarService.FreeSlotDto[] | calendarApi.freeSlots | FreeTimePanel | Connected |
| `POST /api/calendar/move` | - | CalendarService.MoveRequest | CalendarService.MoveResult | calendarApi.move | CalendarPage | Connected |
| `GET /api/calendar/preferences` | - | - | CalendarService.PreferencesDto | calendarApi.preferences | CalendarPage | Connected |
| `PUT /api/calendar/preferences` | - | CalendarService.PreferencesRequest | CalendarService.PreferencesDto | calendarApi.savePreferences | CalendarPage | Connected |

### E19 · [NotificationController](../../backend/src/main/java/com/dayora/notification/NotificationController.java)

Services: NotificationService  
Repositories: NotificationRepository  
Tables: notifications

| Endpoint | Parameters | Request | Response | Frontend function | Used in | Result |
|---|---|---|---|---|---|---|
| `GET /api/notifications` | unreadOnly?, limit? | - | NotificationService.NotificationDto[] | notificationApi.list | NotificationBell, NotificationsPage | Connected |
| `POST /api/notifications/read-all` | - | - | - | notificationApi.markAllRead | NotificationBell, NotificationsPage | Connected |
| `GET /api/notifications/unread-count` | - | - | object | notificationApi.unreadCount | LiveProvider, NotificationBell | Connected |
| `POST /api/notifications/{id}/read` | - | - | - | notificationApi.markRead | NotificationItem | Connected |

### E19 · [NotificationSettingsController](../../backend/src/main/java/com/dayora/notification/NotificationSettingsController.java)

Services: ReminderService, AlarmService, NotificationPreferenceService, PushService, VapidKeys  
Repositories: ReminderRepository, AlarmRepository, NotificationPreferenceRepository, NotificationTypeSettingRepository, PushSubscriptionRepository  
Tables: reminders, alarms, notification_preferences, notification_type_settings, push_subscriptions

| Endpoint | Parameters | Request | Response | Frontend function | Used in | Result |
|---|---|---|---|---|---|---|
| `GET /api/alarms` | - | - | AlarmService.AlarmDto[] | notificationApi.alarms | AlarmRinger, ClockPage | Connected |
| `POST /api/alarms` | - | AlarmService.AlarmRequest | AlarmService.AlarmDto | notificationApi.createAlarm | ClockPage | Connected |
| `DELETE /api/alarms/{id}` | - | - | - | notificationApi.deleteAlarm | ClockPage | Connected |
| `PUT /api/alarms/{id}` | - | AlarmService.AlarmRequest | AlarmService.AlarmDto | notificationApi.updateAlarm | ClockPage | Connected |
| `POST /api/alarms/{id}/snooze` | - | NotificationSettingsController.SnoozeRequest | AlarmService.AlarmDto | notificationApi.snoozeAlarm | AlarmRinger, NotificationItem | Connected |
| `GET /api/notification-preferences` | - | - | NotificationPreferenceService.PreferencesDto | notificationApi.preferences | PreferencesForm | Connected |
| `PUT /api/notification-preferences` | - | NotificationPreferenceService.PreferencesRequest | NotificationPreferenceService.PreferencesDto | notificationApi.savePreferences | PreferencesForm | Connected |
| `GET /api/push/public-key` | - | - | object | notificationApi.pushKey | push | Connected |
| `POST /api/push/subscriptions` | - | PushService.SubscribeRequest | - | notificationApi.subscribe | push | Connected |
| `POST /api/push/subscriptions/remove` | - | NotificationSettingsController.UnsubscribeRequest | - | notificationApi.unsubscribe | push | Connected |
| `POST /api/push/test` | - | - | object | notificationApi.testPush | PushCard | Connected |
| `GET /api/reminders` | itemId? | - | ReminderService.ReminderDto[] | notificationApi.reminders | ItemReminders | Connected |
| `PUT /api/reminders` | - | ReminderService.ReminderRequest | ReminderService.ReminderDto[] | notificationApi.saveReminders | ItemReminders | Connected |
| `DELETE /api/reminders/{id}` | - | - | - | - | - | Backend only: no screen deletes a single reminder yet |
| `POST /api/reminders/{id}/snooze` | - | NotificationSettingsController.SnoozeRequest | ReminderService.ReminderDto | notificationApi.snoozeReminder | NotificationItem | Connected |

### E20 · [TodayController](../../backend/src/main/java/com/dayora/today/web/TodayController.java)

Services: TodayService  
Repositories: TodayPinRepository  
Tables: today_pins

| Endpoint | Parameters | Request | Response | Frontend function | Used in | Result |
|---|---|---|---|---|---|---|
| `GET /api/today` | - | - | TodayService.TodayDto | todayApi.get | hooks | Connected |
| `POST /api/today/complete` | - | TodayService.CompleteRequest | - | todayApi.complete | hooks | Connected |
| `POST /api/today/pins` | - | TodayService.PinRequest | - | todayApi.pin | PrioritiesWidget | Connected |
| `GET /api/today/priorities/candidates` | - | - | TodayService.PriorityDto[] | todayApi.candidates | PrioritiesWidget | Connected |

### E21 · [InsightController](../../backend/src/main/java/com/dayora/insight/web/InsightController.java)

Services: InsightService, PrioritisationService, ReservationService  
Repositories: InsightRepository, InsightRuleRepository, InsightRuleSettingRepository, BillReservationRepository  
Tables: insights, insight_rules, insight_rule_settings, bill_reservations

| Endpoint | Parameters | Request | Response | Frontend function | Used in | Result |
|---|---|---|---|---|---|---|
| `GET /api/bill-reservations` | - | - | ReservationService.ReservationDto[] | insightApi.reservations | PriorityHelper | Connected |
| `DELETE /api/bill-reservations/{billId}` | - | - | - | insightApi.release | PriorityHelper | Connected |
| `POST /api/bill-reservations/{billId}` | - | - | ReservationService.ReservationDto | - | - | Backend only: the insight card reserves money through its action endpoint |

### E21, E23 · [InsightController](../../backend/src/main/java/com/dayora/insight/web/InsightController.java)

Services: InsightService, PrioritisationService, ReservationService  
Repositories: InsightRepository, InsightRuleRepository, InsightRuleSettingRepository, BillReservationRepository  
Tables: insights, insight_rules, insight_rule_settings, bill_reservations

| Endpoint | Parameters | Request | Response | Frontend function | Used in | Result |
|---|---|---|---|---|---|---|
| `GET /api/insight-rules` | - | - | InsightService.RuleDto[] | insightApi.rules | RulesPanel | Connected |
| `PUT /api/insight-rules/{code}` | - | InsightController.RuleRequest | InsightService.RuleDto | insightApi.setRule | RulesPanel | Connected |
| `GET /api/insights` | type?, severity?, history? | - | InsightService.InsightDto[] | insightApi.list | InsightsPage | Connected |
| `GET /api/insights/priorities` | days? | - | PrioritisationService.RankedDto[] | insightApi.priorities | PriorityHelper | Connected |
| `POST /api/insights/seen` | - | - | - | insightApi.seen | InsightsPage | Connected |
| `POST /api/insights/{id}/act` | - | - | InsightService.InsightDto | insightApi.act | InsightCard, FixExpense | Connected |
| `POST /api/insights/{id}/dismiss` | - | InsightController.DismissRequest | InsightService.InsightDto | insightApi.dismiss | InsightCard | Connected |
| `POST /api/insights/{id}/feedback` | - | InsightController.FeedbackRequest | InsightService.InsightDto | insightApi.feedback | InsightCard | Connected |

### E22 · [CashFlowController](../../backend/src/main/java/com/dayora/cashflow/CashFlowController.java)

Services: CashFlowService, CashFlowSettingsService  
Repositories: CashFlowSettingsRepository, ExcludedGoalRepository  
Tables: cash_flow_settings, cash_flow_excluded_goals

| Endpoint | Parameters | Request | Response | Frontend function | Used in | Result |
|---|---|---|---|---|---|---|
| `GET /api/cash-flow` | - | - | CashFlowService.Overview | cashFlowApi.overview | SafeToSpendPage | Connected |
| `GET /api/safe-to-spend` | - | - | CashFlowService.SafeToSpendDto | cashFlowApi.safeToSpend | ExpenseNotice | Connected |
| `GET /api/safe-to-spend/settings` | - | - | CashFlowSettingsService.SettingsDto | cashFlowApi.settings | SettingsForm | Connected |
| `PUT /api/safe-to-spend/settings` | - | CashFlowSettingsService.SettingsRequest | CashFlowSettingsService.SettingsDto | cashFlowApi.save | SettingsForm | Connected |

### E24 · [PlannerController](../../backend/src/main/java/com/dayora/study/planner/web/PlannerController.java)

Services: PlannerService  
Repositories: PlanBlockRepository, PlannerSettingsRepository  
Tables: study_plan_blocks, planner_settings

| Endpoint | Parameters | Request | Response | Frontend function | Used in | Result |
|---|---|---|---|---|---|---|
| `GET /api/planner` | - | - | PlannerService.PlanView | plannerApi.view | PlannerPage | Connected |
| `POST /api/planner/accept` | - | PlannerService.AcceptRequest | PlannerService.AcceptResult | plannerApi.accept | PlannerPage | Connected |
| `POST /api/planner/blocks` | - | PlannerService.AddRequest | PlannerService.BlockDto | plannerApi.add | PlannerPage | Connected |
| `DELETE /api/planner/blocks/{id}` | - | - | - | plannerApi.remove | PlannerPage | Connected |
| `PUT /api/planner/blocks/{id}` | - | PlannerService.MoveRequest | PlannerService.BlockDto | plannerApi.move | PlannerPage | Connected |
| `PUT /api/planner/blocks/{id}/lock` | locked | - | PlannerService.BlockDto | plannerApi.lock | PlannerPage | Connected |
| `POST /api/planner/generate` | - | - | PlannerService.PlanView | plannerApi.generate | PlannerPage | Connected |
| `POST /api/planner/replan` | - | - | PlannerService.ReplanResult | plannerApi.replan | PlannerPage | Connected |
| `GET /api/planner/settings` | - | - | PlannerService.SettingsDto | - | - | Backend only: the planner page gets its settings with the plan |
| `PUT /api/planner/settings` | - | PlannerService.SettingsRequest | PlannerService.SettingsDto | plannerApi.saveSettings | PlannerPage | Connected |

### E25 · [TimeMoneyController](../../backend/src/main/java/com/dayora/timemoney/web/TimeMoneyController.java)

Services: TimeMoneyService  
Repositories: -  
Tables: -

| Endpoint | Parameters | Request | Response | Frontend function | Used in | Result |
|---|---|---|---|---|---|---|
| `GET /api/time-money` | - | - | TimeMoneyService.Overview | timeMoneyApi.overview | TimeMoneyPage | Connected |
| `POST /api/time-money/reserve` | - | TimeMoneyService.ReserveRequest | TimeMoneyService.ReserveResult | timeMoneyApi.reserve | HeavyWeekBanner | Connected |

### E26 · [LifeBalanceController](../../backend/src/main/java/com/dayora/balance/web/LifeBalanceController.java)

Services: LifeBalanceService  
Repositories: BalanceWeightsRepository  
Tables: life_balance_settings

| Endpoint | Parameters | Request | Response | Frontend function | Used in | Result |
|---|---|---|---|---|---|---|
| `GET /api/life-balance` | - | - | LifeBalanceService.Overview | lifeBalanceApi.overview | LifeBalancePage | Connected |
| `PUT /api/life-balance/weights` | - | LifeBalanceService.WeightsDto | LifeBalanceService.Overview | lifeBalanceApi.saveWeights | WeightsCard | Connected |

### E27 · [AssistantController](../../backend/src/main/java/com/dayora/assistant/web/AssistantController.java)

Services: AssistantService, AnswerStream  
Repositories: -  
Tables: -

| Endpoint | Parameters | Request | Response | Frontend function | Used in | Result |
|---|---|---|---|---|---|---|
| `DELETE /api/assistant` | - | - | - | assistantApi.clear | AssistantPage | Connected |
| `GET /api/assistant` | - | - | AssistantService.Conversation | assistantApi.conversation | AssistantPage | Connected |
| `POST /api/assistant/actions/{id}/cancel` | - | - | AssistantService.ActionDto | assistantApi.cancel | AssistantPage | Connected |
| `POST /api/assistant/actions/{id}/confirm` | - | - | AssistantService.ActionDto | assistantApi.confirm | AssistantPage | Connected |
| `POST /api/assistant/chat` | - | AssistantService.ChatRequest | AssistantService.ChatReply | assistantApi.chat | api | Connected |
| `POST /api/assistant/chat/stream` | - | AssistantService.ChatRequest | SseEmitter | stream | api | Connected |

### E28 · [SyncController](../../backend/src/main/java/com/dayora/sync/SyncController.java)

Services: SyncService  
Repositories: SyncReceiptRepository, TransactionRepository  
Tables: sync_receipts, transactions

| Endpoint | Parameters | Request | Response | Frontend function | Used in | Result |
|---|---|---|---|---|---|---|
| `POST /api/sync/transactions` | - | SyncService.SyncRequest | SyncService.Result[] | sendAll.results | offline queue | Connected |

### E29 · [AccountController](../../backend/src/main/java/com/dayora/account/AccountController.java)

Services: DataExport, AccountService, AppClock  
Repositories: UserRepository  
Tables: users

| Endpoint | Parameters | Request | Response | Frontend function | Used in | Result |
|---|---|---|---|---|---|---|
| `POST /api/account/delete` | - | AccountController.DeleteRequest | - | accountApi.delete | YourDataPage | Connected |
| `GET /api/account/export` | format? | - | byte | accountApi.export | YourDataPage | Connected |
