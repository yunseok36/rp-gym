import { QueryClientProvider } from '@tanstack/react-query'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { beforeEach, expect, it, vi } from 'vitest'
import { App } from './App'
import { restore } from './auth/session'
import { createQueryClient } from './queryClient'

const json = (status: number, body: unknown = {}) => new Response(JSON.stringify(body), { status })
const replies = new Map<string, () => Response>()
const sent: { path: string; method: string; body: unknown }[] = []

beforeEach(() => {
  replies.clear()
  sent.length = 0
  replies.set('/users/refresh', () => json(401))
  replies.set('/health-summary/today', () => json(200, { activityDate: '2026-12-26', allGoalsAchieved: false, metrics: [] }))
  replies.set('/health-activities/workouts/today', () => json(200, { workouts: [] }))
  replies.set('/daily-goals/me', () => json(404, { code: 'DAILY_GOAL_NOT_FOUND' }))
  // "PUT /경로"처럼 메서드까지 적은 응답이 있으면 먼저 쓴다
  vi.stubGlobal('fetch', async (url: string, init: RequestInit) => {
    const path = url.replace('/api/v1', '')
    sent.push({ path, method: init.method!, body: init.body && JSON.parse(String(init.body)) })
    return (replies.get(`${init.method} ${path}`) ?? replies.get(path))!()
  })
})

async function open(path: string) {
  await restore()
  render(
    <QueryClientProvider client={createQueryClient()}>
      <MemoryRouter initialEntries={[path]}>
        <App />
      </MemoryRouter>
    </QueryClientProvider>,
  )
  return userEvent.setup()
}

async function fillSignUp(user: ReturnType<typeof userEvent.setup>) {
  await user.type(screen.getByLabelText('이메일'), 'a@example.com')
  await user.type(screen.getByLabelText('비밀번호'), 'password')
  await user.type(screen.getByLabelText('닉네임'), '철수')
  await user.click(screen.getByRole('button', { name: '가입하기' }))
}

it('로그인하지 않으면 로그인 화면으로 보내고, 로그인하면 첫 화면을 보여 준다', async () => {
  replies.set('/users/login', () => json(200, { accessToken: 't' }))
  const user = await open('/')
  await user.type(screen.getByLabelText('이메일'), 'a@example.com')
  await user.type(screen.getByLabelText('비밀번호'), 'password')
  await user.click(screen.getByRole('button', { name: '로그인' }))
  expect(await screen.findByRole('heading', { name: '12월 26일 토요일' })).toBeInTheDocument()
})

it('로그인에 실패하면 서버의 안내를 보여 준다', async () => {
  replies.set('/users/login', () => json(401, { code: 'LOGIN_FAILED', message: '이메일 또는 비밀번호가 일치하지 않습니다.' }))
  const user = await open('/login')
  await user.click(screen.getByRole('button', { name: '로그인' }))
  expect(await screen.findByRole('alert')).toHaveTextContent('이메일 또는 비밀번호가 일치하지 않습니다.')
  expect(screen.getByRole('button', { name: '로그인' })).toBeEnabled()
})

it('입력 오류는 해당 항목 아래에 보여 준다', async () => {
  replies.set('/users/signup', () =>
    json(400, { code: 'INVALID_INPUT', message: '입력 오류', fields: [{ field: 'nickname', reason: '닉네임을 입력해주세요.' }] }))
  const user = await open('/signup')
  await fillSignUp(user)
  expect(await screen.findByLabelText('닉네임')).toHaveAccessibleDescription('닉네임을 입력해주세요.')
  expect(screen.queryByRole('alert')).not.toBeInTheDocument()
})

it('가입한 뒤 로그인만 실패하면 로그인 화면으로 보낸다', async () => {
  replies.set('/users/signup', () => json(201))
  replies.set('/users/login', () => json(503))
  const user = await open('/signup')
  await fillSignUp(user)
  expect(await screen.findByText('가입했습니다. 로그인해 주세요.')).toBeInTheDocument()
  expect(screen.getByLabelText('이메일')).toHaveValue('a@example.com')
})

const RUN = { workoutId: 'w1', type: 'RUNNING', activeMinutes: 30, steps: 4000, activeCalories: 0 }
const WORKOUTS = '/health-activities/workouts'
const signedIn = () => replies.set('/users/refresh', () => json(200, { accessToken: 't' }))
const changes = () => sent.filter((r) => r.method !== 'GET' && r.path !== '/users/refresh')

it('기록이 없으면 등록한 목표를 0부터 보여 준다', async () => {
  signedIn()
  replies.set('/daily-goals/me', () => json(200, { stepGoal: 8000, activeMinutesGoal: 40, activeCaloriesGoal: 200 }))
  await open('/')
  expect(await screen.findByText(/8,000보/)).toBeInTheDocument()
  expect(screen.getByRole('progressbar', { name: '걸음' })).toHaveAttribute('aria-valuenow', '0')
  expect(screen.queryByRole('link', { name: '목표 정하기' })).not.toBeInTheDocument()
})

it('목표를 정하지 않고 운동을 시작했으면 내일부터 적용된다고 알린다', async () => {
  signedIn()
  replies.set('/health-summary/today', () => json(200, { activityDate: '2026-12-26', allGoalsAchieved: false,
    metrics: [{ type: 'STEPS', target: 5000, achieved: 4000, rate: 80, isAchieved: false }] }))
  await open('/')
  expect(await screen.findByText(/내일부터 적용됩니다/)).toBeInTheDocument()
})

it('저장이 실패해 다시 눌러도 같은 workoutId를 보낸다', async () => {
  signedIn()
  replies.set(`POST ${WORKOUTS}`, () => json(503))
  const user = await open('/workouts/new')
  await user.click(screen.getByLabelText('달리기'))
  await user.type(screen.getByLabelText('시간 (분)'), '30')
  await user.type(screen.getByLabelText('걸음 (선택)'), '4,000')
  await user.click(screen.getByRole('button', { name: '저장' }))
  await screen.findByRole('alert')
  replies.set(`POST ${WORKOUTS}`, () => json(201, RUN))
  await user.click(screen.getByRole('button', { name: '저장' }))
  await screen.findByRole('heading', { name: '오늘 한 운동' })

  const [first, second, ...rest] = changes()
  expect(rest).toEqual([])
  expect(first!.body).toMatchObject({ type: 'RUNNING', activeMinutes: 30, steps: 4000, activeCalories: 0 })
  expect(second!.body).toEqual(first!.body)
  expect(first!.body).toHaveProperty('workoutId', expect.stringMatching(/^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/))
})

it('먼저 저장된 값이 돌아오면 고친 값으로 다시 바꾼다', async () => {
  signedIn()
  replies.set(`POST ${WORKOUTS}`, () => json(200, RUN))
  // 경로의 ID는 화면이 만들므로 PUT 경로를 미리 알 수 없다
  const fetchReply = globalThis.fetch
  vi.stubGlobal('fetch', (url: string, init: RequestInit) => {
    if (init.method === 'PUT') replies.set(`PUT ${url.replace('/api/v1', '')}`, () => json(200, RUN))
    return fetchReply(url, init)
  })
  const user = await open('/workouts/new')
  await user.click(screen.getByLabelText('달리기'))
  await user.type(screen.getByLabelText('시간 (분)'), '45')
  await user.click(screen.getByRole('button', { name: '저장' }))
  await screen.findByRole('heading', { name: '오늘 한 운동' })
  expect(changes().map((r) => r.method)).toEqual(['POST', 'PUT'])
  expect(changes()[1]!.body).toMatchObject({ activeMinutes: 45, steps: 0 })
})

it('숫자가 아니면 보내지 않고 해당 항목에 알린다', async () => {
  signedIn()
  const user = await open('/workouts/new')
  await user.type(screen.getByLabelText('걸음 (선택)'), '4천')
  await user.click(screen.getByRole('button', { name: '저장' }))
  expect(await screen.findByLabelText('걸음 (선택)')).toHaveAccessibleDescription('숫자만 입력해 주세요.')
  expect(changes()).toEqual([])
})

it('날짜가 지난 운동을 수정하면 이유를 오늘 화면에서 보여 준다', async () => {
  signedIn()
  replies.set(`${WORKOUTS}/today`, () => json(200, { workouts: [RUN] }))
  replies.set(`PUT ${WORKOUTS}/w1`, () => json(409, { code: 'WORKOUT_CLOSED', message: '지난 날짜의 운동은 바꿀 수 없습니다.' }))
  const user = await open('/workouts/w1')
  expect(await screen.findByLabelText('달리기')).toBeChecked()
  await user.click(screen.getByRole('button', { name: '저장' }))
  expect(await screen.findByText('지난 날짜의 운동은 바꿀 수 없습니다.')).toBeInTheDocument()
  expect(screen.getByRole('heading', { name: '오늘 한 운동' })).toBeInTheDocument()
})

it.each([204, 404])('삭제는 한 번 더 확인하고, 응답이 %i이면 끝난 것으로 본다', async (status) => {
  signedIn()
  replies.set(`${WORKOUTS}/today`, () => json(200, { workouts: [RUN] }))
  replies.set(`DELETE ${WORKOUTS}/w1`, () =>
    status === 204 ? new Response(null, { status }) : json(status, { code: 'WORKOUT_NOT_FOUND', message: '없는 운동' }))
  const user = await open('/workouts/w1')
  await user.click(await screen.findByRole('button', { name: '운동 삭제' }))
  expect(changes()).toEqual([])
  await user.click(screen.getByRole('button', { name: '삭제' }))
  await screen.findByRole('heading', { name: '오늘 한 운동' })
  expect(changes()).toHaveLength(1)
  expect(screen.queryByText('없는 운동')).not.toBeInTheDocument()
})

it('달성한 뒤 운동을 지웠으면 지금 달성한 것처럼 보이지 않는다', async () => {
  signedIn()
  replies.set('/health-summary/today', () => json(200, { activityDate: '2026-12-26', allGoalsAchieved: true, metrics: [
    { type: 'STEPS', target: 5000, achieved: 0, rate: 0, isAchieved: false }] }))
  await open('/')
  expect(await screen.findByText(/달성한 적이 있습니다/)).toBeInTheDocument()
  expect(screen.queryByText('오늘 목표를 모두 달성했습니다.')).not.toBeInTheDocument()
})
