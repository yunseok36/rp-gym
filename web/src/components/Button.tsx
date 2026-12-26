import type { ComponentProps } from 'react'
import styles from './Button.module.css'

interface Props extends ComponentProps<'button'> {
  variant?: 'primary' | 'quiet'
}

export function Button({ variant = 'primary', type = 'button', ...props }: Props) {
  return <button {...props} type={type} className={`${styles.button} ${styles[variant]}`} />
}
