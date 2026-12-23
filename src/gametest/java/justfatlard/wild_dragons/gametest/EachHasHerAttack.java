package justfatlard.wild_dragons.gametest;

import justfatlard.pandorical.gametest.Smoke;
import justfatlard.wild_dragons.DragonKind;
import justfatlard.wild_dragons.Footing;
import justfatlard.wild_dragons.WildDragon;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import static justfatlard.wild_dragons.gametest.Kit.check;

/**
 * A gilded dragon's swoop lands her full blow and throws you along it; a chorus dragon blinks when she
 * is hit in the air, and her breath moves you a short way onto solid ground; a pale dragon's breath
 * hurts, freezes and slows you, and leather keeps the frost off. None of them breaks a block.
 */
public final class EachHasHerAttack implements FabricClientGameTest {
	private static final int HALF = 24;

	@Override
	public void runTest(ClientGameTestContext context) {
		Smoke.run(context, Kit.MOD_ID, session -> {
			BlockPos feet = Kit.island(session, HALF);
			Vec3 middle = Vec3.atBottomCenterOf(feet);
			WildDragon[] dragon = new WildDragon[1];

			attack(session, dragon, DragonKind.GILDED, feet, WildDragon.Mood.SWOOPING);
			Kit.until(session, 200, "the gilded dragon's swoop never landed", level -> session.player().getHealth() < 20);
			session.waitTicks(10);
			session.onServer(server -> {
				ServerPlayer player = session.player();
				float lost = 20 - player.getHealth();
				check(lost > DragonKind.CHORUS.blow && lost <= DragonKind.GILDED.blow, "a gilded swoop took " + lost);
				check(player.position().distanceTo(middle) > 2, "a gilded swoop moved the player only from " + middle + " to " + player.position());
			});

			attack(session, dragon, DragonKind.CHORUS, feet, WildDragon.Mood.BREATHING);
			Kit.until(session, 260, "the chorus dragon's breath never reached the player", level -> session.player().getHealth() < 20);
			session.onServer(server -> {
				ServerPlayer player = session.player();
				double moved = player.position().distanceTo(middle);
				check(moved >= 2.5 && moved <= WildDragon.WARP_REACH + 1.5, "a chorus breath moved the player " + moved);
				check(Footing.standable(player.level(), player.blockPosition()), "a chorus breath left the player at " + player.position());
			});
			session.onServer(server -> {
				ServerPlayer player = session.player();
				Kit.unharmed(player);
				dragon[0].setMood(WildDragon.Mood.CIRCLING);
				Vec3 was = dragon[0].position();
				int tries = 0;
				while (dragon[0].position().equals(was) && tries++ < 5) {
					dragon[0].damageCooldownTime = 0;
					check(dragon[0].hurtServer(server.overworld(), server.overworld().damageSources().playerAttack(player), 1), "she took no hurt");
				}
				check(dragon[0].position().distanceTo(was) > 1, "a chorus dragon hit in the air stayed where she was");
			});

			attack(session, dragon, DragonKind.PALE, feet, WildDragon.Mood.BREATHING);
			double walking = Kit.ask(session, server -> session.player().getAttributeValue(Attributes.MOVEMENT_SPEED));
			Kit.until(session, 260, "the pale dragon's breath never reached the player", level -> session.player().getHealth() < 20);
			session.waitTicks(5);
			session.onServer(server -> {
				ServerPlayer player = session.player();
				check(player.hasEffect(MobEffects.FREEZING) && player.getTicksFrozen() > 0, "a pale breath left no frost");
				double slowed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
				check(slowed < walking * 0.8, "a pale breath took the player from " + walking + " to " + slowed);
				dragon[0].discard();
			});

			session.onServer(server -> {
				ServerLevel level = server.overworld();
				for (BlockPos at : BlockPos.betweenClosed(feet.offset(-HALF, -3, -HALF), feet.offset(HALF, -1, HALF))) {
					check(level.getBlockState(at).is(Blocks.END_STONE), "a dragon broke the block at " + at.toShortString());
				}
			});
		});
		Kit.passed("EachHasHerAttack");
	}

	private static void attack(Smoke.Session session, WildDragon[] dragon, DragonKind kind, BlockPos feet, WildDragon.Mood mood) {
		session.onServer(server -> {
			if (dragon[0] != null) dragon[0].remove(Entity.RemovalReason.DISCARDED);
			Kit.stand(session.player(), Vec3.atBottomCenterOf(feet));
			dragon[0] = Kit.spawn(server.overworld(), kind, feet, Vec3.atBottomCenterOf(feet).add(7, 6, 0));
			dragon[0].setTarget(session.player());
			dragon[0].setMood(mood);
		});
	}
}
