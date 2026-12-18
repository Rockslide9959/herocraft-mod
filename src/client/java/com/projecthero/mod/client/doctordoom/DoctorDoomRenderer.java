package com.projecthero.mod.client.doctordoom;

import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.beamclash.BeamClashClient;
import com.projecthero.mod.client.eyebeam.EyeBeamFx;
import com.projecthero.mod.doctordoom.entity.DoctorDoomEntity;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: Doctor Doom -- the player rig (wide arms) in the user's PlanetMinecraft skin ("Doctor Doom (Avengers: Doomsday)" by
 * M_X, planetminecraft.com/skin/doctor-doom-avengers-doomsday-7075602; the painted cape removed from the back, the real cape is
 * {@link DoomCapeLayer}), posed from his synced action. On top: green eyes at full brightness; the cracked mask from Fury (phase 4,
 * a second texture); the force-field dome; the gauntlet beam (the shared eye-beam look, from his right gauntlet); a gold aura as
 * God Emperor; time clones flicker.
 */
public final class DoctorDoomRenderer extends HumanoidMobRenderer<DoctorDoomEntity, DoctorDoomRenderer.Model> {
	static final ResourceLocation SKIN = ProjectHeroMod.id("textures/entity/doctor_doom/doctor_doom.png");
	static final ResourceLocation CRACKED = ProjectHeroMod.id("textures/entity/doctor_doom/doctor_doom_cracked.png");
	static final ResourceLocation GLOW = ProjectHeroMod.id("textures/entity/doctor_doom/doctor_doom_glow.png");
	static final ResourceLocation CRACKED_GLOW = ProjectHeroMod.id("textures/entity/doctor_doom/doctor_doom_cracked_glow.png");
	static final ResourceLocation WHITE = ProjectHeroMod.id("textures/entity/doctor_doom/white.png");
	// v0.18.8 looks (scratchpad/doctor_doom/make_doom_textures_v0188.js)
	static final ResourceLocation GOD = ProjectHeroMod.id("textures/entity/doctor_doom/doctor_doom_god.png");
	static final ResourceLocation GOD_GLOW = ProjectHeroMod.id("textures/entity/doctor_doom/doctor_doom_god_glow.png");
	static final ResourceLocation SORCERY_GLOW = ProjectHeroMod.id("textures/entity/doctor_doom/doctor_doom_sorcery_glow.png");
	static final ResourceLocation RIFT_GLOW = ProjectHeroMod.id("textures/entity/doctor_doom/doctor_doom_rift_glow.png");
	static final ResourceLocation D2099 = ProjectHeroMod.id("textures/entity/doctor_doom/doom_2099.png");
	static final ResourceLocation D2099_GLOW = ProjectHeroMod.id("textures/entity/doctor_doom/doom_2099_glow.png");
	static final ResourceLocation SORCERER = ProjectHeroMod.id("textures/entity/doctor_doom/doom_sorcerer.png");
	static final ResourceLocation SORCERER_GLOW = ProjectHeroMod.id("textures/entity/doctor_doom/doom_sorcerer_glow.png");
	/** v0.18.8: Doom's Wrath -- six red beams. */
	public static final EyeBeamFx.Style WRATH = new EyeBeamFx.Style(0xC81E1E, 0xFF3C2A, 0xFFA898, 0xFFF0F0, 0.12f, 0.04f,
			new DustParticleOptions(new Vector3f(1f, 0.3f, 0.2f), 0.8f), ParticleTypes.FLAME, 3f, 4f);
	/** His gauntlet beam: green. */
	public static final EyeBeamFx.Style BEAM = new EyeBeamFx.Style(0x1EC83A, 0x3CFF6A, 0xA8FFB8, 0xF0FFF0, 0.12f, 0.04f,
			new DustParticleOptions(new Vector3f(0.3f, 1f, 0.45f), 0.8f), ParticleTypes.GLOW, 3f, 4f);

	public DoctorDoomRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new Model(ctx.bakeLayer(ModelLayers.PLAYER)), 0.6f);
		addLayer(new DoomCapeLayer(this));
		addLayer(new Glow(this));
		addLayer(new Aura(this));
	}

	@Override
	public ResourceLocation getTextureLocation(DoctorDoomEntity e) {
		return switch (e.variant()) {
			case DoctorDoomEntity.V_2099 -> D2099;
			case DoctorDoomEntity.V_SORCERER -> SORCERER;
			default -> e.god() ? GOD : e.cracked() ? CRACKED : SKIN;
		};
	}

	/** v0.18.8: the full-bright layer for his look this phase. */
	static ResourceLocation glowFor(DoctorDoomEntity e) {
		return switch (e.variant()) {
			case DoctorDoomEntity.V_2099 -> D2099_GLOW;
			case DoctorDoomEntity.V_SORCERER -> SORCERER_GLOW;
			default -> e.god() ? GOD_GLOW : e.cracked() ? CRACKED_GLOW : e.phase() == 3 ? RIFT_GLOW : e.phase() == 2 ? SORCERY_GLOW : GLOW;
		};
	}

	@Override
	protected RenderType getRenderType(DoctorDoomEntity e, boolean visible, boolean translucent, boolean glowing) {
		if (e.isClone()) {
			return RenderType.entityTranslucent(getTextureLocation(e));
		}
		return super.getRenderType(e, visible, translucent, glowing);
	}

	@Override
	public void render(DoctorDoomEntity e, float yaw, float pt, PoseStack pose, MultiBufferSource buffers, int light) {
		// a time clone flickers: gone for a frame or two now and then
		if (e.isClone() && ((e.tickCount + e.getId() * 7) % 23) < 2) {
			return;
		}
		super.render(e, yaw, pt, pose, buffers, light);
		if (e.shieldUp()) {
			dome(e, pt, pose, buffers);
		}
		beam(e, pt);
		wrath(e, pt);
		if (!e.isClone() && e.action() != DoctorDoomEntity.DEFEATED) {
			if (e.variant() == DoctorDoomEntity.V_SORCERER || e.isMain() && e.phase() == 2 && !e.god()) {
				halo(e, pt, pose, buffers, e.variant() == DoctorDoomEntity.V_SORCERER ? 0xB070FF : 0x40FF70, false);
			} else if (e.god()) {
				halo(e, pt, pose, buffers, 0xFFD040, true);
			}
		}
	}

	/**
	 * v0.18.8: a ring of light behind his head -- the sorcerer's green rune halo (phase 2; violet on the Sorcerer Supreme), and as
	 * God Emperor a gold crown-halo with rays.
	 */
	private void halo(DoctorDoomEntity e, float pt, PoseStack pose, MultiBufferSource buffers, int rgb, boolean crown) {
		float t = e.tickCount + pt;
		float s = e.getScale();
		pose.pushPose();
		pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180f - Mth.rotLerp(pt, e.yBodyRotO, e.yBodyRot)));
		pose.translate(0, 1.72 * s, 0.3 * s);
		pose.mulPose(com.mojang.math.Axis.ZP.rotation(t * 0.02f));
		VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
		PoseStack.Pose p = pose.last();
		int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
		int a = (int) (150 + 60 * Mth.sin(t * 0.15f));
		float r0 = 0.42f * s, r1 = 0.5f * s;
		int n = 24;
		for (int i = 0; i < n; i++) {
			double a0 = Math.PI * 2 * i / n, a1 = Math.PI * 2 * (i + 1) / n;
			ring(vc, p, r0, r1, a0, a1, r, g, b, a);
			// rune ticks every third segment (green halo) or rays (the crown)
			if (i % 3 == 0) {
				float out = crown ? (i % 6 == 0 ? 0.95f : 0.72f) * s : 0.58f * s;
				ring(vc, p, r1, out, a0 + 0.05, a1 - 0.05, r, g, b, crown ? a : a / 2);
			}
		}
		pose.popPose();
	}

	private static void ring(VertexConsumer vc, PoseStack.Pose p, float r0, float r1, double a0, double a1, int r, int g, int b, int a) {
		float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
		hv(vc, p, c0 * r0, s0 * r0, r, g, b, a);
		hv(vc, p, c1 * r0, s1 * r0, r, g, b, a);
		hv(vc, p, c1 * r1, s1 * r1, r, g, b, a);
		hv(vc, p, c0 * r1, s0 * r1, r, g, b, a);
		// both faces
		hv(vc, p, c0 * r1, s0 * r1, r, g, b, a);
		hv(vc, p, c1 * r1, s1 * r1, r, g, b, a);
		hv(vc, p, c1 * r0, s1 * r0, r, g, b, a);
		hv(vc, p, c0 * r0, s0 * r0, r, g, b, a);
	}

	private static void hv(VertexConsumer vc, PoseStack.Pose p, float x, float y, int r, int g, int b, int a) {
		vc.addVertex(p, x, y, 0).setColor(r, g, b, a).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(p, 0, 0, 1);
	}

	/** v0.18.8: Doom's Wrath -- six red beams once the spokes fire (the wind-up's red lines are server particles). */
	private void wrath(DoctorDoomEntity e, float pt) {
		if (e.action() != DoctorDoomEntity.WRATH || BeamClashClient.hides(e)) {
			return;
		}
		float el = e.tickCount - e.actionStartTick() + pt;
		if (el < DoctorDoomEntity.WRATH_T || el > DoctorDoomEntity.WRATH_END) {
			return;
		}
		Vec3 from = e.getPosition(pt).add(0, 1.0, 0);
		var level = net.minecraft.client.Minecraft.getInstance().level;
		int k = 0;
		for (Vec3 d : e.wrathSpokes(el)) {
			EyeBeamFx.Hit hit = level == null ? EyeBeamFx.Hit.at(from.add(d.scale(DoctorDoomEntity.WRATH_REACH)))
					: EyeBeamFx.ray(level, e, from, d, DoctorDoomEntity.WRATH_REACH, false);
			Vec3 start = from.add(d.scale(0.5));
			Vec3 side = d.cross(new Vec3(0, 1, 0)).normalize().scale(0.06);
			EyeBeamFx.twinFrom(start.add(d.scale(k)), start.add(side), start.subtract(side), hit, WRATH, 3.6f, 1f);
			k++;
		}
	}

	private void dome(DoctorDoomEntity e, float pt, PoseStack pose, MultiBufferSource buffers) {
		float t = e.tickCount + pt;
		float r = 1.55f * e.getScale();
		pose.pushPose();
		pose.translate(0, 1.0 * e.getScale(), 0);
		VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
		int a = (int) (70 + 30 * Mth.sin(t * 0.25f));
		int lat = 10, lon = 16;
		PoseStack.Pose p = pose.last();
		for (int i = 0; i < lat; i++) {
			double th0 = Math.PI * i / lat, th1 = Math.PI * (i + 1) / lat;
			for (int j = 0; j < lon; j++) {
				double ph0 = Math.PI * 2 * j / lon + t * 0.01, ph1 = Math.PI * 2 * (j + 1) / lon + t * 0.01;
				int alpha = (i + j) % 2 == 0 ? a : (int) (a * 0.7);
				sv(vc, p, r, th0, ph0, alpha);
				sv(vc, p, r, th0, ph1, alpha);
				sv(vc, p, r, th1, ph1, alpha);
				sv(vc, p, r, th1, ph0, alpha);
			}
		}
		pose.popPose();
	}

	private static void sv(VertexConsumer vc, PoseStack.Pose p, float r, double th, double ph, int alpha) {
		float x = (float) (Math.sin(th) * Math.cos(ph)), y = (float) Math.cos(th), z = (float) (Math.sin(th) * Math.sin(ph));
		vc.addVertex(p, x * r, y * r, z * r).setColor(70, 255, 120, alpha).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0)
				.setNormal(p, x, y, z);
	}

	private void beam(DoctorDoomEntity e, float pt) {
		byte a = e.action();
		int el = e.tickCount - e.actionStartTick();
		boolean on = a == DoctorDoomEntity.BEAM && el >= DoctorDoomEntity.BEAM_CHARGE && el <= DoctorDoomEntity.BEAM_END
				|| a == DoctorDoomEntity.COMBO && el >= DoctorDoomEntity.COMBO_T && el <= DoctorDoomEntity.COMBO_END - 6;
		Vec3 aim = e.aim();
		if (!on || aim.lengthSqr() < 1.0e-4 || BeamClashClient.hides(e)) {
			return;
		}
		Vec3 hand = e.gauntlet(true);
		Vec3 lerp = new Vec3(Mth.lerp(pt, e.xo, e.getX()) - e.getX(), Mth.lerp(pt, e.yo, e.getY()) - e.getY(), Mth.lerp(pt, e.zo, e.getZ()) - e.getZ());
		hand = hand.add(lerp);
		Vec3 dir = aim.subtract(hand);
		if (dir.lengthSqr() < 1.0e-4) {
			return;
		}
		Vec3 side = dir.normalize().cross(new Vec3(0, 1, 0));
		side = side.lengthSqr() < 1.0e-4 ? new Vec3(0.05, 0, 0) : side.normalize().scale(0.05);
		EyeBeamFx.twinFrom(e.position(), hand.add(side), hand.subtract(side), EyeBeamFx.Hit.at(aim), BEAM, 3.2f, 1f);
	}

	/** The player rig, posed from his action. */
	public static final class Model extends PlayerModel<DoctorDoomEntity> {
		public Model(ModelPart root) {
			super(root, false);
		}

		@Override
		public void setupAnim(DoctorDoomEntity e, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
			super.setupAnim(e, limbSwing * 0.3f, limbSwingAmount * 0.3f, age, headYaw, headPitch);
			byte a = e.action();
			float el = e.tickCount - e.actionStartTick();
			float pitch = headPitch * Mth.DEG_TO_RAD;
			// hovering: legs together, toes down, a slow drift
			rightLeg.xRot = 0.12f + Mth.sin(age * 0.07f) * 0.04f;
			leftLeg.xRot = 0.05f + Mth.sin(age * 0.07f + 1f) * 0.04f;
			rightLeg.zRot = 0.03f;
			leftLeg.zRot = -0.03f;
			float forward = -Mth.HALF_PI + pitch;
			switch (a) {
				case DoctorDoomEntity.BEAM, DoctorDoomEntity.GRAB, DoctorDoomEntity.GRAB_HOLD, DoctorDoomEntity.STEAL -> {
					rightArm.xRot = forward;
					rightArm.yRot = -0.1f + head.yRot;
					leftArm.xRot = 0.1f;
					leftArm.zRot = -0.25f;
				}
				case DoctorDoomEntity.BOLTS, DoctorDoomEntity.COMBO, DoctorDoomEntity.STOLEN -> {
					rightArm.xRot = forward;
					leftArm.xRot = forward;
					rightArm.yRot = -0.25f + head.yRot;
					leftArm.yRot = 0.25f + head.yRot;
				}
				case DoctorDoomEntity.BIND, DoctorDoomEntity.DEMONS, DoctorDoomEntity.CLONES -> {
					float wave = Mth.sin(el * 0.4f) * 0.25f;
					rightArm.xRot = -1.2f + wave;
					leftArm.xRot = -1.2f - wave;
					rightArm.zRot = 0.5f;
					leftArm.zRot = -0.5f;
				}
				case DoctorDoomEntity.MISSILES, DoctorDoomEntity.BOTS, DoctorDoomEntity.SHIELD -> {
					rightArm.xRot = -0.3f;
					leftArm.xRot = -0.3f;
					rightArm.zRot = 0.9f;
					leftArm.zRot = -0.9f;
				}
				case DoctorDoomEntity.TRANSITION, DoctorDoomEntity.KNEEL, DoctorDoomEntity.STARFALL, DoctorDoomEntity.UNMAKE, DoctorDoomEntity.ARRIVE -> {
					// arms raised wide: "Doom wills it"
					rightArm.xRot = -2.6f + Mth.sin(age * 0.2f) * 0.05f;
					leftArm.xRot = -2.6f - Mth.sin(age * 0.2f) * 0.05f;
					rightArm.zRot = 0.45f;
					leftArm.zRot = -0.45f;
					head.xRot = -0.35f;
				}
				case DoctorDoomEntity.REPULSE -> {
					// both palms out, pushing
					rightArm.xRot = forward;
					leftArm.xRot = forward;
					rightArm.yRot = -0.05f + head.yRot;
					leftArm.yRot = 0.05f + head.yRot;
					rightArm.zRot = 0.15f;
					leftArm.zRot = -0.15f;
				}
				case DoctorDoomEntity.ORBITAL -> {
					// one gauntlet raised to the sky, calling the strike down
					rightArm.xRot = -3.0f;
					rightArm.zRot = 0.15f;
					leftArm.xRot = -0.2f;
					leftArm.zRot = -0.5f;
					head.xRot = -0.5f;
				}
				case DoctorDoomEntity.BANDS, DoctorDoomEntity.HEX, DoctorDoomEntity.GATE -> {
					// sorcery: hands circling in front of the chest
					float wave = Mth.sin(el * 0.35f) * 0.3f;
					rightArm.xRot = -1.4f + wave;
					leftArm.xRot = -1.4f - wave;
					rightArm.yRot = -0.4f;
					leftArm.yRot = 0.4f;
					if (a == DoctorDoomEntity.GATE) {
						rightArm.xRot = -2.2f + wave * 0.5f;
						leftArm.xRot = -2.2f - wave * 0.5f;
						rightArm.zRot = 0.7f;
						leftArm.zRot = -0.7f;
						head.xRot = -0.3f;
					}
				}
				case DoctorDoomEntity.LANCE -> {
					rightArm.xRot = forward;
					rightArm.yRot = head.yRot;
					leftArm.xRot = 0.6f;
					leftArm.zRot = -0.2f;
				}
				case DoctorDoomEntity.INCURSION -> {
					// both hands clenched forward, dragging another world in
					float pull = Mth.clamp(el / (float) DoctorDoomEntity.INCURSION_HIT, 0f, 1f);
					rightArm.xRot = forward + pull * 0.6f;
					leftArm.xRot = forward + pull * 0.6f;
					rightArm.zRot = 0.35f;
					leftArm.zRot = -0.35f;
				}
				case DoctorDoomEntity.WRATH -> {
					// arms flung wide (the spokes leave his chest)
					rightArm.xRot = -0.1f;
					leftArm.xRot = -0.1f;
					rightArm.zRot = Mth.HALF_PI + 0.1f;
					leftArm.zRot = -Mth.HALF_PI - 0.1f;
					head.xRot = -0.15f;
				}
				case DoctorDoomEntity.JUDGEMENT -> {
					float k = Mth.clamp(el / (float) DoctorDoomEntity.JUDGE_T, 0f, 1f);
					rightArm.xRot = -1.0f - k * 2.0f;
					leftArm.xRot = -1.0f - k * 2.0f;
					rightArm.zRot = 0.25f;
					leftArm.zRot = -0.25f;
					head.xRot = -0.45f * k;
				}
				case DoctorDoomEntity.TELEPORT -> {
					rightArm.xRot = -1.9f;
					leftArm.xRot = 0.3f;
				}
				case DoctorDoomEntity.STAGGER -> {
					rightArm.xRot = 0.5f;
					leftArm.xRot = 0.5f;
					rightArm.zRot = 0.4f;
					leftArm.zRot = -0.4f;
					head.xRot = 0.5f;
				}
				case DoctorDoomEntity.DEFEATED -> {
					rightArm.xRot = 0.2f;
					leftArm.xRot = -0.6f;
					head.xRot = 0.7f;
					rightLeg.xRot = -1.2f;
					leftLeg.xRot = 0.3f;
				}
				default -> {
					// idle: one hand at the hip, cape arm loose
					rightArm.xRot = 0.05f + Mth.sin(age * 0.06f) * 0.04f;
					leftArm.xRot = -0.15f;
					leftArm.zRot = -0.35f;
				}
			}
			hat.copyFrom(head);
			rightSleeve.copyFrom(rightArm);
			leftSleeve.copyFrom(leftArm);
			rightPants.copyFrom(rightLeg);
			leftPants.copyFrom(leftLeg);
			jacket.copyFrom(body);
		}
	}

	/** His eyes at full brightness (and the crack's red glow in Fury). */
	static final class Glow extends RenderLayer<DoctorDoomEntity, Model> {
		Glow(RenderLayerParent<DoctorDoomEntity, Model> parent) {
			super(parent);
		}

		@Override
		public void render(PoseStack pose, MultiBufferSource buffers, int light, DoctorDoomEntity e, float limbSwing, float limbSwingAmount, float pt,
				float age, float headYaw, float headPitch) {
			if (e.action() == DoctorDoomEntity.DEFEATED) {
				return;
			}
			VertexConsumer vc = buffers.getBuffer(RenderType.eyes(glowFor(e)));
			// phase 3: the rift static flickers
			int c = 0xFFFFFFFF;
			if (e.isMain() && e.phase() == 3 && !e.cracked()) {
				int f = (int) (age * 3 + e.getId()) % 7;
				c = f < 2 ? 0x60FFFFFF : 0xFFFFFFFF;
			}
			getParentModel().renderToBuffer(pose, vc, 0xF000F0, OverlayTexture.NO_OVERLAY, c);
		}
	}

	/** God Emperor: a gold shell of light. A clone: a faint green one. */
	static final class Aura extends RenderLayer<DoctorDoomEntity, Model> {
		Aura(RenderLayerParent<DoctorDoomEntity, Model> parent) {
			super(parent);
		}

		@Override
		public void render(PoseStack pose, MultiBufferSource buffers, int light, DoctorDoomEntity e, float limbSwing, float limbSwingAmount, float pt,
				float age, float headYaw, float headPitch) {
			boolean god = e.god();
			boolean exposed = e.exposed();
			// v0.18.8: phase 3 -- a violet after-image jitters around him (the multiverse bleeding through)
			boolean rift = e.isMain() && e.phase() == 3 && !e.isClone() && !e.cracked();
			if (!god && !e.isClone() && !exposed && !rift) {
				return;
			}
			float pulse = 0.5f + 0.5f * Mth.sin((age + pt) * (exposed ? 0.6f : 0.2f));
			int alpha;
			int color;
			if (exposed) {
				// Exposed: a bright flickering white-gold shell -- hit him now
				alpha = (int) (60 + pulse * 70);
				color = (alpha << 24) | 0xFFF2B0;
			} else if (rift) {
				alpha = (int) (28 + pulse * 30);
				color = (alpha << 24) | 0xB070FF;
			} else {
				alpha = (int) ((god ? 70 : 50) + pulse * 40);
				color = god ? (alpha << 24) | 0xFFD040 : (alpha << 24) | 0x40FF70;
			}
			pose.pushPose();
			if (rift) {
				float j = (float) Math.floorMod((int) (age / 3) * 31 + e.getId(), 9) - 4;
				pose.translate(j * 0.025f, 0, (4 - Math.abs(j)) * 0.02f);
			}
			pose.scale(1.08f, 1.04f, 1.08f);
			pose.translate(0, -0.03f, 0);
			VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
			getParentModel().renderToBuffer(pose, vc, 0xF000F0, OverlayTexture.NO_OVERLAY, color);
			pose.popPose();
		}
	}
}
