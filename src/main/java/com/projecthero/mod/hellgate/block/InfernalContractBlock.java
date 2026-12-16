package com.projecthero.mod.hellgate.block;

import com.mojang.serialization.MapCodec;
import com.projecthero.mod.hellgate.HellGateClearing;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import org.joml.Vector3f;

/**
 * v0.18.7 Hell Gate: an <b>Infernal Contract</b> -- a soul's contract, unrolled on a blackstone pedestal in the Hall of Contracts.
 * The sign behind it names the soul, the year it was sealed and its term. Use it once to <b>sign</b> it in blood (costs
 * {@link #BLOOD_PRICE} health; {@code stage} 1, the seal glows), again to <b>burn</b> it ({@code stage} 2, ash). The throne door
 * opens when every contract whose term has run out by the Gate's year ({@code expired}) is burned and no other one is; burning
 * a contract still owed resets the whole hall and the hellfire bites back ({@link HellGateClearing#contractBurned}). Unbreakable.
 */
public class InfernalContractBlock extends Block {
	public static final MapCodec<InfernalContractBlock> CODEC = simpleCodec(InfernalContractBlock::new);
	public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 2);
	public static final BooleanProperty EXPIRED = BooleanProperty.create("expired");
	public static final int UNSIGNED = 0;
	public static final int SIGNED = 1;
	public static final int BURNED = 2;
	public static final float BLOOD_PRICE = 2f;
	private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 13, 15);
	private static final DustParticleOptions BLOOD = new DustParticleOptions(new Vector3f(0.6f, 0.02f, 0.02f), 1.0f);

	public InfernalContractBlock(BlockBehaviour.Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(STAGE, UNSIGNED).setValue(EXPIRED, false));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(STAGE, EXPIRED);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return SHAPE;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(level instanceof ServerLevel server)) {
			return InteractionResult.SUCCESS;
		}
		interact(server, pos, state, player);
		return InteractionResult.CONSUME;
	}

	/** One use: sign, burn, or say it is ash. Returns the new stage. */
	public static int interact(ServerLevel level, BlockPos pos, BlockState state, Player player) {
		int stage = state.getValue(STAGE);
		double x = pos.getX() + 0.5, y = pos.getY() + 0.9, z = pos.getZ() + 0.5;
		if (stage == UNSIGNED) {
			if (!player.isCreative()) {
				player.hurt(level.damageSources().magic(), BLOOD_PRICE);
			}
			level.setBlock(pos, state.setValue(STAGE, SIGNED), 3);
			level.sendParticles(BLOOD, x, y, z, 14, 0.25, 0.05, 0.25, 0.0);
			level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1.0f, 0.6f);
			level.playSound(null, pos, SoundEvents.PLAYER_HURT_SWEET_BERRY_BUSH, SoundSource.PLAYERS, 0.6f, 0.6f);
			player.displayClientMessage(Component.translatable("block.projecthero.infernal_contract.signed").withStyle(ChatFormatting.DARK_RED), true);
			return SIGNED;
		}
		if (stage == SIGNED) {
			BlockState burned = state.setValue(STAGE, BURNED);
			level.setBlock(pos, burned, 3);
			level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x, y, z, 18, 0.25, 0.25, 0.25, 0.02);
			level.sendParticles(ParticleTypes.LARGE_SMOKE, x, y + 0.3, z, 6, 0.2, 0.2, 0.2, 0.01);
			level.playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 1.0f, 0.7f);
			HellGateClearing.contractBurned(level, pos, burned, player);
			return level.getBlockState(pos).is(HellGateBlocks.CONTRACT) ? level.getBlockState(pos).getValue(STAGE) : BURNED;
		}
		player.displayClientMessage(Component.translatable("block.projecthero.infernal_contract.ash").withStyle(ChatFormatting.GRAY), true);
		return BURNED;
	}
}
