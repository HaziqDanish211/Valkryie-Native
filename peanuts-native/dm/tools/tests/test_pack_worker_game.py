# VALKRYIE: execute the pack worker's game detection (dm/peanuts/pack_worker/pack_worker.c game_running) against real processes.
"""The pack worker gives the fast cores back to a running game (its ":game" process). It finds that process by owner (this uid), not by package name,
so the application ID can change (dev.nxnative.android -> dev.valkryie.android) without the worker missing the game."""
from pathlib import Path
import shutil
import subprocess
import tempfile
import time
import unittest

ROOT = Path(__file__).resolve().parents[3]


@unittest.skipUnless(shutil.which('cc') and Path('/proc/self/cmdline').exists(), 'C compiler and /proc required')
class GameRunning(unittest.TestCase):
    def test_finds_this_apps_game_by_owner_whatever_its_package(self):
        source = (ROOT / 'dm/peanuts/pack_worker/pack_worker.c').read_text()
        start = source.index('static int game_running(void) {')
        func = source[start:source.index('\nstatic void *yield_watch', start)]
        harness = '#define _GNU_SOURCE\n#include <dirent.h>\n#include <stdio.h>\n#include <string.h>\n#include <sys/stat.h>\n#include <unistd.h>\n' + func + \
            '\nint main(void) { printf("%d\\n", game_running()); return 0; }\n'
        with tempfile.TemporaryDirectory(prefix='pack-worker-game-') as td:
            src, exe = Path(td) / 'g.c', Path(td) / 'g'
            src.write_text(harness)
            # -Wno-format-truncation: gcc cannot see that a /proc entry name is a short pid (upstream's own snprintf warns the same)
            r = subprocess.run(['cc', '-std=gnu11', '-Wall', '-Wextra', '-Werror', '-Wno-format-truncation', str(src), '-o', str(exe)], capture_output=True, text=True)
            self.assertEqual(r.returncode, 0, r.stderr)

            def running():
                return subprocess.run([str(exe)], capture_output=True, text=True, check=True).stdout.strip()

            self.assertEqual(running(), '0', 'no ":game" process yet (another one of this uid would make this test meaningless)')
            for name in ('dev.valkryie.android:game', 'dev.valkryie.android.valkryiebaseline:game', 'dev.nxnative.android:game'):
                # a process whose argv[0] is the Android process name, as the system names an app's ":game" process
                p = subprocess.Popen(['bash', '-c', f'exec -a {name} sleep 30'])
                try:
                    for _ in range(50):
                        if Path(f'/proc/{p.pid}/cmdline').read_bytes().split(b'\0')[0] == name.encode():
                            break
                        time.sleep(0.02)
                    self.assertEqual(running(), '1', name)
                finally:
                    p.kill(); p.wait()
                self.assertEqual(running(), '0', f'{name} gone')
            p = subprocess.Popen(['bash', '-c', 'exec -a dev.valkryie.android:pack sleep 30'])   # another process of the app is not the game
            try:
                time.sleep(0.1)
                self.assertEqual(running(), '0')
            finally:
                p.kill(); p.wait()


if __name__ == '__main__':
    unittest.main()
