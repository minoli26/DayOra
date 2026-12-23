# ---- Build stage ----
FROM node:22-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY . .
ARG VITE_API_URL=""
ENV VITE_API_URL=$VITE_API_URL
RUN npm run build

# ---- Runtime stage: static files + reverse proxy for /api ----
FROM nginx:1.27-alpine
# The nginx image fills in the two variables at start; nginx's own $variables stay untouched
# BACKEND_ORIGIN: the backend container (Docker Compose), or 127.0.0.1:8080 when both run in one AWS ECS task (E00)
ENV NGINX_ENVSUBST_FILTER=^(STORAGE_ORIGIN|TRUSTED_PROXY|BACKEND_ORIGIN)$ STORAGE_ORIGIN="" TRUSTED_PROXY=127.0.0.1 \
    BACKEND_ORIGIN=http://backend:8080
COPY nginx.conf /etc/nginx/templates/default.conf.template
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 80
HEALTHCHECK --interval=15s --timeout=3s --retries=5 CMD wget -qO- http://127.0.0.1/ >/dev/null || exit 1
