# Valkryie Native

**A Mali-focused Native Nintendo Switch ecosystem for Android.**

Valkryie Native is an open-source research and development project focused on exploring a Mali-oriented Nintendo Switch 1 native emulation ecosystem for Android devices.

The project aims to improve compatibility, graphics reliability, and accessibility across Mali-powered Android devices through a hybrid approach to upstream research and integration.

> **System Driver First. Custom Driver Optional. No Root Required.**

---

## Project Vision

The goal of Valkryie Native is to make native Nintendo Switch emulation more accessible on Mali-powered Android devices.

The project follows a hybrid development approach: research existing open-source implementations, identify reusable components, and integrate only code that has been reviewed for technical compatibility and licence compliance.

### Main objectives

- Prioritize Mali GPU compatibility.
- Use the Android device's built-in Vulkan driver by default.
- Avoid mandatory root access or system driver replacement.
- Investigate graphics, shader, and memory compatibility.
- Evaluate support across different Mali GPU generations.
- Prioritize stability and reproducible testing over unverified performance claims.
- Keep development transparent and respect upstream projects and licences.

---

## Driver Philosophy

### System Driver First

The default graphics path is the Vulkan driver supplied by the Android device manufacturer.

The intended default configuration is:

- Use the stock Android Vulkan driver.
- Do not require a custom driver installation.
- Do not require root access.
- Do not replace system graphics libraries.
- Detect the GPU and query Vulkan capabilities at runtime.

Actual support depends on the Vulkan implementation and extensions exposed by each device. Mali branding alone does not guarantee compatibility.

### Optional Custom Driver Path

Custom drivers may be evaluated as an optional experimental path, separate from the default system-driver configuration.

Potential research includes:

- [ValkyrieVK](https://github.com/HaziqDanish211/ValkyrieVK)
- Other compatible open-source Mali Vulkan implementations.

No custom driver is considered supported until it has been integrated and tested. The standard setup should not depend on installing one.

---

## High-Level Architecture

```text
                 Android Device
                       |
                       v
          Android System Vulkan Driver
                       |
                       v
       Valkryie Native Compatibility Layer
                       |
                       v
             Native Switch Runtime
                       |
                       v
              Nintendo Switch 1
```

This is a high-level target architecture, not a claim that every layer has already been implemented.

The graphics-driver layer, compatibility components, and emulation runtime should remain clearly separated. This makes it possible to investigate graphics improvements without making a custom driver a mandatory dependency.

---

## Project Ecosystem and Research

Valkryie Native will research existing projects as potential references, foundations, or integration candidates.

### Mali-focused research

| Project | Research focus |
|---|---|
| [MaliPeanutGPT](https://github.com/Elphari97/MaliPeanutGPT) | Experimental Mali-focused Native approach |
| [Valhall Native](https://github.com/NeeKinG-bot/valhall-native) | Mali optimization and compatibility research |
| [MaliSX2](https://github.com/bmdhacks/malisx2) | Mali-related graphics research |
| [ValkyrieVK](https://github.com/HaziqDanish211/ValkyrieVK) | Separate optional Vulkan-driver research |

### Native Switch research

| Project | Research focus |
|---|---|
| [Peanuts Native](https://github.com/igawa6/peanuts-native) | Native Switch 1 runtime research |
| [SwitchUNative](https://github.com/aidencantcode/SwitchUNative) | Interface and compatibility-feature research |
| [nxnative](https://github.com/seedds/nxnative) | Native runtime research |
| [nxnative-android](https://github.com/RogelioLB/nxnative-android) | Android port research |
| droidnative | Android Native Switch project; repository URL to be verified |
| [nx2android](https://github.com/shirai91/nx2android) | Build and packaging workflow research |

### Future research — Nintendo Switch 2

| Project | Research focus |
|---|---|
| Banana Native | Experimental Switch 2 research |
| Swap2-Native | Switch 2 graphics and shader research |

Switch 2 projects are listed for future research only. The initial development target is Nintendo Switch 1.

These entries are research candidates, not confirmed integrations, endorsements, or statements of current project status. Repository activity, source code, licences, and technical compatibility must be checked before adoption.

---

## Development Strategy

The hybrid approach is based on careful research rather than blindly copying entire repositories.

1. Audit upstream source code and project status.
2. Identify components that are technically relevant.
3. Review each component's licence and attribution requirements.
4. Document the original source of adapted code.
5. Integrate changes in isolated, reviewable steps.
6. Test on real Mali-powered Android devices.
7. Keep experimental features separate from stable defaults.

Third-party code must retain its applicable copyright notices, licence files, and required attribution.

---

## Roadmap

### Phase 1 — Foundation
- Establish repository structure.
- Define project architecture and development principles.
- Document upstream research candidates.
- Set up contribution and licence-compliance guidelines.

### Phase 2 — Source Research
- Audit Native Switch implementations.
- Investigate Mali GPU and Android Vulkan compatibility.
- Evaluate the capabilities of stock system drivers.
- Identify reusable, licence-compatible components.

### Phase 3 — Core Integration
- Establish the Nintendo Switch 1 runtime foundation.
- Implement Mali-oriented compatibility components where needed.
- Add GPU and Vulkan capability detection.
- Keep the stock system-driver path as the default.

### Phase 4 — Graphics Compatibility
- Investigate shader translation and rendering issues.
- Improve Vulkan compatibility where technically possible.
- Test different Mali GPU generations.
- Evaluate custom-driver support as an optional experiment.

### Phase 5 — Android Integration
- Improve Android application integration.
- Develop build and packaging workflows.
- Improve device detection and configuration.
- Keep the normal installation usable without root access.

### Phase 6 — Testing and Release
- Conduct compatibility testing.
- Record device, GPU, driver, and runtime information.
- Investigate graphical glitches and stability problems.
- Publish experimental builds with clear limitations.

---

## Compatibility Policy

Compatibility is not guaranteed across all Mali devices.

Results may depend on:

- GPU architecture and features.
- Android version and vendor Vulkan driver.
- Supported Vulkan extensions.
- Memory-management behaviour.
- Shader translation and pipeline handling.
- Runtime implementation.
- Device-specific limitations.

Compatibility claims should be based on documented tests, not assumptions. Test reports should identify the device, GPU, Android version, driver version, runtime build, and observed issues whenever possible.

---

## Credits & Acknowledgements

Valkryie Native acknowledges the developers, maintainers, and open-source communities whose work provides useful research, inspiration, and potential foundations for this project.

### Upstream projects and research references

- [Peanuts Native](https://github.com/igawa6/peanuts-native)
- [Valhall Native](https://github.com/NeeKinG-bot/valhall-native)
- [MaliPeanutGPT](https://github.com/Elphari97/MaliPeanutGPT)
- [MaliSX2](https://github.com/bmdhacks/malisx2)
- [SwitchUNative](https://github.com/aidencantcode/SwitchUNative)
- [nxnative](https://github.com/seedds/nxnative)
- [nxnative-android](https://github.com/RogelioLB/nxnative-android)
- droidplay-core — [droidplay-core](https://github.com/enjoyerofslop/droidplay-core)
- [nx2android](https://github.com/shirai91/nx2android)
- Banana Native — [project repository](https://git.eden-emu.dev/moceure/BananaNative).
- Swap2-Native — [Swa2-Native](https://github.com/mamcjr/Swap2-Native)

### Graphics and platform foundations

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

Thank you to everyone contributing to open-source Android emulation, graphics development, Vulkan, and Mali GPU research.

---

## Development Principles

- Open-source first.
- System drivers by default.
- Custom drivers remain optional.
- No mandatory root access.
- No unnecessary system modifications.
- Upstream licence compliance.
- Transparent development and testing.
- Stability before performance claims.

---

## Legal Notice

Valkryie Native is an independent open-source development project. It is not affiliated with, endorsed by, or associated with Nintendo, Arm, or any Android device manufacturer.

This project does not distribute Nintendo Switch firmware, encryption keys, copyrighted game files, or other proprietary materials. Users are responsible for complying with applicable laws and providing their own legally obtained materials where required.

---

## Project Status

- **Development stage:** Early development and research.
- **Initial target:** Nintendo Switch 1 on Mali-powered Android devices.
- **Default graphics path:** Android system Vulkan driver.
- **Custom driver path:** Optional experimental research.
- **Root requirement:** No root required by the intended default design.

---

## Repository

[GitHub — HaziqDanish211/Valkryie-Native](https://github.com/HaziqDanish211/Valkryie-Native)

**Valkryie Native — Building a Mali-focused Native Switch ecosystem.**
