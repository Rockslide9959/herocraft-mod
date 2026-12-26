package com.projecthero.mod.client;

import java.util.List;

import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;

/**
 * v0.18.2: one wrapped line, "Armour can't be worn while transformed", on the items that hand out a transformation the armour rule
 * covers ({@link com.projecthero.mod.armor.TransformArmourLock}). Registered before {@code TooltipWrap}, which wraps it.
 */
public final class ArmourLockTooltip {
	private static final List<Class<? extends Item>> ITEMS = List.of(
			com.projecthero.mod.miraculous.item.KwamiJewelItem.class,
			com.projecthero.mod.omnitrix.item.OmnitrixItems.OmnitrixItem.class,
			com.projecthero.mod.nova.item.NovaCorpsHelmetItem.class,
			com.projecthero.mod.doctorfate.helmet.HelmetOfFateItem.class,
			com.projecthero.mod.blackpanther.item.BlackPantherNecklaceItem.class,
			com.projecthero.mod.bluebeetle.item.ScarabItem.class,
			com.projecthero.mod.ghostrider.item.MephistoContractItem.class,
			com.projecthero.mod.titanshifter.item.TitanSerumItem.class,
			com.projecthero.mod.sentry.item.SentrySerumItem.class, // v0.18.11
			com.projecthero.mod.powerarmour.item.PowerArmourFrameItem.class);

	private ArmourLockTooltip() {
	}

	public static void initialize() {
		ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> {
			if (com.projecthero.mod.armor.PowerlessArmour.powerlessOnly(stack)) { // v0.18.8: the armour made for players without powers
				lines.add(Component.translatable("projecthero.guide.powerless_armour").withStyle(ChatFormatting.RED));
				return;
			}
			for (Class<? extends Item> c : ITEMS) {
				if (c.isInstance(stack.getItem())) {
					lines.add(Component.translatable("projecthero.guide.armour_lock").withStyle(ChatFormatting.RED));
					return;
				}
			}
		});
	}
}
