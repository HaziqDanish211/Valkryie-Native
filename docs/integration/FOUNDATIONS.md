# Foundations and Integration Layer

Last updated: 2026-12-20 (MaliPeanutGPT updated to Community Preview 3.1; base chosen in [ADR 0003](../decisions/0003-malipeanutgpt-base.md))

## Current base (since 2027-01-01)

`peanuts-native/` is **Peanuts Native 0.2.3.1 `bea51f357`** with MaliPeanutGPT CP3.1's Mali work merged in: [ADR 0004](../decisions/0004-peanuts-0231-base.md).
Its history is the merge's second parent.

## Previous base (`079b1e6e`, until 0.2.0)

**Updated 2026-12-20:** `peanuts-native/` is MaliPeanutGPT **`5fda9d8bed6d`** (Community Preview 3.1, tag `community-preview-3.1-src-5fda9d8b`, branch `upstream-021-integration`), merged by `079b1e6e` with `git merge -X subtree=peanuts-native` (`git subtree` is not installed here). It is 6 commits on top of `8f398251`; no conflict, and the Valkryie local-change set is the same. Verify: `git diff --name-status 5fda9d8b^{tree} HEAD:peanuts-native` matches `local_changes.tsv` (checked by `tests/valkryie`). The text below describes the first import.


`peanuts-native/` is **MaliPeanutGPT `8f39825153d2`** (branch `cp2-src`; Peanuts 0.1.11 `663e598b` plus 190 commits by Lydang). It is
byte-identical to upstream, with MaliPeanutGPT's history merged as the second parent of `e0d6455d`. Valkryie changes on top are
listed in the integration log below. So far there is one: the application ID ([ADR 0002](../decisions/0002-application-id.md)).

- Verify: `git rev-parse e0d6455d:peanuts-native` equals `git rev-parse 8f398251^{tree}`.
- Sync: `git subtree pull --prefix=peanuts-native malipeanutgpt <ref>`.
- Valhall Native (Foundation A) is no longer a code source; its AHB alias and BC decode were removed with the old tree.
- The architecture, plan and Peanuts 0.2.2.1 import described below are the Phase 1 record, kept for history.

## Architecture (as decided with the user)

```text
 Foundation A: Valhall Native              Foundation B: MaliPeanutGPT
 (Mali GPU optimisation, game profiles,    (stock-driver compatibility, Vulkan
  HUD, diagnostics)                         workarounds, Mali tuning)
             \                                  /
              v                                v
        +------------------------------------------------+
        |        Valkryie Integration Layer              |
        |  shared application architecture (the code    |
        |  both foundations fork: Peanuts Native) plus   |
        |  the selected components of A and B            |
        +------------------------------------------------+
                              |
                              v
                Valkryie Native APK (one Mali-focused app)
```

**Why the integration layer is built on Peanuts Native [V].** Valhall Native and MaliPeanutGPT are both forks of Peanuts Native (research report §3). Each consists of the Peanuts application *plus* a set of Mali patches:
- **Valhall Native:** based on Peanuts 0.2.0.
- **MaliPeanutGPT:** based on Peanuts 0.1.11, synced to 0.2.1 content on its CP2 branch.

The code they share is therefore the Peanuts tree. Using that tree as the integration layer's base lets A's and B's patches each be applied once, on equal terms, without either foundation's tree overwriting the other's. Merging one fork into the other whole would mean wide conflicts in the same `vka_*` and launcher files.

## Repository layout

| Path | What | Owner |
|---|---|---|
| `peanuts-native/` | The integration layer's code base: Peanuts Native imported unchanged with full history (git subtree). Phase 2 lands Foundation A/B components here as attributed commits. | upstream + Valkryie changes, each recorded below |
| `docs/`, `prompts/`, `scripts/`, `CLAUDE.md`, `README.md` | Valkryie Native project files | Valkryie Native |
| `LICENSE`, `NOTICE` | GPL-3.0 text (byte-identical to `peanuts-native/LICENSE`) and the Valkryie notice | Valkryie Native |

New Valkryie-specific modules, when Phase 2+ needs them, go beside upstream code with a `valkryie` prefix or folder, so local code stays separable from upstream code.

## Pinned revisions and remotes

| Remote | URL | Role | Pinned ref (local tag) | Commit |
|---|---|---|---|---|
| `peanuts` | https://github.com/igawa6/peanuts-native.git | shared base | `peanuts-v0.2.2.1-1` | `b208b0cc8ca47ddb38acfe956aa6e7a6a07847d2` |
| `valhall` | https://github.com/NeeKinG-bot/valhall-native.git | Foundation A | `valhall-v2.1.0`; also `valhall/main` | `64a04e293684cde895eb97b8c248cf3f08cb7b15`; `main` = `db974fa5dfae2a427a5d65c61653f3614fb73ab4` |
| `malipeanutgpt` | https://github.com/Elphari97/MaliPeanutGPT.git | Foundation B | `malipeanutgpt-cp2-src-8f398251`; also `malipeanutgpt/main`, `malipeanutgpt/upstream-021-integration` | `8f39825153d2b9904620ca1e6c65af334fd70651`; `main` = `6a7563f172cd1a39a29ee43e1e7ce06e4d815be2` |

- **Import commit:** `6b5a97f5`, on `main`.
- **Verified identical to upstream:** `git rev-parse HEAD:peanuts-native` equals `b208b0cc^{tree}` (`f7c71985…`).
- Local tags are prefixed (`peanuts-`, `valhall-`, `malipeanutgpt-`) and were fetched with `--no-tags`, so upstream tag names cannot collide.
- The `peanuts`, `valhall` and `malipeanutgpt` remotes and their tags are local only; they are not pushed to `origin`.

## Acquisition method and trade-offs

**Method:** a git subtree. The full upstream history is kept (3,452 commits) and merged under the `peanuts-native/` prefix. The merge commit carries `git-subtree-dir`/`git-subtree-split` trailers.

| Option | Why not / why |
|---|---|
| Merge at the repository root | Peanuts' `README.md`, `CLAUDE.md` and `scripts/` would collide with Valkryie's own (uncommitted) project files and overwrite user work. **Rejected.** |
| Submodule | Keeps upstream history out of this repository, but Valkryie must modify upstream files (A/B patches), which would need a separately hosted fork. **Rejected for now.** |
| Squashed import | Loses authorship and history (CLAUDE.md: preserve history). **Rejected.** |
| **Subtree with history** | History and authorship preserved; upstream can be merged again with `git subtree pull --prefix=peanuts-native peanuts <tag>`; A/B commits can be cherry-picked with `-Xsubtree=peanuts-native`. Cost: about 400 MB `.git`, and upstream's root-relative scripts see a different repository root (below). **Chosen.** |

## Known incompatibilities from the subdirectory layout

1. **Maintainer scripts run from the wrong root.** Several Peanuts maintainer scripts `cd "$(git rev-parse --show-toplevel)"` and would therefore run from the Valkryie root, not from `peanuts-native/`:
   - `peanuts/scripts/check-profiles.sh`, `check-runtime-profile.sh`, `check-runtime-version.sh`, `check-publish.sh`, `release-kits.sh`, `pr_checks.sh`, `mncf-vendor.sh`, `install-hooks.sh`;
   - `pr_ready.py`.

   Run them through a wrapper that sets the working directory, or patch them in a recorded local change, before relying on them.
2. **Upstream CI does not run here.** `.github/workflows/` under `peanuts-native/` is inactive, because GitHub reads workflows from the repository root only.
3. **Build tags include Valkryie commits.** The Gradle build's `git rev-parse HEAD` tag names the Valkryie commit, not a Peanuts commit. That is correct for GPL corresponding source.
4. **Application ID differs from upstream.** Valkryie installs as `dev.valkryie.android[.<suffix>]` ([ADR 0002](../decisions/0002-application-id.md)). Upstream docs and maintainer scripts that name `dev.nxnative.android…` describe Peanuts installs; the adb scripts take `--app`.

## Component plan (Phase 2 input)

Derived from the research report §7. Every row that lands needs:
- a commit whose message names the source foundation, the source commit and the original author (`Co-authored-by`);
- a row in the log below;
- updated notices.

| Component | From | Plan | Gate |
|---|---|---|---|
| Mali TBDR/errata env switches (`DM_VK_MALI_*`), `vka_ub_defer`, `vka_vmemo` | A (Valhall) | Port | Default off until device A/B test |
| CPU/GPU BC1–7 decode, BC→ASTC transcode | A and B (both) | **A adopted** ([BC_DECODE.md](BC_DECODE.md): smaller, self-contained, seen working on the Mali test phone); B's not ported | Host-verified; device check open |
| GPU BCn/ASTC compute decoders, `vka_bc_alias`, with the shadow/staging guest-memory model they need | B (MaliPeanutGPT) | **Ported, opt-in** (`DM_VK_MALI_STAGING`, default off; [MALI_STAGING.md](MALI_STAGING.md)); selftest RT shaders and `t_vk_*` tests not ported | Built and host-tested; device A/B open |
| Crash breadcrumbs `vka_crumb` | B | **Ported** (mechanism only; [BREADCRUMBS.md](BREADCRUMBS.md)) | Host-verified; device check open |
| AHardwareBuffer guest-memory alias (`DM_VK_AHB_ALIAS`) | A | **Ported** (AHB path only; [AHB_ALIAS.md](AHB_ALIAS.md)) | Device-verified (Mali-G57, system driver): readiness PASS, alias on, game reaches menus |
| `MaliDiag` diagnostics export | A | Port | Feeds the Mali Compatibility Center |
| HUD overlay presets (Bar/Mini/Card/Classic) | A | Port | UI-only |
| `SocAutoTune` SoC/GPU detection | A | Port **detection only** | Bundled-driver activation and remote profile fetch excluded |
| `CpuAffinity` (opt-in), `PowerMonitor` | B | Port | Opt-in, Android APIs only |
| ZeroFG frame generation | B | Port, optional | Off by default; notice added |
| Mali compatibility list / `compatibility.json` | A | Port as data | Mark as community-reported |
| Bundled malisx2 "Valhall Fix" driver zip, default custom-driver activation | A | **Rejected** | No corresponding source; system driver first |
| `mali_profiles.json` remote tuning | A | Deferred | Needs signing and consent design |
| Branding, report files, `.agents` rules | A, B | Rejected | Not functional |

## Integration log

| Date | Commit | Component | Source (foundation, commit, author) | Notes |
|---|---|---|---|---|
| 2026-12-16 | `6b5a97f5` | Peanuts Native base | peanuts `b208b0cc` (v0.2.2.1-1) | Unchanged subtree import |
| 2026-12-16 | `155d4b6b` | Vulkan API crash breadcrumbs (`vka_crumb`, `DM_VK_BREADCRUMB`, default off) | B, malipeanutgpt `8ee1d468` (at `8f398251`), Lydang | Mechanism only; game-specific capture, tag hooks and `MAX_FAULT_HOOK` change left out; two local hardening changes ([BREADCRUMBS.md](BREADCRUMBS.md)) |
| 2026-12-16 | `4e0565c3` | Application ID `dev.valkryie.android` (Valkryie local change, not from a foundation) | — | `build.gradle` `applicationId`; `pack_worker.c` game detection by uid; `log_digest.py` ([ADR 0002](../decisions/0002-application-id.md)) |
| 2026-12-16 | `05498391` | AHardwareBuffer guest-memory alias (`DM_VK_AHB_ALIAS`, `DM_VK_AHB_SLAB`, default on where placed maps and the exported alias both fail) | A, valhall `c8abd43f` (at `64a04e29`, v2.1.0), NeeKinG | AHB path only, across `vka_fd_alias.h`, `vka.h`, `vka_dev.c`, `vka_mem.c`, `vka_readiness.c`, `Readiness.java`; fault guard armed (local fix); other Valhall changes left out ([AHB_ALIAS.md](AHB_ALIAS.md)) |
| 2026-12-16 | `4c2c1824` | BC1–BC7 decode / BC→ASTC transcode (`DM_VK_BC_DECODE`, `DM_VK_BC_ASTC`, `DM_VK_ASTC_UNORM8`; on only where the GPU cannot sample BC) | A, valhall `c8abd43f` (at `64a04e29`, v2.1.0), NeeKinG | 23 BC + 8 supporting hunks of `vka_tex.c`; AFBC, RT-view keeping, hang notes left out; `ASTC_UNORM8` default narrowed to transcoded BC ([BC_DECODE.md](BC_DECODE.md)) |
| 2026-12-16 | `a03f83eb` | Mali shadow/staging buffers and MaliPeanutGPT's BC path (`DM_VK_MALI_STAGING`, default off; 47 switches) | B, malipeanutgpt `d2c8a1a7`…`8f398251` (staging from `d2c8a1a7`/`594cc951`, BC `095a765a`, `7f86f770`, `1ae92fdb`, `391be4b5`), Lydang | 3-way merge per file onto `166618180`; gated on `V.mali_staging`; ClipDistance, self-tests and `V.drv` left out |
| 2026-12-16 | `e1a626fe` | Narrow 8/16-bit integer render-target output wrapping (`DM_VK_RT_NARROW`, default on only with `DM_VK_MALI_STAGING`) | B, malipeanutgpt `b55357da` (at `8f398251`), Lydang | `vka_spv_fout_narrow` unchanged; wiring adapted (`vka_shader_narrow_module`); no effect on FC 27, which has no such target ([MALI_STAGING.md](MALI_STAGING.md)) |
| 2026-12-16 | `e0d6455d` | **Base replaced: `peanuts-native/` = MaliPeanutGPT** (user decision, [ADR 0003](../decisions/0003-malipeanutgpt-base.md)) | B, malipeanutgpt `8f398251`, Lydang (on Peanuts 0.1.11 `663e598b`) | Byte-identical subtree, history merged as second parent; every earlier row's code left with the old tree (Valhall's AHB alias and BC decode removed; Valkryie's B ports replaced by MaliPeanutGPT's originals) |
| 2026-12-16 | `0a5202dd` | Application ID `dev.valkryie.android` re-applied (ADR 0002) | — | `build.gradle` keeps MaliPeanutGPT's `nxFullPackageId`, default prefix `dev.valkryie.android`, label "Valkryie Native"; `pack_worker.c` by uid; `log_digest.py` |
| 2026-12-16 | `9730801f` | Valkryie launcher icon (Valkryie local change) | — (the user's logo) | `src/peanuts/res`: adaptive foreground and monochrome PNGs, white `ic_launcher_background`, legacy mipmaps; MaliPeanutGPT's `ic_mali_launcher_foreground.png` removed; made by `scripts/make_launcher_icons.py` |
| 2026-12-16 | `8ab614ba` | Valkryie in-app branding and blue theme (Valkryie local change) | — | `Ui`/`PUi.badge`: `ic_valkryie_inapp` on white; `MainActivity`, `AboutPage`: "Valkryie Native"; `build.gradle` `nxPeanutsId` "Valkryie-Native-…"; `AboutData.REPO` this repository (+ MaliPeanutGPT credited); `bn_*` and `pn_classic_*` day/night colours blue; `BananaBackgroundView` peanuts tinted; MaliPeanutGPT's `ic_malipeanutgpt_inapp`/`_badge` PNGs removed |
| 2026-12-16 | `69381c2f` | On-screen controller and stats overlay from Peanuts Native 0.2.2.1 (Valkryie port) | Peanuts Native 0.2.2.1 `b208b0cc` (GPL-3.0-or-later, in history at `b67b29e5`) | `dev.peanuts.touch`, `Touch*` pages and editor, `dev.peanuts.overlay` with MaliPeanutGPT's power/Mali rows, `input_map.c/.h`, `nxhost_input_touch2`/`nxhost_touch_tune` and their JNI; graphics, core and in-game menu stay MaliPeanutGPT's |
| 2026-12-20 | `079b1e6e` | **MaliPeanutGPT updated to Community Preview 3.1** (user request) | B, malipeanutgpt `5fda9d8b` (6 commits after `8f398251`), Lydang | Mali staging P1–P5, BCn GPU path, `DM_VK_MALI_TBUF_ATOMIC_SSBO` (ARM driver only), Hogwarts Legacy and Sparking! ZERO profiles, Advanced Switches. Overlay build tag kept as `Prefs.buildTag` (Valkryie), not CP3.1's fixed "Community Preview 3.1" |

## Syncing upstream

```sh
git fetch --no-tags peanuts refs/tags/<tag>:refs/tags/peanuts-<tag>
git subtree pull --prefix=peanuts-native peanuts <tag>   # or: git merge -Xsubtree=peanuts-native peanuts-<tag>
git fetch --no-tags valhall main; git fetch --no-tags malipeanutgpt main
```

Update the pinned-revisions table and the log after every sync.
