# Development Workflow

Use this workflow for ordinary research, implementation, testing, and maintenance.

1. Read `CLAUDE.md`, `README.md`, `docs/DEVELOPMENT_STATUS.md`, and the prompt for the active phase.
2. Inspect the actual repository state, relevant source, and user changes before editing. Treat the absence of application source before foundation selection as intentional.
3. Check phase gates. If Phase 0 is not documented as complete, start with `prompts/PHASE0_UPSTREAM_RESEARCH.md`; do not assume prior completion.
4. Form a small, evidence-based change plan. Ask for approval only at the boundaries in `CLAUDE.md`; ordinary work should proceed independently.
5. Make the smallest maintainable change that addresses the task. Reuse verified upstream functionality, preserve provenance and notices, and avoid unrelated refactors.
6. Run targeted builds/tests and relevant checks. If a check cannot run, explain why. Fix errors caused by the change; do not suppress failures or report unrun checks as passing.
7. Update relevant documentation and the status record. Separate completed, ongoing, and blocked work; include evidence and next action.
8. Summarize changed files, key decisions, and actual validation results concisely.

Never claim a planned feature is implemented, a build succeeds, or a device/game is compatible without verification. Do not distribute proprietary games, keys, firmware, updates, or DLC.
