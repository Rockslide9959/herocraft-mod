package com.projecthero.mod.client.luffy;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.client.mutation.ElasticityClient;
import com.projecthero.mod.luffy.Luffy;
import com.projecthero.mod.luffy.LuffyGear;
import com.projecthero.mod.luffy.network.LuffyFxPayload;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.7 Luffy, client: the rubber limbs. A {@link LuffyFxPayload} starts a stretch; {@link #apply} (from {@code HumanoidModelMixin},
 * after the other poses) aims the limb where he punched and lengthens it with {@link ElasticityClient#stretchArm} -- out fast, a beat
 * at full reach, then a snap back. Gear 3's giant limb is the same arm made fat. Snakeman's arm bends (a side swing over the punch).
 * The Gears also reshape the body (Boundman bulky, Snakeman lean, Tankman round, Gear 5's rubbery sway). Keyed by entity id; cleared on
 * disconnect.
 */
public final class LuffyLimbs {
	private record Stretch(int limb, float length, float girth, long start, int ticks, int style, float pitch) {
	}

	private static final Map<Integer, List<Stretch>> ACTIVE = new ConcurrentHashMap<>();

	private LuffyLimbs() {
	}

	public static void reset() {
		ACTIVE.clear();
	}

	public static void accept(LuffyFxPayload p) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) {
			return;
		}
		ACTIVE.computeIfAbsent(p.entity(), k -> new ArrayList<>())
				.add(new Stretch(p.limb(), p.length(), p.girth(), mc.level.getGameTime(), Math.max(2, p.ticks()), p.style(), p.pitch()));
	}

	/** 0..1: how far out the limb is at {@code age} of {@code ticks}. */
	static float reach(float age, int ticks) {
		float out = Math.max(1.5f, ticks * 0.3f);
		float back = Math.max(2f, ticks * 0.3f);
		if (age < out) {
			return Mth.clamp(age / out, 0f, 1f);
		}
		if (age > ticks - back) {
			return Mth.clamp((ticks - age) / back, 0f, 1f);
		}
		return 1f;
	}

	/** Any stretch running on this entity (the tint layer blackens the stretched arm with Armament). */
	public static boolean stretching(Player p) {
		List<Stretch> l = ACTIVE.get(p.getId());
		return l != null && !l.isEmpty();
	}

	public static void apply(Player p, HumanoidModel<?> m) {
		if (!Luffy.hasPower(p)) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) {
			return;
		}
		float partial = mc.getTimer().getGameTimeDeltaPartialTick(false);
		float t = p.tickCount + partial;
		body(p, m, t);
		List<Stretch> l = ACTIVE.get(p.getId());
		if (l == null || l.isEmpty()) {
			return;
		}
		float now = mc.level.getGameTime() + partial;
		float scale = p.getScale();
		for (Iterator<Stretch> it = l.iterator(); it.hasNext();) {
			Stretch s = it.next();
			float age = now - s.start();
			if (age > s.ticks() + 1) {
				it.remove();
				continue;
			}
			float k = reach(age, s.ticks());
			float px = 10f + Math.max(0f, s.length() * 16f / Math.max(0.3f, scale) - 10f) * k;
			float girth = 1f + (Math.min(4f, s.girth()) - 1f) * Math.min(1f, k * 1.4f);
			float pitch = s.pitch() * Mth.DEG_TO_RAD;
			boolean curve = (s.style() & LuffyFxPayload.CURVE) != 0;
			switch (s.limb()) {
				case LuffyFxPayload.RIGHT_ARM -> aim(m.rightArm, px, girth, pitch, curve ? Mth.sin(age * 0.9f) * 0.5f : 0f);
				case LuffyFxPayload.LEFT_ARM -> aim(m.leftArm, px, girth, pitch, curve ? -Mth.sin(age * 0.9f) * 0.5f : 0f);
				case LuffyFxPayload.BOTH_ARMS -> {
					aim(m.rightArm, px, girth, pitch, -0.12f);
					aim(m.leftArm, px, girth, pitch, 0.12f);
				}
				case LuffyFxPayload.GATLING -> {
					// many fists: the two arms pump in and out at different beats
					float a = 0.5f + 0.5f * Mth.sin(age * 2.6f);
					float b = 0.5f + 0.5f * Mth.sin(age * 2.6f + 2.1f);
					float wob = curve ? 0.4f : 0.15f;
					aim(m.rightArm, 10f + (px - 10f) * a, girth, pitch + Mth.sin(age * 1.7f) * 0.25f, Mth.sin(age * 1.3f) * wob - 0.1f);
					aim(m.leftArm, 10f + (px - 10f) * b, girth, pitch + Mth.cos(age * 1.9f) * 0.25f, Mth.cos(age * 1.1f) * wob + 0.1f);
				}
				case LuffyFxPayload.RIGHT_LEG -> aim(m.rightLeg, px, girth, pitch * 0.5f, 0f);
				case LuffyFxPayload.LEFT_LEG -> aim(m.leftLeg, px, girth, pitch * 0.5f, 0f);
				default -> {
				}
			}
		}
		if (m instanceof net.minecraft.client.model.PlayerModel<?> pm) {
			pm.rightSleeve.copyFrom(m.rightArm);
			pm.leftSleeve.copyFrom(m.leftArm);
			pm.rightPants.copyFrom(m.rightLeg);
			pm.leftPants.copyFrom(m.leftLeg);
		}
	}

	/** Points the limb along the look (pitch) and stretches it to {@code px}; {@code yaw} swings it sideways (the bend). */
	private static void aim(ModelPart limb, float px, float girth, float pitch, float yaw) {
		limb.xRot = -Mth.HALF_PI + pitch;
		limb.yRot = yaw;
		limb.zRot = 0f;
		ElasticityClient.stretchArm(limb, px, girth);
	}

	/** The Gear's body (no GeckoLib model: the player model itself reshaped). */
	private static void body(Player p, HumanoidModel<?> m, float t) {
		LuffyGear g = Luffy.gear(p);
		switch (g) {
			case BOUNDMAN -> {
				float breathe = 1f + 0.04f * Mth.sin(t * 0.5f);
				m.body.xScale *= 1.6f * breathe;
				m.body.zScale *= 1.7f * breathe;
				m.rightArm.x -= 2.5f;
				m.leftArm.x += 2.5f;
				for (ModelPart arm : new ModelPart[] { m.rightArm, m.leftArm }) {
					arm.xScale *= 1.7f;
					arm.zScale *= 1.7f;
				}
				for (ModelPart leg : new ModelPart[] { m.rightLeg, m.leftLeg }) {
					leg.xScale *= 1.2f;
					leg.zScale *= 1.2f;
					leg.yScale *= 0.85f;
				}
				m.rightArm.xRot = Math.min(m.rightArm.xRot, -0.35f);
				m.leftArm.xRot = Math.min(m.leftArm.xRot, -0.35f);
			}
			case SNAKEMAN -> {
				m.body.xScale *= 0.9f;
				m.body.yScale *= 1.05f;
				for (ModelPart arm : new ModelPart[] { m.rightArm, m.leftArm }) {
					arm.xScale *= 1.15f;
					arm.zScale *= 1.15f;
				}
				m.rightArm.zRot += Mth.sin(t * 0.35f) * 0.12f;
				m.leftArm.zRot -= Mth.sin(t * 0.35f) * 0.12f;
			}
			case TANKMAN -> {
				float breathe = 1f + 0.05f * Mth.sin(t * 0.4f);
				m.body.xScale *= 2.4f * breathe;
				m.body.zScale *= 2.8f * breathe;
				m.body.yScale *= 1.1f;
				m.rightArm.x -= 5.5f;
				m.leftArm.x += 5.5f;
				for (ModelPart limb : new ModelPart[] { m.rightArm, m.leftArm, m.rightLeg, m.leftLeg }) {
					limb.xScale *= 1.4f * breathe;
					limb.zScale *= 1.4f * breathe;
				}
				m.rightLeg.x -= 1.5f;
				m.leftLeg.x += 1.5f;
			}
			case GEAR5 -> {
				// cartoon rubber: everything sways and wobbles a little
				m.rightArm.zRot += Mth.sin(t * 0.3f) * 0.18f;
				m.leftArm.zRot -= Mth.sin(t * 0.3f + 1f) * 0.18f;
				m.head.yScale *= 1f + 0.04f * Mth.sin(t * 0.25f);
			}
			default -> {
			}
		}
		if (Luffy.shrunk(p)) {
			m.head.xScale *= 1.25f;
			m.head.yScale *= 1.25f;
			m.head.zScale *= 1.25f;
		}
		if (m instanceof net.minecraft.client.model.PlayerModel<?> pm) {
			pm.jacket.copyFrom(m.body);
		}
		m.hat.copyFrom(m.head);
	}
}
