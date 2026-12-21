# Phase 6 audit: performance monitoring and safe tuning (2026-12-21)

This is the README's Phase 6 list, checked against the code in `peanuts-native/` (the MaliPeanutGPT tree on Peanuts Native 0.1.11) and against what the SM-A076B actually exposes.

"Inherited" means the base already has it; Valkryie did not write it. "Phone" means seen on the SM-A076B, read over adb (no screen use) from `adb shell` or from the app's own log and power CSV. The shell user (`adb shell`) has more access than an app, so a node the shell cannot read is taken as unreadable for the app too. The app's own log confirms this where it says so ("GPU MHz not readable", a cap of 0).

## Where the player sees the numbers

- **On a phone: the in-game overlay** (`dev/nxnative/android/Overlay.java`, styles in `dev/peanuts/overlay/Hud.java`: table (the default), pill, classic). Settings › Overlay sets its items and preset.
- The large stats page (`dev/peanuts/ui/StatsView.java`) is shown only on the second display of a dual-screen handheld (`GameScreen`, via `Companion`). The SM-A076B has one screen, so it never sees that page.
- **Power CSV** (`PowerMonitor`, MaliPeanutGPT): once a second, written next to the game's log under the app's external files `logs/` folder. Columns: fps, frame time, GPU time, current, voltage, power, battery temperature, thermal status, resolution scale and CPU placement.
- **Game log** `[vk] pace` lines, every 5 s: fps, GPU busy, thermal status and headroom, CPU MHz now/cap for each cluster, and GPU MHz (or "not readable").

## Metrics on the SM-A076B (MT6835, Mali-G57 MC2, Android 17)

| Metric | Source | On this phone | Overlay shows |
|---|---|---|---|
| FPS, frame time, 1% low, frame graph | The host's own frame clock (`Native.fps`, `Bridge.frameTimes`) | Reads | Yes (inherited) |
| GPU time per frame | Vulkan timestamps in the replay (`rate[5]`) | Reads (power CSV: 2198 of 2205 rows, median 78 ms, 2026-12-21) | Yes: "GPU x ms" (inherited) |
| GPU load % and clock | Adreno only: `/sys/class/kgsl/kgsl-3d0` | **No node** (not Adreno) | Left out (inherited behaviour) |
| GPU clock (Mali) | `/sys/class/devfreq/13000000.mali/*`, `/sys/class/misc/mali0/device/gpuinfo`, `/sys/kernel/ged/hal/*` | **Permission denied**, even to the shell | Not shown; the log says "GPU MHz not readable" |
| CPU clock now | `cpufreq/policy*/scaling_cur_freq` | Reads (log: 1700 / 2000 MHz, and 1150 / 900 at times) | **Since 2026-12-21: "CPU now 1.7/2.0 · 2.0/2.4 GHz"**, every cluster slowest first, where the cap does not read (Valkryie). The first build showed only the cluster with the most cores (the six 2.0 GHz A55), which hid the 2.4 GHz A76 |
| CPU top clock | `cpuinfo_max_freq` | Reads (2000 and 2400 MHz) | Part of "CPU now" |
| CPU clock cap | `scaling_max_freq` | **Unreadable** (the log's cap is 0) | Before: the row was left out. Now "CPU now" stands in its place |
| Temperature (°C) | `/sys/class/thermal/thermal_zone*/temp` (`SocZones`) | **Permission denied** for all 40 zones | Before: no row at all. Now the Thermal row stands in its place (below) |
| Thermal status | `PowerManager.getCurrentThermalStatus()` (API 29, public) | Reads: the thermal HAL is connected (`dumpsys thermalservice`); 2 (Moderate) for 1810 s and 3 (Severe) for 395 s in the 2026-12-21 run | **Since 2026-12-21: "Thermal Moderate"** row (Valkryie, `ThermalStatus`); before, only the classic style's dot used it |
| Thermal headroom | `PowerManager.getThermalHeadroom(10)` | Reads: 0.94–1.00 under load | Classic style's dot and the log (inherited) |
| Battery level, temperature, current, voltage, power | `BatteryManager`, `ACTION_BATTERY_CHANGED` | Reads; power only while discharging (786 of 2205 rows) | Yes (inherited, MaliPeanutGPT's session figures) |
| Game memory, phone RAM | `ActivityManager`, `/proc/self/status` | Reads | Yes (inherited) |
| Driver | The Vulkan driver's properties | Reads | Yes (inherited) |

Nothing here is claimed for another phone. Another device can expose more or less. Every reader treats a node that does not read as "no value" (−1 or NaN) and leaves its row out or shows a dash. It never guesses a value.

## Kernel control interfaces

Checked by a search of every `/sys` and `/proc` path in `android/app/src/main`, `android/app/src/ondevice`, `android/ondevice`, `dm/host`, `dm/gfx/vk_android` and `dm/peanuts`:

- **Every access is a read** (`O_RDONLY`, `"r"`/`"re"`, `FileReader`, `Files.readAllBytes`): `cpufreq` clocks and caps, Adreno `kgsl` nodes, thermal zones, `/proc/self/*`, `/proc/pressure/memory`, `vm.max_map_count`.
- **No writes** to a governor, a frequency, a devfreq node, a thermal zone or any other kernel control.
- What the app does change is limited to its own threads, through documented calls an app may make:
  - priority and nice (`setpriority`);
  - core placement within the cores its cpuset allows (`sched_setaffinity`);
  - Android's performance hint sessions (`APerformanceHint`, ADPF, which Valkryie extended to busy game threads on 2026-12-20).

  The system remains free to throttle all of them.
- On the SM-A076B, the CPU and Mali GPU frequency controls cannot even be read by the shell, and writing them would need root. No supported control interface exists for an app on this phone.

`tests/valkryie` (`Monitoring.test_no_writes_to_kernel_nodes`) fails on any line in those trees that names a `/sys` or `/proc` node, a cpufreq/devfreq/thermal file, or a governor, together with a write mode. Checked by mutation: an added `open(".../scaling_max_freq", O_WRONLY)` line fails the test.

## Tuning

- **None is offered, and none will be on this phone**:
  - no frequency, governor or voltage control;
  - no "performance/battery" preset that writes to the kernel;
  - no overclocking.

  This is the README's rule: "If the device does not expose a safe and supported control interface, Valkryie Native must show the feature as unavailable rather than attempting to force it."
- What the app does offer are the game's own runtime settings. They are inherited and are not device tuning:
  - console mode;
  - frame cap or limit;
  - resolution scale;
  - CPU placement (Auto by default);
  - the opt-in thermal cap (`DM_THERMAL_CAP`, a profile's `thermal_cap 1`), which holds 30 fps while Android reports Severe or worse (`dm_thermal_now` maps Android's status 3 to the cap's level 2), and lifts it after 30 s of a lower status.

  All of these lower or move the game's own work and never override the system's limits.
- The on-device packer pauses when the thermal status is Severe or worse, and resumes after it cools (`PackPolicy`, inherited).

## Warnings, acknowledgement, restore defaults

| Item | State | Where |
|---|---|---|
| Warning and acknowledgement before a risky control | **No tuning control exists to warn about.** The app's own dangerous actions already ask first (inherited): Advanced › Reset all (`Ui.confirmDanger`); the Experimental Mali Support notice before a game on the Mali staging path | `AdvancedPage`, `GameActivity` |
| Restore defaults | Inherited: Game settings › Reset to defaults (per game), Advanced › Reset all (per game or every game), controller map › Reset to default | `GameSettings`, `AdvancedPage`, `PadMapUi`, `Prefs` |
| Permission failures | Handled: a denied node is no value, the row is left out or replaced (above). On the phone, the log shows "GPU MHz not readable" and CPU caps of 0, with no error or crash | `DeviceStats`, `Overlay.readCpu`, `SocZones`, `vka_perf.c pace_cpu` |
| Device instability | The 2026-12-21 run (about 40 min, Handheld, charging most of the time) held thermal status 2 throughout and 3 for 395 s. It ended "stopped by the user", with no crash line in the log | App log and power CSV |

## Changed by Valkryie in this phase

- `dev/peanuts/overlay/ThermalStatus.java` (new, pure Java): the word for each Android thermal status and its colour (Moderate yellow, Severe and worse red), and when the row shows:
  - always where no temperature reads;
  - beside a temperature from Light up;
  - with the item switched off, only from Severe up.
- `Hud.java`:
  - the table's **Thermal** row and the pill's word come from `getCurrentThermalStatus()`, asked at most once a second;
  - the table's **CPU now** row (clock now over top clock) shows where the cap does not read.

  Both are read only.
- Tests:
  - `ThermalStatusJvmTest` (run by `tests/valkryie`);
  - the wiring check;
  - the no-writes guard.

The classic overlay style is unchanged. It still prints "TEMP ?" where no zone reads; its throttle dot already uses the thermal status.

## Verified on the phone

- The user saw the Thermal and CPU now rows in game on the new build (user report, 2026-12-21); the 14:22 run's log shows thermal status 2, so the row read Moderate.

## Not verified

- Any other device, and any metric on an Adreno phone (the kgsl rows).
