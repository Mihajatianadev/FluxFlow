import { defineConfig } from 'vite'
__IMPORT__

// lancer.ps1 donne l'adresse du serveur PHP dans DEVFLOW_API.
export default defineConfig({
  plugins: [__PLUGIN__],
  server: {
    host: '127.0.0.1',
    proxy: {
      '/api': {
        target: process.env.DEVFLOW_API,
        headers: { 'X-Api': '1' },
        rewrite: (chemin) => chemin.replace(/^\/api/, '') || '/',
      },
    },
  },
})
