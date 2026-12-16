/* VALKRYIE: ported from MaliPeanutGPT (https://github.com/Elphari97/MaliPeanutGPT), file introduced in commit
 * 8ee1d468d0b2efd1e51bcbdb0af672500765d495 by Lydang (2026-12-07), taken at source tag community-preview-2-src-8f398251.
 * Licence: GPL-3.0-or-later, as MaliPeanutGPT distributes its project as a whole (README, "Credits & Licenses"); the nxnative MIT notice
 * its root LICENSE carries is preserved in peanuts-native/NOTICE. Record: docs/integration/FOUNDATIONS.md, docs/integration/BREADCRUMBS.md.
 * Local changes are marked "VALKRYIE:". */
#ifndef VKA_CRUMB_H
#define VKA_CRUMB_H

#include <stdint.h>

extern int g_vka_crumb_on;

void vka_crumb_init(void);
void vka_crumb_set_shader(uint64_t sh0, uint64_t sh1, uint64_t umask, uint64_t smask, uint64_t fmask);
void vka_crumb_clear_shader(void);
void vka_crumb_set_gfx(uint32_t ns, const uint32_t *stage_flags, const uint64_t *mods, uint32_t has_rsg, uint32_t has_spec,
                       uint32_t ncolor, const uint32_t *cfmt, uint32_t dfmt, uint32_t sfmt, uint32_t samples, uint32_t topo,
                       uint32_t vin_static, uint32_t fs_variant, uint32_t dyn_count, uint32_t blend_count,
                       uint64_t rp, uint32_t subpass, uint64_t pc, uint32_t ci_flags, uint32_t pnext_stype);
void vka_crumb_dump(void);

static inline void vka_crumb_tag(uint64_t sh0, uint64_t sh1, uint64_t umask, uint64_t smask, uint64_t fmask) {
    if (__builtin_expect(g_vka_crumb_on, 0)) vka_crumb_set_shader(sh0, sh1, umask, smask, fmask);
}

static inline void vka_crumb_untag(void) {
    if (__builtin_expect(g_vka_crumb_on, 0)) vka_crumb_clear_shader();
}

#endif
