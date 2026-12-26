---
name: orbit-tv
description: Clean up an Android TV or Google TV and give it the Orbit home screen, screen saver, phone notes, now-playing island and Ask (Gemini), over network ADB from this repository. Use when the owner asks to set up, change, update or undo Orbit on their TV.
---

# Set up Orbit on a TV

You do the work; the owner answers questions and presses buttons on the TV. Talk in their language and in plain words.
Go one step at a time, show a screenshot after each visible change, and say how to undo it. Every feature except the
home screen is optional: ask before adding it. Read `CLAUDE.md` first; its rules always apply.

## 0. Before you start

- The TV must run Android TV or Google TV 11 or newer (`minSdkVersion` 30) and be on the same network. Not Fire TV, Tizen or webOS.
- Computer: Linux or macOS (WSL on Windows), Python 3, a JDK 17+. Run `./get-tools.sh`; tell the owner it downloads
  Google's Android tools and accepts their licence.
- Install the helper skill for backup, clean-up and undo, after the owner agrees (MIT, by JohnWayneeee):
  `npx skills add johnwayneeee/cleantv --skill android-tv-setup`. Below, `$H` is its `scripts/` folder.

## 1. Connect

1. Owner: Settings > System > About, press OK on "Android TV OS build" seven times. Then Developer options > USB debugging on
   (on some TVs "Network debugging" too).
2. Find the TV with `$H/scan.py`, or read the address in its network settings. A router can also answer on port 5555:
   check `getprop ro.product.model` before anything else.
3. Write `ADDRESS:5555` to `tv.txt`, and make `tvs/<model>/` with the same line in `.tv`. Run the helper scripts from there.
4. `tools/platform-tools/adb connect ADDRESS:5555`. The owner accepts the prompt on the TV.

## 2. Back up, then clean up

1. `$H/backup.py` before any change.
2. Sort the installed packages and let the owner choose what goes. `examples/mitv-axfr2/` shows the lists used on a Xiaomi
   MiTV-AXFR2. They are an example, not a recipe: never apply them to another TV without checking each package on it.
3. Disable with `$H/disable.py` in small batches. Uninstall only apps the owner names.
4. Leave system updates alone unless the owner decides otherwise.

## 3. Home screen

1. `launcher/deploy.sh` builds, installs and opens Orbit. The first build makes `launcher/orbit.keystore`. Tell the owner to
   keep it: without it the app can't be updated, only removed and installed again.
2. When they like it, make it the Home app: `cmd package set-home-activity tv.orbit.home/.Home`. On Google TV the old home takes
   the button back, so its packages (`com.google.android.apps.tv.launcherx`, `com.google.android.tungsten.setupwraith`) have to be
   disabled with `$H/disable.py`. Read the helper's `references/launcher.md` first, and check with
   `dumpsys activity activities` after pressing Home. If Home goes black, enable the old one at once.
3. Weather: the town's rough coordinates only, never a street address.
   `am start -a android.intent.action.MAIN -c android.intent.category.HOME -n tv.orbit.home/.Home --es place 28.6,77.2`

## 4. Screen saver and photos (optional)

1. Photos go in `photos/family/`. Look at each one, write `photos/crops.json` (format at the top of `launcher/mkphotos.py`),
   run `launcher/mkphotos.py --sheet`, and check the overview: no cut faces, no screenshot buttons. Then deploy.
   For the start-up card, add `photos/front.*` and `photos/back.*`, and `introName` in `launcher/app/assets/orbit.json`.
2. With `$H/setting.py`, so the old values are kept: `secure screensaver_components tv.orbit.home/.Saver`, and the wait in
   milliseconds as `system screen_off_timeout` (240000 is 4 minutes).

## 5. Now-playing island (optional)

Android only tells an app what is playing if it has notification access, which also allows reading notifications. Orbit
disconnects from them at once (`Ears.java`). Explain this and ask. Then:
`cmd notification allow_listener tv.orbit.home/tv.orbit.home.Ears`. Undo: the same with `disallow_listener`.
Some low-memory TVs may refuse.

## 6. Notes and doodles from the phone (optional)

Needs the owner's own free Firebase project (Spark plan). They create it and sign in; you never type passwords.

1. In the Firebase console: Authentication > enable Anonymous (for the TV) and Google (for people). Realtime Database > create, locked.
   Project settings > add a Web app and copy its values.
2. `cp notepad/config.example.js notepad/public/config.js` and fill it in. Put `apiKey` and `databaseURL` in
   `launcher/app/assets/orbit.json`. Deploy the launcher; the TV signs in by itself.
3. In `notepad/`: `npx firebase-tools login`, then `npx firebase-tools use --add`. Copy `database.rules.example.json` to
   `database.rules.json` and run `npx firebase-tools deploy --only database,hosting`.
4. The owner opens the page and signs in with Google. Get the two user IDs under Authentication > Users (the anonymous one is
   the TV), put them in place of `TV_UID` and `OWNER_UID`, and deploy the rules again. To add a person, add their ID next to `OWNER_UID`.
5. Check that a signed-out browser is refused: `curl DATABASE_URL/orbit.json` must say "Permission denied".

## 7. Ask, with Gemini (optional, needs step 6)

1. The owner makes a free key at aistudio.google.com/api-keys and saves it in `gemini.key` themselves. Never ask for it in chat, print it,
   or put it in the page or the app.
2. Tell them: their request and the names of the installed apps go to Google, which may use free-tier requests to improve its products.
3. Hand it over through standard input, so it doesn't show in the process list:
   `printf 'am start -a android.intent.action.MAIN -c android.intent.category.HOME -n tv.orbit.home/.Home --es gemini %s\n' "$(cat gemini.key)" | tools/platform-tools/adb -s "$(cat tv.txt)" shell`
4. Models and searchable apps are at the top of `Ask.java`. Model names change: check Google's list if it stops working.

## 8. Finish

1. Restart the TV once and check Home, Wi-Fi, the screen saver and one app.
2. Write `tvs/<model>/README.md`: what changed and how to undo it.
3. The owner switches debugging off. Prove it with `$H/adb-closed.py ADDRESS`.

## Undo

`$H/restore.py` from `tvs/<model>/` brings back disabled apps, settings and the old home. Then `pm uninstall tv.orbit.home`.

## Good to know

- Screenshots are empty (0 bytes) while Netflix and similar apps are open. If someone is watching, wait.
- Don't pipe `dumpsys` into `head` on the TV: on some TVs it restarts the sound. Write to `/data/local/tmp`, read, delete.
- TV Wi-Fi often drops. Run longer tests as a script on the TV and collect the result afterwards.
- Check smoothness with `dumpsys gfxinfo tv.orbit.home`. These TVs are slow: no live blur, few layers, redraw little.
- Test extras: `--ei demo 63` (rain), `--es playing "com.spotify.tv.android;Song;Artist"`, `--ez intro true`.
