package justfatlard.wild_dragons;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import justfatlard.pandorical.api.PandoricalApi;
import net.minecraft.world.entity.player.Player;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent.BossBarOverlay;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A wild dragon, of whichever {@link DragonKind} her type says, and the roost she keeps to.
 *
 * <p>She circles her roost and rests on it by turns. A player who comes within {@link #TERRITORY} of it
 * is fought: she circles them, attacks, circles again, and after a few attacks tires and comes down to
 * her roost, spent, where anybody on foot can reach her. Past {@link #LEASH} from the roost she lets
 * them go, and heals. She never flies further than that from it herself, and never breaks a block.
 *
 * <p>Her flight is the server's, as a mood and where that mood is taking her, not goals and
 * pathfinding: there is nothing in the sky to find a way round. She collides with the world like any
 * mob; only one that has wedged herself is let through it, for as long as it takes to be out.
 *
 * <p>What an ember dragon breathes onto the ground is {@link EmberLava}, which goes by itself; a gob of it
 * still in the air is forgotten with her.
 *
 * <p>She adds no synced data, so a client without Pandorical can be sent a ghast in her place.
 */
public class WildDragon extends Mob implements Enemy {
	/** A player this near her roost, whom she can see, is one too near. */
	public static final double TERRITORY = 32.0;
	/** Nobody further than this from her roost is chased, and she goes no further from it. */
	public static final double LEASH = 64.0;
	public static final double BREATH_RANGE = 12.0;
	/** Ticks her jaw glows before the breath comes, and that it then lasts. */
	public static final int BREATH_WINDUP = 20;
	public static final int BREATH_TICKS = 30;
	/** Blocks a chorus breath may move you. */
	public static final int WARP_REACH = 8;
	/** Gobs of lava in one spit, the ticks between them, and the ticks each is in the air. */
	public static final int GOBS = 3;
	private static final int GOB_EVERY = 10;
	private static final int GOB_FLIGHT = 24;
	private static final double GOB_FALL = 0.06;
	/** How far a gob spreads where it lands. */
	private static final int SPLASH = 2;
	/** Rays of her breath followed to the ground each time some is laid. */
	private static final int DRIPS = 5;
	/** The share of her health she will lose lying spent before she takes off early. */
	private static final double SPENT_PATIENCE = 0.35;
	private static final double BREATH_WIDTH = Math.cos(Math.toRadians(22));
	private static final int CHILL_TICKS = 100;
	private static final int FROST_TICKS = 160;
	private static final int BLINK_EVERY = 60;
	private static final int BITE_EVERY = 40;
	private static final int WEDGED_AFTER = 40;
	private static final int XP = 50;

	/** What an egg in her nest makes of her: more health, harder blows, and less time between and after them. */
	public static final double BROODING_HEALTH = 2;
	public static final double BROODING_ARMOR = 6;
	public static final float BROODING_BLOWS = 1.5F;
	public static final int BROODING_ATTACKS = 2;
	private static final double BROODING_REST = 0.6;

	public enum Mood { CIRCLING, SWOOPING, BREATHING, SPITTING, LANDING, SPENT, ROOSTING }

	private @Nullable BlockPos roost;
	/** Where her egg lies, if she has one. She fights as hard for it when it has been got out from under her. */
	private @Nullable BlockPos nest;
	private Mood mood = Mood.CIRCLING;
	private int moodTicks;
	/** Attacks made since she last rested. */
	private int attacksMade;
	private double angle;
	private Vec3 aim = Vec3.ZERO;
	private int breathTicks;
	private final Set<UUID> warped = new HashSet<>();
	private final List<Gob> gobs = new ArrayList<>();
	private double woundsWhileSpent;
	private int biteWait;
	private int blinkWait;
	private int wedged;
	private boolean squeezing;
	/** The clip the players watching have been told she plays. */
	private String shown = "";
	private final ServerBossEvent bar;

	public WildDragon(EntityType<? extends WildDragon> type, Level level) {
		super(type, level);
		DragonKind kind = kind();
		this.xpReward = XP;
		this.angle = this.random.nextDouble() * Math.PI * 2;
		this.setNoGravity(true);
		this.setPersistenceRequired();
		this.bar = new ServerBossEvent(this.getUUID(), this.getDisplayName(), kind.bar, BossBarOverlay.PROGRESS);
		if (!level.isClientSide()) {
			double size = Mth.lerp(this.random.nextDouble(), kind.smallest, kind.largest);
			this.getAttribute(Attributes.SCALE).setBaseValue(size / kind.middle());
			this.refreshDimensions();
		}
	}

	public static AttributeSupplier.Builder createAttributes(DragonKind kind) {
		return Mob.createMobAttributes()
			.add(Attributes.MAX_HEALTH, kind.health)
			.add(Attributes.ARMOR, kind.armor)
			.add(Attributes.ATTACK_DAMAGE, kind.blow)
			.add(Attributes.FOLLOW_RANGE, LEASH)
			.add(Attributes.KNOCKBACK_RESISTANCE, 0.8);
	}

	public DragonKind kind() {
		return WildDragons.kind(this.getType());
	}

	/** Her size, as a share of the ender dragon's. */
	public double size() {
		return kind().middle() * this.getScale();
	}

	public Mood mood() {
		return mood;
	}

	public @Nullable BlockPos roost() {
		return roost;
	}

	/** This is where she lives now: the block her feet rest in. */
	public void settleAt(BlockPos home) {
		this.roost = home.immutable();
	}

	/** She has an egg here, and fights as one who has. Once, as she is made. */
	public void brood(BlockPos egg) {
		this.nest = egg.immutable();
		this.xpReward = XP * 3;
		this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(kind().health * BROODING_HEALTH);
		this.getAttribute(Attributes.ARMOR).setBaseValue(kind().armor + BROODING_ARMOR);
		this.setHealth(this.getMaxHealth());
	}

	public @Nullable BlockPos nest() {
		return nest;
	}

	public boolean isBrooding() {
		return nest != null;
	}

	/** The living dragon whose nest this is, if it is anybody's. */
	static @Nullable WildDragon guarding(ServerLevel level, BlockPos egg) {
		for (WildDragon dragon : level.getEntitiesOfClass(WildDragon.class, new AABB(egg).inflate(LEASH + 16))) {
			if (egg.equals(dragon.nest) && dragon.isAlive()) return dragon;
		}
		return null;
	}

	/** Said to whoever tried, since an egg that only sits there reads as a fault; and she comes for them. */
	void eggTouched(Player by) {
		if (by instanceof ServerPlayer player) player.sendSystemMessage(Component.translatableWithFallback(
			"wild-dragons-justfatlard.egg_kept", "It will not budge while she lives"), true);
		if (this.getTarget() == null && worthFighting(by)) anger(by);
	}

	private float blow(float usual) {
		return isBrooding() ? usual * BROODING_BLOWS : usual;
	}

	private int rest(int usual) {
		return isBrooding() ? (int) (usual * BROODING_REST) : usual;
	}

	/** Straight to a mood, as if she had come to it herself. */
	public void setMood(Mood mood) {
		turnTo(mood);
	}

	private void turnTo(Mood next) {
		mood = next;
		moodTicks = 0;
		breathTicks = 0;
		warped.clear();
		if (next == Mood.SPENT) {
			woundsWhileSpent = 0;
			biteWait = BITE_EVERY / 2;
		}
		this.setNoGravity(!grounded());
	}

	private boolean grounded() {
		return mood == Mood.SPENT || mood == Mood.ROOSTING;
	}

	// ---- Living

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (roost == null) settleAt(level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, this.blockPosition()).getY() > level.getMinY()
			? level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, this.blockPosition()) : this.blockPosition());
		moodTicks++;
		if (blinkWait > 0) blinkWait--;
		watch(level);
		if (!gobs.isEmpty()) gobs.removeIf(gob -> fly(level, gob));
		switch (mood) {
			case CIRCLING -> circle(level);
			case SWOOPING -> swoop(level);
			case BREATHING -> breathe(level);
			case SPITTING -> spit(level);
			case LANDING -> land(level);
			case SPENT -> lieSpent(level);
			case ROOSTING -> roostAwhile();
		}
		if (!grounded()) unwedge(level);
		show();
		showBar(level);
	}

	/** Who she is fighting: nobody she has let go, and anybody new who has come too near. */
	private void watch(ServerLevel level) {
		LivingEntity target = this.getTarget();
		if (target != null && !worthFighting(target)) {
			this.setTarget(null);
			target = null;
			if (mood == Mood.SWOOPING || mood == Mood.BREATHING || mood == Mood.SPITTING) turnTo(Mood.CIRCLING);
		}
		if (target != null) return;
		if (this.tickCount % 20 == 0) this.heal(2.0F);
		if (this.tickCount % 10 != 0) return;
		for (ServerPlayer player : level.players()) {
			if (worthFighting(player) && fromRoost(player.position()) <= TERRITORY && this.hasLineOfSight(player)) {
				anger(player);
				return;
			}
		}
	}

	private void anger(LivingEntity target) {
		this.setTarget(target);
		roar(3.0F);
		if (mood == Mood.ROOSTING) takeOff();
	}

	private boolean worthFighting(LivingEntity target) {
		return target.isAlive() && target.level() == this.level() && target.canBeSeenAsEnemy()
			&& this.level().getDifficulty() != Difficulty.PEACEFUL
			&& fromRoost(target.position()) <= LEASH;
	}

	private double fromRoost(Vec3 at) {
		return roost == null ? 0 : at.distanceTo(Vec3.atBottomCenterOf(roost));
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		float before = this.getHealth();
		if (!super.hurtServer(level, source, amount)) return false;
		if (mood == Mood.SPENT) {
			woundsWhileSpent += before - this.getHealth();
			if (woundsWhileSpent > this.getMaxHealth() * SPENT_PATIENCE) takeOff();
		}
		if (source.getEntity() instanceof LivingEntity attacker && attacker != this && this.getTarget() == null && worthFighting(attacker)) anger(attacker);
		if (kind() == DragonKind.CHORUS && this.isAlive() && (mood == Mood.CIRCLING || mood == Mood.SWOOPING)) blink(level);
		return true;
	}

	// ---- In the air

	/** Round her roost with nobody to fight, or round whoever she is fighting, until it is time to attack. */
	private void circle(ServerLevel level) {
		DragonKind kind = kind();
		LivingEntity target = this.getTarget();
		Vec3 centre = target != null ? target.position() : Vec3.atBottomCenterOf(roost);
		angle += kind.cruise / kind.circle;
		Vec3 to = centre.add(Math.cos(angle) * kind.circle, target != null ? 8 : 14, Math.sin(angle) * kind.circle);
		steer(clear(level, leashed(to)), kind.cruise, 0.12);
		faceTravel();
		flap(kind);
		if (target == null) {
			if (moodTicks > 1200) turnTo(Mood.LANDING);
			return;
		}
		if (moodTicks < rest(kind.gap)) return;
		if (attacksMade >= kind.attacks + (isBrooding() ? BROODING_ATTACKS : 0)) turnTo(Mood.LANDING);
		else if (this.hasLineOfSight(target)) {
			boolean breath = kind.breathes() && attacksMade % 2 == (kind == DragonKind.CHORUS ? 0 : 1);
			if (breath && kind == DragonKind.CHORUS) blink(level);
			boolean lava = kind == DragonKind.EMBER && attacksMade % 4 == 3;
			attacksMade++;
			turnTo(lava ? Mood.SPITTING : breath ? Mood.BREATHING : Mood.SWOOPING);
			roar(2.0F);
		} else if (moodTicks > kind.gap * 6) {
			// Under a roof she cannot see through: she tires of waiting too.
			turnTo(Mood.LANDING);
		}
	}

	/** Hangs a moment, growling, then comes straight down at them; a step aside is enough to be missed. */
	private void swoop(ServerLevel level) {
		DragonKind kind = kind();
		LivingEntity target = this.getTarget();
		if (target == null) {
			turnTo(Mood.CIRCLING);
			return;
		}
		Vec3 chest = target.position().add(0, target.getBbHeight() * 0.5 - this.getBbHeight() * 0.5, 0);
		if (moodTicks <= kind.windup) {
			hang();
			face(target.position());
			aim = chest.subtract(this.position()).normalize();
			return;
		}
		aim = turned(aim, chest.subtract(this.position()), 4.0);
		this.setDeltaMovement(this.getDeltaMovement().lerp(aim.scale(kind.swoop), 0.35));
		faceTravel();
		AABB reach = this.getBoundingBox().inflate(0.4);
		for (LivingEntity struck : level.getEntitiesOfClass(LivingEntity.class, reach, this::mayStrike)) {
			strike(level, struck);
			turnTo(Mood.CIRCLING);
			this.setDeltaMovement(aim.x * kind.swoop, 0.5, aim.z * kind.swoop);
			return;
		}
		boolean past = moodTicks > kind.windup + 10 && aim.dot(chest.subtract(this.position())) < 0;
		if (past || this.horizontalCollision || this.onGround() || moodTicks > kind.windup + 60) turnTo(Mood.CIRCLING);
	}

	private boolean mayStrike(LivingEntity entity) {
		return entity == this.getTarget() || entity instanceof ServerPlayer && worthFighting(entity);
	}

	private void strike(ServerLevel level, LivingEntity struck) {
		DragonKind kind = kind();
		this.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
		if (!struck.hurtServer(level, this.damageSources().mobAttack(this), blow(kind.blow))) return;
		level.playSound(null, this, SoundEvents.PHANTOM_BITE, SoundSource.HOSTILE, 1.5F, kind.pitch * 0.7F);
		if (kind != DragonKind.GILDED) return;
		// Her weight behind it, but never into the void: with no ground that way, it only lifts them.
		Vec3 flat = new Vec3(aim.x, 0, aim.z).normalize();
		boolean safe = Footing.along(level, struck.position(), flat, 8);
		struck.setDeltaMovement(safe ? new Vec3(flat.x * 1.1, 0.45, flat.z * 1.1) : new Vec3(0, 0.45, 0));
		syncMotion(struck);
	}

	/** Closes to breathing range, hangs there with her jaw alight, then breathes along where she was looking. */
	private void breathe(ServerLevel level) {
		LivingEntity target = this.getTarget();
		if (target == null) {
			turnTo(Mood.CIRCLING);
			return;
		}
		Vec3 to = target.getBoundingBox().getCenter().subtract(mouth());
		if (breathTicks == 0 && (to.length() > BREATH_RANGE * 0.75 || !this.hasLineOfSight(target))) {
			if (moodTicks > 100) turnTo(Mood.CIRCLING);
			else {
				steer(clear(level, leashed(target.position().add(0, 4, 0))), kind().cruise, 0.2);
				faceTravel();
			}
			return;
		}
		if (breathTicks++ == 0) {
			aim = to.normalize();
			roar(1.5F);
		}
		hang();
		aim = turned(aim, to, breathTicks < BREATH_WINDUP ? 6.0 : 1.5);
		face(this.position().add(aim));
		Vec3 mouth = mouth();
		ParticleOptions breath = switch (kind()) {
			case PALE -> ParticleTypes.SNOWFLAKE;
			case EMBER -> ParticleTypes.FLAME;
			default -> ParticleTypes.WITCH;
		};
		if (breathTicks < BREATH_WINDUP) {
			level.sendParticles(breath, mouth.x, mouth.y, mouth.z, 2, 0.15, 0.15, 0.15, 0.01);
			return;
		}
		if (breathTicks >= BREATH_WINDUP + BREATH_TICKS) {
			turnTo(Mood.CIRCLING);
			return;
		}
		if (breathTicks % 2 == 0) {
			for (double out = 1.5; out <= BREATH_RANGE; out += kind() == DragonKind.EMBER ? 1.25 : 2.5) {
				Vec3 at = mouth.add(aim.scale(out));
				double spread = out * 0.18;
				level.sendParticles(breath, at.x, at.y, at.z, 5, spread, spread, spread, 0.02);
			}
		}
		if (kind() == DragonKind.EMBER && breathTicks % 3 == 0) drench(level, mouth);
		if (breathTicks % 10 == 0) {
			if (kind() == DragonKind.EMBER) level.playSound(null, this, SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 1.5F, kind().pitch);
			else level.playSound(null, this, SoundEvents.ENDER_DRAGON_SHOOT, SoundSource.HOSTILE, 1.0F, kind().pitch);
			for (LivingEntity caught : level.getEntitiesOfClass(LivingEntity.class, new AABB(mouth, mouth).inflate(BREATH_RANGE), this::mayStrike)) {
				if (inBreath(level, mouth, caught)) scorch(level, caught);
			}
		}
	}

	private boolean inBreath(ServerLevel level, Vec3 mouth, LivingEntity caught) {
		Vec3 centre = caught.getBoundingBox().getCenter();
		Vec3 to = centre.subtract(mouth);
		if (to.length() > BREATH_RANGE || to.normalize().dot(aim) < BREATH_WIDTH && to.length() > 1.5) return false;
		return level.clip(new ClipContext(mouth, centre, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
	}

	/** A shield turns the breath as it does a bite: what it stops neither chills, burns nor moves you. */
	private void scorch(ServerLevel level, LivingEntity caught) {
		DamageSource source = this.damageSources().mobAttack(this);
		if (kind() == DragonKind.EMBER) {
			if (caught.hurtServer(level, fire(), blow(2.0F))) caught.igniteForSeconds(4);
		} else if (kind() == DragonKind.PALE) {
			if (!caught.hurtServer(level, source, blow(2.0F))) return;
			// The game's own Freezing, so leather keeps the frost off.
			caught.addEffect(new MobEffectInstance(MobEffects.FREEZING, CHILL_TICKS), this);
			if (caught.canFreeze()) caught.setTicksFrozen(Math.max(caught.getTicksFrozen(), FROST_TICKS));
		} else if (!warped.contains(caught.getUUID()) && caught.hurtServer(level, source, blow(3.0F))) {
			warped.add(caught.getUUID());
			warp(level, caught);
		}
	}

	/** Fire, and hers: a potion against fire is proof against it, and a shield stops it. */
	private DamageSource fire() {
		return this.damageSources().source(DamageTypes.FIREBALL, this);
	}

	private static final class Gob {
		Vec3 at;
		Vec3 motion;
		int age;

		Gob(Vec3 at, Vec3 motion) {
			this.at = at;
			this.motion = motion;
		}
	}

	/** Hangs with lava running from her jaw, then lobs it, a gob at a time, at where they are standing as each leaves her. */
	private void spit(ServerLevel level) {
		LivingEntity target = this.getTarget();
		if (target == null) {
			turnTo(Mood.CIRCLING);
			return;
		}
		if (breathTicks++ == 0) roar(1.5F);
		hang();
		face(target.position());
		Vec3 mouth = mouth();
		level.sendParticles(ParticleTypes.FALLING_LAVA, mouth.x, mouth.y, mouth.z, 3, 0.25, 0.1, 0.25, 0);
		int since = breathTicks - BREATH_WINDUP;
		if (since < 0 || since % GOB_EVERY != 0) return;
		if (since / GOB_EVERY >= GOBS) {
			turnTo(Mood.CIRCLING);
			return;
		}
		Vec3 to = target.position().subtract(mouth);
		gobs.add(new Gob(mouth, to.scale(1.0 / GOB_FLIGHT).add(0, GOB_FALL * (GOB_FLIGHT + 1) / 2, 0)));
		level.playSound(null, this, SoundEvents.GHAST_SHOOT, SoundSource.HOSTILE, 2.0F, 0.6F);
	}

	/** One tick of a gob in the air; true once it is down, or gone into the void. */
	private boolean fly(ServerLevel level, Gob gob) {
		gob.motion = gob.motion.add(0, -GOB_FALL, 0);
		Vec3 next = gob.at.add(gob.motion);
		if (gob.age++ > 160 || !level.hasChunkAt(BlockPos.containing(next))) return true;
		BlockHitResult hit = level.clip(new ClipContext(gob.at, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		boolean struck = hit.getType() != HitResult.Type.MISS;
		gob.at = struck ? hit.getLocation() : next;
		level.sendParticles(ParticleTypes.FLAME, gob.at.x, gob.at.y, gob.at.z, 6, 0.2, 0.2, 0.2, 0.01);
		level.sendParticles(ParticleTypes.LAVA, gob.at.x, gob.at.y, gob.at.z, 2, 0.1, 0.1, 0.1, 0);
		for (LivingEntity caught : level.getEntitiesOfClass(LivingEntity.class, new AABB(gob.at, gob.at).inflate(0.5), this::mayStrike)) {
			if (caught.hurtServer(level, fire(), blow(4.0F))) caught.igniteForSeconds(4);
			// Down at their feet, if there is ground there.
			BlockPos under = Footing.under(level, caught.blockPosition().above(), 4);
			if (under != null) splash(level, new Vec3(caught.getX(), under.getY(), caught.getZ()));
			return true;
		}
		if (!struck) return false;
		if (hit.getDirection() == Direction.UP) {
			splash(level, gob.at);
			return true;
		}
		// Off a wall or a roof's underside: it runs down from there.
		gob.at = gob.at.add(Vec3.atLowerCornerOf(hit.getDirection().getUnitVec3i()).scale(0.05));
		gob.motion = new Vec3(0, Math.min(0, gob.motion.y), 0);
		return false;
	}

	/** Deepest in the middle, and ragged at the edge. */
	private void splash(ServerLevel level, Vec3 at) {
		BlockPos middle = BlockPos.containing(at.x, at.y + 0.1, at.z);
		for (int dx = -SPLASH; dx <= SPLASH; dx++) {
			for (int dz = -SPLASH; dz <= SPLASH; dz++) {
				double out = Math.sqrt(dx * dx + dz * dz);
				if (out > SPLASH || out > 1.5 && this.random.nextBoolean()) continue;
				lavaOnto(level, middle.offset(dx, 0, dz), EmberLava.DEEPEST - (int) Math.round(out));
			}
		}
		level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRECHARGE_USE, SoundSource.HOSTILE, 1.5F, 0.6F);
		level.sendParticles(ParticleTypes.LAVA, at.x, at.y + 0.1, at.z, 12, 0.6, 0.1, 0.6, 0);
	}

	/** Her breath onto whatever ground it reaches, somewhere across the width of it. */
	private void drench(ServerLevel level, Vec3 mouth) {
		List<AABB> shielded = level.getEntitiesOfClass(LivingEntity.class, new AABB(mouth, mouth).inflate(BREATH_RANGE), one -> shieldedFrom(one, mouth))
			.stream().map(one -> one.getBoundingBox().inflate(1, 0.5, 1)).toList();
		for (int i = 0; i < DRIPS; i++) {
			Vec3 way = aim.offsetRandom(this.random, 0.7F).normalize();
			BlockHitResult hit = level.clip(new ClipContext(mouth, mouth.add(way.scale(BREATH_RANGE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
			if (hit.getType() == HitResult.Type.MISS) continue;
			// Nor onto the ground a shield keeps it from: under whoever holds it, and behind them.
			if (shielded.stream().anyMatch(box -> box.contains(hit.getLocation()) || box.clip(mouth, hit.getLocation()).isPresent())) continue;
			// Off a wall it runs down to the foot of it.
			lavaOnto(level, hit.getBlockPos().relative(hit.getDirection()), 1 + this.random.nextInt(EmberLava.DEEPEST));
		}
	}

	/** Behind a shield that is up, and turned to her. */
	private static boolean shieldedFrom(LivingEntity one, Vec3 mouth) {
		return one.isBlocking() && one.getViewVector(1).dot(mouth.subtract(one.getEyePosition())) > 0;
	}

	/** On the ground at or a little under here, so it follows a step down and never hangs in the air. */
	private static void lavaOnto(ServerLevel level, BlockPos at, int layers) {
		BlockPos ground = Footing.under(level, at.above(), 5);
		if (ground != null) EmberLava.lay(level, ground, layers);
	}

	/** A player's own client moves them, and hears of a change to it only if told. */
	private static void syncMotion(LivingEntity moved) {
		moved.needsSync = true;
		if (moved instanceof ServerPlayer player) player.syncVelocity = true;
	}

	private static void warp(ServerLevel level, LivingEntity caught) {
		Vec3 to = Footing.near(caught, WARP_REACH);
		if (to == null) return;
		Vec3 from = caught.position();
		if (caught.isPassenger()) caught.stopRiding();
		if (caught.isFallFlying()) caught.stopFallFlying();
		caught.teleportTo(to.x, to.y, to.z);
		// Standing still: what they were moving at would carry them off the edge they were spared.
		caught.setDeltaMovement(Vec3.ZERO);
		syncMotion(caught);
		caught.resetFallDistance();
		for (Vec3 end : new Vec3[] {from, to}) {
			level.sendParticles(ParticleTypes.PORTAL, end.x, end.y + 1, end.z, 24, 0.3, 0.6, 0.3, 0.3);
			level.playSound(null, end.x, end.y, end.z, SoundEvents.CHORUS_FRUIT_TELEPORT, SoundSource.HOSTILE, 1.0F, 1.0F);
		}
	}

	/** Out of one place in the sky and into another, round whoever she is fighting. */
	private boolean blink(ServerLevel level) {
		if (blinkWait > 0) return false;
		Vec3 centre = this.getTarget() != null ? this.getTarget().position() : Vec3.atBottomCenterOf(roost);
		for (int i = 0; i < 12; i++) {
			double turn = this.random.nextDouble() * Math.PI * 2;
			double out = 6 + this.random.nextDouble() * 4;
			Vec3 to = centre.add(Math.cos(turn) * out, 5 + this.random.nextDouble() * 4, Math.sin(turn) * out);
			AABB there = this.getBoundingBox().move(to.subtract(this.position()));
			if (fromRoost(to) > LEASH || !level.hasChunkAt(BlockPos.containing(to)) || !level.noCollision(this, there)) continue;
			blinkWait = BLINK_EVERY;
			angle = turn;
			for (Vec3 end : new Vec3[] {this.position(), to}) {
				level.sendParticles(ParticleTypes.REVERSE_PORTAL, end.x, end.y + this.getBbHeight() / 2, end.z, 40, 1, 0.7, 1, 0.1);
				level.playSound(null, end.x, end.y, end.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 2.0F, 0.7F);
			}
			this.teleportTo(to.x, to.y, to.z);
			return true;
		}
		return false;
	}

	// ---- On the ground

	/** Over her roost, then straight down onto it. */
	private void land(ServerLevel level) {
		Vec3 home = Vec3.atBottomCenterOf(roost);
		double off = this.position().subtract(home).horizontalDistance();
		if (off > 2.0 && !this.onGround()) {
			steer(home.add(0, Math.min(8, 2 + off * 0.5), 0), kind().cruise, 0.2);
			faceTravel();
		} else {
			Vec3 in = home.subtract(this.position());
			this.setDeltaMovement(in.x * 0.1, -0.3, in.z * 0.1);
		}
		if (this.onGround() || moodTicks > 100 && Footing.under(level, this.blockPosition(), 2) != null) {
			this.setDeltaMovement(Vec3.ZERO);
			boolean tired = this.getTarget() != null || attacksMade > 0;
			turnTo(tired ? Mood.SPENT : Mood.ROOSTING);
			if (tired) this.playSound(SoundEvents.ENDER_DRAGON_HURT, 2.0F, kind().pitch * 0.6F);
		} else if (moodTicks > 300) {
			// Nothing left to land on: she keeps to the air, and comes back round to it.
			attacksMade = 0;
			turnTo(Mood.CIRCLING);
		}
	}

	/** Getting her breath back, and biting whoever stands before her jaws. */
	private void lieSpent(ServerLevel level) {
		if (biteWait > 0) biteWait--;
		LivingEntity target = this.getTarget();
		if (biteWait == 0 && target != null) {
			Vec3 to = target.position().subtract(this.position()).multiply(1, 0, 1);
			boolean before = to.normalize().dot(Vec3.directionFromRotation(0, this.getYRot())) > 0.5;
			if (before && this.getBoundingBox().inflate(1.8).intersects(target.getBoundingBox())) {
				biteWait = BITE_EVERY;
				this.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
				target.hurtServer(level, this.damageSources().mobAttack(this), blow(kind().blow / 2));
			}
		}
		if (moodTicks > rest(kind().spent)) takeOff();
	}

	private void roostAwhile() {
		if (moodTicks > 800) takeOff();
	}

	private void takeOff() {
		attacksMade = 0;
		turnTo(Mood.CIRCLING);
		this.setDeltaMovement(0, 0.6, 0);
		this.playSound(SoundEvents.ENDER_DRAGON_FLAP, 2.0F, kind().pitch);
	}

	// ---- Moving

	@Override
	public void travel(Vec3 input) {
		if (this.level().isClientSide() || grounded()) {
			super.travel(grounded() ? Vec3.ZERO : input);
			return;
		}
		this.setDeltaMovement(tethered(this.getDeltaMovement()));
		this.move(MoverType.SELF, this.getDeltaMovement());
		this.resetFallDistance();
	}

	private void steer(Vec3 to, double speed, double response) {
		Vec3 want = to.subtract(this.position());
		if (want.length() > speed) want = want.normalize().scale(speed);
		this.setDeltaMovement(this.getDeltaMovement().lerp(want, response));
	}

	private void hang() {
		this.setDeltaMovement(this.getDeltaMovement().scale(0.75));
	}

	/** {@code from} turned towards {@code to} by no more than {@code degrees}. */
	private static Vec3 turned(Vec3 from, Vec3 to, double degrees) {
		Vec3 want = to.normalize();
		double apart = Math.toDegrees(Math.acos(Math.clamp(from.dot(want), -1.0, 1.0)));
		if (apart <= degrees) return want;
		Vec3 part = from.lerp(want, degrees / apart);
		return part.lengthSqr() < 1.0E-4 ? want : part.normalize();
	}

	private Vec3 leashed(Vec3 to) {
		Vec3 home = Vec3.atBottomCenterOf(roost);
		Vec3 out = to.subtract(home);
		return out.length() <= LEASH ? to : home.add(out.normalize().scale(LEASH));
	}

	/** Whatever carried her there, a dive included, she goes round the edge of her leash and not over it. */
	private Vec3 tethered(Vec3 motion) {
		if (roost == null) return motion;
		Vec3 out = this.position().subtract(Vec3.atBottomCenterOf(roost));
		if (out.length() < LEASH) return motion;
		Vec3 away = out.normalize();
		return motion.subtract(away.scale(Math.max(0, motion.dot(away))));
	}

	/** Over the ground and what grows on it, not into it. */
	private static Vec3 clear(ServerLevel level, Vec3 to) {
		BlockPos at = BlockPos.containing(to);
		if (!level.hasChunkAt(at)) return to;
		int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ());
		return ground <= level.getMinY() ? to : new Vec3(to.x, Math.max(to.y, ground + 3), to.z);
	}

	/** Pressed against something for a while, she climbs; if that is no way out, she squeezes through, and nothing breaks. */
	private void unwedge(ServerLevel level) {
		if (squeezing) {
			this.setDeltaMovement(this.getDeltaMovement().x, 0.3, this.getDeltaMovement().z);
			if (level.noCollision(this, this.getBoundingBox())) {
				squeezing = false;
				this.noPhysics = false;
			}
			return;
		}
		boolean pressed = (this.horizontalCollision || this.verticalCollision) && mood != Mood.LANDING;
		wedged = pressed ? wedged + 1 : Math.max(0, wedged - 1);
		if (this.horizontalCollision) this.setDeltaMovement(this.getDeltaMovement().add(0, 0.15, 0));
		if (wedged > WEDGED_AFTER) {
			wedged = 0;
			squeezing = true;
			this.noPhysics = true;
		}
	}

	private void faceTravel() {
		Vec3 motion = this.getDeltaMovement();
		if (motion.horizontalDistanceSqr() > 1.0E-3) face(this.position().add(motion));
	}

	private void face(Vec3 at) {
		Vec3 to = at.subtract(this.position());
		if (to.horizontalDistanceSqr() < 1.0E-6) return;
		float yaw = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90F;
		this.setYRot(Mth.approachDegrees(this.getYRot(), yaw, 12F));
		this.setXRot((float) -(Mth.atan2(to.y, to.horizontalDistance()) * Mth.RAD_TO_DEG));
		this.yBodyRot = this.getYRot();
		this.yHeadRot = this.getYRot();
	}

	private Vec3 mouth() {
		return this.position().add(0, this.getBbHeight() * 0.6, 0).add(Vec3.directionFromRotation(0, this.getYRot()).scale(this.getBbWidth() * 0.75));
	}

	// ---- Seen and heard

	/** What the body cannot tell for itself: a wing beat comes of moving, but not lying down, hanging or breathing. */
	private void show() {
		String clip = switch (mood) {
			case ROOSTING -> "perch";
			case SPENT -> "spent";
			case BREATHING, SPITTING -> breathTicks > 0 ? "breath" : "";
			case SWOOPING -> moodTicks <= kind().windup ? "hover" : "";
			default -> "";
		};
		if (clip.equals(shown)) return;
		shown = clip;
		if (clip.isEmpty()) PandoricalApi.animations().stop(this);
		else PandoricalApi.animations().play(this, WildDragons.clip(kind(), clip), true);
	}

	private void showBar(ServerLevel level) {
		bar.setProgress(this.getHealth() / this.getMaxHealth());
		if (this.tickCount % 10 != 0) return;
		if (isBrooding()) {
			bar.setOverlay(BossBarOverlay.NOTCHED_10);
			bar.setName(Component.translatableWithFallback("wild-dragons-justfatlard.brooding", "Brooding %s", this.getDisplayName()));
		}
		if (this.getTarget() == null) {
			bar.removeAllPlayers();
			return;
		}
		for (ServerPlayer player : level.players()) {
			if (fromRoost(player.position()) <= LEASH) bar.addPlayer(player);
			else bar.removePlayer(player);
		}
	}

	/** Said again to anybody new: what plays is forgotten when she passes out of every player's reach, though she is still loaded. */
	@Override
	public void startSeenByPlayer(ServerPlayer player) {
		super.startSeenByPlayer(player);
		shown = "";
	}

	@Override
	public void stopSeenByPlayer(ServerPlayer player) {
		super.stopSeenByPlayer(player);
		bar.removePlayer(player);
	}

	@Override
	public void remove(RemovalReason reason) {
		bar.removeAllPlayers();
		super.remove(reason);
	}

	private void flap(DragonKind kind) {
		if (this.tickCount % (int) (24 / kind.pitch) == 0) this.playSound(SoundEvents.ENDER_DRAGON_FLAP, 1.5F, kind.pitch);
	}

	private void roar(float volume) {
		this.playSound(SoundEvents.ENDER_DRAGON_GROWL, volume, kind().pitch);
	}

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return SoundEvents.ENDER_DRAGON_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.ENDER_DRAGON_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.ENDER_DRAGON_GROWL;
	}

	@Override
	public int getAmbientSoundInterval() {
		return 300;
	}

	@Override
	public float getVoicePitch() {
		return kind().pitch + (this.random.nextFloat() - 0.5F) * 0.2F;
	}

	// ---- What she leaves

	/** Her egg, where it can be picked up: the ground under her, or her roost if she died over the void. */
	@Override
	public void dropFromLootTable(ServerLevel level, DamageSource source, boolean playerKilled, ResourceKey<LootTable> table) {
		Vec3 at = remains(level);
		this.dropFromLootTable(level, source, playerKilled, table, (ItemStack stack) -> {
			ItemEntity left = new ItemEntity(level, at.x, at.y, at.z, stack, 0, 0, 0);
			left.setUnlimitedLifetime();
			left.setGlowingTag(true);
			level.addFreshEntity(left);
		});
	}

	@Override
	protected void dropExperience(ServerLevel level, @Nullable Entity killer) {
		if (this.wasExperienceConsumed() || this.lastHurtByPlayerMemoryTime <= 0 || !level.getGameRules().get(GameRules.MOB_DROPS)) return;
		ExperienceOrb.award(level, remains(level), this.getExperienceReward(level, killer));
	}

	private Vec3 remains(ServerLevel level) {
		BlockPos under = Footing.under(level, this.blockPosition().above(), 48);
		if (under != null && Footing.standable(level, under)) return Vec3.atBottomCenterOf(under);
		BlockPos home = roost == null ? null : Footing.under(level, roost.above(2), 8);
		if (home != null) return Vec3.atBottomCenterOf(home);
		LivingEntity killer = this.getLastHurtByMob();
		return killer != null ? killer.position() : this.position();
	}

	// ---- What the world cannot do to her

	@Override
	public boolean requiresCustomPersistence() {
		return true;
	}

	@Override
	public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	public boolean isInWall() {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean canBeLeashed() {
		return false;
	}

	@Override
	protected boolean canRide(Entity vehicle) {
		return false;
	}

	@Override
	public boolean canUsePortal(boolean ignorePassenger) {
		return false;
	}

	// ---- Saved

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.storeNullable("roost", BlockPos.CODEC, roost);
		output.storeNullable("nest", BlockPos.CODEC, nest);
		output.putBoolean("resting", mood == Mood.ROOSTING);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		roost = input.read("roost", BlockPos.CODEC).orElse(null);
		nest = input.read("nest", BlockPos.CODEC).orElse(null);
		if (nest != null) this.xpReward = XP * 3;
		// A fight is not picked up where it was left, only her rest is.
		turnTo(input.getBooleanOr("resting", false) ? Mood.ROOSTING : Mood.CIRCLING);
	}
}
