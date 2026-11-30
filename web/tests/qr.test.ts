import { afterEach, describe, expect, it, vi } from 'vitest';
import { launchUrl, readLaunch, redirectTarget, resolves } from '../src/qr';

describe('readLaunch', () => {
  it('reads the code and the local name from the QR link', () => {
    expect(readLaunch('?code=017844&name=desktop-de89mi7.local')).toEqual({ code: '017844', name: 'desktop-de89mi7.local' });
  });

  it('ignores codes that are not six digits', () => {
    expect(readLaunch('?code=12345').code).toBeNull();
    expect(readLaunch('?code=1234567').code).toBeNull();
    expect(readLaunch('?code=abcdef').code).toBeNull();
  });

  it('only accepts .local names, so the page never redirects elsewhere', () => {
    expect(readLaunch('?name=evil.com').name).toBeNull();
    expect(readLaunch('?name=pc.local.evil.com').name).toBeNull();
    expect(readLaunch('?name=-pc.local').name).toBeNull();
    expect(readLaunch('?name=PC-IGLESIA.local').name).toBe('pc-iglesia.local');
  });
});

describe('redirect to the local name', () => {
  afterEach(() => vi.useRealTimers());

  const location = { search: '?code=017844&name=pc.local', hostname: '192.168.0.122', port: '47900' };

  it('moves to the local name when the iPad resolves it', async () => {
    const target = await redirectTarget(location, () => Promise.resolve({ ok: true }));

    expect(target).toBe('http://pc.local:47900/?code=017844');
  });

  it('stays on the IP when the name does not resolve', async () => {
    expect(await redirectTarget(location, () => Promise.reject(new Error('no route')))).toBeNull();
  });

  it('does not redirect when it is already there', async () => {
    expect(await redirectTarget({ ...location, hostname: 'pc.local' }, () => Promise.resolve({ ok: true }))).toBeNull();
  });

  it('gives up after a timeout', async () => {
    vi.useFakeTimers();
    const pending = resolves('pc.local', '47900', () => new Promise(() => undefined), 2500);
    await vi.advanceTimersByTimeAsync(2500);

    expect(await pending).toBe(false);
  });

  it('builds the launch link with and without code', () => {
    expect(launchUrl('pc.local', '47900', '017844')).toBe('http://pc.local:47900/?code=017844');
    expect(launchUrl('pc.local', '', null)).toBe('http://pc.local/');
  });
});