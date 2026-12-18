import type { IncomeType } from '@/features/transactions/api';
import type { Direction } from './api';

/** One bill or income read from the Smart entry box on the Bills page. */
export interface ParsedBill {
  name: string;
  amount: number | null;
  dueDay: number;
  direction: Direction;
  incomeType: IncomeType | null;
}

const INCOME_WORDS: [RegExp, IncomeType][] = [
  [/\bsalary\b|\bwages?\b/i, 'SALARY'],
  [/\ballowance\b/i, 'ALLOWANCE'],
  [/\bscholarship\b|\bbursary\b|\bmahapola\b/i, 'SCHOLARSHIP'],
  [/\bpart[- ]?time\b/i, 'PART_TIME'],
  [/\bincome\b|\bstipend\b|\breceived?\b|\bget\b|\bgot\b/i, 'OTHER'],
];

const FILLER = /\b(every|each|month|monthly|per|due|on|the|of|rs\.?|lkr|bill|payment|pay)\b/gi;

/**
 * Splits the box into entries: one per line, or separated by commas / semicolons.
 * "25,000" stays one number because a comma followed by three digits is not a separator.
 */
export function splitEntries(text: string): string[] {
  return text
    .split(/\n|;|,(?!\d{3}\b)/)
    .map((s) => s.trim())
    .filter(Boolean);
}

/** Reads "rent 25000 on 5th", "phone package 1.5k on the 10th", "salary 80k on 25" into a monthly item. */
export function parseBill(entry: string, today = new Date()): ParsedBill {
  let rest = ` ${entry} `;

  let dueDay = today.getDate();
  const day = /\b(?:on\s+(?:the\s+)?)?(\d{1,2})(?:st|nd|rd|th)\b|\bon\s+(?:the\s+)?(\d{1,2})\b/i.exec(rest);
  if (day) {
    const n = Number(day[1] ?? day[2]);
    if (n >= 1 && n <= 31) dueDay = n;
    rest = rest.replace(day[0], ' ');
  }

  let amount: number | null = null;
  const money = /(?:rs\.?\s*)?(\d[\d,]*(?:\.\d+)?)\s*(k)?\b/i.exec(rest);
  if (money) {
    const n = Number(money[1].replace(/,/g, '')) * (money[2] ? 1000 : 1);
    if (n > 0) amount = Math.round(n * 100) / 100;
    rest = rest.replace(money[0], ' ');
  }

  const income = INCOME_WORDS.find(([re]) => re.test(entry));
  const name = rest.replace(FILLER, ' ').replace(/\s+/g, ' ').trim();
  return {
    name: name ? name.charAt(0).toUpperCase() + name.slice(1) : income ? 'Income' : 'Bill',
    amount,
    dueDay,
    direction: income ? 'INCOME' : 'EXPENSE',
    incomeType: income ? income[1] : null,
  };
}
