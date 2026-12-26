package com.projecthero.mod.shangchi.item;

import java.util.List;
import java.util.Map;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.shangchi.ShangChi;
import com.projecthero.mod.shangchi.ShangTable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;

/**
 * v0.18.11 Shang-Chi's outfit (user: "dont make getting the shang chi ability automatically put on his outfit immediately, make it craftable
 * and give it netherite level armour and also some more damage absorption"): headband, dragon-scale jacket, trousers and shoes. Netherite's
 * armour, toughness, knockback resistance and durability; all four on take {@link ShangTable#OUTFIT_CUT} off every hit as well. Only
 * Shang-Chi may wear it, as with the Super Soldier's suit. Drawn by {@code client.quirk.QuirkCostume} (the headband by {@code ShangHeadband}).
 */
public class ShangOutfitItem extends ArmorItem {
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final ArmorMaterial LIKE = ArmorMaterials.NETHERITE.value();
	private static final Holder<ArmorMaterial> MATERIAL = Registry.registerForHolder(BuiltInRegistries.ARMOR_MATERIAL,
			ResourceKey.create(Registries.ARMOR_MATERIAL, ProjectHeroMod.id("shang_chi_outfit")),
			new ArmorMaterial(Map.copyOf(LIKE.defense()), LIKE.enchantmentValue(), SoundEvents.ARMOR_EQUIP_LEATHER, () -> Ingredient.of(Items.NETHERITE_INGOT),
					List.of(new ArmorMaterial.Layer(ProjectHeroMod.id("shang_chi_outfit"))), LIKE.toughness(), LIKE.knockbackResistance()));
	public static final ShangOutfitItem HEADBAND = piece("shang_chi_headband", Type.HELMET), JACKET = piece("shang_chi_jacket", Type.CHESTPLATE),
			TROUSERS = piece("shang_chi_trousers", Type.LEGGINGS), SHOES = piece("shang_chi_shoes", Type.BOOTS);

	private ShangOutfitItem(Type type, Properties properties) {
		super(MATERIAL, type, properties);
	}

	private static ShangOutfitItem piece(String path, Type type) {
		return Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id(path),
				new ShangOutfitItem(type, new Properties().rarity(Rarity.RARE).fireResistant().durability(type.getDurability(37))));
	}

	public static void initialize() {
	}

	public static void addToCreativeTab(CreativeModeTab.Output output) {
		output.accept(HEADBAND);
		output.accept(JACKET);
		output.accept(TROUSERS);
		output.accept(SHOES);
	}

	/** His clothes as a skin file; the head and the forearms (where the rings sit) are empty. */
	public static ResourceLocation texture(boolean slim) {
		return ProjectHeroMod.id("textures/entity/shangchi/" + (slim ? "suit_slim.png" : "suit.png"));
	}

	public static boolean wornIn(LivingEntity e, EquipmentSlot slot) {
		return e.getItemBySlot(slot).getItem() instanceof ShangOutfitItem;
	}

	public static boolean anyWorn(LivingEntity e) {
		return wornIn(e, EquipmentSlot.HEAD) || wornIn(e, EquipmentSlot.CHEST) || wornIn(e, EquipmentSlot.LEGS) || wornIn(e, EquipmentSlot.FEET);
	}

	public static boolean fullSet(LivingEntity e) {
		return wornIn(e, EquipmentSlot.HEAD) && wornIn(e, EquipmentSlot.CHEST) && wornIn(e, EquipmentSlot.LEGS) && wornIn(e, EquipmentSlot.FEET);
	}

	/** Off with it on anyone else, however it got there: into the inventory, or at their feet. */
	public static void enforce(ServerPlayer p) {
		if (p.isSpectator() || !anyWorn(p) || ShangChi.hasPower(p)) {
			return;
		}
		for (EquipmentSlot slot : SLOTS) {
			ItemStack worn = p.getItemBySlot(slot);
			if (worn.getItem() instanceof ShangOutfitItem) {
				p.setItemSlot(slot, ItemStack.EMPTY);
				if (!p.getInventory().add(worn) || !worn.isEmpty()) {
					p.drop(worn, false);
				}
			}
		}
		p.displayClientMessage(Component.translatable("message.projecthero.shang_chi.outfit_locked").withStyle(ChatFormatting.RED), true);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		if (!ShangChi.hasPower(player)) {
			if (!level.isClientSide) {
				player.displayClientMessage(Component.translatable("message.projecthero.shang_chi.outfit_locked").withStyle(ChatFormatting.RED), true);
			}
			return InteractionResultHolder.fail(player.getItemInHand(hand));
		}
		return super.use(level, player, hand);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("item.projecthero.shang_chi_outfit.tooltip").withStyle(ChatFormatting.GRAY));
		tooltip.add(Component.translatable("item.projecthero.shang_chi_outfit.tooltip.set", Math.round(ShangTable.OUTFIT_CUT * 100)).withStyle(ChatFormatting.GOLD));
	}
}
