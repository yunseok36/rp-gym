import react from '@vitejs/plugin-react'
import { defineConfig } from 'vitest/config'

export default defineConfig({
  plugins: [react()],
  server: {
    // 화면과 API를 같은 주소로 보이게 해 쿠키가 그대로 오간다. 그래서 Gateway에 CORS 설정이 필요 없다
    proxy: { '/api': process.env.GATEWAY_URL ?? 'http://127.0.0.1:19001' },
  },
  test: {
    environment: 'jsdom',
    setupFiles: './src/test/setup.ts',
    restoreMocks: true,
    unstubGlobals: true,
  },
})
