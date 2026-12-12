package com.projecthero.mod.saiyan.potara;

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
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;

/**
 * v0.18.2 Potara Earring (user: "You and a squadmate each wear one earring and stand close. You fuse into one stronger warrior for 60 s").
 * Worn in the head slot (right-click puts ONE on, even from a pair); no protection. The armour layer draws only the two little earrings,
 * so the Saiyan hair still shows ({@code SaiyanHairRenderer.headgear} lets it through). Only a Saiyan can put it on: a right-click is
 * refused, any other way into the slot is undone on the next tick ({@link #enforce}). The fusion itself is {@link Potara}.
 */
public class PotaraEarringItem extends ArmorItem {
	public static PotaraEarringItem EARRING;

	public PotaraEarringItem(Holder<ArmorMaterial> material, Properties properties) {
		super(material, Type.HELMET, properties);
	}

	public static void register() {
		Holder<ArmorMaterial> material = Registry.registerForHolder(BuiltInRegistries.ARMOR_MATERIAL,
				ResourceKey.create(Registries.ARMOR_MATERIAL, ProjectHeroMod.id("potara")),
				new ArmorMaterial(Map.of(Type.HELMET, 0, Type.CHESTPLATE, 0, Type.LEGGINGS, 0, Type.BOOTS, 0, Type.BODY, 0), 0,
						SoundEvents.ARMOR_EQUIP_GOLD, () -> Ingredient.of(Items.GOLD_INGOT),
						List.of(new ArmorMaterial.Layer(ProjectHeroMod.id("potara"))), 0f, 0f));
		EARRING = Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id("potara_earring"),
				new PotaraEarringItem(material, new Properties().stacksTo(2).rarity(Rarity.EPIC)));
	}

	public static boolean worn(Player p) {
		return p.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof PotaraEarringItem;
	}

	public static boolean mayWear(Player p) {
		return Saiyan.hasPower(p);
	}

	/** Takes the earring off a player who isn't a Saiyan. Every player, every tick. */
	public static void enforce(ServerPlayer p) {
		if (p.isSpectator() || mayWear(p) || !worn(p)) {
			return;
		}
		ItemStack worn = p.getItemBySlot(EquipmentSlot.HEAD);
		p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
		if (!p.getInventory().add(worn) || !worn.isEmpty()) {
			p.drop(worn, false);
		}
		p.displayClientMessage(Component.translatable("message.projecthero.potara.locked").withStyle(ChatFormatting.RED), true);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack held = player.getItemInHand(hand);
		if (!mayWear(player)) {
			if (!level.isClientSide) {
				player.displayClientMessage(Component.translatable("message.projecthero.potara.locked").withStyle(ChatFormatting.RED), true);
			}
			return InteractionResultHolder.fail(held);
		}
		if (held.getCount() > 1) { // one of the pair goes on, the other stays in the hand for your partner
			if (!player.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) {
				return InteractionResultHolder.fail(held);
			}
			player.setItemSlot(EquipmentSlot.HEAD, held.split(1));
			level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARMOR_EQUIP_GOLD, SoundSource.PLAYERS, 1f, 1.2f);
			return InteractionResultHolder.sidedSuccess(held, level.isClientSide);
		}
		return super.use(level, player, hand);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("item.projecthero.potara_earring.desc").withStyle(ChatFormatting.GOLD));
		tooltip.add(Component.translatable("item.projecthero.potara_earring.desc2", PotaraConfig.SECONDS / 60, Math.round(PotaraConfig.POWER_BONUS * 100f),
				PotaraConfig.COOLDOWN_MINUTES).withStyle(ChatFormatting.GRAY));
	}
}
