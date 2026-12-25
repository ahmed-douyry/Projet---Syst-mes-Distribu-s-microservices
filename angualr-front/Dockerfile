FROM node:22.22.0-alpine AS build
WORKDIR /workspace/angualr-front
COPY angualr-front/package*.json ./
RUN --mount=type=cache,target=/root/.npm npm ci
COPY angualr-front/ ./
COPY design-system/ ../design-system/
RUN npm run build -- --configuration production

FROM nginx:1.29.4-alpine
RUN apk upgrade --no-cache
COPY angualr-front/nginx.conf /etc/nginx/conf.d/default.conf
COPY angualr-front/docker-entrypoint.d/40-runtime-config.sh /docker-entrypoint.d/40-runtime-config.sh
COPY --from=build /workspace/angualr-front/dist/angualr-front/browser/ /usr/share/nginx/html/
RUN chmod +x /docker-entrypoint.d/40-runtime-config.sh && sed -i -E 's@^[[:space:]]*pid[[:space:]]+[^;]+;@pid /tmp/nginx.pid;@' /etc/nginx/nginx.conf && chown -R nginx:nginx /usr/share/nginx/html /var/cache/nginx
USER nginx
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=3s CMD wget -q -O /dev/null http://127.0.0.1:8080/ || exit 1
