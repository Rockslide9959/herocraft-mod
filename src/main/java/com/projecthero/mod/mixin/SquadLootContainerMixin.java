package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.space.loot.SquadLoot;
import com.projecthero.mod.space.loot.SquadLootData;
import com.projecthero.mod.space.loot.SquadLootHolder;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * v0.18.5 (space loot per squad, {@link SquadLoot}): a chest or barrel given one of the space structure loot tables keeps it in its own
 * {@link SquadLootData} instead of vanilla's field, opens each player's squad copy, and its own (empty) inventory refuses hoppers.
 */
@Mixin(RandomizableContainerBlockEntity.class)
public abstract class SquadLootContainerMixin extends BaseContainerBlockEntity implements SquadLootHolder {
	protected SquadLootContainerMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
	}

	@Shadow
	protected ResourceKey<LootTable> lootTable;

	@Unique
	private SquadLootData projecthero$squad;

	@Override
	public SquadLootData projecthero$squadLoot() {
		return projecthero$squad;
	}

	@Override
	public void projecthero$setSquadLoot(SquadLootData data) {
		projecthero$squad = data;
	}

	@Inject(method = "setLootTable(Lnet/minecraft/resources/ResourceKey;)V", at = @At("TAIL"))
	private void projecthero$takeSpaceTable(ResourceKey<LootTable> key, CallbackInfo ci) {
		if (key != null && SquadLoot.isSquadTable(key) && SquadLoot.canHold(this) && projecthero$squad == null && !projecthero$ownEmpty()) {
			// v0.18.7: a chest a player keeps things in (an old, opened structure chest) stays an ordinary chest; a dungeon
			// reset handing it its table again must not hide those items or add loot to them
			lootTable = null;
			return;
		}
		if (key != null && SquadLoot.isSquadTable(key) && SquadLoot.canHold(this)) {
			if (projecthero$squad == null) {
				projecthero$squad = new SquadLootData(key);
			} else {
				projecthero$squad.table = key;
			}
			projecthero$squad.seed = 0;
			projecthero$squadSeedPending(true);
			lootTable = null;
		}
	}

	@Inject(method = "setLootTableSeed", at = @At("TAIL"))
	private void projecthero$takeSpaceSeed(long seed, CallbackInfo ci) {
		if (projecthero$squad != null && projecthero$squadSeedPending(false)) {
			projecthero$squad.seed = seed;
		}
	}

	@Unique
	private boolean projecthero$pending;

	/** True when the block's own inventory holds nothing. */
	@Unique
	private boolean projecthero$ownEmpty() {
		for (ItemStack s : getItems()) {
			if (!s.isEmpty()) {
				return false;
			}
		}
		return true;
	}

	/** Sets the pending flag; returns what it was. */
	@Unique
	private boolean projecthero$squadSeedPending(boolean value) {
		boolean was = projecthero$pending;
		projecthero$pending = value;
		return was;
	}

	@Inject(method = "createMenu(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/entity/player/Player;)Lnet/minecraft/world/inventory/AbstractContainerMenu;",
			at = @At("HEAD"), cancellable = true)
	private void projecthero$squadMenu(int id, Inventory inv, Player player, CallbackInfoReturnable<AbstractContainerMenu> cir) {
		if (projecthero$squad == null) {
			return;
		}
		RandomizableContainerBlockEntity self = (RandomizableContainerBlockEntity) (Object) this;
		if (!self.canOpen(player)) {
			cir.setReturnValue(null);
			return;
		}
		AbstractContainerMenu m = SquadLoot.menu(self, id, inv, player);
		if (m != null) {
			cir.setReturnValue(m);
		}
	}

	/** Hoppers and droppers can't put items into a squad chest's own inventory (nobody would ever see them). */
	@Override
	public boolean canPlaceItem(int slot, ItemStack stack) {
		return projecthero$squad == null;
	}

	/** Nor take from it. */
	@Override
	public boolean canTakeItem(Container target, int slot, ItemStack stack) {
		return projecthero$squad == null;
	}
}
