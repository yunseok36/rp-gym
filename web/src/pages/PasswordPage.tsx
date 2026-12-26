import { useNavigate } from 'react-router'
import { ApiError } from '../api/ApiError'
import { changePassword } from '../auth/session'
import formStyles from '../components/AuthLayout.module.css'
import { Button } from '../components/Button'
import { Field } from '../components/Field'
import { Page } from '../components/Page'
import { useSubmit } from './useSubmit'

const fieldError = (field: string, message: string) => new ApiError(400, 'INVALID_INPUT', message, { [field]: message })

export function PasswordPage() {
  const navigate = useNavigate()
  const { onSubmit, pending, fields, formError } = useSubmit(async (form) => {
    const newPassword = String(form.get('newPassword'))
    // 비밀번호 찾기가 없으므로, 잘못 입력해 로그인하지 못하는 일을 막는다
    if (newPassword !== form.get('confirmPassword')) throw fieldError('confirmPassword', '새 비밀번호와 다릅니다.')
    try {
      await changePassword({ currentPassword: String(form.get('currentPassword')), newPassword })
    } catch (e) {
      if (e instanceof ApiError && e.code === 'CURRENT_PASSWORD_MISMATCH') throw fieldError('currentPassword', e.message)
      throw e
    }
    navigate('/login', { replace: true, state: { notice: '비밀번호를 바꾸고 모든 기기에서 로그아웃했습니다. 새 비밀번호로 로그인해 주세요.' } })
  })

  return (
    <Page title="비밀번호 변경" backTo="/account">
      <form onSubmit={onSubmit} noValidate>
        <Field label="현재 비밀번호" name="currentPassword" type="password" autoComplete="current-password" error={fields.currentPassword} />
        <Field label="새 비밀번호" name="newPassword" type="password" autoComplete="new-password" hint="8자 이상" error={fields.newPassword} />
        <Field label="새 비밀번호 확인" name="confirmPassword" type="password" autoComplete="new-password" error={fields.confirmPassword} />
        <p style={{ margin: 0 }}>바꾸면 모든 기기에서 로그아웃됩니다.</p>
        {formError && <p role="alert" className={formStyles.formError}>{formError}</p>}
        <Button type="submit" disabled={pending}>{pending ? '바꾸는 중' : '비밀번호 변경'}</Button>
      </form>
    </Page>
  )
}
