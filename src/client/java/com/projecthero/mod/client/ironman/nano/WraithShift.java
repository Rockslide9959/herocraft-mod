package com.projecthero.mod.client.ironman.nano;

import com.mojang.blaze3d.platform.NativeImage;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.fpbody.FirstPersonBody;
import com.projecthero.mod.client.ironman.IronManBattleDamage;
import com.projecthero.mod.client.ironman.IronManSkinSuits;
import com.projecthero.mod.client.ironman.IronManSuitGlowLayer;
import com.projecthero.mod.client.ironman.nano.NanoRig.Part;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.SuitCloak;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.nano.NanoClip;
import com.projecthero.mod.ironman.nano.NanoUnit;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;

import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * v0.18.11 (user, 2026-12-28: "so that it doesnt go back into a chest housing unit, make it so that maybe it dissipates into clothes"): the
 * Mk XII, Tony's first and simplest nanotech. The suit breaks up into small patches of skin pixels that glint red and fade into the wearer's
 * own clothes, from the hands, the feet and the top of the head to the reactor, in 1.5 s; going on is the same the other way round.
 *
 * <p><b>It has to cost nothing.</b> The game draws the suit and the player exactly as it always does, once each; only the pictures they are
 * drawn with change: the suit's with patches missing, and the skin's with the clothes missing where the suit still covers them. All those
 * pictures ({@link #STEPS} per texture) are made a few per tick while the suit is worn or packed, long before they are needed. Nothing is
 * built, sent to the graphics card or worked out during the clip.
 */
public final class WraithShift {
	/** The moments of the clip. */
	private static final int STEPS = 36;
	/** After a patch's turn has come: how long the suit still shows, glinting, and how long the red lasts on the clothes (moments). */
	private static final int GLINT = 2, FADE = 5;
	private static final int RED = 0xFF2A20;
	private static final float[] SUIT_RED = { .28f, .58f }, LIGHT_RED = { .13f, .25f }, CLOTH_RED = { .40f, .24f, .11f };
	/** Pictures made ahead per tick, and textures whose pictures are kept. */
	private static final int PER_TICK = 2, KEPT = 48;
	private static final int SUIT = 0, LIGHT = 1, SKIN = 2, SLIM_SKIN = 3;

	/** Per texel of a 64 x 64 skin: the moment its patch goes (0: no part of a body uses it), for wide and for slim arms. */
	private static final byte[][] TURN = new byte[2][64 * 64];
	/** Is this texel on the second layer, the clothes? */
	private static final boolean[] OUTER = new boolean[64 * 64];
	private static final ResourceLocation WHOLE = ProjectHeroMod.id("textures/armor/" + NanoUnit.SUIT + ".png");
	private static volatile boolean ready;

	private static final Map<String, Frames> FRAMES = new LinkedHashMap<>(16, .75f, true);
	/** Player id -> the clip and how far it has come: the world's clock is set right once a second and may step back a little. */
	private static final Map<Integer, long[]> SEEN = new HashMap<>();
	/** Player id -> the clip's start and the time already heard. */
	private static final Map<Integer, double[]> HEARD = new HashMap<>();
	/** How many of the four pieces have been drawn for nobody: a suit that waits packed since the last game has not been seen in this one. */
	private static int warmed;
	private static int named;

	private WraithShift() {
	}

	// ---------------------------------------------------------------- the clip

	/** Is this player's Mk XII dissolving or forming just now, for all to see? */
	public static boolean running(Player p) {
		return ready && NanoClip.of(p).active() && !p.isInvisible() && !p.isSpectator() && !SuitCloak.hides(p);
	}

	private static float partial() {
		return Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
	}

	/** 0: the whole suit, {@link #STEPS}: nothing of it. */
	private static int step(Player p) {
		NanoClip c = NanoClip.of(p);
		int gone = Math.clamp((int) (c.time(p.level().getGameTime() + (double) partial()) / NanoUnit.SHIFT * STEPS), 0, STEPS);
		long key = c.start() << 2 | c.kind();
		long[] was = SEEN.computeIfAbsent(p.getId(), k -> new long[2]);
		if (was[0] == key && was[1] > gone) {
			gone = (int) was[1];
		}
		was[0] = key;
		was[1] = gone;
		return c.up() ? STEPS - gone : gone;
	}

	/** The helmet's display: dark until the helmet is whole, and from the first moment it goes. */
	public static boolean visorOff(Player p) {
		NanoClip c = NanoClip.of(p);
		return c.active() && !(c.up() && c.time(p.level().getGameTime() + (double) partial()) >= NanoUnit.SHIFT);
	}

	// ---------------------------------------------------------------- the pictures

	/** The picture to draw the worn suit with now. */
	public static ResourceLocation suit(Player p, ResourceLocation whole) {
		return running(p) ? frames(whole, SUIT).at(step(p), whole) : whole;
	}

	/** The same for its lights. */
	public static ResourceLocation light(Player p, ResourceLocation whole) {
		return running(p) ? frames(whole, LIGHT).at(step(p), whole) : whole;
	}

	/** The wearer's skin, without the clothes the suit still covers. */
	public static ResourceLocation skin(AbstractClientPlayer p, ResourceLocation own) {
		return running(p) ? frames(own, IronManSkinSuits.slim(p) ? SLIM_SKIN : SKIN).at(step(p), own) : own;
	}

	private static Frames frames(ResourceLocation of, int kind) {
		return FRAMES.computeIfAbsent(kind + "|" + of, k -> new Frames(of, kind));
	}

	/** All moments of one texture. */
	private static final class Frames {
		private final ResourceLocation of;
		private final int kind, name = named++;
		private final ResourceLocation[] made = new ResourceLocation[STEPS + 1];
		/** ABGR, square. */
		private int @Nullable [] from;
		private int size, count;
		private long again;

		Frames(ResourceLocation of, int kind) {
			this.of = of;
			this.kind = kind;
		}

		boolean finished() {
			return count > STEPS;
		}

		/** This moment's picture; {@code whole} if there is nothing to make it from (yet). */
		ResourceLocation at(int step, ResourceLocation whole) {
			if (made[step] == null && !make(step)) {
				return whole;
			}
			return made[step];
		}

		/** Makes the next picture that is missing; false if it can't just now. */
		boolean next() {
			for (int i = 0; i <= STEPS; i++) {
				if (made[i] == null) {
					return make(i);
				}
			}
			return false;
		}

		private boolean make(int step) {
			if (from == null && !read()) {
				return false;
			}
			if (step == (kind < SKIN ? 0 : STEPS)) { // the whole suit, or only the wearer: as they are
				made[step] = of;
				count++;
				return true;
			}
			byte[] turn = TURN[kind == SLIM_SKIN ? 1 : 0];
			NativeImage image = new NativeImage(size, size, false);
			for (int y = 0; y < size; y++) {
				for (int x = 0; x < size; x++) {
					int at = (y * 64 / size) * 64 + x * 64 / size, c = from[y * size + x];
					image.setPixelRGBA(x, y, kind < SKIN ? worn(c, turn[at], step) : turn[at] == 0 ? c : own(c, step - turn[at], OUTER[at]));
				}
			}
			ResourceLocation id = ProjectHeroMod.id("dynamic/wraith/" + name + "_" + step);
			Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(image));
			made[step] = id;
			count++;
			return true;
		}

		private int worn(int c, int turn, int step) {
			int age = step - (turn == 0 ? STEPS / 2 : turn);
			if (age >= GLINT || step == STEPS) {
				return 0;
			}
			if (age < 0 || kind == SUIT && c >>> 24 == 0) {
				return c;
			}
			return kind == SUIT ? red(c, SUIT_RED[age]) : 0xFF000000 | red(c >>> 24 == 0 ? 0 : c, LIGHT_RED[age]) & 0xFFFFFF;
		}

		private static int own(int c, int age, boolean clothes) {
			if (age < GLINT) {
				return clothes ? 0 : c;
			}
			return age >= FADE || c >>> 24 == 0 ? c : red(c, CLOTH_RED[age - GLINT]);
		}

		private boolean read() {
			long now = net.minecraft.Util.getMillis();
			if (now < again) {
				return false;
			}
			again = now + 250L;
			if (kind >= SKIN) {
				NanoView.Picture skin = NanoView.pixels(of);
				if (skin == null) {
					return false;
				}
				size = Math.min(256, skin.width());
				int[] to = new int[size * size];
				for (int i = 0; i < to.length; i++) {
					to[i] = skin.abgr(i % size * skin.width() / size, i / size * skin.width() / size);
				}
				from = to;
				return true;
			}
			AbstractTexture there = Minecraft.getInstance().getTextureManager().getTexture(of, null);
			if (there instanceof DynamicTexture d && d.getPixels() != null) { // a battered suit's
				return take(d.getPixels());
			}
			try (InputStream in = Minecraft.getInstance().getResourceManager().open(of); NativeImage image = NativeImage.read(in)) {
				return take(image);
			} catch (IOException e) {
				return false; // then the suit simply stays, and goes at the end
			}
		}

		private boolean take(NativeImage image) {
			if (image.getWidth() != image.getHeight()) {
				return false;
			}
			size = image.getWidth();
			from = image.getPixelsRGBA();
			return true;
		}

		void release() {
			for (ResourceLocation id : made) {
				if (id != null && id != of) {
					Minecraft.getInstance().getTextureManager().release(id);
				}
			}
		}
	}

	/** An ABGR colour with this much of the glint in it. */
	private static int red(int c, float k) {
		int r = mix(c & 0xFF, RED >> 16 & 0xFF, k), g = mix(c >> 8 & 0xFF, RED >> 8 & 0xFF, k), b = mix(c >> 16 & 0xFF, RED & 0xFF, k);
		return c & 0xFF000000 | b << 16 | g << 8 | r;
	}

	private static int mix(int a, int b, float k) {
		return Math.round(a + (b - a) * k);
	}

	// ---------------------------------------------------------------- once per game

	/** Which patch goes when. Off the render thread when the game starts. */
	static void load() {
		for (int slim = 0; slim < 2; slim++) {
			for (Part p : NanoRig.PARTS) {
				boolean arm = slim == 1 && (p.id() == NanoRig.RARM || p.id() == NanoRig.LARM);
				for (int f = 0; f < 6; f++) {
					boolean squeeze = arm && f != NanoRig.R && f != NanoRig.L;
					int off = !arm ? p.texU(f, false) - p.bu() : f == NanoRig.R ? 0 : f == NanoRig.B ? 11 : f == NanoRig.L || f == NanoRig.D ? 7 : 4;
					for (int i = 0; i < (squeeze ? 3 : p.fw(f)); i++) {
						for (int j = 0; j < p.fh(f); j++) {
							// a slim arm's three pixels lie under the suit's four: the clothes wait for all that covers them
							int turn = squeeze ? Math.max(turn(p, f, i, j), turn(p, f, i + 1, j)) : turn(p, f, i, j);
							int base = (p.texV(f, false) + j) * 64 + p.bu() + off + i, outer = (p.texV(f, true) + j) * 64 + p.ou() + off + i;
							TURN[slim][base] = TURN[slim][outer] = (byte) turn;
							OUTER[outer] = true;
						}
					}
				}
			}
		}
		ready = true;
	}

	/** The ends of the body first, the reactor last; patches of two by two pixels, each with a will of its own. */
	private static int turn(Part p, int f, int i, int j) {
		double[] at = NanoRig.pos(p, f, i + .5, j + .5, 0);
		if (p.id() == NanoRig.BODY && f == NanoRig.F && i >= 2 && i < 6 && j >= 1 && j < 5) {
			return STEPS - GLINT; // the reactor
		}
		double far = switch (p.id()) {
			case NanoRig.HEAD -> .40 + .60 * (at[1] - 24) / 8;
			case NanoRig.BODY -> .40 * Math.sqrt(at[0] * at[0] + (at[1] - 20.5) * (at[1] - 20.5) + (at[2] + 2) * (at[2] + 2)) / 10.2;
			case NanoRig.RARM, NanoRig.LARM -> .40 + .60 * (24 - at[1]) / 12;
			default -> .40 + .60 * (12 - at[1]) / 12;
		};
		double patch = NanoRig.hash(i >> 1, j >> 1, f, p.id()) - .5, pixel = NanoRig.hash(i, j, f + 7, p.id()) - .5;
		double when = NanoRig.cl(1 - far + .20 * patch + .07 * pixel);
		return 1 + (int) Math.round(when * (STEPS - FADE - 1));
	}

	// ---------------------------------------------------------------- each tick

	static void tick(ClientLevel level) {
		if (!ready) {
			return;
		}
		int left = PER_TICK;
		for (AbstractClientPlayer p : level.players()) {
			NanoClip c = NanoClip.of(p);
			if (!c.active()) {
				SEEN.remove(p.getId());
				HEARD.remove(p.getId());
				if (c.unit() || NanoUnit.SUIT.equals(IronManArmor.wornSuitId(p))) {
					left = ahead(p, left);
				}
				continue;
			}
			double now = c.time(p.level().getGameTime());
			double[] was = HEARD.get(p.getId());
			if (was == null || was[0] != c.start()) {
				was = new double[] { c.start(), Math.max(0, now - .1) - 1e-3 };
				HEARD.put(p.getId(), was);
			}
			if (now > was[1]) {
				if (!p.isInvisible() && (p == Minecraft.getInstance().player || !SuitCloak.hides(p))) { // a cloaked suit gives nothing away to others
					NanoSounds.shift(p, c.up(), (float) was[1], (float) now, c.rush() != 0L ? 1.12f : 1f);
				}
				was[1] = now;
			}
		}
		if (SEEN.size() + HEARD.size() > 64) {
			SEEN.keySet().removeIf(id -> level.getEntity(id) == null);
			HEARD.keySet().removeIf(id -> level.getEntity(id) == null);
		}
	}

	/** Makes what this player's next clip will need. */
	private static int ahead(AbstractClientPlayer p, int left) {
		if (left <= 0) {
			return 0;
		}
		IronManArmorItem chest = (IronManArmorItem) IronManItems.armor(NanoUnit.SUIT, ArmorItem.Type.CHESTPLATE);
		ResourceLocation glow = IronManSuitGlowLayer.glowmask(NanoUnit.SUIT);
		Frames[] all = { frames(IronManBattleDamage.texture(p, chest, WHOLE), SUIT),
				glow == null ? null : frames(glow, LIGHT), frames(p.getSkin().texture(), IronManSkinSuits.slim(p) ? SLIM_SKIN : SKIN) };
		for (Frames f : all) {
			while (f != null && left > 0 && !f.finished()) {
				if (!f.next()) {
					break;
				}
				left--;
			}
		}
		if (left > 0 && warmed < 4) {
			NanoView.warm(p, NanoUnit.SUIT, WHOLE, warmed++);
		}
		for (Iterator<Frames> old = FRAMES.values().iterator(); FRAMES.size() > KEPT && old.hasNext();) { // the longest unused first
			old.next().release();
			old.remove();
		}
		return left;
	}

	/** No world. */
	static void left() {
		SEEN.clear();
		HEARD.clear();
	}

	/** The world is left, or the resource packs have changed. */
	static void forget() {
		FRAMES.values().forEach(Frames::release);
		FRAMES.clear();
		SEEN.clear();
		HEARD.clear();
	}

	// ---------------------------------------------------------------- the pose

	/** After every other pose: the arms open a little and the head comes up while the suit passes. */
	public static void pose(Player p, HumanoidModel<?> model) {
		if (!running(p) || p.isVisuallySwimming() || p.isFallFlying() || FirstPersonBody.renderingSelf(p)) {
			return;
		}
		float k = (float) Math.sin(Math.PI * step(p) / STEPS);
		model.rightArm.zRot += .20f * k;
		model.leftArm.zRot -= .20f * k;
		model.head.xRot -= .08f * k;
		model.hat.copyFrom(model.head);
	}
}
