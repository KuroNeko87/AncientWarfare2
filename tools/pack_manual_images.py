#!/usr/bin/env python3
"""Packs the 48 pictures of the 1.12.2 manual into media/manual_images.zip: half as wide, as PNG, which is all that Minecraft reads today.

usage: pack_manual_images.py <1.12.2 checkout> <port checkout>
Run once; not part of regenerate.py, because another version of Pillow writes other bytes. The build unpacks the file.
"""
import io, pathlib, sys, zipfile
from PIL import Image

old = pathlib.Path(sys.argv[1]) / "src/main/resources/assets/ancientwarfare/registry/manual/images"
with zipfile.ZipFile(pathlib.Path(sys.argv[2]) / "media/manual_images.zip", "w", zipfile.ZIP_STORED) as z:
    for f in sorted(old.iterdir(), key=lambda f: f.stem.lower()):
        picture = Image.open(f).convert("RGB"); width = 378
        picture = picture.resize((width, round(picture.height * width / picture.width)), Image.LANCZOS).quantize(128, dither=Image.Dither.FLOYDSTEINBERG)
        data = io.BytesIO(); picture.save(data, "PNG", optimize=True)
        z.writestr(zipfile.ZipInfo(f"assets/ancientwarfare/textures/gui/manual/{f.stem.lower()}.png", (1980, 1, 1, 0, 0, 0)), data.getvalue())
