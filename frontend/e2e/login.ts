import { mkdirSync, writeFileSync } from 'node:fs';
import { request, type FullConfig } from '@playwright/test';

export const SESSION = 'node_modules/.tmp/e2e-session.json';

/** Logs in once as the demo user (E00-11) and saves the session the way the app stores it. */
export default async function login(config: FullConfig) {
  const baseURL = config.projects[0].use.baseURL!;
  const api = await request.newContext({ baseURL });
  const res = await api.post('/api/auth/login', { data: { email: 'demo@dayora.lk', password: 'Demo@2026' } });
  if (!res.ok()) throw new Error(`Demo login failed (${res.status()}). Load the demo data first: docker compose run --rm backend --demo-seed`);
  const s = await res.json();
  const state = { accessToken: s.accessToken, refreshToken: s.refreshToken, expiresAt: Date.now() + s.expiresIn * 1000, user: s.user };
  mkdirSync('node_modules/.tmp', { recursive: true });
  writeFileSync(SESSION, JSON.stringify({
    cookies: [],
    origins: [{ origin: new URL(baseURL).origin, localStorage: [{ name: 'dayora-auth', value: JSON.stringify({ state, version: 0 }) }] }],
  }));
  await api.dispose();
}
