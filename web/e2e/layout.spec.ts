import { mkdirSync } from 'node:fs';
import { expect, type Page, test } from '@playwright/test';
import { PORT, PORT_4X3 } from '../playwright.config';
import { BUILD_VERSION, control, pairInSafari, reportHostVersion } from './support';

interface Rect {
  x: number;
  y: number;
  width: number;
  height: number;
}

const VIEWPORTS = [
  { width: 1080, height: 810 },
  { width: 810, height: 1080 },
  { width: 1180, height: 820 },
  { width: 1024, height: 768 },
  { width: 1366, height: 1024 },
];
const DECKS = [
  { name: '4x3', port: PORT_4X3 },
  { name: '16x9', port: PORT },
];
const MODES = ['50-50', '70-30-en-pantalla', '70-30-completa', 'ampliado'] as const;
const RECORDED = new Set(['1080x810', '810x1080']);

async function rects(page: Page, selector: string): Promise<Rect[]> {
  return page.locator(selector).evaluateAll((elements) =>
    elements
      .map((element) => {
        const rect = element.getBoundingClientRect();
        return { x: rect.x, y: rect.y, width: rect.width, height: rect.height };
      })
      .filter((rect) => rect.width > 0 && rect.height > 0),
  );
}

function overlaps(a: Rect, b: Rect): boolean {
  return a.x < b.x + b.width - 0.5 && b.x < a.x + a.width - 0.5 && a.y < b.y + b.height - 0.5 && b.y < a.y + a.height - 0.5;
}

function inside(rect: Rect, width: number, height: number): boolean {
  return within(rect, { x: 0, y: 0, width, height });
}

function within(rect: Rect, box: Rect): boolean {
  return rect.x >= box.x - 0.5 && rect.y >= box.y - 0.5 && rect.x + rect.width <= box.x + box.width + 0.5 && rect.y + rect.height <= box.y + box.height + 0.5;
}

async function settle(page: Page): Promise<void> {
  await page.evaluate(() => new Promise((resolve) => requestAnimationFrame(() => requestAnimationFrame(resolve))));
}

async function chooseMode(page: Page, mode: (typeof MODES)[number]): Promise<void> {
  const screen = page.locator('.pane').nth(0);
  const full = page.locator('.pane').nth(1);
  if (mode === '50-50') {
    await full.getByRole('button', { name: 'Mitad y mitad' }).click();
  } else if (mode === '70-30-en-pantalla') {
    await screen.getByRole('button', { name: 'Agrandar este panel' }).click();
  } else if (mode === '70-30-completa') {
    await full.getByRole('button', { name: 'Agrandar este panel' }).click();
  } else {
    await full.getByRole('button', { name: 'Ampliar a toda la pantalla' }).click();
    await expect(page.getByRole('button', { name: 'Salir de la vista ampliada' })).toBeVisible();
  }
  await settle(page);
}

async function check(page: Page, mode: (typeof MODES)[number], label: string): Promise<void> {
  const viewport = page.viewportSize();
  if (viewport === null) {
    throw new Error('no viewport');
  }
  const scroll = await page.evaluate(() => {
    const root = document.scrollingElement ?? document.documentElement;
    return { height: root.scrollHeight, width: root.scrollWidth };
  });
  expect(scroll.height, `${label}: la página no scrollea en alto`).toBeLessThanOrEqual(viewport.height);
  expect(scroll.width, `${label}: la página no scrollea en ancho`).toBeLessThanOrEqual(viewport.width);

  const expanded = mode === 'ampliado';
  const slides = expanded ? await rects(page, '.pane.expanded .frame') : await rects(page, '.pane .frame, .next-frame');
  const zoom = expanded ? await rects(page, '.pane.expanded .zoom') : await rects(page, '.info .zoom');
  expect(zoom.length, `${label}: hay controles de zoom`).toBeGreaterThan(0);
  for (const control of zoom) {
    expect(inside(control, viewport.width, viewport.height), `${label}: los controles de zoom entran en la pantalla`).toBe(true);
    for (const slide of slides) {
      expect(overlaps(control, slide), `${label}: los controles de zoom no tapan una diapositiva`).toBe(false);
    }
  }
  if (expanded) {
    for (const rect of await rects(page, '.expanded-count, .exit-button')) {
      expect(inside(rect, viewport.width, viewport.height), `${label}: el contador y Salir entran en la pantalla`).toBe(true);
    }
    return;
  }
  const [area] = await rects(page, '.slides');
  const [info] = await rects(page, '.info');
  const blocks = await rects(page, '.info, .notes');
  for (const frame of await rects(page, '.pane .frame')) {
    expect(within(frame, area), `${label}: las diapositivas entran enteras`).toBe(true);
    for (const block of blocks) {
      expect(overlaps(frame, block), `${label}: ninguna diapositiva pisa el contador, SIGUE o NOTAS`).toBe(false);
    }
  }
  for (const control of zoom) {
    expect(within(control, info), `${label}: el zoom queda en su columna`).toBe(true);
  }
  const required = await rects(page, '.counter, .next, .next-frame, .notes');
  expect(required.length, `${label}: están el contador, SIGUE y NOTAS`).toBe(4);
  for (const rect of required) {
    expect(within(rect, area), `${label}: el contador, SIGUE y NOTAS entran enteros`).toBe(true);
  }
  const next = await rects(page, '.next-frame');
  expect(next[0].height, `${label}: SIGUE tiene por lo menos 120 de alto`).toBeGreaterThanOrEqual(119.5);
}

async function shoot(page: Page, name: string): Promise<void> {
  const viewport = page.viewportSize();
  const size = viewport === null ? 'x' : `${viewport.width}x${viewport.height}`;
  const record = process.env.ATRIL_RECORD && RECORDED.has(size);
  const folder = record ? 'e2e/screenshots/layout' : 'test-results/layout';
  mkdirSync(folder, { recursive: true });
  await page.screenshot({ path: `${folder}/${name}.png`, animations: 'disabled' });
}

for (const deck of DECKS) {
  for (const viewport of VIEWPORTS) {
    test(`fits ${deck.name} at ${viewport.width}x${viewport.height} in every mode with short and long notes`, async ({ page }) => {
      await page.setViewportSize(viewport);
      await page.emulateMedia({ reducedMotion: 'reduce' });
      await reportHostVersion(page, BUILD_VERSION);
      await pairInSafari(page, deck.port);
      for (let press = 0; press < 12; press++) {
        await control(page, 'p', deck.port);
      }
      await expect(page.locator('.count')).toHaveText(/^Diapositiva 1 de \d+$/);

      for (const notes of ['cortas', 'largas'] as const) {
        if (notes === 'largas') {
          await control(page, 'n', deck.port);
          await expect(page.locator('.count')).toHaveText(/^Diapositiva 2 de \d+$/);
        }
        for (const mode of MODES) {
          const label = `${deck.name} ${viewport.width}x${viewport.height} ${mode} notas ${notes}`;
          await chooseMode(page, mode);
          await check(page, mode, label);
          await shoot(page, `${deck.name}-${viewport.width}x${viewport.height}-${mode}-notas-${notes}`);
          const zoomIn = mode === 'ampliado' ? page.locator('.pane.expanded').getByRole('button', { name: 'Acercar' }) : page.locator('.info').getByRole('button', { name: 'Acercar' });
          await zoomIn.click();
          await settle(page);
          await check(page, mode, `${label} con zoom`);
          await page.getByRole('button', { name: 'Restablecer zoom' }).last().click();
          if (mode === 'ampliado') {
            await page.getByRole('button', { name: 'Salir de la vista ampliada' }).click();
            await settle(page);
          }
        }
      }
    });
  }
}

test('scrolls inside instead of hiding the slides in a short window', async ({ page }) => {
  await page.setViewportSize({ width: 844, height: 390 });
  await page.emulateMedia({ reducedMotion: 'reduce' });
  await reportHostVersion(page, BUILD_VERSION);
  await pairInSafari(page, PORT);
  await expect(page.locator('.slides.scrolls')).toHaveCount(1);

  for (const frame of await rects(page, '.pane .frame')) {
    expect(frame.height, 'las diapositivas no desaparecen').toBeGreaterThanOrEqual(79.5);
  }
  const documentHeight = await page.evaluate(() => (document.scrollingElement ?? document.documentElement).scrollHeight);
  expect(documentHeight, 'la página no scrollea').toBeLessThanOrEqual(390);
  const inner = await page.locator('.slides').evaluate((element) => element.scrollHeight - element.clientHeight);
  expect(inner, 'scrollea la vista').toBeGreaterThan(0);
  await shoot(page, '16x9-844x390-ventana-baja');
});
