# Samsung SM-A076B: Mali-G57 MC2 (MT6835)

The only device Valkryie Native has been run on so far. Every result below is from this phone, read from the app's own logs and readiness report over adb. "User report" marks what the user saw on screen.

## Device

| | |
|---|---|
| Model | Samsung SM-A076B |
| SoC | MediaTek MT6835 (Dimensity 6300): 6 × Cortex-A55 at 2.0 GHz, 2 × Cortex-A76 at 2.4 GHz |
| GPU | Mali-G57 MC2 (vendor 0x13b5, device 0x90930010) |
| RAM | 7.3 GiB as Android reports it; 4 GB zram swap |
| Android | 17 (SDK 37), arm64-v8a |
| Screen | 720 × 1600, 120 Hz |

## GPU drivers

| Driver | Vulkan | Driver ID | Placed memory maps | Readiness (FC 27) | Draws FC 27 | Notes |
|---|---|---|---|---|---|---|
| **System** (Arm r56p0, `v1.r56p0-19eac0…`) | 1.4.343 | 9 (Arm proprietary) | No (`memory.placedProbe`: remap failed); no exported-memory alias | WARN since 2026-12-20 (was FAIL): the Mali shadow/staging path | Yes, no glitch (user report) | **Default.** The fastest of the three |
| PanVK FristOneRR v4.0.1 (Mesa 27.0.0) | 1.3.366 | 20 (PanVK, non-conformant) | Advertised | PASS | Yes | Median 10.6 fps docked, against 13.1 on the system driver (one unmatched run, 2026-12-19) |
| PanVK faux123 universal v2.0.0 (Mesa 26.3.0-devel) | 1.3.363 | 20 | Advertised | PASS | Not recorded | Installed once; no run kept |

Custom drivers are optional. The app installs them from the user's choice only, and the system driver stays the default.

## Games

| Game | Version | Status | Best settings here | Frame rate | Date |
|---|---|---|---|---|---|
| EA SPORTS FC 27 (`0100C49025D3E000`) | Update v524288 (1.8d) | Playable, no visual glitch (user report) | System driver, Console mode Handheld (the default on this phone since `8427d020`), frame cap 60 | Median 20.8 fps (p10 12.8) in a 266 s run of menus, load and a match; 13 frames over 250 ms, none in play | 2026-12-20 |

Other games: **not tested** (the user owns only FC 27).

### FC 27 settings compared (same phone, system driver unless noted)

| Run | Settings | `[vk] fps:` median (p10) | Frames ≥ 250 ms |
|---|---|---|---|
| 2026-12-16 20:57 | Docked, cap unset | 10.3 (4.5) | 52 in 240 s |
| 2026-12-19 19:07 | Docked, PanVK FristOneRR, cap 60 | 10.6 (5.2) | 62 in 173 s |
| 2026-12-20 14:22 | Handheld, cap 60, game threads in ADPF | **20.8 (12.8)** | 13 in 266 s |
| 2026-12-20 14:30 | Handheld, cap 30, game threads in ADPF | 16.8 (9.6) | 17 in 303 s |
| 2026-12-21 10:04 | Handheld, about 40 min, charging most of it | 9.4 (5.5) | not counted |

None of these is a controlled A/B: scenes and lengths differ.

The 2026-12-21 run is long, and the phone sat at thermal status 2 throughout and 3 (Severe) for 395 s: a long session here runs at about half of a short one's rate. Not a controlled comparison.

## What the app can read here (Phase 6)

- **Readable:** CPU clock now and top clock; Android's thermal status and headroom; battery level, temperature, current and voltage; the game's own frame and GPU times.
- **Not readable:** Mali GPU clock and load (devfreq, `gpuinfo`, `ged`: permission denied); the CPU cap (`scaling_max_freq`); every thermal zone.
- The overlay shows "Thermal <status>" and "CPU now" in their place (2026-12-21).
- No CPU or GPU control is writable by an app, so no tuning is offered.

Details: [PHASE6_PERFORMANCE_AUDIT.md](../PHASE6_PERFORMANCE_AUDIT.md).

## Known limits on this phone

- **Thermal:** thermal status 2 (and briefly 3) through most runs, with CPU caps (battery 38–39 °C). The app does not bypass it.
- **Memory:** the load into a match swaps (1000–4300 major page faults in a frame), so freeing RAM before playing helps.
- **Graphics selftest** (system driver, 2026-12-20): every check passes except `int_rt FS_COMPAT uint->R32_SINT` and `m6f arch-opt`.
  - `FS_COMPAT` is a known Mali result in MaliPeanutGPT's `docs/mali-port/M4B_INTEGER_RT_REPORT.md`.
  - `arch-opt` is an optimisation that is off in game (`arch_opt=0`).
- **GPU-bound:** a long frame's GPU time is about 47 ms (median) in Handheld.

Details and logs: [DEVELOPMENT_STATUS.md](../DEVELOPMENT_STATUS.md), "Phase 4".
