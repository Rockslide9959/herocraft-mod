package com.projecthero.mod.client.doctordoom;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.moonknight.MoonKnightCapeLayer;
import com.projecthero.mod.doctordoom.entity.DoctorDoomEntity;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: Doctor Doom's cloth cape -- a real 3D cape on the player model (the skin's painted cape was removed from the back).
 * The cloth is the shared cape mesh ({@link MoonKnightCapeLayer#drawCape}, the same one the Superman and Thor capes use) with a
 * collar over the shoulders. It moves like the flying capes ({@code FlowingCapeLayer}), driven by his own motion since he is a
 * mob: hovering it hangs and sways, moving it streams back against the wind, climbing/dropping it lifts/falls, turning swings it
 * out to the side (it lags the turn), and during his big moves (phase changes, ultimates, the power steal, summons, his entrance)
 * it <b>billows</b> -- lifted and rippling hard.
 */
public final class DoomCapeLayer extends RenderLayer<DoctorDoomEntity, DoctorDoomRenderer.Model> {
	static final ResourceLocation CAPE = ProjectHeroMod.id("textures/entity/doctor_doom/cape.png");
	// v0.18.8: the cape in each look (scratchpad/doctor_doom/make_doom_textures_v0188.js)
	static final ResourceLocation CAPE_RIFT = ProjectHeroMod.id("textures/entity/doctor_doom/cape_rift.png");
	static final ResourceLocation CAPE_GOD = ProjectHeroMod.id("textures/entity/doctor_doom/cape_god.png");
	static final ResourceLocation CAPE_2099 = ProjectHeroMod.id("textures/entity/doctor_doom/cape_2099.png");
	static final ResourceLocation CAPE_SORCERER = ProjectHeroMod.id("textures/entity/doctor_doom/cape_sorcerer.png");
	private static final double GRAVITY = 0.2;
	private static final float MIN_SWING = 6f, MAX_SWING = 125f;

	/** Per entity id: {swing, side, last nanos, billow}. Cleared when it grows (entities come and go). */
	private final Map<Integer, double[]> ease = new ConcurrentHashMap<>();

	public DoomCapeLayer(RenderLayerParent<DoctorDoomEntity, DoctorDoomRenderer.Model> parent) {
		super(parent);
	}

	public static boolean billows(DoctorDoomEntity e) {
		byte a = e.action();
		return a == DoctorDoomEntity.TRANSITION || a == DoctorDoomEntity.KNEEL || a == DoctorDoomEntity.STARFALL || a == DoctorDoomEntity.UNMAKE
				|| a == DoctorDoomEntity.STEAL || a == DoctorDoomEntity.DEMONS || a == DoctorDoomEntity.CLONES || a == DoctorDoomEntity.ARRIVE
				|| a == DoctorDoomEntity.STOLEN || a == DoctorDoomEntity.SHIELD || DoctorDoomEntity.isSetPiece(a);
	}

	static ResourceLocation capeFor(DoctorDoomEntity e) {
		return switch (e.variant()) {
			case DoctorDoomEntity.V_2099 -> CAPE_2099;
			case DoctorDoomEntity.V_SORCERER -> CAPE_SORCERER;
			default -> e.god() ? CAPE_GOD : e.phase() == 3 && !e.cracked() ? CAPE_RIFT : CAPE;
		};
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, DoctorDoomEntity e, float limbSwing, float limbSwingAmount, float pt,
			float age, float headYaw, float headPitch) {
		if (e.isInvisible()) {
			return;
		}
		if (ease.size() > 128) {
			ease.clear();
		}
		float time = age + pt;
		double[] s = ease.computeIfAbsent(e.getId(), k -> new double[] { 10, 0, System.nanoTime(), 0 });
		double dt = Math.min(0.2, (System.nanoTime() - s[2]) / 1.0e9);
		s[2] = System.nanoTime();

		double vx = e.getX() - e.xo, vy = e.getY() - e.yo, vz = e.getZ() - e.zo;
		float yaw = Mth.rotLerp(pt, e.yBodyRotO, e.yBodyRot) * Mth.DEG_TO_RAD;
		double forward = -vx * Mth.sin(yaw) + vz * Mth.cos(yaw);
		double speed = Math.sqrt(vx * vx + vy * vy + vz * vz);
		// against the wind of his flight, plus a slow idle sway
		float world = (float) Math.toDegrees(Math.atan2(Math.max(0, forward), GRAVITY + Math.max(-0.15, vy)));
		float sway = Mth.sin(time * 0.08f) * 3f + Mth.sin(time * 0.21f + 1.1f) * 1.5f;
		float flap = (Mth.sin(time * 1.7f) * 2.5f + Mth.sin(time * 2.9f + 1.3f) * 1.5f) * (float) Mth.clamp(speed * 2, 0, 1);
		// billow during the big moves
		s[3] += ((billows(e) ? 1 : 0) - s[3]) * (1.0 - Math.exp(-dt * 5.0));
		float billow = (float) s[3] * (38f + Mth.sin(time * 0.9f) * 12f + Mth.sin(time * 2.3f) * 6f);
		float target = Mth.clamp(world + sway + flap + billow + 4f, MIN_SWING, MAX_SWING);
		s[0] += (target - s[0]) * (1.0 - Math.exp(-dt * 8.0));
		// turning: it lags behind and swings out to the far side
		float turn = Mth.wrapDegrees(e.yBodyRot - e.yBodyRotO);
		float sideTarget = Mth.clamp(-turn * 2.5f, -35f, 35f) + (float) s[3] * Mth.sin(time * 0.6f) * 10f;
		s[1] += (sideTarget - s[1]) * (1.0 - Math.exp(-dt * 6.0));

		float swing = (float) s[0], side = (float) s[1];
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(capeFor(e)));
		pose.pushPose();
		pose.translate(0f, -0.035f, 0.195f);
		drawCollar(vc, pose.last(), light);
		pose.mulPose(Axis.XP.rotationDegrees(swing));
		pose.mulPose(Axis.ZP.rotationDegrees(side / 2f));
		pose.mulPose(Axis.YP.rotationDegrees(-side / 2f));
		MoonKnightCapeLayer.drawCape(vc, pose.last(), light, 0.0, time, Math.max(speed, s[3] * 0.4), true);
		pose.popPose();
	}

	/** The cape's top edge carried forward over the tops of the shoulders (as {@code FlowingCapeLayer} does). */
	private static void drawCollar(VertexConsumer vc, PoseStack.Pose pose, int light) {
		Vec3[] back = MoonKnightCapeLayer.section(0.0, 0.0, 0.0);
		int n = back.length;
		for (int i = 0; i < n - 1; i++) {
			Vec3 b0 = back[i], b1 = back[i + 1];
			Vec3 f0 = new Vec3(b0.x * 0.6, -0.002, -0.19), f1 = new Vec3(b1.x * 0.6, -0.002, -0.19);
			float u0 = (float) i / (n - 1) * 0.5f, u1 = (float) (i + 1) / (n - 1) * 0.5f;
			MoonKnightCapeLayer.quad(vc, pose, light, f0, f1, b1, b0, u0, 0f, u1, 0.03f);
		}
	}
}
