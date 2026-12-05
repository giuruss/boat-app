# Multi-stage build: the first stage compiles the Angular app with Node, the second serves the compiled files
# with nginx, which also forwards the backend's paths (decision records 0005 and 0010).

# --- Build stage ---
FROM node:24-alpine AS build
WORKDIR /workspace

# package.json and package-lock.json first: dependencies are installed again only when they change.
COPY package.json package-lock.json ./
RUN npm ci

COPY . .
# Tests are not run here: they run in GitHub Actions and locally with npm test.
RUN npm run build

# --- Runtime stage ---
# The unprivileged variant runs nginx as a normal user rather than root, and listens on port 8080.
FROM nginxinc/nginx-unprivileged:1.30-alpine

COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /workspace/dist/boat-app/browser/ /usr/share/nginx/html/

EXPOSE 8080
