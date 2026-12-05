"""Guide button v2 (20x18): leather-bound book with gold trim and a faceted Kindled heart gem on the cover.

Usage: python gen_guide_button_v2.py <out_dir>  -> guide_button.png, guide_button_highlighted.png
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from gen_textures_lib import write_png  # noqa: E402


def hexc(h):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255)


C = {
    "o": hexc("#1e0a0e"),  # outline
    "s": hexc("#3f0d18"),  # spine (dark)
    "S": hexc("#5a1424"),  # spine highlight
    "c": hexc("#6e1a2c"),  # cover
    "C": hexc("#8a2438"),  # cover, lit edge
    "g": hexc("#e8b84a"),  # gold
    "G": hexc("#a8772a"),  # gold, shaded
    "p": hexc("#f1e6c8"),  # page edges
    "P": hexc("#c9b993"),  # page shadow lines
    # Kindled crystal ramp for the cover gem
    "0": hexc("#3d0a17"), "1": hexc("#861a33"), "2": hexc("#c42c48"),
    "3": hexc("#e94f66"), "4": hexc("#ff93a0"), "5": hexc("#fff1f3"),
}

# 15 wide x 14 tall, placed at (3, 2) inside the 20x18 button
BOOK = [
    "ooooooooooooo..",
    "osSCCCCCCCCCCo.",
    "osSgggggggggCoo",
    "osSg.00.00.gCop",
    "osSg0453320gCop",
    "osSg0433221gCop",
    "osSg.03321.gCop",
    "osSg..021..gCop",
    "osSg...0...gCop",
    "osSGGGGGGGGGcop",
    "osScccccccccco p".replace(" ", ""),
    "ooooooooooooooP",
    ".opPpPpPpPpPpPo",
    "..oooooooooooo.",
]


def button(highlight):
    w, h = 20, 18
    face = (205, 205, 205) if highlight else (180, 180, 180)
    img = [[(*face, 255) for _ in range(w)] for _ in range(h)]
    light = (255, 255, 255) if highlight else (235, 235, 235)
    dark = (85, 85, 85)
    border = (255, 255, 255) if highlight else (0, 0, 0)
    for x in range(w):
        img[0][x] = (*border, 255)
        img[h - 1][x] = (*border, 255)
        img[1][x] = (*light, 255)
        img[h - 2][x] = (*dark, 255)
    for y in range(h):
        img[y][0] = (*border, 255)
        img[y][w - 1] = (*border, 255)
        if 0 < y < h - 1:
            img[y][1] = (*light, 255)
            img[y][w - 2] = (*dark, 255)
    for y, row in enumerate(BOOK):
        for x, ch in enumerate(row):
            if ch == ".":
                # inside the gold frame, '.' is cover; outside it's the button face
                if 3 <= y <= 8 and 4 <= x <= 10:
                    img[y + 2][x + 3] = C["c"]
                continue
            img[y + 2][x + 3] = C[ch]
    return img


out = Path(sys.argv[1])
write_png(out / "guide_button.png", button(False))
write_png(out / "guide_button_highlighted.png", button(True))
print("guide button v2 written")
