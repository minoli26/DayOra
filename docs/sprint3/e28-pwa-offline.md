# E28 PWA and offline use

| Item | What was built |
|------|----------------|
| E28-01 Responsive | Playwright opens every page at 360, 768 and 1280 px and fails when the page scrolls sideways or something is cut off. It found five pages that were too wide (clock, reports, transactions, bills, categories); they were fixed in the shared page header and grid styles. |
| E28-02 Installable | Web manifest, icons (including maskable and Apple) and a Workbox service worker that caches the app shell. A new version waits until the user taps "Update", so a half-filled form is never lost. |
| E28-03 Offline entry | Expenses added, changed or deleted without a connection go into an IndexedDB queue. The top bar shows "Offline" and "n pending sync"; the page **App and offline** lists the waiting entries. Categories, wallets and recent transactions stay readable. |
| E28-04 Sync | The queue is sent when the connection returns, when the tab becomes visible, every minute while entries wait, and through Background Sync where the browser has it. |

**API:** `POST /api/sync/transactions` takes up to 50 changes and answers each one with `APPLIED`, `REPLACED_NEWER`,
`KEPT_SERVER`, `GONE` or `REJECTED`. `POST /api/transactions?clientId=` is safe to repeat.

**Migration (V27):** `sync_receipts` remembers the client ids already handled.

**Design notes**

- The browser creates the id of each change, so sending it twice (lost answer, two tabs) saves it once.
- Last write wins, by the time of the change. The user is told when a change replaced, or lost against, one from
  another device. The server corrects wrong device clocks with the time the batch was sent.
- The service worker never caches API answers. The few that are needed offline are kept per user in IndexedDB and
  deleted at logout. Unsent entries stay until the same person logs in again.
- "Offline" also appears when requests fail although the browser claims to be online.
- Only transactions work offline. Other changes show "DayOra can't reach the server".

**Tests:** `SyncConflictTest`, `SyncIT`, `offline.test.tsx`, and in a browser `e2e/responsive.spec.ts` and
`e2e/offline.spec.ts`:

```bash
RATE_LIMIT_REQUESTS=100000 docker compose up -d --build
docker compose run --rm backend --demo-seed
cd frontend && npx playwright install chromium && npm run e2e
```

Installing and offline use need HTTPS or `localhost`.
