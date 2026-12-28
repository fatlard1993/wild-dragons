package justfatlard.wild_dragons.gametest;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import justfatlard.pandorical.api.PandoricalApi;
import justfatlard.pandorical.gametest.Pictures;
import justfatlard.wild_dragons.DragonKind;
import justfatlard.wild_dragons.WildDragon;
import justfatlard.wild_dragons.WildDragons;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The pictures for the readme and docs, in the far End: each on the roost the generator gave her, the
 * gilded one in flight, the ember one with her jaw open, the four in the sky side by side,
 * and each of them from above.
 */
public final class Showcase implements FabricClientGameTest {
	private static final Set<ChunkPos> TAKEN = new HashSet<>();

	@Override
	public void runTest(ClientGameTestContext context) {
		if (!Pictures.wanted()) return;
		try (TestSingleplayerContext world = Pictures.world(context, 20261222L)) {
			TestServerContext server = world.getServer();
			TestServerConnection connection = world.getConnection();
			server.waitFor(s -> PandoricalApi.isContentReady(connection.getServerPlayer()));
			Pictures.stage(context, server, Pictures.MORNING);

			for (DragonKind kind : DragonKind.values()) {
				Vec3 home = goTo(server, connection, kind);
				double back = 7 + kind.width() * 1.8;
				look(server, home.add(-back * 0.6, 3.5, back), home.add(0, 1, 0));
				Pictures.settle(context, connection);
				// Her own doing, not a pose: she is on her roost, and nobody a spectator could be is worth getting up for.
				server.runOnServer(s -> {
					for (WildDragon dragon : near(s.getLevel(Level.END), home, 12)) {
						dragon.setMood(WildDragon.Mood.ROOSTING);
						dragon.snapTo(home.x, home.y, home.z, 50F, 0F);
						turn(dragon, 50F);
					}
				});
				context.waitTicks(20);
				Pictures.shoot(context, connection, kind.id.replace("_dragon", "-roost"));
			}

			Vec3 home = goTo(server, connection, DragonKind.GILDED);
			Vec3 sky = home.add(0, 40, 0);
			server.runOnServer(s -> {
				ServerLevel end = s.getLevel(Level.END);
				near(end, home, 60).forEach(Entity::discard);
				stood(end, DragonKind.GILDED, sky, "moving", 50F);
			});
			look(server, sky.add(-3, -4, 9), sky.add(0, 0.8, 0));
			Pictures.settle(context, connection);
			context.waitTicks(4);
			Pictures.shoot(context, connection, "gilded-dragon-in-flight");

			server.runOnServer(s -> {
				ServerLevel end = s.getLevel(Level.END);
				near(end, home, 80).forEach(Entity::discard);
				stood(end, DragonKind.EMBER, sky, "breath", 50F);
			});
			look(server, sky.add(-4, -3, 11), sky.add(0, 0.8, 0));
			Pictures.settle(context, connection);
			context.waitTicks(4);
			Pictures.shoot(context, connection, "ember-dragon-breathing");

			server.runOnServer(s -> {
				ServerLevel end = s.getLevel(Level.END);
				near(end, home, 80).forEach(Entity::discard);
				for (DragonKind kind : DragonKind.values()) stood(end, kind, sky.add(new double[] {-14, -2, 6.5, 12.5}[kind.ordinal()], 0, 0), "moving", 60F);
			});
			look(server, sky.add(0, -5, 23), sky.add(0, 0.5, 0));
			Pictures.settle(context, connection);
			Pictures.shoot(context, connection, "wild-dragons");

			for (DragonKind kind : DragonKind.values()) {
				server.runOnServer(s -> {
					ServerLevel end = s.getLevel(Level.END);
					near(end, home, 80).forEach(Entity::discard);
					stood(end, kind, sky, "moving", 50F);
				});
				// From above and ahead, where her horns, ridge and tail all show.
				look(server, sky.add(-kind.width() * 0.3, kind.width() * 1.1, kind.width() * 1.9), sky.add(0, 0.4, 0));
				Pictures.settle(context, connection);
				context.waitTicks(4);
				Pictures.shoot(context, connection, kind.id.replace('_', '-') + "-from-above");
			}
		}
	}

	/** To a roost of the kind, with as little highland behind it as there is to be had: cities and chorus stand on highland, and in the way. */
	private static Vec3 goTo(TestServerContext server, TestServerConnection connection, DragonKind kind) {
		return server.computeOnServer(s -> {
			ServerLevel end = s.getLevel(Level.END);
			EndSites.Site site = kind == DragonKind.CHORUS ? EndSites.first(end, kind, 2500) : EndSites.best(end, kind, 2500, 40, chunk -> highlandsBehind(end, chunk) + (TAKEN.stream().anyMatch(taken -> taken.getChessboardDistance(chunk) < 4) ? 1000 : 0));
			// Ember and gilded like the same ground, and what is best for one is best for both.
			TAKEN.add(site.chunk());
			EndSites.place(end, site);
			BlockPos at = site.piece().floor().above();
			connection.getServerPlayer().teleportTo(end, at.getX(), at.getY() + 12, at.getZ() + 20, Set.of(), 180F, 20F, true);
			return Vec3.atBottomCenterOf(at);
		});
	}

	private static int highlandsBehind(ServerLevel end, ChunkPos chunk) {
		int highlands = 0;
		for (int back = -1; back <= 12; back++) {
			for (int side = -back - 2; side <= back + 2; side++) {
				BlockPos there = new BlockPos(chunk.getMiddleBlockX() + side * 16, 64, chunk.getMiddleBlockZ() - back * 16);
				if (end.getUncachedBiome(there.getX(), 64, there.getZ()).is(Biomes.END_HIGHLANDS)) highlands++;
			}
		}
		return highlands;
	}

	private static List<WildDragon> near(ServerLevel end, Vec3 at, double reach) {
		return end.getEntitiesOfClass(WildDragon.class, new AABB(at, at).inflate(reach));
	}

	private static void look(TestServerContext server, Vec3 from, Vec3 at) {
		double dx = at.x - from.x, dy = at.y - (from.y + 1.62), dz = at.z - from.z;
		server.runCommand("execute in minecraft:the_end run tp @a %.2f %.2f %.2f %.1f %.1f".formatted(from.x, from.y, from.z,
			-Math.toDegrees(Math.atan2(dx, dz)), -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)))));
	}

	private static void stood(ServerLevel end, DragonKind kind, Vec3 at, String clip, float yaw) {
		WildDragon dragon = Kit.create(end, kind);
		dragon.settleAt(BlockPos.containing(at));
		dragon.snapTo(at.x, at.y, at.z, yaw, 0F);
		turn(dragon, yaw);
		end.addFreshEntity(dragon);
		pose(dragon, clip);
	}

	private static void turn(WildDragon dragon, float yaw) {
		dragon.setYRot(yaw);
		dragon.setYHeadRot(yaw);
		dragon.setYBodyRot(yaw);
	}

	private static void pose(WildDragon dragon, String clip) {
		dragon.setNoAi(true);
		PandoricalApi.animations().play(dragon, WildDragons.clip(dragon.kind(), clip), true);
	}
}
