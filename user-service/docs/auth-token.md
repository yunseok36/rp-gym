# 로그인 토큰

| 토큰 | 유효 기간 | 전달 방법 | 웹에서 보관할 곳 |
|---|---|---|---|
| Access Token (JWT) | 30분 | 응답 본문, 요청은 `Authorization: Bearer` | 메모리 |
| Refresh Token | 7일 | `refreshToken` 쿠키 | 브라우저의 HttpOnly 쿠키 |

쿠키 속성은 `HttpOnly; Secure; SameSite=Strict; Path=/api/v1/users`다. 응답 본문에는 Refresh Token을 넣지 않는다.
HTTPS 없이 로컬에서 개발할 때만 `REFRESH_COOKIE_SECURE=false`로 `Secure`를 끈다.

| API | 동작 |
|---|---|
| `POST /api/v1/users/login` | Access Token을 응답하고 쿠키를 저장한다 |
| `POST /api/v1/users/refresh` | 본문 없이 쿠키로 요청한다. 새 Access Token을 응답하고 쿠키를 새 토큰으로 바꾼다 |
| `POST /api/v1/users/logout` | Refresh Token을 폐기하고 쿠키를 지운다. 쿠키가 없어도 204다 |
| `DELETE /api/v1/users/me` | 탈퇴하고 쿠키를 지운다 |

재발급에 쿠키가 없거나, 이미 쓴 토큰이면 401 `INVALID_REFRESH_TOKEN`이다. 이때 쿠키는 지우지 않는다.
한 토큰은 한 번만 쓸 수 있어서, 탭 두 개가 동시에 재발급하면 하나는 401을 받는다. 이미 새 쿠키가 저장됐을 수 있으므로 한 번 더 시도한다.
