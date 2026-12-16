"""Valkryie Native's regression checks: what this project changed on top of its MaliPeanutGPT base (ADR 0003) and must keep.

Run from the repository root:  python3 -m unittest discover -s tests/valkryie -v   (or scripts/valkryie_checks.sh, which also builds and runs the native
input test). Standard library only; the git checks need the full history (the MaliPeanutGPT commit 8f398251 is a parent of e0d6455d) and are skipped
in a shallow clone.

What they guard:
- Boundaries: MaliPeanutGPT's graphics (dm/gfx) are byte-for-byte its own, and every other file that differs from it is listed in
  docs/integration/local_changes.tsv with its origin and reason.
- Identity: application ID dev.valkryie.android, label "Valkryie Native", build name "Valkryie-Native-<VERSION>", the VERSION file.
- Branding: launcher and in-app icons are Valkryie's, MaliPeanutGPT's pictures are gone, the app's colours are the logo's blues.
- On-screen controller (from Peanuts Native 0.2.2.1): the pages are declared, and the touch calls go from Java through JNI to the host.
- Stats overlay: the 0.2.2.1 Hud keeps MaliPeanutGPT's power and Mali rows, and MaliPeanutGPT's Overlay feeds them.
- Valhall Native's removed graphics components stay removed.
"""
import re
import subprocess
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
PN = ROOT / 'peanuts-native'
APP = PN / 'android/app'
MAIN = APP / 'src/main'
JAVA = MAIN / 'java'
RES_P = APP / 'src/peanuts/res'
MPG_BASE = '8f398251'   # MaliPeanutGPT, the base (docs/decisions/0003-malipeanutgpt-base.md)


def read(p):
    return Path(p).read_text(encoding='utf-8')


def git(*a):
    return subprocess.run(['git', '-C', str(ROOT)] + list(a), capture_output=True, text=True)


def have_base():
    return git('cat-file', '-e', MPG_BASE + '^{commit}').returncode == 0


@unittest.skipUnless(have_base(), 'needs the full history (MaliPeanutGPT ' + MPG_BASE + ')')
class Boundaries(unittest.TestCase):
    def changed(self):
        r = git('diff', '--name-status', MPG_BASE + '^{tree}', 'HEAD:peanuts-native')
        self.assertEqual(r.returncode, 0, r.stderr)
        return {l.split('\t', 1)[1]: l.split('\t', 1)[0] for l in r.stdout.splitlines() if l}

    def test_graphics_are_maliPeanutGPTs(self):
        """dm/gfx (the NVN → Vulkan replay, the Mali paths) is MaliPeanutGPT's tree as committed: the user's FC 27 result depends on it"""
        base = git('rev-parse', MPG_BASE + ':dm/gfx').stdout.strip()
        head = git('rev-parse', 'HEAD:peanuts-native/dm/gfx').stdout.strip()
        self.assertTrue(base)
        self.assertEqual(head, base, 'peanuts-native/dm/gfx differs from MaliPeanutGPT ' + MPG_BASE + ': a graphics change needs a decision (ADR) first')

    def test_every_local_change_is_listed(self):
        """Committed files that differ from MaliPeanutGPT, each in docs/integration/local_changes.tsv with the same status (uncommitted work is not seen)"""
        rows = [l.split('\t') for l in read(ROOT / 'docs/integration/local_changes.tsv').splitlines() if l and not l.startswith('#')][1:]
        listed = {r[0]: r[1] for r in rows}
        for r in rows:
            self.assertEqual(len(r), 5, r)
            self.assertIn(r[2], ('valkryie', 'peanuts-0.2.2.1', 'valkryie+peanuts-0.2.2.1'), r)
            self.assertTrue(r[4].strip(), r)
        self.assertEqual(self.changed(), listed, 'update docs/integration/local_changes.tsv (path, status, origin, area, reason)')


class Identity(unittest.TestCase):
    def test_application_id_and_label(self):
        g = read(APP / 'build.gradle')
        self.assertIn('"dev.valkryie.android.$nxAppId" : \'dev.valkryie.android\'', g)
        self.assertIn("getOrElse('Valkryie Native')", g)

    def test_version(self):
        v = read(ROOT / 'VERSION').strip()
        self.assertRegex(v, r'^\d+\.\d+\.\d+$', 'VERSION is X.Y.Z (docs/VERSIONING.md)')
        g = read(APP / 'build.gradle')
        self.assertIn("file('../../../VERSION')", g)
        self.assertIn('"Valkryie-Native-${peanutsVersion}"', g)
        self.assertIn('def peanutsVersion = nxVersion', g)

    def test_tools_know_the_package(self):
        self.assertIn(r'dev\.valkryie\.android', read(PN / 'dm/tools/log_digest.py'))


class Branding(unittest.TestCase):
    def test_launcher_icon(self):
        self.assertIn('@drawable/ic_valkryie_launcher_foreground', read(RES_P / 'drawable/ic_launcher_foreground.xml'))
        self.assertIn('@drawable/ic_valkryie_launcher_mono', read(RES_P / 'drawable/ic_launcher_monochrome.xml'))
        self.assertIn('#FFFFFFFF', read(RES_P / 'values/mali_branding.xml'))
        for n in ('ic_valkryie_launcher_foreground', 'ic_valkryie_launcher_mono', 'ic_valkryie_inapp'):
            self.assertTrue((RES_P / 'drawable-nodpi' / (n + '.png')).is_file(), n)
        self.assertTrue((ROOT / 'docs/branding/valkryie-logo.png').is_file())

    def test_no_maliPeanutGPT_pictures(self):
        left = sorted(p.name for p in (APP / 'src').rglob('*') if re.search(r'mali_launcher|malipeanutgpt', p.name, re.I))
        self.assertEqual(left, [])

    def test_in_app_names(self):
        for f in (JAVA / 'dev/nxnative/android/Ui.java', JAVA / 'dev/peanuts/ui/PUi.java'):
            self.assertIn('R.drawable.ic_valkryie_inapp', read(f), f.name)
        self.assertIn('new android.text.SpannableStringBuilder("Valkryie Native")', read(JAVA / 'dev/nxnative/android/ValkryieHome.java'))   # Home's hero
        self.assertIn('new android.text.SpannableStringBuilder("Valkryie Native")', read(JAVA / 'dev/nxnative/android/ValkryieDashboard.java'))
        about = read(JAVA / 'dev/peanuts/ui/AboutPage.java')
        self.assertIn('"Valkryie Native"', about)
        self.assertIn('built on MaliPeanutGPT', about)   # the base stays credited
        data = read(JAVA / 'dev/peanuts/ui/AboutData.java')
        self.assertIn('HaziqDanish211/Valkryie-Native', data)
        self.assertIn('{"MaliPeanutGPT", "Lydang"', data)

    def test_blue_theme(self):
        """The mockup's navy and the logo's blues, day and night, in Banana's colours and their Classic copies (peanuts/tests/test_themes.py checks contrast and that the copies match)"""
        for q, bg, btn in (('values', '#FF061537', '#FF1766FC'), ('values-night', '#FF061537', '#FF1766FC')):   # the main-UI mockup's navy, day and night
            c = read(MAIN / 'res' / q / 'colors.xml')
            self.assertIn('<color name="bn_bg">%s</color>' % bg, c, q)
            self.assertIn('<color name="bn_banana">%s</color>' % btn, c, q)
        bg = read(JAVA / 'dev/nxnative/android/BananaBackgroundView.java')
        self.assertIn('PorterDuffColorFilter', bg)
        self.assertIn('if (valkryie()) { drawValkryie(canvas); return; }', bg)   # Classic draws the mockup's ground
        self.assertIn('return !valkryie() && wanted', bg)   # and it is still: no frames between taps
        self.assertIn('MODE_NIGHT_YES', read(JAVA / 'dev/nxnative/android/MainActivity.java'))


class TouchController(unittest.TestCase):
    def test_pages_declared(self):
        m = read(MAIN / 'AndroidManifest.xml')
        for a in ('.TouchPage', '.TouchColors', '.TouchSkins', '.TouchEditor'):
            self.assertIn('android:name="%s"' % a, m)
        self.assertIn('TouchPage.open(this)', read(JAVA / 'dev/nxnative/android/MainActivity.java'))

    def test_touch_reaches_the_host(self):
        """Java → libnxlaunch (weak) and libnxhost (RegisterNatives) → input_android.c → input_map.c"""
        n = read(JAVA / 'dev/nxnative/android/Native.java')
        self.assertIn('static native void touch2(int action, int pointer, float x, float y, float size);', n)
        self.assertIn('static native void touchTune(int pair, int diagonal, boolean dpadSlide, int method, int contact);', n)
        launch = read(MAIN / 'cpp/nxlaunch.c')
        for s in ('#pragma weak nxhost_input_touch2', '#pragma weak nxhost_touch_tune', 'Java_dev_nxnative_android_Native_touch2', 'Java_dev_nxnative_android_Native_touchTune'):
            self.assertIn(s, launch)
        jni = read(PN / 'dm/host/android/jni_android.c')
        self.assertIn('{"touch2", "(IIFFF)V", (void *)j_touch2}', jni)
        self.assertIn('{"touchTune", "(IIZII)V", (void *)j_touch_tune}', jni)
        h = read(PN / 'dm/host/android/input_android.h')
        self.assertIn('NXHOST_API void nxhost_input_touch2(', h)
        self.assertIn('NXHOST_API void nxhost_touch_tune(', h)
        c = read(PN / 'dm/host/android/input_android.c')
        self.assertIn('nxin_touch_event2(&g_touch, action, id, x, y, size)', c)
        self.assertIn('nxin_touch_tune(&g_touch,', c)
        self.assertIn('on-screen controls feel', c)   # logged with the first touch: the evidence the feel reached the host
        self.assertIn('nxhost_*;', read(PN / 'android/host/libnxhost.map'))
        self.assertIn('Native.touchTune(', read(JAVA / 'dev/nxnative/android/TouchControls.java'))


class Overlay(unittest.TestCase):
    def test_maliPeanutGPT_rows_survive(self):
        hud = read(JAVA / 'dev/peanuts/overlay/Hud.java')
        self.assertIn('public static void powerInfo(dev.nxnative.android.PowerMonitor.Snapshot s, float scale, String affinity, String backend)', hud)
        for row in ('"Average"', '"Energy"', '"Mali"'):
            self.assertIn(row, hud)
        self.assertIn('Hud.powerInfo(pwr, resScale, cpuAffinity, maliBackend)', read(JAVA / 'dev/nxnative/android/Overlay.java'))
        self.assertTrue((JAVA / 'dev/nxnative/android/PowerMonitor.java').is_file())


class ValhallRemoved(unittest.TestCase):
    def test_removed_components_stay_removed(self):
        """ADR 0003: Valhall Native's AHB alias and BC decode are not part of this tree"""
        gfx = PN / 'dm/gfx/vk_android'
        self.assertFalse((gfx / 'vka_bc_decode.cpp').exists())
        hits = [p.name for p in gfx.glob('*') if p.is_file() and 'DM_VK_MALI_AHB_ALIAS' in p.read_text(encoding='utf-8', errors='replace')]
        self.assertEqual(hits, [])


def javac():
    import os, shutil
    for d in ([os.environ['JAVA_HOME'] + '/bin'] if os.environ.get('JAVA_HOME') else []) + [None]:
        j = shutil.which('javac', path=d) if d else shutil.which('javac')
        if j:
            return j
    return None


STATUS_TEST = r'''
package dev.nxnative.android;
import java.util.*;
public class StatusCheck {
    static int bad;
    static void eq(Object want, Object got, String what) { if (!want.equals(got)) { bad++; System.out.println("FAIL " + what + ": want " + want + ", got " + got); } }
    static ValkryieStatus s(boolean keys, Map<String, String> gpu, String gl, long free, String custom) { return new ValkryieStatus(keys, gpu, gl, free, "Android 17 (SDK 37)", custom); }
    public static void main(String[] a) {
        Map<String, String> none = new HashMap<>(), gles = new HashMap<>(Map.of("gpu.vendor", "0x13b5"));
        Map<String, String> mali = new HashMap<>(Map.of("gpu.name", "Mali-G57 MC2", "vk.api", "1.3.247", "driver.info", "v1.r56p0-01eac0"));
        long gb = 1L << 30;
        eq(ValkryieStatus.State.NEEDS_KEYS, s(false, mali, null, 50 * gb, null).state(), "no keys wins over everything");
        eq(ValkryieStatus.State.NOT_CHECKED, s(true, none, null, 50 * gb, null).state(), "keys, no check");
        eq(ValkryieStatus.State.NOT_CHECKED, s(true, gles, "Mali-G57 MC2", 50 * gb, null).state(), "GLES stand-ins are not a check");
        eq(ValkryieStatus.State.LOW_SPACE, s(true, mali, null, 3 * gb, null).state(), "low space");
        eq(ValkryieStatus.State.READY, s(true, mali, null, 4 * gb, null).state(), "exactly LOW_SPACE is enough");
        eq(ValkryieStatus.State.READY, s(true, mali, null, -1, null).state(), "unknown space does not block");
        eq("Ready to play", s(true, mali, null, 20 * gb, null).title(), "title");
        eq("Keys found, GPU checked, 20.0 GB free.", s(true, mali, null, 20 * gb, null).line(), "ready line");
        eq("Mali-G57 MC2", s(true, mali, "other", 20 * gb, null).gpuValue(), "checked name first");
        eq("Mali-G57 MC2", s(true, none, " Mali-G57 MC2 ", 20 * gb, null).gpuValue(), "GLES name before a check");
        eq("Not known yet", s(true, none, null, 20 * gb, null).gpuValue(), "no name");
        eq("System, v1.r56p0-01eac0", s(true, mali, null, 20 * gb, null).driverValue(), "driver info");
        eq("System, not checked yet", s(true, none, null, 20 * gb, null).driverValue(), "driver unknown");
        eq("Turnip 25.0", s(true, mali, null, 20 * gb, "Turnip 25.0").driverValue(), "custom driver named");
        String all = "";
        for (boolean k : new boolean[] {false, true}) for (Map<String, String> g : List.of(none, mali)) all += s(k, g, null, 20 * gb, null).title() + s(k, g, null, 20 * gb, null).line();
        if (all.toLowerCase().contains("smooth")) { bad++; System.out.println("FAIL: the card must not claim the game runs smoothly"); }
        System.out.println(bad == 0 ? "ok" : bad + " failed");
        System.exit(bad == 0 ? 0 : 1);
    }
}
'''


@unittest.skipUnless(javac(), 'needs a JDK (javac)')
class Dashboard(unittest.TestCase):
    def test_status_decisions(self):
        """Home's dashboard (ValkryieStatus): keys, then the GPU check, then space; real values only, never a claim beyond them"""
        import tempfile, os
        with tempfile.TemporaryDirectory() as d:
            src = Path(d) / 'src/dev/nxnative/android'
            src.mkdir(parents=True)
            (src / 'StatusCheck.java').write_text(STATUS_TEST, encoding='utf-8')
            out = Path(d) / 'out'
            c = subprocess.run([javac(), '-encoding', 'UTF-8', '-d', str(out), str(JAVA / 'dev/nxnative/android/ValkryieStatus.java'), str(src / 'StatusCheck.java')],
                               capture_output=True, text=True)
            self.assertEqual(c.returncode, 0, c.stderr)
            java = str(Path(javac()).with_name('java'))
            r = subprocess.run([java, '-cp', str(out), 'dev.nxnative.android.StatusCheck'], capture_output=True, text=True)
            self.assertEqual(r.returncode, 0, r.stdout + r.stderr)

    def test_on_home_and_landscape(self):
        m = read(JAVA / 'dev/nxnative/android/MainActivity.java')
        self.assertIn('ValkryieHome.build(this, content, games);', m)   # Home is the mockup's dashboard
        self.assertIn('ValkryieLibrary.build(this, content, games);', m)   # the Library page of the mockup: cover grid, filters, sort, storage
        lib = read(JAVA / 'dev/nxnative/android/ValkryieLibrary.java')
        self.assertIn('a.getCacheDir()', lib)   # Clear Cache touches the cache folder only
        self.assertNotIn('Playable', lib)   # a state is the app's own (Ready, Not built, Building, Not supported)
        self.assertIn('else if (libraryPage) { libraryPage = false; build(); }', m)   # Back: Library → Home
        self.assertIn('launch(g);', m[m.index('void playFromHome(Game g)'):])   # Home's Play is the game page's own start
        home = read(JAVA / 'dev/nxnative/android/ValkryieHome.java')
        self.assertIn('"[vk] fps: "', home)   # Performance: the last session's own frame rates, from the game's log
        for fake in ('Discord', 'Playable', 'Mesa', 'Valhall', 'Valkyrie ', '60 FPS'):   # the mockups' made-up or wrong parts stay out
            self.assertNotIn(fake, home)
        self.assertIn('private void fitOrientation()', m)   # the launcher follows Settings › Screen rotation (Landscape by default)
        self.assertEqual(m.count('fitOrientation();'), 3)
        self.assertIn('ValkryieRail.add(this, railHolder, railDest(), this::railGo);', m)   # the navigation rail on every launcher page
        self.assertIn('root.addView(railHolder', m)   # in its own column: Settings' sidebar and every page sit right of it, never under it
        self.assertIn('root.addView(frame, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));', m)
        self.assertNotIn('leftMargin = dp(ValkryieRail.widthDp(this))', m)
        for d in ('HOME', 'LIBRARY', 'SETTINGS', 'ABOUT'):
            self.assertIn('Dest.%s, "' % d, read(JAVA / 'dev/nxnative/android/ValkryieRail.java'))   # onCreate, onResume, the setting's dialog
        self.assertIn('getBoolean("rotation_auto", false)', read(JAVA / 'dev/nxnative/android/Prefs.java'))


if __name__ == '__main__':
    unittest.main()
