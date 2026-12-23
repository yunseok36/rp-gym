// 정해진 시간만큼 늦게 답하는 가짜 User Service. POST /delay/1000 으로 지연(ms)을 바꾼다.
import { createServer } from 'node:http';

let delay = 0;
const goals = JSON.stringify({ dailyGoal: { stepGoal: 8000, activeMinutesGoal: 60, activeCaloriesGoal: 400 } });

createServer((req, res) => {
  if (req.method === 'POST') {
    delay = Number(req.url.split('/').pop());
    res.end();
    return;
  }
  setTimeout(() => res.writeHead(200, { 'Content-Type': 'application/json' }).end(goals), delay);
}).listen(29010, '127.0.0.1');
