// 시제품 미리보기용 정적 서버: node server.mjs → http://localhost:4173
import { createServer } from 'node:http';
import { readFile } from 'node:fs/promises';
import { fileURLToPath } from 'node:url';
import { dirname, join, normalize, extname } from 'node:path';

import { walkLegs } from './relay/kakao-walk.mjs';

const root = dirname(fileURLToPath(import.meta.url));
const restKey = await readFile(join(root, 'kakao-rest-key.txt'), 'utf8').then(t => t.trim(), () => '');   // 없으면 도보 경로는 어림값으로
const types = { '.html': 'text/html; charset=utf-8', '.js': 'text/javascript', '.css': 'text/css', '.png': 'image/png', '.svg': 'image/svg+xml' };

createServer(async (req, res) => {
  const u = new URL(req.url, 'http://x');
  if (u.pathname === '/route') {                       // 카카오 도보 경로 중계 (relay/README.md)
    const { status, body } = restKey ? await walkLegs(u.searchParams.get('pts'), restKey).catch(e => ({ status: 502, body: { error: String(e.message) } })) : { status: 501, body: { error: 'no key' } };
    res.writeHead(status, { 'Content-Type': 'application/json', 'Cache-Control': 'no-store' }); res.end(JSON.stringify(body)); return;
  }
  const path = normalize(decodeURIComponent(new URL(req.url, 'http://x').pathname)).replace(/^([/\\])+/, '');
  const file = join(root, path || 'index.html');
  if (!file.startsWith(root)) { res.writeHead(403).end(); return; }
  try {
    const body = await readFile(file);
    res.writeHead(200, { 'Content-Type': types[extname(file)] || 'application/octet-stream', 'Cache-Control': 'no-store' });
    res.end(body);
  } catch { res.writeHead(404).end('not found'); }
}).listen(4173, '127.0.0.1', () => console.log('http://localhost:4173'));
