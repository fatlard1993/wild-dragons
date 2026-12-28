#!/usr/bin/env python3
"""Generate the wild dragons' models and animations, one body for each kind.

Her trunk, limbs, wings, skull and links are the ender dragon's own, with their own places on the dragon's
skin, as the game's EnderDragonModel lays them out. The kinds differ in how much of each there is, and in the
horns, the ridge and the tail's end, which are each kind's alone: an ember dragon is finned like flame; a
gilded dragon is broad and plated, with a bull's horns and a mace for a tail; a chorus dragon is long in
the neck and tail, her spine grown with chorus stalks and a flower on each horn; a pale dragon is slight, on wings too big for her, and hung with icicles.

The rest pose is a glide, legs trailing. The moving clip beats the wings and is all a dragon needs in
the air. The others are played by the server, which knows what she is doing: hover and breath hang her
in the air, perch and spent bring her down on her feet, one with her head up and one laid out flat.

A model is built at the ender dragon's size and shrunk by one scale on its root to the middle of its
kind's range, read out of DragonKind.java so the two cannot drift; the scale attribute does the rest.

Usage: python3 generate_models.py
"""

import json
import math
import os
import re

HERE = os.path.dirname(os.path.abspath(__file__))
NS = "wild-dragons-justfatlard"
ASSETS = os.path.join(HERE, "src/main/resources/assets", NS)
KIND_JAVA = os.path.join(HERE, "src/main/java/justfatlard/wild_dragons/DragonKind.java")

# bulk: units taken off (or put on) each side of the trunk. pace: how fast the wings beat.
SHAPES = {
    "ember_dragon": dict(neck=6, tail=11, head=1.15, wing=1.1, bulk=1, plates=False, pace=0.75),
    "gilded_dragon": dict(neck=5, tail=9, head=1.2, wing=0.95, bulk=2, plates=True, pace=0.7),
    "chorus_dragon": dict(neck=7, tail=13, head=0.95, wing=1.0, bulk=-1, plates=False, pace=1.0),
    "pale_dragon": dict(neck=4, tail=9, head=1.0, wing=1.3, bulk=-4, plates=False, pace=1.5),
}

# How high the middle of the trunk rides over the feet, in the dragon's own units: half her hitbox.
FLYING = 24
NECK_RISE = -0.08
X, Y, Z = 0, 1, 2


def middle(kind):
    """The middle of the kind's size range, from the table the game reads."""
    m = re.search(r'"%s", "\w+", ([\d.]+), ([\d.]+)' % kind, open(KIND_JAVA).read())
    return (float(m.group(1)) + float(m.group(2))) / 2


def cube(uv, origin, size, mirror=False, inflate=None):
    c = {"uv": list(uv), "origin": list(origin), "size": list(size)}
    if mirror:
        c["mirror"] = True
    if inflate:
        c["inflate"] = list(inflate)
    return c


def part(pivot=(0, 0, 0), rotation=(0, 0, 0), cubes=(), children=None, scale=None):
    p = {"pivot": [round(v, 3) for v in pivot]}
    if any(rotation):
        p["rotation"] = [round(math.degrees(r), 2) for r in rotation]
    if scale is not None:
        p["scale"] = scale
    if cubes:
        p["cubes"] = list(cubes)
    if children:
        p["children"] = children
    return p


# What tells a kind by her outline: her horns, the ridge down her back and the end of her tail. Bone is
# cut from the wing's, the one long stretch of it on the skin; trim and bud are painted for her alone,
# in a corner of the skin the ender dragon leaves empty (generate_textures.py).
BONE, TRIM, BUD = (120, 88), (64, 200), (128, 200)


def ridge(kind, i):
    """What stands on one link of the neck or tail, its foot at -5."""
    if kind == "ember_dragon":
        return [cube(TRIM, (-1, -11, -3), (2, 6, 7)), cube(TRIM, (-1, -15, 1), (2, 4, 4))]
    if kind == "gilded_dragon":
        return [cube(TRIM, (-5, -8, -4), (10, 3, 8)), cube(TRIM, (-2, -10, -3), (4, 2, 7))]
    if kind == "chorus_dragon":
        # A stalk that turns out and up, as the plant does, to one side and then the other.
        side = 1 if i % 4 == 0 else -1
        return [cube((48, 0), (-1, -8, -3), (2, 3, 6))] if i % 2 else [cube(TRIM, (-1, -11, -1), (2, 6, 2)),
            cube(TRIM, (min(side, side * 4), -9, -1), (3, 2, 2)), cube(TRIM, (min(side * 2, side * 4), -12, -1), (2, 3, 2))]
    return [cube(TRIM, (-0.5, -15, -1), (1, 10, 3)), cube(TRIM, (-4, -10, 0), (1, 5, 2)), cube(TRIM, (3, -10, 0), (1, 5, 2))]


def pair(name, x, y, z, turn, cubes, children=lambda s: None):
    """The same on either side of her head; cubes and turn are the left's, the right's their mirror."""
    out = {}
    for side, s in (("left", 1), ("right", -1)):
        flipped = [dict(c, origin=[c["origin"][0] if s > 0 else -c["origin"][0] - c["size"][0], *c["origin"][1:]]) for c in cubes]
        out[f"{side}_{name}"] = part((s * x, y, z), (turn[0], s * turn[1], s * turn[2]), flipped, children(s))
    return out


def crown(kind):
    if kind == "ember_dragon":
        return pair("horn", 5.5, -7, -2, (0.45, 0.3, 0), [cube(BONE, (-1.5, -1.5, 0), (3, 3, 13))], lambda s: {
            "horn_tip": part((0, 0, 12.5), (0.45, -s * 0.25, 0), [cube(BONE, (-1, -1, 0), (2, 2, 10))])}) | \
            pair("frill", 8, 1, 2, (0, 0.55, 0), [cube(TRIM, (-0.5, -5, 0), (1, 9, 7)), cube(TRIM, (-0.5, -3, 7), (1, 5, 4))])
    if kind == "gilded_dragon":
        return pair("horn", 7, -5, -3, (0, -0.2, -0.15), [cube(BONE, (0, -2.5, -2.5), (9, 5, 5))], lambda s: {
            "horn_tip": part((s * 8, 1, 0), (-0.35, 0, -s * 0.15), [cube(BONE, (-1.5, -12, -1.5), (3, 12, 3))])}) | \
            {"brow": part((0, -8, -8), (0.15, 0, 0), [cube(TRIM, (-7, -3, -3), (14, 3, 9))])}
    if kind == "chorus_dragon":
        return pair("horn", 4.5, -7, -3, (-0.15, 0, 0.35), [cube(BONE, (-1, -8, -1), (2, 8, 2)), cube(BUD, (-2, -11, -2), (4, 4, 4))])
    return pair("horn", 5, -7, 0, (0.95, 0.22, 0), [cube(BONE, (-1, -1, 0), (2, 2, 13)), cube(TRIM, (-0.5, -0.5, 13), (1, 1, 8))]) | \
        {"crest": part((0, -8, -5), (-0.35, 0, 0), [cube(TRIM, (-1, -9, -1), (2, 9, 3)), cube(TRIM, (-1, -6, 2), (2, 6, 3))])}


def tail_end(kind):
    """What she carries past the last link."""
    if kind == "ember_dragon":
        return part((0, 0, 4), cubes=[cube(TRIM, (-1, -8, 0), (2, 16, 7)), cube(TRIM, (-1, -5, 7), (2, 10, 6)), cube(TRIM, (-1, -2, 13), (2, 4, 6))])
    if kind == "gilded_dragon":
        return part((0, 0, 4), cubes=[cube(TRIM, (-7, -6, 0), (14, 12, 14)), cube(BONE, (-11, -2, 5), (22, 4, 4)), cube(BONE, (-2, -10, 5), (4, 20, 4))])
    if kind == "chorus_dragon":
        # Forked, one arm turning up and the other down.
        return part((0, 0, 4), cubes=[cube(TRIM, (-1.5, -1.5, 0), (3, 3, 8)), cube(TRIM, (-6, -1.5, 5), (12, 3, 3)),
            cube(TRIM, (3, -7.5, 5), (3, 6, 3)), cube(TRIM, (-6, 1.5, 5), (3, 5, 3)), cube(TRIM, (-1, -1, 8), (2, 2, 6))])
    return part((0, 0, 4), children={f"shard{i}": part((0, 0, 0), (0, turn, 0), [cube(TRIM, (-1.5, -0.5, 0), (3, 1, long))])
        for i, (turn, long) in enumerate(((-0.75, 11), (-0.36, 15), (0, 18), (0.36, 15), (0.75, 11)))})


# How much of a kind's own horns, ridge and tail end a hatchling of hers has at each of Baby Ender Dragon's
# stages. Those bodies are that mod's; read from beside this one for the names of their parts.
GROWN = {"baby": 0.45, "young": 0.6, "adolescent": 0.78, "young_adult": 0.92}
HATCHLINGS = os.path.join(HERE, "../baby-ender-dragon/src/main/resources/assets/baby-ender-dragon-justfatlard/pandorical/entity_models")


def names(parts):
    return [n for name, p in parts.items() for n in (name, *names(p.get("children", {})))]


def hatchling(kind, stage):
    """What a stage's body has in place of the ender dragon's horns and plates, each piece shrunk toward the skin it stands on."""
    grown = GROWN[stage]
    model = json.load(open(os.path.join(HATCHLINGS, f"{stage}.json")))
    links = sorted((n for n in names(model["parts"]) if re.fullmatch(r"(neck|tail)\d+", n)), key=lambda n: (n[:4], int(n[4:])))
    add = {}
    for name in links:
        add[name] = {"ridge": part((0, -5 + 5 * grown, 0), cubes=ridge(kind, int(name[4:])), scale=grown)}
    add[[n for n in links if n.startswith("tail")][-1]]["tail_end"] = dict(tail_end(kind), scale=grown)
    add["head"] = {"horns": part(children={name: dict(p, scale=grown) for name, p in crown(kind).items()})}
    # None in the middle of her back, where a rider sits once she is big enough to carry one.
    back = (-22, 20) if stage in ("adolescent", "young_adult") else (-22, -8, 6, 20)
    add["body"] = {"back": part(children={f"back{i}": part((0, -12 + 7.5 * grown, z), cubes=ridge(kind, 2 * i), scale=round(1.5 * grown, 3))
        for i, z in enumerate(back)})}
    return {"add": add}


def chain(kind, count, name, first, rest, rise, last=None):
    link = last
    for i in reversed(range(count)):
        link = f"{name}{i}", part(first if i == 0 else rest, (rise, 0, 0), [
            cube((192, 104), (-5, -5, -5), (10, 10, 10)),
            *ridge(kind, i),
        ], {link[0]: link[1]} if link else None)
    return link


def head(kind, scale, level):
    return "head", part((0, 0, -10), (level, 0, 0), [
        cube((176, 44), (-6, -1, -24), (12, 5, 16)),
        cube((112, 30), (-8, -8, -10), (16, 16, 16)),
        cube((112, 0), (-5, -3, -22), (2, 2, 4), True),
        cube((112, 0), (3, -3, -22), (2, 2, 4), True),
    ], {"jaw": part((0, 4, -8), (0, 0, 0), [cube((176, 65), (-6, 0, -16), (12, 4, 16))]), **crown(kind)}, scale)


# A leg is (its top's y on the trunk, [(y, z of each joint on the one above)], sole's y), and a pose of
# one is the turn at each joint, trailing behind in flight.
HIND = dict(top=(12, 18), joints=[(32, -4), (31, 4)], sole=6)
FRONT = dict(top=(4, -22), joints=[(20, -1), (23, 0)], sole=4)
HIND_FLYING = (1.0, 0.5, 0.75)
FRONT_FLYING = (1.3, -0.5, 0.75)


def drop(leg, pose):
    """How far below the trunk's middle the sole of a posed leg comes."""
    y, z = leg["sole"], 0
    for (py, pz), a in reversed(list(zip([(0, 0)] + leg["joints"], pose))):
        y, z = y * math.cos(a) - z * math.sin(a), y * math.sin(a) + z * math.cos(a)
        y, z = y + py, z + pz
    return y + leg["top"][0]


def crouch(leg, height, sign):
    """The bend, thigh one way and shin the other, that puts the sole flat on the ground from this height."""
    low, high = 0.0, 1.5
    for _ in range(40):
        bend = (low + high) / 2
        if drop(leg, (sign * bend, -2 * sign * bend, sign * bend)) > height:
            low = bend
        else:
            high = bend
    return sign * bend, -2 * sign * bend, sign * bend


def legs():
    out = {}
    for side, s in ((1, "left"), (-1, "right")):
        for name, x, leg, pose, boxes in (
            ("hind", 16, HIND, HIND_FLYING, [cube((0, 0), (-8, -4, -8), (16, 32, 16)),
                cube((196, 0), (-6, -2, 0), (12, 32, 12)), cube((112, 0), (-9, 0, -20), (18, 6, 24))]),
            ("front", 12, FRONT, FRONT_FLYING, [cube((112, 104), (-4, -4, -4), (8, 24, 8)),
                cube((226, 138), (-3, -1, -3), (6, 24, 6)), cube((144, 104), (-4, 0, -12), (8, 4, 16))])):
            foot = part((0, *leg["joints"][1]), (pose[2], 0, 0), [boxes[2]])
            shin = part((0, *leg["joints"][0]), (pose[1], 0, 0), [boxes[1]], {f"{s}_{name}_foot": foot})
            out[f"{s}_{name}_leg"] = part((side * x, *leg["top"]), (pose[0], 0, 0), [boxes[0]], {f"{s}_{name}_leg_tip": shin})
    return out


# (y turn, z turn) of the left wing and of its tip; the right mirrors them.
GLIDE = ((-0.25, -0.15), (0.0, 0.2))
FOLDED = ((-1.0, -0.95), (-0.35, 2.1))
DROOPED = ((-0.95, 0.12), (1.5, 0.12))


def wings(size):
    (wy, wz), (ty, tz) = GLIDE
    left = part((12, -10, -20), (0, wy, wz), [
        cube((112, 88), (0, -4, -4), (56, 8, 8), True), cube((-56, 88), (0, 0, 2), (56, 0, 56), True),
    ], {"left_wing_tip": part((56, 0, 0), (0, ty, tz), [
        cube((112, 136), (0, -2, -2), (56, 4, 4), True), cube((-56, 144), (0, 0, 2), (56, 0, 56), True)])}, size)
    right = part((-12, -10, -20), (0, -wy, -wz), [
        cube((112, 88), (-56, -4, -4), (56, 8, 8)), cube((-56, 88), (-56, 0, 2), (56, 0, 56)),
    ], {"right_wing_tip": part((-56, 0, 0), (0, -ty, -tz), [
        cube((112, 136), (-56, -2, -2), (56, 4, 4)), cube((-56, 144), (-56, 0, 2), (56, 0, 56))])}, size)
    return {"left_wing": left, "right_wing": right}


def model(kind, st):
    b = st["bulk"]
    trunk = [cube((0, 0), (-12, -12, -32), (24, 24, 64), inflate=(b, b / 2, 0))]
    if st["plates"]:
        trunk += [cube((220, 53), (x, -16, z), (2, 6, 12), inflate=(1, 1, 1)) for x in (-12, 10) for z in (-22, -4, 14)]
    # The ridge stands half as tall again along her back, on the trunk's own top.
    children = {f"back{i}": part((0, -12 - b / 2 + 7.5, z), cubes=ridge(kind, 2 * i), scale=1.5) for i, z in enumerate((-22, -8, 6, 20))}
    for name, p in (chain(kind, st["neck"], "neck", (0, -2, -34), (0, 0, -10), NECK_RISE, head(kind, st["head"], -NECK_RISE * st["neck"])),
                    chain(kind, st["tail"], "tail", (0, -6, 37), (0, 0, 10), -0.02, ("tail_end", tail_end(kind)))):
        children[name] = p
    children.update(legs())
    children.update(wings(st["wing"]))
    return {
        "texture": f"{NS}:textures/entity/{kind}.png",
        "texture_size": [256, 256],
        "parts": {"dragon": part((0, 24, 0), children={"body": part((0, -FLYING, 0), cubes=trunk, children=children)},
                                 scale=round(middle(kind), 4))},
        "animation": {
            "look": "head",
            "moving": {"animation": f"{NS}:{kind}_moving", "pace": st["pace"], "strength": 2.5},
            "attack": f"{NS}:{kind}_attack",
        },
    }


# ---- Animations: keyframes in degrees and model units, added to the glide.

def track(target, frames):
    return {"target": target, "keyframes": [
        {"time": round(t, 3), "value": [round(v, 2) for v in value], "interpolation": "catmullrom"} for t, value in frames]}


def wave(length, amplitude, axis, phase=0.0, still=(0, 0, 0), beats=1):
    """Whole sine waves on one axis over the clip's length, about a held turn."""
    frames = []
    steps = 8 * beats
    for i in range(steps + 1):
        value = list(still)
        value[axis] += amplitude * math.sin(2 * math.pi * (beats * i / steps + phase))
        frames.append((length * i / steps, value))
    return frames


def beat(length, swing, beats=1):
    bones = {}
    for s, side in (("left", 1), ("right", -1)):
        bones[f"{s}_wing"] = [track("rotation", wave(length, side * swing, Z, beats=beats))]
        bones[f"{s}_wing_tip"] = [track("rotation", wave(length, side * swing * 0.7, Z, -0.15, beats=beats))]
    bones["body"] = [track("position", wave(length, 3, Y, 0.0, beats=beats))]
    return bones


def swaying(st, length, bones, tail=4.0, neck=1.5, lift=0.0):
    for i in range(st["tail"]):
        bones[f"tail{i}"] = [track("rotation", wave(length, tail, Y, i * 0.09))]
    for i in range(st["neck"]):
        bones[f"neck{i}"] = [track("rotation", wave(length, neck, X, 0.25 + i * 0.05, (lift, 0, 0)))]
    bones["head"] = [track("rotation", [(0, [-lift * st["neck"], 0, 0]), (length, [-lift * st["neck"], 0, 0])])]
    return bones


def moving(st):
    return {"length": 1.0, "looping": True, "bones": swaying(st, 1.0, beat(1.0, 34))}


def hover(st):
    bones = swaying(st, 1.0, beat(1.0, 46), tail=3, lift=-5)
    return {"length": 1.0, "looping": True, "bones": bones}


def breath(st):
    clip = hover(st)
    clip["bones"]["jaw"] = [track("rotation", wave(1.0, 4, X, still=(32, 0, 0), beats=2))]
    return clip


def grounded(st, height, wing, length, lift, droop, breathing):
    """On her feet with the middle of her trunk at a height, wings put away, head held up or let down."""
    bones = {}
    down = FLYING - height
    bones["body"] = [track("position", wave(length, breathing, Y, still=(0, down, 0)))]
    for s, side in (("left", 1), ("right", -1)):
        for name, leg, pose, sign in (("hind", HIND, HIND_FLYING, -1), ("front", FRONT, FRONT_FLYING, 1)):
            for joint, at, to in zip((f"{s}_{name}_leg", f"{s}_{name}_leg_tip", f"{s}_{name}_foot"), pose, crouch(leg, height, sign)):
                turn = [math.degrees(to - at), 0, 0]
                bones[joint] = [track("rotation", [(0, turn), (length, turn)])]
        for joint, at, to in ((f"{s}_wing", GLIDE[0], wing[0]), (f"{s}_wing_tip", GLIDE[1], wing[1])):
            turn = [0, side * math.degrees(to[0] - at[0]), side * math.degrees(to[1] - at[1])]
            bones[joint] = [track("rotation", [(0, turn), (length, turn)])]
    for i in range(st["tail"]):
        bones[f"tail{i}"] = [track("rotation", wave(length, 3, Y, i * 0.08, (droop if i < 3 else -droop * 3 / max(1, st["tail"] - 3), 0, 0)))]
    for i in range(st["neck"]):
        bones[f"neck{i}"] = [track("rotation", wave(length, 1, X, i * 0.05, (lift, 0, 0)))]
    level = [-lift * st["neck"], 0, 0]
    bones["head"] = [track("rotation", [(0, level), (length, level)])]
    return {"length": length, "looping": True, "bones": bones}


def attack(st):
    return {"length": 0.5, "looping": False, "bones": {
        "jaw": [track("rotation", [(0, [0, 0, 0]), (0.15, [35, 0, 0]), (0.3, [0, 0, 0]), (0.5, [0, 0, 0])])],
        "neck0": [track("rotation", [(0, [0, 0, 0]), (0.15, [-8, 0, 0]), (0.3, [12, 0, 0]), (0.5, [0, 0, 0])])],
    }}


def part_names(parts):
    names = set(parts)
    for p in parts.values():
        names |= part_names(p.get("children", {}))
    return names


def write(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f:
        json.dump(data, f, indent=1)
        f.write("\n")


def main():
    for kind, st in SHAPES.items():
        m = model(kind, st)
        clips = {
            "moving": moving(st), "attack": attack(st), "hover": hover(st), "breath": breath(st),
            "perch": grounded(st, 30, FOLDED, 4.0, -9, 5, 0.4),
            "spent": grounded(st, 20, DROOPED, 1.6, 60 / st["neck"] / 4, 4, 1.5),
        }
        for clip, animation in clips.items():
            missing = set(animation["bones"]) - part_names(m["parts"])
            if missing:
                raise SystemExit(f"{kind}_{clip} moves {sorted(missing)}, which the model has not got")
            write(os.path.join(ASSETS, "animations", f"{kind}_{clip}.json"), animation)
        write(os.path.join(ASSETS, "pandorical/entity_models", f"{kind}.json"), m)
        for stage in GROWN:
            write(os.path.join(ASSETS, "pandorical/entity_models/hatchling", kind, f"{stage}.json"), hatchling(kind, stage))
        print(kind, "scale", m["parts"]["dragon"]["scale"])


if __name__ == "__main__":
    main()
