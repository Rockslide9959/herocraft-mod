package com.projecthero.mod.arthur;

import java.util.List;

import com.projecthero.mod.arthur.data.ArthurState;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 Arthur Pendragon: hits he takes.
 * <ul>
 *   <li><b>Instinct Parry</b> (v0.18.5, the first 0.25 s of the right-click guard): the next melee or projectile hit from a creature is
 *   cancelled and he ripostes. <b>Knight's Guard</b> (the guard held): 60% off hits from the front until it has taken 30.</li>
 *   <li><b>Dazzling Journey</b> (v0.18.5): while he is airborne in it, every projectile is sidestepped.</li>
 *   <li><b>Instinct</b>: once every 12 s a projectile hit is sidestepped entirely; a projectile on course for him sounds a warning
 *   (only he hears it) and flashes the HUD ({@link #instinctWarn}).</li>
 *   <li><b>15% off</b> every hit (v0.18.7: <b>80% off</b> in the form); <b>Magic Resistance</b> takes another 50% off magic, indirect magic, wither, dragon breath, sonic
 *   booms and lightning.</li>
 *   <li>What he takes in a big fight builds Resolve for the seals.</li>
 * </ul>
 * A changed hit is cancelled and re-issued behind a re-entrancy guard, vanilla's difficulty scaling undone first (Vision's pattern).
 */
public final class ArthurDamage {
	private static final ThreadLocal<Boolean> REENTRANT = ThreadLocal.withInitial(() -> false);

	private ArthurDamage() {
	}

	public static void initialize() {
		com.projecthero.mod.dampener.PowerHooks.DAMAGE.register(ArthurDamage::allowDamage);
		com.projecthero.mod.dampener.PowerHooks.DEATH.register(ArthurDamage::allowDeath); // v0.18.7 Avalon
	}

	/** Magic Resistance applies to this source. Public for the tests. */
	public static boolean magical(DamageSource source) {
		return source.is(DamageTypes.MAGIC) || source.is(DamageTypes.INDIRECT_MAGIC) || source.is(DamageTypes.WITHER)
				|| source.is(DamageTypes.DRAGON_BREATH) || source.is(DamageTypes.SONIC_BOOM) || source.is(DamageTypes.LIGHTNING_BOLT);
	}

	/** What's left of {@code amount} after his resistances out of the form. Public for the tests. */
	public static float reduced(DamageSource source, float amount) {
		return reduced(source, amount, false);
	}

	/**
	 * What's left of {@code amount} after his resistances: 15% off out of the form, v0.18.7 80% off in it (the shrug replaces the 15%,
	 * it doesn't stack), then Magic Resistance. Applied once per hit (the re-issued hit skips this handler). The form's diamond armour
	 * works on top through vanilla's own armour step. Public for the tests.
	 */
	public static float reduced(DamageSource source, float amount, boolean form) {
		float k = 1f - (form ? ArthurConfig.FORM_DAMAGE_RESIST : ArthurConfig.DAMAGE_RESIST);
		if (magical(source)) {
			k *= 1f - ArthurConfig.MAGIC_RESIST;
		}
		return amount * k;
	}

	/**
	 * v0.18.7 Avalon: once per 10 minutes a killing blow is turned aside -- he is left on 5 hearts and untouchable for 4 s
	 * ({@link Arthur#avalonSave}). Never against /kill or the void (they bypass invulnerability).
	 */
	public static boolean allowDeath(LivingEntity entity, DamageSource source, float amount) {
		if (!(entity instanceof ServerPlayer p) || !Arthur.avalon(p)) {
			return true;
		}
		if (source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypes.FELL_OUT_OF_WORLD) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return true;
		}
		return !Arthur.avalonSave(p);
	}

	public static boolean allowDamage(LivingEntity entity, DamageSource source, float amount) {
		if (REENTRANT.get() || amount <= 0f) {
			return true;
		}
		if (!(entity instanceof ServerPlayer victim) || !Arthur.hasPower(victim)) {
			return true;
		}
		if (source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypes.FELL_OUT_OF_WORLD) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return true;
		}
		if (Arthur.untouchable(victim)) {
			return false; // v0.18.7: Avalon just turned a killing blow aside
		}
		boolean projectile = source.getDirectEntity() instanceof Projectile;
		// right click: the parry window takes the hit and answers it (a projectile is cut out of the air)
		if (Arthur.countering(victim) && source.getEntity() instanceof LivingEntity attacker && attacker != victim) {
			if (projectile) {
				Vec3 at = source.getDirectEntity().position();
				((ServerLevel) victim.level()).sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 1, 0, 0, 0, 0.0);
			}
			ArthurMoves.riposte(victim, attacker);
			return false;
		}
		// Dazzling Journey: Instinct is always on while he's in the air
		if (projectile && victim.getAttachedOrElse(com.projecthero.mod.arthur.data.ArthurAttachments.STATE, null) != null
				&& Arthur.state(victim).journeyUntil > Arthur.now(victim) && !victim.onGround()) {
			((ServerLevel) victim.level()).sendParticles(ParticleTypes.END_ROD, victim.getX(), victim.getY() + 1.0, victim.getZ(), 6, 0.3, 0.4, 0.3, 0.02);
			return false;
		}
		// Instinct: a free sidestep from a projectile
		if (projectile && instinctDodge(victim)) {
			return false;
		}
		if (victim.invulnerableTime > 10) {
			return true; // vanilla will ignore this hit anyway
		}
		// right click held: Knight's Guard takes 60% off hits from the front, and breaks after 30
		if (Arthur.guarding(victim) && fromFront(victim, source)) {
			float raw = amount;
			amount *= 1f - ArthurConfig.GUARD_REDUCTION;
			ArthurMoves.guardHit(victim, raw);
		}
		float left = reduced(source, amount, Arthur.inForm(victim));
		reissue(victim, source, left);
		ArthurSeals.onTaken(victim, left);
		return false;
	}

	/** The hit comes from within the guard's 120-degree arc ahead of him (a hit with no source position counts as the front). */
	public static boolean fromFront(ServerPlayer victim, DamageSource source) {
		Vec3 at = source.getSourcePosition();
		if (at == null) {
			return true;
		}
		Vec3 to = at.subtract(victim.position());
		Vec3 flat = new Vec3(to.x, 0, to.z);
		if (flat.lengthSqr() < 1.0e-4) {
			return true;
		}
		Vec3 look = victim.getLookAngle();
		Vec3 lf = new Vec3(look.x, 0, look.z);
		if (lf.lengthSqr() < 1.0e-6) {
			return true;
		}
		return flat.normalize().dot(lf.normalize()) >= Math.cos(Math.toRadians(ArthurConfig.GUARD_ARC_DEG / 2));
	}

	/** The sidestep, if it's ready: cancels the hit, steps him aside. Public for the tests. */
	public static boolean instinctDodge(ServerPlayer victim) {
		ArthurState s = Arthur.state(victim);
		long now = Arthur.now(victim);
		if (s.dodgeReadyAt > now) {
			return false;
		}
		ArthurState n = s.copy();
		n.dodgeReadyAt = now + ArthurConfig.INSTINCT_DODGE_COOLDOWN;
		n.warnAt = now;
		Arthur.save(victim, n);
		Vec3 look = victim.getLookAngle();
		Vec3 side = new Vec3(-look.z, 0, look.x).normalize().scale(victim.getRandom().nextBoolean() ? 0.55 : -0.55);
		victim.push(side.x, 0.1, side.z);
		victim.hurtMarked = true;
		ServerLevel level = (ServerLevel) victim.level();
		level.sendParticles(ParticleTypes.CLOUD, victim.getX(), victim.getY() + 1.0, victim.getZ(), 8, 0.3, 0.5, 0.3, 0.02);
		Arthur.sound(level, victim.position(), SoundEvents.BREEZE_JUMP, 0.5f, 1.4f);
		return true;
	}

	/** Instinct's warning: a projectile closing on him within 14 blocks (not his own). Every other tick. */
	static void instinctWarn(ServerPlayer player) {
		if (player.tickCount % 2 != 0) {
			return;
		}
		long now = Arthur.now(player);
		ArthurState s = Arthur.state(player);
		if (now - s.warnAt < 20) {
			return;
		}
		double r = ArthurConfig.INSTINCT_WARN_RANGE;
		Vec3 me = player.position().add(0, player.getBbHeight() * 0.5, 0);
		List<Projectile> list = player.level().getEntitiesOfClass(Projectile.class, new AABB(me, me).inflate(r),
				p -> p.getOwner() != player && !p.onGround() && p.getDeltaMovement().lengthSqr() > 0.04);
		for (Projectile p : list) {
			if (onCourse(p.position(), p.getDeltaMovement(), me, 1.6)) {
				ArthurState n = s.copy();
				n.warnAt = now;
				Arthur.save(player, n);
				player.playNotifySound(SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 0.6f, 1.8f);
				return;
			}
		}
	}

	/** A thing at {@code pos} moving {@code vel} passes within {@code radius} of {@code target}, ahead of it. Public for the tests. */
	public static boolean onCourse(Vec3 pos, Vec3 vel, Vec3 target, double radius) {
		Vec3 rel = target.subtract(pos);
		double v2 = vel.lengthSqr();
		if (v2 < 1.0e-6) {
			return false;
		}
		double t = rel.dot(vel) / v2;
		if (t <= 0) {
			return false;
		}
		Vec3 closest = pos.add(vel.scale(t));
		return closest.distanceToSqr(target) <= radius * radius;
	}

	private static void reissue(LivingEntity target, DamageSource source, float amount) {
		if (source.scalesWithDifficulty()) {
			amount = switch (target.level().getDifficulty()) {
				case HARD -> amount / 1.5f;
				case EASY -> amount >= 2f ? 2f * (amount - 1f) : amount;
				default -> amount;
			};
		}
		REENTRANT.set(true);
		try {
			target.hurt(source, amount);
		} finally {
			REENTRANT.set(false);
		}
	}
}
