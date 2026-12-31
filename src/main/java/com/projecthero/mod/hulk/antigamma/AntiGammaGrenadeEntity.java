package com.projecthero.mod.hulk.antigamma;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.hulk.AntiGamma;
import com.projecthero.mod.hulk.HulkConfig;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: an Anti-Gamma Grenade in the air, thrown or launched. It bursts on whatever it touches; no blocks break. */
public class AntiGammaGrenadeEntity extends ThrowableItemProjectile {
	private boolean launched;

	public AntiGammaGrenadeEntity(EntityType<? extends AntiGammaGrenadeEntity> type, Level level) {
		super(type, level);
	}

	static void launch(ServerLevel level, Player thrower, boolean launched) {
		AntiGammaGrenadeEntity e = new AntiGammaGrenadeEntity(AntiGammaItems.GRENADE_ENTITY, level);
		e.setOwner(thrower);
		e.setPos(thrower.getX(), thrower.getEyeY() - 0.1, thrower.getZ());
		e.launched = launched;
		e.shootFromRotation(thrower, thrower.getXRot(), thrower.getYRot(), 0.0f, launched ? 2.6f : 1.3f, launched ? 0.3f : 0.8f);
		level.addFreshEntity(e);
	}

	@Override
	protected Item getDefaultItem() {
		return AntiGammaItems.GRENADE;
	}

	@Override
	protected double getDefaultGravity() {
		return launched ? 0.03 : 0.045;
	}

	@Override
	public void tick() {
		super.tick();
		if (level() instanceof ServerLevel server && isAlive()) {
			server.sendParticles(AntiGamma.DUST, getX(), getY() + 0.1, getZ(), 2, 0.05, 0.05, 0.05, 0.0);
		}
	}

	@Override
	protected void onHit(HitResult hit) {
		super.onHit(hit);
		if (level() instanceof ServerLevel server && isAlive()) {
			burst(server, hit.getLocation());
			discard();
		}
	}

	private void burst(ServerLevel level, Vec3 at) {
		HulkConfig.AntiGammaRules cfg = HulkConfig.antiGamma();
		LivingEntity owner = getOwner() instanceof LivingEntity l ? l : null;
		double r = cfg.grenadeRadius;
		level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.2f, 1.4f);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.2f, 1.4f);
		level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.2, at.z, 2, 0.4, 0.2, 0.4, 0.0);
		level.sendParticles(AntiGamma.DUST, at.x, at.y + 0.5, at.z, 90, r * 0.4, r * 0.25, r * 0.4, 0.0);
		level.sendParticles(ParticleTypes.WITCH, at.x, at.y + 0.5, at.z, 30, r * 0.35, r * 0.2, r * 0.35, 0.0);
		DamageSource source = owner instanceof Player p ? level.damageSources().playerAttack(p) : level.damageSources().explosion(this, owner);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, net.minecraft.world.phys.AABB.ofSize(at, r * 2, r * 2, r * 2),
				e -> HeroTargets.canHarm(owner, e))) {
			// to the nearest point of the body: the Hulk is far wider than the grenade's reach is precise
			double d = Math.sqrt(e.getBoundingBox().distanceToSqr(at));
			if (d > r) {
				continue;
			}
			float falloff = (float) Math.max(0.5, 1.0 - d / r);
			e.invulnerableTime = 0;
			e.hurt(source, cfg.grenadeDamage * falloff);
			AntiGamma.hit(e, owner, (launched ? cfg.launcherDose : cfg.grenadeDose) * falloff);
		}
	}
}
