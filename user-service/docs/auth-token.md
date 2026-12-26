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
| `PUT /api/v1/users/me/password` | 비밀번호를 바꾸고 **모든 기기의** Refresh Token을 폐기한 뒤 쿠키를 지운다. 현재 비밀번호가 다르면 400 `CURRENT_PASSWORD_MISMATCH` |
| `DELETE /api/v1/users/me` | 탈퇴하고 쿠키를 지운다 |

재발급에 쿠키가 없거나, 이미 쓴 토큰이면 401 `INVALID_REFRESH_TOKEN`이다. 이때 쿠키는 지우지 않는다.
한 토큰은 한 번만 쓸 수 있어서, 탭 두 개가 동시에 재발급하면 하나는 401을 받는다. 이미 새 쿠키가 저장됐을 수 있으므로 한 번 더 시도한다.

비밀번호 변경은 DB에 확정하기 직전에 토큰을 폐기한다. Redis가 실패하면 비밀번호 변경도 취소된다.
단, 토큰을 폐기하고 DB에 확정하기까지의 짧은 순간에 옛 비밀번호로 로그인하면 그 로그인은 남을 수 있다.
다른 기기가 이미 받은 Access Token은 만료될 때까지 최대 30분 동안 쓸 수 있다.
