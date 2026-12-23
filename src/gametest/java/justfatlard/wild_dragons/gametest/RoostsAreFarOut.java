package justfatlard.wild_dragons.gametest;

import java.util.List;

import justfatlard.pandorical.gametest.Smoke;
import justfatlard.wild_dragons.DragonKind;
import justfatlard.wild_dragons.Main;
import justfatlard.wild_dragons.WildDragon;
import justfatlard.wild_dragons.WildDragons;
import justfatlard.wild_dragons.worldgen.FarPlacement;
import justfatlard.wild_dragons.worldgen.Roosts;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.phys.AABB;

import static justfatlard.wild_dragons.gametest.Kit.check;

/**
 * Roosts come nowhere near the middle of the End, and more often the further out; clear of End cities
 * and of an enderman's den or warren where there are any; each kind in her own country, on ground all
 * the way under. One laid has its dragon, at home, and no egg. Gold comes with a gilded one exactly when
 * something puts gold in the End.
 */
public final class RoostsAreFarOut implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		Smoke.run(context, Kit.MOD_ID, session -> {
			session.onServer(server -> {
				ServerLevel end = server.getLevel(Level.END);
				distances(end);
				for (DragonKind kind : DragonKind.values()) sited(end, kind);
			});
			BlockPos feet = Kit.island(session, 20);
			session.onServer(server -> gold(server.overworld(), feet));
		});
		Kit.passed("RoostsAreFarOut");
	}

	private static void distances(ServerLevel end) {
		ChunkGeneratorStructureState state = end.getChunkSource().getGeneratorState();
		Holder<StructureSet> roosts = end.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET)
			.getOrThrow(ResourceKey.create(Registries.STRUCTURE_SET, Main.id("roosts")));
		check(state.possibleStructureSets().contains(roosts), "the End has no roosts to place");
		FarPlacement placement = (FarPlacement) roosts.value().placement();

		List<Holder<StructureSet>> others = state.possibleStructureSets().stream().filter(set ->
			set.is(Identifier.withDefaultNamespace("end_cities")) || set.is(Identifier.fromNamespaceAndPath("endermen-nests-justfatlard", "dens"))
			|| set.is(Identifier.fromNamespaceAndPath("endermen-nests-justfatlard", "warrens"))).toList();
		boolean nests = FabricLoader.getInstance().isModLoaded("endermen-nests-justfatlard");
		check(others.size() == (nests ? 3 : 1), "the End's cities, dens and warrens are " + others.size() + " sets");
		System.out.println("[wild-dragons test] roosts keep clear of End cities" + (nests ? ", dens and warrens" : "; Endermen Nests is not in this run"));

		int[] sites = new int[3], due = new int[3];
		int reach = 12_000 / 16 / placement.spacing();
		for (int gx = -reach; gx <= reach; gx++) {
			for (int gz = -reach; gz <= reach; gz++) {
				ChunkPos chunk = placement.getPotentialStructureChunk(state.getLevelSeed(), gx * placement.spacing(), gz * placement.spacing());
				double out = Math.hypot(chunk.getMiddleBlockX(), chunk.getMiddleBlockZ());
				int band = out < 2000 ? 0 : out < 5000 ? 1 : 2;
				due[band]++;
				if (!placement.isStructureChunk(state, chunk.x(), chunk.z())) continue;
				sites[band]++;
				for (Holder<StructureSet> other : others) {
					check(!state.hasStructureChunkInRange(other, chunk.x(), chunk.z(), 5), "a roost at " + chunk + " is on top of " + other.unwrapKey());
				}
			}
		}
		double near = (double) sites[1] / due[1], far = (double) sites[2] / due[2];
		System.out.println("[wild-dragons test] roosts sited within 2000: " + sites[0] + " of " + due[0] + "; to 5000: " + sites[1] + " of " + due[1]
			+ "; to 12000 and the corners: " + sites[2] + " of " + due[2]);
		check(sites[0] == 0 && due[0] > 0, sites[0] + " roosts within 2000 blocks");
		check(sites[1] > 0 && far > near * 1.5, "roosts are at " + near + " of the near sites and " + far + " of the far");
	}

	private static void sited(ServerLevel end, DragonKind kind) {
		int found = 0;
		for (int i = 0; i < 600; i++) {
			double angle = i * 2.39996;
			int distance = 2000 + (i * 37) % 6000;
			EndSites.Site site = EndSites.at(end, kind, ChunkPos.containing(BlockPos.containing(Math.cos(angle) * distance, 64, Math.sin(angle) * distance)));
			if (site == null) continue;
			found++;
			BlockPos floor = site.piece().floor();
			check(site.piece().kind() == kind, "a " + kind + "'s roost is a " + site.piece().kind() + "'s");
			var box = site.piece().getBoundingBox();
			int radius = (box.maxX() - box.minX()) / 2;
			for (int dx = -radius; dx <= radius; dx++) {
				for (int dz = -radius; dz <= radius; dz++) {
					if (dx * dx + dz * dz > radius * radius) continue;
					int top = end.getChunkSource().getGenerator().getFirstOccupiedHeight(floor.getX() + dx, floor.getZ() + dz,
						Heightmap.Types.WORLD_SURFACE_WG, end, end.getChunkSource().randomState());
					check(Math.abs(top - floor.getY()) <= 3, "a " + kind + "'s roost at " + floor.toShortString() + " has its ground at " + top + " under " + dx + ", " + dz);
				}
			}
		}
		System.out.println("[wild-dragons test] a " + kind + " could roost in " + found + " of 600 chunks");
		check(found >= 5, "a " + kind + " could roost in only " + found + " of 600 chunks");

		EndSites.Site site = EndSites.first(end, kind, 2500);
		EndSites.place(end, site);
		BlockPos floor = site.piece().floor();
		AABB round = new AABB(floor).inflate(10);
		List<WildDragon> dragons = end.getEntitiesOfClass(WildDragon.class, round);
		check(dragons.size() == 1, "a " + kind + "'s roost has " + dragons.size() + " dragons");
		check(dragons.getFirst().kind() == kind && floor.above().equals(dragons.getFirst().roost()), "a " + kind + "'s roost has a " + dragons.getFirst().kind() + " whose home is " + dragons.getFirst().roost());
		check(end.getEntitiesOfClass(ItemEntity.class, round).isEmpty(), "something lies loose in a " + kind + "'s roost");
		for (BlockPos at : BlockPos.betweenClosed(floor.offset(-8, -5, -8), floor.offset(8, 6, 8))) {
			for (DragonKind other : DragonKind.values()) check(!end.getBlockState(at).is(WildDragons.egg(other)), "an egg stands in a " + kind + "'s roost");
			check(end.getBlockEntity(at) == null, "a " + kind + "'s roost holds a " + end.getBlockState(at));
		}
		dragons.getFirst().discard();
	}

	private static void gold(ServerLevel level, BlockPos feet) {
		// Stands in for whatever ore another mod brings, so this does not wait on one.
		Block ore = Blocks.RAW_GOLD_BLOCK;
		for (int seed = 0; seed < 40; seed++) {
			for (DragonKind kind : DragonKind.values()) {
				check(laid(level, kind, feet, seed, List.of(), ore) == 0, "a " + kind + "'s roost has gold with none to be had");
				int blocks = laid(level, kind, feet, seed, List.of(ore), ore);
				check(kind == DragonKind.GILDED ? blocks >= 3 && blocks <= 9 : blocks == 0, "a " + kind + "'s roost has " + blocks + " ore");
			}
		}
	}

	private static int laid(ServerLevel level, DragonKind kind, BlockPos feet, int seed, List<Block> gold, Block ore) {
		int blocks = 0;
		for (BlockPos at : BlockPos.betweenClosed(feet.offset(-9, -3, -9), feet.offset(9, 3, 9))) {
			level.setBlock(at, (at.getY() < feet.getY() ? Blocks.END_STONE : Blocks.AIR).defaultBlockState(), 2);
		}
		Roosts.lay(level, kind, feet.below(), RandomSource.create(seed), gold);
		for (BlockPos at : BlockPos.betweenClosed(feet.offset(-9, -5, -9), feet.offset(9, 3, 9))) {
			if (level.getBlockState(at).is(ore)) blocks++;
		}
		return blocks;
	}
}
