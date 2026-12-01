"""Pupdoku 4.0 art: key the flat green #00FF00 background out of the generated
painted pups (art/painted/raw/*.png) -> trimmed, centred RGBA PNGs at @1x/@2x/@3x
in the asset catalog. Green despill keeps fur edges clean."""
import json, os, sys
import numpy as np
from PIL import Image, ImageFilter

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RAW = os.path.join(ROOT, "art", "painted", "raw")
CAT = os.path.join(ROOT, "Pupdoku", "Resources", "Assets.xcassets")


def key(path):
    im = np.asarray(Image.open(path).convert("RGB")).astype(np.float32)
    r, g, b = im[..., 0], im[..., 1], im[..., 2]
    # how "green-screen" a pixel is: green dominance over the stronger of red/blue
    dom = g - np.maximum(r, b)
    alpha = np.clip(1.0 - (dom - 40.0) / 90.0, 0, 1)          # dom<=40 opaque, >=130 clear
    # despill: clamp green to the max of red/blue where it dominates
    g2 = np.where(dom > 0, np.maximum(r, b) + np.clip(dom, 0, 0) , g)
    out = np.dstack([r, np.minimum(g, g2), b, alpha * 255]).astype(np.uint8)
    img = Image.fromarray(out, "RGBA")
    a = img.getchannel("A").filter(ImageFilter.MinFilter(3)).filter(ImageFilter.GaussianBlur(0.6))
    img.putalpha(a)
    return img


def square_trim(img, margin=0.04):
    box = img.getchannel("A").point(lambda v: 255 if v > 24 else 0).getbbox()
    img = img.crop(box)
    side = int(max(img.size) * (1 + 2 * margin))
    canvas = Image.new("RGBA", (side, side), (0, 0, 0, 0))
    canvas.paste(img, ((side - img.width) // 2, (side - img.height) // 2), img)
    return canvas


def write_imageset(folder, name, img, base):
    d = os.path.join(CAT, folder, f"{name}.imageset")
    os.makedirs(d, exist_ok=True)
    for f in os.listdir(d):
        if f != "Contents.json":
            os.remove(os.path.join(d, f))
    images = []
    for scale in (1, 2, 3):
        fn = f"{name}@{scale}x.png"
        img.resize((base * scale, base * scale), Image.LANCZOS).save(os.path.join(d, fn), optimize=True)
        images.append({"idiom": "universal", "filename": fn, "scale": f"{scale}x"})
    json.dump({"images": images, "info": {"author": "xcode", "version": 1}}, open(os.path.join(d, "Contents.json"), "w"), indent=2)


if __name__ == "__main__":
    breeds = ["corgi", "husky", "pug", "dalmatian", "golden", "shiba", "beagle", "poodle", "dachshund"]
    for b in breeds:
        img = square_trim(key(os.path.join(RAW, f"{b}.png")))
        img.save(os.path.join(ROOT, "art", "painted", f"{b}.png"))
        write_imageset("Breeds", f"breed_{b}", img, 120)
        print("ok", b, img.size)
    # Corgi host mascot poses (Home, board header, win scene, mistakes)
    for m in ["mascot_wave", "mascot_cheer", "mascot_think"]:
        img = square_trim(key(os.path.join(RAW, f"{m}.png")))
        img.save(os.path.join(ROOT, "art", "painted", f"{m}.png"))
        write_imageset("Mascot", m, img, 200)
        print("ok", m)
    os.makedirs(os.path.join(CAT, "Mascot"), exist_ok=True)
    json.dump({"info": {"author": "xcode", "version": 1}}, open(os.path.join(CAT, "Mascot", "Contents.json"), "w"), indent=2)
    # App icon: full-bleed 1024, no alpha (App Store rejects icons with transparency)
    icon = Image.open(os.path.join(RAW, "icon.png")).convert("RGB").resize((1024, 1024), Image.LANCZOS)
    icon.save(os.path.join(CAT, "AppIcon.appiconset", "AppIcon.png"), optimize=True)
    icon.save(os.path.join(ROOT, "art", "painted", "icon_1024.png"))
    print("ok icon")
