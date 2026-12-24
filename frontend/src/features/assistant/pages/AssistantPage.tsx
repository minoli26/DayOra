import { useEffect, useRef, useState, type FormEvent } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Bot, Check, Lock, MessageSquareText, Send, ShieldCheck, Sparkles, Trash2, Wrench, X } from 'lucide-react';
import { Badge, Button, ErrorBanner, PageHeader, Spinner } from '@/components/ui';
import { cn } from '@/lib/cn';
import { assistantApi, assistantKey, SOURCE_LABEL, TOOL_LABEL, type ActionDto, type Conversation, type MessageDto } from '../api';

/** E27 conversational assistant. */
export function AssistantPage() {
  const qc = useQueryClient();
  const { data, isLoading, error } = useQuery({ queryKey: assistantKey, queryFn: assistantApi.conversation });
  const [text, setText] = useState('');
  const [pending, setPending] = useState<string | null>(null);
  const [partial, setPartial] = useState('');
  const end = useRef<HTMLDivElement>(null);

  const chat = useMutation({
    mutationFn: (m: string) => assistantApi.stream(m, setPartial),
    onMutate: (m) => { setPending(m); setPartial(''); },
    onSuccess: (r, m) => qc.setQueryData<Conversation>(assistantKey, (old) => old && ({
      ...old, usage: r.usage,
      messages: [...old.messages, { id: `u-${r.reply.id}`, role: 'USER', content: m, source: null, tools: [], createdAt: r.reply.createdAt, actions: [] }, r.reply],
    })),
    // the question is saved on the server, and an interrupted answer may be too
    onError: () => qc.invalidateQueries({ queryKey: assistantKey }),
    onSettled: () => { setPending(null); setPartial(''); },
  });
  const clear = useMutation({ mutationFn: assistantApi.clear, onSuccess: () => qc.invalidateQueries({ queryKey: assistantKey }) });

  useEffect(() => { end.current?.scrollIntoView?.({ behavior: 'smooth', block: 'end' }); }, [data?.messages.length, pending, partial]);

  const send = (m: string) => {
    const t = m.trim();
    if (!t || chat.isPending) return;
    setText('');
    chat.mutate(t);
  };
  const submit = (e: FormEvent) => { e.preventDefault(); send(text); };

  return (
    <div>
      <PageHeader
        title="Assistant"
        description="Ask about your money, time, studies and tasks in plain words."
        guide={[
          { icon: Wrench, title: 'Real numbers', text: 'Every number comes from your own data through DayOra’s tools, never from a guess.' },
          { icon: Check, title: 'You decide', text: 'The assistant can suggest an expense or a task; nothing is saved until you press Confirm.' },
          { icon: ShieldCheck, title: 'Private', text: 'Your name, e-mail, phone and account numbers are removed before anything reaches the AI.' },
        ]}
      />
      {error && <ErrorBanner error={error} />}
      {isLoading && <Spinner label="Opening the conversation" />}
      {data && (
        <div className="grid gap-6 xl:grid-cols-[minmax(0,1fr)_300px]">
          <section aria-label="Conversation" className="card flex h-[calc(100vh-15rem)] min-h-[480px] flex-col overflow-hidden p-0">
            <div className="flex items-center justify-between gap-3 border-b border-border bg-gradient-to-r from-indigo-600 via-violet-700 to-fuchsia-700 px-5 py-3 text-white">
              <div className="flex items-center gap-3">
                <div className="grid h-9 w-9 place-items-center rounded-xl bg-white/15"><Bot className="h-5 w-5" aria-hidden /></div>
                <div>
                  <p className="font-semibold leading-tight">DayOra assistant</p>
                  <p className="text-xs text-white/90">{data.usage.aiEnabled ? `${data.usage.used} of ${data.usage.limit} AI answers used today` : 'Quick answers from your own data'}</p>
                </div>
              </div>
              {data.messages.length > 0 && (
                <button type="button" onClick={() => clear.mutate()} className="inline-flex items-center gap-1.5 rounded-lg px-2.5 py-1.5 text-xs font-semibold text-white/90 hover:bg-white/15">
                  <Trash2 className="h-3.5 w-3.5" aria-hidden />Clear
                </button>
              )}
            </div>

            <div className="flex-1 space-y-4 overflow-y-auto bg-surface-2/40 px-4 py-5 sm:px-6" aria-live="polite">
              {data.messages.length === 0 && !pending && (
                <div className="mx-auto max-w-md py-8 text-center">
                  <div className="mx-auto grid h-14 w-14 place-items-center rounded-2xl gradient-brand text-brand-fg shadow-glow"><Sparkles className="h-7 w-7" aria-hidden /></div>
                  <p className="mt-4 text-lg font-bold">What would you like to know?</p>
                  <p className="text-sm text-muted">Try one of these:</p>
                  <div className="mt-4 flex flex-wrap justify-center gap-2">
                    {data.suggestions.map((s) => <Suggestion key={s} text={s} onPick={send} />)}
                  </div>
                </div>
              )}
              {data.messages.map((m) => <Bubble key={m.id} m={m} />)}
              {pending && (
                <>
                  <Bubble m={{ id: 'pending', role: 'USER', content: pending, source: null, tools: [], createdAt: '', actions: [] }} />
                  {/* read out once, when it is complete */}
                  {partial && <div aria-hidden><Bubble m={{ id: 'partial', role: 'ASSISTANT', content: partial, source: null, tools: [], createdAt: '', actions: [] }} /></div>}
                  <div className="flex items-center gap-2 text-sm text-muted" role="status"><span className="flex gap-1"><Dot /><Dot d="150ms" /><Dot d="300ms" /></span>{partial ? 'Writing…' : 'Thinking…'}</div>
                </>
              )}
              {chat.error && <ErrorBanner error={chat.error} />}
              <div ref={end} />
            </div>

            <form onSubmit={submit} className="flex items-end gap-2 border-t border-border bg-surface p-3">
              <label className="sr-only" htmlFor="assistant-input">Message</label>
              <textarea id="assistant-input" rows={1} maxLength={1000} value={text} onChange={(e) => setText(e.target.value)}
                onKeyDown={(e) => { if (e.key === 'Enter' && !e.shiftKey) { e.preventDefault(); send(text); } }}
                placeholder="Ask anything about your money, time or studies…"
                className="max-h-32 min-h-[44px] flex-1 resize-none rounded-xl border border-border bg-bg px-3 py-2.5 text-sm outline-none focus:border-brand focus:ring-2 focus:ring-brand/20" />
              <Button type="submit" size="icon" aria-label="Send" disabled={!text.trim()} loading={chat.isPending}><Send className="h-4 w-4" /></Button>
            </form>
          </section>

          <aside className="space-y-4">
            <div className="card p-5">
              <p className="flex items-center gap-2 font-semibold"><MessageSquareText className="h-4 w-4 text-brand" aria-hidden />Ask me</p>
              <div className="mt-3 flex flex-wrap gap-2">{data.suggestions.map((s) => <Suggestion key={s} text={s} onPick={send} />)}</div>
            </div>
            <UsageCard usage={data.usage} />
            <div className="card p-5 text-sm">
              <p className="flex items-center gap-2 font-semibold"><Lock className="h-4 w-4 text-success" aria-hidden />Your privacy</p>
              <ul className="mt-2 list-disc space-y-1 pl-5 text-muted">
                <li>Only summaries (totals, free times, titles) are shared, never your notes or account details.</li>
                <li>Your name, e-mail, phone and card or ID numbers are replaced before sending.</li>
                <li>Only the last few messages are sent; you can clear the conversation at any time.</li>
              </ul>
            </div>
          </aside>
        </div>
      )}
    </div>
  );
}

function Dot({ d = '0ms' }: { d?: string }) {
  return <span className="h-2 w-2 animate-bounce rounded-full bg-brand" style={{ animationDelay: d }} />;
}

function Suggestion({ text, onPick }: { text: string; onPick: (t: string) => void }) {
  return (
    <button type="button" onClick={() => onPick(text)}
      className="rounded-full border border-border bg-surface px-3 py-1.5 text-xs font-medium transition hover:-translate-y-0.5 hover:border-brand/50 hover:shadow-sm">
      {text}
    </button>
  );
}

function Bubble({ m }: { m: MessageDto }) {
  const mine = m.role === 'USER';
  return (
    <div className={cn('flex', mine ? 'justify-end' : 'justify-start')}>
      <div className={cn('max-w-[85%] sm:max-w-[75%]', mine ? 'items-end' : 'items-start')}>
        <div className={cn('whitespace-pre-line rounded-2xl px-4 py-2.5 text-sm shadow-sm',
          mine ? 'rounded-br-md gradient-brand text-brand-fg' : 'rounded-bl-md border border-border bg-surface')}>
          {m.content}
        </div>
        {!mine && (m.tools.length > 0 || m.source) && (
          <div className="mt-1.5 flex flex-wrap items-center gap-1.5 text-[11px] text-muted">
            {m.source && <span>{SOURCE_LABEL[m.source]}</span>}
            {m.tools.map((t) => <Badge key={t} tone="brand">{TOOL_LABEL[t] ?? t}</Badge>)}
          </div>
        )}
        {m.actions.map((a) => <ActionCard key={a.id} a={a} />)}
      </div>
    </div>
  );
}

function ActionCard({ a }: { a: ActionDto }) {
  const qc = useQueryClient();
  const decide = useMutation({
    mutationFn: (ok: boolean) => (ok ? assistantApi.confirm(a.id) : assistantApi.cancel(a.id)),
    onSuccess: (r) => qc.setQueryData<Conversation>(assistantKey, (old) => old && ({
      ...old, messages: old.messages.map((m) => ({ ...m, actions: m.actions.map((x) => (x.id === r.id ? r : x)) })),
    })),
  });
  return (
    <div className="mt-2 rounded-2xl border border-brand/30 bg-brand/5 p-3" aria-label="Proposed change">
      <p className="text-sm font-medium">{a.summary}</p>
      {a.status === 'PENDING' ? (
        <div className="mt-2 flex gap-2">
          <Button size="sm" icon={<Check className="h-3.5 w-3.5" />} loading={decide.isPending && decide.variables} onClick={() => decide.mutate(true)}>Confirm</Button>
          <Button size="sm" variant="secondary" icon={<X className="h-3.5 w-3.5" />} disabled={decide.isPending} onClick={() => decide.mutate(false)}>Cancel</Button>
        </div>
      ) : (
        <p className="mt-1"><Badge tone={a.status === 'DONE' ? 'success' : 'neutral'}>{a.status === 'DONE' ? 'Saved' : 'Cancelled'}</Badge></p>
      )}
      {decide.error && <ErrorBanner error={decide.error} />}
    </div>
  );
}

function UsageCard({ usage }: { usage: Conversation['usage'] }) {
  const pct = usage.limit ? Math.min(100, Math.round((usage.used / usage.limit) * 100)) : 0;
  return (
    <div className="card p-5 text-sm">
      <p className="flex items-center gap-2 font-semibold"><Sparkles className="h-4 w-4 text-brand" aria-hidden />AI use today</p>
      {usage.aiEnabled ? (
        <>
          <div className="mt-3 h-2 overflow-hidden rounded-full bg-surface-2"><div className="h-full rounded-full gradient-brand" style={{ width: `${pct}%` }} /></div>
          <p className="mt-2 text-muted">{usage.used} of {usage.limit} answers · {usage.cached} reused from earlier. After the limit you still get built-in answers.</p>
        </>
      ) : (
        <p className="mt-2 text-muted">No AI key is set, so the assistant uses DayOra’s built-in answers for the common questions.</p>
      )}
    </div>
  );
}
