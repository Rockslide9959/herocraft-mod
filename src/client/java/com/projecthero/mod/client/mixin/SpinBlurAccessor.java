package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.PostChain;

/**
 * v0.17.7 the Spin's Wrecking Ball: the game's own menu-blur pass, so a disoriented player's screen can blur at a strength the HUD picks
 * ({@code SpinHud}), whatever his menu-blur option says.
 */
@Mixin(GameRenderer.class)
public interface SpinBlurAccessor {
	@Accessor("blurEffect")
	PostChain projecthero$spinBlur();
}
