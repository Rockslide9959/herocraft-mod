package com.projecthero.mod.ironman.suit;

import org.joml.Matrix3f;
import org.joml.Vector3f;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.HulkbusterHealth;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManSuitUpSounds;
import com.projecthero.mod.ironman.gantry.SuitFilm;
import com.projecthero.mod.ironman.gantry.SuitFilm.Piece;
import com.projecthero.mod.ironman.gantry.SuitFilm.Place;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;

/**
 * v0.18.11 (user: suit-downs and unequips "similar to the new suitups"): armour taken off into the pack does not just vanish. Its
 * plates come loose, run round behind him and fold away against his back, the faceplate first and the boots last. Only a picture: the
 * real stacks are in the pack from the first tick, and he can do anything meanwhile.
 *
 * @param start game time it began (0 = nothing)
 * @param mask  the pieces (bit 0 HEAD .. 3 FEET)
 * @param integrity how whole the suit is, 0..1 (its battle damage)
 */
public record SuitShed(long start, int mask, String suit, float integrity) {
	public static final SuitShed NONE = new SuitShed(0L, 0, "", 1f);
	public static final StreamCodec<RegistryFriendlyByteBuf, SuitShed> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_LONG, SuitShed::start,
			ByteBufCodecs.VAR_INT, SuitShed::mask, ByteBufCodecs.STRING_UTF8, SuitShed::suit, ByteBufCodecs.FLOAT, SuitShed::integrity, SuitShed::new);

	/** Ticks between one armour piece and the next, the spread inside one, and one plate's own way. */
	private static final float STEP = 4f, SPREAD = 5f, TRAVEL = 10f;
	/** A plate comes loose over this share of its way before it goes anywhere. */
	private static final float LOOSE = 0.25f;

	/** Suits with a way off of their own: the nanotech ones and the Hulkbusters. */
	public static boolean fits(String suitId) {
		return suitId != null && !EraFour.nano(suitId) && !"mark_12".equals(suitId) && !"mark_16".equals(suitId) && !HulkbusterHealth.has(suitId)
				&& IronManSuits.byId(suitId) != null && !IronManSuits.byId(suitId).hulkbuster();
	}

	/** {@code mask} of {@code suitId} has just gone from {@code player}'s body into the pack: every viewer sees it go. */
	public static void play(ServerPlayer player, String suitId, int mask) {
		if (mask == 0 || !fits(suitId)) {
			return;
		}
		long now = player.level().getGameTime();
		SuitShed last = player.getAttachedOrElse(ModAttachments.IRON_MAN_SHED, NONE);
		if (last.suit.equals(suitId) && now - last.start < 2) {
			mask |= last.mask;
		}
		player.setAttached(ModAttachments.IRON_MAN_SHED, new SuitShed(now, mask, suitId,
				SuitFilm.clamp(IronManEnergy.integrity(player, suitId) / Math.max(1f, IronManEnergy.maxIntegrity(suitId)))));
		IronManSuitUpSounds.play(player, IronManSuitUpSounds.UNLOCK, 0.6f, 1.1f);
		IronManSuitUpSounds.play(player, IronManSuitUpSounds.SLIDE, 0.6f, 1.0f);
	}

	/** Ticks until everything is away. */
	public float total() {
		return STEP * Math.max(0, Integer.bitCount(mask) - 1) + SPREAD + TRAVEL;
	}

	// ---------------- the pieces

	private static final class Plate extends Piece {
		/** The way it comes off (outward), and its place in the order of its armour piece (0..1). */
		final Vector3f out;
		final float order;

		Plate(String name, int part, float order, float ox, float oy, float oz, float x0, float x1, float y0, float y1, float z0, float z1) {
			super(name, part, x0, x1, y0, y1, z0, z1);
			this.order = order;
			this.out = new Vector3f(ox, oy, oz);
		}
	}

	private static final Piece[][] PIECES = new Piece[SuitFilm.FACE + 1][];

	static {
		java.util.List<Piece> l = new java.util.ArrayList<>();
		l.add(new Plate("dome", SuitFilm.DOME, 0f, 0, 1, 0, -5, 5, 23.4f, 33, -5, 5));
		l.add(new Plate("face", SuitFilm.FACE, 0f, 0, 0.3f, -1, -4, 4, 24, 32, -4.6f, -4));
		l.add(new Plate("helmBack", SuitFilm.HEAD, 1f, 0, 0, 1, -4, 4, 24, 32, 1, 4));
		for (int s = 1; s >= -1; s -= 2) {
			String k = s > 0 ? "R" : "L";
			float late = s > 0 ? 0f : 0.12f;
			int arm = s > 0 ? SuitFilm.R_ARM : SuitFilm.L_ARM, leg = s > 0 ? SuitFilm.R_LEG : SuitFilm.L_LEG, boot = s > 0 ? SuitFilm.R_BOOT : SuitFilm.L_BOOT;
			l.add(new Plate("helm" + k, SuitFilm.HEAD, 0.5f + late, s, 0, 0, 0, 4 * s, 24, 32, -4, 1));
			l.add(new Plate("chest" + k, SuitFilm.BODY, 0.1f + late, 0.3f * s, 0, -1, 0, 4 * s, 18, 24, -2, 0));
			l.add(new Plate("belly" + k, SuitFilm.BODY, 0.3f + late, 0.3f * s, 0, -1, 0, 4 * s, 12, 18, -2, 0));
			l.add(new Plate("back" + k, SuitFilm.BODY, 0.85f + late, 0, 0, 1, 0, 4 * s, 18, 24, 0, 2));
			l.add(new Plate("loin" + k, SuitFilm.BODY, 0.7f + late, 0, 0, 1, 0, 4 * s, 12, 18, 0, 2));
			for (int i = 0; i < 4; i++) { // from the hand up
				l.add(new Plate("arm" + i + k, arm, 0.2f * i + late, s, 0, i % 2 == 0 ? -0.3f : 0.3f, 4 * s, 8 * s, 12 + 3 * i, 15 + 3 * i, -2, 2));
			}
			for (int i = 0; i < 2; i++) {
				l.add(new Plate("thigh" + i + k, leg, 0.35f * i + late, 0.3f * s, 0, -1, s * -0.1f, s * 3.9f, 8 - 4 * i, 12 - 4 * i, -2, 0));
				l.add(new Plate("ham" + i + k, leg, 0.5f + 0.35f * i + late, 0.3f * s, 0, 1, s * -0.1f, s * 3.9f, 8 - 4 * i, 12 - 4 * i, 0, 2));
			}
			l.add(new Plate("bootF" + k, boot, 0.2f + late, 0.3f * s, 0, -1, s * -0.1f, s * 3.9f, 0, 4, -2, 0));
			l.add(new Plate("bootB" + k, boot, 0.6f + late, 0.3f * s, 0, 1, s * -0.1f, s * 3.9f, 0, 4, 0, 2));
		}
		for (int part = 0; part < PIECES.length; part++) {
			int p = part;
			PIECES[part] = l.stream().filter(x -> x.part == p).toArray(Piece[]::new);
		}
	}

	/** The film {@code age} ticks in; {@code key}: how the wearer stands right now ({@link IronManSuitPoses} layout). */
	public record Moment(SuitShed shed, float age, float[] key) implements SuitFilm.Frame {
		@Override
		public Piece[] pieces(int part) {
			return PIECES[part];
		}

		@Override
		public void place(Piece piece, Place out) {
			Plate p = (Plate) piece;
			int before = Integer.bitCount(shed.mask & (1 << p.slot()) - 1);
			float u = SuitFilm.clamp((age - STEP * before - SPREAD * Math.min(1f, p.order)) / TRAVEL);
			if (u <= 0f) {
				out.home();
				return;
			}
			if (u >= 1f) {
				out.gone();
				return;
			}
			Matrix3f limb = SuitFilm.limb(p.part, key);
			Vector3f from = SuitFilm.on(p.part, p.c, limb);
			// it comes loose, outward
			from.add(limb.transform(new Vector3f(p.out)).normalize().mul(1.6f * SuitFilm.ss(0f, LOOSE, u)));
			// then round him on its own side, never through him, and flat into his back
			float v = SuitFilm.ss(LOOSE * 0.6f, 1f, u);
			float side = p.c.x >= 0f ? 1f : -1f;
			float a0 = (float) Math.atan2(from.x * side, -from.z), a = a0 + ((float) Math.PI - a0) * v;
			float r0 = (float) Math.hypot(from.x, from.z), r = SuitFilm.mix(r0, 1.2f, v) + (float) Math.sin(v * Math.PI) * Math.max(0f, 9.5f - 0.5f * r0);
			Vector3f at = new Vector3f(side * r * (float) Math.sin(a), SuitFilm.mix(from.y, 18f, SuitFilm.ss(0f, 0.85f, v)), -r * (float) Math.cos(a));
			out.loose(p, at, new Matrix3f().rotateY(-side * (a - a0)).mul(limb));
			float k = SuitFilm.mix(1f, 0.3f, SuitFilm.ss(0.35f, 0.95f, v));
			out.m.translate(p.c.x / 16f, p.c.y / 16f, p.c.z / 16f).scale(k).translate(-p.c.x / 16f, -p.c.y / 16f, -p.c.z / 16f);
		}
	}
}
