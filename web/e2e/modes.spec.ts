import { expect, type Request, test } from '@playwright/test';
import { BUILD_VERSION, control, pairInSafari, reportHostVersion, shot, widthRatio } from './support';

test.beforeEach(async ({ page }) => {
  await reportHostVersion(page, BUILD_VERSION);
});

test('switches between 50/50, 70/30 and the expanded view of each panel', async ({ page }) => {
  await pairInSafari(page);
  const screen = page.locator('.pane').nth(0);
  const full = page.locator('.pane').nth(1);
  const even = (pane: typeof screen) => pane.getByRole('button', { name: 'Mitad y mitad' });
  const large = (pane: typeof screen) => pane.getByRole('button', { name: 'Agrandar este panel' });
  const expand = (pane: typeof screen) => pane.getByRole('button', { name: 'Ampliar a toda la pantalla' });
  const exit = page.getByRole('button', { name: 'Salir de la vista ampliada' });

  await expect(even(full)).toHaveAttribute('aria-pressed', 'true');
  await expect(even(screen)).toHaveAttribute('aria-pressed', 'false');
  await expect(screen.locator('img')).toHaveCount(1);
  await expect(full.locator('img')).toHaveCount(1);
  await expect(page.locator('.next img')).toHaveCount(1);
  await shot(page, 'modo-50-50');
  const imageRequests: string[] = [];
  const recordImages = (request: Request) => {
    if (/\/v1\/(presentations|live)\//.test(request.url())) {
      imageRequests.push(request.url());
    }
  };
  page.on('request', recordImages);

  await large(screen).click();
  await expect.poll(() => widthRatio(screen, full)).toBeGreaterThan(1.8);
  await expect(large(screen)).toHaveAttribute('aria-pressed', 'true');
  await expect(even(full)).toHaveAttribute('aria-pressed', 'false');
  await shot(page, 'modo-70-30-en-pantalla');

  await large(full).click();
  await expect.poll(() => widthRatio(full, screen)).toBeGreaterThan(1.8);
  await expect(large(full)).toHaveAttribute('aria-pressed', 'true');
  await expect(large(screen)).toHaveAttribute('aria-pressed', 'false');
  await shot(page, 'modo-70-30-completa');

  await expand(full).click();
  await expect(exit).toBeVisible();
  const box = await exit.boundingBox();
  expect(box !== null && box.height >= 44 && box.width >= 44 && box.y >= 0).toBe(true);
  await expect(page.locator('.expanded-count')).toHaveText(/^\d+ de \d+/);
  const viewport = page.viewportSize();
  const covered = await full.boundingBox();
  expect(viewport !== null && covered !== null && covered.width >= viewport.width - 1 && covered.y + covered.height >= viewport.height - 1).toBe(true);
  await shot(page, 'ampliado-completa');
  await exit.click();
  await expect(exit).toHaveCount(0);
  await expect(large(full)).toHaveAttribute('aria-pressed', 'true');

  await expand(screen).click();
  await expect(exit).toBeVisible();
  await expect(screen.locator('img')).toHaveCount(1);
  const screenCovers = await screen.boundingBox();
  expect(viewport !== null && screenCovers !== null && screenCovers.width >= viewport.width - 1 && screenCovers.y + screenCovers.height >= viewport.height - 1).toBe(true);
  await shot(page, 'ampliado-en-pantalla');
  await page.locator('.expanded-bar').getByRole('button', { name: 'Mitad y mitad' }).click();
  await expect(exit).toHaveCount(0);
  await expect(even(screen)).toHaveAttribute('aria-pressed', 'true');
  await expect(even(full)).toHaveAttribute('aria-pressed', 'false');
  page.off('request', recordImages);
  expect(imageRequests).toEqual([]);

  await expand(screen).click();
  await expect(exit).toBeVisible();
  await page.reload();
  await expect(page.getByText('EN PANTALLA')).toBeVisible();
  await expect(exit).toHaveCount(0);
  await expect(even(screen)).toHaveAttribute('aria-pressed', 'true');
});

test('reloads by itself when the notebook runs another version', async ({ page }) => {
  await pairInSafari(page);
  await page.unroute('**/v1/hello');
  await reportHostVersion(page, '9.9.9');
  await page.evaluate(() => {
    (window as unknown as { beforeUpdate?: boolean }).beforeUpdate = true;
  });

  await control(page, 'd');

  await expect.poll(() => page.evaluate(() => (window as unknown as { beforeUpdate?: boolean }).beforeUpdate === true), { timeout: 20_000 }).toBe(false);
  await expect(page.getByText('EN PANTALLA')).toBeVisible();

  await page.evaluate(() => {
    (window as unknown as { beforeUpdate?: boolean }).beforeUpdate = true;
  });
  await control(page, 'd');
  await page.waitForTimeout(5000);
  await expect(page.getByText('EN PANTALLA')).toBeVisible();
  expect(await page.evaluate(() => (window as unknown as { beforeUpdate?: boolean }).beforeUpdate === true)).toBe(true);
});

test('zooms the marked panel with buttons and keeps the level on a new slide', async ({ page }) => {
  await page.emulateMedia({ reducedMotion: 'reduce' });
  await pairInSafari(page);
  for (let press = 0; press < 12; press++) {
    await control(page, 'p');
  }
  await expect(page.locator('.count')).toHaveText(/^Diapositiva 1 de \d+$/);
  const screen = page.locator('.pane').nth(0);
  const full = page.locator('.pane').nth(1);
  const zoom = page.locator('.info .zoom');

  await expect(zoom.getByText('1×')).toBeVisible();
  await expect(zoom.getByRole('button', { name: 'Mover arriba' })).toHaveCount(0);
  await zoom.getByRole('button', { name: 'Acercar' }).click();
  await zoom.getByRole('button', { name: 'Acercar' }).click();
  await expect(zoom.getByText('2×')).toBeVisible();
  await expect(full.locator('.zoom-layer')).toHaveAttribute('style', /scale\(2\)/);
  await expect(screen.locator('.zoom-layer')).toHaveAttribute('style', /scale\(1\)/);
  await expect(zoom.getByRole('button', { name: 'Mover arriba' })).toBeVisible();

  await zoom.getByRole('button', { name: 'Mover abajo' }).click();
  await expect(full.locator('.zoom-layer')).toHaveAttribute('style', /translate\(-50%, -70%\) scale\(2\)/);
  await shot(page, 'zoom-2x');

  await control(page, 'n');
  await expect(page.locator('.count')).toHaveText(/^Diapositiva 2 de \d+$/);
  await expect(zoom.getByText('2×')).toBeVisible();
  await expect(full.locator('.zoom-layer')).toHaveAttribute('style', /translate\(-50%(, 0%)?\) scale\(2\)/);

  await zoom.getByRole('button', { name: 'Restablecer zoom' }).click();
  await expect(zoom.getByText('1×')).toBeVisible();
  await expect(zoom.getByRole('button', { name: 'Mover arriba' })).toHaveCount(0);

  await full.getByRole('button', { name: 'Ampliar a toda la pantalla' }).click();
  const inline = page.locator('.pane.expanded .zoom');
  await inline.getByRole('button', { name: 'Acercar' }).click();
  await expect(full.locator('.zoom-layer')).toHaveAttribute('style', /scale\(1\.5\)/);
  await expect(inline.getByRole('button', { name: 'Mover a la derecha' })).toBeVisible();
  await shot(page, 'ampliado-con-zoom');
  await page.getByRole('button', { name: 'Salir de la vista ampliada' }).click();

  await page.reload();
  await expect(page.locator('.info .zoom').getByText('1×')).toBeVisible();
});
