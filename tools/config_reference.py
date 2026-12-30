#!/usr/bin/env python3
"""Writes docs/wiki/Configuration.md from the settings files the mod itself writes, so that the page cannot tell anything else.

usage: config_reference.py <folder with ancientwarfare-*.toml> [another folder ...] [--check]
Start the game or a server once with a fresh config folder to get the files.
"""
import pathlib, re, sys

root = pathlib.Path(__file__).resolve().parent.parent
files = {}
for folder in [a for a in sys.argv[1:] if a != "--check"]:
    for f in pathlib.Path(folder).glob("ancientwarfare-*.toml"): files.setdefault(f.name, f)
TITLES = {"core": "Core: research, work, integrations", "structure": "Buildings", "npc": "People", "automation": "Work sites", "compat": "Stand-ins for missing mods"}
missing = {f"ancientwarfare-{k}-server.toml" for k in TITLES} | {"ancientwarfare-npc-client.toml", "ancientwarfare-automation-client.toml"}
if missing - files.keys(): raise SystemExit(f"no {', '.join(sorted(missing - files.keys()))}")
cell = lambda s: s.replace("|", "\\|").replace("<", "&lt;")
out = ["# Configuration", "", "Every setting of the mod with its default, written by `tools/config_reference.py` from the files that the mod makes. All files are in `config/`. Those with `server` count for everybody on a server, and a world can have its own copy in `serverconfig/`; those with `client` are each player's own.",
       "", "A value that is out of range is put back to its default by NeoForge, with a line in the log. How work is paid for is explained on [Work sites](Work-Sites.md#what-work-costs).", ""]
count = 0
for name in sorted(files, key=lambda n: (list(TITLES).index(n.split("-")[1]), "client" in n)):
    side = name.split("-")[2].split(".")[0]
    out += [f"## {TITLES[name.split('-')[1]]} ({side})", "", f"`{name}`", "", "| Setting | Default | |", "|---|---|---|"]
    comment, section, note = [], "", {}
    lines = files[name].read_text("utf-8").splitlines(); i = 0
    while i < len(lines):
        line = lines[i].strip(); i += 1
        if line.startswith("#"): comment.append(line[1:].strip())
        elif m := re.fullmatch(r"\[(.+)\]", line):
            section = m[1].replace('"', ""); 
            if comment: out.append(f"| **`[{section}]`** | | {cell(' '.join(comment))} |")
            comment = []
        elif "=" in line:
            key, value = (x.strip() for x in line.split("=", 1))
            while value.startswith("[") and value.count("[") > value.count("]"): value += " " + lines[i].strip(); i += 1
            text, span = [], ""
            for c in comment:
                if m := re.match(r"Range: (.+)", c): span = f" Range: {m[1]}."
                elif m := re.match(r"Allowed Values: (.+)", c): span = f" One of: {m[1]}."
                elif not c.startswith("Default: ") : text.append(c)
            out.append(f"| `{section + '.' if section else ''}{key.strip(chr(34))}` | {'`' + cell(value if len(value) < 90 else value[:80] + ' ...') + '`'} | {cell(' '.join(text))}{cell(span)} |"); comment = []; count += 1
    out.append("")
page = root / "docs/wiki/Configuration.md"; text = "\n".join(out)
if "--check" in sys.argv:
    if not page.exists() or page.read_text("utf-8") != text: raise SystemExit("docs/wiki/Configuration.md is out of date")
else: page.parent.mkdir(exist_ok=True); page.write_text(text, encoding="utf-8", newline="\n")
print(f"{count} settings in {len(files)} files")
