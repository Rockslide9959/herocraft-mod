package com.projecthero.mod.space.mars.worm;

import com.mojang.serialization.MapCodec;
import com.projecthero.mod.allmight.AllMightShockwave;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** v0.18.2: the Thumper. On the deep sand of the Crimson Dunes it pounds the ground until a Sandworm comes, which eats it. */
public class ThumperBlock extends Block {
	public static final MapCodec<ThumperBlock> CODEC = simpleCodec(ThumperBlock::new);
	public static final BooleanProperty DOWN = BooleanProperty.create("down");
	/** Beats so far; the worm sets out at the last. */
	public static final IntegerProperty BEATS = IntegerProperty.create("beats", 0, 8);
	private static final VoxelShape SHAPE = box(2, 0, 2, 14, 16, 14);

	public ThumperBlock(Properties p) {
		super(p);
		registerDefaultState(defaultBlockState().setValue(DOWN, false).setValue(BEATS, 0));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
		b.add(DOWN, BEATS);
	}

	@Override
	protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return SHAPE;
	}

	@Override
	protected void onPlace(BlockState s, Level level, BlockPos pos, BlockState old, boolean moved) {
		if (!old.is(this)) {
			level.scheduleTick(pos, this, 20);
		}
	}

	/** Out in the open with deep sand round it. */
	private static boolean works(Level level, BlockPos pos) {
		for (int i = 0; i < 4; i++) {
			if (!WormGround.deep(level, pos.getX() + (i % 2 * 2 - 1) * 2, pos.getZ() + (i / 2 * 2 - 1) * 2)) {
				return false;
			}
		}
		return Math.abs(WormGround.top(level, pos.getX() + 2, pos.getZ()) - pos.getY()) < 5;
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState s, LivingEntity by, ItemStack stack) {
		if (by instanceof ServerPlayer p) {
			boolean ok = works(level, pos), peaceful = level.getDifficulty() == Difficulty.PEACEFUL;
			p.displayClientMessage(Component.translatable("block.projecthero.thumper." + (!ok ? "no_sand" : peaceful ? "peaceful" : "started")).withStyle(ok && !peaceful ? ChatFormatting.GOLD : ChatFormatting.RED), true);
		}
	}

	@Override
	protected void tick(BlockState s, ServerLevel level, BlockPos pos, RandomSource random) {
		boolean down = !s.getValue(DOWN);
		int beats = s.getValue(BEATS);
		if (down) {
			Vec3 at = Vec3.atBottomCenterOf(pos);
			level.playSound(null, pos, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.8f, 0.5f);
			level.playSound(null, pos, SoundEvents.WARDEN_HEARTBEAT, SoundSource.BLOCKS, 3, 0.7f);
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(pos.below())), at.x, at.y + 0.1, at.z, 40, 0.9, 0.1, 0.9, 0.2);
			AllMightShockwave.shake(level, at, 0.25f, 6);
			if (!works(level, pos) || level.getDifficulty() == Difficulty.PEACEFUL) {
				beats = 0;
			} else if (beats < 8) {
				beats++;
			} else if (!WormHunt.near(level, pos, 200) && level.hasNearbyAlivePlayer(at.x, at.y, at.z, 48)) {
				for (Player p : level.players()) {
					if (p.distanceToSqr(at) < 64 * 64) {
						p.displayClientMessage(Component.translatable("entity.projecthero.sandworm.called").withStyle(ChatFormatting.RED), true);
					}
				}
				WormHunt.summon(level, pos, true, false);
			}
		}
		level.setBlock(pos, s.setValue(DOWN, down).setValue(BEATS, beats), UPDATE_CLIENTS);
		level.scheduleTick(pos, this, down ? 8 : 32);
	}
}
