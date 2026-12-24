# DayOra evaluation report

Generated 2026-12-24 from the account's own data. The demo account uses generated data, so these numbers show that the methods work; they are not results of real students.

## 1. Daily spending forecast (E22, exponential smoothing)

Rolling-origin backtest: for each of the last 28 days the forecast only sees the days before it.

| Method | MAE per day |
|---|---|
| DayOra forecast (α = 0.30, weekday/weekend) | Rs. 1,037 |
| Baseline: average of the previous 28 days | Rs. 1,066 |
| Baseline: same day last week | Rs. 1,450 |

Test days: 28. Beats both baselines: yes.

## 2. Unusual expense detection (E23, z-score and Tukey fence)

Each category with at least 9 expenses gets one injected anomaly (a multiple of its median, at least Rs. 500); every real expense is checked against the others (leave-one-out). Real expenses that are flagged count as false positives, although some may be genuinely unusual.

| Injected size | Recall | Precision | False-positive rate |
|---|---|---|---|
| 2 × median | 55% (6/11) | 86% | 0.1% (1/770) |
| 3 × median | 82% (9/11) | 90% | 0.1% (1/770) |
| 5 × median | 100% (11/11) | 92% | 0.1% (1/770) |

## 3. Weekly spending model (E25, linear regression on busyness)

Trained on 12 weeks, tested on the last 4.

| Method | MAE per week |
|---|---|
| Model: spending = a + b × busyness (R² 0.31) | Rs. 4,652 |
| Baseline: average week | Rs. 3,055 |

Beats the baseline: no.

**What this means:** the day before, the same test gave Rs. 3,662 for the model and Rs. 3,917 for the average, so the
model was better then. Four test weeks are too few for a safe answer. DayOra therefore says "Not better than the average
yet" on the page, and the heavy-week warning uses real past weeks, not this model. Repeat the test with real data of
several months.

## 4. Insight usefulness (E21, all users, counts only)

| Insight type | Shown | Rated | Rated useful | Acted on | Dismissed |
|---|---|---|---|---|---|
| SPENDING | 6 | 0 | – | 0 | 0 |
| SUBSCRIPTION | 3 | 0 | – | 0 | 0 |
| BUDGET | 2 | 0 | – | 0 | 0 |
| DEADLINE | 1 | 0 | – | 0 | 0 |

Usefulness is the share of rated insights marked useful; insights nobody rated are not counted.
