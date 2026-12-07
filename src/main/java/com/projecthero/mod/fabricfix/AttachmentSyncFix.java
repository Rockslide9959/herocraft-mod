package com.projecthero.mod.fabricfix;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.impl.attachment.sync.AttachmentChange;
import net.fabricmc.fabric.impl.attachment.sync.s2c.AttachmentSyncPayloadS2C;

/** v0.18.2: checks once at start-up that {@code AttachmentSyncPayloadCopyMixin} took effect, and only logs if it did not. */
public final class AttachmentSyncFix {
	private AttachmentSyncFix() {
	}

	public static void initialize() {
		try {
			if (!payloadOwnsItsList()) {
				ProjectHeroMod.LOGGER.warn("The Fabric attachment sync fix did not apply: players may be disconnected with "
						+ "'fabric:attachment_sync_v1' errors in multiplayer");
			}
		} catch (Exception | LinkageError e) {
			// this Fabric API no longer has the code the fix is for
			ProjectHeroMod.LOGGER.warn("Could not check the Fabric attachment sync fix (Fabric API changed?): {}", e.toString());
		}
	}

	private static boolean payloadOwnsItsList() {
		List<AttachmentChange> list = new ArrayList<>();
		return new AttachmentSyncPayloadS2C(list).attachments() != list;
	}
}
