package com.projecthero.mod.kree.block;

import com.mojang.serialization.MapCodec;
import com.projecthero.mod.kree.KreeShip;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * v0.18.7: a Kree <b>shield generator</b> -- a crackling coil drum that feeds its deck's energy-shield doors
 * ({@link ShieldGroup}). Break it (pickaxe quickest) or put {@link #HITS_TO_BREAK} projectiles into it from cover; when the
 * last generator of its group goes down, that group's doors drop ({@link KreeShip#generatorDown}). The ship's own bolts
 * never hurt it.
 */
public class ShieldGeneratorBlock extends Block {
	public static final MapCodec<ShieldGeneratorBlock> CODEC = simpleCodec(ShieldGeneratorBlock::new);
	public static final EnumProperty<ShieldGroup> GROUP = EnergyShieldBlock.GROUP;
	public static final int HITS_TO_BREAK = 3;
	public static final IntegerProperty HITS = IntegerProperty.create("hits", 0, HITS_TO_BREAK - 1);

	public ShieldGeneratorBlock(BlockBehaviour.Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(GROUP, ShieldGroup.ARMOURY).setValue(HITS, 0));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(GROUP, HITS);
	}

	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		BlockState out = super.playerWillDestroy(level, pos, state, player);
		if (level instanceof ServerLevel server) {
			KreeShip.generatorDown(server, pos, state.getValue(GROUP));
		}
		return out;
	}

	@Override
	public void wasExploded(Level level, BlockPos pos, Explosion explosion) {
		super.wasExploded(level, pos, explosion);
		if (level instanceof ServerLevel server) {
			// the state is gone by now: the nearest door group decides (a blast near a generator only ever means its own)
			for (ShieldGroup g : new ShieldGroup[] { ShieldGroup.ARMOURY, ShieldGroup.BRIDGE }) {
				if (EnergyShieldBlock.count(server, pos, g, KreeShip.DOOR_SEARCH) > 0) {
					KreeShip.generatorDown(server, pos, g);
				}
			}
		}
	}

	@Override
	protected void onProjectileHit(Level level, BlockState state, BlockHitResult hit, Projectile projectile) {
		if (!(level instanceof ServerLevel server) || KreeShip.isShipFire(projectile)) {
			return;
		}
		BlockPos pos = hit.getBlockPos();
		int hits = state.getValue(HITS) + 1;
		server.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 12, 0.4, 0.4, 0.4, 0.2);
		if (hits >= HITS_TO_BREAK) {
			destroy(server, pos, state);
		} else {
			server.setBlock(pos, state.setValue(HITS, hits), 3);
			server.playSound(null, pos, SoundEvents.COPPER_BULB_TURN_OFF, SoundSource.BLOCKS, 1.2f, 0.6f);
		}
	}

	/** Blows the generator out (projectiles, tests) and runs the door check. */
	public static void destroy(ServerLevel level, BlockPos pos, BlockState state) {
		level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
		level.sendParticles(ParticleTypes.EXPLOSION, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 1, 0, 0, 0, 0);
		level.playSound(null, pos, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 1.0f, 1.4f);
		KreeShip.generatorDown(level, pos, state.getValue(GROUP));
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (random.nextInt(2) == 0) {
			level.addParticle(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 1.2, pos.getY() + 1.05,
					pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 1.2, 0, 0.05, 0);
		}
		if (random.nextInt(30) == 0) {
			level.playLocalSound(pos, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 0.4f, 1.6f, false);
		}
	}
}
