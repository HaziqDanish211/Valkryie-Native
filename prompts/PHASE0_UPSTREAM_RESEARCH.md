# Phase 0 — Upstream Research

## Objective

Deliver an evidence-based recommendation for Valkryie Native's foundation and integration strategy before any application implementation begins. The repository is intentionally at a pre-implementation stage. Research only: do not write application code, create fake source files, clone upstreams, or merge repositories in this phase.

Read `CLAUDE.md`, `README.md`, and `docs/DEVELOPMENT_STATUS.md` first. The README identifies Valhall Native and MaliPeanutGPT as primary upstream candidates and lists related projects, including Peanuts Native, DroidPlay Core, SwitchUNative, nxnative-android, nx2android, nxnative, Banana Native, Mesa, Vulkan, and ValkyrieVK. Investigate the listed projects, prioritizing repository-level research for the relevant Android emulator candidates and technical ecosystem research where appropriate. ValkyrieVK is a separate driver project, not Valkryie Native.

## Research Tasks

For each relevant candidate:

1. Inspect the canonical repository, default branch, recent activity, release/tag history, contributors, open development signals, and source tree. Separate current evidence from stale documentation and historical claims.
2. Identify languages, application/runtime architecture, Android entry points, supported Android/ABI targets, and relevant emulator subsystems.
3. Identify build systems and versions, including Gradle, Android Gradle Plugin, Kotlin/Java, NDK, CMake, native toolchains, submodules, and external dependencies as applicable.
4. Assess build reproducibility and current development status. Report successful builds only when actually run; otherwise state what was inspected and what remains unverified.
5. Locate license files and notices. Assess relevant license and attribution obligations for source and binary redistribution; do not infer a license from repository descriptions or a single unrelated file.
6. Map reusable components and their provenance. Identify overlapping implementations, incompatible assumptions, dependency/version conflicts, package/resource/native-symbol collisions, and likely adaptation boundaries.
7. Assess device/GPU/driver assumptions and the relationship to Vulkan and Mali ecosystems. Do not claim compatibility without evidence.
8. For the primary candidates, compare what is suitable for reuse, what should remain upstream, and what should not be integrated. Explain whether a single-base fork, selective component integration, or another architecture best fits the verified evidence and the README's dual-upstream direction.

Do not treat every listed project as suitable for merging. Investigate ValkyrieVK only as a distinct, potentially related driver project. Do not copy upstream source during research.

## Required Deliverables

Create a detailed report at `docs/research/UPSTREAM_RESEARCH.md` containing:

- Executive summary and recommendation.
- Candidate-by-candidate findings and source links.
- Language, architecture, build, dependency, Android, and development-status comparison.
- License/attribution review with exact license identifiers and paths where verified; flag anything requiring legal review.
- Component reuse matrix, with provenance and integration boundaries.
- Compatibility conflicts, technical risks, unresolved questions, and confidence levels.
- A practical implementation roadmap with dependencies, validation gates, and explicit non-goals.
- Research date and the repository branches/commit identifiers or release versions inspected.

Use a table where it improves comparison. Cite direct source evidence (repository files, release pages, commits, official project docs) for material claims. Clearly distinguish verified facts, reasoned assessment, and unknowns. Never fabricate findings or say a build passed unless it was run and its result is recorded.

Update `docs/DEVELOPMENT_STATUS.md` with the research result, date, verification performed, blockers, and recommended next action. Do not mark the research complete until the report contains the required evidence and comparison. Leave implementation out of scope.

## Completion Gate

Phase 0 is complete only when the report and status record are present, evidence-backed, and reviewed for licensing and integration risks. Present a concise recommendation and explain why it is better supported than alternatives. Do not begin Phase 1 in the same pass unless explicitly asked to continue after presenting the findings.
