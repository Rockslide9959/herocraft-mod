package com.projecthero.mod.diagnostics;

import java.util.Set;

import net.fabricmc.fabric.impl.attachment.AttachmentRegistryImpl;

import net.minecraft.resources.ResourceLocation;

/**
 * v0.18.11: which synced attachments exist when the mod has finished loading. One that only registers later (its class is first touched by a
 * server tick) is unknown to a player who joins a friend before opening a world of their own. {@code PacketRoundTripGameTests} compares.
 */
public final class StartupRegistrations {
	private static Set<ResourceLocation> syncedAttachments = Set.of();

	private StartupRegistrations() {
	}

	/** Last call of the mod's initialiser. */
	public static void record() {
		try {
			syncedAttachments = Set.copyOf(AttachmentRegistryImpl.getSyncableAttachments());
		} catch (LinkageError e) {
			// another Fabric API without this class: only the test needs it
		}
	}

	public static Set<ResourceLocation> syncedAttachments() {
		return syncedAttachments;
	}
}
