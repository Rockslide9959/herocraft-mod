package com.projecthero.mod.asta.entity;

import com.projecthero.mod.asta.AstaItems;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 the Lost Grimoire Tower's spells: a Fallen Mage's fire, wind or thorn, a Cursed Grimoire's page, the Archivist's curse. Drawn as
 * its item (a fire charge, a wind charge, a sweet berry, paper, a fermented eye). Every one is magic ({@code AntiMagic}): Asta's parry
 * cuts them apart and Demon-Dweller drinks them. No gravity; it fizzles after 3 s; it never breaks a block.
 */
public class AstaSpellProjectile extends ThrowableItemProjectile {
	public static final int FIRE = 0, WIND = 1, THORN = 2, PAGE = 3, CURSE = 4;

	private int kind;
	private float damage = 6f;

	public AstaSpellProjectile(EntityType<? extends AstaSpellProjectile> type, Level level) {
		super(type, level);
		setNoGravity(true);
	}

	public static AstaSpellProjectile cast(Level level, LivingEntity owner, int kind, float damage, Vec3 from, Vec3 dir, double speed) {
		AstaSpellProjectile p = new AstaSpellProjectile(AstaItems.SPELL, level);
		p.setOwner(owner);
		p.kind = kind;
		p.damage = damage;
		p.setItem(new ItemStack(itemFor(kind)));
		p.setPos(from.x, from.y, from.z);
		p.shoot(dir.x, dir.y, dir.z, (float) speed, 1.0f);
		level.addFreshEntity(p);
		return p;
	}

	public static Item itemFor(int kind) {
		return switch (kind) {
			case FIRE -> Items.FIRE_CHARGE;
			case WIND -> Items.WIND_CHARGE;
			case THORN -> Items.SWEET_BERRIES;
			case PAGE -> Items.PAPER;
			default -> Items.FERMENTED_SPIDER_EYE;
		};
	}

	public int kind() {
		return kind;
	}

	@Override
	protected Item getDefaultItem() {
		return Items.PAPER;
	}

	@Override
	public void tick() {
		super.tick();
		if (level() instanceof ServerLevel server) {
			if (tickCount > 60) {
				discard();
				return;
			}
			var particle = switch (kind) {
				case FIRE -> ParticleTypes.FLAME;
				case WIND -> ParticleTypes.GUST_EMITTER_SMALL;
				case THORN -> ParticleTypes.COMPOSTER;
				case PAGE -> ParticleTypes.ENCHANT;
				default -> ParticleTypes.WITCH;
			};
			if (kind != WIND || tickCount % 4 == 0) {
				server.sendParticles(kind == WIND ? ParticleTypes.CLOUD : particle, getX(), getY(), getZ(), 2, 0.05, 0.05, 0.05, 0.0);
			}
		}
	}

	@Override
	protected void onHitEntity(EntityHitResult hit) {
		super.onHitEntity(hit);
		Entity target = hit.getEntity();
		Entity owner = getOwner();
		if (target == owner || !(target instanceof LivingEntity victim) || level().isClientSide()) {
			return;
		}
		if (owner instanceof LivingEntity caster && victim.getType() == caster.getType()) {
			return; // the tower's guards never hurt each other
		}
		boolean hurt = victim.hurt(damageSources().indirectMagic(this, owner), damage);
		if (!hurt) {
			return;
		}
		switch (kind) {
			case FIRE -> victim.igniteForSeconds(4);
			case WIND -> victim.push(getDeltaMovement().x * 1.5, 0.5, getDeltaMovement().z * 1.5);
			case THORN -> {
				victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
				victim.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 0));
			}
			case CURSE -> victim.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0));
			default -> {
			}
		}
		victim.hurtMarked = true;
	}

	@Override
	protected void onHit(HitResult result) {
		super.onHit(result);
		if (!level().isClientSide()) {
			if (level() instanceof ServerLevel server) {
				server.sendParticles(ParticleTypes.POOF, getX(), getY(), getZ(), 6, 0.1, 0.1, 0.1, 0.02);
			}
			discard();
		}
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putInt("Kind", kind);
		tag.putFloat("Damage", damage);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		kind = tag.getInt("Kind");
		damage = tag.getFloat("Damage");
	}
}
