#!/usr/bin/env python3
# SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
# SPDX-License-Identifier: Apache-2.0
"""Checks where Android calls the features of zeroone-sdk.

  hooks.py check          after an update of Android: what got lost, what never runs, what is gone
  hooks.py record         writes the present state to hooks.txt, once check looks right
  hooks.py size REV       our changes in the files of Android, compared with REV of frameworks/base
  hooks.py flags FILE...  writes flags-on.txt from the aconfig_flags.pb files of a phone or a build

Everything is read as text, nothing gets compiled. A name can be found in the wrong place now and
then, so look at the file before changing something.
"""

import collections
import os
import re
import subprocess
import sys

from flags import Flags, camel, mask

TOOLS = os.path.dirname(os.path.abspath(__file__))
SDK = os.path.dirname(TOOLS)
ROOT = os.path.dirname(SDK)
HOOKS = os.path.join(TOOLS, 'hooks.txt')
FLAGS_ON = os.path.join(TOOLS, 'flags-on.txt')

# Path in the source tree, and its name in a folder of single checkouts
REPOS = (
    ('frameworks/base', 'frameworks_base'),
    ('packages/apps/Settings', 'Settings'),
    ('packages/apps/Launcher3', 'Launcher3'),
    ('packages/apps/ZeroOneHub', 'ZeroOneHub'),
    ('packages/apps/LineageParts', 'LineageParts'),
    ('packages/apps/ThemePicker', 'ThemePicker'),
    ('packages/apps/WallpaperPicker2', 'WallpaperPicker2'),
)
TEST = re.compile(r'(^|/)(tests?|multivalentTests\w*|testing|androidTest|robolectric|robotests|'
                  r'ravenwood|benchmarks?)(/|$)|Tests?\.(java|kt)$')
PACKAGE = re.compile(r'^\s*package\s+([\w.]+)', re.M)
IMPORT = re.compile(r'^\s*import\s+(?:static\s+)?([\w.]+)', re.M)
# Names at the beginning of a line are the ones outside of other classes
JAVA_NAME = re.compile(r'^(?:(?:public|final|abstract|sealed|non-sealed|strictfp)\s+)*'
                       r'(?:class|interface|enum|record|@interface)\s+(\w+)', re.M)
KOTLIN_NAME = re.compile(
    r'^(?:@\w+(?:\([^)\n]*\))?\s+)*'
    r'(?:(?:public|internal|private|final|abstract|sealed|open|data|value|inline|enum|annotation|'
    r'fun(?=\s+interface)|suspend|operator|infix|const|expect|actual|lateinit|tailrec)\s+)*'
    r'(?P<kind>class|interface|object|fun|val|var|typealias)\s+'
    r'(?:<[^>\n]*>\s*)?(?:[\w.<>?*, ]+\.)?(?P<name>\w+)', re.M)


def git(repo, *args):
    env = dict(os.environ, GIT_NO_LAZY_FETCH='1')
    r = subprocess.run(('git',) + args, cwd=repo, env=env, capture_output=True, text=True,
                       errors='replace')
    if r.returncode:
        sys.exit(f'git {args[0]} in {repo}: {r.stderr.strip()}')
    return r.stdout


def read(path):
    try:
        with open(path, errors='replace') as f:
            return f.read()
    except (OSError, UnicodeError):
        return ''


def names(path, text):
    """What the file declares outside of other classes."""
    if path.endswith('.kt'):
        out = {(m.group('name'), m.group('kind')) for m in KOTLIN_NAME.finditer(text)}
        if any(kind in ('fun', 'val', 'var') for _, kind in out):
            out.add((os.path.basename(path)[:-3] + 'Kt', 'class'))
        return out
    if path.endswith('.java'):
        return {(name, 'class') for name in JAVA_NAME.findall(text)}
    return {(os.path.basename(path).rsplit('.', 1)[0], 'class')}


class Tree:
    def __init__(self):
        self.sdk = {}
        self.host = {}
        self.xml = {}
        self.packages = collections.defaultdict(set)
        self.flag_names = set()
        self.sources(SDK, '', self.sdk)
        self.missing = []
        for path, alone in REPOS:
            repo = next((r for r in (os.path.join(ROOT, path), os.path.join(ROOT, alone))
                         if os.path.isdir(r)), None)
            if repo:
                self.sources(repo, path + '/', self.host)
            else:
                self.missing.append(path)

    def sources(self, repo, prefix, out):
        for f in git(repo, 'ls-files', '-co', '--exclude-standard').split('\n'):
            if f.endswith(('.java', '.kt', '.aidl')):
                text = read(os.path.join(repo, f))
                m = PACKAGE.search(text)
                if not m:
                    continue
                self.packages[m.group(1)].update(n for n, _ in names(f, text))
                if not f.endswith('.aidl') and not TEST.search(f):
                    out[prefix + f] = (m.group(1), text)
            elif f.endswith('.aconfig'):
                self.flag_names.update(camel(n) for n in re.findall(
                    r'name:\s*"([a-z0-9_]+)"', read(os.path.join(repo, f))))
            elif f.endswith('.xml') and not TEST.search(f) and (
                    '/layout' in f or '/xml' in f or 'Manifest' in f or '/values/' in f):
                self.xml[prefix + f] = read(os.path.join(repo, f))

    def symbols(self):
        """package.name of all that the SDK declares, and whether it is a function."""
        out = {}
        for f, (package, text) in self.sdk.items():
            for name, kind in names(f, text):
                out[package + '.' + name] = kind == 'fun'
        return out

    def hooks(self):
        """{(file, package.name): [positions]} for each place that uses the SDK."""
        symbols = self.symbols()
        by_package = collections.defaultdict(dict)
        for full, is_fun in symbols.items():
            package, name = full.rsplit('.', 1)
            by_package[package][name] = is_fun
        full_name = re.compile(r'(?<![\w.])((?:[a-z][\w]*\.)+)([A-Z]\w*)')
        out = {}
        for f, (package, text) in self.host.items():
            known = dict(by_package.get(package, {}))
            origin = {n: package for n in known}
            for full in IMPORT.findall(text):
                parts = full.split('.')
                for k in range(len(parts), 1, -1):
                    p, n = '.'.join(parts[:k - 1]), parts[k - 1]
                    if n in by_package.get(p, {}):
                        known[n] = by_package[p][n]
                        origin[n] = p
                        break
            for p in re.findall(r'^\s*import\s+([\w.]+)\.\*', text, re.M):
                for n in by_package.get(p, {}):
                    known[n] = by_package[p][n]
                    origin[n] = p
            start = max([m.end() for m in IMPORT.finditer(text)] or [0])
            found = collections.defaultdict(list)
            if known:
                for m in re.finditer(r'(?<![\w])(\w+)\b', text[start:]):
                    n = m.group(1)
                    if n in known and (not known[n] or
                                       re.match(r'\s*[({<]', text[start + m.end():][:3])):
                        found[origin[n] + '.' + n].append(start + m.start())
            for m in full_name.finditer(text, start):
                full = m.group(1) + m.group(2)
                if full in symbols:
                    found[full].append(m.start())
            for full, places in found.items():
                out[(f, full)] = sorted(set(places))
        return out, symbols

    def gone(self):
        """Imports of the SDK that name something its package no longer has."""
        out = set()
        generated = re.compile(r'^(R|Flags|BuildConfig|EventLogTags|\w+Proto|\w*Protos?|'
                               r'Dagger\w+|\w+StatsLog|\w+Annotations?)$')
        for f, (_, text) in self.sdk.items():
            for full in IMPORT.findall(text):
                parts = full.split('.')
                for k in range(len(parts), 1, -1):
                    package = '.'.join(parts[:k - 1])
                    if package in self.packages:
                        name = parts[k - 1]
                        if name not in self.packages[package] and name != '*' \
                                and not generated.match(name) \
                                and not any(p.startswith(package + '.' + name)
                                            for p in self.packages):
                            out.add((f, full))
                        break
        return out


def never_run(tree, hooks):
    """(file, line, package.name, reason) of the hooks in code that a flag has switched off."""
    flags = Flags({camel(line.split()[1]) for line in read(FLAGS_ON).split('\n') if ' ' in line},
                  tree.flag_names)
    for f, (_, text) in tree.host.items():
        if f.endswith('.kt'):
            flags.learn(f, text)
    by_file = collections.defaultdict(list)
    for (f, full), places in hooks.items():
        by_file[f].append((full, places))
    dead = []
    for f, uses in sorted(by_file.items()):
        text = tree.host[f][1]
        ranges = flags.dead_ranges(text)
        for full, places in uses:
            for place in places:
                reason = next((r for a, b, r in ranges if a <= place < b), None)
                if reason:
                    dead.append((f, text.count('\n', 0, place) + 1, full, reason))
    return dead


def record_lines(tree):
    hooks, _ = tree.hooks()
    off = collections.Counter((f, full) for f, _, full, _ in never_run(tree, hooks))
    lines = [f'{f}\t{full}\t{len(places)}\t{off[(f, full)]}'
             for (f, full), places in hooks.items()]
    return sorted(lines) + [f'unknown\t{full}' for full in sorted({n for _, n in tree.gone()})]


def load():
    hooks, off, unknown = {}, {}, set()
    for line in read(HOOKS).split('\n'):
        if line and not line.startswith('#'):
            parts = line.split('\t')
            if parts[0] == 'unknown':
                unknown.add(parts[1])
            else:
                hooks[(parts[0], parts[1])] = int(parts[2])
                off[(parts[0], parts[1])] = int(parts[3])
    return hooks, off, unknown


def warn_missing(tree):
    if tree.missing:
        print('Not here, so not looked at: ' + ', '.join(tree.missing) + '\n')


def record():
    tree = Tree()
    warn_missing(tree)
    if tree.missing:
        sys.exit('Get those first, their hooks would be lost from the list.')
    lines = record_lines(tree)
    with open(HOOKS, 'w') as f:
        f.write('# file of Android, what it uses of zeroone-sdk, how often, and how many '
                'of these never run.\n# Written by hooks.py.\n'
                '# "unknown": an import of ours that hooks.py cannot find, but that is fine.\n')
        f.write('\n'.join(lines) + '\n')
    print(f'{len(lines)} lines written to {HOOKS}')


def section(title, lines):
    print(f'== {title}: {len(lines)}')
    for line in lines:
        print('  ' + line)
    print()


def check():
    tree = Tree()
    warn_missing(tree)
    old, old_off, unknown = load()
    if not old:
        sys.exit('There is no hooks.txt yet, run "hooks.py record" first.')
    hooks, symbols = tree.hooks()
    absent = tuple(p + '/' for p in tree.missing)
    lost = []
    for (f, full), count in sorted(old.items()):
        if absent and f.startswith(absent):
            continue
        now = len(hooks.get((f, full), ()))
        if now < count:
            if f not in tree.host:
                lost.append(f'{f}: the file is gone, it used {full}')
            else:
                lost.append(f'{f}: {full}, {count} -> {now}')
    section('Lost hooks (put them back, or where the code went)', lost)

    gone = sorted(g for g in tree.gone() if g[1] not in unknown)
    section('Imports of zeroone-sdk that Android no longer has',
            [f'{f}: {full}' for f, full in gone])

    dead = never_run(tree, hooks)
    off = collections.Counter((f, full) for f, _, full, _ in dead)
    more = [f'{f}:{line} {full} [{reason[:100]}]' for f, line, full, reason in dead
            if off[(f, full)] > old_off.get((f, full), 0)]
    section('Hooks that do not run any more (move them to the way that Google uses now)', more)
    print(f'{len(dead) - len(more)} other hooks never run, that was so at the last record.\n')

    used = {full for _, full in hooks}
    files_of = collections.defaultdict(set)
    for f, (_, text) in tree.sdk.items():
        for word in set(re.findall(r'\w+', mask(text))):
            files_of[word].add(f)
    xml = '\n'.join(tree.xml.values())
    unused = []
    for f, (package, text) in sorted(tree.sdk.items()):
        declared = {n for n, _ in names(f, text)}
        if any(package + '.' + n in used for n in declared):
            continue
        if any(files_of[n] - {f} for n in declared) or any(n in xml for n in declared):
            continue
        unused.append(f)
    section('Files of zeroone-sdk that nothing uses', unused)
    new = [f'{f}: {full}' for f, full in sorted(set(hooks) - set(old))]
    section('New hooks (run "hooks.py record" when the rest is right)', new)
    sys.exit(1 if lost or gone else 0)


def size(revision):
    repo = next(r for r in (os.path.join(ROOT, p) for p in REPOS[0]) if os.path.isdir(r))
    rows = []
    for line in git(repo, 'diff', '--numstat', '--diff-filter=M', revision, '--').split('\n'):
        parts = line.split('\t')
        if len(parts) == 3 and parts[0].isdigit() and not TEST.search(parts[2]):
            rows.append((int(parts[0]), int(parts[1]), parts[2]))
    rows.sort(reverse=True)
    code = [r for r in rows if r[2].endswith(('.java', '.kt', '.cpp', '.h'))]
    print(f'{len(code)} code files changed, +{sum(r[0] for r in code)} '
          f'-{sum(r[1] for r in code)}. The largest:')
    for added, removed, f in code[:40]:
        print(f'  +{added} -{removed} {f}')


def fields(data):
    """The fields of a protobuf message."""
    def number(i):
        value = shift = 0
        while True:
            value |= (data[i] & 127) << shift
            shift += 7
            i += 1
            if data[i - 1] < 128:
                return value, i
    i = 0
    while i < len(data):
        key, i = number(i)
        if key & 7 == 0:
            value, i = number(i)
        elif key & 7 == 2:
            length, i = number(i)
            value = data[i:i + length]
            i += length
        else:
            length = 4 if key & 7 == 5 else 8
            value = data[i:i + length]
            i += length
        yield key >> 3, value


def write_flags(files):
    on = set()
    for path in files:
        with open(path, 'rb') as f:
            for number, flag in fields(f.read()):
                if number == 1:
                    values = dict(reversed(list(fields(flag))))
                    if values.get(6) == 1:
                        on.add(values[1].decode() + ' ' + values[2].decode())
    if not on:
        sys.exit('No flags found.')
    with open(FLAGS_ON, 'w') as f:
        f.write('\n'.join(sorted(on)) + '\n')
    print(f'{len(on)} flags are on')


def main():
    command = sys.argv[1] if len(sys.argv) > 1 else ''
    if command == 'check' and len(sys.argv) == 2:
        check()
    elif command == 'record' and len(sys.argv) == 2:
        record()
    elif command == 'size' and len(sys.argv) == 3:
        size(sys.argv[2])
    elif command == 'flags' and len(sys.argv) > 2:
        write_flags(sys.argv[2:])
    else:
        sys.exit(__doc__)


if __name__ == '__main__':
    main()
