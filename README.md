# Roku-tv

Connect to and control Alex's Roku TV from a computer, using Roku's built-in
External Control Protocol. `roku.py` needs only Python 3 — no packages to install.

## Before you start

- Run it on a computer on the **same Wi-Fi as the TV**. The TV only accepts
  control from your home network, so this won't work from a cloud machine or over cellular.
- On the TV: **Settings › System › Advanced system settings › Control by mobile apps**,
  and make sure **Network access** is *Default* or *Permissive* (not *Disabled*).
- To turn the TV on remotely, also enable **Settings › System › Power › Fast TV start**.

## Connect

```sh
python3 roku.py connect alex
```

This searches the network, finds the TV whose name contains "alex", and remembers
it (saved in `~/.roku-tv.json`). If it finds nothing — some routers block discovery —
look up the TV's IP under **Settings › Network › About** and run:

```sh
python3 roku.py connect --host 192.168.1.50
```

## Control

```sh
python3 roku.py remote            # keyboard remote: arrows, Enter = OK, Backspace = back, h = home, q = quit
python3 roku.py info              # name, model, power state, what's on screen
python3 roku.py key home          # press buttons; several in a row: key down down ok
python3 roku.py apps              # list installed channels
python3 roku.py launch netflix    # open a channel by name or id
python3 roku.py type "star wars"  # type into an on-screen search box
python3 roku.py power off         # on | off | toggle
python3 roku.py key vol+ mute     # volume
```

Buttons: `up down left right ok back home play rewind forward replay options search
vol+ vol- mute power on off hdmi1-4 channelup channeldown`.

Use `--host <IP>` on any command, or set `ROKU_HOST`, to talk to a different TV.
