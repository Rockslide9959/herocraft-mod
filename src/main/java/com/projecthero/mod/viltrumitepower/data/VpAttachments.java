package com.projecthero.mod.viltrumitepower.data;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

import net.minecraft.network.codec.ByteBufCodecs;

/** v0.18.11 the Viltrumite power's attachment. Saved, kept on death, synced to everyone. */
public final class VpAttachments {
	public static final AttachmentType<VpState> STATE = AttachmentRegistry.create(ProjectHeroMod.id("viltrumite_power_state"),
			b -> b.persistent(VpState.CODEC).copyOnDeath().initializer(VpState::new)
					.syncWith(ByteBufCodecs.fromCodecWithRegistries(VpState.CODEC), AttachmentSyncPredicate.all()));

	private VpAttachments() {
	}

	public static void initialize() {
		// loading the class registers the attachment
	}
}
