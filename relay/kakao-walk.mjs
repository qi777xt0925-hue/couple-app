// 카카오맵 "도보 경로 조회"를 대신 불러 주는 부분 (PC 미리보기 서버와 Cloudflare Worker가 같이 쓴다).
// 브라우저에서는 이 API를 직접 못 부르고(REST API 키 + CORS 미지원), REST API 키는 공개 코드에 넣으면 안 된다.
// pts: "경도,위도;경도,위도;…" (2~7곳, 코스 순서대로) → { legs: [{ m: 미터, s: 초 }], url: 카카오맵 길찾기 주소 }
export async function walkLegs(pts, key) {
  const p = String(pts || '').split(';').map(v => v.split(',').map(Number));
  if (p.length < 2 || p.length > 7 || p.some(v => v.length !== 2 || !v.every(Number.isFinite) || v[0] < 124 || v[0] > 132 || v[1] < 33 || v[1] > 39))
    return { status: 400, body: { error: 'bad pts' } };
  const q = new URLSearchParams({ start_x: p[0][0], start_y: p[0][1], end_x: p.at(-1)[0], end_y: p.at(-1)[1], route_mode: 'SHORTEST' });
  const via = p.slice(1, -1);
  if (via.length) { q.set('via_x', via.map(v => v[0]).join(',')); q.set('via_y', via.map(v => v[1]).join(',')); }
  const r = await fetch('https://dapi.kakao.com/v2/routing/walk?' + q, { headers: { Authorization: 'KakaoAK ' + key } });
  const j = await r.json().catch(() => ({}));
  if (!r.ok || j.status !== 'OK' || !j.route) return { status: 502, body: { error: j.status || j.message || j.errorType || 'kakao ' + r.status } };
  return { status: 200, body: { legs: (j.route.legs || []).map(l => ({ m: l.properties.distance, s: l.properties.time })), url: j.route.properties.landingUrl || '' } };
}
