import { Navigate, Outlet, Route, Routes } from 'react-router'
import { restore } from './auth/session'
import { useSessionStatus } from './auth/useSessionStatus'
import { Button } from './components/Button'
import { HomePage } from './pages/HomePage'
import { LoginPage } from './pages/LoginPage'
import { SignUpPage } from './pages/SignUpPage'

export function App() {
  const status = useSessionStatus()

  // 로그인 여부를 알기 전에 화면을 정하면 새로고침할 때 로그인 화면이 잠깐 보인다
  if (status === 'restoring') return <p className="notice" role="status">불러오는 중</p>
  if (status === 'unavailable') {
    return (
      <main className="notice">
        <p role="alert">서버에 연결하지 못했습니다.</p>
        <Button onClick={() => void restore()}>다시 시도</Button>
      </main>
    )
  }

  const signedIn = status === 'signedIn'
  return (
    <Routes>
      <Route element={signedIn ? <Outlet /> : <Navigate to="/login" replace />}>
        <Route index element={<HomePage />} />
      </Route>
      <Route element={signedIn ? <Navigate to="/" replace /> : <Outlet />}>
        <Route path="login" element={<LoginPage />} />
        <Route path="signup" element={<SignUpPage />} />
      </Route>
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  )
}
