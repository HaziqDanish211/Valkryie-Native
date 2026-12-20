# Third-Party Licence Inventory

- **Date:** 2026-12-16
- **Tree:** `peanuts-native/` is **MaliPeanutGPT `5fda9d8b`** (Community Preview 3.1, since `079b1e6e`; first `8f398251` at `e0d6455d`; CP3.1 changes nothing under `third_party`) ([ADR 0003](../decisions/0003-malipeanutgpt-base.md)). The tables below were made for Peanuts `v0.2.2.1-1`; the delta is in "Base change" below.
- **Method:** every licence/notice file in the tree was opened and its text identified, not inferred from repository descriptions. Folders without a licence file were checked through their SPDX headers and READMEs.
- **Not legal advice.** ⚖ marks items that need review by a qualified person.

## Overall licence

- Repository: **GPL-3.0-or-later** (`LICENSE`, `NOTICE`; upstream `peanuts-native/LICENSE`, `peanuts-native/NOTICE`).
- Every APK is a GPL-3.0-or-later combined work (`peanuts-native/android/NOTICE.md`).
- The MIT notice of nxnative, Swap2-Native and Anka Native is preserved in `peanuts-native/NOTICE`.

## Components in the base tree

| Path (under `peanuts-native/`) | Component | Licence (verified text) | Obligation in a binary APK | Compatible with GPL-3.0? |
|---|---|---|---|---|
| `dm/gfx/vk_android/lsfg/` | LSFG port (Eden / lsfg-vk) | GPL-3.0-or-later (`COPYING`, `LICENSE.md`) | Source offer | yes |
| `dm/gfx/vk_android/vka_memu*`, `memu/` | Hokkaido compute-mesh emulation | GPL-3.0-or-later (per `android/NOTICE.md`) | Source offer | yes |
| `dm/third_party/ryujinx/` | Ryujinx shader translator | MIT (`LICENSE.txt`) + GPL-3.0-or-later for `InstEmitAmpereMesh.cs` (`COPYING.GPL-3.0`) | Notice + source offer | yes |
| `dm/third_party/ryujinx/src/Spv.Generator/` | Spv.Generator | MIT (`LICENSE`) | Notice | yes |
| `dm/third_party/ooz/` | ooz Oodle decoder | GPL-3.0-or-later **per file header only**; upstream has no licence file (`COPYING` added by Peanuts) | Source offer | yes ⚖ (licence evidence is the header only) |
| `dm/peanuts/coop/` | pokopia-native co-op | MIT (`LICENSE`); relay extension GPL-3.0 | Notice | yes |
| `dm/peanuts/third_party/mbedtls/` | Mbed TLS | Apache-2.0 OR GPL-2.0-or-later (`LICENSE`) | Notice (Apache-2.0 option) | yes (Apache-2.0 → GPL-3.0) |
| `dm/peanuts/third_party/bc_decoder/` | Skyline/SwiftShader BCn decoder | MPL-2.0 (SPDX headers) | Keep MPL files' source available; notice | yes (MPL-2.0 §3.3) |
| `dm/peanuts/third_party/astc/` | ASTC decoder (Eden / FasTC) | GPL-3.0-or-later, GPL-2.0-or-later, Apache-2.0 (SPDX headers per file) | Source offer + notice | yes |
| `dm/peanuts/third_party/ankerl/` | unordered_dense | MIT (SPDX) | Notice | yes |
| `dm/peanuts/third_party/nlohmann/` | nlohmann/json | MIT (SPDX) | Notice | yes |
| `dm/peanuts/third_party/stb/` | stb_image, stb_image_resize, stb_image_write | Public domain / MIT alternative (file headers) | None required | yes |
| `dm/third_party/stb_vorbis/` | stb_vorbis | MIT alternative A (`LICENSE`) | Notice | yes |
| `dm/third_party/zstd/`, `dm/third_party/zstd-zbic/` | Zstandard, ZBIC reader | BSD (3-clause) (`LICENSE`) | Notice | yes |
| `dm/third_party/dav1d/` | dav1d | BSD-2-Clause (`COPYING`) | Notice | yes |
| `dm/third_party/libvpx/` | libvpx | BSD-3-Clause (`LICENSE`) | Notice | yes |
| `dm/third_party/libadrenotools/`, `lib/linkernsbypass/` | libadrenotools | BSD-2-Clause (`LICENSE`) | Notice | yes |
| `dm/third_party/flip/` | NVIDIA FLIP | BSD-3-Clause (`LICENSE`) | Notice | yes |
| `dm/third_party/fidelityfx-fsr1/`, `fidelityfx-fsr3/` | AMD FidelityFX | MIT (`LICENSE.txt`) | Notice | yes |
| `dm/gfx/vk_android/gsr2/`, `sgsr/` | Qualcomm SGSR 1/2 | BSD-3-Clause (`LICENSE`, SPDX) | Notice in documentation | yes |
| `dm/third_party/vulkan-headers/` | Vulkan headers | Apache-2.0 (Khronos) | Notice | yes |
| `dm/gfx/tools/spirv_cross_bin/` | SPIRV-Cross (prebuilt binary, desktop tool) | Apache-2.0 + LicenseRef-KhronosFreeUse | Notice (not in the APK [A]) | yes |
| `dm/third_party/macnativegames/`, `mistel/` | MacNativeGames, Mistel format library | MIT (`LICENSE`) | Notice | yes |
| `dm/third_party/fonts/` | Noto Sans subset | SIL OFL 1.1 (`OFL.txt`) | Licence text with the font | yes (font is a separate work) |
| `dm/games/0100F3400332C000/LICENSE.xc2-recomp` | xc2-recomp data | MIT | Notice | yes |
| `dm/games/010015100B514000/FPS-LICENSE.txt`, `0100DCA0064A6000/DYNRES-LICENSE.txt`, `01007300020FA000/frame_step_helpers.tsv` | per-game mod data | MIT (per `android/NOTICE.md`) | Notice | yes |
| `dm/games/01006F8002326000/speedfix60/` | ACNH 60 FPS + SpeedFix data | **CC BY-NC 4.0** (`NOTICE.md`) | Attribution; **NonCommercial** | ⚖ **Conflict risk.** GPL-3.0 §10 forbids further restrictions on a combined work. Exclude from distributed APKs until reviewed |
| `assets/pack/python.zip` (built stage) | CPython, Capstone, python-lz4, LZ4 | PSF-2.0, BSD-3-Clause, BSD-3-Clause, BSD-2-Clause (per `android/NOTICE.md`) | Notice | yes |
| Run-time downloads (build kits, user-selected drivers, AmiiboAPI pictures) | — | not shipped in the APK | — | ⚖ kits: data published by upstream; do not re-host |

## Components Foundations A and B would add

| Component | From | Licence | Status |
|---|---|---|---|
| ZeroFG (`dm/peanuts/third_party/zerofg/`) | B | Apache-2.0 OR GPL-2.0-or-later (`LICENSE`, `LICENSE-GPL-2.0`) | Compatible (use the Apache-2.0 option); add a notice when ported |
| Skyline BC decoder second copy (`dm/gfx/vk_android/bc_decoder.*`) | A | MPL-2.0 | Not ported (duplicate; see OVERLAP_AUDIT.md) |
| malisx2 "Valhall Fix" prebuilt zip | A | MIT (malisx2) + Mesa; patch source not published | **Rejected** ⚖ |
| Crash breadcrumbs (`peanuts-native/dm/gfx/vk_android/vka_crumb.[ch]`) | B | GPL-3.0-or-later (B README "Credits & Licenses"); root `LICENSE` is the nxnative MIT notice, already in `peanuts-native/NOTICE` | **Integrated** 2026-12-16; root `NOTICE` and [BREADCRUMBS.md](BREADCRUMBS.md) |
| AHardwareBuffer guest-memory alias (`vka_fd_alias.h` and `VALKRYIE` hunks in `vka.h`, `vka_dev.c`, `vka_mem.c`, `vka_readiness.c`, `Readiness.java`) | A | GPL-3.0 (A README "Credits & License"); root `LICENSE` is the nxnative MIT notice, already in `peanuts-native/NOTICE` | **Integrated** 2026-12-16; root `NOTICE` and [AHB_ALIAS.md](AHB_ALIAS.md) |
| BC1–BC7 decode and BC→ASTC transcode (`vka_bc_decode.*`, `vka_bc_astc.cpp`, `bc_decode.comp`, `bc_to_astc.comp`, `*_spv.h`; `VALKRYIE` hunks in `vka_tex.c`, `vka.h`, `vka_dev.c`) | A | GPL-3.0 (A README); calls the base's Skyline decoder (MPL-2.0, unchanged); Valhall's second copy of that decoder not taken | **Integrated** 2026-12-16; root `NOTICE` and [BC_DECODE.md](BC_DECODE.md) |
| Mali shadow/staging buffers and BC path (`vka_bc_gpu.*`, `vka_bc_dec.*`, `vka_bc_alias.h`, `vka_astc_gpu.*`, `astc_ref_dec.*`, `bcn_spv/`, `astc_spv/`; merged hunks in `vka_mem.c`, `vka_tex.c`, `vka_draw.c`, `vka_exec.c` and others) | B | GPL-3.0-or-later (B README); new files carry MIT SPDX headers; `bcn_spv/*.comp`, `bitextract.h`: Hans-Kristian Arntzen, MIT (notice in each file); `astc_spv/astc_4x4.comp`: adapted from Lee Gao's bcn_layer, MIT; `astc_ref_dec.*`: BOTWRecompAndroid, MIT (header) | **Integrated** 2026-12-16, off by default; root `NOTICE` and [MALI_STAGING.md](MALI_STAGING.md) |
| A/B own code | A, B | No separate licence file; each repository's root `LICENSE` says MIT, its README/NOTICE says GPL | Ported code joins the GPL-3.0-or-later work; credit authors in commit trailers and the integration log |

## Base change to MaliPeanutGPT (2026-12-16)

Checked with `git diff --name-only peanuts-v0.2.2.1-1 malipeanutgpt-cp2-src-8f398251 -- 'dm/peanuts/third_party/*'` and the licence
files themselves:
- **Added: ZeroFG** (`dm/peanuts/third_party/zerofg/`, 80 files). Apache-2.0 OR GPL-2.0-or-later (`LICENSE`,
  `LICENSE-GPL-2.0`). Compatible: the GPL-2.0-or-later option is taken as GPL-3.0, and either option's notice ships with
  the source. Built by MaliPeanutGPT's `android/host/CMakeLists.txt` (`NX_ZEROFG`, default on).
- **Gone: Mbed TLS** (`dm/peanuts/third_party/mbedtls/`, Apache-2.0 OR GPL-2.0-or-later). It came with Peanuts' newer
  online play, which MaliPeanutGPT's base predates.
- **Root notice:** MaliPeanutGPT has no `NOTICE`. The nxnative, Swap2-Native and Anka Native MIT notice is in
  `peanuts-native/LICENSE`, and `peanuts-native/android/NOTICE.md` lists the APK's components.
- **Unchanged:** `lsfg/`, `memu/`, `dm/third_party/ryujinx/`, `bc_decoder/`, `astc/`, `ankerl/`, `nlohmann/`, `stb/`,
  `speedfix60/`, `ooz/`.
- **Removed with the old tree:** Valhall's AHB alias and BC decode (the rows above marked A). MaliPeanutGPT's staging,
  BC path (`bcn_spv/` MIT, Hans-Kristian Arntzen; `astc_spv/` MIT, from Lee Gao's bcn_layer) and breadcrumbs are now
  in the tree as MaliPeanutGPT ships them.

## Open legal-review items (⚖)

1. CC BY-NC 4.0 `speedfix60` data inside a GPL APK.
2. ooz: licence known from a file header only.
3. Peanuts build kits: data derived from analysing games, downloaded at run time.
4. Valhall's malisx2 binary: rejected, so it only matters if that decision is reopened.
5. Trademark-neutral app name and package id before any public release.
