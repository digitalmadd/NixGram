#!/usr/bin/env python3
"""NixGram snowflake badge: vector Telegram custom emoji (.tgs) + .webm.

Source art:
  plate_ref.svg                                 plate traced from the reference
                                                adaptive emoji (default)
  /storage/emulated/0/Pictures/background.png   alternative 12-scallop plate
  /storage/emulated/0/Pictures/snowflake.png    snowflake

What this does:
  * both outlines come from potrace traces, so the silhouettes stay exact:
    the plate from plate_ref.svg (or `PLATE=png` for the 12-scallop PNG plate),
    the flake from snowflake.png
  * paints both shapes pure white, like Telegram's own adaptive emoji: the
    disc at 30% alpha, the flake at 100%; the client tints them with the
    accent color in lists and with the text color in messages
  * disc: 92 px on a 100 px design canvas, 90 deg per 3 s (a full turn would
    take 12 s), linear and seamless because the disc repeats every 90 deg
  * flake: white, static, centered, 46 px on the same canvas
  * no glare, no gradients, no added effects

Telegram specs:
  * .tgs for emoji: 512x512, 60 fps, <= 3 s, <= 64 KB, no rasters/masks
  * .webm for emoji: exactly 100x100, <= 3 s, 30 fps, VP9 + alpha, <= 256 KB

Outputs:
  snowflake.tgs    gzip Lottie, 512x512, 60 fps, ~4 KB
  snowflake.webm   VP9 + alpha, 100x100, 30 fps, ~35 KB
  preview.png      four rotation phases + 48/32/24/16 px sizes
  preview.gif      animated preview on a light background
  badge_512.png    static frame for inspection

Run:  python3 build_tgs.py
"""

import gzip
import json
import os
import re
import shutil
import subprocess

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
SRC_DISC = "/storage/emulated/0/Pictures/background.png"
SRC_FLAKE = "/storage/emulated/0/Pictures/snowflake.png"
SRC_PLATE = os.path.join(HERE, "plate_ref.svg")

# ref: the smooth 8-lobe plate from the reference adaptive emoji, traced once
#      into plate_ref.svg (Variant-1 reference, 2_5474573827553928763.tgs)
# png: the 12-scallop plate traced from Pictures/background.png
PLATE = os.environ.get("PLATE", "ref")

DESIGN = 100          # design space used by all geometry
SS = 4                # supersampling for raster previews
CANVAS = DESIGN * SS

TGS_SIZE = 512
TGS_FPS = 60
TGS_FRAMES = TGS_FPS * 3

WEBM_SIZE = 100
WEBM_FPS = 30
WEBM_FRAMES = WEBM_FPS * 3

ROTATION = 90.0       # degrees per loop; the disc repeats every 90 deg

DISC_TARGET = float(os.environ.get("DISC", 92))   # disc diameter in design units
FLAKE_TARGET = float(os.environ.get("FLAKE", 46))  # flake bbox in design units

# Adaptive custom emoji are drawn as flat white shapes at two alpha levels and
# tinted by the client with the text / accent color (exactly like Telegram's
# own adaptive packs). 30% for the plate, 100% for the glyph.
DISC_OPACITY = 30.0
FLAKE_OPACITY = 100.0

# What the badge looks like in the app: Telegram tints adaptive status emoji
# with the verified-check blue in lists, and with the text color in messages.
TINT_CHATS = (0x33, 0x90, 0xEC)
TINT_TEXT = (0x22, 0x22, 0x22)   # light theme text color, for previews

GROUP_TRANSFORM = {
    "ty": "tr",
    "p": {"a": 0, "k": [0, 0]},
    "a": {"a": 0, "k": [0, 0]},
    "s": {"a": 0, "k": [100, 100]},
    "r": {"a": 0, "k": 0},
    "o": {"a": 0, "k": 100},
    "sk": {"a": 0, "k": 0},
    "sa": {"a": 0, "k": 0},
}

# ---------------------------------------------------------------- tracing


def trace_png(name, png_path, threshold=127):
    """Threshold the alpha, run potrace, return (subpaths, svg height)."""
    im = Image.open(png_path).convert("RGBA")
    alpha = im.getchannel("A")
    mask = alpha.point(lambda v: 0 if v > threshold else 255)
    pbm = os.path.join(HERE, f"_{name}.pbm")
    mask.save(pbm)

    svg = os.path.join(HERE, f"_{name}.svg")
    subprocess.run([
        "potrace", "-s", "-o", svg,
        "--turdsize", "2", "--alphamax", "1.0", "--opttolerance", "0.1",
        pbm,
    ], check=True)
    return read_potrace(svg)


NUM = re.compile(r"-?\d+(?:\.\d+)?")


def read_potrace(svg_path):
    svg = open(svg_path).read()
    d = re.search(r'<path[^>]*\sd="([^"]+)"', svg, re.S).group(1)
    height = float(re.search(r'height="([\d.]+)pt"', svg).group(1))
    return parse_path(d), height


def parse_path(d):
    """Parse potrace path data (M, c, l, m, z; repeated letters omitted)."""
    tokens = re.findall(r"[MmLlCcZz]|-?\d+(?:\.\d+)?", d)
    i = 0
    cur = (0.0, 0.0)
    start = (0.0, 0.0)
    subpaths = []
    pts = []
    last_cmd = None

    def new_subpath(x, y):
        nonlocal pts
        pts = [[x, y, [0.0, 0.0], [0.0, 0.0]]]  # x, y, in, out

    def close_subpath():
        nonlocal pts
        if len(pts) >= 2:
            if abs(pts[-1][0] - pts[0][0]) < 1e-6 and abs(pts[-1][1] - pts[0][1]) < 1e-6:
                pts[0][2] = pts[-1][2]
                pts.pop()
            subpaths.append(pts)
        pts = []

    while i < len(tokens):
        token = tokens[i]
        if re.fullmatch(r"-?\d+(?:\.\d+)?", token):
            cmd = "L" if last_cmd == "M" else ("l" if last_cmd == "m" else last_cmd)
        else:
            cmd = token
            i += 1
            last_cmd = cmd

        if cmd in "Mm":
            x, y = float(tokens[i]), float(tokens[i + 1])
            i += 2
            if cmd == "m":
                x, y = cur[0] + x, cur[1] + y
            if pts:
                close_subpath()
            cur = (x, y)
            start = cur
            new_subpath(x, y)
        elif cmd in "Cc":
            x1, y1, x2, y2, x, y = map(float, tokens[i:i + 6])
            i += 6
            if cmd == "c":
                x1, y1 = cur[0] + x1, cur[1] + y1
                x2, y2 = cur[0] + x2, cur[1] + y2
                x, y = cur[0] + x, cur[1] + y
            pts[-1][3] = [x1 - cur[0], y1 - cur[1]]
            pts.append([x, y, [x2 - x, y2 - y], [0.0, 0.0]])
            cur = (x, y)
        elif cmd in "Ll":
            x, y = float(tokens[i]), float(tokens[i + 1])
            i += 2
            if cmd == "l":
                x, y = cur[0] + x, cur[1] + y
            pts[-1][3] = [0.0, 0.0]
            pts.append([x, y, [0.0, 0.0], [0.0, 0.0]])
            cur = (x, y)
        elif cmd in "Zz":
            close_subpath()
            cur = start
            last_cmd = None
        else:
            raise ValueError(f"unsupported path command {cmd!r}")
    if pts:
        close_subpath()
    return subpaths


def source_points(subpaths, height):
    """potrace units (0.1 px, y up) -> source pixels (y down)."""
    for sp in subpaths:
        for p in sp:
            p[0] *= 0.1
            p[1] = height - p[1] * 0.1
            p[2][0] *= 0.1
            p[2][1] *= -0.1
            p[3][0] *= 0.1
            p[3][1] *= -0.1
    return subpaths


def bbox(subpaths):
    xs = [p[0] for sp in subpaths for p in sp]
    ys = [p[1] for sp in subpaths for p in sp]
    return min(xs), min(ys), max(xs), max(ys)


def place(subpaths, scale, cx, cy, ox=50.0, oy=50.0):
    for sp in subpaths:
        for p in sp:
            p[0] = round((p[0] - cx) * scale + ox, 2)
            p[1] = round((p[1] - cy) * scale + oy, 2)
            p[2][0] = round(p[2][0] * scale, 2)
            p[2][1] = round(p[2][1] * scale, 2)
            p[3][0] = round(p[3][0] * scale, 2)
            p[3][1] = round(p[3][1] * scale, 2)
    return subpaths


def scaled(subpaths, k):
    """Deep copy scaled into the TGS coordinate space."""
    out = []
    for sp in subpaths:
        out.append([
            [round(p[0] * k, 2), round(p[1] * k, 2),
             [round(p[2][0] * k, 2), round(p[2][1] * k, 2)],
             [round(p[3][0] * k, 2), round(p[3][1] * k, 2)]]
            for p in sp
        ])
    return out


# ---------------------------------------------------------------- lottie


def lottie_shape(subpaths):
    items = []
    for sp in subpaths:
        items.append({
            "ty": "sh",
            "ks": {
                "a": 0,
                "k": {
                    "c": True,
                    "v": [[p[0], p[1]] for p in sp],
                    "i": [p[2] for p in sp],
                    "o": [p[3] for p in sp],
                },
            },
        })
    return items


def static_transform(size):
    c = size / 2
    return {
        "o": {"a": 0, "k": 100},
        "r": {"a": 0, "k": 0},
        "p": {"a": 0, "k": [c, c]},
        "a": {"a": 0, "k": [c, c]},
        "s": {"a": 0, "k": [100, 100]},
    }


def spinning_transform(size):
    t = static_transform(size)
    t["r"] = {
        "a": 1,
        "k": [
            {"t": 0, "s": [0], "e": [ROTATION],
             "i": {"x": [0.5], "y": [0.5]}, "o": {"x": [0.5], "y": [0.5]}},
            {"t": TGS_FRAMES, "s": [ROTATION]},
        ],
    }
    return t


def build_lottie(disc, flake):
    disc_group = {"ty": "gr", "it": lottie_shape(disc) + [{
        "ty": "fl",
        "c": {"a": 0, "k": [1, 1, 1, 1]},
        "o": {"a": 0, "k": DISC_OPACITY},
        "r": 1,
    }, GROUP_TRANSFORM]}
    flake_group = {"ty": "gr", "it": lottie_shape(flake) + [{
        "ty": "fl",
        "c": {"a": 0, "k": [1, 1, 1, 1]},
        "o": {"a": 0, "k": FLAKE_OPACITY},
        "r": 1,
    }, GROUP_TRANSFORM]}
    return {
        "v": "5.7.4",
        "fr": TGS_FPS,
        "ip": 0,
        "op": TGS_FRAMES,
        "w": TGS_SIZE,
        "h": TGS_SIZE,
        "nm": "NixGram snowflake",
        "ddd": 0,
        "assets": [],
        "layers": [
            {
                "ddd": 0, "ind": 1, "ty": 4, "nm": "flake", "sr": 1,
                "ks": static_transform(TGS_SIZE), "ao": 0,
                "shapes": [flake_group],
                "ip": 0, "op": TGS_FRAMES, "st": 0, "bm": 0,
            },
            {
                "ddd": 0, "ind": 2, "ty": 4, "nm": "disc", "sr": 1,
                "ks": spinning_transform(TGS_SIZE), "ao": 0,
                "shapes": [disc_group],
                "ip": 0, "op": TGS_FRAMES, "st": 0, "bm": 0,
            },
        ],
        "markers": [],
    }


# ---------------------------------------------------------------- preview


def svg_path(subpaths):
    out = []
    for sp in subpaths:
        out.append(f"M {sp[0][0]} {sp[0][1]}")
        for idx in range(1, len(sp)):
            p = sp[idx]
            pr = sp[idx - 1]
            out.append(
                f"C {pr[0] + pr[3][0]:.2f} {pr[1] + pr[3][1]:.2f} "
                f"{p[0] + p[2][0]:.2f} {p[1] + p[2][1]:.2f} {p[0]} {p[1]}"
            )
        p, pr = sp[0], sp[-1]
        out.append(
            f"C {pr[0] + pr[3][0]:.2f} {pr[1] + pr[3][1]:.2f} "
            f"{p[0] + p[2][0]:.2f} {p[1] + p[2][1]:.2f} {p[0]} {p[1]} Z"
        )
    return " ".join(out)


def render_png(disc, flake, angle, path, px_size, tint=(255, 255, 255)):
    color = "#%02x%02x%02x" % tint
    svg = f'''<svg xmlns="http://www.w3.org/2000/svg" width="{px_size}" height="{px_size}" viewBox="0 0 100 100">
<g transform="rotate({angle} 50 50)"><path d="{svg_path(disc)}" fill="{color}" fill-opacity="{DISC_OPACITY / 100:.2f}" fill-rule="evenodd"/></g>
<path d="{svg_path(flake)}" fill="{color}" fill-opacity="{FLAKE_OPACITY / 100:.2f}" fill-rule="evenodd"/>
</svg>'''
    svg_file = path + ".svg"
    open(svg_file, "w").write(svg)
    subprocess.run(
        ["rsvg-convert", "-w", str(px_size), "-h", str(px_size), svg_file, "-o", path],
        check=True,
    )
    os.remove(svg_file)


def write_previews(disc, flake):
    tmp = os.path.join(HERE, "_preview")
    os.makedirs(tmp, exist_ok=True)
    big = 180
    gap = 10
    phases = [ROTATION * n / 4 for n in range(4)]
    half = big * 4 + gap * 3 + 24
    height = big + 118

    # left half: light theme, badge tinted like the verified check in lists
    light = Image.new("RGBA", (half, height), (245, 245, 247, 255))
    # right half: dark theme, badge tinted with the white text color
    dark = Image.new("RGBA", (half, height), (28, 30, 34, 255))

    for n, angle in enumerate(phases):
        p = os.path.join(tmp, f"l{n}.png")
        render_png(disc, flake, angle, p, big, TINT_CHATS)
        light.alpha_composite(Image.open(p).convert("RGBA"), (12 + n * (big + gap), 12))

        p = os.path.join(tmp, f"d{n}.png")
        render_png(disc, flake, angle, p, big, (255, 255, 255))
        dark.alpha_composite(Image.open(p).convert("RGBA"), (12 + n * (big + gap), 12))

    small = os.path.join(tmp, "small.png")
    render_png(disc, flake, 0, small, 48, TINT_CHATS)
    base = Image.open(small).convert("RGBA")
    x = 16
    for s in (48, 32, 24, 16):
        light.alpha_composite(base.resize((s, s), Image.LANCZOS), (x, big + 26))
        x += s + 24
    render_png(disc, flake, 0, small, 48, (255, 255, 255))
    base = Image.open(small).convert("RGBA")
    x = 16
    for s in (48, 32, 24, 16):
        dark.alpha_composite(base.resize((s, s), Image.LANCZOS), (x, big + 26))
        x += s + 24

    strip = Image.new("RGBA", (half * 2 + 8, height), (255, 255, 255, 255))
    strip.paste(light, (0, 0))
    strip.paste(dark, (half + 8, 0))
    strip.convert("RGB").save(os.path.join(HERE, "preview.png"))

    render_png(disc, flake, 0, os.path.join(HERE, "badge_512.png"), 512, TINT_CHATS)


def write_gif(disc, flake):
    size = 200
    background = (242, 243, 245, 255)
    frames = []
    for i in range(WEBM_FRAMES):
        p = os.path.join(HERE, "_preview", f"g{i:03d}.png")
        render_png(disc, flake, ROTATION * i / WEBM_FRAMES, p, CANVAS, TINT_CHATS)
        im = Image.open(p).convert("RGBA").resize((size, size), Image.LANCZOS)
        frames.append(Image.alpha_composite(Image.new("RGBA", im.size, background), im)
                      .convert("RGB").quantize(colors=64, method=Image.FASTOCTREE))
    out = os.path.join(HERE, "preview.gif")
    frames[0].save(out, save_all=True, append_images=frames[1:], duration=33,
                   loop=0, optimize=True, disposal=2)
    print(f"gif {os.path.getsize(out) / 1024:.0f} KB")


# ---------------------------------------------------------------- video


def write_webm(disc, flake):
    tmp = os.path.join(HERE, "_frames_vec")
    os.makedirs(tmp, exist_ok=True)
    for i in range(WEBM_FRAMES):
        render_png(disc, flake, ROTATION * i / WEBM_FRAMES,
                   os.path.join(tmp, f"f{i:03d}.png"), CANVAS)
    subprocess.run([
        "ffmpeg", "-y", "-loglevel", "error",
        "-framerate", str(WEBM_FPS), "-i", os.path.join(tmp, "f%03d.png"),
        "-vf", f"scale={WEBM_SIZE}:{WEBM_SIZE}:flags=lanczos",
        "-c:v", "libvpx-vp9", "-pix_fmt", "yuva420p",
        "-b:v", "0", "-crf", "30", "-auto-alt-ref", "0", "-an",
        os.path.join(HERE, "snowflake.webm"),
    ], check=True)


def main():
    if PLATE == "png":
        disc, h = trace_png("disc", SRC_DISC)
    else:
        disc, h = read_potrace(SRC_PLATE)
    flake, fh = trace_png("flake", SRC_FLAKE)
    disc = source_points(disc, h)
    flake = source_points(flake, fh)

    dx0, dy0, dx1, dy1 = bbox(disc)
    fx0, fy0, fx1, fy1 = bbox(flake)
    disc_scale = DISC_TARGET / (dx1 - dx0)
    flake_scale = FLAKE_TARGET / max(fx1 - fx0, fy1 - fy0)

    place(disc, disc_scale, (dx0 + dx1) / 2, (dy0 + dy1) / 2)
    place(flake, flake_scale, (fx0 + fx1) / 2, (fy0 + fy1) / 2)

    k = TGS_SIZE / DESIGN
    lottie = build_lottie(scaled(disc, k), scaled(flake, k))
    raw = json.dumps(lottie, separators=(",", ":")).encode()
    tgs = gzip.compress(raw, 9, mtime=0)
    open(os.path.join(HERE, "snowflake.tgs"), "wb").write(tgs)
    print(f"tgs {len(tgs) / 1024:.1f} KB (json {len(raw) / 1024:.1f} KB)")

    write_previews(disc, flake)
    if os.environ.get("SKIP_VIDEO") != "1":
        write_webm(disc, flake)
        write_gif(disc, flake)

    cleanup()


def cleanup():
    """Drop the frame dumps and trace temporaries after a successful build."""
    for name in ("_preview", "_frames_vec"):
        shutil.rmtree(os.path.join(HERE, name), ignore_errors=True)
    for name in ("_disc.pbm", "_disc.svg", "_flake.pbm", "_flake.svg"):
        try:
            os.remove(os.path.join(HERE, name))
        except FileNotFoundError:
            pass


if __name__ == "__main__":
    main()
