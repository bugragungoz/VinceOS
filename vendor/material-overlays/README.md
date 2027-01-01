# Material 3 for the system and its older apps

Some apps of LineageOS still have fixed colours or no dark theme. These overlays give them the wallpaper colours of Android, in light and dark. The apps themselves are not changed.

| Folder | App | What changes |
|---|---|---|
| `contacts` | Contacts | Colours, top bar, menu, square add button, no black strip behind the navigation bar |
| `emergency` | Emergency information | Colours, dark theme |
| `calendar` | Calendar | All colours, buttons of the editor. Shapes come from the [patch](../../calendar) |
| `dialer` | Phone | Colours, buttons, switches of the settings page |
| `launcher` | Home screen | Background of the recent apps |
| `systemui` | System interface | Power menu with room for the full names |
| `fmradio` | FM radio | Colours, dark theme |
| `updater` | System updates | Colour of the header and of the moving shapes |
| `recorder` | Recorder | Font of the title |
| `permissions` | Security and permission pages | Font of the titles, and the question for a permission in the dark theme |
| `android` | Android itself | Corners of the sheet that asks which app to use, and the calm palette for a phone where none was chosen |
| `files` | Files | Turns on the app's own Material 3 design |

`manager` gives the file manager, Material Files, the short English name "Files". `appcompat`, `buttons` and `font` are shared: the light or dark base theme, button texts in normal letters, and the font of the system instead of Roboto. `font` also goes to Gallery, Music, Calculator, Clock, Camera, the file manager, SD Maid SE and the setup wizard. `list` says which app gets what.

The moving shapes in `updater/raw` are the animation of the LineageOS Updater (Apache-2.0) with another colour.

```
vendor/material-overlays/build.sh android.jar out
```

Themed icons and long names in the app drawer are not overlays but a [patch](../../rom/source/patches/launcher3) for the home screen.

The APKs come out unsigned. Android accepts the ones for Files and the permission pages only from the system partitions.

An overlay cannot name a style of the app as a parent. The base theme works because the lowest AppCompat style is empty and has a parent in Android itself.

An overlay with its own layouts or attributes needs `xml/overlays.xml`, a list of every name it shares with the app. Without it a style that sets an attribute of the app is ignored as a whole.
