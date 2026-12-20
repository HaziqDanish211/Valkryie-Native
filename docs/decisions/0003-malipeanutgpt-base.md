# ADR 0003 — MaliPeanutGPT as the code base; Valhall Native's graphics removed

- **Date:** 2026-12-16
- **Status:** Accepted (decided by the user)
- **Phase:** 2
- **Supersedes:** the code-base part of [ADR 0001](0001-foundation-and-integration-layer.md) (Peanuts Native as the shared
  base, with Foundation A and B components ported onto it)

## Context

The only device available is the user's Samsung SM-A076B (Mali-G57 MC2, Arm driver r56p0, Android 17). On it, EA SPORTS FC 27
(`0100C49025D3E000`, build `464512B3…`) was run in every configuration Phase 2 produced. The screenshots and logs are recorded
in [DEVELOPMENT_STATUS.md](../DEVELOPMENT_STATUS.md):

| Configuration | Result in FC 27 |
|---|---|
| Peanuts 0.2.2.1 + Valhall's AHB alias + Valhall's BC decode | Kits right in one run (13:42); striped or rainbow kits and missing arms and legs in later runs; main menu background black |
| … + MaliPeanutGPT's `robustBufferAccess` | Rainbow kits |
| … + MaliPeanutGPT's staging and BC path, merged onto Peanuts 0.2.2.1 | Black kits |
| … + MaliPeanutGPT's narrow integer outputs | No change: FC 27 draws into no such target |
| MaliPeanutGPT's own APK (`dev.nxnative.peanutmali.m9b4.test`, 13:10) | Complete, no visual glitch (user report) |

Taking only MaliPeanutGPT's `dm/gfx/vk_android` onto Peanuts 0.2.2.1 was tried in a scratch worktree, and it did not build.
MaliPeanutGPT's replay is written for Peanuts 0.1.11. The newer host differs in game-profile keys (`DM_GAME_*`), `mtl_*`
functions, `vka_spanix.h` and the companion readback API (eight failing objects before linking).

## Decision

The user chose:
- "focus on MaliPeanutGPT's graphics and remove Valhall Native's";
- of the two ways offered, MaliPeanutGPT's whole tree as the base.

- `peanuts-native/` is MaliPeanutGPT at `8f39825153d2` (branch `cp2-src`), byte-identical. Its history is merged as the
  second parent of `e0d6455d`, so provenance and `git subtree pull --prefix=peanuts-native malipeanutgpt <ref>` keep
  working.
- Valkryie re-applies only its own changes on top: the application ID (ADR 0002). Everything else is MaliPeanutGPT as it
  ships, including its Java launcher's Mali defaults (staging, BC decode and alias, ASTC output, classic render passes,
  `TBUF_GW=0`, robust access, ZeroFG).
- Valhall Native is no longer a code source. Its AHB alias and BC decode left with the old tree.
- Valkryie's own ports of MaliPeanutGPT components (breadcrumbs, staging, narrow outputs, robust access) are replaced by
  MaliPeanutGPT's originals. The breadcrumbs' local run-once guard is not carried over: `vka_crumb_init` is called once,
  from `init_once`.

## Consequences

- Lost with Peanuts 0.1.11 → 0.2.2.1 (1103 upstream commits): newer fixes, game profiles and companion features. A game
  that only works on the newer Peanuts may regress. Re-taking them later means merging Peanuts into MaliPeanutGPT's
  tree, which is MaliPeanutGPT's own sync problem.
- The on-device packer stage must be built from this tree (`peanuts/scripts/ondevice-stage.sh`, run with `zsh`). The
  old stage's translator and `libunoodle.so` do not match it.
- Packs prepared by the earlier APKs may be prepared again.
- Upstream sync now follows MaliPeanutGPT (remote `malipeanutgpt`), not Peanuts Native directly.

## Update, 2026-12-20

At the user's request the base moved to MaliPeanutGPT Community Preview 3.1, `5fda9d8bed6d` (merge `079b1e6e`). It is the same upstream line, 6 commits after `8f398251`, so this decision stands. The packer stage was not rebuilt: CP3.1 changes only `dm/gfx/vk_android`, the Java app, game READMEs and docs.
