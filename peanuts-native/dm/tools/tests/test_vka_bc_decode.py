# VALKRYIE: execute the BC1-BC7 decode ported from Valhall Native (dm/gfx/vk_android/vka_bc_decode.cpp, vka_bc_astc.cpp) against independent decoders.
"""On a GPU without BC sampling (Mali) the replay decodes BC textures on the CPU (vka_tex.c fmt_of_slow / upload_). Checked here, with ASan and UBSan:
- vka_bc_decode_rows gives, for all eleven BC formats and odd sizes, the same bytes as the SwiftShader/Skyline decoder run one block at a time, for a
  whole image and in bands of block rows (how the threaded upload calls it: source and destination both start at the band);
- vka_bc_transcode_astc_rows, read back through yuzu's ASTC decoder (both decoders are the ones the base already carries), is within 2/255 of the
  BC decode for BC1 in 4-colour mode. Its fidelity on random BC2/BC3/BC7 blocks and BC1 3-colour blocks is printed, not asserted: the transcode is
  an approximation there (docs/integration/BC_DECODE.md); DM_VK_BC_ASTC=0 decodes those exactly to RGBA8."""
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[3]
VKA = ROOT / 'dm/gfx/vk_android'
TP = ROOT / 'dm/peanuts/third_party'

HARNESS = r'''#include <cmath>
#include <cstdint>
#include <cstdio>
#include <cstring>
#include <random>
#include <span>
#include <vector>
#include "bc_decoder.h"
#include "vka_bc_decode.h"
#include "video_core/textures/astc.h"

static int fails;
#define CHECK(c, ...) do { if (!(c)) { fails++; std::printf("FAIL " __VA_ARGS__); std::printf("\n"); } } while (0)

struct fmt { uint8_t id; const char *name; int bpb, bpp; };
static const fmt k_fmts[] = {
    {VKA_BC1_RGB, "bc1_rgb", 8, 4}, {VKA_BC1_RGBA, "bc1_rgba", 8, 4}, {VKA_BC2, "bc2", 16, 4}, {VKA_BC3, "bc3", 16, 4},
    {VKA_BC4_UNORM, "bc4_unorm", 8, 1}, {VKA_BC4_SNORM, "bc4_snorm", 8, 1}, {VKA_BC5_UNORM, "bc5_unorm", 16, 2}, {VKA_BC5_SNORM, "bc5_snorm", 16, 2},
    {VKA_BC7, "bc7", 16, 4}, {VKA_BC6H_SFLOAT, "bc6h_sf", 16, 8}, {VKA_BC6H_UFLOAT, "bc6h_uf", 16, 8},
};

// One block decoded on its own into a 4x4 tile, placed into the image (the independent reference)
static void ref_block(uint8_t id, const uint8_t *b, uint8_t *tile) {
    switch (id) {
    case VKA_BC1_RGB: case VKA_BC1_RGBA: bcn::DecodeBc1(b, tile, 0, 0, 4, 4); break;
    case VKA_BC2: bcn::DecodeBc2(b, tile, 0, 0, 4, 4); break;
    case VKA_BC3: bcn::DecodeBc3(b, tile, 0, 0, 4, 4); break;
    case VKA_BC4_UNORM: case VKA_BC4_SNORM: bcn::DecodeBc4(b, tile, 0, 0, 4, 4, id == VKA_BC4_SNORM); break;
    case VKA_BC5_UNORM: case VKA_BC5_SNORM: bcn::DecodeBc5(b, tile, 0, 0, 4, 4, id == VKA_BC5_SNORM); break;
    case VKA_BC7: bcn::DecodeBc7(b, tile, 0, 0, 4, 4); break;
    case VKA_BC6H_SFLOAT: case VKA_BC6H_UFLOAT: bcn::DecodeBc6(b, tile, 0, 0, 4, 4, id == VKA_BC6H_SFLOAT); break;
    }
}
static std::vector<uint8_t> reference(const fmt &f, const std::vector<uint8_t> &src, uint32_t w, uint32_t h) {
    uint32_t bx = (w + 3) / 4, by = (h + 3) / 4; std::vector<uint8_t> img((size_t)w * h * f.bpp);
    uint8_t tile[4 * 4 * 8];
    for (uint32_t y = 0; y < by; y++)
        for (uint32_t x = 0; x < bx; x++) {
            std::memset(tile, 0, sizeof tile);
            ref_block(f.id, &src[((size_t)y * bx + x) * f.bpb], tile);
            if (f.id == VKA_BC1_RGB) for (int i = 0; i < 16; i++) tile[i * 4 + 3] = 255;   // BC1 without alpha: opaque
            for (uint32_t ty = 0; ty < 4 && y * 4 + ty < h; ty++)
                for (uint32_t tx = 0; tx < 4 && x * 4 + tx < w; tx++)
                    std::memcpy(&img[(((size_t)y * 4 + ty) * w + x * 4 + tx) * f.bpp], &tile[(ty * 4 + tx) * f.bpp], f.bpp);
        }
    return img;
}

int main() {
    std::mt19937 rng(12345);
    const uint32_t sizes[][2] = {{16, 16}, {20, 12}, {13, 7}, {4, 4}, {1, 1}};
    for (const fmt &f : k_fmts)
        for (auto &sz : sizes) {
            uint32_t w = sz[0], h = sz[1], bx = (w + 3) / 4, by = (h + 3) / 4;
            std::vector<uint8_t> src((size_t)bx * by * f.bpb); for (auto &c : src) c = (uint8_t)rng();
            std::vector<uint8_t> ref = reference(f, src, w, h);
            // Whole image in one call
            std::vector<uint8_t> out((size_t)w * h * f.bpp, 0xcd);
            vka_bc_decode_rows(f.id, src.data(), (size_t)bx * f.bpb, out.data(), w, h, 0, by);
            CHECK(out == ref, "%s %ux%u: whole-image decode differs from the per-block reference", f.name, w, h);
            // By bands of block rows, as the threaded upload calls it (src and dst both start at the band)
            std::vector<uint8_t> band((size_t)w * h * f.bpp, 0xcd);
            for (uint32_t y0 = 0; y0 < by; y0 += 2) {
                uint32_t y1 = y0 + 2 < by ? y0 + 2 : by;
                vka_bc_decode_rows(f.id, &src[(size_t)y0 * bx * f.bpb], (size_t)bx * f.bpb, &band[(size_t)y0 * 4 * w * f.bpp], w, h, y0, y1);
            }
            CHECK(band == ref, "%s %ux%u: banded decode differs from the per-block reference", f.name, w, h);
        }
    // BC1/2/3/7 -> ASTC 4x4, read back through the ASTC decoder: how close to the BC decode
    for (const fmt &f : k_fmts) {
        if (f.id != VKA_BC1_RGB && f.id != VKA_BC1_RGBA && f.id != VKA_BC2 && f.id != VKA_BC3 && f.id != VKA_BC7) continue;
        const uint32_t w = 64, h = 64, bx = w / 4, by = h / 4;
        double se = 0; int maxd = 0; size_t n = 0;
        for (int trial = 0; trial < 8; trial++) {
            std::vector<uint8_t> src((size_t)bx * by * f.bpb); for (auto &c : src) c = (uint8_t)rng();
            std::vector<uint8_t> ref = reference(f, src, w, h);
            std::vector<uint8_t> astc((size_t)bx * by * 16, 0);
            for (uint32_t y0 = 0; y0 < by; y0 += 3) { uint32_t y1 = y0 + 3 < by ? y0 + 3 : by;   // banded, as the threaded upload
                vka_bc_transcode_astc_rows(f.id, &src[(size_t)y0 * bx * f.bpb], (size_t)bx * f.bpb, &astc[(size_t)y0 * bx * 16], w, h, y0, y1); }
            std::vector<uint8_t> back((size_t)w * h * 4);
            Tegra::Texture::ASTC::Decompress(std::span<const uint8_t>(astc), w, h, 1, 4, 4, std::span<uint8_t>(back));
            for (size_t i = 0; i < back.size(); i++) { int d = std::abs((int)back[i] - (int)ref[i]); se += (double)d * d; if (d > maxd) maxd = d; n++; }
        }
        double mse = se / n, psnr = mse ? 10 * std::log10(255.0 * 255.0 / mse) : 99;
        std::printf("astc %s random blocks: PSNR %.1f dB, max diff %d\n", f.name, psnr, maxd);
    }
    // BC1 in 4-colour mode (c0 > c1, what encoders write for opaque texels): the transcode is near-exact
    for (uint8_t id : {(uint8_t)VKA_BC1_RGB, (uint8_t)VKA_BC1_RGBA}) {
        const uint32_t w = 64, h = 64, bx = 16, by = 16; std::vector<uint8_t> src(bx * by * 8);
        for (uint32_t i = 0; i < bx * by; i++) {
            uint16_t a = (uint16_t)rng(), b = (uint16_t)rng(); if (a < b) std::swap(a, b); if (a == b) a = (uint16_t)(a + 1 ? a + 1 : a), b = (uint16_t)(a - 1);
            uint32_t idx = (uint32_t)rng(); std::memcpy(&src[i * 8], &a, 2); std::memcpy(&src[i * 8 + 2], &b, 2); std::memcpy(&src[i * 8 + 4], &idx, 4);
        }
        std::vector<uint8_t> ref(w * h * 4), astc(bx * by * 16), back(w * h * 4);
        vka_bc_decode_rows(id, src.data(), bx * 8, ref.data(), w, h, 0, by);
        vka_bc_transcode_astc_rows(id, src.data(), bx * 8, astc.data(), w, h, 0, by);
        Tegra::Texture::ASTC::Decompress(std::span<const uint8_t>(astc), w, h, 1, 4, 4, std::span<uint8_t>(back));
        int maxd = 0; for (size_t i = 0; i < back.size(); i++) { int d = std::abs((int)back[i] - (int)ref[i]); if (d > maxd) maxd = d; }
        std::printf("astc bc1 4-colour mode (id %u): max diff %d\n", id, maxd);
        CHECK(maxd <= 2, "BC1 4-colour -> ASTC: max diff %d (> 2)", maxd);
    }
    std::printf(fails ? "FAILED %d\n" : "OK\n", fails);
    return fails != 0;
}
'''


@unittest.skipUnless(shutil.which('c++'), 'C++ compiler required')
class BcDecode(unittest.TestCase):
    def test_decode_exact_and_astc_transcode(self):
        with tempfile.TemporaryDirectory() as tmp:
            src = Path(tmp) / 'harness.cpp'; exe = Path(tmp) / 'harness'
            src.write_text(HARNESS, encoding='utf-8')
            r = subprocess.run(['c++', '-std=c++20', '-O1', '-g', '-fsanitize=address,undefined', '-fno-sanitize-recover=undefined', '-Wno-narrowing',
                                '-I', str(VKA), '-I', str(TP / 'bc_decoder'), '-I', str(TP / 'astc'), '-I', str(ROOT / 'dm/peanuts/rt/shim'),
                                str(src), str(VKA / 'vka_bc_decode.cpp'), str(VKA / 'vka_bc_astc.cpp'), str(TP / 'bc_decoder/bc_decoder.cpp'),
                                str(TP / 'astc/video_core/textures/astc.cpp'), '-o', str(exe)], capture_output=True, text=True)
            self.assertEqual(r.returncode, 0, r.stderr[-4000:])
            r = subprocess.run([str(exe)], capture_output=True, text=True, timeout=600)
            self.assertEqual(r.returncode, 0, r.stdout[-4000:] + r.stderr[-4000:])
            self.assertTrue(r.stdout.rstrip().endswith('OK'), r.stdout)


if __name__ == '__main__':
    unittest.main()
