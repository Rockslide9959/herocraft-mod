package com.projecthero.mod.client;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.hero.KeyClashRules;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.7: keeps the power keys from losing to vanilla mappings on the same key (the Rangers review found C went to vanilla's Save
 * Toolbar Activator in the test client, so no power's C move fired; X only worked by luck of hash order).
 *
 * <p>Two parts:
 * <ol>
 * <li><b>Fan-out</b> ({@code KeyMappingFanOutMixin}): vanilla hands a key press to the one mapping in {@code KeyMapping.MAP}; the mixin
 * also hands it to every Project Hero mapping and both hotbar activators bound to that key. So a power key always fires, whatever
 * hash order, other mods or the player's own rebinding put on the same key.</li>
 * <li><b>First launch</b> ({@link #freeVanillaDefaults}): vanilla's Save/Load Toolbar Activator (C/X) and Social Interactions (P) are
 * unbound once if they still sit on their defaults and a Project Hero key uses that key, so Controls shows no red clash. A marker file
 * means it never happens again: a player who binds them back keeps them, and the fan-out keeps both working.</li>
 * </ol>
 * While a power is held, a hotbar activator on a power key reads as up ({@code MinecraftHotbarKeysMixin}), so C + 1 never saves a
 * creative hotbar underneath a move; with no power held the activators work as in vanilla.
 */
public final class PowerKeyClash {
	private static final String MARKER = "projecthero_keys.properties";
	private static KeyMapping[] targets;

	private PowerKeyClash() {
	}

	public static void initialize() {
		ClientLifecycleEvents.CLIENT_STARTED.register(PowerKeyClash::freeVanillaDefaults);
	}

	/** Every mapping a shared key press must reach: all of Project Hero's, plus vanilla's two hotbar activators. */
	public static KeyMapping[] fanOutTargets() {
		KeyMapping[] t = targets;
		if (t == null) {
			Options o = Minecraft.getInstance().options;
			if (o == null) {
				return ModKeyBindings.ALL;
			}
			List<KeyMapping> list = new ArrayList<>(List.of(ModKeyBindings.ALL));
			list.add(o.keySaveHotbarActivator);
			list.add(o.keyLoadHotbarActivator);
			t = targets = list.toArray(new KeyMapping[0]);
		}
		return t;
	}

	public static boolean boundTo(KeyMapping mapping, InputConstants.Key key) {
		return !mapping.isUnbound() && KeyBindingHelper.getBoundKeyOf(mapping).equals(key);
	}

	/** True when a Project Hero ability key (R G X Z V C, H, N...) is bound to the same key as {@code vanilla}. */
	public static boolean sharesPowerKey(KeyMapping vanilla) {
		if (vanilla.isUnbound()) {
			return false;
		}
		InputConstants.Key key = KeyBindingHelper.getBoundKeyOf(vanilla);
		for (KeyMapping m : ModKeyBindings.ALL) {
			if (boundTo(m, key)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Whether the player has something on the ability keys. Every power's HUD draws its key strip through {@code VanillaHud.Stack.keys}
	 * (Rangers, Hero-Tier powers, mutations, Secondaries...), so a strip drawn in the last half second means a power is held; the
	 * attachment checks cover a hidden HUD (F1).
	 */
	public static boolean powerHeld(Player player) {
		if (net.minecraft.Util.getMillis() - com.projecthero.mod.client.gui.VanillaHud.keyStripShownAt < 500L) {
			return true;
		}
		com.projecthero.mod.hero.data.ExperimentalState state = player.getAttachedOrElse(
				com.projecthero.mod.attachment.ModAttachments.EXPERIMENTAL_STATE, null);
		return state != null && !state.activePower.isEmpty()
				|| com.projecthero.mod.power.ThorPowers.wieldsThorWeapon(player)
				|| com.projecthero.mod.client.gui.VanillaHud.secondaryOwnsHud()
				|| com.projecthero.mod.moonknight.MoonKnight.isTransformed(player);
	}

	/** Once per install: unbind vanilla mappings still on their defaults that share a key with a Project Hero mapping. */
	public static void freeVanillaDefaults(Minecraft mc) {
		Path marker = FabricLoader.getInstance().getConfigDir().resolve(MARKER);
		if (Files.exists(marker)) {
			return;
		}
		List<String> ours = new ArrayList<>();
		for (KeyMapping m : ModKeyBindings.ALL) {
			ours.add(m.saveString());
		}
		Options o = mc.options;
		StringBuilder freed = new StringBuilder();
		for (KeyMapping v : new KeyMapping[] { o.keySaveHotbarActivator, o.keyLoadHotbarActivator, o.keySocialInteractions }) {
			if (KeyClashRules.shouldFree(v.isDefault(), v.saveString(), ours)) {
				if (freed.length() > 0) {
					freed.append(',');
				}
				freed.append(v.getName()).append('=').append(v.saveString());
				v.setKey(InputConstants.UNKNOWN);
			}
		}
		if (freed.length() > 0) {
			KeyMapping.resetMapping();
			o.save();
			ProjectHeroMod.LOGGER.info("Project Hero: unbound vanilla keys that clashed with power keys: {}", freed);
		}
		try {
			Files.writeString(marker, "# Project Hero: vanilla keys on a power key were unbound once (delete this file to check again)\n"
					+ "freed=" + freed + "\n");
		} catch (java.io.IOException e) {
			ProjectHeroMod.LOGGER.warn("Project Hero: could not write {}", marker, e);
		}
	}
}
