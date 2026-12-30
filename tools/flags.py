# SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
# SPDX-License-Identifier: Apache-2.0
"""Finds code that never runs because of the state of Google's flags (aconfig)."""

import os
import re


def camel(name):
    return re.sub(r'_+([a-z0-9])', lambda m: m.group(1).upper(), name)


def mask(text):
    """Blanks comments and strings, the length stays the same."""
    return re.sub(r'//[^\n]*|/\*.*?\*/|"""(?:.|\n)*?"""|"(?:\\.|[^"\\\n])*"',
                  lambda m: re.sub(r'[^\n]', ' ', m.group(0)), text, flags=re.S)


def balanced(text):
    depth = 0
    for c in text:
        depth += (c == '(') - (c == ')')
        if depth < 0:
            return False
    return depth == 0


def split(text, op):
    out, depth, i, start = [], 0, 0, 0
    while i < len(text):
        depth += (text[i] in '([{') - (text[i] in ')]}')
        if depth == 0 and text.startswith(op, i):
            out.append(text[start:i])
            i += 2
            start = i
            continue
        i += 1
    return out + [text[start:]]


def closing(text, i, opening='{', close='}'):
    depth = 0
    while i < len(text):
        if text[i] == opening:
            depth += 1
        elif text[i] == close:
            depth -= 1
            if depth == 0:
                return i
        i += 1
    return len(text) - 1


def block_end(text, i):
    """The end of the block that the position i is in."""
    depth = 0
    while i < len(text):
        if text[i] == '{':
            depth += 1
        elif text[i] == '}':
            depth -= 1
            if depth < 0:
                return i
        i += 1
    return i


def statement_end(text, i):
    while i < len(text) and text[i].isspace():
        i += 1
    if i < len(text) and text[i] == '{':
        return closing(text, i) + 1
    depth = 0
    while i < len(text):
        c = text[i]
        if c in '([{':
            depth += 1
        elif c in ')]}':
            depth -= 1
            if depth < 0:
                return i
        elif c == ';' and depth == 0:
            return i + 1
        elif c == '\n' and depth == 0 and not re.match(r'\s*[.?&|+]', text[i + 1:i + 60]):
            return i + 1
        i += 1
    return i


class Flags:
    """on: names of the flags that are on. defined: names of all flags."""

    def __init__(self, on, defined):
        self.on = on
        self.defined = defined
        self.wrappers = {'SceneContainerFlag': 'Flags.sceneContainer()'}

    def learn(self, path, text):
        """Takes objects like NotificationBundleUi, whose isEnabled asks a flag."""
        name = os.path.basename(path).rsplit('.', 1)[0]
        if name in self.wrappers or 'isEnabled' not in text:
            return
        if re.search(r'object ' + re.escape(name), text):
            m = re.search(r'isEnabled[^=\n]*\n?\s*(?:get\(\))?\s*=\s*'
                          r'([^\n]+(?:\n\s+[^\n]+){0,4})', text)
            if m:
                self.wrappers[name] = m.group(1)

    def wrapper(self, name, depth):
        text = self.wrappers[name].split('\n\n')[0].split('\n    }')[0].strip()
        return self.evaluate(text, depth + 1)

    def atom(self, a, depth):
        a = a.strip()
        negated = False
        while a.startswith('!'):
            negated = not negated
            a = a[1:].strip()
        value = None
        if a.startswith('(') and a.endswith(')') and balanced(a[1:-1]):
            value = self.evaluate(a[1:-1], depth)
        m = re.fullmatch(r'(?:[\w.]*\.)?(\w+)\.isEnabled(?:\(\))?', a)
        if m and m.group(1) in self.wrappers and depth < 4:
            value = self.wrapper(m.group(1), depth)
        m = re.fullmatch(r'(?:[\w.]*\.)?(\w+)\.isUnexpectedlyInLegacyMode\(\)', a)
        if m and m.group(1) in self.wrappers and depth < 4:
            value = self.wrapper(m.group(1), depth)
            value = None if value is None else not value
        m = re.fullmatch(r'(?:[\w.]*Flags\.)?(\w+)\(\)', a)
        if m:
            if m.group(1) in self.on:
                value = True
            elif m.group(1) in self.defined:
                value = False
        return None if value is None else value ^ negated

    def evaluate(self, text, depth=0):
        """True, False, or None if it depends on more than flags."""
        text = re.sub(r'//[^\n]*', '', re.sub(r'/\*.*', '', text, flags=re.S)).strip()
        text = re.sub(r'\bor\b', '||', re.sub(r'\band\b', '&&', text))
        text = re.sub(r'@JvmStatic.*', '', text, flags=re.S).strip()
        for op, decides in (('||', True), ('&&', False)):
            parts = split(text, op)
            if len(parts) > 1:
                values = [self.evaluate(p, depth) for p in parts]
                if decides in values:
                    return decides
                return (not decides) if all(v is (not decides) for v in values) else None
        return self.atom(text, depth)

    def dead_ranges(self, text):
        """The parts of a file that never run, as (start, end, reason)."""
        masked = mask(text)
        out = []
        for m in re.finditer(r'\bif\s*\(', masked):
            i = m.end() - 1
            j = closing(masked, i, '(', ')')
            value = self.evaluate(masked[i + 1:j])
            if value is None:
                continue
            start = j + 1
            end = statement_end(masked, start)
            reason = re.sub(r'\s+', ' ', masked[i + 1:j]).strip()
            if value is False:
                out.append((start, end, reason + ' is off'))
                continue
            m_else = re.match(r'\s*else\b', masked[end:])
            if m_else:
                a = end + m_else.end()
                out.append((a, statement_end(masked, a), reason + ' is on'))
            last = masked[start:end].strip().rstrip('}').rstrip().split('\n')[-1].strip()
            if re.search(r'(^|[{;]\s*)return\b[^\n]*$', last):
                out.append((end, block_end(masked, end), 'returns before, ' + reason + ' is on'))
        for m in re.finditer(r'(\w+)\.(assertInLegacyMode|assertInNewMode|'
                             r'unsafeAssertInNewMode|expectInNewMode)\(\)', masked):
            if m.group(1) not in self.wrappers:
                continue
            value = self.wrapper(m.group(1), 0)
            if value is not None and value == (m.group(2) == 'assertInLegacyMode'):
                out.append((m.end(), block_end(masked, m.end()), m.group(0)))
        return out
