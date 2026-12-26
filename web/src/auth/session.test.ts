import { beforeEach, describe, expect, it, vi } from 'vitest'

type Reply = Response | Promise<Response>
const json = (status: number, body: unknown = {}) => new Response(JSON.stringify(body), { status })
const token = (accessToken: string) => json(200, { accessToken })

let session: typeof import('./session')
let fetchMock: ReturnType<typeof vi.fn<(url: string, init: RequestInit) => Reply>>
const calls = (path: string) => fetchMock.mock.calls.filter(([url]) => url === `/api/v1${path}`)
const bearer = (init: RequestInit) => new Headers(init.headers).get('Authorization')

function server(handler: (path: string, auth: string | null) => Reply) {
  fetchMock.mockImplementation((url, init) => handler(url.replace('/api/v1', ''), bearer(init)))
}

beforeEach(async () => {
  // 토큰이 모듈 안에 있으므로 테스트마다 새로 불러온다
  vi.resetModules()
  fetchMock = vi.fn()
  vi.stubGlobal('fetch', fetchMock)
  session = await import('./session')
})

async function signIn(accessToken: string) {
  server(() => token(accessToken))
  await session.login({ email: 'a@example.com', password: 'password' })
}

describe('앱을 열 때', () => {
  it('쿠키가 유효하면 로그인을 이어 간다', async () => {
    server(() => token('new'))
    await session.restore()
    expect(session.getStatus()).toBe('signedIn')
    // 재발급 도중에 새로고침해도 새 쿠키를 받아야 한다
    expect(calls('/users/refresh')[0]?.[1].keepalive).toBe(true)
  })

  it.each([401, 403])('재발급이 %i이면 로그아웃 상태다', async (status) => {
    server(() => json(status))
    await session.restore()
    expect(session.getStatus()).toBe('signedOut')
  })

  it.each([
    ['연결 실패', () => Promise.reject(new TypeError())],
    ['서버 오류', () => json(503)],
  ])('%s이면 로그아웃시키지 않는다', async (_, reply) => {
    server(reply)
    await session.restore()
    expect(session.getStatus()).toBe('unavailable')
  })
})

describe('API 호출', () => {
  it('토큰이 만료되면 재발급하고 같은 요청을 다시 보낸다', async () => {
    await signIn('old')
    server((path, auth) => {
      if (path === '/users/refresh') return token('new')
      return auth === 'Bearer new' ? json(200, { ok: true }) : json(401)
    })
    await expect(session.api('/x', { method: 'POST', body: { a: 1 } })).resolves.toEqual({ ok: true })
    expect(calls('/x').map(([, init]) => init.body)).toEqual(['{"a":1}', '{"a":1}'])
  })

  it('여러 요청이 함께 401을 받아도 재발급은 한 번이다', async () => {
    await signIn('old')
    server((path, auth) => {
      if (path === '/users/refresh') return token('new')
      return auth === 'Bearer new' ? json(200) : json(401)
    })
    await Promise.all([session.api('/a'), session.api('/b'), session.api('/c')])
    expect(calls('/users/refresh')).toHaveLength(1)
  })

  it('재발급이 끝난 뒤 늦게 온 401은 다시 재발급하지 않는다', async () => {
    await signIn('old')
    let replyLate!: (response: Response) => void
    const late = new Promise<Response>((resolve) => { replyLate = resolve })
    server((path, auth) => {
      if (path === '/users/refresh') return token('new')
      if (auth === 'Bearer new') return json(200)
      return path === '/late' ? late : json(401)
    })
    const lateCall = session.api('/late')
    await session.api('/fast')
    replyLate(json(401))
    await lateCall
    expect(calls('/users/refresh')).toHaveLength(1)
  })

  it('재발급도 401이면 로그아웃 상태가 되고 한 번만 시도한다', async () => {
    await signIn('old')
    server(() => json(401))
    await expect(session.api('/x')).rejects.toMatchObject({ status: 401 })
    expect(session.getStatus()).toBe('signedOut')
    expect(calls('/x')).toHaveLength(1)
  })

  it('재발급 중 서버 오류가 나도 로그아웃시키지 않는다', async () => {
    await signIn('old')
    server((path) => json(path === '/users/refresh' ? 503 : 401))
    await expect(session.api('/x')).rejects.toMatchObject({ status: 503 })
    expect(session.getStatus()).toBe('signedIn')
  })
})

describe('로그아웃', () => {
  it('토큰이 만료됐으면 재발급한 뒤 로그아웃한다', async () => {
    await signIn('old')
    server((path, auth) => {
      if (path === '/users/refresh') return token('new')
      return auth === 'Bearer new' ? new Response(null, { status: 204 }) : json(401)
    })
    await session.logout()
    expect(session.getStatus()).toBe('signedOut')
    expect(calls('/users/logout')).toHaveLength(2)
  })

  it('서버가 실패하면 쿠키가 남으므로 로그인 상태를 유지한다', async () => {
    await signIn('old')
    server(() => json(500))
    await expect(session.logout()).rejects.toMatchObject({ status: 500 })
    expect(session.getStatus()).toBe('signedIn')
  })
})
