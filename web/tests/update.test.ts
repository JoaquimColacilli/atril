import { describe, expect, it } from 'vitest';
import { hostVersion, shouldReload } from '../src/update';

describe('update after a reconnection', () => {
  it('reloads when the host runs another version', () => {
    expect(shouldReload('0.3.0', '0.4.0', null)).toBe(true);
  });

  it('stays when the versions match', () => {
    expect(shouldReload('0.3.0', '0.3.0', null)).toBe(false);
  });

  it('reloads only once for the same host version', () => {
    expect(shouldReload('0.3.0', '0.4.0', '0.4.0')).toBe(false);
    expect(shouldReload('0.3.0', '0.5.0', '0.4.0')).toBe(true);
  });

  it('does nothing without a host version', () => {
    expect(shouldReload('0.3.0', null, null)).toBe(false);
  });

  it('reads the host version from /v1/hello', () => {
    expect(hostVersion({ protocol: 1, host: { id: 'h_0', name: 'Notebook', version: '0.4.0' } })).toBe('0.4.0');
    expect(hostVersion({ host: { version: '' } })).toBeNull();
    expect(hostVersion({ host: null })).toBeNull();
    expect(hostVersion('nada')).toBeNull();
  });
});
