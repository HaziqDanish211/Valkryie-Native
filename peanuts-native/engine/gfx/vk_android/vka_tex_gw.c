// GPU writes into guest memory: the record the texture cache's uploads read (gw_*), the GPU-write filters and address indexes, the mapped-range log and the watch scan
#include "vka_tex_int.h"
// GPU writes into guest memory. On the Switch a texture is its storage, so a copy, fill or inline update into that memory (or a shader's store into a storage buffer over it)
// changes what the texture reads from then on, in GPU order. Here a texture is an image of its own, which the CPU uploads from the storage when the replay records its first use
// (or again after a CPU write the dirty tracker saw). A GPU write is not a CPU write: it does not fault, and the CPU sees its bytes only when the submission holding it completes.
// Donkey Kong Bananza streams textures that way (a buffer copy into the pool, then the first draw with the texture, in the same submission): the image got the bytes the storage held
// before the copy (an earlier texture's or zeros; ASTC blocks of another block size or all zero decode to NaN on the Adreno 840, so its lamps, rocks and signs rendered as black
// cores with white bloom), and kept them, since no fault ever came. So each GPU write is kept here, in recording order (seq), with its submission's fence:
//   - an upload reads the storage as the GPU will see it at that point: the copies, fills and inline updates not yet done are applied over a copy of the storage (gw_content);
//   - once a write's fence is done, the images over its range whose upload did not include it (gw_seen) are uploaded again (vka_tex_prepare): writes whose bytes the host cannot
//     know at recording (shader stores, texture → buffer copies), and images first used before the write
// Images whose content is the GPU's (gpu_owned: render targets, copy destinations) keep it, as for CPU writes
typedef struct { uint64_t lo, hi; } m5c_gw_span_t;
static int m5c_gw_span_cmp(const void *a, const void *b) {
    const m5c_gw_span_t *x = a, *y = b;
    return x->lo < y->lo ? -1 : x->lo > y->lo ? 1 : 0;
}
gw_t *g_gw; int g_ngw, g_gwcap; uint64_t g_gwseq = 1, g_gw_over, g_gw_late;
static _Atomic uint64_t g_gw_epoch = 1;   // Mali
uint64_t vka_tex_gw_epoch(void) { return atomic_load_explicit(&g_gw_epoch, memory_order_relaxed); }
static _Atomic uint64_t g_gwseq_atom = 1; _Atomic int g_ngw_atom;   // lock-free mirrors of g_gwseq and g_ngw (updated under g_tmu)
// lock-free 64-KiB chunk bloom filter + 16-entry wide-range table for g_gw (g_gwf) and storage-texel-buffer writes (g_gwtbf)
gw_filt g_gwf, g_gwtbf;
void gwf_add(gw_filt *f, uint64_t lo, uint64_t hi) {   // caller holds g_tmu
    if (hi <= lo) return;
    if (hi - lo <= GW_WIDE_BYTES) {
        uint64_t c0 = lo >> 16, c1 = (hi - 1) >> 16;
        for (uint64_t c = c0; c <= c1; c++) {
            unsigned b = (unsigned)(c & (GW_BM_BITS - 1));
            uint64_t w = atomic_load_explicit(&f->bm[b >> 6], memory_order_relaxed) | (1ull << (b & 63));
            atomic_store_explicit(&f->bm[b >> 6], w, memory_order_release);
        }
    } else {
        int nw = atomic_load_explicit(&f->nwide, memory_order_relaxed);
        for (int i = 0; i < nw; i++) if (f->wlo[i] <= lo && f->whi[i] >= hi) return;
        if (nw < GW_WIDE_MAX) { f->wlo[nw] = lo; f->whi[nw] = hi; atomic_store_explicit(&f->nwide, nw + 1, memory_order_release); }
        else atomic_store_explicit(&f->ovf, 1, memory_order_release);
    }
}
void gwf_clear(gw_filt *f) {   // caller holds g_tmu
    for (int i = 0; i < GW_BM_WORDS; i++) atomic_store_explicit(&f->bm[i], 0, memory_order_relaxed);
    atomic_store_explicit(&f->nwide, 0, memory_order_relaxed);
    atomic_store_explicit(&f->ovf, 0, memory_order_release);
}
static int gwf_may_hit(const gw_filt *f, uint64_t addr, uint64_t n) {
    if (!n || n > GW_WIDE_BYTES || atomic_load_explicit(&f->ovf, memory_order_acquire)) return 1;
    int nw = atomic_load_explicit(&f->nwide, memory_order_acquire);
    uint64_t end = addr + n;
    for (int i = 0; i < nw; i++) if (f->wlo[i] < end && addr < f->whi[i]) return 1;
    uint64_t c0 = addr >> 16, c1 = (end - 1) >> 16;
    for (uint64_t c = c0; c <= c1; c++) {
        unsigned b = (unsigned)(c & (GW_BM_BITS - 1));
        if (atomic_load_explicit(&f->bm[b >> 6], memory_order_acquire) & (1ull << (b & 63))) return 1;
    }
    return 0;
}

// address indexes over g_gw (vka_spanix.h, 4 KiB cells, spans over 256 KiB in the wide list), kept in step with it under g_tmu, so a lookup visits the
// writes near its range instead of every pending one (a game that rewrites its constants with inline updates keeps thousands pending a frame, and each uniform buffer
// read walked them all): every entry (GWIX_ALL); a storage texel buffer's stores (GWIX_TB)
vksx g_gwix[GWIX_N] = {{.shift = 12, .max_cells = 64}, {.shift = 12, .max_cells = 64}};
static uint64_t *g_gwbits[2];   // the candidates of a lookup, and of one made inside its walk (sized with g_gw: gw_grow)
static vksx_cover g_gwcov;   // (vka_tex_gw_overlay)
static int gwix_in(const gw_t *w, int k) { return k == GWIX_ALL || (w->kind == GW_OPAQUE && w->value); }
static void gwix_unindex_from(int from) {   // before the entries from `from` on move or change
    for (int j = from; j < g_ngw; j++) for (int k = 0; k < GWIX_N; k++) if (gwix_in(&g_gw[j], k)) vksx_remove(&g_gwix[k], (uint32_t)j, g_gw[j].lo, g_gw[j].hi);
}
void gwix_index_from(int from) {
    for (int j = from; j < g_ngw; j++) for (int k = 0; k < GWIX_N; k++) if (gwix_in(&g_gw[j], k)) vksx_insert(&g_gwix[k], (uint32_t)j, g_gw[j].lo, g_gw[j].hi);
}
static const uint64_t *gwix_query(int k, int depth, uint64_t a, uint64_t b) { vksx_query(&g_gwix[k], a, b, (uint32_t)g_ngw, g_gwbits[depth]); return g_gwbits[depth]; }
static void gw_grow(void) {
    if (g_ngw < g_gwcap) return;
    g_gwcap = g_gwcap ? 2 * g_gwcap : 256; g_gw = realloc(g_gw, (size_t)g_gwcap * sizeof *g_gw);
    for (int d = 0; d < 2; d++) g_gwbits[d] = realloc(g_gwbits[d], (size_t)(g_gwcap + 63) / 64 * sizeof *g_gwbits[d]);
}

uint64_t g_gw_done;   // (under g_tmu) vka_done() as the last vka_tex_prepare read it for the done writes it dropped (vka_tex_gw_tbuf_pending)
_Atomic int g_gw_tb;   // the entries of g_gw that are a storage texel buffer's stores (GW_OPAQUE with value 1: vka_tex_gw_tbuf), so vka_tex_gw_tbuf_pending need not look when there is none, and answers a lookup of all of memory (0, UINT64_MAX) from the count alone. Changed under g_tmu
_Atomic uint64_t g_gw_other;   // writes to g_gw that are not inline updates (copies, fills, opaque writes, raw global stores): a shadow of a uniform buffer made before one is stale (vka_ub_defer.h memo)
uint64_t vka_tex_gw_other(void) { return atomic_load_explicit(&g_gw_other, memory_order_relaxed); }
int vka_tex_gw_has(void) { return atomic_load_explicit(&g_ngw_atom, memory_order_acquire) != 0; }
uint64_t nvn_sparse_run(uint64_t addr, uint64_t len, uint64_t *physical);
void gw_add_locked(int kind, uint64_t dst, uint64_t n, uint64_t src, uint32_t value, const void *data) {
    atomic_fetch_add_explicit(&g_gw_epoch, 1, memory_order_relaxed);
    gw_grow();   // (g_gwbits)
    if (kind == GW_OPAQUE)   // the same range again in this submission (a storage buffer bound by draw after draw): one entry, at the newest place
        for (int i = g_ngw - 1; i >= 0 && i >= g_ngw - 16 && !g_gw[i].fence; i--) if (g_gw[i].kind == GW_OPAQUE && g_gw[i].lo == dst && g_gw[i].hi == dst + n) {
            gwix_unindex_from(i);
            gw_t w = g_gw[i]; memmove(&g_gw[i], &g_gw[i + 1], (size_t)(g_ngw - 1 - i) * sizeof *g_gw); w.seq = g_gwseq++; atomic_store_explicit(&g_gwseq_atom, g_gwseq, memory_order_release); if (value && !w.value) { atomic_fetch_add_explicit(&g_gw_tb, 1, memory_order_relaxed); gwf_add(&g_gwtbf, dst, dst + n); } w.value |= value; w.mali_synced = 0; /* a storage texel buffer's flag stays (vka_tex_gw_tbuf), counted in g_gw_tb */ g_gw[g_ngw - 1] = w;
            gwix_index_from(i); return; }   // gwix_index_from
    if (kind == GW_UPDATE)   // the same inline update range again in this submission (Splatoon Raiders' 1,550 occlusion queries: 11,010 updates to 7 ranges): overwrite in place
        for (int i = g_ngw - 1; i >= 0 && i >= g_ngw - 16 && !g_gw[i].fence; i--) {
            if (g_gw[i].kind == GW_COPY) break;
            if (g_gw[i].kind == GW_UPDATE && g_gw[i].lo == dst && g_gw[i].hi == dst + n && g_gw[i].data) {
                memcpy(g_gw[i].data, data, (size_t)n);
                gwix_unindex_from(i);
                gw_t w = g_gw[i]; memmove(&g_gw[i], &g_gw[i + 1], (size_t)(g_ngw - 1 - i) * sizeof *g_gw); w.seq = g_gwseq++; atomic_store_explicit(&g_gwseq_atom, g_gwseq, memory_order_release); w.mali_synced = 0; g_gw[g_ngw - 1] = w;
                gwix_index_from(i);
                return;
            }
            if (g_gw[i].lo < dst + n && dst < g_gw[i].hi) break;
        }
    uint8_t *cp = NULL;
    if (kind == GW_UPDATE && (cp = malloc(n))) memcpy(cp, data, n);
    else if (kind == GW_UPDATE) kind = GW_OPAQUE;
    g_gw[g_ngw++] = (gw_t){dst, dst + n, src, g_gwseq++, 0, (uint32_t)kind, value, cp, 0};
    gwf_add(&g_gwf, dst, dst + n); gwix_index_from(g_ngw - 1);
    if (kind == GW_OPAQUE && value) { gwf_add(&g_gwtbf, dst, dst + n); atomic_fetch_add_explicit(&g_gw_tb, 1, memory_order_relaxed); }   // (g_gw_tb)
    atomic_store_explicit(&g_gwseq_atom, g_gwseq, memory_order_release); atomic_store_explicit(&g_ngw_atom, g_ngw, memory_order_release);
}
static void gw_add(int kind, uint64_t dst, uint64_t n, uint64_t src, uint32_t value, const void *data) {
    if (kind != GW_UPDATE) atomic_fetch_add_explicit(&g_gw_other, 1, memory_order_relaxed);
    if (!n) return;
    vka_tbuf_wrote(dst, n);   // (images of buffer textures over it are copied again at their next use)
    m5c_gw_span_t vp_phys[16]; int nvp = 0;
    if (V.mali_staging && !vka_addr(dst, 1, NULL, NULL, NULL)) {
        uint64_t cur = dst, rem = n;
        while (rem && nvp < 16) {
            uint64_t phys = 0, mapped = nvn_sparse_run(cur, rem, &phys);
            if (!mapped) break;
            if (mapped > rem) mapped = rem;
            if (phys != cur) vp_phys[nvp++] = (m5c_gw_span_t){phys, phys + mapped};
            cur += mapped; rem -= mapped;
        }
    }
    pthread_mutex_lock(&g_tmu);
    gw_add_locked(kind, dst, n, src, value, data);
    for (int i = 0; i < nvp; i++) gw_add_locked(GW_OPAQUE, vp_phys[i].lo, vp_phys[i].hi - vp_phys[i].lo, 0, value, NULL);
    pthread_mutex_unlock(&g_tmu);
}
void vka_tex_gw_copy(uint64_t src, uint64_t dst, uint64_t n) { gw_add(GW_COPY, dst, n, src, 0, NULL); }
void vka_tex_gw_fill(uint64_t dst, uint64_t n, uint32_t value) { gw_add(GW_FILL, dst, n, 0, value, NULL); }
void vka_tex_gw_update(uint64_t dst, uint64_t n, const void *data) { gw_add(GW_UPDATE, dst, n, 0, 0, data); }
void vka_tex_gw_opaque(uint64_t dst, uint64_t n) { gw_add(GW_OPAQUE, dst, n, 0, 0, NULL); }
// stores through a storage texel buffer (vka_draw.c tbuf_view): an opaque write like any other (the textures over it are uploaded again once it is done),
// with value 1 so that a read-only texel buffer over the range is not read through the CPU's copy while the write is not done (vka_tbuf.h; Final Fantasy Resonance's
// particle instance counts, read from leftover memory in a scene's first frame: a GPU timeout)
void vka_tex_gw_tbuf(uint64_t dst, uint64_t n) { gw_add(GW_OPAQUE, dst, n, 0, 1, NULL); }
int vka_tex_gw_tbuf_pending(uint64_t addr, uint64_t n) {
    int r = 0;
    // (none kept: nothing to look for. Most games never store through a texel buffer, and this is asked for every read-only texel buffer of every draw. The stores
    // are recorded by the thread that asks, so a count read as 0 here is 0)
    int tb = atomic_load_explicit(&g_gw_tb, memory_order_relaxed);
    if (!tb) return 0;
    // All of memory: whether any such store is pending anywhere, answered by the count (every entry left after a prepare has fence 0 or a fence after g_gw_done;
    // a prepare's drop is followed by the next prepare's snapshot). The callers ask this once per stage's bindings and once per draw's images to skip the work
    // below: walking the whole address table and candidates for it was tens of microseconds a draw with thousands of pending writes (Marvel Ultimate Alliance 3:
    // 10 fps on an Adreno 740 where the old newest-first scan stopped at the first entry in 30 fps)
    if (addr == 0 && n == UINT64_MAX) return 1;
    if (!gwf_may_hit(&g_gwtbf, addr, n)) return 0;   // lock-free chunk filter
    pthread_mutex_lock(&g_tmu);
    // The newest completed fence as this submission's prepare read it (g_gw_done), not as it is now: the fence watcher raises it at any moment, and an answer that
    // went from 1 to 0 while a submission was recorded sent a draw to bytes that are uploaded again only at the next prepare (where the write is dropped and the
    // textures over it are re-uploaded). So the answer changes at a prepare, or by a store this thread records
    uint64_t done = g_gw_done;
    const uint64_t *cand = gwix_query(GWIX_TB, 0, addr, addr + n);   // the storage texel buffers' stores alone (gwix)
    for (int i = vksx_prev(cand, g_ngw - 1); i >= 0 && !r; i = vksx_prev(cand, i - 1)) r = vka_tbuf_gw_pending(g_gw[i].lo, g_gw[i].hi, g_gw[i].fence, g_gw[i].kind == GW_OPAQUE && g_gw[i].value, addr, addr + n, done);
    pthread_mutex_unlock(&g_tmu);
    return r;
}
// The newest write's sequence number now, and whether a write recorded after `seq` (not done) overlaps [addr, addr + n): a copy of the range taken at `seq` is still what the
// GPU will read (vka_draw.c tbuf_view's copy kept for the submission)
uint64_t vka_tex_gw_seq(void) { return atomic_load_explicit(&g_gwseq_atom, memory_order_acquire) - 1; }   // lock-free
int vka_tex_gw_since(uint64_t addr, uint64_t n, uint64_t seq) {
    // skip mutex when no write was recorded since seq (or g_gw is empty or chunk filter misses); stop early because g_gw[].seq is strictly increasing
    if (!n || atomic_load_explicit(&g_gwseq_atom, memory_order_acquire) - 1 <= seq || !atomic_load_explicit(&g_ngw_atom, memory_order_acquire) || !gwf_may_hit(&g_gwf, addr, n)) return 0;
    int r = 0;
    uint64_t done = vka_done();
    pthread_mutex_lock(&g_tmu);
    const uint64_t *cand = gwix_query(GWIX_ALL, 0, addr, addr + n);   // (gwix)
    for (int i = vksx_prev(cand, g_ngw - 1); i >= 0 && !r; i = vksx_prev(cand, i - 1)) {
        if (g_gw[i].seq <= seq) break;
        if (g_gw[i].fence && g_gw[i].fence <= done && g_gw[i].mali_synced) continue;
        r = g_gw[i].lo < addr + n && addr < g_gw[i].hi;
    }
    pthread_mutex_unlock(&g_tmu);
    return r;
}
// P3-A: Direct GPU-to-GPU sync for NVN_TEXTURE_TARGET_BUFFER (tgt 10) on Mali staging (DM_VK_MALI_TBUF_GPU_SYNC=0/1)
uint64_t g_p3a_tbuf_gpu_copies, g_p3a_tbuf_gpu_bytes, g_p3a_tbuf_sync_skips, g_p3a_tbuf_sync_skip_bytes;
int mali_tbuf_gpu_sync_on(void) {
    return V.mali_staging && VKA_ENV("DM_VK_MALI_TBUF_GPU_SYNC", 0) != 0;
}
// Validates whether done GPU write `w` on `im` (tgt 10, !vpool) can copy directly GPU-to-GPU from the shadow
// VkBuffer via vka_addr_run() (safe under g_tmu -> g_rw; never calls vka_gpu_addr_run()). Splits [rlo, rhi) into
// up to 3 exact VkBufferImageCopy regions (leading partial row, middle full rows, trailing partial row) so we
// never read unwritten shadow bytes or past im->L.size.
int mali_tbuf_gpu_sync_plan_locked(const vka_img *im, const gw_t *w, uint64_t done,
                                          VkBuffer *sbuf_out, VkBufferImageCopy regs_out[3],
                                          int *nreg_out, size_t *bytes_out) {
    if (!im || !w || !w->fence || w->fence > done) return 0;
    if (w->kind != GW_COPY && w->kind != GW_FILL && w->kind != GW_OPAQUE) return 0;
    if (im->d.target != NVN_TEXTURE_TARGET_BUFFER || im->mali_bc_dec || im->vpool) return 0;
    if (!im->mem || !im->img || !im->inited || im->gpu_owned || img_pool_dead((vka_img *)im)) return 0;
    if (im->levels > 1 || im->layers > 1 || im->depth > 1 || im->f.kind >= 3) return 0;
    if (im->f.bw != 1 || im->f.bh != 1 || !im->f.bpb || !im->w || !im->h || !im->L.size) return 0;
    uint64_t a = (uint64_t)(uintptr_t)im->mem, b = a + im->L.size;
    if (w->lo >= b || w->hi <= a) return 0;
    size_t bpb = (size_t)im->f.bpb;
    size_t pitch = (size_t)im->w * bpb;
    if (!pitch || im->L.size > (uint64_t)im->h * pitch) return 0;
    VkDeviceSize req_align = (bpb % 4 == 0) ? (VkDeviceSize)bpb : (bpb % 2 == 0) ? (VkDeviceSize)(2 * bpb) : (VkDeviceSize)(4 * bpb);
    size_t rlo = w->lo > a ? (size_t)(w->lo - a) : 0;
    size_t rhi = w->hi < b ? (size_t)(w->hi - a) : (size_t)im->L.size;
    if (rhi <= rlo || (rlo % bpb) != 0 || (rhi % bpb) != 0) return 0;
    uint64_t copy_lo = a + rlo, copy_hi = a + rhi;
    size_t need = rhi - rlo;
    if (im->track && nvn_dirty_since_span(im->span, (const void *)(uintptr_t)copy_lo, need, im->stamp)) return 0;
    /* P3-A.2: already-submitted writes on V.q (x->fence > 0, including x->fence > done) execute in
     * single-queue order before cb's vkCmdCopyBufferToImage (after pre-vka_tex_prepare vka_barrier).
     * Still block unsubmitted writes (x->fence == 0) and any pending write with x->seq <= w->seq so
     * setting im->gw_seen = w->seq can never mask an earlier-seq write. */
    for (int p = 0; p < g_ngw; p++) {
        const gw_t *x = &g_gw[p];
        if (!x->fence) {
            if (x->hi > copy_lo && x->lo < copy_hi) return 0;
            if (x->hi > a && x->lo < b && x->seq <= w->seq) return 0;
        } else if (x->fence > done) {
            if (x->hi > a && x->lo < b && x->seq <= w->seq) return 0;
        }
    }
    VkBuffer sbuf = VK_NULL_HANDLE; VkDeviceSize soff = 0;
    if (vka_addr_run(copy_lo, need, &sbuf, &soff) < need || !sbuf || (soff % req_align) != 0) return 0;

    VkBufferImageCopy regs[3];
    int nreg = 0;
    size_t cur = rlo;
    VkDeviceSize cur_off = soff;
    if ((cur % pitch) != 0) {
        uint32_t y0 = (uint32_t)(cur / pitch);
        uint32_t x0 = (uint32_t)((cur % pitch) / bpb);
        size_t row_end = (size_t)(y0 + 1) * pitch;
        size_t take = (rhi < row_end ? rhi : row_end) - cur;
        uint32_t texels = (uint32_t)(take / bpb);
        if (y0 >= im->h || !texels || x0 + texels > im->w || (cur_off % req_align) != 0) return 0;
        regs[nreg++] = (VkBufferImageCopy){
            cur_off, 0, 0, {im->aspect, 0, 0, 1}, {(int32_t)x0, (int32_t)y0, 0}, {texels, 1, 1}
        };
        cur += take;
        cur_off += (VkDeviceSize)take;
    }
    if (cur < rhi && (rhi - cur) >= pitch) {
        uint32_t y0 = (uint32_t)(cur / pitch);
        uint32_t nrows = (uint32_t)((rhi - cur) / pitch);
        if (y0 + nrows > im->h || !nrows || (cur_off % req_align) != 0) return 0;
        regs[nreg++] = (VkBufferImageCopy){
            cur_off, im->w, nrows, {im->aspect, 0, 0, 1}, {0, (int32_t)y0, 0}, {im->w, nrows, 1}
        };
        size_t take = (size_t)nrows * pitch;
        cur += take;
        cur_off += (VkDeviceSize)take;
    }
    if (cur < rhi) {
        uint32_t y0 = (uint32_t)(cur / pitch);
        size_t take = rhi - cur;
        uint32_t texels = (uint32_t)(take / bpb);
        if (y0 >= im->h || !texels || texels > im->w || (cur_off % req_align) != 0) return 0;
        regs[nreg++] = (VkBufferImageCopy){
            cur_off, 0, 0, {im->aspect, 0, 0, 1}, {0, (int32_t)y0, 0}, {texels, 1, 1}
        };
        cur += take;
    }
    if (!nreg || cur != rhi) return 0;
    if (sbuf_out) *sbuf_out = sbuf;
    if (regs_out) memcpy(regs_out, regs, (size_t)nreg * sizeof *regs);
    if (nreg_out) *nreg_out = nreg;
    if (bytes_out) *bytes_out = need;
    return 1;
}
static int mali_tbuf_gpu_sync_covers_span_locked(const gw_t *w, uint64_t done, uint64_t mlo, uint64_t mhi,
                                                 vka_img **by, int nby, uint64_t maxsz, int keep) {
    if (!by || !nby || !maxsz) return 1;
    int lo = 0, hi = nby;
    while (lo < hi) { int m = (lo + hi) / 2; if ((uint64_t)(uintptr_t)by[m]->mem < mhi) lo = m + 1; else hi = m; }
    for (int j = lo - 1; j >= 0 && (uint64_t)(uintptr_t)by[j]->mem + maxsz > mlo; j--) {
        vka_img *im = by[j]; uint64_t a = (uint64_t)(uintptr_t)im->mem;
        if (mlo >= a + im->L.size || im->gpu_owned) continue;
        if (keep && !(im->from_mem && !im->gpu_owned && im->mem && !im->vpool && !img_pool_dead(im))) continue;
        if (im->gw_seen >= w->seq) continue;
        if (!mali_tbuf_gpu_sync_plan_locked(im, w, done, NULL, NULL, NULL, NULL)) return 0;
    }
    return 1;
}
static int m6c_span_hits_img(uint64_t mlo, uint64_t mhi, vka_img **by, int nby, uint64_t maxsz, int keep) {
    if (!by || !nby || !maxsz) return 0;
    int lo = 0, hi = nby;
    while (lo < hi) { int m = (lo + hi) / 2; if ((uint64_t)(uintptr_t)by[m]->mem < mhi) lo = m + 1; else hi = m; }
    for (int j = lo - 1; j >= 0 && (uint64_t)(uintptr_t)by[j]->mem + maxsz > mlo; j--) {
        vka_img *im = by[j]; uint64_t a = (uint64_t)(uintptr_t)im->mem;
        if (mlo >= a + im->L.size || im->gpu_owned) continue;
        if (keep && !(im->from_mem && !im->gpu_owned && im->mem && !im->vpool && !img_pool_dead(im))) continue;
        return 1;
    }
    return 0;
}
static void m6c_sync_span_attrib(uint64_t mlo, uint64_t mhi, int src, vka_img **by, int nby, uint64_t maxsz, int keep) {
    uint64_t b0 = atomic_load_explicit(&g_m5b_diag.bytes_from_gpu, memory_order_relaxed);
    vka_mali_sync_from_gpu(mlo, mhi - mlo);
    uint64_t db = atomic_load_explicit(&g_m5b_diag.bytes_from_gpu, memory_order_relaxed) - b0;
    if (src == M6C_SRC_TEX_PREP) {
        atomic_fetch_add_explicit(&g_m5b_diag.rb_tex_prep_calls, 1, memory_order_relaxed);
        atomic_fetch_add_explicit(&g_m5b_diag.rb_tex_prep_bytes, db, memory_order_relaxed);
        if (!m6c_span_hits_img(mlo, mhi, by, nby, maxsz, keep)) {
            atomic_fetch_add_explicit(&g_m5b_diag.rb_tex_prep_no_img_calls, 1, memory_order_relaxed);
            atomic_fetch_add_explicit(&g_m5b_diag.rb_tex_prep_no_img_bytes, db, memory_order_relaxed);
        }
    } else if (src == M6C_SRC_MTL_WAIT || src == M6C_SRC_MTL_WAIT_ACQ) {
        atomic_fetch_add_explicit(&g_m5b_diag.rb_mtl_wait_calls, 1, memory_order_relaxed);
        atomic_fetch_add_explicit(&g_m5b_diag.rb_mtl_wait_bytes, db, memory_order_relaxed);
    } else if (src == M6C_SRC_DROP_POOL) {
        atomic_fetch_add_explicit(&g_m5b_diag.rb_drop_pool_calls, 1, memory_order_relaxed);
        atomic_fetch_add_explicit(&g_m5b_diag.rb_drop_pool_bytes, db, memory_order_relaxed);
    }
}
static _Atomic int g_m6c_opt_override = -1;
void vka_tex_set_readback_opt_override(int mode) { atomic_store_explicit(&g_m6c_opt_override, mode, memory_order_relaxed); }
void mali_gw_sync_spans_locked(uint64_t done, uint64_t filter_lo, uint64_t filter_hi, int src, vka_img **by, int nby, uint64_t maxsz, int keep) {
    if (!V.mali_staging || !g_ngw) return;
    static m5c_gw_span_t *spans; static int sp_cap;
    int nsp = 0;
    int ov = atomic_load_explicit(&g_m6c_opt_override, memory_order_relaxed);
    int opt = ov >= 0 ? ov : (VKA_ENV("DM_VK_MALI_READBACK_OPT", 1) != 0);
    int scope = ov >= 0 ? 0 : VKA_ENV("DM_VK_MALI_OPT_SCOPE", 0);
    for (int i = 0; i < g_ngw; i++) {
        gw_t *w = &g_gw[i];
        if (!w->fence || w->fence > done || w->mali_synced || w->hi <= w->lo) continue;
        uint64_t lo = w->lo, hi = w->hi;
        if (filter_hi > filter_lo) {
            if (hi <= filter_lo || lo >= filter_hi) continue;
            if (lo < filter_lo) lo = filter_lo;
            if (hi > filter_hi) hi = filter_hi;
        }
        if (opt && src != M6C_SRC_RECONCILE) {
            int allow_src = (src == M6C_SRC_TEX_PREP) ||
                            (src == M6C_SRC_DROP_POOL) ||
                            (src == M6C_SRC_MTL_WAIT_ACQ && (scope == 0 || scope == 2)) ||
                            (src == M6C_SRC_MTL_WAIT && scope == 0);
            if (allow_src) {
                atomic_fetch_add_explicit(&g_m5b_diag.rb_opt_attempted, 1, memory_order_relaxed);
                int is_cna = vka_mem_is_cpu_no_access(lo, hi - lo);
                int prep_can_skip = 0, prep_tbuf_skip = 0;
                if (src == M6C_SRC_TEX_PREP) {
                    prep_can_skip = !m6c_span_hits_img(lo, hi, by, nby, maxsz, keep);
                    if (!prep_can_skip && mali_tbuf_gpu_sync_on() && filter_hi <= filter_lo) {
                        prep_tbuf_skip = mali_tbuf_gpu_sync_covers_span_locked(w, done, lo, hi, by, nby, maxsz, keep);
                        prep_can_skip = prep_tbuf_skip;
                    }
                }
                if (is_cna && (src == M6C_SRC_MTL_WAIT || src == M6C_SRC_MTL_WAIT_ACQ || src == M6C_SRC_DROP_POOL ||
                               (src == M6C_SRC_TEX_PREP && prep_can_skip))) {
                    atomic_fetch_add_explicit(&g_m5b_diag.rb_opt_accepted, 1, memory_order_relaxed);
                    atomic_fetch_add_explicit(&g_m5b_diag.rb_opt_bytes_avoided, hi - lo, memory_order_relaxed);
                    if (src == M6C_SRC_TEX_PREP) {
                        vka_mali_ft_rec(M6DF_FT_RB_SKIP_PREP, (uint16_t)w->kind, lo, hi - lo);
                        vka_mali_auth_mark_gpu(lo, hi - lo);
                        if (prep_tbuf_skip) {
                            g_p3a_tbuf_sync_skips++;
                            g_p3a_tbuf_sync_skip_bytes += hi - lo;
                        }
                    } else {
                        vka_mali_ft_rec(M6DF_FT_RB_SKIP_WAIT, (uint16_t)src, lo, hi - lo);
                    }
                    continue;
                }
                atomic_fetch_add_explicit(&g_m5b_diag.rb_opt_rejected, 1, memory_order_relaxed);
            }
        }
        if (filter_hi <= filter_lo) w->mali_synced = 1;
        if (w->kind < 4) atomic_fetch_add_explicit(&g_m5b_diag.rb_kind_bytes[w->kind], hi - lo, memory_order_relaxed);
        if (w->kind == GW_OPAQUE && w->value) atomic_fetch_add_explicit(&g_m5b_diag.rb_tbuf_opaque_bytes, hi - lo, memory_order_relaxed);
        if (nsp == sp_cap) { sp_cap = sp_cap ? sp_cap * 2 : 128; spans = realloc(spans, (size_t)sp_cap * sizeof *spans); }
        spans[nsp++] = (m5c_gw_span_t){lo, hi};
    }
    if (!nsp) return;
    if (nsp > 1) qsort(spans, (size_t)nsp, sizeof *spans, m5c_gw_span_cmp);
    uint64_t mlo = 0, mhi = 0;
    for (int i = 0; i < nsp; i++) {
        if (!mhi) { mlo = spans[i].lo; mhi = spans[i].hi; }
        else if (spans[i].lo <= mhi) { if (spans[i].hi > mhi) mhi = spans[i].hi; }
        else { m6c_sync_span_attrib(mlo, mhi, src, by, nby, maxsz, keep); mlo = spans[i].lo; mhi = spans[i].hi; }
    }
    if (mhi > mlo) m6c_sync_span_attrib(mlo, mhi, src, by, nby, maxsz, keep);
}
void vka_tex_gw_sync_done(uint64_t done) {
    if (!V.mali_staging || !g_ngw) return;
    pthread_mutex_lock(&g_tmu);
    mali_gw_sync_spans_locked(done, 0, 0, M6C_SRC_MTL_WAIT, NULL, 0, 0, 0);
    pthread_mutex_unlock(&g_tmu);
}
void vka_tex_gw_sync_done_acq(uint64_t done) {
    if (!V.mali_staging || !g_ngw) return;
    pthread_mutex_lock(&g_tmu);
    mali_gw_sync_spans_locked(done, 0, 0, M6C_SRC_MTL_WAIT_ACQ, NULL, 0, 0, 0);
    pthread_mutex_unlock(&g_tmu);
}
void vka_tex_gw_reconcile_done(uint64_t addr, uint64_t size) {
    if (!V.mali_staging || !size || !g_ngw) return;
    uint64_t end = (size > UINT64_MAX - addr) ? UINT64_MAX : addr + size;
    uint64_t done = vka_done();
    pthread_mutex_lock(&g_tmu);
    mali_gw_sync_spans_locked(done, addr, end, M6C_SRC_RECONCILE, NULL, 0, 0, 0);
    pthread_mutex_unlock(&g_tmu);
}
void vka_tex_gw_drop_pool_range(uint64_t addr, uint64_t size) {
    if (!V.mali_staging || !size || !g_ngw) return;
    atomic_fetch_add_explicit(&g_gw_epoch, 1, memory_order_relaxed);
    uint64_t end = (size > UINT64_MAX - addr) ? UINT64_MAX : addr + size;
    uint64_t done = vka_done();
    pthread_mutex_lock(&g_tmu);
    mali_gw_sync_spans_locked(done, addr, end, M6C_SRC_DROP_POOL, NULL, 0, 0, 0);
    int k = 0;
    for (int i = 0; i < g_ngw; i++) {
        gw_t *w = &g_gw[i];
        if (w->fence && w->fence <= done && w->lo < end && addr < w->hi) {
            if (w->lo >= addr && w->hi <= end) {
                if (w->kind == GW_OPAQUE && w->value) atomic_fetch_sub_explicit(&g_gw_tb, 1, memory_order_relaxed);
                free(w->data);
                continue;
            }
            if (w->lo < addr && w->hi > end) {
                /* Keep prefix; tail clipped out if unsplit, or just mark mali_synced so it won't overwrite */
                w->hi = addr;
            } else if (w->lo < addr) {
                w->hi = addr;
            } else {
                w->lo = end;
            }
        }
        g_gw[k++] = *w;
    }
    g_ngw = k;
    pthread_mutex_unlock(&g_tmu);
}
void vka_tex_gw_sync_cpu_to_gpu_src(uint64_t addr, uint64_t size, int ro, int src) {
    if (!V.mali_staging || !size) return;
    int prev = vka_mali_up_src_get();
    vka_mali_up_src_set(src);
    if (!VKA_ENV("DM_VK_MALI_UPLOAD_ATTRIB", 0)) {
        vka_tex_gw_sync_cpu_to_gpu(addr, size, ro);
        vka_mali_up_src_set(prev);
        return;
    }
    uint64_t t0 = now_ns();
    atomic_fetch_add_explicit(&g_m5b_diag.up_calls[src], 1, memory_order_relaxed);
    atomic_fetch_add_explicit(&g_m5b_diag.up_req_bytes[src], size, memory_order_relaxed);
    vka_tex_gw_sync_cpu_to_gpu(addr, size, ro);
    atomic_fetch_add_explicit(&g_m5b_diag.up_cpu_ns[src], now_ns() - t0, memory_order_relaxed);
    vka_mali_up_src_set(prev);
}
void vka_tex_gw_sync_cpu_to_gpu(uint64_t addr, uint64_t size, int ro) {
    if (!V.mali_staging || !size) return;
    if (!g_ngw) {
        if (ro) vka_mali_sync_ro(addr, size);
        else vka_mali_sync_to_gpu_preserve_auth(addr, size);
        return;
    }
    uint64_t end = (size > UINT64_MAX - addr) ? UINT64_MAX : addr + size;
    m5c_gw_span_t q[16]; int nq = 0;
    if (vka_addr(addr, 1, NULL, NULL, NULL)) {
        q[nq++] = (m5c_gw_span_t){addr, end};
    } else {
        uint64_t cur = addr, rem = size;
        while (rem && nq < 16) {
            uint64_t phys = 0, mapped = nvn_sparse_run(cur, rem, &phys);
            if (!mapped) break;
            if (mapped > rem) mapped = rem;
            q[nq++] = (m5c_gw_span_t){phys, phys + mapped};
            cur += mapped; rem -= mapped;
        }
        if (!nq) q[nq++] = (m5c_gw_span_t){addr, end};
    }
    if (V.mali_staging && VKA_ENV("DM_VK_MALI_GW_SYNC_BLOOM", 1) != 0) {
        if (!atomic_load_explicit(&g_ngw_atom, memory_order_acquire)) {
            if (ro) vka_mali_sync_ro(addr, size);
            else vka_mali_sync_to_gpu_preserve_auth(addr, size);
            return;
        }
        int may_hit = 0;
        for (int qi = 0; qi < nq; qi++) {
            if (q[qi].hi <= q[qi].lo || gwf_may_hit(&g_gwf, q[qi].lo, q[qi].hi - q[qi].lo)) {
                may_hit = 1;
                break;
            }
        }
        if (!may_hit) {
            if (ro) vka_mali_sync_ro(addr, size);
            else vka_mali_sync_to_gpu_preserve_auth(addr, size);
            return;
        }
    }
    uint64_t done = vka_done();
    static m5c_gw_span_t *gw_s; static int gw_cap;
    int ngw_s = 0;
    pthread_mutex_lock(&g_tmu);
    for (int i = 0; i < g_ngw; i++) {
        const gw_t *w = &g_gw[i];
        if (w->fence && w->fence <= done && w->mali_synced) continue;
        if (w->hi <= w->lo) continue;
        for (int qi = 0; qi < nq; qi++) {
            if (w->lo < q[qi].hi && q[qi].lo < w->hi) {
                if (ngw_s == gw_cap) { gw_cap = gw_cap ? gw_cap * 2 : 64; gw_s = realloc(gw_s, (size_t)gw_cap * sizeof *gw_s); }
                gw_s[ngw_s++] = (m5c_gw_span_t){w->lo, w->hi};
                break;
            }
        }
    }
    pthread_mutex_unlock(&g_tmu);
    if (!ngw_s) {
        if (ro) vka_mali_sync_ro(addr, size);
        else vka_mali_sync_to_gpu_preserve_auth(addr, size);
        return;
    }
    if (ngw_s > 1) qsort(gw_s, (size_t)ngw_s, sizeof *gw_s, m5c_gw_span_cmp);
    for (int qi = 0; qi < nq; qi++) {
        uint64_t cur = q[qi].lo, qend = q[qi].hi;
        for (int i = 0; i < ngw_s && cur < qend; i++) {
            if (gw_s[i].hi <= cur) continue;
            if (gw_s[i].lo >= qend) break;
            if (gw_s[i].lo > cur) {
                uint64_t len = gw_s[i].lo - cur;
                if (ro) vka_mali_sync_ro(cur, len);
                else vka_mali_sync_to_gpu_preserve_auth(cur, len);
            }
            if (gw_s[i].hi > cur) cur = gw_s[i].hi;
        }
        if (cur < qend) {
            uint64_t len = qend - cur;
            if (ro) vka_mali_sync_ro(cur, len);
            else vka_mali_sync_to_gpu_preserve_auth(cur, len);
        }
    }
}
int vka_tex_gw_pending_fence(uint64_t addr, uint64_t n, uint64_t since_seq, int *need_flush, uint64_t *wait_fence) {
    *need_flush = 0; *wait_fence = 0;
    if (!n || !g_ngw) return 0;
    uint64_t done = vka_done();
    int any = 0;
    pthread_mutex_lock(&g_tmu);
    for (int i = g_ngw - 1; i >= 0; i--) {
        if (g_gw[i].seq <= since_seq) break;
        if (g_gw[i].lo < addr + n && addr < g_gw[i].hi) {
            if (!g_gw[i].fence) { *need_flush = 1; any = 1; break; }
            if (g_gw[i].fence > done) { if (g_gw[i].fence > *wait_fence) *wait_fence = g_gw[i].fence; any = 1; }
        }
    }
    pthread_mutex_unlock(&g_tmu);
    return any;
}

// Stores through raw global memory (an address the shader loaded: dmsh_abi.h DMSH_GMEM_LOG_*) land where only the GPU knows: each draw or dispatch with such stores gets a write
// log of its own, read once its submission is done; its pools (or, in an older ABI's page-hash log, its pages) become writes of unknown bytes, done (the images over them are
// uploaded again). The log's format is the playing library's (vka_gml.h, vka_shader_lib_differs): each buffer holds either, each log is bound at its format's size
struct gml_log g_gml[GML_N]; int g_gml_init; uint64_t g_gml_pages, g_gml_full, g_gml_none;
int vka_tex_gml_take(VkDescriptorBufferInfo *bi) {   // 0 = no log free (the caller binds an unread one)
    unsigned differs = vka_shader_lib_differs(); uint32_t n = vka_gml_bytes(differs);
    pthread_mutex_lock(&g_tmu);
    if (!g_gml_init) { g_gml_init = 1; for (int i = 0; i < GML_N; i++) if (!vka_static(VKA_GML_MAX_BYTES, V.sb_align, &g_gml[i].s)) break; }
    for (int i = 0; i < GML_N; i++) if (!g_gml[i].used && g_gml[i].s.ptr) {
        g_gml[i].used = 1; g_gml[i].fence = 0; g_gml[i].differs = differs; memset(g_gml[i].s.ptr, 0, n);
        *bi = (VkDescriptorBufferInfo){g_gml[i].s.buf, g_gml[i].s.off, n}; pthread_mutex_unlock(&g_tmu); return 1; }
    g_gml_none++; pthread_mutex_unlock(&g_tmu);
    VRED_ONCE("more than %d raw global memory write logs in flight: stores of later draws are not followed into textures", GML_N);
    return 0;
}
int img_by_mem(const void *a, const void *b) { uintptr_t x = (uintptr_t)(*(vka_img *const *)a)->mem, y = (uintptr_t)(*(vka_img *const *)b)->mem; return x < y ? -1 : x > y; }
typedef struct { uint64_t fence, lo[DMSH_GMEM_MAP_ENTRIES], hi[DMSH_GMEM_MAP_ENTRIES], bda[DMSH_GMEM_MAP_ENTRIES]; int nchunks; } gml_ctx;
static void gml_entry(void *arg, int k) {   // the bitmap: table entry k (1 + the chunk's index, as gmem_map numbers them) was written through
    gml_ctx *c = arg;
    if (c->nchunks < 0) c->nchunks = vka_mem_chunks(c->lo, c->hi, c->bda, DMSH_GMEM_MAP_ENTRIES - 1);
    if (k - 1 >= c->nchunks) return;
    uint64_t a = c->lo[k - 1], b = c->hi[k - 1];
    for (int j = g_ngw - 1; j >= 0 && j >= g_ngw - 32; j--) if (g_gw[j].kind == GW_OPAQUE && g_gw[j].lo <= a && g_gw[j].hi >= b) return;
    // deferred uniform updates keep several shadows (vka_ub_defer.h)
    atomic_fetch_add_explicit(&g_gw_other, 1, memory_order_relaxed);
    gw_grow(); g_gw[g_ngw++] = (gw_t){a, b, 0, g_gwseq++, c->fence, GW_OPAQUE, 0, NULL}; g_gml_pages += (b - a) >> 12;
    atomic_fetch_add_explicit(&g_gw_epoch, 1, memory_order_relaxed);
    gwf_add(&g_gwf, a, b); gwix_index_from(g_ngw - 1); atomic_store_explicit(&g_gwseq_atom, g_gwseq, memory_order_release); atomic_store_explicit(&g_ngw_atom, g_ngw, memory_order_release);
}
static void gml_page(void *arg, uint64_t a) {   // the page-hash set of an older ABI: the 4 KiB page at a was written
    gml_ctx *c = arg;
    // deferred uniform updates keep several shadows (vka_ub_defer.h)
    atomic_fetch_add_explicit(&g_gw_other, 1, memory_order_relaxed);
    gw_grow(); g_gw[g_ngw++] = (gw_t){a, a + 4096, 0, g_gwseq++, c->fence, GW_OPAQUE, 0, NULL}; g_gml_pages++;
    atomic_fetch_add_explicit(&g_gw_epoch, 1, memory_order_relaxed);
    gwf_add(&g_gwf, a, a + 4096); gwix_index_from(g_ngw - 1); atomic_store_explicit(&g_gwseq_atom, g_gwseq, memory_order_release); atomic_store_explicit(&g_ngw_atom, g_ngw, memory_order_release);
}
void gml_poll(void) {   // caller holds g_tmu
    uint64_t done = vka_done();
    static gml_ctx c; c.nchunks = -1;   // (the chunks are read once a poll, at the first entry: gmem_map's numbering of this moment)
    for (int i = 0; i < GML_N; i++) {
        if (!g_gml[i].used || !g_gml[i].fence || g_gml[i].fence > done) continue;
        c.fence = g_gml[i].fence;
        int full = vka_gml_walk((const uint32_t *)g_gml[i].s.ptr, g_gml[i].differs, gml_entry, gml_page, &c); g_gml_full += full;
        if (full) VRED_ONCE("a raw global memory write log ran out of slots: some stores are not followed into textures");
        g_gml[i].used = 0;
    }
}
// DM_VK_NANSCAN storage watch: the first 64 bytes of every tracked texture's storage, checked at each submission; a change the dirty tracker did not see (no CPU fault) is logged
// with the compute shaders the submissions since its upload dispatched (a GPU writer)
enum { WD_N = 4096 }; static struct { uint64_t fence, key; } g_wd[WD_N]; static uint64_t g_nwd;
void vka_tex_watch_dispatch(uint64_t key) {
    uint64_t f = vka_fence_last() + 1;
    for (uint64_t i = g_nwd > 64 ? g_nwd - 64 : 0; i < g_nwd; i++) if (g_wd[i % WD_N].fence == f && g_wd[i % WD_N].key == key) return;
    g_wd[g_nwd % WD_N].fence = f; g_wd[g_nwd % WD_N].key = key; g_nwd++;
}
// The GPU's view of the same bytes: copied out of the pool's buffer in this submission, compared with what the CPU reads once it is done
typedef struct { vka_span s; const uint8_t *mem; uint64_t serial; } gv_t;
static void gview_report(void *arg) {
    gv_t *g = arg; char a[40], b[40]; for (int j = 0; j < 16; j++) { snprintf(a + 2 * j, 3, "%02x", g->s.ptr[j]); snprintf(b + 2 * j, 3, "%02x", g->mem[j]); }
    char sd[400]; void vka_mem_describe(uint64_t, char *, size_t); vka_mem_describe((uint64_t)(uintptr_t)g->mem, sd, sizeof sd);
    char mp_[200] = ""; { FILE *f = fopen("/proc/self/maps", "re"); char ln[512]; uintptr_t ad = (uintptr_t)g->mem;
        while (f && fgets(ln, sizeof ln, f)) { unsigned long lo, hi; if (sscanf(ln, "%lx-%lx", &lo, &hi) == 2 && ad >= lo && ad < hi) { ln[strcspn(ln, "\n")] = 0; snprintf(mp_, sizeof mp_, "%.120s", ln); break; } } if (f) fclose(f); }
    VLOG("NaN scan: watch: serial %llu at %p: the GPU reads %s, the CPU reads %s (%s); %s; maps %s", (unsigned long long)g->serial, (const void *)g->mem, a, b, memcmp(g->s.ptr, g->mem, 256) ? "DIFFERENT memory" : "the same", sd, mp_);
}
static void gview(VkCommandBuffer cb, const vka_img *im) {
    static gv_t g[16]; static int n; if (n >= 16 || !cb) return;
    VkBuffer b; VkDeviceSize o; if (!vka_addr((uint64_t)(uintptr_t)im->mem, 256, &b, &o, NULL)) return;
    gv_t *x = &g[n]; if (!vka_static(256, 16, &x->s)) return; n++;
    x->mem = im->mem; x->serial = im->serial;
    vka_barrier(cb); VkBufferCopy c = {o, x->s.off, 256}; vk.vkCmdCopyBuffer(cb, b, x->s.buf, 1, &c); vka_barrier(cb);
    vka_after(vka_fence_last() + 1, gview_report, x);
}
// DM_VK_NANSCAN: placed memory against mprotect, once. Six 4 KB pages of a placed pool: each written by the CPU, some protected read-only and back as the dirty tracker
// does, then copied by the GPU into a buffer; when the submission is done the GPU's bytes are compared with what the CPU reads
static uint8_t *g_pt; static vka_span g_pt_out;
static void ptest_report(void *arg) {
    (void)arg; static const char *what[6] = {"written, untouched", "written, then read-only, then read-write", "written, then read-only (still read-only)", "read-only then read-write, then written",
                                             "written, read-only, read-write, written again", "written, read-only and back 64 times"};
    for (int p = 0; p < 6; p++) { const uint8_t *c = g_pt + 4096 * p, *g = g_pt_out.ptr + 4096 * p; int d = 0; for (int i = 0; i < 4096; i++) d += c[i] != g[i];
        VLOG("NaN scan: placed memory test: page %d (%s): %d of 4096 bytes differ between the CPU (%02x%02x%02x%02x) and the GPU (%02x%02x%02x%02x)", p, what[p], d, c[0], c[1], c[2], c[3], g[0], g[1], g[2], g[3]); }
}
static void ptest(VkCommandBuffer cb) {
    static int done; if (done || !cb) return; done = 1;
    uint8_t *m = mmap(NULL, 1 << 16, PROT_READ | PROT_WRITE, MAP_PRIVATE | MAP_ANONYMOUS, -1, 0); if (m == MAP_FAILED) return;
    memset(m, 0x11, 1 << 16);
    gpb_pool_add(m, 1 << 16);
    VkBuffer b; VkDeviceSize o; if (!vka_addr((uint64_t)(uintptr_t)m, 6 * 4096, &b, &o, NULL) || !vka_static(6 * 4096, 16, &g_pt_out)) { VLOG("NaN scan: placed memory test: not placed"); return; }
    g_pt = m; uint8_t *P[6]; for (int i = 0; i < 6; i++) P[i] = m + 4096 * i;
    memset(P[0], 0xa0, 4096);
    memset(P[1], 0xa1, 4096); mprotect(P[1], 4096, PROT_READ); mprotect(P[1], 4096, PROT_READ | PROT_WRITE);
    memset(P[2], 0xa2, 4096); mprotect(P[2], 4096, PROT_READ);
    mprotect(P[3], 4096, PROT_READ); mprotect(P[3], 4096, PROT_READ | PROT_WRITE); memset(P[3], 0xa3, 4096);
    memset(P[4], 0x44, 4096); mprotect(P[4], 4096, PROT_READ); mprotect(P[4], 4096, PROT_READ | PROT_WRITE); memset(P[4], 0xa4, 4096);
    memset(P[5], 0xa5, 4096); for (int k = 0; k < 64; k++) { mprotect(P[5], 4096, PROT_READ); mprotect(P[5], 4096, PROT_READ | PROT_WRITE); }
    vka_barrier(cb); VkBufferCopy c = {o, g_pt_out.off, 6 * 4096}; vk.vkCmdCopyBuffer(cb, b, g_pt_out.buf, 1, &c); vka_barrier(cb);
    vka_after(vka_fence_last() + 1, ptest_report, NULL);
}
void watch_scan(VkCommandBuffer cb) {   // caller holds g_tmu and nvn_pool_use
    ptest(cb);
    static int nlog;
    if (nlog >= 24) return;
    for (int i = 0; i < g_nlive && nlog < 24; i++) {
        vka_img *im = g_live[i];
        if (!im->track || im->gpu_owned || !im->mem || !im->up_fence || img_pool_dead(im)) continue;
        uint64_t h = mem_hash(im->mem, im->L.size < 64 ? im->L.size : 64);
        if (h == im->head) continue;
        im->head = h;
        if (nvn_dirty_since_span(im->span, im->mem, im->L.size, im->stamp)) continue;   // a CPU write the tracker saw
        char keys[300] = ""; size_t o = 0; int nk = 0;
        for (uint64_t j = g_nwd > WD_N ? g_nwd - WD_N : 0; j < g_nwd && nk < 12; j++) if (g_wd[j % WD_N].fence >= im->up_fence) { o += (size_t)snprintf(keys + o, sizeof keys - o, " %016llx@%llu", (unsigned long long)g_wd[j % WD_N].key, (unsigned long long)g_wd[j % WD_N].fence); nk++; }
        nlog++;
        char why[600], mp_[160] = ""; nvn_dirty_debug(im->span, im->mem, im->L.size, im->stamp, why, sizeof why);
        { FILE *f = fopen("/proc/self/maps", "re"); char ln[512]; uintptr_t a = (uintptr_t)im->mem; int nv = 0;
          while (f && fgets(ln, sizeof ln, f)) { nv++; unsigned long lo, hi; if (!mp_[0] && sscanf(ln, "%lx-%lx", &lo, &hi) == 2 && a >= lo && a < hi) { ln[strcspn(ln, "\n")] = 0; snprintf(mp_, sizeof mp_, "%.100s", ln); } }
          if (f) fclose(f); size_t k = strlen(mp_); snprintf(mp_ + k, sizeof mp_ - k, " (%d mappings)", nv); }
        char df[200] = ""; if (im->snap) { size_t n = im->L.size < 256 ? im->L.size : 256, k = 0; while (k < n && im->snap[k] == im->mem[k]) k++; k &= ~(size_t)15;
            size_t o = (size_t)snprintf(df, sizeof df, "first change at +%#zx: ", k); for (size_t j = k; j < k + 16 && j < n; j++) o += (size_t)snprintf(df + o, sizeof df - o, "%02x", im->snap[j]);
            o += (size_t)snprintf(df + o, sizeof df - o, " -> "); for (size_t j = k; j < k + 16 && j < n; j++) o += (size_t)snprintf(df + o, sizeof df - o, "%02x", im->mem[j]);
            memcpy(im->snap, im->mem, n); }
        VLOG("NaN scan: watch: %s; frame %llu", df, (unsigned long long)vka_frame());
        gview(cb, im);
        VLOG("NaN scan: watch: storage of texture serial %llu (%p+%#llx, format %#x %ux%u) changed with no CPU fault; uploaded in submission %llu, now %llu done / %llu recorded; compute since:%s; %s; maps: %s",
             (unsigned long long)im->serial, (const void *)im->mem, (unsigned long long)im->L.size, im->d.format, im->w, im->h, (unsigned long long)im->up_fence, (unsigned long long)vka_done(), (unsigned long long)vka_fence_last(), keys, why, mp_);
    }
}
// a part of a long submission (vka_exec.c chunk) goes to the queue before the submission is committed: the writes recorded so far are on the GPU,
// which may have made them by the time a later part's upload reads the storage, though they have no fence yet (marked queued)
static void gw_part_locked(void) {
    for (int i = g_ngw - 1; i >= 0 && !g_gw[i].fence && !g_gw[i].queued; i--) g_gw[i].queued = 1;
}
void vka_tex_gw_part(void) {
    pthread_mutex_lock(&g_tmu);
    gw_part_locked();
    pthread_mutex_unlock(&g_tmu);
}
// whether the source [s, s + n) of the pending copy at i may already hold a later write's bytes: a write after it in recording order over its
// source that is on the GPU (queued in a part, or in a submission not known done) may have run, and with it the copy, so the copy cannot be made again from memory
// (it would move bytes twice). LEGO CITY UNDERCOVER's texture heap defragmenter moves a run of textures up in 16 KiB copies, highest first, each one's source the next
// one's destination; a texture made at its new place in a later part of the same submission was uploaded with every copy made twice: its menu boxes were cut short
static int gw_src_overwritten(int i, uint64_t s, uint64_t n, uint64_t done) {
    const uint64_t *cand = gwix_query(GWIX_ALL, 1, s, s + n);   // (gwix; called inside a walk of depth 0)
    for (int j = vksx_next(cand, g_ngw, i + 1); j >= 0; j = vksx_next(cand, g_ngw, j + 1)) {
        const gw_t *x = &g_gw[j];
        if (x->fence ? x->fence <= done : !x->queued) continue;   // done (memory has it, and the copy before it too), or not on the GPU yet (memory has neither)
        if (x->lo < s + n && x->hi > s) return 1;
    }
    return 0;
}
void vka_tex_gw_commit(uint64_t fence) {   // the writes recorded since the last commit belong to this submission
    pthread_mutex_lock(&g_tmu);
    for (int i = g_ngw - 1; i >= 0 && !g_gw[i].fence; i--) g_gw[i].fence = fence;
    for (int i = 0; i < GML_N; i++) if (g_gml[i].used && !g_gml[i].fence) g_gml[i].fence = fence;
    pthread_mutex_unlock(&g_tmu);
}
static void gw_put(const gw_t *w, uint8_t *c, uint64_t a, uint64_t lo, uint64_t hi);
// The storage [mem, mem + n) as the GPU sees it after the writes recorded so far: NULL = memory as it is (no pending write over it), else a malloc'd copy with the pending writes
// applied in order. *seen = the newest write the content includes with every older one (the writes not done and not applied, opaque ones, cap it). Caller holds g_tmu
uint8_t *gw_content(const uint8_t *mem, uint64_t n, uint64_t *seen) {
    uint64_t a = (uint64_t)(uintptr_t)mem, b = a + n, done = vka_done(), cap = g_gwseq - 1; uint8_t *c = NULL;
    const uint64_t *cand = gwix_query(GWIX_ALL, 0, a, b);   // (gwix)
    for (int i = vksx_next(cand, g_ngw, 0); i >= 0; i = vksx_next(cand, g_ngw, i + 1)) {
        gw_t *w = &g_gw[i];
        if (w->fence && w->fence <= done) continue;   // landed: memory has it
        if (w->hi <= a || w->lo >= b) continue;
        if (w->kind == GW_OPAQUE) { if (w->seq - 1 < cap) cap = w->seq - 1; continue; }
        if (!c) { if (!(c = malloc(n))) { cap = 0; break; } dm_guest_read_mapped(c, (uintptr_t)mem, n); }
        uint64_t lo = w->lo > a ? w->lo : a, hi = w->hi < b ? w->hi : b;
        if (w->kind == GW_FILL) { for (uint64_t k = lo; k < hi; k++) { uint32_t v = w->value; c[k - a] = ((const uint8_t *)&v)[(k - w->lo) & 3]; } }
        else if (w->kind == GW_UPDATE) memcpy(c + (lo - a), w->data + (lo - w->lo), hi - lo);
        else {   // a copy: its source as the GPU will read it, which an earlier pending write over the source would change (then the write lands later: re-uploaded)
            const uint64_t *before = gwix_query(GWIX_ALL, 1, w->src + (lo - w->lo), w->src + (hi - w->lo));   // (gwix)
            for (int j = vksx_next(before, i, 0); j >= 0; j = vksx_next(before, i, j + 1)) { const gw_t *x = &g_gw[j]; if ((!x->fence || x->fence > done) && x->lo < w->src + (hi - w->lo) && x->hi > w->src + (lo - w->lo)) { if (w->seq - 1 < cap) cap = w->seq - 1; break; } }
            // its source maybe moved on already by a later write on the GPU: left as memory holds it, and uploaded again once the copy is done
            if (gw_src_overwritten(i, w->src + (lo - w->lo), hi - lo, done)) { if (w->seq - 1 < cap) cap = w->seq - 1; continue; }
            gw_put(w, c, a, lo, hi);   // (the source is a GPU address: a virtual pool's is not readable where it points)
        }
    }
    *seen = cap;
    return c;
}
// M8B-1c: Row-slice-scoped equivalent of gw_content() for [mem + slice_off, mem + slice_off + slice_len).
// Allocates and copies only slice_len bytes when known pending writes (GW_COPY/FILL/UPDATE) overlap the slice,
// and caps *seen at min(w_seq, earliest_unapplied_pending_seq - 1) across [mem, mem + full_n). Caller holds g_tmu.
uint8_t *gw_content_slice(const uint8_t *mem, uint64_t full_n, size_t slice_off, size_t slice_len, uint64_t w_seq, uint64_t *seen) {
    uint64_t a = (uint64_t)(uintptr_t)mem, b = a + full_n;
    uint64_t sa = a + slice_off, sb = sa + slice_len;
    uint64_t done = vka_done(), cap = w_seq;
    uint8_t *c = NULL;
    for (int i = 0; i < g_ngw; i++) {
        gw_t *w = &g_gw[i];
        if (w->fence && w->fence <= done) continue;
        if (w->hi <= a || w->lo >= b) continue;
        if (w->hi <= sa || w->lo >= sb) {
            if (w->seq - 1 < cap) cap = w->seq - 1;
            continue;
        }
        if (w->kind == GW_OPAQUE) { if (w->seq - 1 < cap) cap = w->seq - 1; continue; }
        if (!c) {
            if (!(c = malloc(slice_len))) { cap = 0; break; }
            dm_guest_read_mapped(c, (uintptr_t)sa, slice_len);
        }
        uint64_t lo = w->lo > sa ? w->lo : sa, hi = w->hi < sb ? w->hi : sb;
        if (w->kind == GW_FILL) {
            for (uint64_t k = lo; k < hi; k++) { uint32_t v = w->value; c[k - sa] = ((const uint8_t *)&v)[(k - w->lo) & 3]; }
        } else if (w->kind == GW_UPDATE) {
            memcpy(c + (lo - sa), w->data + (lo - w->lo), (size_t)(hi - lo));
        } else {
            const uint8_t *s = (const uint8_t *)(uintptr_t)(w->src + (lo - w->lo));
            for (int j = 0; j < i; j++) {
                const gw_t *x = &g_gw[j];
                if ((!x->fence || x->fence > done) && x->lo < w->src + (hi - w->lo) && x->hi > w->src + (lo - w->lo)) {
                    if (w->seq - 1 < cap) cap = w->seq - 1;
                    break;
                }
            }
            if (gw_src_overwritten(i, w->src + (lo - w->lo), hi - lo, done)) { if (w->seq - 1 < cap) cap = w->seq - 1; continue; }
            memmove(c + (lo - sa), s, (size_t)(hi - lo));
        }
    }
    *seen = cap;
    return c;
}
// apply pending gw_t writes over guest bytes already read into out (or validate readability when out is NULL), with a lock-free fast path when g_ngw == 0 or chunk filter misses.
// Through the index (gwix), newest first: a byte takes the newest pending write over it, so a write skips the bytes newer ones have covered, a write they cover entirely
// does not count whatever its kind, and the walk stops once [addr, addr + n) is covered. The range is unknown (0) when an opaque write, or a copy whose source a pending
// write changes, still shows in it. A game that rewrites one uniform buffer with inline updates draw after draw keeps thousands over its range, and each read of it
// applied them all oldest first
static void gw_put(const gw_t *w, uint8_t *c, uint64_t a, uint64_t lo, uint64_t hi) {   // w's bytes over [lo, hi) into c, which holds [a, ...)
    if (w->kind == GW_COPY) {
        if (!vka_cpu_read_gpu(w->src + (lo - w->lo), hi - lo, c + (lo - a))) dm_guest_read_mapped(c + (lo - a), (uintptr_t)(w->src + (lo - w->lo)), (size_t)(hi - lo));   // resolve virtual pool bytes
    } else if (w->kind == GW_FILL) {
        for (uint64_t k = lo; k < hi; k++) { uint32_t v = w->value; c[k - a] = ((const uint8_t *)&v)[(k - w->lo) & 3]; }
    } else if (w->kind == GW_UPDATE) {
        memcpy(c + (lo - a), w->data + (lo - w->lo), (size_t)(hi - lo));
    }
}
int vka_tex_gw_overlay(uint64_t addr, uint64_t n, void *out) {
    if (!n || !atomic_load_explicit(&g_ngw_atom, memory_order_acquire) || !gwf_may_hit(&g_gwf, addr, n)) return 1;
    pthread_mutex_lock(&g_tmu);
    { extern uint64_t g_ubs_ov_calls, g_ubs_ov_scan; g_ubs_ov_calls++; g_ubs_ov_scan += (uint64_t)g_ngw; }   // DM_VK_UB_STATS (vka_draw.c)
    uint64_t a = addr, b = a + n, done = vka_done(); uint8_t *c = out; int ok = 1;
    const uint64_t *cand = gwix_query(GWIX_ALL, 0, a, b);
    g_gwcov.n = 0;
    for (int i = vksx_prev(cand, g_ngw - 1); i >= 0; i = vksx_prev(cand, i - 1)) {
        const gw_t *w = &g_gw[i];
        if ((w->fence && w->fence <= done) || w->hi <= a || w->lo >= b) continue;
        uint64_t lo = w->lo > a ? w->lo : a, hi = w->hi < b ? w->hi : b;
        if (vksx_covers(&g_gwcov, lo, hi)) continue;   // newer writes hide all of it
        if (w->kind == GW_OPAQUE) { ok = 0; break; }
        if (w->kind == GW_COPY) {
            const uint64_t *before = gwix_query(GWIX_ALL, 1, w->src + (lo - w->lo), w->src + (hi - w->lo));
            for (int j = vksx_next(before, i, 0); j >= 0; j = vksx_next(before, i, j + 1)) {
                const gw_t *x = &g_gw[j];
                if ((!x->fence || x->fence > done) && x->lo < w->src + (hi - w->lo) && x->hi > w->src + (lo - w->lo)) { ok = 0; break; }
            }
            if (!ok || gw_src_overwritten(i, w->src + (lo - w->lo), hi - lo, done)) { ok = 0; break; }   // (gw_src_overwritten)
        }
        if (c) for (uint64_t p = lo, q; vksx_uncovered(&g_gwcov, &p, hi, &q); p = q) gw_put(w, c, a, p, q);
        if (!vksx_cover_add(&g_gwcov, lo, hi)) { ok = 0; break; }   // (out of memory: older writes would overwrite this one's bytes)
        if (vksx_covers(&g_gwcov, a, b)) break;
    }
    pthread_mutex_unlock(&g_tmu);
    return ok;
}

// Guest range [addr, addr + n) as the GPU sees it after the writes recorded so far (for a uniform buffer shadowed in scratch while inline updates are deferred in an open pass):
// 1 = known and written to out (or, when out is NULL, known without reading), 0 = an uncompleted opaque write or a copy from a range with a pending write shows in [addr, addr + n) (newer writes do not cover all its bytes there)
int vka_tex_gw_read(uint64_t addr, uint64_t n, void *out) {
    if (!n) return 1;
    if (out && V.mali_staging) {
        if (VKA_ENV("DM_VK_MALI_READBACK_OPT", 1)) vka_tex_gw_reconcile_done(addr, n);
        vka_mali_auth_reconcile(addr, n);
    }
    if (out) {
        if (!vka_cpu_read_gpu(addr, n, out)) dm_guest_read_mapped(out, (uintptr_t)addr, (size_t)n);   // resolve virtual pool bytes
    } else if (!vka_cpu_read_gpu(addr, n, NULL) && dm_guest_unmapped((uintptr_t)addr, n)) return 0;
    return vka_tex_gw_overlay(addr, n, out);
}
