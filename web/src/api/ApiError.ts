interface ErrorBody {
  code?: string
  message?: string
  fields?: { field: string; reason: string }[]
}

/** 서버가 오류로 응답했거나, 서버에 연결하지 못했을 때 던진다. */
export class ApiError extends Error {
  constructor(
    /** HTTP 상태 코드. 연결하지 못했으면 0 */
    readonly status: number,
    readonly code: string,
    message: string,
    /** 입력 항목별 오류. 예: { email: '이메일 형식이 올바르지 않습니다.' } */
    readonly fields: Record<string, string> = {},
  ) {
    super(message)
  }

  static async from(response: Response): Promise<ApiError> {
    // 프록시가 보낸 오류는 JSON이 아닐 수 있다
    const body: ErrorBody = await response.json().catch(() => ({}))
    return new ApiError(
      response.status,
      body.code ?? 'UNKNOWN',
      body.message ?? '요청을 처리하지 못했습니다. 잠시 뒤 다시 시도해 주세요.',
      Object.fromEntries((body.fields ?? []).map((f) => [f.field, f.reason])),
    )
  }

  static network(): ApiError {
    return new ApiError(0, 'NETWORK', '서버에 연결하지 못했습니다. 인터넷 연결을 확인해 주세요.')
  }
}
