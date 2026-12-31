package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.ironman.endosym.EndoSymSuit;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;

/** v0.18.11 Mk XVIII: a dead wearer doesn't drop the living suit. It lets go of them and stands where they fell ({@link EndoSymSuit#onDrop}). */
@Mixin(Player.class)
public abstract class PlayerEndoSymDropMixin {
	@Inject(method = "dropEquipment", at = @At("HEAD"))
	private void projecthero$endoSymLetsGo(CallbackInfo ci) {
		if ((Object) this instanceof ServerPlayer p && !p.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) {
			EndoSymSuit.onDrop(p);
		}
	}
}
