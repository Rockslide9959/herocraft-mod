package com.projecthero.mod.client.ironman;

import com.mojang.blaze3d.systems.RenderSystem;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ironman.item.IronManArmorItem;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * v0.17.7 (user): "make the mark 1 and mark 2 armour cover the players vision slightly ... like a pumpkin". While the Mk I
 * ({@code mark_1}) or Mk II ({@code mark_1_v2}) helmet is on with its faceplate shut, a helmet-interior frame is drawn
 * stretched over the whole screen like vanilla's pumpkin blur: grey scrap iron with a narrow rough-cut eye slit (Mk I) or
 * polished gold with a wider smooth slit (Mk II). The centre (crosshair) and a gap at the bottom centre (hotbar / hearts)
 * stay open. It is drawn with the camera overlays ({@code Gui.renderCameraOverlays}), so the HUD -- the JARVIS block, the
 * key column, the hotbar -- is drawn on top of it. It fades out as the faceplate lifts; first person only. Textures:
 * {@code textures/misc/mk1_visor.png} / {@code mk2_visor.png} ({@code scratchpad/gen_ironman_era1_visor_v0177.js}).
 */
public final class IronManVisorOverlay {
	public static final ResourceLocation MK1 = ProjectHeroMod.id("textures/misc/mk1_visor.png");
	public static final ResourceLocation MK2 = ProjectHeroMod.id("textures/misc/mk2_visor.png");

	private IronManVisorOverlay() {
	}

	/** The overlay texture for this helmet, or null (only the Mk I and Mk II have one). */
	public static ResourceLocation textureFor(ItemStack helmet) {
		if (!(helmet.getItem() instanceof IronManArmorItem a)) {
			return null;
		}
		return switch (a.suitId()) {
			case "mark_1" -> MK1;
			case "mark_1_v2" -> MK2;
			default -> null;
		};
	}

	public static void render(GuiGraphics graphics, float partialTick) {
		Minecraft mc = Minecraft.getInstance();
		Player player = mc.player;
		if (player == null || !mc.options.getCameraType().isFirstPerson() || player.isSpectator()) {
			return;
		}
		ResourceLocation tex = textureFor(player.getItemBySlot(EquipmentSlot.HEAD));
		if (tex == null) {
			return;
		}
		// the faceplate: 0 shut .. 1 raised -- fully drawn while shut, gone by the time it is half up
		float lift = IronManAssemblyClient.lift(player, partialTick);
		float alpha = Math.max(0f, 1f - lift * 2f);
		if (alpha <= 0.01f) {
			return;
		}
		RenderSystem.disableDepthTest();
		RenderSystem.depthMask(false);
		RenderSystem.enableBlend();
		graphics.setColor(1f, 1f, 1f, alpha);
		int w = graphics.guiWidth(), h = graphics.guiHeight();
		graphics.blit(tex, 0, 0, -90, 0f, 0f, w, h, w, h);
		graphics.setColor(1f, 1f, 1f, 1f);
		RenderSystem.disableBlend();
		RenderSystem.depthMask(true);
		RenderSystem.enableDepthTest();
	}
}
