import type { ComponentChildren } from 'preact';
import { useEffect, useMemo, useRef, useState } from 'preact/hooks';
import { probe } from '../api';
import { HostClock } from '../clock';
import { type Connection, formatElapsed, LiveReducer, reconnectNotice, type SlidesView, type View } from '../live';
import { NOTES_STEP, notesSize, saveNotesSize } from '../storage';
import { LiveStream } from '../stream';
import { text } from '../strings';
import { Glyph, Message, SwapImage, useNow } from './common';

const NOT_FOUND_AFTER = 15000;

const clockFormat = new Intl.DateTimeFormat('es-AR', { hour: '2-digit', minute: '2-digit', hour12: false });

export function Live({ onUnpaired, onUnpair }: { onUnpaired: (host: string) => void; onUnpair: () => void }) {
  const reducer = useMemo(() => new LiveReducer(), []);
  const clock = useMemo(() => new HostClock(), []);
  const [view, setView] = useState<View>({ kind: 'connecting' });
  const [connection, setConnection] = useState<Connection>('connecting');
  const [offset, setOffset] = useState(0);
  const [notes, setNotes] = useState(notesSize());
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
  const bar = <TopBar host={view.hostName} connection={connection} notice={notice} startedAt={view.kind === 'slides' ? view.startedAt : null} offset={offset} now={now} onHost={unpair} />;
  if (view.kind === 'waiting') {
    return (
      <div class="live">
        {bar}
        <Message title={view.reason === 'powerPoint' ? text.waitingPowerPoint : text.waitingShow} body={view.title ?? undefined} top={<Glyph />} />
      </div>
    );
  }
  return (
    <div class="live">
      {bar}
      <Slides view={view} connection={connection} notes={notes} onNotes={changeNotes} />
    </div>
  );
}

function TopBar(props: { host: string; connection: Connection; notice: ReturnType<typeof reconnectNotice>; startedAt: string | null; offset: number; now: number; onHost: () => void }) {
  if (props.notice) {
    return (
      <header class="bar banner" role="status">
        <span class="dot warning" />
        <span>{props.notice === 'stillTrying' ? text.stillReconnecting : text.reconnecting}</span>
      </header>
    );
  }
  const tone = props.connection === 'live' ? 'live' : props.connection === 'unpaired' ? 'danger' : 'warning';
  const started = props.startedAt ? Date.parse(props.startedAt) : NaN;
  return (
    <header class="bar">
      <button class="host" onClick={props.onHost} aria-label={text.hostLabel(props.host)}>
        <span class={`dot ${tone}`} />
        <span class="host-name">{props.host}</span>
      </button>
      <span class="clock">{clockFormat.format(new Date(props.now))}</span>
      <span class="timer" aria-label={text.timerLabel}>
        {Number.isNaN(started) ? '' : formatElapsed(props.now - props.offset - started)}
      </span>
    </header>
  );
}

function Slides({ view, connection, notes, onNotes }: { view: SlidesView; connection: Connection; notes: number; onNotes: (steps: number) => void }) {
  const dim = view.ended !== null || connection === 'reconnecting';
  const padding = { paddingBottom: `${100 / view.aspectRatio}%` };
  return (
    <section class="slides">
      <div class="pair-row">
        <Pane label={text.onScreen} padding={padding}>
          <LiveContent view={view} dim={dim} />
        </Pane>
        <Pane label={text.full} padding={padding}>
          {view.image ? <SwapImage src={view.image} dim={dim} fallback={<Pending index={view.index} />} /> : <Pending index={view.index} />}
        </Pane>
      </div>
      <Counter view={view} connection={connection} />
      <div class="below">
        <Next view={view} padding={padding} />
        <Notes view={view} size={notes} onNotes={onNotes} />
      </div>
    </section>
  );
}

function Pane({ label, padding, children }: { label: string; padding: { paddingBottom: string }; children: ComponentChildren }) {
  return (
    <div class="pane">
      <div class="label">{label}</div>
      <div class="frame" style={padding}>
        <div class="frame-content">{children}</div>
      </div>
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

function Counter({ view, connection }: { view: SlidesView; connection: Connection }) {
  return (
    <div class="counter">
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