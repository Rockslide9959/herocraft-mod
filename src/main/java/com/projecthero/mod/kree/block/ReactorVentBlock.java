package com.projecthero.mod.kree.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.AABB;

/**
 * v0.18.7: a <b>reactor vent</b> in the engine core's deck. It runs on the world clock, {@link #CYCLE} ticks round:
 * quiet, then {@link #WARN_TICKS} of hissing smoke (the warning), then {@link #VENT_TICKS} of a roaring plasma plume
 * {@link #PLUME_HEIGHT} high ({@link #DAMAGE} every {@link #HURT_EVERY} ticks and set alight). Vents on alternate squares of
 * the deck run half a cycle apart, so there is always a safe square to step to. The ship's crew is immune. Unbreakable.
 */
public class ReactorVentBlock extends BaseEntityBlock {
	public static final MapCodec<ReactorVentBlock> CODEC = simpleCodec(ReactorVentBlock::new);
	public static final EnumProperty<Stage> STAGE = EnumProperty.create("stage", Stage.class);
	public static final int CYCLE = 120;
	public static final int WARN_TICKS = 30;
	public static final int VENT_TICKS = 30;
	public static final int PLUME_HEIGHT = 4;
	public static final float DAMAGE = 3.0f;
	public static final int HURT_EVERY = 5;

	public enum Stage implements net.minecraft.util.StringRepresentable {
		IDLE, WARN, VENT;

		@Override
		public String getSerializedName() {
			return name().toLowerCase(java.util.Locale.ROOT);
		}
	}

	public ReactorVentBlock(BlockBehaviour.Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(STAGE, Stage.IDLE));
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> builder) {
		builder.add(STAGE);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new ReactorVentBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide ? null : createTickerHelper(type, KreeBlocks.VENT_BE, (l, p, s, be) -> serverTick((ServerLevel) l, p, s));
	}

	/** Where this vent is in its cycle (0..CYCLE-1) at {@code gameTime}: alternate squares half a cycle apart. */
	public static int phase(BlockPos pos, long gameTime) {
		int offset = ((pos.getX() + pos.getZ()) & 1) == 0 ? 0 : CYCLE / 2;
		return (int) Math.floorMod(gameTime + offset, (long) CYCLE);
	}

	public static Stage stageAt(int phase) {
		if (phase >= CYCLE - VENT_TICKS) {
			return Stage.VENT;
		}
		if (phase >= CYCLE - VENT_TICKS - WARN_TICKS) {
			return Stage.WARN;
		}
		return Stage.IDLE;
	}

	static void serverTick(ServerLevel level, BlockPos pos, BlockState state) {
		int phase = phase(pos, level.getGameTime());
		Stage stage = stageAt(phase);
		if (state.getValue(STAGE) != stage) {
			level.setBlock(pos, state.setValue(STAGE, stage), 2);
			if (stage == Stage.WARN) {
				level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.7f, 0.6f);
			} else if (stage == Stage.VENT) {
				level.playSound(null, pos, SoundEvents.BLAZE_SHOOT, SoundSource.BLOCKS, 1.0f, 0.5f);
			}
		}
		double x = pos.getX() + 0.5, y = pos.getY() + 1.0, z = pos.getZ() + 0.5;
		if (stage == Stage.WARN && phase % 3 == 0) {
			level.sendParticles(ParticleTypes.SMOKE, x, y + 0.1, z, 3, 0.25, 0.05, 0.25, 0.02);
		} else if (stage == Stage.VENT) {
			if (phase % 2 == 0) {
				level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x, y + 0.2, z, 6, 0.2, 0.1, 0.2, 0.12);
				level.sendParticles(ParticleTypes.FLAME, x, y + PLUME_HEIGHT * 0.5, z, 4, 0.2, PLUME_HEIGHT * 0.3, 0.2, 0.02);
			}
			if (phase % HURT_EVERY == 0) {
				burn(level, pos);
			}
		}
	}

	/** One scorch: everyone (not the crew, not creative) in the plume. Returns how many were hit. */
	public static int burn(ServerLevel level, BlockPos pos) {
		AABB plume = new AABB(pos.getX() + 0.1, pos.getY() + 1.0, pos.getZ() + 0.1, pos.getX() + 0.9, pos.getY() + 1.0 + PLUME_HEIGHT, pos.getZ() + 0.9);
		int n = 0;
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, plume, e -> e.isAlive() && !com.projecthero.mod.kree.KreeShip.isCrew(e)
				&& !(e instanceof Player p && (p.isCreative() || p.isSpectator())))) {
			DamageSource src = level.damageSources().inFire();
			if (e.hurt(src, DAMAGE)) {
				n++;
			}
			e.igniteForSeconds(3);
		}
		return n;
	}
}
