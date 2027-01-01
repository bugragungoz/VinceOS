# Calculator

A patch for the ROM's own calculator (`com.android.calculator2`). It opens with the basic keys only, and the digits get the room of the scientific ones. "Advanced functions" in the menu brings them back and is remembered. Held sideways, the calculator always shows every key.

```
calculator/build.sh ExactCalculator.apk SMALI_DIR out.apk
```

Needs the same tools as the [dialer](../dialer/README.md#build), and `ANDROID_HOME` with the folder of the Android SDK. The input is the ROM's `/product/app/ExactCalculator/ExactCalculator.apk`; `patches/` holds the smali diff, `src/` the added code. The APK comes out aligned and unsigned. Sign it with the `release` key of your build, or Android refuses it as an update of the installed one.

`rom/test/added-code.sh calculator out.apk` then checks that every call of the patch is in the APK, and the code it calls.
