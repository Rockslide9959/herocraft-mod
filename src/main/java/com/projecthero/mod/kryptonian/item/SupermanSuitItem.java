package com.projecthero.mod.kryptonian.item;

import java.util.List;

import com.projecthero.mod.armor.SuperheroArmorItem;
import com.projecthero.mod.kryptonian.SupermanSuit;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * v0.14.9: a piece of the craftable Superman Suit -- the user's {@code superman.bbmodel} on the shared GeckoLib armour
 * path ({@code geo/superman.geo.json} over {@code textures/armor/superman.png}); the chestplate also brings the cloth
 * cape ({@code SupermanCapeLayer}). Only a Kryptonian can wear it: see {@link SupermanSuit}.
 */
public class SupermanSuitItem extends SuperheroArmorItem {
	private final boolean black;

	public SupermanSuitItem(Holder<ArmorMaterial> material, Type type, Properties properties, boolean black) {
		super(material, type, properties);
		this.black = black;
	}

	/** v0.18.11: a piece of the Black Superman Suit (only its look differs). */
	public boolean black() {
		return black;
	}

	@Override
	public String armorSetId() {
		return black ? SupermanSuit.BLACK_SET_ID : SupermanSuit.SET_ID;
	}

	/** Right-click to wear it: only a Kryptonian (anyone else is told why). */
	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		if (!SupermanSuit.mayWear(player)) {
			if (!level.isClientSide()) {
				SupermanSuit.refuse(player);
			}
			return InteractionResultHolder.fail(player.getItemInHand(hand));
		}
		return super.use(level, player, hand);
	}

	/** v0.18.7 (user, S tier): cosmetic -- no attribute modifiers at all (no empty "When on ..." tooltip header). */
	@Override
	public net.minecraft.world.item.component.ItemAttributeModifiers getDefaultAttributeModifiers() {
		return net.minecraft.world.item.component.ItemAttributeModifiers.EMPTY;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("item.projecthero.superman_suit.tooltip").withStyle(ChatFormatting.GOLD));
		tooltip.add(Component.translatable("item.projecthero.s_tier_suit.cosmetic").withStyle(ChatFormatting.AQUA)); // v0.18.7 S tier
		if (getType() == Type.CHESTPLATE) {
			tooltip.add(Component.translatable((black ? "item.projecthero.black_superman_suit_chestplate.tooltip" : "item.projecthero.superman_suit_chestplate.tooltip")).withStyle(ChatFormatting.GRAY));
		} else if (getType() == Type.LEGGINGS) {
			// v0.17.7: the boots are part of the leggings now
			tooltip.add(Component.translatable((black ? "item.projecthero.black_superman_suit_leggings.tooltip" : "item.projecthero.superman_suit_leggings.tooltip")).withStyle(ChatFormatting.GRAY));
		}
	}
}
