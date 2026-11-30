import { readFileSync } from 'node:fs';
import { describe, expect, it } from 'vitest';
import { formatElapsed, LiveReducer, reconnectNotice, type SlidesView } from '../src/live';
import type { StateSnapshot } from '../src/protocol';

function fixture(name: string): StateSnapshot {
  return JSON.parse(readFileSync(new URL(`../../protocol/v1/fixtures/${name}`, import.meta.url), 'utf8')) as StateSnapshot;
}

function slides(snapshot: StateSnapshot, reducer = new LiveReducer()): SlidesView {
  const view = reducer.reduce(snapshot);
  if (view.kind !== 'slides') {
    throw new Error(`expected slides, got ${view.kind}`);
  }
  return view;
}

describe('LiveReducer', () => {
  it('maps a running show with its capture, counter, clicks and next', () => {
    const view = slides(fixture('state-running.json'));

    expect(view.live).toEqual({ kind: 'capture', src: '/v1/live/c_5b1e9a3f0c7d2e48.jpg' });
    expect(view.image).toBe('/v1/presentations/p_8f2a6c1d9e4b7a30/slides/6.png');
    expect(view.position).toBe(6);
    expect(view.total).toBe(23);
    expect(view.clicksRemaining).toBe(2);
    expect(view.next).toEqual({ index: 8, image: '/v1/presentations/p_8f2a6c1d9e4b7a30/slides/8.png' });
    expect(view.ended).toBeNull();
  });

  it('shows no live view without a capture but keeps the full slide', () => {
    const view = slides(fixture('state-running-no-capture.json'));

    expect(view.live).toEqual({ kind: 'unavailable' });
    expect(view.image).not.toBeNull();
  });

  it('treats an older host without screen as no live view', () => {
    const snapshot = fixture('state-running.json');
    delete snapshot.show!.current.screen;

    expect(slides(snapshot).live).toEqual({ kind: 'unavailable' });
  });

  it('shows black and white on the live view while the full slide stays', () => {
    const black = slides(fixture('state-black.json'));
    const running = fixture('state-running.json');
    running.show!.status = 'white';
    const white = slides(running);

    expect(black.live).toEqual({ kind: 'black' });
    expect(black.image).not.toBeNull();
    expect(white.live).toEqual({ kind: 'white' });
  });

  it('marks the end of the show and stops the timer', () => {
    const view = slides(fixture('state-ended.json'));

    expect(view.ended).toBe('showEnded');
    expect(view.live).toEqual({ kind: 'unavailable' });
    expect(view.startedAt).toBeNull();
  });

  it('keeps the last slide when PowerPoint closes during a show', () => {
    const reducer = new LiveReducer();
    slides(fixture('state-running.json'), reducer);

    const view = slides(fixture('state-powerpoint-not-running.json'), reducer);

    expect(view.ended).toBe('powerPointClosed');
    expect(view.index).toBe(6);
  });

  it('keeps the last slide while PowerPoint is busy', () => {
    const reducer = new LiveReducer();
    slides(fixture('state-running.json'), reducer);
    const busy = fixture('state-running.json');
    busy.powerPoint = 'busy';
    busy.show = null;

    const view = slides(busy, reducer);

    expect(view.busy).toBe(true);
    expect(view.ended).toBeNull();
  });

  it('waits for PowerPoint and for the show', () => {
    expect(new LiveReducer().reduce(fixture('state-powerpoint-not-running.json'))).toMatchObject({ kind: 'waiting', reason: 'powerPoint' });
    expect(new LiveReducer().reduce(fixture('state-waiting-show.json'))).toMatchObject({ kind: 'waiting', reason: 'show' });
  });

  it('reports hidden and last slides', () => {
    expect(slides(fixture('state-hidden-slide.json')).position).toBeNull();
    expect(slides(fixture('state-last-slide.json')).next).toBeNull();
  });

  it('is connecting before the first snapshot', () => {
    expect(new LiveReducer().reduce(null)).toEqual({ kind: 'connecting' });
  });
});

describe('reconnectNotice', () => {
  it('waits 3 s before the notice and 60 s before the stronger one', () => {
    expect(reconnectNotice('reconnecting', 0, 2999)).toBeNull();
    expect(reconnectNotice('reconnecting', 0, 3000)).toBe('trying');
    expect(reconnectNotice('reconnecting', 0, 60000)).toBe('stillTrying');
    expect(reconnectNotice('live', 0, 60000)).toBeNull();
  });
});

describe('formatElapsed', () => {
  it('formats minutes and hours', () => {
    expect(formatElapsed(65_000)).toBe('1:05');
    expect(formatElapsed((3600 + 5 * 60 + 9) * 1000)).toBe('1:05:09');
    expect(formatElapsed(-5)).toBe('0:00');
  });
});