package com.projecthero.mod.hero;

import java.util.Collection;

/**
 * v0.18.7 (user: "fix all the known issues so far please" -- the C key clash): the rules for which vanilla key mappings Project Hero
 * unbinds the first time it starts. Minecraft lets only ONE key mapping own a key ({@code KeyMapping.MAP}); when two share one, which
 * fires depends on hash order, so a power's C move could lose to vanilla's Save Toolbar Activator (default C), X to Load Toolbar
 * Activator (default X) and the squad screen (P) to Social Interactions (default P).
 *
 * <p>Kept here (common code, plain key names) so a gametest can check it; the client applies it in
 * {@code client.PowerKeyClash}. Key names are the {@code options.txt} spelling ({@code key.keyboard.c}).
 */
public final class KeyClashRules {
	/** The spelling of an unbound key. */
	public static final String UNBOUND = "key.keyboard.unknown";

	/** Vanilla mappings Project Hero may free once: saveToolbarActivator (C), loadToolbarActivator (X), socialInteractions (P). */
	public static final String[] FREEABLE = { "key.saveToolbarActivator", "key.loadToolbarActivator", "key.socialInteractions" };

	private KeyClashRules() {
	}

	/**
	 * Whether a vanilla mapping is unbound on first launch: only while it still sits on its own default key (a key the player chose is
	 * never touched) and that key is one a Project Hero mapping is bound to right now.
	 */
	public static boolean shouldFree(boolean vanillaOnDefault, String vanillaKey, Collection<String> projectHeroKeys) {
		return vanillaOnDefault && vanillaKey != null && !UNBOUND.equals(vanillaKey) && projectHeroKeys.contains(vanillaKey);
	}
}
