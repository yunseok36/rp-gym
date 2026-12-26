import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { Link } from 'react-router'
import { accountQuery, updateAccount, type Account } from '../account/account'
import { ApiError } from '../api/ApiError'
import { logout } from '../auth/session'
import formStyles from '../components/AuthLayout.module.css'
import { Button } from '../components/Button'
import { Field } from '../components/Field'
import { Notice } from '../components/Notice'
import { Page } from '../components/Page'
import { QueryView } from '../components/QueryView'
import { DEFAULT_GOAL, goalQuery, type Goal } from '../health/health'
import { formatNumber } from '../health/metrics'
import styles from './AccountPage.module.css'
import { useSubmit } from './useSubmit'

export function AccountPage() {
  const account = useQuery(accountQuery)
  const goal = useQuery(goalQuery)
  const signOut = useMutation({ mutationFn: logout })

  return (
    <Page title="내 정보" action={null}>
      <Notice />
      <section className={styles.section}>
        <h2>하루 목표</h2>
        <QueryView query={goal}>{(data) => <GoalSummary goal={data} />}</QueryView>
      </section>
      <section className={styles.section}>
        <h2>프로필</h2>
        <QueryView query={account}>{(data) => <ProfileForm account={data} />}</QueryView>
      </section>
      <section className={styles.logout}>
        {signOut.isError && <p role="alert">로그아웃하지 못했습니다. 다시 시도해 주세요.</p>}
        <Button variant="quiet" disabled={signOut.isPending} onClick={() => signOut.mutate()}>로그아웃</Button>
      </section>
    </Page>
  )
}

function GoalSummary({ goal }: { goal: Goal | null }) {
  const g = goal ?? DEFAULT_GOAL
  return (
    <div className={styles.goal}>
      <p>
        {formatNumber(g.stepGoal)}보, {g.activeMinutesGoal}분, {formatNumber(g.activeCaloriesGoal)}kcal
        {!goal && ' (기본값)'}
      </p>
      <Link to="/goal">{goal ? '목표 수정' : '목표 정하기'}</Link>
    </div>
  )
}

function ProfileForm({ account }: { account: Account }) {
  const client = useQueryClient()
  const [saved, setSaved] = useState(false)
  const { onSubmit, pending, fields, formError } = useSubmit(async (form) => {
    setSaved(false)
    const nickname = String(form.get('nickname')).trim()
    // 서버의 수정 API는 빈 닉네임을 거절하지 않으므로 화면에서 막는다
    if (!nickname) throw new ApiError(400, 'INVALID_INPUT', '입력값을 확인해 주세요.', { nickname: '닉네임을 입력해주세요.' })
    await updateAccount({ nickname, slackId: String(form.get('slackId')).trim() })
    setSaved(true)
    void client.invalidateQueries({ queryKey: accountQuery.queryKey })
  })

  return (
    <form onSubmit={onSubmit} noValidate>
      <p className={styles.email}>{account.email}</p>
      <Field label="닉네임" name="nickname" autoComplete="nickname" defaultValue={account.nickname} error={fields.nickname} />
      <Field label="Slack ID (선택)" name="slackId" autoComplete="off" autoCapitalize="none" defaultValue={account.slackId ?? ''}
        hint="연결하면 퀘스트 제안을 Slack으로도 받습니다. 비우고 저장하면 연결을 끊습니다." error={fields.slackId} />
      {formError && <p role="alert" className={formStyles.formError}>{formError}</p>}
      {saved && <p role="status" className={styles.saved}>저장했습니다.</p>}
      <Button type="submit" disabled={pending}>{pending ? '저장하는 중' : '저장'}</Button>
    </form>
  )
}
