package com.projecthero.mod.arthur.data;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

import net.minecraft.network.codec.ByteBufCodecs;

/** v0.18.2 Arthur Pendragon's attachment, in the power's own package (the Vision / Doctor Fate pattern). */
public final class ArthurAttachments {
	/** The power, mana, the 13 Seals, the running moves, cooldowns. Persistent, kept on death, synced to everyone. */
	public static final AttachmentType<ArthurState> STATE = AttachmentRegistry.create(ProjectHeroMod.id("arthur_state"),
			builder -> builder.persistent(ArthurState.CODEC)
					.copyOnDeath()
					.initializer(ArthurState::new)
					.syncWith(ByteBufCodecs.fromCodecWithRegistries(ArthurState.CODEC), AttachmentSyncPredicate.all()));

	private ArthurAttachments() {
	}

	public static void initialize() {
		// loading the class registers the attachment
	}
}
