package com.projecthero.mod.asta.data;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

import net.minecraft.network.codec.ByteBufCodecs;

/** v0.18.7 Asta's attachments, in the power's own package (the Arthur / Vision pattern). */
public final class AstaAttachments {
	/** The power, the form, the sword, stamina, training, cooldowns. Persistent, kept on death, synced to everyone. */
	public static final AttachmentType<AstaState> STATE = AttachmentRegistry.create(ProjectHeroMod.id("asta_state"),
			builder -> builder.persistent(AstaState.CODEC)
					.copyOnDeath()
					.initializer(AstaState::new)
					.syncWith(ByteBufCodecs.fromCodecWithRegistries(AstaState.CODEC), AttachmentSyncPredicate.all()));

	/**
	 * Where he stood before the Inner Devil fight: "dimension|x|y|z" (empty = not in the fight). Saved on him so a crash or relog in his
	 * heart still sends him home. Server only.
	 */
	public static final AttachmentType<String> HEART_RETURN = AttachmentRegistry.create(ProjectHeroMod.id("asta_heart_return"),
			builder -> builder.persistent(com.mojang.serialization.Codec.STRING).copyOnDeath().initializer(() -> ""));

	private AstaAttachments() {
	}

	public static void initialize() {
		// loading the class registers the attachments
	}
}
