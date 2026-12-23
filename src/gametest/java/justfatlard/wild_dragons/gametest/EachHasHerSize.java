package justfatlard.wild_dragons.gametest;

import justfatlard.pandorical.gametest.Smoke;
import justfatlard.wild_dragons.DragonKind;
import justfatlard.wild_dragons.WildDragon;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import static justfatlard.wild_dragons.gametest.Kit.check;

/** Every dragon is within her kind's range and they are not all alike; no two kinds' ranges meet; and one is the same size loaded as saved. */
public final class EachHasHerSize implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		Smoke.run(context, Kit.MOD_ID, session -> session.onServer(server -> {
			for (DragonKind kind : DragonKind.values()) {
				double least = 1, most = 0;
				for (int i = 0; i < 300; i++) {
					WildDragon dragon = Kit.create(server.overworld(), kind);
					double size = dragon.size();
					check(size >= kind.smallest - 1E-4 && size <= kind.largest + 1E-4, "a " + kind + " is " + size + " of an ender dragon");
					check(Math.abs(dragon.getBbWidth() - 5.5 * size) < 0.05, "a " + kind + " of size " + size + " is " + dragon.getBbWidth() + " wide");
					least = Math.min(least, size);
					most = Math.max(most, size);
					if (i % 100 == 0) {
						double again = Kit.loaded(server.overworld(), dragon).size();
						check(Math.abs(again - size) < 1E-4, "a " + kind + " saved at " + size + " loads at " + again);
					}
				}
				check(most - least > (kind.largest - kind.smallest) * 0.8, kind + "s are all between " + least + " and " + most);
				for (DragonKind other : DragonKind.values()) {
					check(other == kind || other.largest < kind.smallest || kind.largest < other.smallest, kind + " and " + other + " can be one size");
				}
			}
		}));
		Kit.passed("EachHasHerSize");
	}
}
