#!/usr/bin/env python3
"""Packs a dated handoff: documents, source, history, jar, checksums. Nothing in it is ever overwritten later.

usage: make_handoff.py [--since <older bundle>] <folder to write into> <milestone ID> <built jar> [private file ...]
--since: only the commits after those in the bundle of an older handoff, which is then needed as well.

Run in a clean checkout, after pushing. Files above 24 MB are cut into numbered parts with a script that puts them together.
"""
import datetime, hashlib, pathlib, re, shutil, subprocess, sys, zipfile

LIMIT = 24 * 1024 * 1024
args = sys.argv[1:]
since = pathlib.Path(args[1]).resolve() if args[0] == "--since" else None
out_root, milestone, jar, *private = args[2:] if since else args
root = pathlib.Path(__file__).resolve().parent.parent
git = lambda *a: subprocess.run(["git", "-C", str(root), *a], capture_output=True, text=True, check=True).stdout.strip()
sha = lambda p: hashlib.sha256(pathlib.Path(p).read_bytes()).hexdigest()
if git("rev-parse", "--is-shallow-repository") == "true": sys.exit("History is incomplete here: git fetch --unshallow")
if git("status", "--porcelain"): sys.exit("There are uncommitted changes.")
built = git("log", "-1", "--format=%H", "--", "src/main", "media", "build.gradle", "gradle.properties")
head, branch = git("rev-parse", "HEAD"), git("rev-parse", "--abbrev-ref", "HEAD")
try: remote = git("ls-remote", "origin", f"refs/heads/{branch}").split()[0]
except Exception: remote = "not reachable"
stamp = datetime.datetime.now(datetime.timezone.utc).strftime("%Y%m%dT%H%MZ")
name = f"AW2-1.21.1-{milestone}-{stamp}-{head[:9]}"
d = pathlib.Path(out_root) / name; d.mkdir(parents=True)
split = {}


def add(path, target):
    data = pathlib.Path(path).read_bytes()
    if len(data) <= LIMIT: (d / target).write_bytes(data); return
    parts = [data[i:i + LIMIT] for i in range(0, len(data), LIMIT)]
    for n, part in enumerate(parts, 1): (d / f"{target}.{n:03}").write_bytes(part)
    split[target] = (len(parts), hashlib.sha256(data).hexdigest())


with zipfile.ZipFile(d / "documents.zip", "w", zipfile.ZIP_DEFLATED) as z:
    for f in git("ls-files", "*.md", "docs", "examples").split("\n"): z.write(root / f, f)
tmp = d / "tmp"; tmp.mkdir()
git("archive", "--format=zip", "-o", str(tmp / "s.zip"), "HEAD"); add(tmp / "s.zip", f"source-{head[:9]}.zip")
base = git("bundle", "list-heads", str(since)).split()[0] if since else None
git("bundle", "create", str(tmp / "h.bundle"), f"{base}..{branch}" if since else branch)
subprocess.run(["git", "clone", "-q", "--bare", *([] if since else ["-b", branch]), str(since or tmp / "h.bundle"), str(tmp / "restored")], check=True)
if since: subprocess.run(["git", "-C", str(tmp / "restored"), "fetch", "-q", str(tmp / "h.bundle"), f"{branch}:{branch}"], check=True)
if subprocess.run(["git", "-C", str(tmp / "restored"), "rev-parse", f"refs/heads/{branch}"], capture_output=True, text=True).stdout.strip() != head: sys.exit("The history did not come back complete.")
add(tmp / "h.bundle", f"history-{head[:9]}.bundle")
shutil.rmtree(tmp)
add(jar, pathlib.Path(jar).name)
# Never a text of its own: the first one had numbers nobody had measured.
shutil.copy(root / "docs/TEST_MATRIX.md", d / "TEST-SUMMARY.md")
for p in private: (d / "private").mkdir(exist_ok=True); shutil.copy(p, d / "private" / pathlib.Path(p).name)

rebuild = "\n".join(f'  @{{ Name = "{n}"; Parts = {c}; Sha256 = "{h}" }}' for n, (c, h) in split.items())
(d / "Rebuild-And-Verify.ps1").write_text(r'''# Checks every file of this handoff and puts the split ones together.
# Run: powershell -ExecutionPolicy Bypass -File .\Rebuild-And-Verify.ps1
$ErrorActionPreference = "Stop"
Set-Location -LiteralPath $PSScriptRoot
$bad = 0
foreach ($line in [IO.File]::ReadAllLines((Join-Path $PSScriptRoot "SHA256SUMS"))) {
  if ($line -notmatch '^([0-9a-f]{64})  (.+)$') { continue }
  $file = Join-Path $PSScriptRoot $Matches[2]; $want = $Matches[1]
  if (-not (Test-Path -LiteralPath $file)) { Write-Host "MISSING $file" -ForegroundColor Red; $bad++; continue }
  if ((Get-FileHash -LiteralPath $file -Algorithm SHA256).Hash -ne $want) { Write-Host "WRONG   $file" -ForegroundColor Red; $bad++ }
}
if ($bad) { throw "$bad file(s) are missing or damaged. Nothing was put together." }
Write-Host "All files are complete." -ForegroundColor Green
$whole = @(
''' + rebuild + r'''
)
foreach ($w in $whole) {
  $target = Join-Path $PSScriptRoot $w.Name
  if ((Test-Path -LiteralPath $target) -and (Get-FileHash -LiteralPath $target -Algorithm SHA256).Hash -eq $w.Sha256) { Write-Host "Already there: $($w.Name)"; continue }
  $stream = [IO.File]::Create($target)
  try {
    foreach ($n in 1..$w.Parts) { $bytes = [IO.File]::ReadAllBytes("$target." + $n.ToString("000")); $stream.Write($bytes, 0, $bytes.Length) }
  } finally { $stream.Dispose() }
  if ((Get-FileHash -LiteralPath $target -Algorithm SHA256).Hash -ne $w.Sha256) { Remove-Item -LiteralPath $target; throw "$($w.Name) did not come out right." }
  Write-Host "Put together: $($w.Name)" -ForegroundColor Green
}
''', "utf-8", newline="\r\n")
how = (f"clone `{since.name}` from the older handoff that has it (`git clone {since.name} AncientWarfare2`), then inside it `git fetch <this folder>/history-{head[:9]}.bundle {branch}:{branch}` and `git switch {branch}`" if since
       else f"`git clone -b {branch} history-{head[:9]}.bundle AncientWarfare2`")
version = re.search(r"mod_version=(\S+)", (root / "gradle.properties").read_text())[1]
(d / "START-HERE.md").write_text(f'''# Ancient Warfare 2 for 1.21.1, handoff {milestone}

1. Run `Rebuild-And-Verify.ps1` (right click, Run with PowerShell). It checks every file and puts the mod's jar together.
2. To play: put `{pathlib.Path(jar).name}` into the `mods` folder and remove older versions of it.
3. To read: `documents.zip`, beginning with `PORT_STATUS.md` and `docs/INDEX.md`. The example datapacks are in there too.
4. To go on developing: `source-{head[:9]}.zip` is the source as committed. With history: {how}. Then read the files in `private`, which are not in the source.
5. `TEST-SUMMARY.md` is the test matrix: what was tested, on which commit, and what was not; `MANIFEST.md` what exactly this is.

This folder is never changed. A newer state comes as a new folder beside it.
''', "utf-8", newline="\n")
(d / "MANIFEST.md").write_text(f'''# Manifest

| | |
|---|---|
| Milestone | {milestone} |
| Made | {stamp} |
| Version | {version} |
| Branch | `{branch}` |
| Source and documents | `{head}` |
| Last change to the mod, which is what the jar contains and the tests ran on | `{built}` |
| The same branch on GitHub | `{remote}`{"" if remote == head else " **(different)**"} |
| Jar | `{pathlib.Path(jar).name}`, SHA-256 `{sha(jar)}` |
| Split files | {", ".join(f"`{n}` in {c} parts" for n, (c, _) in split.items()) or "none"} |
| Left out on purpose | other mods, worlds, settings of the test machine, full logs, build caches |
| Next task | see `PORT_STATUS.md` |
''', "utf-8", newline="\n")
files = sorted(p for p in d.rglob("*") if p.is_file())
(d / "SHA256SUMS").write_text("".join(f"{sha(p)}  {p.relative_to(d).as_posix()}\n" for p in files), "utf-8", newline="\n")
print(d); [print(f"{p.stat().st_size:>10}  {p.relative_to(d).as_posix()}") for p in sorted(d.rglob("*")) if p.is_file()]
