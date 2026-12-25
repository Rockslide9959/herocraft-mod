package com.projecthero.mod.ironman.item;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.ironman.suit.IronManSuitUpManager;

import net.minecraft.ChatFormatting;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "remove the leviathan armour"): the old {@code mark_13} pieces and blueprint. The suit never shipped; its ids stay
 * registered only so a test world that has them loads, and are never given to another suit. In a player's inventory (worn too) each
 * piece turns into exactly what it was built from and the blueprint into a Blank Blueprint; a parked or racked suit does the same where
 * it stands ({@link #handOver}). No recipe, not in the creative tab, hidden from JEI. (The {@link RetiredSuitFormItem} pattern.)
 */
public class RetiredLeviathanItem extends Item {
	public RetiredLeviathanItem(Properties properties) {
		super(properties);
	}

	public static boolean isRetired(ItemStack... stacks) {
		for (ItemStack s : stacks) {
			if (s.getItem() instanceof RetiredLeviathanItem) {
				return true;
			}
		}
		return false;
	}

	/** What {@code stack} was built from (itself, if it is not one of these). */
	public static List<ItemStack> materials(ItemStack stack) {
		List<ItemStack> out = new ArrayList<>();
		if (!(stack.getItem() instanceof RetiredLeviathanItem)) {
			if (!stack.isEmpty()) {
				out.add(stack.copy());
			}
			return out;
		}
		String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
		for (int n = 0; n < stack.getCount(); n++) {
			if (id.endsWith("_blueprint")) {
				out.add(new ItemStack(IronManItems.BLANK_BLUEPRINT));
				continue;
			}
			boolean chest = id.endsWith("_chestplate");
			out.add(new ItemStack(IronManItems.PRESSURE_HULL, chest ? 2 : 1));
			if (id.endsWith("_helmet")) {
				out.add(new ItemStack(IronManItems.TITANIUM_GOLD_PLATE, 9));
				out.add(new ItemStack(IronManItems.SERVO_MOTOR));
				out.add(new ItemStack(IronManItems.TARGETING_MODULE));
				out.add(new ItemStack(IronManItems.STARK_CIRCUIT));
				out.add(new ItemStack(IronManItems.AI_CORE));
			} else if (chest) {
				out.add(new ItemStack(IronManItems.TITANIUM_GOLD_PLATE, 16));
				out.add(new ItemStack(IronManItems.SERVO_MOTOR, 2));
				out.add(new ItemStack(IronManItems.REPULSOR));
				out.add(new ItemStack(IronManItems.FLIGHT_STABILIZER));
				out.add(new ItemStack(IronManItems.ARC_REACTOR_MK3));
				out.add(new ItemStack(IronManItems.STARK_CIRCUIT, 2));
			} else if (id.endsWith("_leggings")) {
				out.add(new ItemStack(IronManItems.TITANIUM_GOLD_PLATE, 10));
				out.add(new ItemStack(IronManItems.SERVO_MOTOR, 2));
				out.add(new ItemStack(IronManItems.STARK_CIRCUIT));
				out.add(new ItemStack(IronManItems.FLIGHT_STABILIZER));
			} else {
				out.add(new ItemStack(IronManItems.TITANIUM_GOLD_PLATE, 9));
				out.add(new ItemStack(IronManItems.MICRO_THRUSTER));
				out.add(new ItemStack(IronManItems.REPULSOR));
				out.add(new ItemStack(IronManItems.FLIGHT_STABILIZER));
				out.add(new ItemStack(IronManItems.SERVO_MOTOR));
			}
		}
		return out;
	}

	/** The materials of {@code pieces} to {@code owner}, or on the ground at {@code at} if they are not here. */
	public static void handOver(ServerLevel level, Vec3 at, ServerPlayer owner, List<ItemStack> pieces) {
		for (ItemStack piece : pieces) {
			for (ItemStack s : materials(piece)) {
				if (owner != null) {
					IronManSuitUpManager.giveBack(owner, s);
				} else {
					level.addFreshEntity(new ItemEntity(level, at.x, at.y + 0.5, at.z, s));
				}
			}
		}
		if (owner != null) {
			tell(owner);
		}
	}

	private static void tell(ServerPlayer p) {
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.leviathan_removed").withStyle(ChatFormatting.AQUA), false);
	}

	@Override
	public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
		if (!level.isClientSide() && entity instanceof ServerPlayer player) {
			convertAll(player);
		}
	}

	/** Every one of these {@code player} carries or wears; how many there were. */
	public static int convertAll(ServerPlayer player) {
		Inventory inv = player.getInventory();
		List<ItemStack> found = new ArrayList<>();
		for (NonNullList<ItemStack> list : List.of(inv.items, inv.armor, inv.offhand)) {
			for (int i = 0; i < list.size(); i++) {
				if (list.get(i).getItem() instanceof RetiredLeviathanItem) {
					found.add(list.get(i));
					list.set(i, ItemStack.EMPTY);
				}
			}
		}
		if (!found.isEmpty()) {
			handOver(player.serverLevel(), player.position(), player, found);
			inv.setChanged();
		}
		return found.size();
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("item.projecthero.retired_leviathan.hint").withStyle(ChatFormatting.GRAY));
	}
}
