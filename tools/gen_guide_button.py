"""Guide button sprites (20x18): a red book with a heart on a vanilla-style button."""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from gen_textures_lib import write_png  # noqa: E402

OUT = Path(sys.argv[1])

BOOK = [
    "....................",
    "....................",
    "......##########....",
    ".....#rrrrrrrrrr#...",
    ".....#rRRRRRRRRr#...",
    "....#rRRRhhRhhRr#...",
    "....#rRRhhhhhhhr#...",
    "....#rRRhhhhhhhr#...",
    "...#rRRRRhhhhhRr#...",
    "...#rRRRRRhhhRRr#...",
    "...#rRRRRRRhRRRr#...",
    "..#rRRRRRRRRRRr#....",
    "..#pppppppppppp#....",
    "..#PPPPPPPPPPPP#....",
    "...############.....",
    "....................",
    "....................",
    "....................",
]
COLORS = {
    "#": (40, 15, 15),
    "r": (120, 25, 30),
    "R": (175, 40, 45),
    "h": (255, 210, 215),
    "p": (235, 225, 200),
    "P": (200, 190, 165),
}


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
            if ch in COLORS:
                img[y][x] = (*COLORS[ch], 255)
    return img


sprites = OUT / "assets" / "genesis_hearts" / "textures" / "gui" / "sprites"
write_png(sprites / "guide_button.png", button(False))
write_png(sprites / "guide_button_highlighted.png", button(True))
print("guide button written")
