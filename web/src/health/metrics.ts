export type MetricType = 'STEPS' | 'ACTIVE_MINUTES' | 'ACTIVE_CALORIES'

export const METRICS: Record<MetricType, { label: string; unit: string }> = {
  STEPS: { label: '걸음', unit: '보' },
  ACTIVE_MINUTES: { label: '활동 시간', unit: '분' },
  ACTIVE_CALORIES: { label: '칼로리', unit: 'kcal' },
}

export const formatNumber = (value: number) => value.toLocaleString('ko-KR')
