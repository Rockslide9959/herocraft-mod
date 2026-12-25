package com.projecthero.mod.hammer;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

import org.joml.Vector3f;

import com.projecthero.mod.ironman.suit.flight.SoloFlight;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: the way home of one thrown or called Mjolnir / Stormbreaker entity, never through a block. Each of the two entities has one.
 *
 * <p>Server: {@link SoloFlight} finds the way and checks every step. In plain sight of the owner it flies exactly as it always has, straight
 * at the hand, and both sides work that out for themselves. Round a corner the client can't know the way, so every tick's place is synced
 * ({@code guide}) and the client flies through those, one after the other.
 */
public final class HomeFlight {
	/** The synced guide while there is none: both sides fly straight at the hand. */
	public static final Vector3f NO_GUIDE = new Vector3f(0f, -100_000f, 0f);

	private final Entity weapon;
	private SoloFlight flight;
	/** Where its owner has been since the throw: the way back that needs no looking for. */
	private final List<Vec3> trail = new ArrayList<>();
	/** The last place it had room (a Hammer Volley goes through walls and may end inside one). */
	private Vec3 lastFree;
	private int signTick;
	private boolean signed;

	public HomeFlight(Entity weapon) {
		this.weapon = weapon;
	}

	// ------------------------------------------------------------------ server, on the way out

	/** Remember the owner's steps while it is out. */
	public void outbound(Player owner, boolean phasing) {
		if (!(weapon.level() instanceof ServerLevel level)) {
			return;
		}
		if (trail.isEmpty() && !phasing && SoloFlight.fits(level, weapon.position())) {
			trail.add(weapon.position()); // back along the throw itself first
		}
		if (owner != null) {
			Vec3 at = SoloFlight.inside(owner);
			if (trail.isEmpty() || trail.get(trail.size() - 1).distanceToSqr(at) > 0.16) {
				if (trail.size() > 400) {
					trail.clear();
				}
				trail.add(at);
			}
		}
		if (phasing) {
			trail.clear(); // (its own way out was no open one)
			if (SoloFlight.fits(level, weapon.position())) {
				lastFree = weapon.position();
			}
		}
	}

	/** A new return begins. */
	public void begin() {
		flight = null;
	}

	/** A flight that was on its way out of sight ({@link FarReturn}) goes on as this entity. */
	public void take(SoloFlight f) {
		flight = f;
	}

	public SoloFlight flight() {
		return flight;
	}

	/** Done, one way or another. */
	public void end() {
		flight = null;
		trail.clear();
		lastFree = null;
		if (signed && weapon.level() instanceof ServerLevel && lastOwner != null) {
			WeaponFlightPayload.clear(lastOwner);
		}
		signed = false;
		lastOwner = null;
	}

	private ServerPlayer lastOwner;

	// ------------------------------------------------------------------ server, on the way back

	/** Look for the way. False when there is no room to set off at all: it stays where it is and tries again. */
	public boolean look(Player owner, Vec3 hand) {
		if (flight == null) {
			ServerLevel level = (ServerLevel) weapon.level();
			boolean buried = lastFree != null && !SoloFlight.fits(level, weapon.position());
			flight = SoloFlight.from(level, owner, buried ? lastFree : weapon.position(), trail);
			trail.clear();
			lastFree = null;
			if (flight == null) {
				sign(owner, true);
				return false;
			}
		}
		flight.look(owner, hand);
		sign(owner, flight.waiting());
		return true;
	}

	public boolean direct() {
		return flight != null && flight.direct();
	}

	public boolean waiting() {
		return flight == null ? signed : flight.waiting();
	}

	/** One tick's flight; returns where it is then. */
	public Vec3 fly(Player owner, double speed) {
		return flight.direct() ? flight.straight(speed) : flight.follow(owner, speed);
	}

	/** The owner's small sign: only when it waits, or is still far off. Never in a fight. */
	private void sign(Player owner, boolean waiting) {
		if (!(owner instanceof ServerPlayer p)) {
			return;
		}
		boolean want = waiting || weapon.distanceTo(p) > WeaponFlightPayload.FAR;
		if (want && signTick++ % 4 == 0) {
			WeaponFlightPayload.show(p, weapon instanceof com.projecthero.mod.stormbreaker.StormbreakerEntity ? ThorWeapon.STORMBREAKER
					: ThorWeapon.MJOLNIR, weapon.position(), waiting);
			signed = true;
			lastOwner = p;
		} else if (!want && signed) {
			WeaponFlightPayload.clear(p);
			signed = false;
		}
	}

	// ------------------------------------------------------------------ client

	private final ArrayDeque<Vec3> guide = new ArrayDeque<>();
	private boolean guided;

	/** The synced guide changed. */
	public void guide(Vector3f v) {
		if (v.y < -50_000f) {
			guided = false;
			guide.clear();
			return;
		}
		guided = true;
		guide.add(new Vec3(v.x, v.y, v.z));
		while (guide.size() > 12) {
			guide.poll();
		}
	}

	/** It was put where the server has it: the places still to come are behind it. */
	public void clearGuide() {
		guide.clear();
	}

	public boolean guided() {
		return guided;
	}

	/** The next place to be drawn at, or null to stay put this tick. */
	public Vec3 next() {
		Vec3 a = guide.poll();
		if (a != null && guide.size() > 2 && clear(weapon.position(), guide.peek())) {
			a = guide.poll(); // running behind: two at once, where that cuts no corner
		}
		return a;
	}

	/** Nothing solid on the straight line (from inside a block counts as clear: it is on its way out). */
	public boolean clear(Vec3 from, Vec3 to) {
		var hit = weapon.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, weapon));
		return hit.getType() == HitResult.Type.MISS || hit.isInside();
	}
}
