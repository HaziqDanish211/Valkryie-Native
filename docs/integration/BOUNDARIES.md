# Boundaries: MaliPeanutGPT, Peanuts Native 0.2.2.1 and Valkryie's own changes

Valkryie Native is one Android app built from one tree, `peanuts-native/`, which is MaliPeanutGPT `5fda9d8b`, Community Preview 3.1 (first `8f398251`; [ADR 0003](../decisions/0003-malipeanutgpt-base.md)).
This page sets out who owns which part, the interfaces between the parts, and the rules that keep them apart, so that an upstream update does not collide
with our changes. [local_changes.tsv](local_changes.tsv) lists every file involved, and `tests/valkryie/test_regressions.py` enforces it.

## The layers

| Layer | Owner | Our rule |
|---|---|---|
| Emulation core, HLE, the loader (`dm/` except `dm/host/android/input*`) | MaliPeanutGPT | Unchanged. Only `pack_worker.c` is touched, for the application ID |
| **Graphics: NVN → Vulkan replay and the Mali paths (`dm/gfx/`)** | MaliPeanutGPT | **Byte-for-byte MaliPeanutGPT's.** A change needs an ADR first, then a new FC 27 check on the phone |
| Input host (`dm/host/android/input_map.*`, `input_android.*`, `jni_android.c`) | Peanuts 0.2.2.1 touch feel on MaliPeanutGPT's input | Additions only. MaliPeanutGPT's controller, join-screen and motion code stays its own |
| Launcher JNI shim (`android/app/src/main/cpp/nxlaunch.c`) | MaliPeanutGPT | Two weak-linked exports added (`touch2`, `touchTune`) |
| App: Java UI (`android/app/src/main/java`) | MaliPeanutGPT, with the on-screen controller and overlay from Peanuts 0.2.2.1 | Ported files are kept as upstream wrote them. Adaptations are marked `VALKRYIE` |
| Identity and branding (application ID, label, version, icons, colours, About) | Valkryie | Ours. Upstream credit stays in About and NOTICE |

## Interfaces between the layers

1. **Java → native input.** `dev.nxnative.android.Native`:
   - `touch(action, pointer, x, y)` (MaliPeanutGPT);
   - `touch2(…, size)` and `touchTune(pair, diagonal, dpadSlide, method, contact)` (from 0.2.2.1).

   They reach `nxhost_input_touch2` and `nxhost_touch_tune` (`input_android.h`) in two ways: through `libnxlaunch` (weak symbols: an older host falls
   back to `touch`, or ignores the feel), and through `RegisterNatives` in `libnxhost` (`jni_android.c`). `libnxhost.map` exports `nxhost_*`.
2. **Touch model.** `input_map.h`, a pure C library with host tests (`t_android_input`):
   - `nxin_touch_event2` and `nxin_touch_tune` are additions to MaliPeanutGPT's `nxin_touch_*` API;
   - no existing function was removed or changed in signature.
3. **Overlay.** MaliPeanutGPT's `dev.nxnative.android.Overlay` keeps driving the stats:
   - it calls `dev.peanuts.overlay.Hud.powerInfo(PowerMonitor.Snapshot, scale, affinity, backend)`, which is MaliPeanutGPT's API, re-added to the 0.2.2.1
     Hud;
   - the Hud reads the rest itself (`DeviceStats`, `GameStats`, `FrameStats`).
4. **Settings.**
   - `TouchPage` and its sibling pages store under the `TouchControls` preferences that 0.2.2.1 defines.
   - `TouchControls.mode(Context, titleId)` replaces MaliPeanutGPT's `mode(Context)`. Its callers are `GameActivity` and `TouchPage`.
   - `SettingsSections` places the "On-screen controller" row, and `SettingsHelp` describes it.
5. **Branding.**
   - The theme colours are the `bn_*` resources (`main/res/values*/colors.xml`), with their Classic copies (`peanuts/res/values*/peanuts_classic_colors.xml`,
     kept equal by `peanuts/tests/test_themes.py`).
   - Icons come from `docs/branding/valkryie-logo.png` through `scripts/make_launcher_icons.py`.

## Not integrated, and why

| Component | From | Why not |
|---|---|---|
| AHB alias, BC decode, Valhall breadcrumbs | Valhall Native | Replaced by MaliPeanutGPT's own Mali paths; mixing them gave black or striped kits on FC 27 (ADR 0003) |
| Peanuts 0.2.2.1 core and graphics | Peanuts Native | MaliPeanutGPT's graphics do not build on it (8 failing objects), and staging alone gave black kits (ADR 0003) |
| In-game Peanuts, Players and online tabs, `dev.peanuts.online` (Nextendo) | Peanuts 0.2.2.1 | They need the Nextendo online account service, which the user did not ask for |
| `Toasts` and the Glass theme parts | Peanuts 0.2.2.1 | About 800 lines for three short messages; `android.widget.Toast` is used instead |
| `Bridge.graphSolid` (native graph colours) | Peanuts 0.2.2.1 | MaliPeanutGPT's host has no such call |
| Per-controller setup and join-screen changes in `input_android.c` | Peanuts 0.2.2.1 | Outside the touch port; they touch MaliPeanutGPT's controller code |
| MaliPeanutGPT's "Compact (Watt)" overlay preset | MaliPeanutGPT | The 0.2.2.1 overlay settings were taken whole; the power rows are kept |

## Checks

- `scripts/valkryie_checks.sh` runs the Valkryie checks (`tests/valkryie`), the theme checks and the native input test. Run it before each commit that
  touches `peanuts-native/`.
- The upstream's own suites (`peanuts-native/peanuts/tests`, `peanuts-native/dm/tools/tests`) are compared against a clean HEAD worktree. What counts is
  new failures, since MaliPeanutGPT carries its own failing tests (about 60 and 120).
