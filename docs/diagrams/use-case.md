# Use case diagram (E30-02)

Mermaid has no UML use-case notation, so actors are drawn as rounded boxes and use cases as stadium shapes inside
the system boundary.

```mermaid
flowchart LR
    student([Student])
    worker([Working person])
    roommate([Roommate])
    admin([Admin])
    scheduler([Scheduler - nightly job])
    mail([Email service])
    storage([Object storage S3])

    subgraph DayOra [DayOra - Sprint 1]
        direction TB
        uc1([Register / log in / log out])
        uc2([Reset password])
        uc3([Complete onboarding])
        uc4([Edit profile and theme])
        uc5([Record expense or income])
        uc6([One-tap favourite])
        uc7([Attach receipt photo])
        uc8([Manage categories])
        uc9([Manage wallets and transfer])
        uc10([Search history])
        uc11([Create budget])
        uc12([Receive budget alert])
        uc13([Add recurring payment or income])
        uc14([Mark bill paid])
        uc15([Receive due reminder])
        uc16([Manage savings goal])
        uc17([Split a shared bill])
        uc18([Settle up])
        uc19([View reports])
        uc20([Export PDF or CSV])
        uc21([List users])
    end

    student --- uc1 & uc3 & uc5 & uc6 & uc10 & uc11 & uc13 & uc16 & uc17 & uc19
    worker --- uc1 & uc4 & uc5 & uc7 & uc9 & uc13 & uc14 & uc19 & uc20
    roommate --- uc17 & uc18
    admin --- uc21
    uc2 --- mail
    uc7 --- storage
    scheduler --- uc14
    scheduler --- uc15
    uc5 -. "triggers" .-> uc12
    uc1 -. "includes" .-> uc2
    uc5 -. "extends" .-> uc7
```
