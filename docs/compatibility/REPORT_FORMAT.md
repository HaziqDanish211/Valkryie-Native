# Compatibility report format 1

A compatibility report records one game on one device and one setup, with the evidence for it. The app writes this format (Help › Mali Compatibility Center › Write a game report), and the repository keeps reports in [reports/](reports/). `scripts/compat_db.py` checks them and writes [DATABASE.md](DATABASE.md). The app's `GameReport` and the script apply the same rules, and `tests/valkryie` checks both.

## Layout

- The first line is `Valkryie Native compatibility report`.
- Each following line is `key: value`, in the order listed below.
- A value is a single line.
- Blank lines and lines that start with `#` are ignored.
- Repository file name: `<title ID>_<device model>_<YYYY-MM-DD>.txt`.

| Key | Required | What |
|---|---|---|
| `format` | yes | `1` |
| `date` | yes | The run's date, `YYYY-MM-DD` |
| `game.title`, `game.id` | yes | The game's name and its 16-digit title ID |
| `game.version` | | The update or version that was played |
| `status` | yes | One of the seven labels below |
| `evidence` | yes | `verified`, `unreviewed` or `none` (below) |
| `evidence.source` | for `verified` | What was checked: the log, the run's record, the tester's report of the screen |
| `evidence.log` | | The game log's file name (`<title ID>-<date>-<time>.log`) the app read for this report |
| `device.model`, `device.gpu`, `device.android` | yes | Android's model name (`Build.MODEL`), the GPU, and the Android version |
| `device.name`, `device.soc` | | The device's full name and its SoC |
| `runtime.app` | yes | Valkryie Native's version and build |
| `runtime.host` | | The emulation base |
| `driver.name` | yes | The Vulkan driver the game used |
| `driver.version`, `driver.id`, `driver.custom`, `driver.path` | | The driver's version, its Vulkan driver ID, `yes` for a custom driver, and the drawing path |
| `config.console_mode`, `config.frame_cap`, `config.other` | | Settings that matter for the result |
| `perf.fps`, `perf.source`, `perf.duration` | the three together | A frame rate, where it was read, and how long it was measured |
| `issues` | | Known issue IDs, for example `KI-1, KI-3` ([KNOWN_ISSUES.md](KNOWN_ISSUES.md)) |
| `notes` | | Anything else |

## Status labels

| Label | Meaning |
|---|---|
| Not Tested | No run yet |
| Boots | Starts (logo or title screen) but does not reach play |
| In-Game | Reaches play, but with problems that stop a normal game |
| Playable | Can be played through as normal |
| Graphical Issues | Plays, with wrong or missing graphics |
| Crashes | Crashes or closes during play |
| Not Compatible | Cannot run on this runtime |

## Verified, experimental, untested

The level is worked out from the report, never typed:

- **Untested:** the status is Not Tested, and the evidence is `none`.
- **Verified:** `evidence: verified`, meaning a maintainer read the log or the run's record (named in `evidence.source`), and no experimental part was used.
- **Experimental:** every other report, together with the reasons:
  - *not reviewed*: `evidence: unreviewed`, the tester's word only. Every report the app writes starts here.
  - *custom driver*: `driver.custom: yes`.
  - *Mali staging path*: `driver.path` names the staging path ([KI-1](KNOWN_ISSUES.md)).

## Performance claims

- `perf.fps` needs `perf.source` and `perf.duration`; a report with only a number is rejected.
- A frame rate counts as **measured** only in a report with `evidence: verified`. In any other report, the app and DATABASE.md show it as "Not confirmed, the tester's figure".
- When the game's newest log has at least 3 `[vk] fps:` lines, the app reads the frame rate from them: the median and 10th percentile, with the log's name as `perf.source` and the run's length as `perf.duration`. Otherwise it uses the figure the tester typed. Either way the figure stays unconfirmed until a maintainer checks the log.

## Log excerpt

Write a game report can copy the report together with a short excerpt of the game's newest log (`LogExcerpt`). The excerpt contains:

- the build lines;
- the frame rate;
- the count of long frames;
- every line that names an error, a crash or the run's end (at most 60);
- the last 40 lines.

Each line is cut to 300 characters and the whole excerpt to 24,000. Folder paths are hidden as `<storage>/…` or `<app data>/…`, because they can name the player's own folders. Share full log sends the whole file instead, and the whole file does **not** hide paths. **Check a pasted report** reads a report from the clipboard (with or without its excerpt) and shows its level or what is wrong with it.
- One run is one run: no report claims a speed-up, and a comparison needs a matched run.
