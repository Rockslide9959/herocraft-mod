package com.projecthero.mod.gametest;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.hero.ExperimentalPowers;
import com.projecthero.mod.hero.Power;
import com.projecthero.mod.hero.Powers;
import com.projecthero.mod.sentry.Sentry;
import com.projecthero.mod.sentry.item.SentrySuitItem;
import com.projecthero.mod.spider.SpiderMan;
import com.projecthero.mod.symbiote.Symbiote;
import com.projecthero.mod.symbiote.SymbioteHunger;
import com.projecthero.mod.symbiote.SymbioteState;
import com.projecthero.mod.symbiote.SymbioteSuit;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;

/**
 * v0.18.3 (Discord: "sentry suit deletes itself if you have symbiote with it" / "it voided my mending prot 4 unbreaking 3 boots"):
 * whatever armour the Symbiote suit displaces is stowed and must come back whole -- every enchantment, name and damage value --
 * on retract, on a forced retract, on death (normal death rules) and across a save/load.
 *
 * <p>The root cause was the Symbiote state's client sync codec: {@code ByteBufCodecs.fromCodec} encodes with plain NbtOps, which
 * cannot write an enchanted stack, and Fabric encodes before it stores -- so the suit-up's save threw after the armour had already
 * been swapped out, and the next tick's "not suited, delete the stray pieces" pass ate the evidence.
 */
public class SymbioteStowGameTests implements FabricGameTest {

	private static ServerPlayer host(GameTestHelper helper) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		helper.assertTrue(Symbiote.grant(p), "bond takes");
		return p;
	}

	private static void enchant(GameTestHelper helper, ItemStack stack, ResourceKey<Enchantment> key, int level) {
		stack.enchant(helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(key), level);
	}

	/** The reporter's boots: Mending, Protection IV, Unbreaking III, plus a name and some wear so every component is checked. */
	private static ItemStack godBoots(GameTestHelper helper) {
		return godBoots(helper, "Vib Boots");
	}

	/** Each test names its own boots, so drops from tests running side by side can never be mistaken for each other. */
	private static ItemStack godBoots(GameTestHelper helper, String name) {
		ItemStack boots = new ItemStack(Items.DIAMOND_BOOTS);
		enchant(helper, boots, Enchantments.MENDING, 1);
		enchant(helper, boots, Enchantments.PROTECTION, 4);
		enchant(helper, boots, Enchantments.UNBREAKING, 3);
		boots.set(DataComponents.CUSTOM_NAME, Component.literal(name));
		boots.setDamageValue(57);
		return boots;
	}

	private static ItemStack helmet(GameTestHelper helper) {
		ItemStack helm = new ItemStack(Items.NETHERITE_HELMET);
		enchant(helper, helm, Enchantments.RESPIRATION, 3);
		enchant(helper, helm, Enchantments.AQUA_AFFINITY, 1);
		return helm;
	}

	private static void settle(ServerPlayer p) {
		Symbiote.state(p).transformStartTick -= 10_000L;
		Symbiote.tick(p);
		Symbiote.enforce(p);
	}

	private static void suitUp(GameTestHelper helper, ServerPlayer p) {
		Symbiote.state(p).toggleReadyAt = 0L;
		Symbiote.toggle(p);
		Symbiote.enforce(p); // the tick after: the "not suited, delete stray pieces" gate that used to eat the armour
		settle(p);
		helper.assertTrue(Symbiote.isActive(p) && SymbioteSuit.wearingFullSet(p), "suited up");
	}

	private static void retract(ServerPlayer p) {
		Symbiote.state(p).toggleReadyAt = 0L;
		Symbiote.toggle(p);
		settle(p);
	}

	private static void assertSame(GameTestHelper helper, ItemStack expected, ItemStack actual, String what) {
		helper.assertTrue(ItemStack.isSameItemSameComponents(expected, actual) && expected.getCount() == actual.getCount(),
				what + ": expected " + expected + " " + expected.getComponentsPatch() + ", got " + actual + " " + actual.getComponentsPatch());
	}

	private static boolean droppedNear(GameTestHelper helper, ServerPlayer p, ItemStack expected) {
		return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(p.blockPosition()).inflate(6),
				e -> ItemStack.isSameItemSameComponents(e.getItem(), expected)).size() >= 1;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void enchantedArmourRoundTripsWhole(GameTestHelper helper) {
		ServerPlayer p = host(helper);
		ItemStack boots = godBoots(helper);
		ItemStack helm = helmet(helper);
		ItemStack legs = new ItemStack(Items.IRON_LEGGINGS);
		p.setItemSlot(EquipmentSlot.FEET, boots.copy());
		p.setItemSlot(EquipmentSlot.HEAD, helm.copy());
		p.setItemSlot(EquipmentSlot.LEGS, legs.copy());

		suitUp(helper, p);
		helper.assertTrue(Symbiote.state(p).stowedArmor.nonEmptyStream().count() == 3, "all three pieces stowed");
		retract(p);

		helper.assertFalse(Symbiote.isActive(p) || SymbioteSuit.wearing(p), "suit off");
		assertSame(helper, boots, p.getItemBySlot(EquipmentSlot.FEET), "boots back in their slot");
		assertSame(helper, helm, p.getItemBySlot(EquipmentSlot.HEAD), "helmet back in its slot");
		assertSame(helper, legs, p.getItemBySlot(EquipmentSlot.LEGS), "leggings back in their slot");
		helper.assertTrue(p.getItemBySlot(EquipmentSlot.CHEST).isEmpty(), "the empty slot stays empty");
		helper.assertTrue(Symbiote.state(p).stowedArmor.nonEmptyStream().findAny().isEmpty(), "nothing left stowed");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void sentrySuitAndSymbioteCoexist(GameTestHelper helper) {
		ServerPlayer p = host(helper);
		helper.assertTrue(Sentry.grant(p), "the Sentry as the Primary");
		ItemStack top = new ItemStack(SentrySuitItem.TOP);
		ItemStack trousers = new ItemStack(SentrySuitItem.TROUSERS);
		enchant(helper, top, Enchantments.PROTECTION, 4);
		trousers.setDamageValue(12);
		ItemStack boots = godBoots(helper);
		p.setItemSlot(EquipmentSlot.CHEST, top.copy());
		p.setItemSlot(EquipmentSlot.LEGS, trousers.copy());
		p.setItemSlot(EquipmentSlot.FEET, boots.copy());

		suitUp(helper, p);
		for (int i = 0; i < 40; i++) { // a couple of seconds of server ticks with both powers live
			Symbiote.tick(p);
			Symbiote.enforce(p);
		}
		retract(p);

		assertSame(helper, top, p.getItemBySlot(EquipmentSlot.CHEST), "Sentry top back");
		assertSame(helper, trousers, p.getItemBySlot(EquipmentSlot.LEGS), "Sentry trousers back");
		assertSame(helper, boots, p.getItemBySlot(EquipmentSlot.FEET), "enchanted boots back");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void stowedArmourSurvivesSaveAndLoad(GameTestHelper helper) {
		ServerPlayer p = host(helper);
		ItemStack boots = godBoots(helper);
		p.setItemSlot(EquipmentSlot.FEET, boots.copy());
		suitUp(helper, p);

		CompoundTag saved = p.saveWithoutId(new CompoundTag());
		ServerPlayer reloaded = helper.makeMockServerPlayerInLevel();
		reloaded.load(saved);
		SymbioteState s = reloaded.getAttachedOrElse(ModAttachments.SYMBIOTE_STATE, null);
		helper.assertTrue(s != null && s.active, "the suited state came back from disk");
		assertSame(helper, boots, s.stowedArmor.nonEmptyStream().findFirst().orElse(ItemStack.EMPTY), "the stowed boots came back from disk");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void forcedRetractsGiveArmourBack(GameTestHelper helper) {
		// losing the bond while suited
		ServerPlayer a = host(helper);
		ItemStack boots = godBoots(helper);
		a.setItemSlot(EquipmentSlot.FEET, boots.copy());
		suitUp(helper, a);
		Symbiote.remove(a);
		Symbiote.enforce(a);
		assertSame(helper, boots, a.getItemBySlot(EquipmentSlot.FEET), "bond removed: boots back");

		// relog / dimension change / power loss all go through clearTransient
		ServerPlayer b = host(helper);
		b.setItemSlot(EquipmentSlot.FEET, boots.copy());
		suitUp(helper, b);
		Symbiote.clearTransient(b);
		Symbiote.enforce(b);
		assertSame(helper, boots, b.getItemBySlot(EquipmentSlot.FEET), "clearTransient: boots back");

		// the slot got filled by something else while suited, and the inventory is full: drop it, never delete it
		ServerPlayer c = host(helper);
		boots = godBoots(helper, "Full Inventory Boots");
		c.setItemSlot(EquipmentSlot.FEET, boots.copy());
		suitUp(helper, c);
		c.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.LEATHER_BOOTS));
		for (int i = 0; i < c.getInventory().items.size(); i++) {
			c.getInventory().items.set(i, new ItemStack(Items.DIRT, 64));
		}
		retract(c);
		helper.assertTrue(c.getItemBySlot(EquipmentSlot.FEET).is(Items.LEATHER_BOOTS), "the stranger stays");
		helper.assertTrue(droppedNear(helper, c, boots), "full inventory: the stowed boots drop at the player's feet; near: "
				+ helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(c.blockPosition()).inflate(8), e -> true).stream()
						.map(e -> e.getItem() + "@" + e.blockPosition()).toList() + " player@" + c.blockPosition() + " offhand " + c.getOffhandItem()
				+ " stowed " + Symbiote.state(c).stowedArmor.nonEmptyStream().toList() + " active " + Symbiote.isActive(c));
		helper.succeed();
	}

	/** A Spider-Man host with an empty Hunger meter: the black suit cannot bring him back, so the death is real. */
	private static ServerPlayer mortalSuitedHost(GameTestHelper helper, ItemStack boots) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Power adhesion = Powers.byKey(SpiderMan.SPIDER_ADHESION_KEY);
		ExperimentalPowers.grant(p, adhesion);
		SpiderMan.evolveFromAdhesion(p);
		helper.assertTrue(Symbiote.grant(p), "bond takes");
		p.setItemSlot(EquipmentSlot.FEET, boots.copy());
		suitUp(helper, p);
		SymbioteHunger.set(p, 0.0f);
		return p;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void deathFollowsKeepInventory(GameTestHelper helper) {
		var rule = helper.getLevel().getGameRules().getRule(GameRules.RULE_KEEPINVENTORY);
		boolean was = rule.get();
		ItemStack boots = godBoots(helper, "Death Boots");
		try {
			rule.set(true, helper.getLevel().getServer());
			ServerPlayer kept = mortalSuitedHost(helper, boots);
			kept.kill();
			helper.assertTrue(kept.isDeadOrDying(), "keepInventory: the host really died");
			assertSame(helper, boots, kept.getItemBySlot(EquipmentSlot.FEET), "keepInventory: boots kept on the body");
			helper.assertFalse(SymbioteSuit.wearing(kept), "and no Symbiote piece is left on it");

			rule.set(false, helper.getLevel().getServer());
			ServerPlayer dropped = mortalSuitedHost(helper, boots);
			dropped.kill();
			helper.assertTrue(dropped.isDeadOrDying(), "no keepInventory: the host really died");
			helper.assertTrue(droppedNear(helper, dropped, boots), "no keepInventory: the boots drop like any death loot");
			helper.assertTrue(helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(dropped.blockPosition()).inflate(6),
					e -> SymbioteSuit.isPiece(e.getItem().getItem())).isEmpty(), "and no Symbiote piece drops");
		} finally {
			rule.set(was, helper.getLevel().getServer());
		}
		helper.succeed();
	}
	/** Moon Knight stowed armour the same way, in the same synced-state trap: enchanted gear must come back whole there too. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void moonKnightRoundTripsEnchantedArmour(GameTestHelper helper) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		helper.assertTrue(com.projecthero.mod.moonknight.MoonKnight.grant(p, false), "Moon Knight pact");
		ItemStack boots = godBoots(helper);
		ItemStack helm = helmet(helper);
		p.setItemSlot(EquipmentSlot.FEET, boots.copy());
		p.setItemSlot(EquipmentSlot.HEAD, helm.copy());
		com.projecthero.mod.moonknight.MoonKnight.setTransformedForTesting(p, true);
		helper.assertFalse(ItemStack.isSameItemSameComponents(boots, p.getItemBySlot(EquipmentSlot.FEET)), "suited: the boots are stowed");
		com.projecthero.mod.moonknight.MoonKnight.setTransformedForTesting(p, false);
		assertSame(helper, boots, p.getItemBySlot(EquipmentSlot.FEET), "Moon Knight: boots back");
		assertSame(helper, helm, p.getItemBySlot(EquipmentSlot.HEAD), "Moon Knight: helmet back");
		helper.succeed();
	}
}
