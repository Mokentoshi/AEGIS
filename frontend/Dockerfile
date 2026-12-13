FROM node:24-bookworm-slim AS build
WORKDIR /web
COPY package*.json ./
RUN npm ci
COPY . .
ENV API_ORIGIN=http://api:8080 NEXT_TELEMETRY_DISABLED=1
RUN npm run build
FROM node:24-bookworm-slim
WORKDIR /web
ENV NODE_ENV=production API_ORIGIN=http://api:8080 NEXT_TELEMETRY_DISABLED=1
COPY --from=build --chown=node:node /web /web
USER node
CMD ["node","node_modules/next/dist/bin/next","start","-H","0.0.0.0"]
