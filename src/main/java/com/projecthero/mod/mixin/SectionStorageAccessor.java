package com.projecthero.mod.mixin;

import net.minecraft.world.level.chunk.storage.SectionStorage;
import net.minecraft.world.level.chunk.storage.SimpleRegionStorage;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** v0.18.11: the saved points of interest, to look for Nether portals off the server thread without loading land ({@code PortalScan}). */
@Mixin(SectionStorage.class)
public interface SectionStorageAccessor {
	@Accessor("simpleRegionStorage")
	SimpleRegionStorage projecthero$regionStorage();
}
