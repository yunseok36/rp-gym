# 목표 달성률 조회 API

## `GET /api/v1/health-summary/today`

오늘(Asia/Seoul 기준)의 지표별 목표 달성률을 돌려준다. 사용자는 Gateway가 넣는 `X-User-Id` 헤더로 구분한다.

```json
{
  "activityDate": "2026-12-22",
  "lastSyncedAt": "2026-12-22T09:30:00Z",
  "allGoalsAchieved": false,
  "metrics": [
    { "type": "STEPS", "target": 5000, "achieved": 3100, "shortage": 1900, "unit": "steps", "rate": 62, "isAchieved": false }
  ]
}
```

`metrics`는 실제로는 `STEPS`, `ACTIVE_MINUTES`, `ACTIVE_CALORIES` 순서로 3개가 온다.

| 상황 | 응답 |
|---|---|
| 오늘 동기화 기록이 없음 | 200, `lastSyncedAt: null`, `metrics: []` |
| `X-User-Id`가 없거나 UUID가 아님 | 401 `UNAUTHORIZED` |

- `rate`는 0~100 정수다. 소수점은 버리고, 목표를 넘으면 100, 목표가 0이어도 100이다. 초과량은 `achieved`로 확인한다.
- `allGoalsAchieved`는 "오늘 전체 목표를 달성한 적이 있다"는 뜻이다. 한 번 `true`가 되면 유지된다.
  반면 지표별 `isAchieved`는 최신 누적값 기준이라, 달성 후 누적값이 줄면 둘이 다를 수 있다.
- 목표는 그날 첫 동기화 때의 값이다. 이후 바꾼 목표는 그날 응답에 반영되지 않는다.
