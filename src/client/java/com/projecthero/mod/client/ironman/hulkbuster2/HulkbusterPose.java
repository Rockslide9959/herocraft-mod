package com.projecthero.mod.client.ironman.hulkbuster2;

import com.projecthero.mod.client.HipBend;
import com.projecthero.mod.client.ironman.IronManFlightPose;
import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.ability.era1.EraThreeHulkbuster;
import com.projecthero.mod.ironman.suit.EraThree;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.11 Hulkbuster V2, third person: how 3.75 blocks of armour walks (half a man's steps, planted heavily, the shoulders rolling
 * against the hips) and its big moves (the HB2_* poses, driven by the server pose clock like every other suit's). The beats are the
 * server's own numbers ({@link EraThreeHulkbuster}), so a blow lands on the tick it hurts.
 */
public final class HulkbusterPose {
	/** Its stride next to an ordinary player's. */
	static final float STRIDE = 0.55f;

	private HulkbusterPose() {
	}

	static boolean walks(Player p) {
		return EraThree.HULKBUSTER.equals(IronManArmor.wornSuitId(p)) && !HulkbusterBuildView.active(p) && IronManFlightPose.kindOf(p) == IronManFlightPose.Kind.NONE
				&& !p.isPassenger() && !p.isFallFlying() && !p.isInWater() && p.getPose() == Pose.STANDING;
	}

	/** Where the stride is: one whole turn is two steps, a foot comes down at every half. */
	static float phase(Player p, float partial) {
		return p.walkAnimation.position(partial) * 0.6662f * STRIDE;
	}

	/** Under every move: its own walk and its own way of standing still. */
	public static void gait(Player p, HumanoidModel<?> m, float age) {
		float partial = net.minecraft.client.Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
		float w = HulkbusterSteps.weight(p, partial); // eases in once a flight or a landing has let go of the legs
		if (w <= 0.001f) {
			return;
		}
		float go = Mth.clamp(p.walkAnimation.speed(partial), 0f, 1f), ph = phase(p, partial);
		float swing = Mth.cos(ph);
		// the foot hurries through the air and sits on the ground: a flattened wave
		float leg = swing * (1.25f - 0.25f * swing * swing) * 0.95f * go;
		// off the ground: knees up on the way up, reaching for the ground on the way down
		float vy = (float) p.getDeltaMovement().y, air = p.onGround() ? 0f : Mth.clamp(Math.abs(vy) * 2f, 0f, 1f);
		set(m.rightLeg, w, Mth.lerp(air, leg, vy > 0 ? -0.7f : -0.12f), 0f, 0.045f);
		set(m.leftLeg, w, Mth.lerp(air, -leg, vy > 0 ? 0.25f : 0.12f), 0f, -0.045f);
		if (m.attackTime > 0f) {
			return;
		}
		float breath = Mth.sin(age * 0.045f) * 0.018f * (1f - go), out = 0.075f + breath + 0.05f * go + 0.3f * air;
		if (p.getMainHandItem().isEmpty() && p.getOffhandItem().isEmpty() && !p.isUsingItem()) {
			set(m.rightArm, w, -swing * 0.55f * go + breath, 0f, out);
			set(m.leftArm, w, swing * 0.55f * go + breath, 0f, -out);
		}
		m.body.yRot += swing * 0.07f * go * w;
		HipBend.pitch(m, w, 0.07f * go + breath * 0.5f + HulkbusterSwapView.rock(p, partial) * Mth.DEG_TO_RAD);
	}

	/** One move's pose ({@code t} ticks in, weight {@code w}). */
	public static void apply(HumanoidModel<?> m, int anim, float t, float w, float age) {
		float aimX = -Mth.HALF_PI + m.head.xRot, aimY = m.head.yRot;
		switch (anim) {
			case IronManAbilityFx.HB2_PILE -> {
				// the left hand pins them, the right fist goes up over the shoulder and comes down: five times, the last from full height
				float h = hammer(t);
				boolean last = t >= EraThreeHulkbuster.PILE_FIRST + (EraThreeHulkbuster.PILE_BLOWS - 2) * EraThreeHulkbuster.PILE_EVERY;
				set(m.leftArm, w, -1.15f, 0.3f, 0f);
				set(m.rightArm, w, Mth.lerp(h, last ? -3.0f : -2.6f, -0.95f), Mth.lerp(h, 0.15f, -0.35f), 0f);
				m.body.yRot = Mth.lerp(w, m.body.yRot, Mth.lerp(h, 0.3f, -0.25f));
				HipBend.pitch(m, w, Mth.lerp(h, -0.06f, 0.38f));
				brace(m, w, 0.38f);
				m.head.xRot = Mth.lerp(w, m.head.xRot, 0.35f);
			}
			case IronManAbilityFx.HB2_BALL -> {
				// both hands: over one shoulder and down, over the other and down, then flung ahead
				int a = EraThreeHulkbuster.BALL_FIRST, b = EraThreeHulkbuster.BALL_SECOND, c = EraThreeHulkbuster.BALL_RELEASE;
				float k, side0, side1;
				if (t < a) {
					k = t / a;
					side0 = 0f;
					side1 = 1f;
				} else if (t < b) {
					k = (t - a) / (b - a);
					side0 = 1f;
					side1 = -1f;
				} else {
					k = Mth.clamp((t - b) / (c - b), 0f, 1f);
					side0 = -1f;
					side1 = 0f;
				}
				float side = Mth.lerp(smooth(k), side0, side1);
				float up = t < b ? Mth.sin(Mth.PI * Mth.clamp(k, 0f, 1f)) : t < c ? smooth(k) : 1f - smooth((t - c) / 3f);
				float x = Mth.lerp(up, t < c ? -0.85f : -1.45f, -2.75f);
				set(m.rightArm, w, x, side * 0.45f - 0.18f, 0f);
				set(m.leftArm, w, x, side * 0.45f + 0.18f, 0f);
				m.body.yRot = Mth.lerp(w, m.body.yRot, side * 0.4f);
				HipBend.pitch(m, w, Mth.lerp(up, 0.35f, -0.12f));
				brace(m, w, 0.42f);
			}
			case IronManAbilityFx.HB2_TRAIN -> {
				// the shoulder goes first, forearms crossed in front of the chest, long pounding strides
				float run = Mth.cos(t * 0.85f);
				set(m.rightArm, w, -1.35f, -0.75f, 0f);
				set(m.leftArm, w, -1.05f, 0.7f, 0f);
				m.body.yRot = Mth.lerp(w, m.body.yRot, -0.3f);
				HipBend.pitch(m, w, 0.5f);
				set(m.rightLeg, w, run * 0.95f, 0f, 0.05f);
				set(m.leftLeg, w, -run * 0.95f, 0f, -0.05f);
				m.head.xRot = Mth.lerp(w, m.head.xRot, 0.1f);
			}
			case IronManAbilityFx.HB2_FAULT_LEAP -> {
				// up with one knee high and both fists overhead, held all the way down
				float k = smooth(t / 6f);
				set(m.rightArm, w, Mth.lerp(k, 0.5f, -2.85f), -0.15f, 0.12f);
				set(m.leftArm, w, Mth.lerp(k, 0.5f, -2.85f), 0.15f, -0.12f);
				set(m.rightLeg, w, Mth.lerp(k, 0.25f, -1.15f), 0f, 0.06f);
				set(m.leftLeg, w, Mth.lerp(k, 0.25f, 0.2f), 0f, -0.06f);
				HipBend.pitch(m, w, Mth.lerp(k, 0.2f, -0.15f));
			}
			case IronManAbilityFx.HB2_FAULT_STOMP -> {
				// the foot is through the ground and both fists with it; slowly up again
				float k = smooth((t - 7f) / 9f);
				set(m.rightArm, w, Mth.lerp(k, -0.75f, -0.2f), -0.1f, Mth.lerp(k, 0.1f, 0.3f));
				set(m.leftArm, w, Mth.lerp(k, -0.75f, -0.2f), 0.1f, Mth.lerp(k, -0.1f, -0.3f));
				set(m.rightLeg, w, Mth.lerp(k, -0.6f, -0.2f), 0f, 0.1f);
				set(m.leftLeg, w, Mth.lerp(k, 0.55f, 0.2f), 0f, -0.1f);
				HipBend.pitch(m, w, Mth.lerp(k, 0.55f, 0.08f));
				m.head.xRot = Mth.lerp(w, m.head.xRot, Mth.lerp(k, -0.15f, m.head.xRot));
			}
			case IronManAbilityFx.HB2_BROADSIDE -> {
				// feet bolted down wide, chest out, both palms on the target; the shots shake it
				float set = smooth(t / EraThreeHulkbuster.SIDE_BRACE);
				float fire = t < EraThreeHulkbuster.SIDE_BRACE ? 0f : 1f;
				float shake = Mth.sin(age * 2.9f) * 0.022f * fire;
				float beat = (t - EraThreeHulkbuster.SIDE_BRACE) % 10f; // the palms fire in turn, five ticks apart
				float kickL = fire * kick(beat - 2f), kickR = fire * kick(beat - 7f);
				set(m.rightArm, w, Mth.lerp(set, 0.6f, aimX) - kickR + shake, Mth.lerp(set, 0f, aimY + 0.28f), Mth.lerp(set, 0.5f, 0f));
				set(m.leftArm, w, Mth.lerp(set, 0.6f, aimX) - kickL - shake, Mth.lerp(set, 0f, aimY - 0.28f), Mth.lerp(set, -0.5f, 0f));
				HipBend.pitch(m, w, -0.14f * set + shake);
				set(m.rightLeg, w, 0.12f, 0.15f, 0.26f * set);
				set(m.leftLeg, w, -0.12f, -0.15f, -0.26f * set);
			}
			case IronManAbilityFx.HB2_JACK -> {
				// the hammer arm drives out and back once a blow, the other hand steadies it
				float c = (t % EraThreeHulkbuster.JACK_EVERY) / EraThreeHulkbuster.JACK_EVERY;
				float back = c < 0.35f ? smooth(c / 0.35f) : 1f - smooth((c - 0.35f) / 0.65f);
				set(m.rightArm, w, aimX + back * 0.55f, aimY - 0.12f, 0f);
				set(m.leftArm, w, aimX + 0.35f + back * 0.2f, aimY + 0.65f, 0f);
				m.body.yRot = Mth.lerp(w, m.body.yRot, Mth.lerp(back, -0.28f, 0.12f));
				HipBend.pitch(m, w, Mth.lerp(back, 0.26f, 0.12f));
				brace(m, w, 0.4f);
			}
			case IronManAbilityFx.HB2_CAGE -> {
				// an underarm swing that opens at the target
				float k = smooth((t - 2f) / 4f);
				set(m.leftArm, w, Mth.lerp(k, 0.8f, aimX), Mth.lerp(k, 0f, aimY + 0.1f), Mth.lerp(k, -0.3f, 0f));
				m.body.yRot = Mth.lerp(w, m.body.yRot, Mth.lerp(k, -0.3f, 0.25f));
				HipBend.pitch(m, w, 0.12f * k);
				brace(m, w, 0.25f);
			}
			case IronManAbilityFx.HB2_DROP -> {
				// one hand up to Veronica, then brought down on the spot
				float up = smooth(t / 5f), down = smooth((t - 19f) / 4f);
				set(m.rightArm, w, Mth.lerp(down, Mth.lerp(up, 0f, -2.95f), aimX + 0.3f), -0.05f, 0.05f);
				HipBend.pitch(m, w, Mth.lerp(down, -0.1f * up, 0.22f));
				m.head.xRot = Mth.lerp(w, m.head.xRot, Mth.lerp(down, Mth.lerp(up, m.head.xRot, -0.25f), m.head.xRot));
			}
			default -> {
			}
		}
	}

	/** The Piledriver's fist: 0 = cocked, 1 = in them. It is down exactly on the blow's tick and up again half way to the next. */
	static float hammer(float t) {
		int first = EraThreeHulkbuster.PILE_FIRST, every = EraThreeHulkbuster.PILE_EVERY;
		if (t < first) {
			return smooth((t - first + 2f) / 2f);
		}
		float since = (t - first) % every;
		if (t >= first + (EraThreeHulkbuster.PILE_BLOWS - 1) * every) {
			return 1f;
		}
		return since < 0.5f ? 1f : since < every / 2f ? 1f - smooth((since - 0.5f) / (every / 2f - 0.5f)) : smooth((since - every / 2f) / (every / 2f));
	}

	private static float kick(float since) {
		return since < 0f || since > 4f ? 0f : (1f - since / 4f) * 0.35f;
	}

	/** One foot ahead, one behind. */
	private static void brace(HumanoidModel<?> m, float w, float reach) {
		set(m.leftLeg, w, -reach, 0f, -0.08f);
		set(m.rightLeg, w, reach * 0.8f, 0f, 0.08f);
	}

	static float smooth(float k) {
		k = Mth.clamp(k, 0f, 1f);
		return k * k * (3f - 2f * k);
	}

	private static void set(ModelPart part, float w, float x, float y, float z) {
		part.xRot = Mth.lerp(w, part.xRot, x);
		part.yRot = Mth.lerp(w, part.yRot, y);
		part.zRot = Mth.lerp(w, part.zRot, z);
	}

	/**
	 * Nobody ever sees the wearer through a suit that is coming apart: with a part wrecked (its plates have holes) or changing, only the
	 * head is still drawn, for an open faceplate, and not even that while the helmet itself is mended.
	 */
	public static void hideWearer(net.minecraft.world.entity.player.Player p, net.minecraft.client.model.PlayerModel<?> m) {
		if (!com.projecthero.mod.ironman.hulkbuster2.HulkbusterPlates.wearing(p)) {
			return;
		}
		var swap = com.projecthero.mod.ironman.hulkbuster2.HulkbusterPlates.swap(p);
		if (!swap.active() && com.projecthero.mod.ironman.hulkbuster2.HulkbusterPlates.of(p).broken() == 0) {
			return;
		}
		boolean head = m.head.visible, hat = m.hat.visible, keep = swap.part() != com.projecthero.mod.ironman.hulkbuster2.HulkbusterPlates.HEAD;
		m.setAllVisible(false);
		m.head.visible = head && keep;
		m.hat.visible = hat && keep;
	}

	/** The wearer's own legs are drawn this wide inside the V2. */
	private static final float SLIM = 0.9f;

	/**
	 * A player's legs overlap in the middle by a hair more than the suit's own: at twice the size that showed as trousers on the inside of
	 * the plates when the legs swing apart. The model is shared by all players, so they go back to full width for anybody else.
	 */
	public static void slimLegs(net.minecraft.world.entity.player.Player p, net.minecraft.client.model.PlayerModel<?> m) {
		boolean in = com.projecthero.mod.ironman.hulkbuster2.HulkbusterPlates.wearing(p);
		for (net.minecraft.client.model.geom.ModelPart leg : new net.minecraft.client.model.geom.ModelPart[] { m.rightLeg, m.leftLeg }) {
			if (in && leg.xScale == 1f) {
				leg.xScale = SLIM;
			} else if (!in && leg.xScale == SLIM) {
				leg.xScale = 1f;
			}
		}
	}
}
