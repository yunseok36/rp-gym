# 하루 목표 API

사용자는 Gateway가 넣는 `X-User-Id` 헤더로 구분한다. 목표는 사용자마다 하나다.

| API | 동작 |
|---|---|
| `POST /api/v1/daily-goals/me` | 처음 등록한다(201). 빠진 값은 기본값(5,000보, 60분, 300kcal)으로 채운다. 이미 있으면 409 `DAILY_GOAL_ALREADY_EXISTS` |
| `PUT /api/v1/daily-goals/me` | 등록한 목표를 바꾼다(200). 등록한 목표가 없으면 404 `DAILY_GOAL_NOT_FOUND` |
| `GET /api/v1/daily-goals/me` | 등록한 목표를 조회한다. 없으면 404 `DAILY_GOAL_NOT_FOUND` |

```json
{ "stepGoal": 8000, "activeMinutesGoal": 40, "activeCaloriesGoal": 200 }
```

범위는 걸음 1~50,000, 활동 시간 1~300분, 칼로리 1~3,000kcal다. 벗어나면 400 `INVALID_INPUT`이다.
`PUT`은 세 값이 모두 필요하다. 기본값으로 채우면 사용자가 정한 목표가 모르게 바뀔 수 있기 때문이다.

- 두 수정이 겹치면 늦은 쪽은 409 `CONFLICT`이고 저장되지 않는다. 겹치지 않고 차례로 온 수정은 마지막 값이 남는다.
- **그날의 목표는 첫 활동을 기록할 때 고정된다.** 그 뒤에 등록하거나 바꾼 목표는 다음 날부터 적용된다.
