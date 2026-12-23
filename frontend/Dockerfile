# syntax=docker/dockerfile:1
# Frontend image (Docker Compose and Azure Container Apps): static Vite build served by nginx, which also routes /api/** to the
# backend services (same rules as the Vite dev proxy, see proxy-routes.js). Build context: ./frontend

FROM node:24-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY . .
RUN npm run build

FROM nginx:1.29-alpine
# Upstreams are resolved per request, so a missing service (e.g. Reservation not yet integrated)
# yields 502 for its routes instead of preventing nginx from starting.
# Defaults match docker-compose.yml. On Azure Container Apps set the *_UPSTREAM variables to the internal app
# URLs and NGINX_RESOLVER=auto (see docs/DEPLOYMENT_AZURE.md).
ENV STATION_UPSTREAM=http://station-service:8080 \
    RESERVATION_UPSTREAM=http://reservation-service:8082 \
    CHARGING_UPSTREAM=http://charging-service:8083 \
    BILLING_UPSTREAM=http://billing-service:8084 \
    NGINX_RESOLVER=127.0.0.11
COPY --chmod=0755 nginx/15-resolver.envsh /docker-entrypoint.d/15-resolver.envsh
COPY nginx/default.conf.template /etc/nginx/templates/default.conf.template
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 80
HEALTHCHECK --interval=10s --timeout=3s --retries=5 CMD wget -qO- http://127.0.0.1/healthz || exit 1
