# 실제 길 기준 도보 시간 (카카오 도보 경로 조회)

카카오 도보 경로 API는 REST API 키로만 부를 수 있고 브라우저에서 직접 부를 수 없다.
그래서 앱과 카카오 사이에 작은 중계 서버가 하나 필요하다. 키는 그 서버에만 둔다.

## PC 미리보기에서 켜기
1. 카카오 개발자 콘솔 → 앱 1692984 → 앱 키 → REST API 키를 복사
2. 이 폴더 위(커플앱)에 `kakao-rest-key.txt` 를 만들고 키만 붙여 넣어 저장 (git 에 올라가지 않음)
3. `node server.mjs` 다시 실행 → http://localhost:4173

## 폰(배포본)에서 켜기 — Cloudflare Workers 무료
1. cloudflare.com 가입 (무료, 카드 불필요)
2. 이 폴더에서
   ```
   npx wrangler login
   npx wrangler secret put KAKAO_REST_KEY    ← REST API 키 붙여 넣기
   npx wrangler deploy
   ```
3. 나온 주소(https://couple-route.<계정>.workers.dev)를 index.html 의 `ROUTE_LIVE` 에 적고 푸시

무료 한도: 카카오 도보 경로 하루 1,000건(코스 1개 = 1건), Cloudflare 하루 10만 건.
