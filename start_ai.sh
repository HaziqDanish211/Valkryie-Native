#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd -P)"

if ! PROJECT_ROOT="$(git -C "$SCRIPT_DIR" rev-parse --show-toplevel 2>/dev/null)"; then
    printf 'Error: cannot locate the Valkryie Native Git repository from %s.\n' "$SCRIPT_DIR" >&2
    exit 1
fi
PROJECT_ROOT="$(cd -- "$PROJECT_ROOT" && pwd -P)"

if [[ ! -f "$PROJECT_ROOT/CLAUDE.md" || ! -f "$PROJECT_ROOT/README.md" ]]; then
    printf 'Error: %s does not contain the expected Valkryie Native project files.\n' "$PROJECT_ROOT" >&2
    exit 1
fi

if ! CURRENT_ROOT="$(git -C "$PWD" rev-parse --show-toplevel 2>/dev/null)"; then
    printf 'Error: run this script from inside the Valkryie Native repository.\n' >&2
    printf 'Expected repository: %s\n' "$PROJECT_ROOT" >&2
    exit 1
fi
CURRENT_ROOT="$(cd -- "$CURRENT_ROOT" && pwd -P)"

if [[ "$CURRENT_ROOT" != "$PROJECT_ROOT" ]]; then
    printf 'Error: current directory is in a different Git repository.\n' >&2
    printf 'Expected repository: %s\n' "$PROJECT_ROOT" >&2
    printf 'Current repository:  %s\n' "$CURRENT_ROOT" >&2
    exit 1
fi

if ! command -v claude >/dev/null 2>&1; then
    printf 'Error: Claude Code CLI was not found (expected the `claude` command).\n' >&2
    printf 'Install Claude Code using its official instructions, then run ./start_ai.sh again.\n' >&2
    exit 127
fi

printf 'Starting Claude Code for Valkryie Native\n'
printf 'Project root: %s\n' "$PROJECT_ROOT"
cd -- "$PROJECT_ROOT"

exec claude \
    "Read CLAUDE.md, README.md, and prompts/PHASE0_UPSTREAM_RESEARCH.md. Check docs/DEVELOPMENT_STATUS.md and the repository evidence; do not assume Phase 0 or Phase 1 is complete. Begin Phase 0 upstream research as described in the prompt. Do not write application code, clone repositories, or merge upstreams during Phase 0."
