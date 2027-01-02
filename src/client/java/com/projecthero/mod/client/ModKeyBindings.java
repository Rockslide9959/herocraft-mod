package com.projecthero.mod.client;

import com.mojang.blaze3d.platform.InputConstants;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;

import net.minecraft.client.KeyMapping;

import org.lwjgl.glfw.GLFW;

/**
 * The six <em>universal</em> HeroPack ability keybindings, plus the power-selection key.
 *
 * <p>There is deliberately exactly one logical set of six ability inputs -- R, G, Z, X, C, V
 * (named Ability 1 to Ability 6 in the controls screen since v0.11.15) -- shown in
 * Options &gt; Controls under the category "Heropack Abilties".
 * What each slot actually <em>does</em> is contextual and resolved server-side by
 * {@link com.projecthero.mod.hero.AbilityRouter}: when the player currently has Thor's control context
 * (worthy + Mjolnir), the slots route to Thor's existing ability handlers with no behaviour change;
 * otherwise they route to the player's active experimental power. This is why there are six mappings
 * here and not 162.
 *
 * <p>Flight (for Thor) still has no mapping of its own: it is a double-tap of the vanilla jump key
 * while holding Mjolnir -- see {@link ProjectHeroModClient}. Experimental Flight is a slot ability like
 * any other.
 *
 * <p>The old Thor-specific bindings (Lightning Strike, Call Mjolnir, ...) are gone from this class;
 * their behaviour is unchanged and now reached through the slot router. Mjolnir's tooltip reads the
 * new slot keys via {@link com.projecthero.mod.item.MjolnirTooltip}.
 */
public final class ModKeyBindings {
	/** Exact display string required by the spec (note the intentional spelling). */
	private static final String CATEGORY = "key.category.projecthero.abilities";

	public static final KeyMapping ABILITY_1 = new KeyMapping(
			"key.projecthero.ability_1", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, CATEGORY);
	public static final KeyMapping ABILITY_2 = new KeyMapping(
			"key.projecthero.ability_2", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, CATEGORY);
	public static final KeyMapping ABILITY_3 = new KeyMapping(
			"key.projecthero.ability_3", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_X, CATEGORY);
	public static final KeyMapping ABILITY_4 = new KeyMapping(
			"key.projecthero.ability_4", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Z, CATEGORY);
	public static final KeyMapping ABILITY_5 = new KeyMapping(
			"key.projecthero.ability_5", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, CATEGORY);
	public static final KeyMapping ABILITY_6 = new KeyMapping(
			"key.projecthero.ability_6", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_C, CATEGORY);

	/** All six, indexed 0..5 == slot 1..6. */
	public static final KeyMapping[] ABILITY_SLOTS = {
			ABILITY_1, ABILITY_2, ABILITY_3, ABILITY_4, ABILITY_5, ABILITY_6
	};

	/**
	 * Opens the HeroPack power-selection wheel (switch which owned experimental power occupies the six
	 * slots). Deliberately NOT one of R/G/X/Z/V/C. {@code H} is free once slot 3 (Movement) moved to
	 * {@code X}, and has no vanilla collision in 1.21.1.
	 */
	public static final KeyMapping POWER_SELECT = new KeyMapping(
			"key.projecthero.power_select", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, CATEGORY);

	/**
	 * Opens the read-only "Your Power" info screen for the active experimental power (its description
	 * and every ability/passive, as in the HeroPack Guide). Default {@code I}; free of vanilla
	 * collisions in 1.21.1 (the inventory is {@code E}).
	 */
	public static final KeyMapping POWER_INFO = new KeyMapping(
			"key.projecthero.power_info", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_I, CATEGORY);

	/**
	 * Max Steel: Go Turbo / power down. A dedicated toggle so the suit does not depend on holding an
	 * ability key. Default {@code N} -- free of vanilla collisions in 1.21.1. Only does anything for a
	 * player who has bonded with Steel.
	 */
	public static final KeyMapping MAX_STEEL_TRANSFORM = new KeyMapping(
			"key.projecthero.max_steel_transform", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_N, CATEGORY);

	/**
	 * Opens the squad screen: who is on your team, how hurt they are, and where they are. Default
	 * {@code P}. Vanilla's Social Interactions also defaults to P; v0.18.7 unbinds that one on first launch
	 * ({@link PowerKeyClash}).
	 */
	public static final KeyMapping SQUAD_MENU = new KeyMapping(
			"key.projecthero.squad_menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_P, CATEGORY);

	/**
	 * v0.16.2: opens the Flight Mode menu -- Regular or Physics flight, and the Physics options. Default {@code ,} (comma)
	 * -- unbound in vanilla 1.21.1 and nothing else in the mod uses it.
	 */
	public static final KeyMapping FLIGHT_MODE = new KeyMapping(
			"key.projecthero.flight_mode", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_COMMA, CATEGORY);

	/**
	 * v0.17.5: opens the backpack on your back (the best one carried) without holding it. Default {@code B} -- unbound in vanilla
	 * 1.21.1 (the narrator is Ctrl+B, a separate hard-coded chord) and nothing else in the mod binds it. Listed under vanilla's
	 * Inventory category, next to the inventory key.
	 */
	public static final KeyMapping OPEN_BACKPACK = new KeyMapping(
			"key.projecthero.open_backpack", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, "key.categories.inventory");

	/** v0.18.12 (user): steps through whom the Iron Man suits go for ({@code IronManTargetFilter}). Not bound to anything until the player does. */
	public static final KeyMapping NEXT_TARGETING = new KeyMapping(
			"key.projecthero.next_targeting", InputConstants.Type.KEYSYM, InputConstants.UNKNOWN.getValue(), CATEGORY);

	/** v0.18.7: every Project Hero mapping, for the shared-key fan-out ({@link PowerKeyClash}). */
	public static final KeyMapping[] ALL = {
			ABILITY_1, ABILITY_2, ABILITY_3, ABILITY_4, ABILITY_5, ABILITY_6,
			POWER_SELECT, POWER_INFO, MAX_STEEL_TRANSFORM, SQUAD_MENU, FLIGHT_MODE, OPEN_BACKPACK, NEXT_TARGETING
	};

	private ModKeyBindings() {
	}

	public static void initialize() {
		PowerKeyClash.initialize();
		for (KeyMapping slot : ABILITY_SLOTS) {
			KeyBindingHelper.registerKeyBinding(slot);
		}
		KeyBindingHelper.registerKeyBinding(POWER_SELECT);
		KeyBindingHelper.registerKeyBinding(POWER_INFO);
		KeyBindingHelper.registerKeyBinding(MAX_STEEL_TRANSFORM);
		KeyBindingHelper.registerKeyBinding(SQUAD_MENU);
		KeyBindingHelper.registerKeyBinding(FLIGHT_MODE);
		KeyBindingHelper.registerKeyBinding(OPEN_BACKPACK);
		KeyBindingHelper.registerKeyBinding(NEXT_TARGETING);
	}
}
