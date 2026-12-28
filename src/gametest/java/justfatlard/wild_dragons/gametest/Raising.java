package justfatlard.wild_dragons.gametest;

import java.util.List;

import justfatlard.baby_ender_dragon.Hatchling;
import justfatlard.baby_ender_dragon.Incubation;
import justfatlard.baby_ender_dragon.Stage;
import justfatlard.wild_dragons.DragonKind;
import justfatlard.wild_dragons.Main;
import justfatlard.wild_dragons.WildDragon;
import justfatlard.wild_dragons.WildDragons;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.phys.AABB;

import static justfatlard.wild_dragons.gametest.Kit.check;

/** Everything here that names Baby Ender Dragon, apart, so a run without it never loads it. */
final class Raising {
	private Raising() {}

	private static final Identifier ENDER = Identifier.withDefaultNamespace("ender_dragon");

	static void nearlyHatched(ServerLevel level, BlockPos egg) {
		check(Incubation.of(level).warmth(egg) >= 0, "a " + level.getBlockState(egg) + " in lava is not warming");
		Incubation.of(level).setWarmth(egg, Incubation.HATCH_TICKS - 20);
	}

	/** By breed as well as place: they walk off towards the player as soon as they are out. */
	private static Hatchling only(ServerLevel level, BlockPos at, double reach, Identifier breed) {
		List<Hatchling> found = level.getEntitiesOfClass(Hatchling.class, new AABB(at).inflate(reach), one -> one.breed().equals(breed));
		check(found.size() == 1, found.size() + " hatchlings of " + breed + " at " + at.toShortString());
		return found.getFirst();
	}

	/** Through every stage, read back from its save at each, to a wild dragon of its own kind that lives where it grew up. */
	static void raise(ServerLevel level, BlockPos egg, DragonKind kind) {
		Hatchling hatchling = only(level, egg, 30, Main.id(kind.id));
		for (Stage stage : Stage.values()) {
			hatchling = reloaded(level, hatchling);
			check(hatchling.stage() == stage && hatchling.breed().equals(Main.id(kind.id)), "a " + kind + " " + stage + " is a " + hatchling.breed() + " " + hatchling.stage());
			BlockPos home = hatchling.blockPosition();
			hatchling.growUp(level);
			if (stage.next() != null) {
				hatchling = only(level, home, 1.9, Main.id(kind.id));
				continue;
			}
			List<WildDragon> grown = level.getEntitiesOfClass(WildDragon.class, new AABB(home).inflate(3));
			check(grown.size() == 1 && grown.getFirst().getType() == WildDragons.type(kind), "a grown " + kind + " is " + grown);
			check(home.equals(grown.getFirst().roost()), "a " + kind + " raised at " + home + " roosts at " + grown.getFirst().roost());
			grown.getFirst().discard();
		}
		check(level.getEntities(EntityTypes.ENDER_DRAGON, dragon -> true).isEmpty(), "raising a " + kind + " made an ender dragon");
	}

	/** The vanilla egg, with this mod beside it, still ends in the vanilla dragon. */
	static void raiseVanilla(ServerLevel level, BlockPos egg) {
		Hatchling hatchling = only(level, egg, 30, ENDER);
		for (Stage stage : Stage.values()) {
			BlockPos home = hatchling.blockPosition();
			check(hatchling.stage() == stage && !Kit.save(hatchling).contains("breed"), "a vanilla " + stage + " is saved with a breed");
			hatchling.growUp(level);
			if (stage.next() != null) hatchling = only(level, home, 1.9, ENDER);
		}
		var grown = level.getEntities(EntityTypes.ENDER_DRAGON, dragon -> true);
		check(grown.size() == 1, "a grown vanilla hatchling made " + grown.size() + " ender dragons");
		grown.getFirst().discard();
	}

	/** Each read back from its save in its place, as one already growing when a world is opened: their new ids. */
	static int[] reloaded(ServerLevel level, int[] ids) {
		int[] loaded = new int[ids.length];
		for (int i = 0; i < ids.length; i++) loaded[i] = reloaded(level, (Hatchling) level.getEntity(ids[i])).getId();
		return loaded;
	}

	private static Hatchling reloaded(ServerLevel level, Hatchling old) {
		Hatchling loaded = Kit.loaded(level, old);
		old.discard();
		check(level.addFreshEntity(loaded), "the loaded hatchling was not added");
		return loaded;
	}

	/** One at each stage in a row, smallest first, standing still; their ids. */
	static int[] row(ServerLevel level, BlockPos base, DragonKind kind) {
		int[] ids = new int[Stage.values().length];
		double x = -6;
		for (Stage stage : Stage.values()) {
			Hatchling hatchling = leave(level, base, kind, stage);
			hatchling.setNoAi(true);
			hatchling.snapTo(base.getX() + 0.5 + x, base.getY(), base.getZ() + 0.5, 90F, 0F);
			hatchling.setYHeadRot(90F);
			hatchling.setYBodyRot(90F);
			ids[stage.ordinal()] = hatchling.getId();
			x += 1.5 + stage.width * 2;
		}
		return ids;
	}

	/** Left in the world for a real save and load. */
	static void leave(ServerLevel level, BlockPos at, DragonKind kind) {
		leave(level, at, kind, Stage.values()[1]);
	}

	private static Hatchling leave(ServerLevel level, BlockPos at, DragonKind kind, Stage stage) {
		Hatchling hatchling = (Hatchling) justfatlard.baby_ender_dragon.Hatchlings.type(stage)
			.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
		var saved = Kit.save(hatchling);
		saved.putString("breed", Main.id(kind.id).toString());
		hatchling.load(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess(), saved));
		hatchling.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0F, 0F);
		hatchling.setPersistenceRequired();
		level.addFreshEntity(hatchling);
		return hatchling;
	}

	static void stillThere(ServerLevel level, BlockPos round, DragonKind kind) {
		List<Hatchling> found = level.getEntitiesOfClass(Hatchling.class, new AABB(round).inflate(40), one -> one.breed().equals(Main.id(kind.id)));
		check(found.size() == 1 && found.getFirst().stage() == Stage.values()[1], "after a reload the " + kind + " hatchlings are " + found);
	}
}
