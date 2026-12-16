# Mali shadow/staging buffers and MaliPeanutGPT's BC path (`DM_VK_MALI_STAGING`)

> **Superseded on 2026-12-16** (`e0d6455d`, [ADR 0003](../decisions/0003-malipeanutgpt-base.md)): the tree is now MaliPeanutGPT itself, so staging, its BC path, narrow outputs and robust access are there as MaliPeanutGPT ships them, with its launcher's defaults. This page records Valkryie's earlier merge onto Peanuts 0.2.2.1 and its device results.

A Foundation B (MaliPeanutGPT) component, ported as an **opt-in** alternative to the guest-memory model and BC path
Valkryie uses by default (Valhall Native's AHardwareBuffer alias, [AHB_ALIAS.md](AHB_ALIAS.md), and BC decode,
[BC_DECODE.md](BC_DECODE.md)).

Status: **built; host tests run; device check pending.** Off by default.

## Why

EA SPORTS FC 27 on the Mali test phone (Samsung SM-A076B, Mali-G57, Arm system driver r56p0) draws rainbow block
noise on the jerseys and the players' skin with the AHB alias and Valhall's BC decode. The decode exactly to RGBA8
(`DM_VK_BC_ASTC=0`), BC render-target decode and `DM_VK_MALI_ROBUST_ACCESS` did not remove it. Valhall Native 2.1.0
shows the same game with broken jerseys, hands and crowd on the same phone (the user's report).

MaliPeanutGPT renders the game without those glitches on the same phone (the user's report). Its own log there
(`0100C49025D3E000-20261216-131030.log`, build MaliPeanutGPT-0.22.0-community-preview.2-dev) shows it running with
"shadow/staging buffers (DM_VK_MALI_STAGING=1)", with `DM_VK_MALI_BC_DECODE=1`, `DM_VK_MALI_BC_ALIAS=1` and
`DM_VK_MALI_TEX_OUTPUT=1`. The working hypothesis is that the guest-memory model, not the BC decoder alone, decides
the result. The user approved porting the model and its BC path behind a switch, default off (2026-12-16).

## What it does

With `DM_VK_MALI_STAGING=1` (restart):

- **Guest memory.** `vka_dev.c` tries no placed map, exported alias or AHardwareBuffer alias. Each memory pool gets
  a host-visible, host-coherent shadow buffer (`vka_mem.c` `place`), filled from guest memory. Guest pages are never
  remapped or protected for it. The replay copies guest bytes into the shadow before the GPU reads them: uniform,
  storage, vertex, index, indirect and texel buffers, copies and texture uploads
  (`vka_tex_gw_sync_cpu_to_gpu_src`, `vka_mali_sync_*`). It copies GPU-written ranges back before the CPU reads them
  (`mtl_wait`, `mtl_wait_acq`, `mtl_finish`, `cpu_read`, readbacks). An interval cache, per-submission descriptor
  and vertex/index memos, and a set of `DM_VK_MALI_*` switches keep that copying down.
- **BC1–BC7 textures.** Valhall's `bc_dec` mapping steps aside (`fmt_of_slow`). MaliPeanutGPT's path takes BC
  textures as RGBA8 (`im->mali_bc_dec`), decoded on the CPU (Skyline `bc_decoder`, through `vka_bc_dec.cpp`) or on the
  GPU (`DM_VK_MALI_BC_DECODE=1|2`, `vka_bc_gpu.c`, compute shaders `bcn_spv/`). `DM_VK_MALI_BC_ALIAS=1` orders
  GPU writes through uncompressed aliases into a BC texture. `DM_VK_MALI_TEX_OUTPUT=1` re-encodes the decoded texels
  to ASTC 4×4 on the GPU (`vka_astc_gpu.c`, `astc_spv/`).
- **Render passes.** Classic render passes are on by default (`DM_VK_CLASSIC_RP`), with conventional framebuffers
  where imageless ones are missing. MaliPeanutGPT's barrier narrowing, TBDR store-op and pass-split switches apply.

Without it, nothing changes: the default path stays Valkryie's as of `166618180`. Every behaviour change the merge
brought is gated on `V.mali_staging`, `im->mali_bc_dec` (set only under staging) or a `DM_VK_MALI_*` switch read
only under staging. The exceptions are listed below.

## Source and licence

| | |
|---|---|
| Upstream | MaliPeanutGPT, https://github.com/Elphari97/MaliPeanutGPT, taken at `8f398251` (2026-12-14). The staging model starts at `d2c8a1a7` and `594cc951` ("phase 3/4", 2026-11-23); the BC path at `095a765a` (CPU), `7f86f770` (GPU), `1ae92fdb` (alias) and `391be4b5` (ASTC output). The author of those commits is Lydang. |
| Licence | GPL-3.0-or-later, as MaliPeanutGPT distributes its project; its root `LICENSE` is the nxnative MIT notice already preserved in `peanuts-native/NOTICE`. The new files carry `SPDX-License-Identifier: MIT` headers from MaliPeanutGPT. |
| Third-party inside | `bcn_spv/*.comp` and `bitextract.h`: Hans-Kristian Arntzen, MIT, notice in each file. `astc_spv/astc_4x4.comp`: adapted by MaliPeanutGPT from Lee Gao's bcn_layer, MIT. `astc_ref_dec.c/.h`: from BOTWRecompAndroid `runtime/nvn/astc`, MIT, per its header. `vka_bc_dec.cpp` calls the Skyline BCn decoder (MPL-2.0) already in `peanuts-native/dm/peanuts/third_party/bc_decoder`, which is byte-identical to MaliPeanutGPT's copy (not taken again). |
| SPIR-V | The `*_spv.h` headers are MaliPeanutGPT's builds, taken as they are; no generator script is in the tree. |

## How it was merged

MaliPeanutGPT and this tree share Peanuts `v0.1.11` (`663e598b`); MaliPeanutGPT stayed on that base while this tree
moved to `v0.2.2.1-1` and took Valhall's ports. Cherry-picking its commits conflicted at every BC commit. So each
touched file was 3-way merged once (`git merge-file`, base `663e598b`, ours `166618180`, theirs `8f398251`). Conflicts
were resolved with one rule: staging-specific code is taken, gated by `V.mali_staging`; general behaviour keeps ours.
The cleanly merged hunks were then reviewed one by one against `main`, and those that changed the default path were
gated or reverted.

| File | Change |
|---|---|
| `vka_mem.c` | Shadow-buffer placement and release (`seg_t.mali_mapped`, `mem_size`), the sync functions and their interval cache, the authority/readback bookkeeping (`vka_mali_auth_*`), the switch readers (`vka_mali_*_on`). |
| `vka_tex.c` | MaliPeanutGPT's BC path (formats, image creation, upload: serial, banded and sparse; `copy_bt`; alias sync; ASTC output and demotion), the pending-GPU-write table (`gw_t.mali_synced`, `g_gw_epoch`, `gw_add_locked` with virtual-pool runs), row-scoped re-uploads (`DM_VK_MALI_GW_ROW_OPT*`), linear write-back sync (`DM_VK_WB_MALI_SYNC`). |
| `vka_draw.c` | Descriptor and vertex/index memos, shadow syncs at bind, narrowed pass-end barriers, the TBDR store-op lookahead, conventional framebuffers, BC render-target decode for `mali_bc_dec` textures, the duplicate-attachment drop (`DM_VK_MALI_PASS_DUP_NULL`). |
| `vka_exec.c` | Syncs at waits and copies, the readback fence, `copy_bt` into `mali_bc_dec` textures, `copy_t2t` ASTC handling, the store-op lookahead's op scan, the stall timestamps (`DM_VK_M5C_STALL_TS`). |
| `vka.h`, `vka_dev.c`, `vka_tbuf.c`, `vka_enc.c`, `vka_worker.c`, `vka_tf.c/.h` | Declarations and fields; the switch read and probe skip; ASTC capability bits; texel-buffer syncs; staging-only encoder and worker tuning. |
| New files | `vka_bc_gpu.{c,h}`, `vka_bc_dec.{cpp,h}`, `vka_bc_alias.h`, `vka_astc_gpu.{c,h}`, `astc_ref_dec.{c,h}`, `bcn_spv/`, `astc_spv/`. |
| `android/host/CMakeLists.txt` | `vka_bc_dec.cpp` joins the `vka_bcdec` library. |
| `env_switches.tsv`, `advanced_settings.tsv` | 47 new rows (meanings adapted from MaliPeanutGPT's `docs/env_switches.tsv` where it has one). |

### Left out, or changed against MaliPeanutGPT

- **Left out:** ClipDistance emulation (its `vka_shader.c`, `vka_spvpatch.c`, `vka_pso.c` changes and `vka.h`
  fields; narrow outputs were ported later, see below), diagnostics and self-tests (`vka_readiness.c`, `vka_selftest.c`),
  the depth-plane and colour-draw texture copies (`T2T_DEPTH_PLANE`, `T2T_COLOR_DRAW`), the viewport flip in
  `t2t_depth_draw`, the `V.drv` probe, MaliPeanutGPT's own `vka_dev.c`, the launcher and Java side, and its
  `.agents`/branding files.
- **Default off** (MaliPeanutGPT: on by default on Arm's driver without placed maps).
- **Gated to staging** (MaliPeanutGPT applies them on any Arm driver or always): the BC→RGBA8 mapping
  (`V.drv.is_arm_gpu` there), classic render passes by default, `DM_VK_TBUF_GW` default 0, the 4-byte colour-target
  format lists, `EXTENDED_USAGE` on storage images, large colour targets made with storage use, the scaled-target
  recovery (`DM_VK_MALI_RS_RECOVER`, `DM_VK_MALI_RS_COMPUTE`), the NaN-scan float filter, the ASTC sRGB twin fix,
  `DM_VK_MALI_REPLAY_OPT`, `DM_VK_MALI_ARCH_OPT`, `DM_VK_MALI_UPLOAD_OPT`, the bounded storage-buffer range.
- **`DM_VK_IMG_DEAD` keeps default 1** under staging too (MaliPeanutGPT: 0). One switch cannot keep two defaults
  under the default-gate rule (`env_switches.py`). Set `DM_VK_IMG_DEAD=0` by hand to match MaliPeanutGPT.
- **Kept ungated, no behaviour change expected:** the larger BC alias-sync queue (64 entries growing instead of a
  fixed 64), `vka_fb_forget_view` on view destruction (a no-op without conventional framebuffers), and diagnostic
  counters.

## Use

`env.txt` (in the app's files folder) for a test like MaliPeanutGPT's run:

```
DM_VK_MALI_STAGING=1
DM_VK_MALI_BC_DECODE=1
DM_VK_MALI_BC_ALIAS=1
DM_VK_MALI_TEX_OUTPUT=1
```

The log then says "Mali shadow/staging buffer mode enabled (DM_VK_MALI_STAGING=1)". Remove the first line to return
to the AHB alias and Valhall's decode.

## Narrow integer render-target outputs (`DM_VK_RT_NARROW`)

Ported after the first staging device run (FC 27 drew black jerseys), as the one Mali rendering fix MaliPeanutGPT's
log on the same phone showed active and Valkryie lacked ("Mali: narrow 8/16-bit integer RT output wrapping enabled").

- **Why:** Arm's Mali driver saturates an integer pixel output written into an 8/16-bit integer colour target
  (300 into `R8_UINT` gives 255); NVN keeps the low bits (44).
- **What:** `vka_spv_fout_narrow` (`vka_spvpatch.c`, unchanged from MaliPeanutGPT `b55357da`, Lydang) masks UINT
  outputs, or sign-extends SINT outputs, to the target's width before each store. Valkryie's wiring differs from
  MaliPeanutGPT's: one cache, `vka_shader_narrow_module`, covers both the library variant and the outputs retyped
  for integer targets (`VKA_FS_RETYPE`); `vka_shader_fout_module` keeps its signature; `vka_texmod_key` gains
  `narrow`; `vka_rt_narrow_mask` takes the key's `uint32_t` formats.
- **Default:** on only with `DM_VK_MALI_STAGING=1` (MaliPeanutGPT: also on Arm's driver without staging), so the
  default path is unchanged. `DM_VK_RT_NARROW=0/1` overrides it (restart).
- **Host test:** `dm/tools/tests/test_vka_fout_narrow.py` (ASan + UBSan) builds pixel modules, patches them,
  evaluates the stored values (8/16-bit, UINT/SINT, a component store through an access chain, unmasked
  locations, mismatched signedness left alone) and runs `spirv-val` when SPIRV-Tools are found.
- **Device (FC 27, SM-A076B):** the switch was on, but no pixel shader was wrapped (no "integer outputs wrapped"
  line): this game draws into no 8/16-bit integer target, so it does not explain its black jerseys.

## Verification

See `docs/DEVELOPMENT_STATUS.md` for the build, host-test and device results of this port.
