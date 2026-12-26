import { QueryClient } from '@tanstack/react-query'
import { ApiError } from './api/ApiError'

export const createQueryClient = () =>
  new QueryClient({
    defaultOptions: {
      queries: {
        // 4xx는 다시 보내도 결과가 같으므로 연결 문제와 서버 오류만 두 번까지 다시 시도한다
        retry: (count, error) =>
          count < 2 && !(error instanceof ApiError && error.status >= 400 && error.status < 500),
      },
    },
  })
