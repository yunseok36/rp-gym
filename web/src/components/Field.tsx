import { useId, type ComponentProps } from 'react'
import styles from './Field.module.css'

interface Props extends ComponentProps<'input'> {
  label: string
  hint?: string
  error?: string
}

export function Field({ label, hint, error, ...input }: Props) {
  const id = useId()
  const note = error ?? hint
  return (
    <div className={styles.field}>
      <label htmlFor={id}>{label}</label>
      <input {...input} id={id} aria-invalid={error ? true : undefined} aria-describedby={note ? `${id}-note` : undefined} />
      {note && <p id={`${id}-note`} className={error ? styles.error : styles.hint}>{note}</p>}
    </div>
  )
}
