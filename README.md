# Valkryie Native

**An Android Nintendo Switch emulation project built through dual-upstream integration, with a focus on broad ARM Mali compatibility, system-driver support, and safe performance tools.**

[![Platform](https://img.shields.io/badge/Platform-Android-green)]()
[![Architecture](https://img.shields.io/badge/Architecture-ARM64-blue)]()
[![GPU Focus](https://img.shields.io/badge/GPU-ARM%20Mali-orange)]()
[![Development](https://img.shields.io/badge/Status-Under%20Development-yellow)]()
[![Approach](https://img.shields.io/badge/Approach-Dual%20Upstream-purple)]()

---

## Table of Contents

- [About](#about)
- [Project Identity](#project-identity)
- [Upstream Foundations](#upstream-foundations)
- [Goals](#project-goals)
- [Core Principles](#core-principles)
- [Planned Features](#planned-features)
- [Performance and Tuning Safety](#performance-and-tuning-safety)
- [Architecture](#system-architecture)
- [GPU and Driver Strategy](#gpu-and-driver-strategy)
- [Firmware and User-Provided Content](#firmware-and-user-provided-content)
- [Development Roadmap](#development-roadmap)
- [Compatibility and Testing](#compatibility-and-testing)
- [Repository Structure](#repository-structure)
- [Contributing](#contributing)
- [Credits](#credits-and-acknowledgements)
- [Licensing](#licensing)
- [Legal Notice](#legal-notice)
- [Project Status](#project-status)

---

## About

Valkryie Native is an Android-focused Nintendo Switch emulation project built by adapting and integrating existing open-source software.

The project is **not being developed from scratch**. It follows a fork-based approach and aims to bring useful upstream work together into a coherent Android application, with particular attention to ARM Mali GPU devices.

The long-term goal is to provide a unified application for game-library management, runtime integration, graphics compatibility information, per-game configuration, diagnostics, and carefully controlled performance tools.

Valkryie Native is an independent project. It is not the same project as ValkyrieVK.

## Project Identity

Valkryie Native distinguishes between:

| Category | Meaning |
|---|---|
| Upstream foundations | Existing projects whose source code and development are foundational to Valkryie Native. |
| Integrated components | Selected upstream modules or changes adapted after compatibility, dependency, and license review. |
| Valkryie Native work | New application interfaces, integration code, diagnostics, safety checks, and project-specific improvements. |

The project will preserve upstream attribution and history wherever practical. It will not claim ownership of upstream work or describe an upstream feature as a Valkryie Native implementation until it has actually been integrated and verified.

## Upstream Foundations

Valkryie Native started from a **dual-upstream foundation strategy**: both projects below were studied as first-class foundations.

> **Current base (since 2027-01-01, [ADR 0004](docs/decisions/0004-peanuts-0231-base.md)):** Peanuts Native 0.2.3.1 with MaliPeanutGPT's Mali work merged in. Not yet tested on the phone; release 0.2.0 is the last one on MaliPeanutGPT's whole tree.
>
> **Base until 0.2.0 (since 2026-12-16, [ADR 0003](docs/decisions/0003-malipeanutgpt-base.md)):** the whole MaliPeanutGPT tree is the base. Valhall Native's graphics were dropped after testing on a Mali device. The on-screen controller and the stats overlay were taken from Peanuts Native 0.2.2.1. Every local change is listed in `docs/integration/local_changes.tsv`.

### 1. Valhall Native

Repository: https://github.com/NeeKinG-bot/valhall-native

Valhall Native was one of the two primary upstream foundations evaluated for reusable Android emulation functionality, Mali-oriented work, and related application/runtime components. Its graphics components are not part of the current tree (ADR 0003).

### 2. MaliPeanutGPT

Repository: https://github.com/Elphari97/MaliPeanutGPT

MaliPeanutGPT is an experimental ARM Mali-focused fork in the Peanuts Native ecosystem, relevant to Mali compatibility work, driver handling, and related Android emulation features. It is the current base: Community Preview 3.1 (`5fda9d8b`).

### Dual-Upstream Integration Policy

The goal is to combine compatible strengths from both foundations into one Valkryie Native application. This does **not** mean blindly copying or merging both repositories in full.

Before integration, each component must be reviewed for:

- Source compatibility and overlapping implementations.
- Android package, application, and runtime architecture.
- Gradle, NDK, CMake, and native-library requirements.
- Dependencies, build variants, and supported Android versions.
- Duplicate or conflicting classes, resources, and native symbols.
- License compatibility, copyright notices, and redistribution obligations.
- Actual device and game testing evidence.

A component may be adopted, adapted, kept upstream, replaced by a better-supported equivalent, or rejected with a documented reason. Integration decisions should be recorded in project documentation.

### Related Projects and Technical References

These projects may provide additional research, tools, or potential integration sources. Their listing does not mean their code is already included.

| Project | Relevance |
|---|---|
| [Peanuts Native](https://github.com/igawa6/peanuts-native) | Upstream project lineage and related Android emulation work. |
| [DroidPlay Core](https://github.com/enjoyerofslop/droidplay-core) | Android emulation component research. |
| [SwitchUNative](https://github.com/aidencantcode/SwitchUNative) | Android Switch emulation reference. |
| [nxnative-android](https://github.com/NPCwiz/nxnative2-android) | Android native implementation reference. |
| [nx2android](https://github.com/shirai91/nx2android) | Android-related emulation reference. |
| [nxnative](https://github.com/seedds/nxnative) | Native emulation reference. |
| [Banana Native](https://git.eden-emu.dev/moceure/BananaNative) | Related Android ecosystem reference. |
| [malisx2](https://github.com/bmdhacks/malisx2) | Mali-related development reference. |
| [Mesa](https://gitlab.freedesktop.org/mesa/mesa) | Open-source graphics driver ecosystem. |
| [Vulkan](https://www.vulkan.org/) | Graphics and compute API. |
| [ValkyrieVK](https://github.com/HaziqDanish211/ValkryieVK) | Separate Mali Vulkan driver development project. |

## Project Goals

1. Build a unified Android application from the two primary upstream foundations.
2. Preserve and improve the useful functionality inherited from both upstreams.
3. Improve Mali GPU compatibility reporting, diagnostics, and troubleshooting.
4. Prefer the Android system Vulkan driver as the default configuration.
5. Support optional custom graphics drivers only where technically compatible.
6. Provide a clear game library and per-game configuration experience.
7. Add reliable performance monitoring and safe device information tools.
8. Investigate optional CPU/GPU performance tuning without bypassing device safety mechanisms.
9. Keep the application modular and maintainable.
10. Clearly distinguish planned, implemented, and tested functionality.

The initial scope is Nintendo Switch 1 emulation on Android. Nintendo Switch 2 support is outside the initial scope and may only be considered as separate future research.

## Core Principles

### 1. Fork-Based Development

Build on existing projects rather than rewriting working upstream functionality without a technical reason.

### 2. Dual-Upstream Respect

Treat Valhall Native and MaliPeanutGPT as the two primary foundations. Review and integrate components selectively, with clear attribution and documented decisions.

### 3. System Driver First

Use the Android system-provided Vulkan driver by default. Custom drivers remain optional and must be validated for the target environment.

### 4. Mali-Focused, Evidence-Based Compatibility

Prioritize ARM Mali devices while avoiding unsupported claims that every Mali GPU, SoC, or Android device is compatible.

### 5. Safe Defaults

Performance controls must default to conservative settings. Do not disable thermal protections, bypass hardware limits, or silently change device operating parameters.

### 6. Modular Architecture

Keep application UI, runtime integration, graphics compatibility, performance tools, and game management logically separated.

### 7. No Root Assumption

Normal supported application features should work without root where possible. Any feature requiring root, a custom kernel, or vendor-specific support must say so clearly.

### 8. Open-Source Responsibility

Preserve copyright notices, license texts, source obligations, and third-party attributions.

---

## Planned Features

The features below are development objectives, not claims that they are already implemented or available in a release.

**Status on 2026-12-21.** The status comes from the code and from tests on one device, the Samsung SM-A076B (Mali-G57). "Inherited" means the feature came from MaliPeanutGPT or Peanuts Native. Details: [Phase 5 audit](docs/PHASE5_HOME_AUDIT.md), [Phase 6 audit](docs/PHASE6_PERFORMANCE_AUDIT.md).

| # | Feature | Status | Missing |
|---|---|---|---|
| 1 | Home and Control Center | Mostly there (inherited; favourites added; GPU button to the Mali Compatibility Center since 2026-12-21) | Home shortcuts to the Performance Monitor and System Applets; status indicators for installed components |
| 2 | Mali Compatibility Center | **Added 2026-12-21** ([docs/MALI_COMPAT_CENTER.md](docs/MALI_COMPAT_CENTER.md)): phone, system driver, picked driver and drawing path, tested devices, every extension, Share report | Seen on the SM-A076B (user check, 2026-12-21); other devices untested |
| 3 | Dual-Upstream Runtime Integration | Superseded by ADR 0003 (MaliPeanutGPT base) | — |
| 4 | Game Management, Builds, and Saves | Mostly there (inherited): import, update and DLC detection, build queue, saves | Game content verification and duplicate detection (not found in the code) |
| 5 | Per-Game Configuration | Mostly there (inherited); Handheld default on phones | Configuration import and export |
| 6 | Performance Monitor and Diagnostics HUD | There: overlay, power CSV, Share log; heat and CPU rows for phones that hide sysfs (Valkryie) | Mali GPU clock and load: not readable by an app on the tested phone |
| 7 | Performance Tuning Center | **Not available**: no CPU/GPU control is open to an app on the tested phone, so no tuning is offered | A page that says so |
| 8 | Firmware and System Content Manager | Partial: the firmware is read for its fonts | Firmware version detection. Applets cannot be launched, because the runtime is HLE |
| 9 | Optional Runtime Features | Inherited: local rooms, mods, cheats (not tried on the phone) | — |
| 10 | Community Compatibility Reports | **Started** (Phase 7, 2026-12-21; seen on the phone): report format 1, the app's Write a game report (Mali Compatibility Center), and the repository database [docs/compatibility/DATABASE.md](docs/compatibility/DATABASE.md) checked by `scripts/compat_db.py` | Collecting reports from other people (no upload or server: a report is shared as text) |

### 1. Valkryie Home and Control Center

A console-inspired Android home experience and the central entry point for the Valkryie Native ecosystem.

Planned capabilities:

- Console-style home dashboard.
- Game library with cover art and metadata.
- Recently Played and Favourite Games sections.
- Game search, sorting, and filtering.
- Custom themes, backgrounds, and interface appearance.
- Touchscreen navigation and controller navigation where supported.
- Quick Settings panel for commonly used application settings.
- Shortcuts to Mali Compatibility Center, Performance Monitor, System Applets, and Settings.
- Clear status indicators for installed components and detected capabilities.

The interface may take inspiration from console navigation patterns, but must use its own branding and implementation. Controller navigation depends on Android input handling and the integrated runtime.

### 2. Mali Compatibility Center

A central page for graphics hardware and Vulkan information.

Planned capabilities:

- GPU and SoC identification where Android exposes the information.
- Vulkan API and driver information.
- Available Vulkan extensions and selected capabilities.
- Android system driver detection.
- Optional custom driver information and selection, where supported.
- Compatibility warnings and troubleshooting details.
- Exportable diagnostic reports.

Detected information must be distinguished from compatibility that has been confirmed through testing.

### 3. Dual-Upstream Runtime Integration

A unified application experience built from compatible components of Valhall Native and MaliPeanutGPT.

Planned capabilities:

- Audit and map the runtime functionality inherited from each upstream.
- Reuse compatible components instead of duplicating them.
- Resolve overlapping functionality through documented integration decisions.
- Keep upstream-specific changes traceable.
- Maintain a unified application configuration and user experience.

No component should be described as integrated until it is present in the codebase and verified.

*Status: superseded. Since ADR 0003 the tree is MaliPeanutGPT's, with Peanuts Native 0.2.2.1's on-screen controller and stats overlay. The audit and overlap records are in `docs/integration/`.*

### 4. Game Management, Builds, and Saves

A centralized management experience for game content supplied by the user and supported by the integrated runtime.

Planned capabilities, subject to upstream/runtime support:

- Import and scan supported game file formats.
- Game metadata and cover management.
- Update and DLC detection.
- Game build/install queue where supported.
- Build progress, cancellation, and error reporting.
- Recovery or safe handling of interrupted operations where supported.
- Save data manager.
- Save backup and restore.
- Mod management where supported.
- Cheat management where supported.
- Game content verification and duplicate detection where practical.

Valkryie Native must not claim support for a file format or operation until the integrated runtime can handle it. It will not distribute copyrighted games, updates, DLC, keys, or other proprietary content.

### 5. Per-Game Configuration

Allow users to configure options supported by the integrated runtime.

Planned capabilities:

- Per-game graphics settings.
- Resolution and scaling options where supported.
- Driver/backend selection where supported.
- Game-specific compatibility profiles.
- Configuration import and export.
- Restore-default functionality.

The application must not expose settings that the runtime cannot actually apply.

### 6. Performance Monitor and Diagnostics HUD

Provide useful information during gameplay, where the Android platform and runtime permit access.

Planned capabilities:

- FPS and frame-time information where available.
- CPU and GPU activity/frequency information where accessible.
- Device temperature readings exposed by Android or the vendor.
- Memory usage.
- Battery and power information.
- Runtime, Vulkan, and driver details.
- Diagnostic logging and report export.

Monitoring values must identify their source and should not be presented as exact if they are estimated or unavailable.

### 7. Performance Tuning Center

An optional area for device performance controls. Its availability depends on the device, kernel, vendor implementation, Android permissions, and hardware support.

Potential capabilities:

- CPU governor/profile selection where supported.
- CPU frequency controls where explicitly exposed and permitted.
- GPU frequency controls where explicitly exposed and permitted.
- Performance, balanced, and battery-oriented presets.
- Live temperature and throttling monitoring.
- Restore-default controls.
- Per-device capability detection.

**Overclocking is experimental and is not guaranteed to be possible.** Many Android devices lock CPU/GPU frequency controls in firmware or the kernel. Some controls may require root or a specifically configured kernel. If the device does not expose a safe and supported control interface, Valkryie Native must show the feature as unavailable rather than attempting to force it.

### 8. Firmware and System Content Manager

Provide an organized interface for detecting and managing system content supplied by the user.

Planned capabilities:

- Firmware version detection.
- System content discovery.
- Verification where technically possible.
- Supported applet information and availability status.
- Applet launcher for applets the runtime can actually launch.
- Missing dependency warnings.
- Applet-specific compatibility reporting.

Importing firmware does not guarantee that every system applet or runtime feature will work.

### 9. Optional Runtime Features

Some upstream runtimes may provide additional features that Valkryie Native can expose through a unified interface, if they are present, compatible, and legally redistributable.

Potential features to audit:

- Local multiplayer or local wireless functionality.
- Mod management and per-game mod enable/disable controls.
- Cheat management where supported by the runtime.
- Additional runtime utilities inherited from the upstream foundations.

These features are not guaranteed. Each must be checked against both primary upstreams, its dependencies, licensing, Android compatibility, and actual runtime behaviour before being listed as available.

### 10. Community Compatibility Reports

A community-oriented system for sharing reproducible test results.

Planned capabilities:

- Game compatibility reports.
- Device, SoC, and GPU information.
- Android, runtime, and driver versions.
- Configuration details.
- Known graphical issues and crashes.
- Performance observations.
- Clear distinction between verified and unverified reports.

Reports should include the testing environment so that results are not misleading.

---

## Performance and Tuning Safety

Performance tuning can cause overheating, instability, excessive power consumption, unexpected shutdowns, or hardware degradation. Valkryie Native must treat these controls as optional advanced functionality, not as a guaranteed FPS boost.

### Required Safety Rules

- All tuning controls must be **OFF by default**.
- Never disable, bypass, or weaken Android/vendor thermal protections.
- Never exceed frequency or voltage limits reported by the supported device interface.
- Do not write arbitrary values to undocumented sysfs nodes or vendor interfaces.
- Do not guess frequency tables, voltage values, or kernel paths.
- Detect support before displaying an actionable control.
- Require clear user confirmation before applying advanced settings.
- Show the expected risks and required permissions before activation.
- Provide a one-tap restore-default action wherever changes are made.
- Handle permission denial, unsupported devices, and failed writes safely.
- Do not automatically apply an overclock at boot.
- Do not promise a particular FPS increase.
- Log the setting changes made by the application, without collecting unrelated personal data.

### Warning Shown Before Enabling Overclocking

> **WARNING — EXPERIMENTAL CPU/GPU OVERCLOCKING**
>
> Changing CPU or GPU operating frequencies may increase heat and battery consumption and may cause crashes, freezes, unexpected reboots, or hardware degradation. Overclocking may void your device warranty and may require root access or a compatible custom kernel.
>
> Only controls explicitly supported by your device will be available. Valkryie Native will not bypass thermal protections or documented hardware limits. Use at your own risk. You can restore the default settings at any time, but the application cannot guarantee recovery from every device-level failure.

Users must actively acknowledge the warning before using any supported overclocking control. The warning should be shown again when the risk conditions materially change or when the user enables a different device profile.

### Suggested User Modes

| Mode | Intended behaviour |
|---|---|
| Safe | Monitoring and supported non-invasive settings only. |
| Advanced | Exposes supported system controls with clear permission and risk notices. |
| Experimental | Exposes explicitly supported experimental tuning controls after additional confirmation. |

These are proposed UI modes. They must not be used to imply that a device supports overclocking when it does not.

### Thermal Behaviour

The application should monitor available thermal information and provide clear warnings. It should stop applying further tuning changes when readings indicate unsafe conditions, and it must always leave vendor/Android thermal management enabled.

If reliable temperature data or safe control behaviour cannot be established, the tuning feature should remain unavailable for that device.

---

## System Architecture

The intended logical architecture is:

```text
Valkryie Native
|
+-- Android Application
|   +-- Valkryie Home
|   +-- Navigation and Settings
|   +-- Game Library UI
|   +-- Control Center
|   +-- Themes and Input Navigation
|
+-- Dual-Upstream Integration
|   +-- Valhall Native Components
|   +-- MaliPeanutGPT Components
|   +-- Compatibility and Adapter Layer
|   +-- Shared Configuration
|
+-- Runtime and Game Management
|   +-- Runtime Launcher
|   +-- Game Profiles
|   +-- Game Import and Build Queue
|   +-- Save Backup / Restore
|   +-- Mods / Cheats / Local Multiplayer (if supported)
|
+-- Graphics Compatibility
|   +-- Vulkan Detection
|   +-- Mali Capability Reporting
|   +-- System Driver
|   +-- Optional Custom Driver Integration
|
+-- Performance and Diagnostics
|   +-- Performance Monitor
|   +-- CPU / GPU Capability Detection
|   +-- Thermal Monitor
|   +-- Optional Tuning Controller
|   +-- Diagnostic Logs
|
+-- System Content
    +-- User-Provided Firmware Detection
    +-- Applet Discovery and Launcher (if supported)
    +-- Supported System Content Handling
```

This is a logical target, not a requirement to restructure the existing repository immediately. Actual module boundaries must be based on the source code and build architecture discovered during the audit.

## GPU and Driver Strategy

Valkryie Native prioritizes Android devices with ARM Mali GPUs, including relevant Bifrost and Valhall families. Compatibility depends on the GPU, SoC, kernel, Android build, Vulkan driver, runtime, and individual application/game.

### Android System Vulkan Driver

The Android system Vulkan driver is the default.

Reasons:

- It is supplied and integrated by the device vendor.
- It avoids unnecessary driver replacement.
- It is the most practical starting point for normal users.
- It preserves a known system configuration for troubleshooting.

### Optional Custom Drivers

Custom drivers may be supported when technically compatible with the Android environment and runtime.

Potential capabilities:

- Driver package discovery and selection.
- Driver version and metadata display.
- Compatibility checks.
- Driver-specific diagnostic logs.
- Restore-system-driver option where supported.

No custom driver should be installed or activated without validating its architecture, packaging, permissions, and compatibility.

### Separate Driver Development: ValkyrieVK

[ValkyrieVK](https://github.com/HaziqDanish211/ValkryieVK) is a separate Mali Vulkan driver development project.

Valkryie Native may investigate optional integration with ValkyrieVK in the future, but the two repositories have separate responsibilities and release cycles. Valkryie Native does not replace, absorb, or abandon ValkyrieVK.

---

## Firmware and User-Provided Content

Valkryie Native may provide tools to detect and manage firmware content supplied by the user.

The project will not distribute:

- Nintendo firmware.
- Nintendo encryption keys.
- Proprietary system files.
- Copyrighted games, updates, or DLC.

Firmware installation does not guarantee compatibility. Users are responsible for ensuring that imported content is obtained and used through legally appropriate means.

## Development Roadmap

A task should only be marked complete after implementation and verification. The roadmap is a plan and does not represent current feature availability.

### Phase 1 — Dual-Upstream Audit

- [x] Inspect the current Valkryie Native repository and its actual fork base.
- [x] Audit Valhall Native as a primary upstream.
- [x] Audit MaliPeanutGPT as a primary upstream.
- [x] Compare application and runtime architecture.
- [x] Map overlapping and unique components.
- [x] Review Gradle, NDK, CMake, and native dependencies.
- [x] Identify duplicate classes, resources, libraries, and symbols. *(docs/integration/OVERLAP_AUDIT.md)*
- [x] Review all relevant licenses and notices. *(docs/integration/THIRD_PARTY_LICENSES.md; ⚖ items listed there still need legal review)*
- [x] Produce a component integration matrix.
- [x] Document the proposed unified architecture.

### Phase 2 — Integration Design

- [x] Decide which components should be reused from each upstream. *(2026-12-16, user decision: MaliPeanutGPT's whole tree is the base, Valhall Native's graphics are dropped (docs/decisions/0003-malipeanutgpt-base.md); the on-screen controller and stats overlay come from Peanuts Native 0.2.2.1)*
- [x] Define adapters and shared interfaces. *(docs/integration/BOUNDARIES.md: the layers, their interfaces and what is not integrated; docs/integration/local_changes.tsv lists every file that differs from MaliPeanutGPT)*
- [x] Define how upstream changes will be tracked. *(docs/integration/FOUNDATIONS.md)*
- [x] Establish dependency and version management. *(docs/VERSIONING.md: the VERSION file (0.1.0) drives versionName, versionCode and the build name; upstream pins and update steps; toolchain versions)*
- [x] Define regression tests for inherited functionality. *(tests/valkryie and scripts/valkryie_checks.sh: MaliPeanutGPT's graphics unchanged, every local change listed, identity, branding, touch path, overlay rows; mutation-checked)*
- [x] Document components that will not be integrated and why. *(ADR 0003: Valhall's AHB alias and BC decode, Peanuts 0.2.2.1's core; docs/DEVELOPMENT_STATUS.md: the 0.2.2.1 parts not taken with the UI port, such as the online tabs)*

### Phase 3 — Build and Runtime Baseline

- [x] Verify the current fork builds. *(APK with the real on-device packer stage builds and signs; see docs/DEVELOPMENT_STATUS.md. Install and startup are the next items)*
- [x] Verify application installation and startup. *(2026-12-16: all-games APK installed over adb on a Mali-G57 phone (Arm driver r56p0, Android 17); the app starts without a crash and opens the keys picker. See docs/DEVELOPMENT_STATUS.md.)*
- [x] Verify inherited runtime initialization. *(2026-12-16: on the MaliPeanutGPT base the runtime starts and runs EA SPORTS FC 27 on the Mali-G57 phone; logs in docs/DEVELOPMENT_STATUS.md)*
- [x] Verify game launching with legally obtained user content. *(2026-12-16: the user's own FC 27 dump and keys; the user reports it plays with no visual glitch)*
- [x] Verify configuration persistence. *(2026-12-16: the game folder and library survived force-stops and APK upgrades on the phone; see docs/DEVELOPMENT_STATUS.md)*
- [x] Record baseline performance and known issues. *(2026-12-16: FC 27 on the Mali-G57 phone, median 13 fps over mixed scenes, from existing logs, not a controlled run; known issues listed in docs/DEVELOPMENT_STATUS.md)*
- [x] Avoid broad refactors until a reliable baseline exists. *(2026-12-20: every change on top of MaliPeanutGPT is a listed, focused local change (docs/integration/local_changes.tsv, checked by tests/valkryie); `dm/gfx` is MaliPeanutGPT's unchanged; the mockup UI rework was withdrawn at the user's request)*

### Phase 4 — Graphics and Mali Compatibility

- [x] Implement GPU and Vulkan information detection. *(inherited `Readiness` probe, per driver; read on the SM-A076B: docs/compatibility/SM-A076B.md)*
- [x] Report system driver details. *(the readiness report names the driver, its Arm version (r56p0), ID, conformance and system or custom; checked on the phone 2026-12-20)*
- [x] Add capability-based compatibility checks. *(Readiness requirements; since 2026-12-20 they follow the replay's Mali staging rule: placed maps a warning on Arm/PanVK, a failure elsewhere)*
- [x] Add clear unsupported/unknown states. *(PASS, WARN, FAIL and "Not checked: not known"; the Mali staging path reported as experimental, confirmed on the phone 2026-12-20)*
- [x] Investigate optional custom driver handling. *(user-installed PanVK drivers: PASS readiness, FC 27 draws, but slower than the system driver here; the system driver stays the default)*
- [x] Test on available Mali devices. *(the only one available: Samsung SM-A076B, Mali-G57 MC2; other Mali devices untested)*
- [x] Document results by device and software version. *(docs/compatibility/SM-A076B.md)*

### Phase 5 — Valkryie Home and Game Management

- [x] Develop the unified Valkryie Home dashboard. *(docs/PHASE5_HOME_AUDIT.md: inherited Home, used on the SM-A076B)*
- [x] Add game covers, metadata, recently played, and favourites. *(docs/PHASE5_HOME_AUDIT.md: inherited covers, metadata and Last played; favourites added by Valkryie, user report on the SM-A076B 2026-12-20)*
- [x] Add search, sorting, and filtering. *(docs/PHASE5_HOME_AUDIT.md: inherited Find, four sorts, five filters)*
- [x] Investigate themes, backgrounds, and controller navigation. *(docs/PHASE5_HOME_AUDIT.md: inherited; controller navigation not checked on the phone)*
- [x] Add Quick Settings and Control Center navigation. *(docs/PHASE5_HOME_AUDIT.md: the inherited in-game panel; no separate system-wide Control Center)*
- [x] Integrate the game library. *(docs/PHASE5_HOME_AUDIT.md: library folders and scanner; FC 27 found on the phone)*
- [x] Verify supported game import formats. *(docs/PHASE5_HOME_AUDIT.md: .nsp, .nsz, .xci, .xcz built into a .nup, .nup and packs; only FC 27 checked on the phone)*
- [x] Implement supported per-game configuration. *(docs/PHASE5_HOME_AUDIT.md: inherited game settings and profiles, plus the Handheld default on phones)*
- [x] Audit build/install queue support, progress, and cancellation. *(docs/PHASE5_HOME_AUDIT.md)*
- [x] Audit interrupted-operation recovery. *(docs/PHASE5_HOME_AUDIT.md: resume and follow the packer, in code; not checked on the phone)*
- [x] Integrate supported save management and backup/restore. *(docs/PHASE5_HOME_AUDIT.md: inherited Saves backup and restore to a .zip; user report on the SM-A076B 2026-12-20)*
- [x] Audit mod and cheat management support. *(docs/PHASE5_HOME_AUDIT.md)*
- [x] Audit local multiplayer support. *(docs/PHASE5_HOME_AUDIT.md: Peanuts Local rooms; not checked, one device)*
- [x] Add firmware detection and applet discovery where supported. *(docs/PHASE5_HOME_AUDIT.md: firmware read for its fonts; the HLE runtime has no launchable applets)*
- [x] Implement applet launching only for runtime-supported applets. *(docs/PHASE5_HOME_AUDIT.md: none is supported, so none is offered)*
- [x] Test complete user workflows. *(docs/PHASE5_HOME_AUDIT.md: Home, favourite, play, in-game panel, back, save backup with FC 27 on the SM-A076B, user report 2026-12-20; local play, mods and cheats not tried)*

### Phase 6 — Performance Monitoring and Safe Tuning

- [x] Implement reliable performance monitoring. *(inherited overlay, power CSV and log, each value named by its source; on the SM-A076B the Thermal and CPU now rows stand in for denied nodes, user check 2026-12-21; docs/PHASE6_PERFORMANCE_AUDIT.md)*
- [x] Identify which CPU/GPU metrics are exposed on each device. *(docs/PHASE6_PERFORMANCE_AUDIT.md: the SM-A076B, read over adb and from the app's log; other devices not tested)*
- [x] Implement thermal status reporting. *(the overlay's Thermal row and pill word from Android's thermal status, Moderate yellow, Severe and worse red; seen on the SM-A076B by the user 2026-12-21)*
- [x] Audit supported kernel control interfaces. *(docs/PHASE6_PERFORMANCE_AUDIT.md: the app only reads /sys and /proc; on the SM-A076B no CPU/GPU control is open to an app)*
- [x] Keep tuning unavailable when support cannot be verified. *(no kernel tuning is offered; tests/valkryie fails on any write to a kernel node)*
- [x] Implement warning and acknowledgement flows. *(docs/PHASE6_PERFORMANCE_AUDIT.md: no tuning control exists to warn about; inherited confirmations for Reset all and the Experimental Mali Support notice)*
- [x] Implement restore-default behaviour. *(inherited: Game settings › Reset to defaults, Advanced › Reset all, controller map › Reset to default)*
- [x] Test permission failures and device instability handling. *(SM-A076B 2026-12-21: denied Mali, cap and thermal-zone nodes give no value and no error; a 40 min run at thermal status 2–3 ended without a crash)*
- [x] Never bypass vendor thermal or hardware protections. *(reads only; the app changes only its own threads' priority, placement and ADPF hints; checked by tests/valkryie)*

### Phase 7 — Community Compatibility Database

- [x] Define a reproducible compatibility report format.
- [x] Record device, SoC, GPU, Android, runtime, and driver versions.
- [x] Add game status labels: Not Tested, Boots, In-Game, Playable, Graphical Issues, Crashes, and Not Compatible.
- [x] Distinguish verified, experimental, and untested reports.
- [x] Add known-issues and troubleshooting references.
- [x] Prevent unverified performance claims from being presented as confirmed results.

### Phase 8 — Diagnostics, Community, and Release

- [x] Improve diagnostic log export.
- [x] Add reproducible compatibility reports.
- [x] Prepare user documentation.
- [x] Verify licenses and third-party notices.
- [x] Run regression and device tests.
- [x] Prepare release builds.
- [x] Publish release notes and known limitations.
- [x] Clearly label experimental features.

---

## Feature Status and Verification Policy

README feature descriptions are plans unless the repository contains the implementation and its behaviour has been tested.

Use these labels consistently in documentation and the application:

- **Planned** — accepted as a project goal; not implemented yet.
- **In Development** — implementation work has started but is incomplete.
- **Implemented** — code exists, but full validation may still be pending.
- **Experimental** — available for testing with known limitations and risk.
- **Verified** — tested under documented conditions.
- **Unsupported** — not available for the detected device/runtime combination.

A feature inherited from an upstream project must not automatically be labelled Verified in Valkryie Native. It must be integrated and tested in the Valkryie Native build.

## Compatibility and Testing

Compatibility statements must be supported by reproducible testing. A successful launch does not necessarily mean that a game is fully playable.

Record the following where possible:

- Device model.
- Android version and build.
- SoC.
- GPU model and architecture.
- Vulkan driver and version.
- Valkryie Native version.
- Upstream component versions or commit identifiers.
- Game version, where relevant.
- Configuration used.
- Test duration and scenario.
- Visual issues, crashes, and performance observations.
- Whether the result is independently reproduced.

Suggested compatibility labels:

- Not Tested
- Boots
- In-Game
- Playable
- Graphical Issues
- Crashes
- Not Compatible

For performance tuning, additionally record the kernel/device support method, permissions, available thermal readings, and whether settings were restored successfully. Do not publish unverified overclocking values as universal recommendations.

## Repository Structure

The existing fork structure takes priority. The following is a proposed logical organization only:

```text
Valkryie-Native/
+-- README.md
+-- LICENSE
+-- NOTICE
+-- app/
+-- core/
+-- integration/
|   +-- valhall-native/
|   +-- mali-peanut-gpt/
|   +-- adapters/
+-- graphics/
+-- performance/
|   +-- monitoring/
|   +-- thermal/
|   +-- tuning/
+-- features/
|   +-- game-library/
|   +-- game-profiles/
|   +-- firmware-manager/
|   +-- diagnostics/
+-- docs/
|   +-- architecture/
|   +-- research/
|   +-- integration/
|   +-- compatibility/
|   +-- safety/
+-- tests/
```

Do not move, rename, or delete inherited upstream directories solely to match this proposal. Any restructuring must be justified by the real source architecture and tested.

## Contributing

Contributions are welcome. Before submitting changes:

1. Identify whether the code originates from an upstream project or is new Valkryie Native work.
2. Preserve copyright notices and license requirements.
3. Review the repository's development instructions.
4. Avoid unnecessary rewrites of working upstream components.
5. Do not remove inherited code without understanding its purpose.
6. Do not claim untested device or game compatibility.
7. Do not fabricate build, benchmark, or test results.
8. Keep performance controls conservative and safety-first.
9. Document limitations and reproducible test conditions.

## Credits and Acknowledgements

Valkryie Native builds upon the work of open-source developers and communities.

Project maintainers:

- Haziq Danish (`HaziqDanish211`) — project developer.
- `seckito092` — project maintainer and developer.

AI assistance:

- Claude, GitHub Copilot, and Gemini may be used as development-assistance tools. They are not human contributors or substitutes for the authorship and attribution recorded in the source history.

Primary upstream foundations:

- [Valhall Native](https://github.com/NeeKinG-bot/valhall-native)
- [MaliPeanutGPT](https://github.com/Elphari97/MaliPeanutGPT)

Related projects and technologies:

- [Peanuts Native](https://github.com/igawa6/peanuts-native)
- [DroidPlay Core](https://github.com/enjoyerofslop/droidplay-core)
- [SwitchUNative](https://github.com/aidencantcode/SwitchUNative)
- [Mesa](https://gitlab.freedesktop.org/mesa/mesa)
- [Vulkan](https://www.vulkan.org/)
- [Arm Developer](https://developer.arm.com/)
- [ValkyrieVK](https://github.com/HaziqDanish211/ValkryieVK) — separate driver development project.

Additional contributors and upstream projects must be credited according to the components actually used. Listing a project here does not imply that its code has already been integrated.
The GitHub Contributors graph is generated from commit history; it includes upstream authors and is not a list of current Valkryie Native maintainers.

## Licensing

Valkryie Native is a fork-based, multi-upstream project. Licensing obligations may differ between the two primary foundations, inherited files, dependencies, and newly integrated components.

Before redistributing source code or binaries:

- Inspect the license of each upstream repository and each reused component.
- Preserve copyright and attribution notices.
- Include required license texts and third-party notices.
- Follow applicable source-code redistribution requirements.
- Document modifications where required.
- Review compatibility of licenses before combining components.

Do not assume that the entire application has one uniform license merely because a particular upstream or root-level license file is present. The actual license files and obligations for each component take precedence over this summary.

## Legal Notice

Valkryie Native is an independent community development project. It is not affiliated with, endorsed by, or sponsored by Nintendo.

Nintendo, Nintendo Switch, and related trademarks belong to their respective owners.

This project does not provide copyrighted Nintendo games, firmware, encryption keys, proprietary system files, updates, or DLC. Users are responsible for ensuring that their use of the application and imported content complies with applicable laws.

## Project Status

**Valkryie Native is under development.**

Current project direction:

- MaliPeanutGPT base (ADR 0003), after a dual-upstream audit of Valhall Native and MaliPeanutGPT.
- Focused, listed local changes on top of the base; no broad refactors.
- Android system Vulkan driver as the default graphics path.
- Mali compatibility and diagnostics as major priorities.
- Performance monitoring first; CPU/GPU tuning only where device support and safety can be verified.

All features in this README are planned or proposed unless their implementation and testing are explicitly documented in the repository.

**Built on existing open-source work. United through careful integration. Focused on Android, Mali compatibility, and responsible performance tools.**
