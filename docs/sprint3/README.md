# Sprint 3 - epic notes

Each Sprint 3 epic lives on its own branch and adds one file here. The file lists the backlog items, the
tables, the API and how to test the epic.

| Epic | Branch | Notes | Flyway |
|------|--------|-------|--------|
| E18 Unified calendar | `feature/E18-unified-calendar` | [e18-unified-calendar.md](e18-unified-calendar.md) | V21 |
| E19 Notifications | `feature/E19-notifications` | [e19-notifications.md](e19-notifications.md) | V22 |
| E20 Today dashboard | `feature/E20-today-dashboard` | [e20-today-dashboard.md](e20-today-dashboard.md) | V23 |
| E21 Smart insights | `feature/E21-smart-insights` | [e21-smart-insights.md](e21-smart-insights.md) | V24 |
| E22 Safe to Spend | `feature/E22-safe-to-spend` | [e22-safe-to-spend.md](e22-safe-to-spend.md) | V25 |
| E23 Anomaly detection | `feature/E23-anomaly-detection` | [e23-anomaly-detection.md](e23-anomaly-detection.md) | V26 |
| E28 PWA and offline | `feature/E28-pwa-offline` | [e28-pwa-offline.md](e28-pwa-offline.md) | V27 |
| E29 Security and quality | `feature/E29-security-quality` | [e29-security-quality.md](e29-security-quality.md) | V28 |

## Merge order

Merge in the order of the table. A branch that builds on an earlier epic carries identical copies of the
files it needs, so it builds and passes CI on its own. When the earlier branch is merged first, the copies
match and git merges them without conflicts.

E18 also carries the Sprint 3 platform changes shared by every later branch: backend and frontend
dependencies, `application.yml`, `docker-compose.yml`, `.env.example` and the nginx proxy.

Two files change again later, so git reports a conflict in them. Keep the version of the branch being merged
(`git checkout --theirs <file>`, then `git add <file>`):

| When merging | File |
|--------------|------|
| E28 | `frontend/vite.config.ts` |
| E29 | `frontend/nginx.conf` |
