package justfatlard.wild_dragons.gametest;

import justfatlard.pandorical.gametest.Smoke;
import justfatlard.wild_dragons.Footing;
import justfatlard.wild_dragons.WildDragon;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import static justfatlard.wild_dragons.gametest.Kit.check;

/**
 * From the very corner of a small island, thousands of chorus teleports all end on solid ground with
 * ground on every side; from a lone pillar there is nowhere to go, and nobody goes. A shove is known to
 * be off the edge before it is given.
 */
public final class NobodyIsWarpedOverTheVoid implements FabricClientGameTest {
	private static final int HALF = 6;

	@Override
	public void runTest(ClientGameTestContext context) {
		Smoke.run(context, Kit.MOD_ID, session -> {
			BlockPos feet = Kit.island(session, HALF);
			session.onServer(server -> {
				ServerLevel level = server.overworld();
				ServerPlayer player = session.player();
				// Holes too: the edge of an island is not its only void.
				for (BlockPos hole : new BlockPos[] {feet.offset(2, 0, 2), feet.offset(-3, 0, 1)}) {
					for (int down = 1; down <= 3; down++) level.setBlock(hole.below(down), Blocks.AIR.defaultBlockState(), 2);
				}
				int found = 0;
				for (int corner = 0; corner < 4; corner++) {
					int x = corner % 2 == 0 ? HALF : -HALF, z = corner < 2 ? HALF : -HALF;
					player.teleportTo(feet.getX() + 0.5 + x, feet.getY(), feet.getZ() + 0.5 + z);
					for (int i = 0; i < 1000; i++) {
						Vec3 to = Footing.near(player, WildDragon.WARP_REACH);
						if (to == null) continue;
						found++;
						BlockPos at = BlockPos.containing(to);
						for (int dx = -1; dx <= 1; dx++) {
							for (int dz = -1; dz <= 1; dz++) {
								check(level.getBlockState(at.offset(dx, -1, dz)).isFaceSturdy(level, at.offset(dx, -1, dz), Direction.UP),
									"a warp to " + at.subtract(feet).toShortString() + " from the island's middle is beside a drop");
							}
						}
						double moved = to.distanceTo(player.position());
						check(moved >= 3 && moved <= WildDragon.WARP_REACH + 1, "a warp of " + moved + " blocks");
					}
				}
				check(found > 2000, "only " + found + " of 4000 warps found anywhere");

				check(Footing.along(level, Vec3.atBottomCenterOf(feet.offset(-5, 0, -5)), new Vec3(1, 0, 0), 8), "a shove along the island is called unsafe");
				check(!Footing.along(level, Vec3.atBottomCenterOf(feet.offset(3, 0, -5)), new Vec3(1, 0, 0), 8), "a shove off the island is called safe");

				BlockPos pillar = feet.offset(30, 0, 0);
				level.setBlock(pillar.below(), Blocks.END_STONE.defaultBlockState(), 2);
				player.teleportTo(pillar.getX() + 0.5, pillar.getY(), pillar.getZ() + 0.5);
				for (int i = 0; i < 1000; i++) check(Footing.near(player, WildDragon.WARP_REACH) == null, "somebody alone on a pillar was sent somewhere");
				Kit.stand(player, Vec3.atBottomCenterOf(feet));
			});
		});
		Kit.passed("NobodyIsWarpedOverTheVoid");
	}
}
