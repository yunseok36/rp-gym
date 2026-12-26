import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useNavigate } from 'react-router'
import { ApiError } from '../api/ApiError'
import formStyles from '../components/AuthLayout.module.css'
import { Button } from '../components/Button'
import { Field } from '../components/Field'
import { Page } from '../components/Page'
import { QueryView } from '../components/QueryView'
import { DEFAULT_GOAL, goalQuery, registerGoal, summaryQuery, updateGoal, type Goal } from '../health/health'
import { readNumbers } from './numbers'
import { useSubmit } from './useSubmit'

/** 목표가 없으면 등록하고 오늘 화면으로, 있으면 수정하고 내 정보 화면으로 간다. */
export function GoalPage() {
  const goal = useQuery(goalQuery)
  return (
    <Page title="하루 목표" backTo={goal.data ? '/account' : '/'}>
      <QueryView query={goal}>{(data) => <GoalForm goal={data} />}</QueryView>
    </Page>
  )
}

function GoalForm({ goal }: { goal: Goal | null }) {
  const navigate = useNavigate()
  const client = useQueryClient()
  // 오늘의 목표는 첫 운동을 입력할 때 고정된다
  const started = (useQuery(summaryQuery).data?.metrics.length ?? 0) > 0
  const values = goal ?? DEFAULT_GOAL

  const { onSubmit, pending, fields, formError } = useSubmit(async (form) => {
    const input = readNumbers(form, ['stepGoal', 'activeMinutesGoal', 'activeCaloriesGoal'])
    let notice = started ? '목표를 저장했습니다. 내일부터 적용됩니다.' : '목표를 저장했습니다.'
    try {
      await (goal ? updateGoal(input) : registerGoal(input))
    } catch (e) {
      // 이미 등록했다면(다른 탭, 응답을 못 받은 뒤 재시도) 등록된 목표를 보여 준다
      if (!(e instanceof ApiError && e.code === 'DAILY_GOAL_ALREADY_EXISTS')) throw e
      notice = e.message
    }
    navigate(goal ? '/account' : '/', { replace: true, state: { notice } })
    void client.invalidateQueries({ queryKey: goalQuery.queryKey })
  })

  return (
    <form onSubmit={onSubmit} noValidate>
      {started && <p style={{ margin: 0 }}>오늘은 이미 운동을 입력해서, 바꾼 목표는 내일부터 적용됩니다.</p>}
      <Field label="걸음 (보)" name="stepGoal" inputMode="numeric" autoComplete="off" defaultValue={values.stepGoal} error={fields.stepGoal} />
      <Field label="활동 시간 (분)" name="activeMinutesGoal" inputMode="numeric" autoComplete="off" defaultValue={values.activeMinutesGoal} error={fields.activeMinutesGoal} />
      <Field label="칼로리 (kcal)" name="activeCaloriesGoal" inputMode="numeric" autoComplete="off" defaultValue={values.activeCaloriesGoal} error={fields.activeCaloriesGoal} />
      {formError && <p role="alert" className={formStyles.formError}>{formError}</p>}
      <Button type="submit" disabled={pending}>{pending ? '저장하는 중' : '저장'}</Button>
    </form>
  )
}
