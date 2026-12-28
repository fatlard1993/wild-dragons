package justfatlard.wild_dragons.gametest;

import justfatlard.pandorical.gametest.Smoke;
import justfatlard.wild_dragons.DragonKind;
import justfatlard.wild_dragons.WildDragons;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** With Baby Ender Dragon, each egg hatches in lava to its own kind and is that kind through every stage to the wild dragon at the end, and the vanilla egg is as it was. Without it an egg in lava is an egg in lava. */
public final class EggsHatchTheirOwnKind implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		Smoke.run(context, Kit.MOD_ID, session -> {
			boolean raising = Kit.raising();
			BlockPos feet = Kit.island(session, 14);
			DragonKind[] kinds = DragonKind.values();
			BlockPos[] eggs = new BlockPos[kinds.length + 1];
			session.onServer(server -> {
				ServerLevel level = server.overworld();
				Kit.unharmed(session.player());
				for (int i = 0; i < eggs.length; i++) {
					eggs[i] = feet.offset(-12 + i * 6, -1, 7).immutable();
					warm(level, eggs[i], i < kinds.length ? WildDragons.egg(kinds[i]) : Blocks.DRAGON_EGG);
				}
			});
			session.waitTicks(20);
			if (raising) session.onServer(server -> {
				for (BlockPos egg : eggs) Raising.nearlyHatched(server.overworld(), egg);
			});
			session.waitTicks(60);
			session.onServer(server -> {
				ServerLevel level = server.overworld();
				for (int i = 0; i < eggs.length; i++) {
					if (!raising) Kit.check(level.getBlockState(eggs[i]).is(i < kinds.length ? WildDragons.egg(kinds[i]) : Blocks.DRAGON_EGG), "an egg in lava became " + level.getBlockState(eggs[i]));
					else if (i < kinds.length) Raising.raise(level, eggs[i], kinds[i]);
					else Raising.raiseVanilla(level, eggs[i]);
				}
			});
		});
		Kit.passed("EggsHatchTheirOwnKind");
	}

	private static void warm(ServerLevel level, BlockPos egg, Block block) {
		level.setBlockAndUpdate(egg.east(), Blocks.LAVA.defaultBlockState());
		level.setBlockAndUpdate(egg, block.defaultBlockState());
	}
}
