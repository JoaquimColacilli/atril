import type { ComponentChildren } from 'preact';
import { useEffect, useRef, useState } from 'preact/hooks';

export function Glyph({ size = 64 }: { size?: number }) {
  return (
    <svg class="glyph" width={size} height={size} viewBox="28 30 52 52" aria-hidden="true">
      <path d="M31 43 L75 35 L77 44 L33 52 Z" />
      <path d="M51.5 49 H57.5 V74 H51.5 Z" />
      <path d="M40 73 H69 Q71 73 71 75 V77 Q71 79 69 79 H40 Q38 79 38 77 V75 Q38 73 40 73 Z" />
    </svg>
  );
}

export function Message({ title, body, top, children }: { title: string; body?: string; top?: ComponentChildren; children?: ComponentChildren }) {
  return (
    <main class="message">
      <div class="message-box">
        {top}
        <h1>{title}</h1>
        {body ? <p class="secondary">{body}</p> : null}
        {children ? <div class="actions">{children}</div> : null}
      </div>
    </main>
  );
}

export function useNow(intervalMs: number): number {
  const [now, setNow] = useState(Date.now());
  useEffect(() => {
    const timer = setInterval(() => setNow(Date.now()), intervalMs);
    return () => clearInterval(timer);
  }, [intervalMs]);
  return now;
}

const FADE_MS = 160;
const RETRY_MS = [1000, 2000, 4000, 5000];

interface Shown {
  src: string;
  url: string;
}

function attemptUrl(src: string, attempt: number): string {
  return attempt === 0 ? src : `${src}${src.indexOf('?') === -1 ? '?' : '&'}retry=${attempt}`;
}

export function SwapImage({ src, dim, fallback }: { src: string; dim?: boolean; fallback: ComponentChildren }) {
  const [current, setCurrent] = useState<Shown | null>(null);
  const [previous, setPrevious] = useState<string | null>(null);
  const [failed, setFailed] = useState(false);
  const shown = useRef<Shown | null>(null);

  useEffect(() => {
    if (shown.current !== null && shown.current.src === src) {
      setFailed(false);
      return undefined;
    }
    let active = true;
    let attempt = 0;
    let retry: ReturnType<typeof setTimeout> | null = null;
    const load = () => {
      const url = attemptUrl(src, attempt);
      const loader = new Image();
      loader.onload = () => {
        if (!active) {
          return;
        }
        setPrevious(shown.current !== null ? shown.current.url : null);
        shown.current = { src, url };
        setCurrent(shown.current);
        setFailed(false);
      };
      loader.onerror = () => {
        if (!active) {
          return;
        }
        setFailed(true);
        retry = setTimeout(load, RETRY_MS[Math.min(attempt, RETRY_MS.length - 1)]);
        attempt += 1;
      };
      loader.src = url;
    };
    load();
    return () => {
      active = false;
      if (retry !== null) {
        clearTimeout(retry);
      }
    };
  }, [src]);

  useEffect(() => {
    if (previous === null) {
      return undefined;
    }
    const timer = setTimeout(() => setPrevious(null), FADE_MS);
    return () => clearTimeout(timer);
  }, [previous]);

  if (failed) {
    return <>{fallback}</>;
  }
  const style = dim ? ' dim' : '';
  return (
    <div class="swap">
      {previous ? <img class={`swap-image${style}`} src={previous} alt="" /> : null}
      {current ? <img key={current.url} class={`swap-image fade${style}`} src={current.url} alt="" /> : null}
    </div>
  );
}