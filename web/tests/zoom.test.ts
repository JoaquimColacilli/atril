import { describe, expect, it } from 'vitest';
import { applyZoom, canPan, NO_ZOOM, pan, resetZoom, slideChanged, type Zoom, zoomIn, zoomOut, zoomScale, zoomTransform } from '../src/zoom';

function times(zoom: Zoom, count: number, step: (current: Zoom) => Zoom): Zoom {
  let current = zoom;
  for (let i = 0; i < count; i++) {
    current = step(current);
  }
  return current;
}

describe('zoom', () => {
  it('starts at 1× centered and goes up to 3× in steps of 0.5', () => {
    expect(zoomScale(NO_ZOOM)).toBe(1);
    expect(NO_ZOOM).toEqual({ step: 0, x: 0.5, y: 0.5 });
    const scales = [1, 2, 3, 4, 5].map((count) => zoomScale(times(NO_ZOOM, count, zoomIn)));

    expect(scales).toEqual([1.5, 2, 2.5, 3, 3]);
  });

  it('zooms out to 1× and centers the view again', () => {
    const moved = pan(times(NO_ZOOM, 2, zoomIn), 'right');

    expect(zoomOut(zoomOut(moved))).toEqual(NO_ZOOM);
    expect(zoomOut(NO_ZOOM)).toEqual(NO_ZOOM);
  });

  it('moves a fifth of what is visible with each arrow', () => {
    const double = times(NO_ZOOM, 2, zoomIn);
    const triple = times(NO_ZOOM, 4, zoomIn);

    expect(pan(double, 'right').x).toBeCloseTo(0.6);
    expect(pan(double, 'down').y).toBeCloseTo(0.6);
    expect(pan(double, 'left').x).toBeCloseTo(0.4);
    expect(pan(double, 'up').y).toBeCloseTo(0.4);
    expect(pan(triple, 'right').x).toBeCloseTo(0.5 + 0.2 / 3);
  });

  it('stops at the edges of the slide', () => {
    const double = times(NO_ZOOM, 2, zoomIn);
    const edge = times(double, 5, (current) => pan(current, 'right'));

    expect(edge.x).toBeCloseTo(0.75);
    expect(canPan(edge, 'right')).toBe(false);
    expect(canPan(edge, 'left')).toBe(true);
    expect(times(double, 5, (current) => pan(current, 'up')).y).toBeCloseTo(0.25);
  });

  it('does not move at 1×', () => {
    expect(pan(NO_ZOOM, 'right')).toEqual(NO_ZOOM);
    expect(canPan(NO_ZOOM, 'down')).toBe(false);
  });

  it('keeps the view inside the slide when the level changes', () => {
    const corner = times(times(NO_ZOOM, 2, zoomIn), 5, (current) => pan(current, 'right'));

    expect(zoomOut(corner).x).toBeCloseTo(1 - 1 / 3);
    expect(zoomIn(corner).x).toBeCloseTo(0.75);
  });

  it('resets to 1× centered', () => {
    expect(resetZoom()).toEqual(NO_ZOOM);
  });

  it('keeps the level on a new slide and goes back to the top center', () => {
    const moved = pan(pan(times(NO_ZOOM, 2, zoomIn), 'right'), 'down');
    const next = slideChanged(moved);

    expect(next.step).toBe(moved.step);
    expect(next.x).toBeCloseTo(0.5);
    expect(next.y).toBeCloseTo(0.25);
    expect(slideChanged(NO_ZOOM)).toEqual(NO_ZOOM);
  });

  it('runs each button through one action', () => {
    const double = applyZoom(applyZoom(NO_ZOOM, 'in'), 'in');

    expect(zoomScale(double)).toBe(2);
    expect(applyZoom(double, 'out')).toEqual(zoomOut(double));
    expect(applyZoom(double, 'down')).toEqual(pan(double, 'down'));
    expect(applyZoom(double, 'reset')).toEqual(NO_ZOOM);
  });

  it('puts the center of the view in the middle of the frame', () => {
    expect(zoomTransform(NO_ZOOM)).toBe('translate(0%, 0%) scale(1)');
    expect(zoomTransform(times(NO_ZOOM, 2, zoomIn))).toBe('translate(-50%, -50%) scale(2)');
  });
});
