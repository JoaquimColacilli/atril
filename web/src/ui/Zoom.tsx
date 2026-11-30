import type { ComponentChildren, RefObject } from 'preact';
import { useEffect, useRef } from 'preact/hooks';
import type { ControlsShape } from '../layout';
import { text } from '../strings';
import { canPan, type Direction, type Zoom, type ZoomAction, ZOOM_LEVELS, zoomScale } from '../zoom';

const HOLD_DELAY_MS = 400;
const REPEAT_MS = 140;

function Magnifier({ plus }: { plus: boolean }) {
  return (
    <svg width="24" height="24" viewBox="0 0 24 24" aria-hidden="true">
      <circle cx="10.5" cy="10.5" r="6.5" fill="none" stroke="currentColor" stroke-width="2.2" />
      <path d="M15.5 15.5 20.5 20.5M7.5 10.5h6" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" />
      {plus ? <path d="M10.5 7.5v6" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" /> : null}
    </svg>
  );
}

const ARROWS: Record<Direction, string> = {
  up: 'M6 15l6-6 6 6',
  down: 'M6 9l6 6 6-6',
  left: 'M15 6l-6 6 6 6',
  right: 'M9 6l6 6-6 6',
};

function Arrow({ direction }: { direction: Direction }) {
  return (
    <svg width="24" height="24" viewBox="0 0 24 24" aria-hidden="true">
      <path d={ARROWS[direction]} fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round" />
    </svg>
  );
}

function ResetIcon() {
  return (
    <svg width="24" height="24" viewBox="0 0 24 24" aria-hidden="true">
      <path d="M5 12a7 7 0 1 0 2.05-4.95M5 5v4h4" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" />
    </svg>
  );
}

function HoldButton({ className, label, disabled, onStep, children }: { className: string; label: string; disabled: boolean; onStep: () => void; children: ComponentChildren }) {
  const timer = useRef<number | null>(null);
  const blocked = useRef(disabled);
  blocked.current = disabled;
  const stop = () => {
    if (timer.current !== null) {
      window.clearTimeout(timer.current);
      timer.current = null;
    }
    window.removeEventListener('pointerup', stop);
    window.removeEventListener('pointercancel', stop);
  };
  useEffect(() => stop, []);
  const repeat = (delay: number) => {
    timer.current = window.setTimeout(() => {
      if (blocked.current) {
        stop();
        return;
      }
      onStep();
      repeat(REPEAT_MS);
    }, delay);
  };
  const start = (event: PointerEvent) => {
    if (blocked.current) {
      return;
    }
    event.preventDefault();
    stop();
    onStep();
    window.addEventListener('pointerup', stop);
    window.addEventListener('pointercancel', stop);
    repeat(HOLD_DELAY_MS);
  };
  return (
    <button
      type="button"
      class={className}
      aria-label={label}
      disabled={disabled}
      onPointerDown={start}
      onPointerLeave={stop}
      onClick={(event) => {
        if (event.detail === 0) {
          onStep();
        }
      }}
    >
      {children}
    </button>
  );
}

const PAN_LABELS: Record<Direction, string> = {
  up: text.panUp,
  down: text.panDown,
  left: text.panLeft,
  right: text.panRight,
};

function PanButton({ direction, zoom, onZoom }: { direction: Direction; zoom: Zoom; onZoom: (action: ZoomAction) => void }) {
  return (
    <HoldButton className={`zoom-button pan-${direction}`} label={PAN_LABELS[direction]} disabled={!canPan(zoom, direction)} onStep={() => onZoom(direction)}>
      <Arrow direction={direction} />
    </HoldButton>
  );
}

function focusOn(button: RefObject<HTMLButtonElement>): void {
  if (button.current !== null) {
    button.current.focus();
  }
}

export function ZoomControls({ zoom, shape, onZoom }: { zoom: Zoom; shape: ControlsShape | 'inline'; onZoom: (action: ZoomAction) => void }) {
  const zoomed = zoom.step > 0;
  const last = ZOOM_LEVELS.length - 1;
  const zoomIn = useRef<HTMLButtonElement>(null);
  const zoomOut = useRef<HTMLButtonElement>(null);
  return (
    <div class={`zoom zoom-${shape}`} role="group" aria-label={text.zoomGroup}>
      <div class="zoom-steps">
        <button
          type="button"
          class="zoom-button"
          ref={zoomOut}
          aria-label={text.zoomOut}
          disabled={!zoomed}
          onClick={() => {
            if (zoom.step === 1) {
              focusOn(zoomIn);
            }
            onZoom('out');
          }}
        >
          <Magnifier plus={false} />
        </button>
        <span class="zoom-level" aria-live="polite">
          {text.zoomLevel(zoomScale(zoom))}
        </span>
        <button
          type="button"
          class="zoom-button"
          ref={zoomIn}
          aria-label={text.zoomIn}
          disabled={zoom.step === last}
          onClick={() => {
            if (zoom.step === last - 1) {
              focusOn(zoomOut);
            }
            onZoom('in');
          }}
        >
          <Magnifier plus />
        </button>
      </div>
      <div class={zoomed ? 'joystick' : 'joystick idle'}>
        <PanButton direction="left" zoom={zoom} onZoom={onZoom} />
        <PanButton direction="up" zoom={zoom} onZoom={onZoom} />
        <button
          type="button"
          class="zoom-button pan-reset"
          aria-label={text.zoomReset}
          disabled={!zoomed}
          onClick={() => {
            focusOn(zoomIn);
            onZoom('reset');
          }}
        >
          <ResetIcon />
        </button>
        <PanButton direction="down" zoom={zoom} onZoom={onZoom} />
        <PanButton direction="right" zoom={zoom} onZoom={onZoom} />
      </div>
    </div>
  );
}
