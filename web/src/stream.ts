import type { Connection } from './live';
import type { StateSnapshot } from './protocol';

export interface SourceLike {
  addEventListener(type: string, listener: (event: MessageEvent) => void): void;
  onerror: ((event: Event) => void) | null;
  close(): void;
}

export type ProbeResult = 'ok' | 'unauthorized' | 'offline';

export interface StreamOptions {
  open: () => SourceLike;
  probe: () => Promise<ProbeResult>;
  onState: (snapshot: StateSnapshot, firstOfConnection: boolean) => void;
  onConnection: (connection: Connection) => void;
  random?: () => number;
}

export const BACKOFF_STEPS = [500, 1000, 2000, 4000, 5000];
export const UNSTABLE_AFTER = 20000;
export const DEAD_AFTER = 35000;

export function backoffDelay(attempt: number, random: () => number): number {
  const step = BACKOFF_STEPS[Math.min(attempt, BACKOFF_STEPS.length - 1)];
  return step / 2 + random() * (step / 2);
}

export class LiveStream {
  private source: SourceLike | null = null;
  private retry: ReturnType<typeof setTimeout> | null = null;
  private unstable: ReturnType<typeof setTimeout> | null = null;
  private dead: ReturnType<typeof setTimeout> | null = null;
  private attempt = 0;
  private generation = 0;
  private everConnected = false;
  private running = false;

  constructor(private readonly options: StreamOptions) {}

  start(): void {
    this.running = true;
    this.connect();
  }

  stop(): void {
    this.running = false;
    this.clearRetry();
    this.clearWatchdog();
    this.closeSource();
  }

  resume(): void {
    if (!this.running) {
      return;
    }
    this.attempt = 0;
    this.connect();
  }

  private connect(): void {
    this.generation += 1;
    this.clearRetry();
    this.closeSource();
    const source = this.options.open();
    this.source = source;
    let first = true;
    this.armWatchdog();
    source.addEventListener('state', (event) => {
      if (this.source !== source) {
        return;
      }
      let snapshot: StateSnapshot;
      try {
        snapshot = JSON.parse(String(event.data)) as StateSnapshot;
      } catch {
        return;
      }
      this.attempt = 0;
      this.everConnected = true;
      this.armWatchdog();
      this.options.onConnection('live');
      this.options.onState(snapshot, first);
      first = false;
    });
    source.addEventListener('ping', () => {
      if (this.source === source) {
        this.armWatchdog();
        if (this.everConnected) {
          this.options.onConnection('live');
        }
      }
    });
    source.onerror = () => {
      if (this.source === source) {
        this.fail();
      }
    };
  }

  private fail(): void {
    this.closeSource();
    this.clearWatchdog();
    const generation = this.generation;
    this.options.onConnection(this.everConnected ? 'reconnecting' : 'connecting');
    this.options.probe().then(
      (result) => {
        if (!this.running || generation !== this.generation) {
          return;
        }
        if (result === 'unauthorized') {
          this.stop();
          this.options.onConnection('unpaired');
          return;
        }
        this.schedule();
      },
      () => {
        if (this.running && generation === this.generation) {
          this.schedule();
        }
      },
    );
  }

  private schedule(): void {
    this.clearRetry();
    const delay = backoffDelay(this.attempt, this.options.random ?? Math.random);
    this.attempt += 1;
    this.retry = setTimeout(() => {
      this.retry = null;
      if (this.running) {
        this.connect();
      }
    }, delay);
  }

  private armWatchdog(): void {
    this.clearWatchdog();
    this.unstable = setTimeout(() => {
      if (this.everConnected) {
        this.options.onConnection('unstable');
      }
    }, UNSTABLE_AFTER);
    this.dead = setTimeout(() => this.fail(), DEAD_AFTER);
  }

  private clearWatchdog(): void {
    if (this.unstable !== null) {
      clearTimeout(this.unstable);
      this.unstable = null;
    }
    if (this.dead !== null) {
      clearTimeout(this.dead);
      this.dead = null;
    }
  }

  private clearRetry(): void {
    if (this.retry !== null) {
      clearTimeout(this.retry);
      this.retry = null;
    }
  }

  private closeSource(): void {
    const source = this.source;
    this.source = null;
    if (source) {
      source.onerror = null;
      source.close();
    }
  }
}