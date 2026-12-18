package com.projecthero.mod.thorarmor;

import com.projecthero.mod.armor.ArmorRenderContext;
import com.projecthero.mod.armor.SuperheroArmorItem;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * One piece of Thor's Armour (v0.12.32) -- chest, legs or boots (the supplied skin has no helmet art). Never
 * crafted: {@link ThorArmor} conjures the set when a bound Thor presses H (lightning strikes them and the
 * armour forms), and deletes it again when it leaves their inventory or they die. Renders through the shared
 * GeckoLib armour path using {@code geo/thor.geo.json} over {@code textures/armor/thor.png}.
 *
 * <p>v0.17.7 (user: "Use this skin ... and add a red cape model", then "no i still want the suit and armour i was just saying remove
 * thors actual skin form the suit and keep the helmet"): the suit is the "Thor | Avengers" skin on PlanetMinecraft,
 * https://www.planetminecraft.com/skin/thor-avengers-6321094/ ({@code textures/armor/thor.png}, built by
 * {@code scratchpad/v0177/make_thor_skin.js}, the original download kept beside it) -- the tunic, shoulder plates, bracers, belt,
 * greaves, boots and the winged helmet (drawn on the chestplate's pass while nothing else is on the head) -- with Thor himself (face,
 * hair, beard, bare arms, hands) cleared to transparent so the wearer's own face and skin show, the cape painted on its back taken
 * off and the back repainted as armour. The cape is the red 3D cloth one ({@code client/thor/ThorCapeLayer}).
 */
public class ThorArmorItem extends SuperheroArmorItem {
	public ThorArmorItem(Holder<ArmorMaterial> material, Type type, Properties properties) {
		super(material, type, properties);
	}

	/** v0.18.7 (user, S tier): the armour is cosmetic (0 armour) and the full set refills Storm Energy 30% faster. */
	/** v0.18.7 (user, S tier): cosmetic -- no attribute modifiers at all (no empty "When on ..." tooltip header). */
	@Override
	public net.minecraft.world.item.component.ItemAttributeModifiers getDefaultAttributeModifiers() {
		return net.minecraft.world.item.component.ItemAttributeModifiers.EMPTY;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("item.projecthero.thor_armor.tooltip").withStyle(ChatFormatting.AQUA));
		tooltip.add(Component.translatable("item.projecthero.thor_armor_chestplate.desc").withStyle(ChatFormatting.GRAY));
	}

	/**
	 * v0.18.3: the look follows the wearer's {@link ThorSuit} (picked on Thor's N screen) -- the shared armour renderer stashes the
	 * wearer in {@link ArmorRenderContext} before it resolves the model and texture, as for Max Steel and Moon Knight. Without a
	 * wearer (an item on its own) it is the Classic suit. The item icons are the same for every suit.
	 */
	@Override
	public String armorSetId() {
		if (ArmorRenderContext.wearer() instanceof Player wearer) {
			return ThorSuit.of(wearer).setId();
		}
		return ThorSuit.CLASSIC.setId();
	}
}
