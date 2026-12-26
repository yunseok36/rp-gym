import { QueryClientProvider } from '@tanstack/react-query'
import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter } from 'react-router'
import { App } from './App'
import { getStatus, restore, subscribe } from './auth/session'
import './global.css'
import { createQueryClient } from './queryClient'

const queryClient = createQueryClient()
// 로그아웃하면 앞 사용자의 데이터를 지운다
subscribe(() => {
  if (getStatus() === 'signedOut') queryClient.clear()
})
void restore()

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <QueryClientProvider client={queryClient}>
      <BrowserRouter>
        <App />
      </BrowserRouter>
    </QueryClientProvider>
  </StrictMode>,
)
