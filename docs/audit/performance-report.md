# Performance report

Measured on 24 December 2026 on a laptop with Windows 11 and Docker Desktop. The whole app ran in one container and the
measuring program on the same computer, so **the time over a real network is not included.**

## Targets

| Target of the proposal | Result | Met? |
|---|---|---|
| Dashboard in under 2 seconds | 95 % of the requests under 0.2 s, once the server is warm | Yes, for the server part |
| Normal API answer in under 500 ms | 95 % under 70 ms (all except Today), Today under 220 ms | Yes, when warm. **No in the first minute after a start:** Today up to 864 ms |
| Record an expense in under 5 seconds | Quick add needs one tap; saving takes a fraction of a second | Yes, but not measured with real users |

## Load test

`node scripts/load-test.mjs 20 40`: 20 users at the same time for 40 seconds, demo account with 799 transactions,
no failed requests. Three runs each; the first one starts with a cold server.

| 95 % faster than | Before | After |
|---|---|---|
| Dashboard, run 1 (cold) | 589 ms | 864 ms |
| Dashboard, run 2 | 192 ms | 220 ms |
| Dashboard, run 3 | 178 ms | 190 ms |
| All other APIs, warm | under 70 ms | under 70 ms |

The audit did **not** make the dashboard faster. The differences are within the normal variation of a laptop. The cold
start matters only for the first users after an update; on AWS, new servers should get a few requests before users
reach them.

**With much data:** 201 users, 1,000,801 transactions and 100,000 calendar entries.

| Request | Time |
|---|---|
| Dashboard | median 53 ms, 95 % under 99 ms |
| Other APIs | 95 % under 41 ms |
| Reports | 19 to 39 ms |
| PDF report | 0.29 s |
| Time and money | 0.25 s |
| Life balance | 0.36 s |
| Download of all data (3 MB) | 0.24 s |

## Improvements

| Topic | Before | After |
|---|---|---|
| Program code at the first start (F-19) | 748 kB (205 kB compressed) | 308 kB (87 kB compressed) |
| Page while Redis is down (F-52) | 4 to 10 s, and slow for 30 s after its return | 0.02 to 0.5 s |
| Answer while the database is down (F-53) | 30 s, "error 500" | 5 s, clear message |
| Delete an account with 5,000 transactions and 24,000 bills (F-54) | 6.8 s | 0.26 s |
| Update of the database from version 33 to 35 with demo data | - | 65 ms |

## Checked, not changed

- **One query per budget (F-23):** the page needs 22 ms, so a change has no benefit.
- **Download for offline use:** 1,941 kB instead of 1,876 kB, because the pages are now separate files. It runs in the
  background.

## Not measured

Real phones, slow mobile networks, AWS servers, and the time of real AI answers.
