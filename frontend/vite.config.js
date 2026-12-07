import { defineConfig, loadEnv } from 'vite'
import react from '@vitejs/plugin-react'
import { createViteProxy } from './proxy-routes.js'

// Backend targets come from STATION_API_URL, RESERVATION_API_URL, CHARGING_API_URL and BILLING_API_URL
// (process env or frontend/.env.local); defaults are the provisional host ports 8081-8084.
export default defineConfig(({ mode }) => {
  const env = { ...loadEnv(mode, process.cwd(), ''), ...process.env }
  return {
    plugins: [react()],
    server: {
      port: Number(env.FRONTEND_PORT || 5173),
      strictPort: true,
      proxy: createViteProxy(env),
    },
    test: {
      environment: 'jsdom',
      setupFiles: ['./src/test/setup.js'],
      globals: false,
      restoreMocks: true,
    },
  }
})
