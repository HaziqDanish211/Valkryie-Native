#!/usr/bin/env python3
"""Valkryie Native's license check (README Phase 8).

- Every directory of peanuts-native/third_party/ has a license file, or is listed in IN_FILE with the file
  whose header carries its notice.
- docs/licenses/IN_FILE_NOTICES.txt holds those in-file notices word for word (the APK carries it: assets/notices/).
- NOTICE names the MaliPeanutGPT commit docs/VERSIONING.md pins, and every notice the APK must carry exists.

  python3 scripts/check_licenses.py           check, then write docs/licenses/IN_FILE_NOTICES.txt
  python3 scripts/check_licenses.py --check   check, and fail when IN_FILE_NOTICES.txt is not current (tests/valkryie runs this)
"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PN = ROOT / 'peanuts-native'
THIRD_PARTY = [PN / 'third_party']
OUT = ROOT / 'docs/licenses/IN_FILE_NOTICES.txt'
LICENSE_NAMES = re.compile(r'^(LICEN[CS]E.*|COPYING.*|OFL\.txt|PATENTS)$', re.I)

# Directories whose notice is in a file's own header: the directory, the file, and how the notice is cut out of it
IN_FILE = {
    'ankerl': ('unordered_dense.h', 'head'),
    'astc': ('video_core/textures/astc.cpp', 'head'),
    'bc_decoder': ('bc_decoder.h', 'head'),
    'nlohmann': ('json.hpp', 'head'),
    'stb': ('stb_image.h', 'stb'),
}

# What every APK carries in assets/notices/ besides the third-party license files (paths from the repository root)
BUNDLED = ['LICENSE', 'NOTICE', 'peanuts-native/LICENSE', 'peanuts-native/app/NOTICE.md', 'peanuts-native/third_party/README.md',
           'peanuts-native/engine/gfx/vk_android/lsfg/LICENSE.md', 'peanuts-native/engine/gfx/vk_android/lsfg/COPYING', 'docs/licenses/IN_FILE_NOTICES.txt']


def head_notice(text):
    """The leading comment block (// or /* */), up to the first line of code"""
    out = []
    in_block = False
    for line in text.splitlines():
        s = line.strip()
        if in_block:
            out.append(line)
            if '*/' in s:
                in_block = False
            continue
        if s.startswith('//'):
            out.append(line)
        elif s.startswith('/*'):
            out.append(line)
            in_block = '*/' not in s
        elif not s and out:
            out.append(line)
        elif not s:
            continue
        else:
            break
    return '\n'.join(out).strip()


def stb_notice(text):
    """stb's license block at the end of the file"""
    i = text.rfind('This software is available under 2 licenses')
    if i < 0:
        return ''
    j = text.find('*/', i)
    return text[text.rfind('\n', 0, i) + 1:j if j > 0 else len(text)].strip()


def in_file_notices():
    parts = ['In-file license notices of the third-party code that has no license file of its own.',
             'Written by scripts/check_licenses.py from the files named below: do not edit by hand.', '']
    problems = []
    for name, (rel, how) in sorted(IN_FILE.items()):
        d = PN / 'third_party' / name
        f = d / rel
        if not f.is_file():
            problems.append(f'{f.relative_to(ROOT)}: missing')
            continue
        text = f.read_text(encoding='utf-8', errors='replace')
        notice = stb_notice(text) if how == 'stb' else head_notice(text)
        if not re.search(r'licen[cs]e|SPDX|copyright', notice, re.I):
            problems.append(f'{f.relative_to(ROOT)}: no license words in its notice')
        parts += ['=' * 79, f'{f.relative_to(ROOT)}', '=' * 79, notice, '']
    return '\n'.join(parts) + '\n', problems


def check():
    problems = []
    for root in THIRD_PARTY:
        for d in sorted(p for p in root.iterdir() if p.is_dir()):
            has = any(LICENSE_NAMES.match(f.name) for f in d.iterdir() if f.is_file())
            if d.name == 'rust-vendor':   # one crate a folder, each with its own license files
                problems += [f'{c.relative_to(ROOT)}: no license file' for c in sorted(d.iterdir()) if c.is_dir() and not any(re.match(r'(licen[cs]e|copying|unlicense)', f.name, re.I) for f in c.iterdir())]
                continue
            if not has and d.name not in IN_FILE:
                problems.append(f'{d.relative_to(ROOT)}: no license file, and not in IN_FILE')
    for rel in BUNDLED:
        if rel != 'docs/licenses/IN_FILE_NOTICES.txt' and not (ROOT / rel).is_file():
            problems.append(f'{rel}: missing (the APK carries it)')
    m = re.search(r'\| `([0-9a-f]{8})` \(tag `?community-preview', (ROOT / 'docs/VERSIONING.md').read_text(encoding='utf-8'))
    pin = m.group(1) if m else None
    if pin is None:
        problems.append('docs/VERSIONING.md: no pinned MaliPeanutGPT commit found')
        return problems
    if pin not in (ROOT / 'NOTICE').read_text(encoding='utf-8'):
        problems.append(f'NOTICE does not name the pinned MaliPeanutGPT commit {pin} (docs/VERSIONING.md)')
    return problems


def main(argv):
    text, problems = in_file_notices()
    problems += check()
    for p in problems:
        print('NOT OK:', p)
    if problems:
        return 1
    if '--check' in argv:
        if not OUT.is_file() or OUT.read_text(encoding='utf-8') != text:
            print('docs/licenses/IN_FILE_NOTICES.txt is not current: run python3 scripts/check_licenses.py')
            return 1
        print('ok: licenses')
        return 0
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text(text, encoding='utf-8')
    print(f'ok: licenses; wrote {OUT.relative_to(ROOT)}')
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
