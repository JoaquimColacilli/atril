import { afterEach, describe, expect, it, vi } from 'vitest';
import { pair } from '../src/api';

describe('pair', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
    vi.useRealTimers();
  });

  it('gives up as offline when the notebook does not answer in 10 s', async () => {
    vi.useFakeTimers();
    vi.stubGlobal('fetch', () => new Promise(() => undefined));
    let settled: unknown = 'pending';
    void pair('123456', { id: 'd_1', name: 'iPad', version: '0.2.0' }).then((outcome) => {
      settled = outcome;
    });

    await vi.advanceTimersByTimeAsync(9900);
    expect(settled).toBe('pending');
    await vi.advanceTimersByTimeAsync(100);
    expect(settled).toEqual({ result: 'offline', host: null });
  });
});
