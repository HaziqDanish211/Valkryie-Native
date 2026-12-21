# Experimental features

README Phase 8 asks that experimental features be clearly labelled. "Experimental" here means one of two things: the feature has not been tested enough to be called working on Mali phones, or it is known to be slower or less reliable than the default. Every feature below shows the word **Experimental** in the app, either as a badge on its row or in its text. `tests/valkryie` (class `Experimental`) checks that each label is still there.

| Feature | Where | How the app labels it | Why |
|---|---|---|---|
| Mali shadow/staging path | Readiness check, Mali Compatibility Center, the notice before a game | "Experimental Mali Support" notice; "experimental, slower than placed maps" | Used when the driver has no placed memory maps ([KI-1](compatibility/KNOWN_ISSUES.md)) |
| Custom GPU drivers | Settings › Graphics › GPU driver, and each game's GPU driver | An Experimental badge while a custom driver is picked | Only the system driver is the default; custom drivers were tried on one phone only |
| Frame generation | Settings › Graphics › Frame generation | Experimental badge | Not tested on a Mali phone in this project |
| Frame rate caps above 60 | Each game's frame rate cap | "(experimental)" after the rate; "Above 60 fps is experimental" | Can change game speed |
| Present-only frame rate | A game's cap, where its profile allows it | Experimental badge, with "may change game speed or cause bugs" | Changes how the game paces itself |
| Turn off hidden layers | A game's Speedhack, where its profile names layers | Experimental badge | Skips drawing; a game can look wrong |
| Cheats | A game's Cheats | Experimental badge | Changes the game's code |
| BCn alias, ASTC 4×4 texture output | A game's settings, where offered | "(Experimental)" in the name | GPU memory paths under test |
| CPU modes other than Auto | Settings › Graphics › Use fast cores | "(experimental)" after Performance, Balanced and Efficiency | Fixed core placement; Auto lets Android decide |
| Advanced settings not yet measured | Settings › Developer › Advanced | Hidden behind the Experimental switch, with a badge on each row | Not measured |
| Compatibility reports from the app | Mali Compatibility Center › Write a game report | Level "Experimental (not reviewed)" until a maintainer checks the log | The tester's word only ([REPORT_FORMAT.md](compatibility/REPORT_FORMAT.md)) |

Not experimental: Android's own thermal status and the overlay's read-only rows. Phase 6 offers no CPU or GPU tuning at all ([PHASE6_PERFORMANCE_AUDIT.md](PHASE6_PERFORMANCE_AUDIT.md)).
