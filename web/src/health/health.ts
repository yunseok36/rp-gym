import { queryOptions, useQueryClient } from '@tanstack/react-query'
import { ApiError } from '../api/ApiError'
import { api } from '../auth/session'
import { watchGame } from '../game/game'
import type { MetricType } from './metrics'

export interface Metric {
  type: MetricType
  target: number
  achieved: number
  rate: number
  isAchieved: boolean
}

/** 하루의 달성률. 오늘과 주간 응답의 하루가 같은 모양이다 */
export interface DailySummary {
  activityDate: string
  /** 그날 한 번이라도 모두 달성했으면 true. 이후 운동을 줄이거나 지워도 유지된다 */
  allGoalsAchieved: boolean
  /** 그날 기록이 없으면 빈 배열 */
  metrics: Metric[]
}

export interface Goal {
  stepGoal: number
  activeMinutesGoal: number
  activeCaloriesGoal: number
}

/** 목표를 등록하지 않았을 때 서버가 쓰는 값(user-service의 DailyHealthGoal)과 같다 */
export const DEFAULT_GOAL: Goal = { stepGoal: 5000, activeMinutesGoal: 60, activeCaloriesGoal: 300 }

export const WORKOUT_TYPES = {
  WALKING: '걷기',
  RUNNING: '달리기',
  CYCLING: '자전거',
  STRENGTH: '근력 운동',
  OTHER: '기타',
} as const
export type WorkoutType = keyof typeof WORKOUT_TYPES

export interface WorkoutValues {
  type: WorkoutType | null
  activeMinutes: number | null
  steps: number
  activeCalories: number
}

export interface Workout extends WorkoutValues {
  workoutId: string
  type: WorkoutType
  activeMinutes: number
}

const WORKOUTS = '/health-activities/workouts'

export const summaryQuery = queryOptions({
  queryKey: ['today', 'summary'],
  queryFn: () => api<DailySummary>('/health-summary/today'),
})

/** 오늘을 포함한 최근 7일. days는 오래된 날부터 항상 7개다 */
export const weeklyQuery = queryOptions({
  queryKey: ['weekly'],
  queryFn: () => api<{ to: string; achievedDays: number; days: DailySummary[] }>('/health-summary/weekly'),
})

export const workoutsQuery = queryOptions({
  queryKey: ['today', 'workouts'],
  queryFn: async () => (await api<{ workouts: Workout[] }>(`${WORKOUTS}/today`)).workouts,
})

/** 등록한 목표. 아직 없으면 null */
export const goalQuery = queryOptions({
  queryKey: ['goal'],
  queryFn: async () => {
    try {
      return await api<Goal>('/daily-goals/me')
    } catch (e) {
      if (e instanceof ApiError && e.code === 'DAILY_GOAL_NOT_FOUND') return null
      throw e
    }
  },
})

/** 운동이 바뀌면 달성률과 운동 목록을 다시 불러오고, 퀘스트가 바뀌는지 잠시 지켜본다. */
export function useRefreshAfterWorkout() {
  const client = useQueryClient()
  return () => Promise.all([
    client.invalidateQueries({ queryKey: ['today'] }),
    client.invalidateQueries({ queryKey: weeklyQuery.queryKey }),
    watchGame(client),
  ])
}

export const updateWorkout = (workoutId: string, values: WorkoutValues) =>
  api<Workout>(`${WORKOUTS}/${workoutId}`, { method: 'PUT', body: values })

export async function addWorkout(workoutId: string, values: WorkoutValues): Promise<void> {
  const saved = await api<Workout>(WORKOUTS, { method: 'POST', body: { workoutId, ...values } })
  // 저장됐지만 응답을 못 받은 뒤 값을 고쳐 다시 보내면, 서버는 먼저 저장한 운동을 돌려준다. 그때는 고친 값으로 바꾼다
  const changed = (Object.keys(values) as (keyof WorkoutValues)[]).some((key) => saved[key] !== values[key])
  if (changed) await updateWorkout(workoutId, values)
}

export async function deleteWorkout(workoutId: string): Promise<void> {
  try {
    await api(`${WORKOUTS}/${workoutId}`, { method: 'DELETE' })
  } catch (e) {
    // 이미 지워졌다면 원하던 결과다
    if (!(e instanceof ApiError && e.code === 'WORKOUT_NOT_FOUND')) throw e
  }
}

type GoalInput = Record<keyof Goal, number | null>
export const registerGoal = (goal: GoalInput) => api<Goal>('/daily-goals/me', { method: 'POST', body: goal })
export const updateGoal = (goal: GoalInput) => api<Goal>('/daily-goals/me', { method: 'PUT', body: goal })
