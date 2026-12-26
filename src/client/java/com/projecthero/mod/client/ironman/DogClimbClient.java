package com.projecthero.mod.client.ironman;

import java.util.HashMap;
import java.util.Map;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.PetClimb;
import com.projecthero.mod.ironman.entity.PetClimbs;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;

/**
 * v0.18.11: draws a suit climbing off a dog ({@link DogClimbRig} has the sums). {@link WolfArmorLayer} draws the plates still on the dog and
 * hands over where each of them is; everything that has left it, and the body it builds, is drawn here after the entities: the suit's own
 * armour on the sentry's stand, each bone cut into the rig's blocks, so it wears its own texture, damage and lights to the last tick.
 */
final class DogClimbClient {
	private static final float EYES_TICKS = 6f;

	/** One suit on its way off its dog. */
	private static final class Climb {
		final DogClimbRig rig = new DogClimbRig();
		/** What the animal wears, and in which texture. */
		DogClimbRig.Outfit outfit = DogClimbRig.Outfit.DOG;
		/** Its points are known: they stay the same to the end, whoever gets on or off it. */
		boolean placed;
		ResourceLocation texture;
		int texSize = WolfArmorPlates.TEX;
		/** Where on the animal it happens. */
		PetClimb.Points points = PetClimb.Points.DOG;
		/** Each piece's plates on the dog, bone -> world less {@code cam}. */
		final Matrix4f[] bones = new Matrix4f[DogClimbRig.PIECES.size()];
		Vec3 cam = Vec3.ZERO;
		/** Where it stands up, and which way it faces. */
		Vec3 spot = Vec3.ZERO;
		float yaw;
		float hand, near, far;
		/** How much lower its back is than standing (a camel's, lying). */
		float low;
		/** The dog's middle seen from there, the last time it was there to be seen. */
		Vector3f dog = new Vector3f(-PetClimb.BESIDE, 0f, 0f);
	}

	private static final Map<Integer, Climb> CLIMBS = new HashMap<>();
	/** The one being drawn. */
	private static Climb drawing;
	private static float clock;

	private DogClimbClient() {
	}

	static boolean climbing(IronManSentryEntity s) {
		int kind = s.stepKind();
		return kind == IronManSentryEntity.STEP_PET_RISE || kind == IronManSentryEntity.STEP_PET_RISE_QUICK;
	}

	static boolean drawing() {
		return drawing != null;
	}

	static float yaw() {
		return drawing.yaw;
	}

	private static float clock(IronManSentryEntity s, float partial) {
		return Math.min(PetClimb.TICKS, PetClimb.clock(s.stepAge(partial), s.stepKind() == IronManSentryEntity.STEP_PET_RISE_QUICK));
	}

	/** The flash of its eyes as they light, 0..1. */
	static float flash() {
		return drawing == null || clock < PetClimb.EYES ? 0f : 1f - Mth.clamp((clock - PetClimb.EYES) / EYES_TICKS, 0f, 1f);
	}

	/** How much of its shadow is there. */
	static float shadow(IronManSentryEntity s) {
		return DogClimbRig.smooth((clock(s, 0f) - 18f) / 20f);
	}

	static void tick(Minecraft mc) {
		if (mc.level == null) {
			CLIMBS.clear();
			return;
		}
		CLIMBS.keySet().removeIf(id -> !(mc.level.getEntity(id) instanceof IronManSentryEntity s && climbing(s)));
		for (Entity e : mc.level.entitiesForRendering()) {
			if (!(e instanceof IronManSentryEntity s) || !climbing(s)) {
				continue;
			}
			Climb c = CLIMBS.computeIfAbsent(s.getId(), k -> new Climb());
			c.spot = new Vec3(s.lerpTargetX(), s.lerpTargetY(), s.lerpTargetZ()); // (the entity itself still glides there from the dog)
			c.yaw = s.lerpTargetYRot();
			Entity dog = mc.level.getEntity(s.stepperId());
			if (!c.placed && dog instanceof LivingEntity l && PetClimbs.of(l) instanceof PetClimb.Points at) {
				c.points = at;
				c.placed = true;
			}
			if (dog != null && c.placed) {
				PetClimb.Points on = c.points;
				Vector3f d = local(c, dog.position());
				float side = d.x > 0f ? -1f : 1f;
				c.hand = on.onBack() ? d.y + on.back() : ground(s, c, d.x + side * on.handSide(), d.z - on.handFwd());
				c.near = ground(s, c, side * 0.125f, 0f);
				c.far = ground(s, c, side * -0.125f, 0f);
			}
		}
	}

	private static Vector3f local(Climb c, Vec3 at) {
		Vec3 d = at.subtract(c.spot), fwd = Vec3.directionFromRotation(0f, c.yaw);
		return new Vector3f((float) (d.x * -fwd.z + d.z * fwd.x), (float) d.y, (float) -(d.x * fwd.x + d.z * fwd.z));
	}

	/** The real ground under a point beside the spot, from the spot's own height. */
	private static float ground(IronManSentryEntity s, Climb c, float x, float z) {
		Vec3 fwd = Vec3.directionFromRotation(0f, c.yaw);
		Vec3 at = c.spot.add(-fwd.z * x - fwd.x * z, 0, fwd.x * x - fwd.z * z);
		var hit = s.level().clip(new ClipContext(at.add(0, 1.15, 0), at.add(0, -0.7, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, s));
		return hit.getType() == HitResult.Type.MISS ? 0f : (float) (hit.getLocation().y - c.spot.y);
	}

	/** Spot frame -> world less {@code cam}. */
	private static Matrix4f frame(Climb c, Vec3 cam) {
		Vec3 fwd = Vec3.directionFromRotation(0f, c.yaw), o = c.spot.subtract(cam);
		return new Matrix4f(new Matrix3f((float) -fwd.z, 0f, (float) fwd.x, 0f, 1f, 0f, (float) -fwd.x, 0f, (float) -fwd.z)).setTranslation((float) o.x, (float) o.y, (float) o.z);
	}

	/** From the animal's layer: puts the bone of a plate into a pose. */
	interface Bones {
		void bone(PoseStack pose, WolfArmorPlates.Plate lead, int limb);
	}

	/**
	 * From the animal's layer, once a frame, instead of its own drawing: draws what is still on it and notes where every plate is. {@code tex}:
	 * its armour's texture and lights, {@code texSize} px.
	 */
	static void onPet(PoseStack pose, MultiBufferSource buffers, LivingEntity wolf, IronManSentryEntity s, DogClimbRig.Outfit outfit, ResourceLocation[] tex, int texSize,
			int light, float partial, Bones bones) {
		Climb c = CLIMBS.computeIfAbsent(s.getId(), k -> new Climb());
		c.cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
		c.outfit = outfit;
		c.texture = tex[0];
		c.texSize = texSize;
		float t = clock(s, partial);
		c.dog = local(c, wolf.getPosition(partial));
		c.low = com.projecthero.mod.ironman.entity.PetBody.low(wolf, partial);
		if (c.points.onBack()) { // the hand is on its back, and goes up and down with it
			c.hand = c.dog.y + c.points.back() - c.low;
		}
		boolean left = c.dog.x > 0f;
		for (int pass = 0; pass < (s.powered() ? 2 : 1); pass++) {
			VertexConsumer vc = buffers.getBuffer(pass == 0 ? RenderType.entityCutoutNoCull(tex[0]) : RenderType.eyes(tex[1]));
			for (int i = 0; i < c.bones.length; i++) {
				DogClimbRig.Piece p = DogClimbRig.PIECES.get(i);
				var plates = outfit.plates(p, left);
				pose.pushPose();
				bones.bone(pose, plates.get(0), DogClimbRig.limb(p, left));
				if (pass == 0) {
					c.bones[i] = new Matrix4f(pose.last().pose());
				}
				if (t <= outfit.start(p) && !wolf.isInvisible()) {
					for (WolfArmorPlates.Plate q : plates) {
						IronManBoxes.draw(pose, vc, q.box(), texSize, texSize, pass == 0 ? light : LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
					}
				}
				pose.popPose();
			}
		}
	}

	/** After the entities: every suit that is climbing off a dog. */
	static void render(WorldRenderContext ctx) {
		Minecraft mc = Minecraft.getInstance();
		if (CLIMBS.isEmpty() || mc.level == null || ctx.consumers() == null || ctx.matrixStack() == null) {
			return;
		}
		Vec3 cam = ctx.camera().getPosition();
		for (Map.Entry<Integer, Climb> en : CLIMBS.entrySet()) {
			if (!(mc.level.getEntity(en.getKey()) instanceof IronManSentryEntity s) || !climbing(s) || en.getValue().spot == Vec3.ZERO) {
				continue;
			}
			Climb c = en.getValue();
			float partial = ctx.tickCounter().getGameTimeDeltaPartialTick(!mc.level.tickRateManager().isEntityFrozen(s));
			clock = clock(s, partial);
			boolean left = c.dog.x > 0f;
			c.rig.outfit = c.outfit;
			c.rig.solve(c.points.lowered(c.low), clock, left, c.dog, c.hand, c.near, c.far, new float[] { s.pose(IronManSentryEntity.P_RARM_X, partial),
					s.pose(IronManSentryEntity.P_RARM_Z, partial), s.pose(IronManSentryEntity.P_LARM_X, partial), s.pose(IronManSentryEntity.P_LARM_Z, partial),
					s.pose(IronManSentryEntity.P_HEAD_X, partial), s.pose(IronManSentryEntity.P_HEAD_Y, partial) });
			Matrix4f spot = frame(c, cam);
			int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(c.spot.add(0, 0.6, 0)));
			prepare(c, cam, spot);
			PoseStack pose = ctx.matrixStack();
			pose.pushPose();
			pose.translate(c.spot.x - cam.x, c.spot.y - cam.y, c.spot.z - cam.z);
			drawing = c;
			try {
				mc.getEntityRenderDispatcher().getRenderer(s).render(s, c.yaw, partial, pose, ctx.consumers(), light);
			} finally {
				drawing = null;
				pose.popPose();
			}
			plates(c, spot, pose, ctx.consumers(), s, light, left);
		}
	}

	private static final Matrix4f[] SUIT = new Matrix4f[DogClimbRig.PIECES.size()], DOG = new Matrix4f[DogClimbRig.PIECES.size()];

	/** Where both sides of every piece that has left the dog are, in the spot's frame. */
	private static void prepare(Climb c, Vec3 cam, Matrix4f spot) {
		Matrix4f back = new Matrix4f(spot).invert();
		Vec3 moved = c.cam.subtract(cam);
		boolean left = c.dog.x > 0f;
		for (int i = 0; i < SUIT.length; i++) {
			DogClimbRig.Piece p = DogClimbRig.PIECES.get(i);
			SUIT[i] = DOG[i] = null;
			float way = c.rig.way(p);
			if (way <= 0f || way < 1f && c.bones[i] == null) {
				continue;
			}
			WolfArmorPlates.Plate lead = c.outfit.plates(p, left).get(0);
			Matrix4f bone = way >= 1f ? null : new Matrix4f(back).translate((float) moved.x, (float) moved.y, (float) moved.z).mul(c.bones[i]);
			c.rig.fly(p, lead.box(), bone, c.outfit.outside(lead));
			SUIT[i] = new Matrix4f(c.rig.suitSide);
			DOG[i] = way >= 1f ? null : new Matrix4f(c.rig.dogSide);
		}
	}

	/** The dog's side of the plates in the air. */
	private static void plates(Climb c, Matrix4f spot, PoseStack pose, MultiBufferSource buffers, IronManSentryEntity s, int light, boolean left) {
		if (c.texture == null) {
			return; // it was never drawn: nothing has left it
		}
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(c.texture));
		for (int i = 0; i < DOG.length; i++) {
			if (DOG[i] == null) {
				continue;
			}
			Matrix4f m = new Matrix4f(spot).mul(DOG[i]);
			pose.pushPose();
			pose.last().pose().set(m);
			pose.last().normal().set(new Matrix3f(m).invert().transpose());
			for (WolfArmorPlates.Plate q : c.outfit.plates(DogClimbRig.PIECES.get(i), left)) {
				IronManBoxes.draw(pose, vc, q.box(), c.texSize, c.texSize, light, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
			}
			pose.popPose();
		}
	}

	private static boolean on(DogClimbRig.Seg seg, String bone) {
		return switch (bone) {
			case "helmet", "faceplate" -> seg == DogClimbRig.Seg.HEAD;
			case "chest" -> seg == DogClimbRig.Seg.TORSO;
			case "right_upper_arm" -> seg.ordinal() >= DogClimbRig.Seg.R_UPPER.ordinal() && seg.ordinal() <= DogClimbRig.Seg.R_HAND.ordinal();
			case "left_upper_arm" -> seg.ordinal() >= DogClimbRig.Seg.L_UPPER.ordinal() && seg.ordinal() <= DogClimbRig.Seg.L_HAND.ordinal();
			case "right_thigh" -> seg == DogClimbRig.Seg.R_THIGH || seg == DogClimbRig.Seg.R_SHIN;
			case "left_thigh" -> seg == DogClimbRig.Seg.L_THIGH || seg == DogClimbRig.Seg.L_SHIN;
			case "right_boot" -> seg == DogClimbRig.Seg.R_SHIN || seg == DogClimbRig.Seg.R_FOOT;
			case "left_boot" -> seg == DogClimbRig.Seg.L_SHIN || seg == DogClimbRig.Seg.L_FOOT;
			default -> false;
		};
	}

	/** One bone of the suit, block by block ({@link SentryFrontPlates#draw} hands it over). Its lights come on once a block is home, the eyes last. */
	static void bone(GeoBone bone, VertexConsumer buffer, int light, int overlay, int colour, int lining, boolean glow) {
		PoseStack at = new PoseStack();
		IronManPlates.base(at);
		Matrix4f base = new Matrix4f(at.last().pose()).scale(1f / DogClimbRig.SIZE);
		Vector3f v = new Vector3f();
		for (int i = 0; i < SUIT.length; i++) {
			DogClimbRig.Piece p = DogClimbRig.PIECES.get(i);
			DogClimbRig.Cell c = drawing.rig.cell(p);
			if (SUIT[i] == null || !on(c.seg(), bone.getName())
					|| glow && (DOG[i] != null || c.seg() == DogClimbRig.Seg.HEAD && clock < PetClimb.EYES)) {
				continue;
			}
			Matrix4f m = new Matrix4f(base).mul(SUIT[i]);
			Matrix3f n = new Matrix3f(m).invert().transpose();
			for (GeoCube cube : bone.getCubes()) {
				for (GeoQuad quad : cube.quads()) {
					IronManBraceletClient.Vert[] w = quad == null ? null : SentryFrontPlates.cut(quad, c.x0(), c.x1(), c.y0(), c.y1(), c.z0(), c.z1());
					if (w == null) {
						continue;
					}
					Vector3f q = quad.normal(), normal = n.transform(new Vector3f(q.x(), q.y(), q.z())).normalize();
					for (IronManBraceletClient.Vert k : w) {
						m.transformPosition(k.x(), k.y(), k.z(), v);
						buffer.addVertex(v.x(), v.y(), v.z(), colour, k.u(), k.v(), overlay, light, normal.x(), normal.y(), normal.z());
					}
					if (glow) {
						continue;
					}
					for (IronManBraceletClient.Vert k : w) { // the dark inner metal
						m.transformPosition(k.x() - q.x() * 0.008f, k.y() - q.y() * 0.008f, k.z() - q.z() * 0.008f, v);
						buffer.addVertex(v.x(), v.y(), v.z(), lining, k.u(), k.v(), overlay, light, -normal.x(), -normal.y(), -normal.z());
					}
				}
			}
		}
	}
}
