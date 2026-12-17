# E08 Smart expense entry - text, voice and receipt photos

| Item | What was built |
|------|----------------|
| E08-01 Natural-language parser | `ExpenseTextParser` reads short sentences such as "lunch 450 at Perera's yesterday cash" or "pickme 1.5k last friday ezcash". It picks up amounts (Rs/LKR, `1,200`, `1.5k`, `300/=`), dates (today, yesterday, weekdays, "on 12th", dd/mm), payment words (cash, card, bank transfer, eZ Cash/FriMi/QR), the merchant ("at"/"from" X) and income words. A date is never set in the future. When there are several numbers, the one marked as money (or else the largest) wins and a warning is shown. |
| E08-02 AI fallback | When the rules find no amount, or the category guess is weak, the sentence goes to Claude through Spring AI (`spring-ai-anthropic`). The model is asked for one strict JSON object and the reply is checked field by field. This is only on when `ANTHROPIC_API_KEY` is set; without it, everything else still works. Default model `claude-opus-5-5` (`DAYORA_AI_MODEL`). |
| E08-03 Auto-categorisation | Per-user Tribuo multinomial naive Bayes over word unigrams and bigrams. It learns from a built-in Sri Lankan student corpus, the user's past year of expenses and their corrections, which carry more weight. Models are cached for 6 hours, rebuilt after each confirm, and retrained nightly at 02:15. The top guess comes with up to three alternatives and a confidence score. |
| E08-04 Learning from corrections | Nothing is saved until the user confirms. If they pick a different category from the suggestion, the sentence and the chosen category are stored in `smart_entry_corrections` and used in the next training. |
| E08-05 Receipt OCR | A photo is read with Tesseract, installed in the backend image and run through stdin/stdout so nothing is written to disk. `ReceiptParser` finds the merchant (top lines), the date and the grand total, skipping sub-total, change and tax lines; if there is no total line it falls back to the largest amount. You can attach the photo as the expense's receipt. Without Tesseract the endpoint returns 503 `OCR_UNAVAILABLE` and the button is disabled. |
| E08-06 Voice input | The browser Web Speech API turns speech into text, which then goes through the same parser. Audio never reaches our server. Supported in Chrome, Edge and Safari; the button is hidden in other browsers. |

**Table (V17):** `smart_entry_corrections`.

**API:** `GET /api/smart-entry/status`, `POST /api/smart-entry/parse`, `POST /api/smart-entry/receipt`
(multipart `file`), `POST /api/smart-entry/confirm` (creates the transaction through `TransactionService`, so
budgets, alerts and reports update as usual).

**Configuration:** `ANTHROPIC_API_KEY` (optional), `DAYORA_AI_MODEL`, `OCR_COMMAND`, `OCR_LANGUAGE`,
`OCR_TIMEOUT_SECONDS`, and `dayora.jobs.smart-entry-retrain` (cron).

**Frontend:** `/smart-entry` (Finance → Smart entry). Type, speak or scan, check and edit the suggestion
(clickable category chips with confidence), then save.

**Tests:** `ExpenseTextParserTest`, `ReceiptParserTest`, `CategoryClassifierTest`, `LlmExpenseParserTest`,
`SmartEntryIT` (OCR mocked, AI off), `smart-entry.test.tsx`.
