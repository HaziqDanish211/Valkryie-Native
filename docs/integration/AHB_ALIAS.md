# AHardwareBuffer guest-memory alias (`DM_VK_AHB_ALIAS`)

> **Removed on 2026-12-16** (`e0d6455d`, [ADR 0003](../decisions/0003-malipeanutgpt-base.md)): the user chose MaliPeanutGPT as the code base and dropped Valhall Native's graphics. This page records the port as it was.

First Foundation A (Valhall Native) component integrated into Valkryie Native (Phase 2). The user approved this port
after the readiness report on the Mali test phone failed "Placed memory maps" for every game.

Status: **integrated; verified on the host and on a Mali device** (see [Verification](#verification)).

## Why

The NVN→Vulkan replay needs the guest's GPU memory at the guest's own CPU addresses. The Peanuts base has two ways to
do that:

1. `VK_EXT_map_memory_placed` (placed maps);
2. the exported-memory alias: an `OPAQUE_FD` export, with the fd mapped over the guest range (`memory.fdAlias`).

Arm's stock Mali driver (tested phone: Mali-G57 MC2, driver r56p0) has neither. Its readiness file reads
`memory.fdAlias=0` because the export fails with -8, and `memory.placedUsable=0`. Without either path, guest memory
stays anonymous and the GPU never sees it. That is the black screen seen with Peanuts and MaliPeanutGPT on this phone.

Valhall Native adds a third path: allocate an `AHardwareBuffer` (BLOB, GPU data buffer, CPU read/write rarely), import it
into Vulkan (`VK_ANDROID_external_memory_android_hardware_buffer`), and `mmap` its dmabuf fd `MAP_FIXED` over the guest
range. The user's own earlier Valhall v2.1.0 logs on the same phone, using the **system driver**, show:

- "AHardwareBuffer guest memory alias: on (AHardwareBuffer RARELY dmabuf MAP_FIXED+mprotect passed)";
- 15–41 placed segments;
- frames drawn;
- no crash in three sessions.

## Source and licence

| | |
|---|---|
| Upstream | Valhall Native, https://github.com/NeeKinG-bot/valhall-native |
| Tag / commit | `valhall-v2.1.0` = `64a04e29`; the AHB code first appears in `c8abd43f` (2026-12-09, NeeKinG). `vka_fd_alias.h` has been unchanged since then; `1568e22f` (v2.0.0) changed two lines of `vka_readiness.c`, outside the AHB probe. |
| Valhall's base | Peanuts `v0.2.0-1` (`24f42e1b`). Our `vka_fd_alias.h` and `vka_readiness.c` are byte-identical to that base, so Valhall's diff on them is wholly its own work. |
| Licence | Valhall's README releases the project as GPL-3.0. Its root `LICENSE` is the nxnative MIT notice, already preserved in `peanuts-native/NOTICE`. Same ambiguity as MaliPeanutGPT: [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md). |
| Not taken | the malisx2 driver binary (rejected), and every non-AHB change in the same files (listed below) |

## What was ported

Every hunk is marked `VALKRYIE` in the source.

| File | Change |
|---|---|
| `dm/gfx/vk_android/vka_fd_alias.h` | Valhall's v2.1.0 file, whole, plus a provenance header. It adds: `vka_ahb_create` (AHB allocation, import, dedicated allocation, own `mmap`); `vka_ahb_probe` (64 KiB, `MAP_FIXED` plus `mprotect` plus CPU alias check); the slab allocator (64 MiB AHB slabs, parts ≤ 32 MiB in 4 KiB pages, at most 64 slabs; compiled only where `VKA_FD_ALIAS_SLAB_IMPL` is defined, in `vka_mem.c`); `vka_alias_create(mode, …)`; `vka_ahb_enabled()`. `AHardwareBuffer_getNativeHandle` is not a public NDK symbol: it is looked up with `dlsym`, and the path is off when it is missing. |
| `vka.h` | `vkGetAndroidHardwareBufferPropertiesANDROID` added to the device function table. |
| `vka_dev.c` | `dev_probe_alias()` tries the exported alias first (as before), then the AHB alias, which sets `V.fd_alias = 2`. The AHB import extension (and `VK_EXT_queue_family_foreign` if present) is now enabled whenever the driver has it, not only for GL games. Both probe sites call `dev_probe_alias`. With the AHB alias, `V.max_alloc` is capped at 256 MiB. |
| `vka_mem.c` | Segments carry `ahb`, plus a buffer offset `boff` for slab parts (`fd_alias` 3). Changed: allocation (`vka_alias_create`), mmap at `boff`, device address `+ boff`, and the free paths (slab part back to its slab; AHB released after its memory). The hole lookup adds to `boff` instead of overwriting it. The join counts an alias segment once (`!= 0`). |
| `vka_readiness.c` | `ahb_alias_probe` / `ahb_probe_one`, with Valhall's helpers `pick_mem_type`, `dmabuf_sync`, the guarded accessors and `probe_gpu_coherence` (a real GPU fill and copy through the alias). They run only when placed maps and the exported alias both fail. Facts written: `memory.ahbAlias`, `memory.ahbGpuCoherent`, `memory.ahbProbe`, `memory.ahb.rarely.*`. |
| `Readiness.java` | The placed-memory requirement passes when `memory.ahbAlias=1` **and** `memory.ahbGpuCoherent=1`. |
| `vka_ctl.c` | `DM_VK_AHB_ALIAS`, `DM_VK_AHB_SLAB` added to the restart list (read at device creation). |
| `env_switches.tsv`, `advanced_settings.tsv` | One row each for `DM_VK_AHB_ALIAS` and `DM_VK_AHB_SLAB` (`switch`, default on; Advanced: developer, Graphics). |

### Local changes against Valhall

- **The readiness probe's fault guard is armed.** Valhall defines `probe_sig_install()` / `probe_sig_restore()` but never
  calls them, so its `sigsetjmp` guards are dead code, and a fault on the alias mapping would crash the launcher.
  `ahb_alias_probe` now installs the handler only around the probe and restores the previous one afterwards. A fault
  is reported as a failed probe; a fault on another thread is passed on to the old handler.
- In the readiness probe, the AHB and queue-family-foreign extensions are detected in their own loop, so the reported
  `ext.*` facts are unchanged. The queue family is the replay's, picked the same way as Valhall's `probe_qf`.
- `env_switches.tsv`/`advanced_settings.tsv` rows and the restart-list entries are Valkryie's own; Valhall had none.

### Left out (same files, not AHB)

- `vka_mem.c`: `NLC` 1024→4096, the Mali `maps_tick` budget change, and the device-address log cosmetics.
- `vka_dev.c`: ASTC decode mode, ICC/AFBC, depth clamp, `DM_VK_PLACED_PROBE`, ADPF text, driver notes, the Mali timeline
  host, hang and scratch-alignment changes.
- `vka.h`: everything except the one function-table entry.
- `vka_readiness.c`: the dma-heap probe and the other memory probes Valhall added.
- `android/host/CMakeLists.txt`: Valhall's `bcdec` (BC decoder) library. Not needed for AHB: `libandroid` was already
  linked.

## Behaviour

| Driver | Before | After |
|---|---|---|
| Placed maps work (Adreno, most Mesa) | placed maps | unchanged: the AHB path is never tried |
| Exported alias works | exported alias | unchanged: tried first |
| Neither (Mali stock driver) | guest memory anonymous, readiness FAIL | AHB alias if its probe passes; readiness PASS only if the GPU-coherence test also passes |

`DM_VK_AHB_ALIAS=0` restores the old behaviour. `DM_VK_AHB_SLAB=0` gives every pool part its own AHardwareBuffer.

## Verification

Host (2026-12-16):

- `./gradlew apk -PnxApp=peanuts -PnxAppId=valkryie` (all games, real packer stage): BUILD SUCCESSFUL.
  - No new compiler warning in the changed files.
  - `libnxhost.so` holds `dev_probe_alias`, `ahb_alias_probe`, `probe_gpu_coherence`; 96 exported symbols, unchanged.
  - `AHardwareBuffer_getNativeHandle` is not linked (`dlsym` only).
- `env_switches.py --check`: exit 0.
- `test_env_switches` OK. `test_advanced_settings` / `test_android_advanced` fail only on the upstream gap
  (`DM_VK_GAR_MEMO`, `DM_VK_UBM_HASH`); there is no complaint about the new rows.
- Full tool and launcher suites: see `docs/DEVELOPMENT_STATUS.md`.

Device (2026-12-16):

- Phone: Samsung SM-A076B, Mali-G57 MC2.
- Driver: the **system driver**, Arm `v1.r56p0-19eac0`, driver ID 9. No custom driver was tried.
- Game: EA SPORTS FC 27, version 1.8d.f570, build ID `464512B32A94DD3B…`. The user's own dump; the pack was built on the phone.

Results:

- **Readiness:** `PASS` for the whole game. "Placed memory maps" and "Memory map 2" pass through the alias. Probe facts: `memory.fdAlias=0` (export -8), `memory.ahbAlias=1`, `memory.ahbGpuCoherent=1`, `coherent raw (gpu=16384/16384 cpu=16384/16384)`.
- **Game log:** `AHardwareBuffer guest memory alias: on (AHardwareBuffer RARELY dmabuf MAP_FIXED+mprotect passed …)`. The replay's own probe printed `exported alias GPU probe: coherent both ways`. Nine 64 MiB AHB slabs were created; 66 placed segments; memory maps at 14 % of `vm.max_map_count`.
- **What the user saw:** visual glitches at launch; menus reachable; the match screen dark, with players not visible.
- **Frame rate** (session report, 30 fps cap): 208 s played, average 19.9 fps, 1 % low 10.0. Menus ran near 30; the match dropped to about 5–20.
- **No crash:** the session ended "stopped by the user".
- **Missing graphics, not this component:** the log lists 10 NVN formats with no Vulkan format on this device: VkFormat 133–145, the BC1–BC7 block-compressed formats. Mali has no `textureCompressionBC`. There is also one virtual-pool aliasing gap ("aliasing physical pool pages is not yet on Android"). The BCn decode is the next component in the plan.

Before this port, the same phone and driver failed readiness with `[FAIL] Placed memory maps`. The user also reported a black screen with MaliPeanutGPT there.
