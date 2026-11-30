import type { Panel } from './view';

export interface Size {
  width: number;
  height: number;
}

export interface Box extends Size {
  x: number;
  y: number;
}

export type ControlsShape = 'row' | 'stack';

export interface LayoutInput extends Size {
  ratio: number;
  weights: Record<Panel, number>;
  info: Panel;
  counter: number;
  headers: Record<Panel, number>;
}

export interface Layout {
  panes: Record<Panel, Box>;
  frames: Record<Panel, Box>;
  info: Box;
  notes: Box;
  next: Size;
  beside: boolean;
  controls: ControlsShape;
  reserved: Record<Panel, number>;
}

export interface FittedLayout extends Layout {
  height: number;
}

export const PANE_GAP = 12;
export const HEADER = 50;
export const SECTION_GAP = 12;
export const NEXT_LABEL = 24;
export const NEXT_MIN = 120;
export const NOTES_LABEL = 28;
export const NOTES_MIN = 122;
export const MIN_FRAME = 80;
export const CONTROLS_GAP = 8;
export const ZOOM_BUTTON = 44;
export const ZOOM_ROW: Size = { width: 148, height: ZOOM_BUTTON };
export const JOYSTICK = 3 * ZOOM_BUTTON;
export const CONTROLS: Record<ControlsShape, Size> = {
  row: { width: ZOOM_ROW.width + CONTROLS_GAP + JOYSTICK, height: JOYSTICK },
  stack: { width: ZOOM_ROW.width, height: ZOOM_ROW.height + CONTROLS_GAP + JOYSTICK },
};

function other(panel: Panel): Panel {
  return panel === 'screen' ? 'full' : 'screen';
}

function arrangement(width: number, ratio: number): { beside: boolean; controls: ControlsShape } {
  const nextMinWidth = NEXT_MIN * ratio;
  if (width >= nextMinWidth + PANE_GAP + CONTROLS.row.width) {
    return { beside: true, controls: 'row' };
  }
  if (width >= nextMinWidth + PANE_GAP + CONTROLS.stack.width) {
    return { beside: true, controls: 'stack' };
  }
  return { beside: false, controls: width >= CONTROLS.row.width ? 'row' : 'stack' };
}

export function computeLayout(input: LayoutInput): Layout {
  const { width, height, ratio, weights, info, counter, headers } = input;
  const notesPanel = other(info);
  const available = Math.max(0, width - PANE_GAP);
  const screenWidth = Math.round((available * weights.screen) / (weights.screen + weights.full));
  const columns: Record<Panel, { x: number; width: number }> = {
    screen: { x: 0, width: screenWidth },
    full: { x: screenWidth + PANE_GAP, width: available - screenWidth },
  };
  const { beside, controls } = arrangement(columns[info].width, ratio);
  const controlsSize = CONTROLS[controls];
  const nextRow = beside ? Math.max(NEXT_MIN, controlsSize.height) : NEXT_MIN + CONTROLS_GAP + controlsSize.height;
  const reserved: Record<Panel, number> = { screen: 0, full: 0 };
  reserved[info] = headers[info] + SECTION_GAP + counter + SECTION_GAP + NEXT_LABEL + nextRow;
  reserved[notesPanel] = headers[notesPanel] + SECTION_GAP + NOTES_LABEL + NOTES_MIN;
  const fit = (panel: Panel) => Math.max(0, Math.min(columns[panel].width / ratio, height - reserved[panel]));
  const heights: Record<Panel, number> = { screen: fit('screen'), full: fit('full') };
  if (weights.screen === weights.full) {
    const shared = Math.min(heights.screen, heights.full);
    heights.screen = shared;
    heights.full = shared;
  }

  const frames = {} as Record<Panel, Box>;
  const panes = {} as Record<Panel, Box>;
  for (const panel of ['screen', 'full'] as const) {
    const column = columns[panel];
    const frameWidth = Math.min(column.width, Math.floor(heights[panel] * ratio));
    const frameHeight = Math.floor(frameWidth / ratio);
    frames[panel] = { x: column.x + Math.floor((column.width - frameWidth) / 2), y: headers[panel], width: frameWidth, height: frameHeight };
    panes[panel] = { x: column.x, y: 0, width: column.width, height: headers[panel] + frameHeight };
  }

  const below = (panel: Panel): Box => {
    const top = headers[panel] + frames[panel].height + SECTION_GAP;
    return { x: columns[panel].x, y: top, width: columns[panel].width, height: Math.max(0, height - top) };
  };
  const infoBox = below(info);
  const nextWidth = beside ? infoBox.width - PANE_GAP - controlsSize.width : infoBox.width;
  const nextHeightRoom = infoBox.height - counter - SECTION_GAP - NEXT_LABEL - (beside ? 0 : CONTROLS_GAP + controlsSize.height);
  const nextHeight = Math.max(0, Math.min(nextWidth / ratio, nextHeightRoom));
  const thumbWidth = Math.floor(nextHeight * ratio);

  return {
    panes,
    frames,
    info: infoBox,
    notes: below(notesPanel),
    next: { width: thumbWidth, height: Math.floor(thumbWidth / ratio) },
    beside,
    controls,
    reserved,
  };
}

export function fitLayout(input: LayoutInput): FittedLayout {
  const layout = computeLayout(input);
  const needed = Math.max(...(['screen', 'full'] as const).map((panel) => layout.reserved[panel] + Math.min(MIN_FRAME, layout.panes[panel].width / input.ratio)));
  if (needed <= input.height) {
    return { ...layout, height: input.height };
  }
  const height = Math.ceil(needed) + 1;
  return { ...computeLayout({ ...input, height }), height };
}
