#!/usr/bin/env python3
"""Variant badge: the plate is copied from the reference adaptive emoji.

The main badge (`../build_tgs.py`) keeps the plate traced from
`Pictures/background.png`. This script builds a second, separate pack that
uses the smooth 8-lobe plate from
`Download/AyuGram/2_5474573827553928763.tgs` instead, with the same snowflake,
the same white 30% / 100% adaptive palette and the same 90 deg / 3 s spin.

How the plate is taken:
  * the reference TGS is loaded and its icon layer is hidden, so only the
    plate is rendered (rlottie, 1024 px)
  * the render is thresholded and traced with potrace, so the outline is the
    reference outline, not a redrawn approximation
  * the traced plate is scaled to 92 design units, exactly like the main badge

Outputs (next to this script):
  snowflake_refdisc.tgs   512x512, 60 fps, 3 s, adaptive
  snowflake_refdisc.webm  100x100, 30 fps, 3 s, alpha (fallback)
  preview.png             light and dark theme, four rotation phases
  preview.gif             animated preview

Run:  python3 build_variant.py
"""

import gzip
import json
import os
import shutil
import subprocess
import sys

from PIL import Image
from rlottie_python import LottieAnimation

HERE = os.path.dirname(os.path.abspath(__file__))
PARENT = os.path.dirname(os.path.dirname(HERE))
sys.path.insert(0, PARENT)

import build_tgs as b  # noqa: E402

REF = os.environ.get(
    "REF_TGS",
    "/storage/emulated/0/Download/AyuGram/2_5474573827553928763.tgs",
)
RENDER = 1024
DISC_TARGET = 92.0
FLAKE_TARGET = 46.0

b.HERE = HERE  # keep every temporary file inside variants/ref-disc


def reference_plate():
    """Render the reference with its icon hidden, trace the plate."""
    data = open(REF, "rb").read()
    try:
        data = gzip.decompress(data)
    except OSError:
        pass
    scene = json.loads(data)
    for asset in scene.get("assets", []):
        asset["layers"] = [l for l in asset.get("layers", []) if l.get("refId") != "comp_1"]
    scene.pop("tgs", None)
    json_path = os.path.join(HERE, "_ref.json")
    open(json_path, "w").write(json.dumps(scene))

    anim = LottieAnimation.from_file(json_path)
    frame = anim.render_pillow_frame(frame_num=0, width=RENDER, height=RENDER).convert("RGBA")
    frame.save(os.path.join(HERE, "_ref.png"))

    alpha = frame.getchannel("A")
    mask = alpha.point(lambda v: 0 if v > 60 else 255)
    pbm = os.path.join(HERE, "_ref.pbm")
    mask.save(pbm)

    svg = os.path.join(HERE, "_ref.svg")
    subprocess.run([
        "potrace", "-s", "-o", svg,
        "--turdsize", "2", "--alphamax", "1.0", "--opttolerance", "0.1", pbm,
    ], check=True)
    # the main badge build reads this file, so it never needs the reference tgs
    shutil.copyfile(svg, os.path.join(PARENT, "plate_ref.svg"))
    subpaths, height = b.read_potrace(svg)
    return b.source_points(subpaths, height)


def main():
    plate = reference_plate()
    flake, flake_height = b.trace_png("flake", b.SRC_FLAKE)
    flake = b.source_points(flake, flake_height)

    px0, py0, px1, py1 = b.bbox(plate)
    fx0, fy0, fx1, fy1 = b.bbox(flake)
    plate_scale = DISC_TARGET / (px1 - px0)
    flake_scale = FLAKE_TARGET / max(fx1 - fx0, fy1 - fy0)
    print(f"plate bbox {px1 - px0:.1f}x{py1 - py0:.1f}  flake bbox "
          f"{fx1 - fx0:.1f}x{fy1 - fy0:.1f}  scale {plate_scale:.4f}")

    b.place(plate, plate_scale, (px0 + px1) / 2, (py0 + py1) / 2)
    b.place(flake, flake_scale, (fx0 + fx1) / 2, (fy0 + fy1) / 2)

    k = b.TGS_SIZE / b.DESIGN
    scene = b.build_lottie(b.scaled(plate, k), b.scaled(flake, k))
    raw = json.dumps(scene, separators=(",", ":")).encode()
    tgs_path = os.path.join(HERE, "snowflake_refdisc.tgs")
    with open(tgs_path, "wb") as f:
        f.write(gzip.compress(raw, 9, mtime=0))
    print(f"tgs {os.path.getsize(tgs_path) / 1024:.1f} KB")

    b.write_previews(plate, flake)
    b.write_webm(plate, flake)
    shutil.move(os.path.join(HERE, "snowflake.webm"),
                os.path.join(HERE, "snowflake_refdisc.webm"))
    b.write_gif(plate, flake)

    for name in ("_ref.json", "_ref.png", "_ref.pbm", "_ref.svg",
                 "_flake.pbm", "_flake.svg", "_preview", "_frames_vec"):
        path = os.path.join(HERE, name)
        if os.path.isdir(path):
            shutil.rmtree(path, ignore_errors=True)
        elif os.path.exists(path):
            os.remove(path)


if __name__ == "__main__":
    main()
