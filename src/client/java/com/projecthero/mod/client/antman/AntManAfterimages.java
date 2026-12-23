package com.projecthero.mod.client.antman;

import java.util.ArrayDeque;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.joml.Matrix3f;
import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.antman.AntMan;
import com.projecthero.mod.antman.data.AntManState;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: Ant-Man's afterimages, the films' shrink look (the lab fight: a string of cool, see-through copies of the whole suit
 * along his path, each at its in-between size, fading in about a third of a second).
 *
 * <p>While he is resizing, dashing or blinking ({@code AntManState.trailUntil}), sprinting tiny or flying Antony, every viewer's
 * {@link AntManLayer} drops a snapshot every half tick: the exact world matrix and limb poses the suit was just drawn with. After
 * the entities, each snapshot younger than {@link #LIFE} ticks is drawn again, the suit tinted silver-blue and full-bright,
 * {@link #ALPHA} fading to nothing as it ages; the very newest (still inside his body) is skipped.
 */
public final class AntManAfterimages {
	static final float LIFE = 7f;
	static final float ALPHA = 0.55f;
	static final float SPACING = 0.5f;
	static final int MAX = 14;
	/** Silver-blue. */
	static final int TINT = 0xB4CCFF;

	private record Snap(float time, Matrix4f world, Matrix3f normal, PartPose[] parts, float fold, ResourceLocation skin, boolean slim, float speedTint) {
	}

	private static final Map<Integer, ArrayDeque<Snap>> SNAPS = new ConcurrentHashMap<>();
	/** Set by the film harness: draw them whatever he is doing. */
	public static volatile boolean forceAll;

	private AntManAfterimages() {
	}

	public static void clearSessionState() {
		SNAPS.clear();
	}

	/** He leaves afterimages right now. */
	public static boolean wants(AbstractClientPlayer p, double time) {
		AntManState s = AntMan.peek(p);
		if (s == null || !s.hasPower) {
			return false;
		}
		if (forceAll || s.trailUntil > time || AntMan.resizing(s, time)) {
			return true;
		}
		double moved = p.getDeltaMovement().horizontalDistance();
		if (s.size == AntManState.SIZE_TINY && (p.isSprinting() || moved > 0.25)) {
			return true;
		}
		return p.getVehicle() instanceof com.projecthero.mod.antman.entity.AntEntity a && a.getDeltaMovement().length() > 0.25;
	}

	static void record(PoseStack pose, AbstractClientPlayer p, PlayerModel<AbstractClientPlayer> parent, float partial) {
		if (p.level() == null) {
			return;
		}
		float time = p.level().getGameTime() + partial;
		ArrayDeque<Snap> q = SNAPS.get(p.getId());
		if (!wants(p, time)) {
			return;
		}
		if (q == null) {
			q = new ArrayDeque<>();
			SNAPS.put(p.getId(), q);
		}
		Snap last = q.peekLast();
		if (last != null && time - last.time < SPACING && time >= last.time) {
			return;
		}
		Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
		Matrix4f world = new Matrix4f().translation((float) cam.x, (float) cam.y, (float) cam.z).mul(pose.last().pose());
		ModelPart[] src = { parent.head, parent.body, parent.rightArm, parent.leftArm, parent.rightLeg, parent.leftLeg };
		PartPose[] parts = new PartPose[src.length];
		for (int i = 0; i < src.length; i++) {
			parts[i] = src[i].storePose();
		}
		AntManState s = AntMan.peek(p);
		float speed = s != null && s.size == AntManState.SIZE_GIANT ? 1f : 0f;
		q.addLast(new Snap(time, world, new Matrix3f(pose.last().normal()), parts, AntManRender.fold(p, partial), AntManRender.skin(p), AntManRender.slim(p),
				speed));
		while (q.size() > MAX) {
			q.pollFirst();
		}
	}

	public static void render(WorldRenderContext ctx) {
		if (SNAPS.isEmpty()) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) {
			SNAPS.clear();
			return;
		}
		float partial = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		float now = mc.level.getGameTime() + partial;
		Vec3 cam = ctx.camera().getPosition();
		MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
		PoseStack pose = new PoseStack();
		for (Iterator<Map.Entry<Integer, ArrayDeque<Snap>>> it = SNAPS.entrySet().iterator(); it.hasNext();) {
			ArrayDeque<Snap> q = it.next().getValue();
			while (!q.isEmpty() && (now - q.peekFirst().time > LIFE || now < q.peekFirst().time - 40f)) {
				q.pollFirst();
			}
			if (q.isEmpty()) {
				it.remove();
				continue;
			}
			for (Snap s : q) {
				float age = now - s.time;
				if (age < 0.75f) {
					continue; // still inside him
				}
				float life = 1f - age / LIFE;
				int a = (int) (255 * ALPHA * life * life);
				if (a <= 2) {
					continue;
				}
				PlayerModel<LivingEntity> m = AntManRender.model(s.slim);
				ModelPart[] dst = { m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg };
				for (int i = 0; i < dst.length; i++) {
					dst[i].loadPose(s.parts[i]);
				}
				m.hat.copyFrom(m.head);
				m.jacket.copyFrom(m.body);
				m.rightSleeve.copyFrom(m.rightArm);
				m.leftSleeve.copyFrom(m.leftArm);
				m.rightPants.copyFrom(m.rightLeg);
				m.leftPants.copyFrom(m.leftLeg);
				m.setAllVisible(true);
				pose.pushPose();
				pose.last().pose().set(new Matrix4f().translation((float) -cam.x, (float) -cam.y, (float) -cam.z).mul(s.world));
				pose.last().normal().set(s.normal);
				int color = (a << 24) | TINT;
				AntManRender.draw(pose, buffers, RenderType.entityTranslucentEmissive(s.skin), 0xF000F0, OverlayTexture.NO_OVERLAY, color, m, s.fold);
				pose.popPose();
			}
		}
		buffers.endBatch();
	}
}
