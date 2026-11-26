#!/usr/bin/env python3
"""Connect to and control a Roku TV on your home network.

Uses Roku's External Control Protocol (ECP, port 8060). Run it on a computer
that is on the same Wi-Fi as the TV. Needs only Python 3, no extra packages.

  python3 roku.py connect alex       find the TV whose name contains "alex" and remember it
  python3 roku.py remote             use your keyboard as the remote (arrows, Enter, ...)
  python3 roku.py info               show the connected TV and what it's playing
  python3 roku.py key home           press buttons: key up up select
  python3 roku.py apps               list installed channels
  python3 roku.py launch netflix     open a channel by name or id
  python3 roku.py type "star wars"   type into an on-screen search box
  python3 roku.py power off          power on | off | toggle
"""
import argparse
import json
import os
import select
import socket
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
import xml.etree.ElementTree as ET

PORT = 8060
CONFIG = os.path.expanduser("~/.roku-tv.json")

KEYS = {k.lower(): k for k in (
    "Home Back Select Up Down Left Right Play Rev Fwd InstantReplay Info Search "
    "Backspace Enter VolumeUp VolumeDown VolumeMute Power PowerOn PowerOff "
    "ChannelUp ChannelDown InputTuner InputHDMI1 InputHDMI2 InputHDMI3 InputHDMI4 InputAV1"
).split()}
KEYS.update({
    "ok": "Select", "pause": "Play", "rewind": "Rev", "forward": "Fwd", "options": "Info",
    "mute": "VolumeMute", "volup": "VolumeUp", "voldown": "VolumeDown",
    "vol+": "VolumeUp", "vol-": "VolumeDown",
    "on": "PowerOn", "off": "PowerOff", "replay": "InstantReplay",
    "hdmi1": "InputHDMI1", "hdmi2": "InputHDMI2", "hdmi3": "InputHDMI3", "hdmi4": "InputHDMI4",
})

# Local network only: never send TV traffic through an HTTP proxy.
_opener = urllib.request.build_opener(urllib.request.ProxyHandler({}))


class RokuError(Exception):
    pass


def ecp(host, path, post=False, timeout=4):
    url = f"http://{host}:{PORT}{path}"
    req = urllib.request.Request(url, data=b"" if post else None, method="POST" if post else "GET")
    try:
        with _opener.open(req, timeout=timeout) as resp:
            return resp.read()
    except urllib.error.HTTPError as e:
        if e.code == 403:
            raise RokuError(
                "The TV refused the command. On the TV open Settings > System > "
                "Advanced system settings > Control by mobile apps and set Network access "
                "to Default or Permissive.") from None
        raise RokuError(f"The TV answered {e.code} for {path}.") from None
    except (urllib.error.URLError, socket.timeout, OSError):
        raise RokuError(
            f"Can't reach a Roku at {host}. Check the TV is on and this computer is on "
            "the same Wi-Fi, then run: python3 roku.py connect") from None


def query(host, what):
    return ET.fromstring(ecp(host, f"/query/{what}"))


def device_info(host, timeout=4):
    root = ET.fromstring(ecp(host, "/query/device-info", timeout=timeout))
    return {child.tag: (child.text or "").strip() for child in root}


def tv_name(info):
    for field in ("user-device-name", "friendly-device-name", "default-device-name", "model-name"):
        if info.get(field):
            return info[field]
    return "Roku"


def discover(wait=3.0):
    """Find Rokus on the local network with an SSDP search; returns their IP addresses."""
    msg = ("M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\n"
           'MAN: "ssdp:discover"\r\nST: roku:ecp\r\nMX: 2\r\n\r\n').encode()
    hosts = []
    sock = socket.socket(socket.AF_INET, socket.SOCK_DGRAM, socket.IPPROTO_UDP)
    try:
        sock.setsockopt(socket.IPPROTO_IP, socket.IP_MULTICAST_TTL, 2)
        sock.settimeout(0.3)
        for _ in range(2):
            sock.sendto(msg, ("239.255.255.250", 1900))
        end = time.time() + wait
        while time.time() < end:
            try:
                data, _ = sock.recvfrom(2048)
            except socket.timeout:
                continue
            for line in data.decode(errors="ignore").splitlines():
                if line.lower().startswith("location:"):
                    host = urllib.parse.urlparse(line.split(":", 1)[1].strip()).hostname
                    if host and host not in hosts:
                        hosts.append(host)
    except OSError:
        pass
    finally:
        sock.close()
    return hosts


def load_config():
    try:
        with open(CONFIG) as f:
            return json.load(f)
    except (OSError, ValueError):
        return {}


def current_host(args):
    host = args.host or os.environ.get("ROKU_HOST") or load_config().get("host")
    if not host:
        raise RokuError("Not connected to a TV yet. Run: python3 roku.py connect alex")
    return host


def press(host, *keys):
    for key in keys:
        ecp(host, "/keypress/" + key, post=True)


def type_text(host, text):
    for ch in text:
        press(host, "Lit_" + urllib.parse.quote(ch, safe=""))


# ---- commands -------------------------------------------------------------

def cmd_connect(args):
    if args.host:
        found = [(args.host, device_info(args.host))]
    else:
        print("Searching your network for Roku devices...")
        found = []
        for host in discover():
            try:
                found.append((host, device_info(host, timeout=3)))
            except RokuError:
                pass
        if not found:
            raise RokuError(
                "No Roku found. Make sure this computer is on the same Wi-Fi as the TV. "
                "If your router blocks discovery, find the TV's IP under Settings > Network > "
                "About and run: python3 roku.py connect --host <IP>")
    matches = found
    if args.name:
        matches = [(h, i) for h, i in found if args.name.lower() in tv_name(i).lower()]
    if len(matches) != 1:
        for h, i in found:
            print(f"  {tv_name(i):30} {i.get('model-name', ''):20} {h}")
        if not matches:
            raise RokuError(f'None of these is named like "{args.name}". Re-run with the right name or --host <IP>.')
        raise RokuError("More than one Roku found. Re-run with a name or --host <IP> from the list above.")
    host, info = matches[0]
    with open(CONFIG, "w") as f:
        json.dump({"host": host, "name": tv_name(info)}, f)
    print(f"Connected to {tv_name(info)} ({info.get('model-name', 'Roku')}) at {host}.")
    print("Try: python3 roku.py remote")


def cmd_info(args):
    host = current_host(args)
    info = device_info(host)
    app = query(host, "active-app").find("app")
    print(f"Name:    {tv_name(info)}")
    print(f"Model:   {info.get('model-name', '?')} ({info.get('model-number', '?')})")
    print(f"Address: {host}")
    print(f"Power:   {info.get('power-mode', '?')}")
    print(f"Showing: {app.text if app is not None and app.text else 'Home screen'}")


def cmd_key(args):
    host = current_host(args)
    keys = []
    for k in args.keys:
        if k.lower() not in KEYS:
            raise RokuError(f'Unknown button "{k}". Buttons: ' + ", ".join(sorted(set(KEYS.values()))))
        keys.append(KEYS[k.lower()])
    press(host, *keys)


def installed_apps(host):
    return [(a.get("id"), (a.text or "").strip()) for a in query(host, "apps").findall("app")]


def cmd_apps(args):
    for app_id, name in installed_apps(current_host(args)):
        print(f"{app_id:>8}  {name}")


def cmd_launch(args):
    host = current_host(args)
    want = " ".join(args.app).lower()
    squash = lambda t: t.lower().replace(" ", "")
    apps = installed_apps(host)
    hits = [a for a in apps if a[0] == want] or [a for a in apps if squash(a[1]) == squash(want)] \
        or [a for a in apps if squash(want) in squash(a[1])]
    if not hits:
        raise RokuError(f'No installed channel matches "{want}". See: python3 roku.py apps')
    ecp(host, f"/launch/{hits[0][0]}", post=True)
    print(f"Opening {hits[0][1]}.")


def cmd_type(args):
    type_text(current_host(args), " ".join(args.text))


def cmd_power(args):
    host = current_host(args)
    press(host, {"on": "PowerOn", "off": "PowerOff", "toggle": "Power"}[args.state])


REMOTE_HELP = """\
  arrows move   Enter OK   Backspace/b back   h home   space play/pause
  , rewind   . forward   r replay   i options   s search   + - volume   m mute
  p power   t type text   q quit"""

RAW_KEYS = {
    "\x1b[A": "Up", "\x1b[B": "Down", "\x1b[C": "Right", "\x1b[D": "Left",
    "\x1bOA": "Up", "\x1bOB": "Down", "\x1bOC": "Right", "\x1bOD": "Left",
    "\r": "Select", "\n": "Select", "\x7f": "Back", "\x08": "Back", "b": "Back",
    "h": "Home", " ": "Play", ",": "Rev", ".": "Fwd", "r": "InstantReplay",
    "i": "Info", "s": "Search", "+": "VolumeUp", "=": "VolumeUp", "-": "VolumeDown",
    "m": "VolumeMute", "p": "Power",
}


def cmd_remote(args):
    host = current_host(args)
    print(f"Remote for {tv_name(device_info(host))} at {host}")
    try:
        import termios
        import tty
    except ImportError:
        termios = None
    if termios is None or not sys.stdin.isatty():
        return line_remote(host)
    print(REMOTE_HELP)
    fd = sys.stdin.fileno()
    saved = termios.tcgetattr(fd)
    try:
        tty.setcbreak(fd)
        while True:
            ch = os.read(fd, 1).decode(errors="ignore")
            if ch == "\x1b":
                while select.select([fd], [], [], 0.05)[0]:
                    ch += os.read(fd, 1).decode(errors="ignore")
            if ch in ("q", "\x04"):
                break
            if ch == "t":
                termios.tcsetattr(fd, termios.TCSADRAIN, saved)
                try:
                    type_text(host, input("\rType: "))
                finally:
                    tty.setcbreak(fd)
                continue
            key = RAW_KEYS.get(ch)
            if key:
                try:
                    press(host, key)
                    print(f"\r{key:<14}", end="", flush=True)
                except RokuError as e:
                    print(f"\r{e}")
    except KeyboardInterrupt:
        pass
    finally:
        termios.tcsetattr(fd, termios.TCSADRAIN, saved)
        print()


def line_remote(host):
    print('Type a button (up, down, left, right, ok, back, home, play...), '
          '"type <text>", "launch <channel>", or "quit".')
    while True:
        try:
            line = input("roku> ").strip()
        except (EOFError, KeyboardInterrupt):
            print()
            return
        if not line:
            continue
        word, _, rest = line.partition(" ")
        word = word.lower()
        try:
            if word in ("q", "quit", "exit"):
                return
            if word == "type":
                type_text(host, rest)
            elif word == "launch":
                cmd_launch(argparse.Namespace(host=host, app=[rest]))
            elif word in KEYS:
                press(host, KEYS[word])
            else:
                print(f'Unknown button "{word}".')
        except RokuError as e:
            print(e)


def main(argv=None):
    p = argparse.ArgumentParser(description="Connect to and control a Roku TV on your network.")
    p.add_argument("--host", help="TV IP address (overrides the saved one)")
    sub = p.add_subparsers(dest="cmd", required=True)

    s = sub.add_parser("connect", help="find the TV on your network and remember it")
    s.add_argument("name", nargs="?", help='part of the TV\'s name, e.g. "alex"')
    s.add_argument("--host", default=argparse.SUPPRESS, help="skip the search and use this IP")
    s.set_defaults(func=cmd_connect)

    sub.add_parser("info", help="show the connected TV").set_defaults(func=cmd_info)
    sub.add_parser("remote", help="use the keyboard as a remote").set_defaults(func=cmd_remote)
    sub.add_parser("apps", help="list installed channels").set_defaults(func=cmd_apps)

    s = sub.add_parser("key", help="press remote buttons")
    s.add_argument("keys", nargs="+")
    s.set_defaults(func=cmd_key)

    s = sub.add_parser("launch", help="open a channel")
    s.add_argument("app", nargs="+")
    s.set_defaults(func=cmd_launch)

    s = sub.add_parser("type", help="type text into a search box")
    s.add_argument("text", nargs="+")
    s.set_defaults(func=cmd_type)

    s = sub.add_parser("power", help="turn the TV on or off")
    s.add_argument("state", choices=["on", "off", "toggle"])
    s.set_defaults(func=cmd_power)

    args = p.parse_args(argv)
    try:
        args.func(args)
    except RokuError as e:
        print(e, file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
