package com.projecthero.mod.client.sentry;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import org.joml.Vector3f;
import com.projecthero.mod.client.FlightPoseHelper;
import com.projecthero.mod.client.flight.HeroLandingClient;
import com.projecthero.mod.flight.FlightBoost;
import com.projecthero.mod.sentry.Sentry;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "upgrade the sentrys flight animations"): how the Sentry holds himself in the air, on top of the shared flight
 * ({@link FlightPoseHelper}: the lean, the bank, the bob). No speed is changed here.
 * <ul>
 *   <li><b>Take-off</b>: he drops into a crouch in a golden flash, then shoots up with a fist raised (the model waits on the ground
 *   for three ticks and catches its body up; {@link #lift}).</li>
 *   <li><b>Hover</b>: arms loose, one knee a little bent, a slow sway. <b>Cruise</b>: chest out, arms swept back. <b>Sprint</b>: one fist
 *   ahead, the other arm trailing. <b>Boost</b>: both fists.</li>
 *   <li><b>Hard turns</b>: a deeper bank, now and then a full roll. <b>Braking</b>: he rears upright, arms out, feet first.</li>
 *   <li><b>The Void</b> (merged and the takeover): never leans into it. Upright, arms a little out, feet together and hanging, the head slowly
 *   tilting, black smoke left behind.</li>
 * </ul>
 * Every value is eased a tick at a time and interpolated; nothing is switched. Client-only, keyed by UUID, trimmed to the players present.
 */
public final class SentryFlightPose extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	private static final int TRAIL = 16;
	private static final int ROLL_TICKS = 18;

	/** One eased value: last tick's and this tick's. */
	private static final class Ease {
		float a, b;

		void to(float target, float rate) {
			a = b;
			b += (target - b) * rate;
			if (Math.abs(target - b) < 0.001f) {
				b = target;
			}
		}

		float at(float partial) {
			return Mth.lerp(partial, a, b);
		}
	}

	private static final class Track {
		final Ease air = new Ease(), go = new Ease(), fast = new Ease(), boost = new Ease(), brake = new Ease(), dark = new Ease(), turn = new Ease(), limp = new Ease(), kneel = new Ease();
		double x, y, z, speed;
		float yaw;
		boolean known, on;
		/** Ticks since he last stood on something (a double-tap always starts from a jump), and how high that was. */
		int offGround = 99;
		double groundY;
		int launch = -1;
		double launchY;
		int roll = -1, rollDir = 1, rollWait;
		final Vec3[] trail = new Vec3[TRAIL];
		int age;
	}

	private static final Map<UUID, Track> TRACKS = new HashMap<>();

	public SentryFlightPose(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	static void clear() {
		TRACKS.clear();
	}

	/** Once a client tick, after the shared flight's own. */
	static void tick(Minecraft mc) {
		ClientLevel level = mc.level;
		if (level == null) {
			TRACKS.clear();
			return;
		}
		if (mc.isPaused()) {
			return;
		}
		TRACKS.keySet().removeIf(id -> level.getPlayerByUUID(id) == null);
		for (Player p : level.players()) {
			boolean on = Sentry.selfFlying(p) || Sentry.inTakeover(p);
			Track t = TRACKS.get(p.getUUID());
			if (t == null) {
				if (!Sentry.hasPower(p)) {
					continue;
				}
				t = new Track();
				TRACKS.put(p.getUUID(), t);
			}
			tick(p, t, on);
		}
	}

	private static void tick(Player p, Track t, boolean on) {
		double dx = t.known ? p.getX() - t.x : 0, dy = t.known ? p.getY() - t.y : 0, dz = t.known ? p.getZ() - t.z : 0;
		double speed = Math.sqrt(dx * dx + dy * dy + dz * dz);
		if (speed > 12) {
			speed = 0; // a teleport
		}
		boolean dark = Sentry.voidForm(p) || Sentry.inTakeover(p);
		FlightPoseHelper.Tier tier = FlightPoseHelper.tier(p);
		boolean fast = on && tier == FlightPoseHelper.Tier.FAST && speed > 0.2;
		if (p.onGround()) {
			t.offGround = 0;
			t.groundY = p.getY();
		} else {
			t.offGround++;
		}
		if (on && !t.on && t.known && !dark && t.offGround < 16) {
			t.launch = 0;
			t.launchY = t.y;
		} else if (t.launch >= 0 && (++t.launch > 26 || !on)) {
			t.launch = -1;
		}
		t.air.to(on ? 1f : 0f, on ? 0.3f : 0.25f);
		t.go.to(on ? (float) Mth.clamp(speed / 0.45, 0, 1) : 0f, 0.16f);
		t.fast.to(fast ? 1f : 0f, 0.2f);
		t.boost.to(fast && FlightBoost.on(p) ? 1f : 0f, 0.22f);
		t.dark.to(dark ? 1f : 0f, 0.12f);
		com.projecthero.mod.sentry.data.SentryState st = Sentry.peek(p);
		boolean spent = st != null && st.kneelUntil > p.level().getGameTime(); // the Void was just thrown out of him
		t.limp.to(spent ? 1f : 0f, 0.25f);
		t.kneel.to(spent && p.onGround() ? 1f : 0f, spent ? 0.5f : 0.25f);
		// braking: the speed he had, against the speed he has
		double before = t.speed;
		t.speed += (speed - t.speed) * (speed > t.speed ? 0.35 : 0.14);
		boolean braking = on && before > 0.35 && speed < before * 0.62 && (tier == FlightPoseHelper.Tier.HOVER || tier == FlightPoseHelper.Tier.BACK || speed < 0.25);
		t.brake.to(braking ? 1f : 0f, braking ? 0.34f : 0.13f);
		// turning
		float yaw = p.getYHeadRot();
		float rate = t.known ? Mth.wrapDegrees(yaw - t.yaw) : 0f;
		t.turn.to(on ? Mth.clamp(rate, -20f, 20f) * (float) Mth.clamp(speed / 0.6, 0, 1) : 0f, 0.22f);
		if (t.rollWait > 0) {
			t.rollWait--;
		}
		if (t.roll >= 0) {
			if (++t.roll >= ROLL_TICKS) {
				t.roll = -1;
			}
		} else if (fast && !dark && t.rollWait == 0 && Math.abs(t.turn.b) > 7.5f) {
			t.roll = 0;
			t.rollDir = t.turn.b > 0 ? 1 : -1;
			t.rollWait = 90;
		}
		for (int i = TRAIL - 1; i > 0; i--) {
			t.trail[i] = t.trail[i - 1];
		}
		t.trail[0] = on ? p.position() : null;
		t.x = p.getX();
		t.y = p.getY();
		t.z = p.getZ();
		t.yaw = yaw;
		t.known = true;
		t.on = on;
		t.age++;
	}

	private static Track track(Player p) {
		return TRACKS.get(p.getUUID());
	}

	private static float smooth(float a, float b, float x) {
		return SentrySuitUp.smooth(a, b, x);
	}

	private static float launchAge(Track t, float partial) {
		return t.launch < 0 ? -1f : t.launch + partial;
	}

	/** Thrown clear of the Void: limp in the air, and down on both knees (his shins behind him, {@link #lift} lower) once he is on the ground. */
	static boolean kneel(Player p, HumanoidModel<?> m, float age, float partial) {
		Track t = track(p);
		float w = t == null ? 0f : t.limp.at(partial), k = t == null ? 0f : t.kneel.at(partial);
		if (w <= 0f && k <= 0f) {
			return false;
		}
		float breath = 0.05f * Mth.sin(age * 0.22f);
		set(m.head, w, 0.75f + breath, 0f, 0f);
		set(m.rightArm, w, Mth.lerp(k, 0.15f, -0.32f) + breath, 0f, 0.14f);
		set(m.leftArm, w, Mth.lerp(k, 0.15f, -0.24f) + breath, 0f, -0.14f);
		set(m.rightLeg, Math.max(w, k), Mth.lerp(k, 0.12f, 1.36f), 0.06f * k, 0.03f);
		set(m.leftLeg, Math.max(w, k), Mth.lerp(k, -0.05f, 1.36f), -0.06f * k, -0.03f);
		m.hat.copyFrom(m.head);
		return true;
	}

	private static float crouch(float age) {
		return age < 0f ? 0f : smooth(0f, 1.5f, age) * (1f - smooth(3f, 5f, age));
	}

	/** Blocks the model sits off its real spot: held on the ground through the crouch of a take-off, then up after itself. */
	public static float lift(Player p, float partial) {
		Track t = track(p);
		if (t == null) {
			return 0f;
		}
		float age = launchAge(t, partial);
		if (age < 0f) {
			return -0.44f * t.kneel.at(partial);
		}
		double y = Mth.lerp(partial, p.yo, p.getY());
		float back = (float) Mth.clamp(t.launchY - y, -3.5, 0.0) * (1f - smooth(3f, 8f, age));
		return back - 0.2f * crouch(age);
	}

	/** Extra roll (degrees, + = right side down): a deeper bank in hard turns, and the roll itself. */
	public static float roll(Player p, float partial) {
		Track t = track(p);
		if (t == null || t.air.b <= 0f && t.air.a <= 0f) {
			return 0f;
		}
		float light = 1f - t.dark.at(partial);
		float bank = Mth.clamp(t.turn.at(partial) * 1.6f, -28f, 28f) * light * t.air.at(partial);
		if (t.roll >= 0) {
			float k = Math.min(1f, (t.roll + partial) / ROLL_TICKS);
			bank += t.rollDir * 360f * k * k * (3f - 2f * k);
		}
		return bank;
	}

	/** The shared lean, his way: not quite flat on one fist, flat on two, reared back to brake; the Void hardly leans at all. */
	public static float adjustLean(Player p, float lean, float partial) {
		Track t = track(p);
		if (t == null) {
			return lean;
		}
		float air = t.air.at(partial);
		if (air <= 0.001f) {
			return lean;
		}
		float fast = t.fast.at(partial), boost = t.boost.at(partial), brake = t.brake.at(partial), dark = t.dark.at(partial);
		float hero = lean - 13f * fast * (1f - boost);
		hero = Mth.lerp(brake, hero, -22f);
		float age = launchAge(t, partial);
		if (age >= 0f) {
			hero = Mth.lerp(1f - smooth(14f, 24f, age), hero, 26f * crouch(age));
		}
		float gone = Mth.clamp(lean * 0.13f, -5f, 12f) - 5f * brake;
		return Mth.lerp(air, lean, Mth.lerp(dark, hero, gone));
	}

	/** How much the wind of his own flight lifts the cape (0..1) while he hangs still. */
	static float drift(Player p, float partial) {
		Track t = track(p);
		if (t == null) {
			return 0f;
		}
		float hover = t.air.at(partial) * (1f - t.go.at(partial));
		return hover * (0.16f + 0.07f * Mth.sin((t.age + partial) * 0.06f)) + 0.35f * t.brake.at(partial) * t.air.at(partial);
	}

	private static void set(ModelPart part, float w, float x, float y, float z) {
		part.xRot = Mth.lerp(w, part.xRot, x);
		part.yRot = Mth.lerp(w, part.yRot, y);
		part.zRot = Mth.lerp(w, part.zRot, z);
	}

	/** The limbs. Called before his moves' own poses, so those win. */
	static void pose(Player p, HumanoidModel<?> m, float partial) {
		Track t = track(p);
		if (t == null) {
			return;
		}
		float w = t.air.at(partial) * HeroLandingClient.flightPoseFactor(p, partial);
		if (w <= 0.001f) {
			return;
		}
		float time = t.age + partial;
		float go = t.go.at(partial), fast = t.fast.at(partial), boost = t.boost.at(partial), brake = t.brake.at(partial), dark = t.dark.at(partial);
		boolean rightMain = p.getMainArm() == HumanoidArm.RIGHT;
		ModelPart fist = rightMain ? m.rightArm : m.leftArm, other = rightMain ? m.leftArm : m.rightArm;
		ModelPart lead = rightMain ? m.rightLeg : m.leftLeg, trail = rightMain ? m.leftLeg : m.rightLeg;
		float side = rightMain ? 1f : -1f; // + z turns a right arm outwards
		float slow = Mth.sin(time * 0.07f), slow2 = Mth.sin(time * 0.053f + 1.3f), wind = 0.025f * Mth.sin(time * 0.9f) * go;
		boolean busyHands = p.swinging;

		// ---- the Sentry
		float light = w * (1f - dark);
		if (light > 0.001f) {
			float bend = FlightPoseHelper.lean(p, partial) * Mth.DEG_TO_RAD;
			float ahead = Math.max(-Mth.PI - 0.1f, -Mth.HALF_PI - bend + 0.04f); // straight along the flight, whatever the lean
			// hover -> cruise
			float fx = Mth.lerp(go, 0.02f + 0.05f * slow, 0.42f), fy = 0f, fz = Mth.lerp(go, 0.15f + 0.03f * slow2, 0.2f);
			float ox = Mth.lerp(go, 0.02f - 0.05f * slow, 0.42f), oz = Mth.lerp(go, 0.17f + 0.03f * slow, 0.2f);
			float lx = Mth.lerp(go, -0.1f + 0.05f * slow2, 0.1f), tx = Mth.lerp(go, 0.24f - 0.04f * slow, 0.16f);
			// sprint: the fist goes out, the other arm lies back along him; boost: both
			fx = Mth.lerp(fast, fx, ahead + wind);
			fz = Mth.lerp(fast, fz, -0.06f);
			ox = Mth.lerp(fast, ox, Mth.lerp(boost, 0.3f - wind, ahead - wind));
			oz = Mth.lerp(fast, oz, Mth.lerp(boost, 0.14f, -0.06f));
			float kick = 0.05f * Mth.sin(time * 0.33f) * go;
			lx = Mth.lerp(fast, lx, 0.05f) + kick;
			tx = Mth.lerp(fast, tx, 0.15f) - kick;
			// braking: arms out, feet first
			fx = Mth.lerp(brake, fx, -0.45f);
			ox = Mth.lerp(brake, ox, -0.45f);
			fz = Mth.lerp(brake, fz, 0.95f);
			oz = Mth.lerp(brake, oz, 0.95f);
			lx = Mth.lerp(brake, lx, -0.55f);
			tx = Mth.lerp(brake, tx, -0.28f);
			float age = launchAge(t, partial);
			if (age >= 0f) {
				float c = crouch(age), up = smooth(3f, 5.5f, age) * (1f - smooth(14f, 24f, age));
				float held = 1f - smooth(14f, 24f, age);
				fx = Mth.lerp(held, fx, Mth.lerp(c, Mth.lerp(up, 0f, -Mth.PI + 0.12f), 0.75f));
				ox = Mth.lerp(held, ox, Mth.lerp(c, 0.12f, 0.75f));
				fz = Mth.lerp(held, fz, Mth.lerp(c, -0.04f, 0.3f));
				oz = Mth.lerp(held, oz, Mth.lerp(c, 0.12f, 0.3f));
				lx = Mth.lerp(held, lx, Mth.lerp(c, -0.1f, -1.05f));
				tx = Mth.lerp(held, tx, Mth.lerp(c, 0.1f, 0.35f));
			}
			float hands = busyHands ? light * 0.25f : light;
			set(fist, hands, fx, fy, fz * side);
			set(other, light, ox, 0f, -oz * side);
			set(lead, light, lx, 0f, 0.015f * side);
			set(trail, light, tx, 0f, -0.015f * side);
		}

		// ---- the Void: upright and still, hanging from nothing
		float gone = w * dark;
		if (gone > 0.001f) {
			boolean puppet = Sentry.inTakeover(p);
			float out = (puppet ? 0.42f : 0.34f) + 0.035f * slow + 0.25f * brake;
			float back = 0.16f + 0.2f * go;
			float hands = busyHands ? gone * 0.25f : gone;
			set(fist, hands, back + 0.05f * slow2, 0f, out * side);
			set(other, gone, back - 0.05f * slow2, 0f, -(out + 0.03f * slow2) * side);
			set(lead, gone, 0.05f + 0.18f * go + 0.03f * slow, 0f, 0.01f * side);
			set(trail, gone, 0.1f + 0.2f * go - 0.03f * slow, 0f, -0.01f * side);
			m.head.zRot = Mth.lerp(gone, m.head.zRot, 0.13f * Mth.sin(time * 0.041f));
			m.head.xRot += 0.08f * gone;
			m.hat.copyFrom(m.head);
		}
	}

	// ---------------------------------------------------------------- the flash of a take-off, the Void's smoke

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
			float partial, float ageInTicks, float netHeadYaw, float headPitch) {
		Track t = track(player);
		if (t == null || player.isInvisible() || pose.last().pose().getScale(new org.joml.Vector3f()).x > 2f) {
			return;
		}
		Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
		Vec3 here = player.getPosition(partial);
		if (here.distanceToSqr(cam) > 80 * 80) {
			return;
		}
		float age = launchAge(t, partial);
		if (age >= 0f && age < 16f) {
			SentrySuitUp.aim();
			VertexConsumer vc = buffers.getBuffer(SentryFxRenderType.LIGHT);
			float flash = smooth(1f, 3.5f, age) * (1f - smooth(4f, 13f, age)), grow = smooth(2.5f, 14f, age);
			float x = (float) (here.x - cam.x), y = (float) (t.groundY - cam.y), z = (float) (here.z - cam.z);
			SentrySuitUp.sprite(vc, x, y + 0.5f, z, 1.1f + 1.4f * grow, 0xFFA62A, 0.6f * flash);
			SentrySuitUp.sprite(vc, x, y + 0.3f, z, 0.5f + 0.7f * grow, 0xFFF4D0, 0.7f * flash);
			SentrySuitUp.ring(vc, x, y, z, 0.3f + 2.9f * grow, 0.3f, 0xFFD070, 0.8f * flash);
			// the streak he leaves going up
			float top = (float) (here.y - cam.y) + 0.4f + lift(player, partial);
			if (age > 3f && top > y + 0.2f) {
				org.joml.Vector3f a = new org.joml.Vector3f(x, y, z), b = new org.joml.Vector3f(x, top, z);
				SentrySuitUp.strip(vc, a, b, 0.1f, 0.45f, 0xFFB43A, 0f, 0.55f * (1f - smooth(5f, 15f, age)));
			}
		}
		float dark = t.dark.at(partial) * t.air.at(partial);
		if (dark > 0.02f && Sentry.inTakeover(player)) {
			// the takeover brings the night with it: a dim edge of violet, so its shape can be seen against the sky
			SentrySuitUp.shine(pose, getParentModel(), buffers.getBuffer(SentryFxRenderType.LIGHT), 0x8A40E0, 0.75f * dark * (0.9f + 0.1f * Mth.sin((t.age + partial) * 0.09f)));
		}
		if (dark > 0.02f && !player.isSpectator()) {
			smoke(buffers.getBuffer(SentryFxRenderType.DARK), player, t, cam, here, partial, dark);
		}
	}

	/** Black smoke hanging where the Void has been, and seeping down from its feet. */
	private static void smoke(VertexConsumer vc, Player player, Track t, Vec3 cam, Vec3 here, float partial, float dark) {
		SentrySuitUp.aim();
		boolean near = here.distanceToSqr(cam) < 32 * 32;
		float time = t.age + partial;
		// strands of smoke along the way he came, winding round each other (strips, not puffs: at speed puffs come apart into beads)
		int strands = near ? 4 : 2, cuts = near ? 3 : 1;
		Vector3f from = new Vector3f(), to = new Vector3f();
		for (int s = 0; s < strands; s++) {
			float alphaFrom = -1f, wideFrom = 0f;
			for (int i = 0; i < (TRAIL - 1) * cuts; i++) {
				int seg = 1 + i / cuts;
				Vec3 at = t.trail[seg], ahead = t.trail[seg - 1];
				if (at == null || ahead == null) {
					break;
				}
				float in = (i % cuts) / (float) cuts;
				Vec3 q = ahead.lerp(at, in);
				float k = Mth.clamp((seg - 1 + in + partial) / (TRAIL - 1f), 0f, 1f);
				float n = (t.age - (seg - 1) - in) * 0.55f + s * Mth.TWO_PI / strands;
				float r = 0.16f + 0.3f * k;
				to.set((float) (q.x - cam.x) + r * Mth.sin(n * 0.83f + s), (float) (q.y - cam.y) + 0.8f + (0.32f + 0.2f * k) * Mth.sin(n) - 0.25f * k,
						(float) (q.z - cam.z) + r * Mth.cos(n * 0.83f + s));
				// none where he still is, and none ahead of him (he is drawn up to a tick behind the newest point)
				float gap = seg - 1 + in < 1f - partial ? 0f : (float) Mth.clamp((q.distanceTo(here) - 0.35) / 1.1, 0.0, 1.0);
				float alpha = 0.5f * dark * gap * (1f - k) * (1f - 0.35f * k), wide = 0.13f + 0.42f * k;
				if (alphaFrom >= 0f) {
					SentrySuitUp.strip(vc, from, to, wideFrom, wide, 0x08040A, alphaFrom, alpha);
				}
				from.set(to);
				alphaFrom = alpha;
				wideFrom = wide;
			}
		}
		int drips = near ? 12 : 4;
		for (int i = 0; i < drips; i++) {
			float h = (i * 0.618034f) % 1f;
			float life = ((time * (0.016f + 0.01f * h) + h) % 1f);
			float a = i * 2.4f + time * 0.02f;
			float r = 0.1f + 0.2f * h + 0.15f * life;
			SentrySuitUp.sprite(vc, (float) (here.x - cam.x) + Mth.cos(a) * r, (float) (here.y - cam.y) + 0.35f - 1.15f * life, (float) (here.z - cam.z) + Mth.sin(a) * r,
					0.13f + 0.17f * life, 0x08040A, 0.55f * dark * Mth.sin(life * Mth.PI));
		}
	}
}
