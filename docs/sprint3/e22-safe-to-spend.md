# E22 Safe-to-Spend and cash-flow forecast

| Item | What was built |
|------|----------------|
| E22-01 Calculation | `(balance - bills before next income - reservations - goal savings - buffer) / days to next income` in `SafeToSpendCalculator`, plain Java with unit tests. Without a known income date a period is assumed and the page says so. If the result is negative the limit is 0 and the missing amount is shown. |
| E22-02 Live | Cached in Redis (`cashFlow`) and dropped after every finance change. Shown in "For you" on the dashboard and in a short notice after an expense is added. |
| E22-03 Settings | Safety buffer, and a switch per savings goal. |
| E22-04 Forecast | Exponential smoothing, separate for weekdays and weekends, with a configurable factor. With less than 4 weeks of data the defaults below are used. |
| E22-05 Chart | Actual line, projected line until the next income and a marker for each bill, plus a table of the same data. |
| E22-06 Shortage | "You will be Rs. X short on <date>" as an insight, with a lower daily limit that avoids it. If bills alone cause the shortage, the insight says that instead. |

**Tables (V25):** `cash_flow_settings`, `cash_flow_excluded_goals`, and the rules `CASH_SHORTAGE` and `CASH_SHORTAGE_BILLS`.

**API:** `GET /api/safe-to-spend`, `GET /api/cash-flow`, `GET|PUT /api/safe-to-spend/settings`.

**Settings:** `dayora.forecast.default-weekday` (600) and `dayora.forecast.default-weekend` (800), in rupees a day.

**Design notes**

- All money figures come from tested Java code; no LLM is involved.
- The frontend announces a saved expense with the `dayora:expense-added` window event, so the transaction screens don't
  depend on this feature.

**Tests:** `CashFlowMathTest`, `CashFlowIT`, `safe-to-spend.test.tsx`.
