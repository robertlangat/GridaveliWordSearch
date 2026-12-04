"""Renders the legacy PNG launcher icons (API 24-25) and the 512 px Play Store icon
from the same geometry as res/drawable/ic_launcher_foreground.xml.
Run from the repo root:  python3 tools/make_icons.py   (needs Pillow)."""
import os
from PIL import Image, ImageDraw

NAVY = (20, 33, 61, 255)
PAPER = (247, 245, 239, 255)
GOLD = (252, 163, 17, 235)

def render(px, shape):
    s = 4  # supersample
    W = px * s
    img = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    if shape == "round":
        d.ellipse([0, 0, W - 1, W - 1], fill=NAVY)
    elif shape == "full":  # Play Store applies its own mask
        d.rectangle([0, 0, W - 1, W - 1], fill=NAVY)
    else:
        d.rounded_rectangle([0, 0, W - 1, W - 1], radius=W * 0.18, fill=NAVY)
    # Map the 108-unit adaptive canvas; legacy icons show the central 72 units.
    off, unit = 18, W / 72.0
    def u(v): return (v - off) * unit
    for r in range(3):
        for c in range(3):
            x, y = 26 + 20 * c, 26 + 20 * r
            d.rounded_rectangle([u(x), u(y), u(x + 16), u(y + 16)], radius=3 * unit, fill=PAPER)
    trail = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    td = ImageDraw.Draw(trail)
    w = 13 * unit
    td.line([u(34), u(34), u(74), u(74)], fill=GOLD, width=int(w))
    for p in (34, 74):
        td.ellipse([u(p) - w / 2, u(p) - w / 2, u(p) + w / 2, u(p) + w / 2], fill=GOLD)
    img = Image.alpha_composite(img, trail)
    d = ImageDraw.Draw(img)
    for p in (34, 54, 74):
        d.ellipse([u(p) - 3.5 * unit, u(p) - 3.5 * unit, u(p) + 3.5 * unit, u(p) + 3.5 * unit], fill=NAVY)
    return img.resize((px, px), Image.LANCZOS)

root = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res")
for density, px in {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}.items():
    folder = os.path.join(root, f"mipmap-{density}")
    os.makedirs(folder, exist_ok=True)
    render(px, "square").save(os.path.join(folder, "ic_launcher.png"))
    render(px, "round").save(os.path.join(folder, "ic_launcher_round.png"))
store = os.path.join(os.path.dirname(__file__), "..", "store")
os.makedirs(store, exist_ok=True)
render(512, "full").convert("RGB").save(os.path.join(store, "play_store_icon_512.png"))
print("icons written")
