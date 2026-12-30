"""Draws the icon pixel by pixel on a 32x32 grid: a frame with a night field in it, lifted by a piston."""
import pathlib, random, sys
from PIL import Image

random.seed(7)
P = {
    "sky": (122, 168, 196), "sky2": (142, 184, 206), "sky3": (164, 200, 214),
    "wood0": (58, 38, 22), "wood1": (104, 72, 42), "wood2": (142, 101, 60), "wood3": (176, 132, 82),
    "n0": (14, 20, 44), "n1": (21, 31, 62), "n2": (34, 48, 84), "star": (222, 228, 240), "moon": (244, 240, 220), "moon2": (206, 204, 196),
    "g0": (28, 56, 34), "g1": (40, 78, 42), "g2": (58, 104, 50),
    "s0": (66, 68, 72), "s1": (98, 100, 104), "s2": (128, 130, 134), "s3": (158, 160, 162), "iron": (196, 198, 198), "iron2": (140, 142, 146),
}
im = Image.new("RGB", (32, 32))
px = im.load()


def box(x0, y0, x1, y1, c):
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            px[x, y] = P[c] if isinstance(c, str) else P[random.choice(c)]


box(0, 0, 31, 9, "sky"); box(0, 10, 31, 19, "sky2"); box(0, 20, 31, 31, "sky3")
# Frame with mitred corners, lit from the top left.
L, T, R, B = 2, 1, 29, 17
for i, side in enumerate((("wood0",) * 4, ("wood3", "wood3", "wood1", "wood1"), ("wood3", "wood2", "wood2", "wood1"), ("wood0",) * 4)):
    top, left, right, bottom = side
    box(L + i, T + i, R - i, T + i, top); box(L + i, B - i, R - i, B - i, bottom)
    box(L + i, T + i, L + i, B - i - 1, left); box(R - i, T + i + 1, R - i, B - i, right)
# The picture: a field at night.
box(6, 5, 25, 7, "n0"); box(6, 8, 25, 9, "n1"); box(6, 10, 25, 13, "n2")
for x, y in ((7, 6), (10, 8), (12, 5), (15, 7), (18, 9), (24, 9), (8, 9)):
    px[x, y] = P["star"]
box(20, 5, 22, 7, "moon"); px[22, 7] = P["moon2"]; px[20, 7] = P["moon2"]; px[21, 6] = P["moon2"]
for i, h in enumerate((11, 11, 10, 10, 10, 11, 11, 12, 12, 12, 12, 11, 11, 11, 11, 10, 10, 10, 11, 11)):
    for y in range(h, 14):
        px[6 + i, y] = P["g2"] if y == h else P[random.choice(("g0", "g1", "g1"))]
# Piston: plank head, iron rod, stone body.
box(8, 18, 23, 20, "wood2"); box(8, 18, 23, 18, "wood3"); box(8, 20, 23, 20, "wood1"); box(8, 18, 8, 20, "wood0"); box(23, 18, 23, 20, "wood0")
box(14, 21, 17, 26, "iron"); box(17, 21, 17, 26, "iron2"); box(14, 21, 17, 21, "iron2")
box(8, 27, 23, 31, ("s1", "s2", "s2")); box(8, 27, 23, 27, "s3"); box(13, 27, 18, 27, "s0"); box(8, 27, 8, 31, "s3"); box(23, 27, 23, 31, "s0")
out = pathlib.Path(sys.argv[1]); out.parent.mkdir(parents=True, exist_ok=True)
im.resize((512, 512), Image.NEAREST).save(out, optimize=True)
