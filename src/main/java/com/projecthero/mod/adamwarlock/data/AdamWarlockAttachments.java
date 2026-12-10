package com.projecthero.mod.adamwarlock.data;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

import net.minecraft.network.codec.ByteBufCodecs;

/** v0.18.2 Adam Warlock's attachment, kept in the power's own package (Vision's pattern) so parallel builds don't all edit ModAttachments. */
public final class AdamWarlockAttachments {
	/** The power, both bars, flight, the beam, the cocoon, the portals, timers. Persistent, kept on death, synced to everyone. */
	public static final AttachmentType<AdamWarlockState> STATE = AttachmentRegistry.create(ProjectHeroMod.id("adam_warlock_state"),
			builder -> builder.persistent(AdamWarlockState.CODEC)
					.copyOnDeath()
					.initializer(AdamWarlockState::new)
					.syncWith(ByteBufCodecs.fromCodecWithRegistries(AdamWarlockState.CODEC), AttachmentSyncPredicate.all()));

	private AdamWarlockAttachments() {
	}

	public static void initialize() {
		// loading the class registers the attachment
	}
}
