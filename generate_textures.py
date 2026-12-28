#!/usr/bin/env python3
"""Paint the wild dragons' skins and eggs from the vanilla art, and draw their spawn eggs.

A skin is the ender dragon's, recoloured. Its pixels fall into three greys that never meet - the wing
membrane, the scales and the bones - and the eyes and mouth, the only colour on it. Each group gets a
ramp of its own, stretched across that group's own range, so the scales vanilla paints two shades apart
still show once they are gold. What is each kind's alone is painted in a corner the ender dragon leaves empty.

Usage: python3 generate_textures.py [path/to/minecraft-client.jar]
"""

import io
import os
import sys
import zipfile

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
TEXTURES = os.path.join(HERE, "src/main/resources/assets/wild-dragons-justfatlard/textures")

# Greys, darkest and lightest, that each part of the vanilla skin is painted in.
MEMBRANE, SCALES, BONES = (3, 19), (20, 30), (60, 140)

PALETTES = {
    "ember": dict(membrane=((150, 48, 10), (244, 132, 30)), scales=((132, 14, 14), (222, 44, 28)),
                  bones=((44, 32, 34), (104, 80, 74)), glow=(255, 206, 60),
                  egg=((58, 10, 12), (148, 24, 18), (255, 146, 34))),
    "gilded": dict(membrane=((110, 44, 12), (190, 92, 28)), scales=((206, 128, 26), (255, 206, 72)),
                   bones=((196, 146, 60), (255, 244, 176)), glow=(255, 70, 30),
                   egg=((96, 58, 12), (168, 112, 28), (255, 220, 96))),
    "chorus": dict(membrane=((206, 160, 214), (250, 222, 250)), scales=((158, 88, 178), (222, 148, 226)),
                   bones=((190, 170, 120), (246, 240, 196)), glow=(130, 255, 190),
                   egg=((112, 72, 124), (164, 118, 170), (250, 230, 246))),
    "pale": dict(membrane=((120, 176, 214), (186, 226, 246)), scales=((196, 208, 220), (248, 252, 255)),
                 bones=((150, 170, 190), (226, 238, 248)), glow=(20, 120, 255),
                 egg=((150, 170, 190), (212, 224, 234), (96, 186, 240))),
}

# A spawn egg is drawn, not recoloured: the ender dragon's is black on black, and any lighter colour leaves it flat.
# . clear, # edge, 1-6 shell dark to light.
SHELL = [
    "................",
    "......####......",
    "....##4554##....",
    "...#45665543#...",
    "...#56665543#...",
    "..#4566554433#..",
    "..#4555554433#..",
    ".#455555444332#.",
    ".#445554444332#.",
    ".#444544443322#.",
    ".#344444333322#.",
    ".#233333333221#.",
    "..#2233332211#..",
    "..#1222222111#..",
    "...##111111##...",
    ".....######.....",
]
# Laid over the shell, a space leaving it: a-d horn dark to light, x-z markings, * eye, o its dim side.
EMBER_LOOK = [
    " #dd#      #dd# ",
    " #dcc#    #ccd# ",
    "  ##cb#  #bc##  ",
    "    #a    a#    ",
    "                ",
    "       yx       ",
    "      xyyx      ",
    "       xx       ",
    "   #**    **#   ",
    "    #o*  *o#    ",
    "                ",
    "    x      x    ",
    "   xyx xx xyx   ",
    "   yzyxyyxyzy   ",
    "     zyzzyz     ",
    "                ",
]
GILDED_LOOK = [
    " d#          #d ",
    " cd#        #dc ",
    " #cc#      #cc# ",
    "  #bc#    #cb#  ",
    "   #a      a#   ",
    "       xy       ",
    "      x  y      ",
    "       xy       ",
    "   #**    **#   ",
    "    #o*  *o#    ",
    "                ",
    "    x  xy  x    ",
    "   xyx xx xyx   ",
    "     xx  xx     ",
    "                ",
    "                ",
]
CHORUS_LOOK = [
    " #yy#      #yy# ",
    "#yzzy#    #yzzy#",
    "#xyyx#    #xyyx#",
    " ##cb#    #bc## ",
    "   #a      a#   ",
    "                ",
    "      yz        ",
    "      xy        ",
    "   #**    **#   ",
    "    #o*  *o#    ",
    "                ",
    "   yz      yz   ",
    "   xy  yz  xy   ",
    "       xy       ",
    "                ",
    "                ",
]
PALE_LOOK = [
    " d    ##      d ",
    "#d#  #zz#    #d#",
    "#cd# #zy#   #dc#",
    " #cc##yx#  #cc# ",
    "  #b  yx    b#  ",
    "      x         ",
    "                ",
    "                ",
    "   #**    **#   ",
    "    #o*  *o#    ",
    "  z          x  ",
    "  yz        xy  ",
    "   yz  zy  xy   ",
    "    yzzyyxxy    ",
    "                ",
    "                ",
]
SPAWN_EGGS = {
    "ember": dict(over=EMBER_LOOK, edge="#2a0608", eye="#ffe060", dim="#c87810",
        shell="#54080c #7c0e10 #a81a16 #ce2c1e #e8482c #ff7a4c", horn="#3a2a2c #5e4844 #8c7068 #c4a898", marks="#d8480c #ff9420 #ffe070"),
    "gilded": dict(over=GILDED_LOOK, edge="#3a1a06", eye="#ff3a1e", dim="#a01408",
        shell="#6e3408 #9c540c #c97c14 #eba426 #fbc944 #ffe98c", horn="#5c3a18 #94683a #cfa766 #f6e2ae", marks="#8a4408 #a85c0c #fff0a8"),
    "chorus": dict(over=CHORUS_LOOK, edge="#2a1030", eye="#8effc4", dim="#1f8a68",
        shell="#4c2258 #6c357c #8f4ea0 #ae68be #ca8ad6 #e6bdee", horn="#4a3a58 #6f5a7c #9a86a4 #d8c8d8", marks="#8a5a9a #ecd4f0 #ffffff"),
    "pale": dict(over=PALE_LOOK, edge="#26384e", eye="#1c7cff", dim="#0c3a8c",
        shell="#5a7492 #7f9ab6 #a4bcd2 #c6d8e6 #e2edf5 #ffffff", horn="#3c6a94 #5c9cc8 #92d0f0 #dcf6ff", marks="#5c9cc8 #7cc4ec #b8ecff"),
}


def find_jar():
    if len(sys.argv) > 1:
        return sys.argv[1]
    for line in open(os.path.join(HERE, "gradle.properties")):
        if line.split("=")[0].strip() == "minecraft_version":
            jar = os.path.expanduser(f"~/.gradle/caches/fabric-loom/{line.split('=')[1].strip()}/minecraft-client.jar")
            if os.path.exists(jar):
                return jar
    raise SystemExit("no Minecraft client jar in the gradle cache: build once, or pass one")


def vanilla(jar, path):
    with zipfile.ZipFile(jar) as z:
        return Image.open(io.BytesIO(z.read("assets/minecraft/textures/" + path))).convert("RGBA")


def ramp(ends, t):
    t = min(1.0, max(0.0, t))
    return tuple(round(a + (b - a) * t) for a, b in zip(*ends))


def skin(dragon, palette):
    out = Image.new("RGBA", dragon.size)
    for y in range(dragon.height):
        for x in range(dragon.width):
            r, g, b, a = dragon.getpixel((x, y))
            if a == 0:
                continue
            if max(r, g, b) - min(r, g, b) > 20:
                bright = max(r, g, b) / 255
                colour = tuple(round(c * bright) for c in palette["glow"])
            else:
                for name, (low, high) in (("membrane", MEMBRANE), ("scales", SCALES), ("bones", BONES)):
                    if r <= high or name == "bones":
                        colour = ramp(palette[name], (r - low) / (high - low))
                        break
            out.putpixel((x, y), colour + (a,))
    return out


# A corner of the skin the ender dragon leaves empty: what each kind's own horns, ridge and tail end are cut
# from (TRIM and BUD in generate_models.py).
TRIM, BUD = (64, 200, 64, 32), (128, 200, 64, 32)
FLAME = ((255, 226, 104), (255, 172, 40), (242, 104, 24), (196, 44, 18), (140, 16, 14))


def tiled(out, box, tile, ends=None):
    """A block's own texture over the box, in its own colours or in a ramp of ours."""
    left, top, width, height = box
    greys = [sum(tile.getpixel((x, y))[:3]) for x in range(16) for y in range(16)]
    low, high = min(greys), max(greys)
    for y in range(height):
        for x in range(width):
            pixel = tile.getpixel((x % 16, y % 16))[:3]
            out.putpixel((left + x, top + y), (ramp(ends, (sum(pixel) - low) / (high - low)) if ends else pixel) + (255,))


def trim(out, kind, jar):
    if kind == "ember":
        # Burning at the edge that stands free and red at the root, in tongues of uneven length.
        left, top, width, height = TRIM
        for x in range(width):
            tongue = (0, 2, 1, 3, 1, 0, 2)[x % 7]
            for y in range(height):
                out.putpixel((left + x, top + y), FLAME[min(4, max(0, (y - 1 - tongue) // 3))] + (255,))
    elif kind == "gilded":
        tiled(out, TRIM, vanilla(jar, "block/gold_block.png"), ((168, 92, 20), (255, 232, 120)))
    elif kind == "chorus":
        tiled(out, TRIM, vanilla(jar, "block/chorus_plant.png"), ((112, 74, 130), (224, 184, 226)))
        tiled(out, BUD, vanilla(jar, "block/chorus_flower.png"))
    else:
        tiled(out, TRIM, vanilla(jar, "block/packed_ice.png"), ((84, 164, 232), (206, 238, 255)))


def egg(shell, palette):
    shades = sorted({shell.getpixel((x, y))[:3] for x in range(16) for y in range(16)}, key=lambda c: (max(c) - min(c) > 20, sum(c)))
    assert len(shades) == 3, shades
    to = dict(zip(shades, palette["egg"]))
    out = Image.new("RGBA", shell.size)
    for x in range(16):
        for y in range(16):
            out.putpixel((x, y), to[shell.getpixel((x, y))[:3]] + (255,))
    return out


def rgba(colour):
    return tuple(int(colour[i:i + 2], 16) for i in (1, 3, 5)) + (255,)


def spawn_egg(look):
    """The shell in shades of its own, under what tells the kind: her horns, eyes and markings."""
    key = {"#": look["edge"], "*": look["eye"], "o": look["dim"]}
    for signs, part in (("123456", "shell"), ("abcd", "horn"), ("xyz", "marks")):
        key.update(zip(signs, look[part].split()))
    out = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            sign = look["over"][y][x].strip() or SHELL[y][x]
            if sign != ".":
                out.putpixel((x, y), rgba(key[sign]))
    return out


def main():
    jar = find_jar()
    dragon = vanilla(jar, "entity/enderdragon/dragon.png")
    shell = vanilla(jar, "block/dragon_egg.png")
    for folder in ("entity", "block", "item"):
        os.makedirs(os.path.join(TEXTURES, folder), exist_ok=True)
    for kind, palette in PALETTES.items():
        painted = skin(dragon, palette)
        trim(painted, kind, jar)
        painted.save(os.path.join(TEXTURES, "entity", f"{kind}_dragon.png"), optimize=True)
        egg(shell, palette).save(os.path.join(TEXTURES, "block", f"{kind}_dragon_egg.png"), optimize=True)
        spawn_egg(SPAWN_EGGS[kind]).save(os.path.join(TEXTURES, "item", f"{kind}_dragon_spawn_egg.png"), optimize=True)
        print("painted", kind)


if __name__ == "__main__":
    main()
