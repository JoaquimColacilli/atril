import preact from '@preact/preset-vite';
import { defineConfig } from 'vite';

export default defineConfig({
  plugins: [preact()],
  define: {
    __APP_VERSION__: JSON.stringify(process.env.ATRIL_VERSION ?? process.env.npm_package_version ?? '0.0.0'),
  },
  build: {
    target: 'safari12',
    cssTarget: 'safari12',
    assetsInlineLimit: 0,
  },
  server: {
    proxy: { '/v1': 'http://127.0.0.1:47900' },
  },
});