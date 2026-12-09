package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.server.DimensionLocks;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.EnderEyeItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EndPortalFrameBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * v0.18.2 (user): "if you fill the end portal nothing happens" while the End is locked. An Eye of Ender on an empty frame does
 * nothing and isn't used up, so the frame never completes. Existing End portals still refuse entry ({@code ServerRulesEndPortalMixin}).
 */
@Mixin(EnderEyeItem.class)
public abstract class ServerRulesEnderEyeMixin {
	@Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
	private void projecthero$locked(UseOnContext ctx, CallbackInfoReturnable<InteractionResult> cir) {
		Level level = ctx.getLevel();
		if (level.isClientSide() || level.getServer() == null) {
			return;
		}
		BlockState s = level.getBlockState(ctx.getClickedPos());
		if (!s.is(Blocks.END_PORTAL_FRAME) || s.getValue(EndPortalFrameBlock.HAS_EYE)) {
			return;
		}
		ServerPlayer p = ctx.getPlayer() instanceof ServerPlayer sp ? sp : null;
		if (DimensionLocks.blocks(level.getServer(), p, Level.END)) {
			if (p != null) {
				DimensionLocks.tell(p, DimensionLocks.message(level.getServer(), Level.END));
				p.containerMenu.sendAllDataToRemote(); // the client keeps its eye
			}
			cir.setReturnValue(InteractionResult.FAIL);
		}
	}
}
