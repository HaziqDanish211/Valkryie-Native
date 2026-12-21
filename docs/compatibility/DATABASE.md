# Compatibility database

Written by `scripts/compat_db.py` from [reports/](reports/): do not edit by hand. The format and the levels are in [REPORT_FORMAT.md](REPORT_FORMAT.md),
and the issue IDs in [KNOWN_ISSUES.md](KNOWN_ISSUES.md).

- **Verified:** a maintainer checked the evidence, and the run used no experimental part.
- **Experimental:** the tester's word only, or a run on an experimental part (custom driver, Mali staging path).
- A frame rate is measured only in a report with checked evidence. Every other figure is the tester's, not confirmed.
- A game or device not listed here is **untested**.

Reports: 1.

| Game | Status | Level | Device | Driver | Settings | Frame rate | Issues | Date | Report |
|---|---|---|---|---|---|---|---|---|---|
| EA SPORTS FC 27 (`0100C49025D3E000`), update v524288 (1.8d) | Playable | Experimental (Mali staging path) | Samsung SM-A076B, Mali-G57 MC2, Android 17 (SDK 37) | System driver (Arm r56p0) | Handheld, cap 60 | Measured: median 20.8, p10 12.8 (the game log's [vk] fps: lines, menus, load and a match, 266 s) | [KI-1](KNOWN_ISSUES.md#ki-1-no-placed-memory-maps-on-arms-mali-driver-mali-staging-path), [KI-2](KNOWN_ISSUES.md#ki-2-thermal-throttling-in-long-sessions), [KI-3](KNOWN_ISSUES.md#ki-3-swapping-when-loading-a-match-on-8-gb-phones-or-smaller) | 2026-12-20 | [0100C49025D3E000_SM-A076B_2026-12-20.txt](reports/0100C49025D3E000_SM-A076B_2026-12-20.txt) |
