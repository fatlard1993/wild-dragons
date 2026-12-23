# Wild Dragons

<a href="https://fatlard1993.github.io/ender-index/mod/github/fatlard1993/wild-dragons"><img src="https://fatlard1993.github.io/ender-index/badge.svg" alt="Get it on ender index"></a>

Three wild dragons roost in the far End: gilded, chorus and pale. Each has her own country, her own way of fighting, and an egg you can only get by killing her.

![A gilded dragon sitting up on her roost, a round of pale brick and black stone at the edge of an End island, her wings folded behind her](screenshots/gilded-roost.jpg)

Once you have an elytra and a few shulker boxes, the End is a very large place with nothing else in it. This puts something out there past the cities: a gold speck circling over a bare island, and a reason to go and see.

## The dragons

- **Gilded Dragon**, over the bare ground of the End's midlands. The largest, slow and armoured. She comes down on you with all her weight and throws you with it.
- **Chorus Dragon**, over the chorus groves of the highlands. She blinks from place to place when you hit her in the air, and her breath sends you a short way off, always onto solid ground.
- **Pale Dragon**, over the barrens at the islands' edges. The smallest and fastest. Her breath is cold: it freezes and slows you, and leather keeps the frost off.

No two are quite the same size, but the smallest gilded dragon is larger than the largest chorus dragon, and the smallest of those larger than any pale one.

![The three in flight from a long way off against the End's dark sky, largest first: gold, purple with pale wings, and small and ice blue](screenshots/wild-dragons.jpg)

## Finding one

- **None roost within 2,000 blocks** of the middle of the End. From there they are more and more common, out to 8,000.
- **A roost is a round of laid stone with a broken rim**: end stone brick for a gilded dragon, purpur for a chorus dragon, calcite and ice for a pale one. They keep clear of End cities.

## Fighting one

- **Come within 32 blocks of her roost**, where she can see you, and she fights. Get 64 blocks from it and she lets you go, and heals.
- **She tires.** After a few attacks she comes down onto her roost and lies there getting her breath back. That is the time to hit her without wings of your own. Hurt her badly enough there and she is up again early.
- **She growls before every attack**, and a shield stops all of them.
- She breaks no blocks.

## Her egg

**Every wild dragon leaves one egg of her own kind when she dies**, and there is no other way to get one: none in her roost, none in any chest. One that dies over the void leaves it on her roost.

With [Baby Ender Dragon](https://github.com/fatlard1993/baby-ender-dragon) the egg hatches in lava, as the ender dragon's does, and grows through the same four stages in its own colours. A grown one is a wild dragon again and roosts where it grew up. On its own the egg is a trophy.

## Learn more

- [The dragons](docs/dragons.md): their sizes, health and blows beside the End's other creatures, and each fight step by step.
- [Roosts](docs/roosts.md): how far out, how many, what they keep clear of, and the gilded dragon's gold.

## For server owners

### Summoning and finding

`/summon wild-dragons-justfatlard:gilded_dragon` (or `chorus_dragon`, `pale_dragon`) brings one to roost on the ground beneath. `/locate structure wild-dragons-justfatlard:gilded_roost` (or `chorus_roost`, `pale_roost`) finds one in the End.

Roosts are laid as the land is made, so they are only in parts of the End nobody has been to yet.

### Pandorical

[Pandorical](https://github.com/fatlard1993/pandorical) is required on the server (the version this mod needs is in its `fabric.mod.json`), and on a player's client to see a dragon as a dragon; the mod will not load without it, or without [Fabric API](https://modrinth.com/mod/fabric-api), on the server. A player without Pandorical sees a ghast in her place, and it fights like a dragon.

### Development

Installing, the art pipeline and the tests are in [DEVELOPMENT.md](DEVELOPMENT.md).

### License

MIT, see [LICENSE](LICENSE).
