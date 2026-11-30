import type { PresentationInfo, ShowState, StateSnapshot } from './protocol';

export type Connection = 'connecting' | 'live' | 'unstable' | 'reconnecting' | 'unpaired';

export type LiveView = { kind: 'capture'; src: string } | { kind: 'unavailable' } | { kind: 'black' } | { kind: 'white' };

export type EndReason = 'showEnded' | 'powerPointClosed';

export interface SlidesView {
  kind: 'slides';
  hostName: string;
  aspectRatio: number;
  index: number;
  image: string | null;
  live: LiveView;
  position: number | null;
  total: number;
  clicksRemaining: number;
  notes: string;
  next: { index: number; image: string | null } | null;
  paused: boolean;
  hidden: boolean;
  busy: boolean;
  ended: EndReason | null;
  startedAt: string | null;
}

export type View =
  | { kind: 'connecting' }
  | { kind: 'waiting'; hostName: string; reason: 'powerPoint' | 'show'; title: string | null }
  | SlidesView;

export type ReconnectNotice = 'trying' | 'stillTrying' | null;

const DEFAULT_ASPECT = 16 / 9;
const NOTICE_AFTER = 3000;
const STILL_AFTER = 60000;

export class LiveReducer {
  private last: { presentation: PresentationInfo; show: ShowState } | null = null;

  reduce(snapshot: StateSnapshot | null): View {
    if (!snapshot) {
      return { kind: 'connecting' };
    }

    const hostName = snapshot.host.name;
    const { presentation, show } = snapshot;
    if (presentation && show) {
      this.last = { presentation, show };
      return slides(hostName, presentation, show, snapshot.powerPoint === 'busy', show.status === 'ended' ? 'showEnded' : null);
    }

    const last = this.last;
    if (last) {
      if (snapshot.powerPoint === 'busy') {
        return slides(hostName, last.presentation, last.show, true, null);
      }
      if (snapshot.powerPoint === 'notRunning') {
        return slides(hostName, last.presentation, last.show, false, 'powerPointClosed');
      }
      if (presentation && presentation.id === last.presentation.id) {
        return slides(hostName, last.presentation, last.show, false, 'showEnded');
      }
      this.last = null;
    }

    if (snapshot.powerPoint === 'notRunning') {
      return { kind: 'waiting', hostName, reason: 'powerPoint', title: null };
    }
    return { kind: 'waiting', hostName, reason: 'show', title: presentation ? presentation.title : null };
  }
}

export function liveView(show: ShowState, ended: EndReason | null): LiveView {
  if (ended) {
    return { kind: 'unavailable' };
  }
  if (show.status === 'black') {
    return { kind: 'black' };
  }
  if (show.status === 'white') {
    return { kind: 'white' };
  }
  const screen = show.current.screen;
  return screen ? { kind: 'capture', src: screen } : { kind: 'unavailable' };
}

export function reconnectNotice(connection: Connection, since: number, now: number): ReconnectNotice {
  if (connection !== 'reconnecting') {
    return null;
  }
  const elapsed = now - since;
  if (elapsed >= STILL_AFTER) {
    return 'stillTrying';
  }
  return elapsed >= NOTICE_AFTER ? 'trying' : null;
}

export function formatElapsed(milliseconds: number): string {
  const seconds = Math.floor(Math.max(0, milliseconds) / 1000);
  const hours = Math.floor(seconds / 3600);
  const minutes = Math.floor((seconds % 3600) / 60);
  const rest = seconds % 60;
  const two = (value: number) => (value < 10 ? `0${value}` : `${value}`);
  return hours > 0 ? `${hours}:${two(minutes)}:${two(rest)}` : `${minutes}:${two(rest)}`;
}

function slides(hostName: string, presentation: PresentationInfo, show: ShowState, busy: boolean, ended: EndReason | null): SlidesView {
  const current = show.current;
  const clicks = current.clicks;
  return {
    kind: 'slides',
    hostName,
    aspectRatio: presentation.aspectRatio > 0 ? presentation.aspectRatio : DEFAULT_ASPECT,
    index: current.index,
    image: current.image,
    live: liveView(show, ended),
    position: show.position,
    total: show.total,
    clicksRemaining: clicks ? Math.max(0, clicks.total - clicks.done) : 0,
    notes: current.notes,
    next: show.next ? { index: show.next.index, image: show.next.image } : null,
    paused: show.status === 'paused',
    hidden: current.hidden,
    busy,
    ended,
    startedAt: ended ? null : show.startedAt,
  };
}