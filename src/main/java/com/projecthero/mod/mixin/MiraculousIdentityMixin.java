package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.hero.HeroNames;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

/**
 * v0.16.7 (user): secret identity -- a player dressed as a hero is known by the hero's name (name tag, chat, death messages,
 * anything that asks {@code getDisplayName}). v0.18.11: any super suit, not only a Miraculous; {@link HeroNames} answers.
 *
 * <p>A client asks this every frame for every name tag, so there the finished text is kept for the rest of the tick.
 */
@Mixin(Player.class)
public abstract class MiraculousIdentityMixin {
	@Unique
	private int projecthero$nameTick = -1;
	@Unique
	private Component projecthero$name;

	@Inject(method = "getDisplayName", at = @At("HEAD"), cancellable = true)
	private void projecthero$keptIdentity(CallbackInfoReturnable<Component> cir) {
		Player self = (Player) (Object) this;
		if (self.level().isClientSide && projecthero$name != null && projecthero$nameTick == self.tickCount) {
			cir.setReturnValue(projecthero$name);
		}
	}

	@Inject(method = "getDisplayName", at = @At("RETURN"), cancellable = true)
	private void projecthero$secretIdentity(CallbackInfoReturnable<Component> cir) {
		Player self = (Player) (Object) this;
		Component shown = HeroNames.displayName(self, cir.getReturnValue());
		if (self.level().isClientSide) {
			projecthero$name = shown;
			projecthero$nameTick = self.tickCount;
		}
		if (shown != cir.getReturnValue()) {
			cir.setReturnValue(shown);
		}
	}
}
