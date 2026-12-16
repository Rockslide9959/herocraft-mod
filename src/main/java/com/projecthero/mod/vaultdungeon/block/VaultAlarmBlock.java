package com.projecthero.mod.vaultdungeon.block;

import org.joml.Vector3f;

import com.mojang.serialization.MapCodec;
import com.projecthero.mod.vaultdungeon.VaultGuards;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * v0.17.5: a <b>laser tripwire</b> emitter. A tripwire hook hangs on its {@link #FACING} side and a red laser (client
 * dust, drawn along the wire) crosses the corridor. The first time anything powers it -- the wire snaps -- it fires once
 * ({@link #SPENT}): v0.18.7, a laser discharge along the wire ({@link #zap}; until v0.18.7 it called a squad). Break it first and the
 * trap is disarmed.
 */
public class VaultAlarmBlock extends HorizontalDirectionalBlock {
	public static final MapCodec<VaultAlarmBlock> CODEC = simpleCodec(VaultAlarmBlock::new);
	public static final BooleanProperty SPENT = BooleanProperty.create("spent");
	/** How far the laser is drawn (blocks). */
	public static final int LASER_REACH = 10;
	private static final DustParticleOptions LASER = new DustParticleOptions(new Vector3f(1.0f, 0.08f, 0.05f), 0.55f);

	public VaultAlarmBlock(BlockBehaviour.Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.EAST).setValue(SPENT, false));
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, SPENT);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection());
	}

	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor, BlockPos fromPos, boolean moving) {
		super.neighborChanged(state, level, pos, neighbor, fromPos, moving);
		// only a player nearby can set it off (a guard wandering into the wire with nobody around changes nothing)
		if (level instanceof ServerLevel server && !state.getValue(SPENT) && level.hasNeighborSignal(pos)
				&& !com.projecthero.mod.vaultdungeon.VaultClearing.playersNear(server, pos, 16).stream().noneMatch(p -> p.gameMode.isSurvival())) {
			level.setBlock(pos, state.setValue(SPENT, true), 3);
			zap(server, pos, state.getValue(FACING));
		}
	}

	/** Damage of the laser's discharge. */
	public static final float ZAP = 6f;

	/**
	 * v0.18.7 (the alarm is gone -- no more squad): the snapped laser discharges along the wire. Every survival player
	 * within a block of the 4-block beam takes {@link #ZAP} damage and Slowness II for 3 s. Returns how many were hit.
	 */
	public static int zap(ServerLevel level, BlockPos pos, Direction facing) {
		net.minecraft.world.phys.AABB beam = new net.minecraft.world.phys.AABB(pos).expandTowards(facing.getStepX() * 4, 0, facing.getStepZ() * 4).inflate(1.0, 1.0, 1.0);
		level.playSound(null, pos, net.minecraft.sounds.SoundEvents.BEACON_DEACTIVATE, net.minecraft.sounds.SoundSource.BLOCKS, 1.6f, 1.8f);
		level.playSound(null, pos, net.minecraft.sounds.SoundEvents.LIGHTNING_BOLT_IMPACT, net.minecraft.sounds.SoundSource.BLOCKS, 0.6f, 1.8f);
		for (int i = 1; i <= 4; i++) {
			level.sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5 + facing.getStepX() * i, pos.getY() + 0.5,
					pos.getZ() + 0.5 + facing.getStepZ() * i, 8, 0.2, 0.3, 0.2, 0.15);
		}
		int n = 0;
		for (net.minecraft.server.level.ServerPlayer p : level.getEntitiesOfClass(net.minecraft.server.level.ServerPlayer.class, beam,
				p -> p.gameMode.isSurvival() && p.isAlive())) {
			p.hurt(level.damageSources().lightningBolt(), ZAP);
			p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
			n++;
		}
		return n;
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (state.getValue(SPENT)) {
			return;
		}
		Direction d = state.getValue(FACING);
		int len = 0;
		for (int i = 1; i <= LASER_REACH; i++) {
			BlockState s = level.getBlockState(pos.relative(d, i));
			if (!(s.isAir() || s.is(Blocks.TRIPWIRE) || s.is(Blocks.TRIPWIRE_HOOK))) {
				break;
			}
			len = i;
		}
		double y = pos.getY() + 0.18;
		for (int k = 0; k < 6; k++) {
			double t = 0.5 + random.nextDouble() * (len + 0.5 - 0.5);
			level.addParticle(LASER, pos.getX() + 0.5 + d.getStepX() * t, y, pos.getZ() + 0.5 + d.getStepZ() * t, 0, 0, 0);
		}
	}
}
