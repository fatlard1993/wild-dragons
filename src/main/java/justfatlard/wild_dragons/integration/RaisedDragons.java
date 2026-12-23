package justfatlard.wild_dragons.integration;

import justfatlard.baby_ender_dragon.api.DragonBreeds;
import justfatlard.wild_dragons.DragonKind;
import justfatlard.wild_dragons.Main;
import justfatlard.wild_dragons.WildDragon;
import justfatlard.wild_dragons.WildDragons;

/** Each egg hatches to its own kind and grows into a wild one that roosts where it grew up. Loaded only when Baby Ender Dragon asks. */
public final class RaisedDragons implements DragonBreeds {
	@Override
	public void register(Registry registry) {
		for (DragonKind kind : DragonKind.values()) {
			registry.add(Main.id(kind.id), WildDragons.egg(kind), WildDragons.skin(kind), WildDragons.type(kind), WildDragon::settleAt);
		}
	}
}
