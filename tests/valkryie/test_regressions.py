"""Valkryie Native's regression checks: what this project changed on top of its MaliPeanutGPT base (ADR 0003) and must keep.

Run from the repository root:  python3 -m unittest discover -s tests/valkryie -v   (or scripts/valkryie_checks.sh, which also builds and runs the native
input test). Standard library only; the git checks need the full history (the MaliPeanutGPT commit 5fda9d8b is a parent of 079b1e6e) and are skipped
in a shallow clone.

What they guard:
- Boundaries: MaliPeanutGPT's graphics (dm/gfx) are byte-for-byte its own, and every other file that differs from it is listed in
  docs/integration/local_changes.tsv with its origin and reason.
- Identity: application ID dev.valkryie.android, label "Valkryie Native", build name "Valkryie-Native-<VERSION>", the VERSION file.
- Branding: launcher and in-app icons are Valkryie's, MaliPeanutGPT's pictures are gone, the app's colours are the logo's blues.
- On-screen controller (from Peanuts Native 0.2.2.1): the pages are declared, and the touch calls go from Java through JNI to the host.
- Stats overlay: the 0.2.2.1 Hud keeps MaliPeanutGPT's power and Mali rows, and MaliPeanutGPT's Overlay feeds them.
- Monitoring (Phase 6): the overlay's heat row from Android's thermal status and the CPU clock now where the phone hides the cap; the app's code never writes a
  /sys or /proc node (no tuning without a verified interface: docs/PHASE6_PERFORMANCE_AUDIT.md).
- Experimental labels and the release build (Phase 8).
- Diagnostics (Phase 8): Export diagnostics, its zip and its wiring.
- Licenses (Phase 8): the license check, and the notices the APK carries.
- Compatibility database (Phase 7): every report in docs/compatibility/reports/ keeps format 1, DATABASE.md is current, and the app and the script share the rules.
- Mali Compatibility Center: its page, Home's GPU button and the Help row; the system driver read through an instance only; detected kept apart from tested.
- Valhall Native's removed graphics components stay removed.
"""
import re
import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
PN = ROOT / 'peanuts-native'
APP = PN / 'android/app'
MAIN = APP / 'src/main'
JAVA = MAIN / 'java'
RES_P = APP / 'src/peanuts/res'
MPG_BASE = '5fda9d8b'   # MaliPeanutGPT Community Preview 3.1, the base since 079b1e6e; first 8f398251 (docs/decisions/0003-malipeanutgpt-base.md)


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
        self.assertIn('"Valkryie Native"', read(JAVA / 'dev/nxnative/android/MainActivity.java'))
        about = read(JAVA / 'dev/peanuts/ui/AboutPage.java')
        self.assertIn('"Valkryie Native"', about)
        self.assertIn('built on MaliPeanutGPT', about)   # the base stays credited
        data = read(JAVA / 'dev/peanuts/ui/AboutData.java')
        self.assertIn('HaziqDanish211/Valkryie-Native', data)
        self.assertIn('{"MaliPeanutGPT", "Lydang"', data)

    def test_no_peanuts_name_for_this_app(self):
        """Phase 3 rebrand: setup, update, logs and About name this app Valkryie Native; About's tile is the Valkryie logo, not the cracked peanut"""
        for f, s in (('dev/peanuts/ui/SetupPage.java', '"Setting up Valkryie Native"'), ('dev/peanuts/ui/UpdatePage.java', '"Valkryie Native " + BuildConfig.VERSION_NAME'),
                     ('dev/peanuts/update/Problem.java', '"This is not Valkryie Native"'), ('dev/peanuts/build/BuildLogShare.java', '"Valkryie Native build log of "'),
                     ('dev/peanuts/ui/BottomPanel.java', 'AboutPage.logo(c)'), ('dev/peanuts/ui/AboutPage.java', 'R.drawable.ic_valkryie_inapp')):
            self.assertIn(s, read(JAVA / f), f)
        for f in ('dev/peanuts/ui/AboutPage.java', 'dev/peanuts/ui/BottomPanel.java', 'dev/peanuts/ui/SetupPage.java', 'dev/peanuts/ui/UpdatePage.java', 'dev/nxnative/android/Updater.java'):
            code = re.sub(r'(?m)(^\s*(/\*\*|\*|//).*$|\s//\s.*$)', '', read(JAVA / f))   # the code without its comments
            self.assertNotIn('new CrackedPeanut(', code, f)
            self.assertNotIn('"Peanuts cracked', code, f)
            names = [m for m in re.findall(r'"[^"]*Peanuts Native[^"]*"', code) if 'fork of Peanuts Native' not in m]   # the credit line stays
            self.assertEqual(names, [], f)

    def test_mali_notice_can_be_hidden(self):
        """The Experimental Mali Support notice has a working "Don't show this again", per GPU, driver and missing items (it stopped every start)"""
        g = read(JAVA / 'dev/nxnative/android/GameActivity.java')
        self.assertIn('Prefs.gameKey("mali_notice_seen", id)', g)
        self.assertIn('String maliSeen = warnKey(f, fails);', g)
        self.assertIn('if (again != null && again.isChecked() && seenKey != null) Prefs.of(this).edit().putString(seenKey, seenValue).apply();', g)

    def test_blue_theme(self):
        """The logo's blues, day and night, in Banana's colours and their Classic copies (peanuts/tests/test_themes.py checks contrast and that the copies match)"""
        for q, bg, btn in (('values', '#FFEAF2FF', '#FF4FA8FF'), ('values-night', '#FF0A1220', '#FF4FA8FF')):
            c = read(MAIN / 'res' / q / 'colors.xml')
            self.assertIn('<color name="bn_bg">%s</color>' % bg, c, q)
            self.assertIn('<color name="bn_banana">%s</color>' % btn, c, q)
        self.assertIn('PorterDuffColorFilter', read(JAVA / 'dev/nxnative/android/BananaBackgroundView.java'))


class Performance(unittest.TestCase):
    def test_busy_game_threads_join_adpf(self):
        """Busy game threads join the graphics' ADPF session (documented APerformanceHint only), capped so the graphics threads keep their places, with a switch to turn it off"""
        src = read(PN / 'dm/host/hle_thread.c')
        self.assertIn('__attribute__((weak)) void vka_perf_thread(int nice);', src)
        self.assertIn('if (dc * 10 < dw * 3) return;', src)
        self.assertIn('if (atomic_fetch_add(&joined, 1) >= 6) return;', src)
        self.assertIn('getenv("DM_ADPF_GUEST")', src)
        self.assertIn('    guest_adpf(t);   // VALKRYIE\n}', src)
        for bad in ('scaling_governor', 'scaling_min_freq', '/sys/devices/system/cpu', 'thermal'):
            self.assertNotIn(bad, src[src.index('__attribute__((weak)) void vka_perf_thread'):src.index('// VALKRYIE end')])


    def test_fc27_handheld_on_phones(self):
        """FC 27 starts Handheld on a phone of 12 GB or less (twice the frame rate on the SM-A076B); the player can still pick Docked"""
        src = read(JAVA / 'dev/nxnative/android/ScreenMode.java')
        self.assertIn('PREFER_HANDHELD_LOW_RAM = Set.of("0100F7E00C70E000", "0100C49025D3E000");', src)
        self.assertIsNone(re.search(r'HANDHELD\s*=.*0100C49025D3E000', src.replace('PREFER_HANDHELD_LOW_RAM', '')), 'not a fixed mode')


class Compatibility(unittest.TestCase):
    def test_mali_staging_is_a_warning(self):
        """Readiness follows the replay's rule: on Arm's driver (9) or PanVK (20) without the alias, missing placed maps are a warning (the staging path draws), elsewhere a failure"""
        r = read(JAVA / 'dev/nxnative/android/Readiness.java')
        self.assertIn('return ("9".equals(id) || "20".equals(id)) && !"1".equals(facts.get("memory.fdAlias"));', r)
        self.assertIn('out.add(new Check(r.title, Status.WARNING, "Not usable on this driver; this build draws through Mali shadow/staging buffers instead.', r)
        self.assertIn('failed.add("title " + r.title);   // one row', r)   # the extension's and the feature's rows share the title: one warning, as one failure
        gfx = read(PN / 'dm/gfx/vk_android/vka_dev.c')   # the rule it mirrors, unchanged
        self.assertIn('V.mali_staging = (!V.placed && !V.fd_alias && (pdr0.driverID == VK_DRIVER_ID_ARM_PROPRIETARY || pdr0.driverID == VK_DRIVER_ID_MESA_PANVK));', gfx)
        g = read(JAVA / 'dev/nxnative/android/GameActivity.java')
        self.assertIn('if (maliPath && Readiness.malistaging(f) && !dev.peanuts.build.ShaderCapture.active(this)) {', g)
        self.assertIn('readinessDialog("Experimental Mali Support", MALI_BODY, details(fails, warns, gpu), report, "Continue", false, Prefs.gameKey("mali_notice_seen", id), maliSeen);', g)


class Library(unittest.TestCase):
    def test_favourites(self):
        """Phase 5: favourites are stored, set on the game page, and put first in Home's every sort"""
        prefs = read(JAVA / 'dev/peanuts/PeanutsPrefs.java')
        self.assertIn('of(c).getStringSet("favourites", java.util.Collections.emptySet())', prefs)
        sort = read(JAVA / 'dev/peanuts/ui/LibrarySort.java')
        self.assertIn('return Comparator.<T>comparingInt(x -> favourite.test(x) ? 0 : 1).thenComparing(order);', sort)
        lib = read(JAVA / 'dev/peanuts/ui/Library.java')
        self.assertIn('order = LibrarySort.favouritesFirst(order, r -> favs.contains(r.id().toUpperCase(java.util.Locale.ROOT)));', lib)
        self.assertIn('k.state = PUi.joined("★ Favourite", k.state);', lib)
        page = read(JAVA / 'dev/peanuts/ui/GamePage.java')
        self.assertEqual(page.count('PUi.add(col, favouriteButton(a, f), 6, PUi.wrap());') + page.count('PUi.add(side, favouriteButton(a, f), 6, PUi.wrap());'), 2)   # phone and wide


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


class Monitoring(unittest.TestCase):
    OVL = JAVA / 'dev/peanuts/overlay'

    def test_heat_row_from_android_thermal_status(self):
        """Phase 6: where no thermal zone reads (the SM-A076B), the table and the pill show Android's thermal status as a word; the cap's row falls back to the clock now"""
        hud = read(self.OVL / 'Hud.java')
        self.assertIn('pm.getCurrentThermalStatus()', hud)
        self.assertIn('if (ThermalStatus.shown(th, t != SocZones.NONE, has.test("soc")))', hud)
        self.assertIn('rows.add(row(1, "Thermal", ThermalStatus.word(th), IconSpan.TEMP, ThermalStatus.level(th)));', hud)
        self.assertIn('if (ThermalStatus.shown(th, false, has.test("soc"))) { icon(d, IconSpan.TEMP, lv); put(d, ThermalStatus.word(th)', hud)
        self.assertIn('if (now != null) rows.add(row(0, "CPU now", now, -1, 0));', hud)
        for bad in ('setThermal', 'THERMAL_STATUS_OVERRIDE', 'override-status'):   # read only: nothing sets or overrides the system's state
            self.assertNotIn(bad, hud)

    @unittest.skipUnless(shutil.which('javac') and shutil.which('java'), 'no JDK')
    def test_thermal_status_jvm(self):
        test = APP / 'src/jvmtest/java/dev/peanuts/overlay/ThermalStatusJvmTest.java'
        with tempfile.TemporaryDirectory() as d:
            c = subprocess.run(['javac', '-Xlint:all', '-Werror', '-encoding', 'UTF-8', '-d', d, str(self.OVL / 'ThermalStatus.java'), str(test)], capture_output=True, text=True)
            self.assertEqual(c.returncode, 0, c.stderr)
            r = subprocess.run(['java', '-cp', d, 'dev.peanuts.overlay.ThermalStatusJvmTest'], capture_output=True, text=True)
            self.assertEqual(r.returncode, 0, r.stderr)
            self.assertEqual(r.stdout.strip(), 'ok')

    def test_no_writes_to_kernel_nodes(self):
        """Phase 6 safety rule: the app, the host and the packer only read /sys and /proc; a line that names one of them with a write mode fails"""
        trees = [MAIN / 'java', MAIN / 'cpp', APP / 'src/ondevice', PN / 'android/ondevice', PN / 'dm/host', PN / 'dm/gfx/vk_android', PN / 'dm/peanuts']
        node = re.compile(r'"/(sys|proc)/|cpufreq/|scaling_(governor|min_freq|max_freq|setspeed)|/devfreq/|thermal_zone')
        write = re.compile(r'O_WRONLY|O_RDWR|O_TRUNC|fopen\([^;]*"(w|a|r\+)|FileOutputStream|FileWriter|Files\.write|RandomAccessFile\([^;]*"rw|PrintWriter|>\s*/sys/')
        hits = []
        for t in trees:
            for f in t.rglob('*'):
                if f.suffix not in ('.c', '.h', '.cpp', '.java', '.kt', '.sh') or '/tests/' in f.as_posix():
                    continue
                for i, line in enumerate(f.read_text(encoding='utf-8', errors='replace').splitlines(), 1):
                    if node.search(line) and write.search(line):
                        hits.append(f'{f.relative_to(ROOT)}:{i}: {line.strip()[:160]}')
        self.assertEqual(hits, [])


class Experimental(unittest.TestCase):
    """README Phase 8: each feature docs/EXPERIMENTAL.md lists still says Experimental in the app"""

    def test_labels(self):
        AND = JAVA / 'dev/nxnative/android'
        want = {
            'MainActivity.java': ['"Frame generation", v -> frameGen()).badge("Experimental")', '.badge(d == null ? null : "Experimental")'],
            'GameSettings.java': ['.badge(GpuDriver.selected(a, id) == null ? null : "Experimental")', 'hid.badge("Experimental")', 'cap.badge("Experimental")'],
            'GameActivity.java': ['"Experimental Mali Support"', 'Above 60 fps is experimental'],
            'CompatReport.java': ['Mali shadow/staging buffers: experimental'],
            'Prefs.java': ['" (experimental)"', '"ASTC 4x4 (Experimental)"'],
            'CpuAffinity.java': ['"Performance (experimental)"'],
            'CheatsUi.java': ['sw.badge("Experimental")'],
            'AdvancedPage.java': ['s.badge("Experimental")'],
        }
        for f, labels in want.items():
            text = read(AND / f)
            for l in labels:
                self.assertIn(l, text, f)
        doc = read(ROOT / 'docs/EXPERIMENTAL.md')
        for feature in ('Custom GPU drivers', 'Frame generation', 'Mali shadow/staging path', 'Cheats', 'CPU modes other than Auto'):
            self.assertIn(feature, doc)

    def test_release_build(self):
        """The release names itself Valkryie Native and needs no upstream private seeds; the script checks before it builds"""
        g = read(APP / 'build.gradle')
        self.assertIn('rename { nxRelease ? "valkryie-native-${nxVersion}.apk"', g)
        self.assertIn("inputs.property('requireReleaseSeeds', !seedDir.isEmpty())", g)
        sh = read(ROOT / 'scripts/build_release.sh')
        for want in ('git status --porcelain', "import fontTools", 'check_licenses.py --check', 'compat_db.py --check', 'apksigner', 'git archive', 'SHA256SUMS'):
            self.assertIn(want, sh)


class Diagnostics(unittest.TestCase):
    """README Phase 8: Export diagnostics, one zip of the newest logs and the GPU report, paths hidden by default"""
    AND = JAVA / 'dev/nxnative/android'

    def test_wiring(self):
        prov = read(self.AND / 'LogProvider.java')
        self.assertIn('DiagnosticsBundle.NAME.matcher(n).matches()', prov)   # only the bundle's own name, beside the logs and digests
        self.assertIn('if (!"r".equals(mode)) throw new SecurityException("logs are read-only");', prov)
        page = read(self.AND / 'CompatCenterActivity.java')
        self.assertIn('.setPositiveButton("Export", (x, w) -> export(true))', page)   # hiding paths is the default
        self.assertIn('CompatCenterActivity.openExport(this)', read(self.AND / 'MainActivity.java'))
        self.assertIn('r("Export diagnostics", "share")', read(JAVA / 'dev/peanuts/ui/SettingsSections.java'))

    @unittest.skipUnless(shutil.which('javac') and shutil.which('java'), 'no JDK')
    def test_bundle_jvm(self):
        test = APP / 'src/jvmtest/java/dev/nxnative/android/DiagnosticsBundleJvmTest.java'
        with tempfile.TemporaryDirectory() as d:
            c = subprocess.run(['javac', '-Xlint:all', '-Werror', '-encoding', 'UTF-8', '-d', d, str(self.AND / 'LogExcerpt.java'), str(self.AND / 'DiagnosticsBundle.java'), str(test)],
                               capture_output=True, text=True)
            self.assertEqual(c.returncode, 0, c.stderr)
            r = subprocess.run(['java', '-cp', d, 'dev.nxnative.android.DiagnosticsBundleJvmTest'], capture_output=True, text=True)
            self.assertEqual(r.returncode, 0, r.stderr)
            self.assertEqual(r.stdout.strip(), 'ok')


class Licenses(unittest.TestCase):
    """README Phase 8: every third-party part has its license, NOTICE names the pinned base, and the APK carries the notices (offline page)"""

    def test_check_licenses(self):
        r = subprocess.run(['python3', str(ROOT / 'scripts/check_licenses.py'), '--check'], capture_output=True, text=True)
        self.assertEqual(r.returncode, 0, r.stdout + r.stderr)

    def test_apk_carries_the_notices(self):
        g = read(APP / 'build.gradle')
        i = g.index("def nxNotices = tasks.register('nxNoticeAssets', Sync)")
        task = g[i:g.index("tasks.named('preBuild') { dependsOn nxNotices }")]
        for want in ("include 'LICENSE', 'NOTICE'", "include 'IN_FILE_NOTICES.txt'", "from(repo) { include 'LICENSE'", "include 'NOTICE.md'",
                     "include 'README.md'", "include 'LICENSE.md', 'COPYING'", "'*/LICENSE*', '*/COPYING*'"):
            self.assertIn(want, task)
        self.assertIn("def top = file('../../..')", task)
        self.assertIn('LicensesActivity.open(this)', read(JAVA / 'dev/nxnative/android/MainActivity.java'))
        self.assertIn('r("Licenses and notices", "info")', read(JAVA / 'dev/peanuts/ui/SettingsSections.java'))
        self.assertIn('android:name=".LicensesActivity"', read(MAIN / 'AndroidManifest.xml'))


class CompatDatabase(unittest.TestCase):
    """README Phase 7: the report format, the database built from it, and the app's GameReport keeping the same rules"""
    AND = JAVA / 'dev/nxnative/android'

    @classmethod
    def setUpClass(cls):
        import importlib.util
        spec = importlib.util.spec_from_file_location('compat_db', ROOT / 'scripts/compat_db.py')
        cls.db = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(cls.db)

    def test_database_is_current(self):
        r = subprocess.run(['python3', str(ROOT / 'scripts/compat_db.py'), '--check'], capture_output=True, text=True)
        self.assertEqual(r.returncode, 0, r.stdout + r.stderr)

    def test_app_and_script_share_the_rules(self):
        java = read(self.AND / 'GameReport.java')
        lists = lambda name: re.findall(r'"([^"]+)"', re.search(name + r' = Collections.unmodifiableList\(Arrays.asList\((.*?)\)\);', java, re.S).group(1))
        self.assertEqual(lists('STATUSES'), self.db.STATUSES)
        self.assertEqual(lists('EVIDENCE'), self.db.EVIDENCE)
        self.assertEqual(lists('KEYS'), self.db.KEYS)
        self.assertEqual(lists('REQUIRED'), self.db.REQUIRED)
        self.assertIn('static final String FIRST_LINE = "' + self.db.FIRST_LINE + '";', java)

    def test_script_rules(self):
        """The rules bite: each broken report is caught, and a performance figure is measured only with checked evidence"""
        good = {'format': '1', 'date': '2026-12-20', 'game.title': 'A', 'game.id': '0100C49025D3E000', 'status': 'Playable', 'evidence': 'verified',
                'evidence.source': 'log', 'device.model': 'M', 'device.gpu': 'G', 'device.android': '17', 'runtime.app': '0.1', 'driver.name': 'System'}
        self.assertEqual(self.db.problems(good, {'KI-1': 'x'}), [])
        self.assertEqual(self.db.level(good), 'Verified')
        for change in ({'status': 'Perfect'}, {'evidence.source': ''}, {'evidence': 'none'}, {'status': 'Not Tested'}, {'game.id': 'FC27'},
                       {'perf.fps': '30'}, {'perf.fps': '30', 'perf.source': 's'}, {'issues': 'KI-9'}, {'issues': 'heat'}):
            self.assertNotEqual(self.db.problems({**good, **change}, {'KI-1': 'x'}), [], change)
        perf = {**good, 'perf.fps': '30', 'perf.source': 's', 'perf.duration': '1 min'}
        self.assertTrue(self.db.perf_line(perf).startswith('Measured: '))
        self.assertTrue(self.db.perf_line({**perf, 'evidence': 'unreviewed'}).startswith('Not confirmed'))
        self.assertEqual(self.db.level({**good, 'driver.path': 'Mali staging'}), 'Experimental (Mali staging path)')
        self.assertEqual(self.db.level({**good, 'status': 'Not Tested', 'evidence': 'none'}), 'Untested')

    def test_tested_devices_have_reports(self):
        """Every device the Mali Compatibility Center calls tested has a report in the database"""
        tested = re.findall(r'new Tested\("([^"]+)", "[^"]*", "[^"]*", "[^"]*", "([^"]+)"', read(self.AND / 'CompatReport.java'))
        self.assertTrue(tested)
        reports = [self.db.parse(p.read_text(encoding='utf-8'))[0] for p in (ROOT / 'docs/compatibility/reports').glob('*.txt')]
        for model, game in tested:
            self.assertTrue(any(r.get('device.model') == model and r.get('game.title') == game for r in reports), (model, game))

    def test_app_report_wiring(self):
        page = read(self.AND / 'CompatCenterActivity.java')
        self.assertIn('"Write a game report…"', page)
        self.assertIn('.put("evidence", tested ? "unreviewed" : "none")', page)   # the app never writes verified
        self.assertIn('.put("perf.source", "the tester\'s own observation")', page)
        self.assertIn('List<String> p = r.problems();', page)
        self.assertIn('LogExcerpt.excerpt(log.getName(), text)', page)
        self.assertIn('"Copy report + log"', page)
        self.assertIn('"Check a pasted report"', page)
        self.assertIn('"the game log\'s [vk] fps: lines (" + log.getName() + ")"', page)

    @unittest.skipUnless(shutil.which('javac') and shutil.which('java'), 'no JDK')
    def test_log_excerpt_jvm(self):
        """The log excerpt hides folder paths and reads the frame rate"""
        test = APP / 'src/jvmtest/java/dev/nxnative/android/LogExcerptJvmTest.java'
        with tempfile.TemporaryDirectory() as d:
            c = subprocess.run(['javac', '-Xlint:all', '-Werror', '-encoding', 'UTF-8', '-d', d, str(self.AND / 'LogExcerpt.java'), str(test)], capture_output=True, text=True)
            self.assertEqual(c.returncode, 0, c.stderr)
            r = subprocess.run(['java', '-cp', d, 'dev.nxnative.android.LogExcerptJvmTest'], capture_output=True, text=True)
            self.assertEqual(r.returncode, 0, r.stderr)
            self.assertEqual(r.stdout.strip(), 'ok')

    @unittest.skipUnless(shutil.which('javac') and shutil.which('java'), 'no JDK')
    def test_game_report_jvm(self):
        test = APP / 'src/jvmtest/java/dev/nxnative/android/GameReportJvmTest.java'
        with tempfile.TemporaryDirectory() as d:
            c = subprocess.run(['javac', '-Xlint:all', '-Werror', '-encoding', 'UTF-8', '-d', d, str(self.AND / 'GameReport.java'), str(test)], capture_output=True, text=True)
            self.assertEqual(c.returncode, 0, c.stderr)
            r = subprocess.run(['java', '-cp', d, 'dev.nxnative.android.GameReportJvmTest'], capture_output=True, text=True)
            self.assertEqual(r.returncode, 0, r.stderr)
            self.assertEqual(r.stdout.strip(), 'ok')


class CompatCenter(unittest.TestCase):
    AND = JAVA / 'dev/nxnative/android'

    def test_wiring(self):
        """The page runs in the readiness process (it loads a host and asks Vulkan), Home and Settings › Help open it, and it shares the readiness probe"""
        man = read(MAIN / 'AndroidManifest.xml')
        i = man.index('android:name=".CompatCenterActivity"')
        self.assertIn('android:process=":readiness"', man[i:i + 300])
        home = read(self.AND / 'MainActivity.java')
        self.assertIn('headerAction(this, R.drawable.ic_gpu, "GPU",', home)
        self.assertIn('"Mali Compatibility Center", v -> CompatCenterActivity.open(this))', home)
        self.assertIn('r("Mali Compatibility Center", "driver")', read(JAVA / 'dev/peanuts/ui/SettingsSections.java'))
        page = read(self.AND / 'CompatCenterActivity.java')
        for k in ('ReadinessActivity.probe(app)', 'Native.vkSystemInfo()', 'CompatReport.testedFor(Build.MODEL)', '"Tested with Valkryie Native"'):
            self.assertIn(k, page)
        self.assertIn('static synchronized boolean probe(Context app)', read(self.AND / 'ReadinessActivity.java'))

    def test_system_driver_read_only(self):
        """vkSystemInfo makes an instance and destroys it: no device, no memory, nothing set"""
        c = read(MAIN / 'cpp/nxlaunch.c')
        block = c[c.index('JNICALL Java_dev_nxnative_android_Native_vkSystemInfo'):c.index('// VALKRYIE end', c.index('Native_vkSystemInfo'))]
        self.assertIn('di(inst, NULL)', block)
        for bad in ('vkCreateDevice', 'vkAllocateMemory', 'setenv', 'DM_VK_DRIVER'):
            self.assertNotIn(bad, block)

    @unittest.skipUnless(shutil.which('javac') and shutil.which('java'), 'no JDK')
    def test_compat_report_jvm(self):
        test = APP / 'src/jvmtest/java/dev/nxnative/android/CompatReportJvmTest.java'
        with tempfile.TemporaryDirectory() as d:
            c = subprocess.run(['javac', '-Xlint:all', '-Werror', '-encoding', 'UTF-8', '-d', d, str(self.AND / 'CompatReport.java'), str(test)], capture_output=True, text=True)
            self.assertEqual(c.returncode, 0, c.stderr)
            r = subprocess.run(['java', '-cp', d, 'dev.nxnative.android.CompatReportJvmTest'], capture_output=True, text=True)
            self.assertEqual(r.returncode, 0, r.stderr)
            self.assertEqual(r.stdout.strip(), 'ok')


class ValhallRemoved(unittest.TestCase):
    def test_removed_components_stay_removed(self):
        """ADR 0003: Valhall Native's AHB alias and BC decode are not part of this tree"""
        gfx = PN / 'dm/gfx/vk_android'
        self.assertFalse((gfx / 'vka_bc_decode.cpp').exists())
        hits = [p.name for p in gfx.glob('*') if p.is_file() and 'DM_VK_MALI_AHB_ALIAS' in p.read_text(encoding='utf-8', errors='replace')]
        self.assertEqual(hits, [])


if __name__ == '__main__':
    unittest.main()
