# E12 Lecture materials and AI quiz (RAG)

Branch `feature/E12-ai-quiz-rag` · Flyway `V29__lecture_rag.sql` · E12-01 (upload) was delivered in Sprint 2.

| Item | What was built |
|------|----------------|
| E12-02 Text extraction and chunking | Apache Tika reads PDFs (through Apache PDFBox), PowerPoint and Word; images go through the Tesseract OCR engine of smart entry when it is installed. Text is kept per page (per slide for PowerPoint; Word files are cut into pages of about 450 words). Chunks hold 380 words (about 500 tokens) with a 60-word overlap, end at a sentence where possible and keep their first and last page. Indexing runs in the background after the upload commits (`@Async` + `@TransactionalEventListener`); the materials list shows *Reading… / Ready / No text / Not read*, polls while a file is being read, and has a button to read a file again. |
| E12-03 Embeddings in pgvector | `HashingEmbeddingModel` is a Spring AI `EmbeddingModel`: word stems and pairs of neighbouring stems are hashed into 384 dimensions, weighted by `1 + log(count)` and scaled to length 1. Vectors are stored in `document_chunks.embedding vector(384)` with an HNSW cosine index; `ChunkStore.search` orders by `embedding <=> query` and filters by user, module and files. Matches under `RAG_MIN_SIMILARITY` (0.12) are dropped. Replacing a file (`PUT /api/materials/{id}/file`) rebuilds its chunks; deleting it removes them (foreign key cascade). |
| E12-04 Generate quiz | 3-20 questions, Easy / Medium / Hard, multiple choice and short answers, from chosen files, a whole module or a topic (topic = similarity search). With an API key Claude writes the questions from the labelled chunks (S1, S2...) and must follow the JSON Schema in `QuizSchema`; each question is validated (4 different options, answer index 0-3, known source label, lengths) and invalid ones are dropped. Without a key, or when too few AI questions are valid, `LocalQuizWriter` builds questions from definition sentences and fill-in-the-blank sentences of the notes. Every question stores its chunk, file and page. |
| E12-05 Take and grade quiz | One question at a time with progress. MCQs are graded automatically. Short answers are marked by Claude in one request (when a key is set) or by key-word overlap (at least half of the model answer's key words); the student can always override the mark. Score, answers and marks are saved (`quiz_attempts`, `quiz_answers`) and shown in the quiz list and history. |
| E12-06 Weak topics and auto flashcards | Every wrong answer becomes a card in the module's deck "Quiz mistakes · CODE" (no duplicates), so SM-2 schedules it. Weak topics are topics of the last 120 days answered right less than 60% of the time, weakest first, with the page to re-read; shown on the Quizzes page and in the module page's *Quizzes* tab. |
| E12-07 Ask my notes | Retrieves the 6 closest chunks. With a key, Claude answers only from them, must cite `[S1]`, and replies `NOT_FOUND` when they do not contain the answer; an answer without citations is replaced by quoted sentences. Without a key the 2-3 best matching sentences are quoted. No relevant chunk means "I couldn't find this in your notes". Sources show file, module and page and open the PDF at that page. |

**LLM integration (shared, `com.dayora.ai.llm`):** `LlmGateway` / `AnthropicLlmGateway` wrap Claude through
Spring AI with a timeout, retries with back-off for transient errors only, and a large and a small model tier.
Features call `complete(userId, request)` and always have a fallback, so DayOra works fully without an API key.
E27 adds cost control on top of this interface.

**Tables (V29):** `material_indexes`, `document_chunks` (pgvector), `quizzes`, `quiz_questions`, `quiz_attempts`,
`quiz_answers`. All have `user_id`, so data export (E29-03) includes them; the `embedding` column is left out.

**API**

| Method | Path | Purpose |
|--------|------|---------|
| GET | `/api/materials/indexes?moduleId=` | Index status of each file |
| POST | `/api/materials/{id}/index` | Read a file now |
| PUT | `/api/materials/{id}/file` | Replace the file (re-indexed) |
| POST | `/api/notes/search` | Similarity search `{query, moduleId, limit}` |
| POST | `/api/notes/ask` | Ask my notes `{question, moduleId}` |
| POST / GET | `/api/quizzes` | Generate `{moduleId, materialIds, topic, count, difficulty, shortAnswers}` / list |
| GET / DELETE | `/api/quizzes/{id}` | Quiz to take (no answers) / delete |
| GET | `/api/quizzes/overview` | Totals for the page header |
| POST | `/api/quizzes/{id}/attempts` | Submit `{answers[{questionId, choiceIndex, text, selfCorrect}], aiMarking}` |
| GET | `/api/quiz-attempts?moduleId=`, `/api/quiz-attempts/{id}` | History / one result |
| PUT | `/api/quiz-answers/{id}` | Self-mark `{correct}` |
| GET | `/api/quizzes/weak-topics?moduleId=`, `/api/modules/{id}/weak-topics` | Weak topics |

**Settings:** `RAG_CHUNK_WORDS`, `RAG_OVERLAP_WORDS`, `RAG_MAX_FILE_MB`, `RAG_MIN_SIMILARITY`, and for the LLM
`ANTHROPIC_API_KEY`, `DAYORA_AI_MODEL`, `DAYORA_AI_SMALL_MODEL`, `DAYORA_AI_TIMEOUT_SECONDS`, `DAYORA_AI_RETRIES`.

**Demo data:** two generated lecture PDFs (SE2020 *Lecture 05 - Architectural Styles*, IT2030 *Lecture 06 - Trees
and Hashing*), indexed, plus one quiz already taken, so weak topics and mistake flashcards are visible.

**Design notes**

- The embedding model runs inside the backend: Anthropic has no embedding API, and lecture notes do not leave the
  server for indexing. It measures shared vocabulary (with word forms merged), which suits questions that use the
  lecture's terms. Any other Spring AI `EmbeddingModel` bean can replace it; the vector column must then be resized.
- Only the selected chunks are sent to the LLM, never profile or finance data.
- Answers to questions are never sent to the browser before the quiz is submitted.

**Tests:** `ChunkerTest`, `TextExtractorTest`, `DefinitionsTest`, `HashingEmbeddingModelTest`, `LocalQuizWriterTest`,
`QuizSchemaTest`, `ShortAnswerMarkerTest`, `NotesAnswererTest`, `LlmGatewayTest`, `RagIT` (PostgreSQL + pgvector),
`quizzes.test.tsx`, `materials.test.tsx`. CI: `.github/workflows/e12-ai-quiz-rag.yml`.
