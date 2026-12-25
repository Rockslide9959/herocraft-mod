package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.hero.HeroNames;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * v0.16.7 (user): secret identity -- the tab list shows the hero's name too. v0.18.11: any super suit; {@link HeroNames} answers and
 * sends the entry again on every change.
 */
@Mixin(ServerPlayer.class)
public abstract class MiraculousTabListMixin {
	@Inject(method = "getTabListDisplayName", at = @At("RETURN"), cancellable = true)
	private void projecthero$secretIdentityTab(CallbackInfoReturnable<Component> cir) {
		Component shown = HeroNames.tabName((ServerPlayer) (Object) this, cir.getReturnValue());
		if (shown != cir.getReturnValue()) {
			cir.setReturnValue(shown);
		}
	}
}
