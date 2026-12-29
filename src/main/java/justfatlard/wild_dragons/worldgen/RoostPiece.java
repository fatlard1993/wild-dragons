package justfatlard.wild_dragons.worldgen;

import justfatlard.wild_dragons.DragonKind;
import justfatlard.wild_dragons.WildDragon;
import justfatlard.wild_dragons.WildDragons;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/** A whole roost and its dragon. It is small enough to sit in the middle of one chunk, so it is laid in one go. */
public final class RoostPiece extends StructurePiece {
	private final DragonKind kind;
	private final BlockPos floor;
	private final long seed;

	public RoostPiece(DragonKind kind, BlockPos floor, long seed) {
		super(Roosts.ROOST_PIECE, 0, box(kind, floor));
		this.kind = kind;
		this.floor = floor;
		this.seed = seed;
	}

	RoostPiece(CompoundTag tag) {
		super(Roosts.ROOST_PIECE, tag);
		this.kind = RoostStructure.kind(tag.getStringOr("Kind", DragonKind.GILDED.id));
		this.floor = new BlockPos(tag.getIntOr("X", 0), tag.getIntOr("Y", 64), tag.getIntOr("Z", 0));
		this.seed = tag.getLongOr("Seed", 0L);
	}

	private static BoundingBox box(DragonKind kind, BlockPos floor) {
		int radius = Roosts.radius(kind);
		return new BoundingBox(floor.getX() - radius, floor.getY() - Roosts.FOUNDATION, floor.getZ() - radius,
			floor.getX() + radius, floor.getY() + Roosts.HEADROOM, floor.getZ() + radius);
	}

	/** Whether this one has an egg in it: one roost in {@link Roosts#EGG_ONE_IN}, settled with the roost and not by who comes. */
	public static boolean hasEgg(long seed) {
		return RandomSource.create(seed ^ 0xE66L).nextInt(Roosts.EGG_ONE_IN) == 0;
	}

	public DragonKind kind() {
		return kind;
	}

	/** The block in the middle that she rests on. */
	public BlockPos floor() {
		return floor;
	}

	@Override
	protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
		tag.putString("Kind", kind.id);
		tag.putInt("X", floor.getX());
		tag.putInt("Y", floor.getY());
		tag.putInt("Z", floor.getZ());
		tag.putLong("Seed", seed);
	}

	@Override
	public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
			BoundingBox chunk, ChunkPos chunkPos, BlockPos reference) {
		if (!chunk.isInside(floor)) return;
		Roosts.lay(level, kind, floor, RandomSource.create(seed), Roosts.gold());
		WildDragon dragon = WildDragons.type(kind).create(level.getLevel(), EntitySpawnReason.STRUCTURE);
		if (dragon == null) return;
		dragon.snapTo(floor.getX() + 0.5, floor.getY() + 1, floor.getZ() + 0.5, random.nextFloat() * 360F, 0F);
		dragon.settleAt(floor.above());
		BlockPos egg = hasEgg(seed) ? Roosts.layEgg(level, kind, floor, RandomSource.create(seed)) : null;
		if (egg != null) dragon.brood(egg);
		dragon.setMood(WildDragon.Mood.ROOSTING);
		level.addFreshEntityWithPassengers(dragon);
	}
}
