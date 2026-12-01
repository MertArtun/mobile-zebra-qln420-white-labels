// Package the real warehouse UI; do not maintain an approximate second design.
import { readFile, writeFile, mkdir } from 'node:fs/promises';
import { createRequire } from 'node:module';
import { fileURLToPath, pathToFileURL } from 'node:url';
import path from 'node:path';
import { createHash } from 'node:crypto';

const mobile = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const warehouse = path.resolve(mobile, '../warehouse.fmnaplus.com');
const require = createRequire(path.join(warehouse, 'package.json'));
const { build } = await import(pathToFileURL(path.join(path.dirname(require.resolve('vite/package.json')), 'dist/node/index.js')));
const reactModule = require('@vitejs/plugin-react');
const react = reactModule.default || reactModule;
const tailwind = require('tailwindcss');
const autoprefixer = require('autoprefixer');
const config = require('tailwindcss/loadConfig')(path.join(warehouse, 'tailwind.config.js'));
const reference = process.argv.includes('--reference');
const output = path.join(mobile, reference ? 'build/warehouse-reference' : 'app/src/main/assets/warehouse');
const normalize = p => p.replaceAll('\\', '/');
const service = normalize(path.join(warehouse, 'src/api/service/usePrinterService.ts'));
const adapter = await readFile(path.join(mobile, 'web/androidPrinterService.ts'), 'utf8');

// Do not package desktop .env values (LAN URLs, proxy options, or credentials).
for (const key of Object.keys(process.env)) if (key.startsWith('VITE_')) delete process.env[key];
await build({
  root: warehouse, configFile: false, envDir: false, base: '/',
  plugins: [
    { name: 'android-bluetooth-printer', enforce: 'pre',
      load(id) { if (!reference && normalize(id) === service) return adapter; } },
    react(),
  ],
  define: {
    'import.meta.env.VITE_API_MODE': JSON.stringify('web'),
    'import.meta.env.VITE_API_URL': JSON.stringify('https://api.fmnaship.com/api/'),
    'import.meta.env.VITE_SOCKET_API_URL': JSON.stringify('https://api.fmnaship.com/'),
    'import.meta.env.VITE_USE_DEV_PROXY': JSON.stringify('false'),
  },
  css: { postcss: { plugins: [tailwind({ ...config,
    content: [normalize(path.join(warehouse, 'index.html')), normalize(path.join(warehouse, 'src/**/*.{js,ts,jsx,tsx}'))],
  }), autoprefixer()] } },
  worker: { format: 'es' },
  build: { outDir: output, emptyOutDir: true, sourcemap: false, target: 'es2020' },
});
await mkdir(path.join(mobile, 'web'), { recursive: true });
const css = await readFile(path.join(warehouse, 'src/index.css'));
await writeFile(path.join(output, 'source-manifest.json'), JSON.stringify({
  source: 'warehouse.fmnaplus.com', builtAt: new Date().toISOString(),
  cssSha256: createHash('sha256').update(css).digest('hex'),
  printerAdapter: 'Android Bluetooth Classic / SPP',
}, null, 2));
console.log('Warehouse interface packaged:', output);
