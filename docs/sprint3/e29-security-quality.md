# E29 Security and quality

| Item | What was built |
|------|----------------|
| E29-01 OWASP | All input is validated with Bean Validation, database access uses bound parameters, React escapes output. nginx sends a Content-Security-Policy that allows scripts only from this server, plus HSTS (over HTTPS), `nosniff`, `X-Frame-Options`, `Referrer-Policy` and `Permissions-Policy` on every page and file. CORS accepts only the listed origins. |
| E29-02 Login limit | After 5 wrong passwords the login is locked for 15 minutes (`429` with `Retry-After`). All requests are limited per user (600 a minute) and per address without a login (120 a minute). |
| E29-03 Your data | Page **Your data**: download everything as JSON or as CSV files in a ZIP, and delete the account after entering the password. |
| E29-04 Backups | RDS template with automated backups, plus backup and restore scripts for the Docker stack. See below. |
| E29-05 Speed | Indexes on the user and date columns, and a load test with targets. See below. |
| E29-06 Accessibility | A test reads the theme colours and checks 4.5 : 1 contrast (WCAG AA) in light and dark mode. Teal, green, amber and red of the light theme were darkened for it. Dialogs keep the keyboard focus until they close. Light, dark and system themes and reduced motion exist since E00. |
| E29-07 Browsers | `e2e/quality.spec.ts` runs in Chromium (Chrome, Edge), Firefox and WebKit (Safari). |

**API:** `GET /api/account/export?format=JSON|CSV`, `POST /api/account/delete`.

**Migration (V28):** indexes and `pending_file_deletions`.

**Settings:** `RATE_LIMIT_REQUESTS`, `RATE_LIMIT_ANONYMOUS`, `LOGIN_ATTEMPTS`, `LOGIN_LOCK_MINUTES`, `TRUSTED_PROXY`.
Behind a load balancer set `TRUSTED_PROXY` to its address range. Otherwise every visitor appears to have the load
balancer's address and shares one limit.

**Design notes**

- Uploaded files are listed for deletion in the same transaction that deletes the account. A job deletes them from
  storage and tries again after a failure, so no file is forgotten.
- Expenses shared with a group are also other people's records. They stay, under the name "Deleted user".
- The export leaves out password hashes, tokens and push keys.

## Backup and restore

```bash
sh scripts/backup.sh                     # writes backups/dayora-<date>.dump, keeps 14 days
sh scripts/restore.sh <file> --check     # restores into a temporary database and compares the row counts
sh scripts/restore.sh <file> --replace   # replaces the live database, keeps the old one under another name
```

A daily backup with cron: `0 2 * * * sh /path/to/dayora/scripts/backup.sh`. Copy the files to another machine as well.
Uploaded files are not part of the database backup; in production S3 keeps deleted and
replaced files for 30 days (versioning in `deploy/aws/app.yml`).

**Production (AWS RDS):** `deploy/rds-postgres.yml` creates the database with automated backups (14 days, any second
can be restored), encryption and deletion protection. To restore:

1. `aws rds restore-db-instance-to-point-in-time --source-db-instance-identifier <old> --target-db-instance-identifier dayora-restored --restore-time <UTC time>` with the same subnet and security groups.
2. Connect to the new instance and compare a few row counts and the newest transactions.
3. Set `DB_URL` of the backend to the new endpoint and restart it.
4. Delete the old instance only when the app works; it leaves a last snapshot.

Repeat the restore test every three months. Last test: 24 December 2026 with the Docker stack, both `--check`
(90 tables, 1,793 rows, all equal to the live database) and `--replace` after deleting data: every table was identical. The RDS steps have not been run yet,
because there is no AWS environment so far.

## Load test

```bash
RATE_LIMIT_REQUESTS=100000 docker compose up -d      # all virtual users share the demo account
node scripts/load-test.mjs 20 40                     # users, seconds
```

Newer results, also with a million transactions: [performance report](../audit/performance-report.md).

Result on 19 December 2026 (laptop, Docker stack, demo data, 20 users for 40 s, no failed requests):

| Measured | Median | 95 % faster than | Target |
|----------|--------|------------------|--------|
| Dashboard, all requests together | 108 ms | 279 ms | 2 s |
| Slowest single API (`/api/today`) | 108 ms | 279 ms | 500 ms |
| Calendar, five weeks | 74 ms | 127 ms | 500 ms |
| Transactions, list and search | 30 ms | 54 ms | 500 ms |
| All other APIs | 20-38 ms | 37-72 ms | 500 ms |

With only 2 processor cores for the server (10 users) the medians stay at 24-75 ms, but 95 % of `/api/today` took up to
905 ms, which misses the 500 ms target. Right after a start the server needs a minute or two of use to reach full speed.

On GitHub the load test only fails on failed requests, because shared runners are too uneven for time limits.

It measures server answers, without the time the browser needs to draw the page. The demo account holds a few months of
data, so repeat the test with more data before launch.

## Tests

`SecurityIT`, `RateLimitTest`, `AccountIT`, `DataExportTest`, `contrast.test.ts`, `account.test.tsx` and in the browser:

```bash
cd frontend && npx playwright install chromium firefox webkit && npx playwright test -c e2e/browsers.config.ts
```

Safari's engine moves only between form fields with Tab by default, so the keyboard tests run in Chromium and Firefox.
