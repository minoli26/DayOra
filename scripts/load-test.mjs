/**
 * Simple load test (E29-05): `node scripts/load-test.mjs [users] [seconds]` against the running stack with demo data.
 * Every virtual user opens the pages a person opens, with a short pause between them. The run fails when the 95th
 * percentile is over the target: 2 s for the dashboard (all of its requests together) and 500 ms for each API.
 * With LOAD_TEST_REPORT_ONLY=1 slow answers are only shown and just failed requests fail the run.
 * Start the stack with RATE_LIMIT_REQUESTS=100000, because all virtual users share the demo account.
 */
const BASE = process.env.BASE_URL ?? 'http://localhost:3000';
const USERS = Number(process.argv[2] ?? 20);
const SECONDS = Number(process.argv[3] ?? 40);
const WARM_UP = 5;
const REPORT_ONLY = process.env.LOAD_TEST_REPORT_ONLY === '1';

const day = (offset) => new Date(Date.now() + offset * 86_400_000).toISOString().slice(0, 10);
const month = `${day(0).slice(0, 8)}01`;
const DASHBOARD = ['/api/today', '/api/safe-to-spend', '/api/notifications/unread-count', `/api/transactions/summary?from=${month}&to=${day(0)}`, '/api/insights'];
const APIS = [
  '/api/transactions?page=0&size=20', '/api/transactions?q=lunch', '/api/budgets', '/api/wallets', '/api/categories', '/api/bills/upcoming',
  `/api/calendar/events?from=${day(-15)}&to=${day(20)}`, `/api/reports/by-category?from=${month}&to=${day(0)}`, '/api/notifications', '/api/tasks',
];

const login = await fetch(`${BASE}/api/auth/login`, {
  method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ email: 'demo@dayora.lk', password: 'Demo@2026' }),
});
if (!login.ok) throw new Error(`Login failed: ${login.status}`);
const headers = { Authorization: `Bearer ${(await login.json()).accessToken}` };

const times = new Map();
const failures = new Map();
const started = performance.now();
const elapsed = () => (performance.now() - started) / 1000;
const record = (name, ms) => elapsed() > WARM_UP && times.set(name, [...(times.get(name) ?? []), ms]);

async function get(path) {
  const t = performance.now();
  const res = await fetch(BASE + path, { headers });
  await res.arrayBuffer();
  const name = path.split('?')[0];
  if (!res.ok) failures.set(`${res.status} ${name}`, (failures.get(`${res.status} ${name}`) ?? 0) + 1);
  record(name, performance.now() - t);
}

async function user() {
  await new Promise((r) => setTimeout(r, Math.random() * 1000));
  while (elapsed() < SECONDS + WARM_UP) {
    const t = performance.now();
    await Promise.all(DASHBOARD.map(get));
    record('Dashboard (all requests)', performance.now() - t);
    for (const path of APIS) {
      await new Promise((r) => setTimeout(r, 100 + Math.random() * 300));
      await get(path);
    }
  }
}
await Promise.all(Array.from({ length: USERS }, user));

const at = (sorted, p) => Math.round(sorted[Math.min(sorted.length - 1, Math.floor(sorted.length * p))]);
const rows = [...times].map(([name, list]) => {
  const s = list.sort((a, b) => a - b);
  const target = name.startsWith('Dashboard') ? 2000 : 500;
  return { name, requests: s.length, 'median ms': at(s, 0.5), 'p95 ms': at(s, 0.95), 'max ms': Math.round(s.at(-1)), target, ok: at(s, 0.95) < target };
});
console.log(`${USERS} users, ${SECONDS} s`);
console.table(rows);
if (failures.size) console.log('Failed requests:', Object.fromEntries(failures));
process.exit(failures.size === 0 && (REPORT_ONLY || rows.every((r) => r.ok)) ? 0 : 1);
