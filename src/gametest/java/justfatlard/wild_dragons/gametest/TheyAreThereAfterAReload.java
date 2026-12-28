package justfatlard.wild_dragons.gametest;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import justfatlard.pandorical.api.PandoricalApi;
import justfatlard.pandorical.gametest.Smoke;
import justfatlard.wild_dragons.DragonKind;
import justfatlard.wild_dragons.EmberLava;
import justfatlard.wild_dragons.WildDragon;
import justfatlard.wild_dragons.WildDragons;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import static justfatlard.wild_dragons.gametest.Kit.check;

/** A world closed with one of each and opened again, on peaceful, has the same three: their kind, size, health and roost. So has a half-grown gilded hatchling, with Baby Ender Dragon. */
public final class TheyAreThereAfterAReload implements FabricClientGameTest {
	private record Was(double size, float health, BlockPos roost) {}

	@Override
	public void runTest(ClientGameTestContext context) {
		if (!Smoke.full()) return;
		boolean raising = Kit.raising();
		Map<DragonKind, Was> were = new EnumMap<>(DragonKind.class);
		BlockPos middle;
		TestWorldSave save;
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			save = world.getWorldSave();
			var connection = world.getConnection();
			world.getServer().waitFor(s -> PandoricalApi.isContentReady(connection.getServerPlayer()));
			middle = world.getServer().computeOnServer(server -> {
				ServerLevel level = server.overworld();
				BlockPos feet = connection.getServerPlayer().blockPosition().atY(Kit.HEIGHT).immutable();
				for (BlockPos at : BlockPos.betweenClosed(feet.offset(-20, -2, -8), feet.offset(20, -1, 8))) level.setBlock(at, Blocks.END_STONE.defaultBlockState(), 2);
				for (DragonKind kind : DragonKind.values()) {
					BlockPos roost = feet.offset(kind.ordinal() * 12 - 18, 0, 0);
					// Off her roost, or one who had forgotten it would take the ground beneath her for it and be right.
					WildDragon dragon = Kit.spawn(level, kind, roost, Vec3.atBottomCenterOf(roost.offset(0, 0, -4)));
					dragon.setHealth(dragon.getMaxHealth() / 2);
					dragon.setMood(WildDragon.Mood.ROOSTING);
				}
				if (raising) Raising.leave(level, feet.offset(0, 0, 6), DragonKind.GILDED);
				server.setDifficulty(Difficulty.PEACEFUL, true);
				return feet;
			});
			context.waitTicks(40);
			world.getServer().runOnServer(server -> {
				for (WildDragon dragon : near(server.overworld(), middle)) were.put(dragon.kind(), new Was(dragon.size(), dragon.getHealth(), dragon.roost()));
			});
			// Closed on while it burns: it has to finish going out when the world is next open.
			world.getServer().runOnServer(server -> {
				EmberLava.lay(server.overworld(), middle.offset(0, 0, -7), EmberLava.DEEPEST);
				check(lava(server.overworld(), middle), "no lava was laid");
			});
			check(were.size() == DragonKind.values().length, "before the world was closed there were only " + were);
		}
		try (TestSingleplayerContext again = save.open()) {
			var connection = again.getConnection();
			again.getServer().waitFor(s -> PandoricalApi.isContentReady(connection.getServerPlayer()));
			System.out.println("[wild-dragons test] her lava is " + (again.getServer().computeOnServer(server -> lava(server.overworld(), middle)) ? "still burning" : "already out") + " once the world is open again");
			context.waitTicks(40);
			again.getServer().runOnServer(server -> {
				List<WildDragon> dragons = near(server.overworld(), middle);
				check(dragons.size() == DragonKind.values().length, "after a reload there are " + dragons);
				for (WildDragon dragon : dragons) {
					Was was = were.get(dragon.kind());
					check(Math.abs(dragon.size() - was.size) < 1E-4, "a " + dragon.kind() + " of size " + was.size + " came back " + dragon.size());
					check(was.roost.equals(dragon.roost()), "a " + dragon.kind() + " from " + was.roost + " came back to " + dragon.roost());
					// She heals slowly with nobody about, so a little more is right and full is not.
					check(dragon.getHealth() >= was.health && dragon.getHealth() < was.health + 20, "a " + dragon.kind() + " with " + was.health + " came back with " + dragon.getHealth());
				}
				if (raising) Raising.stillThere(server.overworld(), middle, DragonKind.GILDED);
			});
			context.waitTicks(EmberLava.DEEPEST * (EmberLava.LASTS + EmberLava.LONGER) + 20);
			again.getServer().runOnServer(server -> check(!lava(server.overworld(), middle), "lava left burning when the world was closed never went out"));
		}
		Kit.passed("TheyAreThereAfterAReload");
	}

	private static boolean lava(ServerLevel level, BlockPos middle) {
		return level.getBlockState(middle.offset(0, 0, -7)).is(WildDragons.EMBER_LAVA);
	}

	private static List<WildDragon> near(ServerLevel level, BlockPos middle) {
		return level.getEntitiesOfClass(WildDragon.class, new AABB(middle).inflate(60));
	}
}
