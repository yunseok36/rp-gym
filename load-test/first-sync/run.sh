#!/usr/bin/env bash
# 사용법: run.sh <수정 전 JAR> <수정 후 JAR> <결과 폴더> [반복 횟수] [시나리오당 시간]
# 필요한 것: Docker, Node.js, JAVA_HOME(JDK 17). 측정 전용 컨테이너만 만들고 끝나면 지운다.
set -euo pipefail
export MSYS_NO_PATHCONV=1

BEFORE=$(realpath "$1"); AFTER=$(realpath "$2"); mkdir -p "$3"; OUT=$(realpath "$3")
ROUNDS=${4:-3}; DURATION=${5:-20s}
HERE=$(cd "$(dirname "$0")" && pwd)
K6_IMAGE=grafana/k6:2.4.0
PORT=29011
APP_PID=''; STUB_PID=''

cleanup() {
  [ -n "$APP_PID" ] && kill "$APP_PID" 2>/dev/null || true
  [ -n "$STUB_PID" ] && kill "$STUB_PID" 2>/dev/null || true
  docker rm -f k6-first-sync-db k6-first-sync-kafka >/dev/null 2>&1 || true
}
trap cleanup EXIT

native() { command -v cygpath >/dev/null && cygpath -m "$1" || echo "$1"; }
delay() { curl -fsS -X POST "http://127.0.0.1:29010/delay/$1"; }

start_app() { # JAR 이름
  # 저장소의 .env를 읽지 않도록 결과 폴더에서 실행한다.
  (cd "$OUT" && POSTGRES_URL=jdbc:postgresql://127.0.0.1:29041/health_db POSTGRES_USERNAME=postgres \
    POSTGRES_PASSWORD=load-test KAFKA_BOOTSTRAP_SERVERS=localhost:9092 GEMINI_API_KEY=unused \
    TRACING_SAMPLING_PROBABILITY=0 exec "$JAVA_HOME/bin/java" -Xms512m -Xmx512m -jar "$(native "$1")" \
    --server.port=$PORT --eureka.client.enabled=false \
    --spring.cloud.openfeign.client.config.user-service.url=http://127.0.0.1:29010) > "$OUT/app-$2.log" 2>&1 &
  APP_PID=$!
  for _ in $(seq 60); do
    curl -fsS "http://127.0.0.1:$PORT/actuator/health" >/dev/null 2>&1 && return
    kill -0 "$APP_PID" 2>/dev/null || break
    sleep 1
  done
  tail -20 "$OUT/app-$2.log"; exit 1
}

stop_app() { kill "$APP_PID"; wait "$APP_PID" 2>/dev/null || true; APP_PID=''; }

load() { # 이름 지연 초당_첫_동기화 시간
  delay "$2"
  docker run --rm -i --add-host=host.docker.internal:host-gateway \
    -e BASE_URL="http://host.docker.internal:$PORT" -e LABEL="$1" -e SYNC_RATE="$3" -e DURATION="$4" \
    "$K6_IMAGE" run --quiet - < "$HERE/first-sync.js" 2>>"$OUT/k6.log" | sed -n 's/^RESULT //p' | tee -a "$OUT/results.jsonl"
}

: > "$OUT/results.jsonl"
docker run -d --name k6-first-sync-db -e POSTGRES_PASSWORD=load-test -e POSTGRES_DB=health_db \
  -p 127.0.0.1:29041:5432 postgres:16-alpine >/dev/null
docker run -d --name k6-first-sync-kafka -p 127.0.0.1:9092:9092 apache/kafka:4.3.1 >/dev/null
node "$(native "$HERE/slow-user-service.mjs")" & STUB_PID=$!
until docker exec k6-first-sync-db pg_isready -h 127.0.0.1 -U postgres >/dev/null 2>&1; do sleep 1; done

for round in $(seq "$ROUNDS"); do
  # 버전 순서를 번갈아 바꿔, 뒤에 돌린 쪽이 유리하거나 불리해지지 않게 한다.
  if ((round % 2)); then order='before after'; else order='after before'; fi
  for version in $order; do
    if [ "$version" = before ]; then jar=$BEFORE; else jar=$AFTER; fi
    start_app "$jar" "$version-$round"
    delay 0
    docker run --rm -i --add-host=host.docker.internal:host-gateway -e LABEL=warmup -e SYNC_RATE=50 -e DURATION=10s \
      -e BASE_URL="http://host.docker.internal:$PORT" "$K6_IMAGE" run --quiet - < "$HERE/first-sync.js" >/dev/null 2>>"$OUT/k6.log"
    load "$version/normal/$round" 0 20 "$DURATION"
    load "$version/slow/$round" 1000 5 "$DURATION"
    load "$version/slow-burst/$round" 1000 20 "$DURATION"
    stop_app
  done
done
# 가짜 User Service의 목표(8000)가 실제로 쓰였는지 확인한다. 기본값(5000)이 있으면 호출에 실패한 것이다.
docker exec k6-first-sync-db psql -U postgres -d health_db -Atc \
  "select 'step_goal=' || target_value::int || ' count=' || count(*) from health_service.daily_goal_progress where metric_type = 'STEPS' group by target_value" | tee "$OUT/goals.txt"
