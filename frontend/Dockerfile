ARG BUILD_IMAGE=node:22-bookworm-slim
ARG RUNTIME_IMAGE=nginxinc/nginx-unprivileged:1.30-alpine
FROM ${BUILD_IMAGE} AS build
WORKDIR /workspace
COPY frontend/package*.json ./
RUN npm ci --ignore-scripts
COPY frontend/ ./
ARG PUBLIC_LOGIN_MODE=oidc
ARG VITE_OIDC_AUTHORITY
ARG VITE_OIDC_CLIENT_ID
ARG VITE_OIDC_SCOPE="openid profile"
ARG VITE_DEPLOYMENT_LABEL="PRODUCTION — REMEDIATION DISABLED"
RUN VITE_AUTH_MODE="${PUBLIC_LOGIN_MODE}" VITE_OIDC_AUTHORITY="${VITE_OIDC_AUTHORITY}" VITE_OIDC_CLIENT_ID="${VITE_OIDC_CLIENT_ID}" VITE_OIDC_SCOPE="${VITE_OIDC_SCOPE}" VITE_DEPLOYMENT_LABEL="${VITE_DEPLOYMENT_LABEL}" npm run build
FROM ${RUNTIME_IMAGE}
USER root
RUN apk upgrade --no-cache
COPY frontend/nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build --chown=101:101 /workspace/dist /usr/share/nginx/html
USER 101:101
EXPOSE 8080
