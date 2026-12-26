import type { ReactNode } from 'react'
import styles from './AuthLayout.module.css'
import { Barbell } from './Barbell'

export function AuthLayout({ title, children }: { title: string; children: ReactNode }) {
  return (
    <div className={styles.page}>
      <header className={styles.banner}>
        <p>RP-GYM</p>
        <Barbell />
      </header>
      <main className={styles.content}>
        <h1>{title}</h1>
        {children}
      </main>
    </div>
  )
}
