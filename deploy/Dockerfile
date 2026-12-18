FROM node:22-alpine AS shop
WORKDIR /shop
COPY mall-shop/package*.json ./
RUN npm ci --no-audit --no-fund
COPY mall-shop/ ./
RUN npm run build

FROM node:22-alpine AS admin
WORKDIR /admin
COPY mall-admin/package*.json ./
RUN npm ci --no-audit --no-fund
COPY mall-admin/ ./
RUN npm run build

FROM nginx:alpine
COPY deploy/nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=shop /shop/dist/ /usr/share/nginx/html/
COPY --from=admin /admin/dist/ /usr/share/nginx/html/admin/
