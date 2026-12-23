import { useRef, useState, type FormEvent } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Camera, CheckCircle2, Keyboard, Mic, MicOff, Save, ScanSearch, Sparkles, Wand2 } from 'lucide-react';
import {
  Badge, Button, Card, CardHeader, ErrorBanner, Input, PageHeader, Segmented, Select, Textarea, Toggle,
} from '@/components/ui';
import { uploadToPresignedUrl } from '@/lib/api';
import { formatLKR, isoToLocalInput, localInputToIso } from '@/lib/format';
import { invalidateFinance } from '@/lib/queryClient';
import { txApi, type IncomeType, type PaymentMethod, type Transaction } from '@/features/transactions/api';
import { useCategories, useWallets } from '@/features/transactions/hooks';
import { CategorySelect } from '@/features/transactions/components/CategorySelect';
import {
  confidenceText, confidenceTone, INCOME_LABEL, PARSER_LABEL, PAYMENT_LABEL, smartEntryApi,
  type EntrySource, type Suggestion,
} from '../api';
import { useSpeech } from '../hooks/useSpeech';

const EXAMPLES = ['lunch 450 at the canteen yesterday', 'pickme 1.2k ezcash', 'printouts 120 on 10th', 'got 25k allowance'];

interface Draft {
  type: 'EXPENSE' | 'INCOME';
  amount: string;
  when: string;
  categoryId: string;
  incomeType: IncomeType;
  paymentMethod: PaymentMethod;
  walletId: string;
  merchant: string;
  note: string;
}

function toDraft(s: Suggestion): Draft {
  return {
    type: s.type,
    amount: s.amount != null ? String(s.amount) : '',
    when: isoToLocalInput(s.occurredAt),
    categoryId: s.category?.categoryId ?? '',
    incomeType: s.incomeType ?? 'OTHER',
    paymentMethod: s.paymentMethod,
    walletId: '',
    merchant: s.merchant ?? '',
    note: s.note ?? '',
  };
}

/** E08 Smart expense entry page (also opened as a pop-up from Transactions). */
export function SmartEntryPage() {
  return (
    <div className="space-y-5">
      <PageHeader
        title="Smart entry"
        description="Type, say or photograph what you spent. DayOra reads the amount, date and category for you to check before anything is saved."
        guide={[
          { icon: Keyboard, title: '1. Tell it', text: 'Write it like a message ("lunch 450 at the canteen"), press Speak, or scan a receipt.' },
          { icon: ScanSearch, title: '2. Check', text: 'DayOra fills in the amount, date, shop and category. Change anything that is wrong.' },
          { icon: Save, title: '3. Save', text: 'Nothing is saved until you press Save. Your corrections teach it for next time.' },
        ]}
      />
      <SmartEntryPanel />
    </div>
  );
}

/** E08 Smart expense entry: type, say or photograph a spend, check the suggestion, save. */
export function SmartEntryPanel({ onSaved }: { onSaved?: (tx: Transaction) => void } = {}) {
  const qc = useQueryClient();
  const status = useQuery({ queryKey: ['smart-entry-status'], queryFn: smartEntryApi.status });
  const categories = useCategories();
  const wallets = useWallets();

  const [text, setText] = useState('');
  const [source, setSource] = useState<EntrySource>('TEXT');
  const [suggestion, setSuggestion] = useState<Suggestion | null>(null);
  const [draft, setDraft] = useState<Draft | null>(null);
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [receipt, setReceipt] = useState<File | null>(null);
  const [attach, setAttach] = useState(true);
  const [saved, setSaved] = useState<Transaction | null>(null);
  const fileInput = useRef<HTMLInputElement>(null);

  const show = (s: Suggestion) => {
    setSuggestion(s);
    setDraft(toDraft(s));
    setErrors({});
    setSaved(null);
  };

  const parse = useMutation({
    mutationFn: (v: { text: string; source: EntrySource }) => smartEntryApi.parse(v.text, v.source),
    onSuccess: (s) => {
      setReceipt(null);
      show(s);
    },
  });
  const scan = useMutation({
    mutationFn: (file: File) => smartEntryApi.receipt(file),
    onSuccess: (s, file) => {
      setReceipt(file);
      setAttach(true);
      setSource('RECEIPT');
      show(s);
    },
  });

  const speech = useSpeech((spoken) => {
    setText(spoken);
    setSource('VOICE');
    if (spoken) parse.mutate({ text: spoken, source: 'VOICE' });
  });

  const save = useMutation({
    mutationFn: async (d: Draft) => {
      const tx = await smartEntryApi.confirm({
        text: suggestion?.text || text,
        source,
        predictedCategoryId: suggestion?.category?.categoryId ?? null,
        transaction: {
          type: d.type,
          amount: Number(d.amount),
          walletId: d.walletId || null,
          categoryId: d.type === 'EXPENSE' ? d.categoryId : null,
          incomeType: d.type === 'INCOME' ? d.incomeType : null,
          paymentMethod: d.paymentMethod,
          occurredAt: localInputToIso(d.when),
          merchant: d.merchant.trim() || undefined,
          note: d.note.trim() || undefined,
        },
      });
      if (receipt && attach && d.type === 'EXPENSE') {
        const presigned = await txApi.receiptUploadUrl(tx.id, receipt);
        await uploadToPresignedUrl(presigned, receipt);
        return txApi.attachReceipt(tx.id, presigned.key);
      }
      return tx;
    },
    onSuccess: (tx) => {
      setSaved(tx);
      setSuggestion(null);
      setDraft(null);
      setReceipt(null);
      setText('');
      setSource('TEXT');
      void invalidateFinance();
      void qc.invalidateQueries({ queryKey: ['smart-entry-status'] });
      onSaved?.(tx);
    },
  });

  const submit = (e: FormEvent) => {
    e.preventDefault();
    if (text.trim()) parse.mutate({ text: text.trim(), source });
  };

  const confirm = (e: FormEvent) => {
    e.preventDefault();
    if (!draft) return;
    const errs: Record<string, string> = {};
    if (!(Number(draft.amount) > 0)) errs.amount = 'Enter an amount above 0';
    if (draft.type === 'EXPENSE' && !draft.categoryId) errs.categoryId = 'Choose a category';
    if (!draft.when) errs.when = 'Choose the date';
    setErrors(errs);
    if (Object.keys(errs).length === 0) save.mutate(draft);
  };

  const set = <K extends keyof Draft>(k: K, v: Draft[K]) => setDraft((d) => (d ? { ...d, [k]: v } : d));
  const st = status.data;
  const busy = parse.isPending || scan.isPending;

  return (
    <div className="space-y-5">
      <Card>
        <form onSubmit={submit} className="space-y-3">
          <Textarea
            label="What did you spend or receive?"
            placeholder="e.g. lunch 450 at the canteen yesterday cash"
            value={speech.listening && speech.interim ? speech.interim : text}
            onChange={(e) => {
              setText(e.target.value);
              setSource('TEXT');
            }}
            maxLength={500}
            rows={2}
          />
          <div className="flex flex-wrap gap-2">
            {EXAMPLES.map((ex) => (
              <button key={ex} type="button" className="rounded-full bg-surface-2 px-3 py-1 text-xs text-muted hover:text-fg"
                onClick={() => { setText(ex); setSource('TEXT'); }}>
                {ex}
              </button>
            ))}
          </div>
          <div className="flex flex-wrap items-center gap-2">
            <Button type="submit" icon={<Wand2 className="h-4 w-4" />} loading={parse.isPending} disabled={!text.trim() || busy}>
              Read it
            </Button>
            {speech.supported && (
              <Button type="button" variant="secondary" disabled={busy}
                icon={speech.listening ? <MicOff className="h-4 w-4" /> : <Mic className="h-4 w-4" />}
                onClick={speech.listening ? speech.stop : speech.start}>
                {speech.listening ? 'Stop listening' : 'Speak'}
              </Button>
            )}
            <Button type="button" variant="secondary" icon={<Camera className="h-4 w-4" />} loading={scan.isPending}
              disabled={busy || st?.ocrEnabled === false} onClick={() => fileInput.current?.click()}>
              Scan receipt
            </Button>
            <input ref={fileInput} type="file" accept="image/png,image/jpeg,image/webp" className="hidden"
              aria-label="Receipt photo"
              onChange={(e) => {
                const f = e.target.files?.[0];
                if (f) scan.mutate(f);
                e.target.value = '';
              }} />
            {speech.listening && <Badge tone="danger">Listening…</Badge>}
          </div>
          {speech.error && <p role="alert" className="text-sm text-danger">{speech.error}</p>}
          {!speech.supported && <p className="text-xs text-muted">Voice entry needs Chrome, Edge or Safari.</p>}
          {st && (
            <p className="flex items-start gap-1.5 text-xs text-muted">
              <Sparkles className="mt-0.5 h-3.5 w-3.5 shrink-0 text-brand" aria-hidden />
              <span>
                Gets better as you use it: learned from {st.corrections} {st.corrections === 1 ? 'correction' : 'corrections'} so far.
                {!st.ocrEnabled && ' Receipt photos are not available on this server.'}
              </span>
            </p>
          )}
          <ErrorBanner error={parse.error ?? scan.error} />
        </form>
      </Card>

      {saved && (
        <div role="status" className="flex items-center gap-2 rounded-xl bg-success/10 px-4 py-3 text-sm text-success">
          <CheckCircle2 className="h-4 w-4" aria-hidden />
          Saved {formatLKR(saved.amount)}
          {saved.categoryName ? ` to ${saved.categoryName}` : saved.type === 'INCOME' ? ' as income' : ''}.
        </div>
      )}

      {suggestion && draft && (
        <Card>
          <CardHeader
            title="Check and save"
            subtitle={suggestion.text ? `“${suggestion.text}”` : undefined}
            action={<Badge tone={suggestion.parser === 'AI' ? 'brand' : 'neutral'}>{PARSER_LABEL[suggestion.parser]}</Badge>}
          />
          {suggestion.warnings.length > 0 && (
            <ul className="mb-3 space-y-1 rounded-xl bg-warning/10 px-4 py-2 text-sm text-warning">
              {suggestion.warnings.map((w) => <li key={w}>{w}</li>)}
            </ul>
          )}
          <form onSubmit={confirm} className="grid gap-3 sm:grid-cols-2">
            <div className="sm:col-span-2">
              <Segmented label="Type" value={draft.type} onChange={(v) => set('type', v)}
                options={[{ value: 'EXPENSE', label: 'Expense' }, { value: 'INCOME', label: 'Income' }]} />
            </div>
            <Input label="Amount (Rs)" type="number" inputMode="decimal" min="0.01" step="0.01" value={draft.amount}
              onChange={(e) => set('amount', e.target.value)} error={errors.amount} />
            <Input label="Date & time" type="datetime-local" value={draft.when} onChange={(e) => set('when', e.target.value)}
              error={errors.when} />
            {draft.type === 'EXPENSE' ? (
              <div className="sm:col-span-2 space-y-2">
                <CategorySelect tree={categories.data ?? []} value={draft.categoryId} onChange={(id) => set('categoryId', id)}
                  error={errors.categoryId} />
                {suggestion.category && (
                  <div className="flex flex-wrap items-center gap-2 text-xs">
                    <span className="text-muted">Suggested:</span>
                    {[suggestion.category, ...suggestion.alternatives].map((g) => (
                      <button key={g.categoryId} type="button" onClick={() => set('categoryId', g.categoryId)}
                        aria-pressed={draft.categoryId === g.categoryId}
                        className={`rounded-full px-3 py-1 ring-1 ring-inset ${draft.categoryId === g.categoryId ? 'bg-brand/10 ring-brand text-brand' : 'ring-border text-fg'}`}>
                        {g.parentName ? `${g.parentName} › ` : ''}{g.name}
                        <Badge tone={confidenceTone(g.confidence)} className="ml-1.5">{confidenceText(g.confidence)}</Badge>
                      </button>
                    ))}
                  </div>
                )}
              </div>
            ) : (
              <Select label="Income type" value={draft.incomeType} onChange={(e) => set('incomeType', e.target.value as IncomeType)}>
                {Object.entries(INCOME_LABEL).map(([v, l]) => <option key={v} value={v}>{l}</option>)}
              </Select>
            )}
            <Select label="Paid with" value={draft.paymentMethod} onChange={(e) => set('paymentMethod', e.target.value as PaymentMethod)}>
              {Object.entries(PAYMENT_LABEL).map(([v, l]) => <option key={v} value={v}>{l}</option>)}
            </Select>
            <Select label="Wallet" value={draft.walletId} onChange={(e) => set('walletId', e.target.value)}>
              <option value="">Default wallet</option>
              {(wallets.data?.wallets ?? []).filter((w) => !w.archived).map((w) => <option key={w.id} value={w.id}>{w.name}</option>)}
            </Select>
            <Input label="Shop / person" value={draft.merchant} maxLength={120} onChange={(e) => set('merchant', e.target.value)} />
            <Input label="Note" value={draft.note} maxLength={500} onChange={(e) => set('note', e.target.value)} />
            {receipt && draft.type === 'EXPENSE' && (
              <div className="sm:col-span-2">
                <Toggle checked={attach} onChange={setAttach} label="Attach the photo as this expense's receipt" />
              </div>
            )}
            {suggestion.ocrText && (
              <details className="sm:col-span-2 text-xs text-muted">
                <summary className="cursor-pointer">Text read from the receipt</summary>
                <pre className="mt-2 max-h-48 overflow-auto whitespace-pre-wrap rounded-lg bg-surface-2 p-3">{suggestion.ocrText}</pre>
              </details>
            )}
            <div className="sm:col-span-2"><ErrorBanner error={save.error} /></div>
            <div className="flex gap-2 sm:col-span-2">
              <Button type="submit" loading={save.isPending}>Save</Button>
              <Button type="button" variant="ghost" onClick={() => { setSuggestion(null); setDraft(null); setReceipt(null); }}>
                Discard
              </Button>
            </div>
          </form>
        </Card>
      )}
    </div>
  );
}
