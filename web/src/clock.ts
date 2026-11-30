const SAMPLES = 10;

export class HostClock {
  private readonly samples: number[] = [];

  observe(hostTime: string, receivedAt: number, firstOfConnection: boolean): void {
    const host = Date.parse(hostTime);
    if (firstOfConnection || Number.isNaN(host)) {
      return;
    }
    this.samples.push(receivedAt - host);
    if (this.samples.length > SAMPLES) {
      this.samples.shift();
    }
  }

  offset(): number {
    if (this.samples.length === 0) {
      return 0;
    }
    const sorted = this.samples.slice().sort((a, b) => a - b);
    return sorted[Math.floor(sorted.length / 2)];
  }
}
