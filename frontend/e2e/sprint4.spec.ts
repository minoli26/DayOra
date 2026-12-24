import { expect, test, type Page } from '@playwright/test';

/** E30-03 end-to-end journeys of the Sprint 4 features, as the demo user. */

function noScriptErrors(page: Page): string[] {
  const errors: string[] = [];
  page.on('pageerror', (e) => errors.push(e.message));
  return errors;
}

test('study planner: make a plan and see it in the week', async ({ page }) => {
  const errors = noScriptErrors(page);
  await page.goto('/planner');
  await expect(page.getByRole('heading', { name: 'Study planner' })).toBeVisible();
  await page.getByRole('button', { name: /Make (my|a new) plan/ }).click();
  await expect(page.locator('.fc-timegrid-event').first()).toBeVisible({ timeout: 15_000 });
  await expect(page.getByText(/priority/i).first()).toBeVisible();
  expect(errors).toEqual([]);
});

test('time and money: busyness, the weekly chart and the correlations', async ({ page }) => {
  const errors = noScriptErrors(page);
  await page.goto('/time-money');
  await expect(page.getByRole('region', { name: 'Time and money summary' })).toContainText('of 100', { timeout: 15_000 });
  await expect(page.getByRole('heading', { name: 'Busy weeks and what you spent' })).toBeVisible();
  await expect(page.locator('.recharts-surface').first()).toBeVisible();
  // the statistics open on request
  const statistics = page.locator('details').filter({ hasText: 'The numbers behind this' });
  await statistics.locator('summary').click();
  await expect(statistics.getByRole('heading').first()).toBeVisible();
  expect(errors).toEqual([]);
});

test('life balance: the score and custom weights', async ({ page }) => {
  const errors = noScriptErrors(page);
  await page.goto('/life-balance');
  await expect(page.getByRole('region', { name: 'Life Balance Score' })).toContainText('of 100', { timeout: 15_000 });
  await expect(page.getByRole('region', { name: 'Weakest area' })).toBeVisible();
  const save = page.getByRole('button', { name: 'Save weights' });
  await page.getByRole('button', { name: 'Exam season' }).click();
  await expect(page.getByRole('status').filter({ hasText: 'Total' })).toHaveText(/Total 100%/);
  await save.click();
  await expect(page.getByText('weight 40%').first()).toBeVisible();
  // back to equal weights for the other tests
  await page.getByRole('button', { name: 'Equal' }).click();
  await save.click();
  await expect(page.getByText('weight 40%')).toHaveCount(0);
  expect(errors).toEqual([]);
});

test('assistant: ask a question and get an answer from the tools', async ({ page }) => {
  const errors = noScriptErrors(page);
  await page.goto('/assistant');
  await page.getByLabel('Message').fill('How much can I spend today?');
  await page.getByRole('button', { name: 'Send' }).click();
  await expect(page.getByText(/safe to spend/i).first()).toBeVisible({ timeout: 60_000 });
  await expect(page.getByText('Safe to spend', { exact: true }).last()).toBeVisible();
  expect(errors).toEqual([]);
});

test('quizzes and Ask my notes open', async ({ page }) => {
  const errors = noScriptErrors(page);
  await page.goto('/quizzes');
  await expect(page.locator('#main').getByRole('heading').first()).toBeVisible();
  await page.goto('/ask-notes');
  await expect(page.locator('#main').getByRole('heading').first()).toBeVisible();
  expect(errors).toEqual([]);
});
