# Valkryie Native user guide

Valkryie Native plays Nintendo Switch 1 games on Android phones, and it is aimed at Mali GPUs. This guide covers using the app. Feature status is in [README.md](../README.md), and what was tested on which phone is in [compatibility/DATABASE.md](compatibility/DATABASE.md).

**What you need:** an arm64 Android phone with Vulkan, your own Switch keys (`prod.keys`), and your own game dumps (NSP or XCI). Firmware is optional: games use it for their fonts and Miis. The app does not come with keys, firmware or games, and this guide does not say where to get them.

**Tested so far:** one phone (Samsung SM-A076B, Mali-G57 MC2) and one game (EA SPORTS FC 27). Every other phone and game is **untested**.

## 1. Install

1. Install the APK and allow installing from this source if Android asks. An update installs over the old version and keeps your data.
2. The first start walks you through setup:
   - **File access**, so the app can read your game folders and firmware.
   - **Keys**: pick your `prod.keys`.
   - **Firmware**: optional, and you can choose Later.
   - **Games**: pick the folder that holds your games.

## 2. Add and prepare a game

- Home lists the games in your folders. **Add game** adds another file or folder.
- A new game must be **prepared** once before it plays. The app builds the game's pack and shaders on the phone. This takes a while and uses storage. Keeping the phone charging and cool helps.
- When the card says Ready, **Play** starts the game.

## 3. While playing

- The **in-game panel** (the quick menu button, or the controller's) has the overlay, frame rate cap, controls and Exit.
- The **overlay** (Settings › Graphics › Overlay) shows:
  - the frame rate and frame times;
  - battery and power;
  - the CPU clock now, for every core cluster;
  - Android's **thermal status** (None, Light, Moderate, Severe…). Severe means the phone is throttling.
- The app reads these values but never changes CPU or GPU clocks. It does not bypass thermal limits.
- Long sessions get slower as the phone heats ([KI-2](compatibility/KNOWN_ISSUES.md)).

## 4. Settings worth knowing

- **Console mode** (Graphics): Docked draws up to 1080p, Handheld up to 720p. Handheld is faster on small phones.
- **Frame rate cap**: 30 is steadier than 60 on a slow phone.
- **GPU driver**: the **system driver** is the default and is the one recommended. A custom driver is optional and experimental. If a custom driver misbehaves, go back to System.
- Anything marked **Experimental** is listed with the reason in [EXPERIMENTAL.md](EXPERIMENTAL.md).
- Each game's own settings (from its card) come before the settings for every game.

## 5. Mali Compatibility Center

Open it from the GPU button on Home, or from Settings › Help › Mali Compatibility Center. It shows:

- this phone, its GPU, the system Vulkan driver and its extensions;
- the driver the games use, and the **drawing path** it takes;
- whether this phone has been **tested** with Valkryie Native.

Detected is not the same as tested: a detected feature does not mean a game runs well.

## 6. Reporting how a game ran

1. In the Mali Compatibility Center, choose **Write a game report…**.
2. Pick the game and its status: Not Tested, Boots, In-Game, Playable, Graphical Issues, Crashes or Not Compatible.
3. Optionally add notes and the frame rate you saw.
4. The app fills in the phone, the driver, the drawing path and the game's settings. It reads the frame rate from the game's newest log when it can.
5. Use **Copy report + log** to copy the report with a short log excerpt (folder paths hidden), or **Share report**.

Your report starts as "Experimental (not reviewed)". A frame rate stays "not confirmed" until someone checks the log ([compatibility/REPORT_FORMAT.md](compatibility/REPORT_FORMAT.md)). **Check a pasted report** tells you whether a report you copied is complete.

## 7. When something goes wrong

1. **The game does not start:** Settings › Help › **Readiness check** names what is missing.
2. **The graphics are wrong or nothing draws:**
   - check the drawing path in the Mali Compatibility Center;
   - run the **Graphics self-test**;
   - go back to the system driver.
3. **The game crashed:** the app shows why the game stopped, when Android says, with **Share log**.
4. **Reporting a bug:** use Settings › Help › **Export diagnostics**. It makes one .zip with:
   - this phone's GPU report and readiness facts;
   - the newest five run logs, with their digests and power traces.

   Folder paths are hidden unless you choose Keep paths. No keys, games or saves go in.

Known issues and what helps with each are in [compatibility/KNOWN_ISSUES.md](compatibility/KNOWN_ISSUES.md).

## 8. Licenses

Valkryie Native is free software under the GNU GPL, version 3 or later. Settings › Help › **Licenses and notices** shows, offline, the GPL, the project's notice and the license of every part it is built on. If you pass the app on, you must also offer its complete source.
