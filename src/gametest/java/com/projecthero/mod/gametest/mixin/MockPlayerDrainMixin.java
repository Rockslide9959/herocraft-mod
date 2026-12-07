package com.projecthero.mod.gametest.mixin;

import java.util.function.BooleanSupplier;

import io.netty.channel.embedded.EmbeddedChannel;

import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.network.Connection;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * v0.18.2: nobody reads a mock player's packets, and hundreds of mock players stay logged in until the suite ends. Their channels
 * kept millions of packets and a CI slice ran out of its 6 GB. A queue past {@link #KEEP} is thrown away; tests that do read their
 * packets look at far fewer.
 */
@Mixin(GameTestServer.class)
public abstract class MockPlayerDrainMixin {
	private static final int KEEP = 1000;

	@Inject(method = "tickServer", at = @At("HEAD"))
	private void projecthero$drain(BooleanSupplier hasTime, CallbackInfo ci) {
		for (ServerPlayer p : ((MinecraftServer) (Object) this).getPlayerList().getPlayers()) {
			Connection c = p.connection == null ? null : ((ListenerConnectionAccessor) p.connection).projecthero$connection();
			if (c != null && ((ConnectionChannelAccessor) c).projecthero$channel() instanceof EmbeddedChannel e && e.outboundMessages().size() > KEEP) {
				e.outboundMessages().clear();
			}
		}
	}
}
