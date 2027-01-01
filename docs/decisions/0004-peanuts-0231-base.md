# ADR 0004 — Peanuts Native 0.2.3.1 as the code base, with MaliPeanutGPT's Mali work on it

- **Date:** 2027-01-01
- **Status:** Accepted (the user asked to convert the app to the latest Peanuts Native). Not yet tested on the phone.
- **Supersedes:** the code-base part of [ADR 0003](0003-malipeanutgpt-base.md)

## Decision

- `peanuts-native/` is Peanuts Native 0.2.3.1 (`bea51f357`), in its new folder layout (`app/`, `engine/`, `packer/`, `games/`, `third_party/`).
- MaliPeanutGPT CP3.1 (`5fda9d8b`) is no longer the whole tree. Its Mali work is merged into the newer replay: staging, BC decode and alias, ASTC output,
  robust access, clip-distance emulation, texel buffer paths, Super Resolution, and the launcher's Mali settings. The rule that turns staging on is the same line.
- Valkryie's own features are kept: favourites, the Compatibility Center, diagnostics, licenses page, CPU affinity, the blue theme.
- Every difference from the base is in [local_changes.tsv](../integration/local_changes.tsv).

## Given up

- MaliPeanutGPT's own frame generation (its ZeroFG engine, its settings and HUD). Peanuts Native now has frame generation with LSFG and ZeroFG, and that one is used.
- MaliPeanutGPT's log-only "m6g" smoothness telemetry.

## Risk

ADR 0003 records that MaliPeanutGPT's staging merged onto Peanuts 0.2.2.1 drew **black kits** in EA SPORTS FC 27, and only MaliPeanutGPT's whole tree drew it
right. This merge takes far more of its code, but only the phone can show whether the picture is right. Until FC 27 is checked, 0.2.0 stays the recommended version.

## Going back

Tag `valkryie-v0.2.0` (`609469f52`) is the last version on MaliPeanutGPT's whole tree.

## Build note

The large shader tables are no longer in the working tree: run `python3 scripts/tables.py get` in `peanuts-native/` once before building.
