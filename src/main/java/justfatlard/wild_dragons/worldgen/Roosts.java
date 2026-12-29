package justfatlard.wild_dragons.worldgen;

import org.jspecify.annotations.Nullable;
import net.minecraft.core.Direction;
import justfatlard.wild_dragons.WildDragons;
import java.util.ArrayList;
import java.util.List;

import justfatlard.wild_dragons.DragonKind;
import justfatlard.wild_dragons.Main;
import net.fabricmc.fabric.api.event.registry.RegistryAttribute;
import net.fabricmc.fabric.api.event.registry.RegistryAttributeHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/**
 * A dragon's roost: a round of ground trodden flat, laid in her kind's stone, with a broken rim. Nothing
 * to take but a gilded dragon's gold where something puts gold in the End, an ember dragon's small pool of
 * lava, and in a few of them an egg.
 *
 * <p>Where roosts go is data, under {@code data/wild-dragons-justfatlard/worldgen/}.
 */
public final class Roosts {
	private Roosts() {}

	/**
	 * Ores in end stone, whoever adds them: Void Veins is who does in this suite. Its gold is what is
	 * in this and in the game's own gold ores, so it needs no naming, and without it there is none.
	 */
	public static final TagKey<Block> END_ORES = TagKey.create(Registries.BLOCK,
		Identifier.fromNamespaceAndPath("c", "ores_in_ground/end_stone"));

	/** How far down a roost fills a dip under itself. */
	static final int FOUNDATION = 4;
	/** Room above it, cut out of any ground that rises into it. */
	static final int HEADROOM = 4;
	private static final int VEIN = 9;
	public static final int EGG_ONE_IN = 6;

	static StructureType<RoostStructure> ROOST;
	static StructurePieceType ROOST_PIECE;

	public static void register() {
		ROOST = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, Main.id("roost"), () -> RoostStructure.CODEC);
		ROOST_PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, Main.id("roost"), (context, tag) -> new RoostPiece(tag));
		Registry.register(BuiltInRegistries.STRUCTURE_PLACEMENT, Main.id("far"), FarPlacement.CODEC);
		// The server's alone: a client never needs to know they exist.
		for (Registry<?> registry : List.of(BuiltInRegistries.STRUCTURE_TYPE, BuiltInRegistries.STRUCTURE_PIECE, BuiltInRegistries.STRUCTURE_PLACEMENT)) {
			RegistryAttributeHolder.get(registry).addAttribute(RegistryAttribute.OPTIONAL);
		}
	}

	/** Blocks from the middle to the rim: room for the largest of the kind to lie down in. */
	static int radius(DragonKind kind) {
		return switch (kind) {
			case EMBER -> 7;
			case GILDED -> 6;
			case CHORUS -> 5;
			case PALE -> 4;
		};
	}

	/** The End's gold ores, if anything adds any. */
	public static List<Block> gold() {
		List<Block> gold = new ArrayList<>();
		for (Holder<Block> ore : BuiltInRegistries.BLOCK.getTagOrEmpty(END_ORES)) {
			if (ore.is(BlockTags.GOLD_ORES)) gold.add(ore.value());
		}
		return gold;
	}

	private static BlockState stone(DragonKind kind, RandomSource random) {
		boolean odd = random.nextInt(4) == 0;
		return (switch (kind) {
			case EMBER -> odd ? Blocks.MAGMA_BLOCK : Blocks.SMOOTH_BASALT;
			case GILDED -> odd ? Blocks.GILDED_BLACKSTONE : Blocks.END_STONE_BRICKS;
			// Not end stone, or chorus would take root in it.
			case CHORUS -> odd ? Blocks.PURPUR_PILLAR : Blocks.PURPUR_BLOCK;
			case PALE -> odd ? Blocks.PACKED_ICE : Blocks.CALCITE;
		}).defaultBlockState();
	}

	/**
	 * Laid with {@code floor} as the block she rests on. With any {@code gold}, a gilded dragon's has a
	 * small vein of it breaking the surface at the rim.
	 */
	public static void lay(WorldGenLevel level, DragonKind kind, BlockPos floor, RandomSource random, List<Block> gold) {
		int radius = radius(kind);
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				double out = Math.sqrt(dx * dx + dz * dz);
				if (out > radius + 0.3) continue;
				BlockPos at = floor.offset(dx, 0, dz);
				for (int up = 1; up <= HEADROOM; up++) level.setBlock(at.above(up), Blocks.AIR.defaultBlockState(), 2);
				level.setBlock(at, stone(kind, random), 2);
				for (int down = 1; down <= FOUNDATION; down++) {
					if (!level.getBlockState(at.below(down)).isAir()) break;
					level.setBlock(at.below(down), Blocks.END_STONE.defaultBlockState(), 2);
				}
				if (out > radius - 0.8 && random.nextInt(5) < 3) level.setBlock(at.above(), stone(kind, random), 2);
			}
		}
		double turn = random.nextDouble() * Math.PI * 2;
		if (kind == DragonKind.EMBER) pool(level, floor, turn);
		if (kind != DragonKind.GILDED || gold.isEmpty()) return;
		BlockPos at = floor.offset((int) Math.round(Math.cos(turn) * (radius - 1)), 0, (int) Math.round(Math.sin(turn) * (radius - 1)));
		Block ore = gold.get(random.nextInt(gold.size()));
		BlockPos vein = at;
		for (int i = 0; i < VEIN; i++) {
			level.setBlock(vein, ore.defaultBlockState(), 2);
			// Never outward past the rim: a roost keeps to its own chunk.
			BlockPos next = vein.offset(random.nextInt(3) - 1, -random.nextInt(2), random.nextInt(3) - 1);
			boolean inside = next.getY() >= floor.getY() - 3 && new BlockPos(next.getX(), floor.getY(), next.getZ()).closerThan(floor, radius);
			vein = inside && !level.getBlockState(next).isAir() ? next : at;
			if (vein == at) at = at.below();
			if (at.getY() < floor.getY() - 3) break;
		}
	}

	/** Her egg, on the floor inside the rim and clear of where she lies; where it is, or null with nowhere to put it. */
	static @Nullable BlockPos layEgg(WorldGenLevel level, DragonKind kind, BlockPos floor, RandomSource random) {
		int out = radius(kind) - 2;
		double turn = random.nextDouble() * Math.PI * 2;
		for (int i = 0; i < 16; i++) {
			double way = turn + i * Math.PI / 8;
			BlockPos at = floor.offset((int) Math.round(Math.cos(way) * out), 1, (int) Math.round(Math.sin(way) * out));
			BlockState under = level.getBlockState(at.below());
			if (!level.getBlockState(at).isAir() || !under.isSolidRender() || beside(level, at.below(), Blocks.LAVA)) continue;
			level.setBlock(at, WildDragons.egg(kind).defaultBlockState(), 2);
			return at;
		}
		return null;
	}

	private static boolean beside(WorldGenLevel level, BlockPos at, Block what) {
		for (Direction side : Direction.Plane.HORIZONTAL) if (level.getBlockState(at.relative(side)).is(what)) return true;
		return false;
	}

	/** Four blocks of lava let into the floor, off to one side of her: floor all round it and stone under, so it runs nowhere. */
	private static void pool(WorldGenLevel level, BlockPos floor, double turn) {
		int x = (int) Math.round(Math.cos(turn) * 4), z = (int) Math.round(Math.sin(turn) * 4);
		for (int dx : new int[] {x, x + (x < 0 ? -1 : 1)}) {
			for (int dz : new int[] {z, z + (z < 0 ? -1 : 1)}) {
				BlockPos at = floor.offset(dx, 0, dz);
				level.setBlock(at.below(), Blocks.BLACKSTONE.defaultBlockState(), 2);
				level.setBlock(at, Blocks.LAVA.defaultBlockState(), 2);
			}
		}
	}
}
