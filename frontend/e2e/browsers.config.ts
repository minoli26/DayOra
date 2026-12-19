import { defineConfig } from '@playwright/test';
import base from './playwright.config';

/**
 * The quality checks in the engines of Chrome/Edge, Firefox and Safari (E29-07):
 *   npx playwright install chromium firefox webkit && npx playwright test -c e2e/browsers.config.ts
 */
const chromium = process.env.E2E_CHROMIUM ? { launchOptions: { executablePath: process.env.E2E_CHROMIUM } } : {};
const viewport = { width: 1280, height: 800 };

export default defineConfig({
  ...base,
  testMatch: 'quality.spec.ts',
  // GitHub's machines are much slower, above all right after the server started
  ...(process.env.CI ? { timeout: 90_000, expect: { timeout: 20_000 } } : {}),
  projects: [
    { name: 'chromium', use: { browserName: 'chromium', viewport, ...chromium } },
    { name: 'firefox', use: { browserName: 'firefox', viewport } },
    { name: 'webkit', use: { browserName: 'webkit', viewport } },
  ],
});
