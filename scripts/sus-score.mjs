#!/usr/bin/env node
// E30-04 System Usability Scale scoring.
//   node scripts/sus-score.mjs docs/evaluation/sus-responses.csv
//   node scripts/sus-score.mjs --selftest
// CSV: participant,q1,...,q10 (answers 1-5). Odd items: answer - 1; even items: 5 - answer; sum x 2.5.
import { readFileSync } from 'node:fs';

export function susScore(answers) {
  if (answers.length !== 10 || answers.some((a) => !Number.isInteger(a) || a < 1 || a > 5)) {
    throw new Error(`need 10 answers between 1 and 5, got ${answers.join(',')}`);
  }
  return answers.reduce((sum, a, i) => sum + (i % 2 === 0 ? a - 1 : 5 - a), 0) * 2.5;
}

// Bangor, Kortum & Miller (2009) adjective scale; 68 is the average of many studies
export function grade(score) {
  if (score >= 85) return 'Excellent';
  if (score >= 72) return 'Good';
  if (score >= 52) return 'OK';
  if (score >= 38) return 'Poor';
  return 'Awful';
}

export function summary(scores) {
  const n = scores.length;
  const mean = scores.reduce((a, b) => a + b, 0) / n;
  const sd = n > 1 ? Math.sqrt(scores.reduce((a, b) => a + (b - mean) ** 2, 0) / (n - 1)) : 0;
  // t critical values (two-sided 95%) for small samples
  const t = [12.71, 4.30, 3.18, 2.78, 2.57, 2.45, 2.36, 2.31, 2.26, 2.23, 2.20, 2.18, 2.16, 2.14, 2.13][n - 2] ?? 1.96;
  const half = n > 1 ? (t * sd) / Math.sqrt(n) : 0;
  return { n, mean, sd, low: mean - half, high: mean + half, grade: grade(mean) };
}

function parse(csv) {
  return csv.trim().split(/\r?\n/).filter((l) => l.trim() && !l.startsWith('#')).slice(1).map((line) => {
    const [id, ...rest] = line.split(',').map((x) => x.trim());
    return { id, answers: rest.slice(0, 10).map(Number) };
  });
}

function selftest() {
  const check = (got, want, what) => { if (got !== want) throw new Error(`${what}: ${got} != ${want}`); };
  check(susScore([5, 1, 5, 1, 5, 1, 5, 1, 5, 1]), 100, 'best');
  check(susScore([1, 5, 1, 5, 1, 5, 1, 5, 1, 5]), 0, 'worst');
  check(susScore([3, 3, 3, 3, 3, 3, 3, 3, 3, 3]), 50, 'neutral');
  check(susScore([4, 2, 4, 1, 4, 2, 5, 2, 4, 2]), 80, 'example');
  check(grade(68), 'OK', 'grade');
  const s = summary([70, 80, 90]);
  check(Math.round(s.mean), 80, 'mean');
  check(Math.round(s.sd), 10, 'sd');
  let threw = false;
  try { susScore([6, 1, 1, 1, 1, 1, 1, 1, 1, 1]); } catch { threw = true; }
  check(threw, true, 'rejects 6');
  console.log('SUS self-test passed');
}

const arg = process.argv[2];
if (arg === '--selftest') {
  selftest();
} else if (arg) {
  const rows = parse(readFileSync(arg, 'utf8'));
  if (rows.length === 0) {
    console.log('No responses yet.');
    process.exit(0);
  }
  const scores = rows.map((r) => ({ ...r, score: susScore(r.answers) }));
  console.log('| Participant | SUS |\n|---|---|');
  scores.forEach((r) => console.log(`| ${r.id} | ${r.score.toFixed(1)} |`));
  const s = summary(scores.map((r) => r.score));
  console.log(`\nn = ${s.n}, mean ${s.mean.toFixed(1)} (SD ${s.sd.toFixed(1)}), 95% CI ${s.low.toFixed(1)}–${s.high.toFixed(1)}, grade: ${s.grade}`);
} else {
  console.error('usage: node scripts/sus-score.mjs <responses.csv> | --selftest');
  process.exit(2);
}
