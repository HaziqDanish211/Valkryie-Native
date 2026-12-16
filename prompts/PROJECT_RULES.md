# Valkryie Native Project Rules

## Product and Repository

- Valkryie Native is an Android Nintendo Switch 1 emulation application project built through fork-based and selective upstream integration; it is not being built from scratch.
- The repository may intentionally contain no application source until research and foundation selection are complete.
- Valhall Native and MaliPeanutGPT are primary candidates named by the README. Research compatibility, architecture, activity, dependencies, and licensing before selecting or integrating either.
- Peanuts Native, DroidPlay Core, and other listed projects are research candidates, not approved dependencies or merge targets.
- ValkyrieVK is a separate graphics-driver project. Keep its identity, repository, and release lifecycle distinct.

## Source, Licensing, and Architecture

- Prefer real, maintained upstream implementations over reimplementation when compatible and legally reusable.
- Inspect the specific license and notices for every component; preserve copyright, attribution, license texts, and required source obligations.
- Do not blindly merge full repositories. Keep boundaries modular, integration decisions documented, and imported source traceable to upstream revisions.
- Understand existing architecture and build requirements before changes. Avoid speculative modules and fake implementations.
- Never overwrite user work. Ask before destructive operations, major upstream replacements, irreversible history changes, or potentially overwriting actions.

## Quality and Claims

- Build and test actual implementations whenever possible; report commands and results accurately.
- Diagnose failures instead of hiding them. Make error states visible; do not claim unverified success.
- Keep documentation and `docs/DEVELOPMENT_STATUS.md` current. Clearly identify completed, ongoing, blocked, planned, and unverified work.
- Do not remove documentation without a justified, documented reason.
- Do not create `AGENTS.md`; Claude Code instructions belong in `CLAUDE.md`.
- Do not push commits or change remote GitHub settings unless the user explicitly requests it.

## Safety and Legal Scope

- Prefer Android's system Vulkan driver by default; only expose optional driver integrations when their compatibility is established.
- Never bypass Android/vendor thermal controls or hardware limits, write guessed device settings, or assume root availability.
- Do not distribute copyrighted games, firmware, keys, updates, DLC, or proprietary system files.
- Treat README feature lists as plans unless implementation and testing evidence establish otherwise.
