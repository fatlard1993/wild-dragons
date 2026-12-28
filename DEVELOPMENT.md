# Development

## Building

```
./gradlew build
```

Compiles against Pandorical's working tree as a subproject, and against Baby Ender Dragon's built jar in `../baby-ender-dragon`, for the one class that names it.

## Installing

Server-side. Drop the jar in the server's `mods/` alongside Pandorical 15.21 or later. Players need Pandorical client-side to see the dragons; without it they are sent a ghast.

## How it fits together

- `DragonKind` is the table of numbers: size range, health, armor, blow, speeds, and how long each part of a fight takes. `WildDragons` registers an entity type, an egg and a spawn egg for each, all running the one `WildDragon`, which asks its type which kind it is.
- **Size** is rolled in the constructor onto the scale attribute, about the middle of the kind's range, which the entity type and the model are both built at. The attribute is saved with every mob, so nothing else has to be.
- **Flight** is a `Mood` and a few vectors, run from `customServerAiStep`, with no goals and no pathfinder. Airborne, `travel` is a plain `move`; grounded, it is the ordinary mob's. Destinations are clamped to `LEASH`, so nothing she does can take her far from her roost.
- **No blocks are broken.** If she is pressed against something for two seconds she passes through it until she is out.
- `Footing` is the one place that decides where a player may be put or thrown. The chorus breath and the gilded dragon's shove both ask it.
- **What she leaves** comes from her loot table, set down by her own `dropFromLootTable`, on the ground beneath her or else on her roost.
- **`EmberLava`** is what an ember dragon breathes onto the ground: a block of its own, not the game's lava, laid only over air. It counts itself down on its own scheduled ticks, so it goes whether she lives, dies or is unloaded. A gob in the air is a few vectors she keeps and particles she sends.
- **Roosts** are four structures in one set, `FarPlacement` deciding which chunks. It extends vanilla's random spread, so `/locate` works, and thins it by distance. It names the sets to keep clear of by id and skips any that are not there. A roost is small enough to sit in one chunk, so its piece is laid, and its dragon added, once.
- **Gold** is whatever block is in both `#c:ores_in_ground/end_stone` and `#minecraft:gold_ores`, so no mod is named.
- **Baby Ender Dragon** asks for eggs through its `baby-ender-dragon` entrypoint; `integration/RaisedDragons` answers. Without that mod nothing ever loads the class. Its hatchlings wear their mother's horns, ridge and tail end from `entity_models/hatchling/<kind>/<stage>.json`, which `generate_models.py` writes from the same pieces as hers, reading the names of that mod's parts from `../baby-ender-dragon`.

## The art

```
python3 generate_models.py
python3 generate_textures.py
python3 generate_icon.py
```

`generate_models.py` writes the four bodies and their animations: the rest pose is a glide, `moving` beats the wings, and the server plays `hover`, `breath`, `perch` and `spent` over it. A kind's middle size is read out of `DragonKind.java`. What is each kind's alone, her horns, ridge and tail end, is in `crown`, `ridge` and `tail_end`, cut from the wing bone and from two patches of the skin the ender dragon leaves empty, which `generate_textures.py` paints. `generate_textures.py` recolours the vanilla ender dragon's skin, egg and spawn egg out of the cached Minecraft jar, so run one build first. The last two need Pillow. All three can be run again with the same result.

`Showcase` takes the readme's pictures into `screenshots/` with `-Ppictures` (run `mc-shots` over them before they are committed).

## Tests

```
./gradlew runClientGameTest -Ptest.level=full
./gradlew runClientGameTest -Ptest.level=full -Palone
```

The first runs with Baby Ender Dragon and Endermen Nests beside it, when they are built in the workspace, and the second with neither. Each run checks that it is the one it says it is.

- `EachHasHerSize`: 300 of each kind are inside its range, spread over it, no two ranges meet, and a saved one loads the size it was.
- `EachHasHerAttack`: the gilded swoop lands and throws, the chorus breath moves its target onto solid ground and she blinks when hit, the pale breath hurts, freezes and slows, the ember breath sets alight and lays lava one to three deep, which burns who stands in it, not what lies in it, and is always gone within its time, neither hurting anybody proof against fire; no block is broken or left behind.
- `NobodyIsWarpedOverTheVoid`: thousands of warps from the corners of a small island with holes in it all end with ground on every side, and from a lone pillar there are none.
- `SheKeepsToHerRoost`: too far away or in creative, nobody is fought; near, they are; past the leash she gives up, stays inside it, and heals.
- `SheTiresAndLands`: each kind's own fight brings her down onto her roost for as long as it says, and hurting her there gets her up early.
- `OneEggAKill`: one egg of her kind however she dies, on solid ground even when she dies over the void; none when she is only removed; never in the lava of an ember roost, which stays where it was put; and no other loot table or recipe has one.
- `RoostsAreFarOut`: none within 2,000 blocks, more further out, clear of cities, dens and warrens, on ground all the way under; one laid has its dragon at home and no egg; gold when there is gold to be had.
- `HatchlingsTakeAfterHer`: every kind at every stage is drawn with its mother's horns, ridge and tail end, more of them each time. With `-Ppictures` it leaves a row of each kind in the run folder.
- `EggsHatchTheirOwnKind`: each egg hatches and stays its own kind through every stage, with a save and load at each; the vanilla egg still ends in an ender dragon.
- `TheyAreThereAfterAReload`: a world closed and opened again still has them.

On a machine with no display, `xvfb-run -a -s "-screen 0 1920x1080x24"` in front of it works.

## What to check by hand

- **Whether the fights are any fun, and fair.** Fight each on foot with a bow and shield, and again with an elytra. The tests hold the numbers and not how it feels.
- **Whether a growl and a hang in the air is warning enough**, from both ends of a slow connection.
