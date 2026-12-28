package com.projecthero.mod.gametest;

import com.projecthero.mod.ironman.IronManBlocks;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

/** v0.14.30: flat flight drains, the Mark 5 Suitcase unfolding onto a Suit Platform, and hand-equipping Iron Man armour (blocked in v0.14.30, allowed again in v0.17.7). */
public class IronManV01430GameTests implements FabricGameTest {

	/** v0.17.7 (user): Iron Man armour goes on like vanilla armour (was v0.14.30: not by hand). */
	@GameTest(template = EMPTY_STRUCTURE)
	public void ironManArmourEquipsByHandLikeVanilla(GameTestHelper h) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		TonyStark.grant(p);
		p.getInventory().clearContent();
		ItemStack helmet = new ItemStack(IronManItems.armor("mark_iii", ArmorItem.Type.HELMET));
		// inventory armour slots 5..8 (helmet .. boots) take it -- drag, shift-click and hot-key swap all check mayPlace
		h.assertTrue(p.inventoryMenu.getSlot(5).mayPlace(helmet), "the helmet slot takes an Iron Man helmet");
		h.assertFalse(p.inventoryMenu.getSlot(6).mayPlace(helmet), "but only the helmet slot (vanilla slot check)");
		// right-click puts it on
		p.setItemInHand(InteractionHand.MAIN_HAND, helmet);
		var r = p.getMainHandItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
		p.setItemInHand(InteractionHand.MAIN_HAND, r.getObject()); // what the use hands back goes in the hand (as vanilla does)
		h.assertTrue(p.getItemBySlot(EquipmentSlot.HEAD).getItem() == IronManItems.armor("mark_iii", ArmorItem.Type.HELMET), "right-click straps the helmet on");
		h.assertTrue(r.getResult().consumesAction() && (p.isCreative() || p.getMainHandItem().isEmpty()), "and it left the hand (no copy outside creative)");
		h.succeed();
	}

	/** v0.17.7 (user): and it comes off by hand again (was v0.14.31: not by hand). */
	@GameTest(template = EMPTY_STRUCTURE)
	public void ironManArmourComesOffByHand(GameTestHelper h) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		TonyStark.grant(p);
		p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(IronManItems.armor("mark_iii", ArmorItem.Type.HELMET)));
		h.assertTrue(p.inventoryMenu.getSlot(5).mayPickup(p), "a worn Iron Man helmet can be picked out of its slot");
		h.succeed();
	}

	/** v0.14.31: gunfire does nothing to an Iron Man wearer; only the Hulkbusters resist knockback. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void ironManArmourIsBulletproofAndResistsKnockback(GameTestHelper h) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		TonyStark.grant(p);
		for (ArmorItem.Type t : new ArmorItem.Type[] { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS }) {
			p.setItemSlot(com.projecthero.mod.ironman.suit.IronManSuitUpManager.slotFor(t), new ItemStack(IronManItems.armor("mark_iii", t)));
		}
		com.projecthero.mod.ironman.IronManEnergy.setEnergy(p, "mark_iii", 2000f);
		com.projecthero.mod.ironman.IronManEnergy.setIntegrity(p, "mark_iii", 800f);
		p.invulnerableTime = 0;
		float hp = p.getHealth();
		ServerPlayer shooter = h.makeMockServerPlayerInLevel();
		com.projecthero.mod.firearm.Gunfire.hit(() -> p.hurt(p.damageSources().playerAttack(shooter), 12f));
		h.assertTrue(p.getHealth() == hp, "a bullet must not hurt an Iron Man wearer");
		h.assertTrue(com.projecthero.mod.ironman.IronManEnergy.integrity(p, "mark_iii") == 800f, "nor drain integrity");
		for (var suit : IronManSuits.all()) {
			float kb = 0f;
			for (ArmorItem.Type t : new ArmorItem.Type[] { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS }) {
				kb += ((ArmorItem) IronManItems.armor(suit.id(), t)).getMaterial().value().knockbackResistance();
			}
			float want = "mark_8".equals(suit.id()) ? 1.0f : "hulkbuster_2".equals(suit.id()) ? 0.7f : 0f; // v0.18.11 (user): diamond, none; // v0.16.1: the Hulkbuster is fully knockback immune
			h.assertTrue(Math.abs(kb - want) < 1.0e-4f, suit.id() + " full-suit knockback resistance must be " + want + ", got " + kb);
		}
		h.assertTrue(com.projecthero.mod.ironman.ability.IronManAbilities.REPULSOR_RANGE == 50.0, "repulsors reach 50 blocks");
		h.succeed();
	}

	/** v0.15.1: Mark 3+ helmets switch the mob highlight on by themselves; the Mark 2 doesn't. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void markThreeAndUpAutoHighlight(GameTestHelper h) {
		for (String id : new String[] { "mark_2", "mark_iii", "mark_4", "mark_v", "mark_6", "mark_vii" }) {
			ServerPlayer p = h.makeMockServerPlayerInLevel();
			p.setGameMode(GameType.SURVIVAL);
			TonyStark.grant(p);
			for (ArmorItem.Type t : new ArmorItem.Type[] { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS }) {
				p.setItemSlot(com.projecthero.mod.ironman.suit.IronManSuitUpManager.slotFor(t), new ItemStack(IronManItems.armor(id, t)));
			}
			com.projecthero.mod.ironman.IronManEnergy.setEnergy(p, id, com.projecthero.mod.ironman.IronManEnergy.capacity(id));
			com.projecthero.mod.ironman.IronManSuitTicker.tick(p);
			boolean on = TonyStark.state(p).mobHighlightOn;
			h.assertTrue(on == !"mark_2".equals(id), id + ": auto highlight expected " + !"mark_2".equals(id) + " but was " + on);
			p.discard();
		}
		h.succeed();
	}
}
