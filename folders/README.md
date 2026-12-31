# Folder picker

Apps that ask for a folder get Material Files instead of Android's own picker, so the phone has one file manager. Material Files can choose a folder but tells only itself which one; it stays as its author released it.

This small app stands between the two:

1. It takes the request and opens Material Files, in the folder the app wants to start in.
2. It asks the storage provider of Android whether the folder may be shared. The whole storage, `Download` and `Android` may not, as with Android's picker.
3. It asks the user, with the name of the app and the full path. No other app can draw over the question.
4. It hands the folder out through Android's storage provider, with the rights Android's picker gives.

Android's picker opens instead if Material Files itself asks for a folder, if the chosen place belongs to another app such as a cloud, or if the switch for Material Files is off in Vince.

```
ANDROID_HOME=... folders/build.sh VinceFolders.apk
```

The APK comes out unsigned. It needs the permission `MANAGE_DOCUMENTS`, which Android gives only to apps with the platform key of the ROM. [`rom/build.sh`](../rom/README.md#folder-picker) puts it into `/product/priv-app`.

## Tested

On the phone, 31 December 2026: choosing, refusing and cancelling; names with spaces, `%`, `#`, Turkish letters and emoji; writing and reading in the folder; a folder outside it stays closed; the right is still there after a restart; a change to the light theme while the question is open; the switch in Vince; a request of Material Files itself. `FolderIdTest` runs with every build and covers paths with `..` and other volumes.

Not tested: SD cards and USB sticks, and the start folder for a whole volume or a file (1 January 2027).
