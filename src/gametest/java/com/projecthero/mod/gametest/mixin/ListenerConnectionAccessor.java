package com.projecthero.mod.gametest.mixin;

import net.minecraft.network.Connection;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** v0.18.2: for {@link MockPlayerDrainMixin}. */
@Mixin(ServerCommonPacketListenerImpl.class)
public interface ListenerConnectionAccessor {
	@Accessor("connection")
	Connection projecthero$connection();
}
