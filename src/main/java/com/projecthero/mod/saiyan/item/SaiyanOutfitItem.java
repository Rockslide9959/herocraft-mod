package com.projecthero.mod.saiyan.item;

import java.util.List;
import java.util.Map;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.saiyan.Saiyan;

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
 * {@code QuirkSuitArmourMixin} skips the vanilla armour model. The textures have no head, face, hair or bare skin, so the wearer's own show
 * through: the helmet piece draws nothing at all. Borrowed skins (PlanetMinecraft, they ship publicly), cut by
 * {@code scratchpad/v0182/saiyan_outfits/make_outfits.js}:
 * Goku https://www.planetminecraft.com/skin/son-goku-dragon-ball-z-7038265/ and
 * Vegeta https://www.planetminecraft.com/skin/super-saiyan-vegeta-dragon-ball-z/.
 */
public class SaiyanOutfitItem extends ArmorItem {
	public enum Outfit {
		GOKU, VEGETA;

		public final String key = name().toLowerCase(java.util.Locale.ROOT);
	}

	public static final java.util.List<SaiyanOutfitItem> ALL = new java.util.ArrayList<>();
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };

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
			for (Type t : new Type[] { Type.HELMET, Type.CHESTPLATE, Type.LEGGINGS, Type.BOOTS }) {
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
		if (getType() == Type.HELMET) {
			tooltip.add(Component.translatable("item.projecthero.saiyan_outfit.helmet").withStyle(ChatFormatting.GRAY));
		}
		super.appendHoverText(stack, context, tooltip, flag);
	}
}
