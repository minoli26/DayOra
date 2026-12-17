# E13 Flashcards

| Item | What was built |
|------|----------------|
| E13-01 Decks and cards | Decks (optionally linked to a module) with text cards and an optional image. |
| E13-03 Spaced repetition | SM-2: Again resets the card; Hard, Good and Easy grow the interval (1, 6, then interval x ease). Ease never drops below 1.3. Review screen with flip and the next interval shown on each button. |

**Tables (V12):** `flashcard_decks`, `flashcards`, `flashcard_reviews`.

**API:** `/api/decks`, `/api/decks/{id}/cards`, `/api/decks/{id}/due`, `/api/flashcards/{id}`,
`/api/flashcards/{id}/review`, `/api/flashcards/{id}/image/upload-url`, `/api/flashcards/due-count`.

**Tests:** `Sm2Test`, `FlashcardIT`, `flashcards.test.tsx`.
