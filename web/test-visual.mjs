import { createServer } from 'node:http';
import { readFile, mkdir, writeFile } from 'node:fs/promises';
import { createRequire } from 'node:module';
import { fileURLToPath } from 'node:url';
import path from 'node:path';
import assert from 'node:assert/strict';
const mobile = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const warehouse = path.resolve(mobile, '../warehouse.fmnaplus.com');
const require = createRequire(path.join(warehouse, 'package.json'));
const { chromium } = require('@playwright/test');
const ts = require('typescript');
const fixtureSource = await readFile(path.join(warehouse, 'src/__tests__/e2e/fixtures/laredo.fixture.ts'), 'utf8');
const fixtureJS = ts.transpileModule(fixtureSource, { compilerOptions: { module: ts.ModuleKind.ESNext } }).outputText;
const fixtures = await import('data:text/javascript;base64,' + Buffer.from(fixtureJS).toString('base64'));
const out = path.join(mobile, 'build/visual-check');
await mkdir(out, { recursive: true });
const servers = [];
async function serve(root) {
  const server = createServer(async (req, res) => {
    const requestPath = decodeURIComponent(new URL(req.url, 'http://localhost').pathname);
    const target = path.resolve(root, '.' + requestPath);
    if (!target.startsWith(root)) { res.writeHead(403); res.end(); return; }
    let file = target;
    if (!path.extname(file)) file = path.join(root, 'index.html');
    try {
      const data = await readFile(file);
      res.setHeader('Content-Type', ({ '.html': 'text/html', '.js': 'application/javascript', '.mjs': 'application/javascript', '.css': 'text/css', '.png': 'image/png', '.svg': 'image/svg+xml' })[path.extname(file)] || 'application/octet-stream');
      res.end(data);
    } catch { res.writeHead(404); res.end(); }
  });
  await new Promise(resolve => server.listen(0, '127.0.0.1', resolve));
  servers.push(server);
  return 'http://127.0.0.1:' + server.address().port;
}
const reference = await serve(path.join(mobile, 'build/warehouse-reference'));
const android = await serve(path.join(mobile, 'app/src/main/assets/warehouse'));
let browser;
const results = [];
try {
  browser = await chromium.launch({ channel: 'chrome', headless: true });
  async function capture(origin, name, route, loggedIn, sidebar = false, viewport = { width: 390, height: 844 }) {
    const context = await browser.newContext({ viewport, deviceScaleFactor: 1, reducedMotion: 'reduce', locale: 'en-US' });
    await context.addInitScript(() => { localStorage.setItem('language', 'en'); localStorage.setItem('theme', 'light'); });
    if (loggedIn) await context.addCookies([{ name: 'access', value: encodeURIComponent(JSON.stringify({
      token: 'mock-access-token-for-testing', expiration: '2030-01-01T00:00:00Z',
      email: 'halitmertartun@outlook.com', role: 'Admin', roles: ['Admin'], name: 'Warehouse Test',
    })), url: origin }]);
    const page = await context.newPage();
    await page.clock.setFixedTime(new Date('2026-09-15T12:00:00Z'));
    const errors = [];
    page.on('pageerror', e => errors.push(e.message));
    await page.route('**/*', async route => {
      const url = new URL(route.request().url());
      if (url.origin === origin) return route.continue();
      if (url.hostname === 'api.fmnaship.com') {
        let data = { success: true, data: [] };
        if (url.pathname.includes('getbyemail')) data = { success: true, data: { email: 'halitmertartun@outlook.com', name: 'Warehouse Test', role: 'Admin', roles: ['Admin'], countryId: 3 } };
        else if (/query-v2|getwarehosue|getsearch/.test(url.pathname)) data = fixtures.MOCK_LAREDO_WAREHOUSE_RESPONSE;
        else if (url.pathname.includes('stats')) data = fixtures.MOCK_LAREDO_STATS;
        else if (url.pathname.includes('badge')) data = { count: 0 };
        else if (url.pathname.includes('negotiate')) return route.fulfill({ status: 503, body: '{}' });
        return route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(data) });
      }
      return route.abort(); // No live data, uploads, or real print jobs in visual tests.
    });
    await page.goto(origin + route);
    await page.waitForTimeout(1800);
    if (sidebar) { await page.locator('header button').first().click(); await page.waitForTimeout(400); }
    await page.addStyleTag({ content: '*{animation:none!important;transition:none!important;caret-color:transparent!important}' });
    assert.equal(errors.length, 0, errors.join('\n'));
    assert.ok((await page.locator('#root').innerText()).length > 100, 'Page did not render');
    const shot = await page.screenshot({ path: path.join(out, name + '.png'), fullPage: true, animations: 'disabled' });
    await context.close();
    return shot;
  }
  for (const [name, route, auth, sidebar, viewport] of [
    ['login', '/login', false, false],
    ['intake', '/add-package', true, false],
    ['inventory', '/laredowarehouse', true, false],
    ['menu', '/add-package', true, true],
    ['tablet-intake', '/add-package', true, false, { width: 1024, height: 768 }],
  ]) {
    const a = await capture(reference, name + '-reference', route, auth, sidebar, viewport);
    const b = await capture(android, name + '-android', route, auth, sidebar, viewport);
    const equal = a.equals(b);
    results.push({ screen: name, identicalScreenshot: equal });
    console.log(name, equal ? 'IDENTICAL' : 'DIFFERENT');
  }
  await writeFile(path.join(out, 'results.json'), JSON.stringify(results, null, 2));
  assert.ok(results.every(x => x.identicalScreenshot), 'Visual difference found');
} finally {
  await browser?.close();
  await Promise.all(servers.map(s => new Promise(resolve => s.close(resolve))));
}
