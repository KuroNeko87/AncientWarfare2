#!/usr/bin/env python3
"""Makes all generated data and assets again from the 1.12.2 source and compares them with what is in the repository.

usage: regenerate.py <1.12.2 checkout> <port checkout> [--write]

The converters of 1.12.2 files write what Minecraft 1.20.1 expects; convert_datapack_1_21.py turns that into the format of 1.21.1, the same
way it does for anybody's datapack. Without --write nothing is changed and the exit code says whether something differs.
"""
import pathlib, shutil, subprocess, sys, tempfile

STEPS = ("convert_core_data.py", "convert_loot_tables.py", "convert_structure_assets.py", "convert_npc_data.py", "convert_automation_data.py", "convert_vehicle_data.py", "convert_worldgen_data.py", "convert_manual.py")
tools = pathlib.Path(__file__).resolve().parent
old, port = pathlib.Path(sys.argv[1]).resolve(), pathlib.Path(sys.argv[2]).resolve()
write = "--write" in sys.argv


def run(script, *args): subprocess.run([sys.executable, str(tools / script), *map(str, args)], check=True, stdout=subprocess.DEVNULL)


with tempfile.TemporaryDirectory() as t:
    t = pathlib.Path(t); before = t / "1.20.1"; after = t / "1.21.1"
    for d in ("src/main/resources/data", "src/main/resources/assets", "media", "tools"): (before / d).mkdir(parents=True)
    for f in tools.glob("*.json"): shutil.copy(f, before / "tools")
    for script in STEPS: run(script, old, before)
    run("convert_datapack_1_21.py", before / "src/main/resources", after)
    (after / "conversion-report.txt").unlink(missing_ok=True)
    pairs = [(f, port / "src/main/resources" / f.relative_to(after)) for f in after.rglob("*") if f.is_file()]
    pairs += [(f, port / "media" / f.name) for f in (before / "media").iterdir()]
    run("make_examples.py", before)
    for example in sorted((before / "examples").iterdir()):
        run("convert_datapack_1_21.py", example, after / "examples" / example.name)
        (after / "examples" / example.name / "conversion-report.txt").unlink(missing_ok=True)
    pairs += [(f, port / f.relative_to(after)) for f in (after / "examples").rglob("*") if f.is_file()]
    same = lambda a, b: a.read_bytes() == b.read_bytes() or a.suffix in (".json", ".mcmeta", ".md") and a.read_bytes().replace(b"\r", b"") == b.read_bytes().replace(b"\r", b"")
    changed = [(a, b) for a, b in sorted(pairs) if not b.is_file() or not same(a, b)]
    for a, b in changed:
        print(("new      " if not b.is_file() else "different"), b.relative_to(port).as_posix())
        if write: b.parent.mkdir(parents=True, exist_ok=True); shutil.copy(a, b)
print(f"{len(pairs)} files, {len(changed)} differ" + (", written" if write else ""))
if write: run("weapon_attributes.py", port); run("item_tags.py", port)
sys.exit(bool(changed) and not write)
