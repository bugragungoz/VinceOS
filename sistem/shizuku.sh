# /product/etc/vince/shizuku.sh
# init'in açtığı dosyaları system_server kullanamaz; pm yanıt versin diye baştan açılır.
exec </dev/null >/data/local/tmp/vince-shizuku.log 2>&1
yol=$(pm path moe.shizuku.privileged.api | head -n 1)
yol=${yol#package:}
baslatici=${yol%/base.apk}/lib/arm64/libshizuku.so
if [ -z "$yol" ] || [ ! -x "$baslatici" ]; then
    echo "Shizuku kurulu değil: $yol"
    exit 0
fi
pidof shizuku_server || "$baslatici"
# Sunucu adını başladıktan biraz sonra alır.
for i in 1 2 3 4 5 6 7 8 9 10; do pidof shizuku_server >/dev/null && break; sleep 1; done
# init, bu betik bitince alt süreçleri de kapatır; sunucu yaşadıkça bekle.
while pidof shizuku_server >/dev/null; do sleep 600; done
