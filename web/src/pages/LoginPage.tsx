import { Link, useLocation } from 'react-router'
import { login } from '../auth/session'
import { AuthLayout } from '../components/AuthLayout'
import styles from '../components/AuthLayout.module.css'
import { Button } from '../components/Button'
import { Field } from '../components/Field'
import { Notice } from '../components/Notice'
import { useSubmit } from './useSubmit'

export function LoginPage() {
  // 가입은 됐는데 이어서 로그인하지 못했을 때 가입 화면이 넘겨준다
  const signedUpEmail: string | undefined = useLocation().state?.signedUpEmail
  const { onSubmit, pending, fields, formError } = useSubmit((form) =>
    login({ email: String(form.get('email')), password: String(form.get('password')) }),
  )

  return (
    <AuthLayout title="로그인">
      <Notice />
      <form onSubmit={onSubmit} noValidate>
        {signedUpEmail && <p role="status" style={{ margin: 0 }}>가입했습니다. 로그인해 주세요.</p>}
        <Field label="이메일" name="email" type="email" autoComplete="username" defaultValue={signedUpEmail} error={fields.email} />
        <Field label="비밀번호" name="password" type="password" autoComplete="current-password" error={fields.password} />
        {formError && <p role="alert" className={styles.formError}>{formError}</p>}
        <Button type="submit" disabled={pending}>{pending ? '로그인하는 중' : '로그인'}</Button>
      </form>
      <p className={styles.switch}>
        처음이신가요? <Link to="/signup">회원가입</Link>
      </p>
    </AuthLayout>
  )
}
