# Construction de l'interface (production)
FROM node:24-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY . .
RUN npx ng build --configuration production

# Service : Caddy sert l'interface, relaie /api vers le serveur et gère le HTTPS automatiquement.
FROM caddy:2-alpine
COPY --from=build /app/dist/jobagent-frontend/browser /srv
COPY Caddyfile /etc/caddy/Caddyfile
