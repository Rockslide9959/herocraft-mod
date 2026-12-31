package com.projecthero.mod.client.sentry;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.beamclash.BeamClashClient;
import com.projecthero.mod.client.darkseid.BeamDraw;
import com.projecthero.mod.sentry.Sentry;
import com.projecthero.mod.sentry.SentryConfig;
import com.projecthero.mod.sentry.SentryMoves;
import com.projecthero.mod.sentry.data.SentryState;
import com.projecthero.mod.sentry.network.SentryFxPayload;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.5 Sentry's effects in the world, drawn as camera-facing ribbons ({@link BeamDraw}): the <b>Sunbeam</b> (from the synced
 * {@code beamStart}, every viewer, hidden while the beam is locked in a clash: {@link BeamClashClient#hides}), and every
 * {@link SentryFxPayload} -- golden shockwave rings, A Million Suns gathering and going off (plus a white-gold screen flash nearby), the
 * Void Rift's black hole, the Nightfall dome, tendrils, Erase's streak, the sonic boom, the Sentinel Shield's dome, Sun Dive's crater,
 * the golden flash when the Void is thrown out, and a helper's golden thread. Light goes into the additive buffer, darkness into the
 * translucent one; every glow first, every core second (a batched buffer can't interleave two render types).
 */
public final class SentryFxClient {
	record Fx(SentryFxPayload p, long start) {
	}

	private record Seg(Vec3 a, Vec3 b, float wa, float wb, int rgb, float aa, float ab) {
	}

	private static final List<Fx> ACTIVE = new ArrayList<>();
	private static final int MAX = 160;
	/** The screen flash of A Million Suns (or the Void thrown out), real ms. */
	private static long flashAt;
	private static float flashStrength;
	private static int flashColour = 0xFFF4C0;

	private SentryFxClient() {
	}

	public static void reset() {
		ACTIVE.clear();
		flashAt = 0L;
		ShadeFigures.reset();
	}

	public static void receive(SentryFxPayload p) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) {
			return;
		}
		if (p.kind() == SentryFxPayload.SHADE) {
			ShadeFigures.receive(p, mc.level.getGameTime()); // round 3: the shadow figures are thin translucent player models
			return;
		}
		if (p.kind() == SentryFxPayload.STAGGER) { // v0.18.11: its darkness lets go
			ACTIVE.removeIf(f -> f.p.owner() == p.owner() && (f.p.kind() == SentryFxPayload.ECLIPSE || f.p.kind() == SentryFxPayload.SHROUD
					|| f.p.kind() == SentryFxPayload.FIELD || f.p.kind() == SentryFxPayload.POOL));
		}
		if (mc.player != null && p.owner() == mc.player.getId() && (p.kind() == SentryFxPayload.LIGHT_STEP || p.kind() == SentryFxPayload.REFORM)) {
			flashAt = net.minecraft.Util.getMillis();
			flashStrength = p.kind() == SentryFxPayload.REFORM ? 0.8f : 0.3f;
			flashColour = 0xFFDC90;
		}
		if (p.kind() == SentryFxPayload.BLAST_HIT) { // that bolt is done
			ACTIVE.removeIf(f -> f.p.kind() == SentryFxPayload.BLAST && f.p.owner() == p.owner() && Math.round(f.p.size()) == Math.round(p.tx()));
		}
		if (ACTIVE.size() >= MAX) {
			ACTIVE.remove(0);
		}
		ACTIVE.add(new Fx(p, mc.level.getGameTime()));
		if (p.kind() == SentryFxPayload.FLARE && mc.player != null) {
			// round 3: Solar Flare dazzles whoever is close (a short warm flash)
			double d = mc.player.position().distanceTo(new Vec3(p.x(), p.y(), p.z()));
			float s = (float) Mth.clamp(1.0 - d / 20.0, 0.0, 1.0);
			if (s > 0f) {
				flashAt = net.minecraft.Util.getMillis();
				flashStrength = s * 0.45f;
				flashColour = 0xFFE8A0;
			}
		}
		if ((p.kind() == SentryFxPayload.SUNS || p.kind() == SentryFxPayload.THROWN_OUT) && mc.player != null) {
			double d = mc.player.position().distanceTo(new Vec3(p.x(), p.y(), p.z()));
			float s = (float) Mth.clamp(1.0 - d / 48.0, 0.0, 1.0);
			if (s > 0f) {
				flashAt = net.minecraft.Util.getMillis();
				flashStrength = s * (p.kind() == SentryFxPayload.SUNS ? 0.9f : 0.6f);
				flashColour = 0xFFF4C0;
			}
		}
	}

	/** The screen flash (from the HUD callback). */
	public static void renderFlash(GuiGraphics g, DeltaTracker delta) {
		if (flashAt == 0L) {
			return;
		}
		float t = (net.minecraft.Util.getMillis() - flashAt) / 900f;
		if (t >= 1f) {
			flashAt = 0L;
			return;
		}
		int a = (int) (255 * flashStrength * (1f - t) * (1f - t));
		g.fill(0, 0, g.guiWidth(), g.guiHeight(), (a << 24) | flashColour);
	}

	public static void render(WorldRenderContext context) {
		Minecraft mc = Minecraft.getInstance();
		ClientLevel level = mc.level;
		PoseStack pose = context.matrixStack();
		MultiBufferSource buffers = context.consumers();
		if (level == null || pose == null || buffers == null) {
			return;
		}
		float partial = context.tickCounter().getGameTimeDeltaPartialTick(false);
		float now = level.getGameTime() + partial;
		List<Seg> light = new ArrayList<>();
		List<Seg> dark = new ArrayList<>();
		for (Player p : level.players()) {
			SentryState s = Sentry.peek(p);
			if (s != null && s.hasPower && s.beamStart != 0L && !BeamClashClient.hides(p)) {
				gaze(mc, level, p, s, partial, now, light, dark);
			}
			if (s != null && s.hasPower && com.projecthero.mod.flight.FlightBoost.on(p) && Sentry.selfFlying(p)) {
				contrail(mc, p, partial, now, light);
			}
		}
		ACTIVE.removeIf(f -> level.getGameTime() - f.start >= f.p.ticks() + 2 || level.getGameTime() < f.start - 20);
		for (Fx f : ACTIVE) {
			float age = Math.max(0f, now - f.start);
			draw(level, f.p, age, partial, context.camera().getPosition(), light, dark);
		}
		Vec3 cam = context.camera().getPosition();
		SentryGlowFx.render(level, ACTIVE, now, partial, cam, buffers); // v0.18.11: the soft-light effects
		for (Fx f : ACTIVE) {
			if (f.p.kind() == SentryFxPayload.TWIN) {
				ShadeFigures.twins(pose, buffers, cam, f.p, Math.max(0f, now - f.start));
			}
		}
		ShadeFigures.render(pose, buffers, cam, level.getGameTime(), partial); // round 3: the clones and nightmare figures
		if (light.isEmpty() && dark.isEmpty()) {
			return;
		}
		pose.pushPose();
		pose.translate(-cam.x, -cam.y, -cam.z);
		PoseStack.Pose last = pose.last();
		VertexConsumer glow = buffers.getBuffer(RenderType.debugQuads());
		for (Seg s : dark) {
			BeamDraw.segment(glow, last, s.a, s.b, cam, s.wa, s.wb, s.rgb, s.aa, s.ab);
		}
		VertexConsumer core = buffers.getBuffer(RenderType.lightning());
		for (Seg s : light) {
			BeamDraw.segment(core, last, s.a, s.b, cam, s.wa, s.wb, s.rgb, s.aa, s.ab);
		}
		pose.popPose();
	}

	// ---------------------------------------------------------------- the Solar Gaze (moveset 2: twin beams from his eyes)

	private static void gaze(Minecraft mc, ClientLevel level, Player p, SentryState st, float partial, float now, List<Seg> light, List<Seg> dark) {
		// v0.17.5: the beams themselves are the shared eye-beam look (EyeBeamFx: from each eye, glowing eyes, first-person beams in
		// from the lower screen edge, flare + sparks + scorch); the Sentry keeps his golden ring at the hit
		Vec3 dir = p.getViewVector(partial);
		Vec3 from = p.getEyePosition(partial).add(dir.scale(0.25)); // SentryMoves.gazeOrigin, interpolated: the server's exact ray
		Vec3 end = from.add(dir.scale(SentryConfig.GAZE_RANGE));
		BlockHitResult bh = level.clip(new ClipContext(from, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		net.minecraft.core.Direction face = null;
		if (bh.getType() != HitResult.Type.MISS) {
			end = bh.getLocation();
			face = bh.getDirection();
		}
		var eh = SentryMoves.gazeHit(p, from, end); // round 3: the server's exact ray -- the beam never bends onto a creature beside it
		if (eh != null) {
			end = eh.getLocation();
			face = null;
		}
		boolean hot = level.getGameTime() - st.beamStart >= SentryConfig.GAZE_HOT_TICKS;
		com.projecthero.mod.client.eyebeam.EyeBeamFx.twin(p, 0, hot ? com.projecthero.mod.client.eyebeam.EyeBeamFx.SOLAR_HOT
				: com.projecthero.mod.client.eyebeam.EyeBeamFx.SOLAR, dir, new com.projecthero.mod.client.eyebeam.EyeBeamFx.Hit(end, face, eh != null),
				hot ? 1.45f : 1.05f, 1f);
		ring(end, dir, 0.35f + 0.15f * Mth.sin(now * 0.9f), 0.05f, 0xFFD860, 0.6f, light);
	}

	/** Round 3: the Flight Boost's golden contrail -- two long fading ribbons from his shoulders back along where he flew. */
	private static void contrail(Minecraft mc, Player p, float partial, float now, List<Seg> light) {
		Vec3 pos = p.getPosition(partial);
		Vec3 v = new Vec3(p.getX() - p.xo, p.getY() - p.yo, p.getZ() - p.zo);
		if (v.lengthSqr() < 0.04) {
			return;
		}
		Vec3 dir = v.normalize();
		Vec3 side = dir.cross(new Vec3(0, 1, 0));
		side = side.lengthSqr() < 1.0e-6 ? new Vec3(1, 0, 0) : side.normalize();
		Vec3 c = pos.add(0, p.getBbHeight() * 0.55, 0);
		double len = Math.min(14.0, 3.0 + v.length() * 6.0);
		float flick = 0.85f + 0.15f * Mth.sin(now * 1.7f);
		for (int s = -1; s <= 1; s += 2) {
			Vec3 a = c.add(side.scale(0.28 * s));
			Vec3 b = a.subtract(dir.scale(len));
			light.add(new Seg(a, b, 0.22f * flick, 0.02f, 0xFFB52A, 0.6f, 0f));
			light.add(new Seg(a, a.subtract(dir.scale(len * 0.5)), 0.08f, 0.01f, 0xFFF8E0, 0.85f, 0f));
		}
		// a faint aura round the body
		light.add(new Seg(c.add(dir.scale(0.4)), c.subtract(dir.scale(1.2)), 0.55f * flick, 0.15f, 0xFFC83A, 0.25f, 0f));
	}

	// ---------------------------------------------------------------- the payload effects

	private static void draw(ClientLevel level, SentryFxPayload p, float age, float partial, Vec3 cam, List<Seg> light, List<Seg> dark) {
		Vec3 at = new Vec3(p.x(), p.y(), p.z());
		Vec3 to = new Vec3(p.tx(), p.ty(), p.tz());
		float life = Math.max(1, p.ticks());
		float t = Mth.clamp(age / life, 0f, 1f);
		float fade = 1f - t;
		switch (p.kind()) {
			case SentryFxPayload.RING -> {
				float r = 0.6f + p.size() * smooth(t);
				ring(at, new Vec3(0, 1, 0), r, 0.18f + 0.1f * fade, 0xFFC83A, 0.8f * fade, light);
				ring(at.add(0, 0.05, 0), new Vec3(0, 1, 0), r * 0.92f, 0.08f, 0xFFF4C0, 0.9f * fade, light);
			}
			case SentryFxPayload.CRATER -> {
				ring(at, new Vec3(0, 1, 0), p.size() * 0.9f, 0.35f, 0xFFB52A, 0.5f * fade, light);
				ring(at, new Vec3(0, 1, 0), p.size() * 0.5f, 0.25f, 0xFFE08A, 0.6f * fade, light);
			}
			case SentryFxPayload.SUNS_CHARGE -> {
				Entity owner = p.owner() >= 0 ? level.getEntity(p.owner()) : null;
				Vec3 c = owner != null ? owner.getPosition(partial).add(0, 1.0, 0) : at;
				float r = p.size() * (1f - smooth(t)) + 0.4f;
				for (int i = 0; i < 3; i++) {
					Vec3 axis = new Vec3(Math.sin(age * 0.1 + i * 2.1), 0.6, Math.cos(age * 0.1 + i * 2.1)).normalize();
					ring(c, axis, r, 0.06f + 0.1f * t, 0xFFE08A, 0.4f + 0.5f * t, light);
				}
				// the light gathering into his chest
				light.add(new Seg(c.add(0, -0.4 * t, 0), c.add(0, 0.4 * t, 0), 0.2f + 0.8f * t, 0.2f + 0.8f * t, 0xFFF4C0, 0.3f + 0.6f * t, 0.3f + 0.6f * t));
			}
			case SentryFxPayload.SUNS -> {
				float e = smooth(Math.min(1f, t * 2.2f));
				float r = p.size() * e;
				// the sphere of light: rings on three axes and a blinding core
				for (int i = 0; i < 6; i++) {
					Vec3 axis = new Vec3(Math.sin(i * 1.05), Math.cos(i * 0.7), Math.cos(i * 1.05)).normalize();
					ring(at, axis, r, 0.5f * fade + 0.1f, 0xFFC83A, 0.75f * fade, light);
				}
				ring(at.add(0, -0.95, 0), new Vec3(0, 1, 0), r * 1.3f, 0.6f * fade, 0xFFF4C0, 0.8f * fade, light);
				float core = p.size() * 0.45f * (1f - t * 0.7f);
				light.add(new Seg(at.add(0, -core, 0), at.add(0, core, 0), core, core, 0xFFF8E0, 0.9f * fade, 0.9f * fade));
				for (int i = 0; i < 12; i++) {
					double a = i * Math.PI / 6.0 + age * 0.02;
					Vec3 ray = new Vec3(Math.cos(a), Math.sin(i * 0.9) * 0.6, Math.sin(a)).normalize();
					light.add(new Seg(at, at.add(ray.scale(r * 1.4)), 0.4f * fade, 0.02f, 0xFFE8A0, 0.8f * fade, 0f));
				}
			}
			case SentryFxPayload.RIFT -> {
				float grow = smooth(Math.min(1f, age / 8f)) * (t > 0.85f ? (1f - t) / 0.15f : 1f);
				float r = 1.4f * grow;
				// the black hole: a dark core and an accretion swirl of purple and gold
				disc(at, r, cam, 0x050008, 0.95f, dark);
				for (int i = 0; i < 4; i++) {
					Vec3 axis = new Vec3(Math.sin(i * 0.8 + age * 0.05), 1.0, Math.cos(i * 0.8 + age * 0.05)).normalize();
					ring(at, axis, r * 1.5f + i * 0.35f, 0.07f, i % 2 == 0 ? 0x7A30FF : 0xFFB52A, 0.55f * grow, light);
				}
				ring(at, new Vec3(0, 1, 0), 7f * grow, 0.05f, 0x5020A0, 0.3f * grow, light); // (the old Void Rift: kind kept)
			}
			case SentryFxPayload.NIGHTFALL -> {
				float grow = smooth(Math.min(1f, age / 12f)) * (t > 0.9f ? (1f - t) / 0.1f : 1f);
				float r = p.size() * grow;
				dome(at, r, 0x080410, 0.35f * grow, 0.14f, dark);
				ring(at.add(0, 0.1, 0), new Vec3(0, 1, 0), r, 0.12f, 0x3A2060, 0.5f * grow, light);
			}
			case SentryFxPayload.SHIELD -> {
				Entity owner = p.owner() >= 0 ? level.getEntity(p.owner()) : null;
				Vec3 c = owner != null ? owner.getPosition(partial) : at;
				float grow = smooth(Math.min(1f, age / 6f)) * (t > 0.92f ? (1f - t) / 0.08f : 1f);
				dome(c, p.size() * grow, 0xFFC83A, 0.35f * grow, 0.05f, light);
			}
			case SentryFxPayload.TENDRIL -> {
				tendril(at, to, p.size(), age, fade, dark, light);
			}
			case SentryFxPayload.ERASE -> {
				// a black streak from his eyes, and the creature burning into a shadow
				dark.add(new Seg(to, at, 0.05f, 0.35f * fade, 0x000000, 0.8f * fade, 0.9f * fade));
				float h = Math.max(0.6f, p.size()) * 0.5f;
				dark.add(new Seg(at.add(0, -h, 0), at.add(0, h * fade, 0), 0.5f, 0.3f * fade, 0x050008, 0.9f * fade, 0.3f * fade));
				light.add(new Seg(at.add(0, -h, 0), at.add(0, -h + 0.1, 0), 0.7f * fade, 0.7f * fade, 0xFFB52A, 0.5f * fade, 0.5f * fade));
			}
			case SentryFxPayload.BOOM -> {
				Vec3 dir = to.subtract(at);
				dir = dir.lengthSqr() < 1.0e-6 ? new Vec3(0, 0, 1) : dir.normalize();
				for (int i = 0; i < 3; i++) {
					float r = 0.6f + (p.size() + i) * smooth(t);
					ring(at.add(dir.scale(-i * 0.8 * t)), dir, r, 0.12f, 0xFFFFFF, 0.6f * fade, light);
				}
			}
			case SentryFxPayload.THROWN_OUT -> {
				float r = 0.5f + p.size() * smooth(t);
				for (int i = 0; i < 3; i++) {
					ring(at, new Vec3(Math.sin(i * 2.1), 1.2, Math.cos(i * 2.1)).normalize(), r, 0.25f * fade, 0xFFC83A, 0.9f * fade, light);
				}
				light.add(new Seg(at.add(0, -1.2, 0), at.add(0, 6.0 * fade, 0), 0.8f * fade, 0.1f, 0xFFF4C0, 0.9f * fade, 0f));
			}
			case SentryFxPayload.REACH -> {
				light.add(new Seg(at, to, 0.06f, 0.06f, 0xFFD860, 0.8f * fade, 0.8f * fade));
			}
			case SentryFxPayload.DISINTEGRATE -> disintegrate(at, p.size(), (float) p.tx(), age, t, light);
			case SentryFxPayload.POOL -> pool(at, p.size(), age, t, life, dark, light);
			case SentryFxPayload.SPHERE -> {
				Entity owner = p.owner() >= 0 ? level.getEntity(p.owner()) : null;
				Vec3 c = owner != null ? owner.getPosition(partial).add(0, owner.getBbHeight() * 0.5, 0) : at;
				float grow = smooth(Math.min(1f, age / 6f)) * (age > life - 6 ? Math.max(0f, (life - age) / 6f) : 1f);
				float r = p.size() * grow;
				disc(c, r, cam, 0x020004, 0.94f, dark);
				for (int i = 0; i < 3; i++) {
					Vec3 axis = new Vec3(Math.sin(i * 2.1 + age * 0.08), 0.8, Math.cos(i * 2.1 + age * 0.08)).normalize();
					ring(c, axis, r * 1.04f, 0.05f, i == 0 ? 0xFFB52A : 0x7A30FF, 0.6f * grow, light);
				}
			}
			case SentryFxPayload.NIGHTMARE -> {
				float r = p.size() * smooth(t);
				ring(at, new Vec3(0, 1, 0), r, 0.6f * fade + 0.1f, 0x080410, 0.75f * fade, dark);
				ring(at.add(0, 0.05, 0), new Vec3(0, 1, 0), r * 0.97f, 0.06f, 0x7A30FF, 0.6f * fade, light);
				for (int i = 0; i < 10; i++) {
					double a = i * Math.PI / 5.0 + 0.3;
					Vec3 d = new Vec3(Math.cos(a), 0, Math.sin(a));
					dark.add(new Seg(at.add(d.scale(r * 0.4)), at.add(d.scale(r)).add(0, 0.1, 0), 0.05f, 0.4f * fade, 0x050008, 0.2f, 0.8f * fade));
				}
			}
			case SentryFxPayload.ECLIPSE -> {
				Entity owner = p.owner() >= 0 ? level.getEntity(p.owner()) : null;
				Vec3 c = owner != null ? owner.getPosition(partial) : at;
				eclipse(c, p.size(), age, life, cam, dark, light);
			}
			case SentryFxPayload.FLARE -> {
				// round 3, Solar Flare: a burst of sunlight -- a blinding core, rays all round, two rings racing out
				Entity owner = p.owner() >= 0 ? level.getEntity(p.owner()) : null;
				Vec3 c = owner != null ? owner.getPosition(partial).add(0, 1.0, 0) : at;
				float e = smooth(Math.min(1f, t * 2.5f));
				float r = p.size() * e;
				float core = 1.6f * (1f - t);
				light.add(new Seg(c.add(0, -core, 0), c.add(0, core, 0), core, core, 0xFFF8E0, 0.9f * fade, 0.9f * fade));
				for (int i = 0; i < 18; i++) {
					double a = i * Math.PI * 2 / 18 + age * 0.03;
					Vec3 ray = new Vec3(Math.cos(a), Math.sin(i * 1.7) * 0.35, Math.sin(a)).normalize();
					light.add(new Seg(c.add(ray.scale(r * 0.15)), c.add(ray.scale(r * 1.05)), 0.32f * fade, 0.02f, i % 2 == 0 ? 0xFFE08A : 0xFFB52A, 0.85f * fade, 0f));
				}
				ring(c.add(0, -0.9, 0), new Vec3(0, 1, 0), r, 0.35f * fade + 0.05f, 0xFFC83A, 0.8f * fade, light);
				ring(c, new Vec3(0, 1, 0), r * 0.7f, 0.15f * fade, 0xFFF4C0, 0.7f * fade, light);
				ring(c, new Vec3(Math.sin(age * 0.2), 0.3, Math.cos(age * 0.2)).normalize(), r * 0.55f, 0.1f * fade, 0xFFE08A, 0.6f * fade, light);
			}
			case SentryFxPayload.SENSE -> {
				// round 3, Golden Sense: a thin golden pulse running out over the ground, a second one behind it, a glint at his eyes
				Entity owner = p.owner() >= 0 ? level.getEntity(p.owner()) : null;
				Vec3 c = owner != null ? owner.getPosition(partial) : at.add(0, -1.0, 0);
				for (int i = 0; i < 2; i++) {
					float ti = Mth.clamp(t * 1.25f - i * 0.25f, 0f, 1f);
					if (ti <= 0f) {
						continue;
					}
					float r = 0.5f + p.size() * smooth(ti);
					ring(c.add(0, 0.15 + i * 0.4, 0), new Vec3(0, 1, 0), r, 0.12f, 0xFFD860, 0.65f * (1f - ti), light);
				}
				if (owner != null && age < 14f) {
					Vec3 eye = owner.getEyePosition(partial);
					float g = 1f - age / 14f;
					light.add(new Seg(eye.add(0, -0.1, 0), eye.add(0, 0.1, 0), 0.25f * g, 0.25f * g, 0xFFF4C0, 0.7f * g, 0.7f * g));
				}
			}
			case SentryFxPayload.BOOST -> {
				// round 3, the Flight Boost: a sonic-boom cone of rings across his path, gold edged
				Vec3 dir = to.subtract(at);
				dir = dir.lengthSqr() < 1.0e-6 ? new Vec3(0, 0, 1) : dir.normalize();
				for (int i = 0; i < 4; i++) {
					float r = 0.8f + (p.size() + i * 0.9f) * smooth(t);
					ring(at.add(dir.scale(-i * 1.4 * t)), dir, r, 0.16f * fade, i == 0 ? 0xFFFFFF : 0xFFC83A, 0.75f * fade, light);
				}
			}
			case SentryFxPayload.SHROUD -> {
				// round 3, Umbral Shroud: dark rings swirling round him for as long as it lasts
				Entity owner = p.owner() >= 0 ? level.getEntity(p.owner()) : null;
				Vec3 c = owner != null ? owner.getPosition(partial) : at;
				float grow = smooth(Math.min(1f, age / 6f)) * (t > 0.92f ? (1f - t) / 0.08f : 1f);
				for (int i = 0; i < 4; i++) {
					Vec3 axis = new Vec3(Math.sin(i * 1.6 + age * 0.09), 1.0, Math.cos(i * 1.6 + age * 0.09)).normalize();
					ring(c.add(0, 0.3 + i * 0.45, 0), axis, p.size() * (0.55f + 0.1f * i) * grow, 0.18f, 0x060010, 0.55f * grow, dark);
				}
				ring(c.add(0, 1.0, 0), new Vec3(0, 1, 0), p.size() * 0.75f * grow, 0.04f, 0x7A30FF, 0.45f * grow, light);
			}
			case SentryFxPayload.MELD -> {
				// round 3, Shadow Meld: an ink burst sinking into the ground
				float r = 0.4f + p.size() * smooth(t);
				ring(at.add(0, 0.05, 0), new Vec3(0, 1, 0), r, 0.5f * fade, 0x050008, 0.8f * fade, dark);
				dark.add(new Seg(at.add(0, 2.0 * fade, 0), at, 0.6f * fade, 0.1f, 0x050008, 0.7f * fade, 0.2f));
			}
			case SentryFxPayload.FIELD -> {
				// v0.18.11: the tendrils bursting up out of a spot that darkened (the warning: SentryGlowFx)
				float up = age - SentryConfig.FIELD_WARN_TICKS;
				if (up >= 0f) {
					float rise = 1f - (1f - Mth.clamp(up / 3.5f, 0f, 1f)) * (1f - Mth.clamp(up / 3.5f, 0f, 1f));
					float sink = smooth((up - SentryConfig.FIELD_RISE_TICKS + 6f) / 6f);
					for (int i = 0; i < 5; i++) {
						int id = (int) (Math.abs(p.x() * 7 + p.z() * 13)) * 5 + i;
						double a = i * Math.PI * 0.4 + hash(id, 41) * 1.2;
						double d = i == 0 ? 0.0 : p.size() * (0.35 + 0.45 * hash(id, 42));
						Vec3 foot = at.add(Math.cos(a) * d, -0.2, Math.sin(a) * d);
						float h = (float) ((i == 0 ? 3.1 : 1.7 + 1.1 * hash(id, 43)) * rise * (1f - sink));
						spike(foot, new Vec3(Math.cos(a) * (i == 0 ? 0.25 : 0.75), 0, Math.sin(a) * (i == 0 ? 0.25 : 0.75)), h, (i == 0 ? 0.3f : 0.2f) * (1f - 0.5f * sink), up + i, dark, light);
					}
				}
			}
			case SentryFxPayload.PILLAR -> {
				float grow = smooth(Math.min(1f, age / 5f));
				Vec3 top = at.add(0, p.size() * grow, 0);
				light.add(new Seg(at, top, 0.7f * fade, 0.25f * fade, 0xFFC83A, 0.6f * fade, 0.1f));
				light.add(new Seg(at, top, 0.25f * fade, 0.08f * fade, 0xFFF8E0, 0.9f * fade, 0.2f));
				ring(at.add(0, 0.05, 0), new Vec3(0, 1, 0), 0.6f + 0.6f * smooth(t), 0.06f, 0xFFE08A, 0.8f * fade, light);
			}
			case SentryFxPayload.COMET -> {
				Entity owner = p.owner() >= 0 ? level.getEntity(p.owner()) : null;
				if (owner != null && owner.isAlive()) {
					Vec3 c = owner.getPosition(partial).add(0, owner.getBbHeight() * 0.5, 0);
					Vec3 v = new Vec3(owner.getX() - owner.xo, owner.getY() - owner.yo, owner.getZ() - owner.zo);
					if (v.lengthSqr() > 0.01) {
						Vec3 tail = c.subtract(v.scale(5.0));
						light.add(new Seg(c, tail, p.size() * fade + 0.15f, 0.02f, 0xFFB52A, 0.75f * fade, 0f));
						light.add(new Seg(c, c.subtract(v.scale(2.5)), 0.2f * fade + 0.05f, 0.01f, 0xFFF8E0, 0.9f * fade, 0f));
					}
				}
			}
			default -> {
			}
		}
	}

	private static float smooth(float t) {
		t = Mth.clamp(t, 0f, 1f);
		return t * t * (3f - 2f * t);
	}

	/** A ring of radius {@code r} round {@code axis} (16 segments). */
	private static void ring(Vec3 c, Vec3 axis, float r, float w, int rgb, float alpha, List<Seg> out) {
		if (alpha <= 0.01f || r <= 0.01f) {
			return;
		}
		Vec3 n = axis.normalize();
		Vec3 u = Math.abs(n.y) < 0.95 ? n.cross(new Vec3(0, 1, 0)).normalize() : n.cross(new Vec3(1, 0, 0)).normalize();
		Vec3 v = n.cross(u).normalize();
		int seg = 16;
		Vec3 prev = c.add(u.scale(r));
		for (int i = 1; i <= seg; i++) {
			double a = i * Math.PI * 2.0 / seg;
			Vec3 pt = c.add(u.scale(Math.cos(a) * r)).add(v.scale(Math.sin(a) * r));
			out.add(new Seg(prev, pt, w, w, rgb, alpha, alpha));
			prev = pt;
		}
	}

	/** A camera-facing filled disc (16 wedges from the centre). */
	private static void disc(Vec3 c, float r, Vec3 cam, int rgb, float alpha, List<Seg> out) {
		Vec3 n = cam.subtract(c);
		n = n.lengthSqr() < 1.0e-6 ? new Vec3(0, 0, 1) : n.normalize();
		Vec3 u = Math.abs(n.y) < 0.95 ? n.cross(new Vec3(0, 1, 0)).normalize() : n.cross(new Vec3(1, 0, 0)).normalize();
		Vec3 v = n.cross(u).normalize();
		int k = 16;
		float half = (float) (r * Math.tan(Math.PI / k)) * 1.05f;
		for (int i = 0; i < k; i++) {
			double a = i * Math.PI * 2.0 / k;
			Vec3 rim = c.add(u.scale(Math.cos(a) * r)).add(v.scale(Math.sin(a) * r));
			out.add(new Seg(c, rim, 0.01f, half, rgb, alpha, alpha));
		}
	}

	/** A dome of radius {@code r} over {@code c}: latitude rings and meridians. */
	private static void dome(Vec3 c, float r, int rgb, float alpha, float w, List<Seg> out) {
		if (r <= 0.05f) {
			return;
		}
		for (int k = 0; k < 4; k++) {
			double lat = k * Math.PI / 8.0;
			ring(c.add(0, Math.sin(lat) * r, 0), new Vec3(0, 1, 0), (float) (Math.cos(lat) * r), w, rgb, alpha, out);
		}
		for (int m = 0; m < 8; m++) {
			double lon = m * Math.PI / 4.0;
			Vec3 prev = c.add(Math.cos(lon) * r, 0, Math.sin(lon) * r);
			for (int k = 1; k <= 6; k++) {
				double lat = k * Math.PI / 12.0;
				Vec3 pt = c.add(Math.cos(lon) * Math.cos(lat) * r, Math.sin(lat) * r, Math.sin(lon) * Math.cos(lat) * r);
				out.add(new Seg(prev, pt, w, w, rgb, alpha, alpha));
				prev = pt;
			}
		}
	}

	/** A black, writhing tendril from {@code a} to {@code b} with a gold vein down it. */
	private static void tendril(Vec3 a, Vec3 b, float width, float age, float fade, List<Seg> dark, List<Seg> light) {
		Vec3 d = b.subtract(a);
		double len = d.length();
		if (len < 0.1) {
			return;
		}
		Vec3 n = d.scale(1.0 / len);
		Vec3 u = Math.abs(n.y) < 0.95 ? n.cross(new Vec3(0, 1, 0)).normalize() : n.cross(new Vec3(1, 0, 0)).normalize();
		Vec3 v = n.cross(u).normalize();
		int seg = Math.max(4, (int) (len * 2));
		float reach = Math.min(1f, age / 3f);
		Vec3 prev = a;
		for (int i = 1; i <= seg; i++) {
			double t = i / (double) seg;
			if (t > reach) {
				break;
			}
			double wob = Math.sin(t * 9.0 + age * 0.9) * 0.25 * Math.sin(t * Math.PI);
			Vec3 pt = a.add(d.scale(t)).add(u.scale(wob)).add(v.scale(Math.cos(t * 7.0 + age) * 0.15 * Math.sin(t * Math.PI)));
			float w0 = (float) (width * (1.0 - (t - 1.0 / seg) * 0.7));
			float w1 = (float) (width * (1.0 - t * 0.7));
			dark.add(new Seg(prev, pt, w0, w1, 0x050008, 0.92f * fade, 0.92f * fade));
			light.add(new Seg(prev, pt, w0 * 0.18f, w1 * 0.18f, 0xFFB52A, 0.6f * fade, 0.6f * fade));
			prev = pt;
		}
	}

	/** v0.18.11: one tendril standing up out of the ground, thick at the foot, its tip curling over toward {@code lean}. */
	private static void spike(Vec3 foot, Vec3 lean, float h, float width, float age, List<Seg> dark, List<Seg> light) {
		if (h < 0.05f) {
			return;
		}
		int seg = 8;
		Vec3 prev = foot;
		for (int i = 1; i <= seg; i++) {
			float t = i / (float) seg, t0 = (i - 1) / (float) seg;
			double curl = t * t * (0.55 + 0.12 * Math.sin(age * 0.5)) * h * 0.5;
			Vec3 side = new Vec3(-lean.z, 0, lean.x).scale(Math.sin(t * 5.0 + age * 0.45) * 0.12 * t);
			Vec3 pt = foot.add(lean.x * curl + side.x, h * (t - 0.12 * t * t * t), lean.z * curl + side.z);
			dark.add(new Seg(prev, pt, width * (1f - t0 * 0.95f), width * (1f - t * 0.95f), 0x050008, 0.97f, 0.97f));
			light.add(new Seg(prev, pt, width * 0.16f * (1f - t0), width * 0.16f * (1f - t), 0xC02048, 0.8f * (1f - t0), 0.8f * (1f - t)));
			prev = pt;
		}
	}

	/** For the gaze's start point (his eyes). */
	static Vec3 gazeOrigin(Player p) {
		return SentryMoves.gazeOrigin(p);
	}

	// ---------------------------------------------------------------- moveset 2 shapes

	/** A tiny repeatable hash in 0..1. */
	private static double hash(int i, int salt) {
		long h = i * 0x9E3779B97F4A7C15L + salt * 0xC2B2AE3D27D4EB4FL;
		h ^= h >>> 31;
		h *= 0xBF58476D1CE4E5B9L;
		h ^= h >>> 29;
		return ((h >>> 11) & 0xFFFFF) / (double) 0xFFFFF;
	}

	/** The creature comes apart into golden motes rising and scattering, its outline of light fading. */
	private static void disintegrate(Vec3 c, float h, float w, float age, float t, List<Seg> light) {
		float fade = 1f - t;
		w = Math.max(0.4f, w);
		h = Math.max(0.5f, h);
		// the outline of light where it stood, thinning away
		light.add(new Seg(c.add(0, -h * 0.5, 0), c.add(0, h * 0.5 * (1f - t * 0.6f), 0), w * 0.5f * fade, w * 0.35f * fade, 0xFFE08A,
				0.45f * fade * fade, 0.2f * fade));
		for (int i = 0; i < 48; i++) {
			Vec3 start = c.add((hash(i, 1) - 0.5) * w, (hash(i, 2) - 0.5) * h, (hash(i, 3) - 0.5) * w);
			Vec3 out = new Vec3(hash(i, 4) - 0.5, 0.0, hash(i, 5) - 0.5);
			double k = age / 20.0;
			Vec3 pt = start.add(out.scale(k * 2.2)).add(0, k * (0.8 + hash(i, 6) * 1.6), 0);
			float sz = (float) (0.05 + 0.06 * hash(i, 7)) * fade;
			light.add(new Seg(pt, pt.add(0, 0.12 + 0.1 * hash(i, 8), 0), sz, sz * 0.4f, i % 3 == 0 ? 0xFFFFFF : 0xFFC83A, 0.9f * fade, 0.2f * fade));
		}
	}

	/** A pool of shadow spreading on the ground (concentric dark rings make the fill), tendrils rising out of it. */
	private static void pool(Vec3 c, float full, float age, float t, float life, List<Seg> dark, List<Seg> light) {
		float r = (float) com.projecthero.mod.sentry.VoidMoves.poolRadius((long) age);
		r = Math.min(r, full);
		float alpha = age > life - 10 ? Math.max(0f, (life - age) / 10f) : 1f;
		for (float rr = 0.3f; rr <= r; rr += 0.35f) {
			ring(c, new Vec3(0, 1, 0), rr, 0.24f, 0x050008, 0.7f * alpha, dark);
		}
		ring(c.add(0, 0.02, 0), new Vec3(0, 1, 0), r, 0.08f, 0x5020A0, 0.5f * alpha, light);
		for (int i = 0; i < 7; i++) {
			double a = hash(i, 11) * Math.PI * 2.0 + age * 0.01;
			double d = r * (0.25 + 0.65 * hash(i, 12));
			Vec3 foot = c.add(Math.cos(a) * d, 0, Math.sin(a) * d);
			float rise = (float) (0.8 + 1.4 * hash(i, 13)) * (0.6f + 0.4f * Mth.sin(age * 0.2f + i));
			tendril(foot, foot.add(Math.sin(age * 0.1 + i) * 0.3, rise, Math.cos(age * 0.1 + i) * 0.3), 0.12f, 12f, alpha, dark, light);
		}
	}

	/** A black sun with a gold corona above him; while it opens the dark gathers into him. */
	private static void eclipse(Vec3 c, float r, float age, float life, Vec3 cam, List<Seg> dark, List<Seg> light) {
		int windup = com.projecthero.mod.sentry.SentryConfig.ECLIPSE_WINDUP_TICKS;
		if (age < windup) {
			float k = age / windup;
			for (int i = 0; i < 3; i++) {
				Vec3 axis = new Vec3(Math.sin(age * 0.15 + i * 2.1), 0.5, Math.cos(age * 0.15 + i * 2.1)).normalize();
				ring(c.add(0, 1.0, 0), axis, 4f * (1f - k) + 0.6f, 0.15f, 0x050008, 0.6f + 0.3f * k, dark);
			}
			return;
		}
		float open = smooth(Math.min(1f, (age - windup) / 10f)) * (age > life - 10 ? Math.max(0f, (life - age) / 10f) : 1f);
		Vec3 sun = c.add(0, 7.0, 0);
		float sr = 2.4f * open;
		// the corona first (behind), then the black disc over it
		for (int i = 0; i < 3; i++) {
			ring(sun, cam.subtract(sun), sr * (1.05f + i * 0.12f), 0.18f - i * 0.04f, i == 0 ? 0xFFF4C0 : 0xFFB52A, (0.8f - i * 0.2f) * open, light);
		}
		for (int i = 0; i < 16; i++) {
			double a = i * Math.PI / 8.0 + age * 0.01;
			Vec3 n = cam.subtract(sun).normalize();
			Vec3 u = Math.abs(n.y) < 0.95 ? n.cross(new Vec3(0, 1, 0)).normalize() : n.cross(new Vec3(1, 0, 0)).normalize();
			Vec3 v = n.cross(u).normalize();
			Vec3 d = u.scale(Math.cos(a)).add(v.scale(Math.sin(a)));
			float len = (float) (0.8 + 0.9 * hash(i, 21)) * (0.8f + 0.2f * Mth.sin(age * 0.3f + i));
			light.add(new Seg(sun.add(d.scale(sr * 1.05)), sun.add(d.scale(sr * (1.05 + len))), 0.12f * open, 0.01f, 0xFFC83A, 0.7f * open, 0f));
		}
		disc(sun, sr, cam, 0x000000, 0.97f * open, dark);
		// the dark under it
		dome(c, r * open, 0x080410, 0.16f * open, 0.18f, dark);
		ring(c.add(0, 0.1, 0), new Vec3(0, 1, 0), r * open, 0.14f, 0x3A2060, 0.5f * open, light);
	}
}
