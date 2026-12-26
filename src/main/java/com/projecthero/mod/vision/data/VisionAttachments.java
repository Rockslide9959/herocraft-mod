package com.projecthero.mod.vision.data;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

import net.minecraft.network.codec.ByteBufCodecs;

/**
 * v0.17.3 Vision's attachment, kept in the power's own package (registered when {@code VisionMod.initialize} touches this class) so
 * the parallel builds don't all edit {@code ModAttachments} (Doctor Fate's {@code FateAttachments} pattern).
 */
public final class VisionAttachments {
	/** The power, the Mind Stone bar, flight, the beams, the toggles, timers. Persistent, kept on death, synced to everyone. */
	public static final AttachmentType<VisionState> STATE = AttachmentRegistry.create(ProjectHeroMod.id("vision_state"),
			builder -> builder.persistent(VisionState.CODEC)
					.copyOnDeath()
					.initializer(VisionState::new)
					.syncWith(ByteBufCodecs.fromCodecWithRegistries(VisionState.CODEC), AttachmentSyncPredicate.all()));

	/** v0.18.11, on a mob: who controls its mind. Never saved, so an unload or a restart frees it. */
	public static final AttachmentType<java.util.UUID> CONTROLLER = AttachmentRegistry.create(ProjectHeroMod.id("vision_controller"),
			builder -> builder.syncWith(net.minecraft.core.UUIDUtil.STREAM_CODEC, AttachmentSyncPredicate.all()));
	/** v0.18.11, on anyone under a Phase Veil: when it ends. Never saved. */
	public static final AttachmentType<Long> VEIL_UNTIL = AttachmentRegistry.create(ProjectHeroMod.id("vision_veil_until"),
			builder -> builder.syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.all()));
	/** v0.18.11, on an entombed creature: the height it stood at. Saved, so it is put back on top after an unload or a restart. */
	public static final AttachmentType<Double> ENTOMBED_Y = AttachmentRegistry.create(ProjectHeroMod.id("vision_entombed_y"),
			builder -> builder.persistent(com.mojang.serialization.Codec.DOUBLE));

	private VisionAttachments() {
	}

	public static void initialize() {
		// loading the class registers the attachment
	}
}
