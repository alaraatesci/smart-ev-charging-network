# syntax=docker/dockerfile:1
# Frontend image for Docker Compose: static Vite build served by nginx, which also routes /api/** to the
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
ENV STATION_UPSTREAM=http://station-service:8080 \
    RESERVATION_UPSTREAM=http://reservation-service:8080 \
    CHARGING_UPSTREAM=http://charging-service:8080 \
    BILLING_UPSTREAM=http://billing-service:8080 \
    NGINX_RESOLVER=127.0.0.11
COPY nginx/default.conf.template /etc/nginx/templates/default.conf.template
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 80
HEALTHCHECK --interval=10s --timeout=3s --retries=5 CMD wget -qO- http://127.0.0.1/healthz || exit 1
