import { ApiError } from './ApiError'

export interface RequestOptions {
  method?: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE'
  body?: unknown
  /** 페이지가 닫히거나 새로고침돼도 브라우저가 응답까지 처리한다 */
  keepalive?: boolean
}

/** 토큰을 붙여 한 번 요청한다. 오류 응답도 그대로 돌려준다. */
export async function send(
  path: string,
  { method = 'GET', body, keepalive }: RequestOptions = {},
  accessToken: string | null = null,
): Promise<Response> {
  const headers = new Headers()
  if (accessToken) headers.set('Authorization', `Bearer ${accessToken}`)
  if (body !== undefined) headers.set('Content-Type', 'application/json')

  try {
    return await fetch(`/api/v1${path}`, {
      method,
      headers,
      keepalive,
      body: body === undefined ? undefined : JSON.stringify(body),
    })
  } catch {
    throw ApiError.network()
  }
}

export async function parse<T>(response: Response): Promise<T> {
  if (!response.ok) throw await ApiError.from(response)
  if (response.status === 204) return undefined as T
  return response.json()
}
