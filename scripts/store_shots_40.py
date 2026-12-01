"""Pupdoku 4.0 App Store screenshots from REAL simulator captures (shots.yml artifact).

Input : build/shots2/{0_home,1_board,2_clash,3_picker,4_win,5_themes}.png (1320x2868, iPhone Pro Max sim)
Output: store/screenshots/4.0/6.9/*.png (1320x2868) and 6.5/*.png (1242x2688): warm gradient, Fredoka caption,
        the capture in a rounded frame with a soft shadow. Run: python scripts/store_shots_40.py
"""
import os
from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "build", "shots2")
OUT = os.path.join(ROOT, "store", "screenshots", "4.0")
BOLD = os.path.join(ROOT, "Pupdoku", "Resources", "Fonts", "Fredoka-Bold.ttf")
MED = os.path.join(ROOT, "Pupdoku", "Resources", "Fonts", "Fredoka-Medium.ttf")
MASCOT = os.path.join(ROOT, "art", "painted", "mascot_wave.png")

FRAMES = [  # (capture, headline, subline, background top/bottom)
    ("1_board", "Find the hidden puppies", "One pup per row, column & color", ((255, 240, 220), (246, 190, 130))),
    ("2_clash", "Deduce, don't guess", "No two pups can touch, even diagonally", ((232, 244, 255), (150, 196, 240))),
    ("3_picker", "Grow your pack", "From a tiny 5x5 to a full 9x9 kennel", ((236, 250, 232), (160, 214, 150))),
    ("4_win", "Good dog!", "Earn Bones with every win", ((255, 236, 244), (240, 160, 196))),
    ("5_themes", "Make it yours", "Board themes, costumes & Parade Pass", ((242, 236, 255), (176, 150, 236))),
    ("0_home", "All-new look in 4.0", "Painted pups and a corgi pal", ((255, 240, 220), (246, 190, 130))),
]


def grad(w, h, top, bot):
    img = Image.new("RGB", (w, h))
    d = ImageDraw.Draw(img)
    for y in range(h):
        t = y / (h - 1)
        d.line([(0, y), (w, y)], fill=tuple(int(a + (b - a) * t) for a, b in zip(top, bot)))
    return img


def centered(d, text, font, y, w, fill, stroke=0):
    tw = d.textlength(text, font=font)
    d.text(((w - tw) / 2, y), text, font=font, fill=fill, stroke_width=stroke, stroke_fill=(255, 255, 255))


def compose(name, head, sub, colors, W=1320, H=2868):
    bg = grad(W, H, *colors).convert("RGBA")
    d = ImageDraw.Draw(bg)
    centered(d, head, ImageFont.truetype(BOLD, int(W * 0.085)), int(H * 0.045), W, (55, 48, 42), stroke=6)
    centered(d, sub, ImageFont.truetype(MED, int(W * 0.042)), int(H * 0.045 + W * 0.115), W, (95, 70, 45))
    shot = Image.open(os.path.join(SRC, name + ".png")).convert("RGBA")
    sw = int(W * 0.80)
    sh = int(shot.height * sw / shot.width)
    shot = shot.resize((sw, sh), Image.LANCZOS)
    r = int(sw * 0.11)
    mask = Image.new("L", (sw, sh), 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, sw - 1, sh - 1], radius=r, fill=255)
    x, y = (W - sw) // 2, int(H * 0.165)
    # bezel + shadow
    pad = int(sw * 0.025)
    sh_layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    ImageDraw.Draw(sh_layer).rounded_rectangle([x - pad, y - pad + 24, x + sw + pad, y + sh + pad + 24], radius=r + pad,
                                               fill=(90, 50, 20, 110))
    bg.alpha_composite(sh_layer.filter(ImageFilter.GaussianBlur(30)))
    ImageDraw.Draw(bg).rounded_rectangle([x - pad, y - pad, x + sw + pad, y + sh + pad], radius=r + pad, fill=(40, 34, 30))
    bg.paste(shot, (x, y), mask)
    if name == "1_board":
        m = Image.open(MASCOT).convert("RGBA")
        ms = int(W * 0.30)
        m = m.resize((ms, ms), Image.LANCZOS)
        bg.alpha_composite(m, (W - ms - int(W * 0.01), H - ms - int(H * 0.01)))
    return bg.convert("RGB")


def main():
    for i, (name, head, sub, colors) in enumerate(FRAMES, 1):
        img = compose(name, head, sub, colors)
        for folder, size in (("6.9", (1320, 2868)), ("6.5", (1242, 2688))):
            d = os.path.join(OUT, folder)
            os.makedirs(d, exist_ok=True)
            img.resize(size, Image.LANCZOS).save(os.path.join(d, f"{i}_{name.split('_', 1)[1]}.png"), optimize=True)
        print("ok", name)


if __name__ == "__main__":
    main()
