# BC1–BC7 texture decode on GPUs without BC (`DM_VK_BC_DECODE`)

> **Removed on 2026-12-16** (`e0d6455d`, [ADR 0003](../decisions/0003-malipeanutgpt-base.md)): the user chose MaliPeanutGPT as the code base and dropped Valhall Native's graphics. MaliPeanutGPT's own BC path is now the one in the tree. This page records the comparison and port as they were.

The second Foundation A (Valhall Native) component, chosen after comparing it with Foundation B (MaliPeanutGPT). The
component plan's "CPU/GPU BC1–7 decode … Evaluate both; adopt one" row asked for that comparison.

Status: **built and host-tested; device check pending.**

## Why

Switch games ship most textures in BC1–BC7. Mali GPUs cannot sample them: there is no `textureCompressionBC`. The base
replay then has no Vulkan format for those textures, and they are drawn unbound.

On the Mali test phone (system driver r56p0), EA SPORTS FC 27 logged ten such formats, `VkFormat 133–145`. The menus
drew, but the match was dark and the players were invisible.

## Choice: Valhall's decode, not MaliPeanutGPT's

| | Valhall Native (A) | MaliPeanutGPT (B) |
|---|---|---|
| Approach | `vka_fmt` carries `bc_dec`/`dec_bpp`/`dec_astc`. BC1/2/3/7 are transcoded to ASTC 4×4 (1 byte a texel); BC4/5/6H are decoded to R8/RG8/RGBA16F. Both happen on the CPU at upload, in the threaded upload path too. A compute path handles BC images that the GPU wrote. | Maps BC to RGBA8 as if uncompressed. CPU decode by default; the GPU decode is behind `DM_VK_MALI_BC_DECODE` (default 0). |
| Coupling | 23 BC hunks in `vka_tex.c`, plus 8 supporting hunks. Default on, Mali or any GPU lacking BC. | Tied to B's `V.mali_staging`, `V.drv.is_arm_gpu` and its BC-alias rework. B's `vka_tex.c` diff is +2234/−665, interleaved with unrelated work. |
| BCn decoder | Skyline/SwiftShader `bc_decoder` (MPL-2.0): the **same blob** the base already builds in `peanuts_rt`. | Skyline decoder as well (a further copy) plus its own GPU shaders. |
| Evidence on this phone | The user's Valhall v2.1.0 logs, system driver, FC 27: "transcoding BC1/2/3/7 -> ASTC 4x4 … decoding BC4/5/6H on CPU", **no** "has no Vulkan format" lines, no crash. | No game log; its readiness file failed on this phone (before the AHB alias). |

Valhall's path is the smaller, self-contained one, and it is the one already seen working on this phone and game.

## Source and licence

| | |
|---|---|
| Upstream | Valhall Native, tag `valhall-v2.1.0` (`64a04e29`). All files were added in `c8abd43f` (2026-12-09, NeeKinG). Valhall's base is Peanuts `v0.2.0-1`. |
| Files taken whole | `vka_bc_decode.{h,cpp}`, `vka_bc_astc.cpp`, `bc_decode.comp`, `bc_to_astc.comp`, `vka_bc_decode_spv.h`, `vka_bc_to_astc_spv.h`. Each carries a VALKRYIE provenance header; the `.comp` files are unchanged. |
| Not taken | Valhall's second copy of `bc_decoder.{h,cpp}`. It is byte-identical to `peanuts-native/dm/peanuts/third_party/bc_decoder/`, and the new code links that copy through `peanuts_rt` (one `bcn::Decode*` in `libnxhost.so`). |
| Licence | Valhall's own code: GPL-3.0 per its README; root `LICENSE` is the nxnative MIT notice, already in `peanuts-native/NOTICE` (as for the AHB alias). Skyline decoder: MPL-2.0, unchanged and already listed. |
| SPIR-V | The two `*_spv.h` headers are Valhall's builds; no generator script is in the tree. Checked: `spirv-val --target-env vulkan1.1` passes on both. Recompiling the `.comp` files with the NDK's `glslc -O` gives different bytes (another glslang version), but the same interface: entry point, execution mode, descriptor sets, bindings and member offsets match line for line. They are not part of the Peanuts shader chain (`dmsh_*.py`, `vk_android_*.py`). |

## What changed

| File | Change |
|---|---|
| `vka_tex.c` | Valhall's 23 BC hunks. They cover `fmt_of_slow` (the BC mapping), image creation (storage use, 3D ASTC fallback to RGBA8, no sparse residency), the upload paths (serial, banded, sparse, threaded `up_part_exec`), the BC-alias flush through the decode or transcode shaders, and the view checks. They need 8 supporting hunks: the decode scratch buffers, `up_run` calling `up_part_exec`, and `image_view` split into `image_view_locked` for the flush. The serial `upload_` hunk was rewritten onto the base's newer loop (`stride`, `vka_up_point`). |
| `vka_draw.c` | BC render targets (`bcrt_attach` / `bcrt_flush`): a CPU-decoded BC texture's shadow is not loaded from it, and at the pass end its blocks are decoded into it by the GPU (`vka_bc_flush_shadow`) instead of copied bit for bit. Added 2026-12-16 after the first RGBA8 run. |
| `vka_exec.c` | Buffer → texture copies into a CPU-decoded BC texture are decoded (or transcoded) first. Texture → texture copies compare the decoded formats (Valhall's `copy_bt` / `copy_t2t` hunks; its `vka_rt_view` hunk left out). |
| `vka.h` | `vka_fmt` gains `bc_dec, dec_bpp, dec_astc`; `vka_dev` gains `astc_decode_mode`; `vkDestroyDescriptorPool` joins the function table. |
| `vka_dev.c` | Enables `VK_EXT_astc_decode_mode` when present (`V.astc_decode_mode`). |
| `android/host/CMakeLists.txt` | New static library `vka_bcdec` (the two `.cpp` files, C++17, `-O3`), linked before `peanuts_rt`. |
| `vka_ctl.c`, `env_switches.tsv`, `advanced_settings.tsv` | `DM_VK_BC_DECODE`, `DM_VK_BC_ASTC`, `DM_VK_ASTC_UNORM8`: restart list, one row each. |

### Left out, or changed against Valhall

- **Left out** (other Valhall features that the same hunks touched):
  - AFBC / image-compression-control (`DM_VK_MALI_NO_AFBC`, `img_comp_ctrl`, `is_10bit_pack`); the base's own `icc` use is kept;
  - render-target view keeping (`rt_used`, `vka_rt_view`);
  - the hang notes (`vka_hang_note_bc`);
  - the pool-drop change (`nkids`, `redirty_ids`).
- **`DM_VK_BC_ASTC` off by default** (Valhall: on). BC1/2/3/7 are decoded exactly to RGBA8 unless `DM_VK_BC_ASTC=1`. On the first device run with the transcode (FC 27, below), the match drew pink texels.
- **`DM_VK_ASTC_UNORM8` default narrowed.** In Valhall it decodes *every* ASTC 4×4 UNORM view to RGBA8 on Arm/PanVK. Here, by default, only the views of BC textures transcoded to ASTC do, on any driver, so the default reads no driver (the `[auto]` rule, `test_auto_defaults`). A game's own ASTC textures keep the FP16 decode they were checked with (the upstream default-gate rule). `=1` restores Valhall's behaviour; `=0` turns it off.

## Fidelity (host test `dm/tools/tests/test_vka_bc_decode.py`)

- **BC decode (`DM_VK_BC_ASTC=0` path, and BC4/5/6H always):** byte-identical to the SwiftShader/Skyline decoder run
  one block at a time. This holds for all eleven BC formats, at 16×16, 20×12, 13×7, 4×4 and 1×1, whole and in bands of
  block rows. The test builds with ASan + UBSan; with the band offset broken on purpose, it fails.
- **BC → ASTC 4×4 transcode** (the default for BC1/2/3/7), read back through yuzu's ASTC decoder:
  - BC1 in 4-colour mode (`c0 > c1`, what encoders write for opaque texels): within 2/255. This is asserted.
  - BC1 in 3-colour mode (`c0 ≤ c1`, punch-through) with irregular masks, measured on random blocks: 27 % (RGBA) to
    71 % (RGB) of visible texels are off by more than 8/255.
  - Random BC2 / BC3 / BC7 blocks: PSNR 27.5 / 30.3 / 20.2 dB.
  - Random blocks are the worst case and not what games ship. Still, the transcode is an approximation for those
    modes. `DM_VK_BC_ASTC=0` decodes them exactly to RGBA8, at 2–8× the texture memory.

## Verification

Host (2026-12-16):

- All-games APK: BUILD SUCCESSFUL; no new compiler warning.
- `libnxhost.so` holds `vka_bc_decode_rows` and `vka_bc_transcode_astc_rows`, with one `bcn::DecodeBc7`; exports are
  unchanged at 96.
- `env_switches.py --check`: exit 0.
- `test_vka_bc_decode` OK.
- Full suites: see `docs/DEVELOPMENT_STATUS.md`.

Device, 2026-12-16 (Samsung SM-A076B, Mali-G57 MC2, system driver r56p0; FC 27 1.8d.f570), with the transcode on:

- The log shows "BC1-BC7 … transcoding BC1/2/3/7 -> ASTC 4x4 (… UNORM8=1)" and no "has no Vulkan format" line (there were 10).
- 141 s of play, 13.9 fps on average, 1 % low 10.0, no crash (stopped by the user).
- The user saw pink texels in the match.
  - Pink is the ASTC error colour a GPU draws for a block it rejects.
  - On the host, yuzu's decoder rejects none of the transcoded blocks (5 × 16384 random blocks). Mali's hardware may be stricter, so this is likely but unproven.

Follow-up: the default became the exact RGBA8 decode (`DM_VK_BC_ASTC=0`).

- **RGBA8 run** (147 s, 11.0 fps, no crash): the pink was gone, but player textures were **striped**.
- **Cause:** the first port had taken only `vka_tex.c`. Valhall's BC hunks of `vka_draw.c` and `vka_exec.c` were missing, so blocks the game draws or copies into a BC texture were copied raw into the decoded image.
- **With those hunks** (140 s, 12.5 fps, no crash): the user saw **no more stripes**.

Still open (not BC):

- crowd flicker, which the user chose to set aside;
- missing hands;
- rainbow-coloured player textures.

See `docs/DEVELOPMENT_STATUS.md`.
