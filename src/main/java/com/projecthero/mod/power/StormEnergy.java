package com.projecthero.mod.power;

import com.projecthero.mod.attachment.ModAttachments;

import net.minecraft.world.entity.player.Player;

/**
 * The "Storm Energy" resource bar from THOR_DESIGN.md section 4. Flight drains it, Lightning
 * Strike costs a chunk of it, and it slowly regenerates (faster in rain/thunder).
 */
public final class StormEnergy {
	/** v0.6.22: bumped 100 -> 250 so Thor can sustain flight/laser and still fuel the ultimate.
	 * v0.13.4: bumped again, 250 -> 300, to give Hammer Volley/Thunderclap's higher numbers room too. */
	public static final float MAX = 300.0f;

	public static final float FLIGHT_DRAIN_PER_SECOND = 1.0f;
	public static final float LIGHTNING_COST = 18.0f;
	/** Continuous drain while Lightning Laser is firing -- faster than flight since it's a strong sustained effect. */
	public static final float LASER_DRAIN_PER_SECOND = 6.0f;
	/** v0.13.4: lowered 150 -> 100 so the ultimate is reachable more often now that it hits much harder. */
	public static final float GOD_OF_THUNDER_MIN = 100.0f;
	public static final float GOD_OF_THUNDER_COST = 100.0f;
	/** Thunderclap's Storm Energy cost. */
	public static final float THUNDERCLAP_COST = 10.0f;

	public static final float REGEN_PER_SECOND = 4.0f;
	public static final float REGEN_PER_SECOND_RAIN = 6.0f;
	public static final float REGEN_PER_SECOND_THUNDER = 8.0f;
	/** Regen while a Storm Call is active -- faster than even the passive thunderstorm bonus. */
	public static final float REGEN_PER_SECOND_STORM_CALL = 10.0f;
	/** v0.16.7 (user): wearing Thor's Armour, regeneration is faster. v0.18.7 (user, S tier): the armour is cosmetic, and the full
	 *  set (all three pieces) refills Storm Energy 30% faster (was any piece, 50%). */
	public static final float ARMOUR_REGEN_MULTIPLIER = com.projecthero.mod.combat.HeroNaturalArmour.SUIT_REGEN_MULTIPLIER;

	private StormEnergy() {
	}

	public static float get(Player player) {
		return player.getAttachedOrElse(ModAttachments.STORM_ENERGY, MAX);
	}

	public static void set(Player player, float value) {
		player.setAttached(ModAttachments.STORM_ENERGY, Math.max(0.0f, Math.min(MAX, value)));
	}

	public static boolean has(Player player, float amount) {
		return get(player) >= amount;
	}

	public static void spend(Player player, float amount) {
		set(player, get(player) - amount);
	}

	public static void add(Player player, float amount) {
		set(player, get(player) + amount);
	}
}
