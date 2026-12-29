# system_server cannot use the files init opened; pm needs these to answer.
exec </dev/null >/data/local/tmp/vince-shizuku.log 2>&1
pkg=moe.shizuku.privileged.api
sh /product/etc/vince/compile.sh &
# init kills the children when this script ends, so it never does.
# To stop Shizuku for good, disable the Shizuku app.
while :; do
    if ! pidof shizuku_server >/dev/null; then
        apk=$(pm path $pkg | head -n 1)
        apk=${apk#package:}
        starter=${apk%/base.apk}/lib/arm64/libshizuku.so
        if [ -n "$apk" ] && [ -x "$starter" ] && [ -n "$(pm list packages -e $pkg)" ]; then
            echo "$(date) starting"
            "$starter"
        fi
    fi
    sleep 15
done
