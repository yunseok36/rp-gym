import { QueryClientProvider } from '@tanstack/react-query'
import { act, render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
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
  replies.set('/games/characters/me', () => json(200, { level: 3, tier: 'BRONZE', currentLevelXp: 45, xpForNextLevel: 100, progressPercent: 45 }))
  replies.set('/games/quests/me/active', () => new Response(null, { status: 204 }))
  replies.set('/games/quest-suggestions', () => json(200, { suggestions: [] }))
  // "PUT /경로"처럼 메서드까지 적은 응답이 있으면 먼저 쓴다
  vi.stubGlobal('fetch', async (url: string, init: RequestInit) => {
    const path = url.replace('/api/v1', '')
    sent.push({ path, method: init.method!, body: init.body && JSON.parse(String(init.body)) })
    return (replies.get(`${init.method} ${path}`) ?? replies.get(path))!()
  })
})

afterEach(() => vi.useRealTimers())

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

const SUGGESTION = { suggestionId: 's1', title: '1,500보 더 걷기', expiresAt: '2099-01-01T03:30:00Z' }
const QUEST = { questId: 'q1', title: '1,500보 더 걷기', metric: 'STEPS', targetValue: 1500, currentValue: 0, rewardXp: 5, expiredAt: '2098-12-31T14:59:59Z' }
const noQuest = () => new Response(null, { status: 204 })
const suggest = (...suggestions: unknown[]) => replies.set('/games/quest-suggestions', () => json(200, { suggestions }))
const activeQuest = (reply: () => Response) => replies.set('/games/quests/me/active', reply)

it('제안을 수락하면 진행 중인 퀘스트로 보여 준다', async () => {
  signedIn()
  suggest(SUGGESTION)
  replies.set('/games/quest-suggestions/s1/accept', () => {
    suggest()
    activeQuest(() => json(200, QUEST))
    return json(201, QUEST)
  })
  const user = await open('/')
  await user.click(await screen.findByRole('link', { name: /새 제안 1개/ }))
  expect(await screen.findByText('레벨 3')).toBeInTheDocument()
  expect(screen.getByText('다음 레벨까지 55XP')).toBeInTheDocument()
  await user.click(await screen.findByRole('button', { name: '수락' }))
  expect(await screen.findByRole('progressbar', { name: '걸음' })).toHaveAttribute('aria-valuenow', '0')
  expect(screen.getByText(/오후 11:59까지 끝내면 5XP/)).toBeInTheDocument()
  expect(await screen.findByText(/지금 받은 제안이 없습니다/)).toBeInTheDocument()
  expect(screen.queryByText(/퀘스트 완료/)).not.toBeInTheDocument()
})

it('수락하기 전에 보낸 조회가 늦게 도착해도 새 퀘스트를 지우거나 완료로 보지 않는다', async () => {
  signedIn()
  suggest(SUGGESTION)
  const user = await open('/quests')
  await screen.findByText('진행 중인 퀘스트가 없습니다.')
  // 다시 불러온 조회의 응답을 붙잡아 둔다
  let replyLate!: (r: Response) => void
  const late = new Promise<Response>((resolve) => { replyLate = resolve })
  activeQuest(() => late as unknown as Response)
  act(() => { window.dispatchEvent(new Event('visibilitychange')) })
  await vi.waitFor(() => expect(sent.filter((r) => r.path === '/games/quests/me/active').length).toBeGreaterThan(1))
  replies.set('/games/quest-suggestions/s1/accept', () => {
    activeQuest(() => json(200, QUEST))
    return json(201, QUEST)
  })
  await user.click(screen.getByRole('button', { name: '수락' }))
  await screen.findByRole('progressbar', { name: '걸음' })
  // 늦은 응답이 화면에 반영될 시간을 준다
  await act(async () => {
    replyLate(noQuest())
    await new Promise((resolve) => setTimeout(resolve, 50))
  })
  expect(screen.getByRole('progressbar', { name: '걸음' })).toBeInTheDocument()
  expect(screen.queryByText(/퀘스트 완료/)).not.toBeInTheDocument()
})

it('이미 만료된 제안이면 이유를 알리고 목록에서 뺀다', async () => {
  signedIn()
  suggest(SUGGESTION)
  replies.set('/games/quest-suggestions/s1/accept', () => {
    suggest()
    return json(410, { code: 'SUGGESTION_EXPIRED', message: '제안이 만료되었습니다.' })
  })
  const user = await open('/quests')
  await user.click(await screen.findByRole('button', { name: '수락' }))
  expect(await screen.findByRole('alert')).toHaveTextContent('제안이 만료되었습니다.')
  expect(await screen.findByText(/지금 받은 제안이 없습니다/)).toBeInTheDocument()
})

it('진행 중인 퀘스트가 있으면 수락 버튼 대신 이유를 보여 준다', async () => {
  signedIn()
  suggest(SUGGESTION)
  activeQuest(() => json(200, QUEST))
  await open('/quests')
  const item = await screen.findByRole('listitem', { name: SUGGESTION.title })
  expect(await screen.findByText('진행 중인 퀘스트를 끝내면 수락할 수 있습니다.')).toBeInTheDocument()
  expect(within(item).queryByRole('button', { name: '수락' })).not.toBeInTheDocument()
  expect(within(item).getByRole('button', { name: '거절' })).toBeInTheDocument()
  expect(screen.queryByLabelText(/새 제안/)).not.toBeInTheDocument()
})

/** 진행 중인 퀘스트를 본 뒤 운동을 저장한다. 시간은 vi.advanceTimersByTimeAsync로만 흐른다. */
async function saveWorkoutDuringQuest(quest: typeof QUEST) {
  vi.useFakeTimers({ shouldAdvanceTime: true })
  signedIn()
  activeQuest(() => json(200, quest))
  replies.set(`POST ${WORKOUTS}`, () => json(201, RUN))
  await open('/')
  const user = userEvent.setup({ advanceTimers: vi.advanceTimersByTime })
  await user.click(await screen.findByRole('link', { name: '운동 입력' }))
  await user.click(screen.getByLabelText('달리기'))
  await user.type(screen.getByLabelText('시간 (분)'), '30')
  await user.type(screen.getByLabelText('걸음 (선택)'), '4000')
  await user.click(screen.getByRole('button', { name: '저장' }))
  await screen.findByRole('heading', { name: '오늘 한 운동' })
  return user
}
const questLoads = () => sent.filter((r) => r.path === '/games/quests/me/active').length

it('운동을 저장한 뒤 퀘스트가 늦게 완료돼도 알려 주고, 30초가 지나면 그만 불러온다', async () => {
  const user = await saveWorkoutDuringQuest(QUEST)
  expect(screen.queryByText(/퀘스트 완료/)).not.toBeInTheDocument()
  activeQuest(noQuest)
  await act(() => vi.advanceTimersByTimeAsync(4_000))
  expect(screen.getByText('퀘스트 완료, +5XP')).toBeInTheDocument()
  await user.click(screen.getByRole('button', { name: '닫기' }))
  expect(screen.queryByText(/퀘스트 완료/)).not.toBeInTheDocument()

  await act(() => vi.advanceTimersByTimeAsync(35_000))
  const loads = questLoads()
  expect(loads).toBeGreaterThan(8)
  await act(() => vi.advanceTimersByTimeAsync(60_000))
  expect(questLoads()).toBe(loads)
})

it('마감이 지나 사라진 퀘스트는 완료로 보지 않는다', async () => {
  await saveWorkoutDuringQuest({ ...QUEST, expiredAt: new Date(Date.now() + 3_000).toISOString() })
  activeQuest(noQuest)
  await act(() => vi.advanceTimersByTimeAsync(10_000))
  expect(screen.queryByText(/퀘스트 완료/)).not.toBeInTheDocument()
})

const GOAL = { stepGoal: 8000, activeMinutesGoal: 40, activeCaloriesGoal: 200 }
const started = () => replies.set('/health-summary/today', () => json(200, { activityDate: '2026-12-26', allGoalsAchieved: false,
  metrics: [{ type: 'STEPS', target: 8000, achieved: 1000, rate: 12, isAchieved: false }] }))

it('등록한 목표를 수정하고, 운동을 시작한 날이면 내일부터 적용된다고 알린다', async () => {
  signedIn()
  started()
  replies.set('/users/me', () => json(200, { email: 'a@example.com', nickname: '철수', slackId: null }))
  replies.set('/daily-goals/me', () => json(200, GOAL))
  const user = await open('/account')
  await user.click(await screen.findByRole('link', { name: '목표 수정' }))
  expect(await screen.findByLabelText('걸음 (보)')).toHaveValue('8000')
  await user.clear(screen.getByLabelText('걸음 (보)'))
  await user.type(screen.getByLabelText('걸음 (보)'), '9000')
  await user.click(screen.getByRole('button', { name: '저장' }))
  expect(await screen.findByText('목표를 저장했습니다. 내일부터 적용됩니다.')).toBeInTheDocument()
  expect(screen.getByRole('heading', { name: '내 정보' })).toBeInTheDocument()
  expect(changes()).toEqual([{ path: '/daily-goals/me', method: 'PUT', body: { ...GOAL, stepGoal: 9000 } }])
})

it('목표가 없으면 등록하고 오늘 화면으로 간다', async () => {
  signedIn()
  replies.set('POST /daily-goals/me', () => json(201, GOAL))
  const user = await open('/goal')
  await user.click(await screen.findByRole('button', { name: '저장' }))
  await screen.findByRole('heading', { name: '오늘 한 운동' })
  expect(changes().map((r) => r.method)).toEqual(['POST'])
})

it('Slack ID를 비우고 저장하면 빈 값을 보낸다', async () => {
  signedIn()
  replies.set('/users/me', () => json(200, { email: 'a@example.com', nickname: '철수', slackId: 'U123' }))
  const user = await open('/account')
  await user.clear(await screen.findByLabelText('닉네임'))
  await user.type(screen.getByLabelText('닉네임'), '영희')
  await user.clear(screen.getByLabelText('Slack ID (선택)'))
  await user.click(screen.getByRole('button', { name: '저장' }))
  expect(await screen.findByText('저장했습니다.')).toBeInTheDocument()
  expect(changes()).toEqual([{ path: '/users/me', method: 'PATCH', body: { nickname: '영희', slackId: '' } }])
})

it('주간은 최근 날부터 보여 주고 기록 없음, 진행 중, 미달성을 구분한다', async () => {
  signedIn()
  const metrics = [{ type: 'STEPS', target: 5000, achieved: 3100, rate: 62, isAchieved: false }]
  const days = ['20', '21', '22', '23', '24', '25', '26'].map((d) => ({ activityDate: `2026-12-${d}`, allGoalsAchieved: false, metrics: [] as unknown[] }))
  days[4] = { ...days[4]!, metrics, allGoalsAchieved: true }
  days[5] = { ...days[5]!, metrics }
  days[6] = { ...days[6]!, metrics }
  replies.set('/health-summary/weekly', () => json(200, { from: '2026-12-20', to: '2026-12-26', achievedDays: 1, days }))
  await open('/weekly')
  expect(await screen.findByText('1일')).toBeInTheDocument()
  const rows = screen.getAllByRole('listitem').map((row) => row.textContent)
  expect(rows).toHaveLength(7)
  expect(rows[0]).toBe('오늘진행 중걸음62%')
  expect(rows[1]).toMatch(/^25일.*미달성걸음62%$/)
  expect(rows[2]).toMatch(/^24일.*\)달성걸음62%$/)
  expect(rows[3]).toMatch(/^23일.*기록 없음$/)
})

it('비밀번호를 바꾸면 로그아웃하고 로그인 화면에서 안내한다', async () => {
  signedIn()
  const PATH = 'PUT /users/me/password'
  replies.set(PATH, () => json(400, { code: 'CURRENT_PASSWORD_MISMATCH', message: '현재 비밀번호가 일치하지 않습니다.' }))
  const user = await open('/password')
  const submit = () => user.click(screen.getByRole('button', { name: '비밀번호 변경' }))
  await user.type(screen.getByLabelText('현재 비밀번호'), 'old-password')
  await user.type(screen.getByLabelText('새 비밀번호'), 'new-password')
  await user.type(screen.getByLabelText('새 비밀번호 확인'), 'new-passwor')
  await submit()
  expect(screen.getByLabelText('새 비밀번호 확인')).toHaveAccessibleDescription('새 비밀번호와 다릅니다.')
  expect(changes()).toEqual([])

  await user.type(screen.getByLabelText('새 비밀번호 확인'), 'd')
  await submit()
  expect(await screen.findByText('현재 비밀번호가 일치하지 않습니다.')).toBeInTheDocument()

  replies.set(PATH, () => new Response(null, { status: 204 }))
  await submit()
  expect(await screen.findByText(/모든 기기에서 로그아웃했습니다/)).toBeInTheDocument()
  expect(screen.getByRole('heading', { name: '로그인' })).toBeInTheDocument()
  expect(changes().at(-1)!.body).toEqual({ currentPassword: 'old-password', newPassword: 'new-password' })
})
