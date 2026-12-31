# Material 3 for the system and its older apps

Some apps of LineageOS still have fixed colours or no dark theme. These overlays give them the wallpaper colours of Android, in light and dark. The apps themselves are not changed.

| Folder | App | What changes |
|---|---|---|
| `contacts` | Contacts | Colours, top bar, menu, square add button |
| `emergency` | Emergency information | Colours, dark theme |
| `calendar` | Calendar | Colours of the grid and of today, buttons of the editor |
| `dialer` | Phone | Buttons |
| `launcher` | Home screen | Background of the recent apps |
| `systemui` | System interface | Power menu with room for the full names |
| `fmradio` | FM radio | Colours, dark theme |
| `updater` | System updates | Colour of the header |
| `files` | Files | Turns on the app's own Material 3 design |

`appcompat` and `buttons` are shared: the light or dark base theme, and button texts in normal letters. `list` says which app gets what.

```
vendor/material-overlays/build.sh android.jar out
```

Themed icons and long names in the app drawer are not overlays but a [patch](../../rom/source/patches/launcher3) for the home screen.

The APKs come out unsigned. Android accepts the one for Files only from the system partitions.

An overlay cannot name a style of the app as a parent. The base theme works because the lowest AppCompat style is empty and has a parent in Android itself.
