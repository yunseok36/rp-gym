import type { UseQueryResult } from '@tanstack/react-query'
import type { ReactNode } from 'react'
import { Button } from './Button'

/** 불러오는 중과 실패를 같은 모양으로 보여 준다. 받은 데이터가 있으면 다시 불러오다 실패해도 계속 보여 준다. */
export function QueryView<T>({ query, children }: { query: UseQueryResult<T>; children: (data: T) => ReactNode }) {
  if (query.data !== undefined) return children(query.data)
  if (query.isError) {
    return (
      <div>
        <p role="alert">{query.error.message}</p>
        <Button onClick={() => void query.refetch()}>다시 시도</Button>
      </div>
    )
  }
  return <p role="status">불러오는 중</p>
}
