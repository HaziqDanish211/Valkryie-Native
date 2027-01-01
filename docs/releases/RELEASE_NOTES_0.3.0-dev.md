**This is a development build, for testing only. It has not been tested on any phone yet.** For normal use, take [0.2.0](https://github.com/HaziqDanish211/Valkryie-Native/releases/tag/valkryie-v0.2.0).

## What this build is for

It moves the app to the latest Peanuts Native (0.2.3.1) and keeps the ARM Mali graphics work of MaliPeanutGPT. The test is whether games still draw correctly on Mali phones after the move. An earlier merge of this kind drew black kits in EA SPORTS FC 27.

Please check in EA SPORTS FC 27:

- no black screen;
- kits, players and the pitch have the right colours;
- menus show completely;
- the frame rate, compared with 0.2.0.

If something is wrong, send a screenshot and the file from Settings › Help › Export diagnostics.

## What changed since 0.2.0

- The base is Peanuts Native 0.2.3.1 (it was MaliPeanutGPT Community Preview 3.1, on Peanuts Native 0.1.11), with its newer launcher, in-game panel and game profiles.
- MaliPeanutGPT's Mali work is merged in: staging, BC texture decoding, ASTC output, robust access and the Mali settings.
- Frame generation is now Peanuts Native's (LSFG or ZeroFG). MaliPeanutGPT's own version is gone, so set it again.
- Resolution scale and Super Resolution are separate settings.
- Kept: favourites, the Mali Compatibility Center, Export diagnostics, CPU affinity and the blue theme.

## Checked so far

The engine's C tests and the project's own 39 checks pass. 23 of 571 Python test files from Peanuts Native fail; the reasons are in [DEVELOPMENT_STATUS.md](https://github.com/HaziqDanish211/Valkryie-Native/blob/main/docs/DEVELOPMENT_STATUS.md).

## Installing

- This APK is signed with the **debug key**. It installs over an earlier **dev** build and keeps its data.
- It **does not install over the 0.2.0 release**: both use the same application ID with different keys. Uninstalling 0.2.0 **deletes the app's data, saves included**. Copy `Android/data/dev.valkryie.android.valkryie/files/saves/` somewhere safe first.
- Games may need to be prepared again.
- No games, keys or firmware are included.

## Source

GPL-3.0-or-later. The source is the tag `valkryie-v0.3.0-dev`, also attached as an archive. The large shader tables are kept as Git objects: in a clone, run `python3 scripts/tables.py get` in `peanuts-native/`.
