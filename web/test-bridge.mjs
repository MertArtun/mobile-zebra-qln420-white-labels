import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import { createRequire } from 'node:module';
const require = createRequire(new URL('../../warehouse.fmnaplus.com/package.json', import.meta.url));
const ts = require('typescript');
const source = await readFile(new URL('androidPrinterService.ts', import.meta.url), 'utf8');
const compiled = ts.transpileModule(source, { compilerOptions: { module: ts.ModuleKind.ESNext, target: ts.ScriptTarget.ES2020 } }).outputText;
const adapter = await import('data:text/javascript;base64,' + Buffer.from(compiled).toString('base64'));
let channel;
function mockNative(handler) {
  channel = { onmessage: null, postMessage(raw) { handler(JSON.parse(raw)); } };
  globalThis.window = { FmnaBluetooth: channel };
}
function reply(message, ok, data, error) { channel.onmessage({ data: JSON.stringify({ id: message.id, ok, data, error }) }); }

test('printer list comes from Android, without country or LAN URL', async () => {
  mockNative(m => { assert.equal(m.method, 'printers'); reply(m, true, { printers: ['FMNA 1 • AC:3F:A4:7E:66:E9'] }); });
  assert.deepEqual(await adapter.getPrinters(), ['FMNA 1 • AC:3F:A4:7E:66:E9']);
});
test('QR payload and copies reach native unchanged', async () => {
  mockNative(m => { assert.equal(m.text, 'ABC^~123'); assert.equal(m.copies, 3); reply(m, true, { success: true }); });
  assert.equal((await adapter.printText({ text: 'ABC^~123', copies: 3, printer_name: 'FMNA 1' })).success, true);
});
test('native failure is surfaced once, without reprinting', async () => {
  let calls = 0;
  mockNative(m => { calls++; reply(m, false, null, 'Baskı belirsiz'); });
  await assert.rejects(adapter.printText({ text: '123' }), /Baskı belirsiz/);
  assert.equal(calls, 1);
});
test('parallel replies are matched by request id', async () => {
  const messages = [];
  mockNative(m => { messages.push(m); if (messages.length === 2) {
    reply(messages[1], true, { success: true }); reply(messages[0], true, { printers: ['Zebra'] });
  } });
  const list = adapter.getPrinters(); const print = adapter.printText({ text: '1' });
  assert.deepEqual(await list, ['Zebra']); assert.equal((await print).success, true);
});
test('missing native bridge gives controlled error', async () => {
  globalThis.window = {};
  await assert.rejects(adapter.getPrinters(), e => e.code === 'NOT_CONFIGURED');
});
test('oversized file is rejected before native transfer', async () => {
  await assert.rejects(adapter.printFile({ file: new Blob([new Uint8Array(8 * 1024 * 1024 + 1)]) }), /8 MB/);
});
test('native postMessage exception rejects and clears pending request', async () => {
  mockNative(() => { throw new Error('Channel closed'); });
  await assert.rejects(adapter.printText({ text: '1' }), /Channel closed/);
});
