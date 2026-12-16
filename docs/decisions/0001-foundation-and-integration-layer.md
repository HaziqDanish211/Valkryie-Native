# ADR 0001 — Dual foundations through a Peanuts-based integration layer

- **Date:** 2026-12-16
- **Status:** Accepted
- **Phase:** 1

## Context

Phase 0 (`docs/research/UPSTREAM_RESEARCH.md`) verified the following:
- Valhall Native and MaliPeanutGPT are both forks of Peanuts Native, taken at different upstream versions.
- Their Mali patches edit the same files.
- Valhall has no upstream history and a release/source mismatch.

The user set the target architecture:
- **Foundation A (Valhall Native):** Mali optimisation, game profiles, HUD, diagnostics.
- **Foundation B (MaliPeanutGPT):** stock-driver compatibility, Vulkan workarounds, Mali tuning.
- **Valkryie Integration Layer:** selects the best of both and builds one APK.

## Decision

1. **Integration-layer base.** The base is the code A and B share: Peanuts Native at `v0.2.2.1-1`. It was imported unchanged with full history as a git subtree under `peanuts-native/`.
2. **Foundations tracked as remotes.** A and B are git remotes (`valhall`, `malipeanutgpt`) with pinned local tags. Their components enter only as attributed commits, listed in `docs/integration/FOUNDATIONS.md`.
3. **One implementation where A and B overlap.** Where both solve the same problem (BC/ASTC texture handling), exactly one implementation is adopted, chosen by device evidence on the Android system Vulkan driver.
4. **Licence.** The repository is GPL-3.0-or-later (root `LICENSE` and `NOTICE`), because the foundation code and every APK built from it are GPL-3.0-or-later as a whole.
5. **Rejected.** Valhall's bundled prebuilt malisx2 driver and its default custom-driver activation (no corresponding source; violates system-driver-first).

## Consequences

- Both foundations contribute on equal terms, and neither tree overwrites the other.
- Upstream Peanuts fixes can be pulled with `git subtree pull`.
- A's and B's patches must be ported forward:
  - Valhall's from Peanuts 0.2.0;
  - MaliPeanutGPT's from Peanuts 0.1.11/0.2.1.

  That adds conflict work in Phase 2, which is accepted.
- Upstream maintainer scripts that rely on the git top level need wrappers (FOUNDATIONS.md, "Known incompatibilities").
