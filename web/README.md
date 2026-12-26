# RP-GYM 웹

React + TypeScript + Vite. 휴대폰 화면을 기준으로 만든다.

```
npm ci
npm run dev
```

개발 서버(`http://localhost:5173`)가 `/api` 요청을 Gateway(`http://127.0.0.1:19001`)로 전달한다. 다른 주소를 쓰려면 `GATEWAY_URL` 환경 변수를 지정한다.
Refresh Token 쿠키에는 `Secure`가 붙는다. Chrome은 `localhost`에서 이 쿠키를 저장하지만, 휴대폰에서 PC의 IP로 접속하는 등 HTTPS가 아닌 주소에서는 저장하지 않는다. 그때는 user-service를 `REFRESH_COOKIE_SECURE=false`로 실행한다.

## 로그인 처리 (`src/auth/session.ts`)

- Access Token은 메모리에만 두고, 앱을 열 때 쿠키로 재발급받아 로그인을 이어 간다.
- 로그인이 필요한 API는 `api()`로 부른다. 401이면 재발급한 뒤 한 번 더 요청한다.
- 재발급은 한 탭 안에서는 한 번으로 합치고, 여러 탭끼리는 Web Locks로 차례를 지킨다.
- 재발급 요청에는 `keepalive`를 써서, 도중에 새로고침해도 새 쿠키를 받는다.
- 서버에 연결하지 못한 것과 로그인이 끝난 것을 구분한다. 연결 문제로는 로그아웃시키지 않는다.

토큰의 규칙은 [`user-service/docs/auth-token.md`](../user-service/docs/auth-token.md)에 있다.

## 퀘스트 (`src/game/game.ts`)

- 운동을 저장하면 제안, 진행도, XP는 Kafka를 거쳐 조금 뒤에 바뀐다. 그래서 저장한 뒤 30초 동안만 3초마다 다시 불러온다.
- 진행 중이던 퀘스트가 마감 전에 사라지면 완료로 보고 알린다. 앱을 닫은 사이에 완료된 퀘스트는 알리지 않는다.
