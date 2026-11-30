import { describe, expect, it } from 'vitest';
import { isIpad } from '../src/device';

const IPAD_IOS_12 = 'Mozilla/5.0 (iPad; CPU OS 12_5_7 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/12.1.2 Mobile/15E148 Safari/604.1';
const IPADOS_DESKTOP_MODE = 'Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.0 Safari/605.1.15';
const WINDOWS_CHROME = 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/140.0.0.0 Safari/537.36';

describe('isIpad', () => {
  it('recognizes an iPad by its user agent', () => {
    expect(isIpad(IPAD_IOS_12, true)).toBe(true);
  });

  it('recognizes iPadOS asking for the desktop site because it has touch', () => {
    expect(isIpad(IPADOS_DESKTOP_MODE, true)).toBe(true);
  });

  it('does not call a Mac or a PC an iPad', () => {
    expect(isIpad(IPADOS_DESKTOP_MODE, false)).toBe(false);
    expect(isIpad(WINDOWS_CHROME, true)).toBe(false);
  });
});
