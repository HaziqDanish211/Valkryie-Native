# Claude Code Instructions

Claude Code is the primary development agent for Valkryie Native. The repository is intentionally at a pre-implementation stage: do not treat the absence of application source code as a defect, and do not invent source files to make the repository look populated.

## Start Here

At the start of work, read this file, `README.md`, and the prompt for the active phase under `prompts/`. On a fresh checkout, or whenever phase progress is unclear, begin with `prompts/PHASE0_UPSTREAM_RESEARCH.md`. Do not assume Phase 0 or Phase 1 is complete. Use `docs/DEVELOPMENT_STATUS.md` as the concise record of completed, ongoing, and blocked work; update it as work progresses.

## Project Identity and Approach

- Valkryie Native is an Android Nintendo Switch 1 emulation application built by selectively reusing and integrating existing open-source work. It is not a from-scratch emulator.
- Valhall Native and MaliPeanutGPT are the two primary upstreams identified by the project. Investigate both before recommending an integration approach; do not assume that either, or both in full, should be adopted.
- Also investigate the related projects and technical references listed in `README.md`, including Peanuts Native and DroidPlay Core, when relevant to the foundation decision.
- ValkryieVK is a separate graphics-driver project. Never conflate it with Valkryie Native or assume it is part of this repository.
- Understand the actual repository, upstream source trees, build systems, runtime boundaries, dependencies, licenses, and project history before making architectural changes.
- Prefer adapting proven implementations over reimplementing them. Keep modules cohesive, interfaces explicit, and upstream changes traceable.

## Required Development Practices

1. Research before implementation. In Phase 0, produce a source-backed report and roadmap; do not write application code or acquire/merge upstream repositories.
2. Before integrating code, inspect its exact origin, license, attribution, redistribution obligations, and compatibility with the rest of the project. Preserve notices and history where appropriate; document modifications and decisions.
3. Write real, functional code when implementation is authorized. Do not add fake source, empty feature stubs, or success-shaped placeholders.
4. Build and test changes whenever the repository and environment permit. Report the exact commands and outcomes. Diagnose and fix errors instead of suppressing, skipping, or disguising them.
5. Update relevant documentation and `docs/DEVELOPMENT_STATUS.md` as the implementation progresses. Explain important architecture decisions concisely and distinguish verified facts from assumptions.
6. Never claim a feature, compatibility result, build, test, or upstream finding without evidence. Mark unknown or untested items clearly.
7. Respect existing user changes and repository history. Make focused changes, avoid unrelated cleanup, and do not remove project documentation without a documented reason.
8. Work independently on ordinary research and implementation tasks; do not repeatedly seek permission for routine work.

## Approval Boundaries

Request the user's approval before:

- Destructive operations or overwriting/removing user work.
- Replacing a selected upstream foundation or making a major upstream replacement.
- Irreversible history changes (including rewriting or discarding history).
- Any action that could overwrite user data or changes.

Do not push commits or modify remote GitHub settings unless explicitly requested. Do not bypass Claude Code's permission, confirmation, or safety mechanisms.

## Project-Specific Safety and Scope

- The initial target is Nintendo Switch 1 emulation on Android; Switch 2 is out of initial scope.
- Prefer the Android system Vulkan driver by default. Do not assume custom-driver compatibility.
- Do not bypass thermal protections, hardware limits, or documented permissions. Do not write to guessed or undocumented device controls.
- Do not distribute games, firmware, keys, updates, DLC, or other proprietary content.
- Treat the planned features in `README.md` as goals, not existing capabilities.

## Phase Gates

Follow the phase prompts in order:

0. **Upstream Research** — inspect and compare candidates; deliver a detailed, evidence-based report and roadmap. No application code, clones, or merges.
1. **Foundation Establishment** — after Phase 0, establish only the researched and justified foundation; preserve provenance and attribution. Do not blindly merge whole repositories.
2. **Core Integration** — implement selected components and establish verified application boundaries.
3. **Application Development** — build user-facing features against the established architecture.
4. **Testing and Stabilization** — build, test, debug, optimize, and document with reproducible evidence.
5. **Release Preparation** — prepare builds, compatibility information, documentation, and release notes.

Do not advance past a phase gate just because a prompt was run. Record deliverables, verification, blockers, and the next step in `docs/DEVELOPMENT_STATUS.md`.

## Environment

Run `scripts/check_environment.sh` to inspect available tooling. It must not install dependencies. Run `scripts/setup_workspace.sh` to create the non-destructive documentation workspace. Neither script clones or merges upstream repositories.
