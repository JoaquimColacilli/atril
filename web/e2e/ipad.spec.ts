import { expect, type Page, test } from '@playwright/test';
import { PORT } from '../playwright.config';

const CONTROL = `http://127.0.0.1:${PORT + 1}`;

async function control(page: Page, key: string): Promise<void> {
  const response = await page.request.post(`${CONTROL}/${key}`);
  expect(response.status()).toBe(204);
}

async function shot(page: Page, name: string): Promise<void> {
  const viewport = page.viewportSize();
  const orientation = viewport !== null && viewport.width > viewport.height ? 'horizontal' : 'vertical';
  const folder = process.env.ATRIL_RECORD ? 'e2e/screenshots' : 'test-results/screenshots';
  await page.screenshot({ path: `${folder}/ipad-${orientation}-${name}.png` });
}

async function notesSize(page: Page): Promise<number> {
  return page.locator('.notes-text').evaluate((element) => parseFloat(window.getComputedStyle(element).fontSize));
}

test('pairs, follows every state, reconnects, keeps the notes size and unpairs', async ({ page }) => {
  await page.goto('/?code=123456&name=no-existe.local');
  await expect(page.getByText('Agregá Atril a la pantalla de inicio')).toBeVisible();
  await expect(page).toHaveURL(/\/$/);
  await shot(page, '1-instalar');
  await page.getByRole('button', { name: 'Seguir en Safari igual' }).click();

  await expect(page.getByText('Que la pantalla no se apague')).toBeVisible();
  await shot(page, '2-bloqueo-automatico');
  await page.getByRole('button', { name: 'Listo' }).click();

  await expect(page.getByText('EN PANTALLA')).toBeVisible();
  await expect(page.getByText('COMPLETA')).toBeVisible();
  await expect(page.locator('.count')).toHaveText(/^Diapositiva \d+ de \d+$/);
  await expect(page.locator('.pane').first().locator('img')).toHaveCount(1);
  await shot(page, '3-en-vivo');

  for (let press = 0; press < 12 && (await page.locator('.clicks').count()) === 0; press++) {
    await control(page, 'n');
    await page.waitForTimeout(300);
  }
  await expect(page.locator('.clicks')).toHaveText(/^Falta(n)? \d+ clics?$/);
  await shot(page, '4-clics-pendientes');

  await control(page, 'b');
  await expect(page.getByText('La pantalla está en negro')).toBeVisible();
  await expect(page.locator('.pane').nth(1).locator('img')).toHaveCount(1);
  await shot(page, '5-negro');
  await control(page, 'b');
  await control(page, 'w');
  await expect(page.getByText('La pantalla está en blanco')).toBeVisible();
  await shot(page, '6-blanco');
  await control(page, 'w');
  await expect(page.getByText('La pantalla está en blanco')).toHaveCount(0);

  await page.route('**/v1/live/**', (route) => route.abort());
  await control(page, 'n');
  await expect(page.locator('.pane').first().getByText('Sin vista en vivo')).toBeVisible();
  await page.unroute('**/v1/live/**');
  await expect(page.locator('.pane').first().locator('img')).toHaveCount(1, { timeout: 15_000 });

  const before = await notesSize(page);
  await page.getByRole('button', { name: 'Letra más grande' }).click();
  await expect.poll(() => notesSize(page)).toBeGreaterThan(before);
  const larger = await notesSize(page);
  await page.reload();
  await expect(page.locator('.notes-text')).toBeVisible();
  expect(await notesSize(page)).toBe(larger);
  await page.getByRole('button', { name: 'Letra más chica' }).click();
  await expect.poll(() => notesSize(page)).toBe(before);

  await page.route('**/v1/events', (route) => route.abort());
  await control(page, 'd');
  await expect(page.getByText('Reconectando con la notebook…')).toBeVisible({ timeout: 15_000 });
  await shot(page, '7-reconectando');
  await page.unroute('**/v1/events');
  await expect(page.getByText('Reconectando con la notebook…')).toHaveCount(0, { timeout: 20_000 });
  await expect(page.locator('.count')).toBeVisible();

  await control(page, 'e');
  await expect(page.getByText('Terminó la presentación')).toBeVisible();
  await shot(page, '8-termino');
  await control(page, 'e');
  await control(page, 'n');
  await expect(page.locator('.count')).toBeVisible();

  page.once('dialog', (dialog) => dialog.accept());
  await page.locator('.host').click();
  await expect(page.getByText('Conectá este iPad con la notebook')).toBeVisible();
  await shot(page, '9-codigo');
});

test('rejects a wrong code with a clear message', async ({ page }) => {
  await page.goto('/');
  await page.getByRole('button', { name: 'Seguir en Safari igual' }).click();
  await page.getByLabel('Código').fill('000000');

  await expect(page.getByRole('alert')).toHaveText(/Ese código no sirve/);
});