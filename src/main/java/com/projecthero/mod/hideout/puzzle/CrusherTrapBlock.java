package com.projecthero.mod.hideout.puzzle;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;

/**
 * v0.18.7 piston crusher: a ram set in a low ceiling that slams down every {@link #CYCLE} ticks and hits whatever stands
 * in the two blocks under it for {@link #DAMAGE} (and slows it). The model's plate reaches one block down while it is
 * {@link #EXTENDED}. Crushers in a row get staggered phases, so a run needs timing.
 */
public class CrusherTrapBlock extends BaseEntityBlock {
	public static final MapCodec<CrusherTrapBlock> CODEC = simpleCodec(CrusherTrapBlock::new);
	public static final BooleanProperty EXTENDED = BooleanProperty.create("extended");
	public static final int CYCLE = 40;
	/** How long the ram stays down. */
	public static final int DOWN_TICKS = 8;
	public static final float DAMAGE = 9.0f;

	public CrusherTrapBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(EXTENDED, false));
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(EXTENDED);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new Entity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide() ? null
				: createTickerHelper(type, PuzzleBlocks.CRUSHER_ENTITY, (l, p, s, be) -> be.serverTick((ServerLevel) l, p, s));
	}

	/** The space the ram hits: the two blocks under it. */
	public static AABB strikeBox(BlockPos pos) {
		return new AABB(pos.getX(), pos.getY() - 2, pos.getZ(), pos.getX() + 1, pos.getY(), pos.getZ() + 1);
	}

	/** Slams once now: hurts and slows everything living under the ram. Returns how many it hit. */
	public static int slam(ServerLevel level, BlockPos pos) {
		int hit = 0;
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, strikeBox(pos), e -> e.isAlive()
				&& !(e instanceof Player p && (p.isCreative() || p.isSpectator())))) {
			if (e.hurt(level.damageSources().generic(), DAMAGE)) {
				hit++;
			}
			e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1));
		}
		level.playSound(null, pos, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.7f, 0.6f);
		return hit;
	}

	public static class Entity extends BlockEntity {
		/** Offset into the cycle (0..CYCLE-1), set by the builder to stagger a row. */
		public int phase;

		public Entity(BlockPos pos, BlockState state) {
			super(PuzzleBlocks.CRUSHER_ENTITY, pos, state);
		}

		void serverTick(ServerLevel level, BlockPos pos, BlockState state) {
			int t = (int) Math.floorMod(level.getGameTime() + phase, (long) CYCLE);
			boolean down = state.getValue(EXTENDED);
			if (t == 0 && !down) {
				if (!level.hasNearbyAlivePlayer(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 32)) {
					return;
				}
				level.setBlock(pos, state.setValue(EXTENDED, true), 3);
				slam(level, pos);
			} else if (down && t >= DOWN_TICKS) {
				level.setBlock(pos, state.setValue(EXTENDED, false), 3);
				level.playSound(null, pos, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 0.5f, 0.7f);
			} else if (down && t > 0 && t < DOWN_TICKS && t % 4 == 0) {
				slam(level, pos); // keep hitting whoever walks in while it is down
			}
		}

		@Override
		protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
			super.saveAdditional(tag, registries);
			tag.putInt("Phase", phase);
		}

		@Override
		protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
			super.loadAdditional(tag, registries);
			phase = tag.getInt("Phase");
		}
	}
}
