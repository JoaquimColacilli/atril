import type { ComponentChildren } from 'preact';
import { useEffect, useLayoutEffect, useMemo, useRef, useState } from 'preact/hooks';
import { fetchHostVersion, probe } from '../api';
import { HostClock } from '../clock';
import { type Box, fitLayout, HEADER } from '../layout';
import { type Connection, formatElapsed, LiveReducer, reconnectNotice, type ReconnectNotice, type SlidesView, type View } from '../live';
import { markReloadedFor, reloadedFor, saveViewLayout, viewLayout } from '../storage';
import { LiveStream } from '../stream';
import { text } from '../strings';
import { shouldReload } from '../update';
import { choose, exitExpanded, fromLayout, marked, type Mode, type Panel, settled, type Size, type ViewState, weights } from '../view';
import { applyZoom, NO_ZOOM, slideChanged, type Zoom, type ZoomAction, zoomTransform } from '../zoom';
import { Glyph, Message, SwapImage, useNow } from './common';
import { ExpandedBar, PaneHeader } from './ViewModes';
import { ZoomControls } from './Zoom';

const NOT_FOUND_AFTER = 15000;
const COMPACT_BELOW = 360;
const COUNTER_ESTIMATE = 70;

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
  const [layout, setLayout] = useState<ViewState>(() => fromLayout(viewLayout()));
  const [zoom, setZoom] = useState<Zoom>(NO_ZOOM);
  const host = useRef('');
  const current = useRef<Connection>('connecting');
  const reconnectingSince = useRef(0);
  const startedAt = useRef(Date.now());
  const now = useNow(1000);
  const slideIndex = view.kind === 'slides' ? view.index : null;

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

  useEffect(() => {
    setZoom((value) => slideChanged(value));
  }, [slideIndex]);

  useWakeLock();

  const applyLayout = (next: ViewState) => {
    setLayout(next);
    saveViewLayout(settled(next));
  };
  const chooseView = (panel: Panel, mode: Mode) => applyLayout(choose(layout, panel, mode));
  const leaveExpanded = () => applyLayout(exitExpanded(layout));
  const changeZoom = (action: ZoomAction) => setZoom((value) => applyZoom(value, action));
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
      <Slides view={view} connection={connection} layout={layout} notice={notice} zoom={zoom} onZoom={changeZoom} onChoose={chooseView} onExit={leaveExpanded} />
    </div>
  );
}

function TopBar(props: { hidden: boolean; host: string; connection: Connection; notice: ReturnType<typeof reconnectNotice>; startedAt: string | null; offset: number; now: number; onHost: () => void }) {
  if (props.notice) {
    return (
      <header class="bar banner" role="status" aria-hidden={props.hidden ? true : undefined} inert={props.hidden ? true : undefined}>
        <span class="dot warning" />
        <span>{props.notice === 'stillTrying' ? text.stillReconnecting : text.reconnecting}</span>
      </header>
    );
  }
  const tone = props.connection === 'live' ? 'live' : props.connection === 'unpaired' ? 'danger' : 'warning';
  const started = props.startedAt ? Date.parse(props.startedAt) : NaN;
  return (
    <header class="bar" aria-hidden={props.hidden ? true : undefined} inert={props.hidden ? true : undefined}>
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

interface Dimensions {
  width: number;
  height: number;
}

function place(box: Box): Record<string, string> {
  return { left: `${box.x}px`, top: `${box.y}px`, width: `${box.width}px`, height: `${box.height}px` };
}

function headerHeight(element: HTMLElement): number {
  const height = element.getBoundingClientRect().height;
  return height === 0 ? 0 : Math.ceil(height + parseFloat(window.getComputedStyle(element).marginBottom));
}

function dimensions(size: Dimensions): Record<string, string> {
  return { width: `${size.width}px`, height: `${size.height}px` };
}

interface SlidesProps {
  view: SlidesView;
  connection: Connection;
  layout: ViewState;
  notice: ReconnectNotice;
  zoom: Zoom;
  onZoom: (action: ZoomAction) => void;
  onChoose: (panel: Panel, mode: Mode) => void;
  onExit: () => void;
}

function Slides({ view, connection, layout, notice, zoom, onZoom, onChoose, onExit }: SlidesProps) {
  const area = useRef<HTMLElement>(null);
  const counter = useRef<HTMLDivElement>(null);
  const [size, setSize] = useState<Dimensions | null>(null);
  const [counterHeight, setCounterHeight] = useState(COUNTER_ESTIMATE);
  const [headers, setHeaders] = useState<Record<Panel, number>>({ screen: HEADER, full: HEADER });
  useLayoutEffect(() => {
    const element = area.current;
    if (element === null) {
      return undefined;
    }
    const measure = () => {
      const rect = element.getBoundingClientRect();
      setSize((value) => (value !== null && value.width === rect.width && value.height === rect.height ? value : { width: rect.width, height: rect.height }));
    };
    measure();
    const observer = new ResizeObserver(measure);
    observer.observe(element);
    return () => observer.disconnect();
  }, []);
  const measureParts = () => {
    if (counter.current !== null) {
      const height = Math.ceil(counter.current.getBoundingClientRect().height);
      if (height > 0) {
        setCounterHeight((value) => (value === height ? value : height));
      }
    }
    const heads = area.current === null ? [] : Array.from(area.current.querySelectorAll<HTMLElement>('.pane-head'));
    if (heads.length === 2) {
      const [screen, full] = heads.map(headerHeight);
      if (screen > 0 && full > 0) {
        setHeaders((value) => (value.screen === screen && value.full === full ? value : { screen, full }));
      }
    }
  };
  useLayoutEffect(measureParts);
  const ready = size !== null;
  useLayoutEffect(() => {
    const element = area.current;
    if (!ready || element === null) {
      return undefined;
    }
    const observer = new ResizeObserver(measureParts);
    if (counter.current !== null) {
      observer.observe(counter.current);
    }
    element.querySelectorAll('.pane-head').forEach((head) => observer.observe(head));
    return () => observer.disconnect();
  }, [ready]);

  const dim = view.ended !== null || connection === 'reconnecting';
  const shares = weights(layout);
  const info: Panel = shares.screen > shares.full ? 'full' : 'screen';
  const geometry = size === null ? null : fitLayout({ ...size, ratio: view.aspectRatio, weights: shares, info, counter: counterHeight, headers });
  const scrolls = geometry !== null && size !== null && geometry.height > size.height;
  const expanded = layout.mode === 'expanded' ? layout.panel : null;
  const covered = expanded !== null ? true : undefined;
  const zoomOf = (panel: Panel) => (layout.panel === panel ? zoom : NO_ZOOM);
  const bar = (panel: Panel) => (expanded === panel ? <ExpandedBar view={view} connection={connection} notice={notice} zoom={zoom} onZoom={onZoom} onChoose={(mode) => onChoose(panel, mode)} onExit={onExit} /> : null);
  return (
    <section class={scrolls ? 'slides scrolls' : 'slides'} ref={area}>
      {geometry === null ? null : (
        <>
          <Pane label={text.onScreen} name={text.onScreenName} ratio={view.aspectRatio} box={geometry.panes.screen} frame={geometry.frames.screen} expanded={expanded === 'screen'} hidden={expanded === 'full'} compact={geometry.panes.screen.width < COMPACT_BELOW} marked={marked(layout, 'screen')} onChoose={(mode) => onChoose('screen', mode)} bar={bar('screen')}>
            <LiveContent view={view} dim={dim} zoom={zoomOf('screen')} />
          </Pane>
          <Pane label={text.full} name={text.fullName} ratio={view.aspectRatio} box={geometry.panes.full} frame={geometry.frames.full} expanded={expanded === 'full'} hidden={expanded === 'screen'} compact={geometry.panes.full.width < COMPACT_BELOW} marked={marked(layout, 'full')} onChoose={(mode) => onChoose('full', mode)} bar={bar('full')}>
            <Zoomed zoom={zoomOf('full')}>{view.image ? <SwapImage src={view.image} dim={dim} fallback={<Pending index={view.index} />} /> : <Pending index={view.index} />}</Zoomed>
          </Pane>
          <div class={`info${geometry.beside ? ' beside' : ''}`} style={place(geometry.info)} aria-hidden={covered} inert={covered}>
            <div ref={counter}>
              <Counter view={view} connection={connection} />
            </div>
            <div class="next-row">
              <Next view={view} size={geometry.next} />
              <ZoomControls zoom={zoom} shape={geometry.controls} onZoom={onZoom} />
            </div>
          </div>
          <Notes view={view} box={geometry.notes} hidden={expanded !== null} />
        </>
      )}
    </section>
  );
}

interface PaneProps {
  label: string;
  name: string;
  ratio: number;
  box: Box;
  frame: Box;
  expanded: boolean;
  hidden: boolean;
  compact: boolean;
  marked: Size | null;
  onChoose: (mode: Mode) => void;
  bar: ComponentChildren;
  children: ComponentChildren;
}

function Pane({ label, name, ratio, box, frame, expanded, hidden, compact, marked, onChoose, bar, children }: PaneProps) {
  const area = useRef<HTMLDivElement>(null);
  const [fit, setFit] = useState<Dimensions | null>(null);
  useLayoutEffect(() => {
    if (!expanded || area.current === null) {
      if (fit !== null) {
        setFit(null);
      }
      return;
    }
    const rect = area.current.getBoundingClientRect();
    const width = Math.floor(Math.min(rect.width, rect.height * ratio));
    const height = Math.floor(width / ratio);
    if (fit === null || fit.width !== width || fit.height !== height) {
      setFit({ width, height });
    }
  });
  const frameStyle = expanded ? (fit === null ? undefined : dimensions(fit)) : dimensions(frame);
  const paneStyle = expanded ? undefined : { left: `${box.x}px`, top: `${box.y}px`, width: `${box.width}px` };
  return (
    <div class={`pane${expanded ? ' expanded' : ''}`} style={paneStyle} aria-hidden={hidden ? true : undefined} inert={hidden ? true : undefined}>
      <PaneHeader label={label} name={name} marked={marked} compact={compact} onChoose={onChoose} />
      <div class="frame-area" ref={area}>
        <div class="frame" style={frameStyle}>
          <div class="frame-content">{children}</div>
        </div>
      </div>
      {bar}
    </div>
  );
}

function Zoomed({ zoom, children }: { zoom: Zoom; children: ComponentChildren }) {
  return (
    <div class="zoom-layer" style={{ transform: zoomTransform(zoom) }}>
      {children}
    </div>
  );
}

function LiveContent({ view, dim, zoom }: { view: SlidesView; dim: boolean; zoom: Zoom }) {
  switch (view.live.kind) {
    case 'capture':
      return (
        <Zoomed zoom={zoom}>
          <SwapImage src={view.live.src} dim={dim} fallback={<span class="pane-plain">{text.noScreen}</span>} />
        </Zoomed>
      );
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

function Counter({ view, connection }: { view: SlidesView; connection: Connection }) {
  return (
    <div class="counter">
      <div class="count-line">
        {view.position !== null ? <span class="count">{text.counter(view.position, view.total)}</span> : <span class="chip">{text.hidden}</span>}
        {view.paused ? <span class="chip warning">{text.paused}</span> : null}
        {view.busy ? <span class="chip warning">{text.busy}</span> : null}
        {connection === 'unstable' ? <span class="chip warning">{text.unstable}</span> : null}
      </div>
      <div class="clicks">{view.clicksRemaining > 0 && view.ended === null ? text.clicks(view.clicksRemaining) : ' '}</div>
    </div>
  );
}

function Next({ view, size }: { view: SlidesView; size: Dimensions }) {
  const next = view.next;
  return (
    <div class="next">
      <div class="label next-label">{text.next}</div>
      <div class="frame next-frame" style={dimensions(size)}>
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
  );
}

function Notes({ view, box, hidden }: { view: SlidesView; box: Box; hidden: boolean }) {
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
  }, [view.index, view.notes]);
  useLayoutEffect(() => {
    const element = scroller.current;
    if (element === null) {
      return undefined;
    }
    const observer = new ResizeObserver(measure);
    observer.observe(element);
    return () => observer.disconnect();
  }, []);
  const empty = view.notes.trim().length === 0;
  return (
    <div class="notes" style={place(box)} aria-hidden={hidden ? true : undefined} inert={hidden ? true : undefined}>
      <div class="label notes-label">{text.notes}</div>
      <div class={`notes-text${empty ? ' secondary' : ''}`} ref={scroller} onScroll={measure}>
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
