# syntax=docker/dockerfile:1

# =============================================================================
# Stage 1: Dependencies (Node 20 Alpine)
# =============================================================================
FROM node:20-alpine AS deps

WORKDIR /app

COPY package.json package-lock.json ./
RUN npm ci

# =============================================================================
# Stage 2: Next.js Production Build
# =============================================================================
FROM node:20-alpine AS builder

WORKDIR /app

COPY --from=deps /app/node_modules ./node_modules
COPY . .

ARG NEXT_PUBLIC_API_URL=http://localhost:8081
ARG NEXT_PUBLIC_APTITUDE_API_URL=http://localhost:8082
ARG NEXT_PUBLIC_COMPILER_API_URL=http://localhost:8083
ARG NEXT_PUBLIC_ANALYTICS_API_URL=http://localhost:8084
ARG BACKEND_API_URL=http://localhost:8081

ENV NEXT_PUBLIC_API_URL=${NEXT_PUBLIC_API_URL}
ENV NEXT_PUBLIC_APTITUDE_API_URL=${NEXT_PUBLIC_APTITUDE_API_URL}
ENV NEXT_PUBLIC_COMPILER_API_URL=${NEXT_PUBLIC_COMPILER_API_URL}
ENV NEXT_PUBLIC_ANALYTICS_API_URL=${NEXT_PUBLIC_ANALYTICS_API_URL}
ENV BACKEND_API_URL=${BACKEND_API_URL}
ENV NEXT_TELEMETRY_DISABLED=1

RUN npm run build

# =============================================================================
# Stage 3: Minimal Production Runtime (Non-Root)
# =============================================================================
FROM node:20-alpine AS runner

WORKDIR /app

ENV NODE_ENV=production
ENV NEXT_TELEMETRY_DISABLED=1
ENV PORT=3000
ENV HOSTNAME=0.0.0.0

RUN addgroup -S nodejs && adduser -S nextjs -G nodejs

COPY --from=builder --chown=nextjs:nodejs /app/package.json /app/package-lock.json ./
COPY --from=builder --chown=nextjs:nodejs /app/public ./public
COPY --from=builder --chown=nextjs:nodejs /app/.next ./.next

RUN npm ci --omit=dev && chown -R nextjs:nodejs node_modules

USER nextjs

EXPOSE 3000

HEALTHCHECK --interval=30s --timeout=5s --start-period=30s --retries=3 \
    CMD node -e "fetch('http://127.0.0.1:' + (process.env.PORT || 3000) + '/').then(r => process.exit(r.ok ? 0 : 1)).catch(() => process.exit(1))"

CMD ["sh", "-c", "exec ./node_modules/.bin/next start -H 0.0.0.0 -p \"${PORT:-3000}\""]
