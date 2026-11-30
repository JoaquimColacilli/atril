import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { Connection } from '../src/live';
import { BACKOFF_STEPS, DEAD_AFTER, LiveStream, type ProbeResult, type SourceLike, UNSTABLE_AFTER } from '../src/stream';

class FakeSource implements SourceLike {
  onerror: ((event: Event) => void) | null = null;
  closed = false;
  private readonly listeners = new Map<string, (event: MessageEvent) => void>();

  addEventListener(type: string, listener: (event: MessageEvent) => void): void {
    this.listeners.set(type, listener);
  }

  close(): void {
    this.closed = true;
  }

  emit(type: string, data = '{}'): void {
    this.listeners.get(type)?.({ data } as MessageEvent);
  }

  fail(): void {
    this.onerror?.({} as Event);
  }
}

const SNAPSHOT = JSON.stringify({ protocol: 1, revision: 1, hostTime: '2026-11-29T18:30:12.345Z', host: { id: 'h_0', name: 'Notebook', version: '0.2.0' }, powerPoint: 'connected', presentation: null, show: null });

describe('LiveStream', () => {
  let sources: FakeSource[];
  let connections: Connection[];
  let probeResult: ProbeResult;
  let stream: LiveStream;

  beforeEach(() => {
    vi.useFakeTimers();
    sources = [];
    connections = [];
    probeResult = 'offline';
    stream = new LiveStream({
      open: () => {
        const source = new FakeSource();
        sources.push(source);
        return source;
      },
      probe: () => Promise.resolve(probeResult),
      onState: () => undefined,
      onConnection: (connection) => connections.push(connection),
      random: () => 0,
    });
  });

  afterEach(() => {
    stream.stop();
    vi.useRealTimers();
  });

  it('goes live with the first state', () => {
    stream.start();
    sources[0].emit('state', SNAPSHOT);

    expect(connections).toEqual(['live']);
  });

  it('reconnects with the protocol backoff after an error', async () => {
    stream.start();
    sources[0].emit('state', SNAPSHOT);
    sources[0].fail();
    await vi.advanceTimersByTimeAsync(0);

    expect(sources[0].closed).toBe(true);
    expect(connections).toContain('reconnecting');
    await vi.advanceTimersByTimeAsync(BACKOFF_STEPS[0] / 2 - 1);
    expect(sources).toHaveLength(1);
    await vi.advanceTimersByTimeAsync(1);
    expect(sources).toHaveLength(2);

    sources[1].fail();
    await vi.advanceTimersByTimeAsync(BACKOFF_STEPS[1] / 2 - 1);
    expect(sources).toHaveLength(2);
    await vi.advanceTimersByTimeAsync(1);
    expect(sources).toHaveLength(3);
  });

  it('keeps the backoff between half and the whole step', async () => {
    const { backoffDelay } = await import('../src/stream');

    expect(backoffDelay(0, () => 0)).toBe(250);
    expect(backoffDelay(0, () => 1)).toBe(500);
    expect(backoffDelay(10, () => 1)).toBe(5000);
  });

  it('declares the connection dead after 35 s without events', async () => {
    stream.start();
    sources[0].emit('state', SNAPSHOT);

    await vi.advanceTimersByTimeAsync(UNSTABLE_AFTER);
    expect(connections[connections.length - 1]).toBe('unstable');
    await vi.advanceTimersByTimeAsync(DEAD_AFTER - UNSTABLE_AFTER);

    expect(sources[0].closed).toBe(true);
    expect(connections[connections.length - 1]).toBe('reconnecting');
  });

  it('counts pings as signs of life', async () => {
    stream.start();
    sources[0].emit('state', SNAPSHOT);
    await vi.advanceTimersByTimeAsync(DEAD_AFTER - 1);
    sources[0].emit('ping');
    await vi.advanceTimersByTimeAsync(DEAD_AFTER - 1);

    expect(sources[0].closed).toBe(false);
  });

  it('stops for good when the host no longer knows this device', async () => {
    probeResult = 'unauthorized';
    stream.start();
    sources[0].emit('state', SNAPSHOT);
    sources[0].fail();
    await vi.advanceTimersByTimeAsync(10_000);

    expect(connections[connections.length - 1]).toBe('unpaired');
    expect(sources).toHaveLength(1);
  });

  it('reconnects at once when coming back to the foreground', async () => {
    stream.start();
    sources[0].emit('state', SNAPSHOT);
    sources[0].fail();
    await vi.advanceTimersByTimeAsync(0);

    stream.resume();

    expect(sources).toHaveLength(2);
    expect(sources[0].closed).toBe(true);
  });

  it('stays connecting while the first connection fails', async () => {
    stream.start();
    sources[0].fail();
    await vi.advanceTimersByTimeAsync(0);

    expect(connections).toEqual(['connecting']);
  });

  it('tells which state is the first of its connection', async () => {
    const firsts: boolean[] = [];
    stream = new LiveStream({
      open: () => {
        const source = new FakeSource();
        sources.push(source);
        return source;
      },
      probe: () => Promise.resolve(probeResult),
      onState: (_snapshot, first) => {
        firsts.push(first);
      },
      onConnection: (connection) => connections.push(connection),
      random: () => 0,
    });
    stream.start();
    sources[0].emit('state', SNAPSHOT);
    sources[0].emit('state', SNAPSHOT);
    sources[0].fail();
    await vi.advanceTimersByTimeAsync(BACKOFF_STEPS[0]);
    sources[1].emit('state', SNAPSHOT);

    expect(firsts).toEqual([true, false, true]);
  });

  it('drops a probe that a newer connection made stale', async () => {
    let release: (result: ProbeResult) => void = () => undefined;
    stream = new LiveStream({
      open: () => {
        const source = new FakeSource();
        sources.push(source);
        return source;
      },
      probe: () =>
        new Promise<ProbeResult>((resolve) => {
          release = resolve;
        }),
      onState: () => undefined,
      onConnection: (connection) => connections.push(connection),
      random: () => 0,
    });
    stream.start();
    sources[0].emit('state', SNAPSHOT);
    sources[0].fail();
    stream.resume();
    sources[1].emit('state', SNAPSHOT);
    release('ok');
    await vi.advanceTimersByTimeAsync(BACKOFF_STEPS[BACKOFF_STEPS.length - 1]);

    expect(sources).toHaveLength(2);
    expect(sources[1].closed).toBe(false);
  });
});