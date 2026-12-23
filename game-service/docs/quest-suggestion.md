# 퀘스트 제안 API (웹용)

운동이 부족하면 건강 데이터를 저장할 때 퀘스트 제안이 만들어진다. 간격은 최소 30분이다.
사용자는 Gateway가 넣는 `X-User-Id` 헤더로 구분한다. Slack은 같은 서비스를 쓰는 내부 API(`/api/v2/internal/games/quest-suggestions`)를 부른다.

## `GET /api/v1/games/quest-suggestions`

지금 수락할 수 있는 내 제안을 최신순으로 준다. 대기 중이고 만료되지 않은 오늘(Asia/Seoul) 제안만 담는다. 없으면 빈 목록이다.

```json
{ "suggestions": [ { "suggestionId": "11111111-1111-4111-8111-111111111111", "title": "1,500보 더 걷기",
    "metric": "STEPS", "targetValue": 1500, "expiresAt": "2026-12-23T03:30:00Z" } ] }
```

운동을 저장한 직후에는 제안이 아직 없을 수 있다. 제안은 저장이 끝난 뒤 따로 만들어져 Kafka로 전달된다.

## `POST /api/v1/games/quest-suggestions/{suggestionId}/accept`

성공하면 201과 퀘스트를 준다. 모양은 `GET /api/v1/games/quests/me/active`와 같다.
수락하는 순간까지의 기록이 시작값(`baselineValue`)이 되고, 그 뒤의 활동만 진행도(`currentValue`)로 센다.

## `POST /api/v1/games/quest-suggestions/{suggestionId}/reject`

성공하면 204다.

## 오류

| 상황 | 응답 |
|---|---|
| 없는 제안이거나 다른 사용자의 제안 | 404 `SUGGESTION_NOT_FOUND` |
| 이미 수락, 거절했거나 무효가 됨 | 409 `SUGGESTION_ALREADY_DECIDED` |
| 만료됨 | 410 `SUGGESTION_EXPIRED` |
| 진행 중인 퀘스트가 있음 (수락) | 409 `QUEST_ALREADY_ACTIVE`. 제안은 남는다 |
| 건강 기록이 아직 도착하지 않음 (수락) | 409 `SNAPSHOT_MISSING`. 제안은 남는다 |
| 제안의 날짜가 끝났거나 최신 기록의 날짜와 다름 (수락) | 409 `SUGGESTION_DATE_MISMATCH` |
