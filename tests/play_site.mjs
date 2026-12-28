// For tests/play_page.test.mjs and tests/quiz_crowd.test.mjs: urtv.tv on this computer. The page's own files (website/relay/play-page), the site's fonts and photos, and /r/… handed on
// to the relay, all on one address as online; every address that was asked for is kept in `asked`.
import http from 'node:http';
import net from 'node:net';
import { existsSync, readFileSync } from 'node:fs';
import { join } from 'node:path';
const TYPE = { html: 'text/html; charset=utf-8', js: 'text/javascript', css: 'text/css', json: 'application/json', ttf: 'font/ttf', webp: 'image/webp' };
export async function playSite(relayFolder) {
  const page = join(relayFolder, 'play-page'), site = join(relayFolder, '../site'), asked = [], open = new Set();
  const it = { page, asked, relay: 0, off: false };
  const s = http.createServer((q, r) => {
    const p = q.url.split('?')[0].replace(/^\/play$/, '/play.html'); asked.push(q.url);
    const f = /^\/[\w./-]+$/.test(p) && !p.includes('..') && [join(page, p), join(site, p)].find(x => existsSync(x));
    if (!f || it.off) { r.writeHead(it.off ? 503 : 404); return r.end(); }
    r.writeHead(200, { 'content-type': TYPE[f.split('.').pop()] || 'text/plain', 'x-content-type-options': 'nosniff' }); r.end(q.method === 'HEAD' ? undefined : readFileSync(f));
  });
  s.on('upgrade', (q, c, head) => {
    asked.push(q.url); if (it.off) return c.destroy();
    const u = net.connect(it.relay, '127.0.0.1', () => { u.write(`GET ${q.url} HTTP/1.1\r\n` + Object.entries(q.headers).map(([k, v]) => `${k}: ${v}\r\n`).join('') + '\r\n'); u.write(head); c.pipe(u); u.pipe(c); });
    for (const x of [c, u]) { open.add(x); x.on('error', () => {}); x.on('close', () => { open.delete(x); c.destroy(); u.destroy(); }); }
  });
  await new Promise(ok => s.listen(0, '127.0.0.1', ok));
  it.url = `http://127.0.0.1:${s.address().port}`;
  it.cut = () => open.forEach(x => x.destroy());   // every phone's line
  it.close = () => { it.cut(); s.close(); };
  return it;
}
