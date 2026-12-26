package com.projecthero.mod.shangchi.item;

import java.util.List;
import java.util.Map;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.shangchi.ShangChi;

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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;

/**
 * v0.18.11 Shang-Chi's two outfits, both craftable and worn by nobody else, each the clothes of a skin the user picked (the wearer's own
 * face, hair and skin show; {@code scratchpad/shangchi/make_suit.js} cuts them out):
 * <ul>
 *   <li>the four pieces (headband, robe, trousers, boots; netherite's numbers), https://www.planetminecraft.com/skin/shang-chi-6774302. All
 *       four on: ring moves hit harder ({@link #ringDamage}) and the rings fly home faster ({@link #ringReturn}). They took over the ids of
 *       the first outfit, so whoever had crafted that has these;</li>
 *   <li>the film suit (top and trousers; diamond's numbers), https://www.planetminecraft.com/skin/shang-chi-mcu-5227475.</li>
 * </ul>
 * Drawn by {@code client.quirk.QuirkCostume} (the headband by {@code ShangHeadband}, his own bare forearms by {@code ShangBareSkin}).
 */
public class ShangOutfitItem extends ArmorItem {
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	/** What the whole four-piece set is worth: to the damage of a ring move, and to the speed of a ring on its way home. */
	public static final float SET_RING_DAMAGE = 1.15f, SET_RING_RETURN = 1.30f;
	private static final Holder<ArmorMaterial> MATERIAL = material("shang_chi_outfit", ArmorMaterials.NETHERITE.value(), Items.NETHERITE_INGOT),
			FILM_MATERIAL = material("shang_chi_film", ArmorMaterials.DIAMOND.value(), Items.DIAMOND);
	public static final ShangOutfitItem HEADBAND = piece("shang_chi_headband", Type.HELMET), JACKET = piece("shang_chi_jacket", Type.CHESTPLATE),
			TROUSERS = piece("shang_chi_trousers", Type.LEGGINGS), SHOES = piece("shang_chi_shoes", Type.BOOTS);
	public static final ShangOutfitItem FILM_TOP = film("shang_chi_film_top", Type.CHESTPLATE), FILM_TROUSERS = film("shang_chi_film_trousers", Type.LEGGINGS);

	private final boolean film;

	private ShangOutfitItem(boolean film, Type type, Properties properties) {
		super(film ? FILM_MATERIAL : MATERIAL, type, properties);
		this.film = film;
	}

	private static Holder<ArmorMaterial> material(String path, ArmorMaterial like, Item repair) {
		return Registry.registerForHolder(BuiltInRegistries.ARMOR_MATERIAL, ResourceKey.create(Registries.ARMOR_MATERIAL, ProjectHeroMod.id(path)),
				new ArmorMaterial(Map.copyOf(like.defense()), like.enchantmentValue(), SoundEvents.ARMOR_EQUIP_LEATHER, () -> Ingredient.of(repair),
						List.of(new ArmorMaterial.Layer(ProjectHeroMod.id(path))), like.toughness(), like.knockbackResistance()));
	}

	private static ShangOutfitItem piece(String path, Type type) {
		return Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id(path),
				new ShangOutfitItem(false, type, new Properties().rarity(Rarity.RARE).fireResistant().durability(type.getDurability(37))));
	}

	private static ShangOutfitItem film(String path, Type type) {
		return Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id(path),
				new ShangOutfitItem(true, type, new Properties().rarity(Rarity.RARE).durability(type.getDurability(33))));
	}

	public static void initialize() {
	}

	public static void addToCreativeTab(CreativeModeTab.Output output) {
		output.accept(HEADBAND);
		output.accept(JACKET);
		output.accept(TROUSERS);
		output.accept(SHOES);
		output.accept(FILM_TOP);
		output.accept(FILM_TROUSERS);
	}

	/** The clothes as a skin file, empty wherever the wearer's own skin shows. */
	public static ResourceLocation texture(boolean film, boolean slim) {
		return ProjectHeroMod.id("textures/entity/shangchi/" + (film ? "film_suit" : "suit") + (slim ? "_slim.png" : ".png"));
	}

	/** Is it a piece of the film suit he wears there? */
	public static boolean filmIn(LivingEntity e, EquipmentSlot slot) {
		return e.getItemBySlot(slot).getItem() instanceof ShangOutfitItem o && o.film;
	}

	public static boolean wornIn(LivingEntity e, EquipmentSlot slot) {
		return e.getItemBySlot(slot).getItem() instanceof ShangOutfitItem;
	}

	public static boolean anyWorn(LivingEntity e) {
		return wornIn(e, EquipmentSlot.HEAD) || wornIn(e, EquipmentSlot.CHEST) || wornIn(e, EquipmentSlot.LEGS) || wornIn(e, EquipmentSlot.FEET);
	}

	/** All four of the four-piece set (no film piece among them). */
	public static boolean fullSet(LivingEntity e) {
		for (EquipmentSlot slot : SLOTS) {
			if (!wornIn(e, slot) || filmIn(e, slot)) {
				return false;
			}
		}
		return true;
	}

	/** Dressed as Shang-Chi: the four pieces, or both of the film suit. */
	public static boolean dressed(LivingEntity e) {
		return fullSet(e) || filmIn(e, EquipmentSlot.CHEST) && filmIn(e, EquipmentSlot.LEGS);
	}

	/** Times a ring move's damage. */
	public static float ringDamage(LivingEntity e) {
		return fullSet(e) ? SET_RING_DAMAGE : 1f;
	}

	/** Times the speed of a ring flying home. */
	public static float ringReturn(LivingEntity e) {
		return fullSet(e) ? SET_RING_RETURN : 1f;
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
		if (!film) {
			tooltip.add(Component.translatable("item.projecthero.shang_chi_outfit.tooltip.set").withStyle(ChatFormatting.GOLD));
			tooltip.add(Component.translatable("item.projecthero.shang_chi_outfit.tooltip.damage", Math.round((SET_RING_DAMAGE - 1) * 100)).withStyle(ChatFormatting.GRAY));
			tooltip.add(Component.translatable("item.projecthero.shang_chi_outfit.tooltip.return", Math.round((SET_RING_RETURN - 1) * 100)).withStyle(ChatFormatting.GRAY));
		}
	}
}
