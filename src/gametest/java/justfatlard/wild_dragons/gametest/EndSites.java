package justfatlard.wild_dragons.gametest;

import java.util.function.ToIntFunction;

import justfatlard.wild_dragons.DragonKind;
import justfatlard.wild_dragons.Main;
import justfatlard.wild_dragons.worldgen.RoostPiece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/** Roosts as the End's own generator lays them out. */
final class EndSites {
	private EndSites() {}

	record Site(StructureStart start, RoostPiece piece, ChunkPos chunk) {}

	static Holder<Structure> structure(ServerLevel end, DragonKind kind) {
		return end.registryAccess().lookupOrThrow(Registries.STRUCTURE)
			.getOrThrow(ResourceKey.create(Registries.STRUCTURE, Main.id(kind.id.replace("_dragon", "_roost"))));
	}

	/** What the generator makes of this chunk, biome and ground and all; null if no roost can lie there. */
	static Site at(ServerLevel end, DragonKind kind, ChunkPos chunk) {
		Holder<Structure> structure = structure(end, kind);
		ChunkGenerator generator = end.getChunkSource().getGenerator();
		RandomState random = end.getChunkSource().randomState();
		StructureStart start = structure.value().generate(structure, end.dimension(), end.registryAccess(), generator,
			generator.getBiomeSource(), random.createClimateSampler(SamplerContext.EMPTY_UNCACHED), random,
			end.getStructureTemplateManager(), end.getSeed(), chunk, end, biome -> structure.value().biomes().contains(biome));
		return start == null || start.getPieces().isEmpty() ? null : new Site(start, (RoostPiece) start.getPieces().getFirst(), chunk);
	}

	/** The first of the kind to be had, spiralling out from {@code from} blocks. */
	static Site first(ServerLevel end, DragonKind kind, int from) {
		return best(end, kind, from, 1, chunk -> 0);
	}

	/** The one with the least against it of the first {@code of}, or the first with nothing. */
	static Site best(ServerLevel end, DragonKind kind, int from, int of, ToIntFunction<ChunkPos> against) {
		Site best = null;
		int least = Integer.MAX_VALUE;
		int seen = 0;
		for (int i = 0; i < 4000 && seen < of && least > 0; i++) {
			double angle = i * 2.39996;
			double distance = from + i;
			ChunkPos chunk = ChunkPos.containing(BlockPos.containing(Math.cos(angle) * distance, 64, Math.sin(angle) * distance));
			Site site = at(end, kind, chunk);
			if (site == null) continue;
			seen++;
			int counts = against.applyAsInt(chunk);
			if (counts < least) {
				least = counts;
				best = site;
			}
		}
		if (best == null) throw new AssertionError("nowhere for a " + kind + " within " + (from + 4000) + " blocks");
		return best;
	}

	static void place(ServerLevel end, Site site) {
		ChunkPos.rangeClosed(site.chunk, 1).forEach(near -> end.getChunk(near.x(), near.z()));
		site.start.placeInChunk(end, end.structureManager(), end.getChunkSource().getGenerator(), end.getRandom(),
			new BoundingBox(site.chunk.getMinBlockX(), end.getMinY(), site.chunk.getMinBlockZ(), site.chunk.getMaxBlockX(), end.getMaxY(), site.chunk.getMaxBlockZ()), site.chunk);
	}
}
