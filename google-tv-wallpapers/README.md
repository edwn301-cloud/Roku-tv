# Google TV wallpaper grabber

`grab_wallpapers.py` connects to a Google TV over your Wi-Fi with adb. It saves the background pictures shown on the home screen into one zip file that you can keep.

It runs on a computer (Mac, Windows or Linux) or on an **Android phone**. The device has to be on the same Wi-Fi network as the TV.

## What you get

The zip file (`google-tv-wallpapers-<date>-<time>.zip`) holds:

| Folder | What's in it |
| --- | --- |
| `screenshots/` | One screenshot for each different background the home screen showed while the script watched it. Works on every TV. The home screen's menus and rows are in the picture too. |
| `cached-images/` | The original full-size picture files, with nothing drawn on top. **Rooted TVs only:** Android keeps the home screen app's files private otherwise. |
| `system-wallpaper/` | Android's own wallpaper files (rooted TVs only). |

## 1. Set up the TV (once)

1. **Turn on developer options:** go to **Settings → System → About**, select **Android TV OS build** and press OK on it 7 times, until the TV says you are a developer.
2. **Turn on debugging:** in **Settings → System → Developer options**:
   - Turn on **USB debugging**. On most Google TVs, such as Chromecast with Google TV, this also allows connections over Wi-Fi.
   - If your TV has **Wireless debugging** instead, turn that on and see "Pairing" below.
3. **Find the TV's IP address:** go to **Settings → Network & Internet** and select your Wi-Fi network. The address looks like `192.168.1.50`.

## 2a. Run it from an Android phone (no computer needed)

1. Install **Termux** from F-Droid (f-droid.org).
2. In Termux, run:
   ```sh
   pkg install android-tools python
   termux-setup-storage
   curl -LO https://raw.githubusercontent.com/edwn301-cloud/Roku-tv/claude/dreamy-meitner-akaxau/google-tv-wallpapers/grab_wallpapers.py
   python grab_wallpapers.py 192.168.1.50
   ```
   `termux-setup-storage` asks for access to your files. Allow it, so the zip is saved to your phone's **Downloads** folder.

## 2b. Run it from a computer

1. Install adb:
   - **Mac:** `brew install android-platform-tools`
   - **Windows:** download "SDK Platform-Tools for Windows" from https://developer.android.com/tools/releases/platform-tools and unzip it next to the script.
   - **Linux:** `sudo apt install adb`
2. Install Python 3 if you don't have it (python.org).
3. Run:
   ```sh
   python3 grab_wallpapers.py 192.168.1.50
   ```
   The zip file is saved in the folder you ran the command from.

## The first connection

The TV asks whether to allow debugging. Tick **Always allow** and choose **OK**; the script waits for you.

**Pairing (TVs with Wireless debugging):**
1. On the TV, choose **Pair device with pairing code**. It shows an address and a 6-digit code.
2. Run the script with the pairing address and code, followed by the address shown on the Wireless debugging screen:
   ```sh
   python3 grab_wallpapers.py --pair 192.168.1.50:41234 123456 192.168.1.50:37000
   ```

## Options

| Option | What it does |
| --- | --- |
| `--minutes 5` | Watch the screen longer to catch more backgrounds (default 3). |
| `--interval 4` | Seconds between screenshots (default 4). |
| `--ambient` | Capture the ambient-mode screensaver photos instead. These have no menus on top but change slowly, so add `--minutes 10`. |
| `--screens-only` | Skip the search for picture files. |
| `--min-width 0` | On a rooted TV, keep every cached picture, including posters and thumbnails (default: 1000 pixels wide or more). |
| `--out file.zip` | Choose where to save the zip. |

## Tips

- The script grabs whatever is on screen. You can move around the home screen with the remote while it runs to show more backgrounds.
- If the top of the home screen plays video previews, the screen changes all the time, so you'll get a lot of similar screenshots. Turning off autoplaying previews in the TV's settings helps; where that setting is depends on the model.
- Press **Ctrl+C** to stop early. Everything captured so far is kept.
- When you're done, you can turn **USB debugging** back off on the TV.
