# Wild Dragons

<a href="https://fatlard1993.github.io/ender-index/mod/github/fatlard1993/wild-dragons"><img src="https://fatlard1993.github.io/ender-index/badge.svg" alt="Get it on ender index"></a>

Four wild dragons roost in the far End: ember, gilded, chorus and pale. Each has her own country, her own way of fighting, and an egg you can only get by killing her. A few have one in the nest already, and those fight far harder.

![A red, horned ember dragon sitting up on her roost, a round of black basalt and glowing magma sunk into an End island, her wings folded behind her](screenshots/ember-roost.jpg)

Once you have an elytra and a few shulker boxes, the End is a very large place with nothing else in it. This puts something out there past the cities: a gold speck circling over a bare island, and a reason to go and see.

## The dragons

- **Ember Dragon**, red, horned and the largest of them, over midlands and highlands alike, and rarer than the others. She breathes fire that sets you alight, and whatever ground it plays over is left under a thin sheet of lava, one to three layers deep, that sinks away in a few seconds. She spits gobs of it too. A potion of Fire Resistance is proof against all of it, but not against her jaws.
- **Gilded Dragon**, over the bare ground of the End's midlands. Slow, armoured, and the hardest hitter. She comes down on you with all her weight and throws you with it.
- **Chorus Dragon**, over the chorus groves of the highlands. She blinks from place to place when you hit her in the air, and her breath sends you a short way off, always onto solid ground.
- **Pale Dragon**, over the barrens at the islands' edges. The smallest and fastest. Her breath is cold: it freezes and slows you, and leather keeps the frost off.

Each has horns, a ridge and a tail of her own, so you can tell her by her outline: flame, gold plate, chorus stalks or icicles. No two are quite the same size, but the smallest ember dragon is larger than the largest gilded one, and so on down through chorus to pale.

![The four in flight side by side against the End's dark sky, largest first: red with a fin like flame down her back, gold, purple with pale wings, and small and ice blue](screenshots/wild-dragons.jpg)

## Finding one

- **None roost within 2,000 blocks** of the middle of the End. From there they are more and more common, out to 8,000.
- **A roost is a round of laid stone with a broken rim**: basalt and magma round a small pool of lava for an ember dragon, end stone brick for a gilded one, purpur for a chorus one, calcite and ice for a pale one. They keep clear of End cities.

## Fighting one

- **Come within 32 blocks of her roost**, where she can see you, and she fights. Get 64 blocks from it and she lets you go, and heals.
- **She tires.** After a few attacks she comes down onto her roost and lies there getting her breath back. That is the time to hit her without wings of your own. Hurt her badly enough there and she is up again early.
- **She growls before every attack**, and a shield stops all of them. It is no help against lava already burning on the ground: step out of that.
- She breaks no blocks and starts no fires, the ember dragon included: her lava is gone in seconds, sets nothing alight, does not run, and leaves anything lying in it alone.

## Her egg

**Every wild dragon leaves one egg of her own kind when she dies.** One that dies over the void leaves it on her roost.

**About one roost in six has an egg in it too**, and she is brooding: twice the health, blows half as hard again, more of them before she tires, and a shorter rest after. The bar with her name on it says so. Her egg will not budge for anybody while she lives, and touching it brings her down on you. Kill her and you have two.

With [Baby Ender Dragon](https://github.com/fatlard1993/baby-ender-dragon) the egg hatches in lava, as the ender dragon's does, and grows through the same four stages in its own colours, her horns, ridge and tail growing in from nubs. A grown one is a wild dragon again and roosts where it grew up. On its own the egg is a trophy.

## Learn more

- [The dragons](docs/dragons.md): their sizes, health and blows beside the End's other creatures, and each fight step by step.
- [Roosts](docs/roosts.md): how far out, how many, what they keep clear of, and the gilded dragon's gold.

## For server owners

### Summoning and finding

`/summon wild-dragons-justfatlard:gilded_dragon` (or `ember_dragon`, `chorus_dragon`, `pale_dragon`) brings one to roost on the ground beneath. `/locate structure wild-dragons-justfatlard:gilded_roost` (or `ember_roost`, `chorus_roost`, `pale_roost`) finds one in the End.

Roosts are laid as the land is made, so they are only in parts of the End nobody has been to yet.

### Pandorical

[Pandorical](https://github.com/fatlard1993/pandorical) is required on the server (the version this mod needs is in its `fabric.mod.json`), and on a player's client to see a dragon as a dragon; the mod will not load without it, or without [Fabric API](https://modrinth.com/mod/fabric-api), on the server. A player without Pandorical sees a ghast in her place, and it fights like a dragon.

### Development

Installing, the art pipeline and the tests are in [DEVELOPMENT.md](DEVELOPMENT.md).

### License

MIT, see [LICENSE](LICENSE).
