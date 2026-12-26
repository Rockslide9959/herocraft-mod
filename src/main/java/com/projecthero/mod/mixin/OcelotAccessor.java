package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import net.minecraft.world.entity.animal.Ocelot;

/** v0.18.11: does an ocelot trust people ({@code PetBody})? */
@Mixin(Ocelot.class)
public interface OcelotAccessor {
	@Invoker("isTrusting")
	boolean projecthero$trusts();
}
