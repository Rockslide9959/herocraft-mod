package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.space.loot.SquadLoot;
import com.projecthero.mod.space.loot.SquadLootHolder;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;

/** v0.18.5: a squad chest's {@code SquadLootData} is saved with the block ({@link SquadLoot#NBT_KEY}). */
@Mixin(BaseContainerBlockEntity.class)
public abstract class SquadLootSaveMixin {
	@Inject(method = "saveAdditional", at = @At("TAIL"))
	private void projecthero$saveSquadLoot(CompoundTag tag, HolderLookup.Provider lookup, CallbackInfo ci) {
		if ((Object) this instanceof SquadLootHolder h && h.projecthero$squadLoot() != null) {
			tag.put(SquadLoot.NBT_KEY, com.projecthero.mod.space.loot.SquadLootAccess.save(h.projecthero$squadLoot(), lookup));
		}
	}

	@Inject(method = "loadAdditional", at = @At("TAIL"))
	private void projecthero$loadSquadLoot(CompoundTag tag, HolderLookup.Provider lookup, CallbackInfo ci) {
		if ((Object) this instanceof SquadLootHolder h && tag.contains(SquadLoot.NBT_KEY)) {
			h.projecthero$setSquadLoot(com.projecthero.mod.space.loot.SquadLootAccess.load(tag.getCompound(SquadLoot.NBT_KEY), lookup,
					(RandomizableContainerBlockEntity) (Object) this));
		}
	}
}
