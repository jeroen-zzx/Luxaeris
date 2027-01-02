# Luxaeris

**Satin bronze on frosted glass for your whole phone.** *Lux aeris* is Latin for "light of bronze".

![Two dozen icons of thin bronze lines on dark glass](docs/images/icons.png)

- **11,773 icons** with straight ends and sharp corners. Apps without one can be listed in the app and shared.
- **Colours without codes**: the app makes a photo in the right colours, from which Theme Park makes the theme.
- **Your own photo** under the light: a band of light slides over it as you tilt the phone. Or turn the contours in it into bronze lines, along which the light runs: everywhere, on
  the person in it or around one spot, with the photo itself as sharp or as soft as you like. It stays inside the app.
- **Depth in that photo**: whoever is in it comes away from the background as you tilt the phone. The app cuts the person out
  by itself, on the phone, without internet.
- **The night as you like it**: dimmed, candlelight, black and white, only the bronze, almost dark or black. From sunset to
  sunrise, or between hours you set.
- **One look**: what you change under Graphics also changes in FotoSlide, Salustua, Libratua and Lectaeris, unless you switch that off.
- **The own colours of each app**, if you like, as light through the glass: from one or more corners, from the centre, as a
  sheen, along the edge or in the bronze, as strong as you want, in all colours or only the main one. Luxaeris then makes a
  second icon pack on the phone itself, for the apps that are on it.
- **A wallpaper that catches the light**, if you like: a bronze line that shines along with the sun and with how you hold the
  phone. For the home screen, the lock screen or both, and the app shows what each of them has. Android only lets its own
  window set a moving one; a still one goes straight to the screen you choose. You can also keep your own.
- **An image of its own for each screen**, also on phones that only put a moving wallpaper on both: the wallpaper itself sees
  whether the phone is locked and shows what belongs there.
- **Colour codes** for the quick panel and the keyboard.
- **No account, no internet.** To set a wallpaper is allowed without asking. Only for an icon pack with your own choice of
  colours does Android ask whether Luxaeris may install apps, and then each time whether that pack may be installed.
  The place of the sun follows from your time zone.

Made for a Galaxy Z Fold 7 with Samsung's own Theme Park, folded and unfolded. The icons are also offered to other launchers
that take icon packs. Early days: tried in an emulator, not yet proven on every phone.

## Installing

- **With updates**: add `https://github.com/jeroen-zzx/Luxaeris` to [Obtainium](https://github.com/ImranR98/Obtainium).
- **By hand**: take the APK from the [latest release](https://github.com/jeroen-zzx/Luxaeris/releases/latest).

Needs Android 14 or later. In English and Dutch. The app itself explains, step by step, how to apply everything.

## How it is made

- `Fold.kt`, `Look.kt`, `Materials.kt`: from Salustua. The shaders and the light are the same letter for letter.
- `Wallpaper.kt`: the bronze line as a wallpaper, lit by the sun and the rotation sensor.
- `Photo.kt`, `Contours.kt`: the own photo, and the lines in it. A face is found with the detector in Android itself.
- `Cutout.kt`: finds the person in a photo with MODNet, and makes up what is behind.
- `Night.kt`: what the wallpaper becomes at night, and when.
- `Screens.kt`: what goes on the home and the lock screen, and what came of it.
- `Glyphs.kt`: draws the icons on the graphics chip with the same shader library, with or without the colours of the app.
- `Pack.kt`, `Apk.kt`, `Colours.kt`: make, sign and install an icon pack on the phone. It holds only pictures, no code. The
  key for it stays in the Android Keystore of the phone.
- `RenderIcons.kt` (debug only): draws the icons that come with the app.
- `tools/pack.py`: the empty icon pack that the app fills in.
- `tools/icons.py`: line drawings to sharp corners, and which app gets which icon.
- `tools/signs.py`: symbols of our own for popular apps that have no drawing in Lawnicons.

## Making the icons again

    python3 tools/icons.py glyphs app/src/main/assets/glyphs.txt    # and install the debug app
    adb shell am start -n io.github.jeroenzzx.luxaeris.debug/io.github.jeroenzzx.luxaeris.RenderIcons
    adb exec-out run-as io.github.jeroenzzx.luxaeris.debug cat files/icons.zip > icons.zip    # when logcat says done
    python3 tools/icons.py pack icons.zip    # or add, for only a few new ones

Needs the debug app and an emulator with a graphics chip. Then `./gradlew :app:assemblePreview` for the phone.

## Licence

GPL-3.0, see [LICENSE](LICENSE). The line drawings come from [Lawnicons](https://github.com/LawnchairLauncher/lawnicons)
(Apache License 2.0, see `third_party/lawnicons`), the typeface is Outfit (OFL, see `third_party/outfit`). People are
found with [MODNet](https://github.com/ZHKKKe/MODNet), run by Google's LiteRT (both Apache License 2.0, see `third_party/modnet` and
`third_party/litert`). Logos belong to
their owners; this project has no tie with them or with Samsung.
