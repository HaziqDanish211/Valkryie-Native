// Texture uploads from guest storage: tracked, filled, banded and sparse uploads, the parallel upload, zero rows and the same-bytes checks
#include "vka_tex_int.h"
static uint64_t g_rows_up;   // bytes of partial row re-uploads (upload_rows_tracked)
int mem_any(const uint8_t *p, uint64_t n) { uint64_t i = 0, v; for (; i + 8 <= n; i += 8) { memcpy(&v, p + i, 8); if (v) return 1; } for (; i < n; i++) if (p[i]) return 1; return 0; }
uint64_t g_st_up[4], g_reup;
// Time and bytes of uploads from guest memory (deswizzle / row copy into scratch and the copy commands), on the replay thread: the [longframe] line's "texture uploads ... MB / ms"
// (nvn_present.c gpb_upload_ns_take, gpb_upload_bytes; stubs that said 0 until 2026-11-03)
_Atomic uint64_t g_up_ns, g_up_bytes;
uint64_t gpb_upload_ns_take(void) { return atomic_exchange(&g_up_ns, 0); }
uint64_t gpb_upload_bytes(void) { return atomic_load(&g_up_bytes); }
uint64_t mem_hash(const uint8_t *p, uint64_t n) { uint64_t h = 1469598103934665603ull, v; uint64_t i = 0; for (; i + 8 <= n; i += 8) { memcpy(&v, p + i, 8); h = (h ^ v) * 1099511628211ull; } for (; i < n; i++) h = (h ^ p[i]) * 1099511628211ull; return h; }
// Storage the guest has not mapped (all or part of it): its content as zeros, in a copy (NULL: all mapped). A memory pool is placed memory only once the GPU gets an address
// in it (vka_mem.c gpb_pool_need); before, placing mapped the whole pool read-write, and Mario Kart World 1.8.0 uploads a texture of a CPU_NO_ACCESS pool whose pages its
// SDK has not mapped (SIGSEGV in the deswizzle at 0x4074003000, phone m22)
static uint8_t *unmapped_content(const tex_t *t) {
    uint64_t u = dm_guest_unmapped((uintptr_t)t->mem, t->L.size); if (!u) return NULL;
    uint8_t *c = malloc(t->L.size); if (!c) return NULL;
    dm_guest_read_mapped(c, (uintptr_t)t->mem, t->L.size);
    static _Atomic int n; if (atomic_fetch_add(&n, 1) < 8) VRED("texture serial %llu: %llu of its %llu storage pages at %p are not mapped by the guest: read as zeros", (unsigned long long)t->serial,
                                                              (unsigned long long)u, (unsigned long long)((t->L.size + 4095) >> 12), (const void *)t->mem);
    return c;
}
static uint64_t ft_hash(uintptr_t lo, uintptr_t hi) {
    const uint8_t *p = (const uint8_t *)lo; size_t n = hi - lo, i = 0;
    uint64_t h0 = 0x9e3779b97f4a7c15ull ^ (uint64_t)n;
    uint64_t h1 = 0xbf58476d1ce4e5b9ull ^ (uint64_t)n;
    uint64_t h2 = 0x94d049bb133111ebull ^ (uint64_t)n;
    uint64_t h3 = 0x517cc1b727220a95ull ^ (uint64_t)n;
    for (; i + 32 <= n; i += 32) {
        uint64_t w0, w1, w2, w3;
        memcpy(&w0, p + i, 8);
        memcpy(&w1, p + i + 8, 8);
        memcpy(&w2, p + i + 16, 8);
        memcpy(&w3, p + i + 24, 8);
        h0 = (h0 ^ w0) * 0x87c37b91114253d5ull;
        h1 = (h1 ^ w1) * 0x4cf5ad432745937full;
        h2 = (h2 ^ w2) * 0xff51afd7ed558ccdull;
        h3 = (h3 ^ w3) * 0xc4ceb9fe1a85ec53ull;
        h0 = (h0 << 31) | (h0 >> 33);
        h1 = (h1 << 27) | (h1 >> 37);
        h2 = (h2 << 33) | (h2 >> 31);
        h3 = (h3 << 29) | (h3 >> 35);
    }
    uint64_t h = h0 ^ (h1 * 0x9e3779b97f4a7c15ull) ^ (h2 * 0xbf58476d1ce4e5b9ull) ^ (h3 * 0x94d049bb133111ebull);
    for (; i + 8 <= n; i += 8) {
        uint64_t w;
        memcpy(&w, p + i, 8);
        h ^= w * 0x87c37b91114253d5ull;
        h = ((h << 31) | (h >> 33)) * 0x4cf5ad432745937full;
    }
    for (; i < n; i++) h = (h ^ p[i]) * 0x100000001b3ull;
    h ^= h >> 33;
    h *= 0xff51afd7ed558ccdull;
    return h ^ (h >> 29);
}
void img_edges_take(vka_img *im) {
    if (!im) return;
    im->edged = 0;
    if (im->vpool || !im->span || !im->mem) return;
    if (dm_guest_unmapped((uintptr_t)im->mem, im->L.size)) return;   // the edges are read in place: a page the guest has not mapped would fault
    uintptr_t pg = nvn_dirty_block_bytes(); if (!pg) pg = (uintptr_t)getpagesize();
    uintptr_t r[2][2], ia, ie;
    uintptr_t a = (uintptr_t)im->mem, e = a + im->L.size;
    ia = (a + pg - 1) & ~(pg - 1); ie = e & ~(pg - 1);
    if (ie <= ia) { r[0][0] = a; r[0][1] = e; r[1][0] = r[1][1] = 0; }
    else { r[0][0] = a; r[0][1] = ia; r[1][0] = ie; r[1][1] = e; }
    for (int i = 0; i < 2; i++) im->edge_h[i] = r[i][1] > r[i][0] ? ft_hash(r[i][0], r[i][1]) : 0;
    im->edged = !nvn_dirty_since_span(im->span, im->mem, im->L.size, im->stamp);
}
int img_edges_clean(vka_img *im) {
    if (!im || !im->edged || im->vpool || !im->span || !im->mem) return 0;
    uintptr_t pg = nvn_dirty_block_bytes(); if (!pg) pg = (uintptr_t)getpagesize();
    uintptr_t r[2][2], ia, ie;
    uintptr_t a = (uintptr_t)im->mem, e = a + im->L.size;
    ia = (a + pg - 1) & ~(pg - 1); ie = e & ~(pg - 1);
    if (ie <= ia) { r[0][0] = a; r[0][1] = e; r[1][0] = r[1][1] = 0; ia = ie = 0; }
    else { r[0][0] = a; r[0][1] = ia; r[1][0] = ie; r[1][1] = e; }
    int dirty_opt = mali_dirty_opt_mode() >= 1;
    /* P4-A.1: check interior pages BEFORE dm_guest_unmapped() and nvn_dirty_protect() so
     * already-dirty interior buffers do not trigger a wasted mprotect(RO) + TLB shootdown. */
    if (dirty_opt && ie > ia && nvn_dirty_since_span(im->span, (const void *)ia, ie - ia, im->stamp)) {
        g_p4a_edge_fast_dirty++;
        return 0;
    }
    if (dm_guest_unmapped((uintptr_t)im->mem, im->L.size)) return 0;
    uint64_t st = nvn_dirty_now();
    nvn_dirty_protect(im->mem, im->L.size);
    int in_dirty = (ie > ia && nvn_dirty_since_span(im->span, (const void *)ia, ie - ia, im->stamp));
    if (dirty_opt && in_dirty) return 0;
    int h0_bad = (r[0][1] > r[0][0] && ft_hash(r[0][0], r[0][1]) != im->edge_h[0]);
    int h1_bad = (r[1][1] > r[1][0] && ft_hash(r[1][0], r[1][1]) != im->edge_h[1]);
    if (in_dirty || h0_bad || h1_bad) return 0;
    im->stamp = st;
    if (dirty_opt) {
        /* Edge bytes matched im->edge_h[0..1] after nvn_dirty_protect(); skip redundant double ft_hash(). */
        im->edged = !nvn_dirty_since_span(im->span, im->mem, im->L.size, im->stamp);
        g_p4a_edge_clean_rehash_saved++;
    } else {
        img_edges_take(im);
    }
    static uint64_t g_edge_skips;
    if (++g_edge_skips <= 8) VLOG("texture serial %llu %ux%u format %#x: only shared pages written beside it, re-upload skipped (%llu so far)",
                                  (unsigned long long)im->serial, im->w, im->h, im->d.format, (unsigned long long)g_edge_skips);
    return 1;
}
void upload_tracked(vka_img *im, const tex_t *t, VkCommandBuffer cb) {   // stamp, protect, then read (nvn_mtl.m pkg_upload): a write during the copy is seen at the next check
    if (im->hot_mode) { hot_mode_leave_locked(im, 0); g_p4a_hot_exits++; }
    if (V.mali_staging && t->mem && t->L.size) {
        if (VKA_ENV("DM_VK_MALI_READBACK_OPT", 1)) mali_gw_sync_spans_locked(vka_done(), (uintptr_t)t->mem, (uintptr_t)t->mem + t->L.size, M6C_SRC_RECONCILE, NULL, 0, 0, 0);
        vka_mali_auth_reconcile((uintptr_t)t->mem, t->L.size);
    }
    im->stamp = nvn_dirty_now(); nvn_dirty_protect(t->mem, t->L.size);
    im->tf_up = g_tf_epoch;   // (texture follow: GPU writes over the storage after this one win over a later CPU write, vka_tf_reupload_ok)
    img_edges_take(im);
    if (vka_nan_on()) im->hash = mem_hash(t->mem, t->L.size);
    uint8_t *c = im->vpool ? NULL : gw_content(t->mem, t->L.size, &im->gw_seen);   // (a sparse pool's storage is read through its page table: upload_)
    if (!c && !im->vpool) c = unmapped_content(t);
    if (c) { tex_t tc = *t; tc.mem = c; upload(im, &tc, cb); free(c); g_gw_over++; } else upload(im, t, cb);
    if (vka_nan_on()) { im->head = mem_hash(t->mem, t->L.size < 64 ? t->L.size : 64); im->up_fence = vka_fence_last() + 1;
        if (!im->snap) im->snap = malloc(256); if (im->snap) memcpy(im->snap, t->mem, t->L.size < 256 ? t->L.size : 256); }
}
void upload_fill(vka_img *im, const tex_t *t, VkCommandBuffer cb) {   // the same without tracking (ST_FILL)
    if (V.mali_staging && t->mem && t->L.size) {
        if (VKA_ENV("DM_VK_MALI_READBACK_OPT", 1)) mali_gw_sync_spans_locked(vka_done(), (uintptr_t)t->mem, (uintptr_t)t->mem + t->L.size, M6C_SRC_RECONCILE, NULL, 0, 0, 0);
        vka_mali_auth_reconcile((uintptr_t)t->mem, t->L.size);
    }
    im->tf_up = g_tf_epoch;
    uint8_t *c = im->vpool ? NULL : gw_content(t->mem, t->L.size, &im->gw_seen);
    if (!c && !im->vpool) c = unmapped_content(t);
    if (c) { tex_t tc = *t; tc.mem = c; upload(im, &tc, cb); free(c); g_gw_over++; } else upload(im, t, cb);
}
// tbuf (see img_create_ above). A buffer texture's image (img_create_: 2D rows of NVN_TBUF_ROW elements, back to back in the storage as the wrapped fetch assumes): rows [r0, r1) copied from the storage through
// scratch memory, in pieces of at most 4 MiB; the part of the last row past the storage's end is zeros (the storage holds exactly the elements, nothing past it is read).
// *nbytes (may be NULL): the bytes copied, added. 0 = no scratch, or no command buffer after a GPU hang (vka_up_point)
static int tbuf_rows_copy_ovr(vka_img *im, const tex_t *t, VkCommandBuffer cb, uint32_t r0, uint32_t r1, uint64_t *nbytes,
                              const uint8_t *ovr, size_t ovr_off, size_t ovr_len) {
    size_t pitch = (size_t)im->w * im->f.bpb, size = t->L.size; uint32_t step = pitch ? (uint32_t)((4u << 20) / pitch) : 0; if (!step) step = 1;
    if (r1 > im->h) r1 = im->h;
    for (uint32_t y0 = r0; y0 < r1; y0 += step) {
        uint32_t y1 = y0 + step < r1 ? y0 + step : r1; size_t piece = pitch * (y1 - y0);
        vka_span s; if (!vka_scratch(piece, 16, &s)) return 0;
        for (uint32_t y = y0; y < y1; y++) {
            size_t o = (size_t)y * pitch, n = o < size ? (size - o < pitch ? size - o : pitch) : 0;
            const uint8_t *src = (ovr && o >= ovr_off && o + n <= ovr_off + ovr_len) ? (ovr + (o - ovr_off)) : (t->mem + o);
            if (n) memcpy(s.ptr + (size_t)(y - y0) * pitch, src, n);
            if (n < pitch) memset(s.ptr + (size_t)(y - y0) * pitch + n, 0, pitch - n);
        }
        VkBufferImageCopy c = {s.off, im->w, y1 - y0, {im->aspect, 0, 0, 1}, {0, (int32_t)y0, 0}, {im->w, y1 - y0, 1}};
        vk.vkCmdCopyBufferToImage(cb, s.buf, im->img, VK_IMAGE_LAYOUT_GENERAL, 1, &c);
        if (nbytes) *nbytes += piece;
        if (!(cb = vka_up_point(cb))) return 0;
    }
    return 1;
}
static int tbuf_rows_copy(vka_img *im, const tex_t *t, VkCommandBuffer cb, uint32_t r0, uint32_t r1, uint64_t *nbytes) {
    return tbuf_rows_copy_ovr(im, t, cb, r0, r1, nbytes, NULL, 0, 0);
}
// 1024x8192 R8: the whole 8 MB was deswizzled and copied each time a glyph was rasterized into it). 0 = not such a texture (the caller uploads all of it).
// a buffer texture's rows (img_create_) the same way: one row of pitch bytes each, through tbuf_rows_copy (its last row ends at the storage's end)
int upload_rows_tracked_ovr(vka_img *im, const tex_t *t, VkCommandBuffer cb, size_t lo, size_t hi,
                                   const uint8_t *ovr, size_t ovr_off, size_t ovr_len, int from_gw) {
    if (im->mali_bc_dec) return 0;
    const nvn_texdesc *d = &t->d; const vka_fmt *f = &im->f; int tbuf = d->target == NVN_TEXTURE_TARGET_BUFFER;   // tbuf (see above)
    if (!(im->is_video || tbuf || (d->flags & (NVN_TEXTURE_FLAGS_LINEAR | NVN_TEXTURE_FLAGS_LINEAR_RENDER_TARGET))) || im->levels > 1 || im->layers > 1 || im->depth > 1 || f->kind >= 3) return 0;
    uint32_t bx = (im->w + f->bw - 1) / f->bw, by = (im->h + f->bh - 1) / f->bh; size_t pitch = (size_t)bx * f->bpb, st = tbuf ? pitch : im->d.stride ? im->d.stride : nvn_tex_linear_stride(d, &t->L, pitch);
    if (st < pitch) return 0;
    uint32_t r0 = (uint32_t)(lo / st), r1 = (uint32_t)((hi + st - 1) / st); if (r1 > by) r1 = by;
    if (r0 >= r1) r0 = 0, r1 = by;
    int prep_opt = from_gw && V.mali_staging && VKA_ENV("DM_VK_MALI_PREP_OPT", 1);
    int skip_prot = prep_opt || (!from_gw && im->hot_mode);
    if (!skip_prot && im->track) { im->stamp = nvn_dirty_now(); nvn_dirty_protect(t->mem, t->L.size); }   // stamp, protect, then read (upload_tracked)
    if (!skip_prot) img_edges_take(im);
    if (V.mali_staging && t->mem && t->L.size) {
        size_t sync_off = (size_t)r0 * st, sync_len = (size_t)(r1 - r0) * st;
        if (sync_off < t->L.size) {
            if (sync_off + sync_len > t->L.size) sync_len = t->L.size - sync_off;
            if (sync_len > 16 * 1024 * 1024) sync_len = 16 * 1024 * 1024;
            if (sync_len) {
                vka_mali_auth_reconcile((uintptr_t)t->mem + sync_off, sync_len);
                if (!(prep_opt && !ovr)) {
                    if (VKA_ENV("DM_VK_MALI_TEX_SHADOW_SYNC", 1)) vka_mali_sync_to_gpu((uintptr_t)t->mem + sync_off, sync_len);
                    else vka_mali_sync_invalidate_range((uintptr_t)t->mem + sync_off, sync_len);
                }
            }
        }
    }
    if (tbuf) { tbuf_rows_copy_ovr(im, t, cb, r0, r1, &g_rows_up, ovr, ovr_off, ovr_len); return 1; }   // tbuf (see above)
    vka_span s; if (!vka_scratch(pitch * (r1 - r0), 16, &s)) return 1;
    for (uint32_t y = r0; y < r1; y++) {
        size_t o = (size_t)y * st;
        const uint8_t *src = (ovr && o >= ovr_off && o + pitch <= ovr_off + ovr_len) ? (ovr + (o - ovr_off)) : (t->mem + o);
        memcpy(s.ptr + (size_t)(y - r0) * pitch, src, pitch);
    }
    uint32_t y0 = r0 * f->bh, y1 = r1 * f->bh > im->h ? im->h : r1 * f->bh;
    VkBufferImageCopy c = {s.off, bx * f->bw, (r1 - r0) * f->bh, {im->aspect, 0, 0, 1}, {0, (int32_t)y0, 0}, {im->w, y1 - y0, 1}};
    vk.vkCmdCopyBufferToImage(cb, s.buf, im->img, VK_IMAGE_LAYOUT_GENERAL, 1, &c);
    g_rows_up += pitch * (r1 - r0);
    return 1;
}
int upload_rows_tracked(vka_img *im, const tex_t *t, VkCommandBuffer cb, size_t lo, size_t hi) {
    return upload_rows_tracked_ovr(im, t, cb, lo, hi, NULL, 0, 0, 0);
}
// A dense block-linear 2D texture whose pages the CPU wrote since im->stamp (old): only the bands (one row of GOB blocks, one range of the storage) with a written page
// (within lo..hi) are deswizzled and copied, runs of them through scratch memory, as upload_sparse_parts does. Splatoon Raiders keeps an 8192x8192 BC5 texture (85.3 MiB with its levels)
// in memory beside data the CPU writes every frame: the whole texture was deswizzled and copied 9-10 times a frame (850 MB, 255 ms) for a few 64 KiB blocks. DM_VK_BANDS=0 = whole
// texture again. 0 = not such a texture, or content the GPU has pending writes over (the caller uploads all of it)
int upload_bands_tracked(vka_img *im, const tex_t *t, VkCommandBuffer cb, size_t lo, size_t hi, uint64_t old) {
    if (im->mali_bc_dec) return 0;
    const nvn_texdesc *d = &t->d; const vka_fmt *f = &im->f;
    if (!VKA_ENV("DM_VK_BANDS", 1) || im->vpool || im->m.z || im->is_video || vka_nan_on() || f->kind >= 3 || d->target == NVN_TEXTURE_TARGET_3D || d->target == NVN_TEXTURE_TARGET_BUFFER /* tbuf */ || im->depth > 1 ||
        (d->flags & (NVN_TEXTURE_FLAGS_LINEAR | NVN_TEXTURE_FLAGS_LINEAR_RENDER_TARGET)) || im->L.size < (1u << 20)) return 0;
    uint64_t seen; uint8_t *c = gw_content(t->mem, t->L.size, &seen);
    if (c) { free(c); return 0; }
    if ((c = unmapped_content(t))) { free(c); return 0; }
    im->gw_seen = seen;
    if (im->track) { im->stamp = nvn_dirty_now(); nvn_dirty_protect(t->mem, t->L.size); }   // stamp, protect, then read (upload_tracked)
    img_edges_take(im);
    if (V.mali_staging && t->mem && t->L.size && lo < hi && lo < t->L.size) {
        size_t sync_len = hi > t->L.size ? t->L.size - lo : hi - lo;
        if (sync_len > 16 * 1024 * 1024) sync_len = 16 * 1024 * 1024;
        if (sync_len) {
            vka_mali_auth_reconcile((uintptr_t)t->mem + lo, sync_len);
            if (VKA_ENV("DM_VK_MALI_TEX_SHADOW_SYNC", 1)) vka_mali_sync_to_gpu((uintptr_t)t->mem + lo, sync_len);
            else vka_mali_sync_invalidate_range((uintptr_t)t->mem + lo, sync_len);
        }
    }
    uint64_t up = 0;
    uint8_t *bst = NULL; uint32_t bst_cap = 0;
    for (uint32_t lv = 0; lv < im->levels; lv++) {
        uint32_t w = im->w >> lv ? im->w >> lv : 1, h = im->h >> lv ? im->h >> lv : 1;
        uint32_t bx = (w + f->bw - 1) / f->bw, by = (h + f->bh - 1) / f->bh; size_t pitch = (size_t)bx * f->bpb;
        uint32_t tl = lv + im->base;   // (the texture's level: image level lv is texture level lv + base, a soft texture's)
        uint32_t band_rows = by; uint64_t band_bytes = 0;
        if (nvn_deswizzle_block_rows(d, tl) != (int)by || nvn_deswizzle_bands(d, tl, &band_rows, &band_bytes)) band_rows = by, band_bytes = 0;
        for (uint32_t ly = 0; ly < im->layers; ly++) {
            uint64_t off, len; sub_range(d, &im->L, tl, ly, &off, &len);
            if (!len || off + len <= lo || off >= hi) continue;
            uint32_t nb = band_bytes ? (by + band_rows - 1) / band_rows : 1;
            if (bst_cap < nb) { free(bst); bst_cap = nb; if (!(bst = malloc(bst_cap))) { bst_cap = 0; return 0; } }
            int any = 0;
            for (uint32_t k = 0; k < nb; k++) {
                uint64_t bo = band_bytes ? (uint64_t)k * band_bytes : 0, bl = band_bytes ? (bo < len ? (len - bo < band_bytes ? len - bo : band_bytes) : 0) : len;
                if (!bl || off + bo + bl <= lo || off + bo >= hi) { bst[k] = 0; continue; }
                bst[k] = nvn_dirty_since_span(im->span, t->mem + off + bo, bl, old); any |= bst[k];
            }
            if (!any) continue;
            for (uint32_t k = 0, k1; k < nb; k = k1) {
                k1 = k + 1;
                if (!bst[k]) continue;
                size_t maxrun = 16u << 20; if (maxrun < (size_t)band_rows * pitch) maxrun = (size_t)band_rows * pitch;
                while (k1 < nb && (size_t)(k1 + 1 - k) * band_rows * pitch <= maxrun && bst[k1]) k1++;
                if (!band_bytes) k1 = nb;
                uint32_t y0 = k * band_rows, y1 = k1 * band_rows < by ? k1 * band_rows : by;
                size_t sz = (size_t)(y1 - y0) * pitch;
                vka_span s; if (!vka_scratch(sz, 16, &s)) { free(bst); return 0; }
                if (nvn_deswizzle_rows(d, tl, ly, t->mem, s.ptr - (size_t)y0 * pitch, pitch, y0, y1)) {
                    VRED_ONCE("texture serial %llu format %#x target %d: no CPU deswizzle", (unsigned long long)t->serial, d->format, d->target); free(bst); return 0; }
                uint32_t py0 = y0 * f->bh, py1 = y1 * f->bh > h ? h : y1 * f->bh;
                VkBufferImageCopy cp = {s.off, bx * f->bw, (y1 - y0) * f->bh, {im->aspect, lv, ly, 1}, {0, (int32_t)py0, 0}, {w, py1 - py0, 1}};
                vk.vkCmdCopyBufferToImage(cb, s.buf, im->img, VK_IMAGE_LAYOUT_GENERAL, 1, &cp);
                up += sz;
                if (!(cb = vka_up_point(cb))) { free(bst); return 0; }
            }
        }
    }
    free(bst);
    atomic_fetch_add_explicit(&g_up_bytes, up, memory_order_relaxed);
    return 1;
}
// A zero texel block: zeros, except ASTC, whose all-zero block is a reserved mode (the error colour): a void-extent block of colour (0, 0, 0, 0) there
static int is_astc(VkFormat v) { return v >= VK_FORMAT_ASTC_4x4_UNORM_BLOCK && v <= VK_FORMAT_ASTC_12x12_SRGB_BLOCK; }
static const uint8_t k_astc_zero[16] = {0xFC, 0xFD, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF};
static void astc_zero_blocks(uint8_t *p, size_t n) {   // the zeros of unmapped pages, as zero texels
    for (size_t i = 0; i + 16 <= n; i += 16) { uint64_t a, b; memcpy(&a, p + i, 8); memcpy(&b, p + i + 8, 8); if (!(a | b)) memcpy(p + i, k_astc_zero, 16); }
}
// Zero texels without staging: a buffer of zero blocks (first half) and of ASTC's zero blocks (second half), the source of every unmapped part of a sparse texture
enum { ZHALF = 2 << 20 };
static VkBuffer g_zbuf; static int g_zstate;   // 0 not tried, 1 made, -1 failed
static int zero_src(void) {
    if (g_zstate) return g_zstate > 0;
    g_zstate = -1;
    VkBufferCreateInfo bi = {VK_STRUCTURE_TYPE_BUFFER_CREATE_INFO, .size = 2 * ZHALF, .usage = VK_BUFFER_USAGE_TRANSFER_SRC_BIT};
    VkBuffer b; VkDeviceMemory m = VK_NULL_HANDLE; void *p = NULL;
    if (vk.vkCreateBuffer(V.dev, &bi, NULL, &b)) return 0;
    VkMemoryRequirements mr; vk.vkGetBufferMemoryRequirements(V.dev, b, &mr);
    uint32_t t = vka_mem_type(mr.memoryTypeBits, VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT | VK_MEMORY_PROPERTY_HOST_COHERENT_BIT, 0);
    VkMemoryAllocateInfo ai = {VK_STRUCTURE_TYPE_MEMORY_ALLOCATE_INFO, .allocationSize = mr.size, .memoryTypeIndex = t};
    if (t == UINT32_MAX || vk.vkAllocateMemory(V.dev, &ai, NULL, &m) || vk.vkBindBufferMemory(V.dev, b, m, 0) || vk.vkMapMemory(V.dev, m, 0, VK_WHOLE_SIZE, 0, &p)) {
        VRED("zero texel buffer not made: unmapped parts of sparse textures go through scratch memory"); if (m) vk.vkFreeMemory(V.dev, m, NULL); vk.vkDestroyBuffer(V.dev, b, NULL); return 0; }
    memset(p, 0, ZHALF);
    for (size_t k = 0; k < ZHALF; k += 16) memcpy((uint8_t *)p + ZHALF + k, k_astc_zero, 16);
    vk.vkUnmapMemory(V.dev, m);
    g_zbuf = b; g_zstate = 1; return 1;
}
// Block rows [y0, y1) of image level i, layer ly (w x h texels, bx blocks a row, pitch bytes a row) as zero texels from the zero buffer: 0 = not done (no buffer, or a row wider
// than it), the caller zeroes them through scratch memory
static int zero_rows(vka_img *im, VkCommandBuffer cb, uint32_t i, uint32_t ly, uint32_t w, uint32_t h, uint32_t bx, size_t pitch, uint32_t y0, uint32_t y1) {
    const vka_fmt *f = &im->f; uint32_t per = (uint32_t)(ZHALF / pitch);
    if (!per || !zero_src()) return 0;
    VkBufferImageCopy rg[64]; uint32_t n = 0;
    for (uint32_t y = y0; y < y1; y += per) {
        uint32_t ye = y + per < y1 ? y + per : y1, py0 = y * f->bh, py1 = ye * f->bh > h ? h : ye * f->bh;
        rg[n++] = (VkBufferImageCopy){is_astc(f->vk) ? ZHALF : 0, bx * f->bw, 0, {im->aspect, i, ly, 1}, {0, (int32_t)py0, 0}, {w, py1 - py0, 1}};
        if (n == 64) { vk.vkCmdCopyBufferToImage(cb, g_zbuf, im->img, VK_IMAGE_LAYOUT_GENERAL, n, rg); n = 0; }
    }
    if (n) vk.vkCmdCopyBufferToImage(cb, g_zbuf, im->img, VK_IMAGE_LAYOUT_GENERAL, n, rg);
    return 1;
}
// Zero texels without staging for BCn decompression: rows directly from g_zbuf
static int zero_rows_bcn(vka_img *im, VkCommandBuffer cb, uint32_t i, uint32_t ly, uint32_t w, uint32_t h, uint32_t py0, uint32_t py1, uint32_t bpp) {
    uint32_t row_bytes = w * bpp;
    uint32_t per = (uint32_t)(ZHALF / row_bytes);
    if (!per || !zero_src()) return 0;
    VkBufferImageCopy rg[64]; uint32_t n = 0;
    for (uint32_t py = py0; py < py1; py += per) {
        uint32_t pye = (py + per < py1) ? (py + per) : py1;
        rg[n++] = (VkBufferImageCopy){0, 0, 0, {im->aspect, i, ly, 1}, {0, (int32_t)py, 0}, {w, pye - py, 1}};
        if (n == 64) { vk.vkCmdCopyBufferToImage(cb, g_zbuf, im->img, VK_IMAGE_LAYOUT_GENERAL, n, rg); n = 0; }
    }
    if (n) vk.vkCmdCopyBufferToImage(cb, g_zbuf, im->img, VK_IMAGE_LAYOUT_GENERAL, n, rg);
    return 1;
}
// Tiles across image level i of a sparse residency image (its tile width in texels from the format's granularity)
static uint32_t rs_ntx(const vka_img *im, uint32_t i) { uint32_t w = im->w >> i ? im->w >> i : 1; return (w + im->rs_tw - 1) / im->rs_tw; }
// Image level i is bound tile by tile, and its bands are its rows of 64 KB tiles (one band = one tile high, tiles across x 64 KB): 1. A tiled level whose bands are not that
// shape (never seen) has all its tiles bound and is uploaded as a dense one
static int res_level(vka_img *im, uint32_t i, uint32_t band_rows, uint64_t band_bytes) {
    if (!im->rs || i >= vks_tiled(im->rs)) return 0;
    uint32_t ntx = rs_ntx(im, i), h = im->h >> i ? im->h >> i : 1, nty = (h + im->rs_th - 1) / im->rs_th;
    if (band_rows * im->f.bh == im->rs_th && band_bytes == (uint64_t)ntx * 0x10000) return 1;
    VRED_ONCE("sparse texture serial %llu level %u: bands of %u block rows / %llu bytes are not rows of %ux%u tiles: the level is bound whole", (unsigned long long)im->serial, i + im->base,
              band_rows, (unsigned long long)band_bytes, im->rs_tw, im->rs_th);
    for (uint32_t ly = 0; ly < im->layers; ly++) for (uint32_t ty = 0; ty < nty; ty++) for (uint32_t tx = 0; tx < ntx; tx++) vks_tile(im->rs, i, ly, tx, ty, 1);
    return 0;
}
// The bound tiles of bands [k, k1) of image level i, layer ly from staging s (rows from block row y0 at pitch): one copy region per run of bound tiles in a band
static void copy_bound(vka_img *im, VkCommandBuffer cb, const vka_span *s, uint32_t i, uint32_t ly, uint32_t w, uint32_t h, size_t pitch, uint32_t band_rows, uint32_t k, uint32_t k1, uint32_t y0) {
    const vka_fmt *f = &im->f; uint32_t ntx = rs_ntx(im, i), bx = (w + f->bw - 1) / f->bw;
    VkBufferImageCopy rg[32]; uint32_t n = 0;
    for (uint32_t kk = k; kk < k1; kk++) {
        uint32_t r0 = kk * band_rows, py0 = r0 * f->bh; if (py0 >= h) break;
        uint32_t py1 = (r0 + band_rows) * f->bh > h ? h : (r0 + band_rows) * f->bh;
        for (uint32_t tx = 0, t1; tx < ntx; tx = t1 + 1) {
            for (t1 = tx; t1 < ntx && vks_tile_bound(im->rs, i, ly, t1, kk); t1++) {}
            if (t1 == tx) continue;
            uint32_t px0 = tx * im->rs_tw, px1 = t1 * im->rs_tw > w ? w : t1 * im->rs_tw;
            rg[n++] = (VkBufferImageCopy){s->off + (VkDeviceSize)(r0 - y0) * pitch + (VkDeviceSize)(px0 / f->bw) * f->bpb, bx * f->bw, (py1 - py0 + f->bh - 1) / f->bh * f->bh,
                                          {im->aspect, i, ly, 1}, {(int32_t)px0, (int32_t)py0, 0}, {px1 - px0, py1 - py0, 1}};
            if (n == 32) { vk.vkCmdCopyBufferToImage(cb, s->buf, im->img, VK_IMAGE_LAYOUT_GENERAL, n, rg); n = 0; }
        }
    }
    if (n) vk.vkCmdCopyBufferToImage(cb, s->buf, im->img, VK_IMAGE_LAYOUT_GENERAL, n, rg);
}
// Levels and layers of a sparse texture's image whose pages or mappings changed since (gen, stamp), or all of them, gathered from the page table and deswizzled by bands:
// a band is one row of GOB blocks (8 << block height block rows), which is one range of the storage. Bands with nothing mapped are zero texels from the zero buffer, bands that
// did not change (all = 0) are left alone, and runs of mapped bands go through scratch memory of at most 16 MiB a run, gathered from the page table (unmapped pages of a
// band as zero texels): the staging is about what is mapped, never a whole level (Mario Kart World 1.8.0's 6144x6144 RGBA8 array levels, 144 MiB each, have about half of
// their pages mapped at boot, and its 8192x8192 x68 arrays' levels a few MiB in all). 3D textures go by whole levels, as before. Each run is a point where the upload
// batch may go to the queue (vka_up_point)
static void upload_sparse_parts(vka_img *im, VkCommandBuffer cb, uint64_t gen, uint64_t stamp, int all, int bind_only) {
    const nvn_texdesc *d = &im->d; const vka_fmt *f = &im->f; uint64_t mem = (uint64_t)(uintptr_t)im->mem;
    uint8_t *part = NULL, *bst = NULL; uint64_t cap = 0, up = 0, mapped = 0, zeroed = 0; unsigned nsub = 0, nzero = 0; uint32_t bst_cap = 0;
    int is3d = d->target == NVN_TEXTURE_TARGET_3D, sparse_batch = 0;
    for (uint32_t i = 0; i < im->levels && cb; i++) {
        uint32_t lv = i + im->base, w = im->w >> i ? im->w >> i : 1, h = im->h >> i ? im->h >> i : 1;
        int native_bw = 4, native_bh = 4, native_bpb = nvn_fmt_bpb(d->format, &native_bw, &native_bh);
        if (!im->mali_bc_dec) {
            native_bw = f->bw; native_bh = f->bh; native_bpb = f->bpb;
        }
        uint32_t bx = (w + native_bw - 1) / native_bw, by = (h + native_bh - 1) / native_bh;
        size_t pitch = (size_t)bx * native_bpb;
        // Bands: block rows and storage bytes of each (a 3D level: one band of all of it)
        uint32_t band_rows = by; uint64_t band_bytes = 0;
        if (is3d || nvn_deswizzle_block_rows(d, lv) != (int)by || nvn_deswizzle_bands(d, lv, &band_rows, &band_bytes)) band_rows = by, band_bytes = 0;
        for (uint32_t ly = 0; ly < im->layers && cb; ly++) {
            uint64_t off, len; sub_range(d, &im->L, lv, ly, &off, &len);
            if (!len || (!all && !nvn_sparse_since(im->vpool, mem + off, len, gen, stamp))) continue;
            uint32_t nb = band_bytes ? (by + band_rows - 1) / band_rows : 1;
            // Band k: 0 = left alone, 1 = zero texels, 2 = from the page table
            #define BAND_OFF(k) ((uint64_t)(k) * band_bytes)
            #define BAND_LEN(k) (band_bytes ? (BAND_OFF(k) < len ? (len - BAND_OFF(k) < band_bytes ? len - BAND_OFF(k) : band_bytes) : 0) : len)
            // (a band is redone only when it changed: unmapped since the last upload counts, so a run never mixes changed and unchanged bands)
            #define BAND_CHANGED(k) (all || nvn_sparse_since(im->vpool, mem + off + BAND_OFF(k), BAND_LEN(k), gen, stamp))
            #define BAND_STATE(k) (!BAND_LEN(k) ? all : !BAND_CHANGED(k) ? 0 : nvn_sparse_any(im->vpool, mem + off + BAND_OFF(k), BAND_LEN(k)) ? 2 : 1)
            int any = 0;
            // A sparse residency image's tiled level (vka_sparse.c): a band is one row of 64 KB tiles. Each changed tile is bound when a page of it is mapped and unbound when
            // none is; a band with a bound tile is gathered (2) and only its bound tiles copied, the rest is left alone (0: unbound tiles read 0, no zero texels)
            int rt = res_level(im, i, band_rows, band_bytes);
            if (bind_only && !rt) continue;   // (a GPU-written image's levels past the tiled ones are bound whole, vks_new; their content is the GPU's)
            if (bst_cap < nb) { free(bst); bst_cap = nb; if (!(bst = malloc(bst_cap))) { bst_cap = 0; VRED("sparse texture serial %llu: band states not allocated", (unsigned long long)im->serial); goto out; } }
            for (uint32_t k = 0; k < nb; k++) {
                if (!rt) { bst[k] = (uint8_t)BAND_STATE(k); continue; }
                int b2 = 0;
                if (BAND_CHANGED(k)) for (uint32_t tx = 0; tx < rs_ntx(im, i); tx++) {
                    uint64_t po = off + BAND_OFF(k) + (uint64_t)tx * 0x10000;
                    b2 |= vks_tile(im->rs, i, ly, tx, k, po < off + len && nvn_sparse_any(im->vpool, mem + po, 0x10000));
                }
                bst[k] = b2 ? 2 : 0;
            }
            if (bind_only) continue;
            for (uint32_t k = 0, k1; k < nb && cb; k = k1) {
                int st = bst[k]; k1 = k + 1;
                size_t maxrun = (im->mali_bc_dec ? 1u : 16u) << 20; if (maxrun < (size_t)band_rows * pitch) maxrun = (size_t)band_rows * pitch;
                while (k1 < nb && (size_t)(k1 + 1 - k) * band_rows * pitch <= maxrun && bst[k1] == st) k1++;
                if (!band_bytes) k1 = nb;
                uint32_t y0 = k * band_rows, y1 = k1 * band_rows < by ? k1 * band_rows : by;
                if (!st) continue;
                any = 1;
                size_t sz = (size_t)(y1 - y0) * pitch * (is3d ? (im->depth >> i ? im->depth >> i : 1) : 1);
                uint32_t py0 = y0 * native_bh, py1 = y1 * native_bh > h ? h : y1 * native_bh;
                uint32_t dz = is3d ? (im->depth >> i ? im->depth >> i : 1) : 1;
                if (im->mali_bc_dec) {
                    uint32_t run_h = py1 - py0;
                    uint32_t dst_bpp = (uint32_t)vka_bc_dst_bpp(d->format);
                    size_t dec_sz = (size_t)w * run_h * dst_bpp * dz;
                    if (st == 1 && !is3d && zero_rows_bcn(im, cb, i, ly, w, h, py0, py1, dst_bpp)) {
                        zeroed += dec_sz;
                        continue;
                    }
                    vka_span s = {0}, s_in = {0};
                    if (st == 1) {
                        if (!vka_scratch(dec_sz, 16, &s)) {
                            VRED("sparse texture serial %llu: no scratch memory for level %u layer %u (%zu bytes)", (unsigned long long)im->serial, lv, ly, dec_sz);
                            goto out;
                        }
                        memset(s.ptr, 0, dec_sz);
                        zeroed += dec_sz;
                    } else {
                        int fb_reason = 0;
                        int want_gpu = vka_bc_gpu_want(im, d->format, w, run_h, &fb_reason);
                        int use_gpu = 0;
                        if (want_gpu && VKA_ENV("DM_VK_MALI_BC_DECODE", 0) == 3) {
                            uint32_t limz = V.props.limits.maxComputeWorkGroupCount[2];
                            if (!sz || !dec_sz || !dz || (limz && dz > limz) ||
                                (V.sb_range && ((VkDeviceSize)sz > V.sb_range || (VkDeviceSize)dec_sz > V.sb_range))) {
                                want_gpu = 0;
                                fb_reason = 1;
                            }
                        }
                        if (want_gpu) {
                            VkDeviceSize align = vka_mali_bc_scratch_align();
                            if (vka_scratch(sz, align, &s_in) && vka_scratch(dec_sz, align, &s)) {
                                use_gpu = 1;
                            } else {
                                vka_bc_prof_fb(4); // scratch_fail
                            }
                        } else if (fb_reason > 0) {
                            vka_bc_prof_fb(fb_reason);
                        }
                        if (!use_gpu && !vka_scratch(dec_sz, 16, &s)) {
                            VRED("sparse texture serial %llu: no scratch memory for level %u layer %u (%zu bytes)", (unsigned long long)im->serial, lv, ly, dec_sz);
                            goto out;
                        }
                        uint64_t so = off + BAND_OFF(k), sl = band_bytes ? BAND_OFF(k1) - BAND_OFF(k) : len;
                        if (so + sl > off + len) sl = off + len - so;
                        if (sl > cap) {
                            free(part); cap = sl;
                            if (!(part = malloc(cap))) {
                                VRED("sparse texture serial %llu: copy of %llu bytes not allocated", (unsigned long long)im->serial, (unsigned long long)sl);
                                goto out;
                            }
                        }
                        uint64_t bc_rb_t0 = now_ns();
                        mapped += sl - nvn_sparse_copy(im->vpool, part, mem + so, sl);
                        uint8_t *bc_linear = use_gpu ? s_in.ptr : malloc(sz);
                        if (!bc_linear) {
                            VRED("sparse texture serial %llu: malloc failed for %zu bytes", (unsigned long long)im->serial, sz);
                            goto out;
                        }
                        if (nvn_deswizzle_rows(d, lv, ly, (const uint8_t *)((uintptr_t)part - (uintptr_t)so), bc_linear - (size_t)y0 * pitch, pitch, y0, y1)) {
                            VRED_ONCE("texture serial %llu format %#x target %d: no CPU deswizzle", (unsigned long long)im->serial, d->format, d->target);
                            if (!use_gpu) free(bc_linear);
                            goto out;
                        }
                        uint64_t bc_rb_ns = now_ns() - bc_rb_t0;
                        int decoded_on_gpu = 0;
                        if (use_gpu) {
                            uint64_t gpu_t0 = now_ns();
                            if (vka_bc_gpu_dispatch(cb, d->format, s_in.buf, s_in.off, sz,
                                                    s.buf, s.off, dec_sz, w, run_h, dz, bx, y1 - y0)) {
                                uint64_t gpu_rec_ns = now_ns() - gpu_t0;
                                vka_bc_prof_gpu_note(VKA_BC_SITE_SPARSE, im->serial, d->format, w, run_h, sz, dec_sz,
                                                     gpu_rec_ns, bc_rb_ns, (uint64_t)sz + (uint64_t)dec_sz, !sparse_batch);
                                sparse_batch = 1;
                                decoded_on_gpu = 1;
                            } else {
                                vka_bc_prof_fb(5); // dispatch_fail
                            }
                        }
                        if (!decoded_on_gpu) {
                            uint64_t bc_cpu_t0 = now_ns();
                            for (uint32_t iz = 0; iz < dz; iz++) {
                                const uint8_t *src_slice = bc_linear + iz * ((size_t)(y1 - y0) * pitch);
                                uint8_t *dst_slice = s.ptr + iz * ((size_t)w * run_h * dst_bpp);
                                vka_bc_decode(d->format, src_slice, dst_slice, w, run_h);
                            }
                            uint64_t bc_cpu_ns = now_ns() - bc_cpu_t0;
                            vka_bc_prof_note(VKA_BC_SITE_SPARSE, im->serial, d->format, w, run_h, sz, dec_sz, bc_cpu_ns, bc_rb_ns);
                            if (!use_gpu) free(bc_linear);
                        }
                        up += dec_sz;
                    }
                    VkBufferImageCopy c = {s.off, 0, 0, {im->aspect, i, ly, 1}, {0, (int32_t)py0, 0}, {w, run_h, dz}};
                    vk.vkCmdCopyBufferToImage(cb, s.buf, im->img, VK_IMAGE_LAYOUT_GENERAL, 1, &c);
                    cb = vka_up_point(cb);
                } else {
                    if (st == 1 && !is3d && zero_rows(im, cb, i, ly, w, h, bx, pitch, y0, y1)) { zeroed += sz; continue; }
                    vka_span s; if (!vka_scratch(sz, 16, &s)) { VRED("sparse texture serial %llu: no scratch memory for level %u layer %u (%zu bytes)", (unsigned long long)im->serial, lv, ly, sz); goto out; }
                    if (st == 1) { if (is_astc(f->vk)) for (size_t q = 0; q + 16 <= sz; q += 16) memcpy(s.ptr + q, k_astc_zero, 16); else memset(s.ptr, 0, sz); zeroed += sz; }
                    else {
                        uint64_t so = off + BAND_OFF(k), sl = band_bytes ? BAND_OFF(k1) - BAND_OFF(k) : len;
                        if (so + sl > off + len) sl = off + len - so;
                        if (sl > cap) { free(part); cap = sl; if (!(part = malloc(cap))) { VRED("sparse texture serial %llu: copy of %llu bytes not allocated", (unsigned long long)im->serial, (unsigned long long)sl); goto out; } }
                        mapped += sl - nvn_sparse_copy(im->vpool, part, mem + so, sl);
                        if (is_astc(f->vk)) astc_zero_blocks(part, sl);
                        // the deswizzler reads level lv of layer ly at its offset in the whole storage, and writes row y at y * pitch: part holds just this run's bytes
                        if (nvn_deswizzle_rows(d, lv, ly, (const uint8_t *)((uintptr_t)part - (uintptr_t)so), s.ptr - (size_t)y0 * pitch, pitch, y0, y1)) {
                            VRED_ONCE("texture serial %llu format %#x target %d: no CPU deswizzle", (unsigned long long)im->serial, d->format, d->target); goto out; }
                        up += sz;
                    }
                    uint32_t py0 = y0 * f->bh, py1 = y1 * f->bh > h ? h : y1 * f->bh;
                    uint32_t dz = is3d ? (im->depth >> i ? im->depth >> i : 1) : 1;
                    VkBufferImageCopy c = {s.off, bx * f->bw, (y1 - y0) * f->bh, {im->aspect, i, ly, 1}, {0, (int32_t)py0, 0}, {w, py1 - py0, dz}};
                    if (rt) copy_bound(im, cb, &s, i, ly, w, h, pitch, band_rows, k, k1, y0);   // only the bound tiles (an unbound one takes no write)
                    else vk.vkCmdCopyBufferToImage(cb, s.buf, im->img, VK_IMAGE_LAYOUT_GENERAL, 1, &c);
                    cb = vka_up_point(cb);
                }
            }
            #undef BAND_STATE
            #undef BAND_CHANGED
            #undef BAND_LEN
            #undef BAND_OFF
            nsub += any; if (any && !nvn_sparse_any(im->vpool, mem + off, len)) nzero++;
        }
    }
out:
    free(part); free(bst);
    static _Atomic int nl; if (nsub && atomic_fetch_add(&nl, 1) < 64)
        VLOG("sparse texture serial %llu %ux%u layers %u levels %u+%u of %u format %#x: %u levels x layers uploaded (%u with nothing mapped), %.1f MiB through staging, %.1f MiB of zero texels, %.1f MiB of pages mapped behind them%s",
             (unsigned long long)im->serial, im->d.width, im->d.height, im->layers, im->base, im->levels, im->base + im->levels, d->format, nsub, nzero, up / 1048576.0, zeroed / 1048576.0, mapped / 1048576.0, all ? "" : " (changed since the last upload)");
}
void upload_sparse(vka_img *im, VkCommandBuffer cb, int all) {   // generation and stamp, protect the physical pages behind it, then read (nvn_mtl.m pkg_upload)
    uint64_t gen = im->vgen, stamp = im->stamp;
    im->vgen = nvn_sparse_gen(); im->stamp = nvn_dirty_now(); nvn_sparse_protect(im->vpool, (uint64_t)(uintptr_t)im->mem, im->L.size);
    upload_sparse_parts(im, cb, gen, stamp, all, 0);
}
// A GPU-written sparse texture's residency image (sparse_gpu): its tiles bound where pages are mapped and unbound where none is, nothing read (all: every tile; else those whose
// mappings changed since). Open: a tile bound again starts with what its memory slot held (the Switch keeps the physical page's content), not cleared
void sparse_bind(vka_img *im, VkCommandBuffer cb, int all) {
    uint64_t gen = im->vgen, stamp = im->stamp;
    im->vgen = nvn_sparse_gen(); im->stamp = nvn_dirty_now();
    upload_sparse_parts(im, cb, gen, stamp, all, 1);
    static _Atomic int n; if (atomic_fetch_add(&n, 1) < 24)
        VLOG("sparse GPU-written texture serial %llu %ux%u layers %u levels %u format %#x: tiles bound %s, %.1f MiB bound of %.1f MiB of address space", (unsigned long long)im->serial, im->w, im->h, im->layers,
             im->levels, im->d.format, all ? "at its first use" : "again (its mappings changed)", vks_img_bytes(im->rs) / 1048576.0, im->va / 1048576.0);
}

// Guest storage → image: every level and layer deswizzled (block-linear) or copied by rows (LINEAR, pitch d.stride) into scratch memory, then one copy per piece
static void upload_(vka_img *im, const tex_t *t, VkCommandBuffer cb, uint64_t *nbytes);
// Large block-linear uploads deswizzled on several threads (DM_VK_UPLOAD_MT, live: helper threads, default 3, 0 = on the calling thread only): a texture's pieces (each level
// and layer) are cut into runs of block rows (nvn_deswizzle_rows, at least ~64 KB each) that the helpers and the calling thread take in turn; the copies are recorded after
// all of them, in the same order as before. Only uploads of at least DM_VK_UPLOAD_MT_MIN bytes (default 256 KB): the first uploads of a level's textures came in loading
// frames, 1-93 textures a frame, all deswizzled on the replay thread one after another
typedef struct { const nvn_texdesc *d; const uint8_t *src; uint8_t *dst; size_t pitch; uint32_t lv, ly, y0, y1; _Atomic int *bad; } up_part;   // bad: its piece's flag
// The cursor holds the batch size in its high word and the next index in its low word.
// Claim both together: a delayed worker can see the same index in a smaller batch where that index is out of bounds.
// Publishing the cursor makes the parts visible to a successful claim. If the same cursor recurs in a later batch,
// the claim acquires that batch's parts. The owner can replace them only after the worker publishes its completion.
static struct {
    pthread_mutex_t mu;
    pthread_cond_t cv, done_cv;
    up_part *parts;
    _Atomic uint64_t cursor;
    _Atomic uint32_t done;
    _Atomic int fail;
    uint64_t gen;
    int nth;
} UP = {PTHREAD_MUTEX_INITIALIZER, PTHREAD_COND_INITIALIZER, PTHREAD_COND_INITIALIZER};
static pthread_mutex_t g_up_one = PTHREAD_MUTEX_INITIALIZER;   // one parallel upload at a time (another thread's upload runs on its own thread)
static void up_run(void) {   // take parts until none is left
    for (;;) {
        uint64_t cursor = atomic_load(&UP.cursor);
        uint32_t part_index = (uint32_t)cursor;
        uint32_t part_count = (uint32_t)(cursor >> 32);
        if (part_index >= part_count) return;
        if (!atomic_compare_exchange_weak(&UP.cursor, &cursor, cursor + 1)) continue;
        up_part *q = &UP.parts[part_index];
        if (nvn_deswizzle_rows(q->d, q->lv, q->ly, q->src, q->dst, q->pitch, q->y0, q->y1)) { atomic_store(&UP.fail, 1); atomic_store(q->bad, 1); }
        if (atomic_fetch_add(&UP.done, 1) + 1 == part_count) {
            pthread_mutex_lock(&UP.mu);
            pthread_cond_broadcast(&UP.done_cv);
            pthread_mutex_unlock(&UP.mu);
        }
    }
}
static void *up_main(void *a) {
    (void)a; pthread_setname_np(pthread_self(), "vk-upload"); vka_fp_host("vk-upload");
    uint64_t seen = 0;
    for (;;) {
        pthread_mutex_lock(&UP.mu); while (UP.gen == seen) pthread_cond_wait(&UP.cv, &UP.mu); seen = UP.gen; pthread_mutex_unlock(&UP.mu);
        up_run();
    }
    return NULL;
}
// 1 = done in parallel (fail: a piece could not be deswizzled); 0 = not here (the caller does it piece by piece)
static int up_parallel(up_part *p, uint32_t n, int *fail) {
    int want = VKA_ENV("DM_VK_UPLOAD_MT", 3); if (want <= 0 || n < 2) return 0;
    if (want > 6) want = 6;
    if (pthread_mutex_trylock(&g_up_one)) return 0;
    while (UP.nth < want) { pthread_t th; if (pthread_create(&th, NULL, up_main, NULL)) break; pthread_detach(th); UP.nth++; }
    if (!UP.nth) { pthread_mutex_unlock(&g_up_one); return 0; }
    pthread_mutex_lock(&UP.mu);
    atomic_store(&UP.fail, 0);
    atomic_store(&UP.done, 0);
    UP.parts = p;
    atomic_store(&UP.cursor, (uint64_t)n << 32);
    UP.gen++;
    pthread_cond_broadcast(&UP.cv);
    pthread_mutex_unlock(&UP.mu);
    up_run();   // this thread takes parts too
    pthread_mutex_lock(&UP.mu);
    while (atomic_load(&UP.done) < n) pthread_cond_wait(&UP.done_cv, &UP.mu);
    atomic_store(&UP.cursor, 0);
    pthread_mutex_unlock(&UP.mu);
    *fail = atomic_load(&UP.fail);
    pthread_mutex_unlock(&g_up_one);
    return 1;
}
// The block-linear pieces of a texture of at least DM_VK_UPLOAD_MT_MIN bytes, deswizzled in parallel into their scratch spans and copied; 0 = not taken (the serial path does it)
static int upload_mt(vka_img *im, const tex_t *t, VkCommandBuffer cb, uint64_t *nbytes) {
    const nvn_texdesc *d = &t->d; const vka_fmt *f = &im->f;
    int is3d = d->target == NVN_TEXTURE_TARGET_3D;
    if (vka_nan_on() || im->is_video || (d->flags & (NVN_TEXTURE_FLAGS_LINEAR | NVN_TEXTURE_FLAGS_LINEAR_RENDER_TARGET)) || f->kind >= 3) return 0;
    uint64_t total = 0; uint32_t npieces = im->levels * im->layers;
    for (uint32_t lv = 0; lv < im->levels; lv++) {
        uint32_t w = im->w >> lv ? im->w >> lv : 1, h = im->h >> lv ? im->h >> lv : 1, z = is3d ? (im->depth >> lv ? im->depth >> lv : 1) : 1;
        total += (uint64_t)((w + f->bw - 1) / f->bw) * f->bpb * ((h + f->bh - 1) / f->bh) * z * im->layers;
    }
    int minb = VKA_ENV("DM_VK_UPLOAD_MT_MIN", 256 << 10);
    if (total < (uint64_t)(minb > 0 ? minb : 1) || npieces > 4096 || VKA_ENV("DM_VK_UPLOAD_MT", 3) <= 0) return 0;
    typedef struct { vka_span s; uint32_t lv, ly, w, h, z, bx, by; size_t pitch; _Atomic int bad; } piece_t;
    piece_t *pc = malloc(npieces * sizeof *pc); up_part *parts = NULL; uint32_t np = 0, cap = 0;
    if (!pc) return 0;
    uint32_t k = 0;
    for (uint32_t lv = 0; lv < im->levels; lv++) {
        uint32_t w = im->w >> lv ? im->w >> lv : 1, h = im->h >> lv ? im->h >> lv : 1, z = is3d ? (im->depth >> lv ? im->depth >> lv : 1) : 1;
        uint32_t bx = (w + f->bw - 1) / f->bw, by = (h + f->bh - 1) / f->bh; size_t pitch = (size_t)bx * f->bpb, piece = pitch * by * z;
        int rows = nvn_deswizzle_block_rows(d, lv + im->base);   // (the texture's level: image level lv is texture level lv + base, a soft texture's)
        if (rows < 0 || (uint32_t)rows != by) { free(pc); free(parts); return 0; }   // (a shape the serial path reports)
        for (uint32_t ly = 0; ly < im->layers; ly++, k++) {
            piece_t *q = &pc[k]; *q = (piece_t){{0}, lv, ly, w, h, z, bx, by, pitch, 0};
            if (!vka_scratch(piece, 16, &q->s)) goto cut;   // (no scratch: as the serial path, the pieces before it are uploaded)
            // Runs of block rows of at least ~64 KB (all slices of a 3D level in each)
            uint32_t per = (uint32_t)((65536 + pitch * z - 1) / (pitch * z)); if (!per) per = 1;
            for (uint32_t y = 0; y < by; y += per) {
                if (np == cap) { cap = cap ? cap * 2 : 64; up_part *n2 = realloc(parts, cap * sizeof *parts); if (!n2) { free(pc); free(parts); return 0; } parts = n2; }
                parts[np++] = (up_part){d, t->mem, q->s.ptr, pitch, lv + im->base, ly, y, y + per < by ? y + per : by, &q->bad};
            }
        }
    }
cut:;
    int fail = 0;
    if (!up_parallel(parts, np, &fail)) { for (uint32_t i = 0; i < np; i++) if (nvn_deswizzle_rows(parts[i].d, parts[i].lv, parts[i].ly, parts[i].src, parts[i].dst, parts[i].pitch, parts[i].y0, parts[i].y1)) { fail = 1; *parts[i].bad = 1; } }
    free(parts);
    // A piece that could not be deswizzled ends the upload there, as on the serial path: the pieces before it are copied, it and those after it are not
    if (fail) VRED_ONCE("texture serial %llu format %#x target %d: no CPU deswizzle", (unsigned long long)t->serial, d->format, d->target);
    uint64_t bytes = 0;
    for (uint32_t i = 0; i < k; i++) {
        piece_t *q = &pc[i];
        if (atomic_load(&q->bad)) break;
        VkBufferImageCopy c = {q->s.off, q->bx * f->bw, q->by * f->bh, {im->aspect, q->lv, q->ly, 1}, {0, 0, 0}, {q->w, q->h, q->z}};
        vk.vkCmdCopyBufferToImage(cb, q->s.buf, im->img, VK_IMAGE_LAYOUT_GENERAL, 1, &c);
        bytes += q->pitch * q->by * q->z;
    }
    free(pc);
    *nbytes = bytes;
    return 1;
}
void upload(vka_img *im, const tex_t *t, VkCommandBuffer cb) {   // (callers hold g_tmu)
    // Mali staging: sync the texture's guest RAM region into the shadow buffer before reading t->mem via CPU.
    // This is a no-op when V.mali_staging == 0 or when t->mem is not in a Mali shadow segment.
    vka_mali_auth_reconcile((uintptr_t)t->mem, t->L.size);
    vka_mali_sync_to_gpu((uintptr_t)t->mem, t->L.size);
    im->sb_ok = 0;   // DM_VK_REUP_SAME: the image's content is this upload's now (same_note sets the hashes again after a tracked one)
    // the storage's texels are the texture's size: a scaled image is made 1x first (vka_resscale.inc); when that cannot be done now, the upload is left out
    if (im->rsc && rs_set_locked(im, cb, 0, RS_WHY_UPLOAD, 0) <= 0) { vka_rs_st.skip++; VRED_ONCE("res scale: an upload into scaled texture serial %llu was left out (it could not be made 1x then)", (unsigned long long)im->serial); return; }
    if (im->m.z) img_own(im, cb);   // a CPU write into a zero-shared image's storage (vka_tex_prepare): memory of its own before the upload
    uint64_t t0 = now_ns(), nb = 0; upload_(im, t, cb, &nb);
    atomic_fetch_add_explicit(&g_up_ns, now_ns() - t0, memory_order_relaxed); atomic_fetch_add_explicit(&g_up_bytes, nb, memory_order_relaxed);
}
static void upload_(vka_img *im, const tex_t *t, VkCommandBuffer cb, uint64_t *nbytes) {
    if (t->d.target == NVN_TEXTURE_TARGET_BUFFER) { uint64_t nb = 0; tbuf_rows_copy(im, t, cb, 0, im->h, &nb); *nbytes = nb; return; }   // a buffer texture: its rows (img_create_)
    if (!im->mali_bc_dec && !im->vpool && upload_mt(im, t, cb, nbytes)) return;   // (a sparse pool's storage is read through its page table below, never at its address)
    const nvn_texdesc *d = &t->d; const vka_fmt *f = &im->f;
    int linear = im->is_video || (d->flags & (NVN_TEXTURE_FLAGS_LINEAR | NVN_TEXTURE_FLAGS_LINEAR_RENDER_TARGET)), is3d = d->target == NVN_TEXTURE_TARGET_3D;
    if (f->kind >= 3) { VRED_ONCE("depth / stencil textures are not uploaded from guest memory yet (format %#x)", d->format); return; }
    if (linear && (im->levels > 1 || im->layers > 1 || is3d)) { VRED_ONCE("linear texture with levels or layers (format %#x %ux%u): only level 0 uploaded", d->format, d->width, d->height); }
    uint64_t bytes = 0;
    // A sparse pool's texture: gathered from its page table by bands, unmapped ones as zero texels (until 2026-11-03 a copy of its whole range was made first)
    if (im->vpool) { if (!im->vbind) upload_sparse_parts(im, cb, 0, 0, 1, 0); return; }   // (a GPU-written one's content is the GPU's: sparse_bind)
    uint8_t *part = NULL; const uint8_t *src = t->mem;
    for (uint32_t lv = 0; lv < (linear ? 1 : im->levels); lv++) {
        uint32_t w = im->w >> lv ? im->w >> lv : 1, h = im->h >> lv ? im->h >> lv : 1, z = is3d ? (im->depth >> lv ? im->depth >> lv : 1) : 1;
        uint32_t bx = (w + f->bw - 1) / f->bw, by = (h + f->bh - 1) / f->bh;
        size_t pitch = (size_t)bx * f->bpb, piece = pitch * by * z;
        size_t stride = !linear ? pitch : im->d.stride ? im->d.stride : nvn_tex_linear_stride(d, &t->L, pitch);
        if (stride < pitch) {
            VRED_ONCE("texture serial %llu: linear upload stride %zu is smaller than row size %zu", (unsigned long long)t->serial, stride, pitch);
            free(part);
            return;
        }
        for (uint32_t ly = 0; ly < (linear ? 1 : im->layers); ly++) {
            if (im->mali_bc_dec) {
                int bc_bw = 4, bc_bh = 4, bc_bpb = nvn_fmt_bpb(d->format, &bc_bw, &bc_bh);
                uint32_t bc_bx = (w + bc_bw - 1) / bc_bw, bc_by = (h + bc_bh - 1) / bc_bh;
                size_t bc_pitch = (size_t)bc_bx * bc_bpb, bc_piece = bc_pitch * bc_by * z;
                uint32_t dst_bpp = (uint32_t)vka_bc_dst_bpp(d->format);
                size_t dec_piece = (size_t)w * h * dst_bpp * z;

                int fb_reason = 0;
                int want_gpu = vka_bc_gpu_want(im, d->format, w, h, &fb_reason);
                vka_span s_in = {0}, s_out = {0};
                int use_gpu = 0;
                if (want_gpu && VKA_ENV("DM_VK_MALI_BC_DECODE", 0) == 3) {
                    uint32_t limz = V.props.limits.maxComputeWorkGroupCount[2];
                    size_t l_align = (d->flags & NVN_TEXTURE_FLAGS_LINEAR_RENDER_TARGET) ? 128 : 32;
                    size_t l_def_st = (bc_pitch + l_align - 1) & ~(l_align - 1);
                    size_t l_st = im->d.stride ? im->d.stride : d->stride ? d->stride : l_def_st;
                    if (!bc_piece || !dec_piece || !z || (limz && z > limz) ||
                        (V.sb_range && ((VkDeviceSize)bc_piece > V.sb_range || (VkDeviceSize)dec_piece > V.sb_range)) ||
                        (linear && l_st < bc_pitch)) {
                        want_gpu = 0;
                        fb_reason = 1;
                    }
                }
                if (want_gpu) {
                    VkDeviceSize align = vka_mali_bc_scratch_align();
                    if (vka_scratch(bc_piece, align, &s_in) && vka_scratch(dec_piece, align, &s_out)) {
                        use_gpu = 1;
                    } else {
                        vka_bc_prof_fb(4); // scratch_fail
                    }
                } else if (fb_reason > 0) {
                    vka_bc_prof_fb(fb_reason);
                }

                if (use_gpu) {
                    uint64_t bc_rb_t0 = now_ns();
                    if (linear) {
                        size_t align = (d->flags & NVN_TEXTURE_FLAGS_LINEAR_RENDER_TARGET) ? 128 : 32;
                        size_t default_st = (bc_pitch + align - 1) & ~(align - 1);
                        size_t st = im->d.stride ? im->d.stride : d->stride ? d->stride : default_st;
                        for (uint32_t y = 0; y < bc_by; y++) memcpy(s_in.ptr + y * bc_pitch, src + y * st, bc_pitch);
                    } else if (nvn_deswizzle(d, lv + im->base, ly, src, s_in.ptr, bc_pitch)) {
                        VRED_ONCE("texture serial %llu format %#x target %d: no CPU deswizzle", (unsigned long long)t->serial, d->format, d->target);
                        free(part); return;
                    }
                    uint64_t bc_rb_ns = now_ns() - bc_rb_t0;
                    uint64_t gpu_t0 = now_ns();
                    if (vka_bc_gpu_dispatch(cb, d->format, s_in.buf, s_in.off, bc_piece,
                                            s_out.buf, s_out.off, dec_piece, w, h, z, bc_bx, bc_by)) {
                        uint64_t gpu_rec_ns = now_ns() - gpu_t0;
                        vka_bc_prof_gpu_note(VKA_BC_SITE_UPLOAD, t->serial, d->format, w, h, bc_piece, dec_piece, gpu_rec_ns, bc_rb_ns,
                                             (uint64_t)bc_piece + (uint64_t)dec_piece, lv == 0 && ly == 0);
                        if (im->mali_astc_out) {
                            if (!vka_astc_encode_and_copy(cb, im, &s_out, lv, ly, w, h, z, 0, 0, 0, 1, &bytes)) {
                                static _Atomic int _astc_ug_fb;
                                if (!atomic_exchange(&_astc_ug_fb, 1))
                                    VLOG("M9C-D: ASTC encode fallback on upload(gpu) serial=%llu %ux%u", (unsigned long long)t->serial, w, h);
                            }
                        } else {
                            VkBufferImageCopy c = {s_out.off, 0, 0, {im->aspect, lv, ly, 1}, {0, 0, 0}, {w, h, z}};
                            vk.vkCmdCopyBufferToImage(cb, s_out.buf, im->img, VK_IMAGE_LAYOUT_GENERAL, 1, &c);
                            bytes += dec_piece;
                        }
                        if (!(cb = vka_up_point(cb))) { free(part); *nbytes = bytes; return; }
                        continue;
                    }
                    // Safe CPU fallback using already-deswizzled s_in.ptr
                    vka_bc_prof_fb(5); // dispatch_fail
                    uint64_t bc_cpu_t0 = now_ns();
                    for (uint32_t iz = 0; iz < z; iz++) {
                        const uint8_t *src_slice = s_in.ptr + iz * (bc_pitch * bc_by);
                        uint8_t *dst_slice = s_out.ptr + iz * ((size_t)w * h * dst_bpp);
                        vka_bc_decode(d->format, src_slice, dst_slice, w, h);
                    }
                    uint64_t bc_cpu_ns = now_ns() - bc_cpu_t0;
                    vka_bc_prof_note(VKA_BC_SITE_UPLOAD, t->serial, d->format, w, h, bc_piece, dec_piece, bc_cpu_ns, bc_rb_ns);
                    if (im->mali_astc_out) {
                        if (!vka_astc_encode_and_copy(cb, im, &s_out, lv, ly, w, h, z, 0, 0, 0, 0, &bytes)) {
                            static _Atomic int _astc_ugf_fb;
                            if (!atomic_exchange(&_astc_ugf_fb, 1))
                                VLOG("M9C-D: ASTC encode fallback on upload(gpu-fb) serial=%llu %ux%u", (unsigned long long)t->serial, w, h);
                        }
                    } else {
                        VkBufferImageCopy c = {s_out.off, 0, 0, {im->aspect, lv, ly, 1}, {0, 0, 0}, {w, h, z}};
                        vk.vkCmdCopyBufferToImage(cb, s_out.buf, im->img, VK_IMAGE_LAYOUT_GENERAL, 1, &c);
                        bytes += dec_piece;
                    }
                    if (!(cb = vka_up_point(cb))) { free(part); *nbytes = bytes; return; }
                    continue;
                }

                uint8_t *bc_linear = malloc(bc_piece);
                if (!bc_linear) { free(part); return; }
                uint64_t bc_rb_t0 = now_ns();
                if (linear) {
                    size_t align = (d->flags & NVN_TEXTURE_FLAGS_LINEAR_RENDER_TARGET) ? 128 : 32;
                    size_t default_st = (bc_pitch + align - 1) & ~(align - 1);
                    size_t st = im->d.stride ? im->d.stride : d->stride ? d->stride : default_st;
                    for (uint32_t y = 0; y < bc_by; y++) memcpy(bc_linear + y * bc_pitch, src + y * st, bc_pitch);
                } else if (nvn_deswizzle(d, lv + im->base, ly, src, bc_linear, bc_pitch)) {
                    VRED_ONCE("texture serial %llu format %#x target %d: no CPU deswizzle", (unsigned long long)t->serial, d->format, d->target);
                    free(bc_linear); free(part); return;
                }
                uint64_t bc_rb_ns = now_ns() - bc_rb_t0;
                vka_span s;
                VkDeviceSize s_align = im->mali_astc_out ? vka_mali_bc_scratch_align() : 16;
                if (!vka_scratch(dec_piece, s_align, &s)) {
                    free(bc_linear); free(part); return;
                }
                uint64_t bc_cpu_t0 = now_ns();
                for (uint32_t iz = 0; iz < z; iz++) {
                    const uint8_t *src_slice = bc_linear + iz * (bc_pitch * bc_by);
                    uint8_t *dst_slice = s.ptr + iz * ((size_t)w * h * dst_bpp);
                    vka_bc_decode(d->format, src_slice, dst_slice, w, h);
                }
                uint64_t bc_cpu_ns = now_ns() - bc_cpu_t0;
                vka_bc_prof_note(VKA_BC_SITE_UPLOAD, t->serial, d->format, w, h, bc_piece, dec_piece, bc_cpu_ns, bc_rb_ns);
                free(bc_linear);
                if (im->mali_astc_out) {
                    if (!vka_astc_encode_and_copy(cb, im, &s, lv, ly, w, h, z, 0, 0, 0, 0, &bytes)) {
                        static _Atomic int _astc_uc_fb;
                        if (!atomic_exchange(&_astc_uc_fb, 1))
                            VLOG("M9C-D: ASTC encode fallback on upload(cpu) serial=%llu %ux%u", (unsigned long long)t->serial, w, h);
                    }
                } else {
                    VkBufferImageCopy c = {s.off, 0, 0, {im->aspect, lv, ly, 1}, {0, 0, 0}, {w, h, z}};
                    vk.vkCmdCopyBufferToImage(cb, s.buf, im->img, VK_IMAGE_LAYOUT_GENERAL, 1, &c);
                    bytes += dec_piece;
                }
                if (!(cb = vka_up_point(cb))) { free(part); *nbytes = bytes; return; }
            } else {
                vka_span s; if (!vka_scratch(piece, 16, &s)) { free(part); return; }
                if (linear) {
                    for (uint32_t y = 0; y < by; y++) memcpy(s.ptr + y * pitch, src + y * stride, pitch);   // stride: nvn_tex_linear_stride (above)
                }
                else if (nvn_deswizzle(d, lv + im->base, ly, src, s.ptr, pitch)) { VRED_ONCE("texture serial %llu format %#x target %d: no CPU deswizzle", (unsigned long long)t->serial, d->format, d->target); free(part); return; }   // (image level lv is texture level lv + base: a soft texture's; a sparse pool's go above)
                if (d->format >= 0x79 && d->format <= 0x94 && vka_nan_on()) {   // DM_VK_NANSCAN: all-zero blocks of ASTC textures (an all-zero ASTC block is an error block)
                    uint64_t zb = 0, nb = piece / 16; for (uint64_t k = 0; k < nb; k++) if (!mem_any(s.ptr + 16 * k, 16)) zb++;
                    const char *dm = getenv("DM_VK_NANSCAN_DUMP"); static _Atomic int nd;   // <format>x<w>: level 0 of such textures written to DM_TEMP (diagnostic, at most 64)
                    if (dm && lv == 0 && ly == 0 && (int)strtol(dm, NULL, 16) == d->format && (uint32_t)atoi(strchr(dm, 'x') ? strchr(dm, 'x') + 1 : "0") == im->w && atomic_fetch_add(&nd, 1) < 64) {
                        char fn[512]; snprintf(fn, sizeof fn, "%s/nan-%llu-%#x-%ux%u.blk", getenv("DM_TEMP") ? getenv("DM_TEMP") : "/data/local/tmp", (unsigned long long)t->serial, d->format, w, h);
                        FILE *fo = fopen(fn, "wb"); if (fo) { fwrite(s.ptr, 1, piece, fo); fclose(fo); VLOG("NaN scan: level 0 of serial %llu written to %s", (unsigned long long)t->serial, fn); }
                    }
                    static _Atomic int nz; if (zb && atomic_fetch_add(&nz, 1) < 64) VLOG("NaN scan: upload of serial %llu format %#x level %u layer %u: %llu of %llu blocks all zero (storage %p)", (unsigned long long)t->serial, d->format, lv, ly, (unsigned long long)zb, (unsigned long long)nb, (const void *)t->mem);
                }
                VkBufferImageCopy c = {s.off, bx * f->bw, by * f->bh, {im->aspect, lv, ly, 1}, {0, 0, 0}, {w, h, z}};
                vk.vkCmdCopyBufferToImage(cb, s.buf, im->img, VK_IMAGE_LAYOUT_GENERAL, 1, &c);
                bytes += piece;
                if (!(cb = vka_up_point(cb))) { free(part); *nbytes = bytes; return; }
            }
        }
    }
    free(part);
    *nbytes = bytes;
    static _Atomic int n; if (atomic_fetch_add(&n, 1) < 4) VLOG("texture serial %llu %ux%u format %#x: %llu bytes uploaded from guest memory", (unsigned long long)t->serial, im->w, im->h, d->format, (unsigned long long)bytes);
}
void gpb_pkg_stats(uint64_t *uploads, uint64_t *reuploads) { if (uploads) *uploads = g_st_up[ST_TRACK] + g_st_up[ST_FILL] + g_st_up[ST_SPARSE]; if (reuploads) *reuploads = g_reup; }

enum {
    BC_ALIAS_UNSUPPORTED = 0,
    BC_ALIAS_FORMAT,
    BC_ALIAS_THRESHOLD,
    BC_ALIAS_SCRATCH,
    BC_ALIAS_PIPELINE,
    BC_ALIAS_LIMITS,
    BC_ALIAS_MEMORY,
    BC_ALIAS_FB_COUNT
};

static struct {
    _Atomic uint64_t cpu_calls, gpu_calls, batches, blocks, in, out, full, partial;
    _Atomic uint64_t rec_ns, cpu_ns, waits, wait_ns, temp_peak, failures;
    _Atomic uint64_t fallback[BC_ALIAS_FB_COUNT];
} g_bc_alias;

static void bc_alias_peak_temp(uint64_t bytes) {
    uint64_t cur = atomic_load_explicit(&g_bc_alias.temp_peak, memory_order_relaxed);
    while (bytes > cur &&
           !atomic_compare_exchange_weak_explicit(&g_bc_alias.temp_peak, &cur, bytes,
                                                  memory_order_relaxed, memory_order_relaxed)) {}
}

typedef struct {
    uint32_t lv, ly;
    vka_bc_rect blk, px;
    VkDeviceSize src_sz, dst_sz;
    vka_span s_in, s_out;
    VkDeviceSize cpu_off;
    int use_gpu, wrote;
} bc_alias_reg_t;

static int bc_alias_overlap_box(const bc_alias_reg_t *a, const bc_alias_reg_t *b) {
    if (a->lv != b->lv || a->ly != b->ly) return 0;
    return a->px.x < b->px.x + b->px.w && b->px.x < a->px.x + a->px.w &&
           a->px.y < b->px.y + b->px.h && b->px.y < a->px.y + a->px.h;
}

static int bc_alias_memory_overlap(const vka_img *src, const vka_img *dst) {
    if (!src->m.dm || !dst->m.dm || src->m.dm != dst->m.dm) return 0;
    if (!src->m.size || !dst->m.size) return 0;
    uint64_t s0 = src->m.off, s1 = src->m.off + src->m.size;
    uint64_t d0 = dst->m.off, d1 = dst->m.off + dst->m.size;
    return s0 < d1 && d0 < s1;
}

static int bc_alias_map_fb_reason(int vka_reason) {
    switch (vka_reason) {
    case 2: return BC_ALIAS_FORMAT;
    case 3: return BC_ALIAS_THRESHOLD;
    default: return BC_ALIAS_UNSUPPORTED;
    }
}

void mali_bc_alias_ordered_locked(VkCommandBuffer cb, const bc_ent *ent, vka_img *dst) {
    vka_img *src = ent ? ent->im : NULL;
    if (!cb || !src || !dst || !src->img || !dst->img) {
        atomic_fetch_add_explicit(&g_bc_alias.failures, 1, memory_order_relaxed);
        return;
    }
    if (dst->depth > 1 || src->depth > 1 || dst->samples > 1 || src->samples > 1 ||
        dst->d.target == NVN_TEXTURE_TARGET_3D || src->d.target == NVN_TEXTURE_TARGET_3D ||
        compressed(&src->f)) {
        atomic_fetch_add_explicit(&g_bc_alias.fallback[BC_ALIAS_UNSUPPORTED], 1, memory_order_relaxed);
        atomic_fetch_add_explicit(&g_bc_alias.failures, 1, memory_order_relaxed);
        VRED_ONCE("M9B-4 bc alias skipped: unsupported 3D/MSAA/compressed src (src=%llu %ux%ux%u dst=%llu %ux%ux%u nvn=%#x)",
                  (unsigned long long)src->serial, src->w, src->h, src->depth,
                  (unsigned long long)dst->serial, dst->w, dst->h, dst->depth, dst->d.format);
        return;
    }
    int dst_bw = 4, dst_bh = 4;
    int dst_bpb = nvn_fmt_bpb(dst->d.format, &dst_bw, &dst_bh);
    int dst_bpp = vka_bc_dst_bpp(dst->d.format);
    if (dst_bpb <= 0 || dst_bpp <= 0 || dst_bw <= 0 || dst_bh <= 0 ||
        src->f.bpb != dst_bpb || (dst_bpb != 8 && dst_bpb != 16) ||
        src->aspect != VK_IMAGE_ASPECT_COLOR_BIT || dst->aspect != VK_IMAGE_ASPECT_COLOR_BIT) {
        atomic_fetch_add_explicit(&g_bc_alias.fallback[BC_ALIAS_FORMAT], 1, memory_order_relaxed);
        atomic_fetch_add_explicit(&g_bc_alias.failures, 1, memory_order_relaxed);
        VRED_ONCE("M9B-4 bc alias skipped: format mismatch (src bpb=%d aspect=%#x dst nvn=%#x bpb=%d bpp=%d aspect=%#x)",
                  src->f.bpb, src->aspect, dst->d.format, dst_bpb, dst_bpp, dst->aspect);
        return;
    }
    if (bc_alias_memory_overlap(src, dst)) {
        atomic_fetch_add_explicit(&g_bc_alias.fallback[BC_ALIAS_MEMORY], 1, memory_order_relaxed);
        atomic_fetch_add_explicit(&g_bc_alias.failures, 1, memory_order_relaxed);
        VRED_ONCE("M9B-4 bc alias skipped: overlapping VkDeviceMemory src=%llu dst=%llu",
                  (unsigned long long)src->serial, (unsigned long long)dst->serial);
        return;
    }

    int is_partial = (!ent->full && ent->nrect > 0);
    if (is_partial) atomic_fetch_add_explicit(&g_bc_alias.partial, 1, memory_order_relaxed);
    else atomic_fetch_add_explicit(&g_bc_alias.full, 1, memory_order_relaxed);

    // Ensure a zero-shared destination gets memory of its own before receiving alias texels.
    if (dst->m.z && !img_own(dst, cb)) {
        atomic_fetch_add_explicit(&g_bc_alias.fallback[BC_ALIAS_MEMORY], 1, memory_order_relaxed);
        atomic_fetch_add_explicit(&g_bc_alias.failures, 1, memory_order_relaxed);
        VRED_ONCE("M9B-4 bc alias skipped: failed to own zero-shared dst=%llu", (unsigned long long)dst->serial);
        return;
    }

    uint32_t max_reg = 0;
    if (is_partial) {
        for (uint8_t k = 0; k < ent->nrect; k++) max_reg += ent->r[k].nl;
    } else {
        max_reg = src->levels * src->layers;
    }
    if (!max_reg) return;

    bc_alias_reg_t inline_reg[64];
    memset(inline_reg, 0, sizeof inline_reg);
    bc_alias_reg_t *regs = inline_reg;
    if (max_reg > 64) {
        regs = calloc(max_reg, sizeof *regs);
        if (!regs) {
            atomic_fetch_add_explicit(&g_bc_alias.fallback[BC_ALIAS_SCRATCH], 1, memory_order_relaxed);
            atomic_fetch_add_explicit(&g_bc_alias.failures, 1, memory_order_relaxed);
            return;
        }
    }

    uint32_t nreg = 0;
    if (is_partial) {
        for (uint8_t k = 0; k < ent->nrect; k++) {
            const bc_rect *rc = &ent->r[k];
            if (rc->lv >= src->levels || rc->lv >= dst->levels ||
                rc->l0 >= src->layers || !rc->nl ||
                rc->l0 + rc->nl > src->layers || rc->l0 + rc->nl > dst->layers) continue;
            uint32_t sw = vka_bc_alias_mip_dim(src->w, rc->lv), sh = vka_bc_alias_mip_dim(src->h, rc->lv);
            uint32_t dw = vka_bc_alias_mip_dim(dst->w, rc->lv), dh = vka_bc_alias_mip_dim(dst->h, rc->lv);
            if (sw != (dw + (uint32_t)dst_bw - 1u) / (uint32_t)dst_bw ||
                sh != (dh + (uint32_t)dst_bh - 1u) / (uint32_t)dst_bh) continue;
            vka_bc_rect blk = {rc->x, rc->y, rc->w, rc->h}, px = {0};
            if (!vka_bc_alias_clip(sw, sh, dw, dh, (uint32_t)dst_bw, (uint32_t)dst_bh, &blk, &px)) continue;
            for (uint32_t ly = rc->l0; ly < rc->l0 + rc->nl; ly++) {
                bc_alias_reg_t *r = &regs[nreg++];
                r->lv = rc->lv; r->ly = ly; r->blk = blk; r->px = px;
                r->src_sz = (VkDeviceSize)blk.w * blk.h * (VkDeviceSize)dst_bpb;
                r->dst_sz = (VkDeviceSize)px.w * px.h * (VkDeviceSize)dst_bpp;
            }
        }
    } else {
        for (uint32_t lv = 0; lv < src->levels && lv < dst->levels; lv++) {
            uint32_t sw = vka_bc_alias_mip_dim(src->w, lv), sh = vka_bc_alias_mip_dim(src->h, lv);
            uint32_t dw = vka_bc_alias_mip_dim(dst->w, lv), dh = vka_bc_alias_mip_dim(dst->h, lv);
            if (sw != (dw + (uint32_t)dst_bw - 1u) / (uint32_t)dst_bw ||
                sh != (dh + (uint32_t)dst_bh - 1u) / (uint32_t)dst_bh) break;
            vka_bc_rect blk = {0, 0, sw, sh}, px = {0, 0, dw, dh};
            for (uint32_t ly = 0; ly < dst->layers && ly < src->layers; ly++) {
                bc_alias_reg_t *r = &regs[nreg++];
                r->lv = lv; r->ly = ly; r->blk = blk; r->px = px;
                r->src_sz = (VkDeviceSize)sw * sh * (VkDeviceSize)dst_bpb;
                r->dst_sz = (VkDeviceSize)dw * dh * (VkDeviceSize)dst_bpp;
            }
        }
    }

    if (!nreg) {
        if (regs != inline_reg) free(regs);
        if (!is_partial) atomic_fetch_add_explicit(&g_bc_alias.failures, 1, memory_order_relaxed);
        return;
    }

    int mode = VKA_ENV("DM_VK_MALI_BC_DECODE", 0);
    int dst_snorm = (dst->f.vk == VK_FORMAT_R8G8B8A8_SNORM);
    VkDeviceSize sb_align = vka_mali_bc_scratch_align();
    uint32_t ngpu = 0, ncpu = 0;
    VkDeviceSize hbuf_total = 0;
    uint64_t gpu_temp_total = 0;
    int pipe_checked = 0, pipe_ok = 0;

    for (uint32_t i = 0; i < nreg; i++) {
        bc_alias_reg_t *r = &regs[i];
        int fb_reason = 0;
        int want_gpu = vka_bc_gpu_want(dst, dst->d.format, r->px.w, r->px.h, &fb_reason);
        if (want_gpu) {
            uint32_t gx = (r->px.w + 7u) / 8u, gy = (r->px.h + 7u) / 8u;
            uint32_t limx = V.props.limits.maxComputeWorkGroupCount[0];
            uint32_t limy = V.props.limits.maxComputeWorkGroupCount[1];
            if ((limx && gx > limx) || (limy && gy > limy) ||
                (V.sb_range && (r->src_sz > V.sb_range || r->dst_sz > V.sb_range))) {
                atomic_fetch_add_explicit(&g_bc_alias.fallback[BC_ALIAS_LIMITS], 1, memory_order_relaxed);
                want_gpu = 0;
            } else {
                if (!pipe_checked) { pipe_ok = vka_bc_gpu_init(); pipe_checked = 1; }
                if (!pipe_ok) {
                    atomic_fetch_add_explicit(&g_bc_alias.fallback[BC_ALIAS_PIPELINE], 1, memory_order_relaxed);
                    want_gpu = 0;
                } else if (vka_scratch(r->src_sz, sb_align, &r->s_in) &&
                           vka_scratch(r->dst_sz, sb_align, &r->s_out)) {
                    r->use_gpu = 1;
                    ngpu++;
                    gpu_temp_total += (uint64_t)r->src_sz + (uint64_t)r->dst_sz;
                } else {
                    atomic_fetch_add_explicit(&g_bc_alias.fallback[BC_ALIAS_SCRATCH], 1, memory_order_relaxed);
                    want_gpu = 0;
                }
            }
        } else if (mode > 0 && fb_reason > 0) {
            atomic_fetch_add_explicit(&g_bc_alias.fallback[bc_alias_map_fb_reason(fb_reason)], 1, memory_order_relaxed);
        }

        if (!r->use_gpu) {
            hbuf_total = (hbuf_total + 15ull) & ~15ull;
            r->cpu_off = hbuf_total;
            hbuf_total += r->src_sz;
            ncpu++;
        }
    }

    int all_ok = 1;
    uint32_t cpu_done = 0;

    // 1. CPU-fallback regions: single batched CopyImageToBuffer + bounded ordered readback, decode, CopyBufferToImage.
    if (ncpu > 0) {
        vcap_hbuf hb = {0};
        if (!vcap_hbuf_make(&hb, hbuf_total)) {
            atomic_fetch_add_explicit(&g_bc_alias.fallback[BC_ALIAS_SCRATCH], 1, memory_order_relaxed);
            atomic_fetch_add_explicit(&g_bc_alias.failures, 1, memory_order_relaxed);
            all_ok = 0;
        } else {
            bc_alias_peak_temp((uint64_t)hbuf_total + gpu_temp_total);
            VkBufferImageCopy inline_c2b[64];
            VkBufferImageCopy *c2b = ncpu <= 64 ? inline_c2b : calloc(ncpu, sizeof *c2b);
            if (!c2b) {
                vcap_hbuf_free(&hb);
                atomic_fetch_add_explicit(&g_bc_alias.fallback[BC_ALIAS_SCRATCH], 1, memory_order_relaxed);
                atomic_fetch_add_explicit(&g_bc_alias.failures, 1, memory_order_relaxed);
                all_ok = 0;
            } else {
                uint32_t ci = 0;
                for (uint32_t i = 0; i < nreg; i++) {
                    if (regs[i].use_gpu) continue;
                    const bc_alias_reg_t *r = &regs[i];
                    c2b[ci++] = (VkBufferImageCopy){
                        r->cpu_off, 0, 0,
                        {src->aspect, r->lv, r->ly, 1},
                        {(int32_t)r->blk.x, (int32_t)r->blk.y, 0},
                        {r->blk.w, r->blk.h, 1}
                    };
                }
                vk.vkCmdCopyImageToBuffer(cb, src->img, VK_IMAGE_LAYOUT_GENERAL, hb.b, ci, c2b);
                if (c2b != inline_c2b) free(c2b);

                uint64_t rb_t0 = now_ns();
                VkResult rb_res = vka_rp_bc_alias_readback(cb);
                uint64_t rb_ns = now_ns() - rb_t0;
                if (rb_res == VK_SUCCESS) {
                    atomic_fetch_add_explicit(&g_bc_alias.waits, 1, memory_order_relaxed);
                    atomic_fetch_add_explicit(&g_bc_alias.wait_ns, rb_ns, memory_order_relaxed);

                    uint64_t cpu_t0 = now_ns(), in_sum = 0, out_sum = 0, blk_sum = 0;
                    uint64_t peak_dst_sz = 0;
                    for (uint32_t i = 0; i < nreg; i++) {
                        bc_alias_reg_t *r = &regs[i];
                        if (r->use_gpu) continue;
                        vka_span s;
                        if (!vka_scratch(r->dst_sz, 16, &s)) {
                            atomic_fetch_add_explicit(&g_bc_alias.fallback[BC_ALIAS_SCRATCH], 1, memory_order_relaxed);
                            atomic_fetch_add_explicit(&g_bc_alias.failures, 1, memory_order_relaxed);
                            all_ok = 0;
                            continue;
                        }
                        if ((uint64_t)r->dst_sz > peak_dst_sz) peak_dst_sz = (uint64_t)r->dst_sz;
                        int dec_rc = vka_bc_decode_alias(dst->d.format, hb.p + r->cpu_off, s.ptr,
                                                         r->px.w, r->px.h, dst_snorm);
                        if (dec_rc) {
                            atomic_fetch_add_explicit(&g_bc_alias.fallback[BC_ALIAS_FORMAT], 1, memory_order_relaxed);
                            atomic_fetch_add_explicit(&g_bc_alias.failures, 1, memory_order_relaxed);
                            all_ok = 0;
                            continue;
                        }
                        for (uint32_t j = 0; j < i; j++) {
                            if (regs[j].wrote && bc_alias_overlap_box(&regs[j], r)) {
                                VkMemoryBarrier wmb = {VK_STRUCTURE_TYPE_MEMORY_BARRIER,
                                                       .srcAccessMask = VK_ACCESS_TRANSFER_WRITE_BIT,
                                                       .dstAccessMask = VK_ACCESS_TRANSFER_WRITE_BIT};
                                vk.vkCmdPipelineBarrier(cb, VK_PIPELINE_STAGE_TRANSFER_BIT,
                                                        VK_PIPELINE_STAGE_TRANSFER_BIT, 0, 1, &wmb, 0, NULL, 0, NULL);
                                break;
                            }
                        }
                        VkBufferImageCopy bic = {
                            s.off, 0, 0,
                            {dst->aspect, r->lv, r->ly, 1},
                            {(int32_t)r->px.x, (int32_t)r->px.y, 0},
                            {r->px.w, r->px.h, 1}
                        };
                        vk.vkCmdCopyBufferToImage(cb, s.buf, dst->img, VK_IMAGE_LAYOUT_GENERAL, 1, &bic);
                        r->wrote = 1;
                        blk_sum += (uint64_t)r->blk.w * r->blk.h;
                        in_sum += (uint64_t)r->src_sz;
                        out_sum += (uint64_t)r->dst_sz;
                        cpu_done++;
                    }
                    uint64_t cpu_ns = now_ns() - cpu_t0;
                    bc_alias_peak_temp((uint64_t)hbuf_total + peak_dst_sz + gpu_temp_total);
                    if (cpu_done) {
                        atomic_fetch_add_explicit(&g_bc_alias.cpu_calls, cpu_done, memory_order_relaxed);
                        atomic_fetch_add_explicit(&g_bc_alias.blocks, blk_sum, memory_order_relaxed);
                        atomic_fetch_add_explicit(&g_bc_alias.in, in_sum, memory_order_relaxed);
                        atomic_fetch_add_explicit(&g_bc_alias.out, out_sum, memory_order_relaxed);
                        atomic_fetch_add_explicit(&g_bc_alias.cpu_ns, cpu_ns, memory_order_relaxed);
                        vka_bc_prof_note(VKA_BC_SITE_ALIAS, dst->serial, dst->d.format, dst->w, dst->h,
                                         in_sum, out_sum, cpu_ns, rb_ns);
                    }
                } else {
                    atomic_fetch_add_explicit(&g_bc_alias.failures, 1, memory_order_relaxed);
                    all_ok = 0;
                    VRED_ONCE("M9B-4 bc alias CPU readback failed (VkResult=%d) for src=%llu -> dst=%llu",
                              rb_res, (unsigned long long)src->serial, (unsigned long long)dst->serial);
                }
                vcap_hbuf_free(&hb);
            }
        }
    }

    // 2. GPU-decoded regions: CopyImageToBuffer batch -> COMPUTE barrier -> compute dispatches -> CopyBufferToImage.
    if (ngpu > 0) {
        uint64_t rec_t0 = now_ns(), in_sum = 0, out_sum = 0, blk_sum = 0;
        bc_alias_peak_temp(gpu_temp_total);

        for (uint32_t i = 0; i < nreg; i++) {
            const bc_alias_reg_t *r = &regs[i];
            if (!r->use_gpu) continue;
            VkBufferImageCopy c2b = {
                r->s_in.off, 0, 0,
                {src->aspect, r->lv, r->ly, 1},
                {(int32_t)r->blk.x, (int32_t)r->blk.y, 0},
                {r->blk.w, r->blk.h, 1}
            };
            vk.vkCmdCopyImageToBuffer(cb, src->img, VK_IMAGE_LAYOUT_GENERAL, r->s_in.buf, 1, &c2b);
        }

        // Global TRANSFER_WRITE -> COMPUTE SHADER_READ memory barrier avoids Mali CSF sub-range hazards.
        VkMemoryBarrier t2c = {VK_STRUCTURE_TYPE_MEMORY_BARRIER,
                               .srcAccessMask = VK_ACCESS_TRANSFER_WRITE_BIT,
                               .dstAccessMask = VK_ACCESS_SHADER_READ_BIT};
        vk.vkCmdPipelineBarrier(cb, VK_PIPELINE_STAGE_TRANSFER_BIT, VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT,
                                0, 1, &t2c, 0, NULL, 0, NULL);

        for (uint32_t i = 0; i < nreg; i++) {
            bc_alias_reg_t *r = &regs[i];
            if (!r->use_gpu) continue;
            if (!vka_bc_gpu_dispatch(cb, dst->d.format,
                                     r->s_in.buf, r->s_in.off, r->src_sz,
                                     r->s_out.buf, r->s_out.off, r->dst_sz,
                                     r->px.w, r->px.h, 1, r->blk.w, r->blk.h)) {
                atomic_fetch_add_explicit(&g_bc_alias.fallback[BC_ALIAS_PIPELINE], 1, memory_order_relaxed);
                atomic_fetch_add_explicit(&g_bc_alias.failures, 1, memory_order_relaxed);
                r->use_gpu = 0;
                all_ok = 0;
            }
        }

        uint32_t gpu_done = 0;
        for (uint32_t i = 0; i < nreg; i++) {
            bc_alias_reg_t *r = &regs[i];
            if (!r->use_gpu) continue;
            for (uint32_t j = 0; j < i; j++) {
                if (regs[j].wrote && bc_alias_overlap_box(&regs[j], r)) {
                    VkMemoryBarrier wmb = {VK_STRUCTURE_TYPE_MEMORY_BARRIER,
                                           .srcAccessMask = VK_ACCESS_TRANSFER_WRITE_BIT,
                                           .dstAccessMask = VK_ACCESS_TRANSFER_WRITE_BIT};
                    vk.vkCmdPipelineBarrier(cb, VK_PIPELINE_STAGE_TRANSFER_BIT,
                                            VK_PIPELINE_STAGE_TRANSFER_BIT, 0, 1, &wmb, 0, NULL, 0, NULL);
                    break;
                }
            }
            VkBufferImageCopy b2i = {
                r->s_out.off, 0, 0,
                {dst->aspect, r->lv, r->ly, 1},
                {(int32_t)r->px.x, (int32_t)r->px.y, 0},
                {r->px.w, r->px.h, 1}
            };
            vk.vkCmdCopyBufferToImage(cb, r->s_out.buf, dst->img, VK_IMAGE_LAYOUT_GENERAL, 1, &b2i);
            r->wrote = 1;
            blk_sum += (uint64_t)r->blk.w * r->blk.h;
            in_sum += (uint64_t)r->src_sz;
            out_sum += (uint64_t)r->dst_sz;
            gpu_done++;
        }

        uint64_t rec_ns = now_ns() - rec_t0;
        if (gpu_done) {
            atomic_fetch_add_explicit(&g_bc_alias.gpu_calls, gpu_done, memory_order_relaxed);
            atomic_fetch_add_explicit(&g_bc_alias.batches, 1, memory_order_relaxed);
            atomic_fetch_add_explicit(&g_bc_alias.blocks, blk_sum, memory_order_relaxed);
            atomic_fetch_add_explicit(&g_bc_alias.in, in_sum, memory_order_relaxed);
            atomic_fetch_add_explicit(&g_bc_alias.out, out_sum, memory_order_relaxed);
            atomic_fetch_add_explicit(&g_bc_alias.rec_ns, rec_ns, memory_order_relaxed);
            vka_bc_prof_gpu_note(VKA_BC_SITE_ALIAS, dst->serial, dst->d.format, dst->w, dst->h,
                                 in_sum, out_sum, rec_ns, 0, gpu_temp_total, 1);
        }
    }

    if (regs != inline_reg) free(regs);
    if (all_ok) dst->gpu_owned = 1;
}

void mali_bc_alias_sync_locked(VkCommandBuffer cb, vka_img *src, vka_img *dst) {
    int dst_bw = 4, dst_bh = 4, dst_bpb = nvn_fmt_bpb(dst->d.format, &dst_bw, &dst_bh);
    int dst_bpp = vka_bc_dst_bpp(dst->d.format);
    if (!dst_bpb || !dst_bpp) return;
    VkBufferImageCopy creg[16]; uint32_t nreg = 0; uint64_t off[16] = {0}, total = 0;
    uint32_t mw[16] = {0}, mh[16] = {0}, msw[16] = {0}, msh[16] = {0};
    for (uint32_t l = 0; l < src->levels && nreg < 16; l++) {
        uint32_t sw = src->w >> l ? src->w >> l : 1, sh = src->h >> l ? src->h >> l : 1;
        uint32_t dw = dst->w >> l ? dst->w >> l : 1, dh = dst->h >> l ? dst->h >> l : 1;
        if (sw != (dw + (uint32_t)dst_bw - 1) / (uint32_t)dst_bw || sh != (dh + (uint32_t)dst_bh - 1) / (uint32_t)dst_bh) break;
        uint64_t lsz = (uint64_t)sw * sh * src->f.bpb * src->layers;
        total = (total + 15) & ~15ull;
        off[nreg] = total; mw[nreg] = dw; mh[nreg] = dh; msw[nreg] = sw; msh[nreg] = sh;
        creg[nreg++] = (VkBufferImageCopy){total, 0, 0, {src->aspect, l, 0, src->layers}, {0, 0, 0}, {sw, sh, 1}};
        total += lsz;
    }
    if (!nreg || !total) return;
    vcap_hbuf hb = {0};
    if (!vcap_hbuf_make(&hb, total)) return;
    uint64_t bc_rb_t0 = now_ns();
    vk.vkCmdCopyImageToBuffer(cb, src->img, VK_IMAGE_LAYOUT_GENERAL, hb.b, nreg, creg);
    VkResult rb_res = vka_rp_bc_alias_readback(cb);
    if (rb_res != VK_SUCCESS) {
        // Fallback when cb is not the active replay CB
        VkCommandBuffer ocb = vcap_cb_begin();
        if (!ocb) { vcap_hbuf_free(&hb); return; }
        vk.vkCmdCopyImageToBuffer(ocb, src->img, VK_IMAGE_LAYOUT_GENERAL, hb.b, nreg, creg);
        if (!vcap_cb_run(ocb)) { vcap_hbuf_free(&hb); return; }
    }
    uint64_t bc_rb_ns = now_ns() - bc_rb_t0;
    uint64_t bc_cpu_t0 = now_ns(), bc_in_total = 0, bc_out_total = 0;
    int dst_snorm = (dst->f.kind == 1);
    for (uint32_t l = 0; l < nreg; l++) {
        size_t slice_src_sz = (size_t)msw[l] * msh[l] * src->f.bpb;
        size_t row_dst_sz = (size_t)mw[l] * (size_t)dst_bpp;
        uint32_t band_blk_rows = (uint32_t)((16u * 1024u * 1024u) / (row_dst_sz * (size_t)dst_bh));
        if (!band_blk_rows) band_blk_rows = 1u;
        if (band_blk_rows > msh[l]) band_blk_rows = msh[l];
        for (uint32_t ly = 0; ly < dst->layers; ly++) {
            const uint8_t *src_base = hb.p + off[l] + (size_t)ly * slice_src_sz;
            for (uint32_t by0 = 0; by0 < msh[l]; by0 += band_blk_rows) {
                uint32_t b_rows = (by0 + band_blk_rows <= msh[l]) ? band_blk_rows : (msh[l] - by0);
                uint32_t py0 = by0 * (uint32_t)dst_bh;
                uint32_t ph = b_rows * (uint32_t)dst_bh;
                if (py0 + ph > mh[l]) ph = mh[l] - py0;
                size_t band_src_sz = (size_t)msw[l] * b_rows * src->f.bpb;
                size_t band_dst_sz = (size_t)mw[l] * ph * (size_t)dst_bpp;
                vka_span s;
                if (!vka_scratch(band_dst_sz, 16, &s)) break;
                vka_bc_decode_alias(dst->d.format, src_base + (size_t)by0 * msw[l] * src->f.bpb, s.ptr, mw[l], ph, dst_snorm);
                bc_in_total += band_src_sz;
                bc_out_total += band_dst_sz;
                VkBufferImageCopy bic = {s.off, 0, 0, {dst->aspect, l, ly, 1}, {0, (int32_t)py0, 0}, {mw[l], ph, 1}};
                vk.vkCmdCopyBufferToImage(cb, s.buf, dst->img, VK_IMAGE_LAYOUT_GENERAL, 1, &bic);
            }
        }
    }
    uint64_t bc_cpu_ns = now_ns() - bc_cpu_t0;
    vka_bc_prof_note(VKA_BC_SITE_ALIAS, dst->serial, dst->d.format, dst->w, dst->h, bc_in_total, bc_out_total, bc_cpu_ns, bc_rb_ns);
    vcap_hbuf_free(&hb);
    dst->gpu_owned = 1;
    static _Atomic int n_mbc;
    if (atomic_fetch_add(&n_mbc, 1) < 8)
        VLOG("bc alias sync (Mali decode): src serial=%llu (%ux%u fmt=%d) -> dst serial=%llu (%ux%u nvn=%#x) %u mips mem=%p",
             (unsigned long long)src->serial, src->w, src->h, src->f.vk,
             (unsigned long long)dst->serial, dst->w, dst->h, dst->d.format, nreg, (const void *)src->mem);
}

m5c_tex_stat_t g_m5c_tstat[M5C_TSTAT_N];
int g_m5c_ntstat;
uint64_t g_m5c_prep_n, g_m5c_gw_sync_ns, g_m5c_gw_up_ns, g_m5c_dirty_scan_ns, g_m5c_dirty_up_ns, g_m5c_desc_ns;
uint64_t g_m8b_gw_row_hits, g_m8b_gw_row_misses, g_m8b_gw_row_saved;
uint64_t g_m8b_gw_row2_hits, g_m8b_gw_miss_pend_op, g_m8b_gw_miss_pend_kn, g_m8b_gw_miss_pend_seq, g_m8b_gw_miss_full, g_m8b_gw_miss_other;

// M9B-0: Aggregated BCn workload profiling (DM_VK_BC_PROF=1)
typedef struct {
    uint64_t calls, in_bytes, out_bytes, cpu_ns, rb_ns, s16, s33, max_ns;
    uint64_t gpu_calls, gpu_in_bytes, gpu_out_bytes, gpu_rec_ns, gpu_rb_ns;
} bc_site_stat_t;
typedef struct { uint64_t calls, in_bytes, out_bytes, cpu_ns; } bc_fmt_stat_t;
enum { BC_PROF_SER_CAP = 4096 };
typedef struct { uint64_t serial; uint32_t count; } bc_ser_ent_t;
static pthread_mutex_t g_bc_prof_mu = PTHREAD_MUTEX_INITIALIZER;
static bc_site_stat_t g_bc_site[4];
static bc_fmt_stat_t g_bc_fmt[16];
static bc_ser_ent_t g_bc_ser[BC_PROF_SER_CAP];
static uint64_t g_bc_uniq, g_bc_rep, g_bc_dim_s, g_bc_dim_m, g_bc_dim_l, g_bc_max_out;
static uint64_t g_bc_gpu_calls, g_bc_gpu_batches, g_bc_gpu_in, g_bc_gpu_out, g_bc_gpu_rec_ns, g_bc_gpu_rb_ns, g_bc_temp_peak;
static uint64_t g_bc_fb[6]; // 1=unsup, 2=fmt_mismatch, 3=threshold, 4=scratch, 5=dispatch
static uint32_t g_bc_max_w, g_bc_max_h;
static _Atomic int64_t g_bc_mem_cur, g_bc_mem_peak;

int vka_bc_gpu_want(const vka_img *im, int nvn_fmt, uint32_t w, uint32_t h, int *fb_reason) {
    int mode = VKA_ENV("DM_VK_MALI_BC_DECODE", 0);
    static _Atomic int logged_mode;
    if (!atomic_exchange(&logged_mode, 1)) {
        static const char *const mnames[4] = {"CPU", "GPU", "Auto", "GPU Advanced"};
        int mi = (mode >= 0 && mode <= 3) ? mode : 0;
        VLOG("M9B-2 bc-decode: mode=%d (%s), min_px=%d", mode, mnames[mi], VKA_ENV("DM_VK_MALI_BC_MIN_PX", 65536));
    }
    if (mode <= 0) { if (fb_reason) *fb_reason = 0; return 0; }
    if (!vka_bc_gpu_supported(nvn_fmt)) { if (fb_reason) *fb_reason = 1; return 0; }
    if ((nvn_fmt == 0x4A || nvn_fmt == 0x4C) && im && im->f.vk != VK_FORMAT_R8G8B8A8_SNORM) { if (fb_reason) *fb_reason = 2; return 0; }
    if (mode == 2 && (uint64_t)w * (uint64_t)h < (uint64_t)VKA_ENV("DM_VK_MALI_BC_MIN_PX", 65536)) { if (fb_reason) *fb_reason = 3; return 0; }
    if (mode == 3) {
        /* GPU Advanced guardrails: small-texture/tail-mip threshold + workgroup & maxStorageBufferRange validation */
        uint64_t min_px = (uint64_t)VKA_ENV("DM_VK_MALI_BC_MIN_PX", 65536);
        if (w < 16u || h < 16u || (uint64_t)w * (uint64_t)h < min_px) { if (fb_reason) *fb_reason = 3; return 0; }
        uint32_t gx = (w + 7u) / 8u, gy = (h + 7u) / 8u;
        uint32_t limx = V.props.limits.maxComputeWorkGroupCount[0];
        uint32_t limy = V.props.limits.maxComputeWorkGroupCount[1];
        if ((limx && gx > limx) || (limy && gy > limy)) { if (fb_reason) *fb_reason = 1; return 0; }
        int bw = 4, bh = 4, bpb = nvn_fmt_bpb(nvn_fmt, &bw, &bh);
        uint32_t dst_bpp = (uint32_t)vka_bc_dst_bpp(nvn_fmt);
        if (!bpb || !dst_bpp) { if (fb_reason) *fb_reason = 1; return 0; }
        uint64_t in_bytes = (uint64_t)((w + (uint32_t)bw - 1u) / (uint32_t)bw) *
                            (uint64_t)((h + (uint32_t)bh - 1u) / (uint32_t)bh) * (uint64_t)bpb;
        uint64_t out_bytes = (uint64_t)w * (uint64_t)h * (uint64_t)dst_bpp;
        if (V.sb_range && (in_bytes > V.sb_range || out_bytes > V.sb_range)) { if (fb_reason) *fb_reason = 1; return 0; }
    }
    if (fb_reason) *fb_reason = 0;
    return 1;
}

void vka_bc_prof_fb(int reason) {
    if (!VKA_ENV("DM_VK_BC_PROF", 0) || reason < 1 || reason >= 6) return;
    pthread_mutex_lock(&g_bc_prof_mu);
    g_bc_fb[reason]++;
    pthread_mutex_unlock(&g_bc_prof_mu);
}

void vka_bc_prof_gpu_note(int site, uint64_t serial, int nvn_fmt, uint32_t w, uint32_t h, uint64_t in_bytes, uint64_t out_bytes,
                          uint64_t gpu_rec_ns, uint64_t rb_ns, uint64_t temp_bytes, int new_batch) {
    if (!VKA_ENV("DM_VK_BC_PROF", 0)) return;
    pthread_mutex_lock(&g_bc_prof_mu);
    if (site >= 0 && site < 4) {
        bc_site_stat_t *st = &g_bc_site[site];
        st->gpu_calls++;
        st->gpu_in_bytes += in_bytes;
        st->gpu_out_bytes += out_bytes;
        st->gpu_rec_ns += gpu_rec_ns;
        st->gpu_rb_ns += rb_ns;
    }
    g_bc_gpu_calls++;
    if (new_batch) g_bc_gpu_batches++;
    g_bc_gpu_in += in_bytes;
    g_bc_gpu_out += out_bytes;
    g_bc_gpu_rec_ns += gpu_rec_ns;
    g_bc_gpu_rb_ns += rb_ns;
    if (temp_bytes > g_bc_temp_peak) g_bc_temp_peak = temp_bytes;
    if (nvn_fmt >= 0x41 && nvn_fmt <= 0x50) {
        bc_fmt_stat_t *fs = &g_bc_fmt[nvn_fmt - 0x41];
        fs->calls++; fs->in_bytes += in_bytes; fs->out_bytes += out_bytes; fs->cpu_ns += gpu_rec_ns;
    }
    uint64_t px = (uint64_t)w * h;
    if (px <= 128ull * 128ull) g_bc_dim_s++;
    else if (px <= 512ull * 512ull) g_bc_dim_m++;
    else g_bc_dim_l++;
    if (w > g_bc_max_w) g_bc_max_w = w;
    if (h > g_bc_max_h) g_bc_max_h = h;
    if (out_bytes > g_bc_max_out) g_bc_max_out = out_bytes;
    if (serial) {
        uint32_t idx = (uint32_t)(serial * 11400714819323198485ull >> 52) & (BC_PROF_SER_CAP - 1);
        for (uint32_t p = 0; p < BC_PROF_SER_CAP; p++) {
            uint32_t slot = (idx + p) & (BC_PROF_SER_CAP - 1);
            if (!g_bc_ser[slot].serial) { g_bc_ser[slot].serial = serial; g_bc_ser[slot].count = 1; g_bc_uniq++; break; }
            if (g_bc_ser[slot].serial == serial) { g_bc_ser[slot].count++; g_bc_rep++; break; }
        }
    }
    pthread_mutex_unlock(&g_bc_prof_mu);
}

void vka_bc_prof_mem_delta(int64_t delta) {
    if (!VKA_ENV("DM_VK_BC_PROF", 0)) return;
    int64_t cur = atomic_fetch_add_explicit(&g_bc_mem_cur, delta, memory_order_relaxed) + delta;
    int64_t pk = atomic_load_explicit(&g_bc_mem_peak, memory_order_relaxed);
    while (cur > pk && !atomic_compare_exchange_weak_explicit(&g_bc_mem_peak, &pk, cur, memory_order_relaxed, memory_order_relaxed)) {}
}

void vka_bc_prof_note(int site, uint64_t serial, int nvn_fmt, uint32_t w, uint32_t h, uint64_t in_bytes, uint64_t out_bytes, uint64_t cpu_ns, uint64_t readback_ns) {
    if (!VKA_ENV("DM_VK_BC_PROF", 0) || site < 0 || site >= 4) return;
    pthread_mutex_lock(&g_bc_prof_mu);
    bc_site_stat_t *st = &g_bc_site[site];
    st->calls++; st->in_bytes += in_bytes; st->out_bytes += out_bytes;
    st->cpu_ns += cpu_ns; st->rb_ns += readback_ns;
    uint64_t tot_ns = cpu_ns + readback_ns;
    if (tot_ns >= 16670000ull) st->s16++;
    if (tot_ns >= 33330000ull) st->s33++;
    if (tot_ns > st->max_ns) st->max_ns = tot_ns;
    if (nvn_fmt >= 0x41 && nvn_fmt <= 0x50) {
        bc_fmt_stat_t *fs = &g_bc_fmt[nvn_fmt - 0x41];
        fs->calls++; fs->in_bytes += in_bytes; fs->out_bytes += out_bytes; fs->cpu_ns += cpu_ns;
    }
    uint64_t px = (uint64_t)w * h;
    if (px <= 128ull * 128ull) g_bc_dim_s++;
    else if (px <= 512ull * 512ull) g_bc_dim_m++;
    else g_bc_dim_l++;
    if (w > g_bc_max_w) g_bc_max_w = w;
    if (h > g_bc_max_h) g_bc_max_h = h;
    if (out_bytes > g_bc_max_out) g_bc_max_out = out_bytes;
    if (serial) {
        uint32_t idx = (uint32_t)(serial * 11400714819323198485ull >> 52) & (BC_PROF_SER_CAP - 1);
        for (uint32_t p = 0; p < BC_PROF_SER_CAP; p++) {
            uint32_t slot = (idx + p) & (BC_PROF_SER_CAP - 1);
            if (!g_bc_ser[slot].serial) {
                g_bc_ser[slot].serial = serial; g_bc_ser[slot].count = 1; g_bc_uniq++; break;
            }
            if (g_bc_ser[slot].serial == serial) {
                g_bc_ser[slot].count++; g_bc_rep++; break;
            }
        }
    }
    pthread_mutex_unlock(&g_bc_prof_mu);
}

static void m9c_prof_dump(void);
void bc_prof_dump(uint64_t prep_n) {
    if (!VKA_ENV("DM_VK_BC_PROF", 0)) return;
    pthread_mutex_lock(&g_bc_prof_mu);
    uint64_t tot_c = 0, tot_in = 0, tot_out = 0, tot_cpu = 0, tot_rb = 0, tot_s16 = 0, tot_s33 = 0;
    for (int i = 0; i < 4; i++) {
        tot_c += g_bc_site[i].calls; tot_in += g_bc_site[i].in_bytes; tot_out += g_bc_site[i].out_bytes;
        tot_cpu += g_bc_site[i].cpu_ns; tot_rb += g_bc_site[i].rb_ns; tot_s16 += g_bc_site[i].s16; tot_s33 += g_bc_site[i].s33;
    }
    int64_t mcur = atomic_load_explicit(&g_bc_mem_cur, memory_order_relaxed);
    int64_t mpk = atomic_load_explicit(&g_bc_mem_peak, memory_order_relaxed);
    VLOG("M9B bcprof (prep=%llu, mode=%d): cpu_calls=%llu gpu_calls=%llu (batches=%llu) uniq=%llu rep=%llu in=%.2fMB out=%.2fMB cpu=%.1fms gpu_rec=%.1fms rb=%.1fms s16=%llu s33=%llu mem_cur=%.1fMB mem_peak=%.1fMB temp_peak=%.2fMB max=%ux%u(%.2fMB) dims(S/M/L)=%llu/%llu/%llu fb(unsup=%llu fmt=%llu thresh=%llu scr=%llu disp=%llu)",
         (unsigned long long)prep_n, VKA_ENV("DM_VK_MALI_BC_DECODE", 0),
         (unsigned long long)tot_c, (unsigned long long)g_bc_gpu_calls, (unsigned long long)g_bc_gpu_batches,
         (unsigned long long)g_bc_uniq, (unsigned long long)g_bc_rep,
         (tot_in + g_bc_gpu_in) / 1048576.0, (tot_out + g_bc_gpu_out) / 1048576.0,
         tot_cpu / 1e6, g_bc_gpu_rec_ns / 1e6, (tot_rb + g_bc_gpu_rb_ns) / 1e6,
         (unsigned long long)tot_s16, (unsigned long long)tot_s33, mcur / 1048576.0, mpk / 1048576.0,
         g_bc_temp_peak / 1048576.0, g_bc_max_w, g_bc_max_h, g_bc_max_out / 1048576.0,
         (unsigned long long)g_bc_dim_s, (unsigned long long)g_bc_dim_m, (unsigned long long)g_bc_dim_l,
         (unsigned long long)g_bc_fb[1], (unsigned long long)g_bc_fb[2], (unsigned long long)g_bc_fb[3],
         (unsigned long long)g_bc_fb[4], (unsigned long long)g_bc_fb[5]);
    if (tot_c || g_bc_gpu_calls) {
        static const char *const snames[4] = {"upload", "sparse", "copy_bt", "alias"};
        VLOG("M9B bcprof sites: %s(c=%llu g=%llu in=%.1f out=%.1f cpu=%.1f gpu_rec=%.1f rb=%.1f max=%.1fms) %s(c=%llu g=%llu in=%.1f out=%.1f cpu=%.1f gpu_rec=%.1f rb=%.1f max=%.1fms) %s(c=%llu g=%llu in=%.1f out=%.1f cpu=%.1f gpu_rec=%.1f rb=%.1f max=%.1fms) %s(c=%llu g=%llu in=%.1f out=%.1f cpu=%.1f gpu_rec=%.1f rb=%.1f max=%.1fms)",
             snames[0], (unsigned long long)g_bc_site[0].calls, (unsigned long long)g_bc_site[0].gpu_calls, (g_bc_site[0].in_bytes + g_bc_site[0].gpu_in_bytes)/1048576.0, (g_bc_site[0].out_bytes + g_bc_site[0].gpu_out_bytes)/1048576.0, g_bc_site[0].cpu_ns/1e6, g_bc_site[0].gpu_rec_ns/1e6, (g_bc_site[0].rb_ns + g_bc_site[0].gpu_rb_ns)/1e6, g_bc_site[0].max_ns/1e6,
             snames[1], (unsigned long long)g_bc_site[1].calls, (unsigned long long)g_bc_site[1].gpu_calls, (g_bc_site[1].in_bytes + g_bc_site[1].gpu_in_bytes)/1048576.0, (g_bc_site[1].out_bytes + g_bc_site[1].gpu_out_bytes)/1048576.0, g_bc_site[1].cpu_ns/1e6, g_bc_site[1].gpu_rec_ns/1e6, (g_bc_site[1].rb_ns + g_bc_site[1].gpu_rb_ns)/1e6, g_bc_site[1].max_ns/1e6,
             snames[2], (unsigned long long)g_bc_site[2].calls, (unsigned long long)g_bc_site[2].gpu_calls, (g_bc_site[2].in_bytes + g_bc_site[2].gpu_in_bytes)/1048576.0, (g_bc_site[2].out_bytes + g_bc_site[2].gpu_out_bytes)/1048576.0, g_bc_site[2].cpu_ns/1e6, g_bc_site[2].gpu_rec_ns/1e6, (g_bc_site[2].rb_ns + g_bc_site[2].gpu_rb_ns)/1e6, g_bc_site[2].max_ns/1e6,
             snames[3], (unsigned long long)g_bc_site[3].calls, (unsigned long long)g_bc_site[3].gpu_calls, (g_bc_site[3].in_bytes + g_bc_site[3].gpu_in_bytes)/1048576.0, (g_bc_site[3].out_bytes + g_bc_site[3].gpu_out_bytes)/1048576.0, g_bc_site[3].cpu_ns/1e6, g_bc_site[3].gpu_rec_ns/1e6, (g_bc_site[3].rb_ns + g_bc_site[3].gpu_rb_ns)/1e6, g_bc_site[3].max_ns/1e6);
        char fbuf[512]; int fn = 0;
        for (int i = 0; i < 16 && fn < (int)sizeof(fbuf) - 48; i++) {
            if (!g_bc_fmt[i].calls) continue;
            fn += snprintf(fbuf + fn, sizeof(fbuf) - fn, "%s0x%x(c=%llu,%.1fMB,%.1fms)",
                           fn ? " " : "", 0x41 + i, (unsigned long long)g_bc_fmt[i].calls, g_bc_fmt[i].out_bytes / 1048576.0, g_bc_fmt[i].cpu_ns / 1e6);
        }
    if (fn) VLOG("M9B bcprof fmts: %s", fbuf);
    }
    pthread_mutex_unlock(&g_bc_prof_mu);
    uint64_t al_full = atomic_load_explicit(&g_bc_alias.full, memory_order_relaxed);
    uint64_t al_part = atomic_load_explicit(&g_bc_alias.partial, memory_order_relaxed);
    uint64_t al_fail = atomic_load_explicit(&g_bc_alias.failures, memory_order_relaxed);
    if (al_full || al_part || al_fail) {
        VLOG("M9B-4 alias profile: cpu=%llu gpu=%llu batches=%llu blocks=%llu in=%llu out=%llu full=%llu dirty=%llu rec=%.2fms cpu_decode=%.2fms waits=%llu wait=%.2fms temp_peak=%llu failures=%llu fb(unsup=%llu fmt=%llu thresh=%llu scr=%llu pipeline=%llu limits=%llu memory=%llu)",
             (unsigned long long)atomic_load_explicit(&g_bc_alias.cpu_calls, memory_order_relaxed),
             (unsigned long long)atomic_load_explicit(&g_bc_alias.gpu_calls, memory_order_relaxed),
             (unsigned long long)atomic_load_explicit(&g_bc_alias.batches, memory_order_relaxed),
             (unsigned long long)atomic_load_explicit(&g_bc_alias.blocks, memory_order_relaxed),
             (unsigned long long)atomic_load_explicit(&g_bc_alias.in, memory_order_relaxed),
             (unsigned long long)atomic_load_explicit(&g_bc_alias.out, memory_order_relaxed),
             (unsigned long long)al_full, (unsigned long long)al_part,
             atomic_load_explicit(&g_bc_alias.rec_ns, memory_order_relaxed) / 1e6,
             atomic_load_explicit(&g_bc_alias.cpu_ns, memory_order_relaxed) / 1e6,
             (unsigned long long)atomic_load_explicit(&g_bc_alias.waits, memory_order_relaxed),
             atomic_load_explicit(&g_bc_alias.wait_ns, memory_order_relaxed) / 1e6,
             (unsigned long long)atomic_load_explicit(&g_bc_alias.temp_peak, memory_order_relaxed),
             (unsigned long long)al_fail,
             (unsigned long long)atomic_load_explicit(&g_bc_alias.fallback[BC_ALIAS_UNSUPPORTED], memory_order_relaxed),
             (unsigned long long)atomic_load_explicit(&g_bc_alias.fallback[BC_ALIAS_FORMAT], memory_order_relaxed),
             (unsigned long long)atomic_load_explicit(&g_bc_alias.fallback[BC_ALIAS_THRESHOLD], memory_order_relaxed),
             (unsigned long long)atomic_load_explicit(&g_bc_alias.fallback[BC_ALIAS_SCRATCH], memory_order_relaxed),
             (unsigned long long)atomic_load_explicit(&g_bc_alias.fallback[BC_ALIAS_PIPELINE], memory_order_relaxed),
             (unsigned long long)atomic_load_explicit(&g_bc_alias.fallback[BC_ALIAS_LIMITS], memory_order_relaxed),
             (unsigned long long)atomic_load_explicit(&g_bc_alias.fallback[BC_ALIAS_MEMORY], memory_order_relaxed));
    }
    m9c_prof_dump();
}

void vka_tex_bc_prof_dump(void) { bc_prof_dump(g_m5c_prep_n); }

void vka_tex_bc_alias_stats(uint64_t *cpu_calls, uint64_t *gpu_calls, uint64_t *full, uint64_t *partial, uint64_t *failures) {
    if (cpu_calls) *cpu_calls = atomic_load_explicit(&g_bc_alias.cpu_calls, memory_order_relaxed);
    if (gpu_calls) *gpu_calls = atomic_load_explicit(&g_bc_alias.gpu_calls, memory_order_relaxed);
    if (full) *full = atomic_load_explicit(&g_bc_alias.full, memory_order_relaxed);
    if (partial) *partial = atomic_load_explicit(&g_bc_alias.partial, memory_order_relaxed);
    if (failures) *failures = atomic_load_explicit(&g_bc_alias.failures, memory_order_relaxed);
}

static _Atomic uint64_t g_m9c_fb[M9C_FB_COUNT];
static struct {
    _Atomic uint64_t eligible, ineligible, transcodes, repeated, demoted;
    _Atomic uint64_t rec_ns, sync_ns;
    _Atomic uint64_t interm_bytes, interm_peak, out_bytes;
    _Atomic uint64_t alloc_bytes, uncomp_bytes;
} g_m9c_prof;

void vka_astc_prof_ineligible(int reason) {
    atomic_fetch_add_explicit(&g_m9c_prof.ineligible, 1, memory_order_relaxed);
    if (reason == M9C_FB_NONE) {
        atomic_fetch_add_explicit(&g_m9c_fb[M9C_FB_NO_CAP], 1, memory_order_relaxed);
    }
}

static void astc_prof_sub_u64(_Atomic uint64_t *dst, uint64_t val) {
    uint64_t cur = atomic_load_explicit(dst, memory_order_relaxed);
    while (cur > 0) {
        uint64_t next = (cur > val) ? (cur - val) : 0;
        if (atomic_compare_exchange_weak_explicit(dst, &cur, next, memory_order_relaxed, memory_order_relaxed)) break;
    }
}

enum { ASTC_BL_CAP = 256 };
static const void *g_astc_bl[ASTC_BL_CAP];
static int g_astc_bl_n;
static pthread_mutex_t g_astc_bl_mu = PTHREAD_MUTEX_INITIALIZER;

static int astc_mem_blacklisted(const void *mem) {
    if (!mem) return 0;
    pthread_mutex_lock(&g_astc_bl_mu);
    for (int i = 0; i < g_astc_bl_n; i++) {
        if (g_astc_bl[i] == mem) { pthread_mutex_unlock(&g_astc_bl_mu); return 1; }
    }
    pthread_mutex_unlock(&g_astc_bl_mu);
    return 0;
}

static void astc_mem_blacklist(const void *mem) {
    if (!mem) return;
    pthread_mutex_lock(&g_astc_bl_mu);
    for (int i = 0; i < g_astc_bl_n; i++) {
        if (g_astc_bl[i] == mem) { pthread_mutex_unlock(&g_astc_bl_mu); return; }
    }
    if (g_astc_bl_n < ASTC_BL_CAP) g_astc_bl[g_astc_bl_n++] = mem;
    pthread_mutex_unlock(&g_astc_bl_mu);
}

int vka_tex_demote_astc_locked(vka_img *im, VkCommandBuffer cb) {
    if (!im || !im->mali_astc_out || !cb) return 0;
    if (cb == vka_rp_cb() && vka_rp_is_open()) return 0;
    if (im->par || im->nkids || im->holds - (int)im->rb_holds > 1) return 0;
    vka_fmt uf;
    if (!vka_fmt_of(im->d.format, &uf)) return 0;
    astc_mem_blacklist(im->mem);

    tex_t t = {0};
    t.serial = im->serial;
    t.mem = (uint8_t *)(uintptr_t)im->mem;
    t.d = im->d;
    t.L = im->L;
    vka_img *n = img_create(&t, &uf, im->base);
    if (!n) return 0;

    vka_img_barrier(cb, n->img, n->aspect, VK_IMAGE_LAYOUT_UNDEFINED, VK_IMAGE_LAYOUT_GENERAL);
    if (!im->inited) {
        if (t.mem) upload(n, &t, cb);
        vka_barrier(cb);
        n->inited = 1;
    } else if (im->m.z) {
        VkClearColorValue z = {{0}};
        VkImageSubresourceRange rg = {n->aspect, 0, VK_REMAINING_MIP_LEVELS, 0, VK_REMAINING_ARRAY_LAYERS};
        vk.vkCmdClearColorImage(cb, n->img, VK_IMAGE_LAYOUT_GENERAL, &z, 1, &rg);
        vka_barrier(cb);
        n->inited = 1;
    } else {
        vka_barrier(cb);
        VkDeviceSize align = vka_mali_bc_scratch_align();
        for (uint32_t lv = 0; lv < im->levels; lv++) {
            uint32_t mw = im->w >> lv ? im->w >> lv : 1u;
            uint32_t mh = im->h >> lv ? im->h >> lv : 1u;
            VkDeviceSize need = (VkDeviceSize)mw * mh * 4u;
            for (uint32_t ly = 0; ly < im->layers; ly++) {
                VkImageView sv = image_view_locked(im, VK_FORMAT_ASTC_4x4_UNORM_BLOCK, VK_IMAGE_VIEW_TYPE_2D,
                                                   VK_IMAGE_ASPECT_COLOR_BIT, lv, 1, ly, 1, NULL, 0, NULL);
                vka_span s;
                if (!sv || !vka_scratch(need, align, &s) ||
                    !vka_astc_gpu_decode_2d(cb, sv, s.buf, s.off, need, mw, mh)) {
                    g_img_bytes -= n->bytes;
                    img_destroy(n);
                    return 0;
                }
                VkBufferImageCopy bic = {s.off, 0, 0, {n->aspect, lv, ly, 1}, {0, 0, 0}, {mw, mh, 1}};
                vk.vkCmdCopyBufferToImage(cb, s.buf, n->img, VK_IMAGE_LAYOUT_GENERAL, 1, &bic);
            }
        }
        vka_barrier(cb);
        n->inited = 1;
    }

    VkImage oi = im->img; vka_imem od = im->m; void *ov = im->views; uint64_t ob = im->bytes;
    im->img = n->img; im->m = n->m; im->views = NULL; im->f = n->f;
    im->usage = n->usage; im->cflags = n->cflags; im->nvf = n->nvf;
    memcpy(im->vf, n->vf, sizeof im->vf);
    im->bytes = n->bytes; im->fl = n->fl;
    im->mali_astc_out = 0;
    n->img = oi; n->m = od; n->views = ov; n->bytes = ob;
    g_img_bytes -= ob;
    atomic_fetch_add_explicit(&g_m9c_prof.demoted, 1, memory_order_relaxed);
    if (ob > 0) {
        astc_prof_sub_u64(&g_m9c_prof.alloc_bytes, ob);
        uint64_t uncomp = 0;
        for (uint32_t lv = 0; lv < im->levels; lv++) {
            uint32_t mw = (im->w >> lv) ? (im->w >> lv) : 1u;
            uint32_t mh = (im->h >> lv) ? (im->h >> lv) : 1u;
            uncomp += (uint64_t)mw * mh * 4u * im->layers;
        }
        astc_prof_sub_u64(&g_m9c_prof.uncomp_bytes, uncomp);
    }
    if (im->holds) { n->zold = im->zold; im->zold = n; }
    else vka_after(vka_fence_last() + 1, img_destroy, n);
    atomic_fetch_add_explicit(&g_tgen, 1, memory_order_release);
    redirty_ids(im);
    static _Atomic int dem_n;
    if (atomic_fetch_add(&dem_n, 1) < 16)
        VLOG("M9C-D++: demoted ASTC texture serial=%llu (%ux%u fmt=%#x) to uncompressed RGBA8",
             (unsigned long long)im->serial, im->w, im->h, im->d.format);
    return 1;
}

int vka_tex_demote_astc(vka_img *im, VkCommandBuffer cb) {
    if (!im || !im->mali_astc_out || !cb) return 0;
    if (cb == vka_rp_cb() && vka_rp_is_open()) vka_rp_end();
    pthread_mutex_lock(&g_tmu);
    int ok = vka_tex_demote_astc_locked(im, cb);
    pthread_mutex_unlock(&g_tmu);
    return ok;
}

void vka_astc_prof_alloc(uint64_t astc_bytes, uint32_t w, uint32_t h, uint32_t layers, uint32_t levels) {
    atomic_fetch_add_explicit(&g_m9c_prof.eligible, 1, memory_order_relaxed);
    atomic_fetch_add_explicit(&g_m9c_prof.alloc_bytes, astc_bytes, memory_order_relaxed);
    uint64_t uncomp = 0;
    for (uint32_t lv = 0; lv < levels; lv++) {
        uint32_t mw = (w >> lv) ? (w >> lv) : 1u;
        uint32_t mh = (h >> lv) ? (h >> lv) : 1u;
        uncomp += (uint64_t)mw * mh * 4u * layers;
    }
    atomic_fetch_add_explicit(&g_m9c_prof.uncomp_bytes, uncomp, memory_order_relaxed);
}

static void m9c_peak_interm(uint64_t bytes) {
    uint64_t cur = atomic_load_explicit(&g_m9c_prof.interm_peak, memory_order_relaxed);
    while (bytes > cur &&
           !atomic_compare_exchange_weak_explicit(&g_m9c_prof.interm_peak, &cur, bytes,
                                                  memory_order_relaxed, memory_order_relaxed)) {}
}

int vka_astc_encode_and_copy(VkCommandBuffer cb, vka_img *im,
                             const vka_span *s_rgba, uint32_t lv, uint32_t ly,
                             uint32_t w, uint32_t h, uint32_t z,
                             int32_t ox, int32_t oy, int32_t oz,
                             int gpu_src, uint64_t *bytes_out) {
    if (!cb || !im || !im->mali_astc_out || !s_rgba || !s_rgba->buf || !w || !h || !z) return 0;
    if ((ox & 3) || (oy & 3)) {
        atomic_fetch_add_explicit(&g_m9c_fb[M9C_FB_USAGE], 1, memory_order_relaxed);
        return 0;
    }
    uint32_t bx = (w + 3u) >> 2u, by = (h + 3u) >> 2u;
    size_t astc_slice = (size_t)bx * by * 16u;
    size_t astc_total = astc_slice * z;
    size_t rgba_slice = (size_t)w * h * 4u;
    VkDeviceSize align = vka_mali_bc_scratch_align();
    vka_span s_astc = {0};
    if (!vka_scratch(astc_total, align, &s_astc)) {
        atomic_fetch_add_explicit(&g_m9c_fb[M9C_FB_SCRATCH], 1, memory_order_relaxed);
        return 0;
    }
    if (gpu_src) {
        uint64_t st0 = now_ns();
        VkMemoryBarrier mb = {
            VK_STRUCTURE_TYPE_MEMORY_BARRIER,
            .srcAccessMask = VK_ACCESS_SHADER_WRITE_BIT,
            .dstAccessMask = VK_ACCESS_SHADER_READ_BIT,
        };
        vk.vkCmdPipelineBarrier(cb, VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT,
                                VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT,
                                0, 1, &mb, 0, NULL, 0, NULL);
        atomic_fetch_add_explicit(&g_m9c_prof.sync_ns, now_ns() - st0, memory_order_relaxed);
    }
    uint64_t rt0 = now_ns();
    for (uint32_t iz = 0; iz < z; iz++) {
        if (!vka_astc_gpu_encode_4x4(cb, s_rgba->buf, s_rgba->off + (VkDeviceSize)iz * rgba_slice, rgba_slice,
                                     s_astc.buf, s_astc.off + (VkDeviceSize)iz * astc_slice, astc_slice,
                                     w, h, w)) {
            atomic_fetch_add_explicit(&g_m9c_fb[M9C_FB_DISPATCH], 1, memory_order_relaxed);
            return 0;
        }
    }
    atomic_fetch_add_explicit(&g_m9c_prof.rec_ns, now_ns() - rt0, memory_order_relaxed);

    VkBufferImageCopy c = {s_astc.off, 0, 0, {im->aspect, lv, ly, 1}, {ox, oy, oz}, {w, h, z}};
    vk.vkCmdCopyBufferToImage(cb, s_astc.buf, im->img, VK_IMAGE_LAYOUT_GENERAL, 1, &c);
    if (bytes_out) *bytes_out += astc_total;

    atomic_fetch_add_explicit(&g_m9c_prof.transcodes, 1, memory_order_relaxed);
    if (im->track && im->stamp) {
        atomic_fetch_add_explicit(&g_m9c_prof.repeated, 1, memory_order_relaxed);
    }
    uint64_t interm = (uint64_t)rgba_slice * z + (uint64_t)astc_total;
    atomic_fetch_add_explicit(&g_m9c_prof.interm_bytes, interm, memory_order_relaxed);
    atomic_fetch_add_explicit(&g_m9c_prof.out_bytes, astc_total, memory_order_relaxed);
    m9c_peak_interm(interm);
    return 1;
}

static void m9c_prof_dump(void) {
    int out_mode = VKA_ENV("DM_VK_MALI_TEX_OUTPUT", 0);
    if (!VKA_ENV("DM_VK_BC_PROF", 0) && out_mode == 0) return;
    uint64_t elig = atomic_load_explicit(&g_m9c_prof.eligible, memory_order_relaxed);
    uint64_t inel = atomic_load_explicit(&g_m9c_prof.ineligible, memory_order_relaxed);
    uint64_t tr = atomic_load_explicit(&g_m9c_prof.transcodes, memory_order_relaxed);
    if (!elig && !inel && !tr) return;
    uint64_t alloc_b = atomic_load_explicit(&g_m9c_prof.alloc_bytes, memory_order_relaxed);
    uint64_t uncomp_b = atomic_load_explicit(&g_m9c_prof.uncomp_bytes, memory_order_relaxed);
    double saved_mb = (uncomp_b > alloc_b) ? ((double)(uncomp_b - alloc_b) / 1048576.0) : 0.0;
    VLOG("M9C-D astc_prof (tex_out=%d): elig=%llu inel=%llu transcodes=%llu rep=%llu dem=%llu rec=%.2fms sync=%.2fms interm=%.2fMB(peak=%.2fMB) out=%.2fMB alloc=%.2fMB uncomp_est=%.2fMB saved=%.2fMB fb(dis=%llu cap=%llu tgt=%llu use=%llu hdr=%llu snorm=%llu nonbc=%llu alias=%llu scr=%llu disp=%llu)",
         out_mode, (unsigned long long)elig, (unsigned long long)inel, (unsigned long long)tr,
         (unsigned long long)atomic_load_explicit(&g_m9c_prof.repeated, memory_order_relaxed),
         (unsigned long long)atomic_load_explicit(&g_m9c_prof.demoted, memory_order_relaxed),
         atomic_load_explicit(&g_m9c_prof.rec_ns, memory_order_relaxed) / 1e6,
         atomic_load_explicit(&g_m9c_prof.sync_ns, memory_order_relaxed) / 1e6,
         atomic_load_explicit(&g_m9c_prof.interm_bytes, memory_order_relaxed) / 1048576.0,
         atomic_load_explicit(&g_m9c_prof.interm_peak, memory_order_relaxed) / 1048576.0,
         atomic_load_explicit(&g_m9c_prof.out_bytes, memory_order_relaxed) / 1048576.0,
         alloc_b / 1048576.0, uncomp_b / 1048576.0, saved_mb,
         (unsigned long long)atomic_load_explicit(&g_m9c_fb[M9C_FB_DISABLED], memory_order_relaxed),
         (unsigned long long)atomic_load_explicit(&g_m9c_fb[M9C_FB_NO_CAP], memory_order_relaxed),
         (unsigned long long)atomic_load_explicit(&g_m9c_fb[M9C_FB_TARGET], memory_order_relaxed),
         (unsigned long long)atomic_load_explicit(&g_m9c_fb[M9C_FB_USAGE], memory_order_relaxed),
         (unsigned long long)atomic_load_explicit(&g_m9c_fb[M9C_FB_HDR], memory_order_relaxed),
         (unsigned long long)atomic_load_explicit(&g_m9c_fb[M9C_FB_DATA_SNORM], memory_order_relaxed),
         (unsigned long long)atomic_load_explicit(&g_m9c_fb[M9C_FB_NON_BCN], memory_order_relaxed),
         (unsigned long long)atomic_load_explicit(&g_m9c_fb[M9C_FB_ALIASED], memory_order_relaxed),
         (unsigned long long)atomic_load_explicit(&g_m9c_fb[M9C_FB_SCRATCH], memory_order_relaxed),
         (unsigned long long)atomic_load_explicit(&g_m9c_fb[M9C_FB_DISPATCH], memory_order_relaxed));
}

int vka_astc_eligible(const tex_t *t, int out_mode, int *fb_reason) {
    int r = M9C_FB_NONE;
    if (out_mode <= 0 || out_mode > 3 || (!V.mali_staging && !V.drv.is_arm_gpu)) { r = M9C_FB_DISABLED; goto no; }
    if (!t) { r = M9C_FB_TARGET; goto no; }
    if (!(V.astc_caps & (1u << (out_mode - 1)))) { r = M9C_FB_NO_CAP; goto no; }
    const nvn_texdesc *d = &t->d;
    if ((d->target != NVN_TEXTURE_TARGET_2D && d->target != NVN_TEXTURE_TARGET_2D_ARRAY &&
         d->target != NVN_TEXTURE_TARGET_CUBEMAP && d->target != NVN_TEXTURE_TARGET_CUBEMAP_ARRAY) ||
        d->samples > 1) { r = M9C_FB_TARGET; goto no; }
    if ((d->flags & (NVN_TEXTURE_FLAGS_DISPLAY | NVN_TEXTURE_FLAGS_IMAGE |
                     NVN_TEXTURE_FLAGS_LINEAR | NVN_TEXTURE_FLAGS_LINEAR_RENDER_TARGET |
                     NVN_TEXTURE_FLAGS_SPARSE | NVN_TEXTURE_FLAGS_COMPRESSIBLE)) ||
        (t->pool && pool_sparse(t->pool))) { r = M9C_FB_USAGE; goto no; }
    int nf = d->format;
    if (nf == 0x4F || nf == 0x50) { r = M9C_FB_HDR; goto no; }
    if (nf >= 0x49 && nf <= 0x4C) { r = M9C_FB_DATA_SNORM; goto no; }
    if (!vka_bc_is_bcn(nf)) { r = M9C_FB_NON_BCN; goto no; }
    if (t->mem && astc_mem_blacklisted(t->mem)) { r = M9C_FB_USAGE; goto no; }
    if (t->mem) {
        int lk;
        for (vka_img *o = live_first(t->mem, &lk); o; o = live_next(o, t->mem, &lk)) {
            if (!o->mali_bc_dec && !compressed(&o->f) && (o->gpu_owned || o->w == (d->width + 3u) / 4u)) {
                r = M9C_FB_ALIASED; goto no;
            }
        }
    }
    if (fb_reason) *fb_reason = M9C_FB_NONE;
    return 1;
no:
    if (r > 0 && r < 9) atomic_fetch_add_explicit(&g_m9c_fb[r], 1, memory_order_relaxed);
    if (fb_reason) *fb_reason = r;
    return 0;
}

void m5c_tstat_note(const vka_img *im, uint64_t bytes, int is_gw) {
    if (!V.mali_staging || !im) return;
    int slot = -1;
    for (int i = 0; i < g_m5c_ntstat; i++) {
        if (g_m5c_tstat[i].serial == im->serial) { slot = i; break; }
    }
    if (slot < 0) {
        if (g_m5c_ntstat < M5C_TSTAT_N) {
            slot = g_m5c_ntstat++;
        } else {
            slot = 0;
            for (int i = 1; i < M5C_TSTAT_N; i++) if (g_m5c_tstat[i].bytes < g_m5c_tstat[slot].bytes) slot = i;
            if (g_m5c_tstat[slot].bytes >= bytes) return;
        }
        g_m5c_tstat[slot] = (m5c_tex_stat_t){im->serial, 0, im->w, im->h, im->d.format, im->d.target, 0, 0};
    }
    g_m5c_tstat[slot].bytes += bytes;
    if (is_gw) g_m5c_tstat[slot].gw_n++; else g_m5c_tstat[slot].dirty_n++;
}

void dirty_scan_promote_video_locked(vka_img *im, uint64_t ve) {
    if (!im->is_video && im->mem && im->vep != ve) {
        uint32_t vs = 0; im->vep = ve;
        if (dm_codec_is_video_mem(im->mem, im->L.size, &vs)) {
            im->is_video = 1;
            im->d.flags |= NVN_TEXTURE_FLAGS_LINEAR;
            if (!im->d.stride) im->d.stride = vs;
            im->track = 1;
            im->gpu_owned = 0;
            for (int id = 0; id < g_ntreg; id++) {
                treg_ent *te = treg_at(id);
                if (te->t.serial == im->serial) {
                    te->t.d.flags |= NVN_TEXTURE_FLAGS_LINEAR;
                    if (!te->t.d.stride) te->t.d.stride = vs;
                }
            }
            tracked_sync_locked(im);
            VLOG("texture serial %llu: late video pool detection in prepare, marked linear (stride %u)", (unsigned long long)im->serial, vs);
        }
    }
}

void dirty_scan_one_locked(vka_img *im, VkCommandBuffer cb, int full_scan, int prep_opt_ds, int vid_new, uint64_t ve,
                                  int g_wbf_on, uint64_t done, int *wbf_wait, uint64_t *wbf_up, uint64_t *wbf_waits,
                                  int m6e_attr, int rows) {
    if (!wbf_visit(full_scan, im->wbf_waiting) && !im->hot_mode) return;
    im->wbf_waiting = 0;   // (set again below while it still waits)
    if (prep_opt_ds && !im->track && !im->is_video && !im->vbind && !im->vtrack && (!vid_new || !im->mem || im->vep == ve)) return;
    if (img_pool_dead(im)) { hot_mode_leave_locked(im, 0); return; }
    if (m6e_attr) atomic_fetch_add_explicit(&g_m5b_diag.tex_dirty_imgs, 1, memory_order_relaxed);
    dirty_scan_promote_video_locked(im, ve);
    if (im->is_video && im->mem) {
        uint64_t vg = dm_codec_video_gen(im->mem);
        if (vg != im->vgen) {
            im->vgen = vg;
            tex_t t = {0}; t.serial = im->serial; t.d = im->d; t.L = im->L; t.mem = (uint8_t *)im->mem;
            upload(im, &t, cb);
            g_reup++;
            atomic_fetch_add_explicit(&g_m5b_diag.tex_reupload_video, 1, memory_order_relaxed);
            return;
        }
    }
    if (im->vbind && im->mem) { if (nvn_sparse_since(im->vpool, (uint64_t)(uintptr_t)im->mem, im->L.size, im->vgen, im->stamp)) sparse_bind(im, cb, 0); return; }   // (GPU-written: binds only)
    if (im->vtrack && !im->gpu_owned && im->mem) {
        if (!nvn_sparse_since(im->vpool, (uint64_t)(uintptr_t)im->mem, im->L.size, im->vgen, im->stamp)) return;
        sparse_refresh(im, cb);
        atomic_fetch_add_explicit(&g_m5b_diag.tex_reupload_sparse, 1, memory_order_relaxed);
        if (g_reup++ < 8) VLOG("sparse texture serial %llu %ux%u format %#x: its mappings or pages changed, re-uploaded", (unsigned long long)im->serial, im->w, im->h, im->d.format);
        return;
    }
    if (!im->track || !im->mem) return;
    // A GPU-written image's content is the GPU's, except a linear one's once its copy-back has run: then the CPU's later writes to the storage are uploaded (vka_wbfollow.h:
    // Mario Tennis Fever clears its 8192x2048 R8 glyph cache on the GPU and rasterizes glyphs into it on the CPU; skipped, every text box was blank). While the copy-back
    // is queued or on the GPU the image waits, and the scan runs again at the next prepare even if the CPU writes nothing more (g_wbf_wait)
    if (!wbf_follows(im->gpu_owned, img_wb_kind(im) && g_wbf_on, im->wb_pending, im->wb_fence, done)) {
        if (g_wbf_on && im->gpu_owned && img_wb_kind(im) && (im->wb_pending || done < im->wb_fence)) { *wbf_wait = 1; im->wbf_waiting = 1; (*wbf_waits)++; }
        return;
    }
    int wbf = im->gpu_owned;   // (counted below once its pages were found written: DM_VK_WB_FOLLOW's line)
    uint64_t size = im->L.size;
    int dirty_mode = mali_dirty_opt_mode();
    int hot_on = dirty_mode >= 2;
    if (im->hot_mode) {
        if (!hot_on || !mali_hot_tbuf_eligible(im) || dm_guest_unmapped((uintptr_t)im->mem, size)) {
            hot_mode_leave_locked(im, 1);
            g_p4a_hot_exits++;
        } else {
            g_p4a_hot_checks++;
            uint64_t h = ft_hash((uintptr_t)im->mem, (uintptr_t)im->mem + size);
            if (h == im->hot_hash) {
                g_p4a_hot_skips++;
                if (++im->hot_clean >= 60) {
                    hot_mode_leave_locked(im, 1);
                    g_p4a_hot_exits++;
                }
                if (m6e_attr) atomic_fetch_add_explicit(&g_m5b_diag.tex_dirty_clean, 1, memory_order_relaxed);
                return;
            }
            im->hot_clean = 0;
            if (m6e_attr) atomic_fetch_add_explicit(&g_m5b_diag.tex_dirty_hits, 1, memory_order_relaxed);
            tex_t t = {0}; t.serial = im->serial; t.d = im->d; t.L = im->L; t.mem = (uint8_t *)im->mem;
            uint64_t m5c_du0 = now_ns();
            if (rows && upload_rows_tracked(im, &t, cb, 0, size)) {
                im->hot_hash = h;
                im->stamp = nvn_dirty_now();
                g_p4a_hot_uploads++;
                atomic_fetch_add_explicit(&g_m5b_diag.tex_reupload_dirty, 1, memory_order_relaxed);
                m5c_tstat_note(im, size, 0);
                g_m5c_dirty_up_ns += now_ns() - m5c_du0;
                return;
            }
            hot_mode_leave_locked(im, 1);
            g_p4a_hot_exits++;
        }
    }
    if (!im->span) im->span = nvn_dirty_span(im->mem, size);
    if (!nvn_dirty_since_span(im->span, im->mem, size, im->stamp)) { if (im->hot_dirty) im->hot_dirty--; if (m6e_attr) atomic_fetch_add_explicit(&g_m5b_diag.tex_dirty_clean, 1, memory_order_relaxed); return; }
    if (img_edges_clean(im)) { if (im->hot_dirty) im->hot_dirty--; if (m6e_attr) atomic_fetch_add_explicit(&g_m5b_diag.tex_dirty_clean, 1, memory_order_relaxed); return; }
    if (im->tf && tf_skip_locked(im)) return;   // (texture follow: a GPU write over the storage since its last upload wins)
    size_t lo, hi;
    if (!nvn_dirty_bounds_since(im->span, im->mem, size, im->stamp, &lo, &hi)) { if (im->hot_dirty) im->hot_dirty--; if (m6e_attr) atomic_fetch_add_explicit(&g_m5b_diag.tex_dirty_clean, 1, memory_order_relaxed); return; }
    reup_note(im, lo, hi);   // DM_VK_REUP_LOG
    uint64_t sst; if (same_skip(im, &lo, &hi, &sst)) { if (im->hot_dirty) im->hot_dirty--; return; }   // DM_VK_REUP_SAME (may narrow [lo, hi) to the changed pages)
    if (m6e_attr) atomic_fetch_add_explicit(&g_m5b_diag.tex_dirty_hits, 1, memory_order_relaxed);
    tex_t t = {0}; t.serial = im->serial; t.d = im->d; t.L = im->L; t.mem = (uint8_t *)im->mem;
    if (wbf) { uint64_t k = ++(*wbf_up); if (k <= 4 || !(k & (k - 1))) VLOG("texture serial %llu %ux%u format %#x: the CPU wrote it after its copy-back, its written part uploaded (%llu so far; %llu scans waited for a copy-back; DM_VK_WB_FOLLOW=0 turns this off)",
                                                                 (unsigned long long)im->serial, im->w, im->h, im->d.format, (unsigned long long)k, (unsigned long long)(*wbf_waits)); }
    if (hot_on && rows && mali_hot_tbuf_eligible(im)) {
        im->hot_dirty = (im->hot_dirty <= 0xffffu - 4u) ? (uint16_t)(im->hot_dirty + 4u) : 0xffffu;
        if (im->hot_dirty >= 24u && !dm_guest_unmapped((uintptr_t)im->mem, size)) {
            im->hot_mode = 1;
            im->hot_clean = 0;
            im->hot_hash = ft_hash((uintptr_t)im->mem, (uintptr_t)im->mem + size);
            g_nhot_tracked++;
            g_p4a_hot_enters++;
            static _Atomic int logged_hot;
            if (atomic_fetch_add(&logged_hot, 1) < 8)
                VLOG("P4-A hot-mode: streaming tgt=10 serial=%llu %ux%u fmt=%#x (%llu B) without mprotect(RO)",
                     (unsigned long long)im->serial, im->w, im->h, im->d.format, (unsigned long long)size);
        }
    }
    uint64_t m5c_du0 = now_ns();
    if (rows && upload_rows_tracked(im, &t, cb, lo, hi)) {
        same_note(im, lo, hi, sst);
        if (im->hot_mode) im->stamp = nvn_dirty_now();
        atomic_fetch_add_explicit(&g_m5b_diag.tex_reupload_dirty, 1, memory_order_relaxed);
        m5c_tstat_note(im, hi > lo ? hi - lo : im->L.size, 0);
        g_m5c_dirty_up_ns += now_ns() - m5c_du0;
        return;
    }
    if (im->hot_mode) { hot_mode_leave_locked(im, 0); g_p4a_hot_exits++; }
    if (upload_bands_tracked(im, &t, cb, lo, hi, im->stamp)) { same_note(im, lo, hi, sst); atomic_fetch_add_explicit(&g_m5b_diag.tex_reupload_dirty, 1, memory_order_relaxed); m5c_tstat_note(im, hi > lo ? hi - lo : im->L.size, 0); g_m5c_dirty_up_ns += now_ns() - m5c_du0; if (g_reup++ < 8) VLOG("texture serial %llu %ux%u format %#x: the bands of its storage that changed re-uploaded", (unsigned long long)im->serial, im->w, im->h, im->d.format); return; }
    upload_tracked(im, &t, cb); same_note(im, lo, hi, sst);
    atomic_fetch_add_explicit(&g_m5b_diag.tex_reupload_dirty, 1, memory_order_relaxed);
    m5c_tstat_note(im, im->L.size, 0);
    g_m5c_dirty_up_ns += now_ns() - m5c_du0;
    if (g_reup++ < 8) VLOG("texture serial %llu %ux%u format %#x flags %#x target %d: its storage changed, re-uploaded", (unsigned long long)im->serial, im->w, im->h, im->d.format, im->d.flags, im->d.target);
}

// DM_VK_REUP_SAME (live, default 1; 0 = off): the written pages of a tracked texture that hold the same bytes as the image are not uploaded again. A game
// can rewrite unchanged data into a texture's pages every frame: Batman: Arkham Asylum stores the same bytes into about 1 MB of two 2048x2048 BC textures' storage at
// every frame (serials 3753 and 3756, 2.7 MB each with their levels; DM_VK_REUP_LOG: 100 % the same bytes), and in Killer Croc's lair into 1024x1024 textures whose storage
// other texture objects of other formats overlap (the written range moves from frame to frame), so their bands were deswizzled and copied 40-50 times a second, 60-500 MB/s
// and 2-6 ms of the replay's frame on the Retroid (2026-12-03). The image keeps a hash per 4 KiB page of its storage (sb_ph, 0 = not known): same_note sets those of the
// pages a tracked re-upload read (the image then equals them), unless a write landed meanwhile. At the next re-upload the pages are protected again and the written ones
// hashed: none changed (and no write meanwhile) and the texture is only re-stamped; some changed and only the range from the first to the last changed page is uploaded,
// with the stamp taken before the hashes (a write to a page outside it after the check is seen at the next one). Any other upload of the image (upload, a region write)
// drops the hashes. Not for GPU-written, video, sparse or unmapped storage, nor with GPU writes pending over it (gw_content), nor under DM_VK_NANSCAN, nor past 64 MiB of
// storage. The hash is mem_hash (64-bit FNV-1a over 8-byte words); a changed page that hashes the same would keep the older content until its next write
enum { SB_PG = 4096, SB_MAXPG = 16384 };
static uint64_t g_same_skips, g_same_parts, g_same_bytes;
static int same_ok(vka_img *im) {
    if (!VKA_ENV("DM_VK_REUP_SAME", 1) || im->vpool || im->vbind || im->vtrack || im->is_video || im->gpu_owned || !im->mem || vka_nan_on()) return 0;
    if (dm_guest_unmapped((uintptr_t)im->mem, im->L.size)) return 0;
    uint64_t seen; uint8_t *gc = gw_content(im->mem, im->L.size, &seen); if (gc) { free(gc); return 0; }
    return 1;
}
static uint32_t sb_pages(const vka_img *im, uintptr_t *pa0) { uintptr_t a = (uintptr_t)im->mem, e = a + im->L.size; *pa0 = a & ~(uintptr_t)(SB_PG - 1); return (uint32_t)((e - *pa0 + SB_PG - 1) / SB_PG); }
// FNV-1a in four independent lanes of 8-byte words (a multiply chain each, so the core overlaps them: about four times mem_hash's speed), mixed at the end (murmur3's fmix64)
static uint64_t sb_hash(const uint8_t *p, size_t n) {
    const uint64_t P = 1099511628211ull; uint64_t h0 = 1469598103934665603ull, h1 = h0 ^ 0x9e3779b97f4a7c15ull, h2 = h0 ^ 0xc2b2ae3d27d4eb4full, h3 = h0 ^ 0x165667b19e3779f9ull, a, b, cc, d; size_t i = 0;
    for (; i + 32 <= n; i += 32) { memcpy(&a, p + i, 8); memcpy(&b, p + i + 8, 8); memcpy(&cc, p + i + 16, 8); memcpy(&d, p + i + 24, 8); h0 = (h0 ^ a) * P; h1 = (h1 ^ b) * P; h2 = (h2 ^ cc) * P; h3 = (h3 ^ d) * P; }
    for (; i + 8 <= n; i += 8) { memcpy(&a, p + i, 8); h0 = (h0 ^ a) * P; }
    for (; i < n; i++) h1 = (h1 ^ p[i]) * P;
    uint64_t h = h0 ^ (h1 << 17 | h1 >> 47) ^ (h2 << 31 | h2 >> 33) ^ (h3 << 47 | h3 >> 17) ^ n;
    h ^= h >> 33; h *= 0xff51afd7ed558ccdull; h ^= h >> 33; h *= 0xc4ceb9fe1a85ec53ull; h ^= h >> 33;
    return h;
}
static uint64_t sb_hash_page(const vka_img *im, uintptr_t pa0, uint32_t k) {   // the texture's bytes in page k (its first and last pages in part); never 0
    uintptr_t a = (uintptr_t)im->mem, e = a + im->L.size, p = pa0 + (uintptr_t)k * SB_PG, q = p + SB_PG; if (p < a) p = a; if (q > e) q = e;
    uint64_t hsh = sb_hash((const uint8_t *)p, q - p); return hsh ? hsh : 1;
}
static int sb_page_written(const vka_img *im, uintptr_t pa0, uint32_t k, uint64_t since) {   // a write to page k (its part in the texture) since the stamp
    uintptr_t a = (uintptr_t)im->mem, e = a + im->L.size, p = pa0 + (uintptr_t)k * SB_PG, q = p + SB_PG; if (p < a) p = a; if (q > e) q = e;
    return nvn_dirty_since_span(im->span, (const void *)p, q - p, since);
}
static void sb_span(const vka_img *im, uintptr_t pa0, size_t lo, size_t hi, uint32_t *k0, uint32_t *k1) {
    uintptr_t a = (uintptr_t)im->mem; *k0 = (uint32_t)((a + lo - pa0) / SB_PG); *k1 = (uint32_t)((a + hi - pa0 + SB_PG - 1) / SB_PG); if (*k1 > im->sb_np) *k1 = im->sb_np;
}
// 1 = every written page in [*lo, *hi) holds what the image holds: re-stamped, not uploaded. 0 = upload [*lo, *hi), narrowed to the changed pages when the hashes said
// which (*st: the stamp taken before them, for same_note; 0 = none taken)
int same_skip(vka_img *im, size_t *lo, size_t *hi, uint64_t *st) {
    *st = 0;
    if (!im->sb_ok || !im->sb_ph) return 0;
    if (!same_ok(im)) { im->sb_ok = 0; return 0; }
    uintptr_t pa0; if (sb_pages(im, &pa0) != im->sb_np) { im->sb_ok = 0; return 0; }
    uint32_t k0, k1; sb_span(im, pa0, *lo, *hi, &k0, &k1);
    uint64_t t = nvn_dirty_now(); nvn_dirty_protect(im->mem, im->L.size);   // stamp, protect, then read (upload_tracked)
    int64_t c0 = -1, c1 = -1;
    for (uint32_t k = k0; k < k1; k++) if (sb_page_written(im, pa0, k, im->stamp) && sb_hash_page(im, pa0, k) != im->sb_ph[k]) { if (c0 < 0) c0 = k; c1 = k + 1; }   // (an unwritten page holds the image's bytes)
    if (nvn_dirty_since_span(im->span, im->mem, im->L.size, t)) return 0;   // written while hashed: all of it
    *st = t;
    size_t was = *hi - *lo;
    if (c0 < 0) {
        im->stamp = t; img_edges_take(im);
        uint64_t k = ++g_same_skips; g_same_bytes += was;
        if (k <= 4 || !(k & (k - 1))) VLOG("texture serial %llu %ux%u format %#x: its written pages (%#zx-%#zx) hold the same bytes as the image, not uploaded again (%llu so far, %.1f MB; DM_VK_REUP_SAME=0 turns this off)",
                                         (unsigned long long)im->serial, im->w, im->h, im->d.format, *lo, *hi, (unsigned long long)k, g_same_bytes / 1e6);
        return 1;
    }
    uintptr_t a = (uintptr_t)im->mem, p0 = pa0 + (uintptr_t)c0 * SB_PG, p1 = pa0 + (uintptr_t)c1 * SB_PG;
    size_t nlo = p0 > a ? p0 - a : 0, nhi = p1 - a; if (nhi > im->L.size) nhi = im->L.size;
    if (nlo > *lo) *lo = nlo;
    if (nhi < *hi) *hi = nhi;
    if (*hi - *lo < was) { g_same_parts++; g_same_bytes += was - (*hi - *lo); }
    return 0;
}
// After a tracked re-upload that read [lo, hi) (the written range, or the part of it same_skip found changed: the rest held the image's bytes, and its hashes stand): those pages' hashes
void same_note(vka_img *im, size_t lo, size_t hi, uint64_t st) {
    if (!same_ok(im)) { im->sb_ok = 0; return; }
    if (st && st < im->stamp) im->stamp = st;   // (a write after same_skip's check to a page the narrowed upload did not read: seen at the next check)
    uintptr_t pa0; uint32_t np = sb_pages(im, &pa0);
    if (np > SB_MAXPG) { im->sb_ok = 0; return; }
    if (!im->sb_ph || im->sb_np != np) { free(im->sb_ph); im->sb_ph = calloc(np, sizeof *im->sb_ph); im->sb_np = im->sb_ph ? np : 0; im->sb_ok = 0; if (!im->sb_ph) return; }
    if (!im->sb_ok) memset(im->sb_ph, 0, (size_t)np * sizeof *im->sb_ph);
    im->sb_ok = 0;
    uint32_t k0, k1; sb_span(im, pa0, lo, hi, &k0, &k1);
    for (uint32_t k = k0; k < k1; k++) im->sb_ph[k] = sb_hash_page(im, pa0, k);
    if (nvn_dirty_since_span(im->span, im->mem, im->L.size, im->stamp)) return;   // written while it was read: the image may hold either
    im->sb_ok = 1;
}
// DM_VK_REUP_LOG=<ms> (diagnostic, live; default 0 = off): which tracked textures vka_tex_prepare re-uploads because the CPU wrote their pages. Every that many ms one
// line with the totals and one per texture for the 16 with the most bytes: serial, size, format, flags, its storage (guest address, bytes), re-uploads a second, the written range's
// MB a second, and the share whose written range held the same bytes as at its previous re-upload (a game rewriting unchanged data, or a write beside the texture in a shared page).
// Under g_tmu, on the replay thread. The hash reads the written range of the storage once per re-upload (skipped where the guest unmapped a page)
void reup_note(vka_img *im, size_t lo, size_t hi) {
    if (VKA_ENV("DM_VK_REUP_LOG", 0) <= 0 || hi <= lo) return;
    im->dg_n++; im->dg_bytes += hi - lo;
    if (dm_guest_unmapped((uintptr_t)im->mem + lo, hi - lo)) { im->dg_hash = 0; return; }
    uint64_t hsh = mem_hash(im->mem + lo, hi - lo) ^ ((uint64_t)lo << 20) ^ hi;
    if (hsh == im->dg_hash) im->dg_same++;
    im->dg_hash = hsh;
}
static int reup_cmp(const void *a, const void *b) { uint64_t x = (*(vka_img *const *)a)->dg_bytes, y = (*(vka_img *const *)b)->dg_bytes; return x < y ? 1 : x > y ? -1 : 0; }
void reup_print(void) {
    int ms = VKA_ENV("DM_VK_REUP_LOG", 0); if (ms <= 0) return;
    static uint64_t t0; uint64_t now = now_ns(); if (!t0) { t0 = now; return; }
    if (now - t0 < (uint64_t)ms * 1000000ull) return;
    double s = (now - t0) / 1e9; t0 = now;
    enum { TOP = 16 }; vka_img *top[TOP]; int nt = 0, nimg = 0; uint64_t tn = 0, tb = 0, ts = 0;
    for (int i = 0; i < g_nlive; i++) {
        vka_img *im = g_live[i]; if (!im->dg_n) continue;
        nimg++; tn += im->dg_n; tb += im->dg_bytes; ts += im->dg_same;
        if (nt < TOP) { top[nt++] = im; continue; }
        int m = 0; for (int k = 1; k < TOP; k++) if (top[k]->dg_bytes < top[m]->dg_bytes) m = k;
        if (im->dg_bytes > top[m]->dg_bytes) top[m] = im;
    }
    qsort(top, (size_t)nt, sizeof *top, reup_cmp);
    static uint64_t sk0, sp0, sb0; uint64_t sk = g_same_skips - sk0, sp = g_same_parts - sp0, sbb = g_same_bytes - sb0; sk0 = g_same_skips; sp0 = g_same_parts; sb0 = g_same_bytes;
    VLOG("re-uploads (%.1f s, DM_VK_REUP_LOG): %d textures, %.0f a second, %.1f MB a second of written ranges, %.0f %% with the same bytes as the time before; DM_VK_REUP_SAME: %.0f a second skipped, %.0f narrowed, %.1f MB a second not uploaded",
         s, nimg, tn / s, tb / s / 1e6, tn ? 100.0 * ts / tn : 0.0, sk / s, sp / s, sbb / s / 1e6);
    for (int k = 0; k < nt; k++) {
        vka_img *im = top[k];
        VLOG("  re-upload serial %llu %ux%u x%u levels %u format %#x flags %#x target %d%s: storage %#llx+%#llx, %.1f a second, %.2f MB a second, same bytes %.0f %%",
             (unsigned long long)im->serial, im->w, im->h, im->layers, im->levels, im->d.format, im->d.flags, im->d.target, im->is_video ? " video" : "",
             (unsigned long long)(uintptr_t)im->mem, (unsigned long long)im->L.size, im->dg_n / s, im->dg_bytes / s / 1e6, 100.0 * im->dg_same / im->dg_n);
    }
    for (int i = 0; i < g_nlive; i++) { g_live[i]->dg_n = g_live[i]->dg_same = 0; g_live[i]->dg_bytes = 0; }
}
