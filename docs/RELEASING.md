# Releasing Valkryie Native

## The release build

1. Set the version in `VERSION` (rules in [VERSIONING.md](VERSIONING.md)), write `docs/releases/RELEASE_NOTES_<version>.md`, and commit both.
2. Run `scripts/build_release.sh`. It needs:
   - `NX_SIGN_STORE`, `NX_SIGN_ALIAS`, `NX_SIGN_PASS`: **the owner's release key**. Keep the keystore outside the repository and never commit it. The script refuses a keystore inside the repository.
   - `NX_PACK_STAGE`: the on-device packer stage.
   - Python's `fontTools`: without it the APK would show button icons in game text as `?`. The script refuses to build without it.
3. The script refuses a tree with uncommitted changes. It then runs the license check, the compatibility database check and `tests/valkryie`, builds with `-PnxRelease=true`, and checks:
   - the APK signature (`apksigner`);
   - the bundled notices;
   - `nintendo_ext.ttf`.
4. It writes these files to `dist/<version>/` (git-ignored):
   - the APK;
   - the source archive (`git archive` of the commit): the complete corresponding source the GPL requires;
   - `SHA256SUMS`;
   - `BUILD.txt`: the commit, the command, and the signing certificate's digest.
5. Run the device check ([RELEASE_CHECKLIST.md](RELEASE_CHECKLIST.md)) on the release APK. Then the owner publishes the APK and the source archive together. The script publishes nothing.

## Differences from the upstream release

- The APK is named `valkryie-native-<version>.apk`, not `peanuts-native-…`.
- The upstream's release required its private "prewarm seeds" (`peanuts/prewarm-sha256.tsv`, captured on its devices) for 26 games. Those are not Valkryie's. A Valkryie release makes the seeds as a dev build does. The private ones are used only when `PN_PREWARM_SEEDS` names a folder that holds them.
- A release is not debuggable, and adb control is off by default (`NX_RELEASE`).

## Moving from a dev build to a release

A dev build is signed with the debug key; a release is signed with the owner's key. **Android will not install one over the other.** Moving between them means uninstalling first, and uninstalling **deletes the app's data**: settings, prepared games, and the saves under `Android/data/dev.valkryie.android.valkryie/files/saves/`. Copy the saves somewhere else before uninstalling.
