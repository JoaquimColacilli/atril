export const ZOOM_LEVELS = [1, 1.5, 2, 2.5, 3];

export type Direction = 'up' | 'down' | 'left' | 'right';

export type ZoomAction = 'in' | 'out' | 'reset' | Direction;

export interface Zoom {
  step: number;
  x: number;
  y: number;
}

export const NO_ZOOM: Zoom = { step: 0, x: 0.5, y: 0.5 };

const PAN_FRACTION = 0.2;
const EPSILON = 1e-9;

export function zoomScale(zoom: Zoom): number {
  return ZOOM_LEVELS[zoom.step];
}

function clamp(value: number, scale: number): number {
  const half = 1 / (2 * scale);
  return Math.min(1 - half, Math.max(half, value));
}

function atStep(zoom: Zoom, step: number): Zoom {
  if (step === 0) {
    return NO_ZOOM;
  }
  const scale = ZOOM_LEVELS[step];
  return { step, x: clamp(zoom.x, scale), y: clamp(zoom.y, scale) };
}

export function zoomIn(zoom: Zoom): Zoom {
  return atStep(zoom, Math.min(zoom.step + 1, ZOOM_LEVELS.length - 1));
}

export function zoomOut(zoom: Zoom): Zoom {
  return atStep(zoom, Math.max(zoom.step - 1, 0));
}

function delta(direction: Direction): { dx: number; dy: number } {
  switch (direction) {
    case 'up':
      return { dx: 0, dy: -1 };
    case 'down':
      return { dx: 0, dy: 1 };
    case 'left':
      return { dx: -1, dy: 0 };
    default:
      return { dx: 1, dy: 0 };
  }
}

export function pan(zoom: Zoom, direction: Direction): Zoom {
  if (zoom.step === 0) {
    return zoom;
  }
  const scale = zoomScale(zoom);
  const step = PAN_FRACTION / scale;
  const { dx, dy } = delta(direction);
  return { step: zoom.step, x: clamp(zoom.x + dx * step, scale), y: clamp(zoom.y + dy * step, scale) };
}

export function canPan(zoom: Zoom, direction: Direction): boolean {
  const moved = pan(zoom, direction);
  return Math.abs(moved.x - zoom.x) > EPSILON || Math.abs(moved.y - zoom.y) > EPSILON;
}

export function resetZoom(): Zoom {
  return NO_ZOOM;
}

export function applyZoom(zoom: Zoom, action: ZoomAction): Zoom {
  switch (action) {
    case 'in':
      return zoomIn(zoom);
    case 'out':
      return zoomOut(zoom);
    case 'reset':
      return resetZoom();
    default:
      return pan(zoom, action);
  }
}

export function slideChanged(zoom: Zoom): Zoom {
  if (zoom.step === 0) {
    return NO_ZOOM;
  }
  const scale = zoomScale(zoom);
  return { step: zoom.step, x: 0.5, y: clamp(0, scale) };
}

function percent(value: number): string {
  const rounded = Math.round(value * 10000) / 100;
  return `${rounded === 0 ? 0 : rounded}%`;
}

export function zoomTransform(zoom: Zoom): string {
  const scale = zoomScale(zoom);
  return `translate(${percent(0.5 - zoom.x * scale)}, ${percent(0.5 - zoom.y * scale)}) scale(${scale})`;
}
