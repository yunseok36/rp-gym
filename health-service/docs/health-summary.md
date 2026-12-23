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

## `GET /api/v1/health-summary/weekly`

오늘(Asia/Seoul 기준)을 포함한 최근 7일의 달성률을 돌려준다. 달력의 월~일이 아니다.

```json
{
  "from": "2026-12-16",
  "to": "2026-12-22",
  "achievedDays": 3,
  "days": [
    { "activityDate": "2026-12-16", "lastSyncedAt": null, "allGoalsAchieved": false, "metrics": [] }
  ]
}
```

- `days`는 실제로는 오래된 날부터 항상 7개가 온다. 각 항목은 `/today` 응답과 모양과 의미가 같다.
- 동기화 기록이 없는 날은 `lastSyncedAt: null`, `metrics: []`다.
- `achievedDays`는 `allGoalsAchieved`가 `true`인 날의 수다.
- `X-User-Id`가 없거나 UUID가 아니면 401 `UNAUTHORIZED`다.
- 매일 00:05(KST)에 어제의 미달성 목표가 실패로 확정된다. 그 뒤에 어제 데이터가 도착해 목표를 채우면
  지표별 `isAchieved`는 모두 `true`인데 `allGoalsAchieved`는 `false`일 수 있다.
