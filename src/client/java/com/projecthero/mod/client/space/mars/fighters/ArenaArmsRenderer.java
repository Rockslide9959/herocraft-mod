package com.projecthero.mod.client.space.mars.fighters;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.space.suit.SpaceGearMesh;
import com.projecthero.mod.space.SpaceBlocks;
import com.projecthero.mod.space.mars.fighters.GladiatorGear;
import com.projecthero.mod.space.mars.fighters.GladiatorShot;

import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * v0.18.2 Mars: Kharak's weapons as items and in flight ({@code scratchpad/mars_fighters/weapons.js}, exported by {@code gear.js}): built
 * along +Y with the grip at the origin, the shield facing the viewer.
 */
final class ArenaArmsRenderer implements BuiltinItemRendererRegistry.DynamicItemRenderer {
	private static final ResourceLocation TEXTURE = ProjectHeroMod.id("textures/entity/mars/kharak_arms.png"), GLOW = ProjectHeroMod.id("textures/entity/mars/kharak_arms_glow.png");
	private static SpaceGearMesh mesh;

	private final String part;
	private final float held, shown, middle;

	/** {@code held} and {@code shown}: size in a hand and on show (inventory, floor, frame); {@code middle}: its middle above the grip, in model units. */
	ArenaArmsRenderer(String part, float held, float shown, float middle) {
		this.part = part;
		this.held = held;
		this.shown = shown;
		this.middle = middle;
	}

	static void draw(String part, PoseStack pose, MultiBufferSource buffers, int light, boolean foil) {
		if (mesh == null) {
			mesh = new SpaceGearMesh("kharak_arms");
		}
		pose.pushPose();
		pose.mulPose(Axis.XP.rotationDegrees(180)); // the mesh has y down, its front at -z
		mesh.render(part + "/solid", pose, ItemRenderer.getFoilBufferDirect(buffers, RenderType.entityCutoutNoCull(TEXTURE), false, foil), light);
		mesh.render(part + "/glow", pose, buffers.getBuffer(RenderType.eyes(GLOW)), LightTexture.FULL_BRIGHT);
		pose.popPose();
	}

	@Override
	public void render(ItemStack stack, ItemDisplayContext mode, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
		boolean hand = mode.firstPerson() || mode == ItemDisplayContext.THIRD_PERSON_LEFT_HAND || mode == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
		if (hand && stack.has(GladiatorGear.AWAY)) {
			return; // it's in the air
		}
		pose.pushPose();
		pose.translate(0.5f, 0.5f, 0.5f);
		float s = hand ? held : shown;
		if (!hand) {
			if (middle != 0) {
				pose.mulPose(Axis.ZP.rotationDegrees(-45));
				pose.mulPose(Axis.YP.rotationDegrees(90)); // the flat of the blade
			}
			pose.translate(0, -middle * s / 16, 0);
		}
		pose.scale(s, s, s);
		draw(part, pose, buffers, light, stack.hasFoil());
		pose.popPose();
	}

	/** A thrown spear, arrow or piece of pillar, and the champion's own spear. */
	static final class Flying<T extends Entity> extends EntityRenderer<T> {
		private final BlockRenderDispatcher blocks;

		Flying(EntityRendererProvider.Context ctx) {
			super(ctx);
			blocks = ctx.getBlockRenderDispatcher();
		}

		@Override
		public void render(T e, float yaw, float pt, PoseStack pose, MultiBufferSource buffers, int light) {
			int kind = e instanceof GladiatorShot s ? s.kind() : GladiatorShot.SPEAR;
			pose.pushPose();
			if (kind == GladiatorShot.PILLAR) {
				pose.translate(0, 1.2, 0);
				float a = (e.tickCount + pt) * 14;
				pose.mulPose(Axis.YP.rotationDegrees(yaw));
				pose.mulPose(Axis.XP.rotationDegrees(a));
				for (int x = -1; x < 1; x++) {
					for (int y = -2; y < 2; y++) {
						for (int z = -1; z < 1; z++) {
							pose.pushPose();
							pose.scale(1.2f, 1.2f, 1.2f);
							pose.translate(x, y, z);
							blocks.renderSingleBlock(((x + y + z) % 3 == 0 ? SpaceBlocks.POLISHED_MARTIAN_ROCK : SpaceBlocks.MARTIAN_ROCK_BRICKS).defaultBlockState(), pose, buffers, light, OverlayTexture.NO_OVERLAY);
							pose.popPose();
						}
					}
				}
			} else {
				float s = kind == GladiatorShot.GREAT_SPEAR ? 16 / 12f : kind == GladiatorShot.ARROW ? 0.26f : 0.48f;
				pose.translate(0, e.getBbHeight() / 2, 0);
				pose.mulPose(Axis.YP.rotationDegrees(Mth.rotLerp(pt, e.yRotO, e.getYRot()) - 90));
				pose.mulPose(Axis.ZP.rotationDegrees(Mth.rotLerp(pt, e.xRotO, e.getXRot()) - 90));
				pose.scale(s, s, s);
				draw("spear", pose, buffers, light, false);
			}
			pose.popPose();
			super.render(e, yaw, pt, pose, buffers, light);
		}

		@Override
		public ResourceLocation getTextureLocation(T e) {
			return TEXTURE;
		}
	}
}
