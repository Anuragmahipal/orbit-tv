# Orbit TV

Give your Android TV a clean home screen without ads, set up by [Claude Code](https://claude.com/claude-code).
You answer a few questions and press OK on the TV; Claude does the rest.

![The home screen, with a dock of apps, a glass clock and a note with a doodle](docs/home.jpg)

## What you get

- **Home screen:** your apps in one dock, over 13 wallpapers with a glass clock. Four are views from space with shooting stars, and it rains on screen when it rains outside.
- **Screen saver:** the wallpapers take turns, with your family photos beside them.
- **Notes from your phone:** write or draw on a private web page and it appears on the TV.
- **Now playing:** a small island shows the song, the artist and the app.
- **Ask:** type "something funny for tonight" on your phone, and the TV suggests three things or opens the right app.
- **A cleaner TV:** Claude lists the preinstalled apps, and you choose which to switch off.

![The screen saver, with a photo beside the wallpaper](docs/screen-saver.jpg)

Only the home screen is required. Everything else is optional.

## What you need

- A TV or box with Android TV or Google TV, version 11 or newer. Not Fire TV, Samsung or LG.
- A computer on the same Wi-Fi, with Linux, macOS, or WSL on Windows, plus Python 3, Node.js and a Java JDK (17 or newer).
- Claude Code.
- For notes: a free Firebase project. For Ask: a free Gemini key. Both are yours, not shared.

## Start

```
git clone https://github.com/Anuragmahipal/orbit-tv
cd orbit-tv
claude
```

Then say:

> Set up Orbit on my TV.

Claude shows you how to switch on debugging on the TV, saves a backup, and goes through the steps one at a time.
The full guide it follows is [here](.claude/skills/orbit-tv/SKILL.md), and you can also follow it by hand.

## Before you try it

- **Tested on one TV so far:** a Xiaomi MiTV-AXFR2 with Android 11. Others may need changes. If yours does, please open an issue.
- **It can be undone:** apps are switched off, not deleted, and the old home screen can come back. Apps you ask to uninstall have to be installed again.
- **Turn debugging off when you finish.** While it is on, computers you have approved can control the TV.
- You do this at your own risk. This project has no connection to Xiaomi, Google, Anthropic or the apps shown.

## Your privacy

- Photos stay on your computer and TV. Song names stay on the TV.
- Notes are stored in your own Firebase project, readable only by your TV and the people you add.
- Ask sends your request and the names of your apps to Google Gemini. On the free plan Google may use them to improve its products. Notes and photos are never sent.
- Weather comes from Open-Meteo, using the rough location you give.
- Your keys, photos and TV details are in `.gitignore`, so they stay out of your commits.

## Credits

Look inspired by [couch-tv](https://github.com/Seagey/couch-tv) (MIT), which also made five of the scenes. The clean-up steps use
[cleantv](https://github.com/JohnWayneeee/cleantv) (MIT). Photos from NASA and Unsplash, fonts Instrument Sans and Antonio (OFL), weather by
[Open-Meteo](https://open-meteo.com) (CC BY 4.0). Details: [CREDITS.md](launcher/app/assets/licenses/CREDITS.md).

The code is under the [MIT licence](LICENSE). The wallpapers and fonts keep their own licences.
