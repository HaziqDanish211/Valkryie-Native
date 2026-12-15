# Valkryie Native

**A Mali-focused Native Nintendo Switch ecosystem for Android.**

Valkryie Native is an open-source research and development project exploring a Mali-oriented Nintendo Switch 1 native ecosystem for Android.

The project aims to investigate compatibility, graphics reliability, and accessibility across Mali-powered Android devices through upstream research, carefully reviewed integration, and a console-style Android experience.

> **System Driver First. Custom Driver Optional. No Root Required.**

**Project status:** Early development and research. Features in this README are proposals or development targets unless explicitly marked as implemented in the repository.

---

## Table of Contents

- [Project Vision](#project-vision)
- [Core Principles](#core-principles)
- [Feature Overview](#feature-overview)
- [Valkryie Home](#1-valkryie-home)
- [Mali Compatibility Center](#2-mali-compatibility-center)
- [Per-Game Configuration](#3-per-game-configuration)
- [Performance and Diagnostics HUD](#4-performance-and-diagnostics-hud)
- [Firmware and System Applet Manager](#5-firmware-and-system-applet-manager)
- [Game Management System](#6-game-management-system)
- [Community Compatibility Database](#7-community-compatibility-database)
- [High-Level Architecture](#high-level-architecture)
- [Driver Philosophy](#driver-philosophy)
- [Project Ecosystem and Research](#project-ecosystem-and-research)
- [Development Roadmap](#development-roadmap)
- [Compatibility and Testing Policy](#compatibility-and-testing-policy)
- [Development Guidelines for Contributors and AI Agents](#development-guidelines-for-contributors-and-ai-agents)
- [Credits and Acknowledgements](#credits-and-acknowledgements)
- [Legal Notice](#legal-notice)
- [Project Status](#project-status)

---

## Project Vision

The goal of Valkryie Native is to make a native Nintendo Switch 1 experience more accessible on Mali-powered Android devices.

Valkryie Native is intended to be more than a game launcher. The long-term direction is an integrated Android ecosystem with:

- A console-style home interface.
- A native runtime integration layer.
- Mali and Vulkan capability detection.
- Per-game configuration and diagnostics.
- Firmware content discovery and supported system applet handling.
- Game library and save-data management.
- Transparent compatibility reporting.

These are development goals, not claims that every feature is already available.

### Main objectives

- Prioritize Mali GPU compatibility across different device vendors.
- Use the Android device's built-in Vulkan driver by default.
- Keep custom graphics drivers optional and isolated.
- Avoid mandatory root access or system driver replacement.
- Prioritize stability, correctness, and reproducible testing.
- Research upstream projects before reusing or adapting code.
- Respect third-party licences, copyright notices, and contribution rules.

---

## Core Principles

| Principle | Meaning |
|---|---|
| System Driver First | Use the Vulkan driver supplied by Android/device vendor as the default path. |
| Custom Driver Optional | Experimental custom-driver support must not be a mandatory dependency. |
| No Root Required | The intended normal installation and default workflow should not require root. |
| GPU-Aware | Detect actual GPU and Vulkan capabilities instead of assuming all Mali devices behave alike. |
| Compatibility Before Claims | Publish support claims only when backed by reproducible tests. |
| Open-Source Respect | Review licences and preserve required upstream attribution. |
| Modular Architecture | Keep UI, runtime, graphics, firmware, and game-management components separated. |

---

## Feature Overview

The following features describe the intended direction of Valkryie Native. They are not all implemented.

| Feature | Purpose | Initial status |
|---|---|---|
| Valkryie Home | Console-style dashboard and navigation | Planned |
| Mali Compatibility Center | GPU, Vulkan, and driver detection | Planned |
| Per-Game Configuration | Individual settings and game profiles | Planned |
| Performance and Diagnostics HUD | Runtime metrics and diagnostic logs | Planned |
| Firmware and System Applet Manager | Detect user-provided firmware content and discover applets | Planned |
| Game Management System | Library, metadata, updates, and save management | Planned |
| Community Compatibility Database | Share structured test results | Planned |

---

## 1. Valkryie Home

**Goal:** Create a full-screen, console-style Android interface inspired by the convenience of a handheld console dashboard.

Valkryie Home is a Valkryie Native interface concept. It is not a recreation or replacement of Nintendo's proprietary HOME Menu.

### Planned features

- [ ] Full-screen home dashboard.
- [ ] Game library with game tiles and cover art.
- [ ] Recently Played section.
- [ ] Favourite Games section.
- [ ] Search, sorting, and filtering.
- [ ] Custom themes and backgrounds.
- [ ] Touchscreen navigation.
- [ ] Keyboard navigation.
- [ ] Physical controller navigation where supported.
- [ ] Quick Settings panel.
- [ ] Runtime, firmware, and graphics-driver status indicators.
- [ ] Responsive layouts for phones, tablets, and handheld devices.
- [ ] Accessible text sizes and navigation feedback.

### Suggested navigation

```text
Valkryie Home
├── Home
├── Games
│   ├── All Games
│   ├── Recently Played
│   └── Favourites
├── System Applets
├── Mali Compatibility Center
├── Downloads / Build Queue
└── Settings
```

The exact layout and navigation model may change during UI prototyping.

---

## 2. Mali Compatibility Center

**Goal:** Give users a clear view of their Android device's graphics capabilities and the reasons a runtime or game may encounter compatibility issues.

### Planned features

- [ ] Detect GPU vendor, model, and renderer information.
- [ ] Identify Mali GPU family and architecture when the driver exposes enough information.
- [ ] Detect Android version and device ABI.
- [ ] Query Vulkan API version.
- [ ] Enumerate supported Vulkan extensions and relevant features.
- [ ] Display active system Vulkan driver information where available.
- [ ] Inspect relevant memory and device limits exposed by Vulkan.
- [ ] Generate a device compatibility profile.
- [ ] Show warnings for missing or unsupported capabilities.
- [ ] Export a diagnostic report.
- [ ] Keep detection read-only; do not modify system graphics libraries.

GPU family names alone must not be treated as proof of compatibility. Capability checks should use actual runtime queries and documented test results.

---

## 3. Per-Game Configuration

**Goal:** Allow users to configure supported runtime options independently for each game.

### Planned features

- [ ] Store per-game configuration profiles.
- [ ] Select a profile automatically when a game is launched.
- [ ] Provide documented recommended settings where test evidence exists.
- [ ] Configure resolution or scaling options when supported by the runtime.
- [ ] Configure frame-rate limits when supported.
- [ ] Expose graphics compatibility options implemented by the runtime.
- [ ] Reset a game profile to defaults.
- [ ] Import and export profiles.
- [ ] Keep unsupported settings hidden or clearly disabled.
- [ ] Record which runtime version a profile was tested with.

Valkryie Native must not present speculative settings as working optimizations. Every setting needs a real implementation and a clear description.

---

## 4. Performance and Diagnostics HUD

**Goal:** Help users and developers understand runtime behaviour without promising performance improvements that have not been measured.

### Planned features

- [ ] Optional in-game FPS counter.
- [ ] Frame-time display or graph.
- [ ] RAM usage display.
- [ ] CPU usage display where available.
- [ ] GPU information display.
- [ ] Temperature monitoring only where Android exposes reliable readings.
- [ ] Runtime and driver version display.
- [ ] Logging controls.
- [ ] Exportable diagnostic logs.
- [ ] Crash report collection with user consent.
- [ ] Option to disable the overlay completely.

Some metrics may not be accessible on every Android device. Unavailable metrics must be labelled as unavailable rather than estimated or fabricated.

---

## 5. Firmware and System Applet Manager

**Goal:** Detect firmware content supplied by the user, identify recognised system applets, and expose launch options only when the runtime can support them.

### Planned features

- [ ] Detect a user-selected firmware content location.
- [ ] Identify firmware version when it can be determined reliably.
- [ ] Validate recognised content and report incomplete imports.
- [ ] Discover recognised system applet entries.
- [ ] Display applet availability and compatibility status.
- [ ] Distinguish discovered applets from launchable applets.
- [ ] Launch supported applets through the appropriate runtime services.
- [ ] Report missing modules, services, or dependencies.
- [ ] Keep game launching and applet launching as separate runtime paths.
- [ ] Provide clear errors when an applet is unsupported.
- [ ] Never bundle firmware, encryption keys, or proprietary system files.

### Important compatibility note

Importing firmware does **not** automatically make every system applet launchable. Applet execution may depend on firmware version, required system modules, runtime services, and compatibility work that Valkryie Native may not yet implement.

The feature is a Qlaunch-style applet discovery and launching concept. It is not a claim that Valkryie Native recreates Nintendo's original HOME Menu or supports every system applet.

---

## 6. Game Management System

**Goal:** Organise user-provided game content and runtime-related data in one place.

### Planned features

- [ ] Import supported game content through a user-selected location.
- [ ] Display game metadata when it can be read safely.
- [ ] Manage game names and cover art.
- [ ] Search and filter the game library.
- [ ] Detect available game updates and add-on content where supported.
- [ ] Display build or preparation queue status.
- [ ] Support queue cancellation where safe.
- [ ] Recover or report interrupted operations.
- [ ] Manage user save data where supported by the runtime.
- [ ] Back up and restore save data with user confirmation.
- [ ] Import and export supported configuration files.
- [ ] Provide mod management only if the runtime has a compatible implementation.
- [ ] Provide cheat management only if the runtime has a compatible implementation.

The application must not download or distribute copyrighted games, updates, add-on content, or other proprietary material.

---

## 7. Community Compatibility Database

**Goal:** Build a transparent source of device and game test results.

### Planned features

- [ ] Define a structured compatibility report format.
- [ ] Record game and runtime versions.
- [ ] Record device model and Android version.
- [ ] Record GPU and Vulkan driver information.
- [ ] Record firmware version where relevant, without sharing firmware files.
- [ ] Record tested settings.
- [ ] Record launch results, rendering issues, stability, and performance observations.
- [ ] Allow users to submit reports voluntarily.
- [ ] Review reports before marking results as verified.
- [ ] Maintain a known-issues list.
- [ ] Provide report export for bug submissions.

### Suggested compatibility labels

| Label | Meaning |
|---|---|
| Verified | Reproduced successfully with documented test conditions. |
| Experimental | Some functionality works, but important issues remain. |
| Incompatible | A reproducible blocking issue prevents the tested use case. |
| Untested | No reliable test result is available. |

A result for one GPU, device, driver, or game version must not automatically be generalised to all Mali devices.

---

## High-Level Architecture

The following is a conceptual target architecture, not a statement that all components are implemented.

```text
                         Android Device
                               |
                               v
                    Valkryie Native Application
                               |
              +----------------+----------------+
              |                |                |
              v                v                v
        Valkryie Home    Device / Mali      Game & Firmware
          Interface      Compatibility       Management
              |                |                |
              +----------------+----------------+
                               |
                               v
                      Runtime Integration
                               |
                 +-------------+-------------+
                 |                           |
                 v                           v
            Game Launch                Applet Launch
                 |                           |
                 +-------------+-------------+
                               |
                               v
                     Native Switch Runtime
                               |
                               v
                    Android Vulkan Interface
                               |
                               v
                 Android System Vulkan Driver
```

The graphics-driver layer, runtime integration, user interface, and content management should remain modular. The default graphics path uses the Android system Vulkan driver. Optional custom-driver experiments must be isolated and must not silently replace the system driver.

---

## Driver Philosophy

### System Driver First

The default graphics path is the Vulkan driver supplied by the Android device manufacturer.

Intended default behaviour:

- Use the stock Android Vulkan driver.
- Do not require custom driver installation.
- Do not require root access.
- Do not replace system graphics libraries.
- Query GPU and Vulkan capabilities at runtime.
- Report missing capabilities clearly.

Actual support depends on the Vulkan implementation and extensions exposed by each device. Mali branding alone does not guarantee compatibility.

### Optional Custom Driver Path

Custom drivers may be evaluated as an optional experimental path, separate from the default system-driver configuration.

Potential research includes:

- [ValkyrieVK](https://github.com/HaziqDanish211/ValkyrieVK) — a separate Mali Vulkan-driver research project.
- [malisx2](https://github.com/bmdhacks/malisx2) — independent Mali Vulkan driver research.

No custom driver is considered supported until it has been reviewed, integrated, and tested. Valkryie Native's normal setup should not depend on installing one.

---

## Project Ecosystem and Research

The following projects are research references and potential sources of technical ideas. Listing a project does not mean its code has been integrated, that it supports every Mali GPU, or that its developers endorse Valkryie Native.

### Mali-focused research

| Project | Research focus |
|---|---|
| [MaliPeanutGPT](https://github.com/Elphari97/MaliPeanutGPT) | Experimental Peanuts Native fork focused on Mali GPUs and system Vulkan drivers |
| [Valhall Native](https://github.com/NeeKinG-bot/valhall-native) | Mali-focused native Switch compatibility research |
| [malisx2](https://github.com/bmdhacks/malisx2) | Independent Mali Vulkan driver research |
| [ValkyrieVK](https://github.com/HaziqDanish211/ValkyrieVK) | Separate optional Mali Vulkan-driver research |

### Native Switch 1 and Android projects

| Project | Research focus |
|---|---|
| [Peanuts Native](https://github.com/igawa6/peanuts-native) | Native Switch 1 runtime research for Android |
| [SwitchUNative](https://github.com/aidencantcode/SwitchUNative) | Peanuts Native-based Android project and interface research |
| [DroidPlay Core](https://github.com/enjoyerofslop/droidplay-core) | Android native Switch runtime/core research |
| [nxnative-android](https://github.com/NPCwiz/nxnative2-android) | Android fork of nxnative |
| [nx2android](https://github.com/shirai91/nx2android) | Android compatibility and game-packaging research |
| [nxnative](https://github.com/seedds/nxnative) | Native Switch project and runtime architecture reference |

### Future research — Nintendo Switch 2

| Project | Research focus |
|---|---|
| [Banana Native](https://git.eden-emu.dev/moceure/BananaNative) | Experimental Android Native Switch 2 project |
| [Swap2-Native](https://github.com/mamcjr/Swap2-Native) | Banana Native fork focused on Switch 2 titles |

Switch 2 projects are listed for future research only. The initial development target is Nintendo Switch 1.

### Research and integration policy

1. Audit the upstream repository, source code, and current project status.
2. Identify the exact component or idea being considered.
3. Review the upstream licence and contribution requirements.
4. Check technical compatibility with the Valkryie Native architecture.
5. Preserve required copyright notices and licence files.
6. Document adapted code and its upstream origin.
7. Keep integrations isolated and reviewable.
8. Test changes before describing them as supported.

---

## Development Roadmap

Use GitHub task checkboxes to track progress:

- `[ ]` means not completed.
- `[x]` means completed and verified.

Only tick a task when its implementation or required research and tests are actually complete. A README update or a planned design does not count as implementation.

### Phase 1 — Foundation and Project Definition

- [ ] Establish and document the repository structure.
- [ ] Define the project architecture and component boundaries.
- [ ] Define the initial Nintendo Switch 1 scope.
- [ ] Document development principles and project terminology.
- [ ] Audit existing project files and identify incomplete placeholders.
- [ ] Document upstream research candidates.
- [ ] Review licence and attribution requirements for planned dependencies.
- [ ] Add contribution guidelines.
- [ ] Add issue templates for bugs and feature requests.
- [ ] Establish a clear implemented / experimental / planned status policy.

### Phase 2 — Source Research and Technical Feasibility

- [ ] Audit Peanuts Native and relevant native Android projects.
- [ ] Audit Mali-focused forks and document their actual changes.
- [ ] Investigate Android system Vulkan driver behaviour.
- [ ] Investigate Mali GPU and Vulkan capability differences.
- [ ] Identify reusable, licence-compatible components.
- [ ] Document runtime requirements and Android integration constraints.
- [ ] Research firmware content formats and applet requirements.
- [ ] Create a technical feasibility report.
- [ ] Select the initial runtime integration approach.

### Phase 3 — Runtime and Android Integration

- [ ] Establish the Nintendo Switch 1 runtime foundation.
- [ ] Create a clean Android integration boundary.
- [ ] Implement runtime initialisation and shutdown handling.
- [ ] Implement game discovery and launch flow where supported.
- [ ] Keep game launching separate from system applet launching.
- [ ] Add GPU and Vulkan capability detection.
- [ ] Use the system Vulkan driver as the default graphics path.
- [ ] Add clear runtime error reporting.
- [ ] Verify the normal workflow does not require root access.

### Phase 4 — Mali Compatibility and Game Profiles

- [ ] Implement the Mali Compatibility Center.
- [ ] Display GPU and Vulkan information from real device queries.
- [ ] Enumerate relevant Vulkan extensions and features.
- [ ] Add compatibility warnings for missing capabilities.
- [ ] Implement per-game configuration storage.
- [ ] Add settings only when the runtime supports them.
- [ ] Add profile import, export, and reset.
- [ ] Investigate shader and rendering issues using reproducible tests.
- [ ] Evaluate optional custom-driver experiments separately.
- [ ] Document tested devices and known limitations.

### Phase 5 — Valkryie Home and System Management

- [ ] Design the Valkryie Home interface.
- [ ] Implement the main dashboard.
- [ ] Implement game library browsing and game tiles.
- [ ] Implement Recently Played and Favourites.
- [ ] Add search, sorting, and filtering.
- [ ] Add touchscreen navigation.
- [ ] Add keyboard and controller navigation where supported.
- [ ] Add theme and background configuration.
- [ ] Implement the Game Management System.
- [ ] Implement firmware content detection for user-provided files.
- [ ] Implement system applet discovery.
- [ ] Display applet support and dependency status.
- [ ] Implement applet launching only where runtime services support it.
- [ ] Add save-data backup and restore where supported.
- [ ] Add build or preparation queue handling where applicable.

### Phase 6 — Diagnostics, Compatibility Database, and Release

- [ ] Implement the optional performance HUD.
- [ ] Add FPS and frame-time reporting where available.
- [ ] Add memory and CPU metrics where available.
- [ ] Add diagnostic log export.
- [ ] Add crash reporting with user consent.
- [ ] Define the community compatibility report format.
- [ ] Add a compatibility database or report viewer.
- [ ] Conduct testing across multiple Mali devices where available.
- [ ] Test game launching and applet launching separately.
- [ ] Record device, Android, GPU, driver, runtime, and firmware details.
- [ ] Investigate and document visual glitches and stability issues.
- [ ] Publish experimental builds with clear limitations.
- [ ] Prepare release notes and installation documentation.

---

## Compatibility and Testing Policy

Compatibility is not guaranteed across all Mali devices.

Results may depend on:

- GPU architecture and exposed features.
- Android version and vendor Vulkan driver.
- Vulkan API version, extensions, and feature support.
- Memory-management behaviour.
- Shader translation and pipeline handling.
- Runtime implementation and firmware dependencies.
- Device-specific limitations.

### Test report requirements

Where possible, test reports should include:

- Device model.
- Android version.
- CPU and GPU model.
- Vulkan API version and driver information.
- Valkryie Native build or commit.
- Runtime version.
- Firmware version, where relevant.
- Game version and tested configuration.
- Launch result, rendering issues, stability, and observed performance.

Do not publish unsupported FPS claims or broad device compatibility claims based on a single test.

---

## Development Guidelines for Contributors and AI Agents

Contributors and AI coding agents should follow these rules when working in this repository:

1. Read this README and the repository's `AGENTS.md` before making changes.
2. Inspect the existing code before proposing replacements or new architecture.
3. Do not claim a feature is implemented unless the code and tests demonstrate it.
4. Do not mark roadmap checkboxes complete based only on documentation changes.
5. Prefer small, reviewable changes over large unverified rewrites.
6. Preserve existing working functionality unless a change is justified and tested.
7. Do not copy third-party code without reviewing its licence and required attribution.
8. Keep proprietary firmware, keys, game files, and other copyrighted materials out of the repository.
9. Do not silently modify or replace Android system graphics drivers.
10. Document build requirements, limitations, and test results.
11. Clearly label incomplete work as planned, experimental, or unsupported.
12. Never fabricate test results, compatibility reports, or performance measurements.

AI agents may assist with research, implementation, testing, and documentation within the repository's contribution and licence rules. They must not misrepresent upstream projects or bypass their contribution policies.

---

## Credits and Acknowledgements

Valkryie Native acknowledges the developers, maintainers, and open-source communities whose work provides useful research, inspiration, and potential foundations for this project.

### Upstream projects and research references

- [Peanuts Native](https://github.com/igawa6/peanuts-native)
- [MaliPeanutGPT](https://github.com/Elphari97/MaliPeanutGPT)
- [Valhall Native](https://github.com/NeeKinG-bot/valhall-native)
- [SwitchUNative](https://github.com/aidencantcode/SwitchUNative)
- [DroidPlay Core](https://github.com/enjoyerofslop/droidplay-core)
- [nxnative-android](https://github.com/NPCwiz/nxnative2-android)
- [nx2android](https://github.com/shirai91/nx2android)
- [nxnative](https://github.com/seedds/nxnative)
- [Banana Native](https://git.eden-emu.dev/moceure/BananaNative)
- [Swap2-Native](https://github.com/mamcjr/Swap2-Native)

### Graphics and platform foundations

- [malisx2](https://github.com/bmdhacks/malisx2)
- [Mesa 3D Graphics Library](https://gitlab.freedesktop.org/mesa/mesa)
- [Vulkan](https://www.vulkan.org/)
- [Arm Developer](https://developer.arm.com/)

### Related project

- [ValkyrieVK](https://github.com/HaziqDanish211/ValkyrieVK) — a separate Mali Vulkan-driver research project that may be evaluated for optional integration. It is not a required dependency of Valkryie Native.

### Attribution policy

- Original developers retain ownership and credit for their work.
- Third-party code must retain its original copyright notices and applicable licence requirements.
- Adapted code must document its upstream origin.
- Research references do not imply that code has been integrated.
- Listing a project does not imply a partnership, endorsement, or affiliation.
- Each upstream repository's current licence and contribution rules must be checked before code is reused.

Thank you to everyone contributing to open-source Android native ports, graphics development, Vulkan, and Mali GPU research.

---

## Legal Notice

Valkryie Native is an independent open-source development project. It is not affiliated with, endorsed by, or associated with Nintendo, Arm, or any Android device manufacturer.

This project does not distribute Nintendo Switch firmware, encryption keys, copyrighted game files, updates, add-on content, or other proprietary materials. Users are responsible for complying with applicable laws and providing their own legally obtained materials where required.

---

## Project Status

- **Development stage:** Early development and research.
- **Initial target:** Nintendo Switch 1 on Mali-powered Android devices.
- **Default graphics path:** Android system Vulkan driver.
- **Custom driver path:** Optional experimental research.
- **Root requirement:** No root required by the intended default design.
- **Valkryie Home:** Planned.
- **Mali Compatibility Center:** Planned.
- **Per-Game Configuration:** Planned.
- **Performance and Diagnostics HUD:** Planned.
- **Firmware and System Applet Manager:** Planned.
- **Game Management System:** Planned.
- **Community Compatibility Database:** Planned.

---

## Repository

[GitHub — HaziqDanish211/Valkryie-Native](https://github.com/HaziqDanish211/Valkryie-Native)

**Valkryie Native — Building a Mali-focused Native Switch ecosystem for Android.**
