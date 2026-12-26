import { useMutation, useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { ApiError } from '../api/ApiError'
import formStyles from '../components/AuthLayout.module.css'
import { Button } from '../components/Button'
import { Field } from '../components/Field'
import { Page } from '../components/Page'
import { QueryView } from '../components/QueryView'
import {
  WORKOUT_TYPES, addWorkout, deleteWorkout, updateWorkout, useRefreshAfterWorkout, workoutsQuery,
  type Workout, type WorkoutType, type WorkoutValues,
} from '../health/health'
import { newId } from '../health/uuid'
import { readNumbers } from './numbers'
import { useSubmit } from './useSubmit'
import styles from './WorkoutPage.module.css'

export function NewWorkoutPage() {
  // 화면을 열 때 한 번만 만든다. 저장을 다시 눌러도 같은 ID라 두 번 저장되지 않는다
  const [workoutId] = useState(newId)
  return (
    <Page title="운동 입력">
      <WorkoutForm save={(values) => addWorkout(workoutId, values)} />
    </Page>
  )
}

export function EditWorkoutPage() {
  const { workoutId } = useParams()
  const workouts = useQuery(workoutsQuery)
  return (
    <Page title="운동 수정">
      <QueryView query={workouts}>
        {(data) => {
          const workout = data.find((w) => w.workoutId === workoutId)
          if (!workout) return <p>오늘 입력한 운동 중에 없습니다. <Link to="/">오늘 화면으로</Link></p>
          return (
            <>
              <WorkoutForm workout={workout} save={(values) => updateWorkout(workout.workoutId, values)} />
              <DeleteWorkout workoutId={workout.workoutId} />
            </>
          )
        }}
      </QueryView>
    </Page>
  )
}

/** 날짜가 지났거나 이미 지워져, 다시 시도해도 소용없는 경우 */
const isGone = (e: unknown): e is ApiError =>
  e instanceof ApiError && (e.code === 'WORKOUT_CLOSED' || e.code === 'WORKOUT_NOT_FOUND')

/** 바꾼 뒤 새 값을 불러오고 오늘 화면으로 간다. 이미 바꿀 수 없는 운동이면 이유를 오늘 화면에서 보여 준다. */
function useChange() {
  const navigate = useNavigate()
  const refresh = useRefreshAfterWorkout()
  return async (change: () => Promise<unknown>) => {
    let notice: string | undefined
    try {
      await change()
    } catch (e) {
      if (!isGone(e)) throw e
      notice = e.message
    }
    navigate('/', { replace: true, state: { notice } })
    void refresh()
  }
}

function WorkoutForm({ workout, save }: { workout?: Workout; save: (values: WorkoutValues) => Promise<unknown> }) {
  const change = useChange()
  const { onSubmit, pending, fields, formError } = useSubmit((form) => {
    const { activeMinutes, steps, activeCalories } = readNumbers(form, ['activeMinutes', 'steps', 'activeCalories'])
    const type = form.get('type') as WorkoutType | null
    return change(() => save({ type, activeMinutes, steps: steps ?? 0, activeCalories: activeCalories ?? 0 }))
  })

  return (
    <form onSubmit={onSubmit} noValidate>
      <fieldset className={styles.types} aria-describedby={fields.type ? 'type-error' : undefined}>
        <legend>종류</legend>
        <div>
          {Object.entries(WORKOUT_TYPES).map(([value, label]) => (
            <label key={value}>
              <input type="radio" name="type" value={value} defaultChecked={workout?.type === value} />
              <span>{label}</span>
            </label>
          ))}
        </div>
        {fields.type && <p id="type-error">{fields.type}</p>}
      </fieldset>
      <Field label="시간 (분)" name="activeMinutes" inputMode="numeric" autoComplete="off" defaultValue={workout?.activeMinutes} error={fields.activeMinutes} />
      <Field label="걸음 (선택)" name="steps" inputMode="numeric" autoComplete="off" defaultValue={workout?.steps || ''} error={fields.steps} />
      <Field label="칼로리 (선택)" name="activeCalories" inputMode="numeric" autoComplete="off" defaultValue={workout?.activeCalories || ''} error={fields.activeCalories} />
      {formError && <p role="alert" className={formStyles.formError}>{formError}</p>}
      <Button type="submit" disabled={pending}>{pending ? '저장하는 중' : '저장'}</Button>
    </form>
  )
}

function DeleteWorkout({ workoutId }: { workoutId: string }) {
  const [asking, setAsking] = useState(false)
  const change = useChange()
  const remove = useMutation({ mutationFn: () => change(() => deleteWorkout(workoutId)) })

  if (!asking) {
    return <div className={styles.delete}><Button variant="quiet" onClick={() => setAsking(true)}>운동 삭제</Button></div>
  }
  return (
    <div className={styles.delete} role="group" aria-label="운동 삭제 확인">
      <p>이 운동을 삭제할까요? 되돌릴 수 없습니다.</p>
      {remove.isError && <p role="alert">{remove.error.message}</p>}
      <Button disabled={remove.isPending} onClick={() => remove.mutate()}>{remove.isPending ? '삭제하는 중' : '삭제'}</Button>
      <Button variant="quiet" disabled={remove.isPending} onClick={() => setAsking(false)}>그대로 두기</Button>
    </div>
  )
}
