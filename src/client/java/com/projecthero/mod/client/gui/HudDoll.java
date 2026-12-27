package com.projecthero.mod.client.gui;

import java.util.function.Consumer;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.Util;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;

/**
 * v0.18.11: a small live figure (the player, a suit) in the HUD or a menu, drawn through buffers of its own, so that a figure that fails to
 * draw can never take the rest of the HUD, or the game, down with it.
 *
 * <p>Why (the user's crash of 2026-12-26, "Buffer has been freed"): the figure used to go into the HUD's own buffers. When Windows had no
 * memory left to grow one, the game threw an {@link OutOfMemoryError} out of the figure and the HUD's next flush drew the dead buffer: that
 * second error hid the first and closed the game. Now a failure costs only the figure: its buffers are thrown away, the reason is logged,
 * and it is tried again a few seconds later.
 *
 * <p>GeckoLib's armour renderer ignores the buffers it is handed and draws into the game's shared ones. A suit then only showed when those
 * happened to be drawn at the right moment, which stopped as soon as Essential had a notice on the screen: the portrait was the bare player,
 * or only a head in the Hulkbuster V2. So while a figure is drawn that renderer is given the figure's own buffers ({@link #buffers},
 * {@code FirstPersonBodyGeoArmorMixin}).
 */
public final class HudDoll {
	private static final int START_BYTES = 262_144;
	private static final long REST_MS = 10_000L;

	private static ByteBufferBuilder memory;
	private static GuiGraphics own;
	private static long restUntil;
	private static boolean drawing;

	private HudDoll() {
	}

	/** The buffers of the figure being drawn right now, or null. */
	public static MultiBufferSource buffers() {
		return drawing && own != null ? own.bufferSource() : null;
	}

	/** Draws {@code figure} inside the box (gui pixels), on top of everything drawn to {@code g} so far. It must draw to the graphics it is given, not to {@code g}. */
	public static void draw(GuiGraphics g, int x0, int y0, int x1, int y1, Consumer<GuiGraphics> figure) {
		if (Util.getMillis() < restUntil) {
			return;
		}
		g.flush();
		g.enableScissor(x0, y0, x1, y1);
		Minecraft mc = Minecraft.getInstance();
		GraphicsStatus graphics = mc.options.graphicsMode().get();
		try {
			if (own == null) {
				memory = new ByteBufferBuilder(START_BYTES);
				own = new GuiGraphics(mc, MultiBufferSource.immediate(memory));
			}
			PoseStack.Pose from = g.pose().last(), to = own.pose().last();
			to.pose().set(from.pose());
			to.normal().set(from.normal());
			drawing = true;
			figure.accept(own);
			own.flush();
		} catch (Throwable t) { // Errors too: "out of memory" is one
			dropAfter(t);
			if (mc.options.graphicsMode().get() != graphics) {
				mc.options.graphicsMode().set(graphics);
			}
		} finally {
			drawing = false;
			g.disableScissor(); // nothing of the figure is in g, so this has nothing broken to draw
		}
	}

	private static void dropAfter(Throwable t) {
		ProjectHeroMod.LOGGER.error("A small figure in the HUD could not be drawn; leaving it out for {} s", REST_MS / 1000, t);
		restUntil = Util.getMillis() + REST_MS;
		if (memory != null) {
			memory.close();
		}
		memory = null;
		own = null;
		// what the inventory's own drawing sets and would have put back at its end
		Minecraft.getInstance().getEntityRenderDispatcher().setRenderShadow(true);
		Lighting.setupFor3DItems();
	}
}
