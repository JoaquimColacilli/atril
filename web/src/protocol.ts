export type ShowStatus = 'running' | 'paused' | 'black' | 'white' | 'ended';

export type PowerPointStatus = 'notRunning' | 'connected' | 'busy';

export interface HostInfo {
  id: string;
  name: string;
  version: string;
}

export interface PresentationInfo {
  id: string;
  title: string;
  slideCount: number;
  aspectRatio: number;
  imagesReady: number;
}

export interface ClickProgress {
  done: number;
  total: number;
}

export interface CurrentSlide {
  index: number;
  image: string | null;
  notes: string;
  hidden: boolean;
  clicks: ClickProgress | null;
  screen?: string | null;
}

export interface NextSlide {
  index: number;
  image: string | null;
  notes: string;
}

export interface ShowState {
  status: ShowStatus;
  startedAt: string;
  position: number | null;
  total: number;
  loop: boolean;
  current: CurrentSlide;
  next: NextSlide | null;
}

export interface StateSnapshot {
  protocol: number;
  revision: number;
  hostTime: string;
  host: HostInfo;
  powerPoint: PowerPointStatus;
  presentation: PresentationInfo | null;
  show: ShowState | null;
}