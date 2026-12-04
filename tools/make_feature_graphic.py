"""Renders the Google Play feature graphic (1024 x 500) to store/feature_graphic_1024x500.png.
Run from the repo root: python3 tools/make_feature_graphic.py  (needs Pillow and the Inter font)."""
import os, random
from PIL import Image, ImageDraw, ImageFont

W, H, S = 1024, 500, 3  # supersample factor
NAVY = (20, 33, 61); NAVY_DEEP = (11, 20, 38); PAPER = (247, 245, 239); GOLD = (252, 163, 17)
BLUE = (127, 179, 255); GREEN = (139, 224, 164); MUTED = (190, 200, 220)
FONT_DIR = "/usr/share/fonts/opentype/inter/"
def font(weight, size): return ImageFont.truetype(FONT_DIR + f"Inter-{weight}.otf", size * S)

img = Image.new("RGB", (W * S, H * S), NAVY)
d = ImageDraw.Draw(img)
# soft diagonal band in the background
band = Image.new("RGBA", img.size, (0, 0, 0, 0))
ImageDraw.Draw(band).polygon([(560 * S, 0), (1024 * S, 0), (1024 * S, 500 * S), (420 * S, 500 * S)], fill=NAVY_DEEP + (255,))
img.paste(band, (0, 0), band)
d = ImageDraw.Draw(img)

# ---- left: wordmark + text ----
x0, y0, t, g = 64, 118, 44, 5
for i, ch in enumerate("GRIDAVELI"):
    gold = i in (3, 4, 5)
    x = x0 + i * (t + g)
    d.rounded_rectangle([x * S, y0 * S, (x + t) * S, (y0 + t) * S], radius=8 * S, fill=GOLD if gold else PAPER)
    f = font("ExtraBold", 26)
    d.text(((x + t / 2) * S, (y0 + t / 2 + 1) * S), ch, font=f, fill=NAVY, anchor="mm")
d.text((x0 * S, 190 * S), "Word Search", font=font("Bold", 56), fill=(255, 255, 255))
d.text((x0 * S, 268 * S), "Find every word. Follow the trail.", font=font("SemiBold", 24), fill=GOLD)
d.text((x0 * S, 322 * S), "16 languages  ·  Endless puzzles  ·  Play offline", font=font("Medium", 19), fill=MUTED)

# ---- right: letter grid with found words ----
N, C = 7, 50
gx, gy = 600, 75
grid = [[None] * N for _ in range(N)]
words = {  # word: (row, col, dr, dc, colour)
    "PUZZLE": (0, 0, 0, 1, BLUE),
    "WORD": (1, 6, 1, 0, GREEN),
    "TRAIL": (1, 1, 1, 1, GOLD),
    "FIND": (6, 1, 0, 1, None),
}
for w, (r, c, dr, dc, _) in words.items():
    for i, ch in enumerate(w):
        grid[r + dr * i][c + dc * i] = ch
rnd = random.Random(7)
for r in range(N):
    for c in range(N):
        if grid[r][c] is None:
            grid[r][c] = rnd.choice("ABCDEGHKMNOPRSTUVY")

pad = 14
d.rounded_rectangle([(gx - pad) * S, (gy - pad) * S, (gx + N * C + pad) * S, (gy + N * C + pad) * S], radius=18 * S, fill=PAPER)
over = Image.new("RGBA", img.size, (0, 0, 0, 0))
od = ImageDraw.Draw(over)
def centre(r, c): return ((gx + (c + 0.5) * C) * S, (gy + (r + 0.5) * C) * S)
for w, (r, c, dr, dc, col) in words.items():
    if col is None: continue
    a, b = centre(r, c), centre(r + dr * (len(w) - 1), c + dc * (len(w) - 1))
    wd = int(C * 0.82 * S)
    od.line([a, b], fill=col + (200,), width=wd)
    for p in (a, b):
        od.ellipse([p[0] - wd / 2, p[1] - wd / 2, p[0] + wd / 2, p[1] + wd / 2], fill=col + (200,))
img.paste(over, (0, 0), over)
d = ImageDraw.Draw(img)
lf = font("Bold", 26)
for r in range(N):
    for c in range(N):
        d.text(centre(r, c), grid[r][c], font=lf, fill=NAVY, anchor="mm")
out = os.path.join(os.path.dirname(__file__), "..", "store", "feature_graphic_1024x500.png")
img.resize((W, H), Image.LANCZOS).save(out, optimize=True)
print("written", out)
