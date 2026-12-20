# Phase 5 audit: Home and game management (2026-12-20)

This is the README's Phase 5 list, item by item, checked against the code in `peanuts-native/`: the MaliPeanutGPT tree on Peanuts Native 0.1.11.

"Inherited" means the base already has the item; Valkryie did not write it. "Phone" means it was seen working on the SM-A076B with EA SPORTS FC 27 (user report or app log). Inherited items that this audit has not tried on the phone are marked **not checked on the phone**.

| Item | State | Where | Evidence |
|---|---|---|---|
| Unified Home dashboard | Inherited | `dev/peanuts/ui/Library.java`, `HomeViews` (grid, shelf, compact; zoom kept per view) | Phone: Home lists FC 27 and starts it (every run since 2026-12-16) |
| Game covers | Inherited | `Library.cover`, Game options › Pictures (`GamePictures`), the game's own icon from its control data | Phone: FC 27 shows its cover |
| Metadata | Inherited | `GamePage` header: version, publisher, play time (`PlayTime.line`), Switch 2 Edition chip | Phone: the FC 27 page shows them |
| Recently played | Inherited | Sort › Last played, the default (`LibrarySort.LAST`) | Code; upstream test `test_android_librarysort` OK |
| **Favourites** | **Added by Valkryie (2026-12-20)** | `PeanutsPrefs.favourites`, game-page button "☆ Add to favourites" / "★ Favourite", `LibrarySort.favouritesFirst`; a favourite's cover line starts "★ Favourite" | A JVM check of the order; `tests/valkryie` Library check; phone: user report 2026-12-20 |
| Search, sorting, filtering | Inherited | Find (`Library.find`); Sort: Last played, Name A–Z, Recently added, Play time; filters: All, Building, Ready, Build needed, Not supported yet (`HomeFilters`) | Code; upstream tests |
| Themes, backgrounds, controller navigation | Inherited | `ThemePage`, `SkinZip` (backgrounds, skins); D-pad and gamepad focus throughout Home (`Motion.focus`, `PadFocus`) | Code; not checked on the phone (no controller used) |
| Quick Settings / Control Center | Inherited as the in-game panel | `SidePanel`: Performance, Display, Controls, (Mods), General; `InGamePanel`; there is no separate system-wide Control Center | Phone: the panel opens in game (cap, mode changed through it) |
| Game library integration | Inherited | Settings › Library › Folders, `LibraryScanner` | Phone: FC 27 found in its folder |
| Supported import formats | Inherited | Base game and updates: `.nsp`, `.nsz`, `.xci`, `.xcz` (`BuildRequest.isDlcFile` and the scanner), built into a `.nup`; `.nup` imported as is; packs as `.zip` or a folder (`PackImportUi`) | Phone: FC 27's `.nup` built and runs; the other formats not checked on the phone |
| Per-game configuration | Inherited, plus Valkryie defaults | `GameSettings`, `Profile`, `RecommendedProfiles` (MaliPeanutGPT); Valkryie: Handheld default on phones of 12 GB or less (`ScreenMode`, FC 27) | Phone: FC 27 starts Handheld (log `opmode`) |
| Build/install queue, progress, cancellation | Inherited | `BuildQueue`, `BuildPipeline`, `BuildService` (foreground); the cover shows "Building N %" and the place in the queue; Stop, Remove from queue, Pause/Resume | Code; FC 27's build ran on the phone |
| Interrupted-operation recovery | Inherited | `BuildPipeline`: a build whose service is gone resumes (`resume`); `followPacker` follows a packer job that runs again; `BuildHistory` keeps "Build stopped" with its reason | Code; not checked on the phone |
| Save management, backup and restore | Inherited | `SaveUi`: back up to a `.zip` the player picks, restore from one; refused while a backup runs; "The app never deletes a backup" | Phone: user report 2026-12-20 (the .zip itself not seen over adb) |
| Mod and cheat management | Inherited | `CheatsPage`, `CheatFile`, `CheatImportUi`, `ModsPanel` (in-game Mods tab) | Code and upstream tests; not checked on the phone |
| Local multiplayer | Inherited | Peanuts Local rooms (`dev/peanuts/local`: Play together for games that import `nn::ldn`, a LAN room code) | Code; not checked (one device) |
| Firmware detection | Inherited, fonts only | Setup reads the firmware folder for the system fonts (`PeanutsPrefs.firmwareDir`, `fontsDir`); the firmware's system software is not run | Phone: setup done |
| Applet discovery and launching | **Not supported by the runtime** | The host is HLE: library applets are answered in the host (keyboard `hle_swkbd.c`, the controller applet, MiiEdit closes at once `hle_mii.c`); system applets (Home menu, album, Mii editor) cannot be launched, so nothing is offered | Code. None are offered, as the roadmap's "only for runtime-supported applets" asks |
| Complete user workflows | Partly | Set up → library → build → play → in-game panel → back, with FC 27 on the SM-A076B | Phone: done many times since 2026-12-16; with a favourite and a save backup, user report 2026-12-20. Cheats, mods, local play: not checked on the phone |

Nothing above is claimed for another phone or game.
