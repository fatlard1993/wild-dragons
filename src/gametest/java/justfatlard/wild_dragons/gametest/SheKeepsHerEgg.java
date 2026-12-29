package justfatlard.wild_dragons.gametest;

import justfatlard.pandorical.gametest.Smoke;
import justfatlard.wild_dragons.DragonKind;
import justfatlard.wild_dragons.WildDragon;
import justfatlard.wild_dragons.WildDragons;
import justfatlard.wild_dragons.worldgen.RoostPiece;
import justfatlard.wild_dragons.worldgen.Roosts;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

import static justfatlard.wild_dragons.gametest.Kit.check;

/**
 * A few roosts have an egg on the floor, clear of lava and of where she lies, and the dragon there fights
 * the harder for it. While she lives no hand moves it; once she is dead it is an egg like any other.
 */
public final class SheKeepsHerEgg implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (!Smoke.full()) return;
		int with = 0;
		for (long seed = 0; seed < 6000; seed++) if (RoostPiece.hasEgg(seed * 7919)) with++;
		check(Math.abs(with - 6000 / Roosts.EGG_ONE_IN) < 120, "of 6000 roosts " + with + " have an egg");
		Smoke.run(context, Kit.MOD_ID, session -> {
			BlockPos feet = Kit.island(session, 9);
			for (DragonKind kind : DragonKind.values()) session.onServer(server -> laid(server.overworld(), kind, feet.below()));
			session.onServer(server -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "difficulty normal"));

			float[] bite = new float[2];
			int[] down = new int[2];
			for (int brooding = 0; brooding < 2; brooding++) {
				boolean eggs = brooding == 1;
				session.onServer(server -> {
					ServerLevel level = server.overworld();
					for (BlockPos at : BlockPos.betweenClosed(feet.offset(-9, 0, -9), feet.offset(9, 5, 9))) level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
					for (BlockPos at : BlockPos.betweenClosed(feet.offset(-9, -1, -9), feet.offset(9, -1, 9))) level.setBlock(at, Blocks.END_STONE.defaultBlockState(), 2);
					WildDragon dragon = Kit.spawn(level, DragonKind.GILDED, feet, Vec3.atBottomCenterOf(feet));
					if (eggs) dragon.brood(feet.offset(-5, 0, 0));
					dragon.setMood(WildDragon.Mood.SPENT);
					Kit.stand(session.player(), Vec3.atBottomCenterOf(feet).add(0, 0, dragon.getBbWidth() / 2 + 0.8));
				});
				for (int tick = 0; tick < 300 && down[brooding] == 0; tick++) {
					session.waitTicks(1);
					float lost = Kit.ask(session, server -> session.player().getMaxHealth() - session.player().getHealth());
					if (bite[brooding] == 0 && lost > 0) {
						bite[brooding] = lost;
						// Out from before her jaws, for the rest of her rest.
						session.onServer(server -> Kit.stand(session.player(), Vec3.atBottomCenterOf(feet).add(0, 0, -7)));
					}
					if (Kit.ask(session, server -> one(server.overworld(), feet).mood() != WildDragon.Mood.SPENT)) down[brooding] = tick;
				}
				session.onServer(server -> one(server.overworld(), feet).discard());
			}
			System.out.println("[wild-dragons test] a gilded dragon bites for " + bite[0] + " and with an egg for " + bite[1] + ", and lies " + down[0] + " and " + down[1] + " ticks");
			check(bite[0] > 0 && Math.abs(bite[1] / bite[0] - WildDragon.BROODING_BLOWS) < 0.1, "her bite does " + bite[0] + ", and with an egg " + bite[1]);
			check(down[1] > 0 && down[1] < down[0] * 0.75, "she lies spent " + down[0] + " ticks, and with an egg " + down[1]);

			BlockPos egg = feet.offset(5, 0, 0);
			session.onServer(server -> {
				ServerLevel level = server.overworld();
				ServerPlayer player = session.player();
				Kit.stand(player, Vec3.atBottomCenterOf(feet.offset(5, 0, 2)));
				Kit.unharmed(player);
				WildDragon dragon = Kit.spawn(level, DragonKind.PALE, feet, Vec3.atBottomCenterOf(feet).add(0, 9, 0));
				level.setBlockAndUpdate(egg, WildDragons.egg(DragonKind.PALE).defaultBlockState());
				dragon.brood(egg);
				click(level, player, egg);
				check(dragon.getTarget() == player, "she let her egg be touched");
				check(level.getBlockState(egg).getDestroyProgress(player, level, egg) == 0, "her egg can be dug up under her");
				level.setBlockAndUpdate(egg.below(), Blocks.AIR.defaultBlockState());
			});
			session.waitTicks(20);
			session.onServer(server -> {
				ServerLevel level = server.overworld();
				check(isEgg(level, egg), "her egg fell when the ground was dug from under it");
				level.setBlockAndUpdate(egg.below(), Blocks.END_STONE.defaultBlockState());
				WildDragon dragon = one(level, feet), again = Kit.loaded(level, dragon);
				check(again.isBrooding() && again.getMaxHealth() == dragon.getMaxHealth(), "read back from disk she has forgotten her egg");
				dragon.hurtServer(level, level.damageSources().playerAttack(session.player()), 10_000);
				check(level.getBlockState(egg).getDestroyProgress(session.player(), level, egg) > 0, "with her dead her egg is still kept");
				click(level, session.player(), egg);
				check(!isEgg(level, egg), "with her dead her egg does not jump away as an egg does");
			});
		});
		Kit.passed("SheKeepsHerEgg");
	}

	/** The piece as a world being made lays it, some with an egg and some without. */
	private static void laid(ServerLevel level, DragonKind kind, BlockPos floor) {
		int eggs = 0, none = 0;
		for (long seed = 1; eggs < 8 || none < 3; seed++) {
			boolean has = RoostPiece.hasEgg(seed);
			if (has ? eggs >= 8 : none >= 3) continue;
			RoostPiece piece = new RoostPiece(kind, floor, seed);
			piece.postProcess(level, null, null, RandomSource.create(seed), piece.getBoundingBox(), ChunkPos.containing(floor), floor);
			WildDragon dragon = one(level, floor);
			List<BlockPos> found = BlockPos.betweenClosedStream(piece.getBoundingBox()).filter(at -> isEgg(level, at)).map(BlockPos::immutable).toList();
			if (has) {
				check(found.size() == 1, "an " + kind + " roost meant to have an egg has " + found);
				BlockPos egg = found.getFirst();
				check(egg.equals(dragon.nest()), "the " + kind + " egg is at " + egg + " and she keeps " + dragon.nest());
				check(egg.getY() == floor.getY() + 1 && level.getBlockState(egg.below()).isSolidRender(), "a " + kind + " egg is not on the floor: " + egg + " on " + floor);
				for (Direction side : Direction.values()) check(level.getFluidState(egg.relative(side)).isEmpty(), "a " + kind + " egg is laid by lava");
				check(!dragon.getBoundingBox().intersects(new AABB(egg)), "a " + kind + " lies on her egg");
				check(dragon.getMaxHealth() == kind.health * WildDragon.BROODING_HEALTH && dragon.getHealth() == dragon.getMaxHealth(),
					"a " + kind + " with an egg has " + dragon.getHealth() + " of " + dragon.getMaxHealth());
				level.setBlock(egg, Blocks.AIR.defaultBlockState(), 2);
				eggs++;
			} else {
				check(found.isEmpty() && !dragon.isBrooding() && dragon.getMaxHealth() == kind.health, "a " + kind + " roost with no egg has " + found + " and she " + dragon.getMaxHealth());
				none++;
			}
			dragon.discard();
		}
	}

	private static void click(ServerLevel level, ServerPlayer player, BlockPos egg) {
		boolean dead = one(level, egg) == null;
		level.getBlockState(egg).attack(level, egg, player);
		if (dead) return;
		check(isEgg(level, egg), "hit, her egg jumped away with her alive");
		level.getBlockState(egg).useWithoutItem(level, player, new BlockHitResult(Vec3.atCenterOf(egg), Direction.UP, egg, false));
		check(isEgg(level, egg), "clicked, her egg jumped away with her alive");
	}

	private static boolean isEgg(ServerLevel level, BlockPos at) {
		for (DragonKind kind : DragonKind.values()) if (level.getBlockState(at).is(WildDragons.egg(kind))) return true;
		return false;
	}

	private static WildDragon one(ServerLevel level, BlockPos round) {
		return level.getEntitiesOfClass(WildDragon.class, new AABB(round).inflate(70)).stream().filter(WildDragon::isAlive).findFirst().orElse(null);
	}
}
