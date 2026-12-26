import { queryOptions } from '@tanstack/react-query'
import { api } from '../auth/session'

export interface Account {
  email: string
  nickname: string
  /** 연결하지 않았으면 null */
  slackId: string | null
}

export const accountQuery = queryOptions({
  queryKey: ['account'],
  queryFn: () => api<Account>('/users/me'),
})

/** slackId를 빈 값으로 보내면 연결을 끊는다. */
export const updateAccount = (values: { nickname: string; slackId: string }) =>
  api<unknown>('/users/me', { method: 'PATCH', body: values })
