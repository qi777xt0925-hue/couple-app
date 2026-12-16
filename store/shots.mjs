// 스토어 스크린샷 6장을 store/out/ 에 찍는다. 먼저 `node server.mjs` 로 서버를 띄워 둔다.
//   node store/shots.mjs
import { spawnSync } from 'node:child_process';
import { mkdirSync, existsSync, rmSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';

const here = dirname(fileURLToPath(import.meta.url)), out = join(here, 'out');
const chrome = ['C:/Program Files/Google/Chrome/Application/chrome.exe', 'C:/Program Files (x86)/Google/Chrome/Application/chrome.exe'].find(existsSync);
if (!chrome) throw new Error('크롬을 찾지 못했습니다');
mkdirSync(out, { recursive: true });
for (let s = 1; s <= 6; s++) {
  const prof = join(tmpdir(), 'mongle-shots-' + s); rmSync(prof, { recursive: true, force: true });
  const file = join(out, `shot${s}.png`);
  spawnSync(chrome, ['--headless=new', '--hide-scrollbars', '--force-device-scale-factor=1', '--window-size=1080,1920', `--user-data-dir=${prof}`,
    '--virtual-time-budget=25000', `--screenshot=${file}`, `http://localhost:4173/store/shots.html?s=${s}`], { stdio: 'ignore', timeout: 90000 });
  console.log(existsSync(file) ? '찍음 ' : '실패 ', file);
}
{ // 대표 이미지(1024x500)
  const prof = join(tmpdir(), 'mongle-shots-f'); rmSync(prof, { recursive: true, force: true });
  const file = join(out, 'feature.png');
  spawnSync(chrome, ['--headless=new', '--hide-scrollbars', '--force-device-scale-factor=1', '--window-size=1024,500', `--user-data-dir=${prof}`,
    '--virtual-time-budget=10000', `--screenshot=${file}`, 'http://localhost:4173/store/feature.html'], { stdio: 'ignore', timeout: 60000 });
  console.log(existsSync(file) ? '찍음 ' : '실패 ', file);
}
