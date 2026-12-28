package justfatlard.wild_dragons;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

import justfatlard.pandorical.api.BlockRegistration;
import justfatlard.pandorical.api.EntityRegistration;
import justfatlard.pandorical.api.ItemRegistration;
import justfatlard.pandorical.api.PandoricalApi;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DragonEggBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** Each {@link DragonKind} as the game knows it: her entity type, her egg, and the creative spawn egg. */
public final class WildDragons {
	private WildDragons() {}

	private static final Map<DragonKind, EntityType<WildDragon>> TYPES = new EnumMap<>(DragonKind.class);
	private static final Map<EntityType<?>, DragonKind> KINDS = new HashMap<>();
	private static final Map<DragonKind, Block> EGGS = new EnumMap<>(DragonKind.class);
	private static final Map<DragonKind, Item> EGG_ITEMS = new EnumMap<>(DragonKind.class);
	private static final Map<DragonKind, Item> SPAWN_EGGS = new EnumMap<>(DragonKind.class);

	public static final EmberLava EMBER_LAVA = new EmberLava(BlockBehaviour.Properties.of()
		.mapColor(MapColor.FIRE).noCollision().noOcclusion().replaceable().instabreak().lightLevel(state -> 15)
		.pushReaction(PushReaction.POPPED).noLootTable().setId(ResourceKey.create(Registries.BLOCK, Main.id("ember_lava"))));

	static {
		for (DragonKind kind : DragonKind.values()) {
			EntityType<WildDragon> type = FabricEntityType.Builder.<WildDragon>createMob(WildDragon::new,
					MobCategory.MONSTER, mob -> mob.defaultAttributes(() -> WildDragon.createAttributes(kind)))
				.sized(kind.width(), kind.height())
				.fireImmune()
				// Seen from as far as an island shows her: circling her roost is how she is found.
				.clientTrackingRange(12)
				.updateInterval(1)
				.build(ResourceKey.create(Registries.ENTITY_TYPE, Main.id(kind.id)));
			TYPES.put(kind, type);
			KINDS.put(type, kind);

			Block egg = new DragonEggBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.DRAGON_EGG)
				.setId(ResourceKey.create(Registries.BLOCK, Main.id(kind.eggId))));
			EGGS.put(kind, egg);
			Item.Properties eggItem = new Item.Properties();
			// Dropped by a dragon who fights with lava, over a roost with a pool of it.
			if (kind == DragonKind.EMBER) eggItem.fireResistant();
			EGG_ITEMS.put(kind, new BlockItem(egg, eggItem.rarity(Rarity.EPIC).useBlockDescriptionPrefix()
				.setId(ResourceKey.create(Registries.ITEM, Main.id(kind.eggId)))));
			SPAWN_EGGS.put(kind, new SpawnEggItem(new Item.Properties().spawns(type)
				.setId(ResourceKey.create(Registries.ITEM, spawnEggId(kind)))));
		}
	}

	private static Identifier spawnEggId(DragonKind kind) {
		return Main.id(kind.id + "_spawn_egg");
	}

	public static EntityType<WildDragon> type(DragonKind kind) {
		return TYPES.get(kind);
	}

	public static DragonKind kind(EntityType<?> type) {
		DragonKind kind = KINDS.get(type);
		if (kind == null) throw new IllegalArgumentException("not a wild dragon: " + EntityType.getKey(type));
		return kind;
	}

	public static Block egg(DragonKind kind) {
		return EGGS.get(kind);
	}

	public static Identifier skin(DragonKind kind) {
		return Main.id("textures/entity/" + kind.id + ".png");
	}

	public static void register() {
		Registry.register(BuiltInRegistries.BLOCK, Main.id("ember_lava"), EMBER_LAVA);
		PandoricalApi.content().registerBlock(Main.id("ember_lava").toString(), new BlockRegistration().baseBlock("minecraft:fire"));
		for (DragonKind kind : DragonKind.values()) {
			Registry.register(BuiltInRegistries.ENTITY_TYPE, Main.id(kind.id), type(kind));
			Registry.register(BuiltInRegistries.BLOCK, Main.id(kind.eggId), egg(kind));
			Registry.register(BuiltInRegistries.ITEM, Main.id(kind.eggId), EGG_ITEMS.get(kind));
			Registry.register(BuiltInRegistries.ITEM, spawnEggId(kind), SPAWN_EGGS.get(kind));

			PandoricalApi.content().registerEntity(type(kind), new EntityRegistration().model(Main.id(kind.id)).texture(skin(kind))
				// Large, in the air and there to be hit: without it a player with no Pandorical fights nothing they can see.
				.vanillaFallback(EntityTypes.GHAST));
			PandoricalApi.content().registerBlock(Main.id(kind.eggId).toString(), new BlockRegistration().baseBlock("minecraft:dragon_egg"));
			PandoricalApi.content().registerItem(Main.id(kind.eggId).toString(), new ItemRegistration());
			PandoricalApi.content().registerItem(spawnEggId(kind).toString(), new ItemRegistration());
		}
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS).register(output -> {
			for (DragonKind kind : DragonKind.values()) output.accept(SPAWN_EGGS.get(kind));
		});
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(output -> {
			Item last = Items.DRAGON_EGG;
			for (DragonKind kind : DragonKind.values()) {
				output.insertAfter(last, EGG_ITEMS.get(kind));
				last = EGG_ITEMS.get(kind);
			}
		});
	}

	/** What Pandorical calls one of her kind's animations. */
	public static String clip(DragonKind kind, String name) {
		return Main.id(kind.id + "_" + name).toString();
	}
}
