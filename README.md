# IVY Halo for Android

A small phone app for the LED strip in the room, in place of HappyLighting. On, off and one color, nothing else.

**[Download the newest version](../../releases/latest)** · [Guide](README.txt)

## What it does

- Turns the strip on and off
- A color wheel, a brightness slider, and buttons for pure red, green and blue
- A switch, **Control the strip from this phone**: IVY Toolbox on the PC lets go of the strip, and takes it back when you switch it off
- Finds the strip by itself and shows the color it has right now

It has no ads, no account and no internet access. Its only permission is "Nearby devices" (Bluetooth).

## What you need

- Android 13 or newer with Bluetooth
- A strip that works with HappyLighting. Tested on a Poco X8 Pro with a strip called `QHM-9A1C`
- For the switch: IVY Toolbox 3.5 or newer on the PC

## Install

1. Download the `.apk` from [Releases](../../releases/latest) and copy it to the phone.
2. Tap it and allow the install.
3. Open the app and allow **Nearby devices**.

## Good to know

- The strip listens to one device at a time, so either the phone or the PC has it.
- The strip stays with the phone, also when the app is closed, until you switch that off or take it back on the PC.
- "Strip not found": check its power, and close HappyLighting.

## Build it

`bash build.sh` tests, builds and signs the APK. What it needs is written at the top of that file. The signing key is not in this project and must never be.
