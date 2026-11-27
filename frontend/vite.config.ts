import { defineConfig } from 'vitest/config'
import react from '@vitejs/plugin-react'
import tailwindcss from '@tailwindcss/vite'

// /api goes to the backend through the dev server, so the browser sees one origin
// and the cookies (Path=/api) work as in production.
export default defineConfig({
  plugins: [react(), tailwindcss()],
  server: {
    port: 5173,
    proxy: { '/api': 'http://localhost:8080' },
  },
  test: {
    environment: 'jsdom',
    setupFiles: ['./src/test/setup.ts'],
    css: false,
    // Many parallel workers on a busy machine make UI tests time out at random; four is enough.
    maxWorkers: 4,
    testTimeout: 15000,
    env: { VITE_USE_MOCKS: 'false' },
    // Node 25+ ships its own localStorage global, which hides jsdom's.
    poolOptions: { forks: { execArgv: ['--no-experimental-webstorage'] } },
  },
})
