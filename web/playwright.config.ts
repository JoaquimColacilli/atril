import { defineConfig, devices } from '@playwright/test';

export const PORT = 47911;
export const PORT_4X3 = 47913;

function demo(port: number, build: boolean, extra = ''): string {
  return `dotnet run --project ../desktop/tools/Atril.DemoServer -c Release${build ? '' : ' --no-build'} -- --pairing-code 123456 --port ${port} --web dist --data-dir .e2e-data-${port} --name Notebook${extra}`;
}

export default defineConfig({
  testDir: 'e2e',
  timeout: 180_000,
  workers: 1,
  fullyParallel: false,
  reporter: [['list']],
  use: { baseURL: `http://127.0.0.1:${PORT}` },
  projects: [
    { name: 'ipad-horizontal', testIgnore: /layout\.spec\.ts/, use: { ...devices['iPad (gen 7) landscape'], browserName: 'webkit' } },
    { name: 'ipad-vertical', testIgnore: /layout\.spec\.ts/, use: { ...devices['iPad (gen 7)'], browserName: 'webkit' } },
    { name: 'layout', testMatch: /layout\.spec\.ts/, use: { ...devices['iPad (gen 7) landscape'], browserName: 'webkit' } },
  ],
  webServer: [
    { command: demo(PORT, true), url: `http://127.0.0.1:${PORT}/v1/health`, reuseExistingServer: false, timeout: 300_000 },
    { command: demo(PORT_4X3, false, ' --demo ../desktop/assets/demo-4x3'), url: `http://127.0.0.1:${PORT_4X3}/v1/health`, reuseExistingServer: false, timeout: 300_000 },
  ],
});
