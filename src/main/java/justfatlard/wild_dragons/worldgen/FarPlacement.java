package justfatlard.wild_dragons.worldgen;

import java.util.List;
import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;

/**
 * Vanilla's random spread, thinned near the middle of the world: none nearer than {@code nearest}
 * blocks, all of them from {@code commonest} out, and more and more of them between. And kept
 * {@code clear} of other structure sets, any number of them and by name, so one whose mod is not
 * installed is nothing to keep clear of; vanilla's own exclusion zone takes one set, which must exist.
 *
 * <p>It is a random spread to the game too, so {@code /locate} finds what it places.
 */
public final class FarPlacement extends RandomSpreadStructurePlacement {

	/** No structure of {@code set} may be due within {@code chunks} of one of ours. */
	public record Clear(ResourceKey<StructureSet> set, int chunks) {
		static final Codec<Clear> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			ResourceKey.codec(Registries.STRUCTURE_SET).fieldOf("set").forGetter(Clear::set),
			Codec.intRange(1, 16).fieldOf("chunks").forGetter(Clear::chunks)
		).apply(instance, Clear::new));
	}

	public static final MapCodec<FarPlacement> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
		Codec.intRange(1, 4096).fieldOf("spacing").forGetter(FarPlacement::spacing),
		Codec.intRange(0, 4096).fieldOf("separation").forGetter(FarPlacement::separation),
		Codec.intRange(0, Integer.MAX_VALUE).fieldOf("salt").forGetter(FarPlacement::salt),
		Codec.intRange(0, 30_000_000).fieldOf("nearest").forGetter(p -> p.nearest),
		Codec.intRange(0, 30_000_000).fieldOf("commonest").forGetter(p -> p.commonest),
		Clear.CODEC.listOf().optionalFieldOf("clear", List.of()).forGetter(p -> p.clear)
	).apply(instance, FarPlacement::new));

	private final int nearest;
	private final int commonest;
	private final List<Clear> clear;

	public FarPlacement(int spacing, int separation, int salt, int nearest, int commonest, List<Clear> clear) {
		super(Vec3i.ZERO, FrequencyReductionMethod.DEFAULT, 1.0F, salt, Optional.empty(), spacing, separation, RandomSpreadType.LINEAR);
		if (separation >= spacing) throw new IllegalArgumentException("spacing has to be larger than separation");
		this.nearest = nearest;
		this.commonest = commonest;
		this.clear = clear;
	}

	/** The chance, nought to one, that a spot this many blocks out is used. */
	public double chance(double distance) {
		if (distance < nearest) return 0;
		return Math.clamp((distance - nearest) / Math.max(1, commonest - nearest), 0.0, 1.0);
	}

	@Override
	public boolean applyAdditionalChunkRestrictions(int chunkX, int chunkZ, long seed) {
		double chance = chance(Math.hypot(chunkX * 16.0 + 8, chunkZ * 16.0 + 8));
		if (chance <= 0) return false;
		WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0L));
		random.setLargeFeatureWithSalt(seed, chunkX, chunkZ, salt() + 1);
		return random.nextFloat() < chance;
	}

	@Override
	public boolean applyInteractionsWithOtherStructures(ChunkGeneratorStructureState state, int chunkX, int chunkZ) {
		for (Clear zone : clear) {
			for (Holder<StructureSet> set : state.possibleStructureSets()) {
				if (set.is(zone.set) && state.hasStructureChunkInRange(set, chunkX, chunkZ, zone.chunks)) return false;
			}
		}
		return true;
	}

	/** The supertype fixes the type it is a codec of; what it reads and writes is this class. */
	@Override
	@SuppressWarnings({"unchecked", "rawtypes"})
	public MapCodec<RandomSpreadStructurePlacement> codec() {
		return (MapCodec) CODEC;
	}
}
