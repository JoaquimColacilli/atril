export type Panel = 'screen' | 'full';
export type Size = 'even' | 'large';
export type Mode = Size | 'expanded';

export interface Layout {
  panel: Panel;
  size: Size;
}

export interface ViewState {
  panel: Panel;
  mode: Mode;
  previous: Layout | null;
}

export const DEFAULT_LAYOUT: Layout = { panel: 'full', size: 'even' };

const LARGE = 7;
const SMALL = 3;

export function fromLayout(layout: Layout): ViewState {
  return { panel: layout.panel, mode: layout.size, previous: null };
}

export function settled(state: ViewState): Layout {
  if (state.mode === 'expanded') {
    return state.previous ?? DEFAULT_LAYOUT;
  }
  return { panel: state.panel, size: state.mode };
}

export function choose(state: ViewState, panel: Panel, mode: Mode): ViewState {
  if (mode !== 'expanded') {
    return fromLayout({ panel, size: mode });
  }
  return { panel, mode, previous: settled(state) };
}

export function exitExpanded(state: ViewState): ViewState {
  return state.mode === 'expanded' ? fromLayout(settled(state)) : state;
}

export function marked(state: ViewState, panel: Panel): Size | null {
  return state.mode !== 'expanded' && state.panel === panel ? state.mode : null;
}

export function weights(state: ViewState): Record<Panel, number> {
  const layout = settled(state);
  if (layout.size === 'even') {
    return { screen: 1, full: 1 };
  }
  return layout.panel === 'screen' ? { screen: LARGE, full: SMALL } : { screen: SMALL, full: LARGE };
}

export function writeLayout(layout: Layout): string {
  return `${layout.panel}:${layout.size}`;
}

export function readLayout(raw: string | null): Layout | null {
  if (raw === null) {
    return null;
  }
  const [panel, size] = raw.split(':');
  if ((panel === 'screen' || panel === 'full') && (size === 'even' || size === 'large')) {
    return { panel, size };
  }
  return null;
}
