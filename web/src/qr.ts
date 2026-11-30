export interface Launch {
  code: string | null;
  name: string | null;
}

type Fetcher = (url: string, init: RequestInit) => Promise<{ ok: boolean }>;

const CODE = /^\d{6}$/;
const LOCAL_NAME = /^[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.local$/i;

export function readLaunch(search: string): Launch {
  const params = new URLSearchParams(search);
  const code = params.get('code');
  const name = params.get('name');
  return {
    code: code !== null && CODE.test(code) ? code : null,
    name: name !== null && LOCAL_NAME.test(name) ? name.toLowerCase() : null,
  };
}

export function hostUrl(name: string, port: string, path: string): string {
  return `http://${name}${port ? `:${port}` : ''}${path}`;
}

export function launchUrl(name: string, port: string, code: string | null): string {
  return hostUrl(name, port, code ? `/?code=${code}` : '/');
}

export function resolves(name: string, port: string, fetcher: Fetcher, timeoutMs = 2500): Promise<boolean> {
  const timeout = new Promise<boolean>((resolve) => {
    setTimeout(() => resolve(false), timeoutMs);
  });
  const probe = fetcher(hostUrl(name, port, '/v1/health'), { mode: 'cors', cache: 'no-store' }).then(
    (response) => response.ok,
    () => false,
  );
  return Promise.race([probe, timeout]);
}

export async function redirectTarget(location: { search: string; hostname: string; port: string }, fetcher: Fetcher): Promise<string | null> {
  const launch = readLaunch(location.search);
  if (launch.name === null || launch.name === location.hostname.toLowerCase()) {
    return null;
  }
  return (await resolves(launch.name, location.port, fetcher)) ? launchUrl(launch.name, location.port, launch.code) : null;
}