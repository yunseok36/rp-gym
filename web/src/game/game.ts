import { queryOptions, type QueryClient } from '@tanstack/react-query'
import { api } from '../auth/session'
import type { MetricType } from '../health/metrics'

export interface Character {
  level: number
  tier: keyof typeof TIERS
  currentLevelXp: number
  xpForNextLevel: number
  progressPercent: number
}

export interface Quest {
  questId: string
  title: string
  metric: MetricType
  targetValue: number
  currentValue: number
  rewardXp: number
  expiredAt: string
}

export interface Suggestion {
  suggestionId: string
  title: string
  expiresAt: string
}

export const TIERS = {
  BRONZE: '브론즈',
  SILVER: '실버',
  GOLD: '골드',
  PLATINUM: '플래티넘',
  DIAMOND: '다이아몬드',
} as const

const SUGGESTIONS = '/games/quest-suggestions'
const WATCH_MS = 30_000
const POLL_MS = 3_000

// 운동을 저장하면 제안, 진행도, XP는 Kafka를 거쳐 조금 뒤에 바뀐다. 그동안만 주기적으로 다시 불러온다
let watchUntil = 0
const refetchInterval = () => (Date.now() < watchUntil ? POLL_MS : false)

export function watchGame(client: QueryClient) {
  watchUntil = Date.now() + WATCH_MS
  // 지금 한 번 불러오면 그 뒤로 refetchInterval이 다시 계산된다
  return refreshGame(client)
}

/** 이미 보낸 조회는 취소하고 다시 보낸다. 그래서 수락 전에 보낸 조회가 늦게 와도 새 퀘스트를 덮지 않는다. */
export const refreshGame = (client: QueryClient) => client.invalidateQueries({ queryKey: ['game'] })

export const characterQuery = queryOptions({
  queryKey: ['game', 'character'],
  queryFn: () => api<Character>('/games/characters/me'),
  refetchInterval,
})

/** 진행 중인 퀘스트. 없으면(204) null */
export const activeQuestQuery = queryOptions({
  queryKey: ['game', 'activeQuest'],
  queryFn: async () => (await api<Quest | undefined>('/games/quests/me/active')) ?? null,
  refetchInterval,
})

export const suggestionsQuery = queryOptions({
  queryKey: ['game', 'suggestions'],
  queryFn: async () => (await api<{ suggestions: Suggestion[] }>(SUGGESTIONS)).suggestions,
  refetchInterval,
})

export async function acceptSuggestion(client: QueryClient, suggestionId: string): Promise<void> {
  const quest = await api<Quest>(`${SUGGESTIONS}/${suggestionId}/accept`, { method: 'POST' })
  client.setQueryData(activeQuestQuery.queryKey, quest)
}

export const rejectSuggestion = (suggestionId: string) =>
  api<void>(`${SUGGESTIONS}/${suggestionId}/reject`, { method: 'POST' })

/** 진행 중이던 퀘스트가 마감 전에 사라지는 경우는 완료뿐이다. */
export const isCompleted = (before: Quest | null | undefined, now: Quest | null | undefined) =>
  !!before && now !== undefined && now?.questId !== before.questId && Date.now() < Date.parse(before.expiredAt)

const clock = new Intl.DateTimeFormat('ko-KR', { hour: 'numeric', minute: '2-digit', timeZone: 'Asia/Seoul' })
export const formatDeadline = (instant: string) => clock.format(new Date(instant))
