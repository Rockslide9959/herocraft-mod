package com.projecthero.mod.gametest.mixin;

import io.netty.channel.Channel;

import net.minecraft.network.Connection;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** v0.18.2: for {@link MockPlayerDrainMixin}. */
@Mixin(Connection.class)
public interface ConnectionChannelAccessor {
	@Accessor("channel")
	Channel projecthero$channel();
}
