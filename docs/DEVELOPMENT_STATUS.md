# Development Status

Last updated: 2026-12-16

## Phase Summary

| Phase | Status | Evidence / notes |
|---|---|---|
| Phase 0 — Upstream Research | ✅ Complete | `docs/research/UPSTREAM_RESEARCH.md` |
| Phase 1 — Foundation Establishment | ✅ Complete (with recorded gaps below) | `docs/integration/FOUNDATIONS.md`, `docs/decisions/0001-foundation-and-integration-layer.md` |
| Phase 2 — Core Integration | Ready to start | Port Foundation A/B components (component plan in FOUNDATIONS.md) |
| Phase 3 — Application Development | Blocked | Requires Phase 2 |
| Phase 4 — Testing and Stabilization | Blocked | Requires implementations to test |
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
- A full APK with the real on-device packer.
- A multi-game APK.
- A release-signed build.

## Outstanding incompatibilities and gaps

1. Peanuts maintainer scripts that use `git rev-parse --show-toplevel` need a wrapper or a recorded local patch.
2. Upstream CI in `peanuts-native/.github/workflows/` is inactive. Valkryie needs its own root workflow if CI is wanted; pushing a workflow needs user approval.
3. ⚖ items are still open:
   - CC BY-NC `speedfix60` data;
   - ooz licence;
   - kits;
   - the Valhall driver binary, which stays excluded.
4. `applicationId`/branding is still upstream's `dev.nxnative.android[.<suffix>]`. Changing it is a Phase 2 decision (it changes update compatibility with Peanuts installs).
5. Committed and pushed to `main` (`6b5a97f5` import, `5a6015ce` project files, `920f708d` Phase 0/1 records). The temporary `phase1/foundation` branch was fast-forwarded into `main` and deleted at the user's request (work happens on `main` only). Upstream comparison tags and remotes stay local.

## Next Action (Phase 2)

Start the component plan in `docs/integration/FOUNDATIONS.md`, in this order:
1. Foundation B diagnostics and crash breadcrumbs, plus Foundation A `MaliDiag`/HUD (low risk).
2. Mali TBDR/errata switches from A (default off).
3. A-vs-B BC/ASTC evaluation, which needs a Mali device on the system driver.
4. Opt-in tuning (`CpuAffinity`, `PowerMonitor`) and ZeroFG.

Each component lands as one attributed commit with notices updated.
