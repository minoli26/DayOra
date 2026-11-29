# Sprint 1 user stories - refined (E30-01)

Refined from the product backlog for implementation. Each story keeps its backlog id; "Refinement" lists the
decisions made while building it so reviewers can trace behaviour back to a story.

## Personas

| Persona | Situation | Sprint 1 needs |
|---------|-----------|----------------|
| **Nimal** - undergraduate in a boarding house | Monthly allowance, pays boarding fee, buses and food daily | Record tea/bus in seconds, food budget alerts, boarding fee reminder, share electricity bill |
| **Sachini** - student working part-time | Part-time salary, eats out and uses PickMe when busy | Wallets (cash + bank), see where money goes, savings goal |
| **Kasun** - employee doing an external degree | Salary, rented room, saving for a goal | Recurring bills and subscriptions, salary as recurring income, reports |

## E01 Authentication & profile

| Id | Story | Refinement |
|----|-------|------------|
| E01-01 | Sign up with name, email, password | Email is trimmed and lower-cased; duplicate email returns 409 `EMAIL_TAKEN`; registration logs the user in and opens onboarding |
| E01-02 | Log in securely | Access token 15 min (JWT HS256), refresh token 14 days, opaque and stored hashed; refresh rotates the token; reusing an old refresh token signs out all sessions |
| E01-03 | Log out | Refresh token revoked on the server; browser clears tokens and cached data |
| E01-04 | Reset password by email | Same response for known and unknown emails; link valid 30 min, once; all sessions signed out after reset |
| E01-05 | Stay logged in, private pages protected | Token refreshed one minute before expiry and on any 401 |
| E01-06 | Onboarding | 3 steps; currency fixed to LKR; default categories and a Cash wallet are created at registration |
| E01-07 | Edit profile and preferences | Theme light/dark/system saved to the profile; password change needs the current password |
| E01-08 | Only I can see my data | Other users' ids return 404; `/api/admin/**` needs the ADMIN role |

## E02 Transactions & categories

| Id | Story | Refinement |
|----|-------|------------|
| E02-01 | Record an expense | Amount > 0; if the chosen category has sub-categories, one must be chosen; wallet defaults to the first wallet; time defaults to now |
| E02-02 | Record income | Income type required (allowance, salary, part-time, scholarship, other); no category needed |
| E02-03 | Default categories | Proposal tree plus Rent / Electricity / Water under Boarding so utility bills have a home |
| E02-04 | Custom categories | Two levels; names unique per parent (case-insensitive); in-use categories can only be hidden |
| E02-05 | Edit / delete | Delete asks for confirmation; balances, budgets and reports are computed live so they update at once |
| E02-06 | History | Filters: date range, category (includes sub-categories), type, wallet, amount range, text in note/merchant; 30 per page; day totals are for the whole day |
| E02-07 | Wallets and transfers | Transfer is its own type and never counts as income or expense |
| E02-08 | Quick-add favourites | Tap = record now; expenses repeated 3+ times in 60 days are suggested |
| E02-09 | Receipt photo | JPG/PNG/WebP up to 5 MB, uploaded straight to S3 with a presigned URL |

## E03 Budgets & alerts

| Id | Story | Refinement |
|----|-------|------------|
| E03-01 | Create budgets | Weekly (Mon-Sun) or monthly; per category (includes sub-categories) or overall; one active per category + period |
| E03-02 | Progress | Amber from 80 %, red from 100 %; "per day left" hint |
| E03-03 | Alerts at 50 / 80 / 100 % | Each threshold once per period (database unique key); in-app notification now, push in Sprint 3 |
| E03-04 | Rollover | Only last period's unused amount is carried; never negative |
| E03-05 | Suggested budget | Average of last 3 full months + 1 month of trend (least squares), never below 90 % of the average, rounded up to Rs. 100; explanation shown |

## E04 Recurring payments & income

| Id | Story | Refinement |
|----|-------|------------|
| E04-01 | Recurring payment | Weekly / monthly / yearly; day 31 becomes the last day in short months; fixed or estimated amount |
| E04-02 | Auto bills | Nightly job keeps 60 days of bills generated; "Mark paid" records the expense with the real amount |
| E04-03 | Reminders | Default 3 and 1 days before; configurable; each offset sent once |
| E04-04 | Upcoming payments | Next 30 days list with total, overdue section, FullCalendar month view |
| E04-05 | Recurring income | Next income date comes from pending recurring income, otherwise from the payday in the profile |

## E05 - E07

| Id | Story | Refinement |
|----|-------|------------|
| E05-01..03 | Savings goals | Contributions are virtual (money stays in wallets); required per month = remaining / months left; behind = below the straight line from start to deadline |
| E06-01..03 | Shared expenses | Invitee must accept; members can leave only when settled; splits must add up exactly; creator's share can be recorded as a personal expense |
| E07-01..06 | Reports | Results cached in Redis and cleared on any transaction change; CSV uses the same filters as the history screen and guards against spreadsheet formula injection |
