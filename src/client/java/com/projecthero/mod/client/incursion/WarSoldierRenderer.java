package com.projecthero.mod.client.incursion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.incursion.battleworld.Lands;
import com.projecthero.mod.incursion.battleworld.WarSoldiers;
import com.projecthero.mod.incursion.entity.WarSoldierEntity;

import net.minecraft.client.Camera;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: the four armies of Battleworld: green light over a friend, red over an enemy, and a line of light before a shot. */
public final class WarSoldierRenderer extends HumanoidMobRenderer<WarSoldierEntity, WarSoldierRenderer.Model> {
	private static final ResourceLocation[][] SKINS = new ResourceLocation[4][];
	private final Hex hex = new Hex();

	static {
		for (int l = 0; l < 4; l++) {
			SKINS[l] = new ResourceLocation[l == Lands.COLONY ? 20 : 3];
			for (int i = 0; i < SKINS[l].length; i++) {
				SKINS[l][i] = ProjectHeroMod.id(l == Lands.COLONY ? "textures/entity/viltrumite/viltrumite_" + i + ".png" : "textures/entity/incursion/war/" + (l == Lands.CITY ? "city_" : l == Lands.FROST ? "frost_" : "dead_") + i + ".png");
			}
		}
	}

	public WarSoldierRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new Model(ctx), .5f);
	}

	@Override
	public ResourceLocation getTextureLocation(WarSoldierEntity e) {
		ResourceLocation[] s = SKINS[Mth.clamp(e.army(), 0, 3)];
		return s[s.length == 3 ? Math.min(2, e.role()) : e.getId() % s.length];
	}

	@Override
	protected void scale(WarSoldierEntity e, PoseStack stack, float partial) {
		stack.scale(.9375f, .9375f, .9375f);
	}

	@Override
	public void render(WarSoldierEntity e, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
		super.render(e, yaw, partial, stack, buffers, light);
		Camera cam = entityRenderDispatcher.camera;
		Vec3 at = e.getPosition(partial);
		boolean aims = e.aim() >= 0;
		if (!aims && cam.getPosition().distanceToSqr(at) > 48 * 48 || !e.isAlive()) {
			return;
		}
		hex.begin(at, cam.getPosition(), cam.getLeftVector(), cam.getUpVector(), (e.tickCount + partial) / 20);
		Vec3 over = at.add(0, e.getBbHeight() + .38, 0);
		Hex.Ink side = e.ours() ? Hex.GREEN : Hex.SCARLET;
		hex.glow(over, .13f, side.hot(), 1.2f, 1);
		hex.glow(over, .3f, side.mid(), .5f, .8f);
		if (aims && e.level().getEntity(e.aim()) instanceof LivingEntity t) {
			int c = WarSoldiers.COLOURS[Mth.clamp(e.army(), 0, 3)];
			float[] rgb = { (c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f };
			Vec3 from = e.getEyePosition(partial).add(0, -.25, 0).add(Vec3.directionFromRotation(0, e.yBodyRot).scale(.7)), to = t.getPosition(partial).add(0, t.getBbHeight() * .6, 0);
			hex.ribbon(new Vec3[] { from, to }, 2, q -> .035f, rgb, 1, q -> .75f);
			hex.glow(from, .25f, rgb, 1.2f, 1);
		}
		hex.flush(stack, buffers);
	}

	public static final class Model extends PlayerModel<WarSoldierEntity> {
		Model(EntityRendererProvider.Context ctx) {
			super(ctx.bakeLayer(ModelLayers.PLAYER), false);
		}

		@Override
		public void setupAnim(WarSoldierEntity e, float swing, float amount, float age, float headYaw, float headPitch) {
			rightArmPose = e.role() == WarSoldierEntity.SHOOTER && e.aim() >= 0 && !e.getMainHandItem().isEmpty() ? ArmPose.CROSSBOW_HOLD : e.getMainHandItem().isEmpty() ? ArmPose.EMPTY : ArmPose.ITEM;
			super.setupAnim(e, swing, amount, age, headYaw, headPitch);
			if (e.aim() >= 0 && e.getMainHandItem().isEmpty()) { // it shoots from its hand
				rightArm.xRot = -Mth.HALF_PI + head.xRot;
				rightArm.yRot = head.yRot;
				rightArm.zRot = 0;
			} else if (e.aim() == -2) { // a commander's blow: both arms up, then down
				rightArm.xRot = leftArm.xRot = -2.9f;
				rightArm.zRot = -.25f;
				leftArm.zRot = .25f;
			}
			rightSleeve.copyFrom(rightArm);
			leftSleeve.copyFrom(leftArm);
		}
	}
}
