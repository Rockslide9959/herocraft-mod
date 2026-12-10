package com.projecthero.mod.gambit.data;

import com.projecthero.mod.ProjectHeroMod;
import com.mojang.serialization.Codec;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

import net.minecraft.network.codec.ByteBufCodecs;

/** v0.18.2 Gambit's attachments. */
public final class GambitAttachments {
	/** The power. Persistent, kept on death, synced to everyone. */
	public static final AttachmentType<GambitState> STATE = AttachmentRegistry.create(ProjectHeroMod.id("gambit_state"),
			builder -> builder.persistent(GambitState.CODEC)
					.copyOnDeath()
					.initializer(GambitState::new)
					.syncWith(ByteBufCodecs.fromCodecWithRegistries(GambitState.CODEC), AttachmentSyncPredicate.all()));

	/** This player has helped beat Master Mold: Royal Flush is open to them for good, whatever happens to the power. */
	public static final AttachmentType<Boolean> ROYAL_FLUSH = AttachmentRegistry.create(ProjectHeroMod.id("gambit_royal_flush"),
			builder -> builder.persistent(Codec.BOOL)
					.copyOnDeath()
					.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.targetOnly()));

	/** Rogue and Gambit side by side. Not saved. */
	public static final AttachmentType<Boolean> DUO = AttachmentRegistry.create(ProjectHeroMod.id("rogue_gambit_duo"),
			builder -> builder.initializer(() -> false).syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.targetOnly()));

	private GambitAttachments() {
	}

	public static void initialize() {
		// loading the class registers the attachments
	}
}
