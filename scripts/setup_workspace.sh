#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd -P)"
PROJECT_ROOT="$(cd -- "$SCRIPT_DIR/.." && pwd -P)"

if ! REPOSITORY_ROOT="$(git -C "$PROJECT_ROOT" rev-parse --show-toplevel 2>/dev/null)"; then
    printf 'Error: %s is not inside a Git repository.\n' "$PROJECT_ROOT" >&2
    exit 1
fi
REPOSITORY_ROOT="$(cd -- "$REPOSITORY_ROOT" && pwd -P)"
if [[ "$REPOSITORY_ROOT" != "$PROJECT_ROOT" ]]; then
    printf 'Error: expected project root %s, but Git reports %s.\n' "$PROJECT_ROOT" "$REPOSITORY_ROOT" >&2
    exit 1
fi

mkdir -p "$PROJECT_ROOT/docs/research" "$PROJECT_ROOT/docs/decisions"

printf 'Workspace prepared for Valkryie Native.\n'
printf 'Created or confirmed: docs/research/ and docs/decisions/\n'
printf 'No dependencies were installed and no upstream repositories were cloned or merged.\n'
printf 'Run scripts/check_environment.sh to inspect development tooling.\n'
