import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

export default defineConfig({
  plugins: [react()],
  // 화면 렌더링 테스트 (vitest + jsdom). utils의 *.test.js는 node --test로 따로 돌림
  test: {
    environment: 'jsdom',
    include: ['src/**/*.test.jsx'],
  },
  server: {
    port: 3000,
    proxy: {
      '/api': {
        target: 'http://localhost:8087',
        changeOrigin: true,
        rewrite: (path) => path.replace(/^\/api/, '')
      }
    }
  }
})
