# Phase 1 — Foundation Establishment

## Entry Gate

Do not begin until Phase 0 is complete and `docs/research/UPSTREAM_RESEARCH.md` contains the evidence-backed findings, comparison, license review, and recommendation. Read `CLAUDE.md`, `README.md`, the Phase 0 report, and `docs/DEVELOPMENT_STATUS.md`. If the gate is unmet, return to Phase 0; do not assume it is complete.

## Objective

Establish a maintainable repository foundation that follows the verified Phase 0 recommendation. This phase is about selecting and integrating an appropriate foundation, not implementing application features.

## Requirements

- Revalidate the chosen upstream's current branch, commit, build instructions, compatibility, license, and attribution before importing or adapting it.
- Consider the dual-upstream goal in `README.md` without assuming that full repository merges are appropriate. Integrate selectively and document why components are included, deferred, retained upstream, or rejected.
- Preserve upstream history and attribution where appropriate. Never overwrite existing Valkryie Native or user work. Keep provenance discoverable for every imported component.
- Obtain user approval before a major upstream replacement, destructive operation, irreversible history change, or action that could overwrite user changes.
- Use a reproducible acquisition/integration method suited to the evidence (for example a fork, submodule, subtree, or carefully tracked selective import); explain the choice and its trade-offs rather than adopting a method by default.
- Establish only the minimum justified build and module structure. Do not add unrelated UI, feature stubs, generated placeholder source, or speculative modules.
- Keep Valkryie Native-specific code separate from upstream code where practical, and record upstream revisions and local modifications.
- Build and test the resulting foundation where possible. Report exact commands, outcomes, and remaining gaps. Never hide failures.
- Update relevant documentation, license notices, integration records, and `docs/DEVELOPMENT_STATUS.md`.

## Completion Gate

Phase 1 is complete only when the foundation and provenance are documented, required notices are preserved, and available build/test checks have been run and reported. Record outstanding incompatibilities and the next Phase 2 work. Do not claim the emulator or application is complete.
