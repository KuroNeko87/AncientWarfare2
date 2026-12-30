#!/usr/bin/env python3
"""Checks that a built jar contains only this mod and nothing of the mods it works with.

usage: check_artifact.py <our jar> [jar of another mod ...]

Without other jars: every class is ours, and nothing is embedded. With them, also: no file has the same content as one of theirs.
Names of their classes in our code are listed. They are references that are resolved while playing, not copies.
"""
import hashlib, re, sys, zipfile

OURS = "net/shadowmage/ancientwarfare/"
OTHERS = re.compile(rb"(?:net/bettercombat|dev/kosmx|mezz/jei|xaero/pac|dev/ftb|io/redspace)/[\w/$]+")
bad = []
ours = zipfile.ZipFile(sys.argv[1]); names = [n for n in ours.namelist() if not n.endswith("/")]
content = {hashlib.sha256(ours.read(n)).digest(): n for n in names if ours.getinfo(n).file_size}
references = {}
for n in names:
    if n.lower().endswith((".jar", ".zip")) or "jarjar" in n.lower(): bad.append(f"embedded: {n}")
    if n.endswith(".class"):
        if not n.startswith(OURS): bad.append(f"foreign class: {n}")
        found = {m.decode() for m in OTHERS.findall(ours.read(n))}
        if found: references[n[len(OURS):]] = found
    top = n.split("/")
    if top[0] in ("assets", "data") and len(top) > 2 and top[1] in ("bettercombat", "playeranimator", "player-animator"): bad.append(f"foreign namespace: {n}")
for other in sys.argv[2:]:
    z = zipfile.ZipFile(other); files = [n for n in z.namelist() if not n.endswith("/") and z.getinfo(n).file_size]
    same = [(n, content[h]) for n in files for h in [hashlib.sha256(z.read(n)).digest()] if h in content and n != "META-INF/MANIFEST.MF"]
    bad += [f"same content as {other.split('/')[-1]}: {a} = {b}" for a, b in same]
    print(f"compared with {len(files)} files of {re.split(r'[/\\\\]', other)[-1]}: {len(same)} the same")
for n, found in sorted(references.items()): print(f"names others: {n}: {', '.join(sorted(found))}")
print(*bad, sep="\n") if bad else print(f"{len(names)} files, all our own; nothing embedded")
sys.exit(bool(bad))
