import { useState, type FormEvent } from 'react'
import { ApiError } from '../api/ApiError'

/** 폼을 보내는 동안의 상태와 오류를 관리한다. 입력 규칙은 서버가 검사하고, 항목별 오류를 돌려준다. */
export function useSubmit(action: (form: FormData) => Promise<void>) {
  const [pending, setPending] = useState(false)
  const [error, setError] = useState<ApiError | null>(null)

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (pending) return
    const form = new FormData(event.currentTarget)
    setPending(true)
    setError(null)
    try {
      await action(form)
    } catch (e) {
      if (!(e instanceof ApiError)) throw e
      setError(e)
    } finally {
      setPending(false)
    }
  }

  const fields = error?.fields ?? {}
  return {
    onSubmit,
    pending,
    fields,
    // 항목 아래에 이미 표시한 오류는 다시 보여 주지 않는다
    formError: error && Object.keys(fields).length === 0 ? error.message : null,
  }
}
