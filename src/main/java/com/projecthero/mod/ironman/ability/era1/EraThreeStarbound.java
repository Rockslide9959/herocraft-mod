package com.projecthero.mod.ironman.ability.era1;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.beamclash.BeamClash;
import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManIntegrity;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.OrbitalLanceEntity;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.suit.IronManSuit;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Era III: the Mk XIII STARBOUND's own moves (docs/IRONMAN_ERA3_PLAN.md). The orbital suit: G Star Cutter / Orbital Lance, X Blink
 * (two charges) / Slingshot Point, C tap Star Mark. No height limit; its reactor fills twice as fast in daylight under the open sky and
 * half as fast under a roof, where the lance can't reach either.
 */
public final class EraThreeStarbound {
	public static final String SUIT = EraThree.STARBOUND;
	public static final String CUTTER_ID = "e3mk14_star_cutter";
	public static final String LANCE_ID = "e3mk14_orbital_lance";
	public static final String BLINK_ID = "e3mk14_blink";
	public static final String POINT_ID = "e3mk14_slingshot_point";
	/** The C key's kit move; its tap is the mark. */
	public static final String C_ID = "e3mk14_star_mark";
	public static final String OVERLOAD_ID = "e3mk14_reactor_overload";

	/** Its lasers (Star Cutter, the sentry's shots): {@code IronManAbilityVisuals}. */
	public static final int BEAM_STAR = 41;
	public static final int BEAM_STAR_COLOUR = 0x9FC4FF;

	public static final double CUTTER_RANGE = 14.0;
	public static final float CUTTER_DAMAGE = 24f;
	/** From this far on the right of the aim to this far on the left. */
	public static final double CUTTER_HALF_DEG = 50.0;
	public static final int CUTTER_TICKS = 7;
	public static final float CUTTER_ENERGY = 15f;
	public static final int CUTTER_COOLDOWN_TICKS = 80;

	public static final double LANCE_RANGE = 64.0;
	public static final double LANCE_RADIUS = 3.0;
	public static final float LANCE_DAMAGE = 12f;
	public static final int LANCE_HIT_EVERY = 10;
	public static final int LANCE_TICKS = 120;
	/** How fast it follows the aim, blocks a tick. */
	public static final double LANCE_SPEED = 0.3;
	public static final float LANCE_ENERGY = 70f;
	public static final int LANCE_COOLDOWN_TICKS = 1200;

	public static final double BLINK_BLOCKS = 16.0;
	public static final int BLINK_CHARGES = 2;
	public static final int BLINK_CHARGE_TICKS = 120;
	public static final float BLINK_ENERGY = 14f;

	public static final int POINT_TICKS = 600;
	public static final double POINT_RANGE = 100.0;
	public static final float POINT_ENERGY = 20f;
	public static final int POINT_COOLDOWN_TICKS = 300;

	public static final double MARK_RANGE = 64.0;
	public static final int MARK_TICKS = 240;
	public static final float MARK_FACTOR = 1.15f;
	public static final float MARK_ENERGY = 12f;
	public static final int MARK_COOLDOWN_TICKS = 120;

	public static final float SUN_REGEN = 2f;
	public static final float ROOF_REGEN = 0.5f;

	// Sentry Mode: the high watch
	public static final double WATCH_HEIGHT = 16.0;
	public static final double WATCH_RANGE = 48.0;
	/** Unmarked enemies are shot when they come this near its post. */
	public static final double POST_RANGE = 24.0;
	/** It comes down for its owner when they stand this near its post. */
	public static final double COME_DOWN = 4.0;

	private record Point(ResourceKey<Level> level, Vec3 at, float yaw, float pitch, long until) {
	}

	private static final class S {
		/** When each spent Blink charge is back. */
		final long[] ready = new long[BLINK_CHARGES];
		Point point;
	}

	private static final Map<UUID, S> PLAYERS = new HashMap<>();

	private EraThreeStarbound() {
	}

	static void init() {
		EraOneMk3Moves.tap(CUTTER_ID, (p, suit, m) -> starCutter(p));
		EraOneMk3Moves.tap(LANCE_ID, (p, suit, m) -> orbitalLance(p));
		EraOneMk3Moves.tap(BLINK_ID, (p, suit, m) -> blink(p));
		EraOneMk3Moves.tap(POINT_ID, (p, suit, m) -> slingshot(p, suit));
		EraThreeCommon.registerC(new EraThreeCommon.CKey(SUIT, C_ID, OVERLOAD_ID, C_ID, MARK_COOLDOWN_TICKS, MARK_ENERGY, EraThreeStarbound::starMark));
	}

	static void forget(UUID id) {
		PLAYERS.remove(id);
	}

	static void clear() {
		PLAYERS.clear();
	}

	private static S state(ServerPlayer p) {
		return PLAYERS.computeIfAbsent(p.getUUID(), k -> new S());
	}

	private static void say(ServerPlayer p, ChatFormatting colour, String key, Object... args) {
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.e3mk14." + key, args).withStyle(colour), true);
	}

	public static boolean suited(ServerPlayer p) {
		return EraThreeCommon.wearing(p, SUIT) && !IronManIntegrity.disabled(p, SUIT);
	}

	// ================================================================== G

	private static boolean starCutter(ServerPlayer p) {
		Set<Integer> hit = new HashSet<>();
		for (int i = 0; i < CUTTER_TICKS; i++) {
			double deg = CUTTER_HALF_DEG - 2 * CUTTER_HALF_DEG * i / (CUTTER_TICKS - 1);
			if (i == 0) {
				cut(p, deg, hit);
			} else {
				EraOneMk34Access.later(p, i, w -> cut(w, deg, hit));
			}
		}
		EraOneMk34Access.pose(p, IronManAbilityFx.MK4_HARPOON, 10);
		EraOneMk34Access.sound(p, IronManSounds.REPULSOR_BLAST, 0.9f, 1.6f);
		return true;
	}

	/** One tick of the sweep: the beam at {@code deg} off the aim, and everything between it and the next one. */
	private static void cut(ServerPlayer p, double deg, Set<Integer> hit) {
		if (!suited(p)) {
			return;
		}
		Vec3 look = p.getLookAngle().normalize(), right = EraOneMk34Access.rightOf(p, look);
		double a = Math.toRadians(deg);
		Vec3 dir = look.scale(Math.cos(a)).add(right.scale(Math.sin(a))).normalize();
		Vec3 from = EraOneMk34Access.palm(p), eye = p.getEyePosition();
		BeamClash.report(p, from, dir, CUTTER_RANGE, 1f, BEAM_STAR_COLOUR);
		double len = EraOneMk34Access.wallDistance(p, eye, dir, CUTTER_RANGE);
		EraOneMk34Access.broadcastBeam(p, from, eye.add(dir.scale(len)), BEAM_STAR);
		// as wide as the gap to the next beam, so nothing slips between two of them
		double half = Math.toRadians(CUTTER_HALF_DEG / (CUTTER_TICKS - 1)) + 0.02;
		for (LivingEntity e : EraOneMk34Access.around(p, eye, CUTTER_RANGE + 1)) {
			Vec3 to = EraOneMk34Access.centre(e).subtract(eye);
			double dist = to.length(), side = Math.abs(to.dot(dir.cross(right.cross(look)).normalize()));
			double up = Math.abs(to.dot(right.cross(look).normalize()));
			if (dist > CUTTER_RANGE + e.getBbWidth() / 2 || to.dot(dir) <= 0 || side > dist * Math.sin(half) + e.getBbWidth() / 2
					|| up > 0.6 + e.getBbHeight() / 2 || EraOneMk34Access.wallDistance(p, eye, to.normalize(), dist) < dist - 0.6) {
				continue;
			}
			if (hit.add(e.getId())) {
				EraOneMk34Access.hit(com.projecthero.mod.ironman.PartDamage.arms(p), e, CUTTER_DAMAGE);
				Vec3 c = EraOneMk34Access.centre(e);
				p.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 12, 0.3, 0.3, 0.3, 0.1);
			}
		}
	}

	/** Nothing between {@code at} and the sky. */
	public static boolean skyOver(ServerLevel level, Vec3 at) {
		return EraTwoMk8Moves.openSky(level, BlockPos.containing(at.x, at.y + 0.1, at.z));
	}

	/** The ground under this wearer's aim. */
	public static Vec3 lanceSpot(ServerPlayer p) {
		LivingEntity t = EraOneMk34Access.target(p, LANCE_RANGE);
		return t != null ? EraOneMk34Access.groundAt(p, t.position().add(0, 0.5, 0)) : EraOneMk34Access.groundAt(p, EraOneMk34Access.aimPoint(p, LANCE_RANGE));
	}

	private static boolean orbitalLance(ServerPlayer p) {
		Vec3 at = lanceSpot(p);
		if (at == null || !skyOver(p.serverLevel(), at)) {
			say(p, ChatFormatting.GOLD, "no_sky");
			return false;
		}
		OrbitalLanceEntity.call(p, at);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK4_SONAR, 20);
		EraOneMk34Access.soundAt(p.serverLevel(), at, SoundEvents.BEACON_ACTIVATE, 1.8f, 0.6f);
		EraOneMk34Access.soundAt(p.serverLevel(), at, SoundEvents.LIGHTNING_BOLT_IMPACT, 1.0f, 0.7f);
		return true;
	}

	// ================================================================== X

	/** Blink charges ready now. */
	public static int charges(ServerPlayer p) {
		S s = PLAYERS.get(p.getUUID());
		if (s == null) {
			return BLINK_CHARGES;
		}
		int n = 0;
		for (long r : s.ready) {
			n += r <= p.level().getGameTime() ? 1 : 0;
		}
		return n;
	}

	private static void flash(ServerPlayer p, Vec3 feet) {
		p.serverLevel().sendParticles(ParticleTypes.END_ROD, feet.x, feet.y + 1, feet.z, 22, 0.25, 0.6, 0.25, 0.06);
		p.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, feet.x, feet.y + 1, feet.z, 18, 0.3, 0.6, 0.3, 0.2);
	}

	private static void jump(ServerPlayer p, Vec3 to, float yaw, float pitch) {
		flash(p, p.position());
		EraOneMk5Moves.slip(p, to, yaw, pitch);
		flash(p, to);
		EraOneMk34Access.soundAt(p.serverLevel(), to, SoundEvents.ILLUSIONER_MIRROR_MOVE, 0.9f, 1.5f);
	}

	private static boolean blink(ServerPlayer p) {
		S s = state(p);
		long now = p.level().getGameTime();
		int slot = -1;
		for (int i = 0; i < s.ready.length; i++) {
			if (s.ready[i] <= now) {
				slot = i;
			}
		}
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle().normalize(), to = null;
		if (slot >= 0) {
			double reach = Math.min(BLINK_BLOCKS, EraOneMk34Access.wallDistance(p, eye, look, BLINK_BLOCKS + 0.5) - 0.4);
			for (double d = reach; d >= 1.5 && to == null; d -= 0.5) {
				to = EraOneMk5Moves.fit(p, eye.add(look.scale(d)).subtract(0, p.getEyeHeight(), 0));
			}
		}
		if (to == null) {
			say(p, ChatFormatting.GOLD, slot < 0 ? "no_charge" : "no_room");
			return false;
		}
		jump(p, to, p.getYRot(), p.getXRot());
		s.ready[slot] = now + BLINK_CHARGE_TICKS;
		if (charges(p) == 0) { // the key counts down to the first one back
			long first = Long.MAX_VALUE;
			for (long r : s.ready) {
				first = Math.min(first, r);
			}
			TonyStark.triggerCooldown(p, SUIT, BLINK_ID, (int) (first - now));
		}
		showCharges(p);
		return true;
	}

	private static void showCharges(ServerPlayer p) {
		int n = charges(p);
		EraThreeCommon.flag(p, SUIT, 3, n > 0 ? (long) n : null);
	}

	/** The first press leaves the point (and pays), the second snaps back to it; the cooldown runs from the snap or when it fades. */
	private static boolean slingshot(ServerPlayer p, IronManSuit suit) {
		S s = state(p);
		long now = p.level().getGameTime();
		if (s.point == null) {
			if (!IronManEraOne.canPayAmount(p, suit, POINT_ENERGY)) {
				return false;
			}
			s.point = new Point(p.level().dimension(), p.position(), p.getYRot(), p.getXRot(), now + POINT_TICKS);
			IronManEraOne.payAmount(p, suit, POINT_ENERGY);
			EraOneMk34Access.sound(p, IronManSounds.SCAN_CHIRP, 0.8f, 1.2f);
			say(p, ChatFormatting.AQUA, "point_set", POINT_TICKS / 20);
			return false;
		}
		Point at = s.point;
		if (at.level != p.level().dimension() || at.at.distanceTo(p.position()) > POINT_RANGE) {
			say(p, ChatFormatting.GOLD, "point_far", (int) POINT_RANGE);
			return false;
		}
		Vec3 to = EraOneMk5Moves.fit(p, at.at);
		if (to == null) {
			say(p, ChatFormatting.GOLD, "no_room");
			return false;
		}
		s.point = null;
		p.setDeltaMovement(Vec3.ZERO);
		jump(p, to, at.yaw, at.pitch);
		TonyStark.triggerCooldown(p, SUIT, POINT_ID, POINT_COOLDOWN_TICKS);
		return false; // paid and timed here
	}

	// ================================================================== C: Star Mark

	private static boolean starMark(ServerPlayer p) {
		LivingEntity t = EraOneMk34Access.target(p, MARK_RANGE);
		if (t == null || !HeroTargets.canHarm(p, t)) {
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.comic.no_target"), true);
			return false;
		}
		EraThreeMarks.mark(p, List.of(t), MARK_TICKS, MARK_FACTOR, false);
		Vec3 c = EraOneMk34Access.centre(t);
		EraOneMk34Access.ring(p.serverLevel(), c.add(0, t.getBbHeight() * 0.5 + 0.4, 0), 0.7, ParticleTypes.END_ROD, 16);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK5_SCAN, IronManAbilityFx.MK5_SCAN_TICKS);
		p.playNotifySound(IronManSounds.SCAN_CHIRP, net.minecraft.sounds.SoundSource.PLAYERS, 0.7f, 1.5f);
		say(p, ChatFormatting.AQUA, "marked", t.getDisplayName());
		return true;
	}

	// ================================================================== passive

	/** Reactor regen: x2 in daylight under the open sky, half under a roof, 1 otherwise (night, rain, space). */
	public static float regenFactor(ServerPlayer p) {
		if (EraTwoMk8Moves.inSunlight(p)) {
			return SUN_REGEN;
		}
		Level l = p.level();
		boolean roof = l.dimensionType().hasCeiling()
				|| l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getBlockX(), p.getBlockZ()) > p.getEyeY() + 0.5;
		return roof ? ROOF_REGEN : 1f;
	}

	static void serverTick(MinecraftServer server) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			tickPlayer(p);
		}
		PLAYERS.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
	}

	private static void tickPlayer(ServerPlayer p) {
		S s = PLAYERS.get(p.getUUID());
		if (!EraThreeCommon.wearing(p, SUIT)) {
			if (s != null) {
				s.point = null;
			}
			return;
		}
		if (p.tickCount % 5 == 0) {
			showCharges(p);
		}
		if (s == null || s.point == null) {
			return;
		}
		if (s.point.until <= p.level().getGameTime()) {
			s.point = null;
			TonyStark.triggerCooldown(p, SUIT, POINT_ID, POINT_COOLDOWN_TICKS);
			say(p, ChatFormatting.GOLD, "point_gone");
		} else if (p.tickCount % 6 == 0 && s.point.level == p.level().dimension()) {
			for (int i = 0; i < 6; i++) { // only you see it
				double a = i * Math.PI / 3 + p.tickCount * 0.05;
				p.serverLevel().sendParticles(p, ParticleTypes.END_ROD, true, s.point.at.x + Mth.cos((float) a) * 0.5, s.point.at.y + 0.2 + i * 0.3, s.point.at.z + Mth.sin((float) a) * 0.5, 1, 0, 0, 0, 0);
			}
		}
	}

	/** Gametests: mock players are not on the server's list, so the test ticks its own. */
	public static void tickForTests(ServerPlayer p) {
		tickPlayer(p);
	}

	/** Gametests: is a Slingshot Point out? */
	public static boolean pointOut(Player p) {
		S s = PLAYERS.get(p.getUUID());
		return s != null && s.point != null;
	}

	// ================================================================== Sentry Mode

	/** The nearest live Star Mark the hovering suit can reach; null = none. */
	public static LivingEntity sentryMark(IronManSentryEntity sentry, ServerPlayer owner, java.util.function.Predicate<LivingEntity> sees) {
		LivingEntity best = null;
		for (LivingEntity e : EraThreeMarks.live(owner)) {
			if (e.level() == sentry.level() && e.distanceTo(sentry) <= WATCH_RANGE && HeroTargets.canHarm(owner, e) && sees.test(e)
					&& (best == null || e.distanceToSqr(sentry) < best.distanceToSqr(sentry))) {
				best = e;
			}
		}
		return best;
	}
}
