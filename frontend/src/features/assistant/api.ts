import { api } from '@/lib/api';

export type Source = 'AI' | 'RULES' | 'CACHE' | 'LIMIT';
export interface ActionDto { id: string; kind: 'ADD_EXPENSE' | 'ADD_TASK'; summary: string; status: 'PENDING' | 'DONE' | 'CANCELLED'; resultId: string | null }
export interface MessageDto { id: string; role: 'USER' | 'ASSISTANT'; content: string; source: Source | null; tools: string[]; createdAt: string; actions: ActionDto[] }
export interface UsageDto { aiEnabled: boolean; used: number; limit: number; cached: number }
export interface Conversation { messages: MessageDto[]; usage: UsageDto; suggestions: string[] }
export interface ChatReply { reply: MessageDto; usage: UsageDto }

export const assistantKey = ['assistant'] as const;

export const assistantApi = {
  conversation: () => api<Conversation>('/api/assistant'),
  chat: (message: string) => api<ChatReply>('/api/assistant/chat', { method: 'POST', body: { message } }),
  confirm: (id: string) => api<ActionDto>(`/api/assistant/actions/${id}/confirm`, { method: 'POST' }),
  cancel: (id: string) => api<ActionDto>(`/api/assistant/actions/${id}/cancel`, { method: 'POST' }),
  clear: () => api<void>('/api/assistant', { method: 'DELETE' }),
};

export const TOOL_LABEL: Record<string, string> = {
  spending: 'Your spending', 'safe-to-spend': 'Safe to spend', affordability: 'Affordability check',
  calendar: 'Your calendar', deadlines: 'Deadlines', 'add-expense': 'New expense', 'add-task': 'New task',
};

export const SOURCE_LABEL: Record<Source, string> = {
  AI: 'Claude', RULES: 'Built-in answer', CACHE: 'Saved answer', LIMIT: 'Built-in answer (daily AI limit reached)',
};
