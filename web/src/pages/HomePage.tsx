import { useMutation, useQuery } from '@tanstack/react-query'
import { api, logout } from '../auth/session'
import { Button } from '../components/Button'
import styles from './HomePage.module.css'

interface MyAccount {
  nickname: string
}

export function HomePage() {
  const me = useQuery({ queryKey: ['me'], queryFn: () => api<MyAccount>('/users/me') })
  const signOut = useMutation({ mutationFn: logout })

  return (
    <>
      <header className={styles.header}>
        <span>RP-GYM</span>
        <Button variant="quiet" disabled={signOut.isPending} onClick={() => signOut.mutate()}>로그아웃</Button>
      </header>
      <main className={styles.content}>
        {signOut.isError && <p role="alert">로그아웃하지 못했습니다. 다시 시도해 주세요.</p>}
        {me.isPending && <p role="status">불러오는 중</p>}
        {me.isError && (
          <>
            <p role="alert">{me.error.message}</p>
            <Button onClick={() => void me.refetch()}>다시 시도</Button>
          </>
        )}
        {me.data && (
          <>
            <h1>{me.data.nickname}님, 반갑습니다</h1>
            <p>오늘의 운동과 퀘스트 화면을 준비하고 있습니다.</p>
          </>
        )}
      </main>
    </>
  )
}
