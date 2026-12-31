package com.projecthero.mod.hulk.antigamma;

import java.util.List;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;

/** v0.18.11 (user): the anti-gamma weapons and their ammo (see {@link com.projecthero.mod.hulk.AntiGamma}). */
public final class AntiGammaItems {
	public static final EntityType<AntiGammaGrenadeEntity> GRENADE_ENTITY = Registry.register(BuiltInRegistries.ENTITY_TYPE,
			ResourceKey.create(Registries.ENTITY_TYPE, ProjectHeroMod.id("anti_gamma_grenade")),
			EntityType.Builder.<AntiGammaGrenadeEntity>of(AntiGammaGrenadeEntity::new, MobCategory.MISC)
					.sized(0.3f, 0.3f).clientTrackingRange(6).updateInterval(2).noSave().noSummon().build("anti_gamma_grenade"));

	/** Held in the other hand with any gun, and the Blaster's ammo. */
	public static Item ROUNDS;
	/** Thrown by hand, and the Launcher's ammo. */
	public static Item GRENADE;
	public static Item BLASTER;
	public static Item LAUNCHER;

	private AntiGammaItems() {
	}

	public static void initialize() {
		ROUNDS = register("anti_gamma_rounds", new Item(new Item.Properties().rarity(Rarity.UNCOMMON)) {
			@Override
			public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
				lines.add(Component.translatable("item.projecthero.anti_gamma_rounds.tip").withStyle(ChatFormatting.LIGHT_PURPLE));
				lines.add(Component.translatable("item.projecthero.anti_gamma_rounds.use").withStyle(ChatFormatting.GRAY));
				lines.add(Component.translatable("item.projecthero.anti_gamma_rounds.hulkbuster").withStyle(ChatFormatting.GRAY));
			}
		});
		GRENADE = register("anti_gamma_grenade", new AntiGammaWeaponItem(AntiGammaWeaponItem.Kind.GRENADE,
				new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)));
		BLASTER = register("anti_gamma_blaster", new AntiGammaWeaponItem(AntiGammaWeaponItem.Kind.BLASTER,
				new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
		LAUNCHER = register("anti_gamma_launcher", new AntiGammaWeaponItem(AntiGammaWeaponItem.Kind.LAUNCHER,
				new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
	}

	private static Item register(String id, Item item) {
		return Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id(id), item);
	}

	public static void addToCreativeTab(CreativeModeTab.Output output) {
		output.accept(BLASTER);
		output.accept(LAUNCHER);
		output.accept(ROUNDS);
		output.accept(GRENADE);
	}
}
