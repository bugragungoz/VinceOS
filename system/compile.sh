# Android compiles an app only after it has a usage profile. Most of the ROM's
# apps never get one and run uncompiled, so compile what the user opens.
# Only on the charger and with the screen off: the phone is slower while it compiles.
idle() { dumpsys battery | grep -q "powered: true" && dumpsys power | grep -qE "mWakefulness=(Asleep|Dozing)"; }
sleep "${1:-300}"
until idle; do sleep 300; done
raw=$(dumpsys package dexopt | while read -r a b _; do
    case "$a $b" in
    \[*\]" ") p=${a#\[}; p=${p%\]} ;;
    "arm64: [status=verify]" | "arm64: [status=run-from-apk]") echo "$p" ;;
    esac
done | sort -u)
used="com.android.intentresolver com.android.packageinstaller com.android.certinstaller
com.android.credentialmanager com.android.externalstorage com.android.photopicker
com.android.providers.calendar com.android.settings.intelligence com.android.printspooler
com.android.captiveportallogin com.android.soundpicker com.android.carrierconfig
org.lineageos.lineageparts org.lineageos.lineagesettings org.lineageos.settings
org.lineageos.profiles com.android.wallpaper com.android.launcher3 com.android.systemui
com.android.storagemanager
org.lineageos.audiofx com.android.privatespace com.android.vpndialogs org.codeaurora.ims com.qualcomm.qti.ims com.android.mms.service
$(cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.LAUNCHER |
    sed -n 's|^ *\([a-zA-Z0-9_.]*\)/.*|\1|p' | sort -u)"
for p in $raw; do
    case $p in com.google.android.gms | com.android.vending) continue ;; esac
    for u in $used; do
        [ "$p" = "$u" ] || continue
        until idle; do sleep 300; done
        echo "$(date) compile $p: $(cmd package compile -m speed -f "$p" 2>&1 | tail -n 1)"
        break
    done
done
