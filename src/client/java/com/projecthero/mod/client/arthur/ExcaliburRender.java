package com.projecthero.mod.client.arthur;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;

/**
 * v0.18.5 Excalibur's look (models and textures from {@code scratchpad/arthur/gen_excalibur.js}, after the user's reference art):
 * <ul>
 *   <li>{@code item/excalibur} is the 3D sword in the hands, on the ground and in frames; the GUI swaps in the flat icon
 *   ({@code item/excalibur_icon}, rendered from the 3D model), the way the trident does.</li>
 *   <li>Under Invisible Air the item property swaps in {@code item/excalibur_air}: the same shape on a colourless atlas at 5% alpha.
 *   Every vanilla item render type throws away anything under 10% alpha, so that model is drawn with {@link #AIR}
 *   ({@code entity_no_outline}: translucent, no alpha cut-off, no depth write) and really shows as a 5% ghost of the blade. The
 *   GUI shows a faded colourless icon so it can still be found.</li>
 * </ul>
 * The swap itself is {@code ExcaliburItemRenderMixin}. The models are told apart by their particle sprite.
 */
public final class ExcaliburRender {
	public static final ResourceLocation ICON = ProjectHeroMod.id("item/excalibur_icon");
	public static final ResourceLocation AIR_ICON = ProjectHeroMod.id("item/excalibur_air_icon");
	private static final ResourceLocation SWORD_SPRITE = ProjectHeroMod.id("item/excalibur_3d");
	private static final ResourceLocation AIR_SPRITE = ProjectHeroMod.id("item/excalibur_air_3d");
	public static final RenderType AIR = RenderType.entityNoOutline(TextureAtlas.LOCATION_BLOCKS);

	private ExcaliburRender() {
	}

	static void initialize() {
		ModelLoadingPlugin.register(plugin -> plugin.addModels(ICON, AIR_ICON));
	}

	public static boolean isAir(BakedModel model) {
		return model != null && AIR_SPRITE.equals(model.getParticleIcon().contents().name());
	}

	/** The flat icon to draw in place of the 3D sword, or null to draw {@code model} as it is. */
	public static BakedModel guiIcon(ItemDisplayContext context, BakedModel model) {
		if (context != ItemDisplayContext.GUI || model == null) {
			return null;
		}
		ResourceLocation sprite = model.getParticleIcon().contents().name();
		boolean air = AIR_SPRITE.equals(sprite);
		if (!air && !SWORD_SPRITE.equals(sprite)) {
			return null; // already the icon
		}
		BakedModel icon = Minecraft.getInstance().getModelManager().getModel(air ? AIR_ICON : ICON);
		return icon == null || icon == Minecraft.getInstance().getModelManager().getMissingModel() ? null : icon;
	}
}
