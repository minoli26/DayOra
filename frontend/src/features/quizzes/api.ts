import { api } from '@/lib/api';

export type Difficulty = 'EASY' | 'MEDIUM' | 'HARD';
export type QuestionKind = 'MCQ' | 'SHORT';
export type GeneratedBy = 'AI' | 'LOCAL' | 'MIXED';
export type MarkedBy = 'AUTO' | 'SELF' | 'AI' | 'KEYWORDS';

export interface ModuleTag { id: string; code: string; name: string; color: string }
export interface SourceRef { materialId: string | null; title: string; page: number | null }

export interface QuizQuestion {
  id: string;
  seq: number;
  kind: QuestionKind;
  prompt: string;
  options: string[] | null;
  topic: string;
  source: SourceRef | null;
}

export interface Quiz {
  id: string;
  module: ModuleTag | null;
  title: string;
  topic: string | null;
  difficulty: Difficulty;
  generatedBy: GeneratedBy;
  questionCount: number;
  createdAt: string;
  questions: QuizQuestion[];
}

export interface QuizSummary {
  id: string;
  module: ModuleTag | null;
  title: string;
  topic: string | null;
  difficulty: Difficulty;
  generatedBy: GeneratedBy;
  questionCount: number;
  createdAt: string;
  attempts: number;
  bestScore: number | null;
  lastScore: number | null;
  lastAttemptId: string | null;
}

export interface ResultItem {
  answerId: string | null;
  questionId: string;
  seq: number;
  kind: QuestionKind;
  prompt: string;
  options: string[] | null;
  correctIndex: number | null;
  choiceIndex: number | null;
  given: string | null;
  answer: string;
  explanation: string | null;
  correct: boolean;
  markedBy: MarkedBy;
  feedback: string | null;
  topic: string;
  source: SourceRef | null;
}

export interface AttemptResult {
  id: string;
  quizId: string;
  title: string;
  module: ModuleTag | null;
  correct: number;
  total: number;
  score: number;
  completedAt: string;
  cardsCreated: number;
  mistakesDeckId: string | null;
  items: ResultItem[];
}

export interface AttemptSummary {
  id: string;
  quizId: string;
  title: string;
  module: ModuleTag | null;
  correct: number;
  total: number;
  score: number;
  completedAt: string;
}

export interface WeakTopic {
  topic: string;
  asked: number;
  wrong: number;
  accuracy: number;
  lastSeen: string;
  source: SourceRef | null;
}

export interface QuizOverview {
  quizzes: number;
  attempts: number;
  averageScore: number | null;
  questionsAnswered: number;
  bestScore: number | null;
  aiEnabled: boolean;
}

export interface AskSource {
  label: string;
  materialId: string;
  title: string;
  moduleCode: string | null;
  pageFrom: number;
  pageTo: number;
  snippet: string;
  similarity: number;
  cited: boolean;
}

export interface AskAnswer {
  found: boolean;
  answer: string;
  mode: 'AI' | 'EXTRACTIVE' | 'NONE';
  sources: AskSource[];
}

export interface GenerateRequest {
  moduleId: string;
  materialIds?: string[];
  topic?: string;
  count: number;
  difficulty: Difficulty;
  shortAnswers: boolean;
}

export interface AnswerInput {
  questionId: string;
  choiceIndex?: number | null;
  text?: string | null;
  selfCorrect?: boolean | null;
}

export const quizApi = {
  overview: () => api<QuizOverview>('/api/quizzes/overview'),
  list: (moduleId?: string) => api<QuizSummary[]>('/api/quizzes', { query: { moduleId } }),
  get: (id: string) => api<Quiz>(`/api/quizzes/${id}`),
  generate: (req: GenerateRequest) => api<Quiz>('/api/quizzes', { method: 'POST', body: req }),
  remove: (id: string) => api<void>(`/api/quizzes/${id}`, { method: 'DELETE' }),
  submit: (id: string, answers: AnswerInput[], aiMarking = true) =>
    api<AttemptResult>(`/api/quizzes/${id}/attempts`, { method: 'POST', body: { answers, aiMarking } }),
  attempt: (id: string) => api<AttemptResult>(`/api/quiz-attempts/${id}`),
  history: (moduleId?: string, limit = 30) => api<AttemptSummary[]>('/api/quiz-attempts', { query: { moduleId, limit } }),
  mark: (answerId: string, correct: boolean) => api<AttemptResult>(`/api/quiz-answers/${answerId}`, { method: 'PUT', body: { correct } }),
  weakTopics: (moduleId?: string) => api<WeakTopic[]>('/api/quizzes/weak-topics', { query: { moduleId } }),
};

export const notesApi = {
  ask: (question: string, moduleId?: string) => api<AskAnswer>('/api/notes/ask', { method: 'POST', body: { question, moduleId: moduleId || undefined } }),
};

export const quizKeys = {
  all: ['quizzes'] as const,
  overview: () => ['quizzes', 'overview'] as const,
  list: (moduleId?: string) => ['quizzes', 'list', moduleId ?? 'all'] as const,
  quiz: (id: string) => ['quizzes', 'quiz', id] as const,
  attempt: (id: string) => ['quizzes', 'attempt', id] as const,
  history: (moduleId?: string) => ['quizzes', 'history', moduleId ?? 'all'] as const,
  weak: (moduleId?: string) => ['quizzes', 'weak', moduleId ?? 'all'] as const,
};

export const DIFFICULTY_LABEL: Record<Difficulty, string> = { EASY: 'Easy', MEDIUM: 'Medium', HARD: 'Hard' };
export const MARKED_LABEL: Record<MarkedBy, string> = { AUTO: 'Auto-graded', SELF: 'Marked by you', AI: 'AI-assisted', KEYWORDS: 'Key-word check' };
export const OPTION_LETTERS = ['A', 'B', 'C', 'D'];

export type ScoreTone = 'success' | 'warning' | 'danger';
export function scoreTone(score: number): ScoreTone {
  if (score >= 80) return 'success';
  if (score >= 50) return 'warning';
  return 'danger';
}

export function pageLabel(source: { page?: number | null; pageFrom?: number; pageTo?: number }): string {
  if (source.page != null) return `p. ${source.page}`;
  if (source.pageFrom == null) return '';
  return source.pageTo && source.pageTo !== source.pageFrom ? `pp. ${source.pageFrom}-${source.pageTo}` : `p. ${source.pageFrom}`;
}

/** Splits an answer into text and citation labels: "A key [S1]." -> ["A key ", {label:"S1"}, "."]. */
export function splitCitations(text: string): (string | { label: string })[] {
  const out: (string | { label: string })[] = [];
  let last = 0;
  for (const m of text.matchAll(/\[(S\d+)]/g)) {
    if (m.index! > last) out.push(text.slice(last, m.index));
    out.push({ label: m[1] });
    last = m.index! + m[0].length;
  }
  if (last < text.length) out.push(text.slice(last));
  return out;
}
