package com.projecthero.mod.incursion.battleworld;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.cinematic.CinematicScript;
import com.projecthero.mod.cinematic.Cinematics;
import com.projecthero.mod.incursion.latveria.LatveriaScenes.Cut;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: the scenes 15 (The crash), 16 (Battleworld), 18 (The castle door) and 17 (The world returns), in seconds of the approved previews.
 * What plays in more than one place is cut where the preview cuts, and the player is brought there while the screen is dark or white.
 * Pictures: {@code BattleworldFx}.
 */
public final class BattleworldScenes {
	/** The Earths touch; the sources reach the door; it breaks; he rises; the last blow lands, and everything lets go. */
	public static final float HIT = 7.4f, BREAK = 6.5f, RISE = 10.2f, BLOW = 4.6f;
	public static final float[] SOCKETS = { 3.5f, 4.2f, 4.9f };
	public static final Cut CRASH = script("battleworld_crash", 2, 0, 15), WAKE = script("battleworld_wake", 50, 0, 4.2f), SIGHT = script("battleworld_sight", 26, 9.8f, 12), DOOR = script("battleworld_door", 10, 0, 7.7f),
			GOD = script("battleworld_god", 40, 7.7f, 12), RETURN = script("battleworld_beaten", 2, 0, 5.4f), FALLS = script("battleworld_falls", 40, 5.4f, 8.6f), HOME = script("battleworld_home", 40, 8.6f, 15);
	/** A look at each land. */
	public static final Cut[] LANDS = { script("battleworld_city", 26, 4.2f, 5.6f), script("battleworld_frost", 26, 5.6f, 7), script("battleworld_colony", 26, 7, 8.4f), script("battleworld_dead", 26, 8.4f, 9.8f) };

	private BattleworldScenes() {
	}

	private static Cut script(String id, int lead, float from, float to) {
		return CinematicScript.register(new Cut(id, lead, from, to, true, true));
	}

	static void initialize() {
		// the fields register them
	}

	public static List<Cut> all() {
		List<Cut> l = new ArrayList<>(List.of(CRASH, WAKE, SIGHT, DOOR, GOD, RETURN, FALLS, HOME));
		l.addAll(List.of(LANDS));
		return l;
	}

	/** Where somebody stands who is shown land {@code l}: on the way from the castle to its battlefield. */
	static Vec3 look(int epoch, int l) {
		Lands.Site f = Lands.FIELDS[l];
		double k = 236 / Math.hypot(f.x(), f.z());
		int x = (int) Math.round(f.x() * k), z = (int) Math.round(f.z() * k);
		return new Vec3(Lands.originX(epoch) + x + 0.5, Lands.base(l) + 16, z + 0.5);
	}

	/** Which way out of the middle land {@code l} lies: degrees of a player who looks at the castle from there. */
	private static float inward(int l) {
		Lands.Site f = Lands.FIELDS[l];
		return (float) Math.toDegrees(Math.atan2(f.x(), -f.z()));
	}

	/** Scene 16: they wake, see the four lands, and then where they are. {@code after} runs at its end, or as soon as they skip it. */
	static boolean arrival(ServerPlayer p, BattleworldState st, Runnable after) {
		Vec3 focus = new Vec3(Lands.originX(st.epoch), 0, 0), home = p.position();
		int epoch = st.epoch;
		load(p, look(epoch, 0));
		load(p, look(epoch, 1));
		return Cinematics.play(p, WAKE, home, 180, focus, 0, null, new Then(WAKE, after, () -> land(p, epoch, 0, home, focus, after)));
	}

	private static void land(ServerPlayer p, int epoch, int l, Vec3 home, Vec3 focus, Runnable after) {
		load(p, l < 3 ? look(epoch, l + 1) : home);
		load(p, l < 2 ? look(epoch, l + 2) : home);
		Vec3 at = look(epoch, l);
		p.teleportTo(p.serverLevel(), at.x, at.y, at.z, inward(l), 0);
		Cinematics.play(p, LANDS[l], at, inward(l), focus, l, null, new Then(LANDS[l], after, () -> {
			if (l < 3) {
				land(p, epoch, l + 1, home, focus, after);
				return;
			}
			p.teleportTo(p.serverLevel(), home.x, home.y, home.z, 180, 0);
			Cinematics.play(p, SIGHT, home, 180, focus, 0, null, new Then(SIGHT, after, after));
		}));
	}

	private static void load(ServerPlayer p, Vec3 at) {
		ServerLevel level = p.serverLevel();
		BlockPos b = BlockPos.containing(at);
		level.getChunkSource().addRegionTicket(TicketType.PORTAL, new ChunkPos(b), 7, b);
	}

	/** At the end of a scene: {@code next}; when it was skipped: {@code skipped}. */
	private static final class Then implements Cinematics.Director {
		private final Cut cut;
		private final Runnable skipped, next;
		private int at;

		Then(Cut cut, Runnable skipped, Runnable next) {
			this.cut = cut;
			this.skipped = skipped;
			this.next = next;
		}

		@Override
		public void tick(ServerPlayer p, int t) {
			at = t;
		}

		@Override
		public void finish(ServerPlayer p) {
			(at < cut.length - 3 ? skipped : next).run();
		}
	}
}
