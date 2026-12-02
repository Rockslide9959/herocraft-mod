package com.projecthero.mod.cyborg;

/**
 * v0.16.5: every Cyborg number in one place (static finals, like Nova's / Ghost Rider's). Times are in ticks. The kit
 * follows {@code docs/V0165_POWERS_PROPOSAL.md} section 1 as the user approved it.
 */
public final class CyborgConfig {
	private CyborgConfig() {
	}

	// ---------------------------------------------------------------- the Power Core
	public static final float CORE_MAX = 100f;
	/** v0.16.5 balance pass (user): 2 a second. */
	public static final float CORE_REGEN = 2f;
	/** Next to a block of redstone (within 3 blocks) the core charges at this rate instead. */
	public static final float CORE_REGEN_REDSTONE = 6f;
	public static final int REDSTONE_RANGE = 3;

	// ---------------------------------------------------------------- getting it / the forms
	/** The Mother Box fuses with a player at this much health or less (4 hearts). */
	public static final float FUSE_HEALTH = 8f;
	/** v0.16.5 (user): the first transformation takes 5 s, a pixel at a time, no glow. */
	public static final int CONVERT_TICKS = 100;
	/**
	 * v0.16.5 (user): before the plates, the Mother Box goes off in a blast and leaves him raw flesh (all but part of his
	 * face) for 20 s; then it builds the armour round him ({@link #CONVERT_TICKS}).
	 */
	public static final int FLESH_TICKS = 20 * 20;
	/** The blast: mobs this close take up to this much and are thrown. */
	public static final double BLAST_RADIUS = 6.0;
	public static final float BLAST_DAMAGE = 8f;
	/** v0.16.5 rework: the hologram dissolving (H again / a move) and building over him (H). */
	public static final int PLATES_ON_TICKS = 14;
	public static final int PLATES_OFF_TICKS = 50;
	public static final int TOGGLE_COOLDOWN = 20;

	// ---------------------------------------------------------------- passives (always)
	/** v0.16.5 balance pass (user): diamond-level armour with nothing worn (a full diamond set: 20 armour, 8 toughness). */
	public static final double ARMOR_BONUS = 20.0;
	public static final double TOUGHNESS_BONUS = 8.0;
	/** v0.16.5 balance pass (user): +9 melee. */
	public static final double MELEE_BONUS = 9.0;
	/**
	 * v0.17.7 revamp (user): he never eats -- no hunger drain at all; the food bar is replaced by the Power Core on the HUD.
	 * Self-Repair is passive: out of combat for {@link #REPAIR_CALM_TICKS} he heals {@link #REPAIR_RATE} health a second,
	 * {@link #REPAIR_RATE_HIGH_CORE} with the core at {@link #REPAIR_HIGH_CORE} or more.
	 */
	public static final int REPAIR_CALM_TICKS = 100;
	public static final float REPAIR_RATE = 0.5f;
	public static final float REPAIR_RATE_HIGH_CORE = 1.5f;
	public static final float REPAIR_HIGH_CORE = 75f;

	// ---------------------------------------------------------------- bosses
	public static final float BOSS_HEALTH_THRESHOLD = 300f;
	public static final float BOSS_MAX_FRACTION_PER_HIT = 0.08f;

	// ---------------------------------------------------------------- R: Sonic Cannon / Shift+R: Sonic Burst
	public static final int CANNON_CHARGE_TICKS = 30;
	/** v0.16.5 balance pass (user): 15 damage, 5 Power Core (the charge widens the beam and the knockback). */
	public static final float CANNON_MIN_DAMAGE = 15f;
	public static final float CANNON_MAX_DAMAGE = 15f;
	public static final double CANNON_RANGE = 40.0;
	public static final float CANNON_COST = 5f;
	public static final int CANNON_COOLDOWN = 10;
	/** v0.17.7 revamp: let go of R before this many ticks for the quick blast; held to a full charge it is the charged beam. */
	public static final int CANNON_TAP_TICKS = 6;
	public static final float CANNON_QUICK_DAMAGE = 8f;
	public static final float CANNON_QUICK_COST = 3f;
	/** The charged beam: this much damage, it stays drawn (and in a beam clash) this long. */
	public static final float CANNON_CHARGED_DAMAGE = 20f;
	public static final int CANNON_BEAM_TICKS = 10;
	/** v0.17.7 (user: "less annoying"): the Sonic Cannon / Burst sounds' volume (soft thumps and a low hum, no warden shriek). */
	public static final float CANNON_SOUND_VOLUME = 0.55f;
	/** v0.16.5 balance pass (user): 24 damage, 10 Power Core. */
	public static final float BURST_DAMAGE = 24f;
	public static final double BURST_RANGE = 6.0;
	/** cos of the cone's half-angle (about 50 degrees). */
	public static final double BURST_CONE = 0.64;
	public static final float BURST_COST = 10f;
	public static final int BURST_COOLDOWN = 120;

	// ---------------------------------------------------------------- G: Hydraulic Punch / Shift+G: Arm Saw
	/** v0.16.5 balance pass (user): 24 damage, 5 Power Core. */
	public static final float PUNCH_DAMAGE = 24f;
	public static final float PUNCH_COST = 5f;
	public static final double PUNCH_RANGE = 4.0;
	public static final int PUNCH_COOLDOWN = 120;
	/** Shift+G Arm Saw: a buzzsaw on the forearm for 8 s, +10 melee, every hit breaks a raised shield. */
	public static final int SAW_TICKS = 160;
	public static final double SAW_BONUS = 10.0;
	public static final float SAW_COST = 5f;
	public static final int SAW_COOLDOWN = 300;
	/** v0.17.7 revamp: Shift+G Piston Slam -- both fists into the ground, a shockwave ring. */
	public static final float SLAM_DAMAGE = 18f;
	public static final double SLAM_RADIUS = 5.0;
	public static final float SLAM_COST = 10f;
	public static final int SLAM_COOLDOWN = 160;
	/** The ring's speed, blocks a tick (it reaches {@link #SLAM_RADIUS} in a few ticks). */
	public static final double SLAM_RING_SPEED = 0.8;

	// ---------------------------------------------------------------- X: Jet Dash / Shift+X: Grapple Claw / double-tap jump: Jet Flight
	/** v0.16.5 balance pass (user): a 20-block dash on the jetpack. */
	public static final double DASH_DISTANCE = 20.0;
	public static final double DASH_SPEED = 1.9;
	public static final int DASH_MAX_TICKS = 16;
	public static final int DASH_COOLDOWN = 80;
	/** v0.16.5 balance pass (user): 50 blocks, 2 Power Core, now on Shift+X. */
	public static final double GRAPPLE_RANGE = 50.0;
	public static final float GRAPPLE_COST = 2f;
	public static final int GRAPPLE_COOLDOWN = 100;
	public static final float HOVER_COST_PER_SECOND = 4f;
	/** Jet Flight speeds, blocks a second. v0.17.7 (user): cruise 10, sprint 30, boost 50. */
	public static final double FLIGHT_CRUISE_BPS = 10.0;
	public static final double FLIGHT_SPRINT_BPS = 30.0;
	/** v0.17.7 (user): the Flight Boost -- double-tap Left Ctrl while sprint-flying; on until the sprint flight ends. */
	public static final double FLIGHT_BOOST_BPS = 50.0;
	public static final int BOOST_DOUBLE_TAP_TICKS = 7;
	/** The jetpack building onto his back at take-off (and folding away on landing), a voxel at a time. */
	public static final int JETPACK_BUILD_TICKS = 8;

	// ---------------------------------------------------------------- Z: Missile Barrage / Shift+Z: Scan
	/** v0.16.5 (user: "a move that deals damage"): 8 homing micro-missiles from a shoulder launcher. */
	public static final int MISSILES = 8;
	public static final int MISSILE_INTERVAL = 2;
	public static final float MISSILE_DAMAGE = 5f;
	public static final double MISSILE_BLAST = 2.5;
	public static final double MISSILE_SPEED = 1.3;
	public static final double MISSILE_RANGE = 40.0;
	public static final int MISSILE_LIFE = 60;
	public static final float MISSILE_COST = 10f;
	public static final int MISSILE_COOLDOWN = 160;
	public static final double SCAN_RANGE = 32.0;
	public static final int SCAN_TICKS = 200;
	public static final int SCAN_MAX_ORES = 256;
	public static final int SCAN_COOLDOWN = 300;
	/**
	 * v0.17.7 revamp: Z Arm Laser -- a red cutting laser held from the forearm. v0.17.7 (user: "make arm laser do the same damage as iron
	 * man wrist laser"): it matches the Iron Man Mark VI's Wrist Lasers ({@code ArmourySpec} suit {@link #LASER_MATCHES_SUIT}) -- its
	 * damage ({@link #laserDamage}) every {@link #LASER_HIT_INTERVAL} ticks -- and follows them if those numbers change.
	 */
	public static final String LASER_MATCHES_SUIT = "mark_2";
	public static final int LASER_HIT_INTERVAL = com.projecthero.mod.ironman.ability.era1.ArmourySpec.LASER_PULSE_TICKS;
	/** If the Mk VI table is ever missing: its Wrist Lasers' damage when this was written. */
	public static final float LASER_DAMAGE_FALLBACK = 6f;

	public static float laserDamage() {
		var spec = com.projecthero.mod.ironman.ability.era1.ArmourySpec.of(LASER_MATCHES_SUIT);
		return spec == null ? LASER_DAMAGE_FALLBACK : spec.laserDamage();
	}
	public static final double LASER_RANGE = 24.0;
	public static final float LASER_COST_PER_SECOND = 6f;
	public static final int LASER_MAX_TICKS = 100;
	public static final int LASER_COOLDOWN = 60;
	/** Seconds of burn on what it cuts. */
	public static final int LASER_FIRE_SECONDS = 2;
	public static final int LASER_RGB = 0xFF2A1A;

	// ---------------------------------------------------------------- V: Circuit Link / Shift+V: the Boom Tube menu
	/** v0.16.5 (user: "works with redstone"): aim at a redstone part up to 32 blocks away and work it, or power it. */
	public static final double LINK_RANGE = 32.0;
	public static final float LINK_COST = 2f;
	public static final int LINK_COOLDOWN = 8;
	/** A tap powers the block for this long; holding V keeps it powered. */
	public static final int LINK_PULSE_TICKS = 30;
	/** Holding V keeps the power on for this many Power Core a second. */
	public static final float LINK_HOLD_COST_PER_SECOND = 1f;
	public static final int LINK_MAX_HOLD_TICKS = 1200;
	/** The Boom Tube menu (like the Bifrost): typed coordinates or one of three waypoints, any dimension. */
	public static final double BOOM_SQUAD_RADIUS = 6.0;
	public static final float BOOM_COST = 10f;
	public static final int BOOM_COOLDOWN = 1200;
	/** v0.17.1: how long a Boom Tube stays open to walk through (10 s). */
	public static final int BOOM_OPEN_TICKS = 200;

	// ---------------------------------------------------------------- C: Defense Matrix / Shift+C: Self-Repair
	/** v0.16.5 (user): held on C, it soaks 100 damage from the front; let go and it drops, run it dry and it breaks. */
	public static final float MATRIX_HP = 100f;
	/** The longest it can be held (a safety net; letting go is the normal end). */
	public static final int MATRIX_TICKS = 20 * 60 * 10;
	/** The cooldown after letting go, and after it breaks. */
	public static final int MATRIX_COOLDOWN = 60;
	public static final int MATRIX_BREAK_COOLDOWN = 300;
	/** cos of the half-angle the Matrix covers in front of him (about 70 degrees). */
	public static final double MATRIX_ARC = 0.34;

	// ---------------------------------------------------------------- Shift+C: Full Arsenal (the ultimate)
	/** v0.17.7 revamp: needs a full Power Core; 8 s of every weapon out, +50% damage, missiles at nearby hostiles, then the nova. */
	public static final int ARSENAL_TICKS = 160;
	public static final float ARSENAL_DAMAGE_MULT = 1.5f;
	public static final int ARSENAL_MISSILE_INTERVAL = 10;
	public static final double ARSENAL_MISSILE_RANGE = 24.0;
	public static final double NOVA_RADIUS = 10.0;
	public static final float NOVA_DAMAGE = 30f;
	public static final int ARSENAL_COOLDOWN = 1200;

	// ---------------------------------------------------------------- V: the arm tools / Shift + hold V: the Tool Wheel
	/** Ticks Shift+V is held before the Tool Wheel opens (a shorter Shift+tap steps to the next tool). */
	public static final int TOOL_WHEEL_TICKS = 5;
	/** The forearm re-forming into a tool. */
	public static final int TOOL_FORM_TICKS = 10;
	/** Welding Torch: durability mended a second on the held / worn item, its Power Core a second, ticks to cook one food item. */
	public static final int TORCH_REPAIR_PER_SECOND = 8;
	public static final float TORCH_COST_PER_SECOND = 2f;
	public static final int TORCH_COOK_TICKS = 60;
	/** Medical Arm: health a second on the player you look at (within range) or yourself, and its Power Core a second. */
	public static final float MEDICAL_HEAL_PER_SECOND = 2f;
	public static final float MEDICAL_COST_PER_SECOND = 5f;
	public static final double MEDICAL_RANGE = 8.0;
	/** Arm Saw: chops like this tier of axe; Arm Drill: digs like this tier of pickaxe and shovel. */
	public static final float DRILL_SPEED = 9f;

	// ---------------------------------------------------------------- the crude Mother Box (the craftable origin)
	/** How far the blast throws creatures (it never hurts anyone or breaks a block). */
	public static final double CRUDE_BLAST_RADIUS = 6.0;
	public static final double CRUDE_BLAST_PUSH = 1.8;
	/** About 10 s after the blast the box shoots its tendrils out to him. */
	public static final int CRUDE_PULL_DELAY = 200;
	/** Dragging itself across the ground to him, blocks a tick. */
	public static final double CRUDE_DRAG_SPEED = 0.32;
	/** Farther than this and the box hops closer before it reaches out. */
	public static final double CRUDE_TENDRIL_REACH = 24.0;
	/** Building the body onto him: legs, arms, chest, head. */
	public static final int CRUDE_BUILD_TICKS = 200;
	/** The four build stages end at these fractions of {@link #CRUDE_BUILD_TICKS}. */
	public static final float BUILD_LEGS_END = 0.32f, BUILD_ARMS_END = 0.56f, BUILD_CHEST_END = 0.80f;
	/** Safety net: however it went, the power is granted this long after the blast. */
	public static final int CRUDE_MAX_TICKS = 20 * 90;
	/** While maimed: the crawl is this much slower. */
	public static final double MAIMED_SLOW = -0.55;
}
