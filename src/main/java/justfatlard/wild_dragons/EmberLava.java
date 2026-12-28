package justfatlard.wild_dragons;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Lava an ember dragon has breathed onto the ground: one to three layers deep, sinking a layer at a
 * time until it is gone. Not the game's lava, which would run, set wood alight, burn up what is lying
 * there and turn water to stone; this only burns whoever stands in it.
 */
public final class EmberLava extends Block {
	public static final int DEEPEST = 3;
	public static final IntegerProperty LAYERS = IntegerProperty.create("layers", 1, DEEPEST);
	/** Ticks a layer lasts, at the least, and how many more it may. */
	public static final int LASTS = 25;
	public static final int LONGER = 20;
	private static final VoxelShape[] SHAPES = {Block.box(0, 0, 0, 16, 2, 16), Block.box(0, 0, 0, 16, 4, 16), Block.box(0, 0, 0, 16, 6, 16)};

	public EmberLava(BlockBehaviour.Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(LAYERS, 1));
	}

	/** Lava this deep over the ground beneath {@code at}, where there is nothing but air; deeper only, where there is some already. */
	public static void lay(ServerLevel level, BlockPos at, int layers) {
		if (!level.hasChunkAt(at) || level.isOutsideBuildHeight(at)) return;
		BlockState there = level.getBlockState(at);
		BlockState lava = WildDragons.EMBER_LAVA.defaultBlockState().setValue(LAYERS, Math.clamp(layers, 1, DEEPEST));
		if (there.is(WildDragons.EMBER_LAVA)) {
			if (there.getValue(LAYERS) < lava.getValue(LAYERS)) level.setBlockAndUpdate(at, lava);
		} else if (there.isAir() && lava.canSurvive(level, at)) {
			level.setBlockAndUpdate(at, lava);
		}
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(LAYERS);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPES[state.getValue(LAYERS) - 1];
	}

	@Override
	protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction side,
			BlockPos beside, BlockState besideState, RandomSource random) {
		return side == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState() : state;
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState was, boolean moved) {
		if (!was.is(this)) sinkLater(level, pos);
	}

	private void sinkLater(Level level, BlockPos pos) {
		level.scheduleTick(pos, this, LASTS + level.getRandom().nextInt(LONGER + 1));
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		int layers = state.getValue(LAYERS);
		if (layers > 1) {
			level.setBlockAndUpdate(pos, state.setValue(LAYERS, layers - 1));
			sinkLater(level, pos);
			return;
		}
		level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
		level.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.1, pos.getZ() + 0.5, 3, 0.3, 0.05, 0.3, 0.01);
	}

	@Override
	protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean precise) {
		// Whoever, and never what: an egg or a pack dropped here is not lost to it.
		if (level instanceof ServerLevel server && entity instanceof LivingEntity caught && !caught.fireImmune()
				&& caught.hurtServer(server, server.damageSources().lava(), 2.0F)) {
			caught.igniteForSeconds(3);
		}
	}
}
