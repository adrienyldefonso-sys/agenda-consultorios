# syntax=docker/dockerfile:1
# Frontend para el docker-compose completo: se compila con Node y se sirve con Nginx,
# que además reenvía /api al backend (mismo origen, sin CORS).
#   docker build -t agenda-frontend frontend-react

FROM node:22-alpine AS compilacion
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY . .
RUN npm run build

FROM nginx:1.29-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=compilacion /app/dist /usr/share/nginx/html
EXPOSE 80
