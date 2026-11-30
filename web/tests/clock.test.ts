import { describe, expect, it } from 'vitest';
import { HostClock } from '../src/clock';

function observeAhead(clock: HostClock, aheadMs: number, second: number): void {
  const host = Date.UTC(2026, 10, 29, 18, 30, second);
  clock.observe(new Date(host).toISOString(), host + aheadMs, false);
}

describe('HostClock', () => {
  it('assumes the same time until it has a fresh sample', () => {
    expect(new HostClock().offset()).toBe(0);
  });

  it('ignores the first snapshot of each connection, whose time is from the last change', () => {
    const clock = new HostClock();
    clock.observe('2026-11-29T18:20:00.000Z', Date.parse('2026-11-29T18:35:00.000Z'), true);
    expect(clock.offset()).toBe(0);
  });

  it('measures how far ahead the iPad is with the median of the samples', () => {
    const clock = new HostClock();
    [3000, 2000, 90000, 2500].forEach((ahead, second) => observeAhead(clock, ahead, second));
    expect(clock.offset()).toBe(3000);
  });

  it('keeps only the last ten samples', () => {
    const clock = new HostClock();
    for (let second = 0; second < 10; second++) {
      observeAhead(clock, 60000, second);
    }
    for (let second = 10; second < 20; second++) {
      observeAhead(clock, -1000, second);
    }
    expect(clock.offset()).toBe(-1000);
  });

  it('ignores a time it cannot read', () => {
    const clock = new HostClock();
    clock.observe('ayer', Date.now(), false);
    expect(clock.offset()).toBe(0);
  });
});
