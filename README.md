# Valkryie Native

**An Android-based Nintendo Switch emulation ecosystem built on existing open-source projects, with a focus on Mali GPU compatibility.**

[![Platform](https://img.shields.io/badge/Platform-Android-green)]()
[![Architecture](https://img.shields.io/badge/Architecture-ARM64-blue)]()
[![GPU Focus](https://img.shields.io/badge/GPU-Mali-orange)]()
[![Development](https://img.shields.io/badge/Status-Under%20Development-yellow)]()

---

## Table of Contents

- [About the Project](#about-the-project)
- [Project Identity](#project-identity)
- [Foundation and Upstream Projects](#foundation-and-upstream-projects)
- [Project Goals](#project-goals)
- [Core Principles](#core-principles)
- [Planned Features](#planned-features)
- [System Architecture](#system-architecture)
- [GPU and Driver Strategy](#gpu-and-driver-strategy)
- [Firmware and System Content](#firmware-and-system-content)
- [Development Roadmap](#development-roadmap)
- [Compatibility and Testing](#compatibility-and-testing)
- [Repository Structure](#repository-structure)
- [Contributing](#contributing)
- [Credits and Acknowledgements](#credits-and-acknowledgements)
- [Licensing](#licensing)
- [Legal Notice](#legal-notice)

---

## About the Project

Valkryie Native is an Android-focused Nintendo Switch emulation ecosystem built upon existing open-source projects and technologies.

The project does not attempt to recreate an entire Nintendo Switch emulator from scratch.

Instead, Valkryie Native uses an existing upstream foundation and aims to improve, adapt, integrate and extend its capabilities for Android devices, particularly those equipped with ARM Mali GPUs.

The long-term vision is to bring different components together into a unified Android experience, including runtime integration, GPU compatibility tools, game management, system configuration and a dedicated interface.

Valkryie Native is a fork-based development project. Its progress depends on existing upstream technologies as well as our own modifications and additional development.

## Project Identity

Valkryie Native is a downstream project built upon existing open-source foundations.

It is important to distinguish between three types of development:

| Category | Description |
|---|---|
| Upstream Foundation | Existing source code and functionality inherited from the original projects. |
| Integrated Components | External open-source components adapted or integrated into the project. |
| Valkryie Native Development | New interfaces, integrations, tools, modifications and improvements developed specifically for this project. |

Valkryie Native maintains its own project direction and development identity, but it does not claim ownership of the original upstream implementations.

Our objective is to build upon existing work rather than unnecessarily duplicate it.

## Foundation and Upstream Projects

### Main Foundation

**Peanuts Native**

Repository: https://github.com/igawa6/peanuts-native

Peanuts Native is the primary foundation of this project.

Valkryie Native builds upon this existing work and aims to adapt and extend its Android emulation capabilities.

All inherited components remain subject to their original licenses and attribution requirements.

### Additional Research and Integration References

The following projects are relevant to the wider development ecosystem.

Their inclusion does not mean that all their source code has already been integrated into Valkryie Native.

| Project | Purpose |
|---|---|
| [Peanuts Native](https://github.com/igawa6/peanuts-native) | Main project foundation |
| [MaliPeanutGPT](https://github.com/Elphari97/MaliPeanutGPT) | Mali-related research and compatibility |
| [Valhall Native](https://github.com/NeeKinG-bot/valhall-native) | Mali Valhall research |
| [malisx2](https://github.com/bmdhacks/malisx2) | Mali-related development reference |
| [DroidPlay Core](https://github.com/enjoyerofslop/droidplay-core) | Android emulation component reference |
| [SwitchUNative](https://github.com/aidencantcode/SwitchUNative) | Android Switch emulation reference |
| [nxnative-android](https://github.com/NPCwiz/nxnative2-android) | Android native implementation reference |
| [nx2android](https://github.com/shirai91/nx2android) | Android-related reference |
| [nxnative](https://github.com/seedds/nxnative) | Native emulation reference |
| [Banana Native](https://git.eden-emu.dev/moceure/BananaNative) | Android ecosystem reference |
| [Swap2-Native](https://github.com/mamcjr/Swap2-Native) | Additional research reference |
| [ValkyrieVK](https://github.com/HaziqDanish211/ValkyrieVK) | Separate Mali Vulkan driver development project |

External repositories are treated as research references or potential integration sources. Actual usage must be verified before being described as an implemented component.

---

## Project Goals

The main objectives of Valkryie Native are:

1. Build upon an existing Nintendo Switch emulation foundation.
2. Improve Android integration and usability.
3. Provide better Mali GPU compatibility and diagnostics.
4. Create a unified interface for managing games and configurations.
5. Support optional custom graphics drivers where technically possible.
6. Improve compatibility reporting and troubleshooting.
7. Integrate useful open-source components without duplicating existing functionality unnecessarily.

The initial target is Nintendo Switch 1 emulation on Android.

Nintendo Switch 2 support is outside the initial development scope and may only be considered for future research.

## Core Principles

### 1. Fork-Based Development

Use existing open-source implementations as the foundation.

Avoid unnecessary rewrites of upstream functionality.

### 2. System Driver First

The default graphics configuration should use the Android system-provided Vulkan driver.

Custom drivers should remain optional.

### 3. Mali-Focused Compatibility

Prioritize research, testing and compatibility improvements for ARM Mali GPUs.

Avoid making universal compatibility claims without actual device testing.

### 4. No Root Required

The intended user experience should not require root access for normal supported operations.

Features that genuinely require elevated privileges must be clearly documented.

### 5. Modular Architecture

Keep the interface, runtime, GPU compatibility, firmware management and game management logically separated.

### 6. Open-Source Responsibility

Preserve upstream licenses, copyright notices and attribution.

Do not blindly copy source code from external projects.

---

## Planned Features

The following sections describe the intended feature set. They are development goals, not claims that every feature is already implemented.

### 1. Valkryie Home

A dedicated Android interface for the Valkryie Native ecosystem.

Planned capabilities:

- Switch-inspired game library interface.
- Game cover and metadata display.
- Recently played games.
- Game launching through the integrated runtime.
- Basic system settings.
- Navigation between project modules.

The interface may take inspiration from console-style navigation, but it will use its own visual identity and implementation.

### 2. Mali Compatibility Center

A dedicated section for GPU and Vulkan compatibility information.

Planned capabilities:

- GPU identification.
- Vulkan API and driver information.
- Basic GPU capability detection.
- System driver information.
- Optional custom driver selection.
- Compatibility warnings.
- Diagnostic information for troubleshooting.

The compatibility system must distinguish between detected hardware information and features that have actually been tested.

### 3. Per-Game Configuration

Allow users to configure supported settings for individual games.

Planned capabilities:

- Per-game graphics configuration.
- Resolution settings where supported.
- Backend and driver selection where supported.
- Game-specific compatibility profiles.
- Configuration import and export.
- Restore default settings.

Configuration options must be based on the capabilities of the underlying runtime.

### 4. Performance and Diagnostics HUD

Provide useful information while a game is running.

Planned capabilities:

- FPS monitoring.
- Frame-time information where available.
- GPU and CPU information where accessible.
- Memory usage.
- Vulkan and driver information.
- Diagnostic logging.
- Basic performance monitoring.

Performance data should only be displayed when it can be obtained reliably.

### 5. Firmware and System Applet Manager

Provide an organized interface for managing user-provided system content.

Planned capabilities:

- Firmware version detection.
- Firmware content discovery.
- System content verification where technically possible.
- Supported system applet information.
- Missing dependency warnings.
- Compatibility reporting.

Importing firmware does not automatically make every system applet functional.

Applet availability depends on the runtime, services, modules, dependencies and firmware compatibility.

### 6. Game Management System

A centralized system for managing user-owned game content.

Planned capabilities:

- Game library scanning.
- Game metadata.
- Game updates and DLC detection where supported.
- Save data management.
- Game configuration management.
- Game information and compatibility status.

The application must not distribute copyrighted game content.

### 7. Community Compatibility Database

A community-oriented compatibility reporting system.

Planned capabilities:

- Game compatibility reports.
- Device and GPU information.
- Driver and runtime version information.
- Known graphical issues.
- Performance observations.
- Community-submitted troubleshooting information.

Reports should include the testing environment so that results are not misleading.

---

## System Architecture

Valkryie Native is intended to use a modular architecture built around its existing upstream foundation.

```text
Valkryie Native
│
├── Android Application Layer
│   ├── Valkryie Home
│   ├── Settings
│   └── Navigation
│
├── Game Management Layer
│   ├── Game Library
│   ├── Metadata
│   ├── Save Management
│   └── Game Profiles
│
├── Runtime Integration Layer
│   ├── Upstream Runtime
│   ├── Android Integration
│   └── Runtime Configuration
│
├── Graphics Compatibility Layer
│   ├── Vulkan Detection
│   ├── Mali Compatibility
│   ├── System Driver
│   └── Optional Custom Driver
│
├── System Content Layer
│   ├── Firmware Detection
│   ├── System Content Management
│   └── Supported Applet Handling
│
└── Diagnostics Layer
    ├── Performance Monitoring
    ├── Logging
    └── Compatibility Reports
```

This diagram represents the intended architecture. Actual module boundaries and implementation must follow the existing repository structure and upstream runtime capabilities.

## GPU and Driver Strategy

GPU compatibility is one of the main development priorities.

Valkryie Native focuses on Android devices using ARM Mali GPUs, including relevant Bifrost and Valhall architectures.

### Default Driver: Android System Vulkan Driver

The Android system Vulkan driver is the default graphics driver.

Reasons:

- Uses the driver provided by the device manufacturer.
- Avoids unnecessary driver replacement.
- Reduces additional configuration requirements.
- Provides a practical default for users.

### Optional Custom Drivers

Custom graphics drivers may be supported when compatible with the underlying Android environment and runtime.

Potential integration includes:

- Custom Vulkan driver selection.
- Driver version information.
- Compatibility validation.
- Driver-specific diagnostic logs.

Custom driver support must not be assumed to work on every Mali device.

### Separate Driver Development

[ValkyrieVK](https://github.com/HaziqDanish211/ValkyrieVK) is a separate graphics driver development project.

It may serve as a source of research or optional integration in the future.

Valkryie Native and ValkyrieVK are separate repositories with different development responsibilities.

---

## Firmware and System Content

Valkryie Native may provide tools to detect and manage firmware content supplied by the user.

Important limitations:

- The project will not distribute Nintendo firmware.
- The project will not distribute Nintendo encryption keys.
- The project will not distribute proprietary system files.
- Firmware installation does not guarantee compatibility.
- System applets require the appropriate runtime implementation and dependencies.

All system content must be provided by the user through legally appropriate means.

---

## Development Roadmap

The roadmap is organized around adapting and extending the existing foundation.

A task should only be marked complete after implementation and verification.

### Phase 1 — Foundation Audit and Project Definition

- [ ] Confirm the main upstream foundation.
- [ ] Inspect the complete fork repository.
- [ ] Review upstream architecture and dependencies.
- [ ] Identify inherited functionality.
- [ ] Identify existing modifications.
- [ ] Identify unused or incomplete components.
- [ ] Review licensing and attribution requirements.
- [ ] Establish the Valkryie Native development boundaries.
- [ ] Document the actual repository architecture.

### Phase 2 — Source Research and Integration Planning

- [ ] Research relevant Android emulation projects.
- [ ] Review potential reusable components.
- [ ] Evaluate runtime compatibility.
- [ ] Evaluate Android integration requirements.
- [ ] Research Mali and Vulkan compatibility.
- [ ] Check dependencies and licensing.
- [ ] Prepare an integration plan.
- [ ] Identify components that should remain upstream.
- [ ] Identify components that require Valkryie Native modifications.

### Phase 3 — Runtime and Android Integration

- [ ] Verify the inherited runtime builds correctly.
- [ ] Verify Android application integration.
- [ ] Review runtime initialization.
- [ ] Review game launching functionality.
- [ ] Review configuration handling.
- [ ] Improve error handling.
- [ ] Test existing runtime functionality.
- [ ] Document known limitations.

### Phase 4 — Mali Compatibility and Game Profiles

- [ ] Implement GPU information detection.
- [ ] Implement Vulkan capability reporting.
- [ ] Establish system driver detection.
- [ ] Research optional custom driver integration.
- [ ] Implement compatibility warnings.
- [ ] Develop per-game configuration support.
- [ ] Establish a testing methodology.
- [ ] Verify changes on available Mali devices.

### Phase 5 — Valkryie Home and System Management

- [ ] Develop the Valkryie Home interface.
- [ ] Integrate the game library.
- [ ] Implement navigation.
- [ ] Integrate supported game management features.
- [ ] Develop firmware detection.
- [ ] Investigate supported system applet handling.
- [ ] Implement settings integration.
- [ ] Test the complete application workflow.

### Phase 6 — Diagnostics, Community and Release

- [ ] Implement performance monitoring.
- [ ] Improve diagnostic logging.
- [ ] Develop compatibility reporting.
- [ ] Prepare user documentation.
- [ ] Verify licensing and attribution.
- [ ] Run regression tests.
- [ ] Prepare release builds.
- [ ] Publish release notes.
- [ ] Document known issues and limitations.

---

## Compatibility and Testing

Compatibility claims must be supported by real testing.

Testing should record:

- Device model.
- Android version.
- SoC information.
- GPU model and architecture.
- Vulkan driver version.
- Runtime version.
- Game version where relevant.
- Configuration used.
- Observed graphical issues.
- Performance observations.

A game successfully launching does not necessarily mean that it is fully playable.

Compatibility should be reported using clear categories, such as:

- Not Tested
- Boots
- In-Game
- Playable
- Graphical Issues
- Crashes
- Not Compatible

These categories describe testing results and should not be treated as guarantees.

## Repository Structure

The repository structure will follow the existing upstream foundation.

New Valkryie Native modules should be organized without unnecessarily disrupting inherited runtime components.

A proposed logical organization is:

```text
Valkryie-Native/
│
├── README.md
├── LICENSE
├── NOTICE
├── AGENTS.md
│
├── app/
│   └── Android application components
│
├── core/
│   └── Runtime integration
│
├── graphics/
│   └── GPU and Vulkan compatibility
│
├── features/
│   ├── game-library/
│   ├── game-profiles/
│   ├── firmware-manager/
│   └── diagnostics/
│
├── docs/
│   ├── architecture/
│   ├── research/
│   ├── integration/
│   └── compatibility/
│
└── tests/
    └── Validation and regression tests
```

This is a proposed logical layout, not a requirement to move or rename existing upstream directories. Any restructuring must be justified by the actual source architecture.

---

## Contributing

Contributions are welcome.

Before contributing:

1. Understand the existing upstream foundation.
2. Review the repository's development instructions.
3. Identify whether the code belongs to upstream or Valkryie Native.
4. Preserve existing copyright notices.
5. Respect the licenses of all dependencies.
6. Test modifications before reporting them as complete.
7. Document known limitations.

### Development Guidelines

- Do not rewrite working upstream components without a technical reason.
- Do not remove upstream code without understanding its purpose.
- Do not claim unsupported GPU compatibility.
- Do not fabricate build or testing results.
- Do not mark roadmap tasks complete without verification.
- Avoid introducing unnecessary dependencies.
- Keep integrations modular where practical.
- Document modifications to inherited components.

---

## Credits and Acknowledgements

Valkryie Native builds upon the work of existing open-source developers and communities.

Special acknowledgement goes to:

- [Peanuts Native](https://github.com/igawa6/peanuts-native) — Main upstream foundation.
- [DroidPlay Core](https://github.com/enjoyerofslop/droidplay-core) — Related Android emulation research.
- [SwitchUNative](https://github.com/aidencantcode/SwitchUNative) — Related Android emulation research.
- [MaliPeanutGPT](https://github.com/Elphari97/MaliPeanutGPT) — Mali-related research.
- [Valhall Native](https://github.com/NeeKinG-bot/valhall-native) — Mali Valhall research.
- [Mesa](https://gitlab.freedesktop.org/mesa/mesa) — Open-source graphics driver ecosystem.
- [Vulkan](https://www.vulkan.org/) — Graphics and compute API.
- [Arm Developer](https://developer.arm.com/) — ARM architecture and GPU documentation.

Additional contributors and upstream projects will be credited according to the components actually used.

This acknowledgement list does not imply that every listed project has been integrated into the source code.

---

## Licensing

Valkryie Native is a fork-based project and must respect the licensing requirements of its upstream foundation and every integrated component.

The applicable license depends on the source code being used.

Before redistributing modified or combined components:

- Verify the original project's license.
- Preserve copyright notices.
- Include required license texts.
- Document modifications where required.
- Respect source redistribution requirements.
- Keep third-party notices available.

The repository's actual license files and upstream licensing obligations take precedence over general descriptions in this README.

Do not assume that every external project uses the same license.

---

## Legal Notice

Valkryie Native is an independent community development project built upon existing open-source software.

It is not affiliated with, endorsed by, or sponsored by Nintendo.

Nintendo, Nintendo Switch and related trademarks belong to their respective owners.

This project does not provide copyrighted Nintendo games, firmware, encryption keys, proprietary system files, updates or DLC.

Users are responsible for ensuring that their use of the software and any imported content complies with applicable laws.

---

## Project Status

**Valkryie Native is under active development.**

The project is currently focused on auditing its upstream foundation, evaluating reusable components, establishing its architecture and planning Android and Mali-focused improvements.

Features listed in this README are planned objectives unless their implementation and testing are explicitly documented.

**Built upon existing work. Extended through new development. Focused on Android and Mali compatibility.**
