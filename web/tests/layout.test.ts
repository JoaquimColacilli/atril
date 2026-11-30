import { describe, expect, it } from 'vitest';
import { computeLayout, CONTROLS, CONTROLS_GAP, fitLayout, HEADER, type Layout, type LayoutInput, MIN_FRAME, NEXT_LABEL, NEXT_MIN, NOTES_LABEL, NOTES_MIN, PANE_GAP, SECTION_GAP } from '../src/layout';
import type { Panel } from '../src/view';

const COUNTER = 70;
const VIEWPORTS: Array<[number, number]> = [
  [1080, 810],
  [810, 1080],
  [1180, 820],
  [1024, 768],
  [1366, 1024],
];
const RATIOS = [4 / 3, 16 / 9];
const MODES: Array<{ name: string; weights: Record<Panel, number>; info: Panel }> = [
  { name: '50/50', weights: { screen: 1, full: 1 }, info: 'screen' },
  { name: '70/30 desde EN PANTALLA', weights: { screen: 7, full: 3 }, info: 'full' },
  { name: '70/30 desde COMPLETA', weights: { screen: 3, full: 7 }, info: 'screen' },
];

function area(width: number, height: number): { width: number; height: number } {
  return { width: width - 48, height: height - 108 };
}

function input(viewport: [number, number], ratio: number, mode: (typeof MODES)[number]): LayoutInput {
  return { ...area(viewport[0], viewport[1]), ratio, weights: mode.weights, info: mode.info, counter: COUNTER, headers: { screen: HEADER, full: HEADER } };
}

function infoBottom(layout: Layout): number {
  const controls = CONTROLS[layout.controls];
  const row = layout.beside ? Math.max(layout.next.height, controls.height) : layout.next.height + CONTROLS_GAP + controls.height;
  return layout.info.y + COUNTER + SECTION_GAP + NEXT_LABEL + row;
}

const cases = VIEWPORTS.flatMap((viewport) => RATIOS.flatMap((ratio) => MODES.map((mode) => ({ viewport, ratio, mode }))));

describe('layout', () => {
  it.each(cases)('fits $viewport at $ratio in $mode.name', ({ viewport, ratio, mode }) => {
    const request = input(viewport, ratio, mode);
    const layout = computeLayout(request);
    const notesPanel: Panel = mode.info === 'screen' ? 'full' : 'screen';

    for (const panel of ['screen', 'full'] as const) {
      const frame = layout.frames[panel];
      const pane = layout.panes[panel];
      expect(Math.abs(frame.width / frame.height - ratio)).toBeLessThan(0.02);
      expect(frame.y).toBe(HEADER);
      expect(frame.x).toBeGreaterThanOrEqual(pane.x - 0.5);
      expect(frame.x + frame.width).toBeLessThanOrEqual(pane.x + pane.width + 0.5);
    }
    expect(infoBottom(layout)).toBeLessThanOrEqual(request.height + 0.5);
    expect(layout.next.height).toBeGreaterThanOrEqual(NEXT_MIN - 0.5);
    expect(Math.abs(layout.next.width / layout.next.height - ratio)).toBeLessThan(0.02);
    expect(layout.notes.height).toBeGreaterThanOrEqual(NOTES_LABEL + NOTES_MIN - 0.5);
    expect(layout.notes.x).toBe(layout.panes[notesPanel].x);
    expect(layout.info.x).toBe(layout.panes[mode.info].x);
    const controls = CONTROLS[layout.controls];
    const used = layout.beside ? layout.next.width + PANE_GAP + controls.width : Math.max(layout.next.width, controls.width);
    expect(used).toBeLessThanOrEqual(layout.info.width + 0.5);
  });

  it.each(cases)('makes the slides as big as it can at $viewport, $ratio, $mode.name', ({ viewport, ratio, mode }) => {
    const request = input(viewport, ratio, mode);
    const layout = computeLayout(request);
    const notesPanel: Panel = mode.info === 'screen' ? 'full' : 'screen';
    const widthBound = (panel: Panel) => layout.panes[panel].width - layout.frames[panel].width < ratio + 1;
    const infoFull = request.height - infoBottom(layout) < 1.5;
    const notesAtMinimum = layout.notes.height - (NOTES_LABEL + NOTES_MIN) < 1.5;

    expect(widthBound(mode.info) || infoFull || (mode.weights.screen === mode.weights.full && notesAtMinimum)).toBe(true);
    expect(widthBound(notesPanel) || notesAtMinimum || (mode.weights.screen === mode.weights.full && infoFull)).toBe(true);
  });

  it('keeps both slides the same size in 50/50', () => {
    const layout = computeLayout(input([1024, 768], 4 / 3, MODES[0]));

    expect(layout.frames.screen.width).toBe(layout.frames.full.width);
    expect(layout.frames.screen.height).toBe(layout.frames.full.height);
  });

  it('shrinks the slides just enough when the height is short', () => {
    const request = input([1024, 768], 4 / 3, MODES[0]);
    const layout = computeLayout(request);

    expect(layout.frames.screen.width).toBeLessThan(layout.panes.screen.width - 1);
    expect(request.height - infoBottom(layout)).toBeLessThan(1.5);
  });

  it('leaves the iPad at 1080×810 in 70/30 with SIGUE whole and room for the notes', () => {
    const layout = computeLayout(input([1080, 810], 4 / 3, MODES[2]));

    expect(layout.info.x).toBe(0);
    expect(layout.next.height).toBeGreaterThanOrEqual(NEXT_MIN);
    expect(layout.notes.height).toBeGreaterThanOrEqual(NOTES_LABEL + NOTES_MIN);
    expect(layout.frames.full.height).toBeGreaterThan(layout.frames.screen.height);
  });

  it('leaves room for a pane header that wraps in a narrow column', () => {
    const request = { ...input([810, 1080], 4 / 3, MODES[2]), headers: { screen: 84, full: HEADER } };
    const layout = computeLayout(request);

    expect(layout.frames.screen.y).toBe(84);
    expect(layout.frames.full.y).toBe(HEADER);
    expect(layout.info.y).toBe(84 + layout.frames.screen.height + SECTION_GAP);
    expect(infoBottom(layout)).toBeLessThanOrEqual(request.height + 0.5);
  });

  it.each(cases)('keeps $viewport at $ratio in $mode.name as it is, without scroll', ({ viewport, ratio, mode }) => {
    const request = input(viewport, ratio, mode);
    const fitted = fitLayout(request);

    expect(fitted.height).toBe(request.height);
    expect(fitted.frames).toEqual(computeLayout(request).frames);
  });

  it.each([
    [844, 390],
    [700, 500],
    [1024, 400],
  ])('grows and scrolls inside a short %ix%i window instead of hiding the slides', (width, height) => {
    for (const mode of MODES) {
      const request = input([width, height], 16 / 9, mode);
      const fitted = fitLayout(request);

      expect(fitted.height).toBeGreaterThan(request.height);
      for (const panel of ['screen', 'full'] as const) {
        const target = Math.min(MIN_FRAME, Math.floor(fitted.panes[panel].width / (16 / 9)));
        expect(fitted.frames[panel].height).toBeGreaterThanOrEqual(target - 1);
      }
      expect(infoBottom(fitted)).toBeLessThanOrEqual(fitted.height + 0.5);
      expect(fitted.notes.height).toBeGreaterThanOrEqual(NOTES_LABEL + NOTES_MIN - 0.5);
    }
  });

  it('puts SIGUE and the zoom controls side by side only when they fit', () => {
    const wide = computeLayout(input([1080, 810], 4 / 3, MODES[0]));
    const portrait = computeLayout(input([810, 1080], 4 / 3, MODES[2]));
    const landscape = computeLayout(input([1080, 810], 4 / 3, MODES[2]));

    expect([wide.beside, wide.controls]).toEqual([true, 'row']);
    expect([portrait.beside, portrait.controls]).toEqual([false, 'stack']);
    expect([landscape.beside, landscape.controls]).toEqual([false, 'row']);
  });
});
