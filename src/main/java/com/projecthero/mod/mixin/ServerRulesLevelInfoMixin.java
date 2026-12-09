package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.server.HeroBorders;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;

/**
 * v0.18.2 (user): vanilla always sends the Overworld's border on join, respawn and dimension change. A dimension with its own
 * {@code /heroborder} (or space, which has none) gets its own border sent right after, so the client draws the right wall.
 */
@Mixin(PlayerList.class)
public abstract class ServerRulesLevelInfoMixin {
	@Inject(method = "sendLevelInfo", at = @At("TAIL"))
	private void projecthero$ownBorder(ServerPlayer player, ServerLevel level, CallbackInfo ci) {
		if (HeroBorders.overrides(level)) {
			player.connection.send(HeroBorders.packetFor(level));
		}
	}
}
