# Class diagram - Sprint 1 domain (E30-02)

This diagram shows accounts and money. All 88 tables are in the [ER model](../er-model.md).

Domain classes and the services that own them. Entities extend `BaseEntity` (UUID id, created/updated) and, when
they belong to one user, `UserOwnedEntity` (adds `userId`).

```mermaid
classDiagram
    class BaseEntity {
        UUID id
        Instant createdAt
        Instant updatedAt
    }
    class UserOwnedEntity {
        UUID userId
    }
    BaseEntity <|-- UserOwnedEntity

    class User {
        String email
        String passwordHash
        String name
        Role role
        boolean enabled
    }
    class UserProfile {
        UserType userType
        IncomeType incomeType
        Integer paydayDay
        String currency
        LocalTime sleepStart
        LocalTime sleepEnd
        Theme theme
        boolean onboardingCompleted
    }
    BaseEntity <|-- User
    UserOwnedEntity <|-- UserProfile
    User "1" -- "1" UserProfile

    class Wallet {
        String name
        Type type
        BigDecimal openingBalance
        boolean archived
    }
    class Category {
        UUID parentId
        String name
        String icon
        String color
        boolean hidden
        boolean system
    }
    class Transaction {
        Type type
        BigDecimal amount
        UUID walletId
        UUID toWalletId
        UUID categoryId
        PaymentMethod paymentMethod
        IncomeType incomeType
        Instant occurredAt
        String note
        String receiptKey
    }
    class Favourite {
        String label
        BigDecimal amount
        int useCount
    }
    UserOwnedEntity <|-- Wallet
    UserOwnedEntity <|-- Category
    UserOwnedEntity <|-- Transaction
    UserOwnedEntity <|-- Favourite
    Category "1" -- "*" Category : sub-categories
    Transaction "*" --> "1" Wallet
    Transaction "*" --> "0..1" Category

    class Budget {
        UUID categoryId
        Period period
        BigDecimal amount
        boolean rollover
        boolean active
    }
    class BudgetMath {
        +window(period, day) Window
        +carried(rollover, amount, prevSpent) BigDecimal
        +progress(amount, carried, spent) Progress
        +reachedThresholds(percent) List
    }
    class BudgetSuggester {
        +suggest(monthlyTotals) Suggestion
    }
    UserOwnedEntity <|-- Budget
    Budget "*" --> "0..1" Category

    class RecurringItem {
        String name
        Direction direction
        BigDecimal amount
        AmountType amountType
        Frequency frequency
        short dueDay
        LocalDate startDate
        LocalDate endDate
        String reminderOffsets
    }
    class BillInstance {
        LocalDate dueDate
        BigDecimal amount
        Status status
        UUID transactionId
    }
    class Recurrence {
        +occurrences(item, from, to) List
        +next(item, day) LocalDate
    }
    UserOwnedEntity <|-- RecurringItem
    UserOwnedEntity <|-- BillInstance
    RecurringItem "1" -- "*" BillInstance

    class SavingsGoal {
        String name
        BigDecimal targetAmount
        LocalDate deadline
    }
    class GoalContribution {
        BigDecimal amount
        LocalDate occurredOn
    }
    SavingsGoal "1" -- "*" GoalContribution

    class ExpenseGroup {
        String name
    }
    class GroupMember {
        String invitedEmail
        Status status
    }
    class SharedExpense {
        UUID paidBy
        BigDecimal amount
        SplitType splitType
    }
    class SharedExpenseShare {
        UUID userId
        BigDecimal shareAmount
    }
    class Settlement {
        UUID fromUser
        UUID toUser
        BigDecimal amount
    }
    class SplitMath {
        +equal(total, members) Map
        +byAmount(total, amounts) Map
        +byPercent(total, percents) Map
        +simplify(net) List
    }
    ExpenseGroup "1" -- "*" GroupMember
    ExpenseGroup "1" -- "*" SharedExpense
    SharedExpense "1" -- "*" SharedExpenseShare
    ExpenseGroup "1" -- "*" Settlement

    class TransactionService {
        +create(userId, req)
        +update(userId, id, req)
        +delete(userId, id)
        +search(userId, filter, page, size)
    }
    class TransactionChangedEvent
    TransactionService ..> TransactionChangedEvent : publishes
    class BudgetAlertListener
    class ReportCacheEvictor
    BudgetAlertListener ..> TransactionChangedEvent : listens
    ReportCacheEvictor ..> TransactionChangedEvent : listens
```
