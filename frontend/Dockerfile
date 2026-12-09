FROM node:22-alpine AS build

WORKDIR /workspace

# 项目锁定 pnpm 版本，确保本机、CI 与镜像构建使用同一包管理器。
RUN npm install --global pnpm@11.16.0

# 教程页面把真实后端文件作为 ?raw 源码导入，因此构建上下文需包含 backend/。
# pnpm workspace 本身位于 frontend/，后端源码放在同级目录以保持导入路径有效。
COPY frontend/ frontend/
COPY backend/ backend/
COPY deploy/ deploy/
COPY README.md README.md
WORKDIR /workspace/frontend
RUN CI=true pnpm install --frozen-lockfile
RUN pnpm -F @vben/web-antd build

# 只把静态产物放入 Nginx 运行镜像，不把 Node、pnpm 和源码带到生产镜像。
FROM nginxinc/nginx-unprivileged:stable-alpine AS runtime
ENV API_UPSTREAM=host.docker.internal:8081
COPY --from=build /workspace/frontend/apps/web-antd/dist /usr/share/nginx/html
COPY frontend/deploy/default.conf.template /etc/nginx/templates/default.conf.template
EXPOSE 8080
