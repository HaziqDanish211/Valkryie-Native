# Valkryie Native 0.2.0 (released 2026-12-21)

This is the first version with Valkryie Native's own features on top of MaliPeanutGPT Community Preview 3.1 (`5fda9d8b`). The version follows [VERSIONING.md](../VERSIONING.md): Y is raised for new features. Everything below was built and tested as described. Anything not tested is marked so.

## What is new since 0.1.0

- **Mali Compatibility Center** (Home's GPU button, Settings › Help). It shows the phone, the system Vulkan driver and its extensions, the driver the games use and its drawing path, and the devices this app was tested on.
- **Compatibility reports** (README Phase 7):
  - report format 1, with seven status labels;
  - levels worked out from the evidence (Verified, Experimental, Untested);
  - a frame rate shows as measured only when its log was checked;
  - Write a game report, Copy report + log (folder paths hidden), Check a pasted report;
  - the repository database [compatibility/DATABASE.md](../compatibility/DATABASE.md).
- **Export diagnostics** (Settings › Help). One .zip with the GPU report, the readiness facts and the newest five run logs, with their digests and power traces. Folder paths are hidden by default.
- **Licenses and notices, offline** (Settings › Help): the GPL, the project's NOTICE and every third-party license, 29 texts in all, carried in the APK.
- **Overlay:**
  - Android's thermal status;
  - the CPU clock now, for every core cluster, where the phone denies the kernel's nodes.
- **Favourite games** on Home.
- **Mali staging path:** placed memory maps are a warning on this path, not a failure, and the readiness check shows one row for it.
- **Experimental labels:** frame generation and any custom GPU driver now carry an Experimental badge. [EXPERIMENTAL.md](../EXPERIMENTAL.md) lists every experimental feature.
- **FC 27** starts in Handheld on phones with 12 GB of RAM or less. Busy game threads join Android's performance hint session.

## Fixed

- **Button icons in game text** (for example "Press Ⓐ") showed as `?`. The builds made in this environment had no `nintendo_ext.ttf`, because Python's `fontTools` was missing at build time. It is installed now, and the release script refuses to build without it.

## Tested

| Device | GPU and driver | Android | Game | Result |
|---|---|---|---|---|
| Samsung SM-A076B (MT6835) | Mali-G57 MC2, system driver Arm r56p0 | 17 | EA SPORTS FC 27, update 1.8d | Playable. Median 20.8 fps in a 266 s run, Handheld, cap 60. Experimental: Mali staging path. See [the report](../compatibility/reports/0100C49025D3E000_SM-A076B_2026-12-20.txt) |

Every other phone and game is **untested**. The device check of this exact build is recorded in the checklist below.

## Known limitations

- Only one phone and one game have been tested.
- Arm's Mali driver has no placed memory maps on the tested phone, so games draw through the slower, experimental staging path ([KI-1](../compatibility/KNOWN_ISSUES.md)).
- Long sessions throttle as the phone heats; about 40 minutes ran at about half the speed of a short run ([KI-2](../compatibility/KNOWN_ISSUES.md)).
- Loading a match swaps on phones with 8 GB of RAM or less ([KI-3](../compatibility/KNOWN_ISSUES.md)).
- Firmware applets and the HOME menu (qlaunch) do not run: the runtime is HLE. Software keyboards are an Android input box, the Mii editor is replaced, and shop applets do nothing.
- No CPU or GPU tuning is offered: on the tested phone no control is writable by an app.
- Some licensing items are still under review (NOTICE, "Items under legal review").

## Installing

- A **release** APK is signed with the owner's key. A dev build is signed with the debug key. Android will not install one over the other.
- Moving from a dev build to a release means uninstalling first, which **deletes the app's data**, saves included. Copy `Android/data/dev.valkryie.android.valkryie/files/saves/` first ([RELEASING.md](../RELEASING.md)).

## Source

Valkryie Native is GPL-3.0-or-later. The release comes with `valkryie-native-0.2.0-source.tar.gz`, the complete source of the commit it was built from.

## Release checklist for 0.2.0

See [RELEASE_CHECKLIST.md](../RELEASE_CHECKLIST.md). Results are filled in below as they are made.

- `tests/valkryie`: OK (38 tests), 2026-12-21.
- `check_licenses.py --check` and `compat_db.py --check`: ok.
- `peanuts/tests`: 13 failing scripts, the same as before these changes. `dm/tools/tests`: 1726 tests, 37 failures and 212 errors, the same set as before.
- Release build with a throwaway test key (not for distribution): it built, it is not debuggable, `apksigner` OK, 29 notices, `nintendo_ext.ttf` present.
- Signed with the owner's key: done 2026-12-21 by `scripts/build_release.sh` at commit `609469f5`. Signing certificate SHA-256 `e3f5154a5bdd4f5e97a6f89d17822ee97004f561f47fb16f9a89ec439151dd83` (CN=Valkryie Native). The key is kept outside the repository by the owner.
  - `valkryie-native-0.2.0.apk`: SHA-256 `c4fa9941db0889f85728c3588825217e0923519b951b1da785e52b4836320915`
  - `valkryie-native-0.2.0-source.tar.gz`: SHA-256 `b4e4ac0ff77b929646f1529f00cc9bcadf1cb12ac01f281e9da522a338d4abb0`
- Published 2026-12-21 at the owner's go-ahead: GitHub release [valkryie-v0.2.0](https://github.com/HaziqDanish211/Valkryie-Native/releases/tag/valkryie-v0.2.0) (tag on `609469f5`). The assets are the APK, the source archive, `SHA256SUMS` and `BUILD.txt` (the SDK path shortened). GitHub's digests of the APK and the archive match the checksums above.
- Device test of the 0.2.0 dev build: Samsung SM-A076B, system driver, 2026-12-21 17:09 run. The log reads:
  - build `Valkryie-Native-0.2.0-dev`;
  - FC 27, about 393 s (the last long frame at 392.66 s), stopped by the user, no crash;
  - `[vk] fps:` median 16.9, p10 5.4 (25 samples);
  - thermal status 2 with CPU caps;
  - `DM_SHARED_FONT_EXT` names the extension font.

  The user went through the new pages and the run ("dh"). This is one run, not compared with another.
