"""Draws schematic footprint images (print + trail) for the mammals in section I."""
import math, sys, pathlib
from PIL import Image, ImageDraw, ImageFont
OUT = pathlib.Path(sys.argv[1]); OUT.mkdir(parents=True, exist_ok=True)
W, H = 900, 580
PH = H - 80  # panel bottom
INK = (60, 45, 30); BG = (246, 241, 228); MUD = (226, 214, 190); GREEN = (46, 94, 58)
try:
    FONT = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 26)
    FONTB = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 30)
except OSError:
    FONT = FONTB = ImageFont.load_default()

def poly(d, pts, cx, cy, s, ang=0, fill=INK):
    ca, sa = math.cos(ang), math.sin(ang)
    d.polygon([(cx + (x * ca - y * sa) * s, cy + (x * sa + y * ca) * s) for x, y in pts], fill=fill)

def ell(d, cx, cy, rx, ry, s, ox=0, oy=0, ang=0, fill=INK):
    ca, sa = math.cos(ang), math.sin(ang)
    x, y = cx + (ox * ca - oy * sa) * s, cy + (ox * sa + oy * ca) * s
    d.ellipse([x - rx * s, y - ry * s, x + rx * s, y + ry * s], fill=fill)

# ---- print shapes, drawn in a unit box ~[-1,1] (y down = back of foot) ----
def hoof(d, cx, cy, s, ang=0, width=0.42, blunt=False, dew=False):
    half = [(0.06, -1.0), (width, -0.55 if not blunt else -0.75), (width + 0.05, 0.3), (width - 0.05, 0.85), (0.08, 0.95), (0.06, 0.0)] if not blunt else \
           [(0.08, -0.95), (width, -0.75), (width + 0.08, 0.2), (width, 0.8), (0.1, 0.9), (0.08, 0)]
    poly(d, half, cx, cy, s, ang)
    poly(d, [(-x, y) for x, y in half], cx, cy, s, ang)
    if dew:
        ell(d, cx, cy, 0.13, 0.17, s, -width - 0.18, 1.35, ang)
        ell(d, cx, cy, 0.13, 0.17, s, width + 0.18, 1.35, ang)

def paw(d, cx, cy, s, ang=0, toes=4, claws=True, pad="tri", spread=1.0, toe_r=0.22, webbed=False, long_claws=False):
    if toes == 4:
        pos = [(-0.24, -0.8), (0.24, -0.8), (-0.6, -0.35), (0.6, -0.35)]
    else:
        pos = [(-0.72, -0.3), (-0.38, -0.72), (0.0, -0.85), (0.38, -0.72), (0.72, -0.3)]
    pos = [(x * spread, y) for x, y in pos]
    if webbed:
        poly(d, [(pos[0][0], pos[0][1]), *pos[1:], (0.6, 0.2), (-0.6, 0.2)], cx, cy, s, ang, fill=(150, 130, 105))
    for x, y in pos:
        ell(d, cx, cy, toe_r, toe_r * 1.3, s, x, y, ang)
        if claws:
            cl = 0.45 if long_claws else 0.22
            poly(d, [(x - 0.05, y - toe_r * 1.2), (x + 0.05, y - toe_r * 1.2), (x * 1.08, y - toe_r * 1.2 - cl)], cx, cy, s, ang)
    if pad == "tri":
        poly(d, [(-0.42, 0.05), (0.42, 0.05), (0.48, 0.45), (0.2, 0.7), (0, 0.6), (-0.2, 0.7), (-0.48, 0.45)], cx, cy, s, ang)
    elif pad == "round":
        ell(d, cx, cy, 0.45, 0.38, s, 0, 0.3, ang)
    elif pad == "wide":
        poly(d, [(-0.9, 0.0), (0.9, 0.0), (0.8, 0.45), (-0.8, 0.45)], cx, cy, s, ang)
    elif pad == "bear":
        poly(d, [(-0.95, -0.05), (0.95, -0.05), (0.75, 1.4), (0, 1.55), (-0.75, 1.4)], cx, cy, s, ang)
    elif pad == "lobed":
        ell(d, cx, cy, 0.5, 0.28, s, 0, 0.2, ang)

def hare(d, cx, cy, s, hind=True, ang=0):
    if hind:
        ell(d, cx, cy, 0.38, 1.0, s, 0, 0, ang)
    else:
        ell(d, cx, cy, 0.3, 0.45, s, 0, 0, ang)

def nutria_hind(d, cx, cy, s, ang=0):
    paw(d, cx, cy, s, ang, toes=5, claws=True, pad="lobed", spread=1.1, toe_r=0.15, webbed=True)
    ell(d, cx, cy, 0.35, 0.7, s, 0, 0.8, ang)

# ---- definitions: name, title, size, print drawer, trail pattern ----
def canvas(title, size):
    im = Image.new("RGB", (W, H), BG); d = ImageDraw.Draw(im)
    d.rounded_rectangle([20, 20, 330, PH], 24, fill=MUD)
    d.rounded_rectangle([350, 20, W - 20, PH], 24, fill=MUD)
    d.text((40, 32), "Отпечатък", font=FONT, fill=GREEN)
    d.text((40, PH + 18), size, font=FONTB, fill=INK)
    return im, d

def trail_line(d, draw_one, s, n=5, zig=0.0, step=None):
    step = step or (PH - 190) / max(n - 1, 1)
    for i in range(n):
        x = 635 + (zig if i % 2 else -zig)
        y = PH - 60 - i * step
        draw_one(d, x, y, s)

TRACKS = {}
def track(key, size, big, small, trail):
    TRACKS[key] = (size, big, small, trail)

deer = lambda w=0.42: (lambda d, x, y, s: hoof(d, x, y, s, width=w))
track("cervus_elaphus", "8–10 см", deer(0.45), 0, dict(zig=40, n=4, s=28))
track("dama_dama", "5–7 см", deer(0.36), 0, dict(zig=35, n=5, s=22))
track("capreolus_capreolus", "4–5 см", deer(0.3), 0, dict(zig=30, n=6, s=17))
track("ovis_gmelini_musimon", "5–6 см", deer(0.38), 0, dict(zig=35, n=5, s=21))
track("rupicapra_rupicapra", "5–6 см", lambda d, x, y, s: hoof(d, x, y, s, width=0.5, blunt=True), 0, dict(zig=35, n=5, s=21))
track("sus_scrofa", "6–9 см", lambda d, x, y, s: hoof(d, x, y, s, width=0.48, blunt=True, dew=True), 0, dict(zig=45, n=4, s=24))
dog = lambda pad="tri", sp=1.0: (lambda d, x, y, s: paw(d, x, y, s, toes=4, pad=pad, spread=sp))
track("canis_lupus", "10–12 см", dog(sp=0.9), 0, dict(zig=0, n=4, s=26))
track("canis_aureus", "6–7 см", dog(sp=0.85), 0, dict(zig=0, n=5, s=20))
track("vulpes_vulpes", "5–6 см", dog(sp=0.8), 0, dict(zig=0, n=6, s=17))
track("nyctereutes_procyonoides", "4–5 см", dog(sp=1.25), 0, dict(zig=12, n=6, s=17))
track("felis_silvestris", "4–5 см", lambda d, x, y, s: paw(d, x, y, s, toes=4, claws=False, pad="round", spread=0.95), 0, dict(zig=0, n=6, s=17))
must = lambda r=0.17: (lambda d, x, y, s: paw(d, x, y, s, toes=5, pad="lobed", toe_r=r))
track("martes_foina", "4–5 см", must(), 0, dict(pairs=True, s=20))
track("martes_martes", "4–5 см", must(), 0, dict(pairs=True, s=20))
track("mustela_putorius", "3–4 см", must(), 0, dict(pairs=True, s=18))
track("meles_meles", "5–7 см", lambda d, x, y, s: paw(d, x, y, s, toes=5, pad="wide", toe_r=0.17, long_claws=True), 0, dict(zig=30, n=4, s=22))
track("ursus_arctos", "задна 25–30 см", lambda d, x, y, s: paw(d, x, y - 20, s, toes=5, pad="bear", toe_r=0.2), 0, dict(zig=40, n=3, s=24))
track("lutra_lutra", "6–7 см, ципи", lambda d, x, y, s: paw(d, x, y, s, toes=5, pad="lobed", toe_r=0.15, webbed=True, spread=1.1), 0, dict(pairs=True, s=20))
track("myocastor_coypus", "задна 12–15 см", nutria_hind, 0, dict(zig=30, n=4, s=22))
track("sciurus_vulgaris", "4–5 см (задна)", lambda d, x, y, s: paw(d, x, y, s, toes=5, pad="lobed", toe_r=0.12, spread=1.0), 0, dict(hare=True, s=10))
track("lepus_europaeus", "задна 5–6 см", lambda d, x, y, s: hare(d, x, y, s), 0, dict(hare=True, s=20))

for key, (size, draw_print, _, tr) in TRACKS.items():
    im, d = canvas("", "Дължина: " + size)
    draw_print(d, 175, PH // 2 + 20, 95)
    d.text((W - 330, PH + 22), "↑ посока на движение", font=FONT, fill=INK)
    s = tr.get("s", 20)
    if tr.get("hare"):
        # hop groups: two small front prints one behind another, two long hind prints ahead, side by side
        for g in range(2):
            by = PH - 90 - g * 190
            for (dx, dy, hind) in [(0, 40, False), (0, -10, False)]:
                if key == "lepus_europaeus":
                    ell(d, 635 + dx, by + dy, 0.3, 0.45, s)
                else:
                    paw(d, 635 + dx, by + dy, s * 0.8, toes=4, pad="round", toe_r=0.15, claws=True)
            for dx in (-35, 35):
                draw_print(d, 635 + dx, by - 90, s)
        d.text((370, 32), "Следова пътека – скокове", font=FONT, fill=GREEN)
    elif tr.get("pairs"):
        for g in range(3):
            by = PH - 70 - g * 140
            draw_print(d, 610, by + 10, s); draw_print(d, 660, by - 10, s)
        d.text((370, 32), "Следова пътека – скокове по двойки", font=FONT, fill=GREEN)
    else:
        trail_line(d, draw_print, s, n=tr["n"], zig=tr["zig"])
        d.text((370, 32), "Следова пътека" + (" – в права линия" if tr["zig"] == 0 else " – ход"), font=FONT, fill=GREEN)
    im.save(OUT / f"track_{key}.png", optimize=True)
print(len(TRACKS), "tracks")
