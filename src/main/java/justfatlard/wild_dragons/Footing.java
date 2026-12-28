package justfatlard.wild_dragons;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Where there is ground, in a dimension that is mostly void. Unloaded ground counts as none. */
public final class Footing {
	private Footing() {}

	/** How far below a teleported player's feet the ground right round them may be. */
	private static final int LEDGE = 2;
	private static final int TRIES = 32;
	private static final double SHORTEST = 3.0;

	/**
	 * Somewhere within {@code reach} of {@code entity} for it to be put down: the middle of a solid
	 * block, with room to stand and ground on all eight sides too, so neither the landing nor the next
	 * step is over the void. Null if a fair few tries find none, and then it should be left where it is.
	 */
	public static @Nullable Vec3 near(LivingEntity entity, int reach) {
		Level level = entity.level();
		RandomSource random = entity.getRandom();
		BlockPos from = entity.blockPosition();
		for (int i = 0; i < TRIES; i++) {
			int dx = random.nextInt(reach * 2 + 1) - reach;
			int dz = random.nextInt(reach * 2 + 1) - reach;
			double far = dx * dx + dz * dz;
			if (far < SHORTEST * SHORTEST || far > reach * reach) continue;
			for (int dy = reach / 2; dy >= -reach / 2; dy--) {
				BlockPos feet = from.offset(dx, dy, dz);
				if (!standable(level, feet)) continue;
				Vec3 at = Vec3.atBottomCenterOf(feet);
				AABB box = entity.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(at);
				if (level.noCollision(entity, box) && !level.containsAnyLiquid(box) && level.getWorldBorder().isWithinBounds(box)) return at;
			}
		}
		return null;
	}

	/** Solid underfoot, not in lava, and ground no more than a step or two down on every side. */
	public static boolean standable(Level level, BlockPos feet) {
		if (!level.hasChunkAt(feet) || level.getFluidState(feet).is(FluidTags.LAVA) || !level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP)) return false;
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				if (!grounded(level, feet.offset(dx, 0, dz), LEDGE)) return false;
			}
		}
		return true;
	}

	/** Whether something solid lies within {@code depth} blocks under {@code feet}. */
	public static boolean grounded(Level level, BlockPos feet, int depth) {
		return under(level, feet, depth) != null;
	}

	/** Where something falling from {@code from} comes to rest, or null if that is further than {@code depth} or never. */
	public static @Nullable BlockPos under(Level level, BlockPos from, int depth) {
		if (!level.hasChunkAt(from)) return null;
		for (int down = 1; down <= depth; down++) {
			BlockPos at = from.below(down);
			if (level.isOutsideBuildHeight(at)) return null;
			if (!level.getBlockState(at).getCollisionShape(level, at).isEmpty()) return at.above();
		}
		return null;
	}

	/** Whether something shoved {@code length} blocks along a flat {@code direction} stays over ground all the way. */
	public static boolean along(Level level, Vec3 from, Vec3 direction, int length) {
		for (int step = 1; step <= length; step++) {
			if (!grounded(level, BlockPos.containing(from.add(direction.scale(step))).above(), 5)) return false;
		}
		return true;
	}
}
