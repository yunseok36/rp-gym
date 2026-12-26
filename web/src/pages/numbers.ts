import { ApiError } from '../api/ApiError'

/**
 * 숫자 입력값을 읽는다. 비우면 null이고 "4,000"처럼 쉼표를 넣어도 된다.
 * 숫자가 아닌 값을 0으로 저장하지 않도록 여기서만 화면이 직접 검사한다. 범위는 서버가 검사한다.
 */
export function readNumbers<K extends string>(form: FormData, names: readonly K[]): Record<K, number | null> {
  const errors: Record<string, string> = {}
  const values = {} as Record<K, number | null>
  for (const name of names) {
    const text = String(form.get(name) ?? '').replaceAll(',', '').trim()
    if (!/^\d{0,9}$/.test(text)) errors[name] = '숫자만 입력해 주세요.'
    values[name] = text === '' ? null : Number(text)
  }
  if (Object.keys(errors).length > 0) throw new ApiError(400, 'INVALID_INPUT', '입력값을 확인해 주세요.', errors)
  return values
}
