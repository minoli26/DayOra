# E27 Conversational AI assistant

Branch `feature/E27-ai-assistant` · builds on E12 (`ai/llm` gateway), safe-to-spend (cash flow), savings goals,
transactions, personal tasks and the unified calendar (E18) · migration `V33__assistant.sql`. Page: **Assistant**
(`/assistant`).

| Item | What was built |
|------|----------------|
| E27-01 LLM integration | Claude through Spring AI (`AnthropicChatModel`), the small model by default (`dayora.assistant.tier`, 700 output tokens), timeout from `dayora.ai.timeout-seconds`. The API key only comes from `ANTHROPIC_API_KEY`. The system prompt says that every number must come from a tool, that "can I afford" always uses the affordability tool, and that changes are only proposed. Without a key, when the limit is used up or when the model fails, `RuleAssistant` answers the common questions with the same tools, so the page always works. |
| E27-02 Chat interface | Conversation stored in `assistant_messages` (survives reloads, last 60 shown, can be cleared). The answer appears while it is written (Server-Sent Events; if the connection does not allow it, the whole answer comes at the end). Suggested questions, typing indicator, Enter to send, a label on each answer saying where it came from (Claude / built-in / saved answer) and which tools gave the numbers. |
| E27-03 Function calling | Spring AI `@Tool` methods in `UserTools`, created per request **bound to the user id**, so the model cannot ask about anybody else: `getSpendingSummary`, `getSafeToSpend`, `checkAffordability`, `findFreeTime`, `getUpcomingDeadlines`, `proposeExpense`, `proposeTask`. Write tools only create an `assistant_actions` row; the expense or task is created when the user presses **Confirm** (row-locked; can't be confirmed twice; 404 for other users). Expenses get a matching sub-category ("Food" → its first sub-category, otherwise "Other"). |
| E27-04 Affordability check | `Affordability` (pure arithmetic, not the model): with the free money until the next income (safe-to-spend after bills, savings and the buffer), YES when the new daily limit stays ≥ 60% of the current one, TIGHT below that, NO when it costs more than is free. For NO it says how many days the nearest savings goal moves back (shortfall ÷ what the goal needs per day). |
| E27-05 Privacy layer | `PrivacyFilter` replaces the user's names, e-mail addresses, phone numbers, card or account numbers and NIC numbers with placeholders in the history, in the question **and in every tool result** before they reach the model. Tools return summaries only (totals, categories, free times, titles), never notes, merchants or account details. Only the last 8 turns from the last 6 hours are sent. Privacy notice on the page. |
| E27-06 AI cost control | `GuardedLlmGateway` (`@Primary`, so it covers **every** AI feature: quizzes, flashcards, explanations, the assistant): identical requests are answered from `ai_cache` (`dayora.ai.cache-hours`, default 24 h, purged nightly) and the others count against a per-user daily limit in `ai_usage` (`dayora.ai.daily-limit`, default 60; one atomic upsert). Assistant answers are cached only for standalone questions and with a key that includes a data version, so a cached answer never outlives an expense added afterwards; answers that proposed a change are never cached. Usage meter on the page. |

**API:** `GET /api/assistant` (messages, usage, suggestions); `POST /api/assistant/chat` `{message}` (1–1000 chars) and
`POST /api/assistant/chat/stream` (same request, answer in parts);
`POST /api/assistant/actions/{id}/confirm` and `/cancel`; `DELETE /api/assistant`.

**Tests:** `PrivacyFilterTest`, `AffordabilityTest`, `RuleAssistantTest` (amounts, routing to the right tool, changes only
proposed), `GuardedLlmGatewayTest` (cache, limit, store), `AssistantIT` (built-in answers, confirm saves, can't confirm
twice or for another user, clear), `assistant.test.tsx`. CI: `.github/workflows/e27-ai-assistant.yml`.
