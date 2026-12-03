import { defineConfig } from '@vben/vite-config';
export default defineConfig(async () => ({
  application: {},
  vite: {
    resolve: { dedupe: ['vue-router'] },
    server: {
      proxy: {
        '/api': { changeOrigin: true, target: 'http://localhost:8081' },
        '/uploads': { changeOrigin: true, target: 'http://localhost:8081' },
      },
    },
  },
}));
