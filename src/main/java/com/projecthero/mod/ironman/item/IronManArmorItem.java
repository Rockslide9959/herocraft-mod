package com.projecthero.mod.ironman.item;

import java.util.List;

import com.projecthero.mod.armor.SuperheroArmorItem;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * One piece of an Iron Man suit. Carries its suit id and slot type so the restriction system
 * ({@link com.projecthero.mod.ironman.IronManArmor}), the ability system and the suit-summon system can
 * all identify it from the {@link ItemStack} alone.
 *
 * <p>The item deliberately does <em>not</em> grant abilities. Wearing it does nothing on its own:
 * every Iron Man capability is gated server-side on {@code player.hasPower(TONY_STARK) &&
 * isWearingValidIronManSuit()}. A player without the Tony Stark power who somehow gets a piece into
 * an armor slot has it ejected on the next server tick with "Stark armor rejects unauthorized user."
 * (see {@link com.projecthero.mod.ironman.IronManArmor#enforce}); the item is never destroyed.
 */
public class IronManArmorItem extends SuperheroArmorItem {
	private final String suitId;

	public IronManArmorItem(Holder<ArmorMaterial> material, Type type, Properties properties, String suitId) {
		super(material, type, properties);
		this.suitId = suitId;
	}

	public String suitId() {
		return suitId;
	}

	// v0.14.21 self-assembly: no extra GeckoLib controller any more. The per-piece lock-on / release and the H
	// faceplate lift are procedural per-bone offsets from the synced clocks (client IronManAssemblyClient, applied in
	// SuperheroArmorRenderer#renderRecursively), so the old suit_lock_on / suit_release / helmet_open / helmet_close
	// clip triggers that fought them are gone -- one system.
	/** The armour set id IS the suit id ({@code mark_iii}, ...) -- see {@link com.projecthero.mod.armor.SuperheroArmorVisuals}. */
	@Override
	public String armorSetId() {
		return com.projecthero.mod.ironman.suit.EraFour.is(suitId) ? com.projecthero.mod.ironman.suit.EraFour.look(suitId) : com.projecthero.mod.ironman.suit.EraThree.look(suitId); // v0.18.11: an Era III suit's look set (its own)
	}

	/**
	 * "changes 21": the Mark 1 is the only suit built at a normal crafting table -- record each piece
	 * as it is crafted so a full Mark 1 unlocks the Mark 2 blueprint in the Blank Blueprint picker.
	 * Every other mark is Fabricator-built and records its pieces from
	 * {@code StarkFabricatorBlockEntity}; this hook only ever fires for the table recipes.
	 */
	@Override
	public void onCraftedBy(ItemStack stack, Level level, Player player) {
		super.onCraftedBy(stack, level, player);
		if (player instanceof ServerPlayer serverPlayer
				&& com.projecthero.mod.ironman.TonyStark.hasPower(serverPlayer)) {
			com.projecthero.mod.ironman.TonyStark.recordSuitPiece(serverPlayer, suitId, getType());
		}
	}

	/**
	 * v0.17.7 (user): a plain right-click equips the piece like vanilla armour (swapping with the worn one). Shift + right-click
	 * a loose Hulkbuster piece with all four in the inventory sends them back up to orbit (its Uplink); the old packing of the
	 * Mk VI / VII / VIII / IX into their briefcase / backpack / thruster pack / heat case is gone with those forms.
	 */
	@Override
	public net.minecraft.world.InteractionResultHolder<ItemStack> use(Level level, Player player, net.minecraft.world.InteractionHand hand) {
		if (player.isShiftKeyDown() && com.projecthero.mod.ironman.suit.PortableForms.byId(suitId) != null) {
			if (player instanceof ServerPlayer sp && packLoose(sp, suitId)) {
				return net.minecraft.world.InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), false);
			}
			if (level.isClientSide() && hasAllLoose(player, suitId)) {
				return net.minecraft.world.InteractionResultHolder.success(player.getItemInHand(hand));
			}
		}
		// v0.17.7 (user: "right click them to equip them ... like regular armour"): vanilla's swap with the worn piece -- for
		// Tony Stark only (anyone else is refused, as the slot enforcement would), and never mid suit-up / suit-down
		if (!com.projecthero.mod.ironman.TonyStark.hasPower(player)) {
			if (player instanceof ServerPlayer sp) {
				sp.displayClientMessage(Component.translatable("message.projecthero.ironman.armor_rejects").withStyle(ChatFormatting.RED), true);
			}
			return net.minecraft.world.InteractionResultHolder.fail(player.getItemInHand(hand));
		}
		if (com.projecthero.mod.ironman.IronManHandEquip.locked(player)) {
			return net.minecraft.world.InteractionResultHolder.fail(player.getItemInHand(hand));
		}
		return super.use(level, player, hand);
	}

	/**
	 * v0.16.7 (user): Shift + right-click a loose Hulkbuster piece with all four in the inventory -- they go back up into their
	 * orbit slot (or a new one, with a new Uplink), as they are. False (no change) for any other suit or a missing piece.
	 */
	public static boolean packLoose(ServerPlayer player, String suit) {
		com.projecthero.mod.ironman.suit.PortableForm form = com.projecthero.mod.ironman.suit.PortableForms.byId(suit);
		if (form == null) {
			return false;
		}
		if (form.rest() == com.projecthero.mod.ironman.suit.PortableForm.Place.BLOCK) {
			// v0.16.7 (user): the Hulkbuster is not packed into its Uplink any more -- the four loose pieces go back up into
			// their orbit slot (or a new one, with a new Uplink), as they are
			if (!hasAllLoose(player, suit)) {
				return false;
			}
			java.util.List<ItemStack> taken = new java.util.ArrayList<>();
			boolean[] got = new boolean[4];
			float integrity = Float.MAX_VALUE;
			for (ItemStack s : player.getInventory().items) {
				if (s.getItem() instanceof IronManArmorItem a && suit.equals(a.suitId) && !got[SuitcaseContents.slotOf(a.getType())]) {
					got[SuitcaseContents.slotOf(a.getType())] = true;
					ItemStack one = s.split(1);
					integrity = Math.min(integrity, com.projecthero.mod.ironman.IronManEnergy.stackIntegrity(one, suit));
					taken.add(one);
				}
			}
			player.getInventory().setChanged();
			com.projecthero.mod.ironman.IronManSounds.play(player, com.projecthero.mod.ironman.IronManSounds.WEAPON_SELECT, 0.7f, 0.8f);
			com.projecthero.mod.ironman.crate.HulkbusterCrate.toOrbit(player.serverLevel(), player, taken, integrity, player.position());
			return true;
		}
		return false;
	}

	/** v0.16.7 (user) Era II: are all four loose pieces of {@code suit} in the main inventory? */
	static boolean hasAllLoose(Player player, String suit) {
		boolean[] have = new boolean[4];
		for (ItemStack s : player.getInventory().items) {
			if (s.getItem() instanceof IronManArmorItem a && suit.equals(a.suitId)) {
				have[SuitcaseContents.slotOf(a.getType())] = true;
			}
		}
		return have[0] && have[1] && have[2] && have[3];
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		super.appendHoverText(stack, context, tooltip, flag);
		tooltip.add(Component.translatable("item.projecthero.ironman.suit_piece",
				Component.translatable("projecthero.ironman.suit." + suitId + ".name")).withStyle(ChatFormatting.GRAY));
		tooltip.add(Component.translatable("item.projecthero.ironman.requires_tony_stark").withStyle(ChatFormatting.DARK_AQUA));
		com.projecthero.mod.ironman.suit.IronManSuit suit = com.projecthero.mod.ironman.suit.IronManSuits.byId(suitId);
		if (suit != null) { // v0.18.11 (user): what it spares you and what it takes itself are two things
			tooltip.add((suit.mirrorsDamage() ? Component.translatable("item.projecthero.ironman.mitigation", com.projecthero.mod.ironman.suit.SuitDefence.percent(suit.resistanceAmplifier() + 1))
					: Component.translatable("item.projecthero.ironman.mitigation_all")).withStyle(ChatFormatting.AQUA));
			tooltip.add(Component.translatable(com.projecthero.mod.ironman.suit.EraFour.nano(suitId) ? "item.projecthero.ironman.nanites_max" : "item.projecthero.ironman.integrity_max",
					Math.round(suit.maxIntegrity())).withStyle(ChatFormatting.AQUA));
		}
		int cargo = com.projecthero.mod.ironman.suit.SuitHold.used(stack);
		if (cargo > 0) { // v0.18.11 (user)
			tooltip.add(Component.translatable("item.projecthero.ironman.cargo", cargo, com.projecthero.mod.ironman.suit.SuitHold.SLOTS).withStyle(ChatFormatting.GOLD));
		}
		if (com.projecthero.mod.ironman.suit.PartyWear.on(stack)) { // v0.18.11 (user)
			tooltip.add(Component.translatable("screen.projecthero.suit_platform.party_worn", com.projecthero.mod.ironman.IronManEnergy.REPAIR_SECONDS / 60).withStyle(ChatFormatting.GOLD));
		}
		com.projecthero.mod.ultron.item.VibraniumPlating.appendTooltip(stack, tooltip); // v0.15.12
	}
}
