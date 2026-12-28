package justfatlard.wild_dragons.gametest;

import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.function.Predicate;

import justfatlard.pandorical.gametest.Smoke;
import justfatlard.wild_dragons.DragonKind;
import justfatlard.wild_dragons.WildDragon;
import justfatlard.wild_dragons.WildDragons;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;

/** What the tests share: an island in the sky with nothing under it for a hundred blocks, and a way to ask the server things. */
final class Kit {
	private Kit() {}

	static final String MOD_ID = "wild-dragons-justfatlard";
	static final int HEIGHT = 160;

	/** Whether this run is meant to have none of the mods this one works beside. */
	static boolean alone() {
		return Boolean.getBoolean("wild_dragons.alone");
	}

	/** Loaded in every run but one with -Palone, and in that one never: either way round is a test of nothing. */
	static boolean raising() {
		boolean loaded = FabricLoader.getInstance().isModLoaded("baby-ender-dragon-justfatlard");
		check(loaded != alone(), "Baby Ender Dragon is " + (loaded ? "" : "not ") + "loaded in a run " + (alone() ? "alone" : "with its siblings"));
		return loaded;
	}

	static <T> T ask(Smoke.Session session, Function<MinecraftServer, T> question) {
		AtomicReference<T> answer = new AtomicReference<>();
		session.onServer(server -> answer.set(question.apply(server)));
		return answer.get();
	}

	/** Ticks waited until it holds, or an error saying what never did. */
	static int until(Smoke.Session session, int limit, String what, Predicate<ServerLevel> holds) {
		for (int waited = 0; waited <= limit; waited += 2) {
			if (ask(session, server -> holds.test(server.overworld()))) return waited;
			session.waitTicks(2);
		}
		throw new AssertionError("after " + limit + " ticks, " + what);
	}

	/** An island {@code half} blocks each way of end stone, three deep, with the player stood in the middle of it. */
	static BlockPos island(Smoke.Session session, int half) {
		BlockPos feet = ask(session, server -> {
			ServerLevel level = server.overworld();
			level.getGameRules().set(GameRules.SPAWN_MOBS, false, server);
			server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "difficulty normal");
			BlockPos middle = new BlockPos(session.player().getBlockX(), HEIGHT, session.player().getBlockZ());
			for (BlockPos at : BlockPos.betweenClosed(middle.offset(-half, -3, -half), middle.offset(half, -1, half))) {
				level.setBlock(at, Blocks.END_STONE.defaultBlockState(), 2);
			}
			stand(session.player(), Vec3.atBottomCenterOf(middle));
			return middle;
		});
		session.waitTicks(10);
		return feet;
	}

	/** In survival, whole, and standing still there. */
	static void stand(ServerPlayer player, Vec3 at) {
		player.setGameMode(GameType.SURVIVAL);
		player.teleportTo(at.x, at.y, at.z);
		player.setDeltaMovement(Vec3.ZERO);
		player.removeAllEffects();
		player.setTicksFrozen(0);
		player.clearFire();
		player.setHealth(player.getMaxHealth());
	}

	/** Fair game, and hurt by nothing. */
	static void unharmed(ServerPlayer player) {
		player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 20 * 60 * 10, 4, false, false));
	}

	static WildDragon create(ServerLevel level, DragonKind kind) {
		WildDragon dragon = WildDragons.type(kind).create(level, EntitySpawnReason.COMMAND);
		check(dragon != null, "could not create a " + kind);
		return dragon;
	}

	static WildDragon spawn(ServerLevel level, DragonKind kind, BlockPos roost, Vec3 at) {
		WildDragon dragon = create(level, kind);
		dragon.settleAt(roost);
		dragon.snapTo(at.x, at.y, at.z, 0F, 0F);
		check(level.addFreshEntity(dragon), "the " + kind + " was not added");
		return dragon;
	}

	static CompoundTag save(Entity entity) {
		TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, entity.registryAccess());
		entity.saveWithoutId(output);
		return output.buildResult();
	}

	/** A new entity read from the save, as a chunk loading makes one. */
	@SuppressWarnings("unchecked")
	static <T extends Entity> T loaded(ServerLevel level, T old) {
		CompoundTag saved = save(old);
		T loaded = (T) old.getType().create(level, EntitySpawnReason.LOAD);
		loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), saved));
		return loaded;
	}

	static void check(boolean holds, String otherwise) {
		if (!holds) throw new AssertionError(otherwise);
	}

	static void passed(String test) {
		System.out.println("[wild-dragons test] PASSED " + test);
	}
}
