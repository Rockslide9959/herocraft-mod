package com.projecthero.mod.client.incursion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.incursion.entity.LoadEntity;

import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: a power source or a crate, floating behind whoever carries it. */
public final class LoadRenderer extends EntityRenderer<LoadEntity> {
	/** The four lands' own light. */
	static final Hex.Ink[] INKS = { BattleworldFx.TEAL, Hex.BLUE, BattleworldFx.FIRE, Hex.VIOLET };
	private final Hex hex = new Hex();

	public LoadRenderer(EntityRendererProvider.Context ctx) {
		super(ctx);
		shadowRadius = .2f;
	}

	@Override
	public ResourceLocation getTextureLocation(LoadEntity e) {
		return TextureAtlas.LOCATION_BLOCKS;
	}

	@Override
	public void render(LoadEntity e, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
		Vec3 real = e.getPosition(partial), at = real;
		float t = e.tickCount + partial;
		if (e.carrierId() >= 0 && e.level().getEntity(e.carrierId()) instanceof LivingEntity who) { // no lag behind its carrier
			at = LoadEntity.behind(who.getPosition(partial), Mth.rotLerp(partial, who.yBodyRotO, who.yBodyRot), e.place, e.kind());
		}
		at = at.add(0, .06 * Mth.sin(t * .1f) + .25, 0);
		stack.pushPose();
		stack.translate(at.x - real.x, at.y - real.y, at.z - real.z);
		if (e.kind() == LoadEntity.CRATE) {
			stack.scale(.72f, .72f, .72f);
			stack.translate(-.5, -.35, -.5);
			net.minecraft.client.Minecraft.getInstance().getBlockRenderer().renderSingleBlock(Blocks.BARREL.defaultBlockState(), stack, buffers, light, OverlayTexture.NO_OVERLAY);
			stack.popPose();
			return;
		}
		stack.mulPose(Axis.YP.rotationDegrees(t * 3));
		stack.mulPose(Axis.XP.rotationDegrees(45));
		stack.mulPose(Axis.ZP.rotationDegrees(35));
		stack.scale(.24f, .24f, .24f);
		stack.translate(-.5, -.5, -.5);
		net.minecraft.client.Minecraft.getInstance().getBlockRenderer().renderSingleBlock(Blocks.WHITE_CONCRETE.defaultBlockState(), stack, buffers, 0xF000F0, OverlayTexture.NO_OVERLAY);
		stack.popPose();
		Camera cam = entityRenderDispatcher.camera;
		hex.begin(real, cam.getPosition(), cam.getLeftVector(), cam.getUpVector(), t / 20);
		Hex.Ink ink = INKS[Mth.clamp(e.kind(), 0, 3)];
		hex.glow(at, 1.5f, ink.mid(), .7f, 1);
		hex.glow(at, .55f, ink.hot(), 1.2f, 1);
		for (int i = 0; i < 2; i++) {
			double a = t * .05 + i * 2.2;
			hex.shock(at, new Vec3(Math.cos(a), .9, Math.sin(a)).normalize(), .42f + .1f * i, .03f, ink.hot(), 1);
		}
		Vec3 low = at.add(0, -.3, 0);
		hex.flakesUp((i, a, b, z) -> low.add((a - .5) * .7, b * .3, (z - .5) * .7), 14, 1, .04f, new Vec3(0, .8, 0), -99, 99, ink);
		hex.flush(stack, buffers);
	}

	@Override
	public boolean shouldRender(LoadEntity e, net.minecraft.client.renderer.culling.Frustum f, double x, double y, double z) {
		return e.distanceToSqr(x, y, z) < 96 * 96;
	}
}
