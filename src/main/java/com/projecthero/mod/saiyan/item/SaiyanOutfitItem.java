package com.projecthero.mod.saiyan.item;

import java.util.List;
import java.util.Map;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.SaiyanConfig;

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
import net.minecraft.sounds.SoundSource;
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
 * v0.18.2 Goku's gi and Vegeta's battle suit (user: "add these armours for Saiyan (remove the regular skin and hair from it and just keep
 * the clothes please ...), give them diamond level armour"). Diamond protection, toughness and durability. Only a Saiyan can wear them, the
 * Captain America suit's rule: a right-click equip is refused, any other way into an armour slot is undone on the next tick ({@link #enforce}).
 *
 * <p>The look is a costume skin ({@link #texture}, 64x64 wide / slim) drawn skin-tight over the wearer by the client's {@code QuirkCostume};
 * {@code QuirkSuitArmourMixin} skips the vanilla armour model. Three pieces, no headpiece (play-test: "Remove the helmets from vegeta and
 * gokus armour"). The skins are two PlanetMinecraft skins pixel for pixel (user: "why didnt you add the real goku and vegeta skins"; v0.18.3:
 * the user picked new ones), every clothing texel of both layers, with only the head and bare skin cut out, by
 * {@code scratchpad/v0183/saiyan_outfits/make_outfits.js} (which also makes the icons from the same texels). Sources:
 * Goku https://www.planetminecraft.com/skin/goku-5795192/ (wide arms) and
 * Vegeta https://www.planetminecraft.com/skin/vegeta-dragon-ball-z-6955666/ (slim arms; the wide texture doubles an arm column).
 *
 * <p>A full set (top, trousers and boots, any mix of the two outfits) makes Ki regenerate and charge {@link SaiyanConfig#OUTFIT_KI_BONUS}x as
 * fast ({@link #kiMultiplier}, read by {@code Saiyan.kiRegen} and {@code Saiyan.chargeRate}).
 */
public class SaiyanOutfitItem extends ArmorItem {
	public enum Outfit {
		GOKU, VEGETA;

		public final String key = name().toLowerCase(java.util.Locale.ROOT);
	}

	public static final java.util.List<SaiyanOutfitItem> ALL = new java.util.ArrayList<>();
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };

	public final Outfit outfit;

	public SaiyanOutfitItem(Outfit outfit, Holder<ArmorMaterial> material, Type type, Properties properties) {
		super(material, type, properties);
		this.outfit = outfit;
	}

	public static void register() {
		ArmorMaterial diamond = ArmorMaterials.DIAMOND.value();
		for (Outfit o : Outfit.values()) {
			Holder<ArmorMaterial> material = Registry.registerForHolder(BuiltInRegistries.ARMOR_MATERIAL,
					ResourceKey.create(Registries.ARMOR_MATERIAL, ProjectHeroMod.id(o.key + "_outfit")),
					new ArmorMaterial(Map.copyOf(diamond.defense()), diamond.enchantmentValue(), SoundEvents.ARMOR_EQUIP_LEATHER, () -> Ingredient.of(Items.DIAMOND),
							List.of(new ArmorMaterial.Layer(ProjectHeroMod.id(o.key + "_outfit"))), diamond.toughness(), diamond.knockbackResistance()));
			for (Type t : new Type[] { Type.CHESTPLATE, Type.LEGGINGS, Type.BOOTS }) {
				ALL.add(Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id(o.key + "_outfit_" + t.getName()),
						new SaiyanOutfitItem(o, material, t, new Properties().rarity(Rarity.RARE).durability(t.getDurability(33)))));
			}
		}
	}

	public static void addToCreativeTab(CreativeModeTab.Output output) {
		ALL.forEach(output::accept);
	}

	/** The outfit's costume skin for the wearer's arm width. */
	public static ResourceLocation texture(Outfit o, boolean slim) {
		return ProjectHeroMod.id("textures/entity/saiyan/" + o.key + (slim ? "_slim" : "_wide") + ".png");
	}

	/** The outfit worn in this slot, or null. */
	public static Outfit wornIn(LivingEntity e, EquipmentSlot slot) {
		return e.getItemBySlot(slot).getItem() instanceof SaiyanOutfitItem a && a.getEquipmentSlot() == slot ? a.outfit : null;
	}

	public static boolean anyWorn(LivingEntity e) {
		for (EquipmentSlot s : SLOTS) {
			if (wornIn(e, s) != null) {
				return true;
			}
		}
		return false;
	}

	/** Top, trousers and boots all on (either outfit's, mixed is fine): the Ki bonus. */
	public static boolean fullSet(LivingEntity e) {
		for (EquipmentSlot s : SLOTS) {
			if (wornIn(e, s) == null) {
				return false;
			}
		}
		return true;
	}

	/** What Ki regen and charging are multiplied by: {@link SaiyanConfig#OUTFIT_KI_BONUS} with a full set on, otherwise 1. */
	public static float kiMultiplier(LivingEntity e) {
		return fullSet(e) ? SaiyanConfig.OUTFIT_KI_BONUS : 1f;
	}

	public static boolean mayWear(Player p) {
		return Saiyan.hasPower(p);
	}

	/** Takes every outfit piece off a player who isn't a Saiyan (into the inventory, or dropped). Runs for every player each tick. */
	public static int enforce(ServerPlayer p) {
		if (p.isSpectator() || mayWear(p)) {
			return 0;
		}
		int off = 0;
		for (EquipmentSlot slot : SLOTS) {
			ItemStack worn = p.getItemBySlot(slot);
			if (worn.getItem() instanceof SaiyanOutfitItem) {
				p.setItemSlot(slot, ItemStack.EMPTY);
				if (!p.getInventory().add(worn) || !worn.isEmpty()) {
					p.drop(worn, false);
				}
				off++;
			}
		}
		if (off > 0) {
			p.displayClientMessage(locked(), true);
			p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.PLAYERS, 0.5f, 0.6f);
		}
		return off;
	}

	private static Component locked() {
		return Component.translatable("message.projecthero.saiyan.outfit_locked").withStyle(ChatFormatting.RED);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		if (!mayWear(player)) {
			if (!level.isClientSide) {
				player.displayClientMessage(locked(), true);
			}
			return InteractionResultHolder.fail(player.getItemInHand(hand));
		}
		return super.use(level, player, hand);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("item.projecthero.saiyan_outfit.desc").withStyle(ChatFormatting.GOLD));
		tooltip.add(Component.translatable("item.projecthero.saiyan_outfit.ki_bonus", Math.round((SaiyanConfig.OUTFIT_KI_BONUS - 1f) * 100f))
				.withStyle(ChatFormatting.AQUA));
		super.appendHoverText(stack, context, tooltip, flag);
	}
}
