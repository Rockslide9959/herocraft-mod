package com.projecthero.mod.ironman.entity;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManFlight;
import com.projecthero.mod.ironman.IronManSounds;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "build them all please in order", the mid-air catch from the film): falling, you call a suit in Sentry Mode; it
 * dives after you, matches your speed, opens at your back and closes round you while you tumble, turns you upright and fires its
 * boots just above the ground. {@link IronManSentryEntity#PHASE_CATCH} is the suit's side of it; here is the arithmetic -- is there
 * time? -- and the last leg, from the suit being on to its boots firing.
 *
 * <p>Whether there is time is worked out before anything is promised ({@link #inTime}): how long until the ground (the fall played
 * forward, blocks and water in the way) against how long the suit needs. If there isn't, the call is the ordinary one and says so.
 */
public final class SentryCatch {
	/** The first few ticks of the closing draw the suit in; its plates then go at double speed -- triple in a rushed catch. */
	public static final int DRAW_IN_TICKS = 3;
	/** Ticks to spare above the ground for a catch to be promised at all (the boots need them, and a laggy client); rushed, fewer. */
	public static final int RESERVE_TICKS = 6;
	public static final int RUSH_RESERVE_TICKS = 3;
	/** A fall counts once you drop at least this fast (blocks a tick) and this far. */
	public static final double FALL_SPEED = 0.45;
	public static final float FALL_BLOCKS = 2.5f;
	/** The boots fire this many ticks above the ground... */
	public static final int BURN_TICKS = 6;
	/** ...or after this long in the suit with no ground near. */
	public static final int BURN_LATEST = 16;
	/** Owner and suit pitched this far forward at the end of the dive; closing, they go on over and come up straight. */
	public static final float DIVE_PITCH = 72f;
	/** The suit opens this many ticks before it is on them. */
	public static final int OPEN_BEFORE = 8;
	/** Further than this, straight down included, a suit is not sent diving. */
	public static final double MAX_DIVE = 170.0;

	/** Owner -> the tick their suit went on in the air: fall-safe, the boots still to fire. */
	private static final Map<UUID, Long> BURNS = new ConcurrentHashMap<>();

	private SentryCatch() {
	}

	public static void initialize() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (UUID id : BURNS.keySet()) {
				ServerPlayer p = server.getPlayerList().getPlayer(id);
				if (p == null) {
					BURNS.remove(id);
				} else {
					tickBurn(p);
				}
			}
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> BURNS.remove(handler.getPlayer().getUUID()));
	}

	/** {@code ServerStateReset}. */
	public static void clearSessionState() {
		BURNS.clear();
	}

	// ------------------------------------------------------------------ is there time?

	private static double fallSpeed(ServerPlayer p) {
		return Math.min(p.getKnownMovement().y, p.getDeltaMovement().y); // a real player's movement only shows in the first
	}

	/** Really falling: not flying, gliding, riding, swimming, climbing or floating down. */
	public static boolean falling(ServerPlayer p) {
		return p.isAlive() && !p.onGround() && !p.isInWater() && !p.isInLava() && !p.isPassenger() && !p.isFallFlying()
				&& !p.getAbilities().flying && !p.isSpectator() && !p.onClimbable() && !p.hasEffect(MobEffects.SLOW_FALLING)
				&& !p.hasEffect(MobEffects.LEVITATION) && fallSpeed(p) <= -FALL_SPEED && p.fallDistance >= FALL_BLOCKS;
	}

	/** Dropping, however far so far: nothing but the ground will stop them. */
	static boolean dropping(ServerPlayer p) {
		return !p.onGround() && !p.isInWater() && !p.isInLava() && !p.isPassenger() && !p.isFallFlying() && !p.getAbilities().flying
				&& !p.onClimbable() && fallSpeed(p) <= -FALL_SPEED;
	}

	/** Ticks until {@code p} reaches the ground, water or the void, falling on as they are; {@code limit} if it is longer. */
	public static int ticksToGround(ServerPlayer p, int limit) {
		ServerLevel level = p.serverLevel();
		Vec3 at = p.position();
		Vec3 known = p.getKnownMovement();
		double vx = known.x, vz = known.z, vy = Math.min(-0.08, fallSpeed(p));
		double end = level.getMinBuildHeight() - 48.0; // the void starts to hurt 64 below
		for (int t = 1; t <= limit; t++) {
			Vec3 next = at.add(vx, vy, vz);
			HitResult hit = level.clip(new ClipContext(at, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
			if (hit.getType() != HitResult.Type.MISS || next.y < end) {
				return t;
			}
			at = next;
			vx *= 0.91;
			vz *= 0.91;
			vy = (vy - 0.08) * 0.98;
		}
		return limit;
	}

	/** How long a suit {@code distance} blocks away dives before it is at its owner's back. */
	public static int diveTicks(double distance, boolean rush) {
		return rush ? Mth.clamp(3 + (int) Math.ceil(distance / 12.0), 5, 16) : Mth.clamp(6 + (int) Math.ceil(distance / 7.0), 10, 26);
	}

	public static int plateSpeed(boolean rush) {
		return rush ? 3 : 2;
	}

	/** The suit closes round the falling owner over this many ticks. */
	public static int closeTicks(boolean rush) {
		return DRAW_IN_TICKS + Mth.positiveCeilDiv(SentryPlates.CLOSE_TICKS + 1, plateSpeed(rush));
	}

	/** The whole catch, dive to faceplate, with its reserve. */
	public static int needed(double distance, boolean rush) {
		return diveTicks(distance, rush) + closeTicks(rush) + (rush ? RUSH_RESERVE_TICKS : RESERVE_TICKS);
	}

	private static boolean inTime(ServerPlayer p, double distance, boolean rush) {
		int need = needed(distance, rush);
		return distance <= MAX_DIVE && ticksToGround(p, need + 1) > need;
	}

	/** Can a suit {@code distance} blocks away be on {@code p} before they land? */
	public static boolean inTime(ServerPlayer p, double distance) {
		return inTime(p, distance, true);
	}

	/** In time, but only just: the quick version. */
	public static boolean rushed(ServerPlayer p, double distance) {
		return !inTime(p, distance, false);
	}

	/** Would this fall, as it is going, kill {@code p}? (Defense's own catch.) */
	public static boolean deadly(ServerPlayer p) {
		if (!falling(p) || p.getAbilities().invulnerable) {
			return false;
		}
		ServerLevel level = p.serverLevel();
		Vec3 at = p.position();
		HitResult hit = level.clip(new ClipContext(at, new Vec3(at.x, level.getMinBuildHeight() - 48.0, at.z), ClipContext.Block.COLLIDER,
				ClipContext.Fluid.ANY, p));
		if (hit.getType() == HitResult.Type.MISS) {
			return true; // the void
		}
		if (!level.getFluidState(net.minecraft.core.BlockPos.containing(hit.getLocation().add(0, -0.1, 0))).isEmpty()) {
			return false;
		}
		return p.fallDistance + (at.y - hit.getLocation().y) - 3.0 >= p.getHealth() + p.getAbsorptionAmount();
	}

	// ------------------------------------------------------------------ the look (the same sum on both sides)

	/** Eased 0..1. */
	public static float ease(float t) {
		t = Mth.clamp(t, 0f, 1f);
		return t * t * (3f - 2f * t);
	}

	/**
	 * Where a diving suit is, {@code k} (eased 0..1) of the way from {@code from} (its start, seen from the owner) to its owner at
	 * {@code owner}. It moves with their fall -- but a suit that set out from below them never sinks under its own start for it: over a
	 * long drop the dive begins slower than the fall, and it was pushed into the ground it stood on and gave the catch up.
	 */
	public static Vec3 divePlace(Vec3 owner, Vec3 from, double startY, double k) {
		Vec3 at = owner.add(from.scale(1.0 - k));
		return new Vec3(at.x, Math.max(at.y, Math.min(startY, owner.y)), at.z);
	}

	/**
	 * v0.18.11 (user: three different catches): 0 = straight in at their back, over forwards and up; 1 = round them in a spiral, and up straight
	 * without the somersault; 2 = past them and from below: they fall into it lying on their back.
	 */
	public static final int MOVES = 3;

	/** How far off the straight dive the suit is, {@code k} (eased 0..1) of the way in. */
	public static Vec3 detour(int move, double k, float yaw) {
		double out = Math.sin(Math.PI * k);
		if (move == 1) {
			double a = Math.toRadians(yaw) + k * Math.PI * 4;
			return new Vec3(Math.cos(a) * 2.6 * out, 0, Math.sin(a) * 2.6 * out);
		}
		return move == 2 ? Vec3.directionFromRotation(0f, yaw).scale(2.2 * out).add(0, -3.4 * out, 0) : Vec3.ZERO;
	}

	/** How far forward owner and suit are pitched (degrees), {@code age} ticks into the dive of {@code dive} ticks / the closing. */
	public static float pitch(boolean closing, float age, int dive, boolean rush, int move) {
		float to = move == 2 ? -DIVE_PITCH : DIVE_PITCH, end = move == 0 ? 360f : 0f;
		return closing ? to + (end - to) * ease((age - 2f) / (closeTicks(rush) - 4f)) : to * ease(age / Math.max(1f, dive));
	}

	// ------------------------------------------------------------------ the boots

	/** The suit has just closed round a falling {@code p}. */
	public static void caught(ServerPlayer p) {
		p.resetFallDistance();
		if (!p.onGround() && !p.isInWater()) {
			BURNS.put(p.getUUID(), p.level().getGameTime());
		}
	}

	public static boolean burning(ServerPlayer p) {
		return BURNS.containsKey(p.getUUID());
	}

	/** Public for the gametests (their mock players are not on the server's list). */
	public static void tickBurn(ServerPlayer p) {
		Long at = BURNS.get(p.getUUID());
		if (at == null) {
			return;
		}
		p.resetFallDistance();
		long age = p.level().getGameTime() - at;
		if (!p.isAlive() || IronManFlight.isFlying(p) || p.isFallFlying() || p.isInWater() || !IronManArmor.wearingAnyIronMan(p) || age > 200) {
			BURNS.remove(p.getUUID());
			return;
		}
		if (p.onGround()) {
			BURNS.remove(p.getUUID()); // down on its feet: the suit's own fall landing plays (IronManFallLanding)
			return;
		}
		if (p.isShiftKeyDown() || age < 2 || ticksToGround(p, BURN_TICKS + 1) > BURN_TICKS && age < BURN_LATEST) {
			return; // sneaking: let it drop, and land it like a hero
		}
		String suit = IronManArmor.wornSuitId(p);
		if (suit == null || IronManEnergy.brownedOut(p, suit) || !IronManEnergy.has(p, suit, 1f)) {
			return; // nothing to fire: it lands on its feet, in armour
		}
		BURNS.remove(p.getUUID());
		Vec3 v = p.getKnownMovement();
		IronManFlight.setFlying(p, true);
		p.setDeltaMovement(v.x * 0.5, -0.25, v.z * 0.5);
		p.hurtMarked = true;
		ServerLevel level = p.serverLevel();
		level.sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() - 0.2, p.getZ(), 24, 0.35, 0.1, 0.35, 0.12);
		level.sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() - 0.1, p.getZ(), 18, 0.2, 0.05, 0.2, 0.08);
		IronManSounds.play(p, IronManSounds.FLIGHT_BURST, 1.0f, 0.95f);
	}
}
