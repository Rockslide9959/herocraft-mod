package com.projecthero.mod.abyssalrig.block;

import com.mojang.serialization.MapCodec;
import com.projecthero.mod.abyssalrig.RigMobs;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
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
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;

/**
 * v0.18.7 Abyssal Research Rig: a <b>Shock Emitter</b> -- a sparking power coupling torn loose in the flooded labs. It
 * runs a {@link #CYCLE}-tick cycle (offset per block so a room's emitters stagger): {@link #IDLE} ticks quiet, then
 * {@link #TELL} ticks of crackling sparks (the warning), then {@link #LIVE} ticks when the water round it is
 * electrified: anyone in water within {@link #RADIUS} takes {@link #DAMAGE} every 10 ticks plus Slowness (the rig's own
 * divers and specimens are insulated). Get out of the water, time it, or break it with a pickaxe -- it drops nothing.
 * Only runs with a player within 24. No saved state ({@code live} is just for the glow).
 */
public class ShockEmitterBlock extends BaseEntityBlock {
	public static final MapCodec<ShockEmitterBlock> CODEC = simpleCodec(ShockEmitterBlock::new);
	public static final BooleanProperty LIVE_STATE = BooleanProperty.create("live");
	public static final int IDLE = 60;
	public static final int TELL = 30;
	public static final int LIVE = 30;
	public static final int CYCLE = IDLE + TELL + LIVE;
	public static final double RADIUS = 5.0;
	public static final float DAMAGE = 4.0f;

	public ShockEmitterBlock(BlockBehaviour.Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(LIVE_STATE, false));
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(LIVE_STATE);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new Ticker(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide() ? null : createTickerHelper(type, RigBlocks.SHOCK_EMITTER_BE, (l, p, s, be) -> serverTick((ServerLevel) l, p, s));
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide()) {
			player.displayClientMessage(Component.translatable("block.projecthero.rig_shock_emitter.use").withStyle(c -> c.withColor(0xFFE45C)), true);
		}
		return InteractionResult.sidedSuccess(level.isClientSide());
	}

	/** Where in its cycle the emitter at {@code pos} is at game time {@code time}. */
	public static int phase(BlockPos pos, long time) {
		long h = pos.asLong() * 0x9E3779B97F4A7C15L;
		int offset = (int) Math.floorMod(h >>> 40, (long) CYCLE);
		return (int) Math.floorMod(time + offset, (long) CYCLE);
	}

	static void serverTick(ServerLevel level, BlockPos pos, BlockState state) {
		int t = phase(pos, level.getGameTime());
		boolean live = t >= IDLE + TELL;
		if (state.getValue(LIVE_STATE) != live) {
			level.setBlock(pos, state.setValue(LIVE_STATE, live), 3);
		}
		if (t % 5 != 0 || level.getNearestPlayer(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 24, false) == null) {
			return;
		}
		double x = pos.getX() + 0.5, y = pos.getY() + 0.5, z = pos.getZ() + 0.5;
		if (t >= IDLE && !live) {
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y, z, 8, 0.5, 0.5, 0.5, 0.15);
			if (t % 10 == 0) {
				level.playSound(null, pos, SoundEvents.BEEHIVE_WORK, SoundSource.BLOCKS, 1.4f, 2.0f);
			}
		} else if (live) {
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y, z, 30, RADIUS * 0.5, 1.2, RADIUS * 0.5, 0.4);
			level.sendParticles(ParticleTypes.GLOW, x, y, z, 6, RADIUS * 0.4, 1.0, RADIUS * 0.4, 0.05);
			if (t % 10 == 0) {
				level.playSound(null, pos, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.BLOCKS, 0.6f, 1.8f);
				electrify(level, pos);
			}
		}
	}

	/** One jolt: every living thing in water within {@link #RADIUS} (bar the rig's own) is shocked. Returns how many. */
	public static int electrify(ServerLevel level, BlockPos pos) {
		int n = 0;
		AABB box = new AABB(pos).inflate(RADIUS);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive() && e.isInWaterOrBubble() && !RigMobs.isRigMob(e)
				&& !(e instanceof Player p && (p.isCreative() || p.isSpectator())))) {
			if (e.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > RADIUS * RADIUS) {
				continue;
			}
			if (e.hurt(level.damageSources().lightningBolt(), DAMAGE)) {
				e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1));
				n++;
			}
		}
		return n;
	}

	/** Only exists so the block can tick. */
	public static final class Ticker extends BlockEntity {
		public Ticker(BlockPos pos, BlockState state) {
			super(RigBlocks.SHOCK_EMITTER_BE, pos, state);
		}
	}
}
