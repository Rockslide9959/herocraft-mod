package com.projecthero.mod.space.mars.api;

import com.mojang.serialization.Codec;
import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.entity.player.Player;

/** v0.18.2 Mars: who has won the Trials of Ares. Kept for good, through deaths. Readable on both sides (a client sees its own player's). */
public final class MarsFreedom {
	/** How many times the player has beaten the Trials (0 or absent: never). */
	public static final AttachmentType<Integer> WINS = AttachmentRegistry.create(ProjectHeroMod.id("mars_trials_wins"),
			b -> b.persistent(Codec.INT).copyOnDeath().syncWith(ByteBufCodecs.VAR_INT.cast(), AttachmentSyncPredicate.targetOnly()));

	private MarsFreedom() {
	}

	public static void initialize() {
		// class-loads the attachment
	}

	/** True once the player has won the Trials: never kidnapped again, and the cities trade with them. */
	public static boolean isFree(Player player) {
		return wins(player) > 0;
	}

	public static int wins(Player player) {
		Integer n = player.getAttached(WINS);
		return n == null ? 0 : n;
	}
}
