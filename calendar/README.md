# Calendar

A patch for the ROM's own calendar (`org.lineageos.etar`), which draws its grid by hand. An [overlay](../vendor/material-overlays) can change the colours but not the shapes, so the patch does this:

- events and the marks in the agenda have round corners
- today is a filled circle around its number, without a coloured cell
- the current time is a thin line with a dot, in the colour of the wallpaper
- grid texts use the font of the system

```
calendar/build.sh Etar.apk SMALI_DIR out.apk
```

Needs the same tools as the [dialer](../dialer/README.md#build), and `ANDROID_HOME` with the folder of the Android SDK. The input is the ROM's `/product/app/Etar/Etar.apk`; `patches/` holds the smali diff, `src/` the added code. The APK comes out aligned and unsigned. Sign it with the `release` key of your build, or Android refuses it as an update of the installed one.

`rom/test/added-code.sh calendar out.apk` then checks that every call of the patch is in the APK, and the code it calls.
