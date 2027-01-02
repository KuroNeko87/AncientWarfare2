#!/usr/bin/env python3
"""Translations of 1.12.2 for everything whose English text is still the same.

usage: convert_lang.py <1.12.2 checkout> <port checkout> [--check]
Runs after the English files are complete. A text that stood under several names and was translated in different ways is taken only if one of the names
ends like ours. What has no translation stays out and is shown in English. The files of the core are written by convert_core_data.py.
"""
import collections
import json
import pathlib
import re
import sys

old, port = pathlib.Path(sys.argv[1]) / "src/main/resources/assets/ancientwarfare/lang", pathlib.Path(sys.argv[2]) / "src/main/resources/assets"


def read(path):
    out = {}
    for line in path.read_text("utf-8-sig").splitlines():
        if "=" in line and not line.startswith("#"):
            k, v = line.split("=", 1)
            out[k.strip()] = v.strip()
    return out


def holes(text):
    return sorted(re.findall(r"%(?:\d+\$)?[sd]", text))


english = read(old / "en_US.lang")
by_text = collections.defaultdict(list)
for k, v in english.items():
    by_text[v.casefold().rstrip(".")].append(k)
last = lambda k: re.split(r"[._]", k.removesuffix(".name").removesuffix(".tooltip"))[-1]
changed, counts = [], {}
for f in sorted(old.glob("*.lang")):
    language = f.stem.lower()
    if language == "en_us":
        continue
    words = read(f)
    for mod in ("ancientwarfarestructure", "ancientwarfarenpc", "ancientwarfareautomation", "ancientwarfarevehicle"):
        path = port / mod / "lang" / f"{language}.json"
        there = json.loads(path.read_text("utf-8")) if path.exists() else {}
        ours = json.loads((port / mod / "lang/en_us.json").read_text("utf-8"))
        new = {k: v for k, v in there.items() if k in ours}
        for key, text in ours.items():
            names = [n for n in by_text.get(text.casefold().rstrip("."), []) if n in words and words[n] and words[n] != english[n] and holes(words[n]) == holes(text)]
            found = {words[n] for n in names}
            if len(found) > 1:
                found = {words[n] for n in names if last(n) == last(key)}
            if len(found) == 1 and key not in new:
                new[key] = found.pop()
        counts[language, mod] = (len(new), len(ours))
        if new and new != there:
            changed.append(path)
            if "--check" not in sys.argv:
                path.write_text(json.dumps(dict(sorted(new.items())), ensure_ascii=False, indent=2) + "\n", "utf-8", newline="\n")
for language in sorted({l for l, _ in counts}):
    print(language, ", ".join(f"{m.removeprefix('ancientwarfare')} {n} of {all}" for (l, m), (n, all) in counts.items() if l == language))
if changed and "--check" in sys.argv:
    raise SystemExit("not up to date: " + ", ".join(p.relative_to(port).as_posix() for p in changed))
