package justfatlard.wild_dragons;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DragonEggBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A wild dragon's egg, the ender dragon's in all but one thing: while the dragon who laid it in her nest
 * lives, no hand moves it, and touching it brings her down on whoever did.
 */
public final class WildEggBlock extends DragonEggBlock {
	public WildEggBlock(Properties properties) {
		super(properties);
	}

	/** Whether she is alive to keep it there, told who it was that touched it. */
	private static boolean kept(Level level, BlockPos pos, Player by) {
		WildDragon mother = level instanceof ServerLevel server ? WildDragon.guarding(server, pos) : null;
		if (mother == null) return false;
		mother.eggTouched(by);
		return true;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		return kept(level, pos, player) ? InteractionResult.CONSUME : super.useWithoutItem(state, level, pos, player, hit);
	}

	@Override
	protected void attack(BlockState state, Level level, BlockPos pos, Player player) {
		if (!kept(level, pos, player)) super.attack(state, level, pos, player);
	}

	@Override
	protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
		if (level instanceof ServerLevel server && WildDragon.guarding(server, pos) != null) return 0;
		return super.getDestroyProgress(state, player, level, pos);
	}

	/** Dug out from under, it stays, and lava poured round it does not start it hatching. */
	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (WildDragon.guarding(level, pos) == null) super.tick(state, level, pos, random);
	}
}
