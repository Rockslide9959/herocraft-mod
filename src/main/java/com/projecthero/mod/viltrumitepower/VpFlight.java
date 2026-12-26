package com.projecthero.mod.viltrumitepower;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.flight.FlightLanding;
import com.projecthero.mod.viltrumitepower.data.VpState;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 the Viltrumite power's flight: double-tap jump. The movement is the client's shared {@code DirectionalFlight}; here are the
 * flags, the landing and <b>Momentum</b>: a long fast flight fills the bar, which makes him faster and the next blow harder.
 */
public final class VpFlight {
	private static final int GRACE = 10;
	private static final Map<UUID, Long> STARTED = new ConcurrentHashMap<>();
	private static final Map<UUID, Vec3> LAST_POS = new ConcurrentHashMap<>();
	/** The bar between syncs (the state is only sent when it moved a step). */
	private static final Map<UUID, Float> BAR = new ConcurrentHashMap<>();

	private VpFlight() {
	}

	static void clearSessionState() {
		STARTED.clear();
		LAST_POS.clear();
		BAR.clear();
	}

	static void forget(UUID id) {
		STARTED.remove(id);
		LAST_POS.remove(id);
		BAR.remove(id);
	}

	public static void toggle(ServerPlayer p) {
		if (ViltrumitePower.isFlying(p)) {
			if (!ViltrumitePower.awakening(p)) {
				stop(p);
			}
		} else if (VpKeys.hasContext(p) && !p.onGround() && !p.isPassenger() && !p.isFallFlying()) {
			start(p);
		}
	}

	public static void start(ServerPlayer p) {
		ViltrumitePower.edit(p, s -> s.flying = true);
		STARTED.put(p.getUUID(), ViltrumitePower.now(p));
		grantAbilities(p);
		p.resetFallDistance();
		ViltrumitePower.sound(p, SoundEvents.WIND_CHARGE_BURST.value(), 0.6f, 1.1f);
		p.serverLevel().sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY(), p.getZ(), 10, 0.4, 0.1, 0.4, 0.05);
	}

	private static void grantAbilities(ServerPlayer p) {
		if (!p.getAbilities().instabuild && !p.isSpectator()) {
			p.getAbilities().mayfly = true;
			p.getAbilities().flying = true;
			p.onUpdateAbilities();
		}
	}

	public static void stop(ServerPlayer p) {
		VpState s = ViltrumitePower.peek(p);
		STARTED.remove(p.getUUID());
		if (s == null || !s.flying) {
			return;
		}
		ViltrumitePower.edit(p, n -> n.flying = false);
		if (!p.getAbilities().instabuild && !p.isSpectator()) {
			p.getAbilities().mayfly = false;
			p.getAbilities().flying = false;
			p.onUpdateAbilities();
		}
	}

	/** The bar after one tick at {@code speed} blocks a tick. Public for the tests. */
	public static float nextMomentum(float bar, double speed, boolean flying) {
		return Mth.clamp(bar + (flying && speed >= VpTable.MOMENTUM_FROM ? VpTable.MOMENTUM_GAIN : -VpTable.MOMENTUM_LOSS), 0, VpTable.MOMENTUM_MAX);
	}

	static void tick(ServerPlayer p) {
		UUID id = p.getUUID();
		Vec3 pos = p.position(), last = LAST_POS.put(id, pos);
		double speed = last == null ? 0 : pos.distanceTo(last);
		if (speed > 20) {
			speed = 0; // a teleport, not flight
		}
		VpState s = ViltrumitePower.state(p);
		if (s.flying) {
			long start = STARTED.computeIfAbsent(id, k -> ViltrumitePower.now(p));
			boolean dropped = !p.getAbilities().flying && p.getAbilities().mayfly && ViltrumitePower.now(p) - start >= GRACE;
			if (p.isPassenger() || p.isFallFlying() || dropped || FlightLanding.landed(p, start)) {
				stop(p);
			} else {
				if (!p.getAbilities().flying || !p.getAbilities().mayfly) {
					grantAbilities(p);
				}
				p.resetFallDistance();
				if (speed > 0.5 && p.tickCount % 2 == 0) {
					Vec3 tail = pos.add(0, 0.9, 0).subtract(pos.subtract(last).normalize().scale(1.2));
					p.serverLevel().sendParticles(ParticleTypes.CLOUD, tail.x, tail.y, tail.z, speed > VpTable.MOMENTUM_FROM ? 3 : 1, 0.15, 0.15, 0.15, 0.01);
				}
			}
		}
		// a spent bar starts from nothing; else the finer number kept here goes on
		float shown = s.momentum, bar = shown == 0 ? 0 : BAR.getOrDefault(id, shown);
		float next = nextMomentum(bar, speed, ViltrumitePower.isFlying(p));
		BAR.put(id, next);
		if (next != shown && (Math.abs(next - shown) >= 4 || next == 0 || next == VpTable.MOMENTUM_MAX || shown == 0)) {
			ViltrumitePower.edit(p, n -> n.momentum = next);
			if (next == VpTable.MOMENTUM_MAX) {
				ViltrumitePower.sound(p, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1.5f, 0.6f);
				com.projecthero.mod.kryptonian.KryptonianCombat.ring(p.serverLevel(), ParticleTypes.CLOUD, pos.add(0, 0.9, 0), 1.8, 24);
			}
		}
	}
}
