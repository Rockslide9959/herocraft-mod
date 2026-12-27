package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.projecthero.mod.incursion.battleworld.ClosedWorld;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;

/** v0.18.11 The Incursion: Battleworld vanishes with everything in it, so whoever falls there keeps what they carry. */
@Mixin(Level.class)
public abstract class BattleworldRulesMixin {
	@ModifyReturnValue(method = "getGameRules", at = @At("RETURN"))
	private GameRules projecthero$nothingIsLostThere(GameRules rules) {
		return (Object) this instanceof ServerLevel level && ClosedWorld.open(level.dimension()) ? ClosedWorld.rules(level, rules) : rules;
	}
}
