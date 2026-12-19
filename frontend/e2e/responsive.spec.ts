import { expect, test, type Page } from '@playwright/test';
import { PAGES, PUBLIC_PAGES } from './pages';

/** No sideways scrolling of the page, and nothing cut off at the right edge (E28-01). */
async function expectFits(page: Page) {
  const result = await page.evaluate(() => {
    // the app reserves room for the scrollbar, which clientWidth does not subtract when scrollbars are hidden
    const width = Math.round(document.documentElement.getBoundingClientRect().width);
    // content inside its own scroll area (wide tables, heat maps) may be wider
    const scrolls = (el: Element | null): boolean =>
      el !== null && el !== document.body && (/(auto|scroll|hidden|clip)/.test(getComputedStyle(el).overflowX) || scrolls(el.parentElement));
    const outside = [...document.querySelectorAll('body *')]
      .filter((el) => {
        const r = el.getBoundingClientRect();
        return r.width > 0 && r.height > 0 && r.right > width + 1 && !scrolls(el.parentElement) && getComputedStyle(el).visibility !== 'hidden';
      })
      .slice(0, 5)
      .map((el) => `${el.tagName.toLowerCase()}.${String(el.getAttribute('class')).slice(0, 80)} "${el.textContent?.trim().slice(0, 40)}"`);
    return { page: document.documentElement.scrollWidth - width, outside };
  });
  expect(result).toEqual({ page: 0, outside: [] });
}

async function open(page: Page, path: string) {
  await page.goto(path);
  await expect(page.locator('#main, form').first()).toBeVisible();
  // the live connection stays open, so "networkidle" is about normal requests only
  await page.waitForLoadState('networkidle');
}

for (const path of PAGES) {
  test(`${path} fits`, async ({ page }) => {
    await open(page, path);
    await expect(page.getByText('Something went wrong')).toHaveCount(0);
    await expectFits(page);
  });
}

test.describe('logged out', () => {
  test.use({ storageState: { cookies: [], origins: [] } });
  for (const path of PUBLIC_PAGES) {
    test(`${path} fits`, async ({ page }) => {
      await open(page, path);
      await expectFits(page);
    });
  }
});

test('the expense form fits and its buttons can be reached', async ({ page }) => {
  await open(page, '/transactions');
  await page.getByRole('button', { name: 'Add expense' }).first().click();
  const dialog = page.getByRole('dialog');
  await expect(dialog).toBeVisible();
  await dialog.getByRole('button', { name: 'Add', exact: true }).scrollIntoViewIfNeeded();
  await expect(dialog.getByRole('button', { name: 'Add', exact: true })).toBeInViewport();
  await expectFits(page);
});
