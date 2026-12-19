import { expect, test, type Page } from '@playwright/test';

/** Runs in Chromium, Firefox and WebKit (E29-07): main screens, security headers and keyboard use. */
const MAIN_PAGES = ['/', '/transactions', '/calendar', '/insights', '/safe-to-spend', '/reports', '/tasks', '/notifications', '/your-data'];

/** Script errors and anything the Content-Security-Policy blocked. */
function collectErrors(page: Page): string[] {
  const errors: string[] = [];
  page.on('pageerror', (e) => errors.push(e.message));
  page.on('console', (m) => {
    if (m.type() === 'error' && /content.security.policy|refused to/i.test(m.text())) errors.push(m.text());
  });
  return errors;
}

for (const path of MAIN_PAGES) {
  test(`${path} works without errors`, async ({ page }) => {
    const errors = collectErrors(page);
    await page.goto(path);
    await expect(page.locator('#main').getByRole('heading').first()).toBeVisible();
    await page.waitForLoadState('networkidle');
    await expect(page.getByText('Something went wrong')).toHaveCount(0);
    expect(errors).toEqual([]);
  });
}

test('pages and static files carry the security headers', async ({ request }) => {
  const asset = /\/assets\/[\w.-]+\.js/.exec(await (await request.get('/')).text())![0];
  for (const path of ['/', '/transactions', '/sw.js', asset]) {
    const headers = (await request.get(path)).headers();
    expect(headers['content-security-policy'], path).toContain("script-src 'self';");
    expect(headers, path).toMatchObject({ 'x-content-type-options': 'nosniff', 'x-frame-options': 'DENY', 'referrer-policy': 'same-origin' });
  }
  expect((await request.get(asset)).headers()['cache-control']).toContain('immutable');
  expect((await request.get('/transactions')).headers()['cache-control']).toBe('no-cache');
});

test('a user can log in and an expense can be added and deleted', async ({ browser, baseURL }) => {
  const context = await browser.newContext({ baseURL, storageState: { cookies: [], origins: [] } });
  const page = await context.newPage();
  await page.goto('/login');
  await page.getByLabel('Email').fill('demo@dayora.lk');
  await page.getByLabel('Password', { exact: true }).fill('Demo@2026');
  await page.getByRole('button', { name: 'Log in' }).click();
  await expect(page.locator('#main')).toBeVisible();

  const note = `Browser test ${Date.now()}`;
  await page.goto('/transactions');
  await page.getByRole('button', { name: 'Add expense' }).first().click();
  const form = page.getByRole('dialog');
  await expect(form.getByLabel('Category').locator('option')).not.toHaveCount(1);
  await form.getByLabel('Amount (Rs.)').fill('75');
  await form.getByLabel('Category').selectOption({ index: 1 });
  await form.getByLabel('Note').fill(note);
  await form.getByRole('button', { name: 'Add', exact: true }).click();
  await expect(form).toBeHidden();
  await expect(page.getByRole('main').getByText(note)).toHaveCount(1);

  const session = await page.evaluate(() => JSON.parse(localStorage.getItem('dayora-auth')!).state.accessToken as string);
  const headers = { Authorization: `Bearer ${session}` };
  const found = await (await context.request.get('/api/transactions', { params: { q: note }, headers })).json();
  expect(found.items).toHaveLength(1);
  expect((await context.request.delete(`/api/transactions/${found.items[0].id}`, { headers })).ok()).toBe(true);
  await context.close();
});

test.describe('keyboard (E29-06)', () => {
  // Safari moves only between form fields with Tab unless the user switches full keyboard access on
  test.skip(({ browserName }) => browserName === 'webkit', 'Tab skips links and buttons in WebKit by default');

  test('the skip link is the first stop and the focus is visible', async ({ page }) => {
    await page.goto('/transactions');
    await expect(page.locator('#main')).toBeVisible();
    await page.keyboard.press('Tab');
    const skip = page.getByRole('link', { name: 'Skip to content' });
    await expect(skip).toBeFocused();
    await expect(skip).toBeInViewport();
    await page.keyboard.press('Tab');
    expect(await page.evaluate(() => getComputedStyle(document.activeElement!).boxShadow)).not.toBe('none');
  });

  test('a dialog opens, keeps the focus, closes with Escape and gives the focus back', async ({ page }) => {
    await page.goto('/transactions');
    const add = page.getByRole('button', { name: 'Add expense' }).first();
    await add.focus();
    await page.keyboard.press('Enter');
    const dialog = page.getByRole('dialog');
    await expect(dialog).toBeVisible();
    const inside = () => dialog.evaluate((d) => d.contains(document.activeElement));
    for (const key of ['Tab', 'Shift+Tab']) {
      for (let i = 0; i < 25; i++) {
        await page.keyboard.press(key);
        expect(await inside()).toBe(true);
      }
    }
    await page.keyboard.press('Escape');
    await expect(dialog).toBeHidden();
    await expect(add).toBeFocused();
  });

  for (const path of MAIN_PAGES) {
    test(`everything clickable on ${path} can get the focus`, async ({ page }) => {
      await page.goto(path);
      await expect(page.locator('#main')).toBeVisible();
      await page.waitForLoadState('networkidle');
      const unreachable = await page.evaluate(() => [...document.querySelectorAll<HTMLElement>('#main *')]
        .filter((el) => getComputedStyle(el).cursor === 'pointer' && el.offsetParent !== null
          && (el.parentElement === null || getComputedStyle(el.parentElement).cursor !== 'pointer')
          && !el.closest('a[href], button, input, select, textarea, label, summary, [tabindex], .recharts-wrapper')
          && !el.querySelector('a[href], button, input, select'))
        .map((el) => `${location.pathname} ${el.tagName} ${el.className} ${el.textContent?.slice(0, 30)}`));
      expect(unreachable).toEqual([]);
    });
  }
});
