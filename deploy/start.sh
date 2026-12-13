#!/bin/sh
# Tek kapsül: üyelik sunucusu arka planda (root olmayan kullanıcı, port açıkça 8080: Coolify kapsüle PORT=80 verir,
# nginx'le çakışmasın), düşerse 3 sn sonra yeniden başlar; nginx ön planda.
(
  cd /srv || exit 1
  while true; do
    PORT=8080 su-exec app node src/index.mjs
    echo "[start] üyelik sunucusu durdu (çıkış $?); 3 sn sonra yeniden" >&2
    sleep 3
  done
) &
exec nginx -g 'daemon off;'
