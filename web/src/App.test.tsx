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

beforeEach(() => {
  replies.clear()
  replies.set('/users/refresh', () => json(401))
  vi.stubGlobal('fetch', async (url: string) => replies.get(url.replace('/api/v1', ''))!())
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
  replies.set('/users/me', () => json(200, { nickname: '철수' }))
  const user = await open('/')
  await user.type(screen.getByLabelText('이메일'), 'a@example.com')
  await user.type(screen.getByLabelText('비밀번호'), 'password')
  await user.click(screen.getByRole('button', { name: '로그인' }))
  expect(await screen.findByRole('heading', { name: '철수님, 반갑습니다' })).toBeInTheDocument()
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
