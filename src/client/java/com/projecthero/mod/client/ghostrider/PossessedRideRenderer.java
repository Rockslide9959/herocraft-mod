package com.projecthero.mod.client.ghostrider;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ghostrider.GhostRider;
import com.projecthero.mod.ghostrider.GhostRiderRide;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.phys.Vec3;

import org.joml.Vector3f;

/**
 * v0.18.11 Possess Ride: the ride itself charred black ({@link #charred}, from the model tint mixins) and burning. A horse has a mane, tail
 * and hooves of fire; a boat burns along both sides, a minecart round its rim. In the wind of its own speed every flame lies back.
 */
public final class PossessedRideRenderer {
	private static final int CHAR = 0xFF4A3834;

	/** x right, y up, z forward (blocks, for a ride of scale 1), and how tall and wide the flame is. */
	private static final float[][] HORSE = { { 0f, 2.02f, 0.98f, 0.36f, 0.12f }, { 0f, 1.98f, 0.8f, 0.46f, 0.14f }, { 0f, 1.82f, 0.68f, 0.48f, 0.15f }, { 0f, 1.62f, 0.56f, 0.46f, 0.15f },
			{ 0f, 1.42f, 0.44f, 0.36f, 0.13f }, { 0f, 1.3f, -0.8f, 0.5f, 0.17f }, { 0f, 1.08f, -0.92f, 0.46f, 0.16f }, { 0f, 0.84f, -0.98f, 0.38f, 0.13f },
			{ 0.2f, 0.02f, 0.5f, 0.36f, 0.16f }, { -0.2f, 0.02f, 0.5f, 0.36f, 0.16f }, { 0.2f, 0.02f, -0.62f, 0.36f, 0.16f }, { -0.2f, 0.02f, -0.62f, 0.36f, 0.16f } };
	private static final float[][] CAMEL = { { 0f, 2.55f, 1.35f, 0.4f, 0.16f }, { 0f, 2.0f, 1.2f, 0.4f, 0.15f }, { 0f, 1.7f, -0.75f, 0.45f, 0.18f }, { 0f, 1.4f, -0.95f, 0.4f, 0.14f },
			{ 0.3f, 0.02f, 0.55f, 0.36f, 0.18f }, { -0.3f, 0.02f, 0.55f, 0.36f, 0.18f }, { 0.3f, 0.02f, -0.7f, 0.36f, 0.18f }, { -0.3f, 0.02f, -0.7f, 0.36f, 0.18f } };
	private static final float[][] BOAT = { { 0.62f, 0.5f, 0.7f, 0.42f, 0.17f }, { 0.66f, 0.5f, 0.25f, 0.36f, 0.16f }, { 0.66f, 0.5f, -0.2f, 0.4f, 0.16f }, { 0.62f, 0.5f, -0.65f, 0.44f, 0.17f },
			{ -0.62f, 0.5f, 0.7f, 0.42f, 0.17f }, { -0.66f, 0.5f, 0.25f, 0.36f, 0.16f }, { -0.66f, 0.5f, -0.2f, 0.4f, 0.16f }, { -0.62f, 0.5f, -0.65f, 0.44f, 0.17f },
			{ 0.3f, 0.52f, 0.95f, 0.5f, 0.19f }, { -0.3f, 0.52f, 0.95f, 0.5f, 0.19f }, { 0.3f, 0.52f, -0.95f, 0.5f, 0.19f }, { -0.3f, 0.52f, -0.95f, 0.5f, 0.19f } };
	private static final float[][] CART = { { 0.46f, 0.62f, 0.55f, 0.4f, 0.15f }, { 0f, 0.62f, 0.6f, 0.46f, 0.17f }, { -0.46f, 0.62f, 0.55f, 0.4f, 0.15f }, { 0.48f, 0.62f, 0f, 0.42f, 0.16f },
			{ -0.48f, 0.62f, 0f, 0.42f, 0.16f }, { 0.46f, 0.62f, -0.55f, 0.4f, 0.15f }, { 0f, 0.62f, -0.6f, 0.46f, 0.17f }, { -0.46f, 0.62f, -0.55f, 0.4f, 0.15f },
			{ 0.4f, 0f, 0.4f, 0.3f, 0.15f }, { -0.4f, 0f, 0.4f, 0.3f, 0.15f }, { 0.4f, 0f, -0.4f, 0.3f, 0.15f }, { -0.4f, 0f, -0.4f, 0.3f, 0.15f } };

	private PossessedRideRenderer() {
	}

	/** The colour its model is drawn in: {@code tint}, charred if it is possessed. */
	public static int charred(Entity e, int tint) {
		return GhostRiderRide.possessed(e) ? net.minecraft.util.FastColor.ARGB32.multiply(tint, CHAR) : tint;
	}

	static void render(WorldRenderContext ctx) {
		Minecraft mc = Minecraft.getInstance();
		if (ctx.consumers() == null || ctx.matrixStack() == null) {
			return;
		}
		float partial = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		for (Entity e : ctx.world().entitiesForRendering()) {
			if (!GhostRiderRide.possessed(e) || e.isInvisible() || e.distanceToSqr(ctx.camera().getPosition()) > 96 * 96) {
				continue;
			}
			boolean own = e == (mc.player == null ? null : mc.player.getVehicle()) && mc.options.getCameraType().isFirstPerson();
			draw(ctx, e, partial, own);
		}
	}

	private static void draw(WorldRenderContext ctx, Entity e, float partial, boolean own) {
		boolean cart = e instanceof AbstractMinecart;
		float[][] at = e instanceof Camel ? CAMEL : e instanceof AbstractHorse ? HORSE : cart ? CART : BOAT;
		float scale = e instanceof LivingEntity l ? l.getScale() * (e.getBbHeight() / l.getScale() < 1.55f && !(e instanceof Camel) ? 0.92f : 1f) : 1f;
		float yaw = e instanceof LivingEntity l ? Mth.rotLerp(partial, l.yBodyRotO, l.yBodyRot) : Mth.rotLerp(partial, e.yRotO, e.getYRot());
		if (cart) {
			yaw -= 90f; // (a minecart's own yaw runs across it)
		}
		boolean blue = e.getFirstPassenger() instanceof Player p && GhostRider.blue(p);
		Vec3 pos = e.getPosition(partial).subtract(ctx.camera().getPosition());
		Vec3 wind = e.position().subtract(e.xOld, e.yOld, e.zOld).scale(-0.9);
		float time = e.tickCount + partial, cos = Mth.cos(yaw * Mth.DEG_TO_RAD), sin = Mth.sin(yaw * Mth.DEG_TO_RAD);
		PoseStack stack = ctx.matrixStack();
		stack.pushPose();
		stack.translate(pos.x, pos.y, pos.z);
		stack.scale(-1f, -1f, 1f); // (a model's space, -y up, or the flames are lit from below)
		PoseStack.Pose pose = stack.last();
		VertexConsumer vc = GhostRiderFlames.flames(ctx.consumers(), blue);
		Vector3f cam = GhostRiderFlames.camera(pose);
		for (int i = 0; i < at.length; i++) {
			float[] f = at[i];
			float len = 1.35f * f[3] * scale * (0.85f + 0.15f * Mth.sin(time * 0.6f + i * 1.9f));
			if (own && f[1] > 0.4f) {
				len *= 0.45f; // (his own view over its neck stays clear)
			}
			Vector3f from = new Vector3f((f[0] * cos + f[2] * sin) * scale, -f[1] * scale, (-f[0] * sin + f[2] * cos) * scale);
			Vector3f rise = new Vector3f((float) -wind.x, -1f, (float) wind.z).normalize(len);
			GhostRiderFlames.tongue(vc, pose, from, GhostRiderFlames.across(from, rise, cam, 1.25f * f[4] * scale), rise, time, i + e.getId() % 7);
		}
		stack.popPose();
	}
}
