package com.projecthero.mod.shangchi.temple;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.shangchi.RingColour;
import com.projecthero.mod.shangchi.ShangChi;
import com.projecthero.mod.shangchi.network.MasterScenePayload;
import com.projecthero.mod.shangchi.network.MasterSkipPayload;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Shang-Chi: the cutscenes of the Temple Master's fight, the server's part. It says which one plays, where and with whom, keeps everyone
 * where the scene ends (nothing hurts them, {@link TempleMaster#scene}), and lets them skip one they have seen when all of them want to. The picture
 * is the client's alone; the fight only waits so long. Nothing here is static: a {@link Show} belongs to its master.
 */
public final class MasterScenes {
	/** The change into phase 1..5 is that number. */
	public static final int VICTORY = 6;
	/** The one with the falling pieces, in seconds when all of it is shown. */
	public static final double PLATFORM = 13.4;
	/** The others, in ticks; and when the third is only sky, so that they can change worlds. */
	private static final int[] TICKS = { 0, 208, 252, 348, 490, 268, 410 };
	static final int SKY = 184;
	/** A client may need so long before it can show the first picture. */
	private static final int SLACK = 10;
	/** For the tests: who gets them without a client of their own. */
	public static UUID always;

	private MasterScenes() {
	}

	/** Which seconds of the fifth are left out if only {@code left} pieces are still up beside the middle one. */
	public static double[] cut(int left) {
		return left >= 4 ? new double[] { 0, 0 } : left == 3 ? new double[] { 1.95, 3.15 } : left == 2 ? new double[] { 1.95, 4.45 } : new double[] { 1.6, 4.45 };
	}

	/** The piece he jumps off in it. */
	public static int last(int alive) {
		alive &= MasterArena.ALL & ~1;
		return (alive & 2) != 0 || alive == 0 ? 1 : Integer.numberOfTrailingZeros(alive);
	}

	/** One that plays now. */
	static final class Show {
		final int scene;
		/** When it is over, in ticks of his. */
		int ticks;
		final Vec3 middle;
		final float turn;
		private final Set<UUID> skip = new HashSet<>(), watch = new HashSet<>();
		private final List<Vec3> marks = new ArrayList<>();
		private Vec3 look;
		boolean skipped;

		private Show(int scene, int ticks, Vec3 middle, float turn) {
			this.scene = scene;
			this.ticks = ticks;
			this.middle = middle;
			this.turn = turn;
		}

		private Vec3 at(double x, double y, double z) {
			return new Vec3(x, y, z).yRot(turn).add(middle);
		}
	}

	private static boolean sees(ServerPlayer p) {
		return p.getUUID().equals(always) || ServerPlayNetworking.canSend(p, MasterScenePayload.TYPE);
	}

	/** Scene {@code to} begins ({@code on}: the second half of the third, in the other world). Null if there is nobody to see it: then he changes as he would without. */
	static Show begin(TempleMaster m, int to, List<ServerPlayer> all, boolean on) {
		if (all.isEmpty() || !all.stream().allMatch(MasterScenes::sees)) {
			return null;
		}
		Vec3 mid = m.middle(), d = m.pedestal().equals(net.minecraft.core.BlockPos.ZERO) ? new Vec3(0, 0, 1) : Vec3.atBottomCenterOf(m.pedestal()).subtract(mid);
		float turn = Math.abs(d.x) > Math.abs(d.z) ? d.x > 0 ? Mth.HALF_PI : -Mth.HALF_PI : d.z >= 0 ? 0 : Mth.PI;
		int alive = m.alive(), ticks = TICKS[to] + SLACK;
		if (to == 5) {
			double[] c = cut(Integer.bitCount(alive & ~1));
			ticks -= (int) Math.round((c[1] - c[0]) * 20);
		}
		Show s = new Show(to, on ? ticks - SKY : ticks, mid, turn);
		// where they are when it ends
		Vec3 him = Vec3.ZERO;
		for (int i = 0; i < all.size(); i++) {
			double side = (i % 2 == 0 ? 1 : -1) * ((i + 1) / 2) * 2.0;
			switch (to) {
				case 1 -> {
					him = new Vec3(0, 0, 2.6);
					s.marks.add(s.at(side, 0, i == 0 ? -2.6 : -3.2));
				}
				case 2 -> s.marks.add(s.at(0.4 + side, 0, -4.2));
				case 3 -> {
					double z = on ? MasterArena.cliff() : -7.1;
					him = new Vec3(on ? 0.3 : 0, 0, on ? z + 13 : 0);
					s.marks.add(s.at(side, 0, z + 2.6));
				}
				case 4 -> s.marks.add(s.at(1.2 + side, 0, 9.2));
				case 5 -> {
					Vec3 e = MasterArena.piece(Vec3.ZERO, last(alive)).multiply(1, 0, 1).normalize(), f = new Vec3(-e.z, 0, e.x), p = e.scale(-5.2).add(f.scale(1.2 + side));
					him = e.scale(3.4).subtract(f.scale(0.4));
					s.marks.add(s.at(p.x, 0, p.z));
				}
				default -> {
					him = new Vec3(1.35, 0, -0.1);
					s.marks.add(s.at(-1.35 - 0.5 * i, 0, 0.4 + side));
				}
			}
		}
		s.look = s.at(him.x, him.y, him.z);
		m.placeFor(s.look, s.marks.getFirst());
		List<Integer> ids = all.stream().map(ServerPlayer::getId).toList();
		for (int i = 0; i < all.size(); i++) {
			ServerPlayer p = all.get(i);
			s.watch.add(p.getUUID());
			p.stopRiding();
			put(p, s, i);
			if (ServerPlayNetworking.canSend(p, MasterScenePayload.TYPE)) {
				ServerPlayNetworking.send(p, new MasterScenePayload(to, m.getId(), mid, turn, to == VICTORY ? colour(p) : to == 5 ? alive : on ? -1 : 0, seen(p, to), ids));
			}
		}
		return s;
	}

	private static void put(ServerPlayer p, Show s, int i) {
		Vec3 at = s.marks.get(Math.min(i, s.marks.size() - 1)), d = s.look.subtract(at);
		p.teleportTo(p.serverLevel(), at.x, at.y, at.z, (float) Math.toDegrees(Mth.atan2(-d.x, d.z)), 0);
		p.setDeltaMovement(Vec3.ZERO);
		p.hurtMarked = true;
		p.resetFallDistance();
	}

	/** Every tick of it: nobody walks away. */
	static void hold(Show s, List<ServerPlayer> all) {
		for (int i = 0; i < all.size(); i++) {
			ServerPlayer p = all.get(i);
			if (s.watch.contains(p.getUUID()) && p.position().distanceToSqr(s.marks.get(Math.min(i, s.marks.size() - 1))) > 0.36) {
				put(p, s, i);
			}
		}
		if (!s.skipped && !all.isEmpty() && all.stream().allMatch(p -> s.skip.contains(p.getUUID()) || !s.watch.contains(p.getUUID()))) {
			s.skipped = true;
			for (ServerPlayer p : all) {
				stop(p);
			}
		}
	}

	/** It has been seen to its end. */
	static void over(Show s, List<ServerPlayer> all) {
		for (ServerPlayer p : all) {
			if (s.watch.contains(p.getUUID()) && !seen(p, s.scene)) {
				ShangChi.sawScene(p, s.scene);
			}
		}
	}

	private static boolean seen(ServerPlayer p, int scene) {
		return ShangChi.peek(p) != null && (ShangChi.peek(p).scenes >> scene & 1) != 0;
	}

	/** Their screen is their own again. */
	static void stop(ServerPlayer p) {
		if (p.connection != null && ServerPlayNetworking.canSend(p, MasterScenePayload.TYPE)) {
			ServerPlayNetworking.send(p, new MasterScenePayload(0, 0, Vec3.ZERO, 0, 0, false, List.of()));
		}
	}

	/** {@code p} wants to skip it: only one they have seen, and only with everybody else. */
	public static void skip(ServerPlayer p, MasterSkipPayload q) {
		if (p.level().getEntity(q.master()) instanceof TempleMaster m && m.show() != null && m.show().watch.contains(p.getUUID()) && seen(p, m.show().scene)) {
			m.show().skip.add(p.getUUID());
		}
	}

	/** The colour their rings will light up in: one they picked before, else any. It is theirs from now on. */
	private static int colour(ServerPlayer p) {
		int c = RingColour.of(p);
		if (c == RingColour.ORANGE && !ShangChi.hasRings(p)) {
			c = RingColour.COLOURS[1 + p.getRandom().nextInt(RingColour.COLOURS.length - 1)];
			ShangChi.firstColour(p, c);
		}
		return c;
	}
}
