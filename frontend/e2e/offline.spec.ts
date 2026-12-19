import { expect, test, type Page } from '@playwright/test';

const ready = (page: Page) => page.evaluate(async () => { await navigator.serviceWorker.ready; });

test('the manifest describes an installable app and its icons exist', async ({ page, request }) => {
  await page.goto('/');
  const href = await page.locator('link[rel=manifest]').getAttribute('href');
  const res = await request.get(href!);
  expect(res.headers()['content-type']).toContain('application/manifest+json');
  const manifest = await res.json();
  expect(manifest).toMatchObject({ name: 'DayOra', display: 'standalone', start_url: '/' });
  expect(manifest.icons.map((i: { sizes: string }) => i.sizes)).toEqual(expect.arrayContaining(['192x192', '512x512']));
  for (const icon of manifest.icons) expect((await request.get(icon.src)).headers()['content-type']).toBe('image/png');
});

test('an expense added offline survives a reload and is sent once', async ({ page, context }) => {
  const note = `Offline tea ${Date.now()}`;
  await page.goto('/transactions');
  await ready(page);
  // categories and wallets are stored once the form has loaded them
  await page.getByRole('button', { name: 'Add expense' }).first().click();
  await expect(page.getByRole('dialog').getByLabel('Category').locator('option')).not.toHaveCount(1);
  await page.waitForLoadState('networkidle');
  await page.getByRole('dialog').getByRole('button', { name: 'Cancel' }).click();

  await context.setOffline(true);
  await page.reload();
  await expect(page.getByText('Offline', { exact: true })).toBeVisible();

  await page.getByRole('button', { name: 'Add expense' }).first().click();
  const form = page.getByRole('dialog');
  await form.getByLabel('Amount (Rs.)').fill('120');
  await form.getByLabel('Category').selectOption({ index: 1 });
  await form.getByLabel('Note').fill(note);
  await form.getByRole('button', { name: 'Add', exact: true }).click();
  await expect(form).toBeHidden();
  await expect(page.getByText('1 pending sync')).toBeVisible();

  await page.reload();
  await expect(page.getByText('1 pending sync')).toBeVisible();

  await context.setOffline(false);
  await expect(page.getByText('1 pending sync')).toBeHidden({ timeout: 15_000 });
  await page.goto(`/transactions?q=${encodeURIComponent(note)}`);
  await expect(page.getByRole('main').getByText(note)).toHaveCount(1);
});
