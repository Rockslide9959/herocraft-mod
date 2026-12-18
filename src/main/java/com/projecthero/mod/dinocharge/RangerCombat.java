package com.projecthero.mod.dinocharge;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.joml.Vector3f;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.dinocharge.Energem;
import com.projecthero.mod.punisher.PunisherControl;
import com.projecthero.mod.titanshifter.TitanCombat;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2: every Ranger hit goes through {@link #hit}: the mod-wide target rules ({@link HeroTargets}: never yourself, a
 * squadmate or a friendly pet; players only with PvP on), the Ranger's damage scale (Super Charge x1.25, Team Bond +5% each),
 * the per-hit cap (45, Super 56 since the v0.18.7 balance), and the boss rule (at most 8% of a boss's max health a hit, 15% from a Zord Strike, never
 * knocked about).
 */
public final class RangerCombat {
	public static final float BOSS_HEALTH = 300f;
	public static final float BOSS_FRACTION = 0.08f;
	public static final float BOSS_FRACTION_ZORD = 0.15f;

	/** Black's Stealth Charger is up until (the next hit spends it). */
	public static final String V_STEALTH = "dc_stealth_until";
	/** Red's Flame Fist is lit until. */
	public static final String V_FLAME = "dc_flame_until";

	private RangerCombat() {
	}

	public static boolean isBoss(LivingEntity e) {
		return e.getMaxHealth() >= BOSS_HEALTH || TitanCombat.isBoss(e);
	}

	public static boolean canHit(ServerPlayer owner, LivingEntity e) {
		return e != owner && e.isAlive() && HeroTargets.canHarm(owner, e);
	}

	/** The Ranger's colour as a dust particle. */
	public static DustParticleOptions dust(Energem k, float size) {
		int c = k.color;
		return new DustParticleOptions(new Vector3f(((c >> 16) & 0xFF) / 255f, ((c >> 8) & 0xFF) / 255f, (c & 0xFF) / 255f), size);
	}

	/** One hit (scaled, capped, boss-capped). True if it landed. */
	public static boolean hit(ServerPlayer owner, LivingEntity target, Vec3 origin, float base, double knockback, double lift) {
		return hit(owner, target, origin, base, knockback, lift, false);
	}

	public static boolean hit(ServerPlayer owner, LivingEntity target, Vec3 origin, float base, double knockback, double lift, boolean zord) {
		if (!canHit(owner, target)) {
			return false;
		}
		float bonus = 1f;
		if (com.projecthero.mod.dinocharge.kit.RangerKit.marked(target)) {
			bonus += 0.20f; // Green's Hunter's Mark
		}
		long now = owner.level().getGameTime();
		com.projecthero.mod.dinocharge.data.RangerState st = com.projecthero.mod.dinocharge.Rangers.peek(owner);
		boolean stealth = st != null && st.val(V_STEALTH) > now;
		if (stealth) {
			bonus += 0.50f; // Black's Stealth Charger: the first hit out of hiding
		}
		boolean flame = st != null && st.val(V_FLAME) > now;
		float dmg = Math.min(base * bonus * DinoCharge.damageScale(owner) + (flame ? 3f : 0f), DinoCharge.maxHit(owner));
		boolean boss = isBoss(target);
		if (boss) {
			dmg = Math.min(dmg, target.getMaxHealth() * (zord ? BOSS_FRACTION_ZORD : BOSS_FRACTION));
		}
		if (!AbilityHelpers.hurtBurst(owner, target, owner.level().damageSources().playerAttack(owner), Math.max(1f, dmg))) {
			return false;
		}
		if (stealth) {
			com.projecthero.mod.dinocharge.Rangers.setVal(owner, V_STEALTH, 0L);
			owner.removeEffect(MobEffects.INVISIBILITY);
		}
		if (flame) {
			target.igniteForSeconds(4f);
		}
		if (!boss) {
			if (knockback > 0.0) {
				AbilityHelpers.knockbackFrom(target, origin, knockback);
			}
			if (lift > 0.0) {
				AbilityHelpers.push(target, new Vec3(0.0, lift, 0.0));
			}
		}
		Energem k = DinoCharge.ranger(owner);
		Vec3 c = target.position().add(0, target.getBbHeight() * 0.55, 0);
		ServerLevel level = (ServerLevel) owner.level();
		level.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 5, 0.25, 0.3, 0.25, 0.2);
		if (k != null) {
			level.sendParticles(dust(k, 1.3f), c.x, c.y, c.z, 5, 0.25, 0.3, 0.25, 0.0);
		}
		return true;
	}

	/**
	 * Everything that may be hit within {@code r} of {@code c} (measured to the nearest point of its body), nearest first.
	 * v0.18.7 review: this measured to the creature's feet, so a throw at eye height (Dino Spike Throw, Chopper Boomerang)
	 * only hit when it passed within about 0.3 blocks of the feet -- the Spike Throw did nothing to four golems in front of it.
	 */
	public static List<LivingEntity> around(ServerPlayer owner, Vec3 c, double r) {
		List<LivingEntity> out = new ArrayList<>(owner.level().getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(r + 1.0),
				e -> canHit(owner, e) && boxDistanceSqr(e.getBoundingBox(), c) <= r * r));
		out.sort(Comparator.comparingDouble(e -> e.distanceToSqr(c)));
		return out;
	}

	/** Squared distance from {@code c} to the nearest point of {@code box} (0 inside it). */
	public static double boxDistanceSqr(AABB box, Vec3 c) {
		double dx = Math.max(0.0, Math.max(box.minX - c.x, c.x - box.maxX));
		double dy = Math.max(0.0, Math.max(box.minY - c.y, c.y - box.maxY));
		double dz = Math.max(0.0, Math.max(box.minZ - c.z, c.z - box.maxZ));
		return dx * dx + dy * dy + dz * dz;
	}

	/** Everything in a cone in front of the owner: {@code reach} blocks, {@code halfAngleDeg} each side. */
	public static List<LivingEntity> cone(ServerPlayer owner, double reach, double halfAngleDeg) {
		Vec3 eye = owner.getEyePosition();
		Vec3 look = owner.getLookAngle();
		Vec3 flat = new Vec3(look.x, 0, look.z).normalize();
		double cos = Math.cos(Math.toRadians(halfAngleDeg));
		List<LivingEntity> out = new ArrayList<>();
		for (LivingEntity e : around(owner, owner.position(), reach + 1.0)) {
			Vec3 to = e.position().add(0, e.getBbHeight() * 0.5, 0).subtract(eye);
			Vec3 toFlat = new Vec3(to.x, 0, to.z);
			if (toFlat.lengthSqr() < 0.25 || toFlat.normalize().dot(flat) >= cos) {
				if (to.length() <= reach + e.getBbWidth()) {
					out.add(e);
				}
			}
		}
		return out;
	}

	/** Everything within {@code width} of the segment {@code a}-{@code b}. */
	public static List<LivingEntity> line(ServerPlayer owner, Vec3 a, Vec3 b, double width) {
		AABB box = new AABB(a, b).inflate(width + 1.0);
		Vec3 ab = b.subtract(a);
		double len2 = Math.max(1.0e-6, ab.lengthSqr());
		List<LivingEntity> out = new ArrayList<>();
		for (LivingEntity e : owner.level().getEntitiesOfClass(LivingEntity.class, box, e -> canHit(owner, e))) {
			Vec3 p = e.position().add(0, e.getBbHeight() * 0.5, 0);
			double t = Math.max(0, Math.min(1, p.subtract(a).dot(ab) / len2));
			if (p.distanceTo(a.add(ab.scale(t))) <= width + e.getBbWidth() * 0.5) {
				out.add(e);
			}
		}
		out.sort(Comparator.comparingDouble(e -> e.distanceToSqr(a)));
		return out;
	}

	/** The first creature along the look, within {@code range} (null if none). */
	public static LivingEntity aimed(ServerPlayer owner, double range) {
		LivingEntity e = AbilityHelpers.raycastEntity(owner, range);
		return e != null && canHit(owner, e) ? e : null;
	}

	/** A stun (bosses: only a short heavy slow). */
	public static void stun(LivingEntity e, int ticks) {
		if (isBoss(e)) {
			AbilityHelpers.applyControl(e, MobEffects.MOVEMENT_SLOWDOWN, Math.min(ticks, 20), 2);
		} else {
			PunisherControl.stun(e, ticks);
		}
	}

	public static void effect(LivingEntity e, net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect, int ticks, int amp) {
		AbilityHelpers.applyControl(e, effect, isBoss(e) ? Math.min(ticks, 30) : ticks, amp);
	}

	/** A puff of the Ranger's colour. */
	public static void glow(ServerPlayer owner, Vec3 c, int count, double spread) {
		Energem k = DinoCharge.ranger(owner);
		if (k == null) {
			return;
		}
		((ServerLevel) owner.level()).sendParticles(dust(k, 1.5f), c.x, c.y, c.z, count, spread, spread, spread, 0.0);
	}

	/** A line of the Ranger's colour. */
	public static void trail(ServerPlayer owner, Vec3 a, Vec3 b) {
		Energem k = DinoCharge.ranger(owner);
		if (k != null) {
			AbilityHelpers.line((ServerLevel) owner.level(), a, b, dust(k, 1.2f), 3.0);
		}
	}

	/** A ring of the Ranger's colour on the ground. */
	public static void ring(ServerPlayer owner, Vec3 c, double r) {
		Energem k = DinoCharge.ranger(owner);
		if (k == null) {
			return;
		}
		ServerLevel level = (ServerLevel) owner.level();
		int n = (int) Math.max(12, r * 10);
		for (int i = 0; i < n; i++) {
			double a = Math.PI * 2 * i / n;
			level.sendParticles(dust(k, 1.4f), c.x + Math.cos(a) * r, c.y + 0.15, c.z + Math.sin(a) * r, 1, 0.05, 0.05, 0.05, 0.0);
		}
		level.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y + 0.2, c.z, 1, 0, 0, 0, 0);
	}
}
