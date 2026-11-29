# Sequence diagrams (E30-02)

## Login and silent token refresh (E01-02, E01-05)

```mermaid
sequenceDiagram
    actor U as User
    participant W as React app
    participant A as AuthController
    participant S as AuthService
    participant DB as PostgreSQL

    U->>W: email and password
    W->>A: POST /api/auth/login
    A->>S: login()
    S->>DB: find user by email
    S->>S: BCrypt matches?
    S->>DB: save SHA-256 hash of refresh token
    S-->>W: access JWT, 15 min, and refresh token
    Note over W: 1 min before expiry, or on any 401
    W->>A: POST /api/auth/refresh
    A->>S: refresh()
    S->>DB: revoke old token, store new one
    S-->>W: new access and refresh token
    W->>W: retry the original request
```

## Record an expense and get a budget alert (E02-01, E03-03)

```mermaid
sequenceDiagram
    actor U as User
    participant W as React app
    participant TC as TransactionController
    participant TS as TransactionService
    participant DB as PostgreSQL
    participant L as BudgetAlertListener
    participant BS as BudgetService
    participant N as NotificationService
    participant R as Redis cache

    U->>W: tap favourite "Lunch - Rs. 650"
    W->>TC: POST /api/favourites/id/use
    TC->>TS: create(expense)
    TS->>DB: insert transaction
    TS-->>R: TransactionChangedEvent -> evict report cache
    TS-->>TC: TransactionDto
    TC-->>W: 201 Created
    Note over TS,L: after commit
    TS-)L: TransactionChangedEvent
    L->>BS: evaluateAlerts(user)
    BS->>DB: spent this period per budget
    BS->>DB: insert budget_alert ON CONFLICT DO NOTHING
    alt threshold newly reached
        BS->>N: notify("Food budget 80% used")
    end
    W->>W: refresh balance, budgets, bell count
```

## Recurring bill: generate, remind, pay (E04-02, E04-03)

```mermaid
sequenceDiagram
    participant J as RecurringJobs (Spring Scheduler)
    participant RS as RecurringService
    participant DB as PostgreSQL
    participant N as NotificationService
    actor U as User
    participant TS as TransactionService

    J->>RS: 00:30 generateAll()
    RS->>DB: insert bills for next 60 days (idempotent)
    J->>RS: 08:00 sendDueReminders()
    RS->>DB: pending bills due in 3 or 1 days
    RS->>DB: record reminder (once per offset)
    RS->>N: "Boarding fee due in 3 days"
    U->>RS: POST /api/bills/id/settle with amount
    RS->>TS: create expense
    RS->>DB: bill status = PAID, link transaction
```

## Upload a receipt with a presigned URL (E00-10, E02-09)

```mermaid
sequenceDiagram
    participant W as React app
    participant API as Backend
    participant S3 as S3 / SeaweedFS

    W->>API: POST /api/transactions/id/receipt/upload-url
    API->>API: check owner, type and size, build key under users/userId/receipts
    API-->>W: presigned PUT URL and key
    W->>S3: PUT file
    W->>API: PUT /api/transactions/id/receipt with key
    API-->>W: transaction with presigned GET receiptUrl
```
