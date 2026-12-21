# Known issues and troubleshooting

Reports name these by ID in their `issues:` line (see [REPORT_FORMAT.md](REPORT_FORMAT.md)). `scripts/compat_db.py` rejects a report that names an ID not listed here. Add an issue only when a run has shown it, and link the evidence.

## KI-1: No placed memory maps on Arm's Mali driver (Mali staging path)

- **Seen:** on the SM-A076B, system driver Arm r56p0 (`memory.placedProbe`: remap failed; no exported-memory alias). Details: [SM-A076B.md](SM-A076B.md).
- **Effect:** games draw through the Mali shadow/staging buffers. This path is experimental and slower than placed memory maps. The readiness check says WARN, not PASS.
- **Troubleshooting:**
  - Open Help › Mali Compatibility Center: "Drawing path" shows which path the picked driver takes.
  - A PanVK driver advertises placed maps, but on this phone it drew FC 27 slower (one unmatched run). The system driver stays the default.

## KI-2: Thermal throttling in long sessions

- **Seen:** the SM-A076B, 2026-12-21: about 40 minutes, Android thermal status 2 throughout and 3 (Severe) for 395 s. The median frame rate was about half that of a short run.
- **Effect:** the frame rate falls as the phone heats. The app does not bypass thermal limits, and will not.
- **Troubleshooting:**
  - Watch the overlay's "Thermal" row (Settings › Graphics › Overlay).
  - Play unplugged if charging heats the phone, lower the frame cap, use Handheld, and let the phone cool between sessions.

## KI-3: Swapping when loading a match on 8 GB phones or smaller

- **Seen:** FC 27 on the SM-A076B: 1000 to 4300 major page faults in one frame while loading into a match.
- **Effect:** long pauses (frames over 250 ms) while loading.
- **Troubleshooting:** close other apps before playing. Handheld uses less memory than Docked.

## General troubleshooting

1. **The game does not start.** Run Help › Readiness check and read the line it marks FAIL.
2. **Nothing draws, or the graphics are wrong.**
   - Open the Mali Compatibility Center and check the drawing path.
   - Run the Graphics self-test.
   - Go back to the system driver if a custom driver is picked.
3. **A crash.** Share the log (Help › Share log) with the report; a report without a log stays "unreviewed".
