# Console Home (2026-12-21)

A full-screen, landscape Home for a controller, in Valkryie's own look. It is not Nintendo's Home menu (qlaunch): that is a firmware program, and this HLE runtime cannot run it (see the 2026-12-21 session record). This page only reads the app's own library and starts games through Home's own Play.

## How it opens

- **Settings › App › Console Home** opens it.
- **Settings › App › Start in Console Home** (off by default) opens it when the app starts and again when a game ends.
- **Leave** (or B) goes back to the usual Home until the app starts again.

## Look (redesigned 2026-12-21)

The layout follows a console UI concept the user chose: a fan design by Matthew Rancatore, seen on Pinterest as "Console ui design". The page uses no picture or asset from it. The colours are Valkryie's own, and the icons were drawn for this app.

- A soft gradient background: the logo's blues into violet, with a warm corner.
- A frosted glass panel holding:
  - a header ("All games" or "Favourites", plus the count);
  - a row of rounded covers, with the chosen one framed in white and slightly larger, and the last played game marked "Last played";
  - the game's name and state;
  - a hairline, then the button hints.
- Under the panel, a glass pill of round coloured buttons: Miis, Mali Center, Favourites only, Settings and Leave.

## What it shows

- **Top bar:** the app's name, the clock and the battery.
- **A row of large covers.** The order is: favourites first, then the most recently played, then the rest A to Z (`ConsoleNav.ORDER`). The covers are the same pictures Home shows: the player's own cover, else the icon Home keeps, else the game's control-data icon.
- **Under the row:** the chosen game's name (★ for a favourite), its state (Ready, Needs preparing, or Not supported yet) and its play time.
- **Buttons (the dock):** Miis, Mali Center, Favourites only, Settings and Leave.

## Controls

| Key | Does |
|---|---|
| D-pad left / right | Choose a game |
| L / R | First / last game |
| A, D-pad centre, Enter | Play. A game that is not ready opens its page, where Prepare is |
| X | The game's page |
| Y | Favourite on or off |
| Select (or the ★ button, or the header) | All games or favourites only |
| Start | Settings |
| B, Back, Escape | Leave |
| Touch | A tap chooses; a tap on the chosen cover plays |

## Design

- `ConsoleHomeActivity` starts no game itself. It returns its choice (play, page, settings or leave) to `MainActivity`, which plays through `launch(g)`. That is the same path as Home's Play, with the mods, edition and pack checks.
- It runs in the launcher's process, so the result goes to `MainActivity`.
- The order and the keys live in `ConsoleNav` (plain Java, `ConsoleNavJvmTest`).
- Its Settings rows are in their own group, App › Console Home. This leaves the inherited Look group as it was (`test_home_views` pins it).

## Checked

- `tests/valkryie`: OK, including `ConsoleNavJvmTest` and the wiring check.
- `peanuts/tests`: the same failing scripts as a clean HEAD. The settings search expectation now includes the two new rows for "console".
- `dm/tools/tests`: the same failures as HEAD, plus one `test_romfs_image` failure in the full run. That test passed 3 out of 3 times alone, and no `dm/` file changed, so it is flaky and not from this change.
- APK: BUILD SUCCESSFUL, SHA-256 `82780f2d…4aa9`, `apksigner` OK.

## Not verified

- Console Home on the phone (user check), and with a real controller.
