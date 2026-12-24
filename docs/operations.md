# Operations guide

For the person who runs DayOra: update, go back to the old version, restore, find problems. Installation on AWS:
[deploy/aws/README.md](../deploy/aws/README.md). Backups in detail: [E29](sprint3/e29-security-quality.md#backup-and-restore).

## Update

```bash
sh scripts/backup.sh                    # 1. backup of the database
docker tag dayora:latest dayora:previous   # 2. keep the old version
git pull && docker compose up -d --build   # 3. build and start
curl http://localhost:8091/actuator/health/readiness   # 4. must say "UP"
```

The database is updated automatically at the start (Flyway). Never change a migration file that was already used; write
a new one with the next number.

## Go back to the old version

```bash
docker tag dayora:previous dayora:latest
docker compose up -d --no-build
```

The database can stay as it is: the version before this release also runs on the new database (tested on 24 December
2026 with the changes V34 and V35; V36 only adds indexes). If a later version changes the database in another way,
restore the backup of step 1 with `sh scripts/restore.sh <file> --replace`. Entries made after the backup are then lost.

On AWS a failed deployment goes back by itself. To go back later, use `git revert` for the change and let the deployment
workflow run again.

## Is everything running?

| Check | Meaning |
|---|---|
| `/api/health` | The program runs. It says "UP" even when the database is down |
| `/actuator/health/readiness` | The program can work. Use this one for monitoring |
| `docker compose exec dayora supervisorctl status` | State of each part in the container |
| `docker compose logs dayora` | Messages of all parts |

`/actuator/metrics` shows response times, errors, database connections and memory. It needs a login with the admin role.

**Suggested alarms:** readiness not "UP" for 2 minutes, more than 1 % answers with 5xx, 95 % of the answers slower than
1 s, disk more than 80 % full, no new backup for 26 hours.

## Find a problem

Each answer has a header `X-Request-Id`, and the same number stands in the log:
`docker compose logs dayora | grep <number>`.

| Problem | Likely reason | What to do |
|---|---|---|
| "DayOra can't reach its data" (503) | Database is down | Check `supervisorctl status`; the app recovers by itself |
| Upload or download fails, the rest works | File storage is down, or `S3_PUBLIC_ENDPOINT` is not reachable for the browser | Check the storage and the address |
| Pages work but are slower | Redis is down | Start Redis again; no data is lost |
| No password email | Mail server is not set | Local: test inbox on port 8026. AWS: step 5b of the AWS guide |
| Everybody gets "too many requests" | `TRUSTED_PROXY` is not set behind a load balancer | Set it to the address range of the load balancer |
| The assistant gives only simple answers | No `ANTHROPIC_API_KEY`, or the daily limit is reached | The page shows the used requests |
| The container does not start | A port is used, or a wrong password for the existing data | Read the log; change the port in `.env` |
| Push messages do not arrive | Permission in the browser, or no HTTPS | Push needs HTTPS (except on localhost) |
| The app shows an old version | The browser still has the old one | Press "Reload" in the message, or reload the page |

## Restore after data loss

1. `sh scripts/restore.sh <file> --check` shows whether the backup is complete.
2. `sh scripts/restore.sh <file> --replace` puts it in place and keeps the current database under another name.
3. Log in and compare some amounts.

The backup contains the database, **not the uploaded files.** Locally they are in the volume `dayora_data`; on AWS, S3
keeps deleted files for 30 days.
