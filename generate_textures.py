#!/usr/bin/env python3
"""Paint the wild dragons' skins, their eggs and their spawn eggs from the vanilla art.

A skin is the ender dragon's, recoloured. Its pixels fall into three greys that never meet - the wing
membrane, the scales and the bones - and the eyes and mouth, the only colour on it. Each group gets a
ramp of its own, stretched across that group's own range, so the scales vanilla paints two shades apart
still show once they are gold.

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


def egg(shell, palette):
    shades = sorted({shell.getpixel((x, y))[:3] for x in range(16) for y in range(16)}, key=lambda c: (max(c) - min(c) > 20, sum(c)))
    assert len(shades) == 3, shades
    to = dict(zip(shades, palette["egg"]))
    out = Image.new("RGBA", shell.size)
    for x in range(16):
        for y in range(16):
            out.putpixel((x, y), to[shell.getpixel((x, y))[:3]] + (255,))
    return out


def recoloured(sprite, palette):
    """A vanilla spawn egg in a kind's scales, its spots in her membrane."""
    lights = sorted(sum(sprite.getpixel((x, y))[:3]) for x in range(16) for y in range(16) if sprite.getpixel((x, y))[3])
    low, high = lights[0], lights[-1]
    out = Image.new("RGBA", sprite.size)
    for x in range(16):
        for y in range(16):
            r, g, b, a = sprite.getpixel((x, y))
            if a == 0:
                continue
            glow = max(r, g, b) - min(r, g, b) > 60
            out.putpixel((x, y), (palette["glow"] if glow else ramp(palette["scales"], (r + g + b - low) / (high - low))) + (a,))
    return out


def main():
    jar = find_jar()
    dragon = vanilla(jar, "entity/enderdragon/dragon.png")
    shell = vanilla(jar, "block/dragon_egg.png")
    sprite = vanilla(jar, "item/ender_dragon_spawn_egg.png")
    for folder in ("entity", "block", "item"):
        os.makedirs(os.path.join(TEXTURES, folder), exist_ok=True)
    for kind, palette in PALETTES.items():
        skin(dragon, palette).save(os.path.join(TEXTURES, "entity", f"{kind}_dragon.png"), optimize=True)
        egg(shell, palette).save(os.path.join(TEXTURES, "block", f"{kind}_dragon_egg.png"), optimize=True)
        recoloured(sprite, palette).save(os.path.join(TEXTURES, "item", f"{kind}_dragon_spawn_egg.png"), optimize=True)
        print("painted", kind)


if __name__ == "__main__":
    main()
