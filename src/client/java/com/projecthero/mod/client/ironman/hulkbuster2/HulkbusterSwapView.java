package com.projecthero.mod.client.ironman.hulkbuster2;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterClip;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterPlates;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterSwap;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Hulkbuster V2: a wrecked part is changed on the worn suit by Veronica's repair pod ({@link HulkbusterRepairClip}). The chest and
 * the helmet are mended where they are; a lost arm or leg drops off a closed joint and the pod plugs in a whole new one.
 *
 * <p>The wearer is never drawn meanwhile ({@link HulkbusterPose#hideWearer}), whatever part it is and from whichever side (user's rule).
 */
public final class HulkbusterSwapView {
	private static final Map<UUID, Seen> SEEN = new HashMap<>();
	/** From inside only the pod's arms and the plates in them come up into the bottom of the view; a new arm comes in beside it. */
	private static final float LIFT = 2f, AHEAD = -4f, ARM_LIFT = 1f, ARM_AHEAD = -9f;
	/** How far (degrees) the suit leans on the leg it still has. */
	private static final float LEAN = 5f;

	/** One swap as this client sees it. */
	private static final class Seen {
		long start;
		double clock;
		float heard;
		/** Where the wearer stood when each wrecked plate or limb was let go (x, y, z, yaw). */
		final double[][] fell = new double[8][];
	}

	private HulkbusterSwapView() {
	}

	private static double age(Player p, HulkbusterSwap swap, float partial) {
		Seen s = SEEN.get(p.getUUID());
		return s != null && s.start == swap.start() ? s.clock + partial : p.level().getGameTime() + partial - swap.start();
	}

	private static float age(Player p, float partial) {
		return (float) age(p, HulkbusterPlates.swap(p), partial);
	}

	/** v0.18.11, for the HUD: the part being replaced and how far it is, or null. */
	public static float[] coming(Player p, float partial) {
		int part = mending(p);
		return part < 0 ? null : new float[] { part, net.minecraft.util.Mth.clamp(age(p, partial) / HulkbusterPlates.swap(p).ticks(), 0f, 1f) };
	}

	/** The part the pod works on, or -1. */
	static int mending(Player p) {
		HulkbusterSwap swap = HulkbusterPlates.swap(p);
		return swap.active() && HulkbusterPlates.wearing(p) ? swap.part() : -1;
	}

	static boolean arm(int part) {
		return part == HulkbusterPlates.RARM || part == HulkbusterPlates.LARM;
	}

	static boolean leg(int part) {
		return part == HulkbusterPlates.RLEG || part == HulkbusterPlates.LLEG;
	}

	/** First person: how far the hand of a changing arm is out of view, 0..1. */
	static float handAway(Player p, boolean right, float partial) {
		if (mending(p) != (right ? HulkbusterPlates.RARM : HulkbusterPlates.LARM)) {
			return 0f;
		}
		float a = age(p, partial);
		return HulkbusterBuildView.ease(a, 0f, HulkbusterSwap.DROP) * (1f - HulkbusterBuildView.ease(a, HulkbusterSwap.TICKS - 9f, HulkbusterSwap.TICKS));
	}

	/** From inside the helmet: how much of the view is dark while its visor is off and coming back, 0..1. */
	static float blackout(Player p, float partial) {
		if (mending(p) != HulkbusterPlates.HEAD) {
			return 0f;
		}
		float t = age(p, partial);
		float[] at = { 28f, 90f, 95f }, lasts = { 5f, 4f, 3f };
		for (int i = 0; i < at.length; i++) {
			float d = t - at[i];
			if (d >= 0f && d < lasts[i]) {
				return ((int) (d * 1.3f) % 2 == 0 ? 0.6f : 0.25f) * (1f - d / lasts[i] * 0.5f);
			}
		}
		return 0f;
	}

	/** Has the mended part its lights back? */
	static boolean lit(Player p) {
		return age(p, 0f) >= HulkbusterRepairClip.of(mending(p)).beat("lit");
	}

	/** Degrees the suit rocks under the pod's arms. */
	static float rock(Player p, float partial) {
		int part = mending(p);
		return part < 0 ? 0f : HulkbusterRepairView.rock(part, age(p, partial));
	}

	/** The whole suit leans on the leg it still has until the new one stamps down; {@code pose} stands on the ground, its right at +x. */
	public static void lean(Player p, PoseStack pose, float partial) {
		int part = mending(p);
		if (!leg(part)) {
			return;
		}
		float t = age(p, partial), k = HulkbusterBuildView.ease(t, 3f, 11f) * (1f - HulkbusterBuildView.ease(t, 58f, 61f)), side = part == HulkbusterPlates.RLEG ? 1f : -1f;
		float foot = -side * 2f * 0.9375f / 16f;
		pose.translate(foot, 0f, 0f);
		pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(side * LEAN * k));
		pose.translate(-foot, 0f, 0f);
	}

	/** The pod, the wreck, the new plates or limb, on the worn suit; {@code pose} is the player model's. */
	static void hang(AbstractClientPlayer p, PlayerModel<AbstractClientPlayer> m, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
		int part = mending(p);
		Matrix4f base = part(pose, m.body, PartPose.ZERO);
		float t = age(p, partial);
		Matrix4f turned = null;
		if (part == HulkbusterPlates.HEAD) { // it looks where he looks until the pod hooks on, and again once it has gone
			turned = part(pose, m.head, PartPose.ZERO).lerp(base, HulkbusterBuildView.ease(t, 4f, 17f) * (1f - HulkbusterBuildView.ease(t, 100f, 111f)));
		} else if (part != HulkbusterPlates.TORSO) { // the pod holds it still; then it swings with his stride again
			ModelPart limb = part == HulkbusterPlates.RARM ? m.rightArm : part == HulkbusterPlates.LARM ? m.leftArm : part == HulkbusterPlates.RLEG ? m.rightLeg : m.leftLeg;
			turned = part(pose, limb, limb.getInitialPose()).lerp(base, HulkbusterBuildView.ease(t, 0f, 2.5f) * (1f - HulkbusterBuildView.ease(t, 63f, 74f)));
		}
		mend(p, part, t, base, turned, buffers, light, false);
	}

	/** The suit's own space (its skin's pixels, y up from the soles, facing -z) on a part of the model as it is posed now, at full size. */
	private static Matrix4f part(PoseStack pose, ModelPart part, PartPose rest) {
		float x = part.xScale, y = part.yScale, z = part.zScale; // the pilot's own head is drawn small inside the helmet
		part.xScale = part.yScale = part.zScale = 1f;
		pose.pushPose();
		part.translateAndRotate(pose);
		Matrix4f out = new Matrix4f(pose.last().pose()).translate(-rest.x / 16f, -rest.y / 16f, -rest.z / 16f).scale(1f / 16f, -1f / 16f, 1f / 16f).translate(0f, -24f, 0f);
		pose.popPose();
		part.xScale = x;
		part.yScale = y;
		part.zScale = z;
		return out;
	}

	private static void mend(AbstractClientPlayer p, int part, float t, Matrix4f base, @Nullable Matrix4f turned, MultiBufferSource buffers, int light, boolean inside) {
		Seen s = SEEN.get(p.getUUID());
		Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
		HulkbusterRepairClip clip = HulkbusterRepairClip.of(part);
		Matrix4f[] fell = new Matrix4f[clip.plates.size()];
		for (int i = 0; s != null && i < fell.length; i++) {
			double[] f = s.fell[i];
			if (f != null) {
				fell[i] = stood(new Matrix4f(), new Vec3(f[0], f[1], f[2]).subtract(cam), (float) f[3]);
			}
		}
		HulkbusterRepairView.draw(clip, part, t, base, turned, HulkbusterPlateSkin.wrecked(), HulkbusterPlateSkin.fresh(p), buffers, light, fell, inside);
	}

	/** The suit's own space for a wearer who stands at {@code at} (from the camera), facing {@code yaw}. */
	private static Matrix4f stood(Matrix4f from, Vec3 at, float yaw) {
		return from.translate((float) at.x, (float) at.y, (float) at.z).rotateY((180f - yaw) * Mth.DEG_TO_RAD)
				.scale(-HulkbusterClip.UNIT, HulkbusterClip.UNIT, HulkbusterClip.UNIT);
	}

	static void clear() {
		SEEN.clear();
	}

	/** Once a tick for every player in view: the clock, the sounds, a small shake for the wearer. */
	static void tick(Minecraft mc, AbstractClientPlayer p) {
		HulkbusterSwap swap = HulkbusterPlates.swap(p);
		if (!swap.active()) {
			SEEN.remove(p.getUUID());
			return;
		}
		Seen s = SEEN.get(p.getUUID());
		if (s == null || s.start != swap.start()) {
			s = new Seen();
			s.start = swap.start();
			s.clock = mc.level.getGameTime() - swap.start();
			SEEN.put(p.getUUID(), s);
		}
		s.clock += 1.0;
		double off = mc.level.getGameTime() - swap.start() - s.clock;
		s.clock += Math.abs(off) > 20 ? off : off * 0.1;
		HulkbusterRepairClip clip = HulkbusterRepairClip.of(swap.part());
		HulkbusterRepairView.sounds(p, swap.part(), s.heard, (float) s.clock);
		s.heard = (float) s.clock;
		for (int i = 0; i < clip.letGo.size(); i++) {
			if (s.fell[i] == null && s.clock >= clip.letGo.get(i)) {
				s.fell[i] = new double[] { p.getX(), p.getY(), p.getZ(), p.yBodyRot };
			}
		}
	}

	/** From the wearer's own eyes (everybody else sees {@link HulkbusterRepairLayer}). */
	static void render(WorldRenderContext context, float partial) {
		Minecraft mc = Minecraft.getInstance();
		AbstractClientPlayer p = mc.player;
		int part = p == null ? -1 : mending(p);
		if (part < 0 || part == HulkbusterPlates.HEAD || p.isInvisible() || !HulkbusterBuildRenderer.ownEyes(p)) {
			return; // the helmet's pod is behind and above him: only the visor blinks
		}
		float t = age(p, partial), down = HulkbusterBuildView.ease(t, 61f, 72f);
		Matrix4f base = stood(new Matrix4f(context.matrixStack().last().pose()), p.getPosition(partial).subtract(context.camera().getPosition()), p.getViewYRot(partial));
		if (arm(part)) {
			base.translate(0f, Mth.lerp(down, ARM_LIFT, -9f), Mth.lerp(down, ARM_AHEAD, -3f));
		} else if (!leg(part)) {
			base.translate(0f, LIFT, AHEAD);
		}
		mend(p, part, t, base, null, context.consumers(), mc.getEntityRenderDispatcher().getPackedLightCoords(p, partial), true);
	}
}
