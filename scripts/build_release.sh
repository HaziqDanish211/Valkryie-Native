#!/bin/sh
# Valkryie Native release build (README Phase 8; docs/RELEASING.md). Builds the signed release APK of the VERSION file from a clean, committed tree, checks
# it, and writes into dist/<version>/:
#   valkryie-native-<version>.apk           the APK (signed with the key NX_SIGN_STORE / NX_SIGN_ALIAS / NX_SIGN_PASS name: the owner's, never committed)
#   valkryie-native-<version>-source.tar.gz  the complete corresponding source (git archive of the commit), which the GPL asks to offer with the APK
#   SHA256SUMS                               both files' SHA-256
#   BUILD.txt                                the commit, the build command, the tools, apksigner's certificate digest
# It publishes nothing: uploading a release is the owner's step.
set -eu
ROOT=$(cd "$(dirname "$0")/.." && pwd)
cd "$ROOT"
VERSION=$(tr -d ' \n' < VERSION)
: "${NX_SIGN_STORE:?NX_SIGN_STORE: the release keystore (kept outside the repository)}"
: "${NX_SIGN_ALIAS:?NX_SIGN_ALIAS: the key alias}"
: "${NX_SIGN_PASS:?NX_SIGN_PASS: the key password}"
: "${NX_PACK_STAGE:?NX_PACK_STAGE: the on-device packer stage (peanuts-native/android/ondevice/build.sh)}"
case "$NX_SIGN_STORE" in "$ROOT"/*) echo "the keystore must live outside the repository" >&2; exit 1 ;; esac
if [ -n "$(git status --porcelain)" ]; then echo "the tree has changes: commit them first, so the source archive is the APK's source" >&2; exit 1; fi
python3 -c 'import fontTools' 2>/dev/null || { echo "fontTools is missing: the APK would draw button icons in game text as ? (pip install fonttools)" >&2; exit 1; }
python3 scripts/check_licenses.py --check
python3 scripts/compat_db.py --check
python3 -m unittest discover -s tests/valkryie
COMMIT=$(git rev-parse HEAD)
OUT="$ROOT/dist/$VERSION"
rm -rf "$OUT"; mkdir -p "$OUT"
(cd peanuts-native/android/app && ./gradlew --no-daemon apk -PnxApp=peanuts -PnxAppId=valkryie -PnxLabel="Valkryie Native" -PnxRelease=true -PnxPackStage="$NX_PACK_STAGE")
APK=peanuts-native/android/app/out/valkryie-native-$VERSION.apk
SDK=${ANDROID_HOME:-$HOME/android-sdk}
SIGNER=$(ls -d "$SDK"/build-tools/*/apksigner | sort -V | tail -1)
"$SIGNER" verify "$APK"
CERT=$("$SIGNER" verify --print-certs "$APK" | sed -n 's/^Signer #1 certificate SHA-256 digest: //p')
unzip -l "$APK" | grep -q 'assets/notices/Valkryie Native LICENSE.txt' || { echo "the APK carries no license notices" >&2; exit 1; }
unzip -l "$APK" | grep -q 'assets/fonts/nintendo_ext.ttf' || { echo "the APK has no nintendo_ext.ttf" >&2; exit 1; }
cp "$APK" "$OUT/"
git archive --format=tar.gz --prefix="valkryie-native-$VERSION/" -o "$OUT/valkryie-native-$VERSION-source.tar.gz" "$COMMIT"
(cd "$OUT" && sha256sum "valkryie-native-$VERSION.apk" "valkryie-native-$VERSION-source.tar.gz" > SHA256SUMS)
{
  echo "Valkryie Native $VERSION"
  echo "commit: $COMMIT"
  echo "command: ./gradlew --no-daemon apk -PnxApp=peanuts -PnxAppId=valkryie -PnxLabel=\"Valkryie Native\" -PnxRelease=true -PnxPackStage=<stage>"
  echo "signing certificate SHA-256: $CERT"
  echo "java: $(java -version 2>&1 | head -1)"
  echo "apksigner: $SIGNER"
} > "$OUT/BUILD.txt"
cat "$OUT/SHA256SUMS"
echo "release files in dist/$VERSION/"
