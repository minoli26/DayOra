# Privacy and data retention

What DayOra stores about a person, how long, and how it is deleted. For the team and for questions from users.

## What is stored and for how long

| Data | Kept |
|---|---|
| Account, profile, money, study, work, personal and calendar data | Until the user deletes the entry or the account |
| Lecture files, receipts, card pictures | Until the entry is deleted; the file follows within minutes. On AWS deleted files can be brought back for 30 days |
| Text and search data of lecture files | Deleted together with the file |
| Conversations with the assistant | Until the user clears them or deletes the account |
| Saved AI answers | At most 24 hours |
| Login sessions | 14 days after the last use |
| Password reset links | Until they expire or are used; the record is deleted in the night after |
| Backups | 14 days |

## What leaves the app

- **AI (only with an API key):** the question or the needed parts of lecture notes go to Anthropic. Names, email
  addresses, phone, card and account numbers are removed first. Without a key nothing is sent.
- **Push messages:** encrypted, through the push service of the browser.
- **Emails:** through the mail service of the installation.

There are no advertising or tracking services.

## Rights of the user

Page **Your data** in the menu of the profile:

- **Download** everything as JSON or CSV. Passwords, tokens and keys are not included.
- **Delete the account** after entering the password. It ends all sessions and deletes the data at once. The files
  follow; if the storage is not available, a job tries again.

**Exception:** expenses shared in a group are also records of other people. They stay, under the name "Deleted user".

**Backups:** a deleted account is still in older backups for up to 14 days. After restoring a backup, delete accounts
again that were deleted in the meantime.

## Logs

Logs contain technical messages and internal user numbers, but no passwords, tokens, amounts or texts of the user.
