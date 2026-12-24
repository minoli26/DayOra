# Security report

Defensive check of DayOra against the OWASP Top 10 and the OWASP API Security Top 10, 24 December 2026. All tests ran on
a local copy with test accounts.

## Result

No critical weakness was found. All confirmed weaknesses are fixed. **The app is not proven to be free of weaknesses:**
nobody outside the team has tested it, and the AWS installation does not exist yet.

## Fixed weaknesses

| ID | Severity | Weakness | OWASP | Proof of the fix |
|---|---|---|---|---|
| F-05 | High | Access token worked after logout, password change and account deletion | API2 Broken authentication | `SessionSecurityIT`, `LiveUpdatesIT` |
| F-47 | High | Outdated server libraries: 143 known warnings, 67 critical or high | A06 Vulnerable components | Scan: 21 left, see below |
| F-04 | High | Two tabs used one refresh token at the same time | API2 | `SessionSecurityIT`, `session.test.ts` |
| F-09 | Medium | Login time showed which emails exist | API2 | `SessionSecurityIT` |
| F-10 | Medium | Older reset links stayed valid | API2 | `SessionSecurityIT` |
| F-22 | Medium | File type was trusted from the browser | A04 Insecure design | `StoredFilesIT` |
| F-27 | Medium | One AI feature had no daily limit | API4 Resource consumption | `AiFeaturesIT` |
| F-28 | Medium | Reset mails and password guesses in the settings had no limit of their own | API4 | `SessionSecurityIT` |
| F-29 | Medium | Outdated React Router | A06 | `npm audit --omit=dev`: 0 |
| F-30 | Medium | A few slow AI requests could block the database | API4 | `AiFeaturesIT` |
| F-32 | Medium | Text in a lecture file could act as an instruction to the AI | LLM01 Prompt injection | `NotesAnswererTest` |
| F-37 | Medium | Files stayed in storage after a module was deleted | Privacy | `StoredFilesIT` |

Details are in the [audit report](audit-report.md).

## What was checked

| Topic | Result | Evidence |
|---|---|---|
| Login needed everywhere | Yes, except login and health check | `IsolationIT.everyEndpointNeedsALogin` calls every endpoint |
| User A and user B | B cannot read, change, delete or download anything of A | `IsolationIT`: ids in the address and in the body, lists, files, note search, assistant; `LiveUpdatesIT`: live messages |
| Admin functions | Only with the admin role; adding `/` or `;x=1` to the address does not help | Requests by hand: 401 and 403 |
| Passwords | BCrypt; never in answers, export or logs | Code, `AccountIT` |
| Tokens | Signature, sender, expiry and session are checked; refresh tokens are used once and stored only as a hash | `JwtServiceTest`, `SessionSecurityIT` |
| Reset links | Expire, work once, limited per person | `SessionSecurityIT` |
| Login limit | 5 wrong passwords lock the login for 15 minutes; requests are limited | `RateLimitTest`, `SecurityIT` |
| SQL injection | Values are always bound parameters | Code review of all own queries |
| Cross-site scripting | React escapes text; the Content-Security-Policy allows only own scripts | `quality.spec.ts`, `SecurityIT` |
| Cross-site request forgery | Not applicable: the token is sent in a header, not in a cookie | Code |
| Requests to foreign servers | Users cannot give the server an address to open, except push services | Code |
| Too many fields in a request | Only the fields of the request class are used | Code |
| Files | Private, own folder per user, links expire, type and size checked | `StorageServiceTest`, `StoredFilesIT`, `MaterialIT` |
| AI | Names, emails and numbers are removed before sending; actions need "Confirm" | `PrivacyFilterTest`, `AssistantAiIT` |
| Error messages | No internal details | `SessionSecurityIT`, `OutageTest` |
| Secrets | None in the repository; production does not start without its own secret | Search, `application-prod.yml` |

## Remaining library warnings

The scan with the OSV database still lists 21 warnings, 13 of them critical or high. Most have a fix only in the next
major version (Spring 7, Spring Boot 4). They concern functions that DayOra does not use:

| Library | Warning about | Why DayOra is not affected |
|---|---|---|
| Spring MVC, Web, WebFlux | Functional event streams, fragments, XSLT views, Jetty, WebFlux | Not used; the assistant stream uses another class |
| Spring Boot | Access rules built with its own request matchers and a `/` at the end | DayOra uses fixed paths; tested with `/`: 401 and 403 |
| Spring Beans | Growing lists in form data | Requests are JSON, not forms |
| Spring Security | Rules from text expressions, comparison time | No such rules; tokens are found by their hash |
| jjwt | Very large encrypted tokens | Only signed tokens are read; an encrypted one gives 401 |
| JLine | Text console | Not started by the app |

The frontend has 0 warnings in the shipped code and 8 in development tools.

## Accepted risks

| Risk | Reason |
|---|---|
| The login data is in the browser's local storage, so a script inside the page could read it | Needed for offline use. The Content-Security-Policy blocks foreign scripts, and access tokens live 15 minutes |
| Registration says when an email is already used | Clear message for users; requests are limited |
| Logged-out tokens from before this version work for up to 15 minutes after the update | Only once, during the update |
| If Redis fails on a setup with several servers, a token that was ended on another server can work until it expires (at most 15 minutes) | The app stays usable; refresh tokens are checked in the database and are not affected |
| The AWS role in the template has wide rights | Must be narrowed before real use |

## Recommendations

1. Plan the move to Spring Boot 4; version 3.5 gets no more free updates.
2. Switch on Dependabot in GitHub, so new warnings are seen automatically.
3. Use HTTPS on AWS from the first day; the template needs your domain and certificate.
4. Let somebody outside the team test the app before many people use it.
