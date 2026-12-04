"""Copies the iOS 4.0 art, fonts and audio into Android resources (run from the repo root).

  python android/tools/import_ios_assets.py

Painted pups + mascot -> drawable-nodpi WebP (lossless), costume SVGs -> VectorDrawables,
Fredoka -> res/font, WAVs -> res/raw, AppIcon -> launcher mipmaps + Play 512 icon.
Re-run it whenever the iOS art changes; outputs are committed.
"""
import pathlib, re, shutil, sys
from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parents[2]
IOS = ROOT / "Pupdoku" / "Resources"
XC = IOS / "Assets.xcassets"
RES = ROOT / "android" / "app" / "src" / "main" / "res"


def out(sub):
    d = RES / sub
    d.mkdir(parents=True, exist_ok=True)
    return d


def webp(src, dst, size=None):
    im = Image.open(src).convert("RGBA")
    if size and im.size[0] != size:
        im = im.resize((size, size), Image.LANCZOS)
    im.save(dst, "WEBP", lossless=True, quality=100, method=4)


def svg_to_vector(svg):
    import xml.etree.ElementTree as ET
    root = ET.fromstring(svg)
    vb = root.get("viewBox", "0 0 240 240").split()
    lines = ['<?xml version="1.0" encoding="utf-8"?>',
             '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
             f'    android:width="{vb[2]}dp" android:height="{vb[3]}dp"',
             f'    android:viewportWidth="{vb[2]}" android:viewportHeight="{vb[3]}">']
    for el in root:
        tag = el.tag.split("}")[-1]
        a = el.attrib
        f = lambda k: float(a.get(k, 0))
        if tag == "path":
            d = a["d"]
        elif tag in ("circle", "ellipse"):
            cx, cy = f("cx"), f("cy")
            rx = f("r") if tag == "circle" else f("rx")
            ry = f("r") if tag == "circle" else f("ry")
            d = f"M{cx - rx},{cy} a{rx},{ry} 0 1,0 {2 * rx},0 a{rx},{ry} 0 1,0 {-2 * rx},0 Z"
        elif tag == "rect":
            x, y, w, h, r = f("x"), f("y"), f("width"), f("height"), f("rx")
            r = min(r, w / 2, h / 2)
            d = (f"M{x + r},{y} h{w - 2 * r} a{r},{r} 0 0,1 {r},{r} v{h - 2 * r} a{r},{r} 0 0,1 {-r},{r} "
                 f"h{-(w - 2 * r)} a{r},{r} 0 0,1 {-r},{-r} v{-(h - 2 * r)} a{r},{r} 0 0,1 {r},{-r} Z")
        else:
            continue
        attrs = [f'android:pathData="{d}"']
        fill = a.get("fill", "#000000")
        if fill != "none":
            attrs.append(f'android:fillColor="{fill}"')
        if "stroke" in a:
            attrs += [f'android:strokeColor="{a["stroke"]}"', f'android:strokeWidth="{a.get("stroke-width", "1")}"']
            if "stroke-linecap" in a: attrs.append(f'android:strokeLineCap="{a["stroke-linecap"]}"')
            if "stroke-linejoin" in a: attrs.append(f'android:strokeLineJoin="{a["stroke-linejoin"]}"')
        if "opacity" in a:
            attrs.append(f'android:fillAlpha="{a["opacity"]}"')
        path = "<path " + " ".join(attrs) + "/>"
        m = re.match(r"rotate\(([-\d.]+) ([-\d.]+) ([-\d.]+)\)", a.get("transform", ""))
        if m:
            path = (f'<group android:rotation="{m.group(1)}" android:pivotX="{m.group(2)}" android:pivotY="{m.group(3)}">'
                    + path + "</group>")
        lines.append("    " + path)
    lines.append("</vector>")
    return "\n".join(lines) + "\n"


def main():
    nodpi = out("drawable-nodpi")
    for f in sorted(XC.glob("Breeds/*/*@3x.png")):
        webp(f, nodpi / (f.name.replace("@3x.png", ".webp")))
    for f in sorted(XC.glob("Mascot/*/*@3x.png")):
        webp(f, nodpi / (f.name.replace("@3x.png", ".webp")), 480)
    # Costumes: the SVGs use only path/circle/ellipse/rect, so convert them to VectorDrawables (crisp, tiny).
    vec = out("drawable")
    for svg in sorted(XC.glob("Costumes/*/*.svg")):
        (vec / (svg.stem + ".xml")).write_text(svg_to_vector(svg.read_text(encoding="utf-8")), encoding="utf-8")
    font = out("font")
    for f in sorted((IOS / "Fonts").glob("Fredoka-*.ttf")):
        shutil.copy(f, font / f.name.lower().replace("-", "_"))
    raw = out("raw")
    for f in sorted((IOS / "Audio").glob("*.wav")):
        shutil.copy(f, raw / ("sfx_" + f.name if f.stem != "music" else "music_loop.wav"))
    icon = Image.open(XC / "AppIcon.appiconset" / "AppIcon.png").convert("RGB")
    for dens, px in {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}.items():
        d = out(f"mipmap-{dens}")
        sq = icon.resize((px, px), Image.LANCZOS)
        sq.save(d / "ic_launcher.png")
        mask = Image.new("L", (px * 4, px * 4), 0)
        from PIL import ImageDraw
        ImageDraw.Draw(mask).ellipse((0, 0, px * 4 - 1, px * 4 - 1), fill=255)
        rnd = sq.convert("RGBA"); rnd.putalpha(mask.resize((px, px), Image.LANCZOS))
        rnd.save(d / "ic_launcher_round.png")
    play = ROOT / "store" / "play"
    play.mkdir(parents=True, exist_ok=True)
    icon.resize((512, 512), Image.LANCZOS).save(play / "icon_512.png")
    print("done")


if __name__ == "__main__":
    sys.exit(main())
