import { fileURLToPath, URL } from 'node:url'

import { defineConfig, loadEnv } from 'vite'
import vue from '@vitejs/plugin-vue'
import vueDevTools from 'vite-plugin-vue-devtools'

// https://vite.dev/config/
export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '')

  return {
    plugins: [vue(), vueDevTools()],
    resolve: {
      alias: {
        '@': fileURLToPath(new URL('./src', import.meta.url)),
      },
    },
    server: {
      proxy: {
        // 브라우저는 화면과 같은 주소로 요청하고, 개발 서버가 백엔드로 넘긴다.
        '/api': {
          target: env.API_PROXY_TARGET || 'http://localhost:8080',
          // Host를 화면 주소 그대로 둔다. 바꾸면 Origin과 달라져 백엔드가 CORS 요청으로 보고 막는다.
          changeOrigin: false,
        },
      },
    },
  }
})
