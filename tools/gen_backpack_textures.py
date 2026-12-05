"""Backpack textures: five tiers, the empty-slot outline, unpack button icons, and layout mockups.

Usage: python gen_backpack_textures.py <out_dir>
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from gen_textures_lib import write_png  # noqa: E402

OUT = Path(sys.argv[1])
CLEAR = (0, 0, 0, 0)


def hexc(h, a=255):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def from_map(rows, pal):
    return [[pal.get(ch, CLEAR) for ch in row.ljust(len(rows[0]), ".")] for row in rows]


# ---- 1. Leather Pouch (Pouch age) --------------------------------------------------------------
POUCH = [
    "................",
    "................",
    "......o..o......",
    ".....oSooSo.....",
    "......oSSo......",
    ".....oLLLLo.....",
    "....oLlLLLdo....",
    "...oLllLLLLdo...",
    "..oLllLLLLLLdo..",
    "..oLlLLLLLLLdo..",
    "..oLLLLLLLLLdo..",
    "..oLLLLLLLLddo..",
    "..odLLLLLLLddo..",
    "...oddLLLLddo...",
    "....oddddddo....",
    ".....oooooo.....",
]
POUCH_PAL = {"o": hexc("#2e1a0c"), "S": hexc("#e3cf9a"), "l": hexc("#c08a55"), "L": hexc("#8e5d32"), "d": hexc("#5e3a1c")}

# ---- 2. Satchel (Copper Tools age): flap bag on a strap, copper buckle -------------------------
SATCHEL = [
    "................",
    "....ssssssss....",
    "...s........s...",
    "..s..........s..",
    "..s..........s..",
    ".oooooooooooooo.",
    ".oFffffffffffFo.",
    ".oFFFFFFFFFFFFo.",
    ".oFFFFFFFFFFFFo.",
    ".oFFFFFcCFFFFFo.",
    ".ooooooCcoooooo.",
    ".oBBBBBBBBBBBBo.",
    ".oBBBBBBBBBBBbo.",
    ".oBBBBBBBBBBbbo.",
    ".obbbbbbbbbbbbo.",
    ".oooooooooooooo.",
]
SATCHEL_PAL = {"o": hexc("#2b170a"), "s": hexc("#6a4123"), "F": hexc("#a0673a"), "f": hexc("#c4854f"),
               "B": hexc("#86522b"), "b": hexc("#5b3518"), "c": hexc("#f0a060"), "C": hexc("#b55a24")}

# ---- 3-5. Backpack shape (shared), recoloured per tier ------------------------------------------
PACK = [
    "................",
    ".....oooooo.....",
    ".....o....o.....",
    "...oooooooooo...",
    "..oTttttttttTo..",
    "..oTTTTTTTTTTo..",
    "..oTTTTiITTTTo..",
    ".ooBBBBIiBBBBoo.",
    ".oPoBBBBBBBBoPo.",
    ".oPoBooooooBoPo.",
    ".oPoBoKKKKoBoPo.",
    ".oPoBoKkkKoBoPo.",
    ".opoBooooooBopo.",
    ".oooBBBBBBBBooo.",
    "..obbbbbbbbbbo..",
    "..oooooooooooo..",
]
EXPLORER = [
    "..oooooooooooo..",
    ".oRrrrrrrrrrrRo.",
    ".oRRRRRRRRRRRRo.",
    ".oooooooooooooo.",
    "..oTttttttttTo..",
    "..oTTTTTTTTTTo..",
    "..oTTTTiITTTTo..",
    ".ooBBBBIiBBBBoo.",
    ".oPoBBBBBBBBoPo.",
    ".oPoBooooooBoPo.",
    ".oPoBoKKKKoBoPo.",
    ".oPoBoKkkKoBoPo.",
    ".oPoBooooooBoPo.",
    ".opoBBBBBBBBopo.",
    ".oooBbbbbbbbooo.",
    "..oooooooooooo..",
]
BACKPACK_PAL = {  # Iron Tools age: brown leather, iron buckle
    "o": hexc("#2b170a"), "T": hexc("#a06a38"), "t": hexc("#c08850"), "B": hexc("#8a5a30"), "b": hexc("#5b3518"),
    "P": hexc("#7a4c27"), "p": hexc("#5a3518"), "K": hexc("#9a6537"), "k": hexc("#b67c47"),
    "i": hexc("#f2f2f2"), "I": hexc("#a8a8a8"),
}
EXPLORER_PAL = {  # Diamond Tools age: green canvas, red bedroll, diamond clasp
    "o": hexc("#16241a"), "T": hexc("#3f6b4a"), "t": hexc("#5a8c62"), "B": hexc("#345a3d"), "b": hexc("#22382a"),
    "P": hexc("#2c4c34"), "p": hexc("#1f3626"), "K": hexc("#4a7a55"), "k": hexc("#6a9a72"),
    "i": hexc("#a6f3f1"), "I": hexc("#1fa3b4"), "R": hexc("#b8473c"), "r": hexc("#d66a5c"),
}
VOID_PAL = {  # End age: obsidian-purple with a glowing ender clasp
    "o": hexc("#07040c"), "T": hexc("#2a1f3d"), "t": hexc("#45346a"), "B": hexc("#1e1630"), "b": hexc("#120c1e"),
    "P": hexc("#241a38"), "p": hexc("#170f26"), "K": hexc("#2f2348"), "k": hexc("#4a3870"),
    "i": hexc("#7bf3e0"), "I": hexc("#1d8f7c"),
}


def voidpack():
    img = from_map(PACK, VOID_PAL)
    glow = hexc("#c86bff")
    for x, y in ((6, 10), (9, 11), (4, 13), (11, 13)):
        img[y][x] = glow
    # ender-eye sparkles around the bag
    for x, y, a in ((1, 3, 220), (14, 4, 180), (0, 11, 140), (15, 9, 200)):
        img[y][x] = hexc("#c86bff", a)
    return img


# ---- v2: one rounded backpack shape, recoloured per material -------------------------------------
# Ramp letters: 0 outline (darkest) .. 5 highlight. c/C/k = clasp light/mid/dark. Front face is 10 px
# wide (x2..11), the side panel 2 px (x12..13) gives the bag depth.
FRONT = {
    4: "5444444443",
    5: "5444444443",
    6: "4353535332",   # stitching under the lid's top
    7: "4333333332",
    8: "1111cC1111",   # lid edge with the clasp
    9: "4333kk3332",
    10: "4311111132",  # front pocket
    11: "4314444132",
    12: "4313333132",
    13: "4311111122",
    14: "2222222221",
}
FRONT_PLAIN = {**FRONT, 10: "4333333332", 11: "4333333332", 12: "4333333332", 13: "3333333322"}
SIDE = {4: "21", 5: "21", 6: "21", 7: "21", 8: "11", 9: "21", 10: "k1", 11: "21", 12: "21", 13: "21", 14: "11"}


# (x, text) per row. Body is x2..13: outline, 8 px front, 2 px side panel, outline. Corners round off
# over two rows top and bottom. The lid has a tongue in the middle that ends in the clasp.
PACK_V2 = [
    (6, "0000"),                    # carry handle
    (5, "04..20"),
    (5, "03..10"),
    (4, "00000000"),
    (3, "0544443210"),
    (2, "054444443210"),            # lid
    (2, "044444433210"),
    (2, "043333332210"),
    (2, "011333311110"),            # lid edge, tongue continues
    (2, "0431cC132210"),            # clasp
    (2, "0433kk332210"),
    (2, "042222222k10"),            # front pocket, side strap buckle
    (2, "042444422210"),
    (2, "042333322210"),
    (3, "0222222110"),
    (4, "00000000"),
]
PLAIN_ROWS = {11: (2, "043333332k10"), 12: (2, "043333332210"), 13: (2, "033333322210")}


def pack_v2(ramp, clasp, pocket=True, extra=None):
    pal = {str(i): hexc(h) for i, h in enumerate(ramp)}
    pal.update(c=hexc(clasp[0]), C=hexc(clasp[1]), k=hexc(clasp[2]))
    g = [["."] * 16 for _ in range(16)]
    for y, (x0, text) in enumerate(PACK_V2):
        if not pocket and y in PLAIN_ROWS:
            x0, text = PLAIN_ROWS[y]
        for i, ch in enumerate(text):
            g[y][x0 + i] = ch
    if extra:
        extra(g, pal)
    return [[pal.get(ch, CLEAR) for ch in row] for row in g]


LEATHER = ("#2a1408", "#5a2e14", "#7a4020", "#9a5530", "#b8714a", "#d6926a")
COPPER = ("#3a160b", "#7a3420", "#a24a2c", "#c4663d", "#e0875a", "#f6b48c")
IRON = ("#262626", "#636363", "#8a8a8a", "#b0b0b0", "#d2d2d2", "#f4f4f4")
DIAMOND = ("#0a3236", "#1c7378", "#2a9e9e", "#45c3bd", "#7be3da", "#c6fbf4")
ABYSS = ("#04070b", "#0c161d", "#13222c", "#1b303c", "#26414f", "#365a6b")
SILVER = ("#f4f4f4", "#a8a8a8", "#4a4a4a")
DARK_IRON = ("#9a9a9a", "#555555", "#2a2a2a")
GOLD = ("#fff2a0", "#e8b84a", "#7a5410")


TRIM = {  # (row, x): trim shade. a = light, b = mid, d = dark
    # handle
    (1, 6): "a", (2, 6): "b", (1, 9): "b", (2, 9): "d",
    # top corner caps
    (4, 4): "a", (4, 5): "b", (5, 3): "a", (6, 3): "b",
    (4, 10): "b", (4, 11): "d", (5, 11): "b", (5, 12): "d", (6, 12): "d",
    # lid rim
    (8, 3): "b", (8, 4): "b", (8, 9): "b", (8, 10): "b", (8, 11): "d", (8, 12): "d",
    # pocket rim
    (11, 4): "a", (11, 5): "b", (11, 6): "b", (11, 7): "b", (11, 8): "b", (11, 9): "d",
    # bottom corner caps
    (13, 3): "b", (14, 4): "b", (13, 12): "d", (14, 11): "d",
}


def trimmed(metal, sparkles=()):
    """Leather pack with metal (or glowing) trim; metal = (light, mid, dark)."""
    def apply(g, pal):
        pal.update(a=hexc(metal[0]), b=hexc(metal[1]), d=hexc(metal[2]))
        for (y, x), ch in TRIM.items():
            g[y][x] = ch
        for x, y in sparkles:
            g[y][x] = "a"
    return apply


COPPER_TRIM = ("#ffd2b0", "#f08848", "#a0431c")
DARK_LEATHER = ("#1c0d05", "#3e1f0c", "#573016", "#6e4022", "#875532", "#a26c46")
IRON_TRIM = ("#f4f4f4", "#b0b0b0", "#5e5e5e")
DIAMOND_TRIM = ("#d2fffa", "#4cd0c8", "#1c7378")
VOID_TRIM = ("#e6b3ff", "#a24ee0", "#5a1f8a")


def voidpack_v2(g, pal):
    trimmed(VOID_TRIM)(g, pal)
    ender_eye(g, pal)


def ender_eye(g, pal):
    # a tiny ender eye stitched on the front pocket
    pal["e"], pal["E"] = hexc("#7bf3e0"), hexc("#1d8f7c")
    g[12][6], g[12][7] = "e", "E"
    g[13][6], g[13][7] = "E", "E"


# ---- Empty backpack slot outline (like vanilla's empty armour slot icons) ------------------------
SLOT_ICON = [
    "................",
    "................",
    "......####......",
    "......#..#......",
    "....########....",
    "...#........#...",
    "...#.######.#...",
    "...#........#...",
    "..##.#....#.##..",
    "..##.#....#.##..",
    "..##.######.##..",
    "..##........##..",
    "...#........#...",
    "...##########...",
    "................",
    "................",
]

# ---- Button icons (12x12) -----------------------------------------------------------------------
TO_CHEST = [
    ".....ww.....",
    ".....ww.....",
    "...wwwwww...",
    "....wwww....",
    ".....ww.....",
    "............",
    ".oooooooooo.",
    ".oCcccccCCo.",
    ".ooooggoooo.",
    ".oCCCggCCCo.",
    ".oCCCCCCCCo.",
    ".oooooooooo.",
]
TO_INV = [
    ".....ww.....",
    ".....ww.....",
    "...wwwwww...",
    "....wwww....",
    ".....ww.....",
    "............",
    ".dddd.dddd..",
    ".dSSd.dSSd..",
    ".dSSd.dSSd..",
    ".dddd.dddd..",
    "............",
    "............",
]
ICON_PAL = {"w": hexc("#ffffff"), "o": hexc("#2b170a"), "C": hexc("#a0673a"), "c": hexc("#c4854f"),
            "g": hexc("#e8b84a"), "d": hexc("#373737"), "S": hexc("#8b8b8b")}


# ---- Layout mockups ------------------------------------------------------------------------------
def mockup(left_slots, right_slots, chest_rows=3):
    """Container screen (chest + player inventory) with 3-wide backpack panels at real GUI pixel size."""
    panel_w = 3 * 18 + 14
    chest_w, chest_h = 176, 114 + chest_rows * 18
    left = panel_w + 4 if left_slots else 0
    right = panel_w + 4 if right_slots else 0
    side_h = lambda n: 18 + ((n + 2) // 3) * 18 + 6
    tallest = max(chest_h, side_h(left_slots) if left_slots else 0, side_h(right_slots) if right_slots else 0)
    W, H = left + chest_w + right, tallest
    chest_y = (H - chest_h) // 2
    img = [[CLEAR] * W for _ in range(H)]

    def fill(x0, y0, x1, y1, c):
        for y in range(max(0, y0), min(H, y1)):
            for x in range(max(0, x0), min(W, x1)):
                img[y][x] = c

    def panel(x, y, w, h):
        fill(x, y, x + w, y + h, hexc("#000000"))
        fill(x + 1, y + 1, x + w - 1, y + h - 1, hexc("#c6c6c6"))
        fill(x + 1, y + 1, x + w - 2, y + 3, hexc("#ffffff"))
        fill(x + 1, y + 1, x + 3, y + h - 2, hexc("#ffffff"))
        fill(x + 3, y + h - 3, x + w - 1, y + h - 1, hexc("#555555"))
        fill(x + w - 3, y + 3, x + w - 1, y + h - 1, hexc("#555555"))

    def slot(x, y, tint=None):
        fill(x - 1, y - 1, x + 17, y + 17, hexc("#373737"))
        fill(x, y, x + 17, y + 17, hexc("#ffffff"))
        fill(x, y, x + 16, y + 16, tint or hexc("#8b8b8b"))

    def side(x, n):
        h = side_h(n)
        y0 = (H - h) // 2
        panel(x, y0, panel_w, h)
        fill(x + 7, y0 + 7, x + 30, y0 + 10, hexc("#404040"))  # title stand-in
        for k in range(2):  # the two unpack buttons, as small icon buttons in the title bar
            bx = x + panel_w - 7 - 14 * (2 - k)
            fill(bx, y0 + 3, bx + 13, y0 + 15, hexc("#000000"))
            fill(bx + 1, y0 + 4, bx + 12, y0 + 14, hexc("#6f6f6f"))
            fill(bx + 1, y0 + 4, bx + 12, y0 + 6, hexc("#a8a8a8"))
        for i in range(n):
            slot(x + 7 + (i % 3) * 18, y0 + 18 + (i // 3) * 18, hexc("#9a7a5a"))

    cx = left
    panel(cx, chest_y, chest_w, chest_h)
    fill(cx + 8, chest_y + 6, cx + 50, chest_y + 9, hexc("#404040"))
    for r in range(chest_rows):
        for c in range(9):
            slot(cx + 8 + c * 18, chest_y + 18 + r * 18)
    iy = chest_y + 18 + chest_rows * 18 + 14
    fill(cx + 8, iy - 8, cx + 60, iy - 5, hexc("#404040"))
    for r in range(3):
        for c in range(9):
            slot(cx + 8 + c * 18, iy + r * 18)
    for c in range(9):
        slot(cx + 8 + c * 18, iy + 58)
    if left_slots:
        side(0, left_slots)
    if right_slots:
        side(left + chest_w + 4, right_slots)
    return img


def icon_button(icon_rows, highlight):
    """14x14 vanilla-style button with a 12x12 icon in the middle."""
    w = h = 14
    face = (128, 128, 128, 255) if highlight else (100, 100, 100, 255)
    border = (255, 255, 255, 255) if highlight else (0, 0, 0, 255)
    img = [[face] * w for _ in range(h)]
    for i in range(w):
        img[0][i] = img[h - 1][i] = border
        img[i][0] = img[i][w - 1] = border
    for i in range(1, w - 1):
        img[1][i] = img[i][1] = (160, 160, 160, 255)
        img[h - 2][i] = img[i][w - 2] = (60, 60, 60, 255)
    icon = from_map(icon_rows, ICON_PAL)
    for y in range(12):
        for x in range(12):
            if icon[y][x][3]:
                img[y + 1][x + 1] = icon[y][x]
    return img


SHOW_FRAME = [
    "..AAAAAAAAAAAAAAAA..",
    ".ABBBBBBBBBBBBBBBBC.",
] + ["ABffffffffffffffffFA"] * 14 + [
    ".AFFFFFFFFFFFFFFFFC.",
    "..AAAAAAAAAAAAAAAA..",
]


def show_button(highlight):
    """20x18 empty frame in the vanilla recipe-book button's rounded shape; the worn pack is drawn on top in game."""
    if highlight:
        pal = {"A": (0, 7, 62, 255), "B": (255, 255, 255, 255), "C": (0, 7, 62, 255),
               "F": (52, 62, 117, 255), "f": (136, 146, 201, 255)}
    else:
        pal = {"A": (0, 0, 0, 255), "B": (255, 255, 255, 255), "C": (12, 5, 0, 255),
               "F": (85, 85, 85, 255), "f": (198, 198, 198, 255)}
    return from_map(SHOW_FRAME, pal)


OUT.mkdir(parents=True, exist_ok=True)
write_png(OUT / "buttons" / "show.png", show_button(False))
write_png(OUT / "buttons" / "show_highlighted.png", show_button(True))
for name, rows in (("unpack_to_chest", TO_CHEST), ("unpack_to_inventory", TO_INV)):
    write_png(OUT / "buttons" / f"{name}.png", icon_button(rows, False))
    write_png(OUT / "buttons" / f"{name}_highlighted.png", icon_button(rows, True))
write_png(OUT / "backpack_pouch.png", pack_v2(LEATHER, DARK_IRON, pocket=False))
write_png(OUT / "backpack_satchel.png", pack_v2(DARK_LEATHER, COPPER_TRIM, extra=trimmed(COPPER_TRIM)))
write_png(OUT / "backpack_backpack.png", pack_v2(DARK_LEATHER, IRON_TRIM, extra=trimmed(IRON_TRIM)))
write_png(OUT / "backpack_explorer.png", pack_v2(DARK_LEATHER, DIAMOND_TRIM, extra=trimmed(DIAMOND_TRIM)))
write_png(OUT / "backpack_voidpack.png", pack_v2(ABYSS, GOLD, extra=voidpack_v2))
write_png(OUT / "empty_slot_backpack.png", from_map(SLOT_ICON, {"#": (220, 220, 220, 150)}))
write_png(OUT / "unpack_to_chest.png", from_map(TO_CHEST, ICON_PAL))
write_png(OUT / "unpack_to_inventory.png", from_map(TO_INV, ICON_PAL))
write_png(OUT / "mock_backpack_27.png", mockup(27, 0))
write_png(OUT / "mock_voidpack_54.png", mockup(27, 27))
print("backpack textures written to", OUT)
