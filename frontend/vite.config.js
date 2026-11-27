import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'
import tailwindcss from '@tailwindcss/vite'

export default defineConfig({
  plugins: [react(), tailwindcss()],
  server: {
    port: 5173,
    proxy: {
      '/auth': 'http://localhost:8080',
      '/users': 'http://localhost:8080',
      '/courses': 'http://localhost:8080',
      '/enrollments': 'http://localhost:8080',
      '/payments': 'http://localhost:8080',
    },
  },
})
