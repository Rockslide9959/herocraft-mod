package com.projecthero.mod.incursion.hold;

import net.minecraft.server.level.ServerPlayer;

/** TEMP-HARNESS (not shipped): no waiting for the rest. */
public final class HoldTest {
	public static void fresh(ServerPlayer p) {
		var id = com.projecthero.mod.ProjectHeroMod.id("incursion_hold_rest");
		p.removeAttached(net.fabricmc.fabric.impl.attachment.AttachmentRegistryImpl.get(id));
	}
}
