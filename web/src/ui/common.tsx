import type { ComponentChildren } from 'preact';
import { useEffect, useState } from 'preact/hooks';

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

export function SwapImage({ src, dim }: { src: string; dim?: boolean }) {
  const [current, setCurrent] = useState<string | null>(null);
  const [previous, setPrevious] = useState<string | null>(null);

  useEffect(() => {
    if (src === current) {
      return undefined;
    }
    let active = true;
    const loader = new Image();
    loader.onload = () => {
      if (active) {
        setPrevious(current);
        setCurrent(src);
      }
    };
    loader.src = src;
    return () => {
      active = false;
    };
  }, [src]);

  useEffect(() => {
    if (previous === null) {
      return undefined;
    }
    const timer = setTimeout(() => setPrevious(null), FADE_MS);
    return () => clearTimeout(timer);
  }, [previous]);

  const style = dim ? ' dim' : '';
  return (
    <div class="swap">
      {previous ? <img class={`swap-image${style}`} src={previous} alt="" /> : null}
      {current ? <img key={current} class={`swap-image fade${style}`} src={current} alt="" /> : null}
    </div>
  );
}