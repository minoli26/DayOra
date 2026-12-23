import { defineConfig, type PlaywrightTestConfig } from '@playwright/test';

/**
 * Browser tests against the running Docker stack with demo data:
 *   docker compose up -d --build && docker compose run --rm backend --demo-seed
 *   npx playwright install chromium && npm run e2e
 * E2E_CHROMIUM can point to a Chromium that is already installed.
 */
const launchOptions = process.env.E2E_CHROMIUM ? { executablePath: process.env.E2E_CHROMIUM } : {};
const chromium = { browserName: 'chromium', launchOptions } as const;

const config: PlaywrightTestConfig = {
  testDir: '.',
  outputDir: '../node_modules/.tmp/e2e-results',
  globalSetup: './login.ts',
  fullyParallel: true,
  workers: process.env.CI ? 2 : 3,
  retries: process.env.CI ? 1 : 0,
  timeout: 30_000,
  reporter: process.env.CI ? [['github'], ['html', { open: 'never', outputFolder: '../playwright-report' }]] : 'line',
  use: {
    baseURL: process.env.E2E_BASE_URL ?? 'http://localhost:3000',
    storageState: 'node_modules/.tmp/e2e-session.json',
    trace: 'retain-on-failure',
  },
  projects: [
    // E28-01: the three widths of the acceptance criteria
    { name: 'phone-360', testMatch: 'responsive.spec.ts', use: { ...chromium, viewport: { width: 360, height: 740 }, hasTouch: true } },
    { name: 'tablet-768', testMatch: 'responsive.spec.ts', use: { ...chromium, viewport: { width: 768, height: 1024 } } },
    { name: 'laptop-1280', testMatch: 'responsive.spec.ts', use: { ...chromium, viewport: { width: 1280, height: 800 } } },
    // E28-02 .. E28-04
    { name: 'offline', testMatch: 'offline.spec.ts', use: { ...chromium, viewport: { width: 390, height: 844 } } },
    // E30-03 the Sprint 4 journeys
    { name: 'sprint4', testMatch: 'sprint4.spec.ts', use: { ...chromium, viewport: { width: 1280, height: 800 } } },
  ],
};

export default defineConfig(config);
