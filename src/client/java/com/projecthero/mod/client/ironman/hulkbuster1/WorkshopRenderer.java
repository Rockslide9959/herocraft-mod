package com.projecthero.mod.client.ironman.hulkbuster1;

import java.util.List;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.ironman.IronManBattleDamage;
import com.projecthero.mod.client.ironman.IronManHulkbusterModel;
import com.projecthero.mod.ironman.HulkbusterParts;
import com.projecthero.mod.ironman.entity.HulkbusterPodEntity;
import com.projecthero.mod.ironman.hulkbuster1.WorkshopClip;
import com.projecthero.mod.ironman.hulkbuster1.WorkshopTime;
import com.projecthero.mod.ironman.item.IronManArmorItem;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.NonNullList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * v0.18.11 Hulkbuster I: draws a suit-up as the approved preview does -- the workshop pod, its arms and every thick piece from the baked
 * clip, in the suit's own (damaged) skin, with the ordinary player, in whatever they wear, held inside.
 */
public final class WorkshopRenderer {
	private static final ResourceLocation ATLAS = ProjectHeroMod.id("textures/armor/hulkbuster_1_build.png");
	private static final ResourceLocation ATLAS_GLOW = ProjectHeroMod.id("textures/armor/hulkbuster_1_build_glowmask.png");
	private static final ResourceLocation SKIN_GLOW = ProjectHeroMod.id("textures/armor/hulkbuster_body_glowmask.png");
	private static final float PX = 1f / 16f;
	private static final int HEAD_SLOT = 3;
	private static final float COLLAR_SINK = 14f;

	/** The pilot is being drawn for their own first person view: no head, no helmet round the lens. */
	static boolean inside;
	private static boolean nested;

	private WorkshopRenderer() {
	}

	private static boolean ownEyes(Entity p) {
		Minecraft mc = Minecraft.getInstance();
		return p == mc.player && mc.getCameraEntity() == p && mc.options.getCameraType().isFirstPerson();
	}

	// ------------------------------------------------------------------ the pilot

	/** From {@code PlayerRenderer.render}: true = drawn here (or shut inside the suit); the caller must not go on. */
	public static boolean renderPlayer(PlayerRenderer renderer, AbstractClientPlayer p, float yaw, float partial, PoseStack pose, MultiBufferSource buffers,
			int light) {
		if (nested || !WorkshopView.active(p)) {
			return false;
		}
		if (WorkshopView.pilot(p, partial) == null || p.isInvisible()) {
			return true;
		}
		// never the Hulkbuster's own pieces on the pilot (a tick early / late over the network), nor a helmet over the lens
		NonNullList<ItemStack> armour = p.getInventory().armor;
		ItemStack[] was = armour.toArray(ItemStack[]::new);
		float body = p.yBodyRot, bodyO = p.yBodyRotO;
		nested = true;
		try {
			p.yBodyRot = p.yBodyRotO = WorkshopView.yaw(p, partial, body); // the way the pod holds them, wherever they look
			for (int i = 0; i < was.length; i++) {
				if (inside && i == HEAD_SLOT || was[i].getItem() instanceof IronManArmorItem a && HulkbusterParts.SUIT_ID.equals(a.suitId())) {
					armour.set(i, ItemStack.EMPTY);
				}
			}
			renderer.render(p, yaw, partial, pose, buffers, light);
		} finally {
			for (int i = 0; i < was.length; i++) {
				armour.set(i, was[i]);
			}
			WorkshopView.whole(renderer.getModel());
			p.yBodyRot = body;
			p.yBodyRotO = bodyO;
			nested = false;
		}
		return true;
	}

	/** From {@code PlayerRenderer.scale}, before the model's own scale: put the pilot where the clip has them. */
	public static void place(AbstractClientPlayer p, PoseStack pose, float partial) {
		float[] m = nested ? WorkshopView.pilot(p, partial) : null;
		if (m == null) {
			return;
		}
		float s = PX / Math.max(0.01f, p.getScale());
		// the model's space here is the clip's with y turned over, in blocks
		pose.last().pose().mul(new Matrix4f(m[0], -m[4], m[8], 0f, -m[1], m[5], -m[9], 0f, m[2], -m[6], m[10], 0f, m[3] * s, -m[7] * s, m[11] * s, 1f));
		pose.last().normal().mul(new Matrix3f(m[0], -m[4], m[8], -m[1], m[5], -m[9], m[2], -m[6], m[10]));
	}

	// ------------------------------------------------------------------ pod and pieces

	/** From the pod's renderer; {@code pose} is at the pilot's spot. */
	public static void render(HulkbusterPodEntity pod, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
		WorkshopView.Watch w = WorkshopView.of(pod);
		if (w == null) {
			return;
		}
		float t = w.time(partial);
		WorkshopClip.Track track = w.track();
		if (t < 0f || WorkshopTime.over(t, w.up(), track) && (!w.up() || w.released)) {
			return;
		}
		t = Math.min(t, track.length);
		Entity e = pod.level().getEntity(pod.targetId());
		boolean own = e != null && ownEyes(e) && w.holds(t);
		if (own && e instanceof AbstractClientPlayer p && !WorkshopView.shut(w, t) && !WorkshopView.turning(w)) {
			pilotFromInside(p, partial, pose, buffers, light);
		}
		boolean suit = w.up() ? !w.released : t <= track.end;
		if (e instanceof Player p && p.isInvisible()) {
			suit = suit && !WorkshopView.shut(w, t);
		}
		List<WorkshopClip.Placed> all = track.play(t);
		float lamps = track.light(2, t);
		int lit = LightTexture.pack(Math.max(LightTexture.block(light), Math.round(lamps * 9f)), LightTexture.sky(light));
		pose.pushPose();
		pose.mulPose(new Quaternionf().rotationY((180f - pod.buildYaw()) * Mth.DEG_TO_RAD));
		pose.scale(-PX, PX, PX);
		Matrix4f base = new Matrix4f(pose.last().pose());
		pose.popPose();
		// from inside, the eyes come down to the worn suit's as it steps out: the collar goes down out of their way as the readouts light
		float sink = own && WorkshopView.shut(w, t) ? COLLAR_SINK * WorkshopView.ease(t, track.eyes - 1f, Math.min(track.eyes + 12f, track.end)) : 0f;
		int n = 0;
		WorkshopClip.Shape[] shapes = new WorkshopClip.Shape[all.size()];
		Matrix4f[] at = new Matrix4f[all.size()];
		for (WorkshopClip.Placed q : all) {
			String name = q.shape().name();
			// from inside, a helmet would only be a wall in front of the lens: just the faceplate, until it is shut
			if (!q.shape().pod() && !suit || own && q.shape().helmet() && !name.equals("visor")) {
				continue;
			}
			shapes[n] = q.shape();
			Matrix4f m = new Matrix4f(base);
			if (sink > 0f && name.startsWith("suit_") && !name.contains("arm")) {
				m.translate(0f, -sink, 0f);
			}
			at[n++] = m.mul(matrix(q.matrix()));
		}
		int tier = pod.plan().damageTier();
		ResourceLocation skin = IronManBattleDamage.hulkbusterBody(tier, false), glow = IronManBattleDamage.hulkbusterBody(tier, true);
		pass(shapes, at, n, buffers.getBuffer(RenderType.entityCutoutNoCull(skin == null ? IronManHulkbusterModel.TEXTURE : skin)), lit, true, null, t);
		pass(shapes, at, n, buffers.getBuffer(RenderType.entityCutoutNoCull(ATLAS)), lit, false, null, t);
		pass(shapes, at, n, buffers.getBuffer(RenderType.eyes(glow == null ? SKIN_GLOW : glow)), LightTexture.FULL_BRIGHT, true, track, t);
		pass(shapes, at, n, buffers.getBuffer(RenderType.eyes(ATLAS_GLOW)), LightTexture.FULL_BRIGHT, false, track, t);
		new WorkshopFx(w, t, all).draw(base, buffers.getBuffer(RenderType.debugQuads()), daylight(pod.level(), pod));
	}

	static float daylight(Level level, Entity e) {
		return Mth.clamp(level.getMaxLocalRawBrightness(e.blockPosition().above()) / 15f, 0.22f, 1f);
	}

	private static void pilotFromInside(AbstractClientPlayer p, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
		EntityRenderer<? super AbstractClientPlayer> r = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(p);
		if (!(r instanceof PlayerRenderer renderer)) {
			return;
		}
		inside = true;
		pose.pushPose();
		try {
			renderPlayer(renderer, p, p.getYRot(), partial, pose, buffers, light);
		} finally {
			pose.popPose();
			inside = false;
		}
	}

	static Matrix4f matrix(float[] m) {
		return new Matrix4f(m[0], m[4], m[8], 0f, m[1], m[5], m[9], 0f, m[2], m[6], m[10], 0f, m[3], m[7], m[11], 1f);
	}

	/** The skin faces or the machinery; {@code lights} not null = only what glows. */
	static void pass(WorkshopClip.Shape[] shapes, Matrix4f[] at, int count, VertexConsumer vc, int light, boolean skin, WorkshopClip.Track lights,
			float t) {
		Vector3f v = new Vector3f(), n = new Vector3f();
		boolean flat = com.mojang.blaze3d.systems.RenderSystem.getProjectionMatrix().m33() != 0f; // on a screen: looked at straight along z
		for (int s = 0; s < count; s++) {
			Matrix4f m = at[s];
			for (WorkshopClip.Quad q : shapes[s].quads()) {
				if (q.skin() != skin) {
					continue;
				}
				float k = lights == null ? 1f : lights.light(q.light(), t);
				if (k <= 0.01f) {
					continue;
				}
				float[] pos = q.pos(), uv = q.uv();
				m.transformDirection(q.normal()[0], q.normal()[1], q.normal()[2], n).normalize();
				if (!q.twoSided()) {
					m.transformPosition(pos[0], pos[1], pos[2], v);
					if (flat ? n.z < 0f : v.dot(n) > 0f) {
						continue; // seen from behind: its inside has a face of its own
					}
				}
				int col = Math.round(255f * Math.min(1f, k));
				for (int j = 0; j < 4; j++) {
					m.transformPosition(pos[j * 3], pos[j * 3 + 1], pos[j * 3 + 2], v);
					vc.addVertex(v.x, v.y, v.z).setColor(col, col, col, 255).setUv(uv[j * 2], uv[j * 2 + 1]).setOverlay(OverlayTexture.NO_OVERLAY)
							.setLight(light).setNormal(n.x, n.y, n.z);
				}
			}
		}
	}
}
