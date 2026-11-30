package com.projecthero.mod.ironman.fabricator;

import com.projecthero.mod.ironman.IronManBlocks;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.item.IronManItems;

import com.mojang.serialization.MapCodec;

import net.minecraft.ChatFormatting;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The Iron Man Suit Platform block (spec section 33).
 * <ul>
 *   <li>right-click with an Iron Man armour piece: store it;</li>
 *   <li>(v0.14.27: the platform has no reserve -- every docked suit charges + repairs at a flat 10/s)</li>
 *   <li>right-click empty-handed (Tony Stark): open the platform GUI (slots + energy);</li>
 *   <li>sneak + right-click: unfold a carried Mark 5 Suitcase onto the rack.</li>
 *   <li>v0.15.4: suiting up / down is done on a Stark Gantry Floor within 20 blocks
 *       ({@link com.projecthero.mod.ironman.gantry.StarkGantry}), no longer at the platform itself.</li>
 * </ul>
 *
 * <p>v0.14.21 model: a Hall-of-Armor display -- an octagonal floor plate with a cyan light ring, and behind it a
 * gantry (posts, light-striped back spine, shoulder clamps, an overhead header with a lift emitter) that rises
 * 1.75 blocks so it frames the racked suit. The gantry sits at the back and the block faces the player who placed it
 * ({@link #FACING}). The hit box is the floor plate plus the gantry's lower block (the part above one block high is
 * visual only).
 */
public class IronManSuitPlatformBlock extends BaseEntityBlock {
	public static final MapCodec<IronManSuitPlatformBlock> CODEC = simpleCodec(IronManSuitPlatformBlock::new);
	public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

	/** Hit box: the floor plate + the rear gantry (model pixels, front = north). */
	private static final Map<Direction, VoxelShape> SHAPES = IronManBlockShapes.byFacing(
			new double[] {0, 0, 0, 16, 2.5, 16},
			new double[] {0.5, 2.5, 13, 15.5, 16, 15.5});

	public IronManSuitPlatformBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	/** The open side (gantry at the back) faces the player who placed it. */
	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		return state.rotate(mirror.getRotation(state.getValue(FACING)));
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPES.get(state.getValue(FACING));
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return CODEC;
	}

	/**
	 * Give the racked suit back when the platform is broken. Without this, mining a platform holding a
	 * fully-fabricated Mark 50 destroyed it outright -- the block's loot table only ever drops the
	 * block. The stacks dropped are the stored ones, so the suit's carried charge and integrity come
	 * with it.
	 *
	 * <p>This is also the <em>only</em> place the {@link com.projecthero.mod.ironman.data.StarkPlatformRegistry}
	 * entry is dropped. It used to be done from the block entity's {@code setRemoved}, but vanilla
	 * calls that on chunk unload too, which deleted the record that exists specifically so a suit can
	 * be called off a platform in an unloaded chunk. {@code onRemove} fires only when the block itself
	 * actually changes, which is the real "this platform is gone" signal.
	 */
	@Override
	protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
		if (!state.is(newState.getBlock())) {
			if (level.getBlockEntity(pos) instanceof net.minecraft.world.Container c) {
				net.minecraft.world.Containers.dropContents(level, pos, c);
			}
			if (level instanceof ServerLevel sl) {
				com.projecthero.mod.ironman.data.StarkPlatformRegistry.get(sl).remove(sl, pos);
			}
		}
		super.onRemove(state, level, pos, newState, movedByPiston);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new IronManSuitPlatformBlockEntity(pos, state);
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.LivingEntity placer,
			ItemStack stack) {
		super.setPlacedBy(level, pos, state, placer, stack);
		if (!level.isClientSide() && placer instanceof ServerPlayer player
				&& level.getBlockEntity(pos) instanceof IronManSuitPlatformBlockEntity be) {
			be.bindTo(player.getUUID());
		}
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide() ? null
				: createTickerHelper(type, IronManBlocks.SUIT_PLATFORM_BE, IronManSuitPlatformBlockEntity::serverTick);
	}

	@Override
	protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
			Player player, InteractionHand hand, BlockHitResult hit) {
		if (!(level.getBlockEntity(pos) instanceof IronManSuitPlatformBlockEntity be)) {
			return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
		}
		if (stack.getItem() instanceof com.projecthero.mod.ironman.item.StarkAttacheItem) {
			// v0.17.7 (user): the folded Mk III / Mk V is set down and racked by the platform's arms
			if (!level.isClientSide() && player instanceof ServerPlayer sp) {
				rackAttache(level, pos, be, sp, hand, stack);
			}
			return ItemInteractionResult.sidedSuccess(level.isClientSide());
		}
		if (IronManSuitPlatformBlockEntity.platformForm(stack) != null) { // v0.14.30: the case unfolds onto the rack (v0.16.7: any Era II packed item)
			if (!level.isClientSide()) {
				unfoldCase(level, pos, be, player, stack);
			}
			return ItemInteractionResult.sidedSuccess(level.isClientSide());
		}
		if (stack.is(IronManItems.HULKBUSTER_UPLINK)) { // v0.16.7 (user): a loaded Uplink racks the Hulkbuster
			if (!level.isClientSide()) {
				rackUplink(level, pos, be, player, stack);
			}
			return ItemInteractionResult.sidedSuccess(level.isClientSide());
		}
		if (stack.getItem() instanceof com.projecthero.mod.ironman.item.SuitCrateItem) { // v0.16.7: racks a crated Era I suit
			if (!level.isClientSide() && player instanceof ServerPlayer sp) {
				com.projecthero.mod.ironman.item.SuitCrateItem.rackOn(sp, be, stack);
			}
			return ItemInteractionResult.sidedSuccess(level.isClientSide());
		}
		if (stack.getItem() instanceof com.projecthero.mod.ironman.item.IronManArmorItem) {
			if (!level.isClientSide() && be.store(stack)) {
				((ServerLevel) level).playSound(null, pos, SoundEvents.NETHERITE_BLOCK_PLACE, SoundSource.BLOCKS, 0.8f, 1.0f);
			}
			return ItemInteractionResult.sidedSuccess(level.isClientSide());
		}
		// v0.14.27: the platform has no reserve any more -- Reactor Cores are no longer fed to it
		return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
	}

	/** v0.16.7 (user): rack the Hulkbuster out of its Uplink, with feedback either way. Public for the screen's shift-click. */
	public static void rackUplink(Level level, BlockPos pos, IronManSuitPlatformBlockEntity be, Player player, ItemStack uplink) {
		// v0.16.7 (user): why it can't (the suit is down, an old spent one) -- a dead (re-linked) key is recycled
		String why = level.getServer() == null ? null : com.projecthero.mod.ironman.crate.HulkbusterCrate.rackRefusal(level.getServer(), uplink);
		if ("uplink_dead".equals(why)) {
			uplink.shrink(1);
			player.getInventory().setChanged();
			player.displayClientMessage(Component.translatable("message.projecthero.suit_platform.uplink_recycled").withStyle(ChatFormatting.GRAY), true);
			return;
		}
		if (why != null) {
			player.displayClientMessage(Component.translatable("message.projecthero.suit_platform." + why).withStyle(ChatFormatting.RED), true);
			return;
		}
		if (be.storeUplink(player, uplink)) {
			((ServerLevel) level).playSound(null, pos, SoundEvents.NETHERITE_BLOCK_PLACE, SoundSource.BLOCKS, 0.9f, 0.7f);
			com.projecthero.mod.ironman.IronManSounds.play(player, com.projecthero.mod.ironman.IronManSounds.SERVO, 0.8f, 0.8f);
			player.displayClientMessage(Component.translatable("message.projecthero.suit_platform.uplink_racked").withStyle(ChatFormatting.AQUA), true);
		} else {
			player.displayClientMessage(Component.translatable("message.projecthero.suit_platform.uplink_refused").withStyle(ChatFormatting.RED), true);
		}
	}

	/**
	 * v0.17.7 (user): rack a Stark attache case (the folded Mk III / Mk V) -- it leaves the hand, the arms pick it up, unfold
	 * it and clamp the pieces on ({@link PlatformAttacheIntake}). Refused, with the reason, while the platform is busy, holds a
	 * suit, or the case is someone else's / empty, or while this player is mid fold / unfold. Public for the gametests.
	 */
	public static boolean rackAttache(Level level, BlockPos pos, IronManSuitPlatformBlockEntity be, ServerPlayer player,
			InteractionHand hand, ItemStack caseStack) {
		if (com.projecthero.mod.ironman.ability.era1.EraOneAttache.unfolding(player)
				|| com.projecthero.mod.ironman.ability.era1.EraOneAttache.foldAnimating(player)) {
			player.displayClientMessage(Component.translatable("message.projecthero.suit_platform.attache_busy_you")
					.withStyle(ChatFormatting.RED), true);
			return false;
		}
		String suitId = com.projecthero.mod.ironman.ability.era1.EraOneAttache.suitId(caseStack);
		String why = be.storeAttache(player, caseStack);
		if (why != null) {
			player.displayClientMessage(Component.translatable(why).withStyle(ChatFormatting.RED), true);
			return false;
		}
		player.swing(hand, true);
		com.projecthero.mod.ironman.suit.IronManSuit suit = suitId == null ? null : com.projecthero.mod.ironman.suit.IronManSuits.byId(suitId);
		Component name = suit == null ? caseStack.getHoverName() : Component.translatable(suit.nameKey());
		player.displayClientMessage(Component.translatable("message.projecthero.suit_platform.attache_racking", name)
				.withStyle(ChatFormatting.AQUA), true);
		return true;
	}

	/** v0.14.30: unfold a Mark 5 Suitcase into its armour on this platform, with feedback either way. */
	private static void unfoldCase(Level level, BlockPos pos, IronManSuitPlatformBlockEntity be, Player player, ItemStack caseStack) {
		// v0.16.7 (user): any Era II packed item -- the messages name it (they used to say "Mark 5 Suitcase")
		Component name = caseStack.getHoverName().copy();
		if (be.storeSuitcase(player, caseStack)) {
			((ServerLevel) level).playSound(null, pos, SoundEvents.NETHERITE_BLOCK_PLACE, SoundSource.BLOCKS, 0.9f, 0.8f);
			player.displayClientMessage(Component.translatable("message.projecthero.ironman.case_to_platform", name).withStyle(ChatFormatting.AQUA), true);
		} else {
			player.displayClientMessage(Component.translatable("message.projecthero.ironman.case_platform_full").withStyle(ChatFormatting.RED), true);
		}
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
			BlockHitResult hit) {
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (!(player instanceof ServerPlayer serverPlayer)
				|| !(level.getBlockEntity(pos) instanceof IronManSuitPlatformBlockEntity be)) {
			return InteractionResult.PASS;
		}
		if (!TonyStark.hasPower(serverPlayer)) {
			serverPlayer.displayClientMessage(
					Component.translatable("message.projecthero.ironman.armor_rejects").withStyle(ChatFormatting.RED), true);
			return InteractionResult.SUCCESS;
		}
		if (player.isShiftKeyDown()) {
			// v0.14.30: a carried Mark 5 Suitcase unfolds onto the rack. (v0.15.4: the old Sneak + right-click retrieve is
			// gone -- a worn suit comes off on a Stark Gantry Floor, which says so here.)
			for (ItemStack carried : serverPlayer.getInventory().items) {
				if (IronManSuitPlatformBlockEntity.platformForm(carried) != null // v0.16.7: any Era II packed item holding a suit
						&& (com.projecthero.mod.ironman.item.SuitcaseContents.isLegacyEmpty(carried) || !com.projecthero.mod.ironman.item.SuitcaseContents.isEmpty(carried))) {
					unfoldCase(level, pos, be, serverPlayer, carried);
					return InteractionResult.SUCCESS;
				}
			}
			serverPlayer.displayClientMessage(Component.translatable("message.projecthero.ironman.platform_use_gantry")
					.withStyle(ChatFormatting.AQUA), true);
			return InteractionResult.SUCCESS;
		}
		serverPlayer.openMenu(be);
		return InteractionResult.SUCCESS;
	}
}
