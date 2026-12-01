import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// Acceso remoto por túnel: la API se publica en el mismo dominio que el panel.
// Como varias rutas del backend aún permiten acceso anónimo, sin token solo pasan el login y el estado.
const RUTAS_SIN_TOKEN = /^\/api\/(auth\/login|health)\/?(\?|$)/
const CON_TOKEN = /^(token|bearer) \S+$/i

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  server: {
    allowedHosts: ['.ngrok-free.app', '.ngrok-free.dev', '.ngrok.app', '.devtunnels.ms'],
    proxy: {
      '/api': {
        target: 'http://127.0.0.1:8010',
        changeOrigin: true,
        // Un token inventado lo rechaza el backend; devolver false responde 404
        bypass: (req) =>
          RUTAS_SIN_TOKEN.test(req.url) || CON_TOKEN.test(req.headers.authorization || '')
            ? undefined
            : false,
      },
    },
  },
})
