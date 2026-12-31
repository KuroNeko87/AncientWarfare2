#!/usr/bin/env python3
"""Packs the converted library of 1.12.2 into media/structure_library.zip, always with the same bytes.

1. Copy the folders `normal` and `towns` of assets/ancientwarfare/template/MohawkyPackTweaked1.12.2V75 (1.12.2) to aw_exports/legacy_input of a server.
2. /aw structure convert ancientwarfare library
3. python tools/pack_structure_library.py <server>/aw_exports/ancientwarfare
"""
import sys
import zipfile
from pathlib import Path


def main():
    data = Path(sys.argv[1]) / 'data'
    out = Path(__file__).resolve().parent.parent / 'media' / 'structure_library.zip'
    files = sorted(p for p in (data / 'ancientwarfare' / 'aw_library').rglob('*') if p.is_file())
    with zipfile.ZipFile(out, 'w', zipfile.ZIP_DEFLATED, compresslevel=9) as z:
        for f in files:
            info = zipfile.ZipInfo('data/' + f.relative_to(data).as_posix(), (1980, 1, 1, 0, 0, 0))
            info.compress_type = zipfile.ZIP_DEFLATED
            info.external_attr = 0o644 << 16
            z.writestr(info, f.read_bytes(), compresslevel=9)
    print(f'{len(files)} files, {out.stat().st_size:,} bytes')


main()
