package com.projecthero.mod.client.saiyan.aura;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.client.saiyan.SaiyanFx;
import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.SaiyanLook;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/**
 * The Saiyan aura: which flames burn round a player and how fiercely, and everything round them. v0.18.2: the flames themselves are
 * {@link SaiyanFlame}'s world-space tongues (they replaced v0.17.4's smooth shell), each {@link SaiyanLook} with its own
 * {@link SaiyanAuraStyle}. A change of look cross-fades; Kaioken is a second, red flame burning outside whatever the form wears. Here
 * too: the charge's rising streaks, the light on the ground, lightning and the transformation burst. Drawn from the player render
 * layer (third person, every viewer) and, for the local player in first person, from the world render ({@link #renderFirstPerson}).
 * Model space: block units, +y DOWN, the feet at y = {@link #FEET}, the top of the head at y = -0.5, scaled by the model's 15/16.
 */
public final class SaiyanAuraRenderer {
	static final float FEET = 1.501f;
	private static final float MODEL_SCALE = 0.9375f;

	/** Entities are being drawn for the world (not a GUI preview such as the inventory's player). Set by SaiyanVisualsClient. */
	public static boolean inWorld;

	/** The world render begins. */
	public static void beginFrame() {
		inWorld = true;
		SaiyanFlame.newFrame();
	}

	/** Drawing the local player's own aura round the first-person camera (render thread only). */
	private static boolean firstPerson;

	// per-frame scratch (render thread only)
	private static final Matrix4f INV = new Matrix4f();
	/** The camera in model space. */
	private static float camX, camY, camZ;
	/** The viewer-facing plane (the streaks, embers and burst only): F = unit horizontal toward the camera, R = its right. */
	private static float fx, fz, rx, rz;

	private SaiyanAuraRenderer() {
	}

	// ---------------------------------------------------------------- smoothed charge (client tick)

	/** One Saiyan's eased state: numbers and a look only, no entity or world. Keyed by entity id, dropped when he leaves. */
	private static final class State {
		float chargeO, charge, kaiokenO, kaioken, daylight, ground;
		/** The look shown, the one it is fading from, and how far (0 to 1) it has come. */
		SaiyanLook look, from;
		float fadeO = 1f, fade = 1f;
		/** The last Kaioken level that was on (kept while it fades out). */
		int kaiokenLevel = 1;
		int stamp;
		/** Where he was each of the last ticks, newest first (x, y, z): what the fire trails along. */
		final double[] path = new double[SaiyanFlame.HIST * 3];
	}

	private static final Map<Integer, State> STATES = new HashMap<>();
	private static int stamp;

	/**
	 * Client tick: eases each Saiyan's charge level, Kaioken and look so the aura swells, settles and changes instead of popping, notes
	 * where he is for the trail, and eases how much open daylight he stands in ({@code daylight}: sky darkening x sky light at his head).
	 */
	static void tickLevel(Player p, float groundDist, float daylight) {
		float target = SaiyanFx.charging(p) ? 1f : com.projecthero.mod.saiyan.Saiyan.boosting(p) ? 0.6f : 0f;
		// v0.18.3: a charging Kamehameha flares the aura as it fills
		target = Math.max(target, com.projecthero.mod.client.saiyan.kit.SaiyanKitClient.kameFlare(p));
		int level = SaiyanFx.kaiokenLevel(p);
		float kk = level > 0 ? 1f : 0f;
		SaiyanLook look = SaiyanFx.look(p);
		State s = STATES.get(p.getId());
		if (s == null) {
			s = new State();
			s.daylight = daylight;
			s.look = s.from = look;
			fillPath(s.path, p);
			STATES.put(p.getId(), s);
		}
		s.chargeO = s.charge;
		s.charge += (target - s.charge) * (target > s.charge ? 0.28f : 0.14f);
		s.ground = groundDist;
		s.stamp = stamp;
		s.daylight += (daylight - s.daylight) * 0.1f;
		// Kaioken's red eases in fast and fades out slower
		s.kaiokenO = s.kaioken;
		s.kaioken += (kk - s.kaioken) * (kk > s.kaioken ? 0.3f : 0.12f);
		if (level > 0) {
			s.kaiokenLevel = level;
		}
		if (look != s.look) {
			s.from = s.look;
			s.look = look;
			s.fade = 0f;
		}
		s.fadeO = s.fade;
		s.fade = Math.min(1f, s.fade + 0.1f);
		double dx = p.getX() - s.path[0], dy = p.getY() - s.path[1], dz = p.getZ() - s.path[2];
		if (dx * dx + dy * dy + dz * dz > 64) {
			fillPath(s.path, p); // a teleport leaves no trail
		} else {
			System.arraycopy(s.path, 0, s.path, 3, s.path.length - 3);
			s.path[0] = p.getX();
			s.path[1] = p.getY();
			s.path[2] = p.getZ();
		}
	}

	private static void fillPath(double[] path, Player p) {
		for (int i = 0; i < path.length; i += 3) {
			path[i] = p.getX();
			path[i + 1] = p.getY();
			path[i + 2] = p.getZ();
		}
	}

	/** End of a client tick: forgets players that stopped being Saiyans or left. */
	static void endTick() {
		for (Iterator<State> it = STATES.values().iterator(); it.hasNext();) {
			if (it.next().stamp != stamp) {
				it.remove();
			}
		}
		stamp = (stamp + 1) & 0xFFFF;
	}

	public static void clear() {
		STATES.clear();
	}

	/** Still easing out (a Base charge just let go, a form just ended). */
	static boolean tracked(int entityId) {
		State s = STATES.get(entityId);
		return s != null && (s.look != SaiyanLook.BASE || s.charge > 0.02f || s.kaioken > 0.02f || s.fade < 1f);
	}

	// ---------------------------------------------------------------- entry

	/**
	 * The local player's own aura in first person (the player render layer never runs for him then): from the world render
	 * (after entities), in his model's space, so the same 3D flame rises round the camera -- softened, and faded out close to
	 * the eyes so it never fogs the view.
	 */
	public static void renderFirstPerson(WorldRenderContext ctx) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null || ctx.consumers() == null || ctx.matrixStack() == null || !mc.options.getCameraType().isFirstPerson()
				|| ctx.camera().getEntity() != p || p.isInvisible() || p.isSpectator() || !Saiyan.hasPower(p)) {
			return;
		}
		if (!SaiyanFx.active(p) && !tracked(p.getId())) {
			return;
		}
		float partial = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		var cam = ctx.camera().getPosition();
		PoseStack pose = ctx.matrixStack();
		pose.pushPose();
		pose.translate(Mth.lerp(partial, p.xo, p.getX()) - cam.x, Mth.lerp(partial, p.yo, p.getY()) - cam.y,
				Mth.lerp(partial, p.zo, p.getZ()) - cam.z);
		// LivingEntityRenderer's own model transform
		pose.mulPose(Axis.YP.rotationDegrees(180f - Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot)));
		pose.scale(-1f, -1f, 1f);
		pose.scale(MODEL_SCALE, MODEL_SCALE, MODEL_SCALE);
		pose.translate(0f, -FEET, 0f);
		firstPerson = true;
		try {
			render(pose, ctx.consumers(), p, partial, p.tickCount + partial);
		} finally {
			firstPerson = false;
			pose.popPose();
		}
	}

	/** v0.18.5: the cutscene's blends for the aura being drawn (render thread only): from another look, and into the strain's green. */
	private static float green, fromMix = 1f;
	private static SaiyanLook from;

	/** The style a look is drawn in now, with the cutscene's crossfades. */
	private static SaiyanAuraStyle style(SaiyanLook look) {
		SaiyanAuraStyle s = SaiyanAuraStyle.of(look);
		if (look == SaiyanLook.BASE) {
			return s;
		}
		if (from != null && fromMix < 1f) {
			s = SaiyanAuraStyle.lerp(SaiyanAuraStyle.of(from), s, fromMix);
		}
		return green > 0f ? SaiyanAuraStyle.lerp(s, SaiyanAuraStyle.STRAIN_GREEN, green) : s;
	}

	public static void render(PoseStack pose, MultiBufferSource buffers, Player player, float partial, float ageInTicks) {
		if (!inWorld) {
			return;
		}
		// v0.18.5: a cutscene's giant aura is this same aura, scaled up round him (about the body, or up from the feet)
		float big = com.projecthero.mod.client.saiyan.scene.SaiyanSceneFx.auraScale(player, partial);
		green = com.projecthero.mod.client.saiyan.scene.SaiyanSceneFx.greenMix(player, partial);
		from = com.projecthero.mod.client.saiyan.scene.SaiyanSceneFx.auraFrom(player);
		fromMix = from == null ? 1f : com.projecthero.mod.client.saiyan.scene.SaiyanSceneFx.auraFromMix(player, partial);
		if (big <= 1.01f) {
			if (!com.projecthero.mod.client.saiyan.SaiyanLookScreen.aura(player)) {
				return; // v0.18.7 (user): the aura switched off in the N menu (a cutscene's giant aura still plays)
			}
			draw(pose, buffers, player, partial, ageInTicks);
			return;
		}
		float pivot = com.projecthero.mod.client.saiyan.scene.SaiyanSceneFx.auraFromFeet(player) ? FEET : 0.45f;
		pose.pushPose();
		pose.translate(0f, pivot, 0f);
		pose.scale(big, big, big);
		pose.translate(0f, -pivot, 0f);
		try {
			draw(pose, buffers, player, partial, ageInTicks);
		} finally {
			pose.popPose();
		}
	}

	private static void draw(PoseStack pose, MultiBufferSource buffers, Player player, float partial, float ageInTicks) {
		State st = STATES.get(player.getId());
		SaiyanLook look = st != null ? st.look : SaiyanFx.look(player);
		SaiyanLook from = st != null ? st.from : look;
		float fade = st != null ? Mth.lerp(partial, st.fadeO, st.fade) : 1f;
		int tt = SaiyanFx.transformingTicks(player);
		// powering down to Base has no flash: the live look too, as the eased one is a tick behind
		boolean burst = tt < 30 && look != SaiyanLook.BASE && SaiyanFx.look(player) != SaiyanLook.BASE;
		float charge = st != null ? Mth.lerp(partial, st.chargeO, st.charge) : (SaiyanFx.charging(player) ? 1f : 0f);
		float groundDist = st != null ? st.ground : (player.onGround() ? 0f : -1f);
		float daylight = st != null ? st.daylight : 1f;
		float kaioken = st != null ? Mth.lerp(partial, st.kaiokenO, st.kaioken) : (SaiyanFx.kaiokenLevel(player) > 0 ? 1f : 0f);
		boolean fading = fade < 1f && from != look;
		if (look == SaiyanLook.BASE && !fading && charge < 0.02f && kaioken < 0.02f) {
			return;
		}
		Matrix4f m = pose.last().pose();
		setupCamera(m);
		float time = ageInTicks; // already includes the partial tick
		long seed = player.getId() * 0x9E3779B97F4A7C15L;
		float bt = burst ? tt + partial : 999f;
		float flare = burst ? Mth.clamp(1f - bt / 26f, 0f, 1f) : 0f;
		SaiyanFlame.begin(m, st != null ? st.path : null, partial, firstPerson);

		// the outer red flame first, so the form's own burns inside it
		SaiyanLook red = kaioken > 0.02f ? SaiyanLook.kaioken(st != null ? st.kaiokenLevel : 1) : null;
		SaiyanAuraStyle main = style(look);
		if (red != null) {
			flame(buffers, red, time, seed + 77, charge, flare, kaioken, look == SaiyanLook.BASE ? 1f : 1.22f, daylight);
		}
		if (fading) {
			wear(buffers, from, time, seed, charge, 0f, 1f - fade, daylight, red != null);
		}
		wear(buffers, look, time, seed, charge, flare, fading ? fade : 1f, daylight, red != null);

		VertexConsumer glow = buffers.getBuffer(SaiyanAuraRenderType.GLOW);
		SaiyanLook outer = SaiyanAuraStyle.outer(look);
		SaiyanAuraStyle lead = red != null && look == SaiyanLook.BASE ? SaiyanAuraStyle.of(red) : main;
		alphaMul = (1f - 0.25f * daylight) * (firstPerson ? 0.55f : 1f); // the streaks, ground glow and burst stay strong by day
		int bolts = main.bolts() + (red != null ? SaiyanAuraStyle.of(red).bolts() : outer != null ? SaiyanAuraStyle.of(outer).bolts() : 0);
		if (bolts > 0) {
			SaiyanFlame.bolts(glow, time, seed + 53, bolts + Math.round(3f * charge), lead.radius() * 1.05f, main.bolts() > 0 ? 0x6FB4FF : 0xFF5A4A,
					fading ? fade : 1f);
		}
		if (charge > 0.02f && !firstPerson) {
			streaks(glow, m, time, seed + 41, Math.round(12 * charge), 1.2f, FEET - 3.2f, lead.hot(), 0.55f * charge);
		}
		float lit = look == SaiyanLook.BASE ? Math.max(charge, kaioken) : 1f;
		if (groundDist >= 0f && groundDist < 3f) {
			float gy = FEET + groundDist / MODEL_SCALE - 0.03f;
			float low = 1f - groundDist / 3f;
			float ga = (0.12f * lit + 0.28f * charge + 0.35f * flare) * low;
			if (ga > 0.01f) {
				groundGlow(glow, m, time, gy, lead.body(), lead.hot(), ga, (1.0f + 0.7f * charge) * (1f + 0.04f * Mth.sin(time * 0.9f)));
			}
		}
		if (burst && !firstPerson) {
			burst(glow, m, bt, lead.body(), lead.hot(), groundDist >= 0f && groundDist < 4f ? FEET + groundDist / MODEL_SCALE - 0.04f : Float.NaN, seed);
		}
	}

	/** A look's own flame, with the second one it may always wear outside it (Blue Kaioken). */
	private static void wear(MultiBufferSource buffers, SaiyanLook look, float time, long seed, float charge, float flare, float strength, float daylight,
			boolean inside) {
		SaiyanLook outer = SaiyanAuraStyle.outer(look);
		if (outer != null && !inside) {
			flame(buffers, outer, time, seed + 77, charge, flare, strength, 1.22f, daylight);
		}
		flame(buffers, look, time, seed, charge, flare, strength, outer != null || inside ? 0.8f : 1f, daylight);
	}

	private static void flame(MultiBufferSource buffers, SaiyanLook look, float time, long seed, float charge, float flare, float strength, float girth,
			float daylight) {
		SaiyanAuraStyle s = style(look);
		// Base has no aura of its own: only the charge lights it
		if (look == SaiyanLook.BASE) {
			strength *= Math.min(1f, charge * 1.4f);
		}
		float power = Mth.lerp(charge, s.idle(), 1f) * (1f + 0.06f * charge * Mth.sin(time * 0.45f));
		SaiyanFlame.draw(buffers, s, time, seed, Math.max(power, flare * 1.2f), strength, girth, daylight);
	}

	/** Where the camera is in model space, and the viewer-facing plane for the few camera-facing bits. */
	private static void setupCamera(Matrix4f m) {
		INV.set(m).invert();
		float w = INV.m33();
		if (Math.abs(w) < 1e-6f) {
			w = 1f;
		}
		camX = INV.m30() / w;
		camY = INV.m31() / w;
		camZ = INV.m32() / w;
		float len = Mth.sqrt(camX * camX + camZ * camZ);
		if (len < 1e-4f) {
			fx = 0f;
			fz = 1f;
		} else {
			fx = camX / len;
			fz = camZ / len;
		}
		rx = fz;
		rz = -fx;
	}

	// ---------------------------------------------------------------- streaks, ground

	/** Fast thin lines of light rising through the aura (charging), some in front of the body and some behind. */
	private static void streaks(VertexConsumer vc, Matrix4f m, float time, long seed, int count, float halfW, float topY, int col, float alpha) {
		for (int i = 0; i < count; i++) {
			float h0 = hash(seed + i * 37L), h1 = hash(seed + i * 59L + 1);
			float period = 7f + 6f * h0;
			float ph = time / period + h1;
			int cycle = (int) Math.floor(ph);
			ph -= cycle;
			float r0 = hash(seed + i * 37L + cycle * 7919L), r1 = hash(seed + i * 59L + cycle * 15485863L);
			float u = (r0 * 2f - 1f) * 0.85f;
			float yBot = FEET + 0.1f - ph * (FEET - topY + 0.8f);
			float len = 0.45f + 0.5f * r1;
			float x = u * halfW * 0.9f;
			float d = (r1 - 0.5f) * 0.9f;
			float a = alpha * Mth.sin(Mth.PI * ph) * (0.6f + 0.4f * r0);
			float w = 0.012f + 0.012f * r1;
			// thin bright core, soft at the sides, fading toward both ends
			pv(vc, m, x - w, yBot, d, col, 0f);
			pv(vc, m, x, yBot, d, col, a * 0.3f);
			pv(vc, m, x, yBot - len, d, col, 0f);
			pv(vc, m, x - w, yBot - len, d, col, 0f);
			pv(vc, m, x, yBot, d, col, a * 0.3f);
			pv(vc, m, x + w, yBot, d, col, 0f);
			pv(vc, m, x + w, yBot - len, d, col, 0f);
			pv(vc, m, x, yBot - len, d, col, 0f);
			// the bright head of the streak sits a third of the way up
			float yh = yBot - len * 0.35f;
			pv(vc, m, x - w, yBot, d, col, 0f);
			pv(vc, m, x, yBot, d, col, a * 0.3f);
			pv(vc, m, x, yh, d, col, a);
			pv(vc, m, x - w * 1.4f, yh, d, col, 0f);
			pv(vc, m, x, yBot, d, col, a * 0.3f);
			pv(vc, m, x + w, yBot, d, col, 0f);
			pv(vc, m, x + w * 1.4f, yh, d, col, 0f);
			pv(vc, m, x, yh, d, col, a);
		}
	}

	/** A soft disc of light on the ground under the feet, with a brighter ring rippling out of it. */
	private static void groundGlow(VertexConsumer vc, Matrix4f m, float time, float y, int col, int core, float alpha, float radius) {
		final int seg = 28;
		float ripple = (time * 0.06f) % 1f;
		float rr = radius * (0.35f + 0.75f * ripple);
		float ra = alpha * 0.7f * (1f - ripple);
		for (int i = 0; i < seg; i++) {
			float a0 = i / (float) seg * Mth.TWO_PI, a1 = (i + 1) / (float) seg * Mth.TWO_PI;
			float s0 = Mth.sin(a0), c0 = Mth.cos(a0), s1 = Mth.sin(a1), c1 = Mth.cos(a1);
			// the disc: bright centre -> half-way -> nothing at the edge
			float mr = radius * 0.45f;
			v(vc, m, 0, y, 0, core, alpha);
			v(vc, m, 0, y, 0, core, alpha);
			v(vc, m, s1 * mr, y, c1 * mr, col, alpha * 0.55f);
			v(vc, m, s0 * mr, y, c0 * mr, col, alpha * 0.55f);
			v(vc, m, s0 * mr, y, c0 * mr, col, alpha * 0.55f);
			v(vc, m, s1 * mr, y, c1 * mr, col, alpha * 0.55f);
			v(vc, m, s1 * radius, y, c1 * radius, col, 0f);
			v(vc, m, s0 * radius, y, c0 * radius, col, 0f);
			// the ripple
			float w = 0.12f + 0.15f * ripple;
			ring(vc, m, y - 0.002f, s0, c0, s1, c1, rr, w, col, ra);
		}
	}

	/** One segment of a soft ring (inner edge 0 -> crest -> outer edge 0) lying flat at height y. */
	private static void ring(VertexConsumer vc, Matrix4f m, float y, float s0, float c0, float s1, float c1, float r, float w, int col, float a) {
		float ri = Math.max(0f, r - w), ro = r + w;
		v(vc, m, s0 * ri, y, c0 * ri, col, 0f);
		v(vc, m, s1 * ri, y, c1 * ri, col, 0f);
		v(vc, m, s1 * r, y, c1 * r, col, a);
		v(vc, m, s0 * r, y, c0 * r, col, a);
		v(vc, m, s0 * r, y, c0 * r, col, a);
		v(vc, m, s1 * r, y, c1 * r, col, a);
		v(vc, m, s1 * ro, y, c1 * ro, col, 0f);
		v(vc, m, s0 * ro, y, c0 * ro, col, 0f);
	}

	// ---------------------------------------------------------------- the transformation burst

	/**
	 * The transformation, over its first ~30 ticks: a flash with star rays out of the chest (first 14), a pillar of light up
	 * into the sky (first 22) and a shockwave ring rolling out along the ground (first 26; {@code groundY} NaN in the air).
	 */
	private static void burst(VertexConsumer vc, Matrix4f m, float t, int glowCol, int core, float groundY, long seed) {
		float chestY = 0.35f;
		// the camera-facing basis at the chest, for the flash and the rays
		float tx = camX, ty = camY - chestY, tz = camZ;
		float tl = Mth.sqrt(tx * tx + ty * ty + tz * tz) + 1e-4f;
		tx /= tl;
		ty /= tl;
		tz /= tl;
		// right = up x toCam (model up is -y), then up' = toCam x right
		float ax = -tz, ay = 0f, az = tx;
		float al = Mth.sqrt(ax * ax + az * az);
		if (al < 1e-4f) {
			ax = 1f;
			az = 0f;
			al = 1f;
		}
		ax /= al;
		az /= al;
		float bx = ty * az - tz * ay, by = tz * ax - tx * az, bz = tx * ay - ty * ax;
		if (t < 14f) {
			float k = t / 14f;
			float fade = (1f - k) * (1f - k);
			float grow = Math.min(1f, t / 2.5f);
			// drawn a little toward the viewer, so the body does not hide the flash's heart
			float ox = tx * 0.7f, oy = chestY + ty * 0.7f, oz = tz * 0.7f;
			// the flash: a white core inside a coloured bloom
			disc(vc, m, ox, oy, oz, ax, ay, az, bx, by, bz, (1.0f + 2.4f * k) * grow, glowCol, 0.6f * fade);
			disc(vc, m, ox, oy, oz, ax, ay, az, bx, by, bz, (0.55f + 1.0f * k) * grow, 0xFFFFFF, 0.85f * fade);
			// star rays: soft spikes in the viewer's plane, turning slowly
			int rays = 14;
			float len = (1.6f + 4.2f * (float) Math.sqrt(k)) * grow;
			int rc = mix(core, 0xFFFFFF, 0.4f);
			for (int i = 0; i < rays; i++) {
				float ang = i * (Mth.TWO_PI / rays) + hash(seed + i) * 0.35f + t * 0.02f;
				float l = len * (0.45f + 0.75f * hash(seed + i * 17L + 3));
				float w = (0.11f + 0.07f * hash(seed + i * 5L)) * (1f - 0.4f * k);
				float ca = Mth.cos(ang), sa = Mth.sin(ang);
				float ex = (ax * ca + bx * sa), ey = (ay * ca + by * sa), ez = (az * ca + bz * sa);
				float px = (-ax * sa + bx * ca), py = (-ay * sa + by * ca), pz = (-az * sa + bz * ca);
				float ra = 0.8f * fade;
				// a long thin spike: bright along its centre line, soft at both sides, fading to a point
				float mx = ox + ex * l * 0.3f, my = oy + ey * l * 0.3f, mz = oz + ez * l * 0.3f;
				float tx2 = ox + ex * l, ty2 = oy + ey * l, tz2 = oz + ez * l;
				for (int sd = -1; sd <= 1; sd += 2) {
					v(vc, m, ox, oy, oz, rc, ra);
					v(vc, m, ox + px * w * sd, oy + py * w * sd, oz + pz * w * sd, rc, 0f);
					v(vc, m, mx + px * w * 0.6f * sd, my + py * w * 0.6f * sd, mz + pz * w * 0.6f * sd, rc, 0f);
					v(vc, m, mx, my, mz, rc, ra * 0.7f);
					v(vc, m, mx, my, mz, rc, ra * 0.7f);
					v(vc, m, mx + px * w * 0.6f * sd, my + py * w * 0.6f * sd, mz + pz * w * 0.6f * sd, rc, 0f);
					v(vc, m, tx2, ty2, tz2, rc, 0f);
					v(vc, m, tx2, ty2, tz2, rc, 0f);
				}
			}
		}
		if (t < 22f) {
			// the pillar: a viewer-facing column, soft at both sides, fading with height; it snaps open, then thins away
			float k = t / 22f;
			float open = Math.min(1f, t / 2f);
			float hw = (0.25f + 0.95f * open) * (1f - k * k);
			float a = 0.6f * (1f - k);
			float top = -40f;
			column(vc, m, hw, FEET, top, glowCol, a);
			column(vc, m, hw * 0.35f, FEET, top, mix(core, 0xFFFFFF, 0.5f), a * 0.6f);
		}
		if (t < 26f && !Float.isNaN(groundY)) {
			float k = t / 26f;
			float r = 0.6f + 6.5f * (float) Math.sqrt(k);
			float w = 0.3f + 0.6f * k;
			float a = 0.75f * (1f - k);
			final int seg = 48;
			for (int i = 0; i < seg; i++) {
				float a0 = i / (float) seg * Mth.TWO_PI, a1 = (i + 1) / (float) seg * Mth.TWO_PI;
				float s0 = Mth.sin(a0), c0 = Mth.cos(a0), s1 = Mth.sin(a1), c1 = Mth.cos(a1);
				ring(vc, m, groundY, s0, c0, s1, c1, r, w, glowCol, a);
				ring(vc, m, groundY - 0.003f, s0, c0, s1, c1, r, w * 0.3f, core, a);
				// a short wall of light standing on the crest, so the ring reads from low angles too
				float wallH = 0.6f * (1f - k);
				v(vc, m, s0 * r, groundY, c0 * r, glowCol, a * 0.6f);
				v(vc, m, s1 * r, groundY, c1 * r, glowCol, a * 0.6f);
				v(vc, m, s1 * r * 1.03f, groundY - wallH, c1 * r * 1.03f, glowCol, 0f);
				v(vc, m, s0 * r * 1.03f, groundY - wallH, c0 * r * 1.03f, glowCol, 0f);
			}
		}
	}

	/** A soft round disc on the basis (a, b): bright centre, transparent rim. */
	private static void disc(VertexConsumer vc, Matrix4f m, float cx, float cy, float cz, float ax, float ay, float az, float bx, float by,
			float bz, float r, int col, float a) {
		final int seg = 20;
		for (int i = 0; i < seg; i++) {
			float a0 = i / (float) seg * Mth.TWO_PI, a1 = (i + 1) / (float) seg * Mth.TWO_PI;
			float c0 = Mth.cos(a0) * r, s0 = Mth.sin(a0) * r, c1 = Mth.cos(a1) * r, s1 = Mth.sin(a1) * r;
			float hr = 0.4f;
			v(vc, m, cx, cy, cz, col, a);
			v(vc, m, cx, cy, cz, col, a);
			v(vc, m, cx + (ax * c1 + bx * s1) * hr, cy + (ay * c1 + by * s1) * hr, cz + (az * c1 + bz * s1) * hr, col, a * 0.45f);
			v(vc, m, cx + (ax * c0 + bx * s0) * hr, cy + (ay * c0 + by * s0) * hr, cz + (az * c0 + bz * s0) * hr, col, a * 0.45f);
			v(vc, m, cx + (ax * c0 + bx * s0) * hr, cy + (ay * c0 + by * s0) * hr, cz + (az * c0 + bz * s0) * hr, col, a * 0.45f);
			v(vc, m, cx + (ax * c1 + bx * s1) * hr, cy + (ay * c1 + by * s1) * hr, cz + (az * c1 + bz * s1) * hr, col, a * 0.45f);
			v(vc, m, cx + ax * c1 + bx * s1, cy + ay * c1 + by * s1, cz + az * c1 + bz * s1, col, 0f);
			v(vc, m, cx + ax * c0 + bx * s0, cy + ay * c0 + by * s0, cz + az * c0 + bz * s0, col, 0f);
		}
	}

	/** A vertical viewer-facing column from y0 up to y1: bright centre line, soft sides, fading out toward the top. */
	private static void column(VertexConsumer vc, Matrix4f m, float hw, float y0, float y1, int col, float a) {
		final float[] ys = { 0f, 0.04f, 0.15f, 0.4f, 1f };
		final float[] as = { 0.6f, 1f, 0.8f, 0.35f, 0f };
		for (int i = 0; i < ys.length - 1; i++) {
			float ya = Mth.lerp(ys[i], y0, y1), yb = Mth.lerp(ys[i + 1], y0, y1);
			float aa = a * as[i], ab = a * as[i + 1];
			float wa = hw * (1f - 0.3f * ys[i]), wb = hw * (1f - 0.3f * ys[i + 1]);
			pv(vc, m, -wa, ya, 0f, col, 0f);
			pv(vc, m, 0f, ya, 0f, col, aa);
			pv(vc, m, 0f, yb, 0f, col, ab);
			pv(vc, m, -wb, yb, 0f, col, 0f);
			pv(vc, m, 0f, ya, 0f, col, aa);
			pv(vc, m, wa, ya, 0f, col, 0f);
			pv(vc, m, wb, yb, 0f, col, 0f);
			pv(vc, m, 0f, yb, 0f, col, ab);
		}
	}

	// ---------------------------------------------------------------- helpers

	static float hash(long s) {
		s = (s ^ (s >>> 33)) * 0xff51afd7ed558ccdL;
		s = (s ^ (s >>> 33)) * 0xc4ceb9fe1a85ec53L;
		return ((s ^ (s >>> 33)) & 0xFFFFFF) / (float) 0xFFFFFF;
	}

	/** A vertex in the viewer-facing plane: {@code s} along its right, {@code y} model height, {@code d} toward the camera. */
	private static void pv(VertexConsumer vc, Matrix4f m, float s, float y, float d, int rgb, float a) {
		v(vc, m, rx * s + fx * d, y, rz * s + fz * d, rgb, a);
	}

	/** Scales every vertex alpha: the daylight balance between the wash and the glow, and first person's softening. */
	private static float alphaMul = 1f;

	private static void v(VertexConsumer vc, Matrix4f m, float x, float y, float z, int rgb, float a) {
		float k = a * alphaMul;
		if (firstPerson && k > 0f) {
			// nothing right at the eyes: fade out inside ~0.75 blocks of the camera
			float dx = x - camX, dy = y - camY, dz = z - camZ;
			k *= SaiyanFlame.smooth(0.3f, 0.8f, Mth.sqrt(dx * dx + dy * dy + dz * dz));
		}
		vc.addVertex(m, x, y, z).setColor((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255, Math.max(0, Math.min(255, (int) (k * 255f))));
	}

	static int mix(int a, int b, float t) {
		t = Math.max(0f, Math.min(1f, t));
		int r = (int) (((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * t);
		int g = (int) (((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * t);
		int bl = (int) ((a & 255) + ((b & 255) - (a & 255)) * t);
		return (r << 16) | (g << 8) | bl;
	}
}
