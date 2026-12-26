import { useMutation, useQuery } from '@tanstack/react-query'
import { Link, useLocation } from 'react-router'
import { logout } from '../auth/session'
import { Button } from '../components/Button'
import { Page } from '../components/Page'
import { QueryView } from '../components/QueryView'
import {
  DEFAULT_GOAL, WORKOUT_TYPES, goalQuery, summaryQuery, workoutsQuery,
  type Goal, type Metric, type MetricType, type TodaySummary, type Workout,
} from '../health/health'
import styles from './TodayPage.module.css'

const METRICS: Record<MetricType, { label: string; unit: string }> = {
  STEPS: { label: '걸음', unit: '보' },
  ACTIVE_MINUTES: { label: '활동 시간', unit: '분' },
  ACTIVE_CALORIES: { label: '칼로리', unit: 'kcal' },
}
const number = new Intl.NumberFormat('ko-KR')
// "2026-12-26"은 UTC 자정으로 해석되므로 UTC로 표시해야 날짜가 밀리지 않는다
const day = new Intl.DateTimeFormat('ko-KR', { month: 'long', day: 'numeric', weekday: 'long', timeZone: 'UTC' })

export function TodayPage() {
  const summary = useQuery(summaryQuery)
  const workouts = useQuery(workoutsQuery)
  const goal = useQuery(goalQuery)
  const signOut = useMutation({ mutationFn: logout })
  const notice: string | undefined = useLocation().state?.notice

  return (
    <Page
      title={summary.data ? day.format(new Date(summary.data.activityDate)) : '오늘'}
      action={<Button variant="quiet" disabled={signOut.isPending} onClick={() => signOut.mutate()}>로그아웃</Button>}
    >
      {signOut.isError && <p role="alert">로그아웃하지 못했습니다. 다시 시도해 주세요.</p>}
      {notice && <p role="status" className={styles.notice}>{notice}</p>}
      {goal.data === null && summary.data && <GoalPrompt started={summary.data.metrics.length > 0} />}

      <section aria-label="오늘의 달성률">
        <QueryView query={summary}>
          {(data) => <Progress summary={data} goal={goal.data ?? DEFAULT_GOAL} />}
        </QueryView>
      </section>

      <section className={styles.workouts}>
        <h2>오늘 한 운동</h2>
        <QueryView query={workouts}>{(data) => <WorkoutList workouts={data} />}</QueryView>
        <Link to="/workouts/new" className={styles.add}>운동 입력</Link>
      </section>
    </Page>
  )
}

function GoalPrompt({ started }: { started: boolean }) {
  return (
    <aside className={styles.goal}>
      <p>
        {started
          ? '오늘은 기본 목표로 계산하고 있습니다. 지금 정한 목표는 내일부터 적용됩니다.'
          : '하루 목표를 정해 보세요. 첫 운동을 입력하면 오늘의 목표는 바꿀 수 없습니다.'}
      </p>
      <Link to="/goal">목표 정하기</Link>
    </aside>
  )
}

/** 오늘 기록이 없으면 서버가 지표를 주지 않으므로 목표만 0에서 시작하는 모습으로 보여 준다. */
function emptyMetrics(goal: Goal): Metric[] {
  const targets: [MetricType, number][] = [
    ['STEPS', goal.stepGoal], ['ACTIVE_MINUTES', goal.activeMinutesGoal], ['ACTIVE_CALORIES', goal.activeCaloriesGoal],
  ]
  return targets.map(([type, target]) => ({ type, target, achieved: 0, rate: 0, isAchieved: false }))
}

function Progress({ summary, goal }: { summary: TodaySummary; goal: Goal }) {
  const metrics = summary.metrics.length > 0 ? summary.metrics : emptyMetrics(goal)
  return (
    <>
      {summary.allGoalsAchieved && (
        <p className={styles.done}>
          {metrics.every((m) => m.isAchieved)
            ? '오늘 목표를 모두 달성했습니다.'
            : '오늘 목표를 모두 달성한 적이 있습니다. 운동을 바꿔 지금은 목표보다 적습니다.'}
        </p>
      )}
      <ul className={styles.metrics}>
        {metrics.map(({ type, target, achieved, rate }) => {
          const { label, unit } = METRICS[type]
          return (
            <li key={type} data-type={type}>
              <div className={styles.figures}>
                <span>{label}</span>
                <span><strong>{number.format(achieved)}</strong> / {number.format(target)}{unit}</span>
              </div>
              <div className={styles.bar} role="progressbar" aria-label={label} aria-valuenow={rate} aria-valuemin={0} aria-valuemax={100}>
                <div style={{ width: `${rate}%` }} />
              </div>
            </li>
          )
        })}
      </ul>
    </>
  )
}

function WorkoutList({ workouts }: { workouts: Workout[] }) {
  if (workouts.length === 0) return <p>아직 입력한 운동이 없습니다.</p>
  return (
    <ul className={styles.list}>
      {workouts.map((w) => (
        <li key={w.workoutId}>
          <Link to={`/workouts/${w.workoutId}`} aria-label={`${WORKOUT_TYPES[w.type]} ${w.activeMinutes}분 수정`}>
            <strong>{WORKOUT_TYPES[w.type]}</strong>
            <span>
              {[`${w.activeMinutes}분`, w.steps > 0 && `${number.format(w.steps)}보`, w.activeCalories > 0 && `${number.format(w.activeCalories)}kcal`]
                .filter(Boolean).join(', ')}
            </span>
          </Link>
        </li>
      ))}
    </ul>
  )
}
