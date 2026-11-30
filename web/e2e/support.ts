import { readFileSync } from 'node:fs';
import { expect, type Locator, type Page } from '@playwright/test';
import { PORT } from '../playwright.config';

export const BUILD_VERSION = (JSON.parse(readFileSync(new URL('../package.json', import.meta.url), 'utf8')) as { version: string }).version;

export async function control(page: Page, key: string, port = PORT): Promise<void> {
  const response = await page.request.post(`http://127.0.0.1:${port + 1}/${key}`);
  expect(response.status()).toBe(204);
}

export async function shot(page: Page, name: string): Promise<void> {
  const viewport = page.viewportSize();
  const orientation = viewport !== null && viewport.width > viewport.height ? 'horizontal' : 'vertical';
  const folder = process.env.ATRIL_RECORD ? 'e2e/screenshots' : 'test-results/screenshots';
  await page.screenshot({ path: `${folder}/ipad-${orientation}-${name}.png`, animations: 'disabled' });
}

export async function reportHostVersion(page: Page, version: string): Promise<void> {
  await page.route('**/v1/hello', async (route) => {
    const response = await route.fetch();
    const body = (await response.json()) as { host: { version: string } };
    body.host.version = version;
    await route.fulfill({ response, json: body });
  });
}

export async function pairInSafari(page: Page, port = PORT): Promise<void> {
  await page.goto(`http://127.0.0.1:${port}/?code=123456`);
  await page.getByRole('button', { name: 'Seguir en Safari igual' }).click();
  await page.getByRole('button', { name: 'Listo' }).click();
  await expect(page.getByText('EN PANTALLA')).toBeVisible();
}

export async function widthRatio(wide: Locator, narrow: Locator): Promise<number> {
  const a = await wide.boundingBox();
  const b = await narrow.boundingBox();
  return a !== null && b !== null && b.width > 0 ? a.width / b.width : 0;
}
