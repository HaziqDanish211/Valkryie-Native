"""vka_spv_fout_narrow (dm/gfx/vk_android/vka_spvpatch.c, from MaliPeanutGPT; DM_VK_RT_NARROW): a pixel module's integer outputs drawn into 8/16-bit integer colour
targets are masked (UINT) or sign-extended (SINT) to the target's width before each store, as NVN keeps the low bits where Arm's Mali driver saturates. The patched
module is evaluated here (its constants and the inserted AND / shift instructions) to check the value each output receives, and checked with spirv-val when SPIRV-Tools
is found (PATH, or the NDK's shader-tools). Built with the host's C compiler."""
import os
import shutil
import struct
import subprocess
import tempfile
from pathlib import Path
import unittest

REPO = Path(__file__).resolve().parents[3]
SRC = REPO / 'dm/gfx/vk_android/vka_spvpatch.c'
MAIN = r'''
#include "vka_spvpatch.h"
#include <stdio.h>
#include <stdlib.h>
int main(int c, char **v) {
    FILE *f = fopen(v[1], "rb"); fseek(f, 0, SEEK_END); long n = ftell(f); rewind(f);
    uint32_t *w = malloc(n); if (fread(w, 1, n, f) != (size_t)n) return 2; fclose(f);
    size_t on = 0; char err[256] = "";
    uint32_t *o = vka_spv_fout_narrow(w, n / 4, (uint32_t)strtoul(v[2], NULL, 0), &on, err, sizeof err);
    free(w);
    if (!o) { fprintf(stderr, "%s", err); return 3; }
    f = fopen(v[3], "wb"); fwrite(o, 4, on, f); fclose(f); free(o); return 0;
}
'''
OpTypeInt, OpTypeVector, OpTypePointer, OpConstant, OpConstantComposite = 21, 23, 32, 43, 44
OpVariable, OpStore, OpAccessChain, OpDecorate = 59, 62, 65, 71
OpShiftRightArithmetic, OpShiftLeftLogical, OpBitwiseAnd = 195, 196, 199
SCOutput, DecLocation = 3, 30


def ins(op, *a): return [(len(a) + 1) << 16 | op, *a]


def module(outs, component_store=False):
    """A pixel module. outs: (location, signed, components, value) per output; each is stored a vector (or scalar) of value; component_store: the first output's
    x is also stored alone through an access chain (value + 1)"""
    nid = iter(range(1, 1000)); N = lambda: next(nid)
    main, void, fn, u32, i32, lbl, c0 = N(), N(), N(), N(), N(), N(), N()
    vec = {(s, n): N() for s in (0, 1) for n in (2, 3, 4)}
    ptr = {(s, n): N() for s in (0, 1) for n in (1, 2, 3, 4)}
    var = [N() for _ in outs]
    consts = []
    w = ins(17, 1) + ins(14, 0, 1)
    w += ins(15, 4, main, *struct.unpack('<2I', b'main\0\0\0\0'), *var) + ins(16, main, 7)
    for v, (loc, *_rest) in zip(var, outs): w += ins(OpDecorate, v, DecLocation, loc)
    w += ins(19, void) + ins(33, fn, void) + ins(OpTypeInt, u32, 32, 0) + ins(OpTypeInt, i32, 32, 1)
    for (s, n), t in vec.items(): w += ins(OpTypeVector, t, i32 if s else u32, n)
    for (s, n), t in ptr.items(): w += ins(OpTypePointer, t, SCOutput, (i32 if s else u32) if n == 1 else vec[s, n])
    for v, (loc, s, n, _val) in zip(var, outs): w += ins(OpVariable, ptr[s, n], v, SCOutput)
    w += ins(OpConstant, u32, c0, 0)
    body = []
    for k, (v, (loc, s, n, val)) in enumerate(zip(var, outs)):
        t = i32 if s else u32
        c = N(); w += ins(OpConstant, t, c, val & 0xffffffff)
        if n > 1: cv = N(); w += ins(OpConstantComposite, vec[s, n], cv, *[c] * n)
        else: cv = c
        body += ins(OpStore, v, cv)
        if k == 0 and component_store:
            c1, ac = N(), N(); w += ins(OpConstant, t, c1, (val + 1) & 0xffffffff)
            body += ins(OpAccessChain, ptr[s, 1], ac, v, c0) + ins(OpStore, ac, c1)
    w += ins(54, void, main, 0, fn) + ins(248, lbl) + body + ins(253) + ins(56)
    bound = next(nid)
    return struct.pack(f'<{5 + len(w)}I', 0x07230203, 0x00010000, 0, bound, 0, *w), var


def walk(data):
    w = struct.unpack(f'<{len(data) // 4}I', data); i = 5
    while i < len(w):
        yield w[i] & 0xffff, w[i + 1:i + (w[i] >> 16)]; i += w[i] >> 16


def s32(x): return x - (1 << 32) if x & 0x80000000 else x


def evaluate(data):
    """{variable or access chain base: [stored values]} from the module's constants and the inserted integer instructions (32-bit, per component)"""
    signed, val, chain, stores = set(), {}, {}, {}
    for op, a in walk(data):
        if op == OpTypeInt and a[2]: signed.add(a[0])
        if op == OpTypeVector and a[1] in signed: signed.add(a[0])
        if op == OpConstant: val[a[1]] = [s32(a[2]) if a[0] in signed else a[2]]
        elif op == OpConstantComposite: val[a[1]] = [val[x][0] for x in a[2:]]
        elif op in (OpBitwiseAnd, OpShiftLeftLogical, OpShiftRightArithmetic):
            x, y = val[a[2]], val[a[3]]
            f = {OpBitwiseAnd: lambda p, q: (p & q) & 0xffffffff, OpShiftLeftLogical: lambda p, q: (p << q) & 0xffffffff,
                 OpShiftRightArithmetic: lambda p, q: (s32(p & 0xffffffff) >> q) & 0xffffffff}[op]
            r = [f(p, q) for p, q in zip(x, y)]
            val[a[1]] = [s32(v) if a[0] in signed else v for v in r]
        elif op == OpAccessChain: chain[a[1]] = a[2]
        elif op == OpStore: stores.setdefault(chain.get(a[0], a[0]), []).append(val[a[1]])
    return stores


def find_tool(name):
    p = shutil.which(name)
    if p: return p
    ndk = Path(os.environ.get('ANDROID_HOME', Path.home() / 'android-sdk')) / 'ndk'
    for t in sorted(ndk.glob(f'*/shader-tools/*/{name}'), reverse=True): return str(t)
    return None


class FoutNarrow(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cc = shutil.which('cc') or shutil.which('clang')
        if not cc: raise unittest.SkipTest('no C compiler')
        cls.d = tempfile.TemporaryDirectory(); d = Path(cls.d.name)
        (d / 'm.c').write_text(MAIN)
        flags = ['-fsanitize=address,undefined', '-fno-sanitize-recover=all'] if cc.endswith(('clang', 'cc')) else []
        r = subprocess.run([cc, '-std=c11', '-O1', '-g', *flags, '-I', str(SRC.parent), str(SRC), str(d / 'm.c'), '-o', str(d / 'narrow')], capture_output=True, text=True)
        if r.returncode:   # a compiler without the sanitizers: plain build
            r = subprocess.run([cc, '-std=c11', '-O1', '-I', str(SRC.parent), str(SRC), str(d / 'm.c'), '-o', str(d / 'narrow')], capture_output=True, text=True)
        if r.returncode: raise AssertionError(r.stderr)
        cls.exe = d / 'narrow'
        cls.val = find_tool('spirv-val')

    @classmethod
    def tearDownClass(cls): cls.d.cleanup()

    def narrow(self, data, mask):
        d = Path(self.d.name); (d / 'in.spv').write_bytes(data)
        r = subprocess.run([str(self.exe), str(d / 'in.spv'), hex(mask), str(d / 'out.spv')], capture_output=True, text=True)
        self.assertIn(r.returncode, (0, 3), r.stderr)
        return (d / 'out.spv').read_bytes() if r.returncode == 0 else None

    def check_valid(self, data):
        if not self.val: return
        p = Path(self.d.name) / 'v.spv'; p.write_bytes(data)
        r = subprocess.run([self.val, '--target-env', 'vulkan1.1', str(p)], capture_output=True, text=True)
        self.assertEqual(r.returncode, 0, r.stderr)

    @staticmethod
    def mask(*modes): return sum(m << (3 * i) for i, m in enumerate(modes))

    def test_unpatched_module_is_valid(self):
        self.check_valid(module([(0, 0, 4, 300), (1, 1, 4, 200)])[0])

    def test_uint8_and_sint8_wrap(self):
        data, (u, s) = module([(0, 0, 4, 300), (1, 1, 4, 200)])
        out = self.narrow(data, self.mask(1, 3))
        self.assertIsNotNone(out)
        self.check_valid(out)
        st = evaluate(out)
        self.assertEqual(st[u], [[300 & 0xff] * 4])      # 44, not the 255 Mali saturates to
        self.assertEqual(st[s], [[200 - 256] * 4])       # -56: the low byte, sign-extended
        self.assertEqual(evaluate(data)[u], [[300] * 4])   # the original stores the wide value

    def test_uint16_and_sint16_wrap(self):
        data, (u, s) = module([(0, 0, 2, 70000), (1, 1, 3, 40000)])
        out = self.narrow(data, self.mask(2, 4))
        self.check_valid(out)
        st = evaluate(out)
        self.assertEqual(st[u], [[70000 & 0xffff] * 2])
        self.assertEqual(st[s], [[40000 - 65536] * 3])

    def test_negative_sint8_in_range_unchanged(self):
        data, (s,) = module([(0, 1, 1, -5)])
        out = self.narrow(data, self.mask(3))
        self.check_valid(out)
        self.assertEqual(evaluate(out)[s], [[-5]])

    def test_component_store_through_access_chain(self):
        data, (u,) = module([(0, 0, 4, 511)], component_store=True)
        out = self.narrow(data, self.mask(1))
        self.check_valid(out)
        self.assertEqual(evaluate(out)[u], [[255] * 4, [512 & 0xff]])

    def test_only_masked_locations(self):
        data, (a, b) = module([(0, 0, 4, 300), (1, 0, 4, 300)])
        out = self.narrow(data, self.mask(0, 1))
        st = evaluate(out)
        self.assertEqual(st[a], [[300] * 4])
        self.assertEqual(st[b], [[44] * 4])

    def test_nothing_to_wrap(self):
        data, _ = module([(0, 0, 4, 300)])
        self.assertIsNone(self.narrow(data, 0))
        self.assertIsNone(self.narrow(data, self.mask(0, 1)))   # no output at location 1
        self.assertIsNone(self.narrow(data, self.mask(3)))      # a uint output on a SINT target: left alone
        data, _ = module([(0, 1, 4, 300)])
        self.assertIsNone(self.narrow(data, self.mask(1)))      # an int output on a UINT target: left alone


if __name__ == '__main__':
    unittest.main()
