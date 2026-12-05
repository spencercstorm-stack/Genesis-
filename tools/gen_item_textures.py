"""Genesis Hearts+ texture proposal v2: chunky, faceted, gem-like items (inspired by Matcha's style, original art).

Usage: python gen_v2.py <out_dir>   -> writes <name>.png for every item plus cracked.png (9x9)
"""
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from gen_textures_lib import write_png  # noqa: E402

OUT = Path(sys.argv[1])
CLEAR = (0, 0, 0, 0)


def hexc(h):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255)


# ramps: 0 outline, 1 dark, 2 mid, 3 light, 4 highlight, 5 glint
RAMPS = {
    "kindled": ["#3d0a17", "#861a33", "#c42c48", "#e95468", "#ff93a0", "#fff1f3"],
    "gemmed": ["#0a3240", "#126a7b", "#1fa3b4", "#57d6dd", "#a6f3f1", "#f3fffe"],
    "blazing": ["#4a1604", "#a0360a", "#e06a17", "#ff9f2e", "#ffd468", "#fff8d8"],
    "abyssal": ["#05121f", "#0d2c45", "#174d6b", "#226f8f", "#3fb6c8", "#c9fbff"],
}
RAMPS = {k: [hexc(c) for c in v] for k, v in RAMPS.items()}


def blank(w=16, h=16):
    return [[CLEAR] * w for _ in range(h)]


def put(img, x, y, c):
    if 0 <= y < len(img) and 0 <= x < len(img[0]):
        img[y][x] = c


def from_map(rows, palette):
    img = blank(len(rows[0]), len(rows))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch in palette:
                img[y][x] = palette[ch]
    return img


# ---- the big faceted heart ---------------------------------------------------------------------

HEART_SPANS = {  # y: list of (x0, x1) inclusive, for a 16x16 heart
    1: [(2, 5), (10, 13)],
    2: [(1, 6), (9, 14)],
    3: [(0, 15)], 4: [(0, 15)], 5: [(0, 15)], 6: [(0, 15)], 7: [(0, 15)],
    8: [(1, 14)], 9: [(2, 13)], 10: [(3, 12)], 11: [(4, 11)], 12: [(5, 10)], 13: [(6, 9)], 14: [(7, 8)],
}


def heart_mask(dy=0):
    m = [[False] * 16 for _ in range(16)]
    for y, spans in HEART_SPANS.items():
        for x0, x1 in spans:
            for x in range(x0, x1 + 1):
                if 0 <= y + dy < 16:
                    m[y + dy][x] = True
    # the notch between the lobes
    if 0 <= 3 + dy < 16:
        m[3 + dy][7] = m[3 + dy][8] = True
    return m


def is_edge(m, x, y):
    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        nx, ny = x + dx, y + dy
        if not (0 <= nx < 16 and 0 <= ny < 16) or not m[ny][nx]:
            return True
    return False


def faceted_heart(ramp, dy=0, facets="normal"):
    """Gem heart: four main facets split by diagonals and a centre ridge, lit from the top left."""
    m = heart_mask(dy)
    img = blank()
    for y in range(16):
        for x in range(16):
            if not m[y][x]:
                continue
            if is_edge(m, x, y) or (y == 3 + dy and x in (7, 8)):
                img[y][x] = ramp[0]
                continue
            yy = y - dy
            left = x <= 7
            # diagonal from the top of each lobe to the centre point (7.5, 10)
            if left:
                line = 3 + (x - 1) * (7 / 6.5)
                upper = yy < line
                shade = 3 if upper else 2
                if abs(yy - line) < 0.8:
                    shade = 4  # bright facet edge
            else:
                line = 3 + (14 - x) * (7 / 6.5)
                upper = yy < line
                shade = 2 if upper else 1
                if abs(yy - line) < 0.8:
                    shade = 3
            # centre ridge
            if x == 7 and yy >= 5:
                shade = max(shade, 3)
            if x == 8 and yy >= 5:
                shade = min(shade, 2)
            if facets == "extra" and (x + yy) % 5 == 0 and not left:
                shade = min(5, shade + 1)
            img[y][x] = ramp[shade]
    # top-left shine and a glint
    for (x, y, s) in ((2, 3, 4), (3, 3, 5), (2, 4, 5), (3, 4, 4), (4, 3, 4), (2, 5, 4), (12, 3, 3)):
        if m[y + dy][x] and not is_edge(m, x, y + dy):
            img[y + dy][x] = ramp[s]
    return img, m


def sparkle(img, x, y, c, big=False):
    put(img, x, y, c)
    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        put(img, x + dx, y + dy, c[:3] + (170,))
    if big:
        for dx, dy in ((2, 0), (-2, 0), (0, 2), (0, -2)):
            put(img, x + dx, y + dy, c[:3] + (90,))


def crystal(tier):
    r = RAMPS[tier]
    if tier == "kindled":
        img, m = faceted_heart(r)
        # small warm ember glowing in the core
        for (x, y, s) in ((7, 8, 4), (8, 8, 3), (7, 9, 3)):
            img[y][x] = r[s]
    elif tier == "gemmed":
        img, m = faceted_heart(r, facets="extra")
        sparkle(img, 13, 1, r[5])
        sparkle(img, 4, 10, r[5])
    elif tier == "blazing":
        img, m = faceted_heart(r, dy=1)
        flame = [hexc("#ffd468"), hexc("#ff9f2e"), hexc("#e06a17")]
        # flames licking up off both lobes
        for (x, y, k) in ((3, 0, 0), (3, 1, 1), (4, 1, 0), (2, 1, 2), (12, 0, 0), (11, 1, 1), (12, 1, 0), (13, 1, 2), (8, 2, 0), (7, 2, 1)):
            put(img, x, y, flame[k])
        for (x, y) in ((7, 9), (8, 9), (7, 10)):
            img[y][x] = hexc("#fff3b0")
    else:  # abyssal
        img, m = faceted_heart(r)
        glow = hexc("#5ff3ff")
        # glowing sculk veins and speckles
        for (x, y) in ((4, 6), (5, 7), (6, 7), (7, 8), (10, 5), (9, 6), (8, 7), (7, 10), (6, 11), (11, 8)):
            if m[y][x] and img[y][x] != r[0]:
                img[y][x] = glow
        for (x, y) in ((12, 4), (3, 9)):
            if m[y][x]:
                img[y][x] = r[5]
    return img


# ---- vessels: a heart-shaped glass flask -------------------------------------------------------

def vessel(tier):
    r = RAMPS[tier]
    glass_o = hexc("#2b3a44")
    glass = hexc("#c9e4ee")
    glass_hi = hexc("#ffffff")
    cork = [hexc("#4a2d17"), hexc("#7b4f2c"), hexc("#a8744a")]
    img = blank()
    # heart-shaped body: the heart mask moved down 2, so the lobes show at the top
    m = heart_mask(dy=2)
    for y in range(16):
        for x in range(16):
            if not m[y][x]:
                continue
            if is_edge(m, x, y) or (y == 5 and x in (7, 8)):
                img[y][x] = glass_o
                continue
            # liquid fills from row 8 down, glass tint above
            if y >= 8:
                yy = y - 8
                shade = 3 if x < 7 else 2
                if yy >= 4 or x >= 11:
                    shade -= 1
                if y == 8:
                    shade = 4  # surface
                img[y][x] = r[max(1, shade)]
            else:
                img[y][x] = glass
    # cork (rows 0-1) and a short neck (rows 2-5) dropping into the notch between the lobes
    for x in range(6, 10):
        put(img, x, 0, cork[0])
        put(img, x, 1, cork[2] if x < 8 else cork[1])
    put(img, 5, 0, cork[0]); put(img, 10, 0, cork[0])
    for y in (2, 3, 4):
        put(img, 6, y, glass_o); put(img, 9, y, glass_o)
        put(img, 7, y, glass_hi if y == 2 else glass); put(img, 8, y, glass)
    for x in (7, 8):
        put(img, x, 5, glass)
    # glass shine on the left
    for (x, y) in ((2, 7), (2, 8), (3, 6), (2, 9)):
        if m[y][x] and not is_edge(m, x, y):
            put(img, x, y, glass_hi)
    # bubbles
    for (x, y) in ((9, 10), (6, 12)):
        put(img, x, y, r[5])
    return img


# ---- drops -------------------------------------------------------------------------------------

def vital_shard():
    r = RAMPS["kindled"]
    rows = [
        "................",
        "..........00....",
        ".........0540...",
        "........05430...",
        ".......054320...",
        "......0543320...",
        ".....05433210...",
        "....054332100...",
        "...05433210.....",
        "...0433210......",
        "..043321 0......",
        "..03321 0.......",
        "..0221 0........",
        "...0110.........",
        "....00..........",
        "................",
    ]
    rows = [row.replace(" ", "1") for row in rows]
    return from_map(rows, {str(i): c for i, c in enumerate(r)})


def heart_gem():
    r = RAMPS["gemmed"]
    rows = [
        "................",
        "................",
        "....00000000....",
        "...0455433210...",
        "..045543322110..",
        ".04433333222110.",
        ".00000000000000.",
        ".03443333322210.",
        "..034433322210..",
        "...0344332210...",
        "....03443210....",
        ".....034320.....",
        "......0320......",
        ".......00.......",
        "................",
        "................",
    ]
    rows = [row.replace("00000000000000", "02222222221110") if i == 6 else row for i, row in enumerate(rows)]
    return from_map(rows, {str(i): c for i, c in enumerate(r)})


def small_heart(ramp, dy=2):
    """A 12-wide heart centred in 16x16, shaded with the ramp."""
    rows = [
        "..000..000..",
        ".04430033210",
        "0455433332210",
        "0453333322210",
        "0433333222110",
        ".03333222110.",
        "..033222110..",
        "...0322110...",
        "....02110....",
        ".....010.....",
        "......0......",
    ]
    img = blank()
    # rows are 12-13 wide; normalise to 13 and centre at x=1.5
    for y, row in enumerate(rows):
        row = row.ljust(13, ".")
        for x, ch in enumerate(row):
            if ch.isdigit():
                put(img, x + 1, y + dy, ramp[int(ch)])
    return img


def blazing_heart():
    r = RAMPS["blazing"]
    img = small_heart(r, dy=4)
    fl = [hexc("#fff8d8"), hexc("#ffd468"), hexc("#ff9f2e"), hexc("#e06a17"), hexc("#a0360a")]
    flames = [
        (3, 1, 2), (3, 2, 1), (4, 2, 2), (3, 3, 2), (2, 3, 3), (4, 3, 3),
        (7, 0, 1), (7, 1, 2), (8, 1, 1), (7, 2, 3), (6, 2, 2), (8, 2, 3), (7, 3, 3),
        (11, 1, 2), (11, 2, 1), (10, 2, 2), (11, 3, 2), (12, 3, 3), (10, 3, 3),
    ]
    for x, y, k in flames:
        put(img, x, y, fl[k])
    for (x, y) in ((5, 8), (6, 9)):
        put(img, x, y, fl[0])
    return img


def abyssal_heart():
    r = RAMPS["abyssal"]
    img = small_heart(r, dy=3)
    glow = hexc("#5ff3ff")
    for (x, y) in ((4, 6), (5, 7), (6, 8), (7, 8), (8, 7), (9, 6), (7, 10), (7, 11), (10, 9)):
        if img[y][x][3] and img[y][x] != r[0]:
            put(img, x, y, glow)
    # rising bubbles
    for (x, y, a) in ((12, 1, 255), (13, 0, 150), (3, 1, 200)):
        put(img, x, y, r[5][:3] + (a,))
    return img


# ---- HUD cracked heart (9x9, same footprint as vanilla hearts) ---------------------------------

def cracked_hud():
    pal = {
        "0": (24, 24, 26, 255),
        "1": (78, 78, 84, 255),
        "2": (112, 112, 120, 255),
        "3": (150, 150, 158, 255),
        "4": (196, 196, 204, 255),
        "x": (20, 18, 20, 255),
    }
    rows = [
        ".00...00.",
        "0430.0320",
        "04322x220",
        "0322x2210",
        ".022x211.",
        "..0x2110.",
        "...0x10..",
        "....0....",
        ".........",
    ]
    rows = [r.replace(".", " ") for r in rows]
    img = blank(9, 9)
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch in pal:
                img[y][x] = pal[ch]
    return img


ITEMS = {
    "vital_shard": vital_shard(),
    "heart_gem": heart_gem(),
    "blazing_heart": blazing_heart(),
    "abyssal_heart": abyssal_heart(),
}
for t in RAMPS:
    ITEMS[f"vessel_{t}"] = vessel(t)
    ITEMS[f"crystal_{t}"] = crystal(t)

OUT.mkdir(parents=True, exist_ok=True)
for name, img in ITEMS.items():
    write_png(OUT / f"{name}.png", img)
write_png(OUT / "cracked.png", cracked_hud())
print("wrote", len(ITEMS) + 1, "textures to", OUT)
