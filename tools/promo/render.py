"""Gridaveli Word Search — 31 s YouTube promo, 1920x1080 @ 30 fps.
Usage: python3 render.py [scene_index ...]   (no args = all scenes)
       python3 render.py --stills            (key frames as PNG for review)"""
import json, math, os, subprocess, sys
from PIL import Image, ImageDraw, ImageFont

W, H, FPS = 1920, 1080, 30
OUT = os.path.dirname(os.path.abspath(__file__))
NAVY = (20, 33, 61); NAVY_DEEP = (11, 20, 38); PAPER = (247, 245, 239); GOLD = (252, 163, 17)
INK = (17, 17, 17); MUTED = (190, 200, 220); WHITE = (255, 255, 255); CHIP = (233, 230, 220)
FOUND = [(127, 179, 255), (255, 184, 107), (139, 224, 164), (245, 154, 201), (195, 166, 255), (127, 219, 218), (255, 224, 122), (255, 156, 143)]
HINT = (217, 72, 15)
DATA = json.load(open(os.path.join(OUT, "puzzles.json"), encoding="utf-8"))

_fonts = {}
def F(weight, size):
    k = (weight, size)
    if k not in _fonts:
        _fonts[k] = ImageFont.truetype(f"/usr/share/fonts/opentype/inter/Inter-{weight}.otf", size)
    return _fonts[k]

def clamp(x, a=0.0, b=1.0): return max(a, min(b, x))
def ease_out(x): x = clamp(x); return 1 - (1 - x) ** 3
def ease_in_out(x): x = clamp(x); return 3 * x * x - 2 * x * x * x
def back_out(x):
    x = clamp(x); c1, c3 = 1.70158, 2.70158
    return 1 + c3 * (x - 1) ** 3 + c1 * (x - 1) ** 2
def span(t, a, b): return clamp((t - a) / (b - a)) if b > a else float(t >= a)

def background():
    img = Image.new("RGBA", (W, H), NAVY + (255,))
    d = ImageDraw.Draw(img)
    d.polygon([(1050, 0), (W, 0), (W, H), (820, H)], fill=NAVY_DEEP + (255,))
    return img

def text(img, xy, s, font, fill, alpha=1.0, anchor="la"):
    if alpha <= 0: return
    layer = Image.new("RGBA", img.size, (0, 0, 0, 0))
    ImageDraw.Draw(layer).text(xy, s, font=font, fill=fill + (int(255 * alpha),), anchor=anchor)
    img.alpha_composite(layer)

def capsule(d, a, b, w, fill=None, outline=None, width=0):
    """Rounded segment from a to b with thickness w."""
    (x1, y1), (x2, y2) = a, b
    ang = math.atan2(y2 - y1, x2 - x1); r = w / 2
    nx, ny = -math.sin(ang) * r, math.cos(ang) * r
    pts = []
    for i in range(13):  # semicircle around b
        t = ang - math.pi / 2 + math.pi * i / 12
        pts.append((x2 + math.cos(t) * r, y2 + math.sin(t) * r))
    for i in range(13):  # semicircle around a
        t = ang + math.pi / 2 + math.pi * i / 12
        pts.append((x1 + math.cos(t) * r, y1 + math.sin(t) * r))
    d.polygon(pts, fill=fill, outline=outline, width=width)

def wordmark(img, x, y, tile, progress=1.0, alpha=1.0):
    d = ImageDraw.Draw(img)
    g = tile * 0.12
    for i, ch in enumerate("GRIDAVELI"):
        p = span(progress * 1.0, i * 0.07, i * 0.07 + 0.35)
        if p <= 0: continue
        yy = y - (1 - back_out(p)) * tile * 1.2
        gold = i in (3, 4, 5)
        xx = x + i * (tile + g)
        a = int(255 * alpha * clamp(p * 2))
        layer = Image.new("RGBA", img.size, (0, 0, 0, 0)); ld = ImageDraw.Draw(layer)
        ld.rounded_rectangle([xx, yy, xx + tile, yy + tile], radius=tile * 0.18, fill=(GOLD if gold else PAPER) + (a,))
        ld.text((xx + tile / 2, yy + tile / 2 + 2), ch, font=F("ExtraBold", int(tile * 0.58)), fill=NAVY + (a,), anchor="mm")
        img.alpha_composite(layer)
    return x + 9 * tile + 8 * g

# ---------------------------------------------------------------- board drawing
def placement_cells(pl):
    return [(pl["r"] + pl["dr"] * i, pl["c"] + pl["dc"] * i) for i in range(len(pl["w"]))]

def draw_board(img, pz, ox, oy, cell, found=None, sel=None, finger=None, hint=None, alpha=1.0, letter_weight="SemiBold"):
    """found: {placement index: pop 0..1}; sel: list of cells; hint: (index, stage, pulse)."""
    n = pz["size"]; found = found or {}
    layer = Image.new("RGBA", img.size, (0, 0, 0, 0)); d = ImageDraw.Draw(layer)
    a = int(255 * alpha)
    size = n * cell
    d.rounded_rectangle([ox, oy, ox + size, oy + size], radius=max(6, cell * 0.25), fill=(255, 255, 255, a), outline=(218, 214, 202, a), width=2)
    for i in range(1, n):
        p = i * cell
        d.line([(ox + p, oy + 2), (ox + p, oy + size - 2)], fill=(232, 229, 220, a), width=1)
        d.line([(ox + 2, oy + p), (ox + size - 2, oy + p)], fill=(232, 229, 220, a), width=1)
    def ctr(rc): return (ox + (rc[1] + 0.5) * cell, oy + (rc[0] + 0.5) * cell)
    pls = pz["placements"]
    over = Image.new("RGBA", img.size, (0, 0, 0, 0)); od = ImageDraw.Draw(over)
    for idx, pop in found.items():
        cells = placement_cells(pls[idx]); col = FOUND[idx % len(FOUND)]
        w = cell * 0.84 * (1 + 0.18 * math.sin(math.pi * clamp(pop)))
        capsule(od, ctr(cells[0]), ctr(cells[-1]), w, fill=col + (int(170 * alpha),))
        capsule(od, ctr(cells[0]), ctr(cells[-1]), w, outline=(40, 40, 40, int(120 * alpha)), width=2)
    if sel:
        capsule(od, ctr(sel[0]), ctr(sel[-1]), cell * 0.84, fill=NAVY + (int(45 * alpha),))
        capsule(od, ctr(sel[0]), ctr(sel[-1]), cell * 0.84, outline=NAVY + (int(230 * alpha),), width=4)
    if hint:
        idx, stage, pulse = hint
        pl = pls[idx]; c = ctr((pl["r"], pl["c"]))
        r1 = cell * 0.5
        od.ellipse([c[0] - r1, c[1] - r1, c[0] + r1, c[1] + r1], fill=HINT + (int(60 * pulse * alpha),))
        r2 = cell * (0.36 + 0.12 * pulse)
        od.ellipse([c[0] - r2, c[1] - r2, c[0] + r2, c[1] + r2], outline=HINT + (int(255 * pulse * alpha),), width=5)
        if stage >= 2:
            ux, uy = pl["dc"], pl["dr"]; ln = math.hypot(ux, uy); ux, uy = ux / ln, uy / ln
            s = (c[0] + ux * cell * 0.45, c[1] + uy * cell * 0.45); tip = (c[0] + ux * cell * 1.7, c[1] + uy * cell * 1.7)
            col = HINT + (int(255 * pulse * alpha),)
            od.line([s, tip], fill=col, width=7)
            bx, by = tip[0] - ux * cell * 0.4, tip[1] - uy * cell * 0.4; px, py = -uy * cell * 0.28, ux * cell * 0.28
            od.line([tip, (bx + px, by + py)], fill=col, width=7); od.line([tip, (bx - px, by - py)], fill=col, width=7)
    layer.alpha_composite(over)
    d = ImageDraw.Draw(layer)
    f = F(letter_weight, max(8, int(cell * 0.52)))
    selset = set(sel or [])
    for r in range(n):
        for c in range(n):
            x, y = ctr((r, c))
            d.text((x, y), pz["letters"][r * n + c], font=f, fill=INK + (a,), anchor="mm")
            if (r, c) in selset:
                d.line([(x - cell * 0.22, y + cell * 0.33), (x + cell * 0.22, y + cell * 0.33)], fill=NAVY + (a,), width=3)
    if finger:
        fx, fy = finger
        d.ellipse([fx - 30, fy - 26, fx + 30, fy + 34], fill=(0, 0, 0, int(50 * alpha)))
        d.ellipse([fx - 26, fy - 28, fx + 26, fy + 24], fill=(255, 255, 255, int(200 * alpha)), outline=(80, 80, 80, int(160 * alpha)), width=2)
    img.alpha_composite(layer)
    return ctr

# ---------------------------------------------------------------- phone UI
PHONE_W, PHONE_H = 500, 1000

def phone(img, x, y, pz, found, sel=None, finger_p=None, hint=None, hints_left=3, hint_pressed=0.0):
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([x + 10, y + 16, x + PHONE_W + 10, y + PHONE_H + 16], radius=64, fill=(0, 0, 0, 90))
    d.rounded_rectangle([x, y, x + PHONE_W, y + PHONE_H], radius=64, fill=(28, 28, 32, 255))
    sx, sy, sw, sh = x + 16, y + 16, PHONE_W - 32, PHONE_H - 32
    d.rounded_rectangle([sx, sy, sx + sw, sy + sh], radius=50, fill=PAPER + (255,))
    d.ellipse([x + PHONE_W / 2 - 9, sy + 14, x + PHONE_W / 2 + 9, sy + 32], fill=(28, 28, 32, 255))
    pad = 26
    d.text((sx + pad + 34, sy + 62), "Level 8", font=F("Bold", 30), fill=INK)
    d.text((sx + pad + 34, sy + 100), "7 × 7 · English", font=F("Regular", 19), fill=(90, 90, 90))
    d.line([(sx + pad, sy + 80), (sx + pad + 14, sy + 68)], fill=INK, width=4)
    d.line([(sx + pad, sy + 80), (sx + pad + 14, sy + 92)], fill=INK, width=4)
    total = len(pz["placements"]); nf = len(found)
    d.text((sx + pad, sy + 160), f"{nf} of {total} words", font=F("SemiBold", 21), fill=INK)
    bw, bh = 214, 48
    bx, by = sx + sw - pad - bw, sy + 146
    press = math.sin(math.pi * clamp(hint_pressed))
    d.rounded_rectangle([bx, by, bx + bw, by + bh], radius=24, fill=tuple(int(c * (1 - 0.25 * press) + GOLD[i] * 0.25 * press) for i, c in enumerate((220, 226, 240))))
    d.ellipse([bx + 18, by + 14, bx + 34, by + 30], outline=NAVY, width=3); d.line([(bx + 32, by + 28), (bx + 39, by + 35)], fill=NAVY, width=3)
    d.text((bx + 48, by + bh / 2), f"Letter Trail · {hints_left}", font=F("SemiBold", 19), fill=NAVY, anchor="lm")
    d.rounded_rectangle([sx + pad, sy + 212, sx + sw - pad, sy + 220], radius=4, fill=(220, 217, 207))
    d.rounded_rectangle([sx + pad, sy + 212, sx + pad + (sw - 2 * pad) * nf / total, sy + 220], radius=4, fill=NAVY)
    cell = (sw - 2 * pad) / pz["size"]
    ox, oy = sx + pad, sy + 248
    finger = None
    if sel and finger_p is not None:
        a, b = sel
        finger = (ox + (a[1] + (b[1] - a[1]) * finger_p + 0.5) * cell, oy + (a[0] + (b[0] - a[0]) * finger_p + 0.5) * cell + 10)
    sel_cells = None
    if sel:
        a, b = sel
        L = max(abs(b[0] - a[0]), abs(b[1] - a[1]))
        k = int(round(finger_p * L)) if finger_p is not None else L
        dr = (b[0] > a[0]) - (b[0] < a[0]); dc = (b[1] > a[1]) - (b[1] < a[1])
        sel_cells = [(a[0] + dr * i, a[1] + dc * i) for i in range(k + 1)]
    draw_board(img, pz, ox, oy, cell, found=found, sel=sel_cells, finger=finger, hint=hint)
    # word chips
    d = ImageDraw.Draw(img)
    d.text((sx + pad, oy + sw - 2 * pad + 26), "Words", font=F("SemiBold", 19), fill=(60, 60, 60))
    cx, cy = sx + pad, oy + sw - 2 * pad + 62
    for i, pl in enumerate(pz["placements"]):
        isf = i in found
        f = F("SemiBold" if not isf else "Regular", 22)
        tw = d.textlength(pl["w"], font=f) + (30 if isf else 0) + 34
        if cx + tw > sx + sw - pad: cx = sx + pad; cy += 56
        col = FOUND[i % len(FOUND)] if isf else CHIP
        d.rounded_rectangle([cx, cy, cx + tw, cy + 44], radius=22, fill=col)
        tx = cx + 17
        if isf:
            d.line([(tx, cy + 23), (tx + 7, cy + 30), (tx + 19, cy + 15)], fill=INK, width=3); tx += 30
        d.text((tx, cy + 22), pl["w"], font=f, fill=INK, anchor="lm")
        if isf:
            wl = d.textlength(pl["w"], font=f)
            d.line([(tx - 2, cy + 23), (tx + wl + 2, cy + 23)], fill=INK, width=2)
        cx += tw + 10

def caption(img, t, lines, x=150, y=360, start=0.1):
    a = ease_out(span(t, start, start + 0.5))
    off = (1 - a) * 30
    big, small = lines[0], lines[1:] if len(lines) > 1 else []
    text(img, (x, y + off), big[0], F("Bold", 76), WHITE, a)
    if len(big) > 1: text(img, (x, y + 92 + off), big[1], F("Bold", 76), GOLD, a)
    yy = y + (200 if len(big) > 1 else 110)
    for i, s in enumerate(small):
        aa = ease_out(span(t, start + 0.35 + i * 0.12, start + 0.85 + i * 0.12))
        text(img, (x, yy + i * 50 + (1 - aa) * 20), s, F("Medium", 34), MUTED, aa)

def fade_edges(img, t, dur, fin=0.25, fout=0.25):
    k = min(span(t, 0, fin) if fin else 1, 1 - span(t, dur - fout, dur) if fout else 1)
    if k >= 1: return img
    veil = Image.new("RGBA", img.size, NAVY + (int(255 * (1 - k)),))
    img.alpha_composite(veil); return img

# ---------------------------------------------------------------- scenes
PLAY = DATA["play"]
IDX = {pl["w"]: i for i, pl in enumerate(PLAY["placements"])}
def ends(word):
    pl = PLAY["placements"][IDX[word]]; c = placement_cells(pl); return c[0], c[-1]
PX, PY = 1180, 40

def s_intro(t, dur):
    img = background()
    tile = 120; total = 9 * tile + 8 * tile * 0.12
    wordmark(img, (W - total) / 2, 330, tile, progress=t / 1.1)
    a = ease_out(span(t, 1.15, 1.7))
    text(img, (W / 2, 560 + (1 - a) * 20), "Word Search", F("Bold", 92), WHITE, a, anchor="mm")
    a2 = ease_out(span(t, 1.6, 2.2))
    text(img, (W / 2, 660 + (1 - a2) * 20), "Find every word. Follow the trail.", F("SemiBold", 42), GOLD, a2, anchor="mm")
    return fade_edges(img, t, dur, fin=0.0)

PLAY_SEQ = ["VALLEY", "LAKE", "SALT", "COW"]
def s_play(t, dur):
    img = background()
    caption(img, t, [("Drag across letters", "to find hidden words"), "Across, down, diagonal", "and backwards"])
    slide = ease_out(span(t, 0, 0.7))
    x = PX + (1 - slide) * 900
    found = {}; sel = None; fp = None
    t0 = 0.9; step = 1.35
    for i, w in enumerate(PLAY_SEQ):
        ts = t0 + i * step
        if t >= ts + 0.85: found[IDX[w]] = span(t, ts + 0.85, ts + 1.25)
        elif t >= ts: sel = ends(w); fp = ease_in_out(span(t, ts + 0.1, ts + 0.8))
    phone(img, x, PY, PLAY, found, sel=sel, finger_p=fp)
    return fade_edges(img, t, dur)

def s_hint(t, dur):
    img = background()
    caption(img, t, [("Stuck? Follow the", "Letter Trail"), "1st hint: where the word starts", "2nd hint: which way it runs"])
    found = {IDX[w]: 1.0 for w in PLAY_SEQ}
    hint = None; hl = 3; press = 0.0; sel = None; fp = None
    if 0.6 <= t < 2.4:
        press = span(t, 0.6, 0.9); hl = 2
        hint = (IDX["DEER"], 1, 0.35 + 0.65 * abs(math.sin((t - 0.6) * math.pi / 0.42)))
    elif 2.4 <= t < 3.6:
        press = span(t, 2.4, 2.7); hl = 1
        hint = (IDX["DEER"], 2, 0.35 + 0.65 * abs(math.sin((t - 2.4) * math.pi / 0.42)))
    elif t >= 3.6:
        hl = 1
        if t < 4.35: sel = ends("DEER"); fp = ease_in_out(span(t, 3.65, 4.3))
        else: found[IDX["DEER"]] = span(t, 4.35, 4.7)
    if t < 0.6: hl = 3
    phone(img, PX, PY, PLAY, found, sel=sel, finger_p=fp, hint=hint, hints_left=hl, hint_pressed=press)
    return fade_edges(img, t, dur)

def s_grow(t, dur):
    img = background()
    caption(img, t, [("Endless levels,", "5×5 to 15×15"), "Diagonals and backward words", "unlock as you improve"])
    sizes = DATA["sizes"]; per = (dur - 0.4) / len(sizes)
    i = min(len(sizes) - 1, int(t / per)); lt = t - i * per
    pz = sizes[i]; n = pz["size"]
    box = 760; cell = box / n
    k = back_out(span(lt, 0, 0.35))
    s = 0.86 + 0.14 * k
    cx, cy = 1430, 540
    bw = box * s
    found = {j: 1.0 for j in range(0, len(pz["placements"]), 2)}
    draw_board(img, pz, cx - bw / 2, cy - bw / 2, cell * s, found=found, alpha=clamp(span(lt, 0, 0.18) + (1 if i == 0 and t > 0.2 else 0)))
    lbl = f"{n} × {n}"
    d = ImageDraw.Draw(img)
    f = F("ExtraBold", 40); tw = d.textlength(lbl, font=f) + 44
    d.rounded_rectangle([cx - tw / 2, cy + box / 2 + 30, cx + tw / 2, cy + box / 2 + 92], radius=31, fill=GOLD)
    d.text((cx, cy + box / 2 + 61), lbl, font=f, fill=NAVY, anchor="mm")
    return fade_edges(img, t, dur)

LANG_CARDS = []
for l in DATA["langs"]:
    pz = l["puzzle"]
    cands = sorted(pz["placements"], key=lambda p: (-(any(ord(ch) > 127 for ch in p["w"]) and l["name"] not in ("Русский", "Українська")), -len(p["w"])))
    w = cands[0]["w"] if cands else ""
    if l["name"] in ("Русский", "Українська"):
        w = sorted(pz["placements"], key=lambda p: (-any(ch in "ЁЙЇЄІҐ" for ch in p["w"]), -len(p["w"])))[0]["w"]
    LANG_CARDS.append((l["name"], w))

def s_langs(t, dur):
    img = background()
    caption(img, t, [("Play in", "16 languages"), "Each with its own word list,", "accents and Cyrillic included"], y=330)
    d = ImageDraw.Draw(img)
    cols, cw, ch, gx, gy = 4, 250, 150, 22, 22
    x0, y0 = 1920 - 80 - cols * cw - (cols - 1) * gx, (H - 4 * ch - 3 * gy) / 2
    for i, (name, word) in enumerate(LANG_CARDS):
        p = back_out(span(t, 0.3 + i * 0.1, 0.75 + i * 0.1))
        if p <= 0: continue
        r, c = divmod(i, cols)
        x, y = x0 + c * (cw + gx), y0 + r * (ch + gy) + (1 - p) * 40
        a = int(255 * clamp(p))
        layer = Image.new("RGBA", img.size, (0, 0, 0, 0)); ld = ImageDraw.Draw(layer)
        ld.rounded_rectangle([x, y, x + cw, y + ch], radius=20, fill=PAPER + (a,))
        ld.text((x + 20, y + 26), name, font=F("SemiBold", 24), fill=(70, 70, 70, a), anchor="lm")
        fsz = 34 if len(word) <= 9 else 28
        wl = ld.textlength(word, font=F("Bold", fsz))
        col = FOUND[i % len(FOUND)]
        ld.rounded_rectangle([x + 16, y + 68, x + 16 + wl + 28, y + 124], radius=28, fill=col + (a,))
        ld.text((x + 30, y + 96), word, font=F("Bold", fsz), fill=INK + (a,), anchor="lm")
        img.alpha_composite(layer)
    return fade_edges(img, t, dur)

FEATURES = ["Plays fully offline", "Auto-saves every move", "Light and dark themes", "Phones and tablets"]
def s_end(t, dur):
    img = background()
    if t < 2.9:
        a_out = 1 - span(t, 2.5, 2.9)
        text(img, (W / 2, 250), "Made for calm, focused play", F("Bold", 64), WHITE, ease_out(span(t, 0.1, 0.6)) * a_out, anchor="mm")
        for i, s in enumerate(FEATURES):
            p = back_out(span(t, 0.4 + i * 0.18, 0.85 + i * 0.18))
            if p <= 0: continue
            x = 260 + (i % 2) * 720; y = 400 + (i // 2) * 170 + (1 - p) * 30
            layer = Image.new("RGBA", img.size, (0, 0, 0, 0)); ld = ImageDraw.Draw(layer)
            aa = int(255 * clamp(p) * a_out)
            ld.rounded_rectangle([x, y, x + 680, y + 120], radius=60, fill=(30, 46, 80, aa))
            ld.ellipse([x + 30, y + 30, x + 90, y + 90], fill=GOLD + (aa,))
            ld.line([(x + 46, y + 61), (x + 56, y + 72), (x + 75, y + 49)], fill=NAVY + (aa,), width=6)
            ld.text((x + 120, y + 60), s, font=F("SemiBold", 40), fill=WHITE + (aa,), anchor="lm")
            img.alpha_composite(layer)
    else:
        lt = t - 2.9
        tile = 110; total = 9 * tile + 8 * tile * 0.12
        wordmark(img, (W - total) / 2, 300, tile, progress=lt / 0.9)
        a = ease_out(span(lt, 0.8, 1.3))
        text(img, (W / 2, 515), "Word Search", F("Bold", 84), WHITE, a, anchor="mm")
        a2 = ease_out(span(lt, 1.2, 1.7))
        layer = Image.new("RGBA", img.size, (0, 0, 0, 0)); ld = ImageDraw.Draw(layer)
        bw, bh = 640, 104
        ld.rounded_rectangle([(W - bw) / 2, 640, (W + bw) / 2, 640 + bh], radius=52, fill=GOLD + (int(255 * a2),))
        ld.text((W / 2, 640 + bh / 2), "Free on Google Play", font=F("ExtraBold", 44), fill=NAVY + (int(255 * a2),), anchor="mm")
        img.alpha_composite(layer)
        text(img, (W / 2, 820), "Find every word. Follow the trail.", F("SemiBold", 38), MUTED, ease_out(span(lt, 1.5, 2.0)), anchor="mm")
    return fade_edges(img, t, dur, fin=0.25, fout=0.6)

SCENES = [("intro", s_intro, 3.5), ("play", s_play, 7.0), ("hint", s_hint, 5.0),
          ("grow", s_grow, 4.6), ("langs", s_langs, 5.0), ("end", s_end, 6.4)]

def render_scene(i):
    name, fn, dur = SCENES[i]
    n = int(round(dur * FPS))
    final = os.path.join(OUT, f"scene{i}_{name}.mp4"); tmp = final + ".part.mp4"
    p = subprocess.Popen(["ffmpeg", "-y", "-loglevel", "error", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{W}x{H}", "-r", str(FPS),
                          "-i", "-", "-c:v", "libx264", "-preset", "veryfast", "-crf", "18", "-pix_fmt", "yuv420p", "-r", str(FPS), tmp], stdin=subprocess.PIPE)
    for f in range(n):
        p.stdin.write(fn(f / FPS, dur).convert("RGB").tobytes())
    p.stdin.close()
    if p.wait() == 0: os.replace(tmp, final)
    else: raise SystemExit(f"ffmpeg failed on {name}")
    print("rendered", final)

if __name__ == "__main__":
    args = sys.argv[1:]
    if args and args[0] == "--stills":
        picks = [(0, 2.6), (1, 4.6), (2, 1.2), (2, 2.9), (3, 3.9), (4, 3.2), (5, 1.6), (5, 5.4)]
        for i, t in picks:
            SCENES[i][1](t, SCENES[i][2]).convert("RGB").save(os.path.join(OUT, f"still_{i}_{t}.jpg"), quality=88)
        print("stills done")
    else:
        for i in ([int(a) for a in args] or range(len(SCENES))): render_scene(i)
