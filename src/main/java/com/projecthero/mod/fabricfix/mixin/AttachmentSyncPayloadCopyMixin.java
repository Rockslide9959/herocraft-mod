package com.projecthero.mod.fabricfix.mixin;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * v0.18.2: every Fabric attachment sync packet owns an immutable copy of its list (the "Failed to encode packet ...
 * fabric:attachment_sync_v1" kick).
 *
 * <p>Fabric's {@code AttachmentChange.partitionAndSendPackets} sends a full batch, then clears and refills the SAME
 * ArrayList, while Netty is still encoding that packet on its own thread. The joining player is kicked
 * (ConcurrentModificationException) or silently gets the wrong batch. A batch is full at about 62 attachments, which this
 * mod's power states reach. Still there in Fabric API 0.116.19.
 *
 * <p>Targets Fabric internals, so it sits in its own optional mixin config and is allowed to miss: a changed Fabric API must
 * not stop the game. {@link com.projecthero.mod.fabricfix.AttachmentSyncFix} logs if it did not apply. Nothing here
 * is a Minecraft name, so there is nothing to remap.
 */
@Pseudo
@Mixin(targets = "net.fabricmc.fabric.impl.attachment.sync.s2c.AttachmentSyncPayloadS2C", remap = false)
public abstract class AttachmentSyncPayloadCopyMixin {
	@ModifyVariable(method = "<init>(Ljava/util/List;)V", at = @At("HEAD"), argsOnly = true, require = 0, remap = false)
	private static List<?> projecthero$ownCopy(List<?> attachments) {
		return List.copyOf(attachments);
	}
}
