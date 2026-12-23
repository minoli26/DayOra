# Usability testing with the System Usability Scale (E30-04)

The study has not been run yet: this is the protocol, the questionnaire and the scoring. Results are filled in
after the sessions; nothing here is a result.

## Plan

- **Participants:** 5–8 university students who work part-time (the target users), not involved in the project.
  Five users find most usability problems (Nielsen); eight give a more stable SUS mean.
- **Setting:** 30 minutes each, on their own phone or a laptop, against the demo account
  (`docker compose run --rm backend --demo-seed`), think-aloud, the observer only takes notes.
- **Consent:** participants are told what is recorded (task success, time, comments, the questionnaire; no
  screen recording, no personal data), that they can stop at any time, and that results are reported without
  names (P1, P2, …).

## Tasks

| # | Task | Success when |
|---|------|--------------|
| 1 | Add an expense of Rs. 650 for lunch today. | The expense is in Transactions with a food category. |
| 2 | Find out how much you can safely spend per day until the next income. | They say the amount shown on Safe to spend or Today. |
| 3 | You have a lab report due in 3 days. Let DayOra plan study time for it and put it in your calendar. | Blocks are accepted in Study planner and appear in the calendar. |
| 4 | Check whether busy weeks change your spending and what you could put aside for the next one. | They find the heavy-week warning or the correlation on Time & money. |
| 5 | Find your weakest life area this week and what DayOra suggests. | They read the suggestion on Life balance. |
| 6 | Ask the assistant whether you can afford headphones for Rs. 8,500. | They get the YES / TIGHT / NO answer. |
| 7 | Make a quiz from a lecture file and answer two questions. | A quiz attempt is saved. |

Record per task: success (yes / with help / no), time, errors, comments.

## Questionnaire (after the tasks)

Answer 1 (strongly disagree) to 5 (strongly agree):

1. I think that I would like to use DayOra frequently.
2. I found DayOra unnecessarily complex.
3. I thought DayOra was easy to use.
4. I think that I would need the support of a technical person to be able to use DayOra.
5. I found the various functions in DayOra were well integrated.
6. I thought there was too much inconsistency in DayOra.
7. I would imagine that most people would learn to use DayOra very quickly.
8. I found DayOra very cumbersome to use.
9. I felt very confident using DayOra.
10. I needed to learn a lot of things before I could get going with DayOra.

Two extra questions for the insight usefulness analysis (E30-06): "Which suggestion or warning was most useful to
you, and why?" and "Was any suggestion wrong or not useful?"

## Scoring

Enter the answers in `docs/evaluation/sus-responses.csv` and run:

```bash
node scripts/sus-score.mjs docs/evaluation/sus-responses.csv
```

Per item: odd items contribute answer − 1, even items 5 − answer; the sum × 2.5 gives 0–100. The script prints
each participant's score, the mean, standard deviation, 95% confidence interval (t distribution) and the adjective
grade (Bangor et al., 2009: ≥ 85 excellent, ≥ 72 good, ≥ 52 OK). 68 is the average across many studies, so the
target for DayOra is a mean above 68. `node scripts/sus-score.mjs --selftest` checks the scoring (also in CI).

## Results

_To be filled in after the sessions: table of SUS scores, task success rates, the main problems found and what was
changed because of them._
