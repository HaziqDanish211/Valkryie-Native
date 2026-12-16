# VALKRYIE: execute the Vulkan API breadcrumbs (dm/gfx/vk_android/vka_crumb.c, ported from MaliPeanutGPT) with the Vulkan entry points stubbed.
"""DM_VK_BREADCRUMB: off unless exactly `1` (nothing wrapped, nothing dumped); on, the wrappers install once, forward every argument and result,
leave an absent entry point absent, register the crash dump, and the dump names the call in flight from a real SIGSEGV handler."""
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[3]
VKA = ROOT / 'dm/gfx/vk_android'

# The thirteen entry points vka_crumb_init wraps, as they are named in the replay's table (vka.h vka_fns)
FNS = ['vkCreateComputePipelines', 'vkCreateGraphicsPipelines', 'vkCreateShaderModule', 'vkCreateImageView', 'vkUpdateDescriptorSets',
       'vkCmdPushDescriptorSetKHR', 'vkCmdBindDescriptorSets', 'vkCmdDispatch', 'vkQueueSubmit', 'vkDestroyPipeline', 'vkDestroyImageView',
       'vkResetDescriptorPool', 'vkDestroyShaderModule']

# Stands in for vka.h: the table (the real one has many more members; the file reads only these) and the log macro
STUB_VKA_H = '#pragma once\n#define VK_NO_PROTOTYPES\n#include <vulkan/vulkan_core.h>\n#include <stdio.h>\n' \
    'typedef struct {\n' + ''.join(f'    PFN_{f} {f};\n' for f in FNS) + '} vka_fns;\nextern vka_fns vk;\n' \
    '#define VLOG(...) (fprintf(stderr, "[vlog] " __VA_ARGS__), fputc(\'\\n\', stderr))\n'

HARNESS = r'''
#define _GNU_SOURCE
#include "vka_crumb.h"
#include "vka.h"
#include <assert.h>
#include <fcntl.h>
#include <pthread.h>
#include <signal.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>
vka_fns vk;
static void (*registered)(void);
void crash_set_vk_dump(void (*fn)(void)) { registered = fn; }
static int calls, fault_in;
static VkResult VKAPI_CALL ccp(VkDevice d, VkPipelineCache c, uint32_t n, const VkComputePipelineCreateInfo *ci, const VkAllocationCallbacks *a, VkPipeline *p) {
 calls++; assert(d==(VkDevice)1 && c==(VkPipelineCache)2 && n==1 && ci && ci[0].layout==(VkPipelineLayout)3 && a==NULL); p[0]=(VkPipeline)0x77; return VK_SUCCESS;
}
static VkResult VKAPI_CALL cgp(VkDevice d, VkPipelineCache c, uint32_t n, const VkGraphicsPipelineCreateInfo *ci, const VkAllocationCallbacks *a, VkPipeline *p) {
 calls++; assert(d==(VkDevice)1 && c==(VkPipelineCache)2 && n==2 && ci && a==NULL);
 if (fault_in==1) registered();   /* the "crash" happens inside the driver call: the record must say ENTER */
 p[0]=(VkPipeline)0x88; return VK_PIPELINE_COMPILE_REQUIRED;
}
static VkResult VKAPI_CALL csm(VkDevice d, const VkShaderModuleCreateInfo *ci, const VkAllocationCallbacks *a, VkShaderModule *m) {
 calls++; assert(d==(VkDevice)1 && ci->codeSize==1234 && a==NULL); *m=(VkShaderModule)0x99; return VK_ERROR_UNKNOWN;
}
static VkResult VKAPI_CALL civ(VkDevice d, const VkImageViewCreateInfo *ci, const VkAllocationCallbacks *a, VkImageView *v) {
 calls++; assert(d==(VkDevice)1 && ci->format==VK_FORMAT_R8G8B8A8_UNORM && a==NULL); *v=(VkImageView)0xaa; return VK_SUCCESS;
}
static void VKAPI_CALL uds(VkDevice d, uint32_t nw, const VkWriteDescriptorSet *w, uint32_t nc, const VkCopyDescriptorSet *c) { calls++; assert(d==(VkDevice)1 && nw==1 && w && nc==0 && !c); }
static void VKAPI_CALL bds(VkCommandBuffer cb, VkPipelineBindPoint bp, VkPipelineLayout l, uint32_t fs, uint32_t n, const VkDescriptorSet *ds, uint32_t nd, const uint32_t *o) {
 calls++; assert(cb==(VkCommandBuffer)5 && bp==VK_PIPELINE_BIND_POINT_COMPUTE && l==(VkPipelineLayout)3 && fs==1 && n==1 && ds && nd==0 && !o);
}
static void VKAPI_CALL disp(VkCommandBuffer cb, uint32_t x, uint32_t y, uint32_t z) { calls++; assert(cb==(VkCommandBuffer)5 && x==8 && y==4 && z==2); }
static VkResult VKAPI_CALL qsub(VkQueue q, uint32_t n, const VkSubmitInfo *si, VkFence f) {
 calls++; assert(q==(VkQueue)6 && n==1 && si && f==(VkFence)7);
 if (fault_in==2) raise(SIGSEGV);   /* a real signal inside the driver call: the handler dumps and exits */
 return VK_SUCCESS;
}
static void VKAPI_CALL dpipe(VkDevice d, VkPipeline p, const VkAllocationCallbacks *a) { calls++; assert(d==(VkDevice)1 && p==(VkPipeline)0x77 && !a); }
static void VKAPI_CALL dview(VkDevice d, VkImageView v, const VkAllocationCallbacks *a) { calls++; assert(d==(VkDevice)1 && v==(VkImageView)0xaa && !a); }
static VkResult VKAPI_CALL rdp(VkDevice d, VkDescriptorPool p, VkDescriptorPoolResetFlags f) { calls++; assert(d==(VkDevice)1 && p==(VkDescriptorPool)8 && f==0); return VK_SUCCESS; }
static void VKAPI_CALL dsm(VkDevice d, VkShaderModule m, const VkAllocationCallbacks *a) { calls++; assert(d==(VkDevice)1 && m==(VkShaderModule)0x99 && !a); }

static void fill(void) {   /* vkCmdPushDescriptorSetKHR left NULL: a device without it must keep it NULL */
 memset(&vk, 0, sizeof vk);
 vk.vkCreateComputePipelines=ccp; vk.vkCreateGraphicsPipelines=cgp; vk.vkCreateShaderModule=csm; vk.vkCreateImageView=civ; vk.vkUpdateDescriptorSets=uds;
 vk.vkCmdBindDescriptorSets=bds; vk.vkCmdDispatch=disp; vk.vkQueueSubmit=qsub; vk.vkDestroyPipeline=dpipe; vk.vkDestroyImageView=dview;
 vk.vkResetDescriptorPool=rdp; vk.vkDestroyShaderModule=dsm;
}
static void all_calls(void) {
 VkComputePipelineCreateInfo cci={.layout=(VkPipelineLayout)3}; VkGraphicsPipelineCreateInfo gci[2]={{.stageCount=2},{0}};
 VkShaderModuleCreateInfo sci={.codeSize=1234}; VkImageViewCreateInfo ivi={.format=VK_FORMAT_R8G8B8A8_UNORM};
 VkWriteDescriptorSet w={.dstSet=(VkDescriptorSet)9}; VkDescriptorSet ds=(VkDescriptorSet)9; VkSubmitInfo si={.commandBufferCount=1};
 VkPipeline p[2]={0}; VkShaderModule m=0; VkImageView v=0;
 assert(vk.vkCreateComputePipelines((VkDevice)1,(VkPipelineCache)2,1,&cci,NULL,p)==VK_SUCCESS && p[0]==(VkPipeline)0x77);
 assert(vk.vkCreateGraphicsPipelines((VkDevice)1,(VkPipelineCache)2,2,gci,NULL,p)==VK_PIPELINE_COMPILE_REQUIRED && p[0]==(VkPipeline)0x88);
 assert(vk.vkCreateShaderModule((VkDevice)1,&sci,NULL,&m)==VK_ERROR_UNKNOWN && m==(VkShaderModule)0x99);
 assert(vk.vkCreateImageView((VkDevice)1,&ivi,NULL,&v)==VK_SUCCESS && v==(VkImageView)0xaa);
 vk.vkUpdateDescriptorSets((VkDevice)1,1,&w,0,NULL);
 vk.vkCmdBindDescriptorSets((VkCommandBuffer)5,VK_PIPELINE_BIND_POINT_COMPUTE,(VkPipelineLayout)3,1,1,&ds,0,NULL);
 vk.vkCmdDispatch((VkCommandBuffer)5,8,4,2);
 assert(vk.vkQueueSubmit((VkQueue)6,1,&si,(VkFence)7)==VK_SUCCESS);
 vk.vkDestroyPipeline((VkDevice)1,(VkPipeline)0x77,NULL); vk.vkDestroyImageView((VkDevice)1,(VkImageView)0xaa,NULL);
 assert(vk.vkResetDescriptorPool((VkDevice)1,(VkDescriptorPool)8,0)==VK_SUCCESS);
 vk.vkDestroyShaderModule((VkDevice)1,(VkShaderModule)0x99,NULL);
}
static void on_segv(int sig) { (void)sig; registered(); _exit(42); }
static void *worker(void *arg) { (void)arg; for (int i=0;i<2000;i++) vk.vkCmdDispatch((VkCommandBuffer)5,8,4,2); return NULL; }

int main(int argc, char **argv) {
 const char *mode = argc > 1 ? argv[1] : "";
 fill(); vka_fns before = vk;
 if (!strcmp(mode, "off")) {   /* run with DM_VK_BREADCRUMB unset, "0" or "true" */
  vka_crumb_init();
  assert(!g_vka_crumb_on && !registered && !memcmp(&before, &vk, sizeof vk));
  calls=0; all_calls(); assert(calls==12);
  vka_crumb_dump();   /* prints nothing when off */
  return 0;
 }
 /* on: DM_VK_BREADCRUMB=1 */
 vka_crumb_init();
 assert(g_vka_crumb_on && registered==vka_crumb_dump);
 assert(vk.vkCmdPushDescriptorSetKHR==NULL);   /* absent stays absent */
 assert(vk.vkCreateComputePipelines!=ccp && vk.vkCreateGraphicsPipelines!=cgp && vk.vkCreateShaderModule!=csm && vk.vkCreateImageView!=civ
        && vk.vkUpdateDescriptorSets!=uds && vk.vkCmdBindDescriptorSets!=bds && vk.vkCmdDispatch!=disp && vk.vkQueueSubmit!=qsub
        && vk.vkDestroyPipeline!=dpipe && vk.vkDestroyImageView!=dview && vk.vkResetDescriptorPool!=rdp && vk.vkDestroyShaderModule!=dsm);
 vka_fns wrapped = vk;
 vka_crumb_init();   /* a second call changes nothing (it would otherwise wrap the wrappers and recurse) */
 assert(!memcmp(&wrapped, &vk, sizeof vk));
 if (!strcmp(mode, "segv")) {
  struct sigaction sa; memset(&sa, 0, sizeof sa); sa.sa_handler = on_segv; sigaction(SIGSEGV, &sa, NULL);
  fault_in = 2; all_calls(); return 1;   /* not reached: the handler exits 42 */
 }
 calls=0; all_calls(); assert(calls==12);   /* each wrapper reaches the driver exactly once */
 fault_in = 1;
 VkGraphicsPipelineCreateInfo gci[2]={{.stageCount=2},{0}}; VkPipeline p[2];
 assert(vk.vkCreateGraphicsPipelines((VkDevice)1,(VkPipelineCache)2,2,gci,NULL,p)==VK_PIPELINE_COMPILE_REQUIRED);
 fault_in = 0;
 fputs("--- after\n", stderr); fflush(stderr);
 vka_crumb_dump();   /* nothing in flight now: "(none", and the recent calls */
 pthread_t t[8]; for (int i=0;i<8;i++) pthread_create(&t[i],NULL,worker,NULL); for (int i=0;i<8;i++) pthread_join(t[i],NULL);
 fputs("--- threads\n", stderr); fflush(stderr);
 vka_crumb_dump();
 return 0;
}
'''


@unittest.skipUnless(shutil.which('cc'), 'C compiler required')
class Breadcrumbs(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.td = tempfile.TemporaryDirectory(prefix='vka-crumb-')
        d = Path(cls.td.name)
        for f in ('vka_crumb.c', 'vka_crumb.h'):   # the production files, unchanged; vka.h beside them is the stub
            shutil.copyfile(VKA / f, d / f)
        (d / 'vka.h').write_text(STUB_VKA_H)
        (d / 't.c').write_text(HARNESS)
        cls.exe = d / 't'
        r = subprocess.run(['cc', '-std=gnu11', '-O1', '-g', '-Wall', '-Wextra', '-Werror', '-fsanitize=address,undefined', '-fno-sanitize-recover=all',
                            '-I', str(d), '-I', str(ROOT / 'dm/third_party/vulkan-headers/include'),
                            str(d / 't.c'), str(d / 'vka_crumb.c'), '-lpthread', '-o', str(cls.exe)], capture_output=True, text=True)
        assert r.returncode == 0, r.stderr

    @classmethod
    def tearDownClass(cls):
        cls.td.cleanup()

    def run_t(self, mode, value):
        env = {'PATH': '/usr/bin:/bin', 'ASAN_OPTIONS': 'detect_leaks=0:handle_segv=0'}
        if value is not None:
            env['DM_VK_BREADCRUMB'] = value
        return subprocess.run([str(self.exe), mode], capture_output=True, text=True, env=env)

    def test_off_unless_exactly_1(self):
        for value in (None, '0', 'true', ''):
            r = self.run_t('off', value)
            self.assertEqual(r.returncode, 0, f'{value!r}: {r.stderr}')
            self.assertEqual(r.stderr, '', f'{value!r}: off must print nothing (no log line, no dump)')

    def test_on_forwards_and_dumps(self):
        r = self.run_t('on', '1')
        self.assertEqual(r.returncode, 0, r.stderr)
        log = r.stderr
        self.assertEqual(log.count('Vulkan API breadcrumbs enabled (DM_VK_BREADCRUMB=1)'), 1, 'one log line, the second init is a no-op')
        during, after = log.split('--- after\n')
        after, threads = after.split('--- threads\n')
        # Dump taken inside the graphics-pipeline call: that call is in flight, as ENTER, with its arguments (n=2, stageCount=2; no layout, so no h0)
        self.assertRegex(during, r'INFLIGHT seq=\d+ tid=\d+ ENTER vkCreateGraphicsPipelines p=2,2\n')
        self.assertIn('recent cross-thread Vulkan calls (newest first):', during)
        self.assertIn('(none: no unmatched ENTER on tracked threads)', after)
        recent = [x for x in after.splitlines() if x.startswith('[dm] [vk-crumb]   seq=')]
        self.assertEqual(len(recent), 24, 'the newest 24 records')
        self.assertIn('EXIT  vkCreateGraphicsPipelines res=1000297000', recent[0], 'newest first, with the result (VK_PIPELINE_COMPILE_REQUIRED)')
        self.assertIn('ENTER vkCreateGraphicsPipelines', recent[1])
        self.assertTrue(any('EXIT  vkCreateShaderModule res=-13' in x for x in recent), 'a negative VkResult prints signed')
        seqs = [int(x.split('seq=')[1].split()[0]) for x in recent]
        self.assertEqual(seqs, sorted(seqs, reverse=True), 'newest first')
        trecent = [x for x in threads.splitlines() if x.startswith('[dm] [vk-crumb]   seq=')]
        self.assertEqual(len(trecent), 24)
        self.assertTrue(all('vkCmdDispatch' in x for x in trecent), 'eight threads of dispatches: every record intact')

    def test_dump_from_sigsegv_handler(self):
        r = self.run_t('segv', '1')
        self.assertEqual(r.returncode, 42, r.stderr)
        # vkCreateComputePipelines … vkCmdDispatch returned; vkQueueSubmit raised SIGSEGV inside the driver call
        self.assertRegex(r.stderr, r'INFLIGHT seq=\d+ tid=\d+ ENTER vkQueueSubmit h0=0x6 h1=0x7 p=1,1\n')
        recent = [x for x in r.stderr.splitlines() if x.startswith('[dm] [vk-crumb]   seq=')]
        self.assertIn('ENTER vkQueueSubmit', recent[0])
        self.assertIn('EXIT  vkCmdDispatch', recent[1])


if __name__ == '__main__':
    unittest.main()
