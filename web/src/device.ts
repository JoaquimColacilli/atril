export function isIpad(userAgent: string, touch: boolean): boolean {
  return /\biPad\b/.test(userAgent) || (/\bMacintosh\b/.test(userAgent) && touch);
}
