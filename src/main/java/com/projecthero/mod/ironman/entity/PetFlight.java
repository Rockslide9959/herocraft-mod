package com.projecthero.mod.ironman.entity;

import java.util.function.BooleanSupplier;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.hero.SaddleShift;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManSounds;

import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "Yes, let it fly", to "Should a horse wearing the armour be able to fly while you ride it?"): a saddled mount in a suit
 * ({@link SentryPet}) flies under the suit's owner. Double-tap jump takes off, W goes where they look, jump climbs, double-tap again or the
 * ground lands. A cruise and no more: faster than any gallop, slower than a suit's own fast flight. The rider's client moves it, as it does
 * any ridden horse ({@link #ridden}); the server decides whether it flies ({@link #toggle}, {@link #tick}). Whatever ends it in the air (no
 * power, called back, broken, the rider gone, Shift), the mount sinks to the ground by itself and nobody is hurt.
 */
public final class PetFlight {
	public static final int NONE = 0;
	public static final int FLYING = 1;
	public static final int SINKING = 2;
	/** Blocks a tick: 22 a second (the fastest horse there is gallops 14, a suit sprint-flies 35 and up). */
	public static final double CRUISE = 1.1;
	private static final double CLIMB = 0.5;
	private static final double SINK = 0.32;
	/** The last few blocks. */
	private static final double SETTLE = 0.13;
	private static final double LOW = 5.0;
	/** It pushes itself up for so long, and the ground doesn't count as a landing yet. */
	private static final int TAKE_OFF = 14;
	/** Looking up or down by less than this is flying level. */
	private static final float LEVEL = 12f;
	private static final float WARN = 0.15f;

	/** Client hook: is the local rider holding jump? */
	public static BooleanSupplier climb = () -> false;

	private PetFlight() {
	}

	// ------------------------------------------------------------------ what it is doing (both sides)

	private static long raw(Entity e) {
		return e.getAttachedOrElse(ModAttachments.PET_FLIGHT, 0L);
	}

	public static int state(Entity e) {
		return (int) (raw(e) & 3L);
	}

	/** Off the ground by the suit's power: flying, or on its way down. */
	public static boolean airborne(Entity e) {
		return raw(e) != 0L;
	}

	private static long age(Entity e) {
		return Math.max(0L, e.level().getGameTime() - (raw(e) >> 2));
	}

	private static void set(AbstractHorse h, int state) {
		if (state == NONE) {
			h.removeAttached(ModAttachments.PET_FLIGHT);
		} else {
			h.setAttached(ModAttachments.PET_FLIGHT, h.level().getGameTime() << 2 | state);
		}
	}

	/** Mounts that can be steered. */
	public static boolean kind(Entity e) {
		PetBody b = PetBody.of(e);
		return b == PetBody.HORSE || b == PetBody.CAMEL;
	}

	// ------------------------------------------------------------------ server

	/** The suit that is all on this mount, or null. */
	private static IronManSentryEntity worn(AbstractHorse h) {
		IronManSentryEntity s = SentryLend.onPet(h);
		return s != null && s.lendStage() == IronManSentryEntity.LEND_WORN ? s : null;
	}

	/** Double-tap jump. True when it was the mount's to answer. */
	public static boolean toggle(ServerPlayer p) {
		if (!(p.getVehicle() instanceof AbstractHorse h) || !kind(h)) {
			return false;
		}
		IronManSentryEntity s = worn(h);
		if (s == null || !s.isOwner(p)) {
			return airborne(h);
		}
		if (state(h) == FLYING) {
			sink(h);
		} else if (s.calledBack() || s.integrity() <= 0f) {
			return true; // it is letting them down
		} else if (h.getControllingPassenger() != p) {
			SentryLend.say(p, ChatFormatting.RED, "needs_saddle", h.getDisplayName());
		} else if (s.reactorCharge() <= 1f) {
			SentryLend.say(p, ChatFormatting.RED, "no_energy");
		} else {
			boolean again = airborne(h);
			h.setIsJumping(false);
			if (h instanceof net.minecraft.world.entity.animal.camel.Camel c) {
				c.setDashing(false); // the first tap was a leap of its own
			}
			set(h, FLYING);
			if (!again) {
				IronManSounds.play(h, IronManSounds.THRUSTER, 1.0f, 0.9f);
			}
		}
		return true;
	}

	/** Down, gently, from wherever it is. */
	static void sink(AbstractHorse h) {
		if (state(h) == FLYING) {
			set(h, SINKING);
		}
	}

	/** The suit is wanted back or done for: true while its wearer has to be set down first. */
	static boolean land(LivingEntity pet, ServerPlayer owner) {
		if (!(pet instanceof AbstractHorse h) || !airborne(h)) {
			return false;
		}
		if (state(h) == FLYING && (groundBelow(h) || !(h.getControllingPassenger() instanceof Player))) { // over nothing at all it keeps flying until there is ground to go to
			sink(h);
			if (owner != null) {
				SentryLend.say(owner, ChatFormatting.GOLD, "pet_landing", h.getDisplayName());
			}
		}
		return true;
	}

	private static boolean groundBelow(Entity e) {
		return e.level().getHeight(Heightmap.Types.MOTION_BLOCKING, e.getBlockX(), e.getBlockZ()) > e.level().getMinBuildHeight();
	}

	/** Every tick of every mount, from the mixin (server). */
	public static void tick(AbstractHorse h) {
		if (!airborne(h)) {
			return;
		}
		h.resetFallDistance();
		IronManSentryEntity s = worn(h);
		ServerPlayer rider = h.getControllingPassenger() instanceof ServerPlayer p ? p : null;
		if (state(h) == FLYING) {
			if (s == null || rider == null || !s.isOwner(rider) || com.projecthero.mod.dampener.DampenerFields.covers(h)) { // v0.18.11: no jets near a Power Dampener
				sink(h);
			} else if (age(h) > TAKE_OFF && h.onGround()) {
				touchdown(h);
				return;
			} else {
				float warn = IronManEnergy.capacity(s.suitId()) * WARN, before = s.reactorCharge();
				boolean on = s.drain(IronManEnergy.ERA_ONE_FLIGHT_PER_SECOND / 20f);
				if (!on) {
					SentryLend.say(rider, ChatFormatting.RED, "pet_dry", h.getDisplayName());
					sink(h);
				} else if (before > warn && s.reactorCharge() <= warn) {
					SentryLend.say(rider, ChatFormatting.GOLD, "pet_low", h.getDisplayName());
				}
			}
		} else if (h.onGround() || h.isInWater() || h.isInLava()) {
			touchdown(h);
			return;
		}
		if (rider == null && !(h.getControllingPassenger() instanceof Player)) { // nobody's client moves it
			Vec3 v = h.getDeltaMovement();
			h.setDeltaMovement(v.x * 0.9, Mth.approach((float) v.y, (float) -fall(h), 0.08f), v.z * 0.9);
			h.hasImpulse = true;
		}
	}

	private static void touchdown(AbstractHorse h) {
		set(h, NONE);
		h.resetFallDistance();
		IronManSounds.play(h, IronManSounds.POD_LAND, 0.5f, 1.2f);
	}

	/** Nothing a suit's wearer rides comes down hard: in the air by its power, or simply wearing it. */
	public static boolean softLanding(AbstractHorse h) {
		return airborne(h) || SentryLend.onPet(h) != null;
	}

	// ------------------------------------------------------------------ Shift

	/** In the saddle of a mount in a suit Shift is for Shift + H too, so it gets nobody off before it is let go ({@link SaddleShift}). */
	public static boolean saddle(ServerPlayer p) {
		return p.getVehicle() instanceof AbstractHorse h && kind(h) && (airborne(h) || SentryLend.onPet(h) != null);
	}

	/** Shift would get {@code p} off now ({@code wants}): not in the air. There it sets the mount down first. */
	public static boolean dismounts(ServerPlayer p, boolean wants) {
		if (!(p.getVehicle() instanceof AbstractHorse h) || !airborne(h)) {
			return wants;
		}
		if (wants && h.getControllingPassenger() == p && state(h) == FLYING) {
			sink(h);
			SentryLend.say(p, ChatFormatting.GOLD, "pet_set_down", h.getDisplayName());
		}
		return false;
	}

	// ------------------------------------------------------------------ the rider's client flies it

	/** Instead of a ridden horse's own tick, from the mixin (both sides; only the rider's client moves it). */
	public static void ridden(AbstractHorse h, Player p) {
		h.setYRot(p.getYRot());
		h.setXRot(p.getXRot() * 0.35f);
		h.yRotO = h.yBodyRot = h.yHeadRot = h.getYRot();
		if (!h.isControlledByLocalInstance()) {
			h.calculateEntityAnimation(false);
			h.setDeltaMovement(Vec3.ZERO);
			return;
		}
		h.setIsJumping(false);
		Vec3 v = steer(h.getDeltaMovement(), p.getYRot(), p.getXRot(), p.zza, p.xxa, climb.getAsBoolean(), state(h) == SINKING ? fall(h) : 0.0, age(h));
		h.setDeltaMovement(v);
		h.move(MoverType.SELF, v);
		h.calculateEntityAnimation(false);
		h.resetFallDistance();
	}

	/** This tick's movement; {@code fall} above 0: it is being set down that fast, and can only drift. Public for the gametests. */
	public static Vec3 steer(Vec3 v, float yaw, float pitch, float forward, float side, boolean climb, double fall, long age) {
		Vec3 ahead = Vec3.directionFromRotation(0f, yaw), left = new Vec3(ahead.z, 0, -ahead.x);
		boolean down = fall > 0.0;
		double tilt = down ? 0.0 : Math.signum(pitch) * Math.max(0f, Math.abs(pitch) - LEVEL) * Mth.DEG_TO_RAD;
		double go = Mth.clamp(forward, -0.3f, 1f) * CRUISE * (down ? 0.35 : 1.0);
		Vec3 want = ahead.scale(go * Math.cos(tilt)).add(left.scale(Mth.clamp(side, -1f, 1f) * CRUISE * (down ? 0.15 : 0.3)));
		double up = down ? -fall : -Math.sin(tilt) * go;
		if (climb && !down) {
			up = Math.max(up, 0.0) + CLIMB;
		}
		if (want.lengthSqr() + up * up > CRUISE * CRUISE) { // never faster, whichever way
			double k = CRUISE / Math.sqrt(want.lengthSqr() + up * up);
			want = want.scale(k);
			up *= k;
		}
		if (age <= TAKE_OFF && !down) {
			up = Math.max(up, 0.36);
		}
		return new Vec3(v.x + (want.x - v.x) * 0.11, v.y + (up - v.y) * 0.2, v.z + (want.z - v.z) * 0.11);
	}

	/** How fast it is let down here: slower once the ground is near. */
	private static double fall(Entity e) {
		Vec3 at = e.position();
		boolean low = e.level().clip(new ClipContext(at.add(0, 0.2, 0), at.add(0, -LOW, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, e)).getType() != HitResult.Type.MISS;
		return low ? SETTLE : SINK;
	}
}
