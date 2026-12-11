/// <reference types="vitest/config" />
import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// En desarrollo, /api se reenvía al backend de Spring Boot: el navegador ve un solo origen
// y no hace falta CORS. En producción la URL del backend llega en VITE_API_URL.
// Si el puerto 8080 está ocupado por otro programa, arranca el backend en otro puerto
// y define BACKEND_URL (por ejemplo http://localhost:8081) antes de npm run dev.
const backend = process.env.BACKEND_URL ?? 'http://localhost:8080'

export default defineConfig({
  plugins: [react(), tailwindcss()],
  server: {
    port: 5173,
    proxy: {
      '/api': {
        target: backend,
        changeOrigin: true,
        configure: (proxy) => {
          // Nuestro backend responde 401 con "WWW-Authenticate: Bearer". Si quien responde en ese
          // puerto es otro programa con autenticación Basic, el navegador abriría su ventana nativa
          // de usuario y contraseña: se quita la cabecera para que el error se vea en la página.
          proxy.on('proxyRes', (respuesta) => {
            const desafio = respuesta.headers['www-authenticate']
            if (desafio && /basic/i.test(String(desafio))) {
              delete respuesta.headers['www-authenticate']
              respuesta.headers['x-agenda-aviso'] = 'respuesta-de-otro-servidor'
            }
          })
        },
      },
    },
  },
  test: {
    environment: 'jsdom',
    globals: true,
    setupFiles: ['./src/pruebas/configuracion.ts'],
    css: false,
  },
})
