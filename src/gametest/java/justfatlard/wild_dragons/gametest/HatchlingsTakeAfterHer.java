package justfatlard.wild_dragons.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import justfatlard.pandorical.api.PandoricalApi;
import justfatlard.pandorical.gametest.Models;
import justfatlard.pandorical.gametest.Pictures;
import justfatlard.wild_dragons.DragonKind;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * With Baby Ender Dragon, a hatchling of each kind is drawn with her mother's horns, ridge and tail end at
 * every stage, more of them each time. A part named wrongly would be left off without a word, so each is
 * looked for on the body the client built, and again once each has been saved and loaded, as one growing
 * since before she gave them a look is. With -Ppictures, a row of the four stages for each kind.
 */
public final class HatchlingsTakeAfterHer implements FabricClientGameTest {
	private static final int STAGES = 4;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (!Kit.raising()) return;
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			TestServerConnection connection = world.getConnection();
			connection.waitForChunksRender();
			server.waitFor(s -> PandoricalApi.isContentReady(connection.getServerPlayer()));
			server.runCommand("gamemode creative @a");
			Pictures.stage(context, server, Pictures.MORNING);
			BlockPos base = server.computeOnServer(s -> Pictures.ground(s.overworld(), connection.getServerPlayer().getBlockX() + 4, connection.getServerPlayer().getBlockZ()));

			for (DragonKind kind : DragonKind.values()) {
				int[] ids = server.computeOnServer(s -> {
					Pictures.clearAround(s.overworld(), base, 10, 8);
					return Raising.row(s.overworld(), base, kind);
				});
				Vec3 middle = Vec3.atBottomCenterOf(base).add(0, 1, 0);
				Pictures.look(server, middle.add(-8, 4, 7), middle.add(-1, 0, 0));
				arrived(context, ids);
				Pictures.settle(context, connection);
				hers(context, kind, "", ids);
				if (Pictures.wanted()) Pictures.frame(context, connection, kind.id.replace("_dragon", "-hatchlings"));
				int[] loaded = server.computeOnServer(s -> Raising.reloaded(s.overworld(), ids));
				arrived(context, loaded);
				hers(context, kind, " read back from its save", loaded);
				server.runOnServer(s -> {
					for (int id : loaded) s.overworld().getEntity(id).discard();
				});
			}
		}
		context.waitTicks(10);
		Kit.passed("HatchlingsTakeAfterHer");
	}

	private static void arrived(ClientGameTestContext context, int[] ids) {
		context.waitFor(client -> {
			for (int id : ids) if (client.level.getEntity(id) == null) return false;
			return true;
		});
		// What each is drawn with comes after it does.
		context.waitTicks(10);
	}

	private static void hers(ClientGameTestContext context, DragonKind kind, String how, int[] ids) {
		context.waitFor(client -> {
			for (int id : ids) if (Models.posedBody(client.level.getEntity(id), 0F, 0F) == null) return false;
			return true;
		});
		String wrong = context.computeOnClient(client -> {
			List<String> faults = new ArrayList<>();
			float before = 0;
			for (int stage = 0; stage < STAGES; stage++) {
				Function<String, ModelPart> parts = Models.posedBody(client.level.getEntity(ids[stage]), 0F, 0F).createPartLookup();
				ModelPart end = parts.apply("tail_end"), ridge = parts.apply("ridge");
				if (end == null || parts.apply("back0") == null || parts.apply("left_horn") == null) {
					faults.add(kind + " stage " + stage + how + " has not got her horns, ridge and tail");
					continue;
				}
				if (ridge.yScale != end.yScale) faults.add(kind + " stage " + stage + how + " still has the ender dragon's ridge");
				if (end.yScale <= before || end.yScale >= 1) faults.add(kind + " stage " + stage + how + " has grown to " + end.yScale + " from " + before);
				before = end.yScale;
			}
			return String.join("; ", faults);
		});
		Kit.check(wrong.isEmpty(), wrong);
	}
}
