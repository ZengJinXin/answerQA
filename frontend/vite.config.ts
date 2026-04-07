import { defineConfig, loadEnv } from "vite";
import vue from "@vitejs/plugin-vue";
import path from "path";

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), "");
  const base = env.VITE_BASE_PATH || "/smart-qa/";
  return {
    base,
    plugins: [vue()],
    resolve: {
      alias: { "@": path.resolve(__dirname, "src") },
    },
    server: {
      port: 5173,
      proxy: {
        "/api": {
          target: env.VITE_PROXY_TARGET || "http://127.0.0.1:9091",
          changeOrigin: true,
        },
      },
    },
    // 与生产 Nginx（9090 静态 + /api 反代 9091）行为一致，便于本机无 Nginx 时验收
    preview: {
      port: 9090,
      strictPort: true,
      proxy: {
        "/api": {
          target: env.VITE_PROXY_TARGET || "http://127.0.0.1:9091",
          changeOrigin: true,
        },
      },
    },
  };
});
