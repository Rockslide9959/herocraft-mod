package com.projecthero.mod.shangchi.data;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.shangchi.rings.RingsState;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

import net.minecraft.network.codec.ByteBufCodecs;

/** v0.18.11 Shang-Chi's attachments, in the power's own package (the Arthur pattern). */
public final class ShangAttachments {
	/** The power, where the rings are kept, cooldowns, the running move and its clip. Saved, kept on death, synced to everyone. */
	public static final AttachmentType<ShangState> STATE = AttachmentRegistry.create(ProjectHeroMod.id("shang_chi_state"),
			b -> b.persistent(ShangState.CODEC).copyOnDeath().initializer(ShangState::new)
					.syncWith(ByteBufCodecs.fromCodecWithRegistries(ShangState.CODEC), AttachmentSyncPredicate.all()));
	/** The Ten Rings. Never saved: after a log-out or a death they are where {@link ShangState} says he keeps them. */
	public static final AttachmentType<RingsState> RINGS = AttachmentRegistry.create(ProjectHeroMod.id("shang_chi_rings"),
			b -> b.initializer(RingsState::new).syncWith(RingsState.CODEC, AttachmentSyncPredicate.all()));

	/** How many of the martial artist's lessons they have passed (0..3). Saved, kept on death. */
	public static final AttachmentType<Integer> LESSONS = AttachmentRegistry.create(ProjectHeroMod.id("shang_chi_lessons"),
			b -> b.persistent(com.mojang.serialization.Codec.INT).copyOnDeath());

	/** On a world: the heaps of rings that lie there. Never saved ({@code RingHeaps}). */
	public static final AttachmentType<java.util.List<com.projecthero.mod.shangchi.rings.RingHeaps.Heap>> HEAPS = AttachmentRegistry.create(ProjectHeroMod.id("shang_chi_heaps"),
			b -> b.syncWith(com.projecthero.mod.shangchi.rings.RingHeaps.CODEC, AttachmentSyncPredicate.all()));

	private ShangAttachments() {
	}

	public static void initialize() {
		// loading the class registers the attachments
	}
}
