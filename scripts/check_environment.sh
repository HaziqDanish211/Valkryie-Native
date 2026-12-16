#!/usr/bin/env bash
set -u

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd -P)"
PROJECT_ROOT="$(cd -- "$SCRIPT_DIR/.." && pwd -P)"
missing=0

ok() {
    printf '[ OK ] %s\n' "$1"
}

warn() {
    printf '[MISSING] %s\n' "$1"
    missing=$((missing + 1))
}

printf 'Valkryie Native development environment\n'
printf 'Project root: %s\n\n' "$PROJECT_ROOT"

for tool in git claude java curl unzip python3; do
    if command -v "$tool" >/dev/null 2>&1; then
        ok "$tool: $(command -v "$tool")"
    else
        warn "$tool is not installed or not on PATH"
    fi
done

if command -v java >/dev/null 2>&1; then
    java_version="$(java -version 2>&1 | sed -n '1p')"
    printf '       Java version: %s\n' "$java_version"
fi

if [[ -x "$PROJECT_ROOT/gradlew" ]]; then
    ok 'Gradle: project Gradle wrapper is executable'
elif command -v gradle >/dev/null 2>&1; then
    ok "Gradle: $(command -v gradle)"
else
    warn 'Gradle is unavailable (no executable ./gradlew or gradle command)'
fi

sdk_found=0
if [[ -n "${ANDROID_HOME:-}" && -d "$ANDROID_HOME" ]]; then
    ok "ANDROID_HOME points to an existing directory: $ANDROID_HOME"
    sdk_found=1
elif [[ -n "${ANDROID_HOME:-}" ]]; then
    warn "ANDROID_HOME is set, but the directory does not exist: $ANDROID_HOME"
else
    printf '[INFO] ANDROID_HOME is not set\n'
fi

if [[ -n "${ANDROID_SDK_ROOT:-}" && -d "$ANDROID_SDK_ROOT" ]]; then
    ok "ANDROID_SDK_ROOT points to an existing directory: $ANDROID_SDK_ROOT"
    sdk_found=1
elif [[ -n "${ANDROID_SDK_ROOT:-}" ]]; then
    warn "ANDROID_SDK_ROOT is set, but the directory does not exist: $ANDROID_SDK_ROOT"
else
    printf '[INFO] ANDROID_SDK_ROOT is not set\n'
fi

if [[ "$sdk_found" -eq 0 ]]; then
    warn 'Android SDK not found through ANDROID_HOME or ANDROID_SDK_ROOT'
else
    sdk_path="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
    if [[ -x "$sdk_path/platform-tools/adb" ]]; then
        ok 'Android adb is available in the configured SDK'
    else
        printf '[INFO] Android adb was not found under the selected SDK path\n'
    fi
    if [[ -x "$sdk_path/cmdline-tools/latest/bin/sdkmanager" ]]; then
        ok 'Android sdkmanager is available in the configured SDK'
    else
        printf '[INFO] Android sdkmanager was not found under cmdline-tools/latest\n'
    fi
fi

for tool in cmake ninja make zip; do
    if command -v "$tool" >/dev/null 2>&1; then
        ok "$tool: $(command -v "$tool")"
    else
        printf '[OPTIONAL] %s is not installed or not on PATH\n' "$tool"
    fi
done

printf '\n'
if [[ "$missing" -eq 0 ]]; then
    printf 'Environment check passed; no required tools were missing.\n'
    exit 0
fi

printf 'Environment check found %d missing item(s). Nothing was installed.\n' "$missing"
exit 1
