package com.projecthero.mod.spin.quest.entity;

import com.projecthero.mod.spin.quest.SpinQuest;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * v0.18.2: Gyro Zeppeli in person -- a player model in his own skin, always in the saddle of his {@link GyroHorseEntity}. He teaches the
 * Golden Rectangle and runs the race. Right-click him for the quest screen. Not saved, can't be hurt, drops nothing.
 */
public class GyroEntity extends PathfinderMob {
	public GyroEntity(EntityType<? extends GyroEntity> type, Level level) {
		super(type, level);
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20.0).add(Attributes.MOVEMENT_SPEED, 0.0).add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 16f, 1f));
	}

	@Override
	public void tick() {
		super.tick();
		if (!level().isClientSide() && tickCount > 5 && !(getVehicle() instanceof GyroHorseEntity)) {
			discard(); // he never walks
		}
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND) {
			return InteractionResult.PASS;
		}
		if (player instanceof ServerPlayer sp && SpinQuest.stage(sp) > 0) {
			SpinQuest.sendInfo(sp, true);
		}
		return InteractionResult.sidedSuccess(level().isClientSide());
	}

	@Override
	public boolean isInvulnerableTo(DamageSource source) {
		return !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void doPush(Entity e) {
	}

	@Override
	public boolean canBeLeashed() {
		return false;
	}

	@Override
	protected void dropAllDeathLoot(ServerLevel level, DamageSource source) {
	}
}
