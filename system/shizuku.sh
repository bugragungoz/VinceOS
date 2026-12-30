# system_server cannot use the files init opened; pm needs these to answer.
exec </dev/null >/data/local/tmp/vince-shizuku.log 2>&1
pkg=moe.shizuku.privileged.api
copy=/data/local/tmp/vince-shizuku
sh /product/etc/vince/compile.sh &
# init kills the children when this script ends, so it never does.
# To stop Shizuku for good, disable the Shizuku app.
while :; do
    if ! pidof shizuku_server >/dev/null; then
        apk=$(pm path $pkg | head -n 1)
        apk=${apk#package:}
        # In the ROM the file has another name than in /data.
        starter=${apk%/*}/lib/arm64/libshizuku.so
        if [ -n "$apk" ] && [ -x "$starter" ] && [ -n "$(pm list packages -e $pkg)" ]; then
            echo "$(date) starting"
            # Android lets the server load libraries only from /data, so the copy in the ROM needs them there.
            case $apk in /data/*) ;; *)
                umask 022
                rm -rf $copy
                mkdir -p $copy/lib
                cp -r "${apk%/*}/lib/arm64" $copy/lib/
                ln -s "$apk" $copy/base.apk
                apk=$copy/base.apk
            esac
            "$starter" --apk="$apk"
        fi
    fi
    sleep 15
done
