import type { ReactNode } from 'react'
import { Link } from 'react-router'
import styles from './Page.module.css'

/** 로그인한 뒤의 화면 틀. action은 오른쪽 위에 놓고, 넘기지 않으면 backTo로 돌아가는 링크를 둔다. */
export function Page({ title, action, backTo = '/', children }: { title: string; action?: ReactNode; backTo?: string; children: ReactNode }) {
  return (
    <>
      <header className={styles.header}>
        <h1>{title}</h1>
        {action === undefined ? <Link to={backTo}>취소</Link> : action}
      </header>
      <main className={styles.content}>{children}</main>
    </>
  )
}
