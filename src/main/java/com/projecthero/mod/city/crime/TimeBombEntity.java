package com.projecthero.mod.city.crime;

import com.projecthero.mod.crime.CrimeConfig;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** City v2 part 6: a bomb with a clock. Hold use on it to cut the wires. Never saved: it goes with its crime. */
public class TimeBombEntity extends Entity {
	private static final EntityDataAccessor<Integer> LEFT = SynchedEntityData.defineId(TimeBombEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> SAFE = SynchedEntityData.defineId(TimeBombEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Float> CUT = SynchedEntityData.defineId(TimeBombEntity.class, EntityDataSerializers.FLOAT);

	private long lastCut;
	private ServerPlayer by;

	public TimeBombEntity(EntityType<? extends TimeBombEntity> type, Level level) {
		super(type, level);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(LEFT, 2000);
		b.define(SAFE, false);
		b.define(CUT, 0f);
	}

	/** Ticks until it goes off, or -1 to keep it from ticking down. */
	public void left(int ticks) {
		entityData.set(LEFT, ticks);
	}

	public int left() {
		return entityData.get(LEFT);
	}

	public boolean safe() {
		return entityData.get(SAFE);
	}

	/** How far the wires are cut, 0..1. */
	public float cut() {
		return entityData.get(CUT);
	}

	/** Who made it safe, or null. */
	public ServerPlayer defusedBy() {
		return by;
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel sl) || safe()) {
			return;
		}
		int left = left();
		if (left > 0) {
			left(left - 1);
			int beat = left < 200 ? 10 : 20;
			if (left % beat == 0) {
				sl.playSound(null, this, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.HOSTILE, 0.8f, left < 200 ? 1.9f : 1.5f);
			}
		}
		if (cut() > 0 && sl.getGameTime() - lastCut > 12) {
			entityData.set(CUT, 0f); // let go: from the start
		}
	}

	@Override
	public InteractionResult interact(Player player, InteractionHand hand) {
		if (safe() || player.isSpectator()) {
			return InteractionResult.PASS;
		}
		if (player instanceof ServerPlayer sp && hand == InteractionHand.MAIN_HAND) {
			long now = level().getGameTime();
			long step = Math.min(6, Math.max(0, now - lastCut));
			lastCut = now;
			float cut = cut() + (cut() == 0 ? 0.02f : step / (float) (CrimeConfig.city().defuseSeconds * 20));
			entityData.set(CUT, Math.min(1, cut));
			int bars = Math.round(Math.min(1, cut) * 12);
			sp.displayClientMessage(Component.translatable("event.projecthero.crime.sabotage.cutting").append(" ").append(Component.literal("|".repeat(bars)).withStyle(ChatFormatting.GREEN))
					.append(Component.literal("|".repeat(12 - bars)).withStyle(ChatFormatting.DARK_GRAY)), true);
			if (cut >= 1) {
				defuse(sp);
			} else if (now % 2 == 0) {
				level().playSound(null, this, SoundEvents.SHEEP_SHEAR, SoundSource.PLAYERS, 0.4f, 1.6f);
			}
		}
		return InteractionResult.sidedSuccess(level().isClientSide());
	}

	public void defuse(ServerPlayer who) {
		by = who;
		entityData.set(SAFE, true);
		level().playSound(null, this, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 1, 0.8f);
		if (level() instanceof ServerLevel sl) {
			sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 0.6, getZ(), 12, 0.4, 0.3, 0.4, 0);
		}
	}

	@Override
	public boolean isPickable() {
		return !isRemoved();
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag t) {
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag t) {
	}
}
