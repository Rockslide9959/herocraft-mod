package com.projecthero.mod.client.omnitrix;

import java.util.ArrayDeque;
import java.util.Map;
import java.util.WeakHashMap;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.omnitrix.Omnitrix;
import com.projecthero.mod.omnitrix.OmnitrixConfig;
import com.projecthero.mod.omnitrix.data.OmnitrixState;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/**
 * v0.17.1: the Omnitrix on the left wrist -- the classic watch built in voxels by {@link OmnitrixModel} (the faceted cuff, the
 * raised bezel and core, the white prongs, the button), drawn in the left arm's space in both third and first person.
 *
 * <p>v0.17.1 (user: "lift up the wrist and still see the regular dial face first and then after like 0.3 seconds the omnitrix
 * transitions to the alien selection screen ... like how it is in the show"; the show's frames are the reference): V raises the
 * wrist showing the normal hourglass face, the right hand presses the side button, then the core pops up (its dark side with
 * the lit lime slots showing) and the face morphs (16 drawn frames from
 * {@code scratchpad/gen_omnitrix_face_morph.js}): the X dividers swing to near-parallel and meet as a diamond outline, a small
 * green diamond appears in it and grows and brightens, the rim and the four lights bloom; then the selected alien's dial icon
 * (the user's dial art) fades in on the lit diamond -- the beats are {@link OmnitrixHands}'. R again reverses it quickly (the diamond shrinks back into the X, the core
 * sinks, the arm comes down). The scroll wheel spins the dial ring a full turn ({@link #SPIN_TICKS}, a critically damped spring
 * so rapid scrolls just add turns and never jitter) while the icon stays upright and swaps in place halfway through each turn
 * with a quick crossfade and a green flash. All of it runs client-side off the synced state, so every viewer sees the same.
 * The face goes red while the watch recharges, when V is refused, flashing in a transformation's last 15 s, and on each beep of
 * the power-down.
 */
public final class OmnitrixWatch {
	public static final ResourceLocation TEX = ProjectHeroMod.id("textures/entity/omnitrix/watch.png");
	public static final ResourceLocation TEX_RED = ProjectHeroMod.id("textures/entity/omnitrix/watch_red.png");
	public static final ResourceLocation MORPH = ProjectHeroMod.id("textures/entity/omnitrix/face_morph.png");
	public static final ResourceLocation MORPH_RED = ProjectHeroMod.id("textures/entity/omnitrix/face_morph_red.png");
	/** v0.17.2: the Recalibrated Omnitrix's sheets (same layout: green band, black stripes, grey bezel, green-and-black face). */
	public static final ResourceLocation TEX_RECAL = ProjectHeroMod.id("textures/entity/omnitrix/watch_recal.png");
	public static final ResourceLocation TEX_RECAL_RED = ProjectHeroMod.id("textures/entity/omnitrix/watch_recal_red.png");
	public static final ResourceLocation MORPH_RECAL = ProjectHeroMod.id("textures/entity/omnitrix/face_morph_recal.png");
	public static final ResourceLocation MORPH_RECAL_RED = ProjectHeroMod.id("textures/entity/omnitrix/face_morph_recal_red.png");
	/** v0.17.2: the prototype's face recoloured blue (recalibrating; scratchpad/recalchip/gen_recal_chip_textures.js). */
	public static final ResourceLocation MORPH_BLUE = OmnitrixRecalClient.MORPH_BLUE;
	public static final ResourceLocation CIRCUIT = ProjectHeroMod.id("textures/entity/omnitrix/circuit.png");
	public static final ResourceLocation CIRCUIT_RED = ProjectHeroMod.id("textures/entity/omnitrix/circuit_red.png");
	/** v0.17.5 round 3: the Master Control flash's face -- the disc (u 0..0.5) and the hourglass (u 0.5..1), white masks tinted per vertex. */
	public static final ResourceLocation MASTER_FLASH_FACE = ProjectHeroMod.id("textures/entity/omnitrix/master_flash_face.png");
	/** How far the whole dial (bezel, lights, core) rises on its circuit riser, px. */
	public static final float LIFT = 1.3f;
	/** First person: the selection screen's roll so the icon stands upright for the eye on the slanted wrist (degrees). */
	static final float FP_ROLL = 0f; // v0.17.1 (user: "dont make it diagonal to the omnitrix"): the icon stays square with the watch

	/** One dial turn (ticks to settle). */
	public static final float SPIN_TICKS = 7f;
	private static final int MORPH_FRAMES = 16;

	private OmnitrixWatch() {
	}

	/** The dial icon (64x64, linear-filtered) of {@code alienId}; {@code red} the red-diamond variant. */
	public static ResourceLocation icon(String alienId, boolean red) {
		return ProjectHeroMod.id("textures/gui/omnitrix/dial_" + alienId + (red ? "_red" : "") + ".png");
	}

	// ================================================================ the per-player animation memory (client)

	/** The dial spin each watch is showing (the up / down sequence itself is {@link OmnitrixHands}). */
	private static final class Dial {
		// the spin: a critically damped spring from angle toward target (degrees)
		float angle, target, vel;
		/** The right hand's grip: a slower spring trailing the ring, so the hand turns with it and then re-grips. */
		float grip, gripVel;
		float clock = Float.NaN;
		long lastTurn = Long.MIN_VALUE;
		String shown = "", prev = "";
		float swapAt = -99f;
		final ArrayDeque<float[]> swapAngles = new ArrayDeque<>();
		final ArrayDeque<String> swapIds = new ArrayDeque<>();
	}

	private static final Map<Player, Dial> DIALS = new WeakHashMap<>();

	private static float smooth(float x) {
		return OmnitrixHands.smooth(x);
	}

	private static Dial dial(Player p, OmnitrixState s) {
		return DIALS.computeIfAbsent(p, k -> new Dial());
	}

	private static float armL(Player p) {
		return p instanceof net.minecraft.client.player.AbstractClientPlayer cp
				&& cp.getSkin().model() == net.minecraft.client.resources.PlayerSkin.Model.SLIM ? 2f : 3f;
	}

	/** {raise, lift, morph, icon} now. */
	private static float[] phase(Player p, OmnitrixState s, float partial) {
		OmnitrixHands.Rig r = OmnitrixHands.rig(p, s, partial, armL(p));
		return new float[] { r.raise, r.lift, r.morph, r.icon };
	}

	/** The whole two-hand rig now ({@link OmnitrixHands}). */
	public static OmnitrixHands.Rig rig(Player p, float partial) {
		return OmnitrixHands.rig(p, Omnitrix.state(p), partial, armL(p));
	}

	/**
	 * The right hand's twist on the dial now (degrees, the ring's sense): it turns with each quarter turn of the ring, then
	 * eases back to re-grip -- either way round, chaining on quick scrolls.
	 */
	public static float handTwist(Player p) {
		Dial d = DIALS.get(p);
		return d == null ? 0f : Mth.clamp((d.angle - d.grip) * 0.3f, -22f, 22f);
	}

	/** 0 (down) .. 1 (up) -- the wrist's raise, eased (the pose and the first-person arm follow it). */
	public static float raise(Player p, float partial) {
		return phase(p, Omnitrix.state(p), partial)[0];
	}

	/** Advances the spin to now and returns {angle, swapFade (0..1 since the last icon swap)}; the shown icon in d.shown. */
	private static float[] spin(Player p, OmnitrixState s, float partial) {
		Dial d = dial(p, s);
		float clock = p.level().getGameTime() + partial;
		if (Float.isNaN(d.clock) || clock < d.clock - 40f) {
			d.clock = clock;
			d.grip = d.angle;
			d.gripVel = 0f;
			d.shown = s.selected;
			d.lastTurn = s.animId == Omnitrix.ANIM_TURN ? s.animStart : Long.MIN_VALUE;
		}
		if (s.animId == Omnitrix.ANIM_TURN && s.animStart != d.lastTurn) {
			d.lastTurn = s.animStart;
			// v0.17.1 (user: "only make the dial turn quarter of a full rotation and ... the other direction based on which way the
			// player scrolls"): a quarter turn per step, its sense from where the new alien sits on the dial relative to the last
			// one queued (next = forward, previous = back); the icon swaps halfway through it
			String from = d.swapIds.isEmpty() ? d.shown : d.swapIds.peekLast();
			int dir = dialStep(from, s.selected);
			float start = d.target;
			d.target += 90f * dir;
			d.swapAngles.add(new float[] { (start + d.target) * 0.5f, dir });
			d.swapIds.add(s.selected);
		}
		if (d.swapIds.isEmpty() && !d.shown.equals(s.selected) && s.animId != Omnitrix.ANIM_TURN) {
			// picked another way (the dial screen): swap in place
			d.prev = d.shown;
			d.shown = s.selected;
			d.swapAt = clock;
		}
		float dt = Mth.clamp(clock - d.clock, 0f, 3f);
		d.clock = clock;
		// a critically damped spring: smooth from rest, settles in ~SPIN_TICKS, retargets without a jolt
		float w = 5.2f / SPIN_TICKS;
		for (float left = dt; left > 1e-4f;) {
			float h = Math.min(0.2f, left);
			float acc = w * w * (d.target - d.angle) - 2f * w * d.vel;
			d.vel += acc * h;
			d.angle += d.vel * h;
			// the hand's grip trails the ring on a slower spring: the hand turns with the ring, then eases back and re-grips
			float w2 = w * 0.42f;
			float acc2 = w2 * w2 * (d.angle - d.grip) - 2f * w2 * d.gripVel;
			d.gripVel += acc2 * h;
			d.grip += d.gripVel * h;
			left -= h;
		}
		if (Math.abs(d.angle - d.grip) < 0.3f && Math.abs(d.gripVel) < 0.5f && d.vel == 0f) {
			d.grip = d.angle;
			d.gripVel = 0f;
		}
		if (Math.abs(d.target - d.angle) < 0.5f && Math.abs(d.vel) < 1f) {
			d.angle = d.target;
			d.vel = 0f;
		}
		while (!d.swapAngles.isEmpty() && (d.swapAngles.peek()[1] >= 0f ? d.angle >= d.swapAngles.peek()[0] : d.angle <= d.swapAngles.peek()[0])) {
			d.swapAngles.poll();
			d.prev = d.shown;
			d.shown = d.swapIds.poll();
			d.swapAt = clock;
		}
		// keep the numbers small (either way round)
		if (Math.abs(d.angle) >= 3600f && Math.abs(d.target) >= 3600f && Math.signum(d.angle) == Math.signum(d.target)) {
			float k = Math.signum(d.angle) * 3600f;
			d.angle -= k;
			d.target -= k;
			d.grip -= k;
			for (float[] a : d.swapAngles) {
				a[0] -= k;
			}
		}
		return new float[] { d.angle % 360f, Mth.clamp((clock - d.swapAt) / 2f, 0f, 1f) };
	}

	/** +1 if {@code to} is the next alien after {@code from} on the dial (wrapping), -1 if the previous one. */
	private static int dialStep(String from, String to) {
		var fromAlien = com.projecthero.mod.omnitrix.alien.Aliens.byId(from); // v0.17.2: the dial that alien is on
		java.util.List<com.projecthero.mod.omnitrix.alien.Aliens.Alien> pool = com.projecthero.mod.omnitrix.alien.Aliens.dial(fromAlien != null && fromAlien.recalibrated());
		var toAlien = com.projecthero.mod.omnitrix.alien.Aliens.byId(to);
		if (fromAlien != null && toAlien != null && fromAlien.recalibrated() != toAlien.recalibrated()) {
			// v0.18.3: across the Recalibrated Omnitrix's Master Control dial (its own aliens, then the prototype's)
			pool = new java.util.ArrayList<>(com.projecthero.mod.omnitrix.alien.Aliens.dial(true));
			pool.addAll(com.projecthero.mod.omnitrix.alien.Aliens.dial(false));
		}
		int n = pool.size(), a = -1, b = -1;
		for (int k = 0; k < n; k++) {
			if (pool.get(k).id().equals(from)) {
				a = k;
			}
			if (pool.get(k).id().equals(to)) {
				b = k;
			}
		}
		if (a < 0 || b < 0 || n < 2) {
			return 1;
		}
		return Math.floorMod(b - a, n) == n - 1 ? -1 : 1;
	}

	private static float since(Player p, OmnitrixState s, float partial, int anim) {
		return s.animId == anim ? p.level().getGameTime() + partial - s.animStart : 9999f;
	}

	/** Whether the face shows red now. */
	public static boolean red(Player p, float partial) {
		OmnitrixState s = Omnitrix.state(p);
		long now = p.level().getGameTime();
		if (since(p, s, partial, Omnitrix.ANIM_DENIED) < 30f || since(p, s, partial, Omnitrix.ANIM_TIMEOUT) < 30f) {
			return true;
		}
		// v0.17.5 (user: remove every self-destruct indicator but one bar above the ability UI): the face no longer pulses red during
		// the countdown
		if (s.transformed()) {
			// the power-down: red exactly on each beep (the warning flashing stops)
			if (Omnitrix.poweringDown(s)) {
				return Omnitrix.beepBlink(s, now, partial) > 0f;
			}
			long left = s.endsAt - now;
			return left <= OmnitrixConfig.WARN_TICKS && (now / 5) % 2 == 0;
		}
		return now < s.rechargeUntil;
	}

	/**
	 * Draws the watch in the LEFT arm's space (call after {@code arm.translateAndRotate}, or inside a first-person
	 * {@code renderHand}). {@code slim}: the 3-pixel arm.
	 */
	public static void render(PoseStack pose, MultiBufferSource buffers, int light, Player p, float partial, boolean slim, boolean firstPerson) {
		OmnitrixState s = Omnitrix.state(p);
		float L = slim ? 2f : 3f;
		// v0.17.2 (user: "the omnitrix then flashes green and black before slowly reforming into the recalibrated omnitrix"): while the
		// Recalibration Chip's reform flashes, it draws the watch itself
		if (OmnitrixRecalClient.renderReform(pose, buffers, light, p, s, partial, L)) {
			return;
		}
		OmnitrixHands.Rig chipRig = OmnitrixWatch.rig(p, partial);
		float[] ph = phase(p, s, partial);
		float morph = ph[2], iconIn = ph[3];
		boolean red = red(p, partial);
		// v0.17.1 (user: "while the omnitrix is timed out ... the watch face should stay on the red regular badge"): raised during
		// the recharge, the face never morphs into the alien screen -- the plain red hourglass, no silhouette
		boolean timedOut = !s.transformed() && p.level().getGameTime() < s.rechargeUntil;
		if (timedOut) {
			morph = 0f;
			iconIn = 0f;
		}
		// v0.17.2: the end of the Recalibration Chip's reform shows the new watch before the server's flag lands
		boolean recal = Omnitrix.recalibrated(p) || OmnitrixRecalClient.reformed(p, s, partial);
		ResourceLocation tex = recal ? (red ? TEX_RECAL_RED : TEX_RECAL) : red ? TEX_RED : TEX;
		ResourceLocation morphTex = recal ? (red ? MORPH_RECAL_RED : MORPH_RECAL) : red ? MORPH_RED : MORPH;
		// v0.17.2 (user: "the player then looks at the omnitrix watch face as it turns blue"): blue while it recalibrates
		float blue = recal ? 0f : OmnitrixRecalClient.blue(p, s, partial);
		if (blue > 0f) {
			red = false;
			tex = TEX;
			morphTex = MORPH_BLUE;
			morph = 0f;
			iconIn = 0f;
		}
		// the core: pops up for the selection screen, slammed down by the slap
		float slap = OmnitrixHands.slapClock(p, s, partial);
		float lift = LIFT * ph[1] * (recal ? OmnitrixModel.RECAL_LIFT_SCALE : 1f); // v0.17.2: the recalibrated dial pops up a little less
		lift = OmnitrixHands.slapLift(lift, slap); // slammed in as the right palm lands
		// v0.17.3 (user: "after the player slams down the omnitrix keep the watch dial down, for some reason it pops back up"): through a
		// show sequence the watch is still "raised" until the body changes, so the quick slap's hold ran out -- hold it down to the end
		if (com.projecthero.mod.omnitrix.OmnitrixLongTransform.playing(p) && slap >= OmnitrixHands.SLAP_HIT - 0.6f) {
			lift = -0.12f;
		}
		float[] sp = s.transformed() ? new float[] { 0f, 1f } : spin(p, s, partial);
		// v0.17.2 (user: the auto-transform): held R spins the dial up by itself, faster and faster
		float auto = com.projecthero.mod.omnitrix.OmnitrixAuto.holdProgress(s, p.level().getGameTime(), partial);
		float twist = sp[0] + (auto > 0f ? auto * auto * 720f : 0f);
		// v0.17.5 round 2: the Master Control code's opening flash -- every piece flat white / black, alternating, swapping ~7 times a
		// second for two seconds (going off it starts on the other phase); the face shows the hourglass against its disc, alternating
		float mcFlash = Omnitrix.masterFlashAge(s, p.level().getGameTime(), partial);
		if (mcFlash >= 0f) {
			renderMasterFlash(pose, buffers, light, p, s, mcFlash, L, lift, twist, recal);
			return;
		}
		OmnitrixModel.draw(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(tex)), light, L, lift, twist, false, false, 0f, recal);
		// the circuit riser the whole dial stands on while it is up
		if (lift > 0.02f && !recal) {
			OmnitrixModel.riser(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(red ? CIRCUIT_RED : CIRCUIT)), L, lift);
		} else if (lift > 0.02f) {
			// v0.17.2 (user): the recalibrated dial's stem carries the same circuit traces as the prototype's
			OmnitrixModel.recalRiser(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(red ? CIRCUIT_RED : CIRCUIT)), L, lift);
		}
		// v0.17.2 (user: "the dial of the omnitrix pops up and a little slot reveals open up too"): the chip's slot in the riser
		if (chipRig.slot >= 0f && !recal) {
			OmnitrixModel.chipSlot(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(tex)), light, L, lift, chipRig.slot);
		}
		// ---- the face, upright (the ring turns round it): a morph frame, the icon fading in on the last one, the swap crossfade
		float top = recal ? OmnitrixModel.recalFaceTop(L, lift) : OmnitrixModel.coreTop(L, lift);
		float fx = (top + 0.012f) / 16f;
		float fr = recal ? OmnitrixModel.RECAL_FACE_R : OmnitrixModel.FACE_R;
		float cy = OmnitrixModel.CY;
		// the icon stands upright for the WEARER, first and third person alike (+z, the edge away from the chest, is up) --
		// v0.17.1 (user: "the alien icon should be facing the player who is using the omnitrix, dont turn it the other way")
		float up = fr / 16f;
		float y0 = (cy - fr) / 16f, y1 = (cy + fr) / 16f;
		// first person: the raised wrist sits at a slant, so as the face morphs it rolls the screen upright for the eye
		pose.pushPose();
		if (firstPerson) {
			pose.translate(0f, cy / 16f, 0f);
			pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(FP_ROLL * smooth(morph)));
			pose.translate(0f, -cy / 16f, 0f);
		}
		PoseStack.Pose last = pose.last();
		int lit = LightTexture.FULL_BRIGHT;
		Dial d = s.transformed() ? null : DIALS.get(p);
		String shown = d == null || d.shown.isEmpty() ? s.selected : d.shown;
		boolean showIcon = !s.transformed() && iconIn > 0.001f && !shown.isEmpty();
		// v0.18.3: a prototype alien on the Recalibrated Omnitrix (Master Control) shows its dial icon on the face, not a hologram
		boolean osShown = recal && showIcon && com.projecthero.mod.omnitrix.alien.Aliens.osOnRecalWatch(p, shown);
		if ((recal && !osShown) || !showIcon || iconIn < 0.999f) { // v0.17.2: the recalibrated face stays under its hologram
			// v0.17.2 (user: "the omnitrix badge logo must stay on the watch face while selecting an alien"): the recalibrated face keeps
			// its hourglass (frame 0) under the hologram instead of morphing into the dark selection screen
			int f = recal ? 0 : Math.round(Mth.clamp(morph, 0f, 1f) * (MORPH_FRAMES - 1));
			float u0 = (f % 4) * 0.25f, v0 = (f / 4) * 0.25f;
			VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(morphTex));
			// v0.17.2: the blue face flickers dark as it changes (the show)
			int shade = blue > 0f ? Math.round(255 * blue) : 255;
			faceQuad(vc, last, 0xFF000000 | (shade << 16) | (shade << 8) | shade, fx, y0, y1, up, u0, v0, u0 + 0.25f, v0 + 0.25f, lit);
			// v0.17.1: timed in while raised -- the red face fades into the green one before the core pops
			float sinceIn = p.level().getGameTime() + partial - s.rechargeUntil;
			if (!red && s.selecting && !s.transformed() && s.rechargeUntil > s.selectStart && sinceIn >= 0f && sinceIn < Omnitrix.TIME_IN_TICKS) {
				int a = Math.round(255 * (1f - smooth(sinceIn / (Omnitrix.TIME_IN_TICKS * 0.8f))));
				if (a > 0) {
					VertexConsumer fade = buffers.getBuffer(RenderType.entityTranslucent(recal ? MORPH_RECAL_RED : MORPH_RED));
					faceQuad(fade, last, (a << 24) | 0xFFFFFF, fx + 0.002f / 16f, y0, y1, up, 0f, 0f, 0.25f, 0.25f, lit);
				}
			}
		}
		// v0.18.3: a prototype alien dialled on the Recalibrated Omnitrix (Master Control) shows its own dial icon, not a hologram -- the
		// face says which watch it comes from
		if (showIcon && recal && !osShown) {
			// v0.17.2 (user): the recalibrated watch projects the alien as a green hologram instead of a dial icon
			// v0.17.2 round 2: the hologram strobes the old alien out and the new one in by itself (RecalHologram)
			RecalHologram.render(pose, buffers, p, shown, top, cy, Mth.clamp(iconIn, 0f, 1f), p.level().getGameTime() + partial);
		} else if (showIcon) {
			float swap = d == null ? 1f : sp[1];
			if (iconIn >= 0.999f && swap >= 0.999f) {
				VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(icon(shown, red)));
				faceQuad(vc, last, 0xFFFFFFFF, fx, y0, y1, up, 0f, 0f, 1f, 1f, lit);
			} else {
				if (swap < 0.999f && d != null && !d.prev.isEmpty() && iconIn >= 0.999f) {
					VertexConsumer old = buffers.getBuffer(RenderType.entityCutoutNoCull(icon(d.prev, red)));
					faceQuad(old, last, 0xFFFFFFFF, fx, y0, y1, up, 0f, 0f, 1f, 1f, lit);
				}
				int a = Math.round(255 * Math.min(iconIn, swap));
				VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(icon(shown, red)));
				faceQuad(vc, last, (a << 24) | 0xFFFFFF, fx + 0.002f / 16f, y0, y1, up, 0f, 0f, 1f, 1f, lit);
			}
		}
		// ---- the glow: the lit face, the bloom round the bezel, the four lights, the swap's flash, a beep's red blink
		float glowK = smooth((morph - 0.6f) / 0.4f) * (s.transformed() ? 0f : 1f);
		float flash = d == null || s.transformed() ? 0f : (1f - sp[1]) * 0.9f;
		float blink = Omnitrix.beepBlink(s, p.level().getGameTime(), partial);
		int g = red ? 0xFF3020 : 0x7CFF2A;
		VertexConsumer glow = buffers.getBuffer(RenderType.eyes(OmnitrixTransformFx.GLOW));
		float gx = fx + 0.02f / 16f;
		if (glowK > 0.01f || flash > 0.01f) {
			glowQuad(glow, last, gx, cy / 16f, 0f, (fr + 0.2f) / 16f, scale(g, 0.28f * glowK + 0.55f * flash));
			glowQuad(glow, last, (top - 0.1f) / 16f, cy / 16f, 0f, 3.3f / 16f, scale(g, 0.42f * glowK + 0.3f * flash));
			float bezelTop = OmnitrixModel.cuffTop(L) + 0.4f + lift;
			for (int k = 0; k < (recal ? 0 : 4); k++) {
				double ang = k * Math.PI / 2;
				glowQuad(glow, last, (bezelTop + 0.12f) / 16f, (cy + (float) Math.cos(ang) * 1.8f) / 16f, (float) Math.sin(ang) * 1.8f / 16f, 0.55f / 16f,
						scale(g, 0.7f * glowK));
			}
		}
		if (blink > 0.01f) {
			glowQuad(glow, last, gx, cy / 16f, 0f, (fr + 0.9f) / 16f, scale(0xFF2A1A, blink));
		}
		// v0.17.5: the watch's flicker that shows a code digit (or a Data Fragment read): a bright stutter of the face
		float flick = com.projecthero.mod.omnitrix.OmnitrixCodes.flashAge(s, p.level().getGameTime(), partial);
		if (flick < 30f) {
			float k = (1f - flick / 30f) * (((int) flick / 2) % 2 == 0 ? 1f : 0.35f);
			glowQuad(glow, last, gx, cy / 16f, 0f, (fr + 0.7f) / 16f, scale(0x9CFF6A, 0.8f * k));
		}
		// v0.17.5: the self-destruct seconds on the face. v0.17.5 round 3 (user: "when entering in codes the code shouldnt show on the
		// omnitrix face, it should only show on the players ability keys"): function mode leaves the plain face; the code is only in
		// the wearer's own HUD key boxes (OmnitrixFunctionClient.drawHud), so no other viewer ever sees it
		long now = p.level().getGameTime();
		OmnitrixFunctionClient.Readout ro = OmnitrixFunctionClient.readout(p, s, now, partial);
		if (ro != null && !s.transformed()) {
			drawReadout(buffers, last, ro, fx, cy, fr);
		}
		pose.popPose();
	}

	/** The phase (0 / 1) of the Master Control flash at {@code age} ticks: going on starts with the cuff white, going off with it black. */
	public static int masterFlashPhase(OmnitrixState s, float age) {
		int phase = ((int) (age / OmnitrixConfig.MASTER_FLASH_SWAP_TICKS)) & 1;
		return Omnitrix.masterTurningOn(s) ? phase : 1 - phase;
	}

	/** v0.17.5 round 2: the watch drawn in the Master Control flash (see {@link OmnitrixModel#flash}). */
	private static void renderMasterFlash(PoseStack pose, MultiBufferSource buffers, int light, Player p, OmnitrixState s, float age, float L, float lift,
			float twist, boolean recal) {
		int phase = masterFlashPhase(s, age);
		OmnitrixModel.flash(phase);
		try {
			OmnitrixModel.draw(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEX)), light, L, lift, twist, false, false, 0f, recal);
			if (lift > 0.02f && !recal) {
				OmnitrixModel.riser(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(CIRCUIT)), L, lift);
			} else if (lift > 0.02f) {
				OmnitrixModel.recalRiser(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(CIRCUIT)), L, lift);
			}
			// v0.17.5 round 3 (user: "the omnitrix symbol shouldnt be these 4 squares it should be an alternating black and white
			// regular looking omnitrix symbol"): the face's own hourglass, the same size and place as the plain face, in one colour on
			// a disc of the other, swapping with the rest of the watch (white on black, then black on white)
			float top = recal ? OmnitrixModel.recalFaceTop(L, lift) : OmnitrixModel.coreTop(L, lift);
			float fx = (top + 0.012f) / 16f;
			float fr = recal ? OmnitrixModel.RECAL_FACE_R : OmnitrixModel.FACE_R;
			float cy = OmnitrixModel.CY;
			float up = fr / 16f, y0 = (cy - fr) / 16f, y1 = (cy + fr) / 16f;
			VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(MASTER_FLASH_FACE));
			PoseStack.Pose last = pose.last();
			int lit = LightTexture.FULL_BRIGHT;
			faceQuad(vc, last, OmnitrixModel.flashColour(false), fx, y0, y1, up, 0f, 0f, 0.5f, 1f, lit); // the disc
			faceQuad(vc, last, OmnitrixModel.flashColour(true), fx + 0.006f / 16f, y0, y1, up, 0.5f, 0f, 1f, 1f, lit); // the hourglass
		} finally {
			OmnitrixModel.unflash();
		}
	}

	/**
	 * v0.17.5: the six-cell readout across the middle of the face -- a dark band over the plain hourglass, seven-segment digits,
	 * an optional cursor bar. Since round 3 it only carries the self-destruct seconds (the code itself is on the HUD key boxes).
	 */
	private static void drawReadout(MultiBufferSource buffers, PoseStack.Pose last, OmnitrixFunctionClient.Readout ro, float fx, float cy, float fr) {
		int n = ro.cells().length;
		float half = fr * 0.92f; // inside the bezel
		float cw = 2f * half / n;
		float bandH = cw * 1.15f; // half-heights from here on
		float a = Mth.clamp(ro.alpha(), 0f, 1f);
		int lit = LightTexture.FULL_BRIGHT;
		float u = 1f / 16f;
		// all cutout (a vertex tint on white strokes): translucent / additive layers drawn this late in the first-person hand pass came
		// out in the wrong place, the cutout ones do not. The band only once the readout is mostly in (it cannot fade).
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(OmnitrixFunctionClient.GLYPHS));
		if (a > 0.35f) {
			cellQuad(vc, last, 0xFF030805, fx + 0.01f / 16f, cy - half, cy + half, -bandH, bandH,
					OmnitrixFunctionClient.SOLID * u + u * 0.3f, 0.3f, OmnitrixFunctionClient.SOLID * u + u * 0.7f, 0.7f, lit);
		}
		VertexConsumer glyph = vc;
		float gw = cw * 0.86f, gh = Math.min(bandH * 0.9f, gw); // the glyph cell is 1:2
		for (int i = 0; i < n; i++) {
			float c0 = cy - half + cw * i + (cw - gw) * 0.5f;
			int cell = ro.cells()[i];
			cellQuad(glyph, last, scale(ro.colours()[i], a), fx + 0.02f / 16f, c0, c0 + gw, -gh, gh, cell * u, 0f, (cell + 1) * u, 1f, lit);
			if (i == ro.cursor()) {
				cellQuad(glyph, last, scale(ro.cursorColour(), a), fx + 0.022f / 16f, c0, c0 + gw, -gh - cw * 0.12f, gh - cw * 0.12f,
						OmnitrixFunctionClient.CURSOR * u, 0f, (OmnitrixFunctionClient.CURSOR + 1) * u, 1f, lit);
			}
		}
	}

	/** A face-plane quad over y [ya, yb] (image u) and z [za, zb] in px (image v from zb, the top, down to za). */
	private static void cellQuad(VertexConsumer vc, PoseStack.Pose p, int argb, float x, float ya, float yb, float za, float zb, float u0, float v0,
			float u1, float v1, int light) {
		int a = (argb >>> 24) & 255, r = (argb >> 16) & 255, g = (argb >> 8) & 255, b = argb & 255;
		float y0 = ya / 16f, y1 = yb / 16f, z0 = za / 16f, z1 = zb / 16f;
		vc.addVertex(p, x, y0, z1).setColor(r, g, b, a).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 1, 0, 0);
		vc.addVertex(p, x, y1, z1).setColor(r, g, b, a).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 1, 0, 0);
		vc.addVertex(p, x, y1, z0).setColor(r, g, b, a).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 1, 0, 0);
		vc.addVertex(p, x, y0, z0).setColor(r, g, b, a).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 1, 0, 0);
	}

	/** {@code rgb} scaled by {@code k} (additive layers fade by darkening), opaque alpha. */
	private static int scale(int rgb, float k) {
		k = Mth.clamp(k, 0f, 1f);
		int r = Math.round(((rgb >> 16) & 255) * k), gg = Math.round(((rgb >> 8) & 255) * k), b = Math.round((rgb & 255) * k);
		return 0xFF000000 | (r << 16) | (gg << 8) | b;
	}

	/** A face-plane quad at x = {@code x}: image u along y (y0 -> y1), image v from +up to -up. */
	private static void faceQuad(VertexConsumer vc, PoseStack.Pose p, int argb, float x, float y0, float y1, float up, float u0, float v0, float u1,
			float v1, int light) {
		int a = (argb >>> 24) & 255, r = (argb >> 16) & 255, g = (argb >> 8) & 255, b = argb & 255;
		vc.addVertex(p, x, y0, up).setColor(r, g, b, a).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 1, 0, 0);
		vc.addVertex(p, x, y1, up).setColor(r, g, b, a).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 1, 0, 0);
		vc.addVertex(p, x, y1, -up).setColor(r, g, b, a).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 1, 0, 0);
		vc.addVertex(p, x, y0, -up).setColor(r, g, b, a).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 1, 0, 0);
	}

	private static void glowQuad(VertexConsumer vc, PoseStack.Pose p, float x, float y, float z, float r, int argb) {
		int a = (argb >>> 24) & 255, rr = (argb >> 16) & 255, g = (argb >> 8) & 255, b = argb & 255;
		int l = LightTexture.FULL_BRIGHT;
		vc.addVertex(p, x, y - r, z + r).setColor(rr, g, b, a).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(l).setNormal(p, 1, 0, 0);
		vc.addVertex(p, x, y + r, z + r).setColor(rr, g, b, a).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(l).setNormal(p, 1, 0, 0);
		vc.addVertex(p, x, y + r, z - r).setColor(rr, g, b, a).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(l).setNormal(p, 1, 0, 0);
		vc.addVertex(p, x, y - r, z - r).setColor(rr, g, b, a).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(l).setNormal(p, 1, 0, 0);
	}
}
