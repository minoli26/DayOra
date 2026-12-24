# The whole of DayOra in one image: web app, API, database, cache, file storage and test inbox.
#   docker compose up -d --build        -> http://localhost:3000
# (backend/Dockerfile and frontend/Dockerfile are only for the AWS deployment, where the database, cache and
# file storage are managed services.)

# ---- Web app ----
FROM node:22-alpine AS web
WORKDIR /app
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY frontend/ .
RUN npm run build

# ---- API ----
FROM maven:3.9-eclipse-temurin-21 AS api
WORKDIR /app
COPY backend/pom.xml .
RUN mvn -B -q dependency:go-offline
COPY backend/src ./src
RUN mvn -B -q package -DskipTests

FROM eclipse-temurin:21-jre-jammy AS java
FROM chrislusf/seaweedfs:latest AS storage
FROM axllent/mailpit:latest AS mail

# ---- Everything together, on top of PostgreSQL 16 + pgvector (Debian) ----
FROM pgvector/pgvector:pg16
# Tesseract reads receipts (E08-05); supervisor starts and watches the programs
RUN apt-get update \
    && apt-get install -y --no-install-recommends nginx redis-server supervisor tesseract-ocr curl gettext-base \
    && rm -rf /var/lib/apt/lists/* /etc/nginx/sites-enabled/default \
    && useradd --system --create-home dayora
COPY --from=java /opt/java/openjdk /opt/java/openjdk
COPY --from=storage /usr/bin/weed /usr/local/bin/weed
COPY --from=mail /mailpit /usr/local/bin/mailpit
COPY --from=api /app/target/dayora-backend-*.jar /app/app.jar
COPY --from=web /app/dist /usr/share/nginx/html
COPY frontend/nginx.conf /etc/nginx/dayora.conf.template
COPY docker/supervisord.conf /etc/supervisor/supervisord.conf
COPY docker/bin/ /usr/local/bin/
RUN chmod 755 /usr/local/bin/dayora-* /usr/local/bin/demo-seed /usr/local/bin/evaluate

# All data is kept in the one volume of the PostgreSQL image: db/ (database) and files/ (uploads)
ENV JAVA_HOME=/opt/java/openjdk \
    PGDATA=/var/lib/postgresql/data/db \
    POSTGRES_DB=dayora POSTGRES_USER=dayora POSTGRES_PASSWORD=dayora \
    DB_URL=jdbc:postgresql://127.0.0.1:5432/dayora DB_USER=dayora DB_PASSWORD=dayora \
    REDIS_HOST=127.0.0.1 REDIS_PORT=6379 \
    MAIL_HOST=127.0.0.1 MAIL_PORT=1025 \
    S3_ENDPOINT=http://127.0.0.1:9000 S3_PUBLIC_ENDPOINT=http://localhost:9000 \
    FRONTEND_URL=http://localhost:3000 \
    TRUSTED_PROXY=127.0.0.1

# 80 web app, 8080 API docs, 9000 uploaded files, 8025 test inbox
EXPOSE 80 8080 9000 8025
STOPSIGNAL SIGTERM
HEALTHCHECK --interval=10s --timeout=5s --start-period=90s --retries=6 \
  CMD curl -fsS -o /dev/null http://127.0.0.1/api/health || exit 1
ENTRYPOINT []
CMD ["supervisord", "-n", "-c", "/etc/supervisor/supervisord.conf"]
