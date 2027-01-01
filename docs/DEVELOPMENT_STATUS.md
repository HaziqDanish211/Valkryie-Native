# Development Status

Last updated: 2026-12-21 (0.2.0 released; README Phase 8 complete)

## Phase Summary

| Phase | Status | Evidence / notes |
|---|---|---|
| Phase 0 — Upstream Research | ✅ Complete | `docs/research/UPSTREAM_RESEARCH.md` |
| Phase 1 — Foundation Establishment | ✅ Complete (with recorded gaps below) | `docs/integration/FOUNDATIONS.md`, `docs/decisions/0001-foundation-and-integration-layer.md` |
| Phase 2 — Core Integration | ✅ Complete (with recorded gaps below) | Base: MaliPeanutGPT `5fda9d8b`, Community Preview 3.1 (first `8f398251`; [ADR 0003](decisions/0003-malipeanutgpt-base.md)); on-screen controller and overlay from Peanuts 0.2.2.1; FC 27 verified on the SM-A076B (user report); boundaries in [integration/BOUNDARIES.md](integration/BOUNDARIES.md), enforced by `tests/valkryie`; version in `VERSION` ([VERSIONING.md](VERSIONING.md)). Session record: [sessions/2026-12-16.md](sessions/2026-12-16.md) |
| Phase 3 — Application Development | ✅ Complete (2026-12-20, with recorded gaps below) | Peanuts Native's UI in the Valkryie brand (blue theme, logo, name in every place that means this app), the Mali notice that can be hidden, on MaliPeanutGPT CP3.1; the mockup UI was tried and withdrawn (user decision). See "Phase 3 close" |
| Phase 4 — Testing and Stabilization | 🟡 In progress | README roadmap Phase 4 (Graphics and Mali Compatibility) and Phase 5 done on the SM-A076B; README Phase 6 (Performance Monitoring and Safe Tuning) done on the SM-A076B: [PHASE6_PERFORMANCE_AUDIT.md](PHASE6_PERFORMANCE_AUDIT.md); [compatibility/SM-A076B.md](compatibility/SM-A076B.md). Testing beyond one phone and one game is open |
| Phase 5 — Release Preparation | Blocked | Requires a tested application |

## Phase 0 checklist

- [x] Candidates inspected at pinned commits (activity, releases, trees, builds)
- [x] Licence review with paths; ⚖ items flagged
- [x] Component reuse matrix, risks, roadmap
- [x] Recommendation presented to the user

## Phase 1 checklist

- [x] Architecture agreed with the user:
  - Foundation A = Valhall Native;
  - Foundation B = MaliPeanutGPT;
  - Valkryie Integration Layer built on the Peanuts Native code that both foundations share (ADR 0001).
- [x] Upstream revalidated: Peanuts `v0.2.2.1-1` is still the latest release (= `b208b0cc`).
- [x] Peanuts imported unchanged with full history (3,452 commits) as a git subtree under `peanuts-native/`. Commit `6b5a97f5` on `main`. Tree hash verified identical to upstream (`f7c71985…`).
- [x] Foundations A and B tracked as remotes `valhall` and `malipeanutgpt`, with pinned local tags (FOUNDATIONS.md).
- [x] Root `LICENSE` (GPL-3.0 text, identical to upstream) and `NOTICE` (provenance, preserved upstream notices, ⚖ items).
- [x] Provenance, method trade-offs, sync procedure and integration log: `docs/integration/FOUNDATIONS.md`.
- [x] Baseline tests run (results below).
- [x] Baseline APK built (results below).
- [x] Duplicate classes/resources/libraries/symbols audited: `docs/integration/OVERLAP_AUDIT.md`. No class, resource or symbol collisions between A and B. Duplicate Skyline BC decoder (keep the base copy). Option-name clash `DM_VK_MALI_KEEP_RTVIEW`. 44 files edited by both.
- [x] Per-component licence inventory: `docs/integration/THIRD_PARTY_LICENSES.md` (⚖ items still open).
- [x] On-device packer stage built on Linux with upstream's unchanged `peanuts/scripts/ondevice-stage.sh` (`ANDROID_NDK_HOME=~/android-sdk/ndk/28.2.13676358`, .NET SDK 10.0.403, ninja from SDK CMake 3.22.1; stage in `~/valkryie-build/ondevice/stage`, exit 0). APK rebuilt with the real packer: `./gradlew --no-daemon apk -PnxApp=peanuts -PnxAppId=valkryiebaseline -PnxLabel="Valkryie baseline" -PnxGames=01007EF00011E000 -PnxPackStage=~/valkryie-build/ondevice/stage` → **BUILD SUCCESSFUL in 7m 43s**, 38.5 MB, SHA-256 `217a4830…4984`, `apksigner verify` OK. It contains `libpython3.14.so`, `libnxpack.so`, `libdmsh_xlate.so`, `libSPIRV-Tools-shared.so`, `libunoodle.so`, `libzbicdec.so`, `assets/pack/python.zip` and `assets/pack/tools.zip`.
- [ ] Installation and launch on a real Mali device. No device available here.

## Phase 1 verification (2026-12-16)

**Environment set up (user space, outside the repository):**
- JDK 17 (`sdk install java 17.0.21.1+2-tem`; the system default JDK 25 was left unchanged).
- Android SDK at `~/android-sdk`:
  - cmdline-tools 9862592 (SHA-1 checked against Google's manifest);
  - `platforms;android-36`, `build-tools;35.0.0`, `ndk;28.2.13676358`, `cmake;3.22.1`.
  - Installing these accepted the Android SDK licences through `sdkmanager --licenses`.
- Python 3.14 venv with `.github/requirements/lint.txt` (in the scratchpad, not the repository).

**Results:**

| Check | Command (in `peanuts-native/`) | Result |
|---|---|---|
| Upstream test scripts | `for t in peanuts/tests/test_*.py; do python "$t"; done` (as in upstream CI) | JDK 25: 205/215 pass; 10 fail on JDK 25-only `javac -Xlint -Werror` warnings (`URL(String)` deprecation, dangling doc comments). **JDK 17: those 10 pass, so 215/215.** |
| Importer C tests | `cmake -S dm/peanuts/import -B <tmp> -DCMAKE_BUILD_TYPE=Release && cmake --build <tmp> && ctest --test-dir <tmp>` | **13/13 passed** |
| Profile checks | `sh peanuts/scripts/check-profiles.sh`, `check-runtime-profile.sh`, `check-runtime-version.sh` | **Pass** in a temporary worktree of `b208b0cc` (identical tree). **Broken in place**: they `cd` to the git top level (`ls: cannot access 'dm/games'`). Known incompatibility, see FOUNDATIONS.md. |
| APK build | `cd android/app && ./gradlew --no-daemon apk -PnxApp=peanuts -PnxAppId=valkryiebaseline -PnxLabel="Valkryie baseline" -PnxGames=01007EF00011E000 -PnxPackEngine=fake` (JAVA_HOME = JDK 17, ANDROID_HOME = ~/android-sdk) | **BUILD SUCCESSFUL in 9m 17s.** `build/outputs/apk/release/nxnative-release.apk`, 16.6 MB, SHA-256 `db3d8443…47cf`. Package `dev.nxnative.android.valkryiebaseline`, targetSdk 35. `apksigner`: verifies with the v2 scheme (Android Debug key). Contains `libnxhost.so`, `libnxlaunch.so`, `libnximport.so`, `libnxadreno.so`, hook and mod libraries. |

**Not verified:**
- Installation and launch on a device.
- Any game.
- A multi-game APK.
- A release-signed build.

## Phase 2 — Core Integration (in progress)

Scope set by the user for the first step: the MaliPeanutGPT crash breadcrumb integration only. Phase 2 is **not complete**.

- [x] Phase 1 APK with the real packer finished and verified first (`9047a00a`).
- [x] Crash breadcrumbs `vka_crumb` ported from MaliPeanutGPT `8ee1d468` (Lydang). Mechanism and required wiring only: `vka_crumb.c`/`.h`, `crash.c` hook (+4), `vka_dev.c` init (+2), `vka_ctl.c` restart list, one row each in `env_switches.tsv` and `advanced_settings.tsv`. Switch `DM_VK_BREADCRUMB`, default off. Details, exclusions and safety review: `docs/integration/BREADCRUMBS.md`.
- [x] Left out as scoped: the game-specific shader capture (`vka_shader.c:562`, key `0x206f0c6f284f21e1`), the tag hooks in `vka_pso.c`/`vka_shader.c`, the `MAX_FAULT_HOOK` change and the rest of the source commit.
- [x] Local hardening: run-once guard in `vka_crumb_init()` (a second call would recurse forever; proven by the test), `_GNU_SOURCE` guard.
- [x] New host test `dm/tools/tests/test_vka_crumb.py` (ASan + UBSan): 3/3 OK.
- [x] Upstream tests: `peanuts/tests` 1925 OK (13 skipped). `dm/tools/tests` with the change vs. a clean worktree of HEAD (`pr_checks.sh` step 1 by hand): 2127 vs. 2124 tests, the same 7 failing on both sides, **no new failure**. The 7 are upstream's own (`test_nsp`, `test_pack_android_package_stamp`, `test_vk_frame_rate_vote`, `test_android_frame_rate_games`, `test_vk_vertex_default`, and the Advanced-row gap for `DM_VK_GAR_MEMO`/`DM_VK_UBM_HASH` in `test_advanced_settings`/`test_android_advanced`).
- [x] `env_switches.py --check` exit 0.
- [x] APK with the real packer rebuilt: BUILD SUCCESSFUL, 38.5 MB, SHA-256 `9c89e19d…0d10`, `apksigner` OK. `libnxhost.so` holds `vka_crumb_init`, `vka_crumb_dump`, `crash_set_vk_dump` and the wrappers, each once; its exported symbols are unchanged from the Phase 1 baseline (96 → 96).
- [ ] **Device verification** (blocker: no Android device here): switch off = no change; `DM_VK_BREADCRUMB=1` = log line; a reproduced native crash carries the `[dm] [vk-crumb]` block.
- [x] Committed and pushed: `155d4b6b`.
- [x] `applicationId` → `dev.valkryie.android` (user decision, [ADR 0002](decisions/0002-application-id.md)). `pack_worker.c` now finds this app's `:game` process by uid, not by the old package name, so the thermal yield keeps working. `log_digest.py` also recognises the new ID. New test `test_pack_worker_game.py`: OK, and the old code fails it under the new ID. APK rebuilt: BUILD SUCCESSFUL, package `dev.valkryie.android.valkryiebaseline`, 38.5 MB, SHA-256 `4fe98ad9…43cc2`, `apksigner` OK; every `${applicationId}` permission, provider and alias carries the new ID. Tool tests: 2128 (one new), the same 7 upstream failures, none new.
- [x] All-games APK built for device testing: `./gradlew --no-daemon apk -PnxApp=peanuts -PnxAppId=valkryie -PnxLabel="Valkryie Native" -PnxPackStage=<stage>` (no `-PnxGames`: every game `gradle.properties` lists for Android). BUILD SUCCESSFUL, package `dev.valkryie.android.valkryie`, label "Valkryie Native", 131.6 MB, SHA-256 `bce57df6…41a2`, `apksigner` OK (debug key). 198 runtime profiles in `assets/profiles` and 198 game profiles in `assets/pack/tools.zip`, EA SPORTS FC 27 (`0100C49025D3E000`) among them. Bundled kits (`-PnxKits` default); nothing is downloaded. Not run on a device yet.

### First device install and the guest-memory finding (2026-12-16)

- [x] All-games APK installed on the user's test phone at their request (adb). Phone: Samsung SM-A076B, MediaTek Dimensity 6300, Mali-G57 MC2, Arm driver r56p0, Android 17 (SDK 37). Install: Success. The app launches without a crash and shows the `prod.keys` picker. Keys and games are the user's own and were not touched.
- [x] The user's readiness report: `[FAIL] Placed memory maps` for every game. Cause: the stock Mali driver has no `VK_EXT_map_memory_placed`, and its `OPAQUE_FD` export fails (-8), so the Peanuts base has no way to put guest memory at guest addresses. The user saw the same black screen with MaliPeanutGPT on this phone.
- [x] The phone's own older logs were checked. Valhall Native v2.1.0 on the **system driver**: "AHardwareBuffer guest memory alias: on", 15–41 placed segments, frames drawn, no crash in three sessions. Peanuts never ran on the system driver there. MaliPeanutGPT's readiness file fails the same row.
- [x] Foundation A's AHardwareBuffer guest-memory alias ported (user approved). AHB path only; fault guard armed as a local fix. Switches `DM_VK_AHB_ALIAS` / `DM_VK_AHB_SLAB`, default on, used only where placed maps and the exported alias both fail. Details, exclusions and provenance: [AHB_ALIAS.md](integration/AHB_ALIAS.md).
- [x] Host checks:
  - all-games APK BUILD SUCCESSFUL, no new warning in the changed files, exports 96 → 96;
  - `env_switches.py --check` exit 0;
  - `ReadinessJvmTest` gains three cases; they pass, and they fail against the old `Readiness.java`;
  - `peanuts/tests` 1925 OK (13 skipped). `dm/tools/tests` against a clean HEAD worktree: 2128 tests on both sides; the working tree has the same 7 upstream failures as before. The comparison flagged `test_pack_android_package_stamp`, but it is flaky on both trees: run 5 times each, it failed 4 of 5 at HEAD and 4 of 5 with the change.
- [x] **Device check of the AHB alias.** SM-A076B, system driver Arm r56p0. EA SPORTS FC 27, 1.8d.f570, build ID `464512B3…`.
  - Readiness: `PASS`. "Placed memory maps" passes through the alias: `memory.ahbAlias=1`, `memory.ahbGpuCoherent=1`.
  - Game log: `AHardwareBuffer guest memory alias: on`; 9 slabs of 64 MiB.
  - The game reaches its menus. Average 19.9 fps over 208 s (30 fps cap); no crash; stopped by the user.
- [ ] **FC 27 in-match graphics** (dark screen, players missing). The log shows 10 NVN formats with no Vulkan format: VkFormat 133–145 (BC1–BC7). Mali has no BCn. Also one virtual-pool aliasing gap, still open.
- [x] BC decode compared (A vs B) and **A's ported**; details in [BC_DECODE.md](integration/BC_DECODE.md).
  - Why A: it is self-contained, reuses the base's Skyline decoder, and the user's Valhall logs on this phone show FC 27 with no missing BC format. B's decode is entangled with its `mali_staging` rework.
  - Left out: AFBC, RT-view keeping and the hang notes. The `DM_VK_ASTC_UNORM8` default is narrowed to transcoded BC textures, so ASTC games keep their look.
- [x] Host checks:
  - APK builds; no new warning; one `bcn::Decode*` copy; exports 96 → 96.
  - `env_switches --check` exit 0.
  - New `test_vka_bc_decode` (ASan+UBSan):
    - BC decode is byte-exact for all 11 formats, whole and banded; a deliberately broken band offset fails the test.
    - BC1 4-colour → ASTC is within 2/255.
    - Measured, not asserted: BC1 3-colour, BC2, BC3 and BC7 transcodes are approximate on random blocks (`DM_VK_BC_ASTC=0` decodes them exactly).
  - Full suites: `peanuts/tests` 1925 OK. `dm/tools/tests` against the pre-BC HEAD showed **3 new failures**, fixed in the follow-up commit:
    - `test_vka_write_region` and `test_vka_upload_batch` compile extracts of `vka_tex.c`; their stubs gained the BC fields and decoder stubs.
    - `test_auto_defaults`: the `DM_VK_ASTC_UNORM8` default no longer reads the driver; it covers transcoded BC on any driver.
    - After the fix those three tests, `test_env_switches` and `test_vka_bc_decode` pass.
- [x] First device run of the BC decode with the ASTC transcode (FC 27, system driver).
  - The BC log line is present, the "has no Vulkan format" lines are gone, and there was no crash in 141 s at 13.9 fps.
  - The user saw **pink texels** in the match.
- [x] `DM_VK_BC_ASTC` now defaults to 0: exact RGBA8 decode for BC1/2/3/7; `=1` gives Valhall's transcode. APK builds; tests pass.
- [x] Device check of the RGBA8 default: the pink is gone (147 s, 11.0 fps; the ASTC run was 13.9 fps). Player textures were striped.
- [x] **Stripes fixed:** ported Valhall's BC hunks of `vka_draw.c` (render targets) and `vka_exec.c` (buffer/texture copies), which the first port missed.
  - Device: no more stripes (140 s, 12.5 fps, no crash).
  - Host: APK builds; `dm/tools/tests` against the previous HEAD shows no new failure (7 = 7 upstream).
- [ ] FC 27 remaining glitches (not BC). A/B through `env.txt`:
  - Without the AHB alias (`DM_VK_AHB_ALIAS=0`) the screen is black: the GPU cannot see guest memory, so the alias is required on this phone.
  - With MaliPeanutGPT's Mali defaults for FC 27 (`DM_VK_TBUF_GW=0`, `DM_VK_CLASSIC_RP=1`), the **hands appear** (188 s, 11.4 fps, no crash). Which of the two does it is not bisected yet; neither is a default yet.
  - Player textures show **rainbow colours**: cause unknown; a screenshot is next.
  - **Missing forearms:** new opt-in switch `DM_VK_MALI_ROBUST_ACCESS=1`, from MaliPeanutGPT (`vka_dev.c mali_robust`). On Arm's proprietary driver it turns on `robustBufferAccess` where offered; other drivers are unchanged. MaliPeanutGPT turns it on by default there and draws the forearms. Off by default here until a device A/B shows the effect.
    - Host: `test_env_switches`, `test_advanced_settings`, `test_android_advanced` and `test_auto_defaults` give the same 3 problems as a clean HEAD worktree: the upstream `DM_VK_GAR_MEMO`/`DM_VK_UBM_HASH` row gap, and javac `-Werror` on a `dangling-doc-comments` lint in `AdvancedTable.java`. No new failure.
    - Device run 1 (2026-12-16 14:13, with `TBUF_GW=0`/`CLASSIC_RP=1`): log has `robustBufferAccess on`, no crash, 157 s. **Black screen in the match**, 4.7 fps at the end.
      - Cause per the log: the driver's cached pipelines no longer match with the feature on. That run had 161 pipeline-cache misses (the run before had 3) and 127 s of pipeline creation. 1107 draws were skipped while they compiled in the background (the run before skipped 4).
      - Inconclusive for the forearms. Run 2, with a warm cache (351 pipelines saved), is next.
    - Device run 2 (14:18, same `env.txt`): the match draws. The user's screenshots show players' arms drawn, but speckled. Jersey textures (and the skin of the arms) show **rainbow block noise**: pink, green, yellow. Shorts and boots are clean. FPS 4–7.5.
      - Still 141 pipeline-cache misses and 887 draws skipped waiting. The first run's compiles were not all done.
  - Rainbow kit textures, what the log rules out: there are no `bc alias sync` and no `block-compressed render target` lines. So neither the GPU-encoded BC render-target path (`bcrt_attach`) nor the alias sync (`bc_sync_flush_locked`) ran. Whether the noisy textures are BC at all is unknown.
    - Run 3 adds `DM_VK_BC_DECODE=0` (BC textures unbound). If the jerseys go blank rather than rainbow, the noisy textures are CPU-decoded BC.
    - User report, on this phone: Valhall Native (whose CPU BC decode was ported here) draws FC 27 with jerseys, arms and crowd glitched. MaliPeanutGPT draws it complete, with no visual glitches.
    - MaliPeanutGPT's documented FC 27 profile (`GAME_COMPATIBILITY.md` at `8f398251`): `BCn=GPU`, `Alias=ON`, `ASTC=ON`, `Classic RP=ON`, `TBUF_GW=OFF`. That is, its own BC path:
      - `DM_VK_MALI_BC_DECODE` (GPU decode, `vka_bc_gpu.c`);
      - `DM_VK_MALI_BC_ALIAS` (ordered alias sync that also covers draws reading the memory pool, and `bc_alias_match` on the NVN block size of a decoded image);
      - GPU ASTC 4x4 output.
    - None of that is ported; `BC_DECODE.md` chose Valhall's decode (A) because B's is entangled with `mali_staging`. Porting B's BC path would replace that component: it needs the user's approval.
    - The user approved porting B's BC path (2026-12-16) and skipped run 3.
    - MaliPeanutGPT's own FC 27 log on this phone (`dev.nxnative.peanutmali.m9b4.test`, build `MaliPeanutGPT-0.22.0-community-preview.2-dev`, 13:10) changes the picture:
      - It runs **without the AHB alias**: `no placed maps or exported guest memory alias: running with shadow/staging buffers (DM_VK_MALI_STAGING=1)`. Valhall Native and Valkryie both use the AHB alias, and both glitch.
      - `[mali-diag] effective: bc_eff=1 alias_eff=1 tex_eff=1 astc_active=1 classic_rp=1`, and `DM_VK_MALI_ROBUST_ACCESS=1`, `TBUF_GW=0`, `IMG_PSI=1`, `READBACK_OPT/UPLOAD_OPT/ARCH_OPT=1`.
      - One BC format was logged: `0x48` (BC3 sRGB).
      - So the likelier root cause is the guest-memory model (AHB alias vs B's staging), not the BC decoder alone. B's BC path is built on `mali_staging`: about 99 references in 10 files, plus about 120 BC references.
      - The `dev.nxnative.android.mali` install is Valhall Native 2.1.0, not MaliPeanutGPT.
  - Crowd flicker: set aside by the user.
- [x] **MaliPeanutGPT's shadow/staging guest-memory model and BC path ported, opt-in** (`DM_VK_MALI_STAGING`, restart, default off; user approval 2026-12-16). Details: `docs/integration/MALI_STAGING.md`.
  - Method: one 3-way merge per file (base Peanuts `663e598b`, ours `166618180`, theirs MaliPeanutGPT `8f398251`). Staging code taken and gated on `V.mali_staging`; general behaviour kept ours; every clean-merged hunk reviewed against `main`, and those reaching the default path gated or reverted. Left out: ClipDistance emulation, narrow outputs, self-tests, the depth-plane/colour-draw copies, the `V.drv` probe.
  - Build: `./gradlew --no-daemon apk -PnxApp=peanuts -PnxAppId=valkryie -PnxLabel="Valkryie Native" -PnxPackStage=<stage>`: BUILD SUCCESSFUL, links with `--no-undefined`. No new compiler warning in the changed files (the remaining ones are on lines `main` already has).
  - Host: `test_env_switches` OK, `test_advanced_settings` OK (the `DM_VK_GAR_MEMO`/`DM_VK_UBM_HASH` row gap is closed by the table regeneration), `test_auto_defaults` OK, `test_android_advanced` still the 2 javac `-Werror` errors `main` has. `env_switches.py --check` and `advanced_switches.py --check` exit 0; 47 new switch rows.
  - Not verified: that the default path is bit-for-bit unchanged on a device (review only), and whether staging fixes FC 27's jerseys and arms. Device test: `env.txt` with `DM_VK_MALI_STAGING=1`, `DM_VK_MALI_BC_DECODE=1`, `DM_VK_MALI_BC_ALIAS=1`, `DM_VK_MALI_TEX_OUTPUT=1`.
- [x] **Device run 4, staging** (2026-12-16 16:13, SM-A076B, system driver Arm r56p0, FC 27 build `464512B3…`). `env.txt`: the four staging switches with `DM_VK_BC_ASTC=0`, `TBUF_GW=0`, `CLASSIC_RP=1`, `MALI_ROBUST_ACCESS=1`. APK rebuilt from `6d7f345d` first (the installed one predated the staging commit).
  - Log: "Mali shadow/staging buffer mode enabled", shadow buffers mapped, "M9B-2 bc-decode: mode=1 (GPU)", BC3 sRGB (`0x48`) mapped to RGBA8. No crash; stopped by the user at 330 s; 4–7.5 fps.
  - Screenshots: crowd and pitch right, **every player's shirt black** (heads, socks and boots drawn).
  - The log's "[RED] … the GPU sees no memory pool" line is a message the merge did not take (MaliPeanutGPT says "running with shadow/staging buffers" there); not a behaviour difference.
- [x] **`DM_VK_RT_NARROW` ported** from MaliPeanutGPT (`b55357da`, Lydang): integer pixel outputs wrapped to 8/16-bit integer targets, which Arm's driver saturates. Default on only with `DM_VK_MALI_STAGING`. Details: [MALI_STAGING.md](integration/MALI_STAGING.md#narrow-integer-render-target-outputs-dm_vk_rt_narrow).
  - Host: new `test_vka_fout_narrow` 7/7 OK (ASan + UBSan, `spirv-val` from the NDK); with the 8-bit mask changed to `0x1ff` it fails 3 tests. `env_switches.py --check` and `advanced_switches.py --check` exit 0. `dm/tools/tests` against a clean HEAD worktree: 2136 vs 2129 tests, the same 7 failures on both sides, none new.
  - APK: BUILD SUCCESSFUL, 132.0 MB, SHA-256 `df8b12f0…8605`, `apksigner` OK; installed on the phone.
- [x] **Device run 5, staging + `DM_VK_RT_NARROW=1`** (16:35). Log: wrapping enabled but **no pixel shader wrapped**, so FC 27 draws into no 8/16-bit integer target and the switch changed nothing. No pipeline compiled in the background (0 queued, 0 draws skipped waiting), so the black is not from skipped draws. Up to 28 fps in menus, 1–14 fps in the match; stopped by the user.
  - Screenshots: Man Utd's red home kit drawn in the match; Liverpool's players black; both player models black on the Select Kits screen; main menu background black.
- [x] Earlier screenshots re-read. Run 13:42 (AHB alias, Valhall BC decode, `BC_ASTC=0`, `TBUF_GW=0`, `CLASSIC_RP=1`, **no** `ROBUST_ACCESS`) shows both kits right, in the match (13:47:39, 13:47:42) and in a cutscene (13:47:50). The rainbow kits appeared in the 14:13 and 14:18 runs, after `DM_VK_MALI_ROBUST_ACCESS=1` was added. The main menu background was already black at 14:14 (AHB alias), so it is not from staging; cause unknown.
- [x] **Device run 6** (16:41): `env.txt` back to the 13:42 setup (AHB alias, Valhall BC decode, no staging, no robust access). Select Kits screenshot (16:42:24): kits coloured but striped green/yellow, **both player models without arms**, one model's legs broken. The user reports arms and legs missing in the match and crowd flicker. So the 13:42 result did not hold up.

### Base replaced by MaliPeanutGPT (ADR 0003, 2026-12-16)

- [x] User decision: "focus on MaliPeanutGPT's graphics, remove Valhall Native's"; of the two ways offered, MaliPeanutGPT's whole tree. Reasons and consequences: [ADR 0003](decisions/0003-malipeanutgpt-base.md).
- [x] Tried first in a scratch worktree: only `dm/gfx/vk_android` from MaliPeanutGPT on Peanuts 0.2.2.1. It does not build: 8 failing objects (`DM_GAME_*` profile keys, `mtl_*` functions, `vka_spanix.h`, the companion readback API), before linking.
- [x] `e0d6455d`: `peanuts-native/` = MaliPeanutGPT `8f398251`, byte-identical (`git rev-parse HEAD:peanuts-native` = `8f398251^{tree}`); its history merged as second parent.
- [x] `0a5202dd`: application ID re-applied. `build.gradle` keeps MaliPeanutGPT's `nxFullPackageId`; the default prefix is `dev.valkryie.android` and the label "Valkryie Native"; `pack_worker.c` and `log_digest.py` as in ADR 0002. `test_pack_worker_game` OK.
- [x] On-device packer stage rebuilt from this tree in a new work dir (`zsh peanuts/scripts/ondevice-stage.sh <work dir> tools`, then `zbic`; the copied CPython stage kept). The Gradle check `nxPackUnoodleCheck` refuses a `libunoodle.so` from another tree.
- [x] APK: `./gradlew --no-daemon apk -PnxApp=peanuts -PnxAppId=valkryie -PnxLabel="Valkryie Native" -PnxPackStage=<new stage>` → BUILD SUCCESSFUL in 4m 16s. 131.0 MB, SHA-256 `2c06a693…3378`, `apksigner` OK, same debug signer as before (`b1f35a41…`). Package `dev.valkryie.android.valkryie`, label "Valkryie Native". Installed over the old build; `env.txt` moved aside (`env.txt.run6.bak`), so MaliPeanutGPT's launcher defaults apply.
- [x] First run on the new base (17:07, FC 27). Log:
  - `NX_BUILD_TAG=MaliPeanutGPT-0.1.11-dev`, `DM_BUILD_COMMIT=0a5202dda9ea`;
  - "Mali shadow/staging buffer mode enabled (default for ARM Mali)", robust access on, narrow outputs on;
  - `[mali-diag] effective: bc_eff=1 alias_eff=1 tex_eff=1 astc_active=1 classic_rp=1`. The same as MaliPeanutGPT's own log on this phone, except `upload_opt=0 arch_opt=0` (MaliPeanutGPT's app had 1, from its launcher settings);
  - no crash; stopped by the user at 163 s; 8.8–26.3 fps.
- [x] **Visual check on the new base:** the user played FC 27 on it and reports no problem and no visual glitch: kits, players, crowd and menus all right (user report, 2026-12-16; no screenshots attached). This is the first Valkryie build that draws FC 27 completely on this phone.
- [x] Host tests on the new base: `dm/tools/tests` (venv with `.github/requirements/lint.txt`, JDK 17) on a pristine MaliPeanutGPT worktree (`e0d6455d`): 1951 tests, 108 failing. With the application ID (`0a5202dd`): 1952 tests (plus `test_pack_worker_game`), **the same 108**, none new. The 108 are MaliPeanutGPT's own (Mac/iOS packer tests, docs gallery, switch tables, settings pages and others).


### UI from Peanuts Native 0.2.2.1 on the MaliPeanutGPT base (2026-12-16)

The user asked for the newer Peanuts look of the on-screen controller and the in-game stats overlay, without touching MaliPeanutGPT's graphics. Ported from Peanuts
Native 0.2.2.1 (`b208b0cc`, kept in this repository's history at `b67b29e5`); the graphics, the core and the in-game menu stay MaliPeanutGPT's.

- [x] On-screen controller: `dev.peanuts.touch` (layouts, presets, skins and `.pnc` import/export, colours, auto-hide), `TouchControls`, `TouchPage`, `TouchColors`,
  `TouchSkins`, `TouchEditor`, `ControlsPainter`, `StickFloat`, `EditorBackdrop`, `Skins`, `dev.peanuts.ui.Sheet`; the four activities in the manifest; Settings ›
  Controls › "On-screen controller" opens `TouchPage` (MaliPeanutGPT's mode dialog and "Show / hide button" row are replaced by it).
- [x] Touch feel in the host: `input_map.c/.h` from 0.2.2.1 (only additions to MaliPeanutGPT's API), `nxhost_input_touch2` and `nxhost_touch_tune` in
  `input_android.c`, their JNI (`jni_android.c`, `nxlaunch.c`, `Native.java`). The per-controller setup and join-screen changes of 0.2.2.1 are not taken.
- [x] Stats overlay: `dev.peanuts.overlay` (Hud table and pill, `RowSpan`, icons) with MaliPeanutGPT's power and Mali rows carried over (`Hud.powerInfo`:
  average and peak watts, Wh and mJ per frame, Mali backend, resolution scale, CPU affinity). MaliPeanutGPT's `Overlay.java` and `PowerMonitor` are kept.
  Its "Compact (Watt)" preset is not carried over.
- Not taken: the in-game menu's Peanuts / Players / online tabs (they need the Nextendo online account service), `Toasts` and the Glass theme parts (three
  `Toasts` calls became `android.widget.Toast`), `Bridge.graphSolid` (MaliPeanutGPT's host has no such call).
- Verification:
  - APK `BUILD SUCCESSFUL`; `libnxhost.so` and `libnxlaunch.so` export the new touch symbols.
  - `dm/host/tests` `t_android_input` (0.2.2.1's version, +192 lines of touch tests) ok.
  - On the SM-A076B: FC 27 runs and draws its title screen with the new controls and the new overlay (FPS graph, 1% low, frame and GPU times, power with
    MaliPeanutGPT's average, energy and Mali rows, battery, game and phone RAM). The game log has `input: on-screen controls feel: two buttons at once 50 %,
    D-pad diagonals 80 %, D-pad slide on, finger point, contact size 100 %`, so the launcher's feel reaches the host.
  - The On-screen controller settings page, its editor, colours and skins: the user checked them on the phone and confirms everything works (user report, 2026-12-16).
  - Host tests against a clean HEAD worktree (same venv): the first run showed 5 new failures (settings table rows for "On-screen controller", a " · " in
    Hud strings, and MaliPeanutGPT's HUD tests written for its old Hud). Fixed: `SettingsSections`/`SettingsHelp`/`SettingsSectionsJvmTest` for the new
    row, commas in the Hud rows, `test_android_hud.py` updated (source list, `PILL_FULL`) and 0.2.2.1's `FrameStatsJvmTest.java`. Final run: `peanuts/tests`
    1401 and `dm/tools/tests` 1952 tests, no failure that the clean HEAD does not have (the remaining ones are MaliPeanutGPT's own). That run had JDK 17 on
    PATH, so some JVM tests that fail without it passed; that is the environment, not this change.
  - The user played on this build and reports no problem (user report, 2026-12-16).

### Baseline on the SM-A076B (FC 27, 2026-12-16)

From every FC 27 log on the phone (the user chose not to run a controlled A/B). `[vk] fps:` lines, one about every 10 s, mixed scenes (menus, loading,
cutscenes, match):

| Build | Mali backend | Samples | Median | p10 | p90 | ≥ 28 fps |
|---|---|---|---|---|---|---|
| Valkryie Native on MaliPeanutGPT (`Valkryie-Native-0.1.11-dev`, 6 runs) | Auto (`upload_opt=0 arch_opt=0`) | 41 | 13.1 | 7.6 | 28.6 | 12 % |
| MaliPeanutGPT's own APK (`0.22.0-community-preview.2`, 1 run) | Performance (`upload_opt=1 arch_opt=1`) | 9 | 7.7 | 0.8 | 22.9 | 0 % |

- Not a controlled comparison: different scenes and lengths, and 9 MaliPeanutGPT samples. It shows no loss against MaliPeanutGPT, not a gain.
- The game caps itself at 30 fps; the phone reaches it only in light scenes.
- Valkryie with the Performance backend is untested on FC 27; Auto stays the default, and it is the setting the user confirmed draws without glitches.
- Configuration persistence: the game folder setting and the FC 27 library entry survived `am force-stop` and several `adb install -r` upgrades during the
  session (adb screenshots of Settings and the launcher).
- Known issues:
  - frame rate well under the 30 fps cap in heavy scenes;
  - MaliPeanutGPT's `[RED] gfx: mtl_* not yet on Android` stubs and the "aliasing physical pool pages" line in every log (upstream's own);
  - the "Experimental Mali Support" dialog at each start;
  - only FC 27 tested.

#### FC 27 on the FristOneRR PanVK driver (user run, 2026-12-19)

Read from the phone over adb (no screen use): log `0100C49025D3E000-20261219-190724.log` and its power CSV.
- The user installed the custom driver "FristOneRR v4.0.1 (Mesa 27.0.0)" (`libvulkan_panfrost.so`, panvk, driver ID 20, non-conformant) in the launcher and ran FC 27 with it for about 173 s. The run ended "stopped by the user"; no Vulkan error or crash line in the log.
- `[vk] fps:` lines: 11 samples, median 10.6, p10 5.2, p90 16.5, against median 13.1 on the system driver (table above). Power CSV, 1 s samples: median 11.8 fps. Many `[longframe]` frames of 100–400 ms with the GPU busy.
- One short run, scenes not matched: it does not show the driver is slower, but it shows no gain. The system driver stays the default, as the project rules say.
- The same data shows the library works after the 12-16 data clear: `game_dir` and `update_dir` are set again, and FC 27 is in the library and was launched from it.

### Phase 2 closing items (2026-12-16)

- [x] Regression checks: `tests/valkryie/test_regressions.py`, 13 tests, run by `scripts/valkryie_checks.sh` with the theme checks and `t_android_input`.
  - What they check:
    - `dm/gfx` is MaliPeanutGPT's tree (`git rev-parse` of both);
    - every file that differs from MaliPeanutGPT is listed in `docs/integration/local_changes.tsv` (79 files);
    - application ID, label and version;
    - icons, names and the blue theme;
    - the touch path from Java to `input_map.c`;
    - the overlay's MaliPeanutGPT rows;
    - Valhall's removed components.
  - Mutation-checked, and each mutation failed the matching test: a night colour reverted, the `touchTune` JNI registration removed, and a committed edit
    in `dm/gfx`.
- [x] Version: `VERSION` 0.1.0 → `versionName` 0.1.0, `versionCode` 100000, build name `Valkryie-Native-0.1.0-dev`.
  - Checked in the APK with `aapt2` and the dex strings.
  - Installed over the earlier build on the SM-A076B (`dumpsys package`: versionCode 100000), with its data kept.
- [x] Boundaries and interfaces: `docs/integration/BOUNDARIES.md`. Dependencies, upstream pins and update steps: `docs/VERSIONING.md`.

## Phase 3 — Application Development (complete)

### Phase 3 close (2026-12-20)

User request: "siapkan phase 3". What Phase 3 delivers, now that the user has kept Peanuts Native's UI (the mockup UI was withdrawn on 12-16):
- **Experimental Mali Support notice:** it stopped every start. It now has a "Don't show this again" box that works, keyed per game on the GPU, the driver (name, ID and version) and the missing items, so it comes back when any of them changes. Upstream's own box for warnings-only notices stores a key that nothing reads; that one is left as it is. Settings › Readiness check still shows the details.
- **About:** the "Peanuts cracked" tile and its animated peanut are now "Points" with the Valkryie logo, on About and on the second display's About page. The count and its rules (`CrackedCount`) are unchanged. The Settings card line says "Points:", and the About row says "credits, licenses and points".
- **Rebrand of strings that mean this app** (31 Java files), to "Valkryie Native" or "the app":
  - setup, update and changelog, the install permission prompts, "This is not Valkryie Native";
  - build logs, the details clipboard label, the second display's title;
  - cheats, mods, amiibo and layout messages.
- **Kept, because they name Peanuts Native as an outside thing:**
  - build and mod kits "from Peanuts Native's releases on GitHub" (that is where they are);
  - Peanuts Local rooms, which interoperate with Peanuts on other devices;
  - the credits and licences;
  - About's "built on MaliPeanutGPT (the ARM Mali GPU fork of Peanuts Native / Banana Native)";
  - code identifiers, log tags, `FrontendEntry.MARK`.
- **Tests:**
  - `tests/valkryie` has 2 new checks: no "Peanuts Native" name for this app in setup, update and About, no cracked peanut, and the Mali notice's key.
  - 4 upstream pins follow the new strings: `test_setup_steps`, `test_amiibo`, `test_bottom_screen_peanuts`, and `CheatLoaderJvmTest` (`test_cheat_loader`).
  - `peanuts/tests` per file, against the CP3.1 run: no new failure (69 before, 69 after, after the `CheatLoaderJvmTest` pin was updated).
- **Not done in Phase 3:**
  - the Drivers, Settings and About mockups (no longer wanted with the mockup UI withdrawn);
  - the Phase 4+ roadmap items (graphics detection, compatibility states and the rest).


### Main UI, step 1: Home dashboard and landscape launcher (2026-12-16)

- [x] Home dashboard card (`ValkryieDashboard`, decisions in `ValkryieStatus`), under the header, above the library. From the user's mockup, with its
  corrections:
  - **Status.** It never claims more than its three checks:
    - "Keys needed" when `prod.keys` is missing;
    - "GPU not checked yet" before the first readiness check (GLES stand-ins do not count);
    - "Low on space" under 4 GB free;
    - else "Ready to play" with the free space.
  - **Facts:**
    - GPU: the readiness check's `gpu.name`, else GLES's renderer, else "Not known yet";
    - Android: release and SDK;
    - Driver: the custom driver's label, else "System" with `driver.info` or the Vulkan version.
- [x] The launcher follows Settings › Screen rotation, as games do:
  - Landscape, the existing default: `sensorLandscape` on a phone;
  - Automatic, a large screen or another display: no request.

  `SettingsHelp` says the setting covers the app.
- Verification:
  - `tests/valkryie`: 15 tests OK, including a JVM test of every status case, and a check that the card never says "smooth".
  - APK `BUILD SUCCESSFUL`, installed on the SM-A076B while the app was closed.
  - On-phone look: for the user to check.

### Main UI, step 2: the mockup's look (2026-12-16)

The user wanted the screens close to the mockup, not a card on the old Home. Done:
- **Palette:** the mockup's navy, sampled from the image (bg `#061537`, card `#0B2152`, buttons `#1766FC`, text `#F2F6FF` / `#94A8D6`, green `#30CF96`).
  - Applied day and night alike, and in Classic's copies.
  - `MainActivity` asks Android for the app's dark mode (`UiModeManager.setApplicationNightMode`), so system widgets match.
  - The system-bar icons are light.
- **Background:** Classic draws a still navy gradient, a blue glow, two light streaks and the logo's V large and faint, in place of the drifting peanuts. It does not animate.
- **Navigation rail** (`ValkryieRail`), on every launcher page:
  - the logo, then Home, Library, Settings and About;
  - labels beside the icons at 720 dp or more, icons only below that;
  - Library and About open Settings' own sections, so nothing is duplicated.
- **Home hero:** "Valkryie" with "Native" in blue, the tagline "Powering Mali. Natively.", and a version pill from `Prefs.buildId()`. The status card has a round mark, and the GPU / Android / Driver tiles carry their icons on the left.
- **Verification:**
  - `scripts/valkryie_checks.sh`: all OK (15 + 27 tests, theme contrast included, `t_android_input`).
  - `peanuts/tests`: one new failure (a Peanuts test allows two `SettingsPage` hooks in `MainActivity`), fixed by moving the calls into `ValkryieRail`.
  - `dm/tools/tests`: failures identical to the clean HEAD (32 failures, 82 errors).
  - APK `BUILD SUCCESSFUL`, installed while the app was closed.
  - On-phone look: for the user to check.
- Next: the game page (cover, Play, the Graphics / Mods / Saves / Options tiles), then Builds, About and Advanced as in the mockup.

### Main UI reverted to the Peanuts Native UI in blue (2026-12-16)

After trying the mockup UI on the phone, the user rejected it and asked for the original Peanuts Native UI with the blue theme.
- Restored from `165cd922` (the Phase 2 close):
  - Peanuts' Home, library, header and Settings;
  - the blue palette, day and night;
  - the peanut background.
- Removed: `ValkryieHome`, `ValkryieLibrary`, `ValkryieRail`, `ValkryieDashboard`, `ValkryieStatus` and their icons. They remain in history (`d6d46d5a`).
- The landscape launcher was kept at first, then dropped at the user's next request ("buat default menegak"). The launcher opens upright again, as on the Phase 2 base; games still follow Settings › Screen rotation. The app code is now identical to `165cd922`.
- The user's report, "Add folder does not find the game after clearing the app's data", traced to the mockup Library. Its Add Folder called Add game, which takes a single game's dump, not the scan of a folder of games, and the app's settings held no game folder.
  - The restored UI has the original Add folder (Settings › Library), which scans the folder.
  - The fix is still to be confirmed by the user on the phone.
- Verification: APK `BUILD SUCCESSFUL`, installed while the app was closed; `tests/valkryie` OK after commit.

The sections below record the mockup work that this replaces.

### Main UI, step 5: Home, Library and rail copied whole from the second mockups (2026-12-16)

The user wanted the mockups copied whole ("copy bulat bulat"). Layout, sizes, colours and every card now follow the images.
- **Rail:**
  - the logo with "Valkryie / Native";
  - Home, Library, Drivers (Settings › Graphics, where the GPU driver is chosen), Settings, About;
  - the version card with the team line.
- **Home:**
  - the header, with "Welcome to", the italic title, Search and Add Game;
  - the game card, with its cover, the Game / size / Android / Vulkan chips, Play and •••;
  - Game Info: version from the game's control data, last played, total playtime, size;
  - Quick Actions: Configure, Open Folder (the game page's Files), Remove (the Manage sheet);
  - Performance: the last session's `[vk] fps:` samples as a graph with their average, and the GPU / Android / Driver row;
  - Graphics Settings: the Mali backend drop-down that sets it, Resolution and FPS Limit opening the game's Graphics, and Advanced Settings;
  - Project Updates: the project's real milestones, with View All opening the repository's history;
  - the status strip, with a GitHub link.
- **Library:**
  - the title with its blue bar;
  - live Search, a Grid / List switch and Sort by (Name A-Z / Z-A, Last played, Playtime);
  - filter chips (All, Ready, Not built, Played) and Add Folder;
  - 4-column cover cards: the cover, name, version, a state pill (Ready / Not built / Building / Not supported) and a manage handle;
  - the storage strip, with used / total, Games and Built counts, Clear Cache (the app's cache folder only, after a confirmation) and Back to top.
- **Kept real where the image shows something the app does not have:**
  - no 60 FPS invented;
  - no Android titles or "Playable";
  - GitHub in place of Discord;
  - "Remove" in place of "Uninstall";
  - no window buttons.
- **Dropped with the library's own list:** its Build all and Screens off header buttons. A game is built from its page.
- **Verification:**
  - `tests/valkryie`: OK after commit.
  - `peanuts/tests`: one new failure, `test_home_views`, which pinned the old Library hook. The pin was updated to the new hook.
  - APK `BUILD SUCCESSFUL`, installed while the app was closed.
  - On-phone look: for the user to check.

### Main UI, step 4: Home and Library from the user's second mockups (2026-12-16)

The user's second mockups are in their phone's AI Scratch folder. They cover Home and Library; Drivers, Settings and About are not drawn yet.
- **Home** (`ValkryieHome`):
  - a welcome header with "Search games…" (opens Library) and Add Game (the existing `addGame()`);
  - the game played last, with its cover (the library's extracted icon), play time (`PlayTime`), Play (`launch(g)`, as the game page's, or its page when the profile is missing) and "•••" (its page);
  - Game Info: title ID, last played, playtime, build ready or not;
  - Quick Actions: Configure, Library, Settings;
  - Your device: GPU, Android, Driver;
  - Graphics: this game's Mali backend and GPU driver, and Game settings;
  - the status strip at the bottom.
- **Library page:** the library's own list (covers, tabs, Find, Sort, View) under a "Library" header, with a storage line (used / total, number of games). The rail's Library opens it, and Back returns to Home.
- **Left out of the mockups, as untrue for this app:**
  - the FPS graph (no live number on Home);
  - Project Updates and Discord;
  - "Playable" badges, Android titles, "Mesa" and "Valhall";
  - the window buttons;
  - "Uninstall";
  - the "Valkyrie" spelling.
- **Verification:**
  - `scripts/valkryie_checks.sh`: OK. The tests also check that none of these appears in Home.
  - `peanuts/tests`: no new failures.
  - APK `BUILD SUCCESSFUL`, installed while the app was closed.
  - On-phone look: for the user to check.

### Main UI, step 3: UI bugs from the user's screenshots and recording (2026-12-16)

The user's 5 screenshots and an 18 s screen recording showed three bugs:
1. **Settings / About:** the rail lay over Settings' own sidebar, so their entries overprinted ("Users" on "About", "Graphics" on "Library"). Settings puts its sidebar in the page frame at the left edge, so the page's margin did not move it.
   - Fix: the rail is now its own column. The root is a horizontal `LinearLayout` of [rail holder | page frame], so every page, the sidebar included, sits right of the rail.
   - The rail is solid, with the logo on a dark tile as in the mockup.
2. **Home in landscape:** the hero and status took the whole 360 dp height and pushed the games out of view.
   - Fix: the tagline and version pill share one line.
   - On a window 600 dp or wider, the status card sits left and the GPU / Android / Driver facts sit in a column on its right, in one band.
3. **Page jumps on View changes:** the hero's height made the library's own scroll-to-games jump far. Smaller now that the hero is compact; the scroll itself is the library's, left unchanged.

Verification:
- `scripts/valkryie_checks.sh`: OK.
- `peanuts/tests`: 55 failures and 6 errors, no new failure against the baseline list.
- APK `BUILD SUCCESSFUL`, installed while the app was closed.
- On-phone look: for the user to check.

### MaliPeanutGPT updated to Community Preview 3.1 (2026-12-20)

User request ("MPG dh ade update so update dulu").
- **Upstream:** MaliPeanutGPT `5fda9d8bed6d` (tag `community-preview-3.1-src-5fda9d8b`, branch `upstream-021-integration`), 6 commits after the base `8f398251`. It brings:
  - Mali staging P1–P5, the BCn GPU path, `DM_VK_MALI_TBUF_ATOMIC_SSBO` (ARM driver only);
  - Hogwarts Legacy and Sparking! ZERO profiles;
  - Advanced Switches.
  It is still on Peanuts 0.1.11 (`663e598b`): none of Peanuts 0.2.x is in it, despite the branch name.
- **Merge `079b1e6e`:** `git merge -X subtree=peanuts-native`, because `git subtree` is not installed. No conflicts, and the local-change set against the new base is the same as against the old one.
- **One Valkryie change:** CP3.1 set the in-game overlay tag to a fixed "Community Preview 3.1". `GameActivity` keeps `Prefs.buildTag(this)` (`local_changes.tsv`).
- **Docs and tests:** the base hash is updated in `tests/valkryie` (`MPG_BASE`), `local_changes.tsv`, FOUNDATIONS, VERSIONING, BOUNDARIES, THIRD_PARTY_LICENSES and the ADR 0003 addendum. CP3.1 changes nothing under `third_party`.
- **Packer stage:** not rebuilt. CP3.1 changes only `dm/gfx/vk_android`, the Java app and docs.
- **Verification:**
  - `scripts/valkryie_checks.sh`: all passed (13 + 27 tests, `t_android_input` ok).
  - `peanuts/tests`, each file run as upstream CI does (JDK 25), on this tree and on `86bed37d` (before the update): 71 failing lines before, 69 after, **no new failure**. CP3.1 fixes two (`test_game_page`: `test_every_icon_has_a_drawable`, `test_jvm`).
  - APK: `./gradlew --no-daemon apk -PnxApp=peanuts -PnxAppId=valkryie -PnxLabel="Valkryie Native" -PnxPackStage=~/valkryie-build/ondevice-mpg/stage` gave BUILD SUCCESSFUL in 4m 29s. 131.2 MB, SHA-256 `deaaf27d…`, same signer (`b1f35a41…`). `libnxhost.so` contains the CP3.1 switches. Installed while the app was closed.
- **On the phone (user run, 13:51–13:52; logs read over adb):**
  - *Readiness:* FAIL, "missing (required): Placed memory maps" on the system driver (r56p0). The user chose Try anyway. This is not new: the 12-16 run on the system driver says the same, and the panvk runs pass.
  - *Graphics selftest (`selftest-20261220-135143.log`):* every check passes but two:
    - `int_rt FS_COMPAT uint->R32_SINT` fails. MaliPeanutGPT documents it as a known Mali result (`docs/mali-port/M4B_INTEGER_RT_REPORT.md`: the Mali driver writes despite `colorWriteMask=0`).
    - `m6f arch-opt` fails: the pixel is right, but 2 render passes where 1 is expected with `arch_opt=1`. That optimisation is off in the game here (`arch_opt=0`).
    Neither test changed in CP3.1, and there is no earlier selftest log to compare with.
  - *FC 27 (`0100C49025D3E000-20261220-135204.log`):* system driver, `mali-effective: staging=1 robust=1 readback_opt=1 upload_opt=0 arch_opt=0`. A short run (about 10 s of frames, one `[vk] fps:` sample of 17.7), stopped by the user, with no error lines. The user reports the picture is fine, with no black screen.

## Phase 4 — Graphics and Mali performance (in progress)

### FC 27 frame time on the SM-A076B: where it goes, and game threads in the ADPF session (2026-12-20)

User request: the GPU faster and less stutter, then "CPU and GPU as fast as they can go", in the app, not the phone's settings.
- **Phone:** MT6835 (Dimensity 6300). 6 × A55 at 2.0 GHz, 2 × A76 at 2.4 GHz (cpu6–7), Mali-G57 MC2.
- **Analysis of the longest system-driver run** (`0100C49025D3E000-20261216-205733.log`, 348 `[longframe]` lines):
  - *GPU-bound:* GPU time median 97.7 ms in a long frame; in 251 of 348 the GPU took at least half the frame.
  - *Not shader compiles:* new pipelines in 2 frames only.
  - *The replay's CPU recording:* median 72.5 ms.
  - *The big hitches (250 ms to 2.6 s):* major page faults (48 frames with 200 or more), file reads (60 frames over 20 ms), new images (23 frames over 20 ms).
  - *Thermal status 2–3* with CPU caps (`[overlay] throttle red`).
  - *Busiest threads:* the Frostbite job threads `0x100a`, `0x100b`, `0x100c`, each about 150 ms of every 300 ms window, then `vk-replay`.
- **Docked against Handheld:** docked runs draw 1920×1080 targets (32 in the log). The user's 12-20 run with Console mode Handheld (`DM_OPMODE=0`) draws 1280×720 targets (13), with one `[vk] fps:` sample of 17.7 against 10–11 docked. One 10 s sample, not a result.
- **In the app before this change:**
  - an ADPF performance hint session (graphics pipeline), and the ADPF GPU clock floor (GPU time and span reported against the game's period);
  - replay threads at nice -8;
  - `appCategory="game"`.
  - The session held only the graphics threads.
- **Change (`dm/host/hle_thread.c`, `guest_adpf`):**
  - A game thread that uses at least 30 % of one CPU over a window of at least 1 s joins the same ADPF session (`vka_perf_thread`). It is checked every 256 SVCs, on the thread itself.
  - At most 6 game threads join, so the graphics threads keep their places among the session's 16.
  - `DM_ADPF_GUEST=0` turns it off. A `[dm] ADPF: game thread … joins` line is logged for each one.
  - Android then sets clocks and cores for those threads as for the replay's. Only the documented `APerformanceHint` API is used; no governor, sysfs, clock or thermal control.
  - `dm/gfx` is unchanged.
- **Not used:** CPU affinity "Performance". On this SoC it would put every thread on the 2 big cores.
- **Verification:**
  - APK BUILD SUCCESSFUL; the new log line and switch are in `libnxhost.so`.
  - `tests/valkryie` has a new check (`Performance`).
  - **On the phone (user run 14:22, `0100C49025D3E000-20261220-142205.log`, about 266 s):**
    - *Settings:* system driver, Console mode Handheld (`DM_OPMODE=0`, 1280×720 targets), frame cap still 60 (the user did not set 30).
    - *ADPF:* the four busy job threads joined (`0x100b` 48 %, `0x100a` 36 %, `0x100c` 33 %, `0x1029` 50 % of a CPU).
    - *Frame rate,* against the docked run of 12-16 (`205733`) and the PanVK run of 12-19:

      | Run | `[vk] fps:` median (p10 / p90) | 5 s pace median (p10) | Frames ≥ 250 ms | GPU median in a long frame |
      |---|---|---|---|---|
      | 12-16, docked, system driver | 10.3 (4.5 / 21.7) | 8.9 (3.2) | 52 in 240 s | 100.8 ms |
      | 12-19, docked, PanVK | 10.6 (5.2 / 18.8) | 10.9 (6.0) | 62 in 173 s | 78.4 ms |
      | **12-20, Handheld + game threads in ADPF** | **20.8 (12.8 / 32.5)** | **19.2 (15.8)** | **13 in 266 s** | **47.0 ms** |

    - *The 13 hitches over 250 ms:* 2 in the first 11 s; 10 from 61 to 82 s, the load into the match (file reads up to 418 ms, up to 5099 major page faults, guest waits up to 1.4 s, new images up to 326 ms); 1 at 265 s. None from 83 to 264 s of play.
    - Thermal status 2 for most of the run (battery 38–39 °C).
    - Not a controlled A/B: Handheld and the ADPF change came together, and the scenes differ. Each one's share is unknown. `DM_ADPF_GUEST=0` with Handheld would separate them.
- **Frame cap 30 against 60** (user run 14:30, `0100C49025D3E000-20261220-143053.log`, about 303 s; Handheld, system driver; 6 game threads joined ADPF, at the cap of 6):
  - `[vk] fps:` median 16.8 (p10 9.6) against 20.8 (12.8) at cap 60;
  - power-CSV frame time p90 95 ms against 68 ms;
  - frames over 250 ms: 17 in 303 s against 13 in 266 s;
  - the same heat (battery 38–39 °C, thermal status 2).
  At 30 the game presents every second vsync (`interval 2`), so a frame that misses 33 ms waits to 66 ms. At 60 (`interval 1`) a frame shows at the next 16.7 ms. **FC 27 keeps cap 60 on this phone**; nothing in the app changes.
- **Follow-up (user approval):** FC 27 now starts Handheld by default on a phone of 12 GB or less without a built-in gamepad (`ScreenMode.PREFER_HANDHELD_LOW_RAM`, the rule Hogwarts Legacy already had). Docked stays one tap away in Game settings › Picture › Console mode. Larger devices and handhelds keep Docked.

### FC 27 loading hitches: what they wait for (2026-12-20)

User request: the stutter while loading first.
- **Run:** user run 14:40 (`0100C49025D3E000-20261220-144046.log`, about 196 s, Handheld, cap 60, system driver), with `DM_FS=1` and `DM_FSLOG` set for this one run through `files/env-0100C49025D3E000.txt`. That file was removed after the run.
- **File reads:**
  - 6874 reads, 1186 MB, 9.1 s of host time in pread (about 130 MB/s);
  - 951 MB in reads of 256 KB to 1 MB;
  - 824 MB (70 %) continue where the previous read of that file ended, mostly `cas_01.cas` (856 MB).
- **The phone's storage** (dd from the `.nup` on `/storage/emulated`, FUSE, uncached offsets): 245 MB/s at 128 KB blocks, 354 MB/s at 1 MB.
- **Read-ahead bench** (a small NDK program, the game's pattern of 512 KB sequential reads with a 2 ms gap, 256 MB at fresh offsets, each mode twice; removed from the phone after):

  | Mode | MB/s of pread time |
  |---|---|
  | plain | 653–688 |
  | `POSIX_FADV_SEQUENTIAL` | 723–726 |
  | `POSIX_FADV_WILLNEED` for the next 8 MB | 260–262 (worse: on FUSE it reads in the caller) |

  So sequential reads are already served by the kernel's read-ahead, and explicit prefetch is not a fix.
- **What the 26 frames over 200 ms waited for:**
  - Only 4 read more than 20 MB or spent more than 130 ms reading. The rest read 0–2 MB.
  - Most are **guest waits**: the render thread waits on a condvar that the Frostbite job threads (`Job0`–`Job2`, `0x100a`–`0x100c`) end. Those threads were the busiest in the frame, CPU-bound loading work on the A55 cores.
  - From 61 to 66 s (the load into the match), also **1000–4300 major page faults** per frame and **new Vulkan images taking 245–752 ms** with their first content. Game code and data are anonymous memory here (`loader.c` `module_mmap`), so the major faults are most likely swap-ins (zram: 4 GB swap, 1.5 GB used while idle; MemAvailable 3.4 GB at start).
- **Conclusion:** the loading hitches come from the game's own CPU work on slow cores, memory pressure (swap) and image creation, not from file read speed.
  - No host change was made for I/O: `FADV_SEQUENTIAL` would save at most about 0.6 s of the 9.1 s of reads in 196 s.
  - The CPU part is what the game-threads-in-ADPF change addresses (this run had it).
  - The other two are open: memory footprint (swap), and the new-image cost, which is in `dm/gfx` and needs a decision first.

### Readiness on the Mali staging path, and the device page (2026-12-20)

- **Audit of the README Phase 4 items against what the base already has:**
  - GPU and Vulkan facts: `Readiness`, probed per driver, `vk_facts@<driver>`.
  - Driver details in the report header: name, `v1.r56p0-…`, driver ID, version, conformance, system or custom.
  - Capability checks with PASS, WARNING, FAIL and INFO, and "Not checked: … not known" when the probe does not answer.
  - Custom drivers: installed only by the user, with known-bad drivers listed (`KnownDrivers`).
- **Gap found:** on the system driver (Arm, ID 9) the check said `[FAIL] Placed memory maps: … without them nothing is drawn`, while FC 27 draws whole there. The replay draws when `placed || fd_alias || mali_staging`, and turns staging on by itself for Arm's driver and PanVK without either (`vka_dev.c`).
- **Change:**
  - `Readiness.malistaging(facts)` mirrors that rule. On that path the placed-maps row is a **WARNING** ("draws through Mali shadow/staging buffers … experimental … checked on a Mali-G57 with FC 27 only"), and the log line reads `WARN … missing (degraded): Placed memory maps`.
  - Any other driver without placed maps still fails, and the alias still passes.
  - `GameActivity` shows MaliPeanutGPT's Experimental Mali Support notice on this warning path too, with "Don't show this again" (a new key, so it shows once more). It does not count as "Try anyway".
- **Checked:**
  - Against the phone's own readiness facts (a JVM check): Arm r56p0 → WARNING; the same facts with driver ID 5 → FAIL; with `memory.fdAlias=1` → PASS.
  - `ReadinessJvmTest`: ok 32 (built without `-Werror`; `test_android_readiness` fails at `javac -Werror` on JDK 25 on a doc-comment warning that was there before).
  - `tests/valkryie` has a new `Compatibility` check.
  - `peanuts/tests`: no new failure.
  - APK BUILD SUCCESSFUL.
  - **On the phone (user confirmed, 2026-12-20):** the start-up check of 14:58 on the new build wrote `[WARNING] Placed memory maps: Not usable on this driver; this build draws through Mali shadow/staging buffers instead…`, and the notice showed.
  - It wrote the row twice: the extension's and the feature's requirement share the title, and the new path did not drop the second as a failure does. Fixed (`failed.add("title " + r.title)`), and checked: Arm 1 row WARNING, ID 5 1 row FAIL.
- **README Phase 4 roadmap:** all seven items ticked with this evidence. The one device available is the only one tested.
- **Device page:** [compatibility/SM-A076B.md](compatibility/SM-A076B.md): the phone, its three drivers, FC 27's settings compared, and the known limits.

## Phase 5 — Home and game management (roadmap done, 2026-12-20)

- **Audit:** [PHASE5_HOME_AUDIT.md](PHASE5_HOME_AUDIT.md) goes through the README's sixteen items against the code. All are inherited from Peanuts Native or MaliPeanutGPT, except two:
  - Favourites were missing.
  - Applet launching is not possible: the host is HLE.
- **Added: favourites.**
  - `PeanutsPrefs.favourites` stores a set of title IDs.
  - The game page has a "☆ Add to favourites" / "★ Favourite" button, in both the phone and the wide layout.
  - Home puts favourites first in every sort (`LibrarySort.favouritesFirst`), and a favourite's cover line starts "★ Favourite".
- **Checked:**
  - A JVM check of the order (`[Mario, Zelda, Animal, FC 27]`).
  - `test_android_librarysort` OK; `tests/valkryie` has a Library check.
  - `peanuts/tests`: no new failure.
  - APK BUILD SUCCESSFUL.
  - **On the phone (user report, 2026-12-20):** the user tried favourites, a save backup and the whole workflow (Home → play → in-game panel → back), and reported them working.
    - Seen over adb: the 15:17 FC 27 run on the new build (`[readiness] … WARN`).
    - Not seen over adb: the `favourites` preference exists but is empty now (most likely added and taken away again), and no `.zip` made in the last 90 minutes was found on shared storage (the save picker may have put it elsewhere).
- **README:** all sixteen Phase 5 items ticked. Local play, mods and cheats were not tried on the phone.

## Phase 6 — Performance monitoring and safe tuning (roadmap done, 2026-12-21)

- **Audit:** [PHASE6_PERFORMANCE_AUDIT.md](PHASE6_PERFORMANCE_AUDIT.md) lists each metric, its source and whether the SM-A076B exposes it. It was read over adb (no screen use) and from the app's own 10:04 log and power CSV.
  - **Readable:** CPU clock now and top clock, Android's thermal status and headroom, battery, and frame and GPU times.
  - **Denied, even to the shell:** Mali GPU clock and load, the CPU cap, and all 40 thermal zones.
- **Gap found and fixed:** in the overlay's default table style, the Temp and CPU clock rows were silently left out on this phone, and heat was not shown at all. Fixed in `Hud.java`:
  - a **Thermal** row and pill word come from `PowerManager.getCurrentThermalStatus()` (new pure class `ThermalStatus`; Moderate yellow, Severe and worse red);
  - **CPU now** (clock now/top) appears where the cap does not read.

  Both are read only.
- **Kernel controls:** every `/sys` and `/proc` access in the app, host and packer is a read. No tuning is offered, because no control is open to an app here. A new `tests/valkryie` guard fails on any write to a kernel node; it was mutation-checked.
- **Checked:**
  - `tests/valkryie`: 22 tests OK, including `ThermalStatusJvmTest`.
  - `dm/tools/tests` `test_android_hud`, `test_android_soc`, `test_android_stats_cap`: the same 3 failures as with HEAD's `Hud.java` (2 upstream wiring and label checks, 1 JDK 25 lint in `Pack.java`), none new.
  - APK: `./gradlew --no-daemon apk -PnxApp=peanuts -PnxAppId=valkryie -PnxLabel="Valkryie Native" -PnxPackStage=<stage>` (JDK 17) → BUILD SUCCESSFUL in 3m 22s. 131.2 MB, SHA-256 `75a00882…9697`, `apksigner` OK. `ThermalStatus` and "CPU now" are in the dex.
  - Installed over adb at 14:19 while the app was closed.
- **2026-12-21 10:04 run (user, before this build):**
  - Handheld, about 40 min, charging most of the time.
  - Median 9.4 fps (p10 5.5), against 20.8 in the 266 s run of 12-20.
  - Thermal status 2 for the whole run, and 3 for 395 s.
  - Ended "stopped by the user", no crash.
- **On the phone (user report, 2026-12-21):** the user saw the new rows in game on this build ("dah check semua ada"). Over adb: the 14:22 FC 27 run on it (Handheld, thermal status 2 throughout, headroom 0.83–0.96), ended "stopped by the user", no crash line.
- **README:** all nine Phase 6 items ticked. Only the SM-A076B is tested; no other device's metrics are claimed.

## Mali Compatibility Center (README feature 2, 2026-12-21)

- The README was brought up to date first (`f9f33fea`):
  - the MaliPeanutGPT base;
  - a status table for each planned feature.
- **Added:** one page that brings together the phone, the system Vulkan driver (read now, every extension), the picked driver and its drawing path, and the devices tested on Valkryie Native. Detected facts are kept apart from tested results. It opens from Home's GPU button and from Settings › Help. Details: [MALI_COMPAT_CENTER.md](MALI_COMPAT_CENTER.md).
- **Checked:**
  - `tests/valkryie` OK.
  - `peanuts/tests` and `dm/tools/tests`: no new failure against a clean HEAD worktree. This environment fails 249 tool tests on HEAD as well; on 2026-12-16 it failed 7.
  - APK BUILD SUCCESSFUL (`d432ab7a…`).
- **Also:** the overlay's "CPU now" row lists every cluster (`9232cef0`). The user had asked why it showed 2.0 GHz: that was the six-core A55 cluster, and thread placement was not involved.
- **On the phone (user report, 2026-12-21):** the GPU button opens the page, every card is filled, and the overlay's CPU now row shows both clusters.

## Phase 7: Community Compatibility Database (2026-12-21)

- **Format 1:** [compatibility/REPORT_FORMAT.md](compatibility/REPORT_FORMAT.md). A report is `key: value` lines covering the game, the status (one of the 7 README labels), the evidence, the device, the SoC, the GPU, Android, the runtime, the driver, the settings, the frame rate and the issues.
- **Levels:** worked out, never typed.
  - Untested: the status is Not Tested.
  - Verified: the evidence was checked, and no experimental part was used.
  - Experimental: every other report, with its reasons (not reviewed, custom driver, Mali staging path).
- **Frame rates:** a frame rate needs its source and duration. It is shown as measured only in a verified report; otherwise it reads "Not confirmed, the tester's figure".
- **Database:** [compatibility/reports/](compatibility/reports/), with one real report so far: FC 27 on the SM-A076B, 2026-12-20, Playable, Experimental (Mali staging path).
  - `scripts/compat_db.py` checks the reports and writes [compatibility/DATABASE.md](compatibility/DATABASE.md).
  - Known issues KI-1 to KI-3 are in [compatibility/KNOWN_ISSUES.md](compatibility/KNOWN_ISSUES.md), each from a real run.
- **App:** Mali Compatibility Center › Write a game report. You pick a game and a status, and optionally type notes and a frame rate. The page fills in the phone, the driver, the drawing path, the console mode and the frame cap. The report is always "unreviewed"; Share or Copy sends it.
  - **Log (added the same day, at the user's request):** the report reads the game's newest log. It takes the frame rate from its `[vk] fps:` lines (median, p10, with the log's name and the run's length; still "not confirmed"). It can copy the report together with a short log excerpt (`LogExcerpt`: build lines, problem lines, the last 40 lines, folder paths hidden), or share the whole log file.
  - **Check a pasted report** validates a report from the clipboard.
  - The excerpt was tried on a real FC 27 log from the phone: 765 lines, no folder path left.
- **Checked:**
  - `tests/valkryie`, class CompatDatabase: the database is current, the Java and Python rules agree, the rules catch broken reports, every Tested device has a report, plus `GameReportJvmTest`.
  - APK BUILD SUCCESSFUL.
- **Seen on the phone:** the user went through Write a game report, Copy report + log and Check a pasted report on the SM-A076B (2026-12-21 16:32 build, user report: "dah").
- **Not done:** no upload or server; reports from other people are added to the repository by hand.

## Phase 8: Diagnostics, Community, and Release (2026-12-21)

- **Diagnostic export:** Settings › Help › Export diagnostics, or the Mali Compatibility Center. It makes one zip with the GPU report, the readiness facts and the newest 5 run logs, with their digests and power traces. Folder paths are hidden by default (`DiagnosticsBundle`, `LogProvider` serves it by name only).
- **Reproducible reports:** Phase 7's format 1. Each report names the app build and commit, the driver, the drawing path and the settings.
- **User documentation:** [USER_GUIDE.md](USER_GUIDE.md).
- **Licenses:**
  - The APK carried no GPL text and no NOTICE before this. It now carries 29 notices (`nxNoticeAssets`), shown offline in Settings › Help › Licenses and notices.
  - `scripts/check_licenses.py` checks every third-party directory, collects the in-file notices and checks the NOTICE pin.
  - NOTICE was updated to the current base.
- **Experimental labels:** [EXPERIMENTAL.md](EXPERIMENTAL.md). Frame generation and a custom GPU driver now carry a badge, and `tests/valkryie` checks every listed label.
- **Release builds:**
  - `scripts/build_release.sh` and [RELEASING.md](RELEASING.md).
  - The release no longer needs the upstream's private prewarm seeds, and it is named `valkryie-native-<version>.apk`.
  - A build with a throwaway test key (not distributed, deleted) was 0.2.0 (200000), not debuggable, with 29 notices and the extension font.
  - The real 0.2.0 release was built and signed with the owner's key on 2026-12-21 (commit `609469f5`; certificate and checksums in the release notes). Published at the owner's go-ahead as the GitHub release [valkryie-v0.2.0](https://github.com/HaziqDanish211/Valkryie-Native/releases/tag/valkryie-v0.2.0).
- **Found and fixed:** every APK built here lacked `nintendo_ext.ttf`, so game text showed button icons as `?`, because `fontTools` was missing. It is now installed, and the release script refuses to build without it.
- **Version:** 0.2.0 (VERSION). Release notes: [releases/RELEASE_NOTES_0.2.0.md](releases/RELEASE_NOTES_0.2.0.md). Checklist: [RELEASE_CHECKLIST.md](RELEASE_CHECKLIST.md).
- **Device test (2026-12-21 17:09, SM-A076B, 0.2.0 dev build):** FC 27, about 393 s, no crash. `[vk] fps:` median 16.9, p10 5.4 (25 samples). Thermal status 2. The extension font is passed to the game. The user went through the new pages ("dh").
- **Regression run (2026-12-21):**
  - `tests/valkryie` OK (38 tests).
  - `peanuts/tests`: 13 failing scripts, the same as the baseline.
  - `dm/tools/tests`: 1726 tests, 37 failures and 212 errors, the same set as the baseline.
- **Not done:**

## Base moved to Peanuts Native 0.2.3.1 (2027-01-01, in progress)

- [x] The tree is Peanuts Native 0.2.3.1 with MaliPeanutGPT's Mali work and Valkryie's features merged in (ADR 0004). Version 0.3.0.
- [x] On-device packer stage rebuilt from this tree; APK with the real stage: BUILD SUCCESSFUL, 136.3 MB, from `3f027f91b`, SHA-256 `70159492…9f49`, signed with the dev key.
- [x] `make -C engine/host/tests GAME=0100C49025D3E000 run` and `engine/gfx/tests`: exit 0. `tests/valkryie`: 39 passed.
- [x] Found and fixed on the way: FC 27's handheld default on phones of 12 GB or less (now `screen_mode low_ram` in its game.tsv); build kits looked up by our version
  instead of the base's (`NX_BASE_VERSION`); frame generation settings nothing read any more (removed).
- [ ] **FC 27 on the SM-A076B: not tested.** Black kits happened with an earlier merge of this kind (ADR 0003).
- Known failing upstream Python tests (23 of 571 files). They check upstream's own name, page lists, documents and settings tables, which the Mali and
  Valkryie additions change, or cut single functions out of files the Mali work changed (`test_vk_android_vwin`, `test_vk_present_deadline`, `test_vk_vertex_default`,
  `test_vka_write_region`: these do not compile alone, so they check nothing here). `test_pack_android_package_stamp` and `test_upstream_check` fail in clean upstream too on this machine.
- The Advanced page's table has no rows for 57 of MaliPeanutGPT's switches (`test_android_advanced`).

## Outstanding incompatibilities and gaps

1. Peanuts maintainer scripts that use `git rev-parse --show-toplevel` need a wrapper or a recorded local patch.
2. Upstream CI in `peanuts-native/.github/workflows/` is inactive. Valkryie needs its own root workflow if CI is wanted; pushing a workflow needs user approval.
3. ⚖ items are still open:
   - CC BY-NC `speedfix60` data;
   - ooz licence;
   - kits;
   - the Valhall driver binary, which stays excluded.
4. Branding: label "Valkryie Native", the launcher icon and the in-app badge (the user's logo, `docs/branding/valkryie-logo.png`), the name and build name ("Valkryie-Native-0.1.11-dev") in the header and About, and a blue app theme from the logo (Classic day and night) are in. The "Peanuts cracked" artwork on About is still Peanuts'. The application ID is now `dev.valkryie.android[.<suffix>]` (ADR 0002); upstream docs and adb scripts that name `dev.nxnative.android…` refer to Peanuts installs (scripts take `--app`).
5. Committed and pushed to `main` (`6b5a97f5` import, `5a6015ce` project files, `920f708d` Phase 0/1 records). The temporary `phase1/foundation` branch was fast-forwarded into `main` and deleted at the user's request (work happens on `main` only). Upstream comparison tags and remotes stay local.

## Next Action (Phase 4)

1. ~~FC 27 frame rate against MaliPeanutGPT~~: baseline recorded from existing logs (user decision: no controlled A/B), see "Baseline on the SM-A076B".
2. ~~Other games on the new base~~: **deferred to the community after release** (user decision, 2026-12-16: the user owns only FC 27). Until then FC 27 is the only game verified on Valkryie Native; every other title is untested, and release notes must say so.
3. ~~Configuration persistence~~: shown by the session's force-stops and upgrades, see the baseline section.
4. ~~Phase 3~~: closed 2026-12-20, see "Phase 3 close".
5. Next, the CLAUDE.md Phase 4 gate (Testing and Stabilization), which matches README roadmap Phase 4 (Graphics and Mali Compatibility):
   - the readiness check's GPU and driver report, and clear unsupported or unknown states (MaliPeanutGPT's `[mali-diag]` and Readiness already give the facts);
   - a longer FC 27 run on CP3.1 to compare with the 13.1 fps baseline;
   - the two selftest failures (`FS_COMPAT`, `m6f arch-opt`) checked against MaliPeanutGPT's own expectations.
6. Peanuts Native 0.2.x on the MaliPeanutGPT base: postponed by the user (2026-12-20, "nantilah"). Options recorded in the session record.

Each change lands as one attributed commit with notices updated.
