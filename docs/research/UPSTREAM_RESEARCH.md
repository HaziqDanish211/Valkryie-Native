# Valkryie Native — Phase 0 Upstream Research

- **Research date:** 2026-12-16
- **Method:** read-only inspection through the GitHub REST API (`gh api`) and the Forgejo API on `git.eden-emu.dev`: repository metadata, commits, compare/merge-base, release and tag lists, recursive git trees, and the raw contents of selected files at pinned commits. Nothing was cloned, merged, copied or built. No APK or release asset was downloaded.
- **Builds:** none run. The environment has Java, Gradle and CMake, but no Android SDK/NDK (`scripts/check_environment.sh`: "Android SDK not found"). Every build statement below comes from reading build files, not from running them.
- **Evidence labels:** **[V]** verified directly in a file, tree or API response at the commit given. **[A]** reasoned assessment. **[U]** unknown or unverified.
- **Not legal advice.** Items marked ⚖ need review by someone qualified.

---

## 1. Executive summary and recommendation

### What the candidates actually are

1. **These are not emulators [V].** Every Android Switch candidate listed in the README descends from **nxnative** (seedds/nxnative, MIT). nxnative runs a game's own ARM64 code natively after a static **NSO rewriter**, answers system calls with a **Horizon HLE host**, and replays **NVN** graphics on Metal (Apple) or **Vulkan** (Android).
   - Each game needs a hand-made **per-title profile** (`dm/games/<title ID>/`). A game without one does not run.
   - Peanuts Native has 282 profile directories; Valhall Native has 259; MaliPeanutGPT has 218 [V, tree counts].
   - There is no CPU emulation and no general "load any game" path.
   - Several README goals assume a general-purpose emulator, and must be re-scoped to what this architecture can do:
     - generic game import;
     - a firmware/applet manager and applet launcher;
     - generic per-game settings.
2. **Both primary candidates are forks of Peanuts Native [V].**
   - **MaliPeanutGPT** is a GitHub fork of `igawa6/peanuts-native` with full history: about 2,532 commits, merge base Peanuts 0.1.11 (`663e598b`, 2026-12-03). It is 183 commits ahead of `main` and 1,103 behind.
   - **Valhall Native** is a history-less re-import of Peanuts 0.2.0: 33 commits, the first on 2026-12-10. It has not synced upstream since; Peanuts is now at 0.2.2.1.
   - So "dual upstream" really means **one shared upstream (Peanuts Native) plus two sets of Mali-focused patches**. Their changes collide in the same files (`dm/gfx/vk_android/vka_*.c`, launcher Java files) and each solves BCn/ASTC textures its own way.
3. **Licensing:** whatever the root `LICENSE` says, any APK from this code family is **GPL-3.0-or-later as a whole** [V]. ⚖
   - All three Android NOTICE files state it.
   - GPL-3.0-or-later code sits in the always-built host (`vka_memu*` compute-mesh emulation) and in the on-device shader translator.
   - LSFG and the ooz decoder add more GPL code.
   - Peanuts changed its root `LICENSE` to GPL-3.0 on 2026-12-14 (`14fcdcac2a`).
   - Both forks still carry the inherited MIT root `LICENSE`.
4. **Valhall Native has a source/binary correspondence gap [V].** ⚖ The v2.1.0 release notes and README describe features with no source in the tagged commit (`64a04e29`) or in `main`:
   - built-in ZeroFG;
   - "MaliSX2 Valhall Fix v4" auto-enabled for Metroid Prime Remastered and Echoes of Wisdom.

   The repository instead bundles a prebuilt "Valhall Fix v2" driver zip. Valhall also auto-activates that **custom** driver when the user has not chosen one, which conflicts with Valkryie Native's system-driver-first policy.

### Recommendation

**Use Peanuts Native as the single foundation and port Mali work selectively on top.** Confidence: medium-high.

1. **Base:** establish the foundation from **Peanuts Native** at a pinned release (currently `v0.2.2.1-1`). Preserve its git history and keep it as a tracked upstream remote. Do not use either Mali fork as the trunk.
2. **MaliPeanutGPT — primary donor of Mali patches.** Port selected, reviewed changes as attributed, individually traceable commits (cherry-pick or re-apply with `Co-authored-by` and source links). It is the stronger donor because it has:
   - full git history;
   - per-release source tags and source tarballs (`community-preview-*-src-*`);
   - a documented third-party license addendum;
   - a stock-driver focus;
   - opt-in, Android-API-only CPU affinity (no sysfs writes).
3. **Valhall Native — secondary donor.** Take only components whose source is published and whose provenance is clear: Mali errata/TBDR changes, diagnostics and SoC detection ideas, Mali profile data. Do **not** take:
   - the bundled prebuilt driver;
   - the default custom-driver activation;
   - features released only as binaries.
4. **Keep everything else separate:** ValkyrieVK, malisx2 and custom drivers stay external and optional. Prefer the Android system Vulkan driver.

**Why this beats the alternatives:**
- **Valhall Native as the base:** no history, three upstream releases behind, a binary/source mismatch, and it keeps the upstream `applicationId` `dev.nxnative.android`.
- **MaliPeanutGPT as the base:** viable, but it is 1,103 commits behind upstream on `main`. It also carries many project-specific report files and `.agents` rules, and would bring all of its own choices along.
- **"Merge both forks":** both fork the same upstream at different points and edit the same files, so a whole-repository merge would produce wide conflicts and duplicate implementations. The README's policy itself rules out blind merges.

Peanuts as the base keeps the README's dual-upstream intent: both forks are still first-class sources of Mali work. It also gives a clean history, the most active maintenance (about 3,452 commits, releases every few days), and a clear license statement.

> **Approval needed (CLAUDE.md, "Approval Boundaries"):** choosing Peanuts Native rather than one of the README's two named foundations is a foundation decision. It needs the user's approval before Phase 1 begins.

---

## 2. Inspected revisions

| Project | Canonical URL | Branch | Commit inspected (date, UTC) | Latest release/tag seen |
|---|---|---|---|---|
| Peanuts Native | https://github.com/igawa6/peanuts-native | `main` | `b208b0cc8ca47ddb38acfe956aa6e7a6a07847d2` (2026-12-15) | `v0.2.2.1-1` (2026-12-15) |
| Valhall Native | https://github.com/NeeKinG-bot/valhall-native | `main` (only branch) | `db974fa5dfae2a427a5d65c61653f3614fb73ab4` (2026-12-14); tag `v2.1.0` → `64a04e293684cde895eb97b8c248cf3f08cb7b15` | `v2.1.0` (2026-12-13) |
| MaliPeanutGPT | https://github.com/Elphari97/MaliPeanutGPT | `main`; also `upstream-021-integration`, `operation-hyrule-ii`, `release/v0.4-preview` | `main` `6a7563f172cd1a39a29ee43e1e7ce06e4d815be2` (2026-12-09); CP2 source `8f39825153d2b9904620ca1e6c65af334fd70651` (2026-12-14) | `community-preview-2` (pre-release, 2026-12-14) |
| nxnative | https://github.com/seedds/nxnative | `main` | `437a199d4de2dc8dc8c802d6520dcd827746937a` (2026-12-15) | `gui-v1.0.202612152345` |
| DroidPlay Core | https://github.com/enjoyerofslop/droidplay-core | `main` | `f9c4792d9a86ba67381562739c069f40d037943f` (2026-11-24) | `v0.8.14` (2026-11-25) |
| SwitchUNative | https://github.com/aidencantcode/SwitchUNative | `main` | `88dbcb384bf14db37e86b1f32dd0947c9bf7c5af` (2026-12-15) | `v1.0.1` (2026-12-15) |
| nxnative-android (README link) | https://github.com/NPCwiz/nxnative2-android | `main` | `d23d7a31080cbb82c2bb1c2c34098b27fd6ba83d` (2026-10-29) | none |
| nx2android | https://github.com/shirai91/nx2android | `main` | `a4b132f436054030d545785a88587ad5cfe02489` (2026-12-15) | `v0.5.0` (2026-12-07) |
| Banana Native | https://git.eden-emu.dev/Wick3dPhant0m/BananaNative (README's `moceure/BananaNative` now redirects here) | `android` (default) | `0fabaa02c8…` (2026-12-15) | `v0.3.54` |
| malisx2 | https://github.com/bmdhacks/malisx2 | `main` | `11f03ca291aa19fe2c26e88abe80a50e3ba20859` (2026-12-14) | `v0.7.1` (2026-12-14) |
| ValkyrieVK (separate project) | https://github.com/HaziqDanish211/ValkryieVK | `main` | `3ab3a20eb373979fc06603c6d94a86fca05be1d4` (2026-12-15) | `v0.2.0` (2026-12-15) |
| Mesa, Vulkan | gitlab.freedesktop.org/mesa/mesa, vulkan.org | — | ecosystem references only; not inspected at repository level | — |

Commit counts below are approximate: they come from the GitHub API's pagination link header at `per_page=1`.

---

## 3. Lineage

```text
seedds/nxnative (MIT; Mac/iPhone; NSO rewriter + HLE host + NVN→Metal)
 ├─ RogelioLB/nxnative-android ─► NPCwiz/nxnative2-android (stale fork, Oct 2026)
 ├─ enjoyerofslop/droidplay-core (nxnative + Android port; desktop packer)
 ├─ shirai91/nx2android (Android porting layer; bundles an nxnative/ subtree)
 └─ Banana Native (Wick3dPhant0m/BananaNative; Android launcher + vk_android replay)
     └─ igawa6/peanuts-native  (imported Banana Native android@d652abeb on 2026-11-12, commit 11ae83f315)
         ├─ Elphari97/MaliPeanutGPT  (GitHub fork, full history; merge base = Peanuts 0.1.11)
         ├─ NeeKinG-bot/valhall-native (history-less import of Peanuts 0.2.0)
         └─ aidencantcode/SwitchUNative (full Peanuts history; custom home UI)

bmdhacks/malisx2 (Mali Vulkan driver on kbase, Mesa-based) ─► bundled/patched by Valhall Native
HaziqDanish211/ValkryieVK (separate driver packaging project; packages malisx2 + Valhall fix)
```

Evidence [V]:
- The Peanuts `LICENSE` history starts with "Import Banana Native (android branch at d652abeb)".
- `compare` gives the MaliPeanutGPT merge base `663e598b` "Peanuts Native 0.1.11".
- Valhall's commit `1568e22fc3` says "Peanuts 0.2.0 base". A blob-level tree diff against Peanuts tag `v0.2.0-1` gives the smallest difference: 214 files added, 80 removed, 276 modified. Against `v0.2.1-1` the figures are 214, 135 and 514.
- SwitchUNative's top contributors are the Peanuts maintainers (igawa6 1,210 commits, davdxpx 541).

---

## 4. Candidate findings

### 4.1 Peanuts Native — shared upstream of both primary candidates

**Activity [V]**
- About 3,452 commits on `main`.
- Top contributors: igawa6 (1,475), davdxpx (1,052), tapionallanaire (184), plus many more.
- Releases are frequent: `v0.1.8-1` (2026-11-24) through `v0.2.2.1-1` (2026-12-15).
- 1,077 open issues and 413 forks.

**Architecture [V]**
- `android/app` is a Java launcher, namespace `dev.nxnative.android`, with JNI shim `libnxlaunch.so`.
- `android/host` builds the native host `libnxhost.so` with CMake 3.22 (generic host by default for the Peanuts app).
- `android/ondevice` is an embedded CPython packer (`libnxpack.so`) that runs "Prepare" on the phone.
- `dm/` holds the host, HLE, `gfx/nvn` and `gfx/vk_android` (the NVN→Vulkan replay), third-party code and per-game profiles.
- `peanuts/` holds Peanuts-specific runtime, import and kit tooling.

**Build [V]** (`android/app/build.gradle`, wrapper properties)

| Item | Value |
|---|---|
| Android Gradle Plugin | 8.13.2 |
| Gradle | 8.14.3 |
| SDK levels | compileSdk 36, targetSdk 35, minSdk 31 (31–33 allowed via `-PnxMinSdk`) |
| NDK | `28.2.13676358` |
| ABI | `arm64-v8a` only |
| Java | 17 |
| CMake | 3.22.1 |
| Kotlin | none |
| Git submodules | none (third-party code is vendored) |

- Build flags: `-PnxGames`, `-PnxApp`, `-PnxRelease`, `-PnxLsfg`, `-PnxKits`, `-PnxGenericHost`, `-PnxMinSdk`.
- Release signing reads `NX_SIGN_*` environment variables, so no key is in the repository.

**Toolchain for packing and shader builds [V]** (`android/environment.yml`, `android/README.md`)
- Python 3.14, Capstone 5, lz4, zbic, SPIRV-Tools (`spirv-val`), the .NET 10 runtime (Ryujinx-derived shader translator), fonttools.

**Runtime requirements [V]**
- `android/app/build.gradle` comments: games need Android 13 or a Vulkan 1.3 driver.
- `android/README.md`: packs are built from the user's own dump and keys.
- "Build kits" are per-title data tables (shader maps, profile binaries) that Peanuts publishes as release assets and the app downloads only after user consent (`peanuts-docs/development/BUILD-KITS.md`).

**Licensing [V]**
- Root `LICENSE`: GPL-3.0 text.
- `NOTICE`: GPL-3.0-or-later, with the MIT notice of nxnative, Swap2-Native and Anka Native preserved.
- `android/NOTICE.md`: component-level detail (section 5).

### 4.2 Valhall Native — primary candidate 1

**Activity [V]**
- 33 commits, created 2026-12-10. Contributors: NeeKinG-bot (29), NEEKING (4).
- Five releases from `v0.1.10-valhall-v1` to `v2.1.0` in four days, each shipping an APK plus driver zips (`malisx2-0.7.0-valhall-fix*.zip`; `valhall-panvk-27.0.0-devel-…zip` in v2.1.0).
- 30 open issues. Recent commits are mostly compatibility-list updates.

**Code delta vs Peanuts `v0.2.0-1` [V]** (blob comparison, excluding docs and game profiles)

*27 code/resource files added:*
- Launcher Java:
  - `MaliDiag.java` (shareable diagnostics);
  - `MaliProfiles.java` (fetches `mali_profiles.json` remotely);
  - `SocAutoTune.java` (465 lines; SoC/RAM tiering, env-variable presets, bundled-driver extraction);
  - `ExperimentalChannel.java`, `I18n.java` (Spanish), `CommunityConfig`, `ValhallAnim`, `WelcomeNotice`.
- Native texture decode:
  - `bc_decoder.{cpp,h}`: MPL-2.0, © Skyline Team, derived from SwiftShader;
  - `vka_bc_decode*`, `vka_bc_astc.cpp`, `bc_decode.comp`, `bc_to_astc.comp`, `vka_vmemo.h`.
- Branding images.
- `android/app/src/main/assets/drivers/malisx2-0.7.0-valhall-fix.zip`: 5.46 MB, prebuilt.

*84 files modified:*
- About 40 launcher Java files.
- 18 `vka_*` replay files.
- `nxlaunch.c`, `plat_android.c`.
- `libadrenotools` hook sources.
- `build.gradle`, `android/host/CMakeLists.txt`.

**Build [V]**
- Same toolchain as Peanuts 0.2.0.
- `applicationId` stays `dev.nxnative.android`, the same as the Peanuts test app.

**Safety [V]**
- `SocAutoTune` writes no sysfs or `/proc` nodes. It reads `android.os.SystemProperties` and `ActivityManager.MemoryInfo`, and writes only into app-private driver storage.
- However, for BOTW, TOTK and SMO on detected G310–G720 GPUs it activates the bundled custom driver whenever the user has made no explicit driver choice (`shouldUseBundledMaliSx2`). That is a **custom-driver-by-default** path.
- It also fetches remote tuning profiles (`MaliProfiles`), which adds a network trust dependency [V/A].

**Provenance and release integrity [V]** ⚖
- `README.md` and the v2.1.0 release body claim built-in ZeroFG (Apache-2.0) and "MaliSX2 0.7.0 (Valhall Fix v4)" auto-enabled for Metroid Prime and Echoes of Wisdom.
- Both the `v2.1.0` tag commit and `main` contain:
  - no `zerofg` files at all;
  - a `SocAutoTune.java` that names "Valhall Fix v2";
  - auto-enable logic for BOTW/TOTK/SMO only.
- The prebuilt driver zip's patch source does not appear in the repository. ValkyrieVK's README credits "NeeKinG-bot's commit `65a6e6c`" for the fix [V, ValkyrieVK README], so the patch apparently lives in another, unlinked repository [U].

**Licensing [V]**
- Root `LICENSE`: MIT, inherited from nxnative.
- README and repository description say GPL-3.0.
- `android/NOTICE.md` is byte-identical to Peanuts', so it does not list the newly added MPL-2.0 BC decoder or the bundled driver. The decoder's file headers are preserved.

### 4.3 MaliPeanutGPT — primary candidate 2

**Activity [V]**
- About 2,532 commits, mostly inherited from Peanuts (igawa6 1,214, davdxpx 595). Elphari97 has 183.
- `main` was last pushed on 2026-12-09.
- The pre-release source for Community Preview 2 (`8f398251`, 2026-12-14) sits on branch `upstream-021-integration`, which has diverged from `main` (10 ahead, 3 behind). That branch syncs Peanuts `v0.2.1-1` content (198 profiles).
- Releases are all pre-releases: `v0.3-preview`, `v0.4-preview`, `community-preview-1`, `community-preview-2`. Each Community Preview ships the APK, a source tarball, SHA-256 files and a `…-src-<commit>` tag.

**Code delta vs merge base `663e598b` [V]**

*Added — native code:*
- GPU BCn decode: `bcn_spv/*.comp` (S3TC, RGTC, BC6, BC7), `vka_bc_gpu.c`.
- GPU ASTC decode: `astc_spv`, `vka_astc_gpu.c`, `astc_ref_dec.c`.
- CPU BC decode: `vka_bc_dec.cpp`, from the Skyline decoder (MPL-2.0).
- `vka_bc_alias.h`, `vka_crumb.c` (crash breadcrumbs), selftest render-target shaders.
- **ZeroFG** frame generation (`dm/peanuts/third_party/zerofg`, Apache-2.0 OR GPL-2.0-or-later; `vka_zerofg.cpp`).
- Graphics tests `t_vk_bc_alias.c`, `t_vk_clip_emu.c`.

*Added — launcher Java:*
- `CpuAffinity.java`: opt-in per-game affinity; Auto is the default; reads `cpuinfo_max_freq` only.
- `PowerMonitor.java`: CSV logging to app storage.
- `RecommendedProfiles.java`.

*Added — tooling and docs:*
- Mali diagnostics tooling (`dm/tools/diagnostics`, PowerShell scripts), `dm/tools/verify_apk.py`, `peanuts/upstream-dropped.txt`.
- Issue templates and many report/markdown files.

*Modified (68 files):*
- About 30 `vka_*` and `nvn` files, the launcher Java, `crash.c`, `hle_codec_video.c`, `hle_fpslock.c`.

**Build [V]**
- Same toolchain as Peanuts.
- `applicationId` changes to `dev.nxnative.peanutmali.gpt`, overridable with `-PnxPkg`.

**Driver stance [V]**
- Repository description: "using stock Vulkan drivers".
- CP2 notes: "stock Android Vulkan drivers (no root required)".
- Tested targets are claimed on Mali-G720 and G925 only [V for the claim; device results U].

**Licensing [V]**
- Root `LICENSE`: MIT, inherited.
- `android/NOTICE.md` keeps the Peanuts text and adds a section that says the APK is GPL-3.0-or-later as a whole. It lists ZeroFG, `bc_decoder` (MPL-2.0), an Eden ASTC decoder (GPL-3.0-or-later) and single-header utilities.
- Removed from NOTICE: the "ASTRAL CHAIN frame step (MIT)" attribution paragraph. Whether the component was also removed is unverified [U] ⚖.

### 4.4 Related projects

| Project | Findings [V] | Assessment [A] |
|---|---|---|
| **nxnative** | MIT. About 3,973 commits, almost all by seedds. Very active (daily GUI releases). Targets Mac/iPhone/iPad and Switch 2. Objective-C, Python, C, Metal. | Ultimate origin of the rewriter, HLE and NVN layers. Not an Android foundation; useful as a design reference. Mostly reachable through Peanuts' inherited code. |
| **DroidPlay Core** | MIT (© seedds). About 1,804 commits. Last push 2026-11-25. Builds a per-game APK from a Windows/Linux desktop app. | Different delivery model (desktop packer, one APK per game). Several replay fixes are Qualcomm-targeted. Not a base. |
| **SwitchUNative** | MIT root `LICENSE` (inherited). Full Peanuts history. v1.0.1 (2026-12-15). Custom "glass" home UI (`switchu/`, `site/`). | Same family. Its home-screen UI is a reference for README feature 1 (Valkryie Home). Licensing follows Peanuts (GPL APK) [A]. |
| **nxnative-android** (`NPCwiz/nxnative2-android`) | MIT. Fork of RogelioLB/nxnative-android. Last commit 2026-10-29. No releases. 1 star. | Stale. Historical reference only. |
| **nx2android** | **No root LICENSE** (GitHub: none). Only the vendored `nxnative/` subtree carries MIT. About 1,221 commits, active. README: "The device's GPU must read BC-compressed textures (Adreno, Xclipse; not Mali or PowerVR)." | Not reusable without a license from the author ⚖. Not Mali-capable by its own statement. Peanuts already follows some of its fixes "without copying their code" (Peanuts NOTICE). |
| **Banana Native** | Moved to `Wick3dPhant0m/BananaNative` (Forgejo). Default branch `android`, active (2026-12-15). Root LICENSE MIT; its `android/NOTICE.md` also says the Android build is GPL-3.0-or-later. Has Switch 2 port branches. | The direct parent of Peanuts. Fixes reach Valkryie through Peanuts [A]. |
| **malisx2** | MIT (© ARMSX2 and bmdhacks), C/Meson, about 491 commits. A user-space Vulkan driver over Arm **kbase**, built with Mesa glue. Supports Mali v7, v9 and v11. Not Panthor/Panfrost. Written for ARMSX2. | An optional, user-installed custom driver. Never bundle or enable it by default. Mesa-derived licensing needs its own review before any redistribution ⚖. |
| **ValkyrieVK** | **Separate project** (MIT © HaziqDanish211). Packaging/testing of Mali-G57 Vulkan drivers (PanVK, malisx2 + Valhall fix). Primary target app: Valhall Native. | Keep separate (CLAUDE.md). At most a future optional driver *source* that users pick. Never a code dependency. |
| **Mesa / Vulkan** | Ecosystem references. | The system Vulkan driver is the default. Custom Mesa drivers (PanVK, Turnip) stay optional and external. |

---

## 5. License and attribution review ⚖

| Item | Identifier | Path(s) (Peanuts `b208b0cc` unless noted) | Effect |
|---|---|---|---|
| Peanuts Native whole | GPL-3.0-or-later | `LICENSE` (GPL-3.0 text), `NOTICE` | The project license since `14fcdcac2a` (2026-12-14) |
| nxnative / Swap2-Native / Anka Native portions | MIT | notice preserved in `NOTICE`; root `LICENSE` in Valhall and MaliPeanutGPT | MIT notice must be kept |
| Compute mesh emulation (from Hokkaido) | GPL-3.0-or-later | `dm/gfx/vk_android/vka_memu*.c`, `memu/` | **Every `libnxhost.so` is GPL-3.0-or-later** (per `android/NOTICE.md`) |
| Shader translator (`InstEmitAmpereMesh.cs`, from switch2mac/Eglantine) | GPL-3.0-or-later | `dm/third_party/ryujinx/` (`COPYING.GPL-3.0`; rest MIT `LICENSE.txt`) | `libdmsh_xlate.so` and any APK with the on-device packer are GPL |
| LSFG frame generation (Eden/lsfg-vk port) | GPL-3.0-or-later | `dm/gfx/vk_android/lsfg/` (`COPYING`, `LICENSE.md`) | On by default (`-PnxLsfg=false` removes it). Proprietary `Lossless.dll` is supplied by the user, never shipped |
| ooz Oodle decoder | GPL-3.0-or-later (per file notice; upstream has no license file) | `dm/third_party/ooz/` | Separate `libunoodle.so` worker ⚖ (licence derived from a file header only) |
| Co-op relay extension (Recompia) | GPL-3.0 | `dm/peanuts/coop/` (module MIT) | Covered by the GPL APK |
| Widescreen hooks (MKW, OoT, DKB, Pokopia) | GPL-3.0-or-later | `dm/host/android/*_wide.c`, `pkp_aspect.c` | Android only |
| **ACNH 60 FPS + SpeedFix data** | **CC BY-NC 4.0** | `dm/games/01006F8002326000/speedfix60/` | ⚖ The NonCommercial term may conflict with GPL-3.0 §7/§10 ("no further restrictions") when shipped in a GPL APK. **Exclude it until reviewed** |
| SGSR 1/2 (Qualcomm) | BSD-3-Clause | `dm/gfx/vk_android/sgsr`, `gsr2/LICENSE` | Notice must be reproduced in the binary distribution |
| FidelityFX FSR1/FSR3 | MIT | `dm/third_party/fidelityfx-fsr{1,3}` | Notice |
| SPIRV-Cross binaries | Apache-2.0 + LicenseRef-KhronosFreeUse | `dm/gfx/tools/spirv_cross_bin/` | Notice; prebuilt binary in the repository |
| libadrenotools | BSD-2-Clause [U: identifier not opened; licence file present] | `dm/third_party/libadrenotools/LICENSE` | Notice; Valhall modifies its hook sources |
| zstd, dav1d, libvpx, stb_vorbis, flip, mbedtls, vulkan-headers, mistel, macnativegames | various permissive [U per file; files present] | `dm/third_party/*`, `dm/peanuts/third_party/mbedtls` | Per-component review in Phase 1 |
| Bundled Python stack | PSF, BSD-3-Clause (Capstone, python-lz4), BSD-2-Clause (LZ4) | `assets/pack/python.zip` (per NOTICE) | Notice |
| Skyline/SwiftShader BC decoder | MPL-2.0 | Valhall `dm/gfx/vk_android/bc_decoder.*`; MaliPeanutGPT `dm/peanuts/third_party/bc_decoder/` | File-level copyleft. Compatible with GPL via MPL-2.0 §3.3. Valhall's NOTICE omits it |
| ZeroFG | Apache-2.0 OR GPL-2.0-or-later | MaliPeanutGPT `dm/peanuts/third_party/zerofg/` | Fine under GPL-3.0 if the Apache-2.0 option is used. Must be noticed |
| Eden ASTC decoder | GPL-3.0-or-later (+ Apache-2.0 FasTC parts) | MaliPeanutGPT `dm/peanuts/third_party/astc/` | GPL |
| Bundled malisx2 "Valhall Fix" binary | MIT (malisx2) + Mesa (mostly MIT) [U: patch source not located] | Valhall `android/app/src/main/assets/drivers/*.zip` | ⚖ The corresponding source for a modified binary is not in the repository. **Do not import** |
| Peanuts "build kits" (downloaded per-title data) | not stated per kit [U] | Peanuts release `kits-0.2` assets | ⚖ Data derived from analysing games. Use only as users' own downloads from upstream; do not re-host |

**Consequences [A]**
1. A Valkryie Native APK built from this family must be distributed under **GPL-3.0-or-later**. Every release must ship or offer complete corresponding source for its exact commit. MaliPeanutGPT's "source tarball + `-src-<commit>` tag" practice is a good model.
2. The repository root should carry the GPL-3.0 text and a NOTICE that preserves the MIT and other notices, as Peanuts does. Choosing the license is the user's decision, needed in Phase 1.
3. Valhall's MIT-only root `LICENSE` and its unpublished binary features are compliance risks. Valkryie must not repeat them.

---

## 6. Comparison matrix

| Dimension | Peanuts Native | Valhall Native | MaliPeanutGPT |
|---|---|---|---|
| Relationship | Upstream | History-less import of Peanuts 0.2.0 | GitHub fork; base 0.1.11; partly synced to 0.2.1 on a side branch |
| History | Full (~3,452 commits) | 33 commits | Full (~2,532 commits) |
| Upstream currency | 0.2.2.1 (2026-12-15) | 0.2.0 base; no sync since | `main`: 0.1.11 base (1,103 behind); CP2 branch: 0.2.1 content |
| Languages | C, Java, Python, C++, asm, CMake | same | same, plus PowerShell diagnostics |
| Build | AGP 8.13.2, Gradle 8.14.3, NDK 28.2.13676358, SDK 36/35/31, Java 17, CMake 3.22.1, arm64-v8a | same | same |
| Package id | `dev.nxnative.android[.<suffix>]` | `dev.nxnative.android` (collides with the upstream test app) | `dev.nxnative.peanutmali.gpt` |
| Mali work | Generic; follows upstream fixes | TBDR/errata env switches, CPU/GPU BC→ASTC, SoC auto-tune, bundled custom driver, diagnostics | GPU BCn/ASTC decode, ZeroFG, CPU affinity, power monitor, crash breadcrumbs, diagnostics tooling |
| Driver stance | System default; user-initiated driver downloads (Adreno-oriented list) | **Bundled custom driver, auto-enabled** for some titles | Stock driver focus |
| Source ↔ release correspondence | Release tags match `main` [A] | **Mismatch at v2.1.0** [V] | Source tags and tarballs per preview [V] |
| Licence statement | GPL-3.0-or-later root and NOTICE | MIT root, GPL in README, NOTICE not updated | MIT root plus explicit GPL clarification in NOTICE |
| Tests | 283 files under `dm/tools/tests`, 203 under `dm/host/tests` [V, file presence; not run] | Inherited | Inherited plus `t_vk_bc_alias`, `t_vk_clip_emu` |
| Build verified by us | **No** (no SDK/NDK) | **No** | **No** |

---

## 7. Component reuse matrix

| Component | Provenance | Decision | Boundary / notes |
|---|---|---|---|
| Rewriter, HLE host, loader, NVN→Vulkan replay (`dm/host`, `dm/gfx/nvn`, `dm/gfx/vk_android`) | nxnative → Banana → Peanuts | **Adopt from Peanuts** (base) | Track upstream; keep local patches small and tagged |
| Launcher (`android/app`) | Banana → Peanuts | **Adopt from Peanuts**; adapt branding and package id | New `applicationId` (for example `dev.valkryie.native`) to avoid install collisions ⚖ (trademark-neutral naming) |
| On-device packer (`android/ondevice`, `scripts/pack_android.py`) | Peanuts | Adopt | GPL translator inside; ship source |
| Per-title profiles (`dm/games`) and kits | Peanuts (kits by davdxpx) | Adopt profiles; use upstream kits remotely only | Exclude the CC BY-NC `speedfix60` data until reviewed ⚖ |
| GPU BCn/ASTC decode | MaliPeanutGPT | **Candidate (preferred)** | Compare with Valhall's CPU/GPU BC→ASTC; choose **one** path after device benchmarks |
| BC→ASTC transcoding, `vka_vmemo`, TBDR load-DC, errata guards | Valhall | Candidate | Port only behind env switches, defaults off until verified on device |
| ZeroFG frame generation | MaliPeanutGPT (upstream ZeroFG) | Candidate, optional | Apache-2.0 OR GPL-2.0+; NOTICE required; off by default |
| Crash breadcrumbs (`vka_crumb`), selftest RT shaders, graphics tests | MaliPeanutGPT | Adopt candidate | Low risk; improves diagnostics |
| `MaliDiag` diagnostics export | Valhall | Candidate (re-implement against the Valkryie diagnostics design if needed) | Feeds the Mali Compatibility Center |
| `SocAutoTune` SoC/GPU detection | Valhall | Adapt **detection only** | Drop the bundled-driver activation and remote profile fetch, or make them explicit opt-in |
| `CpuAffinity`, `PowerMonitor` | MaliPeanutGPT | Candidate | Already opt-in, no sysfs writes; matches the README safety rules |
| Bundled malisx2 "Valhall Fix" zip | Valhall (binary) | **Reject** | No corresponding source; violates system-driver-first |
| `mali_profiles.json` remote tuning | Valhall | Reject for now | Remote code-path influence; revisit with signing and consent |
| Valhall/MaliPeanutGPT branding, report and `.agents` files | forks | Reject | Not functional |
| Switch 2 code paths (NVN2, mesh, Switch 2 profiles) | upstream | **Keep upstream, unused** | Out of initial scope; do not delete wholesale (upstream merge cost) |
| SwitchUNative home UI | SwitchUNative | Reference only | Possible inspiration for Valkryie Home; no code import planned |
| nx2android code | nx2android | **Reject** | No licence |
| malisx2, ValkyrieVK, Turnip/PanVK | external | Keep external | Users install them optionally through a driver manager |

---

## 8. Conflicts, risks and open questions

| # | Risk / conflict | Evidence | Severity | Confidence |
|---|---|---|---|---|
| R1 | The README's "emulator" scope does not match a per-title native-port runtime (only profiled games run; no generic applets or firmware UI) | Architecture [V] | High (product scope) | High |
| R2 | GPL-3.0-or-later obligations for every APK; the root licence must change ⚖ | NOTICE [V] | High | High |
| R3 | CC BY-NC data in the GPL APK ⚖ | NOTICE [V] | Medium | Medium |
| R4 | Both forks edit the same `vka_*` and launcher files; duplicate BC decode paths | Tree diffs [V] | High (merge cost) | High |
| R5 | Valhall release/source mismatch and a bundled prebuilt driver | Tag tree [V] | High (compliance, trust) | High |
| R6 | Upstream moves very fast (several releases a week) | Release list [V] | Medium (rebase cost) | High |
| R7 | Mali GPUs may fail BC-texture paths on the stock driver (nx2android says Mali unsupported) | nx2android README [V] | High (core Mali goal) | Medium |
| R8 | Package-id collision (`dev.nxnative.android`) | build.gradle [V] | Low | High |
| R9 | Kits come from the upstream release server; availability and versioning are coupled to Peanuts | BUILD-KITS.md [V] | Medium | Medium |
| R10 | No local build environment; nothing verified at build time | check_environment [V] | Medium | High |
| R11 | Device and game compatibility claims in all three repositories are community-reported, not reproduced by us | [U] | — | — |

**Open questions for the user**
1. Do you approve Peanuts Native as the base instead of Valhall Native or MaliPeanutGPT?
2. Is GPL-3.0-or-later acceptable for Valkryie Native's distribution licence?
3. Should Phase 1 import Peanuts history in full (`git merge --allow-unrelated-histories` of a pinned tag) or as a subtree? Peanuts' build scripts use repository-root-relative paths such as `../../dm`, `../../peanuts/VERSION` and the git commands in `build.gradle`, so the tree must keep its internal layout.
4. Should Switch 2 code paths be compiled out (if upstream switches allow it) or left as is?

---

## 9. Implementation roadmap

| Phase | Work | Depends on | Validation gate |
|---|---|---|---|
| **1 Foundation** | Import Peanuts `v0.2.2.1-1` with history. Add `upstream` remotes for Peanuts, MaliPeanutGPT and Valhall (fetch only). GPL-3.0 root `LICENSE` plus NOTICE preserving all notices. New `applicationId` and app label. Exclude or flag `speedfix60`. Write `docs/integration/UPSTREAMS.md` (pinned revisions, local patches). | User approval of §1 and Q1–Q3 | Android SDK + NDK 28.2 installed; `./gradlew` debug APK builds unchanged from upstream; upstream unit tests run; results recorded |
| **2 Core integration** | Port Mali components one at a time as attributed commits: (a) diagnostics and crash breadcrumbs, (b) BC/ASTC decode, choosing one of the MaliPeanutGPT and Valhall approaches, (c) TBDR/errata switches defaulting off, (d) ZeroFG opt-in. Each component gets a decision record in `docs/decisions/`. | Phase 1 baseline | Each port builds; host tests pass; A/B on at least one Mali Valhall-family device using the system driver; licence notices updated |
| **3 Application** | Valkryie Home, Mali Compatibility Center (Vulkan/driver info: detected vs verified), optional driver manager (user-supplied, never default), performance HUD from documented Android APIs | Phase 2 | UI works without root; tuning controls hidden when unsupported |
| **4 Stabilisation** | Device matrix, reproducible reports, upstream-sync procedure | Phase 3 | Recorded test evidence per device and title |
| **5 Release** | GPL source tarball + `-src-<commit>` tag per release, third-party notices in-app, known limitations | Phase 4 | Licence checklist signed off ⚖ |

**Explicit non-goals**
- Distributing games, keys, firmware, packs, or `Lossless.dll`.
- Bundling or default-enabling custom GPU drivers.
- Writing to sysfs frequency or thermal nodes.
- Switch 2 support.
- Wholesale merging of Valhall Native or MaliPeanutGPT.
- Re-hosting Peanuts kits.

---

## 10. Phase 0 checklist

- [x] Canonical repositories, branches, activity, releases and contributors inspected (§2–4)
- [x] Languages, architecture, Android targets and build systems identified from files (§4, §6)
- [x] Licence files and notices located with paths (§5); legal-review items flagged ⚖
- [x] Reuse matrix with provenance and boundaries (§7)
- [x] Risks, unknowns and confidence (§8)
- [x] Roadmap, gates and non-goals (§9)
- [ ] **Not done:** any build (no SDK/NDK); any device test; inspection of release APK contents; locating the Valhall malisx2 patch source
