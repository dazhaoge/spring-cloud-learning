import { defineConfig } from '@vben/vite-config';
import { fileURLToPath } from 'node:url';
import { loadEnv } from 'vite';

export default defineConfig(async ({ mode }) => {
  const env = loadEnv(
    mode,
    fileURLToPath(new URL('.', import.meta.url)),
    'AMAP_',
  );
  const securityCode = env.AMAP_SECURITY_JS_CODE?.trim();
  const webServiceKey = env.AMAP_WEB_SERVICE_KEY?.trim();
  return {
    application: {},
    vite: {
      define: {
        'import.meta.env.VITE_AMAP_PROXY_READY': JSON.stringify(
          String(Boolean(securityCode)),
        ),
        'import.meta.env.VITE_AMAP_DETAILS_READY': JSON.stringify(
          String(Boolean(webServiceKey)),
        ),
      },
      optimizeDeps: { exclude: ['monaco-editor'] },
      resolve: {
        alias: {
          'monaco-editor/min/vs/editor/editor.main.css': fileURLToPath(
            new URL(
              'node_modules/monaco-editor/min/vs/editor/editor.main.css',
              import.meta.url,
            ),
          ),
        },
        dedupe: ['vue-router'],
      },
      server: {
        proxy: {
          '/api': { changeOrigin: true, target: 'http://localhost:8081' },
          '/ws': {
            changeOrigin: true,
            target: 'ws://localhost:8081',
            ws: true,
          },
          '/uploads': { changeOrigin: true, target: 'http://localhost:8081' },
          ...(webServiceKey
            ? {
                '^/_AMapDetails(\\?|$)': {
                  changeOrigin: true,
                  target: 'https://restapi.amap.com',
                  rewrite: (path: string) => {
                    const id =
                      new URL(
                        path,
                        'https://restapi.amap.com',
                      ).searchParams.get('id') ?? '';
                    const params = new URLSearchParams({
                      id: /^[a-z\d]{4,32}$/i.test(id) ? id : '',
                      key: webServiceKey,
                      show_fields: 'business,photos,children,indoor',
                    });
                    return `/v5/place/detail?${params.toString()}`;
                  },
                },
              }
            : {}),
          ...(securityCode
            ? {
                '^/_AMapService/(v3/(assistant/(inputtips|coordinate/convert)|config/district|geocode/(geo|regeo)|place/detail|direction/(driving|walking|transit/integrated))|v4/direction/bicycling|v5/(place/detail|direction/(driving|walking|bicycling|transit/integrated)))(\\?|$)':
                  {
                    changeOrigin: true,
                    target: 'https://restapi.amap.com',
                    rewrite: (path: string) => {
                      const url = new URL(
                        path.replace('/_AMapService', ''),
                        'https://restapi.amap.com',
                      );
                      url.searchParams.set('jscode', securityCode);
                      return url.pathname + url.search;
                    },
                  },
              }
            : {}),
        },
      },
      worker: { format: 'es' },
    },
  };
});
