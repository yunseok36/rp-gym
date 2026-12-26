import { ApiError } from '../api/ApiError'
import { parse, send, type RequestOptions } from '../api/http'

/**
 * 로그인 상태.
 * - restoring: 앱을 열고 쿠키로 로그인을 이어 가는 중
 * - unavailable: 서버에 연결하지 못해 로그인 여부를 모름
 */
export type SessionStatus = 'restoring' | 'signedIn' | 'signedOut' | 'unavailable'

interface TokenResponse {
  accessToken: string
}

export interface Credentials {
  email: string
  password: string
}

// Access Token은 메모리에만 둔다. Refresh Token은 HttpOnly 쿠키라 이 코드에서 보이지 않는다
let accessToken: string | null = null
let status: SessionStatus = 'restoring'
let refreshing: Promise<boolean> | null = null
const listeners = new Set<() => void>()

const channel = typeof BroadcastChannel === 'undefined' ? null : new BroadcastChannel('rp-gym-session')
// 다른 탭에서 로그아웃하면 이 탭도 로그아웃한다
channel?.addEventListener('message', (event) => {
  if (event.data === 'signedOut') update(null, 'signedOut')
})

function update(token: string | null, next: SessionStatus) {
  accessToken = token
  status = next
  listeners.forEach((listener) => listener())
}

export const getStatus = () => status

export function subscribe(listener: () => void) {
  listeners.add(listener)
  return () => {
    listeners.delete(listener)
  }
}

/**
 * Refresh Token은 한 번만 쓸 수 있으므로 여러 탭이 차례로 쓰게 한다.
 * 뒤에 기다린 탭은 앞 탭이 받은 새 쿠키로 요청한다.
 * Web Locks는 HTTPS와 localhost에서만 제공되어, 없으면 잠금 없이 실행한다.
 */
function withTokenLock<T>(task: () => Promise<T>): Promise<T> {
  return navigator.locks ? navigator.locks.request('rp-gym-refresh-token', task) : task()
}

/** 쿠키로 새 Access Token을 받는다. 다시 로그인해야 하면 false, 서버 문제면 예외를 던진다. */
async function requestNewToken(): Promise<boolean> {
  // 도중에 새로고침하면 서버는 토큰을 바꿨는데 브라우저는 새 쿠키를 못 받아 로그아웃된다. keepalive로 끝까지 받는다
  const response = await send('/users/refresh', { method: 'POST', keepalive: true })
  // 401: 만료되거나 폐기된 토큰, 403: 정지된 계정
  if (response.status === 401 || response.status === 403) {
    // 본문을 읽지 않고 두면 브라우저가 요청을 끝내지 않는다
    void response.body?.cancel()
    update(null, 'signedOut')
    return false
  }
  update((await parse<TokenResponse>(response)).accessToken, 'signedIn')
  return true
}

/** 여러 요청이 함께 401을 받아도 재발급은 한 번만 한다. */
function refresh(): Promise<boolean> {
  refreshing ??= withTokenLock(requestNewToken).finally(() => {
    refreshing = null
  })
  return refreshing
}

/** 앱을 열 때 쿠키가 남아 있으면 로그인을 이어 간다. */
export async function restore(): Promise<void> {
  update(null, 'restoring')
  try {
    await refresh()
  } catch {
    update(null, 'unavailable')
  }
}

export async function login(credentials: Credentials): Promise<void> {
  const response = await send('/users/login', { method: 'POST', body: credentials })
  update((await parse<TokenResponse>(response)).accessToken, 'signedIn')
}

export async function signUp(account: Credentials & { nickname: string }): Promise<void> {
  await parse(await send('/users/signup', { method: 'POST', body: account }))
}

/** 서버에서 토큰을 폐기해야 쿠키도 지워진다. 실패하면 로그인 상태를 유지하고 예외를 던진다. */
export async function logout(): Promise<void> {
  await withTokenLock(async () => {
    const request = () => send('/users/logout', { method: 'POST' }, accessToken)
    let response = await request()
    if (response.status === 401 && (await requestNewToken())) response = await request()
    // 여전히 401이면 이미 끝난 로그인이다
    if (response.status !== 401) await parse(response)
  })
  update(null, 'signedOut')
  channel?.postMessage('signedOut')
}

/** 비밀번호를 바꾼다. 서버가 모든 기기의 로그인을 끊으므로 이 브라우저의 모든 탭도 로그아웃한다. */
export async function changePassword(body: { currentPassword: string; newPassword: string }): Promise<void> {
  await api<void>('/users/me/password', { method: 'PUT', body })
  update(null, 'signedOut')
  channel?.postMessage('signedOut')
}

/** 로그인이 필요한 API를 부른다. Access Token이 만료됐으면 재발급하고 한 번 더 요청한다. */
export async function api<T>(path: string, options?: RequestOptions): Promise<T> {
  const usedToken = accessToken
  let response = await send(path, options, usedToken)

  if (response.status === 401) {
    // 기다리는 동안 다른 요청이 이미 재발급했다면 그 토큰을 쓴다
    const alreadyRenewed = accessToken !== null && accessToken !== usedToken
    if (!alreadyRenewed && !(await refresh())) {
      throw new ApiError(401, 'UNAUTHORIZED', '로그인이 만료되었습니다. 다시 로그인해 주세요.')
    }
    response = await send(path, options, accessToken)
  }
  return parse<T>(response)
}
