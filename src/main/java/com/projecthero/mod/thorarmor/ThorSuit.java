package com.projecthero.mod.thorarmor;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.hammer.ThorWeaponSelection;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.3 (user: "for the N menu in thor have him able to pick from 3 suits, the current suit and then these 2"): the look of the
 * H-summoned Thor's Armour. Purely cosmetic -- the same three items, stats and abilities whichever is picked; only the texture the
 * shared GeckoLib armour renderer draws ({@link ThorArmorItem#armorSetId()}, resolved per wearer), the 3D cape's cloth
 * ({@code client/thor/ThorCapeLayer}) and, for Infinity War, the glowing eyes ({@code client/thor/ThorSuitEyesLayer}) change.
 *
 * <p>Saved per player in {@link ModAttachments#THOR_SUIT} (persistent, kept through death) and synced to every player, so everyone
 * sees each Thor's choice. Picked on Thor's N screen (the Suit section beside the weapon toggles), which sends a
 * {@code ThorSuitPayload}; {@link #handleRequest} re-validates it. No static state.
 *
 * <p>The two new looks come from PlanetMinecraft skins with Thor himself and the painted cape taken off
 * ({@code scratchpad/v0183/thor_suits/make_thor_suits.js}):
 * <ul>
 *   <li>Infinity War: https://www.planetminecraft.com/skin/thor-infinity-war-glowing-eyes/</li>
 *   <li>Thor (2012): https://www.planetminecraft.com/skin/thor-2012/</li>
 * </ul>
 */
public enum ThorSuit {
	/** The v0.17.7 suit (the "Thor | Avengers" skin): unchanged. */
	CLASSIC("thor", "textures/entity/thor_cape.png", false),
	INFINITY_WAR("thor_infinity_war", "textures/entity/thor_infinity_war_cape.png", true),
	THOR_2012("thor_2012", "textures/entity/thor_2012_cape.png", false);

	private final String setId;
	private final String capeTexture;
	private final boolean glowingEyes;

	ThorSuit(String setId, String capeTexture, boolean glowingEyes) {
		this.setId = setId;
		this.capeTexture = capeTexture;
		this.glowingEyes = glowingEyes;
	}

	/** The armour-set id the suit is registered under ({@code SuperheroArmorVisuals}); its texture is {@code textures/armor/<id>.png}. */
	public String setId() {
		return setId;
	}

	/** The 3D cape's texture (FlowingCapeLayer layout), in the reds of the cape painted on the original skin. */
	public String capeTexture() {
		return capeTexture;
	}

	/** Whether the suit gives the wearer Thor's glowing (charged) eyes. */
	public boolean glowingEyes() {
		return glowingEyes;
	}

	/** Lower-case id used in translation keys: {@code screen.projecthero.thor_weapons.suit.<id>}. */
	public String id() {
		return name().toLowerCase(java.util.Locale.ROOT);
	}

	public Component displayName() {
		return Component.translatable("screen.projecthero.thor_weapons.suit." + id());
	}

	public static ThorSuit byOrdinal(int ordinal) {
		ThorSuit[] all = values();
		return ordinal >= 0 && ordinal < all.length ? all[ordinal] : CLASSIC;
	}

	/** The player's chosen look (either side: the attachment is synced to everyone). */
	public static ThorSuit of(Player player) {
		return byOrdinal(player.getAttachedOrElse(ModAttachments.THOR_SUIT, 0));
	}

	/** Sets the look (server side). Classic clears the attachment, so players who never pick one store nothing. */
	public static void set(ServerPlayer player, ThorSuit suit) {
		if (suit == CLASSIC) {
			player.removeAttached(ModAttachments.THOR_SUIT);
		} else {
			player.setAttached(ModAttachments.THOR_SUIT, suit.ordinal());
		}
	}

	/** Server handler for the N screen's suit buttons: same gate as the weapon toggles; a refused request changes nothing. */
	public static void handleRequest(ServerPlayer player, int ordinal) {
		if (ordinal < 0 || ordinal >= values().length || !ThorWeaponSelection.ownsSelector(player)) {
			return;
		}
		ThorSuit suit = values()[ordinal];
		if (suit == of(player)) {
			return;
		}
		set(player, suit);
		player.displayClientMessage(Component.translatable("message.projecthero.thor.suit_select", suit.displayName())
				.withStyle(ChatFormatting.GOLD), true);
	}
}
