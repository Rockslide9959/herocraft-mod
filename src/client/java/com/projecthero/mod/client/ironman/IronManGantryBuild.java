package com.projecthero.mod.client.ironman;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.armor.ArmorVisualDefinition;
import com.projecthero.mod.armor.SuperheroArmorVisuals;
import com.projecthero.mod.ironman.gantry.GantryTimeline;
import com.projecthero.mod.ironman.gantry.StarkGantryFloorBlockEntity;
import com.projecthero.mod.ironman.suit.IronManAssemblyPlan;
import com.projecthero.mod.ironman.suit.IronManMk5Suitcase;
import com.projecthero.mod.ironman.suit.IronManSuitFx;
import com.projecthero.mod.ironman.suit.IronManSuitRemoval;
import com.projecthero.mod.ironman.suit.PortableForm;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;

/**
 * v0.15.5, explicit user request: an Iron Man suit on a <b>Stark Gantry</b> goes on (and comes off) in parts, not whole
 * pieces -- every texel of a piece belongs to one {@link GantryTimeline} stage, worked out from the skin-rig model it is
 * painted on:
 * <ul>
 *   <li>cube 0 of a bone is the base layer, cube 1 the outer (jacket / sleeve / pant-leg) layer;</li>
 *   <li>the torso base splits at y = 18 (top half carried on, bottom half built down from it), the arm base at y = 17
 *       (the gauntlet carried on, the arm built up from it), the thigh base at y = 8 (top half carried on, bottom half
 *       built down); the jacket builds top-down, the sleeves bottom-up, the pant-leg layer down the legs and over the
 *       boots; each boot (right, then left), the helmet and the faceplate are carried on whole.</li>
 * </ul>
 * The worn piece is drawn with every texel whose stage has not reached it yet transparent ({@link #texture}), built
 * texels flashing a white-hot then cyan seam for a few ticks (v0.16.7: not on the gantry any more -- its base plates slide
 * out from under the carried parts and the outer layer builds on plain, see {@link #slides}); the piece the arm is carrying is drawn with only its own
 * stage's texels ({@link #solo}). Taking the suit off plays the same frames backwards. Textures are made lazily and
 * shared between every frame that looks the same (a frame is "how many texels are on", unless a seam is still hot).
 *
 * <p>v0.15.8, user request: the <b>Mark 5 suitcase</b> builds on the same way, with its own scheme ({@link Timing#mk5}):
 * the chest top half whole, the rest of the chest built on, the arms from the shoulders down to the hands, the legs from
 * the top of the thighs to the soles of the boots, the helmet up from the back of the neck over the head, the faceplate
 * closing down from it ({@link IronManMk5Suitcase}). Its frame is the synced suit-up pose clock, run backwards to take
 * it off.
 */
public final class IronManGantryBuild {
	private static final int SEAM_HOT = 0xFFE8FFFF;
	private static final int SEAM_CYAN = 0xFF4FE3FF;
	private static final int GLOW_TICKS = 3;

	/** v0.15.8: a timetable the per-texel build reads -- which scheme sorts texels into stages, and when each is on. */
	private interface Timing {
		/** Cache key of the timetable (texels are timed once per key). */
		String key();

		/** v0.15.15: which scheme sorts texels into stages: {@link #S_GANTRY}, {@link #S_MK5} or {@link #S_RETRACT}. */
		int scheme();

		float appear(int stage, float k);

		/** Does a stage go on whole (no hot seam)? */
		boolean whole(int stage);

		/** v0.16.7: do freshly built texels flash the hot seam? (Not on the gantry, nor an Era II portable form.) */
		default boolean glow() {
			return scheme() != S_GANTRY;
		}
	}

	/**
	 * v0.16.7 (user) Era II stage 2: a suit deploying out of / folding into its portable form ({@link PortableForm}) --
	 * the gantry's own stages and slide columns, so the base plates slide out from under the part before them and the rest
	 * builds on texel by texel with no seam; only the timetable (the form's stage windows) and the texel order (up the
	 * body, {@link PortableForm.Direction#CLIMB}, or down it) are the form's.
	 */
	private record PortableTiming(PortableForm form) implements Timing {
		public String key() {
			return "p_" + form.suitId() + "_" + form.propId(); // v0.17.7: two forms of one suit (the Mk III attache unfold / fold)
		}

		public int scheme() {
			return switch (form.direction()) {
				case CLIMB -> S_PORTABLE_CLIMB;
				case DROP -> S_PORTABLE_DROP;
				case CHEST_OUT -> S_PORTABLE_CHEST; // v0.17.7 (user) Mk III attache
			};
		}

		public float appear(int stage, float k) {
			return domeFallback(form.appear(stage, k), stage, () -> form.appear(GantryTimeline.FACEPLATE, 1f));
		}

		public boolean whole(int stage) {
			return false;
		}

		public boolean glow() {
			return false;
		}
	}

	/** v0.16.7 (user): the texture of {@code player}'s piece in {@code slot} at {@code frame} of {@code form}'s clock. */
	public static ResourceLocation portableTexture(PortableForm form, String setId, EquipmentSlot slot, ResourceLocation base,
			float frame) {
		int bit = IronManSuitFx.bit(slot);
		ArmorVisualDefinition def = SuperheroArmorVisuals.get(setId);
		return def == null || bit < 0 ? base : frame(def.geometry(), base, bit, new PortableTiming(form), frame);
	}

	/** v0.16.7 (user): is part of the piece in {@code slot} still missing at {@code frame} (lights dark until whole)? */
	public static boolean portableIncomplete(PortableForm form, String setId, EquipmentSlot slot, float frame) {
		int bit = IronManSuitFx.bit(slot);
		ArmorVisualDefinition def = SuperheroArmorVisuals.get(setId);
		if (bit < 0 || def == null) {
			return false;
		}
		Timed t = timed(def.geometry(), def.texture(), bit, new PortableTiming(form));
		return t != null && frame < t.last;
	}

	private record GantryTiming(GantryTimeline.Plan plan) implements Timing {
		public String key() {
			return "g" + plan.mask() + (plan.dome() ? "d" : "");
		}

		public int scheme() {
			return S_GANTRY;
		}

		public float appear(int stage, float k) {
			return domeFallback(plan.appear(stage, k), stage, () -> plan.appear(GantryTimeline.FACEPLATE, 1f));
		}

		public boolean whole(int stage) {
			return GantryTimeline.carried(stage);
		}
	}

	/**
	 * v0.17.7: a timetable without a {@link GantryTimeline#DOME} stage (a plan made without {@code dome}, a portable form)
	 * puts a glass dome texel on with the end of the faceplate instead -- never left showing from the start.
	 */
	private static float domeFallback(float at, int stage, java.util.function.DoubleSupplier faceplate) {
		return stage == GantryTimeline.DOME && Float.isNaN(at) ? (float) faceplate.getAsDouble() : at;
	}

	private static final Timing MK5 = new Timing() {
		public String key() {
			return "mk5";
		}

		public int scheme() {
			return S_MK5;
		}

		public float appear(int stage, float k) {
			return IronManMk5Suitcase.appear(stage, k);
		}

		public boolean whole(int stage) {
			return stage == IronManMk5Suitcase.S_CHEST_TOP;
		}
	};

	/** v0.15.15: the texel schemes -- the Stark Gantry's stages, the Mark 5 suitcase's, the Marks 2-7 C retract. */
	static final int S_GANTRY = 0, S_MK5 = 1, S_RETRACT = 2;
	/** v0.16.7 (user) Era II: the portable forms -- gantry stages, texels timed up the body / down it. */
	static final int S_PORTABLE_CLIMB = 3, S_PORTABLE_DROP = 4;
	/** v0.17.7 (user) the Mk III attache: out from the chest ({@link PortableForm.Direction#CHEST_OUT}), both directions. */
	static final int S_PORTABLE_CHEST = 5;

	/** Is {@code scheme} one of the portable forms' texel orders? */
	private static boolean portableScheme(int scheme) {
		return scheme == S_PORTABLE_CLIMB || scheme == S_PORTABLE_DROP || scheme == S_PORTABLE_CHEST;
	}

	/** Does {@code scheme} use the gantry's stages and slide columns? (The chest-out order builds every texel, no slides.) */
	private static boolean gantryStages(int scheme) {
		return scheme == S_GANTRY || scheme == S_PORTABLE_CLIMB || scheme == S_PORTABLE_DROP;
	}

	/**
	 * v0.15.15, explicit user request: the Marks 2-7 C removal ({@link IronManSuitRemoval#KIND_SLEEK}) -- every panel
	 * retracts toward the arc reactor, boots first and the torso last ({@link IronManSuitRemoval#vanishAt}). Frames are in
	 * wave ticks: a texel is on while the frame is at or past {@code RETRACT_TICKS * (1 - vanishAt)}, and the frame runs
	 * from {@code RETRACT_TICKS} down to 0 as the wave goes, so the panels about to fold away glow at the seam.
	 */
	private static final Timing RETRACT = new Timing() {
		public String key() {
			return "ret";
		}

		public int scheme() {
			return S_RETRACT;
		}

		public float appear(int stage, float k) {
			return IronManSuitRemoval.RETRACT_TICKS * (1f - k);
		}

		public boolean whole(int stage) {
			return false;
		}
	};

	/** v0.15.15: the retract frame {@code player} is at during a Marks 2-7 C removal, or NaN outside its wave. */
	private static float retractFrame(Player player, float partialTick) {
		IronManSuitFx fx = IronManSuitFx.of(player);
		if (player.level() == null || fx.poseKind() != IronManSuitFx.POSE_SLEEK_OFF) {
			return Float.NaN;
		}
		float age = fx.poseAge(player.level().getGameTime(), partialTick);
		if (age < IronManSuitRemoval.RETRACT_FROM) {
			return Float.NaN;
		}
		return IronManSuitRemoval.RETRACT_TICKS * (1f - IronManSuitRemoval.wave(age));
	}

	/** v0.15.15: is {@code player}'s suit retracting (Marks 2-7 C removal) -- its lights go dark for the whole of it? */
	public static boolean retracting(Player player) {
		IronManSuitFx fx = IronManSuitFx.of(player);
		return player.level() != null && fx.poseKind() == IronManSuitFx.POSE_SLEEK_OFF
				&& fx.poseAge(player.level().getGameTime(), 0f) >= 0f;
	}

	/** v0.15.15: the texture of {@code player}'s piece in {@code slot} while it retracts, or null outside the wave. */
	public static ResourceLocation retractTexture(Player player, String setId, EquipmentSlot slot, ResourceLocation base, float partialTick) {
		float f = retractFrame(player, partialTick);
		int bit = IronManSuitFx.bit(slot);
		if (Float.isNaN(f) || bit < 0) {
			return null;
		}
		ArmorVisualDefinition def = SuperheroArmorVisuals.get(setId);
		return def == null ? base : frame(def.geometry(), base, bit, RETRACT, f);
	}

	/**
	 * Per texel of a piece: its stage (-1 = not this piece) and build position. v0.16.7: for the gantry's slide stages
	 * ({@link #slides}) every base texel also has a column ({@code col}, -1 = none) -- the texels of one vertical strip of
	 * the plate, nearest the seam first -- and its place in it ({@code row}).
	 */
	private record Parts(int w, int h, byte[] stage, float[] k, int[] col, int[] row, int[][] cols) {
		Parts(int w, int h, byte[] stage, float[] k) {
			this(w, h, stage, k, null, null, null);
		}
	}

	/**
	 * v0.16.7, user request: on the gantry the self-built BASE plates no longer build on texel by texel -- they slide out
	 * from under the part the arm placed (the torso bottom down from the chest top, each arm up out of its gauntlet, the
	 * thighs down from the thigh tops). Drawn in texture space: at progress p a column shows its far-end rows in the
	 * rows nearest the seam, so the plate's leading edge comes out first and the strip moves along until it is home.
	 */
	static boolean slides(int stage) {
		return stage == GantryTimeline.TORSO_BOTTOM || stage == GantryTimeline.R_ARM || stage == GantryTimeline.L_ARM
				|| stage == GantryTimeline.THIGH_BOTTOM;
	}

	/** Distance (model pixels) of a base texel at height {@code y} from its slide stage's seam. */
	private static float fromSeam(int stage, float y) {
		return stage == GantryTimeline.R_ARM || stage == GantryTimeline.L_ARM ? y - 17f
				: stage == GantryTimeline.TORSO_BOTTOM ? 18f - y : 8f - y;
	}

	/** 0..1 how far slide stage {@code s} has come at frame {@code f} (NaN if the plan has no such stage). */
	private static float slideProgress(Timing timing, int s, float f) {
		float a = timing.appear(s, 0f), b = timing.appear(s, 1f);
		if (Float.isNaN(a) || Float.isNaN(b)) {
			return Float.NaN;
		}
		return b <= a ? (f >= a ? 1f : 0f) : Math.max(0f, Math.min(1f, (f - a) / (b - a)));
	}

	/** A piece under one plan: each texel's appear frame, all of them sorted, the last, and the frames made so far. */
	private static final class Timed {
		final float[] appear;
		final float[] sorted;
		final float last;
		final Map<String, ResourceLocation> bySignature = new HashMap<>();

		Timed(float[] appear) {
			this.appear = appear;
			float[] s = new float[appear.length];
			int n = 0;
			for (float v : appear) {
				if (!Float.isNaN(v)) {
					s[n++] = v;
				}
			}
			s = Arrays.copyOf(s, n);
			Arrays.sort(s);
			sorted = s;
			last = n == 0 ? 0f : s[n - 1];
		}

		int countAtOrBefore(float f) {
			int lo = 0;
			int hi = sorted.length;
			while (lo < hi) {
				int mid = (lo + hi) >>> 1;
				if (sorted[mid] <= f) {
					lo = mid + 1;
				} else {
					hi = mid;
				}
			}
			return lo;
		}
	}

	private static final Map<String, Parts> PARTS = new HashMap<>();
	private static final Map<String, Timed> TIMED = new HashMap<>();
	private static final Map<String, ResourceLocation> SOLO = new HashMap<>();
	private static final Map<String, NativeImage> SOURCES = new HashMap<>();
	private static int made;

	/**
	 * The stage whose part the gantry renderer is drawing in a clamp right now, or -1. Set around one draw call of the
	 * carried piece's armour stand, render thread only.
	 */
	public static int solo = -1;

	private IronManGantryBuild() {
	}

	/** Drops every cached frame (leaving a world / a resource reload). */
	public static void clear() {
		Minecraft mc = Minecraft.getInstance();
		for (Timed t : TIMED.values()) {
			t.bySignature.values().forEach(mc.getTextureManager()::release);
		}
		SOLO.values().forEach(mc.getTextureManager()::release);
		SOURCES.values().forEach(NativeImage::close);
		PARTS.clear();
		TIMED.clear();
		SOLO.clear();
		SOURCES.clear();
		StarkGantryFloorBlockEntity.clearClient();
	}

	// ---------------- reading the sequence ----------------

	/** The running gantry sequence {@code player} stands in (client view), or null. */
	public static StarkGantryFloorBlockEntity sequence(Player player) {
		return player.level() == null ? null : StarkGantryFloorBlockEntity.clientSequenceOf(player.level(), player.getId());
	}

	/**
	 * The texture to draw {@code player}'s piece in {@code slot} with while a gantry sequence is building it on / taking
	 * it off, or null when no sequence is (the caller then draws as usual).
	 */
	public static ResourceLocation texture(Player player, String setId, EquipmentSlot slot, ResourceLocation base, float partialTick) {
		StarkGantryFloorBlockEntity be = sequence(player);
		int bit = IronManSuitFx.bit(slot);
		if (be == null || bit < 0) {
			return null;
		}
		ArmorVisualDefinition def = SuperheroArmorVisuals.get(setId);
		if (def == null) {
			return base;
		}
		return frame(def.geometry(), base, bit, new GantryTiming(be.plan()), be.frameAt(partialTick));
	}

	/** v0.15.8: the Mark 5 suitcase frame {@code player} is at (suit-up timetable), or NaN outside that sequence. */
	private static float mk5Frame(Player player, float partialTick) {
		IronManSuitFx fx = IronManSuitFx.of(player);
		if (player.level() == null || !fx.mk5()) {
			return Float.NaN;
		}
		int kind = fx.poseKind();
		if (kind != IronManSuitFx.POSE_MK5_UP && kind != IronManSuitFx.POSE_MK5_DOWN) {
			return Float.NaN;
		}
		float age = fx.poseAge(player.level().getGameTime(), partialTick);
		return age < 0f ? Float.NaN : IronManMk5Suitcase.frame(kind == IronManSuitFx.POSE_MK5_UP, age);
	}

	/** v0.15.8: the texture of {@code player}'s Mark 5 piece in {@code slot} during the suitcase build, or null outside it. */
	public static ResourceLocation mk5Texture(Player player, String setId, EquipmentSlot slot, ResourceLocation base, float partialTick) {
		float f = mk5Frame(player, partialTick);
		int bit = IronManSuitFx.bit(slot);
		if (Float.isNaN(f) || bit < 0) {
			return null;
		}
		ArmorVisualDefinition def = SuperheroArmorVisuals.get(setId);
		return def == null ? base : frame(def.geometry(), base, bit, MK5, f);
	}

	/**
	 * v0.15.8: the Mark 5 frame (suit-up timetable) a Suit Platform is folding its racked suit at, or NaN. Set by the
	 * platform renderer around one draw call of its stand, render thread only.
	 */
	public static float standMk5Frame = Float.NaN;

	/**
	 * v0.16.7 (user): the Era II portable form a Suit Platform is folding its racked suit into (or unfolding it out of),
	 * and the frame of that form's clock -- the stand's pieces draw {@link #portableTexture} at it. Set by the platform
	 * renderer around one draw call of its stand, render thread only; null / NaN otherwise.
	 */
	public static PortableForm standForm;
	public static float standFormFrame = Float.NaN;

	/** v0.15.8: the texture of a Mark 5 piece on a folding Suit Platform ({@link #standMk5Frame}). */
	public static ResourceLocation mk5TextureAt(String setId, EquipmentSlot slot, ResourceLocation base, float frame) {
		int bit = IronManSuitFx.bit(slot);
		ArmorVisualDefinition def = SuperheroArmorVisuals.get(setId);
		return def == null || bit < 0 ? base : frame(def.geometry(), base, bit, MK5, frame);
	}

	/** v0.15.8: is part of {@code player}'s Mark 5 piece in {@code slot} still missing (lights dark until it is whole)? */
	public static boolean mk5Incomplete(Player player, EquipmentSlot slot, String setId, float partialTick) {
		float f = mk5Frame(player, partialTick);
		int bit = IronManSuitFx.bit(slot);
		ArmorVisualDefinition def = SuperheroArmorVisuals.get(setId);
		if (Float.isNaN(f) || bit < 0 || def == null) {
			return false;
		}
		Timed t = timed(def.geometry(), def.texture(), bit, MK5);
		return t != null && f < t.last;
	}

	/** Is any part of {@code player}'s piece in {@code slot} still missing (its lights stay dark until it is whole)? */
	public static boolean incomplete(Player player, EquipmentSlot slot, String setId, float partialTick) {
		StarkGantryFloorBlockEntity be = sequence(player);
		int bit = IronManSuitFx.bit(slot);
		ArmorVisualDefinition def = SuperheroArmorVisuals.get(setId);
		if (be == null || bit < 0 || def == null) {
			return false;
		}
		Timed t = timed(def.geometry(), def.texture(), bit, new GantryTiming(be.plan()));
		return t != null && be.frameAt(partialTick) < t.last;
	}

	/** The texture of the stand-drawn piece while {@link #solo} is set: only that stage's texels. */
	public static ResourceLocation soloTexture(String setId, EquipmentSlot slot, ResourceLocation base) {
		int bit = IronManSuitFx.bit(slot);
		ArmorVisualDefinition def = SuperheroArmorVisuals.get(setId);
		if (solo < 0 || bit < 0 || def == null) {
			return base;
		}
		int stage = solo;
		String key = def.geometry() + "|" + base + "|" + bit + "|solo" + stage;
		ResourceLocation got = SOLO.get(key);
		if (got != null) {
			return got;
		}
		Parts parts = parts(def.geometry(), base, bit, S_GANTRY);
		NativeImage src = SOURCES.get(def.geometry() + "|" + base + "|" + bit);
		if (parts == null || src == null) {
			return base;
		}
		NativeImage img = new NativeImage(parts.w(), parts.h(), true);
		img.copyFrom(src);
		for (int i = 0; i < parts.stage().length; i++) {
			if (parts.stage()[i] >= 0 && parts.stage()[i] != stage) {
				img.setPixelRGBA(i % parts.w(), i / parts.w(), 0);
			}
		}
		ResourceLocation id = register("solo_" + bit + "_" + stage, img);
		SOLO.put(key, id);
		return id;
	}

	// ---------------- frames ----------------

	static ResourceLocation frame(ResourceLocation geometry, ResourceLocation base, int bit, Timing timing, float f) {
		Timed t = timed(geometry, base, bit, timing);
		Parts parts = parts(geometry, base, bit, timing.scheme());
		NativeImage src = SOURCES.get(geometry + "|" + base + "|" + bit);
		if (t == null || parts == null || src == null) {
			return base;
		}
		int fi = (int) Math.floor(f);
		// v0.16.7 (user): the gantry builds on without the glowing seam
		boolean glow = timing.glow();
		if (fi >= t.last + (glow ? GLOW_TICKS : 0)) {
			return base;
		}
		boolean hot = false;
		for (int i = 0; glow && i < t.appear.length; i++) {
			float a = t.appear[i];
			if (!Float.isNaN(a) && a <= fi && fi - a < GLOW_TICKS && !timing.whole(parts.stage()[i])) {
				hot = true;
				break;
			}
		}
		// v0.16.7: a plate mid-slide changes every tick
		float[] slide = new float[GantryTimeline.STAGES];
		boolean sliding = false;
		if (parts.cols() != null) {
			for (int st = 0; st < GantryTimeline.STAGES; st++) {
				slide[st] = slides(st) ? slideProgress(timing, st, fi) : Float.NaN;
				sliding |= slide[st] > 0f && slide[st] < 1f;
			}
		}
		String sig = hot || sliding ? "t" + fi : "c" + t.countAtOrBefore(fi);
		ResourceLocation got = t.bySignature.get(sig);
		if (got != null) {
			return got;
		}
		NativeImage img = new NativeImage(parts.w(), parts.h(), true);
		img.copyFrom(src);
		for (int i = 0; i < t.appear.length; i++) {
			float a = t.appear[i];
			if (Float.isNaN(a)) {
				continue;
			}
			int x = i % parts.w();
			int y = i / parts.w();
			int c = parts.col() == null ? -1 : parts.col()[i];
			if (c >= 0 && !Float.isNaN(slide[parts.stage()[i]])) {
				float p = slide[parts.stage()[i]];
				int[] strip = parts.cols()[c];
				int n = strip.length, on = Math.round(p * n), j = parts.row()[i];
				if (j >= on) {
					img.setPixelRGBA(x, y, 0);
				} else if (on < n) {
					int from = strip[j + n - on];
					img.setPixelRGBA(x, y, src.getPixelRGBA(from % parts.w(), from / parts.w()));
				}
				continue;
			}
			if (fi < a) {
				img.setPixelRGBA(x, y, 0);
				continue;
			}
			int orig = src.getPixelRGBA(x, y);
			if (!glow || ((orig >>> 24) & 0xFF) == 0 || timing.whole(parts.stage()[i])) {
				continue;
			}
			float age = fi - a;
			if (age < 1f) {
				img.setPixelRGBA(x, y, IronManAssemblyReveal.argbToAbgr(SEAM_HOT));
			} else if (age < GLOW_TICKS) {
				img.setPixelRGBA(x, y, IronManAssemblyReveal.blendAbgr(orig, IronManAssemblyReveal.argbToAbgr(SEAM_CYAN),
						age < 2f ? 0.6f : 0.3f));
			}
		}
		ResourceLocation id = register(bit + "_" + timing.key() + "_" + sig, img);
		t.bySignature.put(sig, id);
		return id;
	}

	private static ResourceLocation register(String tag, NativeImage img) {
		ResourceLocation id = ProjectHeroMod.id("dynamic/ironman_gantry/" + (made++) + "_" + tag.replaceAll("[^a-z0-9_]", "_"));
		Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(img));
		return id;
	}

	private static Timed timed(ResourceLocation geometry, ResourceLocation base, int bit, Timing timing) {
		String key = geometry + "|" + base + "|" + bit + "|" + timing.key();
		Timed t = TIMED.get(key);
		if (t != null) {
			return t;
		}
		Parts parts = parts(geometry, base, bit, timing.scheme());
		if (parts == null) {
			return null;
		}
		float[] appear = new float[parts.stage().length];
		for (int i = 0; i < appear.length; i++) {
			int s = parts.stage()[i];
			appear[i] = s < 0 ? Float.NaN : timing.appear(s, parts.k()[i]);
		}
		t = new Timed(appear);
		TIMED.put(key, t);
		return t;
	}

	// ---------------- geometry -> per-texel stage ----------------

	private static Parts parts(ResourceLocation geometry, ResourceLocation base, int bit, int scheme) {
		String key = geometry + "|" + base + "|" + bit + (scheme == S_GANTRY ? "" : "|s" + scheme);
		if (PARTS.containsKey(key)) {
			return PARTS.get(key);
		}
		String srcKey = geometry + "|" + base + "|" + bit;
		Parts parts = null;
		Minecraft mc = Minecraft.getInstance();
		Optional<Resource> texRes = mc.getResourceManager().getResource(base);
		Optional<Resource> geoRes = mc.getResourceManager().getResource(geometry);
		if (texRes.isPresent() && geoRes.isPresent()) {
			try (InputStream in = texRes.get().open();
					Reader reader = new InputStreamReader(geoRes.get().open(), StandardCharsets.UTF_8)) {
				NativeImage src = NativeImage.read(in);
				JsonObject geo = JsonParser.parseReader(reader).getAsJsonObject();
				List<IronManAssemblyReveal.Sample> samples = new ArrayList<>();
				IronManAssemblyReveal.collect(geo, src.getWidth(), src.getHeight(), bit, samples);
				parts = classify(samples, src.getWidth(), src.getHeight(), bit, scheme);
				NativeImage old = SOURCES.put(srcKey, src);
				if (old != null) {
					old.close();
				}
			} catch (Exception e) {
				ProjectHeroMod.LOGGER.warn("[ProjectHero] could not build the Stark Gantry parts for {}: {}", base, e.toString());
			}
		}
		PARTS.put(key, parts);
		return parts;
	}

	/** Every texel's stage + build position; a texel used twice goes with the later stage (nothing shows early). */
	static Parts classify(List<IronManAssemblyReveal.Sample> samples, int w, int h, int bit, int scheme) {
		byte[] stage = new byte[w * h];
		float[] k = new float[w * h];
		Arrays.fill(stage, (byte) -1);
		// v0.15.15: in the retract the raised faceplate goes first of the helmet -- its texels (some shared with the helmet
		// shell's front, which is not drawn while it is up) keep the faceplate's early time whatever else samples them
		boolean[] faceplate = new boolean[w * h];
		for (IronManAssemblyReveal.Sample s : samples) {
			float[] sk = scheme == S_RETRACT ? retractStageOf(s, bit)
					: scheme == S_MK5 ? mk5StageOf(s.bone(), s.cube(), s.pos().y, s.pos().z, s.index(), bit)
					: scheme == S_PORTABLE_CHEST
							? chestOutStageOf(s.bone(), s.cube(), s.pos().x, s.pos().y, s.pos().z, s.index(), bit)
					: portableScheme(scheme)
							? portableStageOf(s.bone(), s.cube(), s.pos().y, s.index(), bit, scheme == S_PORTABLE_CLIMB)
					: stageOf(s.bone(), s.cube(), s.pos().y, s.index(), bit);
			int st = (int) sk[0];
			int i = s.index();
			if (scheme == S_RETRACT && "faceplate".equals(s.bone())) {
				if (!faceplate[i] || sk[1] < k[i]) {
					stage[i] = (byte) st;
					k[i] = sk[1];
				}
				faceplate[i] = true;
				continue;
			}
			if (faceplate[i]) {
				continue;
			}
			if (stage[i] < 0 || st > stage[i] || st == stage[i] && sk[1] > k[i]) {
				stage[i] = (byte) st;
				k[i] = sk[1];
			}
		}
		if (!gantryStages(scheme)) {
			return new Parts(w, h, stage, k);
		}
		// v0.16.7: the slide columns -- base texels of the slide stages, grouped by bone + their spot round the plate
		Map<String, List<float[]>> byCol = new HashMap<>();
		for (IronManAssemblyReveal.Sample s : samples) {
			int i = s.index();
			if (s.cube() != 0 || !slides(stage[i])) {
				continue;
			}
			String key = s.bone() + "|" + Math.round(s.pos().x * 4f) + "|" + Math.round(s.pos().z * 4f);
			byCol.computeIfAbsent(key, x -> new ArrayList<>()).add(new float[] { i, fromSeam(stage[i], s.pos().y) });
		}
		int[] col = new int[w * h], row = new int[w * h];
		Arrays.fill(col, -1);
		List<int[]> cols = new ArrayList<>();
		for (List<float[]> c : byCol.values()) {
			c.sort((a, b) -> Float.compare(a[1], b[1]));
			int[] ids = c.stream().mapToInt(a -> (int) a[0]).distinct().filter(i -> col[i] < 0).toArray();
			if (ids.length == 0) {
				continue;
			}
			for (int j = 0; j < ids.length; j++) {
				col[ids[j]] = cols.size();
				row[ids[j]] = j;
			}
			cols.add(ids);
		}
		return new Parts(w, h, stage, k, col, row, cols.toArray(new int[0][]));
	}

	/** {stage, k} of a texel of {@code bone}'s cube {@code cube} at rest height {@code y} (model pixels). */
	static float[] stageOf(String bone, int cube, float y, int texel, int bit) {
		float scatter = IronManAssemblyPlan.hash("gantry", texel);
		boolean right = bone.startsWith("right_");
		switch (bit) {
			case GantryTimeline.HEAD:
				if (IronManAssemblyPlan.DOME_CUBE.equals(bone)) {
					// v0.17.7 (user): the Hydro's glass dome -- its own part, carried on after the faceplate
					return new float[] { GantryTimeline.DOME, IronManAssemblyPlan.domeOrder(y, scatter) };
				}
				return new float[] { "faceplate".equals(bone) ? GantryTimeline.FACEPLATE : GantryTimeline.HELMET, 0f };
			case GantryTimeline.CHEST:
				if (bone.contains("gauntlet") || bone.contains("upper_arm") || bone.contains("shoulder") || bone.contains("blade")) {
					if (bone.contains("gauntlet") || bone.contains("blade") || cube == 0 && y < 17f) {
						return new float[] { right ? GantryTimeline.R_GAUNTLET : GantryTimeline.L_GAUNTLET, 0f };
					}
					if (cube == 0) {
						return new float[] { right ? GantryTimeline.R_ARM : GantryTimeline.L_ARM, mix((y - 17f) / 7.5f, scatter, 0.08f) };
					}
					return new float[] { right ? GantryTimeline.R_SLEEVE : GantryTimeline.L_SLEEVE, mix((y - 11.5f) / 13f, scatter, 0.22f) };
				}
				if (cube == 0) {
					return y >= 18f ? new float[] { GantryTimeline.TORSO_TOP, 0f }
							: new float[] { GantryTimeline.TORSO_BOTTOM, mix((18f - y) / 6.5f, scatter, 0.08f) };
				}
				return new float[] { GantryTimeline.JACKET, mix((24.5f - y) / 13f, scatter, 0.22f) };
			case GantryTimeline.LEGS:
				if (cube == 0) {
					return y >= 8f ? new float[] { GantryTimeline.THIGH_TOP, 0f }
							: new float[] { GantryTimeline.THIGH_BOTTOM, mix((8f - y) / 4.4f, scatter, 0.08f) };
				}
				return new float[] { GantryTimeline.PANTS, mix((12.75f - y) / 13.5f, scatter, 0.22f) };
			default:
				if (cube == 0) {
					return new float[] { right ? GantryTimeline.R_BOOT : GantryTimeline.L_BOOT, 0f };
				}
				return new float[] { GantryTimeline.PANTS, mix((12.75f - y) / 13.5f, scatter, 0.22f) };
		}
	}

	/**
	 * v0.15.8: {stage, k} of a texel in the Mark 5 scheme ({@link IronManMk5Suitcase} stages): the chest top half whole,
	 * the rest of the chest down from it and its outer layer top-down; the arms (base and sleeve, gauntlets included)
	 * from the shoulder (y 24) down to the hand (y 12); legs and boots from the top of the thigh (y 12) to the sole (y 0);
	 * the helmet up the back of the neck (z +4), over the top and down the front (z -4); the faceplate top-down.
	 */
	static float[] mk5StageOf(String bone, int cube, float y, float z, int texel, int bit) {
		float scatter = IronManAssemblyPlan.hash("mk5", texel);
		switch (bit) {
			case GantryTimeline.HEAD:
				if ("faceplate".equals(bone)) {
					return new float[] { IronManMk5Suitcase.S_FACEPLATE, mix((32f - y) / 8f, scatter, 0.06f) };
				}
				return new float[] { IronManMk5Suitcase.S_HELMET, mix(((y - 24f) + (4f - z)) / 16f, scatter, 0.08f) };
			case GantryTimeline.CHEST:
				if (bone.contains("gauntlet") || bone.contains("upper_arm") || bone.contains("shoulder") || bone.contains("blade")) {
					return new float[] { IronManMk5Suitcase.S_ARMS, mix((24f - y) / 12f, scatter, cube == 0 ? 0.08f : 0.2f) };
				}
				if (cube == 0) {
					return y >= 18f ? new float[] { IronManMk5Suitcase.S_CHEST_TOP, 0f }
							: new float[] { IronManMk5Suitcase.S_CHEST, 0.55f * mix((18f - y) / 6.5f, scatter, 0.08f) };
				}
				return new float[] { IronManMk5Suitcase.S_CHEST, 0.35f + 0.65f * mix((24.5f - y) / 13f, scatter, 0.22f) };
			default:
				return new float[] { IronManMk5Suitcase.S_LEGS, mix((12.5f - y) / 12.5f, scatter, cube == 0 ? 0.08f : 0.2f) };
		}
	}

	/**
	 * v0.16.7 (user) Era II: {stage, k} of a texel in a portable form -- the gantry's stage ({@link #stageOf}); the slide
	 * stages keep their seam order, every other stage builds up the body ({@code climb}: the boots from the soles, the
	 * trousers from the ankles, the helmet from the jaw) or down it, with a little scatter so it reads texel by texel.
	 */
	static float[] portableStageOf(String bone, int cube, float y, int texel, int bit, boolean climb) {
		float[] g = stageOf(bone, cube, y, texel, bit);
		int st = (int) g[0];
		if (slides(st)) {
			return g;
		}
		float lo, hi;
		switch (st) {
			case GantryTimeline.HELMET, GantryTimeline.FACEPLATE, GantryTimeline.DOME -> { lo = 24f; hi = 32.5f; }
			case GantryTimeline.R_GAUNTLET, GantryTimeline.L_GAUNTLET -> { lo = 11.5f; hi = 17f; }
			case GantryTimeline.R_SLEEVE, GantryTimeline.L_SLEEVE, GantryTimeline.JACKET -> { lo = 11.5f; hi = 24.5f; }
			case GantryTimeline.TORSO_TOP -> { lo = 18f; hi = 24.5f; }
			case GantryTimeline.THIGH_TOP -> { lo = 8f; hi = 12.5f; }
			case GantryTimeline.R_BOOT, GantryTimeline.L_BOOT -> { lo = -0.5f; hi = 5f; }
			default -> { lo = -0.5f; hi = 12.75f; } // the trouser / boot-shaft outer layer
		}
		float k = (y - lo) / (hi - lo);
		return new float[] { st, mix(climb ? k : 1f - k, IronManAssemblyPlan.hash("portable", texel), 0.15f) };
	}

	/**
	 * v0.17.7 (user) the Mk III attache, round 2 ("make it so that when putting on the armour the suit starts unfolding from
	 * the chest ... and do the same for the reverse"): {stage, k} of a texel -- the gantry's stage ({@link #stageOf}), but
	 * every texel builds (no slide plates) in order out from the arc reactor: the torso radially from the chest plate
	 * (front centre, y 20) to the back corners, the arms (base, sleeve, gauntlet) from the shoulder to the fingers, the legs,
	 * trousers and boots from the hips to the soles, the helmet up from the neck (the back a touch before the face) and the
	 * faceplate down from the brow. The fold plays the same frames backwards, so the extremities go first and the chest last.
	 */
	static float[] chestOutStageOf(String bone, int cube, float x, float y, float z, int texel, int bit) {
		float[] g = stageOf(bone, cube, y, texel, bit);
		int st = (int) g[0];
		float k;
		switch (st) {
			case GantryTimeline.FACEPLATE -> k = (32.5f - y) / 8.5f;
			case GantryTimeline.HELMET, GantryTimeline.DOME -> k = 0.72f * (y - 24f) / 8.5f + 0.28f * (4.5f - z) / 9f;
			case GantryTimeline.R_GAUNTLET, GantryTimeline.L_GAUNTLET -> k = (17f - y) / 5.5f;
			case GantryTimeline.R_ARM, GantryTimeline.L_ARM -> k = (24.5f - y) / 7.5f;
			case GantryTimeline.R_SLEEVE, GantryTimeline.L_SLEEVE -> k = (24.5f - y) / 13f;
			case GantryTimeline.TORSO_TOP, GantryTimeline.TORSO_BOTTOM, GantryTimeline.JACKET -> {
				float dy = y - 20f, dz = z + 2.5f;
				k = (float) Math.sqrt(x * x + 0.8f * dy * dy + 0.7f * dz * dz) / 9.4f;
			}
			case GantryTimeline.THIGH_TOP -> k = (12.5f - y) / 4.5f;
			case GantryTimeline.THIGH_BOTTOM -> k = (8f - y) / 8.5f;
			case GantryTimeline.R_BOOT, GantryTimeline.L_BOOT -> k = (5f - y) / 5.5f;
			default -> k = (12.75f - y) / 13.25f; // the trouser / boot-shaft outer layer, hips down
		}
		return new float[] { st, mix(k, IronManAssemblyPlan.hash("attache", texel), 0.1f) };
	}

	/** v0.15.15: {region, vanishAt} of a texel in the Marks 2-7 retract -- one jitter per 2x2 panel. */
	static float[] retractStageOf(IronManAssemblyReveal.Sample s, int bit) {
		int region = IronManSuitRemoval.region(bit, s.bone());
		float jitter = IronManAssemblyPlan.hash("retract", s.tile());
		if ("faceplate".equals(s.bone())) {
			return new float[] { region, IronManSuitRemoval.faceplateVanishAt(jitter) };
		}
		return new float[] { region, IronManSuitRemoval.vanishAt(region, s.pos().x, s.pos().y, s.pos().z, jitter) };
	}

	private static float mix(float k, float scatter, float amount) {
		k = Math.max(0f, Math.min(1f, k));
		return (1f - amount) * k + amount * scatter;
	}
}
