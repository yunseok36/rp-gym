# 운동 직접 입력 API

기기 연동 없이 사용자가 오늘(Asia/Seoul 기준) 한 운동을 입력한다. 사용자는 Gateway가 넣는 `X-User-Id` 헤더로 구분한다.

## `POST /api/v1/health-activities/workouts`

```json
{ "workoutId": "11111111-1111-4111-8111-111111111111", "type": "RUNNING", "activeMinutes": 30, "steps": 4000, "activeCalories": 250 }
```

| 항목 | 규칙 |
|---|---|
| `workoutId` | 필수. 클라이언트가 만든 UUID. 입력 화면을 열 때 한 번 만들고, 재시도할 때 같은 값을 보낸다 |
| `type` | 필수. `WALKING`, `RUNNING`, `CYCLING`, `STRENGTH`, `OTHER` |
| `activeMinutes` | 필수. 1~600 |
| `steps` | 0~100,000. 비우면 0 |
| `activeCalories` | 0~10,000. 비우면 0 |

| 상황 | 응답 |
|---|---|
| 새로 저장 | 201, 저장된 운동 |
| 같은 `workoutId`로 이미 저장됨 | 200, **먼저 저장된** 운동. 새로 보낸 값으로 바꾸지 않는다 |
| 값이 비었거나 범위를 벗어남 | 400 |
| 오늘 기기에서 받은 기록이 있음 | 409 `DEVICE_DATA_EXISTS` |
| 다른 사용자가 쓴 `workoutId` | 409 `WORKOUT_ID_CONFLICT` |
| 다른 요청과 계속 충돌하거나, 자정 직전에 연달아 입력함 | 409 `CONFLICT`. 저장되지 않았으므로 다시 보낸다 |

## `PUT /api/v1/health-activities/workouts/{workoutId}`

오늘 입력한 자기 운동을 수정한다. 요청은 입력과 같고 `workoutId`만 경로에 넣는다.
전체를 바꾸는 요청이라, 비운 `steps`와 `activeCalories`는 0이 된다. 성공하면 200과 바뀐 운동을 준다.

## `DELETE /api/v1/health-activities/workouts/{workoutId}`

오늘 입력한 자기 운동을 삭제한다. 성공하면 204다. 같은 요청을 다시 보내면 이미 없으므로 404다.

### 수정과 삭제가 함께 쓰는 오류

| 상황 | 응답 |
|---|---|
| 없는 운동이거나 다른 사용자의 운동 | 404 `WORKOUT_NOT_FOUND` |
| 날짜가 지난 운동 | 409 `WORKOUT_CLOSED` |
| 오늘 기기에서 받은 기록이 있음 | 409 `DEVICE_DATA_EXISTS` |
| 다른 요청과 계속 충돌하거나, 자정 직전에 연달아 바꿈 | 409 `CONFLICT`. 바뀌지 않았으므로 다시 보낸다 |

## `GET /api/v1/health-activities/workouts/today`

오늘 직접 입력한 운동을 입력한 순서대로 돌려준다. 없으면 `workouts: []`다.

```json
{ "activityDate": "2026-12-23", "workouts": [ { "workoutId": "...", "activityDate": "2026-12-23", "type": "RUNNING", "activeMinutes": 30, "steps": 4000, "activeCalories": 250 } ] }
```

## 달성률과 퀘스트에 반영되는 방식

운동은 한 건의 값이지만 활동 기록은 당일 누적값이다([activity-ingest.md](activity-ingest.md)).
그래서 입력, 수정, 삭제할 때마다 그날 운동의 합계를 출처가 `MANUAL`인 새 스냅샷으로 저장하고, 기존 동기화 흐름을 그대로 탄다.

- 운동 저장과 합계 반영은 한 트랜잭션이다. 같은 사용자의 변경은 DB 잠금으로 한 건씩 처리해 합계에서 빠지지 않게 한다.
- 측정 시각은 초 단위라, 같은 초에 여러 건이 들어오면 마지막 스냅샷보다 1초씩 늦춘다.
- 직접 입력한 뒤에 기기 데이터가 들어오면 막지 않는다. 하루 요약은 더 늦은 기기 값으로 바뀐다. 현재는 연동된 기기 앱이 없다.
- 운동을 줄이거나 지워도 이미 완료된 퀘스트, 받은 XP, `allGoalsAchieved`는 되돌리지 않는다. 지표별 달성률은 줄어든 값으로 바뀐다.
