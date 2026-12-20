package com.projecthero.mod.mixin;

import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * v0.18.10: writes a sign's text and wax straight into its fields. {@code setText}/{@code setWaxed} push a block update
 * through the sign's level, and a sign placed during world generation (a ProtoChunk / WorldGenRegion block entity) has
 * no level yet: that crashed dedicated servers when a Symbiote Hive's puzzle wing generated (see {@code PuzzleWing#sign}).
 */
@Mixin(SignBlockEntity.class)
public interface SignBlockEntityAccessor {
	@Accessor("frontText")
	void projecthero$setFrontText(SignText text);

	@Accessor("isWaxed")
	void projecthero$setWaxed(boolean waxed);
}
