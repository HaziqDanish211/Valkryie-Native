#!/usr/bin/env python3
"""Valkryie Native's community compatibility database (README Phase 7).

Checks every report in docs/compatibility/reports/ against report format 1 (docs/compatibility/REPORT_FORMAT.md), with the same rules as the app's
GameReport.java, and writes docs/compatibility/DATABASE.md from them.

  python3 scripts/compat_db.py            check, then write DATABASE.md
  python3 scripts/compat_db.py --check    check, and fail when DATABASE.md is not what the reports give (tests/valkryie runs this)
  python3 scripts/compat_db.py FILE...    check report files (for example one shared from the app) without writing anything
"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
COMPAT = ROOT / 'docs' / 'compatibility'
REPORTS = COMPAT / 'reports'
DATABASE = COMPAT / 'DATABASE.md'
ISSUES = COMPAT / 'KNOWN_ISSUES.md'

FIRST_LINE = 'Valkryie Native compatibility report'
FORMAT = '1'
STATUSES = ['Not Tested', 'Boots', 'In-Game', 'Playable', 'Graphical Issues', 'Crashes', 'Not Compatible']
EVIDENCE = ['verified', 'unreviewed', 'none']
KEYS = ['format', 'date', 'game.title', 'game.id', 'game.version', 'status', 'evidence', 'evidence.source', 'evidence.log',
        'device.model', 'device.name', 'device.soc', 'device.gpu', 'device.android',
        'runtime.app', 'runtime.host', 'driver.name', 'driver.version', 'driver.id', 'driver.custom', 'driver.path',
        'config.console_mode', 'config.frame_cap', 'config.other',
        'perf.fps', 'perf.source', 'perf.duration', 'issues', 'notes']
REQUIRED = ['format', 'date', 'game.title', 'game.id', 'status', 'evidence', 'device.model', 'device.gpu', 'device.android', 'runtime.app', 'driver.name']


def parse(text):
    """The report's keys and the problems found while reading it"""
    f, problems = {}, []
    lines = text.split('\n')
    i = 0
    while i < len(lines) and not lines[i].strip():
        i += 1
    if i >= len(lines) or lines[i].strip() != FIRST_LINE:
        problems.append(f'the first line is not "{FIRST_LINE}"')
    else:
        i += 1
    for n in range(i, len(lines)):
        line = lines[n].strip()
        if not line or line.startswith('#'):
            continue
        c = line.find(': ')
        k = line[:c].strip() if c > 0 else (line[:-1] if line.endswith(':') else None)
        if k is None:
            problems.append(f'line {n + 1} has no "key: value"')
            continue
        if k not in KEYS:
            problems.append(f'unknown key {k}')
            continue
        if k in f:
            problems.append(f'key {k} twice')
        f[k] = line[c + 2:].strip() if c > 0 else ''
    return f, problems


def issues_of(f):
    return [s.strip() for s in f.get('issues', '').split(',') if s.strip()]


def problems(f, known_issues=None):
    """Every broken rule, as GameReport.problems(); with known_issues, also an issue ID that KNOWN_ISSUES.md does not list"""
    g = lambda k: f.get(k, '')
    p = [f'missing {k}' for k in REQUIRED if not g(k)]
    if g('format') and g('format') != FORMAT:
        p.append(f'format {g("format")} is not {FORMAT}')
    if g('date') and not re.fullmatch(r'\d{4}-\d{2}-\d{2}', g('date')):
        p.append('date is not YYYY-MM-DD')
    if g('game.id') and not re.fullmatch(r'[0-9A-Fa-f]{16}', g('game.id')):
        p.append('game.id is not a 16-digit title ID')
    st, ev = g('status'), g('evidence')
    if st and st not in STATUSES:
        p.append(f'status "{st}" is not one of {STATUSES}')
    if ev and ev not in EVIDENCE:
        p.append(f'evidence "{ev}" is not one of {EVIDENCE}')
    not_tested = st == 'Not Tested'
    if not_tested and ev and ev != 'none':
        p.append('a Not Tested report has evidence: none')
    if not not_tested and ev == 'none':
        p.append('evidence: none is only for Not Tested')
    if ev == 'verified' and not g('evidence.source'):
        p.append('a verified report names its evidence.source')
    fps = bool(g('perf.fps'))
    if fps and not_tested:
        p.append('a Not Tested report has no frame rate')
    if fps and not g('perf.source'):
        p.append('perf.fps without perf.source')
    if fps and not g('perf.duration'):
        p.append('perf.fps without perf.duration')
    if not fps and (g('perf.source') or g('perf.duration')):
        p.append('perf.source or perf.duration without perf.fps')
    for i in issues_of(f):
        if not re.fullmatch(r'KI-\d+', i):
            p.append(f'issue "{i}" is not KI-<number>')
        elif known_issues is not None and i not in known_issues:
            p.append(f'issue {i} is not in KNOWN_ISSUES.md')
    return p


def reasons(f):
    out = []
    if f.get('evidence') != 'verified':
        out.append('not reviewed')
    if f.get('driver.custom', '').lower() == 'yes':
        out.append('custom driver')
    if 'staging' in f.get('driver.path', '').lower():
        out.append('Mali staging path')
    return out


def level(f):
    if f.get('status', 'Not Tested') in ('Not Tested', ''):
        return 'Untested'
    r = reasons(f)
    return 'Verified' if not r else f'Experimental ({", ".join(r)})'


def perf_line(f):
    if not f.get('perf.fps'):
        return ''
    m = f'{f["perf.fps"]} ({f.get("perf.source", "")}, {f.get("perf.duration", "")})'
    return ('Measured: ' if f.get('evidence') == 'verified' else "Not confirmed, the tester's figure: ") + m


def known_issues():
    """Each issue ID in KNOWN_ISSUES.md, with its heading's anchor as GitHub writes it"""
    if not ISSUES.is_file():
        return {}
    out = {}
    for m in re.finditer(r'^## ((KI-\d+):.*)$', ISSUES.read_text(encoding='utf-8'), re.M):
        slug = re.sub(r'[^\w\- ]', '', m.group(1).strip().lower()).replace(' ', '-')
        out[m.group(2)] = slug
    return out


def check_file(path, known):
    name = path.name
    f, p = parse(path.read_text(encoding='utf-8'))
    p += problems(f, known)
    if path.parent == REPORTS and not p:
        want = f'{f["game.id"].upper()}_{f["device.model"].replace(" ", "-")}_{f["date"]}.txt'
        if name != want:
            p.append(f'the file is named {name}, not {want}')
    return f, p


def cell(s):
    return s.replace('|', '\\|')


def database(rows, known):
    out = ['# Compatibility database', '',
           'Written by `scripts/compat_db.py` from [reports/](reports/): do not edit by hand. The format and the levels are in [REPORT_FORMAT.md](REPORT_FORMAT.md),',
           'and the issue IDs in [KNOWN_ISSUES.md](KNOWN_ISSUES.md).', '',
           '- **Verified:** a maintainer checked the evidence, and the run used no experimental part.',
           "- **Experimental:** the tester's word only, or a run on an experimental part (custom driver, Mali staging path).",
           '- A frame rate is measured only in a report with checked evidence. Every other figure is the tester\'s, not confirmed.',
           '- A game or device not listed here is **untested**.', '',
           f'Reports: {len(rows)}.', '',
           '| Game | Status | Level | Device | Driver | Settings | Frame rate | Issues | Date | Report |',
           '|---|---|---|---|---|---|---|---|---|---|']
    for path, f in sorted(rows, key=lambda r: (r[1]['game.title'].lower(), r[1]['device.model'], r[1]['date'])):
        game = f'{f["game.title"]} (`{f["game.id"].upper()}`)' + (f', {f["game.version"]}' if f.get('game.version') else '')
        device = f'{f.get("device.name") or f["device.model"]}, {f["device.gpu"]}, Android {f["device.android"]}'
        settings = ', '.join(x for x in (f.get('config.console_mode', ''), f'cap {f["config.frame_cap"]}' if f.get('config.frame_cap') else '',
                                         f.get('config.other', '')) if x) or 'not recorded'
        issues = ', '.join(f'[{i}](KNOWN_ISSUES.md#{known[i]})' for i in issues_of(f)) or 'none listed'
        out.append('| ' + ' | '.join(cell(x) for x in (game, f['status'], level(f), device, f['driver.name'], settings, perf_line(f) or 'not measured', issues,
                                                        f['date'], f'[{path.name}](reports/{path.name})')) + ' |')
    return '\n'.join(out) + '\n'


def main(argv):
    known = known_issues()
    files = [Path(a) for a in argv if not a.startswith('--')]
    if files:
        bad = 0
        for path in files:
            f, p = check_file(path, known)
            print(f'{path}: ' + ('ok, ' + level(f) if not p else 'NOT OK'))
            for x in p:
                print(f'  - {x}')
            bad += bool(p)
        return 1 if bad else 0
    rows, bad = [], 0
    for path in sorted(REPORTS.glob('*.txt')):
        f, p = check_file(path, known)
        if p:
            bad += 1
            print(f'{path.relative_to(ROOT)}: NOT OK')
            for x in p:
                print(f'  - {x}')
        else:
            rows.append((path, f))
    if bad:
        return 1
    text = database(rows, known)
    if '--check' in argv:
        if not DATABASE.is_file() or DATABASE.read_text(encoding='utf-8') != text:
            print('docs/compatibility/DATABASE.md is not what the reports give: run python3 scripts/compat_db.py')
            return 1
        print(f'ok: {len(rows)} report(s)')
        return 0
    DATABASE.write_text(text, encoding='utf-8')
    print(f'wrote docs/compatibility/DATABASE.md: {len(rows)} report(s)')
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
