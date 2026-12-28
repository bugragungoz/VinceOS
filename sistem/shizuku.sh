# /product/etc/vince/shizuku.sh
# init'in açtığı dosyaları system_server kullanamaz; pm yanıt versin diye baştan açılır.
exec </dev/null >/data/local/tmp/vince-shizuku.log 2>&1
paket=moe.shizuku.privileged.api
# init, bu betik bitince alt süreçleri de kapatır; bu yüzden döngü hiç bitmez.
# Sunucu ölürse ya da Shizuku sonradan kurulursa bir dakika içinde başlatılır.
# Hiç başlamasın isteniyorsa Shizuku uygulamasını devre dışı bırakmak yeter.
while :; do
    if ! pidof shizuku_server >/dev/null; then
        yol=$(pm path $paket | head -n 1)
        yol=${yol#package:}
        baslatici=${yol%/base.apk}/lib/arm64/libshizuku.so
        if [ -n "$yol" ] && [ -x "$baslatici" ] && [ -n "$(pm list packages -e $paket)" ]; then
            echo "$(date) başlatılıyor"
            "$baslatici"
        fi
    fi
    sleep 60
done
