"""Build store/play/ graphics for the Google Play listing from the iOS 4.0 store art.

  python android/tools/make_play_assets.py

- phone/NN_*.png: the 6.9" iOS 4.0 screenshots scaled into 1290x2580 (Play's max 2:1 ratio) on the
  cream background, so nothing is cropped.
- feature_1024x500.png: composed from the 4.0 painted assets (mascot, Fredoka title, breed row).
- icon_512.png is written by android/tools/import_ios_assets.py from the iOS AppIcon.
"""
import glob, os
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")
OUT = os.path.join(ROOT, "store", "play")
CREAM = (255, 248, 239)


def phone():
    os.makedirs(os.path.join(OUT, "phone"), exist_ok=True)
    for f in sorted(glob.glob(os.path.join(ROOT, "store", "screenshots", "4.0", "6.9", "*.png"))):
        im = Image.open(f).convert("RGB")
        W, H = 1290, 2580
        scale = min(W / im.width, H / im.height)
        im = im.resize((round(im.width * scale), round(im.height * scale)), Image.LANCZOS)
        canvas = Image.new("RGB", (W, H), CREAM)
        canvas.paste(im, ((W - im.width) // 2, (H - im.height) // 2))
        name = os.path.basename(f)
        num, _, rest = name.partition("_")
        dst = os.path.join(OUT, "phone", f"{int(num):02d}_{rest}")
        canvas.save(dst, optimize=True)
        print(dst, canvas.size)


def feature():
    """1024x500: cream-to-peach gradient, corgi mascot, Pupdoku title in Fredoka, a row of painted pups."""
    res = os.path.join(ROOT, "android", "app", "src", "main", "res")
    from PIL import ImageDraw, ImageFont
    W, H = 1024, 500
    im = Image.new("RGB", (W, H))
    top, bot = (255, 248, 239), (251, 220, 182)
    for y in range(H):
        t = y / (H - 1)
        ImageDraw.Draw(im).line([(0, y), (W, y)], fill=tuple(round(a + (b - a) * t) for a, b in zip(top, bot)))
    im = im.convert("RGBA")
    mascot = Image.open(os.path.join(res, "drawable-nodpi", "mascot_wave.webp")).convert("RGBA")
    mascot.thumbnail((400, 400), Image.LANCZOS)
    im.alpha_composite(mascot, (40, H - mascot.height - 30))
    d = ImageDraw.Draw(im)
    bold = os.path.join(res, "font", "fredoka_bold.ttf")
    semi = os.path.join(res, "font", "fredoka_semibold.ttf")
    title = ImageFont.truetype(bold, 118)
    sub = ImageFont.truetype(semi, 40)
    x = 470
    d.text((x + 4, 66), "Pupdoku", font=title, fill=(207, 122, 34))
    d.text((x, 60), "Pupdoku", font=title, fill=(242, 166, 90))
    d.text((x + 4, 200), "Puppy logic puzzles", font=sub, fill=(55, 48, 42))
    breeds = ["corgi", "husky", "pug", "dalmatian", "golden"]
    size = 96
    for i, b in enumerate(breeds):
        pup = Image.open(os.path.join(res, "drawable-nodpi", f"breed_{b}.webp")).convert("RGBA")
        pup.thumbnail((size, size), Image.LANCZOS)
        im.alpha_composite(pup, (x + i * (size + 10), 300 + (12 if i % 2 else 0)))
    dst = os.path.join(OUT, "feature_1024x500.png")
    im.convert("RGB").save(dst, optimize=True)
    print(dst, im.size)


if __name__ == "__main__":
    phone()
    feature()
