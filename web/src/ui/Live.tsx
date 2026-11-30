import type { ComponentChildren } from 'preact';
import { useEffect, useLayoutEffect, useMemo, useRef, useState } from 'preact/hooks';
import { fetchHostVersion, probe } from '../api';
import { HostClock } from '../clock';
import { type Connection, formatElapsed, LiveReducer, reconnectNotice, type ReconnectNotice, type SlidesView, type View } from '../live';
import { markReloadedFor, NOTES_STEP, notesSize, reloadedFor, saveNotesSize, saveViewLayout, viewLayout } from '../storage';
import { LiveStream } from '../stream';
import { text } from '../strings';
import { shouldReload } from '../update';
import { choose, exitExpanded, fromLayout, marked, type Mode, type Panel, settled, type Size, type ViewState, weights } from '../view';
import { Glyph, Message, SwapImage, useNow } from './common';
import { ExpandedBar, PaneHeader, useViewport } from './ViewModes';

const NOT_FOUND_AFTER = 15000;
const MARGIN = 24;
const PANE_GAP = 12;
const COMPACT_BELOW = 360;
const SHORT_SCREEN = 480;
const SHORT_PAIR_WIDTH = 0.6;

let connectionsSinceLoad = 0;

function checkForUpdate(): void {
  void fetchHostVersion().then((version) => {
    if (version !== null && shouldReload(__APP_VERSION__, version, reloadedFor())) {
      markReloadedFor(version);
      window.location.reload();
    }
  });
}

const clockFormat = new Intl.DateTimeFormat('es-AR', { hour: '2-digit', minute: '2-digit', hour12: false });

export function Live({ onUnpaired, onUnpair }: { onUnpaired: (host: string) => void; onUnpair: () => void }) {
  const reducer = useMemo(() => new LiveReducer(), []);
  const clock = useMemo(() => new HostClock(), []);
  const [view, setView] = useState<View>({ kind: 'connecting' });
  const [connection, setConnection] = useState<Connection>('connecting');
  const [offset, setOffset] = useState(0);
  const [notes, setNotes] = useState(notesSize());
  const [layout, setLayout] = useState<ViewState>(() => fromLayout(viewLayout()));
  const host = useRef('');
  const current = useRef<Connection>('connecting');
  const reconnectingSince = useRef(0);
  const startedAt = useRef(Date.now());
  const now = useNow(1000);

  useEffect(() => {
    const stream = new LiveStream({
      open: () => new EventSource('/v1/events'),
      probe,
      onState: (snapshot, firstOfConnection) => {
        if (firstOfConnection) {
          if (connectionsSinceLoad > 0) {
            checkForUpdate();
          }
          connectionsSinceLoad += 1;
        }
        host.current = snapshot.host.name;
        clock.observe(snapshot.hostTime, Date.now(), firstOfConnection);
        setOffset(clock.offset());
        setView(reducer.reduce(snapshot));
      },
      onConnection: (next) => {
        if (next === 'reconnecting' && current.current !== 'reconnecting') {
          reconnectingSince.current = Date.now();
        }
        current.current = next;
        setConnection(next);
        if (next === 'unpaired') {
          onUnpaired(host.current);
        }
      },
    });
    stream.start();
    const visible = () => {
      if (document.visibilityState === 'visible') {
        stream.resume();
      }
    };
    document.addEventListener('visibilitychange', visible);
    return () => {
      document.removeEventListener('visibilitychange', visible);
      stream.stop();
    };
  }, []);

  useWakeLock();

  const changeNotes = (steps: number) => setNotes(saveNotesSize(notes + steps * NOTES_STEP));
  const applyLayout = (next: ViewState) => {
    setLayout(next);
    saveViewLayout(settled(next));
  };
  const chooseView = (panel: Panel, mode: Mode) => applyLayout(choose(layout, panel, mode));
  const leaveExpanded = () => applyLayout(exitExpanded(layout));
  const unpair = () => {
    if (window.confirm(text.unpairConfirm(host.current))) {
      onUnpair();
    }
  };

  if (view.kind === 'connecting') {
    return now - startedAt.current >= NOT_FOUND_AFTER ? (
      <Message title={text.notFoundTitle} body={text.notFoundBody} top={<span class="dot danger" />} />
    ) : (
      <Message title={text.connecting} top={<Glyph size={48} />} />
    );
  }

  const notice = reconnectNotice(connection, reconnectingSince.current, now);
  const bar = <TopBar hidden={view.kind === 'slides' && layout.mode === 'expanded'} host={view.hostName} connection={connection} notice={notice} startedAt={view.kind === 'slides' ? view.startedAt : null} offset={offset} now={now} onHost={unpair} />;
  if (view.kind === 'waiting') {
    return (
      <div class="live-screen">
        {bar}
        <Message title={view.reason === 'powerPoint' ? text.waitingPowerPoint : text.waitingShow} body={view.title ?? undefined} top={<Glyph />} />
      </div>
    );
  }
  return (
    <div class="live-screen">
      {bar}
      <Slides view={view} connection={connection} notes={notes} onNotes={changeNotes} layout={layout} notice={notice} onChoose={chooseView} onExit={leaveExpanded} />
    </div>
  );
}

function TopBar(props: { hidden: boolean; host: string; connection: Connection; notice: ReturnType<typeof reconnectNotice>; startedAt: string | null; offset: number; now: number; onHost: () => void }) {
  if (props.notice) {
    return (
      <header class="bar banner" role="status" aria-hidden={props.hidden ? true : undefined}>
        <span class="dot warning" />
        <span>{props.notice === 'stillTrying' ? text.stillReconnecting : text.reconnecting}</span>
      </header>
    );
  }
  const tone = props.connection === 'live' ? 'live' : props.connection === 'unpaired' ? 'danger' : 'warning';
  const started = props.startedAt ? Date.parse(props.startedAt) : NaN;
  return (
    <header class="bar" aria-hidden={props.hidden ? true : undefined}>
      <button class="host" onClick={props.onHost} aria-label={text.hostLabel(props.host)}>
        <span class="host-inner">
          <span class={`dot ${tone}`} />
          <span class="host-name">{props.host}</span>
        </span>
      </button>
      <span class="clock">{clockFormat.format(new Date(props.now))}</span>
      <span class="timer" aria-label={text.timerLabel}>
        {Number.isNaN(started) ? '' : formatElapsed(props.now - props.offset - started)}
      </span>
    </header>
  );
}

interface SlidesProps {
  view: SlidesView;
  connection: Connection;
  notes: number;
  onNotes: (steps: number) => void;
  layout: ViewState;
  notice: ReconnectNotice;
  onChoose: (panel: Panel, mode: Mode) => void;
  onExit: () => void;
}

function Slides({ view, connection, notes, onNotes, layout, notice, onChoose, onExit }: SlidesProps) {
  const dim = view.ended !== null || connection === 'reconnecting';
  const padding = { paddingBottom: `${100 / view.aspectRatio}%` };
  const viewport = useViewport();
  const shares = weights(layout);
  const pairWidth = viewport.height <= SHORT_SCREEN ? viewport.width * SHORT_PAIR_WIDTH : viewport.width - 2 * MARGIN;
  const available = pairWidth - PANE_GAP;
  const compact = (panel: Panel) => (available * shares[panel]) / (shares.screen + shares.full) < COMPACT_BELOW;
  const expanded = layout.mode === 'expanded' ? layout.panel : null;
  const covered = expanded !== null ? true : undefined;
  const bar = (panel: Panel) => (expanded === panel ? <ExpandedBar view={view} connection={connection} notice={notice} onChoose={(mode) => onChoose(panel, mode)} onExit={onExit} /> : null);
  return (
    <section class="slides">
      <div class="pair-row">
        <Pane label={text.onScreen} name={text.onScreenName} padding={padding} ratio={view.aspectRatio} weight={shares.screen} expanded={expanded === 'screen'} hidden={expanded === 'full'} compact={compact('screen')} marked={marked(layout, 'screen')} onChoose={(mode) => onChoose('screen', mode)} bar={bar('screen')}>
          <LiveContent view={view} dim={dim} />
        </Pane>
        <Pane label={text.full} name={text.fullName} padding={padding} ratio={view.aspectRatio} weight={shares.full} expanded={expanded === 'full'} hidden={expanded === 'screen'} compact={compact('full')} marked={marked(layout, 'full')} onChoose={(mode) => onChoose('full', mode)} bar={bar('full')}>
          {view.image ? <SwapImage src={view.image} dim={dim} fallback={<Pending index={view.index} />} /> : <Pending index={view.index} />}
        </Pane>
      </div>
      <Counter view={view} connection={connection} hidden={expanded !== null} />
      <div class="below" aria-hidden={covered}>
        <Next view={view} padding={padding} />
        <Notes view={view} size={notes} onNotes={onNotes} />
      </div>
    </section>
  );
}

interface PaneProps {
  label: string;
  name: string;
  padding: { paddingBottom: string };
  ratio: number;
  weight: number;
  expanded: boolean;
  hidden: boolean;
  compact: boolean;
  marked: Size | null;
  onChoose: (mode: Mode) => void;
  bar: ComponentChildren;
  children: ComponentChildren;
}

interface Fit {
  width: number;
  height: number;
}

function Pane({ label, name, padding, ratio, weight, expanded, hidden, compact, marked, onChoose, bar, children }: PaneProps) {
  const area = useRef<HTMLDivElement>(null);
  const [fit, setFit] = useState<Fit | null>(null);
  useLayoutEffect(() => {
    if (!expanded || area.current === null) {
      if (fit !== null) {
        setFit(null);
      }
      return;
    }
    const box = area.current.getBoundingClientRect();
    const width = Math.floor(Math.min(box.width, box.height * ratio));
    const height = Math.floor(width / ratio);
    if (fit === null || fit.width !== width || fit.height !== height) {
      setFit({ width, height });
    }
  });
  const frame = expanded ? (fit !== null ? { width: `${fit.width}px`, height: `${fit.height}px` } : undefined) : padding;
  return (
    <div class={`pane${expanded ? ' expanded' : ''}`} style={{ flexGrow: String(weight) }} aria-hidden={hidden ? true : undefined}>
      <PaneHeader label={label} name={name} marked={marked} compact={compact} onChoose={onChoose} />
      <div class="frame-area" ref={area}>
        <div class="frame" style={frame}>
          <div class="frame-content">{children}</div>
        </div>
      </div>
      {bar}
    </div>
  );
}

function LiveContent({ view, dim }: { view: SlidesView; dim: boolean }) {
  switch (view.live.kind) {
    case 'capture':
      return <SwapImage src={view.live.src} dim={dim} fallback={<span class="pane-plain">{text.noScreen}</span>} />;
    case 'black':
      return (
        <div class="projection black">
          <span class="pane-notice">{text.black}</span>
        </div>
      );
    case 'white':
      return (
        <div class="projection white">
          <span class="pane-notice">{text.white}</span>
        </div>
      );
    default:
      if (view.ended === 'showEnded') {
        return <span class="pane-notice">{text.ended}</span>;
      }
      if (view.ended === 'powerPointClosed') {
        return <span class="pane-notice">{text.powerPointClosed}</span>;
      }
      return <span class="pane-plain">{text.noScreen}</span>;
  }
}

function Pending({ index }: { index: number }) {
  return (
    <div class="pending">
      <span>{text.slide(index)}</span>
      <span class="secondary">{text.imagePending}</span>
    </div>
  );
}

function Counter({ view, connection, hidden }: { view: SlidesView; connection: Connection; hidden: boolean }) {
  return (
    <div class="counter" aria-hidden={hidden ? true : undefined}>
      <div class="counter-main">
        {view.position !== null ? <span class="count">{text.counter(view.position, view.total)}</span> : <span class="chip">{text.hidden}</span>}
        {view.paused ? <span class="chip warning">{text.paused}</span> : null}
        {view.busy ? <span class="chip warning">{text.busy}</span> : null}
        {connection === 'unstable' ? <span class="chip warning">{text.unstable}</span> : null}
      </div>
      {view.clicksRemaining > 0 && view.ended === null ? <span class="clicks">{text.clicks(view.clicksRemaining)}</span> : null}
    </div>
  );
}

function Next({ view, padding }: { view: SlidesView; padding: { paddingBottom: string } }) {
  const next = view.next;
  return (
    <div class="next">
      <div class="label next-label">{text.next}</div>
      <div class="next-thumb">
        <div class="frame" style={padding}>
          <div class="frame-content">
            {next === null ? (
              <span class="pane-notice">{text.last}</span>
            ) : next.image ? (
              <SwapImage src={next.image} fallback={<span class="pane-plain">{text.slide(next.index)}</span>} />
            ) : (
              <span class="pane-plain">{text.slide(next.index)}</span>
            )}
          </div>
        </div>
      </div>
      <div class="next-name">{next === null ? text.last : text.slide(next.index)}</div>
    </div>
  );
}

function Notes({ view, size, onNotes }: { view: SlidesView; size: number; onNotes: (steps: number) => void }) {
  const scroller = useRef<HTMLDivElement>(null);
  const [more, setMore] = useState(false);
  const measure = () => {
    const element = scroller.current;
    setMore(element !== null && element.scrollTop + element.clientHeight < element.scrollHeight - 4);
  };
  useEffect(() => {
    if (scroller.current) {
      scroller.current.scrollTop = 0;
    }
    measure();
  }, [view.index, view.notes, size]);
  const empty = view.notes.trim().length === 0;
  return (
    <div class="notes">
      <div class="notes-header">
        <span class="label">{text.notes}</span>
        <span class="sizes">
          <button class="size" onClick={() => onNotes(-1)} aria-label={text.smallerLabel}>
            {text.smaller}
          </button>
          <button class="size" onClick={() => onNotes(1)} aria-label={text.largerLabel}>
            {text.larger}
          </button>
        </span>
      </div>
      <div class={`notes-text${empty ? ' secondary' : ''}`} ref={scroller} onScroll={measure} style={{ fontSize: `${size}px` }}>
        {empty ? text.noNotes : view.notes}
      </div>
      {more ? <div class="more">{text.moreNotes}</div> : null}
    </div>
  );
}

function useWakeLock(): void {
  useEffect(() => {
    if (!('wakeLock' in navigator)) {
      return undefined;
    }
    let active = true;
    let sentinel: WakeLockSentinel | null = null;
    const request = () => {
      navigator.wakeLock.request('screen').then(
        (lock) => {
          if (active) {
            sentinel = lock;
          } else {
            lock.release().catch(() => undefined);
          }
        },
        () => undefined,
      );
    };
    request();
    const visible = () => {
      if (document.visibilityState === 'visible') {
        request();
      }
    };
    document.addEventListener('visibilitychange', visible);
    return () => {
      active = false;
      document.removeEventListener('visibilitychange', visible);
      if (sentinel) {
        sentinel.release().catch(() => undefined);
      }
    };
  }, []);
}