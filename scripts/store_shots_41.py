"""Pupdoku 4.0.1 App Store screenshots: built to convert from search results.

Why a new set (2026-12-08): Pupdoku got 50-160 impressions a day but 1-4 page views and ~0 downloads, in a
search page full of rainbow "dog sudoku" clones. The first three frames are what people see in search, so:
  * one saturated brand colour (Parade purple) instead of pastels, so the set stands out as a block;
  * captions 2-3x larger, readable at thumbnail size;
  * frames 1-2 show the board itself, zoomed, not a whole phone;
  * frame 3 carries the differentiator competitors' 1-star reviews ask for: no ads during a puzzle.

Input : build/shots2/{0_home,1_board,2_clash,3_picker,4_win,5_themes}.png (1320x2868 real simulator captures,
        from .github/workflows/shots.yml / DemoMode).
Output: store/screenshots/4.0.1/6.9/*.png (1320x2868) and 6.5/*.png (1242x2688).
"""
import os

from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "build", "shots2")
OUT = os.path.join(ROOT, "store", "screenshots", "4.0.1")
BOLD = os.path.join(ROOT, "Pupdoku", "Resources", "Fonts", "Fredoka-Bold.ttf")
SEMI = os.path.join(ROOT, "Pupdoku", "Resources", "Fonts", "Fredoka-SemiBold.ttf")
MASCOT = {k: os.path.join(ROOT, "art", "painted", f"mascot_{k}.png") for k in ("wave", "cheer", "think")}

W, H = 1320, 2868
TOP, BOT = (112, 64, 214), (62, 30, 150)       # Parade purple, the icon's background
YELLOW = (255, 214, 74)
BOARD_BOX = (45, 367, 1274, 1597)              # board card inside the 1320x2868 game captures

# (capture, headline lines, highlighted line index, subline, layout, mascot)
FRAMES = [
    ("1_board", ["Find the", "hidden puppies"], 1, "One pup per row, column & color", "board", "wave"),
    ("2_clash", ["Pups can't", "touch!"], 1, "Not even diagonally. Pure logic, no luck", "board", "think"),
    ("3_picker", ["No ads", "mid-puzzle"], 0, "A new Daily Puzzle and 5 board sizes", "phone", None),
    ("4_win", ["Good dog!"], 0, "Earn Bones and unlock painted pups", "phone", None),
    ("5_themes", ["Make it", "yours"], 1, "Board themes, costumes & events", "phone", None),
    ("0_home", ["Cozy brain", "break"], 1, "Free to play, works offline, iCloud sync", "phone", None),
]


def font(path, size):
    try:
        return ImageFont.truetype(path, size)
    except OSError:
        return ImageFont.truetype(BOLD, size)


def background():
    img = Image.new("RGB", (W, H))
    d = ImageDraw.Draw(img)
    for y in range(H):
        t = y / (H - 1)
        d.line([(0, y), (W, y)], fill=tuple(int(a + (b - a) * t) for a, b in zip(TOP, BOT)))
    # soft radial glow behind the content, like the icon
    glow = Image.new("L", (W, H), 0)
    ImageDraw.Draw(glow).ellipse([-200, 700, W + 200, 2500], fill=90)
    glow = glow.filter(ImageFilter.GaussianBlur(260))
    img = Image.composite(Image.new("RGB", (W, H), (150, 100, 240)), img, glow)
    # faint paw prints
    d = ImageDraw.Draw(img, "RGBA")
    for (x, y, s) in [(110, 2500, 60), (1180, 640, 50), (1210, 2380, 44), (90, 760, 40)]:
        d.ellipse([x - s, y - s * 0.8, x + s, y + s * 0.8], fill=(255, 255, 255, 18))
        for dx, dy in [(-0.9, -1.3), (-0.3, -1.7), (0.3, -1.7), (0.9, -1.3)]:
            r = s * 0.32
            cx, cy = x + dx * s, y + dy * s
            d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=(255, 255, 255, 18))
    return img


def centered(d, text, f, y, fill, stroke=0, stroke_fill=(0, 0, 0)):
    tw = d.textlength(text, font=f)
    d.text(((W - tw) / 2, y), text, font=f, fill=fill, stroke_width=stroke, stroke_fill=stroke_fill)


def headline(img, lines, hi, sub):
    d = ImageDraw.Draw(img)
    big = font(BOLD, 172 if len(lines) > 1 else 196)
    y = 150
    for i, line in enumerate(lines):
        while d.textlength(line, font=big) > W - 120:
            big = font(BOLD, big.size - 6)
        centered(d, line, big, y, YELLOW if i == hi else (255, 255, 255), stroke=6, stroke_fill=(50, 22, 110))
        y += int(big.size * 1.02)
    f = font(SEMI, 62)
    while d.textlength(sub, font=f) > W - 140:
        f = font(SEMI, f.size - 2)
    centered(d, sub, f, y + 26, (236, 226, 255))
    return y + 26 + f.size + 70


def shadowed(img, layer, x, y, radius, blur=40, off=30, alpha=120):
    sh = Image.new("RGBA", img.size, (0, 0, 0, 0))
    m = Image.new("L", layer.size, 0)
    ImageDraw.Draw(m).rounded_rectangle([0, 0, layer.width - 1, layer.height - 1], radius=radius, fill=alpha)
    sh.paste((20, 6, 50, 255), (x, y + off), m)
    sh = sh.filter(ImageFilter.GaussianBlur(blur))
    img.alpha_composite(sh)
    mask = Image.new("L", layer.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, layer.width - 1, layer.height - 1], radius=radius, fill=255)
    img.paste(layer, (x, y), mask)


def mascot(img, kind, height, x, y):
    m = Image.open(MASCOT[kind]).convert("RGBA")
    m = m.resize((int(m.width * height / m.height), height), Image.LANCZOS)
    img.alpha_composite(m, (x, y))


def frame(cap, lines, hi, sub, layout, pup):
    img = background().convert("RGBA")
    top = headline(img, lines, hi, sub)
    shot = Image.open(os.path.join(SRC, cap + ".png")).convert("RGBA")
    if layout == "board":
        board = shot.crop(BOARD_BOX)
        bw = W - 70
        board = board.resize((bw, int(board.height * bw / board.width)), Image.LANCZOS)
        y = top + 110
        shadowed(img, board, (W - bw) // 2, y, radius=70)
        # mascot sitting on the lower edge, looking up at the board
        mascot(img, pup, 700, W - 640, min(H - 720, y + board.height - 150))
        chips = ["Daily Puzzle", "5x5 to 9x9"] if cap == "1_board" else ["Undo & hints", "Relaxed, no-fail play"]
        d = ImageDraw.Draw(img)
        f = font(SEMI, 60)
        cx, cy = 70, min(H - 330, y + board.height + 150)
        for c in chips:
            tw = d.textlength(c, font=f)
            d.rounded_rectangle([cx, cy, cx + tw + 80, cy + 104], radius=52, fill=(255, 255, 255, 235))
            d.text((cx + 40, cy + 20), c, font=f, fill=(84, 44, 170))
            cy += 130
    else:
        # whole phone, large, bleeding off the bottom edge
        sw = 1040
        s = shot.resize((sw, int(shot.height * sw / shot.width)), Image.LANCZOS)
        bez = 26
        phone = Image.new("RGBA", (sw + bez * 2, s.height + bez * 2), (34, 26, 44, 255))
        m = Image.new("L", s.size, 0)
        ImageDraw.Draw(m).rounded_rectangle([0, 0, s.width - 1, s.height - 1], radius=120, fill=255)
        phone.paste(s, (bez, bez), m)
        shadowed(img, phone, (W - phone.width) // 2, top + 10, radius=140)
    return img.convert("RGB")


def main():
    for i, (cap, lines, hi, sub, layout, pup) in enumerate(FRAMES, 1):
        img = frame(cap, lines, hi, sub, layout, pup)
        for size, folder in (((1320, 2868), "6.9"), ((1242, 2688), "6.5")):
            d = os.path.join(OUT, folder)
            os.makedirs(d, exist_ok=True)
            img.resize(size, Image.LANCZOS).save(os.path.join(d, f"{i}_{cap.split('_', 1)[1]}.png"), optimize=True)
        print("frame", i, cap)


if __name__ == "__main__":
    main()
