import { DEFAULT_LAYOUT, type Layout, readLayout, writeLayout } from './view';

const KEYS = {
  device: 'atril.device',
  host: 'atril.host',
  notes: 'atril.notes',
  autolock: 'atril.autolock',
  safari: 'atril.safari',
  view: 'atril.view',
  reloadedFor: 'atril.reloadedFor',
} as const;

export const NOTES_DEFAULT = 28;
export const NOTES_MIN = 18;
export const NOTES_MAX = 56;
export const NOTES_STEP = 4;

function read(key: string): string | null {
  try {
    return window.localStorage.getItem(key);
  } catch {
    return null;
  }
}

function write(key: string, value: string | null): void {
  try {
    if (value === null) {
      window.localStorage.removeItem(key);
    } else {
      window.localStorage.setItem(key, value);
    }
  } catch {
    return;
  }
}

export function deviceId(): string {
  const existing = read(KEYS.device);
  if (existing) {
    return existing;
  }
  const created = uuid();
  write(KEYS.device, created);
  return created;
}

export function uuid(): string {
  const bytes = new Uint8Array(16);
  window.crypto.getRandomValues(bytes);
  bytes[6] = (bytes[6] & 0x0f) | 0x40;
  bytes[8] = (bytes[8] & 0x3f) | 0x80;
  const hex = Array.prototype.map.call(bytes, (byte: number) => (byte + 0x100).toString(16).slice(1)).join('');
  return `${hex.slice(0, 8)}-${hex.slice(8, 12)}-${hex.slice(12, 16)}-${hex.slice(16, 20)}-${hex.slice(20)}`;
}

export function pairedHost(): string | null {
  return read(KEYS.host);
}

export function rememberHost(name: string | null): void {
  write(KEYS.host, name);
}

export function notesSize(): number {
  const stored = Number(read(KEYS.notes));
  return clampNotes(stored > 0 ? stored : NOTES_DEFAULT);
}

export function saveNotesSize(size: number): number {
  const clamped = clampNotes(size);
  write(KEYS.notes, String(clamped));
  return clamped;
}

export function clampNotes(size: number): number {
  return Math.min(NOTES_MAX, Math.max(NOTES_MIN, Math.round(size)));
}

export function autolockShown(): boolean {
  return read(KEYS.autolock) === '1';
}

export function markAutolockShown(): void {
  write(KEYS.autolock, '1');
}

export function safariChosen(): boolean {
  return read(KEYS.safari) === '1';
}

export function chooseSafari(): void {
  write(KEYS.safari, '1');
}

export function viewLayout(): Layout {
  return readLayout(read(KEYS.view)) ?? DEFAULT_LAYOUT;
}

export function saveViewLayout(layout: Layout): void {
  write(KEYS.view, writeLayout(layout));
}

export function reloadedFor(): string | null {
  try {
    return window.sessionStorage.getItem(KEYS.reloadedFor);
  } catch {
    return null;
  }
}

export function markReloadedFor(version: string): void {
  try {
    window.sessionStorage.setItem(KEYS.reloadedFor, version);
  } catch {
    return;
  }
}