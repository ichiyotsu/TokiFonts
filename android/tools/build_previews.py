#!/usr/bin/env python3
"""Build offline, non-editable previews; never add font binaries to APK assets."""
import argparse
from concurrent.futures import ThreadPoolExecutor
from hashlib import sha256
from io import BytesIO
import json
from pathlib import Path
import re
import subprocess
import tempfile
import time
from urllib.parse import quote
from urllib.request import Request, urlopen
from zipfile import ZipFile

from fontTools.ttLib import TTFont
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "android/app/src/main/assets"
DEFAULT = "The quick brown fox jumps over the lazy dog."
SAMPLES = (
    DEFAULT, "字体预览：风吹过四季", "字體預覽：風輕輕吹過", "春の風に桜が舞う",
    "봄바람에 꽃잎이 날려요", "Съешь ещё этих мягких булок", "Τα γράμματα ανθίζουν",
    "أهلاً بالعالم", "שלום עולם", "สวัสดีชาวโลก", "नमस्ते दुनिया", "নমস্কার পৃথিবী", "வணக்கம் உலகம்",
    "నమస్కారం ప్రపంచం", "નમસ્તે દુનિયા", "ഹലോ ലോകമേ", "Ayeyarwady", "ABC abc 123",
)


def chose(family):
    return min(family["faces"], key=lambda f: (
        f.get("variable", False), f.get("italic", False),
        (f.get("optical") or "") not in ("", "Medium"), abs(f.get("weight", 400) - 400),
    ))


def read_font(face):
    if face.get("sha256"):
        local = ROOT / face["path"]
        if local.is_file():
            data = local.read_bytes()
            if len(data) != face["bytes"] or sha256(data).hexdigest() != face["sha256"]:
                raise ValueError("Local OFL font is not identical to verified original")
            return data

    locations = [(face["repo"], face["ref"], face["path"])]
    if face.get("mirrorPath"):
        locations.append((face["mirrorRepo"], face["mirrorRef"], face["mirrorPath"]))
    last = None
    for repo, ref, path in locations:
        url = "https://raw.githubusercontent.com/" + f"{repo}/{ref}/" + quote(path, safe="/")
        for attempt in range(2):
            try:
                with urlopen(Request(url, headers={"User-Agent": "TokiFonts-Preview-Builder"}), timeout=35) as res:
                    size_limit = max(1, int(face["bytes"])) + 1
                    data = res.read(size_limit)
                if len(data) != face["bytes"]:
                    raise ValueError("Unexpected source length")
                if face.get("sha256") and sha256(data).hexdigest() != face["sha256"]:
                    raise ValueError("Unexpected source digest")
                fmt = face.get("format")
                if fmt == "zip":
                    with ZipFile(BytesIO(data)) as archive:
                        matches = [n for n in archive.namelist() if Path(n).name == face["innerName"]]
                        if len(matches) != 1:
                            raise ValueError(f"Expected one matching font in ZIP, got {len(matches)}")
                        return archive.read(matches[0])
                if fmt == "7z":
                    with tempfile.TemporaryDirectory() as work:
                        blob = Path(work) / "input.7z"
                        blob.write_bytes(data)
                        return subprocess.check_output(["7z", "e", "-so", str(blob), face["innerName"]], stderr=subprocess.DEVNULL)
                return data
            except Exception as error:
                last = error
                if attempt == 0:
                    time.sleep(0.25)
    raise ValueError(f"{face['id']}: {last}")


def usable(char, cmap):
    return char.isspace() or (ord(char) in cmap and cmap[ord(char)] != ".notdef")


def specimen(face, dest):
    data = read_font(face)
    with TTFont(BytesIO(data), fontNumber=0, lazy=True) as font:
        cmap = font.getBestCmap() or {}
        sample = next((s for s in SAMPLES if all(usable(c, cmap) for c in s)), None)
        if sample is None:
            import unicodedata
            sample = "".join(chr(key) for key in sorted(cmap)
                             if key <= 0x10ffff and unicodedata.category(chr(key))[0] in "LNS")[:16]
        if not sample:
            raise ValueError("No displayable characters")
    px = 64
    while True:
        font = ImageFont.truetype(BytesIO(data), px)
        l, t, r, b = font.getbbox(sample)
        if r-l <= 1100 or px < 20:
            break
        px -= 6
    alpha = Image.new("L", (max(1, r-l)+8, max(1, b-t)+8))
    ImageDraw.Draw(alpha).text((4-l, 4-t), sample, font=font, fill=255)
    if not alpha.getbbox():
        raise ValueError("Preview contains no ink")
    solid = Image.new("RGBA", alpha.size, (255, 255, 255, 0))
    solid.putalpha(alpha)
    solid.save(dest / f"{face['id']}.png", optimize=True)
    return sample


def main():
    cli = argparse.ArgumentParser()
    cli.add_argument("--subset", nargs="*", help="Build only fixture families (for local tests)")
    args = cli.parse_args()
    data = json.loads((ASSETS / "catalog.json").read_text())
    families = [f for f in data["families"] if f["faces"] and (not args.subset or f["id"] in args.subset)]
    out = ASSETS / "font-previews"
    out.mkdir(parents=True, exist_ok=True)

    def build(family):
        face = chose(family)
        if not re.fullmatch(r"[a-zA-Z0-9_-]+", face["id"]):
            raise ValueError(f"Invalid preview ID: {face['id']}")
        return face["id"], specimen(face, out)

    with ThreadPoolExecutor(8) as pool:
        index = dict(pool.map(build, families))
    if len(index) != len(families):
        raise ValueError("Preview IDs must be unique")
    (out / "index.json").write_text(json.dumps(index, ensure_ascii=False, sort_keys=True) + "\n")
    total = sum(p.stat().st_size for p in out.glob("*.png"))
    if total > 12 * 1024 * 1024:
        raise ValueError(f"Unexpected preview size: {total}")
    print(f"{len(index)} offline font previews, {total} bytes")


if __name__ == "__main__":
    main()
