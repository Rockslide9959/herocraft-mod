package com.projecthero.mod.doomarmour.entity;

import java.util.UUID;

import com.projecthero.mod.doctordoom.DoomAlly;
import com.projecthero.mod.doctordoom.DoomCombat;
import com.projecthero.mod.doctordoom.DoomFx;
import com.projecthero.mod.doomarmour.DoomArmour;
import com.projecthero.mod.doomarmour.DoomArmourConfig;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: a Mystic Imp a player called with Summon Demons: the vex Doom himself calls, fighting for the player. Never saved, no loot. */
public class MysticImpEntity extends Vex implements DoomAlly {
	private UUID owner;

	public MysticImpEntity(EntityType<? extends MysticImpEntity> type, Level level) {
		super(type, level);
		xpReward = 0;
	}

	public static MysticImpEntity spawn(ServerLevel level, ServerPlayer owner, Vec3 at) {
		MysticImpEntity v = DoomArmourEntities.MYSTIC_IMP.create(level);
		if (v == null) {
			return null;
		}
		v.owner = owner.getUUID();
		v.moveTo(at.x, at.y, at.z, owner.getYRot(), 0f);
		v.setCustomName(Component.translatable("entity.projecthero.mystic_imp"));
		level.addFreshEntity(v);
		DoomFx.forced(level, ParticleTypes.SOUL_FIRE_FLAME, at, 10, 0.3, 0.05);
		return v;
	}

	@Override
	public UUID getOwnerUUID() {
		return owner;
	}

	@Override
	protected void registerGoals() {
		super.registerGoals();
		targetSelector.removeAllGoals(g -> true); // a vex hunts players: its targets are his instead (below)
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		ServerPlayer p = wielder();
		if (p == null || !p.isAlive() || tickCount > DoomArmourConfig.IMP_LIFE) {
			if (level() instanceof ServerLevel level) {
				DoomFx.forced(level, ParticleTypes.SOUL_FIRE_FLAME, position(), 10, 0.3, 0.05);
			}
			discard();
			return;
		}
		setBoundOrigin(BlockPos.containing(p.position().add(0, 2, 0)));
		LivingEntity t = getTarget();
		if (t == null || !t.isAlive() || !DoomCombat.mayHit(this, t) || tickCount % 40 == 0) {
			setTarget(LegionBotEntity.pick(this, p, 20.0));
		}
		if (getTarget() == null && distanceToSqr(p) > 24 * 24) {
			teleportTo(p.getX(), p.getY() + 2, p.getZ());
		}
	}

	@Override
	public boolean doHurtTarget(Entity target) {
		ServerPlayer p = wielder();
		return p != null && target instanceof LivingEntity l && DoomCombat.hit(this, l, DoomArmour.damage(p, DoomArmourConfig.IMP_DAMAGE), false);
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		return !(source.getEntity() != null && source.getEntity().getUUID().equals(owner)) && super.hurt(source, amount);
	}

	@Override
	protected boolean shouldDropLoot() {
		return false;
	}

	@Override
	protected boolean shouldDespawnInPeaceful() {
		return false;
	}

	@Override
	public boolean isPreventingPlayerRest(Player player) {
		return false;
	}
}
