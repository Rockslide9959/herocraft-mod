package com.projecthero.mod.ghostrider;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.beamclash.BeamClash;
import com.projecthero.mod.ghostrider.data.GhostRiderState;
import com.projecthero.mod.hero.power.AbilityHelpers;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: the R key and its fire. A press lashes the chain at once ({@link GhostRiderChain#lash}); R still down
 * {@link GhostRiderConfig#BREATH_HOLD_TICKS} ticks later pours <b>Hellfire Breath</b> out of the skull until it is let go or the
 * Hellfire runs out. Shift+R is the <b>Hellfire Shotgun</b>: one blast, hardest up close.
 */
public final class GhostRiderFire {
	private static final int BREATH_RGB = 0xFF7A1E;
	private static final int BLUE_RGB = 0x35C8FF;

	/** R is down since this game time. */
	private static final Map<UUID, Long> HOLDS = new ConcurrentHashMap<>();
	private static final Map<UUID, Long> BREATHS = new ConcurrentHashMap<>();
	private static final Map<UUID, Long> SHOTS = new ConcurrentHashMap<>();

	private GhostRiderFire() {
	}

	static void clearSessionState() {
		HOLDS.clear();
		BREATHS.clear();
		SHOTS.clear();
	}

	static void clear(ServerPlayer p) {
		HOLDS.remove(p.getUUID());
		BREATHS.remove(p.getUUID());
		SHOTS.remove(p.getUUID());
	}

	public static boolean breathing(ServerPlayer p) {
		return BREATHS.containsKey(p.getUUID());
	}

	static boolean shooting(ServerPlayer p) {
		return SHOTS.containsKey(p.getUUID());
	}

	public static void pressR(ServerPlayer p) {
		HOLDS.put(p.getUUID(), p.level().getGameTime());
		GhostRiderChain.lash(p);
	}

	public static void releaseR(ServerPlayer p) {
		if (HOLDS.remove(p.getUUID()) != null && !breathing(p)) {
			GhostRiderChain.needsSpirit(p); // a tap is the chain's (held long enough it was the breath, and has said why not)
		}
		endBreath(p);
	}

	// ---------------------------------------------------------------- Hellfire Breath

	private static void startBreath(ServerPlayer p, long now) {
		if (GhostRiderChain.busy(p) || shooting(p) || !GhostRiderAbilities.begin(p, GhostRiderAbilities.BREATH, 0f)) {
			return;
		}
		if (GhostRider.hellfire(p) < GhostRiderConfig.BREATH_COST_PER_HIT) {
			GhostRider.say(p, "message.projecthero.ghost_rider.breath_empty", ChatFormatting.GOLD);
			return;
		}
		GhostRiderChain.dropCombo(p);
		BREATHS.put(p.getUUID(), now);
		GhostRiderState n = GhostRider.state(p).copy();
		n.blasting = true;
		n.animId = GhostRiderState.ANIM_NONE;
		GhostRider.save(p, n);
		GhostRiderAbilities.sound(p, SoundEvents.BLAZE_SHOOT, 1.3f, 0.45f);
	}

	static void endBreath(ServerPlayer p) {
		if (BREATHS.remove(p.getUUID()) == null) {
			return;
		}
		GhostRiderState n = GhostRider.state(p).copy();
		n.blasting = false;
		n.animId = GhostRiderState.ANIM_BREATH_END;
		n.animStart = p.level().getGameTime();
		GhostRider.save(p, n);
		GhostRiderAbilities.cooldown(p, GhostRiderAbilities.BREATH, GhostRiderConfig.BREATH_COOLDOWN);
	}

	/** Where the fire comes out: the front of the skull. */
	public static Vec3 mouth(ServerPlayer p) {
		return p.getEyePosition().add(p.getLookAngle().scale(0.35)).add(0, -0.12, 0);
	}

	private static void tickBreath(ServerPlayer p, long start, long now) {
		if (!GhostRider.canAct(p)) {
			endBreath(p);
			return;
		}
		Vec3 from = mouth(p);
		Vec3 look = p.getLookAngle();
		BeamClash.report(p, from, look, GhostRiderConfig.BREATH_RANGE, 1f, GhostRider.blue(p) ? BLUE_RGB : BREATH_RGB);
		if (BeamClash.locked(p)) {
			BREATHS.put(p.getUUID(), start + 1); // the clash owns the stream: its clock waits
			return;
		}
		long age = now - start;
		if (age % 8 == 0) {
			GhostRiderAbilities.sound(p, SoundEvents.FIRE_AMBIENT, 1.4f, 0.6f);
			GhostRiderAbilities.sound(p, SoundEvents.BLAZE_SHOOT, 0.5f, 0.5f + p.getRandom().nextFloat() * 0.1f);
		}
		if (age % GhostRiderConfig.BREATH_HIT_INTERVAL != 0) {
			return;
		}
		if (!GhostRider.spendHellfire(p, GhostRiderConfig.BREATH_COST_PER_HIT)) {
			GhostRider.say(p, "message.projecthero.ghost_rider.breath_empty", ChatFormatting.GOLD);
			endBreath(p);
			return;
		}
		cone(p, from, look, GhostRiderConfig.BREATH_RANGE, GhostRiderConfig.BREATH_HALF_DEGREES,
				(e, dist) -> burn(p, e, GhostRiderConfig.BREATH_DAMAGE, 0.0, GhostRiderConfig.BREATH_BURN_SECONDS));
		if (age % (GhostRiderConfig.BREATH_HIT_INTERVAL * 2) == 0) {
			BlockHitResult hit = AbilityHelpers.raycastBlock(p, GhostRiderConfig.BREATH_RANGE);
			if (hit != null && hit.getType() == HitResult.Type.BLOCK) {
				BlockPos at = hit.getBlockPos().relative(hit.getDirection());
				HellfireGround.light(p, at);
			}
		}
	}

	// ---------------------------------------------------------------- Hellfire Shotgun

	public static void shotgun(ServerPlayer p) {
		if (GhostRiderChain.busy(p) || shooting(p) || breathing(p)
				|| !GhostRiderAbilities.begin(p, GhostRiderAbilities.SHOTGUN, GhostRiderConfig.SHOTGUN_COST)) {
			return;
		}
		GhostRiderChain.dropCombo(p);
		GhostRiderAbilities.cooldown(p, GhostRiderAbilities.SHOTGUN, GhostRiderConfig.SHOTGUN_COOLDOWN);
		GhostRider.setAnim(p, GhostRiderState.ANIM_SHOTGUN);
		SHOTS.put(p.getUUID(), p.level().getGameTime());
		GhostRiderAbilities.sound(p, SoundEvents.CROSSBOW_LOADING_END.value(), 1.2f, 0.6f);
	}

	private static void fireShot(ServerPlayer p) {
		ServerLevel level = GhostRiderAbilities.level(p);
		Vec3 eye = p.getEyePosition();
		Vec3 look = p.getLookAngle();
		cone(p, eye, look, GhostRiderConfig.SHOTGUN_RANGE, GhostRiderConfig.SHOTGUN_HALF_DEGREES, (e, dist) -> {
			float k = (float) Mth.clamp((dist - 1.5) / (GhostRiderConfig.SHOTGUN_RANGE - 1.5), 0.0, 1.0);
			burn(p, e, Mth.lerp(k, GhostRiderConfig.SHOTGUN_DAMAGE_NEAR, GhostRiderConfig.SHOTGUN_DAMAGE_FAR),
					GhostRiderConfig.SHOTGUN_KNOCKBACK * (1.0 - 0.5 * k), GhostRiderConfig.BREATH_BURN_SECONDS);
		});
		// the pellets: burning streaks fanned over the cone
		Vec3 muzzle = GhostRiderAbilities.hand(p).add(look.scale(0.7));
		for (int i = 0; i < 11; i++) {
			double spread = Math.tan(Math.toRadians(GhostRiderConfig.SHOTGUN_HALF_DEGREES)) * 0.8;
			Vec3 d = look.add((p.getRandom().nextDouble() * 2 - 1) * spread, (p.getRandom().nextDouble() * 2 - 1) * spread,
					(p.getRandom().nextDouble() * 2 - 1) * spread).normalize();
			// count 0: the offsets are the particle's velocity
			for (int k = 0; k < 3; k++) {
				level.sendParticles(GhostRider.flame(p), muzzle.x, muzzle.y, muzzle.z, 0, d.x, d.y, d.z, 0.45 + k * 0.2);
			}
		}
		level.sendParticles(ParticleTypes.LARGE_SMOKE, muzzle.x, muzzle.y, muzzle.z, 8, 0.15, 0.15, 0.15, 0.03);
		GhostRiderAbilities.sound(p, SoundEvents.GENERIC_EXPLODE.value(), 1.0f, 1.5f);
		GhostRiderAbilities.sound(p, SoundEvents.FIRECHARGE_USE, 1.3f, 0.5f);
		GhostRiderCombat.shake(level, p.position(), 0.5f, 6, 8.0);
		if (!p.isPassenger()) {
			AbilityHelpers.addImpulse(p, look.scale(-0.35));
		}
	}

	// ---------------------------------------------------------------- shared

	/** A hellfire hit: a symbiote takes more, burns longer and recoils. */
	private static void burn(ServerPlayer p, LivingEntity e, float damage, double knockback, int seconds) {
		boolean symbiote = GhostRiderCombat.isSymbiote(e);
		if (GhostRiderCombat.strike(p, e, p.position(), symbiote ? damage * GhostRiderConfig.SYMBIOTE_FACTOR : damage, knockback,
				knockback > 0 ? 0.15 : 0.0, symbiote ? GhostRiderConfig.SYMBIOTE_BURN_SECONDS : seconds) && symbiote) {
			GhostRiderCombat.symbioteRecoil(GhostRiderAbilities.level(p), e);
		}
	}

	interface ConeHit {
		void on(LivingEntity e, double distance);
	}

	/** Everything he may hit in the cone, in reach and in sight. A body half inside counts: its width widens the angle. */
	static void cone(ServerPlayer p, Vec3 from, Vec3 dir, double range, double halfDegrees, ConeHit hit) {
		AABB box = new AABB(from, from.add(dir.scale(range))).inflate(range * 0.5);
		for (LivingEntity e : GhostRiderAbilities.level(p).getEntitiesOfClass(LivingEntity.class, box, e -> GhostRiderCombat.isTarget(p, e))) {
			double dist = Math.sqrt(AbilityHelpers.distanceSqToBox(e, from));
			if (dist > range || !p.hasLineOfSight(e)) {
				continue;
			}
			AABB b = e.getBoundingBox();
			// the nearest point of the body to the line he looks along
			double along = Mth.clamp(b.getCenter().subtract(from).dot(dir), 0.0, range);
			Vec3 on = from.add(dir.scale(along));
			Vec3 near = new Vec3(Mth.clamp(on.x, b.minX, b.maxX), Mth.clamp(on.y, b.minY, b.maxY), Mth.clamp(on.z, b.minZ, b.maxZ));
			Vec3 to = near.subtract(from);
			if (to.lengthSqr() < 0.6 || to.normalize().dot(dir) >= Math.cos(Math.toRadians(halfDegrees))) {
				hit.on(e, dist);
			}
		}
	}

	static void tick(ServerPlayer p, long now) {
		UUID u = p.getUUID();
		Long held = HOLDS.get(u);
		if (held != null && now - held >= GhostRiderConfig.BREATH_HOLD_TICKS && !BREATHS.containsKey(u)) {
			HOLDS.remove(u); // one try a press
			startBreath(p, now);
		}
		Long breath = BREATHS.get(u);
		if (breath != null) {
			tickBreath(p, breath, now);
		}
		Long shot = SHOTS.get(u);
		if (shot != null && now - shot >= GhostRiderConfig.SHOTGUN_FIRE_TICK) {
			SHOTS.remove(u);
			if (GhostRider.canAct(p)) {
				fireShot(p);
			}
		}
	}
}
