# E13 AI flashcards and due reviews

Branch `feature/E13-ai-flashcards` · builds on E12 (indexed lecture notes) · no new tables. E13-01 decks and E13-03 SM-2
were delivered in Sprint 2.

| Item | What was built |
|------|----------------|
| E13-02 AI-generated flashcards | *From my notes* on a deck: choose ready lecture files of the deck's module (or a topic, found by similarity search). With an API key Claude writes cards from the retrieved chunks; every card must name its source chunk or it is dropped. Without a key, definition sentences of the notes become "What is ...?" cards. Nothing is saved yet: the student edits front and back, unticks cards, and saves the rest. Cards already in the deck are flagged and skipped. |
| E13-04 Due reviews in calendar | *Flashcards due* card on Today ("12 cards", with the planned time) and a badge on the Flashcards widget. *Plan a review* puts a study session "Flashcard review · N cards" into the first free calendar slot of the next three days (calendar free-slot finder, 10-minute buffer, start rounded to the quarter hour). Length: 45 seconds a card, 10 to 45 minutes. Every morning at 06:30 a review is planned automatically for students with at least 5 cards due and no review planned yet (`DAYORA_FLASHCARD_AUTO_REVIEW=false` turns it off). The Flashcards page shows the cards due in each of the next 7 days. |

**API:** `POST /api/decks/{id}/suggestions` `{materialIds, topic, count}` → suggestions (not saved);
`POST /api/decks/{id}/cards/batch` `{cards[{front, back}]}`; `GET /api/flashcards/reviews` (due now, per deck, next 7
days, planned session); `POST /api/flashcards/review-session`.

**Design notes:** the review is an ordinary planned study session, so the calendar, Today timeline, conflict check
and study log all work without new code. Card suggestions only send the chosen note chunks to the LLM.

**Tests:** `CardSuggesterTest`, `ReviewPlannerTest`, `FlashcardAssistIT` (suggest, edit, save, Today card, free-slot
session in the calendar), `flashcards-ai.test.tsx`. CI: `.github/workflows/e13-ai-flashcards.yml`.
