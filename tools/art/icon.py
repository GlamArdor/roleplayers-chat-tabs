"""Draws the mod icon: an in-character speech bubble in front of an out-of-character one, with the
unread lamp lit on the back one. Same palette as the other Roleplayer's mods: parchment on a dark,
warm tile.

    python tools/art/icon.py

Drawn four times over and scaled down, which is all the anti-aliasing PIL needs.
"""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter

OUT = Path(__file__).resolve().parents[2] / "src/main/resources/assets/roleplayerschattabs/icon.png"
SIZE = 256
K = 4
S = SIZE * K

TILE = (43, 37, 33, 255)
TILE_EDGE = (28, 24, 21, 255)
INK = (30, 25, 22, 255)
PARCHMENT = (232, 220, 192, 255)
PARCHMENT_SHADE = (205, 190, 158, 255)
LINES = (92, 74, 58, 255)
BLUE = (111, 146, 184, 255)
BLUE_SHADE = (88, 118, 152, 255)
BLUE_LIGHT = (196, 220, 244, 255)
LAMP = (240, 196, 96)


def s(v):
    return int(v * K)


def bubble(draw, box, tail, fill, shade, radius):
    """A rounded bubble with a tail; outlined in ink, shaded along the bottom."""
    x0, y0, x1, y1 = box
    o = s(5)
    draw.rounded_rectangle((s(x0) - o, s(y0) - o, s(x1) + o, s(y1) + o), s(radius) + o, fill=INK)
    draw.polygon([(s(x) , s(y)) for x, y in tail], fill=INK)
    draw.rounded_rectangle((s(x0), s(y0), s(x1), s(y1)), s(radius), fill=shade)
    draw.rounded_rectangle((s(x0), s(y0), s(x1), s(y1) - s(6)), s(radius), fill=fill)
    inner = [(tail[0][0] + 7, tail[0][1] - 2), (tail[1][0] - 7, tail[1][1] - 2),
             ((tail[2][0] + tail[0][0]) / 2 + 2, tail[2][1] - 9)]
    draw.polygon([(s(x), s(y)) for x, y in inner], fill=shade)


def main():
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle((0, 0, S - 1, S - 1), s(40), fill=TILE_EDGE)
    d.rounded_rectangle((s(6), s(6), S - s(6), S - s(6)), s(36), fill=TILE)

    # Back bubble: out of character, the (( in it, tail to the right.
    bubble(d, (98, 40, 222, 128), [(176, 124), (204, 124), (214, 152)], BLUE, BLUE_SHADE, 22)
    for cx in (150, 174):
        d.arc((s(cx - 14), s(50), s(cx + 14), s(90)), 115, 245, fill=BLUE_LIGHT, width=s(9))

    # Front bubble: in character, lines of text, tail to the lower left.
    bubble(d, (34, 94, 180, 196), [(58, 192), (92, 192), (46, 226)], PARCHMENT, PARCHMENT_SHADE, 22)
    for y, x1 in ((120, 156), (142, 146), (164, 120)):
        d.rounded_rectangle((s(56), s(y), s(x1), s(y + 8)), s(4), fill=LINES)

    # The lamp, lit: a soft halo first, then the bulb over it.
    glow = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    g = ImageDraw.Draw(glow)
    cx, cy, r = 214, 46, 20
    g.ellipse((s(cx - r * 1.9), s(cy - r * 1.9), s(cx + r * 1.9), s(cy + r * 1.9)), fill=LAMP + (150,))
    glow = glow.filter(ImageFilter.GaussianBlur(s(9)))
    img = Image.alpha_composite(img, glow)
    d = ImageDraw.Draw(img)
    o = s(5)
    d.ellipse((s(cx - r) - o, s(cy - r) - o, s(cx + r) + o, s(cy + r) + o), fill=INK)
    d.ellipse((s(cx - r), s(cy - r), s(cx + r), s(cy + r)), fill=LAMP + (255,))
    d.ellipse((s(cx - 9), s(cy - 11), s(cx + 5), s(cy + 3)), fill=(255, 246, 214, 255))

    img.resize((SIZE, SIZE), Image.LANCZOS).save(OUT)
    print("written", OUT)


if __name__ == "__main__":
    main()
