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
    "burnished": ["#3b1a0c", "#7a3519", "#b8572b", "#e07b45", "#ffb27a", "#fff0e2"],
    "kindled": ["#3d0a17", "#861a33", "#c42c48", "#e95468", "#ff93a0", "#fff1f3"],
    "gemmed": ["#0a3240", "#126a7b", "#1fa3b4", "#57d6dd", "#a6f3f1", "#f3fffe"],
    "blazing": ["#4a1604", "#a0360a", "#e06a17", "#ff9f2e", "#ffd468", "#fff8d8"],
    # sculk: near-black teal body with the Warden's glowing cyan
    "echoing": ["#02090c", "#062229", "#0a3a44", "#11606b", "#29dfeb", "#d6fdff"],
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


# ---- the faceted heart -------------------------------------------------------------------------
# A 12x10 heart, centred in the 16x16 item (it used to fill the whole canvas and looked too big in hand).

HEART_SPANS = {  # y: list of (x0, x1) inclusive, relative to the heart's top-left corner
    0: [(1, 3), (8, 10)],
    1: [(0, 4), (7, 11)],
    2: [(0, 11)], 3: [(0, 11)], 4: [(0, 11)],
    5: [(1, 10)], 6: [(2, 9)], 7: [(3, 8)], 8: [(4, 7)], 9: [(5, 6)],
}
HX, HY = 2, 3  # top-left of the heart in the 16x16 image
NOTCH_Y = 2  # row (relative) where the two lobes meet; x 5-6 there are outline
CX = HX + 5.5  # centre line


def heart_mask(dy=0):
    m = [[False] * 16 for _ in range(16)]
    for y, spans in HEART_SPANS.items():
        for x0, x1 in spans:
            for x in range(x0, x1 + 1):
                if 0 <= HY + y + dy < 16:
                    m[HY + y + dy][HX + x] = True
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
    top = HY + NOTCH_Y  # first full-width row (without dy)
    tip = HY + 9
    for y in range(16):
        for x in range(16):
            if not m[y][x]:
                continue
            if is_edge(m, x, y) or (y == top + dy and x in (HX + 5, HX + 6)):
                img[y][x] = ramp[0]
                continue
            yy = y - dy
            left = x < CX
            # diagonal from the top of each lobe down to the centre, splitting it into facets
            slope = (tip - 2 - top) / (CX - (HX + 1))
            if left:
                line = top + (x - (HX + 1)) * slope
                upper = yy < line
                shade = 3 if upper else 2
                if abs(yy - line) < 0.8:
                    shade = 4  # bright facet edge
            else:
                line = top + ((HX + 10) - x) * slope
                upper = yy < line
                shade = 2 if upper else 1
                if abs(yy - line) < 0.8:
                    shade = 3
            # centre ridge
            if x == HX + 5 and yy >= top + 2:
                shade = max(shade, 3)
            if x == HX + 6 and yy >= top + 2:
                shade = min(shade, 2)
            if facets == "extra" and (x + yy) % 4 == 0 and not left:
                shade = min(5, shade + 1)
            img[y][x] = ramp[shade]
    # top-left shine and a glint
    for (x, y, s) in ((HX + 1, top, 4), (HX + 2, top, 5), (HX + 1, top + 1, 5), (HX + 2, top + 1, 4), (HX + 9, top, 3)):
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

    def inside(img, m, x, y, c):
        if m[y][x] and img[y][x] != r[0]:
            img[y][x] = c

    if tier == "burnished":
        img, m = faceted_heart(r)
        # flecks of green patina on the shaded side, like old copper
        for (x, y, c) in ((10, 8, "#4fa88a"), (11, 7, "#3d8a70"), (9, 10, "#4fa88a"), (5, 9, "#3d8a70")):
            inside(img, m, x, y, hexc(c))
    elif tier == "kindled":
        img, m = faceted_heart(r)
        # small warm ember glowing in the core
        for (x, y, s) in ((7, 8, 4), (8, 8, 3), (7, 9, 3)):
            inside(img, m, x, y, r[s])
    elif tier == "gemmed":
        img, m = faceted_heart(r, facets="extra")
        sparkle(img, 13, 2, r[5])
        sparkle(img, 2, 11, r[5])
    elif tier == "blazing":
        img, m = faceted_heart(r, dy=1)
        flame = [hexc("#ffd468"), hexc("#ff9f2e"), hexc("#e06a17")]
        # flames licking up off both lobes and the notch
        for (x, y, k) in ((4, 1, 0), (4, 2, 1), (5, 2, 0), (3, 2, 2), (11, 1, 0), (11, 2, 1), (10, 2, 0), (12, 2, 2), (8, 4, 0), (7, 4, 1)):
            put(img, x, y, flame[k])
        for (x, y) in ((7, 9), (8, 9), (7, 10)):
            inside(img, m, x, y, hexc("#fff3b0"))
    else:  # echoing
        img, m = faceted_heart(r)
        glow = hexc("#29dfeb")
        # glowing sculk veins running into a bright core, like the souls in the Warden's chest
        for (x, y) in ((4, 6), (5, 7), (6, 8), (10, 6), (9, 7), (8, 11)):
            inside(img, m, x, y, glow)
        for (x, y) in ((7, 8), (8, 8), (7, 9), (8, 9)):
            inside(img, m, x, y, r[5])
        # an echo pulse ringing out from the top-right corner
        for (x, y) in ((13, 1), (14, 2), (12, 0), (15, 3)):
            put(img, x, y, glow[:3] + (150,))
        for (x, y) in ((13, 3), (12, 2)):
            put(img, x, y, glow[:3] + (220,))
    return img


# ---- vessels: a heart-shaped glass flask -------------------------------------------------------

def vessel(tier):
    """Glass like vanilla potion bottles: a light blue outline (bright on the lit top-left, darker blue on the right
    and bottom), fully clear wherever there's no liquid, and a few glints on the glass."""
    r = RAMPS[tier]
    glass_hi = hexc("#d4e5f7")  # vanilla bottle colours
    glass_mid = hexc("#b3cfec")
    glass_lo = hexc("#5d8fc2")
    cork = [hexc("#4a2d17"), hexc("#7b4f2c"), hexc("#a8744a")]
    img = blank()
    # heart-shaped body (the same 12x10 heart as the crystals, moved down 2 to make room for the neck)
    dy = 2
    m = heart_mask(dy)
    notch = HY + NOTCH_Y + dy
    surface = notch + 1
    for y in range(16):
        for x in range(16):
            if not m[y][x]:
                continue
            if is_edge(m, x, y):
                if x < CX:
                    img[y][x] = glass_hi if y < surface + 3 else glass_mid if y < surface + 5 else glass_lo
                else:
                    up_open = not m[y - 1][x]
                    img[y][x] = glass_mid if up_open and y <= notch else glass_lo
                continue
            # liquid fills the lower part; above it the glass is clear
            if y >= surface:
                shade = 3 if x < 7 else 2
                if y >= surface + 3 or x >= 11:
                    shade -= 1
                if y == surface:
                    shade = 4  # surface
                img[y][x] = r[max(1, shade)]
    # cork (rows 1-2) and a short clear glass neck dropping into the body between the lobes
    for x in range(6, 10):
        put(img, x, 1, cork[0])
        put(img, x, 2, cork[2] if x < 8 else cork[1])
    for y in range(3, notch):
        put(img, 6, y, glass_mid); put(img, 9, y, glass_lo)
        put(img, 7, y, CLEAR); put(img, 8, y, CLEAR)
    # no glints or bubbles inside: just clear glass and liquid
    return img


# ---- drops -------------------------------------------------------------------------------------

def copper_spark():
    """A four-pointed copper spark with a hot white core."""
    r = RAMPS["burnished"]
    rows = [
        "................",
        "................",
        ".......00.......",
        ".......00.......",
        "......0430......",
        "......0430......",
        ".....043320.....",
        "..00045543200...",
        "..02345554321...",
        "...0023432000...",
        ".....034320.....",
        "......0320......",
        "......0320......",
        ".......00.......",
        ".......00.......",
        "................",
    ]
    rows = [row.replace(" ", ".") for row in rows]
    img = from_map(rows, {str(i): c for i, c in enumerate(r)})
    # a few loose embers
    for (x, y, a) in ((3, 3, 255), (12, 4, 200), (12, 12, 170), (4, 12, 140)):
        put(img, x, y, r[4][:3] + (a,))
    return img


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


def soul(ramp, core, lean=3.0):
    """A soul wisp: a round head with two dark eyes and a flame tail that bends to one side and hooks back."""
    import math
    img = blank()
    hx, hy, hr = 7.5, 10.0, 4.1

    def inside(x, y):
        px, py = x + 0.5, y + 0.5
        if (px - hx) ** 2 + (py - hy) ** 2 <= hr * hr:
            return True
        if 0.3 <= py <= hy:
            t = (hy - py) / (hy - 0.3)  # 0 at the head, 1 at the tip
            cx = hx + lean * math.sin(t * math.pi * 0.85)  # out to the side, then curling back
            half = hr * (1 - t) ** 1.35 + 0.45
            return abs(px - cx) <= half
        return False

    m = [[inside(x, y) for x in range(16)] for y in range(16)]
    for y in range(16):
        for x in range(16):
            if not m[y][x]:
                continue
            if is_edge(m, x, y):
                img[y][x] = ramp[0]
                continue
            # hottest just above the eyes, cooling toward the edges and the tail tip
            d = math.hypot((x + 0.5 - hx) / 1.0, (y + 0.5 - (hy - 1.0)) / 1.4)
            shade = 5 if d < 1.2 else 4 if d < 2.2 else 3 if d < 3.2 else 2 if d < 4.4 else 1
            img[y][x] = ramp[shade] if shade < 5 else core
    for (x, y) in ((6, 10), (9, 10)):
        img[y][x] = ramp[0]
    return img, m


def blazing_heart():
    """Blaze Soul (id blazing_heart): a fiery soul wisp."""
    r = RAMPS["blazing"]
    img, m = soul(r, hexc("#fff8d8"))
    # embers drifting off the tail
    for (x, y, a) in ((13, 1, 255), (3, 3, 200), (12, 6, 150)):
        put(img, x, y, hexc("#ffd468")[:3] + (a,))
    return img


def warden_soul():
    """Warden Soul: a dark sculk soul with the Warden's glowing cyan core."""
    r = RAMPS["echoing"]
    img, m = soul(r, hexc("#d6fdff"), lean=-3.0)
    glow = hexc("#29dfeb")
    # sculk specks glowing in the tail
    for (x, y) in ((5, 4), (4, 2)):
        if m[y][x] and not is_edge(m, x, y):
            put(img, x, y, glow)
    # sculk particles drifting off
    for (x, y, a) in ((12, 2, 255), (13, 5, 170), (2, 7, 140)):
        put(img, x, y, glow[:3] + (a,))
    return img


def old_blazing_heart():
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


def old_abyssal_heart():
    r = RAMPS["echoing"]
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
    "copper_spark": copper_spark(),
    "vital_shard": vital_shard(),
    "heart_gem": heart_gem(),
    "blazing_heart": blazing_heart(),
    "warden_soul": warden_soul(),
}
for t in RAMPS:
    ITEMS[f"vessel_{t}"] = vessel(t)
    ITEMS[f"crystal_{t}"] = crystal(t)

OUT.mkdir(parents=True, exist_ok=True)
for name, img in ITEMS.items():
    write_png(OUT / f"{name}.png", img)
write_png(OUT / "cracked.png", cracked_hud())
print("wrote", len(ITEMS) + 1, "textures to", OUT)
