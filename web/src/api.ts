import type { ProbeResult } from './stream';
import { hostVersion } from './update';

export type PairResult = 'paired' | 'invalidCode' | 'tooManyAttempts' | 'offline';

export interface PairOutcome {
  result: PairResult;
  host: string | null;
}

export interface WebDevice {
  id: string;
  name: string;
  version: string;
}

const PROBE_TIMEOUT = 4000;
const PAIR_TIMEOUT = 10000;

function within<T>(request: Promise<T>, timeoutMs: number, fallback: T): Promise<T> {
  let timer: ReturnType<typeof setTimeout> | undefined;
  const timeout = new Promise<T>((resolve) => {
    timer = setTimeout(() => resolve(fallback), timeoutMs);
  });
  return Promise.race([request, timeout]).then((value) => {
    clearTimeout(timer);
    return value;
  });
}

export function pair(code: string, device: WebDevice): Promise<PairOutcome> {
  return within(requestPairing(code, device), PAIR_TIMEOUT, { result: 'offline', host: null });
}

async function requestPairing(code: string, device: WebDevice): Promise<PairOutcome> {
  try {
    const response = await fetch('/v1/pair', {
      method: 'POST',
      credentials: 'same-origin',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ code, device: { id: device.id, name: device.name, platform: 'web', appVersion: device.version } }),
    });
    if (response.ok) {
      const body = (await response.json()) as { host?: { name?: string } };
      return { result: 'paired', host: body.host && body.host.name ? body.host.name : null };
    }
    if (response.status === 401) {
      return { result: 'invalidCode', host: null };
    }
    return { result: response.status === 429 ? 'tooManyAttempts' : 'offline', host: null };
  } catch {
    return { result: 'offline', host: null };
  }
}

export function probe(): Promise<ProbeResult> {
  const request = fetch('/v1/state', { credentials: 'same-origin', cache: 'no-store' }).then(
    (response): ProbeResult => (response.status === 401 ? 'unauthorized' : response.ok ? 'ok' : 'offline'),
    (): ProbeResult => 'offline',
  );
  return within(request, PROBE_TIMEOUT, 'offline');
}

export function fetchHostVersion(): Promise<string | null> {
  const request = fetch('/v1/hello', { credentials: 'same-origin', cache: 'no-store' }).then(
    (response) => (response.ok ? response.json().then(hostVersion, () => null) : null),
    () => null,
  );
  return within(request, PROBE_TIMEOUT, null);
}

export async function unpair(): Promise<void> {
  try {
    await fetch('/v1/devices/self', { method: 'DELETE', credentials: 'same-origin' });
  } catch {
    return;
  }
}