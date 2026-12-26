import { useLocation } from 'react-router'
import styles from './Page.module.css'

/** 앞 화면이 넘긴 안내. navigate('/', { state: { notice } })로 넘긴다. */
export function Notice() {
  const notice: string | undefined = useLocation().state?.notice
  return notice ? <p role="status" className={styles.notice}>{notice}</p> : null
}
