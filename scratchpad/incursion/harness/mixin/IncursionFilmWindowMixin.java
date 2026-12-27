package com.projecthero.mod.client.mixin;

import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.mojang.blaze3d.platform.Window;

/** TEMP-HARNESS (not shipped): the film client never takes the focus away from the game somebody plays beside it. */
@Mixin(Window.class)
public abstract class IncursionFilmWindowMixin {
	@Redirect(method = "<init>", at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwCreateWindow(IILjava/lang/CharSequence;JJ)J", remap = false))
	private static long projecthero$quiet(int w, int h, CharSequence title, long monitor, long share) {
		GLFW.glfwWindowHint(GLFW.GLFW_FOCUSED, GLFW.GLFW_FALSE);
		GLFW.glfwWindowHint(GLFW.GLFW_FOCUS_ON_SHOW, GLFW.GLFW_FALSE);
		return GLFW.glfwCreateWindow(w, h, title, monitor, share);
	}
}
