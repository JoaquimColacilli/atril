export function shouldReload(build: string, host: string | null, reloadedFor: string | null): boolean {
  return host !== null && host !== build && host !== reloadedFor;
}

export function hostVersion(hello: unknown): string | null {
  if (typeof hello !== 'object' || hello === null) {
    return null;
  }
  const host = (hello as { host?: unknown }).host;
  if (typeof host !== 'object' || host === null) {
    return null;
  }
  const version = (host as { version?: unknown }).version;
  return typeof version === 'string' && version !== '' ? version : null;
}
