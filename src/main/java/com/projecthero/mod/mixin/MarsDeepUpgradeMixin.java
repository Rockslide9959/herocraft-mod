package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.space.mars.city.MarsDeep;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.storage.ChunkSerializer;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;

/** v0.18.2: Mars got deeper; a Mars chunk saved before that gets its new depth as it is read ({@link MarsDeep#upgrade}). */
@Mixin(ChunkSerializer.class)
public abstract class MarsDeepUpgradeMixin {
	@Inject(method = "read", at = @At("RETURN"))
	private static void projecthero$deepenMars(ServerLevel level, PoiManager poi, RegionStorageInfo info, ChunkPos pos, CompoundTag tag,
			CallbackInfoReturnable<ProtoChunk> cir) {
		MarsDeep.upgrade(level, cir.getReturnValue(), tag);
	}
}
