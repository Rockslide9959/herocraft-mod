package com.projecthero.mod.client.ironman.extremis;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.joml.Matrix3f;
import org.joml.Vector3f;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.fpbody.FirstPersonBody;
import com.projecthero.mod.ironman.IronManSuitUpSounds;
import com.projecthero.mod.ironman.extremis.Extremis;
import com.projecthero.mod.ironman.extremis.ExtremisPlates;
import com.projecthero.mod.ironman.extremis.Undersheath;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.11: how the Mk XVI is seen going on and coming off ({@link ExtremisPlates}), after the film the user approved ({@code LOOK.md}). 77 pieces
 * stream in, whirl round him and shut from the feet up; from then on a piece is simply part of the armour's own picture, so nothing jumps at the
 * end. The meshes are built once; a frame turns them and nothing else. No light runs over anything and nothing flashes (user).
 */
public final class ExtremisSuitUp {
	private static final float END = 3f, REACTOR = 2.62f, EYES = 2.84f, REACTOR_PLATE = 2.08f, HOVER = .30f, SNAP = .11f, LIGHT = .10f;
	private static final double FAR = 16 * 16;

	/** One player's clip as it is drawn here. */
	private static final class Live {
		final int id;
		long start;
		int dir;
		float raw;
		/** Which suit it is: remembered, for the pieces are off him a moment before the clip is over. */
		String suit = Extremis.SUIT;
		int landed = -1, lights = -1, head = -1, heard = -1;
		DynamicTexture armour, skin;
		ResourceLocation armourId, skinId, skinOf;

		Live(int id) {
			this.id = id;
		}

		void close() {
			if (armourId != null) {
				Minecraft.getInstance().getTextureManager().release(armourId);
			}
			if (skinId != null) {
				Minecraft.getInstance().getTextureManager().release(skinId);
			}
		}
	}

	private static final Map<Integer, Live> LIVE = new HashMap<>();

	private ExtremisSuitUp() {
	}

	public static void initialize() {
		ClientTickEvents.END_CLIENT_TICK.register(ExtremisSuitUp::tick);
		FirstPersonBody.register(p -> time(p, 0f) > 0f);
	}

	private static float partial() {
		return Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
	}

	/** Where in the clip (seconds, 0 = nothing on him, 3 = all shut) this player is, or -1: no clip. */
	static float time(Player p, float partial) {
		ExtremisPlates.Clip c = ExtremisPlates.clip(p);
		if (c.dir() == 0 || p.level() == null || !PlatePieces.ready()) {
			return -1f;
		}
		Live l = LIVE.computeIfAbsent(p.getId(), Live::new);
		String worn = com.projecthero.mod.ironman.IronManArmor.wornSuitId(p);
		if (worn != null && !worn.equals(l.suit) && com.projecthero.mod.ironman.suit.MicroRepeaterSchedule.plates(worn)) {
			l.suit = worn;
			l.landed = -1;
		}
		if (l.start != c.start() || l.dir != c.dir()) {
			l.start = c.start();
			l.dir = c.dir();
			l.raw = 0f;
			l.heard = -1;
		}
		// (the server sets the world's clock right once a second: where that is a step back, the clip waits)
		l.raw = Math.max(l.raw, Mth.clamp((p.level().getGameTime() - c.start() + partial) / c.ticks(), 0f, 1f));
		return c.dir() > 0 ? l.raw >= 1f ? -1f : l.raw * END : (1f - l.raw) * END;
	}

	private static float now(Player p) {
		return time(p, partial());
	}

	/** Is he half in it? */
	public static boolean active(Player p) {
		return now(p) >= 0f;
	}

	/** The helmet isn't shut, or gone already: its display is dark. */
	public static boolean visorOff(Player p) {
		float t = now(p);
		return t >= 0f && t < EYES;
	}

	/** His own reactor is still to be seen. */
	public static boolean reactorBare(Player p) {
		float t = now(p);
		return t >= 0f && t < REACTOR_PLATE && !p.isInvisible();
	}

	/** How far the lights of the piece in {@code slot} are on: they simply come on. */
	public static float lamp(Player p, EquipmentSlot slot) {
		float t = now(p);
		return t < 0f ? 1f : sm((t - (slot == EquipmentSlot.HEAD ? EYES : REACTOR)) / LIGHT);
	}

	static float sm(float x) {
		x = Mth.clamp(x, 0f, 1f);
		return x * x * (3 - 2 * x);
	}

	private static float bump(float t, float a, float b, float c, float d) {
		return sm((t - a) / (b - a)) * (1 - sm((t - c) / (d - c)));
	}

	private static int landed(float t) {
		List<PlatePieces.Piece> all = PlatePieces.all;
		int n = 0;
		while (n < all.size() && all.get(n).land <= t) {
			n++;
		}
		return n;
	}

	// ------------------------------------------------------------------ the pictures

	/** The armour's picture (Mk XVI, or an older one the virus puts on) with only the pieces that have shut; {@code whole} outside the clip. */
	public static ResourceLocation armour(Player p, String suit, ResourceLocation whole) {
		float t;
		if (!com.projecthero.mod.ironman.suit.MicroRepeaterSchedule.plates(suit) || (t = now(p)) < 0f) {
			return whole;
		}
		Live l = LIVE.get(p.getId());
		PlatePieces.Paint paint = PlatePieces.of(l.suit);
		if (paint == null || !suit.equals(l.suit)) {
			return whole;
		}
		int n = landed(t), lights = (t >= REACTOR ? 1 : 0) + (t >= EYES ? 1 : 0);
		if (l.armour == null) {
			l.armour = new DynamicTexture(new NativeImage(64, 64, true));
			l.armourId = ProjectHeroMod.id("dynamic/extremis_armour/" + l.id);
			Minecraft.getInstance().getTextureManager().register(l.armourId, l.armour);
		}
		if (n != l.landed || lights != l.lights) {
			l.landed = n;
			l.lights = lights;
			NativeImage px = l.armour.getPixels();
			px.fillRect(0, 0, 64, 64, 0);
			for (int i = 0; i < n; i++) {
				PlatePieces.Piece c = PlatePieces.all.get(i);
				boolean on = t >= (c.part == PlatePieces.HEAD ? EYES : REACTOR);
				for (int at : c.covers) {
					int v = paint.suit[at];
					if (v >>> 24 != 0) {
						px.setPixelRGBA(at & 63, at >> 6, paint.lamp[at] && !on ? PlatePieces.dim(v) : v);
					}
				}
			}
			if (paint.dome && n > PlatePieces.crown) { // the glass is there with the top of the helmet
				for (int at = 0; at < 4096; at++) {
					if ((at & 63) >= 56 && at >> 6 >= 16 && at >> 6 < 32) {
						px.setPixelRGBA(at & 63, at >> 6, paint.suit[at]);
					}
				}
			}
			l.armour.upload();
		}
		return l.armourId;
	}

	/** Are his jacket, sleeves and trousers pressed flat onto him (the inner suit is out, or the armour half on)? */
	public static boolean pressed(Player p) {
		return p instanceof AbstractClientPlayer a && !p.isInvisible() && !p.isSpectator() && (active(p) || com.projecthero.mod.client.ironman.PlateFlight.touches(p) || UndersheathView.shown(a, partial()) > 0f)
				&& PressedSkins.of(a.getSkin().texture()) != null;
	}

	/** {@code NanoSkinMixin}: the skin he is drawn with. */
	public static ResourceLocation skin(AbstractClientPlayer p, ResourceLocation own) {
		if (!pressed(p) || !own.equals(p.getSkin().texture())) {
			return own;
		}
		PressedSkins.Pressed flat = PressedSkins.of(own);
		float t = now(p);
		int n = 0;
		for (int i = landed(t) - 1; i >= 0 && t >= 0f; i--) {
			n += PlatePieces.all.get(i).part == PlatePieces.HEAD ? 1 : 0;
		}
		if (n == 0) {
			return flat.id();
		}
		// under the helmet pieces that have shut his hair is gone
		Live l = LIVE.get(p.getId());
		if (l.skin == null || !own.equals(l.skinOf)) {
			if (l.skinId != null) {
				Minecraft.getInstance().getTextureManager().release(l.skinId);
			}
			NativeImage px = new NativeImage(flat.image().getWidth(), flat.image().getHeight(), false);
			l.skin = new DynamicTexture(px);
			l.skinId = ProjectHeroMod.id("dynamic/extremis_under/" + l.id);
			l.skinOf = own;
			l.head = -1;
			Minecraft.getInstance().getTextureManager().register(l.skinId, l.skin);
		}
		if (l.head != n) {
			l.head = n;
			NativeImage px = l.skin.getPixels();
			px.copyFrom(flat.image());
			int k = px.getWidth() / 64;
			for (int i = 0; i < landed(t); i++) {
				PlatePieces.Piece c = PlatePieces.all.get(i);
				for (int j = 1; j < c.covers.length && c.part == PlatePieces.HEAD; j += 2) { // (every other one is the hat's)
					px.fillRect((c.covers[j] & 63) * k, (c.covers[j] >> 6) * k, k, k, 0);
				}
			}
			l.skin.upload();
		}
		return l.skinId;
	}

	// ------------------------------------------------------------------ the pieces

	private static final Matrix3f[] TURN = { new Matrix3f(), new Matrix3f(), new Matrix3f(), new Matrix3f(), new Matrix3f(), new Matrix3f() };
	private static final Matrix3f SPIN = new Matrix3f(), YAW = new Matrix3f();
	private static final Vector3f V = new Vector3f(), M = new Vector3f(), AXIS = new Vector3f();
	private static final float[] X = new float[4], Y = new float[4], Z = new float[4];

	static void drawPieces(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, PlayerModel<?> model, float partial) {
		float t = time(p, partial);
		if (t < 0f || t >= PlatePieces.all.get(PlatePieces.all.size() - 1).land || p.isInvisible()) {
			return;
		}
		PlatePieces.Paint paint = PlatePieces.of(LIVE.get(p.getId()).suit);
		if (paint == null) {
			return;
		}
		ExtremisPlates.Clip c = ExtremisPlates.clip(p);
		float yaw = Mth.lerp(partial, p.yBodyRotO, p.yBodyRot) * Mth.DEG_TO_RAD, sin = Mth.sin(yaw), cos = Mth.cos(yaw);
		float fx = -(c.x() * cos + c.z() * sin) * 16, fy = c.y() * 16, fz = -(c.z() * cos - c.x() * sin) * 16;
		boolean slim = p.getSkin().model() == PlayerSkin.Model.SLIM, self = FirstPersonBody.renderingSelf(p);
		boolean edges = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(p.position()) < FAR;
		VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(paint.texture));
		PoseStack.Pose at = pose.last();
		ModelPart[] limbs = { model.head, model.body, model.rightArm, model.leftArm, model.rightLeg, model.leftLeg };
		for (int i = 0; i < 6; i++) {
			TURN[i].rotationZYX(limbs[i].zRot, limbs[i].yRot, limbs[i].xRot);
		}
		for (PlatePieces.Piece k : PlatePieces.all) {
			if (t < k.start || t >= k.land) {
				continue;
			}
			float al = sm((t - (k.land - HOVER)) / (HOVER - SNAP)), sn = Mth.clamp((t - (k.land - SNAP)) / SNAP, 0f, 1f);
			sn *= sn;
			if (self && k.part == PlatePieces.HEAD && sn > .4f) {
				continue; // the view is never shut
			}
			boolean narrow = slim && (k.part == PlatePieces.RARM || k.part == PlatePieces.LARM);
			float side = k.part == PlatePieces.RARM ? 1f : -1f;
			// in the whirl, streaming in from where it was kept
			float a = k.angle0 + k.turn * (t - (k.land - HOVER + .10f)), r = k.radius + (9.5f - k.radius) * sm((t - (k.land - .8f)) / .6f) * .7f;
			float up = k.height + 1.6f * Mth.sin(a * 2 + k.id), face = sm((Math.max(0f, -Mth.cos(a)) - .25f) / .5f);
			if (up > 25f) {
				up += (Math.max(up, 35.5f) - up) * face; // nothing hangs before his eyes
			} else if (up > 18.5f) {
				up += (18.5f - up) * face;
			}
			float in = Mth.clamp((t - k.start) / (k.join - k.start), 0f, 1f), far = (1 - in) * (1 - in);
			float px = 1.12f * r * Mth.sin(a) + fx * far + 10 * (1 - in) * k.side, py = up + fy * far + 6 * Mth.sin(Mth.PI * in) * k.lift, pz = r * Mth.cos(a) + fz * far + 10 * (1 - in) * k.deep;
			// its place on the limb, a little off it until it snaps on
			ModelPart limb = limbs[k.part];
			float lx = k.at[0] + k.hover[0] * (1 - sn);
			TURN[k.part].transform(M.set(narrow ? side + (lx - side) * .75f : lx, k.at[1] + k.hover[1] * (1 - sn), k.at[2] + k.hover[2] * (1 - sn))).add(limb.x, limb.y, limb.z);
			float mx = -px + (M.x + px) * al, my = 24 - py + (M.y - 24 + py) * al, mz = pz + (M.z - pz) * al;
			YAW.rotationY(k.turn * (t - (k.land - HOVER)) * (1 - al));
			SPIN.rotation(k.spin * (k.land - SNAP - t) * (1 - al), AXIS.set(k.axis[0], k.axis[1], k.axis[2])).mulLocal(YAW);
			float size = 1 + .22f * (1 - al), wide = narrow ? .75f : 1f;
			for (int q = 0, o = 0, n = edges ? k.quads : k.faces; q < n; q++, o += PlatePieces.QUAD) {
				float[] m = k.mesh;
				for (int i = 0; i < 4; i++) {
					SPIN.transform(V.set(m[o + i * 3], m[o + i * 3 + 1], m[o + i * 3 + 2]));
					TURN[k.part].transform(V.set(-V.x * wide, -V.y, V.z));
					X[i] = (mx + V.x * size) / 16f;
					Y[i] = (my + V.y * size) / 16f;
					Z[i] = (mz + V.z * size) / 16f;
				}
				SPIN.transform(V.set(m[o + 12], m[o + 13], m[o + 14]));
				TURN[k.part].transform(V.set(-V.x, -V.y, V.z));
				for (int i = 0; i < 4; i++) {
					out.addVertex(at, X[i], Y[i], Z[i]).setColor(-1).setUv(i == 1 || i == 2 ? m[o + 17] : m[o + 15], i >= 2 ? m[o + 18] : m[o + 16])
							.setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(at, V.x, V.y, V.z);
				}
			}
		}
	}

	// ------------------------------------------------------------------ how he stands

	/** The player models whose bodies were leant in the last frame. */
	private static final java.util.Set<HumanoidModel<?>> MOVED = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());

	private static float push(float age) {
		return age < 0f ? 0f : age < .035f ? age / .035f : (float) Math.exp(-(age - .035f) * 13);
	}

	/** From {@code HumanoidModelMixin}, last of all poses. */
	public static void pose(Player p, HumanoidModel<?> m) {
		if (MOVED.remove(m)) { // the game itself never puts these back
			m.body.x = m.body.z = m.body.zRot = m.head.x = m.head.z = 0f;
		}
		float partial = partial(), t = time(p, partial);
		boolean self = FirstPersonBody.renderingSelf(p), lying = p.isVisuallySwimming() || p.isFallFlying();
		if (t < 0f) {
			sheathPose(p, m, partial, self || lying);
			return;
		}
		if (lying) {
			return;
		}
		float open = bump(t, .05f, .6f, 2.3f, 2.95f), look = bump(t, .05f, .45f, 2.35f, 2.9f);
		if (self) { // both hands low in front of him, so that he sees the plates reach them
			m.rightArm.xRot = Mth.lerp(look, m.rightArm.xRot, -1.19f);
			m.leftArm.xRot = Mth.lerp(look, m.leftArm.xRot, -1.19f);
			m.rightArm.yRot = Mth.lerp(look, m.rightArm.yRot, 0f);
			m.leftArm.yRot = Mth.lerp(look, m.leftArm.yRot, 0f);
			m.rightArm.zRot = Mth.lerp(look, m.rightArm.zRot, .12f);
			m.leftArm.zRot = Mth.lerp(look, m.leftArm.zRot, -.12f);
			return;
		}
		float chin = -.20f * bump(t, .35f, .9f, 1.7f, 2.2f) + .05f * bump(t, 2.3f, 2.6f, 2.75f, 2.95f), back = .075f * bump(t, .35f, .9f, 1.9f, 2.5f), over = 0f, rise = 0f;
		for (PlatePieces.Piece k : PlatePieces.all) {
			float age = t - k.land;
			if (k.jolt == 0 || age < 0f || age > .5f) {
				continue;
			}
			float f = push(age) * (k.jolt == 2 ? .055f : .026f);
			if (k.part == PlatePieces.HEAD) {
				chin -= f * (k.nz < -.5f ? 1.2f : -1.2f);
			} else if (k.part >= PlatePieces.RLEG) {
				rise -= f * 5;
			} else {
				back += f * (k.nz < -.3f ? 1 : k.nz > .3f ? -1 : 0);
				over += f * .7f * Math.signum(k.mx);
				rise -= k.ny > .5f ? f * 6 : 0f;
			}
		}
		m.rightArm.zRot += .30f * open;
		m.leftArm.zRot -= .30f * open;
		m.rightArm.xRot -= .10f * open + back;
		m.leftArm.xRot -= .10f * open + back;
		m.head.xRot -= back;
		m.head.xRot += chin;
		m.body.xRot -= back;
		m.body.zRot += over;
		// from the hips: they stay where they are
		MOVED.add(m);
		m.body.z += 12 * back;
		m.head.z += 12 * back;
		m.rightArm.z += 10 * back;
		m.leftArm.z += 10 * back;
		m.body.x += 12 * over;
		m.head.x += 12 * over;
		m.rightArm.x += 10 * over;
		m.leftArm.x += 10 * over;
		m.body.y -= rise;
		m.head.y -= rise;
		m.rightArm.y -= rise;
		m.leftArm.y -= rise;
		m.hat.copyFrom(m.head);
	}

	/** The inner suit coming out or going in: he opens his arms a little, and his head goes down and up again. */
	private static void sheathPose(Player p, HumanoidModel<?> m, float partial, boolean still) {
		Undersheath.State s = p.getAttached(Undersheath.STATE);
		if (s == null || still) {
			return;
		}
		float t = Undersheath.progress(p, partial);
		if (t <= 0f || t >= 1f) {
			return;
		}
		float open = .75f * (s.out() ? bump(t, 0f, .35f, .75f, 1.0f) : bump(t, .05f, .35f, .7f, 1f));
		m.rightArm.zRot += .30f * open;
		m.leftArm.zRot -= .30f * open;
		m.rightArm.xRot -= .26f * bump(t, .02f, .25f, .55f, .95f);
		m.head.xRot += .22f * bump(t, .02f, .22f, .45f, .8f);
		m.hat.copyFrom(m.head);
	}

	// ------------------------------------------------------------------ each tick

	private static void tick(Minecraft mc) {
		if (mc.level == null) {
			if (!LIVE.isEmpty()) {
				LIVE.values().forEach(Live::close);
				LIVE.clear();
			}
			PressedSkins.clear();
			SheathPictures.clear();
			return;
		}
		LIVE.values().removeIf(l -> {
			boolean over = !(mc.level.getEntity(l.id) instanceof Player p) || ExtremisPlates.clip(p).dir() == 0;
			if (over) {
				l.close();
			}
			return over;
		});
		boolean made = false;
		for (AbstractClientPlayer p : mc.level.players()) {
			if (Extremis.has(p) || ExtremisPlates.clip(p).dir() != 0) {
				PressedSkins.of(p.getSkin().texture());
				PlatePieces.ready();
			}
			if (!made && Extremis.has(p)) {
				made = SheathPictures.warm(Undersheath.colour(p), p.getSkin().model() == PlayerSkin.Model.SLIM);
			}
			hear(mc, p);
		}
		if (mc.level.getGameTime() % 200 == 0) {
			SheathPictures.tidy();
		}
	}

	/** Each plate is heard where it shuts; the big ones the most. At most two a tick. */
	private static void hear(Minecraft mc, AbstractClientPlayer p) {
		float t = time(p, 0f);
		if (t < 0f) {
			return;
		}
		Live l = LIVE.get(p.getId());
		int n = landed(t), was = l.heard;
		l.heard = n;
		if (was < 0) {
			sound(mc, p, IronManSuitUpSounds.CASE_PLATES, .5f, 1f);
			return;
		}
		boolean on = l.dir > 0;
		int played = 0;
		for (int i = Math.min(n, was); i < Math.max(n, was) && played < 2; i++) {
			PlatePieces.Piece k = PlatePieces.all.get(i);
			boolean last = i == PlatePieces.all.size() - 1;
			if (last || k.jolt > 0 || i % 3 == 0) {
				played++;
				sound(mc, p, last ? on ? IronManSuitUpSounds.FACEPLATE_SHUT : IronManSuitUpSounds.FACEPLATE_OPEN : !on ? IronManSuitUpSounds.UNLOCK : k.jolt == 2 ? IronManSuitUpSounds.LOCK_HEAVY
						: IronManSuitUpSounds.LOCK, last ? .8f : k.jolt == 0 ? .22f : k.jolt == 1 ? .4f : .7f, 1f + (k.id % 5 - 2) * .03f);
			}
		}
		if (on && l.lights < 1 && t >= REACTOR - .05f && was < n) {
			sound(mc, p, IronManSuitUpSounds.REACTOR_ON, .6f, 1f);
		}
	}

	private static void sound(Minecraft mc, AbstractClientPlayer p, SoundEvent e, float volume, float pitch) {
		mc.level.playLocalSound(p.getX(), p.getY() + 1.1, p.getZ(), e, SoundSource.PLAYERS, volume, pitch, false);
	}
}
