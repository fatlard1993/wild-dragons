package justfatlard.wild_dragons.gametest;

import java.util.EnumSet;
import java.util.Set;

import justfatlard.pandorical.gametest.Smoke;
import justfatlard.wild_dragons.DragonKind;
import justfatlard.wild_dragons.WildDragon;
import justfatlard.wild_dragons.WildDragon.Mood;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import static justfatlard.wild_dragons.gametest.Kit.check;

/**
 * Left to fight in her own way, each kind makes her attacks, tires, and comes down onto her roost, where
 * she lies long enough to be reached on foot and is within reach of the ground; hurt enough there, she
 * is off again early.
 */
public final class SheTiresAndLands implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		Smoke.run(context, Kit.MOD_ID, session -> {
			BlockPos feet = Kit.island(session, 20);
			for (DragonKind kind : DragonKind.values()) {
				WildDragon dragon = Kit.ask(session, server -> {
					Kit.stand(session.player(), Vec3.atBottomCenterOf(feet).add(12, 0, 0));
					Kit.unharmed(session.player());
					return Kit.spawn(server.overworld(), kind, feet, Vec3.atBottomCenterOf(feet).add(0, 8, 0));
				});
				Set<Mood> seen = EnumSet.noneOf(Mood.class);
				int fought = Kit.until(session, 1600, "a " + kind + " never came down; she had been " + seen, level -> {
					// Held where the fight began, so what is measured is her and not where she threw them.
					if (session.player().position().distanceTo(Vec3.atBottomCenterOf(feet)) > 16) {
						session.player().teleportTo(feet.getX() + 12.5, feet.getY(), feet.getZ() + 0.5);
					}
					seen.add(dragon.mood());
					return dragon.mood() == Mood.SPENT;
				});
				System.out.println("[wild-dragons test] a " + kind + " fought " + fought + " ticks before landing, " + seen);
				check(seen.contains(Mood.SWOOPING) && seen.contains(Mood.BREATHING) == kind.breathes(), "a " + kind + " fought by " + seen);
				session.waitTicks(20);
				session.onServer(server -> {
					check(dragon.onGround(), "a spent " + kind + " is not on the ground");
					Vec3 off = dragon.position().subtract(Vec3.atBottomCenterOf(feet));
					check(off.horizontalDistance() < 4 && Math.abs(off.y) < 1.5, "a spent " + kind + " lies " + off + " from her roost");
				});
				int lay = 20 + Kit.until(session, kind.spent + 40, "a " + kind + " never got up again", level -> dragon.mood() != Mood.SPENT);
				check(lay >= kind.spent - 10, "a " + kind + " lay only " + lay + " ticks");

				session.onServer(server -> {
					dragon.setHealth(dragon.getMaxHealth());
					dragon.snapTo(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5);
					dragon.setMood(Mood.SPENT);
					for (int hit = 0; hit < 12 && dragon.mood() == Mood.SPENT; hit++) {
						dragon.damageCooldownTime = 0;
						dragon.hurtServer(server.overworld(), server.overworld().damageSources().playerAttack(session.player()), 8);
					}
					check(dragon.mood() != Mood.SPENT, "a " + kind + " lay there and was killed");
					check(dragon.getHealth() > dragon.getMaxHealth() * 0.4, "a " + kind + " got up only at " + dragon.getHealth());
					dragon.discard();
				});
			}
		});
		Kit.passed("SheTiresAndLands");
	}
}
