package justfatlard.wild_dragons;

import net.minecraft.world.BossEvent.BossBarColor;

/**
 * The four kinds of wild dragon.
 *
 * <p>Sizes are a share of the ender dragon's, which they are cut down from, and no two kinds' ranges
 * meet. Health and blows sit between the toughest things that wander (an enderman's 40 health and 7
 * damage, a ravager's 100 and 12) and the ender dragon, whose 200 her crystals keep refilling.
 */
public enum DragonKind {
	EMBER("ember_dragon", "ember_dragon_egg", 0.80, 0.92, 150, 6, 10, 0.50, 0.85, 18, 18, 55, 4, 160, 0.7F, BossBarColor.RED),
	GILDED("gilded_dragon", "gilded_dragon_egg", 0.60, 0.75, 120, 8, 12, 0.45, 0.80, 20, 16, 60, 3, 160, 0.8F, BossBarColor.YELLOW),
	CHORUS("chorus_dragon", "chorus_dragon_egg", 0.42, 0.52, 90, 4, 7, 0.55, 0.90, 14, 13, 45, 4, 140, 1.1F, BossBarColor.PURPLE),
	PALE("pale_dragon", "pale_dragon_egg", 0.25, 0.35, 70, 0, 5, 0.75, 1.15, 10, 11, 30, 5, 120, 1.5F, BossBarColor.WHITE);

	public final String id;
	public final String eggId;
	/** The smallest and largest of the kind, against the ender dragon. */
	public final double smallest;
	public final double largest;
	public final double health;
	public final double armor;
	/** What a swoop does; a bite from the ground does half. */
	public final float blow;
	/** Blocks a tick, circling and swooping. */
	public final double cruise;
	public final double swoop;
	/** Ticks she hangs in the air, growling, before a swoop: the warning. */
	public final int windup;
	public final double circle;
	/** Ticks circling between one attack and the next. */
	public final int gap;
	/** Attacks before she tires and has to land, and the ticks she then lies spent. */
	public final int attacks;
	public final int spent;
	public final float pitch;
	public final BossBarColor bar;

	DragonKind(String id, String eggId, double smallest, double largest, double health, double armor, float blow, double cruise,
			double swoop, int windup, double circle, int gap, int attacks, int spent, float pitch, BossBarColor bar) {
		this.id = id;
		this.eggId = eggId;
		this.smallest = smallest;
		this.largest = largest;
		this.health = health;
		this.armor = armor;
		this.blow = blow;
		this.cruise = cruise;
		this.swoop = swoop;
		this.windup = windup;
		this.circle = circle;
		this.gap = gap;
		this.attacks = attacks;
		this.spent = spent;
		this.pitch = pitch;
		this.bar = bar;
	}

	/** The size her body is modelled at and her hitbox registered at; the scale attribute does the rest. */
	public double middle() {
		return (smallest + largest) / 2;
	}

	public float width() {
		return (float) (5.5 * middle());
	}

	public float height() {
		return (float) (3.0 * middle());
	}

	public boolean breathes() {
		return this != GILDED;
	}
}
