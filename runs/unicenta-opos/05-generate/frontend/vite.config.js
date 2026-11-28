import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// The built front-end goes into the back-end, which serves it with the API
export default defineConfig({
  plugins: [react()],
  server: { proxy: { '/api': 'http://localhost:8080' } },
  build: { outDir: '../backend/src/main/resources/static', emptyOutDir: true },
})
