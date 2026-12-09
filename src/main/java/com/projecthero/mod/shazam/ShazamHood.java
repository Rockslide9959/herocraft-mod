package com.projecthero.mod.shazam;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.hero.data.ExperimentalState;
import com.projecthero.mod.shazam.data.ShazamState;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.2 (user: "Add hood for shazam, make it white with gold accents on the edge, make N toggle the hood"): while transformed
 * (champion or family), N puts the hood up or down ({@link ShazamState#hood}: saved, kept through transforms, death and relogs, seen by
 * every player). Down by default. Drawn by {@code client.shazam.ShazamSuitLayer}.
 */
public final class ShazamHood {
	private ShazamHood() {
	}

	/** N is the hood's: transformed, with no mutation picked on the wheel. Client-safe. */
	public static boolean ownsN(Player player) {
		if (!Shazam.transformed(player)) {
			return false;
		}
		ExperimentalState st = player.getAttachedOrElse(ModAttachments.EXPERIMENTAL_STATE, null);
		return st == null || st.activePower.isEmpty();
	}

	/** The hood is up (and he is transformed). Client-safe. */
	public static boolean up(Player player) {
		ShazamState s = Shazam.peek(player);
		return s != null && s.hood && Shazam.transformed(player);
	}

	/** N: hood up / down. False if he can't. */
	public static boolean toggle(ServerPlayer player) {
		if (!ownsN(player) || !player.isAlive() || player.isSpectator()) {
			return false;
		}
		ShazamState n = Shazam.state(player).copy();
		n.hood = !n.hood;
		Shazam.save(player, n);
		Shazam.sound(player, SoundEvents.ARMOR_EQUIP_LEATHER.value(), 0.6f, n.hood ? 1.0f : 0.8f);
		player.displayClientMessage(Component.translatable(n.hood ? "message.projecthero.shazam.hood_up" : "message.projecthero.shazam.hood_down")
				.withStyle(ChatFormatting.GOLD), true);
		return true;
	}
}
