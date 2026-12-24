import { api, ApiError, request, type ApiErrorBody } from '@/lib/api';
import { readEvents } from '@/lib/sse';

export type Source = 'AI' | 'RULES' | 'CACHE' | 'LIMIT';
export interface ActionDto { id: string; kind: 'ADD_EXPENSE' | 'ADD_TASK'; summary: string; status: 'PENDING' | 'DONE' | 'CANCELLED'; resultId: string | null }
export interface MessageDto { id: string; role: 'USER' | 'ASSISTANT'; content: string; source: Source | null; tools: string[]; createdAt: string; actions: ActionDto[] }
export interface UsageDto { aiEnabled: boolean; used: number; limit: number; cached: number }
export interface Conversation { messages: MessageDto[]; usage: UsageDto; suggestions: string[] }
export interface ChatReply { reply: MessageDto; usage: UsageDto }

export const assistantKey = ['assistant'] as const;

/** Asks a question; `onText` gets the answer so far while it is written. */
async function stream(message: string, onText: (text: string) => void): Promise<ChatReply> {
  let res: Response;
  try {
    res = await request('/api/assistant/chat/stream', { method: 'POST', body: { message }, accept: 'text/event-stream' });
  } catch (err) {
    // an older server without streaming: the whole answer at once
    if (err instanceof ApiError && (err.status === 404 || err.status === 405)) return assistantApi.chat(message);
    throw err;
  }
  let text = '';
  if (res.body) {
    for await (const { event, data } of readEvents(res.body)) {
      if (event === 'text') onText(text += (JSON.parse(data) as { text: string }).text);
      else if (event === 'done') return JSON.parse(data) as ChatReply;
      else if (event === 'error') throw new ApiError(JSON.parse(data) as ApiErrorBody);
    }
  }
  throw new ApiError({ code: 'STREAM_ENDED', message: 'The connection was interrupted. Your answer will appear here when you open this page again.', status: 0 });
}

export const assistantApi = {
  conversation: () => api<Conversation>('/api/assistant'),
  chat: (message: string) => api<ChatReply>('/api/assistant/chat', { method: 'POST', body: { message } }),
  stream,
  confirm: (id: string) => api<ActionDto>(`/api/assistant/actions/${id}/confirm`, { method: 'POST' }),
  cancel: (id: string) => api<ActionDto>(`/api/assistant/actions/${id}/cancel`, { method: 'POST' }),
  clear: () => api<void>('/api/assistant', { method: 'DELETE' }),
};

export const TOOL_LABEL: Record<string, string> = {
  spending: 'Your spending', 'safe-to-spend': 'Safe to spend', affordability: 'Affordability check',
  calendar: 'Your calendar', deadlines: 'Deadlines', 'add-expense': 'New expense', 'add-task': 'New task',
};

export const SOURCE_LABEL: Record<Source, string> = {
  AI: 'Claude', RULES: 'From your data', CACHE: 'Saved answer', LIMIT: 'From your data (daily AI limit reached)',
};
