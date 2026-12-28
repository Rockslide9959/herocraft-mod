package com.projecthero.mod.client.ironman.nanite;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.nanite.NaniteForm;
import com.projecthero.mod.ironman.suit.EraFour;

import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Era IV: what a nanotech suit has formed ({@link NaniteForm}) and the chest unit it lives in. A handful of plain boxes that
 * grow out of the arm or the boots -- no particles, no textures made at run time, so a weapon costs no more to draw than a held item.
 * On the body for every viewer, on the first-person arm for the wearer; the grapple's line and the spikes stand in the world.
 */
public final class NaniteFormLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	private static final ResourceLocation WHITE = ProjectHeroMod.id("textures/entity/mutation/white.png");
	private static final float PX = 1f / 16f;
	private static final int FULL = LightTexture.FULL_BRIGHT;
	private static final int SPIKES = 22;
	/** Thrown shields in flight: owner -> { start tick, where this flight began, where it goes }. Emptied as soon as none is out. */
	private static final java.util.Map<java.util.UUID, Object[]> DISC_AT = new java.util.HashMap<>();

	/** Plate, darker plate, light. */
	private record Look(int plate, int dark, int glow) {
	}

	private static final Look EXTREMIS = new Look(0xC9A24A, 0x3A3436, 0xFFB050);
	private static final Look BLEEDING_EDGE = new Look(0x9A1A16, 0x4A4A52, 0x7FE4FF);
	private static final Look ENDO_SYM = new Look(0xC4D2E0, 0x343A44, 0xE8FBFF);
	private static final Look MODEL_PRIME = new Look(0xE0AC50, 0x7A1430, 0x35E8FF);
	private static final Look GODKILLER = new Look(0x3A3A40, 0x18181C, 0xFFD020);

	private NaniteFormLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	public static void initialize() {
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof PlayerRenderer pr) {
				helper.register(new NaniteFormLayer(pr));
			}
		});
		WorldRenderEvents.AFTER_ENTITIES.register(ctx -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc.level == null || ctx.consumers() == null || ctx.matrixStack() == null) {
				return;
			}
			float partial = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
			Vec3 cam = ctx.camera().getPosition();
			for (AbstractClientPlayer p : mc.level.players()) {
				NaniteForm f = NaniteForm.of(p);
				if (f.kind() != NaniteForm.DISC) {
					DISC_AT.remove(p.getUUID());
				}
				if (f.kind() == NaniteForm.GRAPPLE || f.kind() == NaniteForm.SPIKES || f.kind() == NaniteForm.ANCHOR || f.kind() == NaniteForm.LASH
						|| f.kind() == NaniteForm.CAGE || f.kind() == NaniteForm.DISC) {
					world(p, f, ctx.matrixStack().last().pose(), ctx.consumers(), cam, partial);
				}
			}
		});
	}

	private static Look look(String suit) {
		return switch (suit == null ? "" : suit) {
			case EraFour.BLEEDING_EDGE -> BLEEDING_EDGE;
			case EraFour.ENDO_SYM -> ENDO_SYM;
			case EraFour.MODEL_PRIME -> MODEL_PRIME;
			case EraFour.GODKILLER -> GODKILLER;
			default -> EXTREMIS;
		};
	}

	/** Weapons that form on both arms. */
	private static boolean twoArms(int kind) {
		return kind == NaniteForm.HAMMERS || kind == NaniteForm.ENERGY_BLADES || kind == NaniteForm.LASH || kind == NaniteForm.ARSENAL;
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limbSwing, float limbSwingAmount,
			float partial, float age, float headYaw, float headPitch) {
		if (p.isInvisible() || p.isSpectator()) {
			return;
		}
		PlayerModel<AbstractClientPlayer> model = getParentModel();
		if (NaniteView.unit(p) && model.body.visible) {
			pose.pushPose();
			model.body.translateAndRotate(pose);
			unit(pose, buffers, light, look(IronManArmor.wornSuitId(p)), age);
			pose.popPose();
		}
		NaniteForm f = NaniteForm.of(p);
		if (f.kind() == NaniteForm.NONE) {
			return;
		}
		float grown = f.grown(p.level().getGameTime() + partial);
		if (grown <= 0f) {
			return;
		}
		Look l = look(IronManArmor.wornSuitId(p));
		if (f.kind() == NaniteForm.CLAMPS || f.kind() == NaniteForm.WAVE) {
			for (ModelPart leg : new ModelPart[] { model.rightLeg, model.leftLeg }) {
				pose.pushPose();
				leg.translateAndRotate(pose);
				if (f.kind() == NaniteForm.WAVE) {
					wave(pose, buffers, light, l, grown, age);
				} else {
					clamp(pose, buffers, light, l, grown);
				}
				pose.popPose();
			}
			return;
		}
		pose.pushPose();
		model.body.translateAndRotate(pose);
		back(pose, buffers, light, f.kind(), l, grown);
		pose.popPose();
		pose.pushPose();
		model.rightArm.translateAndRotate(pose);
		arm(pose, buffers, light, f.kind(), l, grown);
		pose.popPose();
		if (twoArms(f.kind())) {
			pose.pushPose();
			model.leftArm.translateAndRotate(pose);
			pose.translate(2 * PX, 0, 0); // (the left arm's middle is x +1, the right one's -1)
			arm(pose, buffers, light, f.kind(), l, grown);
			pose.popPose();
		}
	}

	/** The formed weapon on the first-person arm; {@code pose} is already the arm's own space. */
	public static void firstPerson(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, boolean right, float partial) {
		NaniteForm f = NaniteForm.of(p);
		String suit = IronManArmor.wornSuitId(p);
		if (!right && !twoArms(f.kind()) || f.kind() == NaniteForm.NONE || !EraFour.is(suit)) {
			return;
		}
		float grown = f.grown(p.level().getGameTime() + partial);
		if (grown > 0f) {
			pose.pushPose();
			pose.translate(right ? 0 : 2 * PX, 0, 0);
			arm(pose, buffers, light, f.kind(), look(suit), grown);
			pose.popPose();
		}
	}

	/** In right-arm space: the arm is x -3..1, its fist ends at y 10. */
	private static void arm(PoseStack pose, MultiBufferSource buffers, int light, int kind, Look l, float k) {
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
		switch (kind) {
			case NaniteForm.BLADE -> {
				box(pose, vc, -3.6f, 5f, -2.6f, 1.6f, 9.5f, 2.6f, l.dark, light);
				float len = 24f * k;
				for (int i = 0; i < 4; i++) { // four lengths, each narrower
					float a = 9.5f + len * i / 4f, b = 9.5f + len * (i + 1) / 4f, half = 2.4f - i * 0.6f;
					box(pose, vc, -1.35f, a, -half, -0.65f, b, half, l.plate, light);
					box(pose, vc, -1.2f, a, -half - 0.35f, -0.8f, b, -half, l.glow, FULL);
				}
			}
			case NaniteForm.RAM -> {
				float w = 3.4f + 2.6f * k, end = 10f + 9f * k;
				box(pose, vc, -1f - w * 0.8f, 3f, -w * 0.8f, -1f + w * 0.8f, 8f, w * 0.8f, l.dark, light);
				box(pose, vc, -1f - w, 8f, -w, -1f + w, end, w, l.plate, light);
				box(pose, vc, -1f - w * 0.7f, end, -w * 0.7f, -1f + w * 0.7f, end + 1.6f, w * 0.7f, l.dark, light);
				for (int s = -1; s <= 1; s += 2) {
					box(pose, vc, -1f + s * (w + 0.1f) - 0.2f, 9f, -0.7f, -1f + s * (w + 0.1f) + 0.2f, end - 1f, 0.7f, l.glow, FULL);
				}
			}
			case NaniteForm.GRAPPLE -> {
				box(pose, vc, -3.4f, 5.5f, -2.4f, 1.4f, 9f, 2.4f, l.dark, light);
				box(pose, vc, -1.9f, 9f, -0.9f, -0.1f, 10.8f, 0.9f, l.glow, FULL);
			}
			case NaniteForm.HAMMERS -> {
				float w = 2.6f + 2.4f * k;
				box(pose, vc, -2.2f, 8f, -1.2f, 0.2f, 13f, 1.2f, l.dark, light);
				box(pose, vc, -1f - w * 0.75f, 12f, -w, -1f + w * 0.75f, 12f + 7f * k, w, l.plate, light);
				box(pose, vc, -1f - w * 0.85f, 14f, -w * 1.12f, -1f + w * 0.85f, 14f + 3f * k, w * 1.12f, l.dark, light);
				box(pose, vc, -1f - w * 0.9f, 15f, -0.6f, -1f + w * 0.9f, 15f + k, 0.6f, l.glow, FULL);
			}
			case NaniteForm.ARSENAL -> {
				box(pose, vc, -3.8f, 4f, -2.8f, 1.8f, 10.4f, 2.8f, l.dark, light);
				for (int i = 0; i < 4; i++) {
					float x = -2.7f + (i % 2) * 2.4f, z = -1.9f + (i / 2) * 2.4f;
					box(pose, vc, x, 10.4f, z, x + 1.4f, 10.4f + 4f * k, z + 1.4f, l.plate, light);
					box(pose, vc, x + 0.3f, 10.4f + 4f * k, z + 0.3f, x + 1.1f, 10.6f + 4f * k, z + 1.1f, l.glow, FULL);
				}
			}
			case NaniteForm.LANCE -> {
				box(pose, vc, -3.8f, 6f, -2.8f, 1.8f, 11f, 2.8f, l.dark, light);
				float len = 34f * k;
				for (int i = 0; i < 5; i++) {
					float a = 11f + len * i / 5f, b = 11f + len * (i + 1) / 5f, h = 2.1f - i * 0.42f;
					box(pose, vc, -1f - h, a, -h, -1f + h, b, h, i % 2 == 0 ? l.plate : l.dark, light);
				}
				box(pose, vc, -1.3f, 11f + len, -0.3f, -0.7f, 13f + len, 0.3f, l.glow, FULL);
			}
			case NaniteForm.WHIP, NaniteForm.LASH -> {
				int links = kind == NaniteForm.WHIP ? 14 : 10;
				for (int i = 0; i < links; i++) { // it curls towards its tip
					float t = i / (float) links, a = 10f + i * 3.4f * k, bend = Mth.sin(t * 5f) * 3.2f * k, h = (kind == NaniteForm.WHIP ? 0.95f : 1.5f) * (1.1f - t * 0.7f);
					box(pose, vc, -1f - h + bend, a, -h, -1f + h + bend, a + 2.9f, h, i % 3 == 2 ? l.glow : i % 2 == 0 ? l.plate : l.dark, i % 3 == 2 ? FULL : light);
				}
			}
			case NaniteForm.ENERGY_BLADES -> {
				box(pose, vc, -3.4f, 6f, -2.5f, 1.4f, 9.6f, 2.5f, l.dark, light);
				box(pose, vc, -1.4f, 9.6f, -1.7f, -0.6f, 9.6f + 17f * k, 1.7f, l.glow, FULL);
				box(pose, vc, -1.25f, 9.6f + 17f * k, -0.8f, -0.75f, 9.6f + 20f * k, 0.8f, l.glow, FULL);
				box(pose, vc, -1.15f, 10f, -1.0f, -0.85f, 9.6f + 18f * k, 1.0f, 0xFFFFFF, FULL);
			}
			case NaniteForm.FIST -> {
				float w = 3f + 6f * k, top = 6f, end = top + 5f + 13f * k;
				box(pose, vc, -1f - w * 0.7f, top - 2f, -w * 0.7f, -1f + w * 0.7f, top + 4f, w * 0.7f, l.dark, light);
				box(pose, vc, -1f - w, top + 4f, -w, -1f + w, end, w, l.plate, light);
				for (int i = 0; i < 4; i++) { // the knuckles
					float z = -w + w * 0.5f * i;
					box(pose, vc, -1f - w * 0.95f, end, z + 0.25f, -1f + w * 0.55f, end + 2.6f * k, z + w * 0.5f - 0.25f, l.dark, light);
					box(pose, vc, -1f - w * 0.5f, end + 2.6f * k, z + w * 0.17f, -1f, end + 2.9f * k, z + w * 0.33f, l.glow, FULL);
				}
				box(pose, vc, -1f - w - 0.15f, top + 6f, -w * 0.4f, -1f + w + 0.15f, end - 2f, w * 0.4f, l.glow, FULL);
			}
			case NaniteForm.GREATSWORD -> {
				box(pose, vc, -1.7f, 8f, -1f, -0.3f, 14f, 1f, l.dark, light);
				box(pose, vc, -2f, 13f, -5f, 0f, 14.6f, 5f, l.plate, light);
				box(pose, vc, -1.5f, 14.6f, -2.6f, -0.5f, 14.6f + 32f * k, 2.6f, l.glow, FULL);
				box(pose, vc, -1.3f, 14.6f + 32f * k, -1.4f, -0.7f, 14.6f + 37f * k, 1.4f, l.glow, FULL);
				box(pose, vc, -1.6f, 14.6f, -0.8f, -0.4f, 14.6f + 30f * k, 0.8f, 0xFFFFF0, FULL);
			}
			default -> {
			}
		}
	}

	/** In body space (neck y 0, waist y 12, front z -2): wings, shoulder cannons, the ring of the Godkiller Beam. */
	private static void back(PoseStack pose, MultiBufferSource buffers, int light, int kind, Look l, float k) {
		if (kind != NaniteForm.WINGS && kind != NaniteForm.CANNONS && kind != NaniteForm.ARSENAL && kind != NaniteForm.GOD_BEAM) {
			return;
		}
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
		for (int s = -1; s <= 1; s += 2) {
			if (kind == NaniteForm.WINGS) {
				for (int i = 0; i < 4; i++) { // four feathers a side, each a thin blade
					float y = 1f + i * 2.4f, out = (18f - i * 3f) * k;
					side(pose, vc, s, 2f, y, 2.6f + i * 0.2f, 2f + out, y + 1.9f, 3.1f + i * 0.2f, i % 2 == 0 ? l.plate : l.dark, light);
					side(pose, vc, s, 2f, y + 1.9f, 2.65f + i * 0.2f, 2f + out, y + 2.2f, 3.05f + i * 0.2f, l.glow, FULL);
				}
			} else if (kind == NaniteForm.GOD_BEAM) {
				float r = 3f + 5f * k;
				box(pose, vc, -r, 3.5f + s * r - 0.6f, -4.6f, r, 3.5f + s * r + 0.6f, -3.6f, l.plate, light);
				box(pose, vc, s * r - 0.6f, 3.5f - r, -4.6f, s * r + 0.6f, 3.5f + r, -3.6f, l.plate, light);
				box(pose, vc, s * r * 0.7f - 0.4f, 3.5f - r * 0.7f, -5f, s * r * 0.7f + 0.4f, 3.5f + r * 0.7f, -4.4f, l.glow, FULL);
			} else {
				side(pose, vc, s, 3.4f, -4.6f * k, -2f, 7f, 0.2f, 3f, l.dark, light);
				side(pose, vc, s, 4f, -4f * k, -2f - 6f * k, 6.4f, -1.2f * k, -2f, l.plate, light);
				side(pose, vc, s, 4.5f, -3.4f * k, -2.3f - 6f * k, 5.9f, -1.8f * k, -2f - 6f * k, l.glow, FULL);
			}
		}
	}

	/** A box given for the left side ({@code s} 1), or its mirror image. */
	private static void side(PoseStack pose, VertexConsumer vc, int s, float x0, float y0, float z0, float x1, float y1, float z1, int rgb, int light) {
		box(pose, vc, s > 0 ? x0 : -x1, y0, z0, s > 0 ? x1 : -x0, y1, z1, rgb, light);
	}

	/** In leg space: the leg melts into a running puddle. */
	private static void wave(PoseStack pose, MultiBufferSource buffers, int light, Look l, float k, float age) {
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
		for (int i = 0; i < 4; i++) {
			float r = 2.3f + (i + 1) * 0.8f * k, y = 6f + i * 1.5f, sway = Mth.sin(age * 0.9f + i) * 0.6f * k;
			box(pose, vc, -r + sway, y, -r, r + sway, y + 1.5f, r + 1.5f * i * k, i == 3 ? l.dark : l.plate, light);
		}
	}

	/** In leg space: the foot ends at y 12. */
	private static void clamp(PoseStack pose, MultiBufferSource buffers, int light, Look l, float k) {
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
		float r = 2.4f + 1.4f * k;
		box(pose, vc, -r, 10.4f, -r, r, 12f, r, l.dark, light);
		box(pose, vc, -2.6f, 7.5f, -2.6f, 2.6f, 10.4f, 2.6f, l.plate, light);
		for (int s = -1; s <= 1; s += 2) {
			box(pose, vc, s * r - 0.5f, 9.6f, -0.8f, s * r + 0.5f, 12f, 0.8f, l.plate, light);
			box(pose, vc, -0.8f, 9.6f, s * r - 0.5f, 0.8f, 12f, s * r + 0.5f, l.plate, light);
		}
		box(pose, vc, -2.7f, 8.6f, -2.7f, 2.7f, 9.1f, 2.7f, l.glow, FULL);
	}

	/** The chest unit: a flat housing with a bright core, on the sternum. */
	private static void unit(PoseStack pose, MultiBufferSource buffers, int light, Look l, float age) {
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
		box(pose, vc, -1.9f, 1.7f, -2.9f, 1.9f, 4.9f, -2.2f, l.dark, light);
		box(pose, vc, -1.4f, 1.3f, -2.8f, 1.4f, 5.3f, -2.2f, l.plate, light);
		box(pose, vc, -0.9f, 2.4f, -3.1f, 0.9f, 4.2f, -2.8f, Mth.sin(age * 0.12f) > 0 ? l.glow : 0xFFD890, FULL);
	}

	// ------------------------------------------------------------------ in the world

	/** Where {@code p}'s right ({@code s} 1) or left (-1) hand is, about. */
	private static Vec3 hand(AbstractClientPlayer p, float partial, int s) {
		boolean own = p == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson();
		Vec3 look = p.getViewVector(partial), side = look.cross(new Vec3(0, 1, 0));
		side = (side.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : side.normalize()).scale(s);
		return own ? p.getEyePosition(partial).add(look.scale(0.6)).add(side.scale(0.35)).add(0, -0.3, 0)
				: p.getPosition(partial).add(0, 1.2, 0).add(side.scale(0.4)).add(look.scale(0.5));
	}

	private static void hoop(VertexConsumer q, Matrix4f m, Vec3 c, Vec3 u, Vec3 v, double r, double half, int rgb) {
		for (int i = 0; i < 16; i++) {
			double a = Math.PI * i / 8, b = Math.PI * (i + 1) / 8;
			beam(q, m, c.add(u.scale(Math.cos(a) * r)).add(v.scale(Math.sin(a) * r)), c.add(u.scale(Math.cos(b) * r)).add(v.scale(Math.sin(b) * r)), half, rgb);
		}
	}

	/** Two whips of liquid metal from the hands to {@code at}, waving. */
	private static void lash(AbstractClientPlayer p, NaniteForm f, Matrix4f m, VertexConsumer q, Vec3 cam, float partial, float grown, Look l) {
		double age = p.level().getGameTime() - f.start() + partial;
		for (int s = -1; s <= 1; s += 2) {
			Vec3 a = hand(p, partial, s), d = f.at().subtract(a), side = d.cross(new Vec3(0, 1, 0));
			side = side.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : side.normalize();
			Vec3 last = a;
			for (int i = 1; i <= 12; i++) {
				double t = i / 12.0, w = Math.sin(t * Math.PI);
				Vec3 at = a.add(d.scale(t * grown)).add(side.scale(s * w * (0.7 + 0.25 * Math.sin(t * 9 - age * 0.9)))).add(0, w * 0.35 * Math.cos(t * 7 - age * 0.8), 0);
				beam(q, m, last.subtract(cam), at.subtract(cam), 0.13 - 0.09 * t, i % 3 == 0 ? l.glow : l.plate);
				last = at;
			}
		}
	}

	/** Bars and hoops of hard light round whatever is caught at {@code at}. */
	private static void cage(AbstractClientPlayer p, NaniteForm f, Matrix4f m, VertexConsumer q, Vec3 cam, float partial, float grown, Look l) {
		double r = 0.9, h = 2.2;
		net.minecraft.world.entity.LivingEntity in = null;
		for (var e : p.level().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new net.minecraft.world.phys.AABB(f.at(), f.at()).inflate(1.0), e -> e != p)) {
			if (in == null || e.distanceToSqr(f.at()) < in.distanceToSqr(f.at())) {
				in = e;
			}
		}
		Vec3 foot = f.at();
		if (in != null) {
			r = in.getBbWidth() * 0.6 + 0.5;
			h = in.getBbHeight() + 0.3;
			foot = in.getPosition(partial);
		}
		foot = foot.subtract(cam).add(0, 0.05, 0);
		double turn = (p.level().getGameTime() - f.start() + partial) * 0.03;
		Vec3 x = new Vec3(1, 0, 0), z = new Vec3(0, 0, 1);
		for (int i = 0; i < 8; i++) {
			double a = Math.PI / 4 * i + turn;
			Vec3 b = foot.add(Math.cos(a) * r, 0, Math.sin(a) * r);
			beam(q, m, b, b.add(0, h * grown, 0), 0.045, l.glow);
		}
		for (double y : new double[] { 0, 0.5, 1 }) {
			hoop(q, m, foot.add(0, h * y * grown, 0), x, z, r, 0.05, y == 0.5 ? 0xFFFFFF : l.glow);
		}
	}

	/** The thrown energy shield, spinning from where it was to where it goes. */
	private static void disc(AbstractClientPlayer p, NaniteForm f, Matrix4f m, VertexConsumer q, Vec3 cam, float partial, Look l) {
		Object[] o = DISC_AT.get(p.getUUID());
		if (o == null || (Long) o[0] != f.start()) {
			DISC_AT.put(p.getUUID(), o = new Object[] { f.start(), o == null ? hand(p, partial, 1) : o[2], f.at() });
		}
		double age = p.level().getGameTime() - f.start() + partial, t = Mth.clamp(age / 3.5, 0, 1), spin = age * 1.1;
		Vec3 from = (Vec3) o[1], c = from.add(f.at().subtract(from).scale(t)).subtract(cam);
		Vec3 u = new Vec3(Math.cos(spin), 0.2, Math.sin(spin)).normalize(), v = u.cross(new Vec3(0, 1, 0)).normalize();
		double r = 0.55 * Math.min(1, (f.ticks() - age) / 2);
		if (r <= 0) {
			return;
		}
		hoop(q, m, c, u, v, r, 0.06, l.glow);
		hoop(q, m, c, u, v, r * 0.55, 0.05, 0xFFFFFF);
		for (int i = 0; i < 4; i++) {
			double a = Math.PI / 4 * i;
			Vec3 d = u.scale(Math.cos(a) * r).add(v.scale(Math.sin(a) * r));
			beam(q, m, c.subtract(d), c.add(d), 0.04, l.glow);
		}
	}

	private static void world(AbstractClientPlayer p, NaniteForm f, Matrix4f m, MultiBufferSource buffers, Vec3 cam, float partial) {
		float grown = f.grown(p.level().getGameTime() + partial);
		if (grown <= 0f) {
			return;
		}
		Look l = look(IronManArmor.wornSuitId(p));
		VertexConsumer q = buffers.getBuffer(RenderType.debugQuads());
		if (f.kind() == NaniteForm.LASH) {
			lash(p, f, m, q, cam, partial, grown, l);
			return;
		}
		if (f.kind() == NaniteForm.CAGE) {
			cage(p, f, m, q, cam, partial, grown, l);
			return;
		}
		if (f.kind() == NaniteForm.DISC) {
			disc(p, f, m, q, cam, partial, l);
			return;
		}
		if (f.kind() == NaniteForm.GRAPPLE) {
			boolean own = p == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson();
			Vec3 look = p.getViewVector(partial), side = look.cross(new Vec3(0, 1, 0));
			side = side.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : side.normalize();
			Vec3 hand = own ? p.getEyePosition(partial).add(look.scale(0.6)).add(side.scale(0.35)).add(0, -0.3, 0)
					: p.getPosition(partial).add(0, 1.2, 0).add(side.scale(0.4)).add(look.scale(0.5));
			Vec3 a = hand.subtract(cam), b = hand.add(f.at().subtract(hand).scale(grown)).subtract(cam);
			beam(q, m, a, b, 0.045, l.dark);
			beam(q, m, a, b, 0.02, l.glow);
			for (int i = 0; i < 3; i++) { // the hook
				double t = i * Math.PI * 2 / 3;
				beam(q, m, b, b.add(Math.cos(t) * 0.25, Math.sin(t) * 0.25, 0).subtract(look.scale(0.3)), 0.05, l.plate);
			}
			return;
		}
		if (f.kind() == NaniteForm.ANCHOR) {
			Vec3 at = f.at().subtract(cam).add(0, 0.08, 0);
			double r = com.projecthero.mod.ironman.ability.era1.EraFourGodkiller.ANCHOR_RADIUS * grown;
			for (int i = 0; i < 24; i++) {
				double a = Math.PI * i / 12, b = Math.PI * (i + 1) / 12;
				beam(q, m, at.add(Math.cos(a) * r, 0, Math.sin(a) * r), at.add(Math.cos(b) * r, 0, Math.sin(b) * r), 0.06, l.glow);
				if (i % 4 == 0) {
					beam(q, m, at.add(0, 1.6 * grown, 0), at.add(Math.cos(a) * r, 0, Math.sin(a) * r), 0.05, l.plate);
				}
			}
			beam(q, m, at, at.add(0, 2.2 * grown, 0), 0.22, l.dark);
			beam(q, m, at.add(0, 1.5 * grown, 0), at.add(0, 2.0 * grown, 0), 0.3, l.glow);
			return;
		}
		for (int i = 0; i < SPIKES; i++) {
			double t = i * 2.399963, r = 1.2 + 4.6 * Math.sqrt((i + 0.5) / SPIKES), h = (1.0 + 0.9 * ((i * 7 % 5) / 4.0)) * grown, w = 0.22;
			Vec3 foot = f.at().add(Math.cos(t) * r, 0, Math.sin(t) * r).subtract(cam), tip = foot.add(Math.cos(t) * 0.5 * grown, h, Math.sin(t) * 0.5 * grown);
			Vec3[] c = { foot.add(-w, 0, -w), foot.add(w, 0, -w), foot.add(w, 0, w), foot.add(-w, 0, w) };
			for (int s = 0; s < 4; s++) {
				tri(q, m, c[s], c[(s + 1) % 4], tip, s % 2 == 0 ? l.plate : l.dark, l.glow);
			}
		}
	}

	private static void put(VertexConsumer vc, Matrix4f m, Vec3 v, int rgb) {
		vc.addVertex(m, (float) v.x, (float) v.y, (float) v.z).setColor(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, 255);
	}

	/** One side of a spike, seen from both sides, its tip glowing. */
	private static void tri(VertexConsumer q, Matrix4f m, Vec3 a, Vec3 b, Vec3 tip, int rgb, int glow) {
		put(q, m, a, rgb);
		put(q, m, b, rgb);
		put(q, m, tip, glow);
		put(q, m, tip, glow);
		put(q, m, tip, glow);
		put(q, m, tip, glow);
		put(q, m, b, rgb);
		put(q, m, a, rgb);
	}

	/** A thin cross of two strips from {@code a} to {@code b}. */
	private static void beam(VertexConsumer q, Matrix4f m, Vec3 a, Vec3 b, double half, int rgb) {
		Vec3 d = b.subtract(a);
		if (d.lengthSqr() < 1.0e-6) {
			return;
		}
		Vec3 u = d.cross(new Vec3(0, 1, 0));
		u = (u.lengthSqr() < 1.0e-6 ? new Vec3(1, 0, 0) : u.normalize()).scale(half);
		Vec3 v = d.cross(u).normalize().scale(half);
		for (Vec3 o : new Vec3[] { u, v }) {
			put(q, m, a.add(o), rgb);
			put(q, m, b.add(o), rgb);
			put(q, m, b.subtract(o), rgb);
			put(q, m, a.subtract(o), rgb);
			put(q, m, a.subtract(o), rgb);
			put(q, m, b.subtract(o), rgb);
			put(q, m, b.add(o), rgb);
			put(q, m, a.add(o), rgb);
		}
	}

	private static void box(PoseStack pose, VertexConsumer vc, float x0, float y0, float z0, float x1, float y1, float z1, int rgb, int light) {
		PoseStack.Pose p = pose.last();
		face(vc, p, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, rgb, light, 0, 0, -1, 0.85f);
		face(vc, p, x0, y0, z1, x0, y1, z1, x1, y1, z1, x1, y0, z1, rgb, light, 0, 0, 1, 0.85f);
		face(vc, p, x0, y0, z0, x0, y1, z0, x0, y1, z1, x0, y0, z1, rgb, light, -1, 0, 0, 0.95f);
		face(vc, p, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0, rgb, light, 1, 0, 0, 0.95f);
		face(vc, p, x0, y0, z0, x0, y0, z1, x1, y0, z1, x1, y0, z0, rgb, light, 0, -1, 0, 1f);
		face(vc, p, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, rgb, light, 0, 1, 0, 0.7f);
	}

	private static void face(VertexConsumer vc, PoseStack.Pose p, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz,
			float dx, float dy, float dz, int rgb, int light, float nx, float ny, float nz, float shade) {
		int s = light == FULL ? rgb : Math.round((rgb >> 16 & 255) * shade) << 16 | Math.round((rgb >> 8 & 255) * shade) << 8 | Math.round((rgb & 255) * shade);
		corner(vc, p, ax, ay, az, 0, 0, s, light, nx, ny, nz);
		corner(vc, p, bx, by, bz, 1, 0, s, light, nx, ny, nz);
		corner(vc, p, cx, cy, cz, 1, 1, s, light, nx, ny, nz);
		corner(vc, p, dx, dy, dz, 0, 1, s, light, nx, ny, nz);
	}

	private static void corner(VertexConsumer vc, PoseStack.Pose p, float x, float y, float z, float u, float v, int rgb, int light, float nx, float ny, float nz) {
		vc.addVertex(p, x * PX, y * PX, z * PX).setColor(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, 255).setUv(u, v)
				.setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
	}
}
