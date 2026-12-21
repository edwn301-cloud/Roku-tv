#!/usr/bin/env python3
"""
Save the background pictures shown on a Google TV home screen into one zip file.

Run this on a computer or an Android phone (in Termux) that is on the same
Wi-Fi network as the TV. It talks to the TV with adb (Android Debug Bridge).
See README.md for the one-time setup.

    python3 grab_wallpapers.py 192.168.1.50

The zip it makes holds:
  screenshots/       One screenshot for each different background the home
                     screen shows while the script watches it. Works on any TV.
  cached-images/     The original picture files from the home screen app's
                     image cache, with no menus on top. Android only allows
                     this on a rooted TV, so on most TVs this folder is absent.
  system-wallpaper/  Android's own wallpaper files (rooted TVs only).
"""

import argparse
import datetime
import hashlib
import os
import shutil
import struct
import subprocess
import sys
import time
import zipfile
import zlib

# Apps that draw the home screen or the screensaver, newest first.
HOME_APPS = [
    "com.google.android.apps.tv.launcherx",  # Google TV home
    "com.google.android.tvlauncher",  # Android TV home
    "com.google.android.leanbacklauncher",  # older Android TV home
]
AMBIENT_APPS = [
    "com.google.android.apps.tv.dreamx",  # Google TV ambient mode
    "com.google.android.backdrop",  # Android TV Backdrop screensaver
]
SYSTEM_WALLPAPERS = [
    "/data/system/users/0/wallpaper",
    "/data/system/users/0/wallpaper_orig",
    "/data/system/users/0/wallpaper_lock",
    "/data/system/users/0/wallpaper_lock_orig",
]

PNG_SIGNATURE = b"\x89PNG\r\n\x1a\n"
BLANK_BRIGHTNESS = 8  # average brightness (0-255) below which a screenshot counts as blank
SAME_PICTURE_BITS = 20  # fingerprints this close (out of 256 bits) count as the same background
MIN_FILE_BYTES = 20 * 1024  # cached files smaller than this are icons, not backgrounds
MAX_FILES_PER_FOLDER = 400

ADB_MISSING = """adb was not found.

Install it, then run this script again:
  Mac:            brew install android-platform-tools
  Windows:        download "SDK Platform-Tools for Windows" from
                  https://developer.android.com/tools/releases/platform-tools
                  and unzip it next to this script (it makes a platform-tools folder)
  Linux:          sudo apt install adb
  Android phone:  in Termux, run: pkg install android-tools python
Or tell the script where adb is: --adb /path/to/adb"""


class AdbError(Exception):
    pass


class Adb:
    def __init__(self, path):
        self.path = path
        self.serial = None

    def _command(self, args):
        command = [self.path]
        if self.serial:
            command += ["-s", self.serial]
        return command + list(args)

    def run(self, *args, timeout=30):
        """Run adb and return everything it printed, as text."""
        try:
            result = subprocess.run(
                self._command(args),
                stdout=subprocess.PIPE,
                stderr=subprocess.STDOUT,
                timeout=timeout,
            )
        except subprocess.TimeoutExpired:
            raise AdbError("adb %s took too long to answer" % args[0])
        return result.stdout.decode("utf-8", "replace").replace("\r", "")

    def shell(self, command, timeout=30):
        """Run a shell command on the TV and return its text output."""
        return self.run("shell", command, timeout=timeout).strip()

    def read(self, command, timeout=60):
        """Run a shell command on the TV and return its output as raw bytes."""
        try:
            result = subprocess.run(
                self._command(["exec-out", command]),
                stdout=subprocess.PIPE,
                stderr=subprocess.PIPE,
                timeout=timeout,
            )
        except subprocess.TimeoutExpired:
            raise AdbError("the TV took too long to send data")
        if result.returncode != 0 and not result.stdout:
            message = result.stderr.decode("utf-8", "replace").strip()
            raise AdbError(message or "the TV did not answer")
        return result.stdout


def find_adb(explicit):
    if explicit:
        if os.path.isfile(explicit):
            return explicit
        sys.exit("adb was not found at %s" % explicit)
    exe = "adb.exe" if os.name == "nt" else "adb"
    here = os.path.dirname(os.path.abspath(__file__))
    home = os.path.expanduser("~")
    candidates = [
        os.environ.get("ADB"),
        shutil.which("adb"),
        os.path.join(here, "platform-tools", exe),
        os.path.join(home, "platform-tools", exe),
        os.path.join(home, "Downloads", "platform-tools", exe),
        os.path.join(home, "Library", "Android", "sdk", "platform-tools", exe),
        os.path.join(home, "Android", "Sdk", "platform-tools", exe),
    ]
    if os.environ.get("LOCALAPPDATA"):
        candidates.append(
            os.path.join(os.environ["LOCALAPPDATA"], "Android", "Sdk", "platform-tools", exe)
        )
    for candidate in candidates:
        if candidate and os.path.isfile(candidate):
            return candidate
    sys.exit(ADB_MISSING)


# ---------------------------------------------------------------- connecting


def device_states(adb):
    states = {}
    for line in adb.run("devices").splitlines()[1:]:
        parts = line.split()
        if len(parts) >= 2:
            states[parts[0]] = parts[1]
    return states


def connect(adb, target, pair):
    if pair:
        address, code = pair
        print("Pairing with %s ..." % address)
        out = adb.run("pair", address, code, timeout=60).strip()
        print("  " + out)
        if "Successfully paired" not in out:
            raise AdbError(
                "pairing failed. Check the pairing address and the 6-digit code the TV shows."
            )
    if target and ":" not in target:
        target += ":5555"
    if target:
        print("Connecting to %s ..." % target)
        out = adb.run("connect", target).strip()
        print("  " + out)
        if "connected to" not in out and "authenticate" not in out:
            raise AdbError(
                "could not reach the TV at %s. Check the address, that the TV is on the "
                "same Wi-Fi network, and that debugging is turned on (see README.md)." % target
            )

    deadline = time.time() + 120
    asked = False
    last_connect = time.time()
    while True:
        states = device_states(adb)
        if target:
            serial, state = target, states.get(target)
        else:
            ready = [s for s, st in states.items() if st == "device"]
            if len(ready) > 1:
                raise AdbError(
                    "more than one device is connected (%s). Put the TV's address on the "
                    "command line." % ", ".join(ready)
                )
            if not states:
                raise AdbError(
                    "no TV found. Put the TV's IP address on the command line, for example:\n"
                    "  python3 grab_wallpapers.py 192.168.1.50"
                )
            serial, state = (ready[0], "device") if ready else next(iter(states.items()))
        if state == "device":
            adb.serial = serial
            return
        if state == "unauthorized" and not asked:
            print("\nLook at the TV: it is asking whether to allow debugging.")
            print("Tick 'Always allow from this computer' and choose OK. Waiting ...")
            asked = True
        if time.time() > deadline:
            raise AdbError("the TV did not allow the connection (%s)." % (state or "not connected"))
        if target and state != "unauthorized" and time.time() - last_connect > 10:
            adb.run("connect", target)
            last_connect = time.time()
        time.sleep(2)


# ---------------------------------------------------------------- screenshots


def grab_screen(adb):
    """Take a screenshot as raw pixels. Returns (width, height, rgb) or None."""
    data = adb.read("screencap", timeout=60)
    if len(data) < 12:
        return None
    width, height, pixel_format = struct.unpack_from("<III", data, 0)
    header = len(data) - width * height * 4
    if not (width and height and header in (12, 16) and pixel_format in (1, 2, 5)):
        return None
    # Formats 1 and 2 are RGBA/RGBX; 5 is BGRA.
    red, blue = (header + 2, header) if pixel_format == 5 else (header, header + 2)
    rgb = bytearray(width * height * 3)
    rgb[0::3] = data[red::4]
    rgb[1::3] = data[header + 1 :: 4]
    rgb[2::3] = data[blue::4]
    return width, height, rgb


def fingerprint(width, height, rgb, grid=16, samples=4):
    """A 256-bit picture fingerprint, plus the picture's average brightness."""
    values = []
    for gy in range(grid):
        for gx in range(grid):
            total = 0
            for sy in range(samples):
                row = int((gy + (sy + 0.5) / samples) * height / grid) * width
                for sx in range(samples):
                    i = (row + int((gx + (sx + 0.5) / samples) * width / grid)) * 3
                    total += rgb[i] * 299 + rgb[i + 1] * 587 + rgb[i + 2] * 114
            values.append(total / (samples * samples * 1000))
    mean = sum(values) / len(values)
    bits = 0
    for value in values:
        bits = (bits << 1) | (value > mean)
    return bits, mean


def encode_png(width, height, rgb):
    stride = width * 3
    rows = b"".join(b"\x00" + rgb[i : i + stride] for i in range(0, len(rgb), stride))

    def chunk(kind, body):
        crc = zlib.crc32(kind + body) & 0xFFFFFFFF
        return struct.pack(">I", len(body)) + kind + body + struct.pack(">I", crc)

    return (
        PNG_SIGNATURE
        + chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 2, 0, 0, 0))
        + chunk(b"IDAT", zlib.compress(rows, 6))
        + chunk(b"IEND", b"")
    )


def capture_screens(adb, zf, minutes, interval, label):
    total = max(1, int(minutes * 60 / interval))
    print(
        "\nWatching the screen for %s minute(s): %d screenshots, one every %s seconds."
        % (minutes, total, interval)
    )
    print("Press Ctrl+C to stop early; what has been saved so far is kept.")
    kept = []  # (fingerprint, file name)
    seen_png = {}
    failures = 0
    try:
        for number in range(1, total + 1):
            started = time.time()
            try:
                frame = grab_screen(adb)
                if frame is None:
                    # Unusual pixel format: let the TV make the PNG, and only skip exact repeats.
                    png = adb.read("screencap -p", timeout=60)
                    digest = hashlib.sha256(png).hexdigest()
                    if not png.startswith(PNG_SIGNATURE):
                        note = "screenshot failed"
                    elif digest in seen_png:
                        note = "same as %s" % seen_png[digest]
                    else:
                        name = "screenshots/%s-%02d.png" % (label, len(seen_png) + 1)
                        zf.writestr(name, png)
                        seen_png[digest] = name
                        note = "new background -> %s" % name
                else:
                    width, height, rgb = frame
                    bits, brightness = fingerprint(width, height, rgb)
                    same = next(
                        (name for old, name in kept if bin(bits ^ old).count("1") <= SAME_PICTURE_BITS),
                        None,
                    )
                    if brightness < BLANK_BRIGHTNESS:
                        note = "screen is blank, skipped"
                    elif same:
                        note = "same as %s" % same
                    else:
                        name = "screenshots/%s-%02d.png" % (label, len(kept) + 1)
                        zf.writestr(name, encode_png(width, height, rgb))
                        kept.append((bits, name))
                        note = "new background -> %s" % name
                failures = 0
            except AdbError as error:
                failures += 1
                note = "failed: %s" % error
                if failures >= 3:
                    print("  [%d/%d] %s" % (number, total, note))
                    print("  Three screenshots in a row failed; stopping.")
                    break
            print("  [%d/%d] %s" % (number, total, note))
            wait = interval - (time.time() - started)
            if wait > 0 and number < total:
                time.sleep(wait)
    except KeyboardInterrupt:
        print("\nStopped watching the screen.")
    return len(kept) + len(seen_png)


def start_ambient(adb):
    print("Starting the screensaver (ambient mode) ...")
    out = adb.shell("am start -n com.android.systemui/.Somnambulator")
    if "Error" in out or "does not exist" in out:
        print("  Could not start it from here. Start it on the TV now:")
        print("  Settings > System > Ambient mode > Start now")
        time.sleep(15)
    else:
        time.sleep(5)


# ---------------------------------------------------------------- cached files


def image_info(data):
    """Return (extension, width, height) for JPEG, PNG or WebP data, else None."""
    if data[:8] == PNG_SIGNATURE and len(data) >= 24:
        width, height = struct.unpack(">II", data[16:24])
        return "png", width, height
    if data[:3] == b"\xff\xd8\xff":
        width, height = jpeg_size(data)
        return "jpg", width, height
    if data[:4] == b"RIFF" and data[8:12] == b"WEBP":
        width, height = webp_size(data)
        return "webp", width, height
    return None


def jpeg_size(data):
    i = 2
    while i + 9 < len(data):
        if data[i] != 0xFF:
            i += 1
            continue
        marker = data[i + 1]
        if marker == 0xFF:
            i += 1
            continue
        if marker in (0x01, 0xD8) or 0xD0 <= marker <= 0xD7:
            i += 2
            continue
        if 0xC0 <= marker <= 0xCF and marker not in (0xC4, 0xC8, 0xCC):
            height, width = struct.unpack(">HH", data[i + 5 : i + 9])
            return width, height
        i += 2 + struct.unpack(">H", data[i + 2 : i + 4])[0]
    return 0, 0


def webp_size(data):
    kind = data[12:16]
    if kind == b"VP8X" and len(data) >= 30:
        return 1 + int.from_bytes(data[24:27], "little"), 1 + int.from_bytes(data[27:30], "little")
    if kind == b"VP8 " and len(data) >= 30:
        width, height = struct.unpack("<HH", data[26:30])
        return width & 0x3FFF, height & 0x3FFF
    if kind == b"VP8L" and len(data) >= 25:
        bits = int.from_bytes(data[21:25], "little")
        return (bits & 0x3FFF) + 1, ((bits >> 14) & 0x3FFF) + 1
    return 0, 0


def as_root_command(command, as_root):
    return 'su -c "%s"' % command if as_root else command


def list_files(adb, folder, as_root):
    """List (modified time, size, path) for every file under a folder on the TV."""
    command = as_root_command("find %s -type f -exec stat -c %%Y:%%s:%%n {} +" % folder, as_root)
    files = []
    for line in adb.shell(command + " 2>/dev/null", timeout=180).splitlines():
        parts = line.split(":", 2)
        if len(parts) == 3 and parts[0].isdigit() and parts[1].isdigit() and parts[2].startswith(folder):
            files.append((int(parts[0]), int(parts[1]), parts[2]))
    return files


def read_file(adb, path, as_root):
    if "'" in path or '"' in path:
        return b""
    return adb.read(as_root_command("cat '%s'" % path, as_root) + " 2>/dev/null", timeout=120)


def has_root(adb):
    if not adb.shell("command -v su 2>/dev/null"):
        return False
    print("\nThis TV has root. If it asks on screen whether to grant root access, allow it.")
    try:
        return "uid=0" in adb.shell("su -c id", timeout=40)
    except AdbError:
        return False


def grab_cached_images(adb, zf, min_width):
    print("\nLooking for the original picture files ...")
    root = has_root(adb)
    installed = {
        line.split(":", 1)[1].strip()
        for line in adb.shell("pm list packages").splitlines()
        if line.startswith("package:")
    }
    apps = [app for app in HOME_APPS + AMBIENT_APPS if app in installed]
    folders = [("/sdcard/Android/data/%s" % app, app, False) for app in apps]
    if root:
        folders += [("/data/data/%s" % app, app, True) for app in apps]

    saved = 0
    seen = set()
    try:
        if root:
            for path in SYSTEM_WALLPAPERS:
                data = read_file(adb, path, True)
                info = image_info(data)
                if info:
                    name = "system-wallpaper/%s.%s" % (path.rsplit("/", 1)[-1], info[0])
                    zf.writestr(name, data)
                    seen.add(hashlib.sha256(data).hexdigest())
                    saved += 1
                    print("  saved %s" % name)

        for folder, app, need_root in folders:
            files = sorted((f for f in list_files(adb, folder, need_root) if f[1] >= MIN_FILE_BYTES), reverse=True)
            if not files:
                continue
            print("  checking %d files in %s" % (min(len(files), MAX_FILES_PER_FOLDER), folder))
            count = 0
            for _, _, path in files[:MAX_FILES_PER_FOLDER]:
                try:
                    data = read_file(adb, path, need_root)
                except AdbError:
                    continue
                info = image_info(data)
                if not info:
                    continue
                kind, width, height = info
                if (width and max(width, height) < min_width) or (not width and len(data) < 100 * 1024):
                    continue
                digest = hashlib.sha256(data).hexdigest()
                if digest in seen:
                    continue
                seen.add(digest)
                count += 1
                name = "cached-images/%s/%03d-%dx%d.%s" % (app, count, width, height, kind)
                zf.writestr(name, data)
            if count:
                print("  saved %d picture(s) from %s (001 is the newest)" % (count, app))
            saved += count
    except KeyboardInterrupt:
        print("\nStopped copying files.")

    if not root:
        print("  This TV is not rooted, so Android keeps the home screen's picture files private.")
        print("  The screenshots are the copies you can get.")
    elif not saved:
        print("  No full-size pictures were found in the home screen's files.")
    return saved


# ---------------------------------------------------------------- main


def default_output_folder():
    # In Termux on an Android phone, save to the phone's Downloads folder if it is set up.
    downloads = os.path.expanduser("~/storage/downloads")
    if "com.termux" in os.environ.get("PREFIX", "") and os.path.isdir(downloads):
        return downloads
    return os.getcwd()


def make_readme(device, counts, ambient):
    lines = [
        "Google TV backgrounds",
        "=====================",
        "",
        "TV:    %s" % device,
        "Saved: %s" % datetime.datetime.now().strftime("%Y-%m-%d %H:%M"),
        "",
        "screenshots/       %d screenshot(s) of the %s, one per different background."
        % (counts.get("screenshots", 0), "ambient-mode screensaver" if ambient else "home screen"),
        "                   They include whatever was drawn on top of the picture.",
        "cached-images/     %d original picture file(s) from the home screen's image cache"
        % counts.get("cached", 0),
        "                   (only possible on a rooted TV). 001 is the newest in each folder.",
        "system-wallpaper/  Android's own wallpaper files, if the TV is rooted.",
        "",
    ]
    return "\n".join(lines)


def parse_args():
    parser = argparse.ArgumentParser(
        description="Save the background pictures shown on a Google TV home screen into one zip file."
    )
    parser.add_argument(
        "target",
        nargs="?",
        help="the TV's IP address, for example 192.168.1.50 (port 5555 is used unless you add one)",
    )
    parser.add_argument(
        "--pair",
        nargs=2,
        metavar=("ADDRESS:PORT", "CODE"),
        help="pair first, for TVs that use Wireless debugging with a pairing code",
    )
    parser.add_argument("--minutes", type=float, default=3, help="how long to watch the screen (default 3)")
    parser.add_argument("--interval", type=float, default=4, help="seconds between screenshots (default 4)")
    parser.add_argument(
        "--ambient",
        action="store_true",
        help="capture the ambient-mode screensaver photos instead of the home screen",
    )
    parser.add_argument(
        "--min-width",
        type=int,
        default=1000,
        help="skip cached pictures narrower than this many pixels (default 1000)",
    )
    parser.add_argument("--screens-only", action="store_true", help="only take screenshots")
    parser.add_argument("--adb", help="path to adb, if the script cannot find it")
    parser.add_argument("--out", help="where to write the zip file")
    args = parser.parse_args()
    if args.interval <= 0:
        parser.error("--interval must be more than 0")
    return args


def main():
    args = parse_args()
    adb = Adb(find_adb(args.adb))
    print("Using adb at %s" % adb.path)
    try:
        connect(adb, args.target, args.pair)
    except AdbError as error:
        sys.exit("Could not connect: %s" % error)
    except KeyboardInterrupt:
        sys.exit("\nCancelled.")

    model = " ".join(
        part for part in (adb.shell("getprop ro.product.manufacturer"), adb.shell("getprop ro.product.model")) if part
    )
    device = "%s (Android %s)" % (model or adb.serial, adb.shell("getprop ro.build.version.release"))
    print("Connected to %s" % device)

    stamp = datetime.datetime.now().strftime("%Y%m%d-%H%M%S")
    out_path = os.path.abspath(
        args.out or os.path.join(default_output_folder(), "google-tv-wallpapers-%s.zip" % stamp)
    )
    counts = {}
    with zipfile.ZipFile(out_path, "w", zipfile.ZIP_STORED) as zf:
        try:
            adb.shell("input keyevent KEYCODE_WAKEUP")
            if args.ambient:
                start_ambient(adb)
            else:
                print("Going to the home screen ...")
                adb.shell("input keyevent KEYCODE_HOME")
                time.sleep(3)
            if args.minutes > 0:
                counts["screenshots"] = capture_screens(
                    adb, zf, args.minutes, args.interval, "ambient" if args.ambient else "home"
                )
            if not args.screens_only:
                counts["cached"] = grab_cached_images(adb, zf, args.min_width)
        except AdbError as error:
            print("\nLost the connection to the TV: %s" % error)
        except KeyboardInterrupt:
            print("\nStopped.")
        zf.writestr("README.txt", make_readme(device, counts, args.ambient))

    total = sum(counts.values())
    print("\nDone: %d picture(s) saved." % total)
    print("Your file: %s" % out_path)
    if not total:
        print("Nothing was captured. Check that the TV's home screen was showing.")


if __name__ == "__main__":
    main()
