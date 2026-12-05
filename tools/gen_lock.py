"""8x9 padlock sprite for locked guide tabs."""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from gen_textures_lib import write_png  # noqa: E402

LOCK = [
    "..####..",
    ".#....#.",
    ".#....#.",
    "########",
    "#yyyyyy#",
    "#yyddyy#",
    "#yyddyy#",
    "#YYYYYY#",
    "########",
]
C = {".": (0, 0, 0, 0), "#": (60, 60, 60, 255), "y": (200, 200, 205, 255),
     "Y": (150, 150, 155, 255), "d": (60, 60, 60, 255)}
img = [[C[ch] for ch in row] for row in LOCK]
write_png(Path(sys.argv[1]) / "assets/genesis_hearts/textures/gui/sprites/guide/locked.png", img)
print("lock written")
