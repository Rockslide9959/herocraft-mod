package com.projecthero.mod.gametest;

import java.util.List;
import java.util.Map;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.HulkbusterHealth;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManHighlight;
import com.projecthero.mod.ironman.IronManSuitTicker;
import com.projecthero.mod.ironman.PartDamage;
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

	/** Mk I to XX, energy a second worn (user, 2026-12-31: "lower the worn energy recharge to the old numbers again"). */
	private static final Map<String, Float> WORN = Map.ofEntries(Map.entry("mark_1", 1f), Map.entry("mark_1_v2", 1.5f), Map.entry("mark_iii", 2f), Map.entry("mark_4", 2f),
			Map.entry("mark_v", 2.5f), Map.entry("mark_2", 6f), Map.entry("mark_6", 2.5f), Map.entry("mark_vii", 2.5f), Map.entry("mark_9", 2.5f), Map.entry("mark_8", 2.5f),
			Map.entry("mark_11", 3f), Map.entry("mark_12", 3f), Map.entry("mark_14", 3f), Map.entry("mark_15", 3.5f), Map.entry("hulkbuster_2", 3f),
			Map.entry("mark_16", 3.5f), Map.entry("mark_17", 3.8f), Map.entry("mark_18", 4f), Map.entry("mark_19", 4.4f), Map.entry("mark_20", 4.8f));

	@GameTest(template = EMPTY_STRUCTURE)
	public void everyMarkChargesAndRepairsInTheSameTime(GameTestHelper h) {
		for (IronManSuit s : IronManSuits.all()) {
			float cap = IronManEnergy.capacity(s.id());
			h.assertTrue(cap > 0f, s.id() + " has a reactor");
			h.assertTrue(near(IronManEnergy.platformEnergyPerSecond(s), cap / 240f), s.id() + ": 4 minutes on a platform");
			h.assertTrue(near(IronManEnergy.standingEnergyPerSecond(s.id(), false), WORN.get(s.id())), s.id() + ": standing as when it is worn");
			h.assertTrue(near(IronManEnergy.standingEnergyPerSecond(s.id(), true), cap / 300f), s.id() + ": 1% in 3 seconds powered down");
			h.assertTrue(near(s.energyRegenPerSecond(), WORN.get(s.id())), s.id() + " worn: " + s.energyRegenPerSecond());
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

	/** User: "i want to be able to put iron into a broken suitcase in order to repair it enough to be worn again". */
	@GameTest(template = EMPTY_STRUCTURE)
	public void ironMendsABrokenSuitcase(GameTestHelper h) {
		var types = new net.minecraft.world.item.ArmorItem.Type[] { net.minecraft.world.item.ArmorItem.Type.HELMET, net.minecraft.world.item.ArmorItem.Type.CHESTPLATE,
				net.minecraft.world.item.ArmorItem.Type.LEGGINGS, net.minecraft.world.item.ArmorItem.Type.BOOTS };
		var iron = net.minecraft.world.item.Items.IRON_INGOT;
		var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
		for (String suit : com.projecthero.mod.ironman.ability.era1.EraOneAttache.ATTACHE_FOLD) {
			ServerPlayer p = h.makeMockServerPlayerInLevel();
			p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
			com.projecthero.mod.ironman.TonyStark.grant(p);
			p.getInventory().clearContent();
			var slots = net.minecraft.core.NonNullList.withSize(4, ItemStack.EMPTY);
			for (int i = 0; i < 4; i++) {
				slots.set(i, new ItemStack(com.projecthero.mod.ironman.item.IronManItems.armor(suit, types[i])));
				IronManEnergy.stampStack(slots.get(i), 200f, 0f);
			}
			ItemStack c = com.projecthero.mod.ironman.ability.era1.EraOneAttache.makeCase(slots, p.getUUID(), suit);
			p.setItemInHand(hand, c);
			float max = IronManEnergy.maxIntegrity(suit);
			// no iron: refused, nothing changes
			c.use(h.getLevel(), p, hand);
			h.assertTrue(com.projecthero.mod.ironman.item.AttacheRepair.broken(c) && !com.projecthero.mod.ironman.ability.era1.EraOneAttache.unfolding(p), suit + ": broken and closed");
			// two ingots in the pack: 10%, on every piece, the charge untouched
			p.getInventory().add(new ItemStack(iron, 2));
			c.use(h.getLevel(), p, hand);
			h.assertTrue(p.getInventory().countItem(iron) == 0, suit + ": both used");
			for (ItemStack s : com.projecthero.mod.ironman.item.SuitcaseContents.nonEmpty(c)) {
				h.assertTrue(near(IronManEnergy.stackIntegrity(s, suit), max * 0.1f) && near(IronManEnergy.stackEnergy(s, suit), 200f), suit + ": every piece at 10%, " + IronManEnergy.stackIntegrity(s, suit));
			}
			// the inventory: right button one ingot, left button up to the 25%, the rest stays on the cursor
			var slot = p.inventoryMenu.getSlot(36 + p.getInventory().selected);
			ItemStack cursor = new ItemStack(iron, 10);
			h.assertTrue(c.overrideOtherStackedOnMe(cursor, slot, net.minecraft.world.inventory.ClickAction.SECONDARY, p, net.minecraft.world.entity.SlotAccess.NULL) && cursor.getCount() == 9, suit + ": one");
			h.assertTrue(c.overrideOtherStackedOnMe(cursor, slot, net.minecraft.world.inventory.ClickAction.PRIMARY, p, net.minecraft.world.entity.SlotAccess.NULL) && cursor.getCount() == 7, suit + ": two more, not ten: " + cursor);
			h.assertFalse(c.overrideOtherStackedOnMe(cursor, slot, net.minecraft.world.inventory.ClickAction.PRIMARY, p, net.minecraft.world.entity.SlotAccess.NULL), suit + ": and no more than 25%");
			h.assertTrue(cursor.getCount() == 7 && near(IronManEnergy.stackIntegrity(com.projecthero.mod.ironman.ability.era1.EraOneAttache.reference(c), suit), max * 0.25f), suit + ": 25%");
			// and on it goes
			c.use(h.getLevel(), p, hand);
			h.assertTrue(com.projecthero.mod.ironman.ability.era1.EraOneAttache.unfolding(p), suit + ": opens");
			com.projecthero.mod.ironman.ability.era1.EraOneAttache.finishForTests(p);
			h.assertTrue(com.projecthero.mod.ironman.IronManArmor.wearingFullSuit(p, suit) && near(IronManEnergy.integrity(p, suit), max * 0.25f) && p.getMainHandItem().isEmpty(), suit + ": worn at 25%, the case used up");
			h.getLevel().getServer().getPlayerList().remove(p);
		}
		h.succeed();
	}

	// ------------------------------------------------------------------ the suit they die in

	private static final String[] FORMS = { "mark_1", "mark_4", "mark_iii", "mark_v", "mark_2", "mark_6", "mark_12", "mark_16", "mark_17", "mark_20" };

	private static ServerPlayer dressed(GameTestHelper h, String suit, float share) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				h.setBlock(new BlockPos(x, 1, z), net.minecraft.world.level.block.Blocks.STONE);
			}
		}
		ServerPlayer p = tony(h);
		EraThreeTestKit.wear(p, suit);
		try { // a fresh mock player is spawn-protected
			java.lang.reflect.Field f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
			f.setAccessible(true);
			f.setInt(p, 0);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		IronManEnergy.setIntegrity(p, suit, IronManEnergy.maxIntegrity(suit) * share);
		return p;
	}

	private static void kill(GameTestHelper h, ServerPlayer p) {
		p.hurt(h.getLevel().damageSources().genericKill(), Float.MAX_VALUE);
	}

	private static List<Entity> left(GameTestHelper h, ServerPlayer p) {
		return h.getLevel().getEntitiesOfClass(Entity.class, new net.minecraft.world.phys.AABB(h.absolutePos(new BlockPos(3, 3, 3))).inflate(7), e -> p.getUUID().equals(owner(e)));
	}

	private static java.util.UUID owner(Entity e) {
		return e instanceof com.projecthero.mod.ironman.entity.LeftSuitEntity l ? l.ownerId()
				: e instanceof com.projecthero.mod.ironman.crate.StandingSuitEntity s ? s.ownerId()
				: e instanceof com.projecthero.mod.ironman.entity.IronManSentryEntity s ? s.ownerId() : null;
	}

	private static float integrityOf(Entity e, String suit) {
		if (e instanceof com.projecthero.mod.ironman.crate.StandingSuitEntity s) {
			return s.integrity();
		}
		if (e instanceof com.projecthero.mod.ironman.entity.IronManSentryEntity s) {
			return s.integrity();
		}
		ItemStack held = ((com.projecthero.mod.ironman.entity.LeftSuitEntity) e).holds().get(0);
		return IronManEnergy.stackIntegrity(held.getItem() instanceof IronManArmorItem ? held : com.projecthero.mod.ironman.ability.era1.EraOneAttache.reference(held), suit);
	}

	/** User: "when the player dies the armour goes into sentry mode or its suitcase form ... loses like 25% integrity ... stays by where you died". */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void theSuitStaysWhereTheyDied(GameTestHelper h) {
		var server = h.getLevel().getServer();
		GameRules.BooleanValue rule = h.getLevel().getGameRules().getRule(GameRules.RULE_KEEPINVENTORY);
		boolean was = rule.get();
		try {
			for (String suit : FORMS) {
				for (boolean keep : new boolean[] { false, true }) {
					for (float share : new float[] { 1f, 0.2f }) { // 75% left; and never under 10%
						rule.set(keep, server);
						String name = suit + (keep ? ", keepInventory" : "") + ", from " + share;
						ServerPlayer p = dressed(h, suit, share);
						p.getInventory().setItem(5, new ItemStack(Items.DIRT, 3));
						kill(h, p);
						h.assertTrue(p.isDeadOrDying(), name + ": dead");
						h.assertTrue(count(p, of(suit)) == 0, name + ": nothing of it on the body");
						h.assertTrue(dropped(h, p, of(suit)).isEmpty(), name + ": nothing of it dropped");
						h.assertTrue(count(p, s -> s.is(Items.DIRT)) == (keep ? 1 : 0), name + ": everything else as always");
						List<Entity> there = left(h, p);
						h.assertTrue(there.size() == 1, name + ": one suit there: " + there);
						Entity e = there.get(0);
						String form = suit.equals("mark_1") || suit.equals("mark_4") ? "StandingSuitEntity" : suit.equals("mark_iii") || suit.equals("mark_v")
								|| !com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.MODE_SENTRY_SUITS.contains(suit) && !com.projecthero.mod.ironman.ability.era1.SentryShiftC.owns(suit) ? "LeftSuitEntity" : "IronManSentryEntity";
						h.assertTrue(e.getClass().getSimpleName().equals(form), name + ": stands or lies as " + form + ": " + e);
						float max = IronManEnergy.maxIntegrity(suit), want = max * (share == 1f ? 0.75f : 0.1f);
						h.assertTrue(near(integrityOf(e, suit), want), name + ": " + integrityOf(e, suit) + " left, not " + want);
						ServerPlayer back = server.getPlayerList().respawn(p, false, Entity.RemovalReason.KILLED);
						h.assertTrue(count(back, of(suit)) == 0 && !back.hasAttached(ModAttachments.KEPT_ON_DEATH), name + ": and no second one with them");
						h.assertFalse(back.hasAttached(ModAttachments.LEFT_SUIT_NOTE), name + ": told");
						dropped(h, p, s -> true).forEach(ItemEntity::discard);
						e.discard();
						leave(h, back);
					}
				}
			}
		} finally {
			rule.set(was, server);
		}
		h.succeed();
	}

	/** The hit that kills them comes off the player only: the suit pays its quarter and no more, even if it would have been broken by it. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theKillingHitIsNotCountedTwice(GameTestHelper h) {
		ServerPlayer p = dressed(h, "mark_2", 0.5f);
		p.setHealth(1f);
		float max = IronManEnergy.maxIntegrity("mark_2");
		p.hurt(h.getLevel().damageSources().source(net.minecraft.world.damagesource.DamageTypes.MOB_ATTACK), max);
		h.assertTrue(p.isDeadOrDying(), "dead");
		List<Entity> there = left(h, p);
		h.assertTrue(there.size() == 1 && near(integrityOf(there.get(0), "mark_2"), max * 0.25f), "half a suit is a quarter now: " + there);
		there.forEach(Entity::discard);
		leave(h, p);
		h.succeed();
	}

	/** A case and a chest unit: nobody else can take them, nothing destroys them, their owner has them back whole. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void onlyTheOwnerPicksItUp(GameTestHelper h) {
		var server = h.getLevel().getServer();
		for (String suit : new String[] { "mark_v", "mark_17" }) {
			ServerPlayer p = dressed(h, suit, 1f);
			kill(h, p);
			ServerPlayer back = server.getPlayerList().respawn(p, false, Entity.RemovalReason.KILLED);
			var e = (com.projecthero.mod.ironman.entity.LeftSuitEntity) left(h, p).get(0);
			ServerPlayer other = tony(h);
			e.playerTouch(other);
			e.interact(other, net.minecraft.world.InteractionHand.MAIN_HAND);
			h.getLevel().explode(null, e.getX(), e.getY() + 0.5, e.getZ(), 4f, net.minecraft.world.level.Level.ExplosionInteraction.NONE);
			e.hurt(h.getLevel().damageSources().lava(), 1000f);
			h.assertTrue(!e.isRemoved() && count(other, s -> !s.isEmpty()) == 0, suit + ": still there");
			var tag = new net.minecraft.nbt.CompoundTag(); // through a save
			h.assertTrue(e.save(tag), suit + ": is saved");
			var again = (com.projecthero.mod.ironman.entity.LeftSuitEntity) EntityType.create(tag, h.getLevel()).orElseThrow();
			h.assertTrue(again.holds().size() == e.holds().size() && p.getUUID().equals(again.ownerId()) && !again.shown().isEmpty(), suit + ": loads as it was");
			e.playerTouch(back);
			h.assertTrue(e.isRemoved(), suit + ": the owner takes it");
			if (suit.equals("mark_17")) {
				h.assertTrue(com.projecthero.mod.ironman.nanite.EraFourUnit.pieces(back).size() == 4, "back on the chest as the unit");
			} else {
				h.assertTrue(count(back, s -> s.getItem() instanceof com.projecthero.mod.ironman.item.StarkAttacheItem) == 1, "the case is in the inventory");
			}
			leave(h, other);
			leave(h, back);
		}
		h.succeed();
	}

	/** Over lava: the one safe block there is. Below the world: where they last stood. In an arena: with them. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void lavaAndTheVoidDontKeepIt(GameTestHelper h) {
		var level = h.getLevel();
		ServerPlayer p = dressed(h, "mark_v", 1f);
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				if (x != 6 || z != 6) {
					h.setBlock(new BlockPos(x, 1, z), net.minecraft.world.level.block.Blocks.LAVA);
				}
			}
		}
		BlockPos safe = h.absolutePos(new BlockPos(6, 2, 6)), over = h.absolutePos(new BlockPos(5, 3, 5));
		p.teleportTo(over.getX() + 0.5, over.getY(), over.getZ() + 0.5);
		kill(h, p);
		List<Entity> there = left(h, p);
		h.assertTrue(there.size() == 1 && there.get(0).blockPosition().equals(safe), "on the safe block " + safe + ": " + there);
		there.forEach(Entity::discard);
		leave(h, p);
		ServerPlayer q = dressed(h, "mark_v", 1f);
		q.teleportTo(over.getX() + 0.5, level.getMinBuildHeight() - 70, over.getZ() + 0.5);
		kill(h, q);
		boolean kept = q.hasAttached(ModAttachments.KEPT_ON_DEATH), lies = !level.getEntitiesOfClass(com.projecthero.mod.ironman.entity.LeftSuitEntity.class,
				new net.minecraft.world.phys.AABB(over).inflate(40, 500, 40), e -> q.getUUID().equals(e.ownerId()) && e.getY() >= level.getMinBuildHeight()).isEmpty();
		h.assertTrue(kept != lies, "the void: on firm ground or with them, one of the two: " + kept + " " + lies);
		level.getEntitiesOfClass(com.projecthero.mod.ironman.entity.LeftSuitEntity.class, new net.minecraft.world.phys.AABB(over).inflate(40, 500, 40), e -> q.getUUID().equals(e.ownerId())).forEach(Entity::discard);
		leave(h, q);
		h.assertFalse(com.projecthero.mod.ironman.suit.SuitAfterDeath.lasting(com.projecthero.mod.galactus.orbit.GalactusOrbit.DIMENSION), "nothing is left in the orbit");
		h.assertTrue(com.projecthero.mod.ironman.suit.SuitAfterDeath.lasting(level.dimension()), "but here it is");
		h.succeed();
	}

	/** v0.18.12 (user: "Weaker, never off"): the six parts always add up to the integrity, one part takes a hit, the worst is repaired first. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void damagedPartsAreWeakerNeverOff(GameTestHelper h) {
		ServerPlayer p = tony(h);
		EraThreeTestKit.wear(p, "mark_iii");
		float max = IronManEnergy.maxIntegrity("mark_iii");
		IronManEnergy.setIntegrity(p, "mark_iii", max);
		float all = 0f;
		for (int i = 0; i < PartDamage.COUNT; i++) {
			all += PartDamage.share(i);
			h.assertTrue(PartDamage.factor(p, i) == 1f, "a whole suit: part " + i);
		}
		h.assertTrue(near(all, 1f), "the shares add up to the suit: " + all);
		IronManEnergy.setIntegrity(p, "mark_iii", max * 0.95f);
		int hit = 0;
		for (float f : PartDamage.of(p)) {
			hit += f < 0.999f ? 1 : 0;
		}
		h.assertTrue(hit == 1, "one hit lands on one part, not on " + hit);
		for (float left = 0.9f; left > 0.04f; left -= 0.05f) {
			IronManEnergy.setIntegrity(p, "mark_iii", max * left);
			float[] f = PartDamage.of(p);
			float sum = 0f;
			for (int i = 0; i < PartDamage.COUNT; i++) {
				sum += f[i] * PartDamage.share(i);
				h.assertTrue(PartDamage.factor(p, i) >= 1f - PartDamage.RED_LOSS, "never worse than red");
			}
			h.assertTrue(near(sum, left), "the parts hold " + sum + " of " + left);
		}
		float[] before = PartDamage.of(p).clone();
		IronManEnergy.setIntegrity(p, "mark_iii", max * 0.5f);
		float[] after = PartDamage.of(p);
		float low = 1f;
		for (float f : after) {
			low = Math.min(low, f);
		}
		for (int i = 0; i < PartDamage.COUNT; i++) {
			h.assertTrue(after[i] >= before[i] - 0.001f && (after[i] <= low + 0.01f || near(after[i], before[i])), "the worst part is repaired first: part " + i);
		}
		h.assertTrue(near(PartDamage.works(0.9f), 1f) && near(PartDamage.works(0.7f), 1f) && near(PartDamage.works(0.5f), 0.85f) && near(PartDamage.works(0f), 0.7f), "blue, yellow, orange, red");
		IronManEnergy.setIntegrity(p, "mark_iii", max);
		IronManEnergy.useUp(p, "mark_iii", max * 0.3f);
		for (float f : PartDamage.of(p)) {
			h.assertTrue(near(f, 0.7f), "what a suit spends of itself comes from all its parts alike: " + f);
		}
		IronManEnergy.setIntegrity(p, "mark_iii", 1f);
		h.assertTrue(near((float) com.projecthero.mod.ironman.IronManTargeting.range(p), (float) com.projecthero.mod.ironman.IronManTargeting.RANGE * PartDamage.sight(p)), "a damaged helmet locks on less far");
		IronManEnergy.setIntegrity(p, "mark_iii", max);
		h.assertTrue(PartDamage.legs(p) == 1f && PartDamage.sight(p) == 1f, "repaired: as new");
		leave(h, p);
		h.succeed();
	}
}
