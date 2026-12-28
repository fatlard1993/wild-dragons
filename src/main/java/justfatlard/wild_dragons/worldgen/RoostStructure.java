package justfatlard.wild_dragons.worldgen;

import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import justfatlard.wild_dragons.DragonKind;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import org.jspecify.annotations.Nullable;

/** A roost with ground under every column of it, near enough level: never one hanging over the void. */
public final class RoostStructure extends Structure {
	public static final MapCodec<RoostStructure> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
		Structure.settingsCodec(instance),
		Codec.STRING.xmap(RoostStructure::kind, kind -> kind.id).fieldOf("kind").forGetter(roost -> roost.kind)
	).apply(instance, RoostStructure::new));

	/** Lower than this the island is a sliver, or there is none. */
	private static final int LOWEST = 30;
	/** How far the ground may rise or fall across a roost. */
	private static final int UNEVEN = 3;

	private final DragonKind kind;

	public RoostStructure(StructureSettings settings, DragonKind kind) {
		super(settings);
		this.kind = kind;
	}

	static DragonKind kind(String id) {
		for (DragonKind kind : DragonKind.values()) if (kind.id.equals(id)) return kind;
		throw new IllegalArgumentException("no wild dragon called " + id);
	}

	@Override
	protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
		// A smaller roost has more places in its chunk to lie, which the narrow ground pale dragons keep to needs.
		int room = 7 - Roosts.radius(kind);
		int step = Math.max(1, room);
		for (int dx = -room; dx <= room; dx += step) {
			for (int dz = -room; dz <= room; dz += step) {
				BlockPos at = level(context, context.chunkPos().getMiddleBlockX() + dx, context.chunkPos().getMiddleBlockZ() + dz);
				if (at == null) continue;
				long seed = context.random().nextLong();
				return Optional.of(new GenerationStub(at, builder -> builder.addPiece(new RoostPiece(kind, at, seed))));
			}
		}
		return Optional.empty();
	}

	/** The middle of a roost's floor here, or null if the ground will not carry one. */
	private @Nullable BlockPos level(GenerationContext context, int x, int z) {
		int floor = top(context, x, z);
		if (floor < LOWEST) return null;
		int radius = Roosts.radius(kind);
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				if (dx * dx + dz * dz <= radius * radius && Math.abs(top(context, x + dx, z + dz) - floor) > UNEVEN) return null;
			}
		}
		return new BlockPos(x, floor, z);
	}

	/** The top block of the ground, as the End is before anything is built or grows on it. */
	private static int top(GenerationContext context, int x, int z) {
		return context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
	}

	@Override
	public StructureType<?> type() {
		return Roosts.ROOST;
	}
}
