package com.projecthero.mod.gametest;

import java.util.List;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.HulkbusterHealth;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManHighlight;
import com.projecthero.mod.ironman.IronManSuitTicker;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.gear.KeptOnDeath;
import com.projecthero.mod.ironman.gear.StarkGear;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.loot.SupplyItem;

import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;

/**
 * v0.18.11 (the user's list of 2026-12-31): the same charging and repair times on every Mark, enemies through blocks on every Mark, no suit
 * repairs in a Hulkbuster, and Stark gear that comes back after a death. (The full hit on the suit: {@code IronManEraOneArmourGameTests}.)
 */
public class IronManCoreRulesGameTests implements FabricGameTest {
	private static final ArmorItem.Type[] TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS };

	private static ServerPlayer tony(GameTestHelper h) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		TonyStark.grant(p);
		p.getInventory().clearContent();
		BlockPos at = h.absolutePos(new BlockPos(1, 2, 3));
		p.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		return p;
	}

	private static void leave(GameTestHelper h, ServerPlayer p) {
		h.getLevel().getServer().getPlayerList().remove(p);
	}

	private static boolean near(float a, float b) {
		return Math.abs(a - b) < 0.01f;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void everyMarkChargesAndRepairsInTheSameTime(GameTestHelper h) {
		for (IronManSuit s : IronManSuits.all()) {
			float cap = IronManEnergy.capacity(s.id());
			h.assertTrue(cap > 0f, s.id() + " has a reactor");
			h.assertTrue(near(IronManEnergy.platformEnergyPerSecond(s), cap / 240f), s.id() + ": 4 minutes on a platform");
			h.assertTrue(near(IronManEnergy.standingEnergyPerSecond(s.id(), false), cap / 360f), s.id() + ": 6 minutes standing");
			h.assertTrue(near(IronManEnergy.standingEnergyPerSecond(s.id(), true), cap / 300f), s.id() + ": 1% in 3 seconds powered down");
			h.assertTrue(near(s.energyRegenPerSecond(), cap / 360f), s.id() + ": 6 minutes worn");
			h.assertTrue(near(IronManEnergy.platformIntegrityPerSecond(s), IronManEnergy.maxIntegrity(s.id()) / 600f), s.id() + ": 10 minutes for a full repair");
		}
		h.succeed();
	}

	/** Behind a wall of blocks, on all twenty Marks; and it is back once a blackout is over. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void everyMarkSeesEnemiesThroughBlocks(GameTestHelper h) {
		for (int y = 1; y < 5; y++) {
			for (int x = 0; x < 8; x++) {
				h.setBlock(new BlockPos(x, y, 5), net.minecraft.world.level.block.Blocks.STONE);
			}
		}
		Zombie z = h.spawn(EntityType.ZOMBIE, new BlockPos(3, 2, 6));
		z.setNoAi(true);
		for (IronManSuit s : IronManSuits.all()) {
			ServerPlayer p = tony(h);
			EraThreeTestKit.wear(p, s.id());
			IronManEnergy.setIntegrity(p, s.id(), IronManEnergy.maxIntegrity(s.id()));
			IronManEnergy.setEnergy(p, s.id(), IronManEnergy.capacity(s.id()));
			h.assertFalse(p.hasLineOfSight(z), "there is a wall between them");
			IronManSuitTicker.tick(p);
			h.assertTrue(IronManHighlight.outlines(p, z), s.id() + ": outlined through the wall");
			IronManSuitTicker.mirrorPrivateHighlight(p);
			h.assertTrue(p.getAttachedOrElse(ModAttachments.IRON_MAN_HIGHLIGHT_ON, false), s.id() + ": and its wearer's screen is told");
			TonyStark.setOverloadUntil(p, h.getLevel().getGameTime() + 100);
			IronManSuitTicker.tick(p);
			h.assertFalse(IronManHighlight.outlines(p, z), s.id() + ": dark in a blackout");
			TonyStark.setOverloadUntil(p, 0L);
			IronManSuitTicker.tick(p);
			h.assertTrue(IronManHighlight.outlines(p, z), s.id() + ": back after it");
			leave(h, p);
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void noSuitRepairsInAHulkbuster(GameTestHelper h) {
		SupplyItem kit = null;
		for (Item i : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
			if (i instanceof SupplyItem s && s.kind() == SupplyItem.Kind.SUIT_REPAIR_KIT) {
				kit = s;
			}
		}
		for (String id : new String[] { "mark_8", "hulkbuster_2", "mark_6" }) {
			ServerPlayer p = tony(h);
			EraThreeTestKit.wear(p, id);
			float third = IronManEnergy.maxIntegrity(id) / 3f;
			IronManEnergy.setIntegrity(p, id, third);
			ItemStack held = new ItemStack(kit, 2);
			ItemStack after = kit.finishUsingItem(held, h.getLevel(), p);
			boolean hulkbuster = HulkbusterHealth.has(id);
			h.assertTrue(IronManEnergy.integrity(p, id) == third == hulkbuster, id + ": integrity " + IronManEnergy.integrity(p, id));
			h.assertTrue(after.getCount() == (hulkbuster ? 2 : 1), id + ": kits left " + after.getCount());
			h.assertTrue(HulkbusterHealth.refusesRepairs(p) == hulkbuster, id + ": iron on another suit too");
			leave(h, p);
		}
		h.succeed();
	}

	private interface Put {
		void on(ServerPlayer p);
	}

	private static List<ItemStack> suit(String id) {
		return java.util.Arrays.stream(TYPES).map(t -> new ItemStack(IronManItems.armor(id, t))).toList();
	}

	private static Item gear(Class<?> type) {
		return net.minecraft.core.registries.BuiltInRegistries.ITEM.stream().filter(type::isInstance).findFirst().orElseThrow();
	}

	/** A real death and a real respawn, for everything a Stark slot can hold: into the inventory, or at their feet when it is full, exactly once. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void starkGearComesBackAfterADeath(GameTestHelper h) {
		var server = h.getLevel().getServer();
		GameRules.BooleanValue rule = h.getLevel().getGameRules().getRule(GameRules.RULE_KEEPINVENTORY);
		boolean was = rule.get();
		Item repeaters = gear(com.projecthero.mod.ironman.gear.MicroRepeatersItem.class), party = gear(com.projecthero.mod.ironman.gear.HousePartyItem.class);
		record Case(String name, Put put, AttachmentType<?> slot, java.util.function.Predicate<ItemStack> is, int count) {
		}
		List<Case> cases = List.of(
				new Case("Micro-Repeaters", p -> StarkGear.setGear(p, new ItemStack(repeaters)), ModAttachments.STARK_GEAR, s -> s.is(repeaters), 1),
				new Case("House Party", p -> StarkGear.setGear(p, new ItemStack(party)), ModAttachments.STARK_GEAR, s -> s.is(party), 1),
				new Case("folded Mk XII", p -> p.setAttached(ModAttachments.NANO_UNIT, suit("mark_12")), ModAttachments.NANO_UNIT, of("mark_12"), 4),
				new Case("folded Mk XVIII", p -> p.setAttached(ModAttachments.ERA_FOUR_UNIT, suit("mark_18")), ModAttachments.ERA_FOUR_UNIT, of("mark_18"), 4));
		try {
			for (Case c : cases) {
				for (int way = 0; way < 3; way++) { // room, a full inventory, keepInventory
					rule.set(way == 2, server);
					ServerPlayer p = tony(h);
					c.put.on(p);
					p.hurt(h.getLevel().damageSources().genericKill(), Float.MAX_VALUE);
					h.assertTrue(p.isDeadOrDying(), c.name + ": dead");
					h.assertTrue(p.hasAttached(c.slot) == (way == 2), c.name + ": the slot is " + (way == 2 ? "kept" : "emptied"));
					KeptOnDeath.give(p);
					h.assertTrue(count(p, c.is) == 0, c.name + ": nothing goes to a dead body");
					h.assertTrue(dropped(h, p, c.is).isEmpty(), c.name + ": nothing lies where they died");
					ServerPlayer back = server.getPlayerList().respawn(p, false, Entity.RemovalReason.KILLED);
					if (way == 1) { // (they come back empty-handed: undo that, fill up, and hand it over again)
						List<ItemStack> kept = back.getInventory().items.stream().filter(c.is).map(ItemStack::copy).toList();
						back.getInventory().clearContent();
						for (int i = 0; i < 36; i++) {
							back.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
						}
						kept.forEach(s -> KeptOnDeath.keep(back, s));
						StarkGear.tick(back);
						List<ItemEntity> floor = dropped(h, back, c.is);
						h.assertTrue(floor.size() == c.count, c.name + ": a full inventory, so at their feet: " + floor.size());
						floor.forEach(ItemEntity::discard);
					} else {
						StarkGear.tick(back);
						h.assertTrue(count(back, c.is) == (way == 0 ? c.count : 0), c.name + ": in the inventory: " + count(back, c.is));
						h.assertTrue(way != 2 || back.hasAttached(c.slot), c.name + ": keepInventory leaves it where it was");
					}
					h.assertFalse(back.hasAttached(ModAttachments.KEPT_ON_DEATH), c.name + ": handed over once");
					leave(h, back);
				}
			}
		} finally {
			rule.set(was, server);
		}
		h.succeed();
	}

	private static java.util.function.Predicate<ItemStack> of(String suit) {
		return s -> s.getItem() instanceof IronManArmorItem a && suit.equals(a.suitId());
	}

	private static int count(ServerPlayer p, java.util.function.Predicate<ItemStack> is) {
		int n = 0;
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
			n += is.test(p.getInventory().getItem(i)) ? 1 : 0;
		}
		return n;
	}

	private static List<ItemEntity> dropped(GameTestHelper h, ServerPlayer p, java.util.function.Predicate<ItemStack> is) {
		return ((net.minecraft.server.level.ServerLevel) p.level()).getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(6), e -> is.test(e.getItem()));
	}
}
