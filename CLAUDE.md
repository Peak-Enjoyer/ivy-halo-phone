# IVY Halo for Android

Small phone app (plain Java, no libraries, no Gradle) for the LED strip in the room: a switch that takes the strip over from the PC, on and off, one color, brightness, and buttons for red, green and blue. The user wants it to stay this simple: no presets, no repair mode.

## Backup rules (set by the user, always follow them)

- **Every change:** commit and push it right away, with a short message in plain words.
- **Every finished version:** raise the version in `build.sh` (name and code) and `README.txt`, commit, tag, push the tag, and make a normal GitHub release ("Latest", never a pre-release) with the APK attached. Say in its notes what has not been tested.
- **Never upload** `signing` (the key and its password) or `tools` (Google's files). `.gitignore` keeps them out. Never lose or replace the key: updates only install with the same one.
- The repository is **public** (set by the user on 2026-12-31): every commit, push and release is visible to anyone, so keep personal data out too. Never change that, never force-push and never delete tags or releases unless the user asks for it.

## Working on it

- `bash build.sh` tests, builds, signs and verifies `IVY Halo.apk`. What it needs is at the top of that file.
- The commands to the strip and the call to the PC (`Light.java`) must match `src/halo.rs` in `ivy_light`; the facts about the strip are in its `TECHNICAL.md`.
