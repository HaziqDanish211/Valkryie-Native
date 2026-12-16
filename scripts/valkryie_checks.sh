#!/usr/bin/env bash
# Valkryie Native's regression checks (docs/integration/BOUNDARIES.md). Run before each commit that touches peanuts-native/.
#   scripts/valkryie_checks.sh          the Valkryie checks, the theme checks and the native input test (needs clang and make)
#   scripts/valkryie_checks.sh --quick  the Valkryie checks only (standard-library Python, under a second)
# Installs nothing. Exits non-zero when a check fails.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"
PY="${PYTHON:-python3}"

echo "== Valkryie regression checks (tests/valkryie)"
"$PY" -m unittest discover -s tests/valkryie

[ "${1:-}" = "--quick" ] && exit 0

echo "== Theme colours and contrast (peanuts-native/peanuts/tests/test_themes.py)"
(cd peanuts-native && "$PY" -m unittest peanuts.tests.test_themes)

echo "== Native input: touch feel and layouts (peanuts-native/dm/host/tests t_android_input)"
if command -v clang >/dev/null && command -v make >/dev/null; then
    OUT="$(mktemp -d)"
    trap 'rm -rf "$OUT"' EXIT
    make -s -C peanuts-native/dm/host/tests B="$OUT" "$OUT/t_android_input"
    "$OUT/t_android_input"
else
    echo "skipped: clang or make is missing" >&2
fi
echo "== all checks passed"
