# E23 Anomaly and pattern detection

The analyses are fact sources for the insight engine (E21). Thresholds are rule parameters in the database.

| Item | What was built |
|------|----------------|
| E23-01 Unusual expense | Flagged when the amount is at least 3 standard deviations above the category average **and** above `Q3 + 1.5 x IQR`, at least Rs. 500, with 8 or more earlier expenses to compare. The insight asks the user to confirm, or to correct amount and category in place. |
| E23-02 Rising trend | Rolling 7-day totals per category. Three or more weeks in a row, each at least 5% higher, with a total rise of 25% and Rs. 300. Shows a chart and a suggested weekly budget that one tap creates. |
| E23-03 Time patterns | Expenses counted per time band and weekday, weekend or single day. Reported only when at least half of 10+ expenses fall in one slot and a binomial test (Bonferroni-corrected) gives a probability under 1%. |
| E23-04 Subscriptions | Three or more payments to the same merchant, 26 to 35 days apart, amounts within 3%. One tap creates the recurring payment. |
| E23-05 Nightly job | `AnalyticsJob` runs at 02:00 for each user and stores the results as insights. One user's failure doesn't stop the others. |

**Migration (V26):** the rules `UNUSUAL_EXPENSE`, `SPENDING_TREND`, `TIME_PATTERN` and `SUBSCRIPTION`. No new tables.

**Setting:** `dayora.jobs.analytics` (cron, default `0 0 2 * * *`).

**Design notes**

- The checked expense is left out of its own comparison; otherwise one huge amount would raise the average and hide itself.
- Paid bills are excluded, because they are planned.
- The unusual-expense check also runs right after a transaction changes, so typing mistakes surface at once.
- A time pattern is compared with the user's other spending. Someone who buys everything in the evening has no special
  habit in one category. Categories named after a meal are skipped.

**Tests:** `AnalyticsRulesTest` (rules read from the migration), `AnalyticsIT` (job, one-tap actions, demo account),
`analytics.test.tsx`.
