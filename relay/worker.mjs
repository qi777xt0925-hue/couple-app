// Cloudflare Worker: 커플앱 → 여기 → 카카오 도보 경로 조회.
// 올리는 법은 relay/README.md. REST API 키는 코드에 적지 않고 `wrangler secret put KAKAO_REST_KEY` 로 넣는다.
import { walkLegs } from './kakao-walk.mjs';
const ALLOW = ['https://qi777xt0925-hue.github.io', 'http://localhost:4173', 'http://127.0.0.1:4173'];
export default {
  async fetch(req, env) {
    const origin = req.headers.get('Origin') || '';
    const cors = { 'Access-Control-Allow-Origin': ALLOW.includes(origin) ? origin : ALLOW[0], 'Vary': 'Origin' };
    if (req.method === 'OPTIONS') return new Response(null, { headers: { ...cors, 'Access-Control-Allow-Methods': 'GET' } });
    if (!ALLOW.includes(origin)) return new Response('forbidden', { status: 403, headers: cors });   // 우리 앱에서 온 요청만
    const { status, body } = await walkLegs(new URL(req.url).searchParams.get('pts'), env.KAKAO_REST_KEY);
    return new Response(JSON.stringify(body), { status, headers: { ...cors, 'Content-Type': 'application/json', 'Cache-Control': 'public, max-age=86400' } });
  },
};
