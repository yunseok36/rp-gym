import { Link, useNavigate } from 'react-router'
import { login, signUp } from '../auth/session'
import { AuthLayout } from '../components/AuthLayout'
import styles from '../components/AuthLayout.module.css'
import { Button } from '../components/Button'
import { Field } from '../components/Field'
import { useSubmit } from './useSubmit'

export function SignUpPage() {
  const navigate = useNavigate()
  const { onSubmit, pending, fields, formError } = useSubmit(async (form) => {
    const email = String(form.get('email'))
    const password = String(form.get('password'))
    await signUp({ email, password, nickname: String(form.get('nickname')) })
    try {
      await login({ email, password })
    } catch {
      // 가입은 끝났으므로 다시 가입하게 두지 않고 로그인 화면으로 보낸다
      navigate('/login', { replace: true, state: { signedUpEmail: email } })
    }
  })

  return (
    <AuthLayout title="회원가입">
      <form onSubmit={onSubmit} noValidate>
        <Field label="이메일" name="email" type="email" autoComplete="username" error={fields.email} />
        <Field label="비밀번호" name="password" type="password" autoComplete="new-password" hint="8자 이상" error={fields.password} />
        <Field label="닉네임" name="nickname" autoComplete="nickname" error={fields.nickname} />
        {formError && <p role="alert" className={styles.formError}>{formError}</p>}
        <Button type="submit" disabled={pending}>{pending ? '가입하는 중' : '가입하기'}</Button>
      </form>
      <p className={styles.switch}>
        이미 가입하셨나요? <Link to="/login">로그인</Link>
      </p>
    </AuthLayout>
  )
}
