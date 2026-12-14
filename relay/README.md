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

# 카카오 로그인 (기록을 계정에 묶기)

앱의 "카카오로 로그인" 버튼은 Firebase 의 OpenID Connect 로그인(`oidc.kakao`)을 쓴다. 서버는 필요 없고 콘솔 설정만 하면 된다.
키와 시크릿은 본인이 직접 붙여 넣는다 (채팅·코드에 적지 않는다).

## 1. 카카오 개발자 콘솔 (앱 1692984)
1. 카카오 로그인 → 사용 설정 ON
2. 카카오 로그인 → OpenID Connect ON
3. 카카오 로그인 → Redirect URI 에 `https://couple-app-6f39e.firebaseapp.com/__/auth/handler` 추가
4. 앱 키 → REST API 키 복사, (보안) 클라이언트 시크릿 발급·복사

## 2. Firebase 콘솔 (couple-app-6f39e)
1. Authentication → 설정에서 "Identity Platform 으로 업그레이드" (무료 Spark 그대로, 카드 불필요. 약관 동의는 본인이)
2. Authentication → 로그인 방법 → 새 제공업체 → OpenID Connect
   - 이름: `kakao` (제공업체 ID 가 `oidc.kakao` 가 되어야 함)
   - 클라이언트 ID: 카카오 REST API 키 / 클라이언트 보안 비밀: 카카오 클라이언트 시크릿
   - 발급자(issuer): `https://kauth.kakao.com` / 승인 유형: 코드 흐름
3. Authentication → 설정 → 승인된 도메인에 `qi777xt0925-hue.github.io` 추가
4. Firestore 규칙에 아래를 추가해 게시
   ```
   match /users/{u} { allow read, write: if request.auth != null && request.auth.uid == u; }
   ```

## 로그인 현황 (2026-12-14)

지금은 **구글 로그인**을 쓴다 (`index.html` 의 `PROV = 'google.com'`). Firebase 무료 요금제에서 카카오(OIDC)는 하루 2명까지만 되기 때문이다.
카카오로 바꾸려면 Blaze 로 올린 뒤 위 절차를 마치고 `PROV = 'oidc.kakao'` 로 고친다. 카카오 콘솔의 로그인·OpenID Connect 는 이미 켜 두었다.
