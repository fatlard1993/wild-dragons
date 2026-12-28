package justfatlard.wild_dragons.gametest;

import justfatlard.pandorical.gametest.Smoke;
import justfatlard.wild_dragons.DragonKind;
import justfatlard.wild_dragons.EmberLava;
import justfatlard.wild_dragons.Footing;
import justfatlard.wild_dragons.WildDragon;
import justfatlard.wild_dragons.WildDragons;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.world.InteractionHand;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import static justfatlard.wild_dragons.gametest.Kit.check;

/**
 * A gilded dragon's swoop lands her full blow and throws you along it; a chorus dragon blinks when she
 * is hit in the air, and her breath moves you a short way onto solid ground; a pale dragon's breath
 * hurts, freezes and slows you, and leather keeps the frost off; an ember dragon's sets you alight, and
 * her
 * breath and what she spits leave lava on the ground, one to three layers deep, which sinks away. None of
 * them breaks a block, or leaves one behind.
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
			});

			attack(session, dragon, DragonKind.EMBER, feet, WildDragon.Mood.BREATHING);
			Kit.until(session, 260, "the ember dragon's breath never reached the player", level -> session.player().getHealth() < 20);
			session.onServer(server -> check(session.player().isOnFire(), "an ember breath hurt the player and did not set them alight"));
			// With them out of the way, for it is the ground that is asked about.
			session.onServer(server -> Kit.unharmed(session.player()));
			int[] deepest = new int[1], shallowest = {9};
			Kit.until(session, 60, "an ember breath left no lava on the ground it played over", level -> {
				depths(level, feet, deepest, shallowest);
				return deepest[0] == EmberLava.DEEPEST && shallowest[0] == 1;
			});
			context.takeScreenshot("ember-breath");
			burntOut(session, dragon, feet);

			attack(session, dragon, DragonKind.EMBER, feet, WildDragon.Mood.SPITTING);
			session.onServer(server -> check(lava(server.overworld(), feet) == 0, "there was lava before she spat any"));
			Kit.until(session, 200, "the ember dragon's lava never came down", level -> lava(level, feet) > 4);
			Kit.until(session, 40, "lava came down where the player stood and did nothing to them", level -> session.player().getHealth() < 20 && session.player().isOnFire());
			context.takeScreenshot("ember-lava");
			burntOut(session, dragon, feet);

			// By itself, with no dragon about: it burns who stands in it, not what lies in it.
			session.onServer(server -> {
				ServerLevel level = server.overworld();
				dragon[0].discard();
				Kit.stand(session.player(), Vec3.atBottomCenterOf(feet));
				EmberLava.lay(level, feet, 2);
				ItemEntity dropped = new ItemEntity(level, feet.getX() + 3.5, feet.getY(), feet.getZ() + 0.5, new ItemStack(Items.PAPER), 0, 0, 0);
				dropped.setPickUpDelay(1200);
				level.addFreshEntity(dropped);
				EmberLava.lay(level, feet.east(3), 3);
				check(lava(level, feet) == 2, "lava was not laid");
			});
			Kit.until(session, 20, "lava did nothing to a player standing in it", level -> session.player().getHealth() < 20 && session.player().isOnFire());
			session.waitTicks(20);
			session.onServer(server -> check(server.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(feet).inflate(6)).size() == 1, "her lava burned up what was lying in it"));
			burntOut(session, dragon, feet);
			session.onServer(server -> server.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(feet).inflate(6)).forEach(Entity::discard));

			// A shield held up to her stops the fire, and what the fire does.
			attack(session, dragon, DragonKind.EMBER, feet, WildDragon.Mood.BREATHING);
			session.onServer(server -> {
				session.player().clearFire();
				session.player().setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHIELD));
			});
			// By the key, as a player does: raised by the server alone, their own client lowers it again at once.
			context.getInput().holdKey(options -> options.keyUse);
			Kit.until(session, 40, "the player never got their shield up", level -> session.player().isBlocking());
			// Counted by the game: a hit as light as hers leaves no wear on a shield to see.
			int[] blocked = new int[2];
			session.onServer(server -> blocked[0] = blocked(session.player()));
			Kit.until(session, 260, "the ember dragon never breathed at a player behind a shield", level -> {
				ServerPlayer player = session.player();
				player.lookAt(EntityAnchorArgument.Anchor.EYES, dragon[0].getBoundingBox().getCenter());
				blocked[1] = blocked(player);
				check(player.getHealth() == 20 && !player.isOnFire(), "fire came through a shield, and left the player at " + player.getHealth() + (player.isOnFire() ? ", alight" : "")
					+ ", by " + player.getLastDamageSource() + (player.isBlocking() ? "" : ", the shield down") + (level.getBlockState(player.blockPosition()).is(WildDragons.EMBER_LAVA) ? ", in lava" : ""));
				return dragon[0].mood() == WildDragon.Mood.CIRCLING;
			});
			context.getInput().releaseKey(options -> options.keyUse);
			session.onServer(server -> session.player().setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
			check(blocked[1] > blocked[0], "her fire never met the shield, so nothing here was tested");
			session.onServer(server -> check(lava(server.overworld(), feet) > 0, "a shield kept her lava off all the ground, and not only off what is behind it"));
			burntOut(session, dragon, feet);

			// A potion against fire is proof against all she breathes.
			attack(session, dragon, DragonKind.EMBER, feet, WildDragon.Mood.SPITTING);
			session.onServer(server -> session.player().addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 1200)));
			Kit.until(session, 200, "the ember dragon's lava never came down the second time", level -> lava(level, feet) > 4);
			session.waitTicks(20);
			session.onServer(server -> check(session.player().getHealth() == 20, "lava took a player proof against fire to " + session.player().getHealth()));
			burntOut(session, dragon, feet);

			session.onServer(server -> {
				ServerLevel level = server.overworld();
				for (BlockPos at : BlockPos.betweenClosed(feet.offset(-HALF, -3, -HALF), feet.offset(HALF, -1, HALF))) {
					check(level.getBlockState(at).is(Blocks.END_STONE), "a dragon broke the block at " + at.toShortString());
				}
				for (BlockPos at : BlockPos.betweenClosed(feet.offset(-HALF, 0, -HALF), feet.offset(HALF, 12, HALF))) {
					check(level.getBlockState(at).isAir(), "a dragon left " + level.getBlockState(at) + " at " + at.toShortString());
				}
			});
		});
		Kit.passed("EachHasHerAttack");
	}

	/** Her lava goes by itself, a layer at a time, whatever becomes of her. */
	private static void burntOut(Smoke.Session session, WildDragon[] dragon, BlockPos feet) {
		session.onServer(server -> dragon[0].discard());
		// A gob in the air goes with her; what is down has its layers to lose.
		Kit.until(session, EmberLava.DEEPEST * (EmberLava.LASTS + EmberLava.LONGER) + 20, "her lava never went out", level -> lava(level, feet) == 0);
	}

	private static int lava(ServerLevel level, BlockPos feet) {
		int blocks = 0;
		for (BlockPos at : BlockPos.betweenClosed(feet.offset(-HALF, -4, -HALF), feet.offset(HALF, 6, HALF))) if (level.getBlockState(at).is(WildDragons.EMBER_LAVA)) blocks++;
		return blocks;
	}

	private static void depths(ServerLevel level, BlockPos feet, int[] deepest, int[] shallowest) {
		for (BlockPos at : BlockPos.betweenClosed(feet.offset(-HALF, 0, -HALF), feet.offset(HALF, 0, HALF))) {
			BlockState state = level.getBlockState(at);
			if (!state.is(WildDragons.EMBER_LAVA)) continue;
			deepest[0] = Math.max(deepest[0], state.getValue(EmberLava.LAYERS));
			shallowest[0] = Math.min(shallowest[0], state.getValue(EmberLava.LAYERS));
		}
	}

	private static int blocked(ServerPlayer player) {
		return player.getStats().getValue(Stats.CUSTOM.get(Stats.DAMAGE_BLOCKED_BY_SHIELD));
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
