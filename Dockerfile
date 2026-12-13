# Saat Tarih tek kapsül (standart 5.70, 12 Aralık 2026): statik site (nginx, port 80; time.bumba.tr, saat.bumba.tr) ve
# üyelik sunucusu (Node, 127.0.0.1:8080; hesap.time.bumba.tr nginx'ten iletilir). Bağlam deponun kökü.
# Node sürümü sabit (standart, Altyapı kuralı); derleme aşamalarında NODE_ENV verilmez.

# 1) Site: depodakiyle derlenir, bağımlılık indirilmez
FROM node:22.23.4-alpine AS build
WORKDIR /app
COPY . .
ARG SITE_ORIGIN
ARG UMAMI_ID
RUN node build.mjs

# 2) Üyelik sunucusu: bağımlılıklar kilit dosyasından, geliştirme bağımlılıkları olmadan
FROM node:22.23.4-alpine AS server
WORKDIR /srv
COPY server/package.json server/package-lock.json ./
RUN npm ci --omit=dev --ignore-scripts && npm cache clean --force
COPY server/src ./src
COPY server/i18n ./i18n
COPY server/data ./data
COPY server/web ./web
# Panelin sürüm tarihi (UTC, derleme anı)
RUN date -u +%Y-%m-%dT%H:%M:%SZ > BUILD_DATE

# 3) Çalışma imajı: nginx + aynı sürümün node ikilisi
FROM nginx:1.27-alpine
RUN apk add --no-cache libstdc++ su-exec && adduser -D -H -s /sbin/nologin app
COPY --from=server /usr/local/bin/node /usr/local/bin/node
COPY --from=server /srv /srv
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY deploy/hesap.conf /etc/nginx/conf.d/hesap.conf
COPY --from=build /app/dist /usr/share/nginx/html
COPY deploy/start.sh /start.sh
ENV NODE_ENV=production
EXPOSE 80
# nginx ve Node birlikte yoklanır; /canli veritabanına gitmez (veritabanı kısa süre kapanınca site düşmesin)
HEALTHCHECK --interval=30s --timeout=5s --start-period=30s CMD wget -qO- --header "Host: hesap.time.bumba.tr" http://127.0.0.1/canli >/dev/null || exit 1
CMD ["/start.sh"]
