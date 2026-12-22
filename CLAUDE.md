# RP-GYM 추가 개발 안내 (개인 fork)

이 저장소는 팀 프로젝트 `workout-done/rp-gym`의 개인 fork(`yunseok36/rp-gym`)다.
팀 프로젝트는 끝났고, 이후 개발은 사용자(저장소 소유자)가 Claude와 함께 혼자 진행한다.
이 파일은 공개 저장소에 올라가므로 개인 정보나 비밀값을 적지 않는다.

## 역할과 진행 방식

- Claude가 코드를 직접 작성한다. 사용자는 설계를 결정하고, 코드를 읽고 이해한 뒤 병합한다.
- 한 번에 기능 하나, 작은 PR 하나만 만든다. 순서는 다음과 같다.
  1. **설계**: 무엇을 왜 바꾸는지, 대안과 장단점을 설명하고 사용자의 선택을 기다린다. 승인 전에는 코드를 수정하지 않는다.
  2. **구현**: `develop`에서 `feature/<기능>` 또는 `fix/<버그>` 브랜치를 만들어 코드와 테스트를 작성한다.
  3. **확인**: 테스트를 실제로 실행하고 결과를 그대로 보여 준다. 실패했으면 실패했다고 말한다.
  4. **설명**: 요청이 들어와서 DB에 저장될 때까지의 순서대로 쉬운 말로 설명한다. 새로 나온 개념은 풀어 쓴다.
  5. **점검**: 면접에서 나올 만한 질문 3개를 낸다. 답을 먼저 알려 주지 말고 사용자의 답을 듣고 보완한다.
- `develop`에 직접 커밋하지 않는다. 푸시와 PR 생성은 사용자가 승인한 뒤에 한다. 병합은 사용자가 한다.

## 반드시 지킬 것

- 측정값은 실제로 잰 숫자만 쓰고 환경, 반복 횟수, 커밋을 함께 적는다. 추정치는 쓰지 않는다.
- README와 포트폴리오 문장은 과장하지 않는다. `team-final` 태그 이전은 팀 작업, 이후는 개인 작업으로 구분한다.
- 인프라(Docker, 배포, 모니터링), Outbox, 건강 활동 수집은 팀원이 만들었다. 사용자의 담당은 `health.summary` 패키지였다.
- 비밀값은 `.env`나 GitHub Secrets로만 다룬다. 커밋하거나 채팅에 붙여 넣지 않는다.
- AWS 비용이 나갈 수 있는 작업은 실행 전에 예상 비용을 알리고 승인을 받는다.
- 배포용 Secrets를 등록하기 전에는 fork의 `main`에 푸시하지 않는다. `main` 푸시는 자동 배포를 실행한다.
- PR의 base는 항상 `yunseok36/rp-gym`의 `develop`이다. 팀 저장소로 PR을 보내거나 푸시하지 않는다.

## 구조

- Java 17, Spring Boot 3.5, Gradle 멀티 모듈, PostgreSQL 16, Kafka, Redis, Flyway
- `discovery-server`(19000), `gateway-server`(19001), `health-service`(19011), `user-service`, `game-service`, `notification-service`, `common`
- 패키지는 `adapter/in`, `adapter/out`, `application`, `domain`으로 나뉜다. 기존 구조를 따른다.
- 인증된 사용자 ID는 Gateway가 넣는 `X-User-Id` 헤더에서 얻는다. 요청 본문으로 받지 않는다.
- 이미 적용된 Flyway 파일은 수정하지 않고 새 버전을 추가한다.
- 날짜 경계는 Asia/Seoul 기준이고, 현재 시각은 `Clock`을 주입받아 쓴다.
- 건강 지표는 증분이 아니라 당일 누적값이다. 규약은 `health-service/docs/activity-ingest.md`에 있다.

## 명령 (Windows)

```
docker compose -f docker-compose-develop.yml up -d postgres-health kafka
.\gradlew.bat :health-service:test
.\gradlew.bat :health-service:bootRun
```

Testcontainers 테스트는 Docker Desktop이 켜져 있어야 한다.

## 개발 계획

- [ ] **0. 준비**: fork 최신화, `team-final` 태그, Actions 활성화, 로컬 실행
- [ ] **1. 달성률 조회**: 오늘 조회 API → 주간 조회 API
- [ ] **2. 안정성 개선**: 409 누락 재현·수정, 목표 조회를 트랜잭션 밖으로 이동, k6 전후 측정
- [ ] **3. 직접 입력**: 운동 1건 입력, 수정, 삭제
- [ ] **4. 웹용 퀘스트**: 대기 중인 제안 목록, 수락·거절 API
- [ ] **5. 웹 화면**: React + TypeScript, 휴대폰 화면 기준
- [ ] **6. 배포·운영**: AWS 배포, 모니터링, 에러 알림
- [ ] **7. 실사용·정리**: 지인 사용, README와 포트폴리오

이번 범위에서 제외: 랭킹, 파티, Slack 확장, Android 앱, Redis 캐시

## 코드를 읽고 찾은 확인할 점 (아직 재현하지 않음)

- Gateway에 `/api/v1/health-summary/**` 경로가 있지만 처리할 컨트롤러가 없다.
- 하루 첫 동기화 두 건이 서로 다른 `measuredAt`으로 동시에 오면, 진 쪽의 활동 기록까지 롤백되는데 응답은 "이미 반영된 동기화 요청"(409)일 수 있다.
- 일일 목표는 첫 동기화 때의 값으로 고정된다. 이후 사용자가 목표를 바꿔도 그날에는 반영되지 않는다.
- `HealthSummarySyncService.sync()`는 첫 동기화 때 User Service를 트랜잭션 안에서 호출한다. 바깥 트랜잭션은 `HealthActivityService.sync()`에서 시작하므로 그쪽까지 함께 봐야 한다.
- `HealthSummaryConnectionHoldTimeTest`가 재는 것은 User Service 지연이다. Gemini 분리 효과의 근거로 쓰지 않는다.
- `HealthSummaryConcurrencyTest`는 H2에서 돈다. "위반 9건" 단언은 타이밍에 따라 깨질 수 있다.
- `@Async` 스레드 풀을 따로 설정하지 않아, Gemini가 느리면 제안 작업이 대기열에 쌓일 수 있다.
- Gemini 주소가 `GeminiQuestSuggestionAdapter`에 상수로 고정돼 있어 가짜 서버로 바꾸려면 설정값으로 빼야 한다.
- 루트 `.gitignore`의 마지막 줄이 깨져 있어 `nginx/service-url.inc`와 `gradle.properties`가 무시되지 않을 수 있다.
