# Overlap Audit — duplicate classes, resources, libraries and symbols

- **Date:** 2026-12-16
- **Scope:** Foundation A (Valhall Native) and Foundation B (MaliPeanutGPT), each compared with the integration-layer base (Peanuts `v0.2.2.1-1`, `b208b0cc`).
- **Method:** local git objects only. All three repositories were fetched in Phase 1 (`docs/integration/FOUNDATIONS.md`). The analysis scripts ran from a scratch directory and are not part of the repository.
- **Labels:** **[V]** verified. **[A]** assessment.

## How each foundation's change set was defined

| | Base it forked from | Change set |
|---|---|---|
| A (Valhall Native) `valhall/main` `db974fa5` | Peanuts `v0.2.0-1` = `24f42e1b` (no shared git history) | Tree diff `24f42e1b..valhall/main`: 570 files, 136 of them code |
| B (MaliPeanutGPT) `malipeanutgpt-cp2-src-8f398251` | Merge base with Peanuts `663e598b` (0.1.11) | Files touched by B's own 186 non-merge commits (Lydang 178, Elphari97 8) that are not in Peanuts history: 969 files, 269 code. *Includes some upstream 0.2.1 content that B ported by hand.* |

## 1. Files changed by both foundations (merge-conflict surface) [V]

**44 code files** are modified by both A and B:

- **Launcher Java (17):** `GameActivity`, `GameSettings`, `MainActivity`, `Overlay`, `Prefs`, `SidePanel`, `Ui`, `DriverFetch`, `Hud`, `HudSettings`, `AboutData`, `AboutPage`, `DriverActivity`, `GameAreas`, `MaliDriver`, `PUi`.
- **Vulkan replay (13):** `vka.h`, `vka_ctl.c`, `vka_dev.c`, `vka_draw.c`, `vka_enc.c`, `vka_exec.c`, `vka_gbar.c`, `vka_mem.c`, `vka_pso.c`, `vka_readiness.c`, `vka_shader.c`, `vka_tbuf.c`, `vka_tex.c`.
- **Native glue and build:** `nxlaunch.c`, `plat_android.c`, `android/host/CMakeLists.txt`, `android/app/build.gradle`.
- **Branding:** launcher icons (11 files). Neither foundation's branding is wanted, so these need no reconciliation.

Files also changed upstream since each fork, which are rebase conflicts on top of 0.2.2.1:
- **A:** 25 code files.
- **B:** 101 code files.

**Consequence [A]:** Neither foundation can be merged or cherry-picked wholesale. Components must be ported hunk by hunk into the 0.2.2.1 base, one component per commit (FOUNDATIONS.md component plan).

## 2. Java classes [V]

| | Classes added (all in `dev.nxnative.android` / `dev.peanuts.ui`) |
|---|---|
| A | `CommunityConfig`, `ExperimentalChannel`, `I18n`, `MaliDiag`, `MaliProfiles`, `SocAutoTune`, `ValhallAnim`, `WelcomeNotice` |
| B | `CpuAffinity`, `PowerMonitor`, `RecommendedProfiles` |

- **Same fully-qualified class added by both A and B: none.**
- **Added class that already exists in base 0.2.2.1: none.**
- **Functional overlap [A]:**
  - `SocAutoTune` (A) and `RecommendedProfiles` (B) both pick per-device/per-game defaults. Keep one profile mechanism.
  - Both foundations edit the same HUD classes (`Hud`, `HudSettings`).

## 3. Android resources [V]

| | New resource names (absent from base 0.2.2.1) |
|---|---|
| A (13) | `string/render_gfx`, `render_gfx_title`, `render_heavy`, `render_res_height`, `render_res_original`, `render_res_title`, `render_restart_note`, `render_upscale`, `render_upscale_title`; `style/PeanutsColors.ValhallForge`, `PeanutsColors.ValhallFrost`; `drawable/pn_icon_valhall_forge`, `pn_icon_valhall_frost` |
| A (other) | `values-es/strings.xml` (Spanish translation) |
| B (3) | `drawable/ic_mali_launcher_foreground`, `ic_malipeanutgpt_badge`, `ic_malipeanutgpt_inapp` |

- **Same new resource name in A and B: none.**
- The A/B drawables and styles are branding; replace them with Valkryie branding rather than porting them.

## 4. Libraries [V]

| Finding | Evidence | Resolution |
|---|---|---|
| **Duplicate library: Skyline BCn decoder** (MPL-2.0). The same file, blob `536c44f3`, appears in three places | Base: `dm/peanuts/third_party/bc_decoder/bc_decoder.cpp`, compiled into `peanuts_rt` (`dm/peanuts/rt/CMakeLists.txt:95`). A adds a **second copy** at `dm/gfx/vk_android/bc_decoder.cpp` in a new static library `bcdec`, linked beside `peanuts_rt` into every host (A's `android/host/CMakeLists.txt:120,169,202`). B compiles the base copy a **second time** straight into the host (`GFX_C`, B's `android/host/CMakeLists.txt:100`) | Keep the single base copy. Ported A/B code calls it through its existing header. Do not port A's copy or B's second compile |
| A's prebuilt `assets/drivers/malisx2-0.7.0-valhall-fix.zip` | A tree | Rejected (no corresponding source; system driver first) |
| B adds `dm/peanuts/third_party/zerofg` (ZeroFG) | B tree | Optional port (licence in THIRD_PARTY_LICENSES.md) |
| A and B each add a BC/ASTC decode path: A `vka_bc_decode.cpp`, `vka_bc_astc.cpp`; B `vka_bc_dec.cpp`, `vka_bc_gpu.c`, `vka_astc_gpu.c`, `astc_ref_dec.c` | trees | Functional duplicate. Choose **one** after a device benchmark on the system driver |

## 5. Native symbols [V]

- **Global function names added by both A and B: none.** A exports `vka_bc_decode_rows` and `vka_bc_transcode_astc_rows` (`extern "C"`). B adds 42 non-static definitions.
- **B definitions whose names also exist in the base** (`objmap_get`, `guest_sym`, `dm_audren_served`, and others) are all in B's **test** file `dm/host/tests/t_audren_hold.c`. They are test stubs linked into a separate test binary, so there is no collision in the shipped libraries.
- **Built baseline** (`libnxhost.so` from the Phase 1 APK, `llvm-nm` from NDK 28.2):
  - 6 `bcn::Decode*` symbols, one copy, local (`t`).
  - Exported symbols duplicated across `.so` files exist only between `libhook_impl.so` and `libnxadreno.so`, and they are statically linked **libc++** symbols (`std::bad_alloc`, `__cxa_*`, and so on).
  - These come from upstream (libadrenotools hook plus the Adreno helper), not from A or B. Each library keeps a private libc++ copy. They are separate `dlopen`ed libraries, so this is a known upstream pattern rather than a defect. Leave as is unless a cross-library exception problem appears.
- **A/B symbol check after linking:** not done, because no A/B code is ported yet. Phase 2 repeats this `llvm-nm` check after each component lands.

## 6. Environment switches (runtime option names) [V]

Switches introduced by each foundation and absent from every Peanuts version involved (0.1.11, 0.2.0, 0.2.1, 0.2.2.1):
- **A:** 20 (for example `DM_VK_MALI_LOAD_DC`, `DM_VK_MALI_NO_AFBC`, `DM_VK_BC_ASTC`, `DM_VK_THERMAL_BG_C`, `DM_VK_TEX_MEMO_WAYS`).
- **B:** 77 (for example `DM_VK_MALI_HOST_CACHED`, `DM_VK_MALI_VIDX_MEMO`, `DM_VK_MALI_RP_BAR_NARROW`, `DM_VK_MALI_BC_DECODE`, `DM_ZEROFG_*`, `DM_FG_*`).

**One name collision with different meanings:** `DM_VK_MALI_KEEP_RTVIEW` (Arm Erratum 3786926).

| | Default | Values | Code |
|---|---|---|---|
| A | **1** on ARM proprietary driver | 0 = destroy all views, 1 = retain RT views, 2 = retain all views | `vka_tex.c:354-356`, `vka_dev.c:441` |
| B | **0** | boolean, applies also when `mali_staging` | `vka_tex.c:309-310` |

**Resolution:** the integration layer defines one meaning before either version is ported. A's three-mode version is a superset of B's boolean. The default must be decided by a device test and recorded in an ADR.

## Summary

| Item | Result |
|---|---|
| Duplicate classes | None between A and B or with the base. Functional overlap: device profiles (`SocAutoTune` / `RecommendedProfiles`) |
| Duplicate resources | None (A/B branding to be replaced) |
| Duplicate libraries | **Skyline BC decoder** carried three times → keep the base copy only. Two competing BC/ASTC decode paths → pick one |
| Duplicate symbols | None from A/B. Upstream static libc++ in two `.so` files (pre-existing) |
| Option-name collision | `DM_VK_MALI_KEEP_RTVIEW` (different defaults and semantics) |
| Merge surface | 44 files edited by both; port component by component |
