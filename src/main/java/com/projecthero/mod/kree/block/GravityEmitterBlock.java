package com.projecthero.mod.kree.block;

import com.mojang.serialization.MapCodec;
import com.projecthero.mod.kree.KreeShip;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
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
import net.minecraft.world.phys.AABB;

/**
 * v0.18.7: a broken <b>gravity plate</b> in the deck. The column of air above it (up to the first solid block,
 * {@link #MAX_HEIGHT} at most) has lost its gravity: anyone in it floats up (Levitation) and drifts down slowly once out
 * (Slow Falling), so a fall out of the field never hurts. A row of plates makes a floating corridor; a block of them a lift
 * shaft. The crew's mag-boots ignore it. Unbreakable.
 */
public class GravityEmitterBlock extends BaseEntityBlock {
	public static final MapCodec<GravityEmitterBlock> CODEC = simpleCodec(GravityEmitterBlock::new);
	public static final int MAX_HEIGHT = 16;
	public static final int PULSE_TICKS = 4;

	public GravityEmitterBlock(BlockBehaviour.Properties props) {
		super(props);
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return CODEC;
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new GravityEmitterBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide ? null : createTickerHelper(type, KreeBlocks.GRAVITY_BE, (l, p, s, be) -> {
			if (l.getGameTime() % PULSE_TICKS == 0) {
				pulse((ServerLevel) l, p);
			}
		});
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		for (int i = 0; i < 2; i++) {
			level.addParticle(ParticleTypes.REVERSE_PORTAL, pos.getX() + random.nextDouble(), pos.getY() + 1.1 + random.nextDouble() * 3,
					pos.getZ() + random.nextDouble(), 0, 0.08, 0);
		}
	}

	/** How tall the field is: air above the plate up to the first block that stops a player. */
	public static int fieldHeight(Level level, BlockPos pos) {
		int h = 0;
		for (int dy = 1; dy <= MAX_HEIGHT; dy++) {
			BlockPos p = pos.above(dy);
			if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty()) {
				break;
			}
			h = dy;
		}
		return h;
	}

	/** One pulse: everyone in the field floats. Returns how many. */
	public static int pulse(ServerLevel level, BlockPos pos) {
		int h = fieldHeight(level, pos);
		if (h == 0) {
			return 0;
		}
		AABB field = new AABB(pos.getX(), pos.getY() + 1.0, pos.getZ(), pos.getX() + 1.0, pos.getY() + 1.0 + h, pos.getZ() + 1.0);
		int n = 0;
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, field, e -> e.isAlive() && !KreeShip.isCrew(e)
				&& !(e instanceof Player p && p.getAbilities().flying))) {
			e.addEffect(new MobEffectInstance(MobEffects.LEVITATION, PULSE_TICKS * 3, 0, false, false, true));
			e.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 60, 0, false, false, true));
			n++;
		}
		return n;
	}
}
