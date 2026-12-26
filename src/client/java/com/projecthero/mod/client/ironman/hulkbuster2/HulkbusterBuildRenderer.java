package com.projecthero.mod.client.ironman.hulkbuster2;

import java.util.List;

import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.ironman.IronManBattleDamage;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterClip;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.suit.EraThree;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Hulkbuster V2: draws a suit-up as the approved preview does -- every piece from the baked mesh with the clip's matrices, the
 * pilot at their own size inside, lights coming on one group at a time, fire and dust ({@link HulkbusterBuildFx}). The suit's skin faces
 * use the worn suit's own (damaged) texture, so what is built is exactly what is worn a moment later.
 */
public final class HulkbusterBuildRenderer {
	private static final ResourceLocation ATLAS = ProjectHeroMod.id("textures/armor/hulkbuster_2_build.png");
	private static final ResourceLocation ATLAS_GLOW = ProjectHeroMod.id("textures/armor/hulkbuster_2_build_glowmask.png");
	private static final ResourceLocation SKIN = ProjectHeroMod.id("textures/armor/hulkbuster_2.png");
	private static final ResourceLocation SKIN_GLOW = ProjectHeroMod.id("textures/armor/hulkbuster_2_glowmask.png");
	private static final int EYES = 0, REACTOR = 1, KNEES = 2, BACK = 3, MACHINE = 4;

	/** Which lights each quad belongs to, worked out once. */
	private static int[] groups;
	private static int[] roots;
	/** The bones that would stand in front of the lens once the helmet is shut. */
	private static boolean[] helmet;

	private HulkbusterBuildRenderer() {
	}

	private static void prepare(HulkbusterClip c) {
		if (groups != null) {
			return;
		}
		int[] g = new int[c.quads.size()];
		for (int i = 0; i < g.length; i++) {
			HulkbusterClip.Quad q = c.quads.get(i);
			String n = c.bones.get(q.bone()).name();
			g[i] = (q.flags() & (4 | 8 | 16)) != 0 ? MACHINE : n.startsWith("visor") || n.contains("helm") || n.contains("head") ? EYES
					: n.contains("reactor") ? REACTOR : n.contains("back") ? BACK : KNEES;
		}
		helmet = new boolean[c.bones.size()];
		for (int i = 0; i < helmet.length; i++) {
			helmet[i] = c.bones.get(i).name().matches("visor|head|helm_.*|collar_.*");
		}
		int[] r = new int[c.bones.size()];
		for (int i = 0; i < r.length; i++) {
			int k = i;
			while (c.bones.get(k).name().startsWith("pod_") && c.bones.get(k).parent() >= 0) {
				k = c.bones.get(k).parent();
			}
			r[i] = k;
		}
		roots = r;
		groups = g;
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
			HulkbusterBuildFx fx = new HulkbusterBuildFx(HulkbusterClip.get(), w, w.looseTime(partial), HulkbusterClip.get().play(w.track(), w.time(partial), null));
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
		HulkbusterClip c = HulkbusterClip.get();
		prepare(c);
		float t = w.time(partial);
		HulkbusterClip.Frame f = c.play(w.track(), t, handOver(c, w, p, t, partial));
		underCeiling(c, f, w.build.headroom());
		HulkbusterBuildFx fx = new HulkbusterBuildFx(c, w, w.looseTime(partial), f);
		fx.gather();
		int lit = LightTexture.pack(Math.max(LightTexture.block(light), Math.min(15, Math.round(fx.flash() * 6f))), LightTexture.sky(light));
		pose.pushPose();
		Matrix4f base = place(pose, w);
		if (!f.closed && !p.isInvisible()) {
			ItemStack[] inner = w.inner(p);
			pilot(p, f, pose, buffers, lit, inside, inner);
			if (inner != null) {
				innerSuit(p, inner, f, pose, buffers, lit, inside, partial);
			}
		}
		pose.popPose();
		suit(p, c, w, f, t, base, buffers, lit, inside);
		fx.draw(base, buffers.getBuffer(RenderType.debugQuads()), daylight(p.level(), p.position()));
	}

	/** From the pilot's feet into the clip's own space: its units, its way round, mirrored. */
	private static Matrix4f place(PoseStack pose, HulkbusterBuildView.Watch w) {
		pose.mulPose(new Quaternionf().rotationY((180f - w.build.yaw()) * Mth.DEG_TO_RAD));
		pose.scale(-HulkbusterClip.UNIT, HulkbusterClip.UNIT, HulkbusterClip.UNIT);
		return new Matrix4f(pose.last().pose());
	}

	private static float daylight(net.minecraft.world.level.Level level, Vec3 at) {
		return Mth.clamp(level.getMaxLocalRawBrightness(net.minecraft.core.BlockPos.containing(at)) / 15f, 0.22f, 1f);
	}

	/** The last ticks: the head already looks where the pilot looks, the arms sway and the body turns as the worn suit's will. */
	private static HulkbusterClip.@Nullable Extra handOver(HulkbusterClip c, HulkbusterBuildView.Watch w, AbstractClientPlayer p, float t, float partial) {
		if (t <= c.beat("eyes")) {
			return null;
		}
		int head = c.bone("head"), right = c.bone("arm_r"), left = c.bone("arm_l"), root = c.bone("root");
		float turn = HulkbusterBuildView.turn(w, p, partial);
		float look = HulkbusterBuildView.ease(t, c.beat("eyes"), 214f), sway = HulkbusterBuildView.ease(t, 214f, c.length);
		float yaw = Mth.clamp(Mth.wrapDegrees(p.getViewYRot(partial) - w.build.yaw() - turn), -75f, 75f) * look, pitch = p.getViewXRot(partial) * look;
		float age = p.tickCount + partial;
		float z = (Mth.cos(age * 0.09f) * 0.05f + 0.05f) * Mth.RAD_TO_DEG * sway, x = Mth.sin(age * 0.067f) * 0.05f * Mth.RAD_TO_DEG * sway;
		return bone -> bone == head ? new float[] { pitch, yaw, 0f } : bone == right ? new float[] { x, 0f, z } : bone == left ? new float[] { -x, 0f, -z }
				: bone == root && turn != 0f ? new float[] { 0f, turn, 0f } : null;
	}

	/** Pieces on their way in stay under a low ceiling: heights over the finished suit are squeezed into what room there is. */
	static void underCeiling(HulkbusterClip c, HulkbusterClip.Frame f, float headroom) {
		if (headroom >= 23.5f) {
			return;
		}
		prepare(c);
		float knee = 32.5f, cap = Math.max(knee + 1f, headroom / HulkbusterClip.UNIT - 3f);
		float[] down = new float[f.bones.length]; // all worked out before anything moves: the parts of a pod go by the pod
		for (int i = 0; i < f.bones.length; i++) {
			float[] j = f.bones[i] == null ? null : c.joint(f, roots[i]);
			if (j != null && j[1] > knee) {
				down[i] = knee + (cap - knee) * (1f - (float) Math.exp(-(j[1] - knee) / (cap - knee))) - j[1];
			}
		}
		for (int i = 0; i < down.length; i++) {
			if (down[i] != 0f) {
				f.bones[i] = f.bones[i].clone();
				f.bones[i][7] += down[i];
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
		EntityRenderer<? super AbstractClientPlayer> r = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(p);
		if (!(r instanceof PlayerRenderer renderer)) {
			return;
		}
		PlayerModel<AbstractClientPlayer> m = renderer.getModel();
		pose.pushPose();
		pose.last().pose().mul(matrix(HulkbusterClip.pilotFrame(f)));
		pose.scale(8f, 8f, 8f); // half a suit unit a pixel, and model parts are drawn in sixteenths
		pose.translate(0f, 1.5f, 0f);
		pose.scale(1f, -1f, 1f);
		VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(p.getSkin().texture()));
		int overlay = LivingEntityRenderer.getOverlayCoords(p, 0f);
		// v: which three of the pilot channels turn the part
		if (!headless) {
			part(m.head, 0f, 0f, f.pilot, 6, pose, vc, light, overlay);
			if (!covered(inner, 0)) {
				part(m.hat, 0f, 0f, f.pilot, 6, pose, vc, light, overlay);
			}
		}
		part(m.body, 0f, 0f, f.pilot, -1, pose, vc, light, overlay);
		if (!covered(inner, 1)) {
			part(m.jacket, 0f, 0f, f.pilot, -1, pose, vc, light, overlay);
		}
		part(m.rightArm, -5f, 2f, f.pilot, 9, pose, vc, light, overlay);
		if (!covered(inner, 1)) {
			part(m.rightSleeve, -5f, 2f, f.pilot, 9, pose, vc, light, overlay);
		}
		part(m.leftArm, 5f, 2f, f.pilot, 12, pose, vc, light, overlay);
		if (!covered(inner, 1)) {
			part(m.leftSleeve, 5f, 2f, f.pilot, 12, pose, vc, light, overlay);
		}
		// the suits' inner leg plates sit just inside a player's leg: under one, the legs are a touch narrower, clear of both sides
		boolean plated = covered(inner, 2) && covered(inner, 3);
		float apart = plated ? 2f : 1.9f, wide = plated ? 0.95f : 1f;
		part(m.rightLeg, -apart, 12f, wide, f.pilot, 15, pose, vc, light, overlay);
		if (!covered(inner, 2)) {
			part(m.rightPants, -1.9f, 12f, f.pilot, 15, pose, vc, light, overlay);
		}
		part(m.leftLeg, apart, 12f, wide, f.pilot, 18, pose, vc, light, overlay);
		if (!covered(inner, 2)) {
			part(m.leftPants, 1.9f, 12f, f.pilot, 18, pose, vc, light, overlay);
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
		stand.setHeadPose(turned(f, 6));
		stand.setRightArmPose(turned(f, 9));
		stand.setLeftArmPose(turned(f, 12));
		stand.setRightLegPose(turned(f, 15));
		stand.setLeftLegPose(turned(f, 18));
		pose.pushPose();
		pose.last().pose().mul(matrix(HulkbusterClip.pilotFrame(f)));
		pose.scale(-8f, 8f, 8f); // an entity's own space is not mirrored
		var dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
		dispatcher.setRenderShadow(false);
		try {
			// an armour stand's head sits a pixel lower than a player's: the helmet on its own, put right
			for (int pass = headless ? 1 : 0; pass < 2; pass++) {
				stand.setItemSlot(EquipmentSlot.HEAD, pass == 0 ? inner[0] : ItemStack.EMPTY);
				stand.setItemSlot(EquipmentSlot.CHEST, pass == 1 ? inner[1] : ItemStack.EMPTY);
				stand.setItemSlot(EquipmentSlot.LEGS, pass == 1 ? inner[2] : ItemStack.EMPTY);
				stand.setItemSlot(EquipmentSlot.FEET, pass == 1 ? inner[3] : ItemStack.EMPTY);
				dispatcher.render(stand, 0.0, pass == 0 ? STAND_PIXEL : 0.0, 0.0, 0f, partial, pose, buffers, light);
			}
		} finally {
			dispatcher.setRenderShadow(true);
			pose.popPose();
		}
	}

	private static net.minecraft.core.Rotations turned(HulkbusterClip.Frame f, int at) {
		return new net.minecraft.core.Rotations(f.pilot[at], f.pilot[at + 1], f.pilot[at + 2]);
	}

	/** A world was left. */
	static void clear() {
		stand = null;
	}

	private static void part(ModelPart part, float x, float y, float[] channels, int at, PoseStack pose, VertexConsumer vc, int light, int overlay) {
		part(part, x, y, 1f, channels, at, pose, vc, light, overlay);
	}

	private static void part(ModelPart part, float x, float y, float wide, float[] channels, int at, PoseStack pose, VertexConsumer vc, int light, int overlay) {
		var was = part.storePose();
		boolean visible = part.visible, skip = part.skipDraw;
		part.setPos(x, y, 0f);
		part.setRotation(at < 0 ? 0f : channels[at] * Mth.DEG_TO_RAD, at < 0 ? 0f : channels[at + 1] * Mth.DEG_TO_RAD, at < 0 ? 0f : channels[at + 2] * Mth.DEG_TO_RAD);
		part.xScale = wide;
		part.yScale = part.zScale = 1f;
		part.visible = true;
		part.skipDraw = false;
		part.render(pose, vc, light, overlay);
		part.loadPose(was);
		part.visible = visible;
		part.skipDraw = skip;
	}

	static Matrix4f matrix(float[] m) {
		return new Matrix4f(m[0], m[4], m[8], 0f, m[1], m[5], m[9], 0f, m[2], m[6], m[10], 0f, m[3], m[7], m[11], 1f);
	}

	private static void suit(AbstractClientPlayer p, HulkbusterClip c, HulkbusterBuildView.Watch w, HulkbusterClip.Frame f, float t, Matrix4f base,
			MultiBufferSource buffers, int light, boolean inside) {
		ResourceLocation skin = IronManBattleDamage.firstPersonTexture(p, EraThree.HULKBUSTER, SKIN);
		ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST);
		ResourceLocation glow = chest.getItem() instanceof IronManArmorItem item ? IronManBattleDamage.glowmask(p, chest, item, SKIN_GLOW) : SKIN_GLOW;
		Matrix4f[] at = new Matrix4f[f.bones.length];
		Matrix3f[] turn = new Matrix3f[f.bones.length];
		for (int i = 0; i < at.length; i++) {
			if (f.bones[i] != null) {
				at[i] = new Matrix4f(base).mul(matrix(f.bones[i]));
				turn[i] = new Matrix3f(at[i]).invert().transpose(); // squashed plates keep honest normals
			}
		}
		// from inside, the shut helmet would only be a wall in front of the lens
		boolean noHelmet = inside && t > c.beat("eyes");
		pass(c, f, at, turn, buffers.getBuffer(RenderType.armorCutoutNoCull(skin)), light, 0, noHelmet);
		pass(c, f, at, turn, buffers.getBuffer(RenderType.armorCutoutNoCull(ATLAS)), light, 1, noHelmet);
		if (glow != null) {
			pass(c, f, at, turn, buffers.getBuffer(RenderType.eyes(glow)), LightTexture.FULL_BRIGHT, 2, noHelmet);
		}
		pass(c, f, at, turn, buffers.getBuffer(RenderType.eyes(ATLAS_GLOW)), LightTexture.FULL_BRIGHT, 3, noHelmet);
	}

	private static final java.util.Map<String, boolean[]> MASKS = new java.util.HashMap<>();

	/**
	 * Only the bones named {@code which}, on a suit that stands at {@code base} (units, feet at 0); {@code skin} null = undamaged. With
	 * {@code blend} they ease from where the clip has them to where the shut suit has them ({@code rest}).
	 */
	static void pieces(HulkbusterClip c, HulkbusterClip.Frame f, String which, Matrix4f base, @Nullable ResourceLocation skin, @Nullable Matrix4f rest, float blend,
			MultiBufferSource buffers, int light) {
		prepare(c);
		boolean[] on = MASKS.computeIfAbsent(which, k -> {
			boolean[] m = new boolean[c.bones.size()];
			for (int i = 0; i < m.length; i++) {
				m[i] = c.bones.get(i).name().matches(k);
			}
			return m;
		});
		Matrix4f[] at = new Matrix4f[f.bones.length];
		Matrix3f[] turn = new Matrix3f[f.bones.length];
		for (int i = 0; i < at.length; i++) {
			if (on[i] && f.bones[i] != null) {
				at[i] = new Matrix4f(base).mul(matrix(f.bones[i]));
				if (blend > 0f && rest != null && !c.bones.get(i).name().startsWith("pod_")) {
					at[i].lerp(rest, blend);
				}
				turn[i] = new Matrix3f(at[i]).invert().transpose();
			}
		}
		pass(c, f, at, turn, buffers.getBuffer(RenderType.armorCutoutNoCull(skin == null ? SKIN : skin)), light, 0, false);
		pass(c, f, at, turn, buffers.getBuffer(RenderType.armorCutoutNoCull(ATLAS)), light, 1, false);
		if (skin == null) {
			pass(c, f, at, turn, buffers.getBuffer(RenderType.eyes(SKIN_GLOW)), LightTexture.FULL_BRIGHT, 2, false);
			pass(c, f, at, turn, buffers.getBuffer(RenderType.eyes(ATLAS_GLOW)), LightTexture.FULL_BRIGHT, 3, false);
		}
	}

	/** {@code kind}: 0 the skin faces, 1 the insides and machinery, 2 / 3 their lights. */
	private static void pass(HulkbusterClip c, HulkbusterClip.Frame f, Matrix4f[] at, Matrix3f[] turn, VertexConsumer vc, int light, int kind,
			boolean noHelmet) {
		List<HulkbusterClip.Quad> quads = c.quads;
		Vector3f v = new Vector3f(), n = new Vector3f();
		boolean lights = kind >= 2, skin = kind % 2 == 0;
		for (int i = 0; i < quads.size(); i++) {
			HulkbusterClip.Quad q = quads.get(i);
			if (q.skin() != skin || at[q.bone()] == null || noHelmet && helmet[q.bone()]) {
				continue;
			}
			int g = groups[i];
			if (g == KNEES && q.normal()[2] < 0f && c.bones.get(q.bone()).name().startsWith("body")) {
				g = REACTOR;
			}
			float k = !lights ? 1f : g == MACHINE ? 1f : f.lights[g];
			if (k <= 0.01f) {
				continue;
			}
			float[] pos = q.pos(), uv = q.uv();
			n.set(q.normal()[0], q.normal()[1], q.normal()[2]);
			turn[q.bone()].transform(n).normalize();
			if (!q.over()) {
				at[q.bone()].transformPosition(pos[0], pos[1], pos[2], v);
				if (v.dot(n) > 0f) {
					continue; // seen from behind: its inside has a face of its own
				}
			}
			int col = lights ? Math.round(255f * Math.min(1f, k)) : 255;
			for (int j = 0; j < 4; j++) {
				at[q.bone()].transformPosition(pos[j * 3], pos[j * 3 + 1], pos[j * 3 + 2], v);
				vc.addVertex(v.x, v.y, v.z).setColor(col, col, col, 255).setUv(skin ? uv[j * 2] * 2f : uv[j * 2], uv[j * 2 + 1])
						.setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(n.x, n.y, n.z);
			}
		}
	}
}
