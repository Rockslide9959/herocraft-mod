package com.projecthero.mod.dinocharge;

import java.util.List;
import java.util.UUID;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.dinocharge.Energem;
import com.projecthero.mod.dinocharge.Rangers;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

/**
 * v0.18.2: the five Energems. An Energem only answers the player it bonded with (the Energem Trial at a Dino Charge Temple's
 * altar, or taking it off with Shift+N held: it comes back marked {@code dc_bonded} = your UUID); creative players can use any.
 * Right-click: {@link Miraculous#grant} (refused, the gem kept, if you hold it already or {@code projectheroUniquePowers} says no).
 */
public final class DinoChargeItems {
	public static Item RED_ENERGEM;
	public static Item BLACK_ENERGEM;
	public static Item BLUE_ENERGEM;
	public static Item GREEN_ENERGEM;
	public static Item PINK_ENERGEM;

	public static final String BONDED = "dc_bonded";

	private DinoChargeItems() {
	}

	static void initialize() {
		RED_ENERGEM = register("red_energem", new EnergemItem(Energem.RED_ENERGEM));
		BLACK_ENERGEM = register("black_energem", new EnergemItem(Energem.BLACK_ENERGEM));
		BLUE_ENERGEM = register("blue_energem", new EnergemItem(Energem.BLUE_ENERGEM));
		GREEN_ENERGEM = register("green_energem", new EnergemItem(Energem.GREEN_ENERGEM));
		PINK_ENERGEM = register("pink_energem", new EnergemItem(Energem.PINK_ENERGEM));
	}

	private static Item register(String path, Item item) {
		return Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id(path), item);
	}

	public static Item energemOf(Energem k) {
		return switch (k) {
			case RED_ENERGEM -> RED_ENERGEM;
			case BLACK_ENERGEM -> BLACK_ENERGEM;
			case BLUE_ENERGEM -> BLUE_ENERGEM;
			case GREEN_ENERGEM -> GREEN_ENERGEM;
			case PINK_ENERGEM -> PINK_ENERGEM;
			default -> throw new IllegalArgumentException(k + " is not a Ranger");
		};
	}

	/** Marks {@code stack} as bonded to {@code player} (it answers only them). */
	public static void bond(ItemStack stack, Player player) {
		CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
		tag.putUUID(BONDED, player.getUUID());
		stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
	}

	public static UUID bondedTo(ItemStack stack) {
		CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
		return tag.hasUUID(BONDED) ? tag.getUUID(BONDED) : null;
	}

	public static void addToCreativeTab(CreativeModeTab.Output output) {
		output.accept(RED_ENERGEM);
		output.accept(BLACK_ENERGEM);
		output.accept(BLUE_ENERGEM);
		output.accept(GREEN_ENERGEM);
		output.accept(PINK_ENERGEM);
		output.accept(com.projecthero.mod.dinocharge.temple.DinoTempleWorldgen.ALTAR_ITEM);
	}

	/** One Energem. */
	public static class EnergemItem extends Item {
		public final Energem ranger;

		public EnergemItem(Energem ranger) {
			super(new Item.Properties().rarity(Rarity.EPIC).stacksTo(1).fireResistant());
			this.ranger = ranger;
		}

		@Override
		public boolean isFoil(ItemStack stack) {
			return true;
		}

		@Override
		public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
			ItemStack stack = player.getItemInHand(hand);
			if (Rangers.holds(player, ranger)) {
				if (!level.isClientSide()) {
					player.displayClientMessage(Component.translatable("message.projecthero.dinocharge.already").withStyle(ChatFormatting.GRAY), true);
				}
				return InteractionResultHolder.fail(stack);
			}
			if (!(player instanceof ServerPlayer sp)) {
				return InteractionResultHolder.success(stack);
			}
			UUID owner = bondedTo(stack);
			if (!sp.getAbilities().instabuild && (owner == null || !owner.equals(sp.getUUID()))) {
				// v0.18.2 (user): an Energem only bonds with someone who passed its Trial
				sp.displayClientMessage(Component.translatable(owner == null ? "message.projecthero.dinocharge.unbonded"
						: "message.projecthero.dinocharge.not_yours").withStyle(ChatFormatting.GOLD), true);
				return InteractionResultHolder.fail(stack);
			}
			if (com.projecthero.mod.hero.UniquePowers.refuse(sp, ranger.heroKey)) {
				return InteractionResultHolder.fail(stack);
			}
			if (!Rangers.grant(sp, ranger)) {
				return InteractionResultHolder.fail(stack);
			}
			if (!sp.getAbilities().instabuild) {
				stack.shrink(1);
			}
			return InteractionResultHolder.consume(stack);
		}

		@Override
		public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
			tooltip.add(Component.translatable("item.projecthero.energem.tooltip", Component.translatable("projecthero.hero_tier." + ranger.heroKey))
					.withStyle(ChatFormatting.GOLD));
			tooltip.add(Component.translatable(bondedTo(stack) == null ? "item.projecthero.energem.tooltip_unbonded" : "item.projecthero.energem.tooltip_bonded")
					.withStyle(ChatFormatting.GRAY));
		}
	}
}
