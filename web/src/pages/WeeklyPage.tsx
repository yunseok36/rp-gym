import { useQuery } from '@tanstack/react-query'
import { Page } from '../components/Page'
import { QueryView } from '../components/QueryView'
import { weeklyQuery, type DailySummary } from '../health/health'
import { METRICS } from '../health/metrics'
import styles from './WeeklyPage.module.css'

// "2026-12-26"은 UTC 자정으로 해석되므로 UTC로 표시해야 날짜가 밀리지 않는다
const day = new Intl.DateTimeFormat('ko-KR', { day: 'numeric', weekday: 'short', timeZone: 'UTC' })

export function WeeklyPage() {
  const weekly = useQuery(weeklyQuery)
  return (
    <Page title="주간" action={null}>
      <QueryView query={weekly}>
        {({ achievedDays, days, to }) => (
          <>
            <p className={styles.headline}>최근 7일 중 <strong>{achievedDays}일</strong> 달성했습니다.</p>
            <ul className={styles.days}>
              {days.toReversed().map((d) => <Day key={d.activityDate} summary={d} isToday={d.activityDate === to} />)}
            </ul>
          </>
        )}
      </QueryView>
    </Page>
  )
}

function statusOf({ allGoalsAchieved, metrics }: DailySummary, isToday: boolean) {
  if (allGoalsAchieved) return '달성'
  if (metrics.length === 0) return '기록 없음'
  return isToday ? '진행 중' : '미달성'
}

function Day({ summary, isToday }: { summary: DailySummary; isToday: boolean }) {
  const date = day.format(new Date(summary.activityDate))
  return (
    <li aria-label={date} data-achieved={summary.allGoalsAchieved || undefined}>
      <div className={styles.date}>
        <strong>{isToday ? '오늘' : date}</strong>
        <span>{statusOf(summary, isToday)}</span>
      </div>
      <div className={styles.metrics}>
        {summary.metrics.map(({ type, rate }) => (
          <div key={type} data-metric={type}>
            <span>{METRICS[type].label}</span>
            <div className={styles.bar} role="progressbar" aria-label={METRICS[type].label} aria-valuenow={rate} aria-valuemin={0} aria-valuemax={100}>
              <div style={{ width: `${rate}%` }} />
            </div>
            <span>{rate}%</span>
          </div>
        ))}
      </div>
    </li>
  )
}
