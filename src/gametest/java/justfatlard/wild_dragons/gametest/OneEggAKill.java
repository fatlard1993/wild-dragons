package justfatlard.wild_dragons.gametest;

import java.util.List;

import com.mojang.serialization.JsonOps;
import justfatlard.pandorical.gametest.Smoke;
import justfatlard.wild_dragons.DragonKind;
import justfatlard.wild_dragons.WildDragon;
import justfatlard.wild_dragons.WildDragons;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.RandomSource;
import justfatlard.wild_dragons.worldgen.Roosts;

import static justfatlard.wild_dragons.gametest.Kit.check;

/**
 * Every kill leaves one egg, her own kind's and nothing else's, where it can be reached: under her, or
 * on her roost when she dies over the void. One taken away without being killed leaves none, and no
 * other loot table and no recipe gives one.
 */
public final class OneEggAKill implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		Smoke.run(context, Kit.MOD_ID, session -> {
			BlockPos feet = Kit.island(session, 8);
			session.onServer(server -> {
				ServerLevel level = server.overworld();
				Kit.unharmed(session.player());
				Vec3 middle = Vec3.atBottomCenterOf(feet);
				DamageSource byPlayer = level.damageSources().playerAttack(session.player());
				for (DragonKind kind : DragonKind.values()) {
					kill(level, kind, feet, middle.add(3, 9, 0), byPlayer, "killed by a player");
					kill(level, kind, feet, middle.add(-3, 9, 2), level.damageSources().generic(), "killed by nobody");
					kill(level, kind, feet, middle.add(30, 4, 0), byPlayer, "killed over the void");

					WildDragon gone = Kit.spawn(level, kind, feet, middle.add(0, 9, 0));
					gone.discard();
					check(eggs(level, feet).isEmpty(), "a " + kind + " that was only taken away left " + eggs(level, feet));
				}
				noOtherWay(server);
			});
			// Lying there still, on the ground, and not gone over the edge.
			session.onServer(server -> kill(server.overworld(), DragonKind.GILDED, feet, Vec3.atBottomCenterOf(feet).add(30, 4, 0),
				server.overworld().damageSources().playerAttack(session.player()), "killed over the void", false));
			session.waitTicks(60);
			session.onServer(server -> {
				List<ItemEntity> eggs = eggs(server.overworld(), feet);
				boolean carried = session.player().getInventory().contains(stack -> stack.is(WildDragons.egg(DragonKind.GILDED).asItem()));
				check(carried || eggs.size() == 1 && eggs.getFirst().onGround(), "three seconds on, the egg is " + eggs);
			});
			// An ember dragon's roost has lava in it, and her egg is never set down in that.
			session.onServer(server -> {
				ServerLevel level = server.overworld();
				eggs(level, feet).forEach(ItemEntity::discard);
				Roosts.lay(level, DragonKind.EMBER, feet.below(), RandomSource.create(1), List.of());
				List<BlockPos> lava = BlockPos.betweenClosedStream(feet.offset(-7, -1, -7), feet.offset(7, -1, 7))
					.filter(at -> level.getBlockState(at).is(Blocks.LAVA)).map(BlockPos::immutable).toList();
				check(lava.size() == 4, "an ember roost has " + lava.size() + " blocks of lava");
				for (BlockPos at : lava) {
					WildDragon dragon = Kit.spawn(level, DragonKind.EMBER, feet, Vec3.atBottomCenterOf(at).add(0, 6, 0));
					dragon.hurtServer(level, level.damageSources().generic(), 10_000);
					List<ItemEntity> eggs = eggs(level, feet);
					check(eggs.size() == 1 && level.getFluidState(eggs.getFirst().blockPosition()).isEmpty(), "an ember dragon killed over her lava left " + eggs);
					eggs.getFirst().discard();
					dragon.discard();
				}
			});
			session.waitTicks(60);
			session.onServer(server -> {
				long lava = BlockPos.betweenClosedStream(feet.offset(-9, -6, -9), feet.offset(9, 3, 9))
					.filter(at -> server.overworld().getBlockState(at).is(Blocks.LAVA)).count();
				check(lava == 4, "the lava in an ember roost has run to " + lava + " blocks");
			});
		});
		Kit.passed("OneEggAKill");
	}

	private static void kill(ServerLevel level, DragonKind kind, BlockPos roost, Vec3 at, DamageSource source, String how) {
		kill(level, kind, roost, at, source, how, true);
	}

	private static void kill(ServerLevel level, DragonKind kind, BlockPos roost, Vec3 at, DamageSource source, String how, boolean clear) {
		WildDragon dragon = Kit.spawn(level, kind, roost, at);
		dragon.hurtServer(level, source, 10_000);
		check(dragon.isDeadOrDying(), "a " + kind + " " + how + " is still alive");
		List<ItemEntity> eggs = eggs(level, roost);
		check(eggs.size() == 1, "a " + kind + " " + how + " left " + eggs.size() + " things: " + eggs);
		ItemEntity egg = eggs.getFirst();
		check(egg.getItem().is(WildDragons.egg(kind).asItem()) && egg.getItem().getCount() == 1, "a " + kind + " " + how + " left " + egg.getItem());
		check(level.getBlockState(egg.blockPosition().below()).is(Blocks.END_STONE), "a " + kind + " " + how + " left her egg at " + egg.position());
		if (clear) egg.discard();
		dragon.discard();
	}

	private static List<ItemEntity> eggs(ServerLevel level, BlockPos round) {
		return level.getEntitiesOfClass(ItemEntity.class, new AABB(round).inflate(60));
	}

	private static void noOtherWay(MinecraftServer server) {
		RegistryOps<com.google.gson.JsonElement> ops = server.registryAccess().createSerializationContext(JsonOps.INSTANCE);
		int tables = 0;
		for (Holder.Reference<LootTable> table : server.reloadableRegistries().lookup().lookupOrThrow(Registries.LOOT_TABLE).listElements().toList()) {
			String written = LootTable.DIRECT_CODEC.encodeStart(ops, table.value()).getOrThrow().toString();
			tables++;
			for (DragonKind kind : DragonKind.values()) {
				String path = table.key().identifier().getPath();
				boolean hers = table.key().identifier().getNamespace().equals(Kit.MOD_ID) && (path.equals("entities/" + kind.id) || path.equals("blocks/" + kind.eggId));
				check(written.contains(Kit.MOD_ID + ":" + kind.eggId + "\"") == hers, table.key().identifier() + (hers ? " does not give" : " gives") + " a " + kind.eggId);
			}
		}
		check(tables > 500, "only " + tables + " loot tables were looked through");
		int recipes = 0;
		for (var recipe : server.getRecipeManager().getRecipes()) {
			recipes++;
			String written = Recipe.DIRECT_CODEC.encodeStart(ops, recipe.value()).getOrThrow().toString();
			check(!written.contains(Kit.MOD_ID), recipe.id() + " makes or uses something of this mod's");
		}
		check(recipes > 500, "only " + recipes + " recipes were looked through");
	}
}
