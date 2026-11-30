import type { ComponentChildren } from 'preact';
import { useEffect, useRef, useState } from 'preact/hooks';
import type { Connection, ReconnectNotice, SlidesView } from '../live';
import { text } from '../strings';
import type { Mode, Size } from '../view';

export interface Viewport {
  width: number;
  height: number;
}

function currentViewport(): Viewport {
  return { width: window.innerWidth, height: window.innerHeight };
}

export function useViewport(): Viewport {
  const [viewport, setViewport] = useState(currentViewport);
  useEffect(() => {
    const update = () => setViewport(currentViewport());
    window.addEventListener('resize', update);
    window.addEventListener('orientationchange', update);
    return () => {
      window.removeEventListener('resize', update);
      window.removeEventListener('orientationchange', update);
    };
  }, []);
  return viewport;
}

function ExpandIcon() {
  return (
    <svg class="mode-icon" width="20" height="20" viewBox="0 0 24 24" aria-hidden="true">
      <path d="M4 9V4h5M15 4h5v5M20 15v5h-5M9 20H4v-5" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" />
    </svg>
  );
}

function ModeButton({ active, label, onClick, children }: { active?: boolean; label: string; onClick: () => void; children: ComponentChildren }) {
  return (
    <button type="button" class={`mode${active ? ' active' : ''}`} aria-pressed={active === undefined ? undefined : active} aria-label={label} onClick={onClick}>
      {children}
    </button>
  );
}

export function PaneHeader({ label, name, marked, compact, onChoose }: { label: string; name: string; marked: Size | null; compact: boolean; onChoose: (mode: Mode) => void }) {
  return (
    <div class={`pane-head${compact ? ' compact' : ''}`}>
      <span class="label pane-label">{label}</span>
      <div class="modes" role="group" aria-label={text.viewOf(name)}>
        <ModeButton active={marked === 'even'} label={text.modeEvenLabel} onClick={() => onChoose('even')}>
          {text.modeEven}
        </ModeButton>
        <ModeButton active={marked === 'large'} label={text.modeLargeLabel} onClick={() => onChoose('large')}>
          {text.modeLarge}
        </ModeButton>
        <ModeButton label={text.expandLabel} onClick={() => onChoose('expanded')}>
          <ExpandIcon />
          {compact ? null : <span class="mode-text">{text.expand}</span>}
        </ModeButton>
      </div>
    </div>
  );
}

function tone(connection: Connection): string {
  if (connection === 'live') {
    return 'live';
  }
  return connection === 'unpaired' ? 'danger' : 'warning';
}

export function ExpandedBar({ view, connection, notice, onChoose, onExit }: { view: SlidesView; connection: Connection; notice: ReconnectNotice; onChoose: (mode: Mode) => void; onExit: () => void }) {
  const exit = useRef<HTMLButtonElement>(null);
  useEffect(() => {
    if (exit.current !== null) {
      exit.current.focus();
    }
  }, []);
  const count = view.position !== null ? text.shortCounter(view.position, view.total) : text.hidden;
  const status = view.clicksRemaining > 0 && view.ended === null ? text.expandedStatus(count, text.clicks(view.clicksRemaining)) : count;
  return (
    <div class="expanded-bar">
      <div class="expanded-status" role="status">
        <span class={`dot ${tone(connection)}`} />
        <span class="expanded-count">{status}</span>
        {notice ? <span class="chip warning">{notice === 'stillTrying' ? text.stillReconnecting : text.reconnecting}</span> : null}
        {!notice && connection === 'unstable' ? <span class="chip warning">{text.unstable}</span> : null}
        {view.paused ? <span class="chip warning">{text.paused}</span> : null}
        {view.busy ? <span class="chip warning">{text.busy}</span> : null}
      </div>
      <div class="expanded-actions">
        <button type="button" class="bar-mode" aria-label={text.modeEvenLabel} onClick={() => onChoose('even')}>
          {text.modeEven}
        </button>
        <button type="button" class="bar-mode" aria-label={text.modeLargeLabel} onClick={() => onChoose('large')}>
          {text.modeLarge}
        </button>
        <button type="button" class="exit-button" ref={exit} aria-label={text.exitExpandedLabel} onClick={onExit}>
          {text.exitExpanded}
        </button>
      </div>
    </div>
  );
}
