package justfatlard.wild_dragons;

import justfatlard.pandorical.api.PandoricalApi;
import justfatlard.wild_dragons.worldgen.Roosts;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Three kinds of dragon roosting in the far End. See {@link DragonKind} for what each is, and
 * {@link WildDragon} for how they live and fight.
 */
public class Main implements ModInitializer {
	public static final String MOD_ID = "wild-dragons-justfatlard";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		WildDragons.register();
		Roosts.register();
		// The bodies, how they move, their skins, the eggs' looks and the names.
		PandoricalApi.content().registerModAssets(MOD_ID);

		LOGGER.info("[{}] Wild dragons roost in the far End", MOD_ID);
	}
}
