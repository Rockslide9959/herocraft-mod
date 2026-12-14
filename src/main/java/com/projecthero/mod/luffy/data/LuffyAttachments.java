package com.projecthero.mod.luffy.data;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

import net.minecraft.network.codec.ByteBufCodecs;

/** v0.18.7 Luffy's attachment, in the power's own package (the Arthur pattern). */
public final class LuffyAttachments {
	/** The power, the Gear, stamina, Haki, the unlocks, cooldowns. Persistent, kept on death, synced to everyone. */
	public static final AttachmentType<LuffyState> STATE = AttachmentRegistry.create(ProjectHeroMod.id("luffy_state"),
			builder -> builder.persistent(LuffyState.CODEC)
					.copyOnDeath()
					.initializer(LuffyState::new)
					.syncWith(ByteBufCodecs.fromCodecWithRegistries(LuffyState.CODEC), AttachmentSyncPredicate.all()));

	private LuffyAttachments() {
	}

	public static void initialize() {
		// loading the class registers the attachment
	}
}
