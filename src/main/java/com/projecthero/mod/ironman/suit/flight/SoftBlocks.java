package com.projecthero.mod.ironman.suit.flight;

import java.util.function.BooleanSupplier;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.hero.power.p05.GeoTerrain;

import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * v0.18.11 (user: "make it so that the armour can break soft blocks like grass or leaves or sand or glass ... but only if they have to"):
 * what a called suit may break or open when there is no open way, and how. Which blocks: the tag {@code projecthero:suit_can_break}.
 */
final class SoftBlocks {
	static final TagKey<Block> TAG = TagKey.create(Registries.BLOCK, ProjectHeroMod.id("suit_can_break"));
	/** Sand and gravel piled higher than this over a block would close the hole again: not there. */
	static final int PILE = 6;

	private SoftBlocks() {
	}

	/** In the tag, and nothing that must never go: unbreakable, holding something, or full of water. What a hand can open is opened, never broken. */
	static boolean soft(BlockState s) {
		return s.is(TAG) && !handy(s) && !s.hasBlockEntity() && s.getFluidState().isEmpty()
				&& s.getDestroySpeed(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO) >= 0;
	}

	/** A shut door, trapdoor or gate, iron ones too: it is opened, never broken. */
	static boolean opens(BlockState s) {
		return handy(s) && !s.getValue(BlockStateProperties.OPEN);
	}

	private static boolean handy(BlockState s) {
		return s.hasProperty(BlockStateProperties.OPEN) && (s.getBlock() instanceof DoorBlock || s.getBlock() instanceof FenceGateBlock || s.getBlock() instanceof TrapDoorBlock);
	}

	/** Iron: no hand opens it, so only for who may build (a map's adventure mode keeps its locks). */
	private static boolean locked(BlockState s) {
		return s.getBlock() instanceof DoorBlock d ? !d.type().canOpenByHand() : s.is(net.minecraft.world.level.block.Blocks.IRON_TRAPDOOR);
	}

	/** May {@code player}'s suit open this one? What anybody may open by hand, always. */
	static boolean mayOpen(ServerLevel level, ServerPlayer player, BlockPos at, BlockState s) {
		return level.mayInteract(player, at) && (!locked(s) || player.mayBuild());
	}

	/** Water or lava next to it would come in through the hole. */
	static boolean wet(BlockGetter level, BlockPos at) {
		BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
		for (Direction d : Direction.values()) {
			if (!level.getFluidState(q.setWithOffset(at, d)).isEmpty()) {
				return true;
			}
		}
		return false;
	}

	/** How many blocks would fall into the hole from above, or -1 when that is too many or not all of them are soft. */
	static int pile(BlockGetter level, BlockPos at) {
		BlockPos.MutableBlockPos q = at.mutable();
		for (int n = 0; ; n++) {
			BlockState s = level.getBlockState(q.move(Direction.UP));
			if (!(s.getBlock() instanceof FallingBlock)) {
				return n;
			}
			if (n >= PILE || !soft(s)) {
				return -1;
			}
		}
	}

	/** May {@code player} have blocks broken for them at all (mobGriefing, the ability terrain setting, their own right to build)? */
	static boolean allowed(ServerLevel level, ServerPlayer player) {
		return player != null && level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING) && com.projecthero.mod.hero.power.AbilityHelpers.canGrief()
				&& player.mayBuild();
	}

	private static boolean mayTouch(ServerLevel level, ServerPlayer player, BlockPos at, BlockState s) {
		return allowed(level, player) && GeoTerrain.canEdit(player, level, at)
				&& !player.blockActionRestricted(level, at, player.gameMode.getGameModeForPlayer())
				&& PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(level, player, at, s, null);
	}

	/**
	 * Make way at {@code at} for something of {@code player}'s: a door is opened (and shut again once {@code through} says so), a soft block
	 * broken with everything that would fall into the hole, all of it dropped. False when that isn't allowed there or it isn't soft.
	 */
	static boolean clear(ServerLevel level, ServerPlayer player, BlockPos at, BooleanSupplier through) {
		BlockState s = level.getBlockState(at);
		if (s.getCollisionShape(level, at).isEmpty()) {
			return true;
		}
		if (opens(s)) {
			if (!mayOpen(level, player, at, s)) {
				return false;
			}
			FlightDoors.open(level, at.immutable(), s, through);
			return true;
		}
		int pile = pile(level, at);
		if (!soft(s) || pile < 0 || wet(level, at)) {
			return false;
		}
		for (int i = pile; i >= 0; i--) { // from the top, so nothing gets to fall
			BlockPos p = at.above(i);
			BlockState b = level.getBlockState(p);
			if (b.getBlock() instanceof DoorBlock && b.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER && level.getBlockState(p.below()).is(b.getBlock())) {
				p = p.below();
				b = level.getBlockState(p);
			}
			if (!mayTouch(level, player, p, b)) {
				return false;
			}
			if (!player.gameMode.getGameModeForPlayer().isCreative()) {
				for (ItemStack d : Block.getDrops(b, level, p, null, player, gentle(level))) {
					Block.popResource(level, p, d);
				}
			}
			level.destroyBlock(p, false, player);
		}
		return level.getBlockState(at).getCollisionShape(level, at).isEmpty();
	}

	/** Shears with Silk Touch: every block comes off as itself. */
	private static ItemStack gentle(ServerLevel level) {
		ItemStack k = new ItemStack(Items.SHEARS);
		k.enchant(level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.SILK_TOUCH), 1);
		return k;
	}
}
