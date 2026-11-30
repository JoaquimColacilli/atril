import { describe, expect, it } from 'vitest';
import { choose, DEFAULT_LAYOUT, exitExpanded, fromLayout, marked, readLayout, settled, weights, writeLayout } from '../src/view';

const start = fromLayout(DEFAULT_LAYOUT);

describe('view modes', () => {
  it('starts at 50/50 marked on COMPLETA', () => {
    expect(weights(start)).toEqual({ screen: 1, full: 1 });
    expect(marked(start, 'full')).toBe('even');
    expect(marked(start, 'screen')).toBeNull();
  });

  it('enlarges the panel whose selector was touched', () => {
    expect(weights(choose(start, 'screen', 'large'))).toEqual({ screen: 7, full: 3 });
    expect(weights(choose(start, 'full', 'large'))).toEqual({ screen: 3, full: 7 });
  });

  it('marks only the selector touched last', () => {
    const state = choose(choose(start, 'full', 'large'), 'screen', 'even');

    expect(marked(state, 'screen')).toBe('even');
    expect(marked(state, 'full')).toBeNull();
  });

  it('expands one panel and goes back to the previous mode with Salir', () => {
    const before = choose(start, 'full', 'large');
    const expanded = choose(before, 'screen', 'expanded');

    expect(expanded.mode).toBe('expanded');
    expect(expanded.panel).toBe('screen');
    expect(marked(expanded, 'screen')).toBeNull();
    expect(marked(expanded, 'full')).toBeNull();
    expect(exitExpanded(expanded)).toEqual(before);
  });

  it('leaves the expanded view straight to 50/50 or 70/30 of that panel', () => {
    const expanded = choose(start, 'full', 'expanded');

    expect(choose(expanded, 'full', 'even')).toEqual(fromLayout({ panel: 'full', size: 'even' }));
    expect(choose(expanded, 'full', 'large')).toEqual(fromLayout({ panel: 'full', size: 'large' }));
  });

  it('keeps the layout of the previous mode underneath the expanded view', () => {
    const expanded = choose(choose(start, 'screen', 'large'), 'full', 'expanded');

    expect(weights(expanded)).toEqual({ screen: 7, full: 3 });
  });

  it('saves the panel and the size, never the expanded view', () => {
    const large = choose(start, 'screen', 'large');

    expect(settled(large)).toEqual({ panel: 'screen', size: 'large' });
    expect(settled(choose(large, 'full', 'expanded'))).toEqual({ panel: 'screen', size: 'large' });
  });

  it('reads back what it wrote and ignores anything else', () => {
    expect(readLayout(writeLayout({ panel: 'screen', size: 'large' }))).toEqual({ panel: 'screen', size: 'large' });
    expect(readLayout(writeLayout(DEFAULT_LAYOUT))).toEqual(DEFAULT_LAYOUT);
    expect(readLayout(null)).toBeNull();
    expect(readLayout('full:expanded')).toBeNull();
    expect(readLayout('otra cosa')).toBeNull();
  });
});
