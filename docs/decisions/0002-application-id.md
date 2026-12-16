# ADR 0002 — Application ID `dev.valkryie.android`

- **Date:** 2026-12-16
- **Status:** Accepted (decided by the user)
- **Phase:** 2

## Context

The imported Peanuts Native build installs as `dev.nxnative.android`, or `dev.nxnative.android.<suffix>` for development
builds (`-PnxApp`/`-PnxAppId`, `peanuts-native/android/app/build.gradle`). Under that ID a Valkryie APK competes with
Peanuts Native and other nxnative forks for the same Android package. It could replace or be replaced by their
installs, and with `-PnxAppId=peanuts` Peanuts' updater would offer Peanuts releases over it. The user asked for the
application ID to carry the project's name.

## Decision

- Release ID `dev.valkryie.android`; development builds `dev.valkryie.android.<suffix>` (the baseline APK:
  `dev.valkryie.android.valkryiebaseline`). `native` cannot be used: it is a Java keyword, which Android does not allow
  as a segment of an application ID.
- Only the `applicationId` changes. The Java `namespace` stays `dev.nxnative.android`. Upstream's classes keep their
  packages, and every `Class.forName("dev.nxnative.android.…")` call keeps working. Manifest entries use
  `${applicationId}` (permissions, providers, aliases, the URL scheme) and follow automatically.
- App label and branding are not part of this decision.

## Code that depended on the old ID

| Place | Dependency | Handling |
|---|---|---|
| `dm/peanuts/pack_worker/pack_worker.c` `game_running()` | Found the app's `:game` process by the text `dev.nxnative.android` in its command line, to move a running pack build onto the little cores (upstream measured 95 °C on the SoC without it) | Now matches a `:game` process owned by this app's uid, so any application ID works. Test: `dm/tools/tests/test_pack_worker_game.py` (the old code fails it under the new ID) |
| `dm/tools/log_digest.py` `OURS` | Kept logcat lines naming `dev.nxnative.android` | Also keeps `dev.valkryie.android` |
| `Updater.java:112` | Asks Peanuts' GitHub releases only when the ID is `dev.nxnative.android.peanuts` | Unchanged. A Valkryie build never matches, so Peanuts releases are never offered over it (intended) |
| `peanuts/scripts/kits.py`, `home_layout.py`, `incremental-check.py` | Default to Peanuts' test-app IDs for adb work | Unchanged; pass `--app dev.valkryie.android.<suffix>` |
| Upstream docs and game notes (`Android/data/dev.nxnative.android/…`) | Describe Peanuts' paths | Unchanged upstream text; for a Valkryie build read `Android/data/dev.valkryie.android[.<suffix>]/…` |

## Consequences

- A Valkryie APK installs beside Peanuts Native and other nxnative forks. It cannot update their installs, and they
  cannot update it. Its app data (`Android/data/dev.valkryie.android…`) is separate. No Valkryie build had been
  released, so no user data moves.
- Porting from Foundations A and B must check new code for hard-coded `dev.nxnative.android` package strings, as
  opposed to Java class names.
