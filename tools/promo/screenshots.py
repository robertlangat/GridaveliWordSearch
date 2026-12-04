"""Play Store phone screenshots (1080 x 1920, 9:16) recreating Gridaveli's real screens."""
import json, math, os
from PIL import Image, ImageDraw, ImageFont

OUT = os.path.dirname(os.path.abspath(__file__))
D = json.load(open(os.path.join(OUT, "puzzles.json"), encoding="utf-8"))
W, H = 1080, 1920
S = 2                       # supersample
SCR_W, SCR_H = 728, 1488    # device screen in output px
K = SCR_W / 392 * S         # dp -> supersampled px

NAVY = (20, 33, 61); NAVY_DEEP = (11, 20, 38); GOLD = (252, 163, 17); MUTED = (190, 200, 220); WHITE = (255, 255, 255)
LIGHT = dict(bg=(247, 245, 239), bar=(255, 255, 255), on=(17, 17, 17), onv=(80, 80, 76), tonal=(232, 222, 248), ontonal=(29, 25, 43),
             prog=(20, 33, 61), track=(233, 230, 220), chip=(233, 230, 220), board=(255, 255, 255), grid=(218, 214, 202),
             letter=(10, 10, 10), sel=(20, 33, 61), hint=(217, 72, 15), dialog=(236, 230, 240), primary=(20, 33, 61), onprimary=(255, 255, 255),
             found=[(127, 179, 255), (255, 184, 107), (139, 224, 164), (245, 154, 201), (195, 166, 255), (127, 219, 218), (255, 224, 122), (255, 156, 143)], falpha=0.6)
DARK = dict(bg=(11, 20, 38), bar=(18, 28, 48), on=(241, 241, 241), onv=(213, 218, 230), tonal=(74, 68, 88), ontonal=(232, 222, 248),
            prog=GOLD, track=(30, 42, 68), chip=(30, 42, 68), board=(15, 24, 48), grid=(38, 50, 77),
            letter=(255, 255, 255), sel=GOLD, hint=GOLD, dialog=(43, 41, 48), primary=GOLD, onprimary=NAVY_DEEP,
            found=[(51, 102, 184), (176, 100, 24), (46, 138, 76), (168, 58, 120), (106, 75, 184), (31, 138, 136), (156, 132, 23), (178, 70, 58)], falpha=0.6)

_f = {}
def F(w, px):
    k = (w, int(px))
    if k not in _f: _f[k] = ImageFont.truetype(f"/usr/share/fonts/opentype/inter/Inter-{w}.otf", int(px))
    return _f[k]
def dp(x): return x * K
def mix(c, bg, a): return tuple(int(c[i] * a + bg[i] * (1 - a)) for i in range(3))

def capsule(d, a, b, w, fill=None, outline=None, width=0):
    (x1, y1), (x2, y2) = a, b
    ang = math.atan2(y2 - y1, x2 - x1); r = w / 2; pts = []
    for i in range(17):
        t = ang - math.pi / 2 + math.pi * i / 16; pts.append((x2 + math.cos(t) * r, y2 + math.sin(t) * r))
    for i in range(17):
        t = ang + math.pi / 2 + math.pi * i / 16; pts.append((x1 + math.cos(t) * r, y1 + math.sin(t) * r))
    d.polygon(pts, fill=fill, outline=outline, width=width)

def cells_of(pl): return [(pl["r"] + pl["dr"] * i, pl["c"] + pl["dc"] * i) for i in range(len(pl["w"]))]

def screen(theme, pz, ui, found=(), sel=None, hint=None, dialog=None):
    """Draws one app screen. ui: dict of localized strings."""
    T = theme
    img = Image.new("RGB", (SCR_W * S, SCR_H * S), T["bg"]); d = ImageDraw.Draw(img, "RGBA")
    sw = SCR_W * S
    # status bar + top app bar
    d.rectangle([0, 0, sw, dp(24 + 64)], fill=T["bar"])
    d.text((dp(20), dp(12)), "9:41", font=F("SemiBold", dp(13)), fill=T["on"], anchor="lm")
    for i in range(3):
        d.rounded_rectangle([sw - dp(70) + i * dp(16), dp(7), sw - dp(60) + i * dp(16), dp(17)], radius=dp(2), fill=T["on"])
    ay = dp(24 + 32)
    d.line([(dp(20), ay), (dp(36), ay)], fill=T["on"], width=int(dp(2)))
    d.line([(dp(20), ay), (dp(27), ay - dp(7))], fill=T["on"], width=int(dp(2)))
    d.line([(dp(20), ay), (dp(27), ay + dp(7))], fill=T["on"], width=int(dp(2)))
    d.text((dp(64), dp(24 + 21)), ui["level"], font=F("Regular", dp(21)), fill=T["on"], anchor="lm")
    d.text((dp(64), dp(24 + 45)), ui["sub"], font=F("Regular", dp(12)), fill=T["onv"], anchor="lm")
    x0 = dp(12); y = dp(24 + 64 + 8); cw = sw - 2 * x0
    # progress header
    total = len(pz["placements"]); nf = len(found)
    d.text((x0, y + dp(20)), ui["progress"].format(nf, total), font=F("Medium", dp(14)), fill=T["on"], anchor="lm")
    bt = ui["hint"]; f = F("Medium", dp(14)); tw = d.textlength(bt, font=f)
    bw = tw + dp(24 + 18 + 6 + 24); bx = x0 + cw - bw
    d.rounded_rectangle([bx, y, bx + bw, y + dp(40)], radius=dp(20), fill=T["tonal"])
    ix, iy = bx + dp(24), y + dp(20)
    d.ellipse([ix, iy - dp(7), ix + dp(12), iy + dp(5)], outline=T["ontonal"], width=int(dp(2)))
    d.line([(ix + dp(10), iy + dp(3)), (ix + dp(16), iy + dp(9))], fill=T["ontonal"], width=int(dp(2)))
    d.text((ix + dp(24), iy), bt, font=f, fill=T["ontonal"], anchor="lm")
    y += dp(46)
    d.rounded_rectangle([x0, y, x0 + cw, y + dp(4)], radius=dp(2), fill=T["track"])
    if nf: d.rounded_rectangle([x0, y, x0 + cw * nf / total, y + dp(4)], radius=dp(2), fill=T["prog"])
    y += dp(12)
    # board
    n = pz["size"]; cell = cw / n; ox, oy = x0, y
    d.rounded_rectangle([ox, oy, ox + cw, oy + cw], radius=dp(8), fill=T["board"])
    for i in range(1, n):
        p = i * cell
        d.line([(ox + p, oy), (ox + p, oy + cw)], fill=T["grid"], width=max(1, int(dp(0.6))))
        d.line([(ox, oy + p), (ox + cw, oy + p)], fill=T["grid"], width=max(1, int(dp(0.6))))
    d.rounded_rectangle([ox, oy, ox + cw, oy + cw], radius=dp(8), outline=T["grid"], width=int(dp(1)))
    def ctr(rc): return (ox + (rc[1] + 0.5) * cell, oy + (rc[0] + 0.5) * cell)
    pls = pz["placements"]
    for idx in found:
        cs = cells_of(pls[idx]); col = T["found"][idx % 8]
        capsule(d, ctr(cs[0]), ctr(cs[-1]), cell * 0.84, fill=col + (int(255 * T["falpha"]),))
        capsule(d, ctr(cs[0]), ctr(cs[-1]), cell * 0.84, outline=T["letter"] + (140,), width=int(dp(1.5)))
    if hint:
        idx, stage = hint; pl = pls[idx]; c = ctr((pl["r"], pl["c"]))
        d.ellipse([c[0] - cell * .5, c[1] - cell * .5, c[0] + cell * .5, c[1] + cell * .5], fill=T["hint"] + (56,))
        r2 = cell * 0.46
        d.ellipse([c[0] - r2, c[1] - r2, c[0] + r2, c[1] + r2], outline=T["hint"], width=int(dp(3)))
        if stage >= 2:
            ux, uy = pl["dc"], pl["dr"]; ln = math.hypot(ux, uy); ux, uy = ux / ln, uy / ln
            s = (c[0] + ux * cell * .45, c[1] + uy * cell * .45); tip = (c[0] + ux * cell * 1.7, c[1] + uy * cell * 1.7)
            wdt = int(dp(4)); d.line([s, tip], fill=T["hint"], width=wdt)
            bx2, by2 = tip[0] - ux * cell * .4, tip[1] - uy * cell * .4; px, py = -uy * cell * .28, ux * cell * .28
            d.line([tip, (bx2 + px, by2 + py)], fill=T["hint"], width=wdt); d.line([tip, (bx2 - px, by2 - py)], fill=T["hint"], width=wdt)
    if sel:
        idx, k = sel; cs = cells_of(pls[idx])[:k]
        capsule(d, ctr(cs[0]), ctr(cs[-1]), cell * 0.84, fill=T["sel"] + (46,))
        capsule(d, ctr(cs[0]), ctr(cs[-1]), cell * 0.84, outline=T["sel"], width=int(dp(2.5)))
    lf = F("SemiBold", cell * 0.56)
    selset = set(cells_of(pls[sel[0]])[:sel[1]]) if sel else set()
    for r in range(n):
        for c in range(n):
            x, yy = ctr((r, c))
            d.text((x, yy), pz["letters"][r * n + c], font=lf, fill=T["letter"], anchor="mm")
            if (r, c) in selset:
                d.line([(x - cell * .22, yy + cell * .32), (x + cell * .22, yy + cell * .32)], fill=T["sel"], width=int(dp(2)))
    if n >= 9:  # zoom buttons, as in the app
        for i, g in enumerate(["−", "+", "1×"]):
            bx3 = ox + cw - dp(6) - (3 - i) * dp(40) - (2 - i) * dp(6); by3 = oy + cw - dp(46)
            d.ellipse([bx3, by3, bx3 + dp(40), by3 + dp(40)], fill=T["tonal"] + (235,))
            d.text((bx3 + dp(20), by3 + dp(19)), g, font=F("Medium", dp(17)), fill=T["on"], anchor="mm")
    y = oy + cw + dp(8)
    d.text((x0, y + dp(8)), ui["words"], font=F("Medium", dp(14)), fill=T["on"], anchor="lm")
    y += dp(22); cx = x0
    for i, pl in enumerate(pls):
        isf = i in found
        f = F("Regular" if isf else "SemiBold", dp(14)); tw = d.textlength(pl["w"], font=f)
        wch = tw + dp(20) + (dp(20) if isf else 0)
        if cx + wch > x0 + cw: cx = x0; y += dp(34)
        col = mix(T["found"][i % 8], T["bg"], 0.45) if isf else T["chip"]
        d.rounded_rectangle([cx, y, cx + wch, y + dp(28)], radius=dp(14), fill=col)
        tx = cx + dp(10)
        if isf:
            d.line([(tx, y + dp(14)), (tx + dp(4), y + dp(18)), (tx + dp(12), y + dp(9))], fill=T["on"], width=int(dp(2))); tx += dp(20)
        d.text((tx, y + dp(14)), pl["w"], font=f, fill=T["on"], anchor="lm")
        if isf: d.line([(tx, y + dp(14.5)), (tx + tw, y + dp(14.5))], fill=T["on"], width=int(dp(1.2)))
        cx += wch + dp(6)
    # nav handle
    d.rounded_rectangle([sw / 2 - dp(54), SCR_H * S - dp(14), sw / 2 + dp(54), SCR_H * S - dp(10)], radius=dp(2), fill=T["on"] + (160,))
    if dialog:
        veil = Image.new("RGBA", img.size, (0, 0, 0, 82)); img = Image.alpha_composite(img.convert("RGBA"), veil).convert("RGB")
        d = ImageDraw.Draw(img, "RGBA")
        dw = dp(312); dx = (sw - dw) / 2; lines = dialog["lines"]
        dh = dp(24 + 32 + 16 + 34 + 28 * (len(lines) - 1) + 24 + 40 + 24)
        dy = (SCR_H * S - dh) / 2
        d.rounded_rectangle([dx, dy, dx + dw, dy + dh], radius=dp(28), fill=T["dialog"])
        yy = dy + dp(24)
        d.text((dx + dp(24), yy + dp(16)), dialog["title"], font=F("Regular", dp(24)), fill=T["on"], anchor="lm"); yy += dp(48)
        d.text((dx + dp(24), yy + dp(15)), lines[0], font=F("Regular", dp(22)), fill=T["on"], anchor="lm"); yy += dp(36)
        for s in lines[1:]:
            d.text((dx + dp(24), yy + dp(12)), s, font=F("Regular", dp(14)), fill=T["onv"], anchor="lm"); yy += dp(28)
        yy += dp(14)
        bf = F("Medium", dp(14)); b1 = dialog["confirm"]; b1w = d.textlength(b1, font=bf) + dp(48)
        b1x = dx + dw - dp(24) - b1w
        d.rounded_rectangle([b1x, yy, b1x + b1w, yy + dp(40)], radius=dp(20), fill=T["primary"])
        d.text((b1x + b1w / 2, yy + dp(20)), b1, font=bf, fill=T["onprimary"], anchor="mm")
        b2 = dialog["dismiss"]; b2w = d.textlength(b2, font=bf) + dp(24)
        d.text((b1x - dp(8) - b2w / 2, yy + dp(20)), b2, font=bf, fill=T["primary"], anchor="mm")
    return img.resize((SCR_W, SCR_H), Image.LANCZOS)

def compose(scr, head1, head2, sub, name):
    img = Image.new("RGB", (W * S, H * S), NAVY); d = ImageDraw.Draw(img, "RGBA")
    d.polygon([(int(W * S * .62), 0), (W * S, 0), (W * S, H * S), (int(W * S * .38), H * S)], fill=NAVY_DEEP)
    d.text((W * S / 2, 118 * S), head1, font=F("Bold", 70 * S), fill=WHITE, anchor="mm")
    d.text((W * S / 2, 200 * S), head2, font=F("Bold", 70 * S), fill=GOLD, anchor="mm")
    d.text((W * S / 2, 282 * S), sub, font=F("Medium", 34 * S), fill=MUTED, anchor="mm")
    fw, fh = SCR_W + 32, SCR_H + 32; fx, fy = (W - fw) / 2, 352
    d.rounded_rectangle([(fx + 8) * S, (fy + 14) * S, (fx + fw + 8) * S, (fy + fh + 14) * S], radius=72 * S, fill=(0, 0, 0, 90))
    d.rounded_rectangle([fx * S, fy * S, (fx + fw) * S, (fy + fh) * S], radius=72 * S, fill=(26, 26, 30))
    img = img.resize((W, H), Image.LANCZOS)
    mask = Image.new("L", (SCR_W * S, SCR_H * S), 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, SCR_W * S, SCR_H * S], radius=56 * S, fill=255)
    img.paste(scr, (int(fx + 16), int(fy + 16)), mask.resize((SCR_W, SCR_H), Image.LANCZOS))
    d = ImageDraw.Draw(img)
    cx = W / 2; d.ellipse([cx - 11, fy + 16 + 14, cx + 11, fy + 16 + 36], fill=(26, 26, 30))
    path = os.path.join(OUT, name); img.save(path, optimize=True); print(path)

def idx(pz, w): return [p["w"] for p in pz["placements"]].index(w)

EN = dict(words="Words", progress="{} of {} words")
# 1. gameplay
p = D["en8"]
compose(screen(LIGHT, p, dict(EN, level="Level 8", sub="7 × 7 · English", hint="Letter Trail · 3"),
               found={idx(p, "VALLEY"), idx(p, "LAKE"), idx(p, "COW")}, sel=(idx(p, "SALT"), 3)),
        "Find every", "hidden word", "Drag across the letters in any direction", "01_find_words.png")
# 2. letter trail (Spanish UI)
p = D["es9"]
compose(screen(LIGHT, p, dict(words="Palabras", progress="{} de {} palabras", level="Nivel 9", sub="7 × 7 · Español", hint="Rastro de letras · 2"),
               found={idx(p, "MESA"), idx(p, "MONO")}, hint=(idx(p, "JARDÍN"), 2)),
        "Stuck? Follow the", "Letter Trail", "See where a word starts and which way it runs", "02_letter_trail.png")
# 3. 15 x 15
p = D["en31"]
compose(screen(LIGHT, p, dict(EN, level="Level 31", sub="15 × 15 · English", hint="Letter Trail · 12"),
               found={i for i in range(0, 18, 2)}),
        "Grids up to", "15 × 15", "Pinch to zoom on any screen size", "03_big_grids.png")
# 4. Russian
p = D["ru19"]
compose(screen(LIGHT, p, dict(words="Слова", progress="Найдено слов: {} из {}", level="Уровень 19", sub="11 × 11 · Русский", hint="Буквенный след · 5"),
               found={idx(p, "АЭРОПОРТ"), idx(p, "МЕДУЗА"), idx(p, "ЧАЙНИК"), idx(p, "ВОЛК"), idx(p, "РЫБА")}),
        "Play in", "16 languages", "Accents and Cyrillic, done right", "04_languages.png")
# 5. completion (German UI)
p = D["de6"]; letters = sum(len(x["w"]) for x in p["placements"]); pts = 10 * letters * 150 // 100
compose(screen(LIGHT, p, dict(words="Wörter", progress="{} von {} Wörtern", level="Level 6", sub="6 × 6 · Deutsch", hint="Buchstabenspur · 4"),
               found=set(range(len(p["placements"]))),
               dialog=dict(title="Rätsel gelöst!", lines=[f"+{pts} Punkte", "Verwendete Hinweise: 0", "Ohne Hinweise gelöst: Punkte ×1,5", "Hinweise: 4"],
                           confirm="Nächstes Level", dismiss="Start")),
        "Earn points", "and hints", "Solve without hints for a ×1.5 bonus", "05_level_complete.png")
# 6. dark theme (French UI)
p = D["fr22"]
compose(screen(DARK, p, dict(words="Mots", progress="{} mots sur {}", level="Niveau 22", sub="12 × 12 · Français", hint="Piste des lettres · 4"),
               found={idx(p, "RHINOCÉROS"), idx(p, "GÂTEAU"), idx(p, "ÉCHARPE"), idx(p, "HIBOU"), idx(p, "BICYCLETTE"), idx(p, "MIEL")},
               sel=(idx(p, "CHEVAL"), 4)),
        "Light and", "dark themes", "Plays offline and auto-saves every move", "06_dark_theme.png")
