package com.projecthero.mod.mixin;

import java.util.UUID;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import net.minecraft.world.entity.animal.Fox;

/** v0.18.11: whom a fox trusts ({@code PetBody}). */
@Mixin(Fox.class)
public interface FoxAccessor {
	@Invoker("trusts")
	boolean projecthero$trusts(UUID player);
}
