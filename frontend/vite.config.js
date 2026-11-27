import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'
import tailwindcss from '@tailwindcss/vite'

export default defineConfig({
  plugins: [react(), tailwindcss()],
  server: {
    port: 5173,
    // SPA fallback: all unknown routes serve index.html so React Router handles them
    // API calls go directly to the gateway via VITE_API_BASE_URL env var
  },
})
