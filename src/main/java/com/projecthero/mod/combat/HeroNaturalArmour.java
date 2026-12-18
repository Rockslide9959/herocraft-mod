package com.projecthero.mod.combat;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

import com.projecthero.mod.hero.power.PowerToggles;

/**
 * v0.18.7 (user: "S tier powers like Thor and superman should have 80% damage shrug and diamond level armour naturally and their
 * Armours are purely cosmetic besides the energy regen buff"): one shared "natural diamond armour" for any power.
 *
 * <p>A power registers a key and a predicate ({@link #register}). Every server tick, a player for whom any registered predicate is
 * true gets ONE pair of transient modifiers ({@link #ARMOUR_ID} +{@link #ARMOUR} armour, {@link #TOUGHNESS_ID} +{@link #TOUGHNESS}
 * toughness: a full diamond set); when none is true they come off. Two powers never stack: it is one modifier id. The list holds
 * functions, not players, so nothing here needs clearing between worlds.
 */
public final class HeroNaturalArmour {
	/** A full diamond set: 20 armour points. */
	public static final double ARMOUR = 20.0;
	/** A full diamond set: 8 armour toughness. */
	public static final double TOUGHNESS = 8.0;
	/** v0.18.7 (user: "their Armours are purely cosmetic besides the energy regen buff"): an S-tier power's own suit gives 0 armour
	 *  and refills that power's own meter this much faster (Thor's Storm Energy, the Kryptonian's Solar Energy, Sentry's Sun). */
	public static final float SUIT_REGEN_MULTIPLIER = 1.3f;
	public static final ResourceLocation ARMOUR_ID = PowerToggles.id("hero_natural_armour");
	public static final ResourceLocation TOUGHNESS_ID = PowerToggles.id("hero_natural_toughness");

	public record Rule(String power, Predicate<Player> active) {
	}

	private static final List<Rule> RULES = new CopyOnWriteArrayList<>();

	private HeroNaturalArmour() {
	}

	/** Registers {@code power}'s natural diamond armour, worn while {@code active} is true. Call once, at init (re-registering replaces). */
	public static void register(String power, Predicate<Player> active) {
		RULES.removeIf(r -> r.power().equals(power));
		RULES.add(new Rule(power, active));
	}

	/** The key of the first rule giving {@code player} natural armour right now, or null. */
	public static String rule(Player player) {
		for (Rule r : RULES) {
			try {
				if (r.active().test(player)) {
					return r.power();
				}
			} catch (RuntimeException ignored) {
				// a power's state not loaded yet: treat as off
			}
		}
		return null;
	}

	public static boolean has(Player player) {
		return rule(player) != null;
	}

	/** Puts the modifiers on or takes them off to match the rules now. Called every tick; cheap when nothing changes. */
	public static void reconcile(ServerPlayer player) {
		if (has(player)) {
			PowerToggles.modifier(player, Attributes.ARMOR, ARMOUR_ID, ARMOUR, AttributeModifier.Operation.ADD_VALUE);
			PowerToggles.modifier(player, Attributes.ARMOR_TOUGHNESS, TOUGHNESS_ID, TOUGHNESS, AttributeModifier.Operation.ADD_VALUE);
		} else {
			PowerToggles.clearModifier(player, Attributes.ARMOR, ARMOUR_ID);
			PowerToggles.clearModifier(player, Attributes.ARMOR_TOUGHNESS, TOUGHNESS_ID);
		}
	}

	public static void initialize() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer p : server.getPlayerList().getPlayers()) {
				reconcile(p);
			}
		});
	}
}
