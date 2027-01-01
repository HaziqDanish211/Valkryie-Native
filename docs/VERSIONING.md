# Versioning and dependencies

## Valkryie Native's version

- The version is the repository's `VERSION` file, `X.Y.Z` ([semantic versioning](https://semver.org/)). It starts at `0.1.0`, and stays below `1.0.0`
  until a release has been tested beyond the first phone and game (see [DEVELOPMENT_STATUS.md](DEVELOPMENT_STATUS.md)).
  - Raise Z for fixes.
  - Raise Y for new features, a new upstream merge, or a change in default settings.
- `peanuts-native/app/build.gradle` reads it (`valkryieVersionFile`). From it the build sets:
  - `versionName` (`X.Y.Z`);
  - `versionCode` (`X·10⁷ + Y·10⁵ + Z·10²`, the formula the app already had; `0.1.0` is 100000);
  - the build name in the app header, About and every game log: `Valkryie-Native-X.Y.Z-dev`, or without `-dev` for a release built with
    `-PnxRelease=true`.
- `-PnxVersion=…` still overrides the file for one build.
- `peanuts-native/VERSION` (0.2.3.1) is the upstream's version, not ours; it also names the build kits that fit this tree. The upstream's scripts that read it
  are left alone.
- Builds made before this file existed carried `versionCode` 1 and the name `Valkryie-Native-0.1.11-dev`. The new code is higher, so `adb install -r`
  upgrades over them and keeps the user's data.

## Upstreams and how changes are tracked

| Upstream | What we use | Pinned at | Where recorded |
|---|---|---|---|
| MaliPeanutGPT (Lydang; on Peanuts Native 0.1.11) | The Mali graphics work and Mali settings, merged into the base (the whole tree until 0.2.0) | `5fda9d8b` (tag `community-preview-3.1-src-5fda9d8b`, Community Preview 3.1); first `8f398251` (CP2) | [ADR 0003](decisions/0003-malipeanutgpt-base.md), merges `e0d6455d`, `079b1e6e` |
| **Peanuts Native 0.2.3.1** (igawa6) | The whole tree under `peanuts-native/`, since 2027-01-01 ([ADR 0004](decisions/0004-peanuts-0231-base.md)) | `bea51f357` | `docs/decisions/0004-peanuts-0231-base.md` |
| Peanuts Native 0.2.2.1 (igawa6) | On-screen controller, stats overlay, touch feel in `input_map.c` | `b208b0cc` (in history at `b67b29e5`) | `69381c2f` |

- Every file that differs from Peanuts Native 0.2.3.1 is listed in [integration/local_changes.tsv](integration/local_changes.tsv), with its origin and reason.
  `tests/valkryie` fails when that list and the tree disagree, or when the Mali paths are missing.
- Changes made in place carry a `VALKRYIE` comment.
- Updating MaliPeanutGPT (needs the user's approval; CLAUDE.md, upstream replacement):
  1. Fetch the new MaliPeanutGPT commit.
  2. Merge it into `peanuts-native/` as a subtree merge: `git merge -Xsubtree=peanuts-native <commit>`. Its history stays a parent, as in
     `e0d6455d`.
  3. Resolve the conflicts. The files to look at are the ones in `local_changes.tsv`.
  4. Point `PN_BASE` in `tests/valkryie/test_regressions.py` at the new commit.
  5. Run `scripts/valkryie_checks.sh` and the full host tests.
  6. Check FC 27 on the phone, since the graphics may have changed.
  7. Record the update in `integration/FOUNDATIONS.md` and an ADR.
- Taking more from newer Peanuts Native: port file by file, as in `69381c2f`. Add the files to `local_changes.tsv` with origin `peanuts-<version>`. Leave
  `dm/gfx` alone unless an ADR says otherwise.

## Build toolchain (as used for the verified builds, 2026-12-16)

| Tool | Version | Set by |
|---|---|---|
| JDK | 17 (Temurin 17.0.21.1) | `JAVA_HOME` |
| Gradle | 8.14.3 | the wrapper in `peanuts-native/app/` |
| Android Gradle Plugin | 8.13.2 | `peanuts-native/app/build.gradle` |
| compileSdk / targetSdk / minSdk | 36 / 35 / 31 | same |
| NDK | 28.2.13676358 | `ndkVersion` in `build.gradle` |
| CMake | 3.22.1 (Android SDK) | `build.gradle`; also on PATH for the on-device stage |
| .NET SDK | 10.0.403 | the on-device packer stage (`scripts/ondevice-stage.sh`) |
| zsh | any | the stage script is zsh |
| Python | 3, plus `.github/requirements/lint.txt` (fontTools, capstone, lz4, …) in a venv on PATH | the build's `nintendo_ext.ttf`, and the host tests |

Native third-party code is vendored by the upstream under `peanuts-native/third_party/`. Each has its own notice in
`peanuts-native/third_party/README.md`, and the licence summary is in [integration/THIRD_PARTY_LICENSES.md](integration/THIRD_PARTY_LICENSES.md).
Nothing is downloaded at build time except Gradle's own dependencies and what the stage script fetches.
