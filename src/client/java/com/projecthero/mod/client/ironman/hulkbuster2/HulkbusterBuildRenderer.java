package com.projecthero.mod.client.ironman.hulkbuster2;


import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.ironman.IronManBattleDamage;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterClip;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterPlates;
import com.projecthero.mod.ironman.item.IronManArmorItem;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.12 Hulkbuster V2: draws a suit-up as the approved film does -- every piece of the worn suit ({@link HulkbusterBody}) where the clip has it, the
 * pilot at their own size inside, lights coming on one piece at a time, fire and dust ({@link HulkbusterBuildFx}). The last moments ease into the joints
 * of the suit as it will stand, so what is built is exactly what is worn a moment later.
 */
public final class HulkbusterBuildRenderer {
	/** The pieces that would stand in front of the lens once the helmet is shut. */
	private static boolean[] outside;

	private HulkbusterBuildRenderer() {
	}

	static float[] lamps(HulkbusterClip c, float t) {
		float[] out = new float[c.mesh.pieces.size()];
		for (int i = 0; i < out.length; i++) {
			out[i] = c.lit(i, t) ? 1f : 0f;
		}
		return out;
	}

	/** Is the local player looking out of their own eyes at a suit-up of their own (drawn by {@link #renderWorld} then)? */
	static boolean ownEyes(Player p) {
		Minecraft mc = Minecraft.getInstance();
		return p == mc.player && mc.getCameraEntity() == p && mc.options.getCameraType().isFirstPerson();
	}

	/** From {@code PlayerRenderer.render}: true = drawn here (or not at all), the ordinary player must not be. */
	public static boolean renderPlayer(AbstractClientPlayer p, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
		HulkbusterBuildView.Watch w = HulkbusterBuildView.of(p);
		if (w == null) {
			return false;
		}
		if (!ownEyes(p)) {
			draw(p, w, partial, pose, buffers, light, false);
		}
		return true;
	}

	static void renderWorld(WorldRenderContext context) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null || context.matrixStack() == null || context.consumers() == null) {
			return;
		}
		float partial = context.tickCounter().getGameTimeDeltaPartialTick(true);
		Vec3 cam = context.camera().getPosition();
		PoseStack pose = context.matrixStack();
		if (HulkbusterCracks.any()) {
			HulkbusterCracks.render(mc.level, pose.last().pose(), context.consumers().getBuffer(RenderType.debugQuads()), cam, partial);
		}
		for (HulkbusterBuildView.Watch w : HulkbusterBuildView.embers()) {
			HulkbusterBuildFx fx = new HulkbusterBuildFx(w.build.clip(), w, w.looseTime(partial), w.build.clip().play(w.time(partial)));
			fx.gather();
			pose.pushPose();
			pose.translate(w.at.x - cam.x, w.at.y - cam.y, w.at.z - cam.z);
			fx.draw(place(pose, w), context.consumers().getBuffer(RenderType.debugQuads()), daylight(mc.level, w.at));
			pose.popPose();
		}
		HulkbusterSwapView.render(context, partial);
		if (ownEyes(mc.player)) {
			HulkbusterBuildView.Watch w = HulkbusterBuildView.of(mc.player);
			if (w != null) {
				Vec3 at = mc.player.getPosition(partial).subtract(cam);
				pose.pushPose();
				pose.translate(at.x, at.y, at.z);
				draw(mc.player, w, partial, pose, context.consumers(), mc.getEntityRenderDispatcher().getPackedLightCoords(mc.player, partial), true);
				pose.popPose();
			}
		}
	}

	/** {@code pose} is at the player's feet. */
	private static void draw(AbstractClientPlayer p, HulkbusterBuildView.Watch w, float partial, PoseStack pose, MultiBufferSource buffers, int light,
			boolean inside) {
		HulkbusterClip c = w.build.clip();
		float t = w.time(partial);
		HulkbusterClip.Frame f = c.play(t);
		handOver(c, w, p, f, partial);
		underCeiling(c, f, w.build.headroom());
		HulkbusterBuildFx fx = new HulkbusterBuildFx(c, w, w.looseTime(partial), f);
		fx.gather();
		int lit = LightTexture.pack(Math.max(LightTexture.block(light), Math.min(15, Math.round(fx.flash() * 6f))), LightTexture.sky(light));
		pose.pushPose();
		Matrix4f base = place(pose, w);
		// looking back over the shoulder at what comes, nobody sees their own chest and arms from within
		boolean back = inside && Math.abs(Mth.wrapDegrees(Minecraft.getInstance().gameRenderer.getMainCamera().getYRot() - w.build.yaw())) > 65f;
		if (!f.closed && !p.isInvisible() && !back) {
			ItemStack[] inner = w.inner(p);
			pilot(p, f, pose, buffers, lit, inside, inner);
			if (inner != null) {
				innerSuit(p, inner, f, pose, buffers, lit, inside, partial);
			}
		}
		pose.popPose();
		suit(p, c, f, base, buffers, lit, inside);
		fx.draw(base, buffers.getBuffer(RenderType.debugQuads()), daylight(p.level(), p.position()));
	}

	/** From the pilot's feet into the clip's own space: its units, its way round, mirrored. */
	static Matrix4f place(PoseStack pose, HulkbusterBuildView.Watch w) {
		pose.mulPose(new Quaternionf().rotationY((180f - w.build.yaw()) * Mth.DEG_TO_RAD));
		pose.scale(-HulkbusterClip.UNIT, HulkbusterClip.UNIT, HulkbusterClip.UNIT);
		return new Matrix4f(pose.last().pose());
	}

	static float daylight(net.minecraft.world.level.Level level, Vec3 at) {
		return Mth.clamp(level.getMaxLocalRawBrightness(net.minecraft.core.BlockPos.containing(at)) / 15f, 0.22f, 1f);
	}

	private static @Nullable PlayerRenderer renderer(AbstractClientPlayer p) {
		return Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(p) instanceof PlayerRenderer r ? r : null;
	}

	/** The last ticks: every joint goes to where the worn suit will have it, the head to where the pilot looks, the body turns as far as the neck can't. */
	private static void handOver(HulkbusterClip c, HulkbusterBuildView.Watch w, AbstractClientPlayer p, HulkbusterClip.Frame f, float partial) {
		float k = HulkbusterBuildView.handOver(w, f.t);
		PlayerRenderer r = k <= 0f ? null : renderer(p);
		if (r == null) {
			return;
		}
		PlayerModel<AbstractClientPlayer> m = r.getModel();
		ModelPart[] limbs = { m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg };
		PartPose[] was = new PartPose[limbs.length];
		for (int i = 0; i < limbs.length; i++) {
			was[i] = limbs[i].storePose();
			limbs[i].resetPose();
		}
		float turn = HulkbusterBuildView.turn(w, p, partial);
		HulkbusterPose.still(m, p.tickCount + partial);
		m.head.yRot = Mth.clamp(Mth.wrapDegrees(p.getViewYRot(partial) - w.build.yaw() - turn), -75f, 75f) * Mth.DEG_TO_RAD;
		m.head.xRot = p.getViewXRot(partial) * Mth.DEG_TO_RAD;
		Matrix4f[] live = HulkbusterBody.joints(m, false, w.build.air() ? 0f : 1f, w.build.air());
		for (int i = 0; i < limbs.length; i++) {
			limbs[i].loadPose(was[i]);
		}
		for (int i = 0; i < f.bones.length; i++) {
			f.bones[i] = new Matrix4f().rotationY(turn * Mth.DEG_TO_RAD).mul(f.bones[i].lerp(live[i], k));
		}
		c.place(f);
	}

	/** Pieces on their way in stay under a low ceiling: heights over the finished suit are squeezed into what room there is. */
	static void underCeiling(HulkbusterClip c, HulkbusterClip.Frame f, float headroom) {
		if (headroom >= 23.5f) {
			return;
		}
		float knee = 32.5f, cap = Math.max(knee + 1f, headroom / HulkbusterClip.UNIT - 3f);
		java.util.Map<Integer, Float> down = new java.util.HashMap<>(); // what flies as one is moved as one
		for (int i = 0; i < f.pieces.length; i++) {
			float[] j = c.flying(i, f.t) ? c.joint(f, i) : null;
			if (j != null && j[1] > knee) {
				down.merge(c.flight(i), knee + (cap - knee) * (1f - (float) Math.exp(-(j[1] - knee) / (cap - knee))) - j[1], Math::min);
			}
		}
		for (int i = 0; i < f.pieces.length; i++) {
			Float d = f.pieces[i] == null || !c.flying(i, f.t) ? null : down.get(c.flight(i));
			if (d != null) {
				f.pieces[i] = new Matrix4f().translation(0f, d, 0f).mul(f.pieces[i]);
			}
		}
	}

	/** An Iron Man piece fits as closely as the skin's outer layer (hair, sleeves), which would show through it. */
	private static boolean covered(ItemStack[] inner, int slot) {
		return inner != null && inner[slot].getItem() instanceof IronManArmorItem;
	}

	/** The pilot in their own skin, at their own size, exactly where the clip has them; {@code inner} (or null) = the suit over it. */
	private static void pilot(AbstractClientPlayer p, HulkbusterClip.Frame f, PoseStack pose, MultiBufferSource buffers, int light, boolean headless,
			ItemStack[] inner) {
		PlayerRenderer renderer = renderer(p);
		if (renderer == null) {
			return;
		}
		PlayerModel<AbstractClientPlayer> m = renderer.getModel();
		VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(p.getSkin().texture()));
		int overlay = LivingEntityRenderer.getOverlayCoords(p, 0f);
		boolean chest = !covered(inner, 1), legs = !covered(inner, 2);
		if (!headless) {
			part(f, 0, 1f, pose, vc, light, overlay, m.head, covered(inner, 0) ? null : m.hat);
		}
		part(f, 1, 1f, pose, vc, light, overlay, m.body, chest ? m.jacket : null);
		part(f, 2, 1f, pose, vc, light, overlay, m.rightArm, chest ? m.rightSleeve : null);
		part(f, 3, 1f, pose, vc, light, overlay, m.leftArm, chest ? m.leftSleeve : null);
		// the suits' inner leg plates sit just inside a player's leg: under one, the legs are a touch narrower, clear of both sides
		float wide = covered(inner, 2) && covered(inner, 3) ? 0.95f : 1f;
		part(f, 4, wide, pose, vc, light, overlay, m.rightLeg, legs ? m.rightPants : null);
		part(f, 5, wide, pose, vc, light, overlay, m.leftLeg, legs ? m.leftPants : null);
	}

	/** The pilot's head goes into the helmet a little smaller, about the neck. */
	private static void headSize(HulkbusterClip.Frame f, PoseStack pose) {
		pose.translate(0f, 12f, 0f);
		pose.scale(f.pilotHead, f.pilotHead, f.pilotHead);
		pose.translate(0f, -12f, 0f);
	}

	/** One limb at the player's own size ({@link HulkbusterClip#PILOT}) and what is worn over its skin. */
	private static void part(HulkbusterClip.Frame f, int which, float wide, PoseStack pose, VertexConsumer vc, int light, int overlay, ModelPart... skins) {
		pose.pushPose();
		pose.mulPose(f.pilot[which]);
		if (which == 0) {
			headSize(f, pose);
		}
		pose.scale(8f, 8f, 8f); // half a suit unit a pixel, and model parts are drawn in sixteenths
		pose.translate(0f, 1.5f, 0f);
		pose.scale(1f, -1f, 1f);
		PartPose rest = skins[0].getInitialPose();
		for (ModelPart part : skins) {
			if (part == null) {
				continue;
			}
			PartPose was = part.storePose();
			boolean visible = part.visible, skip = part.skipDraw;
			part.loadPose(rest);
			part.setRotation(0f, 0f, 0f);
			if (part == skins[0] && wide != 1f) {
				part.x = Math.signum(rest.x) * 2f;
			}
			part.xScale = part == skins[0] ? wide : 1f;
			part.yScale = part.zScale = 1f;
			part.visible = true;
			part.skipDraw = false;
			part.render(pose, vc, light, overlay);
			part.loadPose(was);
			part.xScale = 1f;
			part.visible = visible;
			part.skipDraw = skip;
		}
		pose.popPose();
	}

	private static net.minecraft.world.entity.decoration.ArmorStand stand;
	/** One model pixel, in blocks. */
	private static final double STAND_PIXEL = 1 / 16.0;

	/** What the pilot wears under the suit, on them: an unseen armour stand of their size in their pose. */
	private static void innerSuit(AbstractClientPlayer p, ItemStack[] inner, HulkbusterClip.Frame f, PoseStack pose, MultiBufferSource buffers, int light,
			boolean headless, float partial) {
		if (stand == null || stand.level() != p.level()) {
			stand = new net.minecraft.world.entity.decoration.ArmorStand(p.level(), 0, 0, 0);
			stand.setInvisible(true); // only the armour shows
			stand.setNoBasePlate(true);
			stand.setShowArms(true);
			stand.setNoGravity(true);
		}
		stand.setYRot(180f);
		stand.yRotO = stand.yBodyRot = stand.yBodyRotO = stand.yHeadRot = stand.yHeadRotO = 180f;
		stand.tickCount = p.tickCount;
		stand.setHeadPose(turned(f, 0));
		stand.setRightArmPose(turned(f, 2));
		stand.setLeftArmPose(turned(f, 3));
		stand.setRightLegPose(turned(f, 4));
		stand.setLeftLegPose(turned(f, 5));
		pose.pushPose();
		pose.mulPose(f.pilot[1]);
		var dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
		dispatcher.setRenderShadow(false);
		try {
			// an armour stand's head sits a pixel lower than a player's: the helmet on its own, put right
			for (int pass = headless ? 1 : 0; pass < 2; pass++) {
				stand.setItemSlot(EquipmentSlot.HEAD, pass == 0 ? inner[0] : ItemStack.EMPTY);
				stand.setItemSlot(EquipmentSlot.CHEST, pass == 1 ? inner[1] : ItemStack.EMPTY);
				stand.setItemSlot(EquipmentSlot.LEGS, pass == 1 ? inner[2] : ItemStack.EMPTY);
				stand.setItemSlot(EquipmentSlot.FEET, pass == 1 ? inner[3] : ItemStack.EMPTY);
				pose.pushPose();
				if (pass == 0) {
					headSize(f, pose);
				}
				pose.scale(-8f, 8f, 8f); // an entity's own space is not mirrored
				dispatcher.render(stand, 0.0, pass == 0 ? STAND_PIXEL : 0.0, 0.0, 0f, partial, pose, buffers, light);
				pose.popPose();
			}
		} finally {
			dispatcher.setRenderShadow(true);
			pose.popPose();
		}
	}

	/** A limb's turn against the body, as an armour stand wants it (its model's y points down). */
	private static net.minecraft.core.Rotations turned(HulkbusterClip.Frame f, int which) {
		Quaternionf q = new Matrix4f(f.pilot[1]).invert().mul(f.pilot[which]).getNormalizedRotation(new Quaternionf());
		Vector3f v = new Quaternionf(-q.x, q.y, -q.z, q.w).getEulerAnglesZYX(new Vector3f());
		return new net.minecraft.core.Rotations(v.x * Mth.RAD_TO_DEG, v.y * Mth.RAD_TO_DEG, v.z * Mth.RAD_TO_DEG);
	}

	/** A world was left. */
	static void clear() {
		stand = null;
	}

	private static void suit(AbstractClientPlayer p, HulkbusterClip c, HulkbusterClip.Frame f, Matrix4f base, MultiBufferSource buffers, int light, boolean inside) {
		if (outside == null) {
			outside = c.mesh.which(q -> q.part() != HulkbusterPlates.HEAD && !q.name().equals("collar"));
		}
		boolean[] show = c.mesh.which(q -> true);
		if (inside && f.t > c.beat("eyes")) { // the shut helmet would only be a wall in front of the lens
			show = outside;
		}
		float whole = IronManBattleDamage.integrity(p, HulkbusterPlates.SUIT);
		HulkbusterBody.draw(base, f.pieces, show, HulkbusterPlateSkin.levels(p, null, whole), HulkbusterPlateSkin.out(p, whole) ? null : lamps(c, f.t), buffers, light,
				OverlayTexture.NO_OVERLAY);
	}
}
