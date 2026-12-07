package com.projecthero.mod.gametest.mixin;

import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.gametest.framework.StructureUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.StructureBlockEntity;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * v0.18.2: a test waits for its chunks before it starts, and its timeout only counts from then. When a test next door un-forced a
 * chunk they share, it waited for good and the CI slice hung until the job was killed. A test still waiting after
 * {@link #PATIENCE} ticks forces its chunks again.
 */
@Mixin(GameTestInfo.class)
public abstract class WaitingTestChunksMixin {
	@Unique
	private static final int PATIENCE = 100;
	@Shadow
	private boolean chunksLoaded;
	@Shadow
	private StructureBlockEntity structureBlockEntity;
	@Shadow
	@Final
	private ServerLevel level;
	@Unique
	private int projecthero$waited;

	@Shadow
	public abstract String getTestName();

	@Inject(method = "tick", at = @At("HEAD"))
	private void projecthero$forceAgain(GameTestRunner runner, CallbackInfo ci) {
		if (!chunksLoaded && structureBlockEntity != null && ++projecthero$waited % PATIENCE == 0) {
			StructureUtils.getStructureBoundingBox(structureBlockEntity).intersectingChunks().forEach(c -> {
				if (level.setChunkForced(c.x, c.z, true)) {
					System.out.println("[projecthero-gametest] " + getTestName() + " was waiting for chunk " + c + ", which a neighbour let go: forced again");
				}
			});
		}
	}
}
