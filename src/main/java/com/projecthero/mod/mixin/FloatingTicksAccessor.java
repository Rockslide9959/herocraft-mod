package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.server.network.ServerGamePacketListenerImpl;

/** v0.18.11: a pilot held up in the air by the Hulkbuster's pod is not a flying cheater (vanilla kicks after four seconds). */
@Mixin(ServerGamePacketListenerImpl.class)
public interface FloatingTicksAccessor {
	@Accessor("aboveGroundTickCount")
	void projecthero$setFloatingTicks(int ticks);
}
