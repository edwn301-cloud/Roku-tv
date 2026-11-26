# Personal TV Home

A home screen (launcher) for Android TV and Google TV, written in Kotlin with Compose for TV.
Its look is "Scenic Glass": clear scenic photography, a floating glass dock, Inter type and
spring-based motion.

> **Status: work in progress, not yet compiled.** The code is written but has not been built
> or run on a device. Only the plain logic is tested (`app/src/test/.../core`, 18 passing tests).

## What's here

- **Home**: full-screen wallpaper, quiet weather at top left, clock and one glass Settings
  button at top right, and a wide glass dock of full-artwork app tiles (144 x 84 dp) with
  All Apps at the end. The focused app's name appears beneath the dock, never inside it.
- **Settings panel**: a rounded glass side panel. The TV's own settings come first, then
  Home, Discover, My Space, Apps, Search, Wallpapers and Appearance.
- **Apps**: a spacious grid of full-artwork tiles with names beneath. Press and hold an app
  for options (add to the dock, move it, app info, uninstall).
- **Discover** and **My Space**: titles your apps share with the TV, saved titles and collections.
- **Music player**: the album artwork, softly blurred, fills the screen behind glass controls.
- **Wallpapers**: four original rendered scenes, your own photos, or a new scene every day.

## Build

Needs the Android SDK (Android Studio installs it). From this folder:

```sh
./gradlew :app:assembleRelease      # app/build/outputs/apk/release/app-release.apk
./gradlew :app:testDebugUnitTest    # unit tests, plus screenshots in app/build/screenshots
```

The release build is signed with the debug key so you can sideload it straight away.

## Install and make it the home screen

```sh
adb connect <tv-ip>
adb install app/build/outputs/apk/release/app-release.apk
```

Google TV and Chromecast don't offer a setting to change the home app. Pressing Home may show a
chooser if more than one home app is installed; otherwise it needs a tool like a button
remapper, or disabling the stock launcher with adb (reversible, at your own risk).

To let the music player see what's playing:

```sh
adb shell cmd notification allow_listener com.personaltv.home/com.personaltv.home.media.MediaListenerService
```

## Credits

Inter is by Rasmus Andersson and contributors, under the SIL Open Font License
(`app/src/main/assets/licenses/Inter-OFL.txt`). The wallpapers were rendered for this project.
