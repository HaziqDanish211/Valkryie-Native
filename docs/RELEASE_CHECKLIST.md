# Release checklist

Fill in one copy of this list for each release in its notes. Each line needs a result or "not done"; nothing is ticked on assumption.

## In the repository

- [ ] `python3 -m unittest discover -s tests/valkryie`: OK
- [ ] `python3 scripts/check_licenses.py --check` and `python3 scripts/compat_db.py --check`: ok
- [ ] The upstream suites, compared with the previous release's commit (the same failures, no new ones):
  - [ ] `peanuts-native/peanuts/tests/test_*.py`, each script run on its own;
  - [ ] `python3 -m unittest discover -s dm/tools/tests -p 'test_*.py'` (in `peanuts-native/`).
- [ ] `scripts/build_release.sh`: done, with `SHA256SUMS` and `BUILD.txt` kept

## On a device (name it: model, GPU, Android, driver)

- [ ] The release APK installs (on a phone without a debug build: see RELEASING.md)
- [ ] The setup, keys and game folder work
- [ ] A game is prepared and plays for at least 5 minutes, with the overlay on. Record the frame rate from the log, the thermal status and whether it crashed
- [ ] Mali Compatibility Center, Write a game report, Export diagnostics, and Licenses and notices all open and work
- [ ] The log's build line names the release (`Valkryie-Native-<version>`, without `-dev`)
