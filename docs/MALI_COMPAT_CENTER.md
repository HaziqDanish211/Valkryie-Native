# Mali Compatibility Center (2026-12-21)

This page implements README planned feature 2. It brings together what the app already had in separate places, and adds the full Vulkan extension list.

## Where it opens

- The **GPU** button in Home's header, between FAQ and Settings.
- **Settings › Help › Checks › Mali Compatibility Center.**

## What it shows

| Card | Source | Label |
|---|---|---|
| This phone | `Build` (model, SoC, Android, ABI), `ActivityManager` (RAM) | Detected |
| GPU: the system driver | `Native.vkSystemInfo` (`nxlaunch.c`): the system loader `libvulkan.so` asked directly. It makes an instance, reads the first GPU's properties and driver properties (Vulkan 1.2), and every device extension, then destroys the instance | Detected now |
| Driver the games use | The picked driver (`GpuDriver.selected`) and its readiness facts (`ReadinessActivity.probe`, shared in the process). The drawing path follows `vka_dev.c`'s rule: placed maps, else the exported alias, else Mali shadow/staging buffers on Arm (9) or PanVK (20), else none | Readiness facts (or "Changed: open this page again") |
| Tested with Valkryie Native | `CompatReport.TESTED`. Every row records a real run, with its source; today only the SM-A076B with FC 27 | Tested / Not tested |
| Device extensions | The system driver's list, with spec versions; hidden until "Show all" | Count |

The page also has these buttons:
- GPU driver…
- Readiness check
- Graphics self-test
- Read again
- Share report
- Copy report

The report is plain text and contains every card, including all the extensions.

## Design

- The page runs in the readiness process (`:readiness`), beside `ReadinessActivity`. Asking Vulkan loads a host and a driver, and the launcher's process never does that.
- The picked driver is probed once per process (`ReadinessActivity.probe`). The page and the Readiness check never open two drivers in one process.
- Everything is read only. Nothing here picks a driver, sets an environment variable or changes a setting. `tests/valkryie` (`CompatCenter`) checks that the native call makes no device and allocates no memory.
- Detected facts and tested results are kept apart: a phone is "tested" only through `CompatReport.TESTED`.

## Files

- New:
  - `CompatCenterActivity.java`;
  - `CompatReport.java` (plain Java, `CompatReportJvmTest`);
  - `res/drawable/ic_gpu.xml`.
- Changed:
  - `nxlaunch.c` (`vkSystemInfo`);
  - `Native.java`;
  - `ReadinessActivity.java` (the probe moved into `loadHost`/`probe`/`facts`, same behaviour);
  - `MainActivity.java` (button and row);
  - `SettingsSections.java`, `SettingsHelp.java`, `AppScreens.java`;
  - the manifest;
  - `SettingsSearchJvmTest.java` (a search for "driver" now also finds the new row).

All are listed in `docs/integration/local_changes.tsv`.

## Checked

- `tests/valkryie`: OK, including `CompatReportJvmTest`.
- `peanuts/tests`, each script as upstream's CI runs them (JDK 17): the same 13 failing scripts as a clean worktree of HEAD, after the settings search expectation was updated.
- `dm/tools/tests` (`pr_checks.sh` step 1): the same 249 failing or erroring tests as HEAD, none new. This environment fails many more than the 7 recorded on 2026-12-16 (for example tests that load macOS's `libproc.dylib`), on HEAD and on the change alike.
- `nxlaunch.c` syntax-checked with the NDK's clang (`-Wall -Wextra`): no warning.
- APK: BUILD SUCCESSFUL, 131.2 MB, SHA-256 `d432ab7a…fa95`, `apksigner` OK. `libnxlaunch.so` exports `Java_dev_nxnative_android_Native_vkSystemInfo`, and the manifest puts the page in `:readiness`.

## Verified on the phone

- SM-A076B, 2026-12-21 (user report: "dah check semua ada"): Home's GPU button opens the page and every card is filled; the overlay's CPU now row shows both clusters.

## Not verified

- Any phone other than the SM-A076B. Any custom driver's own extension list: the page lists the system driver's extensions, while the Readiness check covers the picked driver.
