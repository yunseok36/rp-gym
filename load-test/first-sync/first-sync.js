// 하루 첫 동기화와, 그와 관계없는 조회를 함께 보낸다. 실행은 run.sh가 한다.
import http from 'k6/http';
import { check } from 'k6';

const BASE = __ENV.BASE_URL;
const DURATION = __ENV.DURATION || '20s';

// 응답이 늦어도 정해진 속도로 계속 보낸다(open model).
// 응답을 기다렸다 보내면 서버가 느릴수록 요청이 줄어 문제가 작아 보인다.
const steady = (exec, rate) => ({
  executor: 'constant-arrival-rate', exec, rate, timeUnit: '1s', duration: DURATION,
  preAllocatedVUs: 100, maxVUs: 1000, gracefulStop: '60s',
});

export const options = {
  scenarios: { read: steady('read', 20), sync: steady('sync', Number(__ENV.SYNC_RATE)) },
  summaryTrendStats: ['med', 'p(95)', 'max', 'count'],
  // 항상 통과하는 기준. 조회와 동기화의 결과를 나눠 집계하려고 둔다.
  thresholds: Object.fromEntries(['read', 'sync'].flatMap((s) => [
    [`http_req_duration{scenario:${s}}`, ['max>=0']],
    [`http_req_failed{scenario:${s}}`, ['rate>=0']],
    [`dropped_iterations{scenario:${s}}`, ['count>=0']],
  ])),
};

const uuid = () => 'xxxxxxxx-xxxx-4xxx-8xxx-xxxxxxxxxxxx'.replace(/x/g, () => Math.floor(Math.random() * 16).toString(16));

// 어제 정오(KST). 오늘 날짜로 보내면 퀘스트 제안이 나가 Gemini를 호출한다.
const kstToday = new Date(Date.now() + 9 * 3600e3).toISOString().slice(0, 10);
const measuredAt = new Date(Date.parse(`${kstToday}T03:00:00Z`) - 24 * 3600e3).toISOString();

export function read() {
  const res = http.get(`${BASE}/api/v1/health-summary/today`, { headers: { 'X-User-Id': uuid() } });
  check(res, { 'read 200': (r) => r.status === 200 });
}

export function sync() {
  // 매번 새 사용자이므로 모두 하루 첫 동기화다.
  const res = http.post(`${BASE}/api/v1/health-activities/sync`,
    JSON.stringify({ measuredAt, steps: 1000, activeMinutes: 10, activeCalories: 50, source: 'HEALTH_CONNECT' }),
    { headers: { 'X-User-Id': uuid(), 'Content-Type': 'application/json' } });
  check(res, { 'sync 201': (r) => r.status === 201 });
}

export function handleSummary(data) {
  const row = { label: __ENV.LABEL };
  for (const s of ['read', 'sync']) {
    const time = data.metrics[`http_req_duration{scenario:${s}}`].values;
    row[s] = {
      count: time.count, med: time.med, p95: time['p(95)'], max: time.max,
      failed: data.metrics[`http_req_failed{scenario:${s}}`].values.rate,
      dropped: data.metrics[`dropped_iterations{scenario:${s}}`]?.values.count ?? 0,
    };
  }
  return { stdout: `RESULT ${JSON.stringify(row)}\n` };
}
