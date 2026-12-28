#!/usr/bin/env python3
"""Generate Wild Dragons' mod menu icon: the four eggs in a row against the End's sky, the ember and
gilded ones in front.

Each egg is the vanilla dragon egg's model seen from the front, its stepped boxes cut from the mod's own
textures (generate_textures.py), at a whole-number scale and never smoothed, so re-running produces
identical bytes.

Usage: python3 generate_icon.py
"""

import os

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.join(HERE, "src/main/resources/assets/wild-dragons-justfatlard")
SIZE = 128

# The dragon egg block's boxes, (x from, x to, y from, y to) in model pixels, y up from the bottom.
EGG = [(6, 10, 15, 16), (5, 11, 14, 15), (4, 12, 13, 14), (3, 13, 11, 13),
       (2, 14, 8, 11), (1, 15, 3, 8), (2, 14, 1, 3), (3, 13, 0, 1)]
SKY_TOP, SKY_BOTTOM = (58, 30, 78), (22, 10, 32)
STONE, STONE_LIGHT = (205, 198, 139), (221, 223, 165)


def egg(kind, scale):
    texture = Image.open(os.path.join(ASSETS, "textures/block", f"{kind}_dragon_egg.png")).convert("RGBA")
    out = Image.new("RGBA", (16, 16))
    for x0, x1, y0, y1 in EGG:
        for x in range(x0, x1):
            for y in range(y0, y1):
                r, g, b, a = texture.getpixel((x, 15 - y))
                # The far edge of each step in shade, or an egg is one flat shape.
                shade = 0.72 if x >= x1 - 2 else 1.0
                out.putpixel((x, 15 - y), (round(r * shade), round(g * shade), round(b * shade), a))
    return out.resize((16 * scale, 16 * scale), Image.NEAREST)


def main():
    icon = Image.new("RGBA", (SIZE, SIZE))
    for y in range(SIZE):
        t = (y // 8) / (SIZE // 8 - 1)
        sky = tuple(round(a + (b - a) * t) for a, b in zip(SKY_TOP, SKY_BOTTOM)) + (255,)
        for x in range(SIZE):
            icon.putpixel((x, y), sky)
    for y in range(104, SIZE):
        for x in range(SIZE):
            icon.putpixel((x, y), (STONE_LIGHT if y < 112 or (x // 8 * 5 + y // 8 * 3) % 7 == 0 else STONE) + (255,))
    icon.alpha_composite(egg("chorus", 4), (0, 38))
    icon.alpha_composite(egg("pale", 4), (64, 38))
    icon.alpha_composite(egg("gilded", 4), (43, 46))
    icon.alpha_composite(egg("ember", 4), (21, 46))
    icon.save(os.path.join(ASSETS, "icon.png"), optimize=True)
    print("wrote icon.png")


if __name__ == "__main__":
    main()
