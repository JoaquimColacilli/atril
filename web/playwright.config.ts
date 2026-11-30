import { defineConfig, devices } from '@playwright/test';

export const PORT = 47911;

export default defineConfig({
  testDir: 'e2e',
  timeout: 120_000,
  workers: 1,
  fullyParallel: false,
  reporter: [['list']],
  use: { baseURL: `http://127.0.0.1:${PORT}` },
  projects: [
    { name: 'ipad-horizontal', use: { ...devices['iPad (gen 7) landscape'], browserName: 'webkit' } },
    { name: 'ipad-vertical', use: { ...devices['iPad (gen 7)'], browserName: 'webkit' } },
  ],
  webServer: {
    command: `dotnet run --project ../desktop/tools/Atril.DemoServer -c Release -- --pairing-code 123456 --port ${PORT} --web dist --data-dir .e2e-data --name Notebook`,
    url: `http://127.0.0.1:${PORT}/v1/health`,
    reuseExistingServer: false,
    timeout: 300_000,
  },
});