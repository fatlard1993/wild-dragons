package justfatlard.wild_dragons.gametest;

import justfatlard.pandorical.gametest.Smoke;
import justfatlard.wild_dragons.DragonKind;
import justfatlard.wild_dragons.WildDragon;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

import static justfatlard.wild_dragons.gametest.Kit.check;

/**
 * Somebody well off from her roost is let be, and somebody near it is fought; once they are past her
 * leash she lets them go, stays within it herself, and heals; and in creative nobody is fought at all.
 */
public final class SheKeepsToHerRoost implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		Smoke.run(context, Kit.MOD_ID, session -> {
			BlockPos feet = Kit.island(session, 10);
			for (DragonKind kind : DragonKind.values()) {
				BlockPos roost = feet.offset(44, 0, 0);
				WildDragon dragon = Kit.ask(session, server -> {
					var level = server.overworld();
					for (BlockPos at : BlockPos.betweenClosed(roost.offset(-8, -2, -8), roost.offset(8, -1, 8))) {
						level.setBlock(at, net.minecraft.world.level.block.Blocks.END_STONE.defaultBlockState(), 2);
					}
					Kit.stand(session.player(), Vec3.atBottomCenterOf(feet));
					return Kit.spawn(level, kind, roost, Vec3.atBottomCenterOf(roost).add(0, 6, 0));
				});
				for (int i = 0; i < 20; i++) {
					session.waitTicks(5);
					check(Kit.ask(session, server -> dragon.getTarget() == null), "a " + kind + " went for somebody 44 blocks from her roost");
				}

				session.onServer(server -> {
					Kit.stand(session.player(), Vec3.atBottomCenterOf(roost).add(-7, 0, 0));
					session.player().setGameMode(GameType.CREATIVE);
				});
				session.waitTicks(40);
				check(Kit.ask(session, server -> dragon.getTarget() == null), "a " + kind + " went for somebody in creative");
				session.onServer(server -> {
					session.player().setGameMode(GameType.SURVIVAL);
					Kit.unharmed(session.player());
				});
				Kit.until(session, 200, "a " + kind + " let somebody stand at her roost", level -> dragon.getTarget() == session.player());

				// Just inside the leash she still wants them, and goes no further than it to get at them.
				session.onServer(server -> {
					Vec3 edge = Vec3.atBottomCenterOf(roost).add(-WildDragon.LEASH + 2, 0, 0);
					server.overworld().setBlock(BlockPos.containing(edge).below(), net.minecraft.world.level.block.Blocks.END_STONE.defaultBlockState(), 2);
					session.player().teleportTo(edge.x, edge.y, edge.z);
				});
				double furthest = 0;
				for (int i = 0; i < 80; i++) {
					session.waitTicks(5);
					furthest = Math.max(furthest, Kit.ask(session, server -> dragon.position().distanceTo(Vec3.atBottomCenterOf(roost))));
					session.onServer(server -> session.player().teleportTo(roost.getX() + 0.5 - WildDragon.LEASH + 2, roost.getY(), roost.getZ() + 0.5));
				}
				System.out.println("[wild-dragons test] a " + kind + " fighting at the edge of her leash went " + furthest + " from her roost");
				check(furthest <= WildDragon.LEASH + 2, "a " + kind + " went " + furthest + " blocks from her roost after somebody");

				// Off to the far side, past the leash.
				session.onServer(server -> {
					Vec3 far = Vec3.atBottomCenterOf(roost).add(-WildDragon.LEASH - 6, 0, 0);
					server.overworld().setBlock(BlockPos.containing(far).below(), net.minecraft.world.level.block.Blocks.END_STONE.defaultBlockState(), 2);
					session.player().teleportTo(far.x, far.y, far.z);
					dragon.setHealth(dragon.getMaxHealth() / 2);
				});
				Kit.until(session, 10, "a " + kind + " still wants somebody past her leash", level -> dragon.getTarget() == null);
				for (int i = 0; i < 60; i++) {
					session.waitTicks(5);
					double out = Kit.ask(session, server -> dragon.position().distanceTo(Vec3.atBottomCenterOf(roost)));
					check(out <= WildDragon.LEASH + 2, "a " + kind + " is " + out + " blocks from her roost");
					check(Kit.ask(session, server -> dragon.getTarget() == null), "a " + kind + " took up the chase again");
				}
				check(Kit.ask(session, server -> dragon.getHealth() > dragon.getMaxHealth() / 2 + 10), "a " + kind + " left alone did not heal");
				session.onServer(server -> dragon.discard());
			}
		});
		Kit.passed("SheKeepsToHerRoost");
	}
}
