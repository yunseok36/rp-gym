import type { ReactNode } from 'react'
import { Link } from 'react-router'
import styles from './Page.module.css'

/** 로그인한 뒤의 화면 틀. action은 오른쪽 위에 놓고, 없으면 오늘 화면으로 돌아가는 링크를 둔다. */
export function Page({ title, action, children }: { title: string; action?: ReactNode; children: ReactNode }) {
  return (
    <>
      <header className={styles.header}>
        <h1>{title}</h1>
        {action ?? <Link to="/">취소</Link>}
      </header>
      <main className={styles.content}>{children}</main>
    </>
  )
}
