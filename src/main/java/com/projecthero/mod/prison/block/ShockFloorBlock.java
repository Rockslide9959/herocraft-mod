package com.projecthero.mod.prison.block;

import com.mojang.serialization.MapCodec;
import com.projecthero.mod.prison.PrisonAllies;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * v0.18.7 Supervillain Prison: an <b>Electrified Floor</b> plate. It pulses: {@link #LIVE_TICKS} live, then the same
 * dead, in waves across the floor (the phase shifts with {@code x + z}, so a striped corridor has a safe lane that
 * moves). Standing on a live plate: {@link #DAMAGE} (lightning) + a short Slowness, sparks and a crackle. Prison inmates,
 * guards and the bosses wear insulated soles and are never hurt. No block entity: the phase is worked out from the game
 * time, on both sides (the client shows sparks only while live).
 */
public class ShockFloorBlock extends Block {
	public static final MapCodec<ShockFloorBlock> CODEC = simpleCodec(ShockFloorBlock::new);
	public static final int LIVE_TICKS = 30;
	public static final float DAMAGE = 3.0f;

	public ShockFloorBlock(BlockBehaviour.Properties props) {
		super(props);
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	/** Whether the plate at {@code pos} is live right now. */
	public static boolean live(Level level, BlockPos pos) {
		long phase = level.getGameTime() + Math.floorMod(pos.getX() + pos.getZ(), 4) * (LIVE_TICKS / 2L);
		return (phase / LIVE_TICKS) % 2 == 0;
	}

	@Override
	public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
		if (level instanceof ServerLevel server && entity instanceof LivingEntity living && live(level, pos)) {
			shock(server, pos, living);
		}
		super.stepOn(level, pos, state, entity);
	}

	/** One zap (the hurt cooldown keeps it to one every half second). Test hook too. */
	public static boolean shock(ServerLevel level, BlockPos pos, LivingEntity e) {
		if (!e.isAlive() || PrisonAllies.isPrisoner(e) || e instanceof Player p && (p.isCreative() || p.isSpectator())) {
			return false;
		}
		if (e.invulnerableTime > 0) {
			return false;
		}
		boolean hurt = e.hurt(level.damageSources().lightningBolt(), DAMAGE);
		if (hurt) {
			e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 1));
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, e.getX(), e.getY() + 0.2, e.getZ(), 14, 0.3, 0.2, 0.3, 0.25);
			level.playSound(null, pos, SoundEvents.BEEHIVE_WORK, SoundSource.BLOCKS, 0.9f, 2.0f);
			level.playSound(null, pos, SoundEvents.REDSTONE_TORCH_BURNOUT, SoundSource.BLOCKS, 0.6f, 1.6f);
		}
		return hurt;
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (!live(level, pos)) {
			return;
		}
		for (int i = 0; i < 2; i++) {
			level.addParticle(ParticleTypes.ELECTRIC_SPARK, pos.getX() + random.nextDouble(), pos.getY() + 1.02, pos.getZ() + random.nextDouble(),
					(random.nextDouble() - 0.5) * 0.2, 0.08, (random.nextDouble() - 0.5) * 0.2);
		}
		if (random.nextInt(14) == 0) {
			level.playLocalSound(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, SoundEvents.BEEHIVE_WORK, SoundSource.BLOCKS, 0.25f, 2.0f, false);
		}
	}
}
