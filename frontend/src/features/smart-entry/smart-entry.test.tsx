import { act, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { renderWithProviders, mockFetch } from '@/test/utils';
import type { Category } from '@/features/transactions/api';
import { confidenceText, confidenceTone, type SmartEntryStatus, type Suggestion } from './api';
import { SmartEntryPage } from './pages/SmartEntryPage';

const cat = (id: string, name: string, children: Category[] = [], parentId: string | null = null): Category =>
  ({ id, parentId, name, icon: 'circle', color: '#000', hidden: false, system: true, children });
const TREE = [
  cat('food', 'Food', [cat('lunch', 'Lunch', [], 'food'), cat('lunch-out', 'Lunch-out', [], 'food')]),
  cat('shop', 'Shopping'),
];
const STATUS: SmartEntryStatus = { aiEnabled: false, ocrEnabled: true, trainingSamples: 150, corrections: 2 };
const SUGGESTION: Suggestion = {
  text: 'lunch 450 at the canteen yesterday', source: 'TEXT', parser: 'RULES', type: 'EXPENSE', amount: 450,
  occurredAt: '2026-12-13T06:30:00Z', merchant: 'The Canteen', paymentMethod: 'CASH', incomeType: null, note: 'Lunch',
  category: { categoryId: 'lunch', name: 'Lunch', parentName: 'Food', confidence: 0.82 },
  alternatives: [{ categoryId: 'lunch-out', name: 'Lunch-out', parentName: 'Food', confidence: 0.11 }],
  warnings: [], ocrText: null,
};
const SAVED = { id: 't1', type: 'EXPENSE', amount: 450, categoryName: 'Lunch-out' };

function backend(status: SmartEntryStatus = STATUS, suggestion: Suggestion = SUGGESTION) {
  return mockFetch((url) => {
    if (url.includes('/api/smart-entry/status')) return [200, status];
    if (url.includes('/api/categories')) return [200, TREE];
    if (url.includes('/api/wallets')) return [200, { totalBalance: 0, wallets: [] }];
    if (url.includes('/api/smart-entry/parse') || url.includes('/api/smart-entry/receipt')) return [200, suggestion];
    if (url.includes('/api/smart-entry/confirm')) return [201, SAVED];
    if (url.includes('/receipt/upload-url')) return [200, { key: 'k1', url: 'http://s3/put', method: 'PUT', headers: {}, expiresAt: '' }];
    if (url === 'http://s3/put') return [200, {}];
    if (url.includes('/api/transactions/t1/receipt')) return [200, { ...SAVED, hasReceipt: true }];
    return [404, { code: 'X', message: 'no' }];
  });
}
const callTo = (fetch: ReturnType<typeof backend>, part: string) => fetch.mock.calls.find((c) => String(c[0]).includes(part));

afterEach(() => {
  vi.restoreAllMocks();
  delete (window as unknown as Record<string, unknown>).webkitSpeechRecognition;
});

describe('smart entry', () => {
  it('formats confidence', () => {
    expect(confidenceText(0.826)).toBe('83%');
    expect(confidenceTone(0.7)).toBe('success');
    expect(confidenceTone(0.4)).toBe('warning');
    expect(confidenceTone(0.1)).toBe('danger');
  });

  it('reads a sentence, lets the user pick another category and saves it as a correction', async () => {
    const fetch = backend();
    renderWithProviders(<SmartEntryPage />);
    await userEvent.type(screen.getByLabelText('What did you spend or receive?'), 'lunch 450 at the canteen yesterday');
    await userEvent.click(screen.getByRole('button', { name: /read it/i }));

    expect(await screen.findByText('Check and save')).toBeInTheDocument();
    expect(screen.getByLabelText('Amount (Rs)')).toHaveValue(450);
    expect(screen.getByLabelText('Shop / person')).toHaveValue('The Canteen');
    expect(screen.getByRole('button', { name: /Food › Lunch 82%/ })).toHaveAttribute('aria-pressed', 'true');
    expect(screen.getByText(/learned from 2 corrections so far/)).toBeInTheDocument();

    await userEvent.click(screen.getByRole('button', { name: /Lunch-out 11%/ }));
    await userEvent.click(screen.getByRole('button', { name: 'Save' }));

    expect(await screen.findByRole('status')).toHaveTextContent('to Lunch-out');
    const body = JSON.parse(String(callTo(fetch, '/confirm')![1]!.body));
    expect(body).toMatchObject({ source: 'TEXT', predictedCategoryId: 'lunch', text: 'lunch 450 at the canteen yesterday' });
    expect(body.transaction).toMatchObject({ type: 'EXPENSE', amount: 450, categoryId: 'lunch-out', paymentMethod: 'CASH', merchant: 'The Canteen' });
  });

  it('checks the amount and category before saving', async () => {
    const fetch = backend(STATUS, { ...SUGGESTION, amount: null, category: null, alternatives: [], warnings: ['No amount found.'] });
    renderWithProviders(<SmartEntryPage />);
    await userEvent.type(screen.getByLabelText('What did you spend or receive?'), 'coffee');
    await userEvent.click(screen.getByRole('button', { name: /read it/i }));
    expect(await screen.findByText('No amount found.')).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'Save' }));
    expect(screen.getByText('Enter an amount above 0')).toBeInTheDocument();
    expect(screen.getByText('Choose a category', { selector: 'p' })).toBeInTheDocument();
    expect(callTo(fetch, '/confirm')).toBeUndefined();
  });

  it('scans a receipt photo and attaches it to the saved expense', async () => {
    const fetch = backend(STATUS, { ...SUGGESTION, source: 'RECEIPT', parser: 'RECEIPT', amount: 630, merchant: 'KEELLS', ocrText: 'KEELLS\nTOTAL 630.00' });
    renderWithProviders(<SmartEntryPage />);
    const photo = new File([new Uint8Array([1, 2])], 'r.png', { type: 'image/png' });
    await waitFor(() => expect(screen.getByRole('button', { name: /scan receipt/i })).toBeEnabled());
    await userEvent.upload(screen.getByLabelText('Receipt photo'), photo);

    expect(await screen.findByText('Read from receipt')).toBeInTheDocument();
    expect(callTo(fetch, '/api/smart-entry/receipt')![1]!.body).toBeInstanceOf(FormData);
    expect(screen.getByText('Text read from the receipt')).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'Save' }));

    await screen.findByRole('status');
    expect(JSON.parse(String(callTo(fetch, '/confirm')![1]!.body)).source).toBe('RECEIPT');
    expect(JSON.parse(String(fetch.mock.calls.find((c) => String(c[0]).endsWith('/api/transactions/t1/receipt'))![1]!.body))).toEqual({ key: 'k1' });
  });

  it('turns speech into a parse request and hides scanning when OCR is off', async () => {
    let instance: { onresult: ((e: unknown) => void) | null; onend: (() => void) | null } | null = null;
    class FakeRecognition {
      lang = ''; interimResults = false; maxAlternatives = 1; continuous = false;
      onresult: ((e: unknown) => void) | null = null; onerror = null; onend: (() => void) | null = null;
      start() { instance = this as typeof instance; }
      stop() { this.onend?.(); }
      abort() {}
    }
    (window as unknown as Record<string, unknown>).webkitSpeechRecognition = FakeRecognition;
    const fetch = backend({ ...STATUS, ocrEnabled: false });
    renderWithProviders(<SmartEntryPage />);

    await waitFor(() => expect(screen.getByRole('button', { name: /scan receipt/i })).toBeDisabled());
    await userEvent.click(screen.getByRole('button', { name: 'Speak' }));
    expect(screen.getByText('Listening…')).toBeInTheDocument();
    const result = Object.assign([Object.assign([{ transcript: 'lunch 450' }], { isFinal: true })], {});
    act(() => {
      instance!.onresult!({ results: result });
      instance!.onend!();
    });

    await screen.findByText('Check and save');
    expect(JSON.parse(String(callTo(fetch, '/parse')![1]!.body))).toEqual({ text: 'lunch 450', source: 'VOICE' });
  });
});
