# Turkish texts

Texts that apps on the phone lack in Turkish, one file per app. `build.sh` turns each into a small resource overlay for `/product/overlay`. The apps themselves are not changed.

```
translations/build.sh "$ANDROID_HOME/platforms/android-36/android.jar" translations-out
```

Needs `aapt2` in `PATH`. The APKs come out unsigned; sign them with any key of your own, the same one every time. They work only as part of the system.

If an app renames a text, that text falls back to English.

## Licenses

The texts follow the license of the app they belong to: Material Files and Etar [GPL-3.0](licenses/GPL-3.0.txt), the camera [MIT](licenses/MIT-GrapheneOS-Camera.txt), the others Apache-2.0 like this repo.
