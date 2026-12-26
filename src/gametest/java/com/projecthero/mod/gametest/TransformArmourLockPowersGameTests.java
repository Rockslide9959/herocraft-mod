package com.projecthero.mod.gametest;

import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.projecthero.mod.antman.AntManSuitUp;
import com.projecthero.mod.antman.data.AntManState;
import com.projecthero.mod.antman.AntManItems;
import com.projecthero.mod.armor.TransformArmourLock;
import com.projecthero.mod.armor.TransformArmourLockSources;
import com.projecthero.mod.asta.Asta;
import com.projecthero.mod.asta.AstaForm;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.cyborg.Cyborg;
import com.projecthero.mod.flash.FlashRing;
import com.projecthero.mod.flash.FlashSuit;
import com.projecthero.mod.hero.HeroNames;
import com.projecthero.mod.hero.HeroTiers;
import com.projecthero.mod.hero.ReleaseGate;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.quirk.Quirk;
import com.projecthero.mod.quirk.Quirks;
import com.projecthero.mod.quirk.darkshadow.DarkShadowMoves;
import com.projecthero.mod.raven.Raven;
import com.projecthero.mod.raven.RavenConfig;
import com.projecthero.mod.raven.data.RavenState;
import com.projecthero.mod.sentry.Sentry;
import com.projecthero.mod.sentry.SentryConfig;
import com.projecthero.mod.sentry.SentrySuit;
import com.projecthero.mod.space.suit.SpaceSuit;
import com.projecthero.mod.thorarmor.ThorArmor;
import com.projecthero.mod.vision.Vision;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user, about the Sentry: "Every power that transforms and wears armour shouldnt be able to put armour on, please fix that"):
 * every power that joined {@link TransformArmourLock} takes the same walk ({@link #walk}) -- a diamond set on, change, the set is in the
 * inventory, no way of putting armour on works, change back, the same set is on again -- and {@link #everyHeroIsDecided} goes over all
 * powers, so a future one can't be forgotten.
 */
public class TransformArmourLockPowersGameTests implements FabricGameTest {
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final Item[] DIAMOND = { Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS };
	private static final Item[] IRON = { Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS };
	private static final int WEAR = 57;

	private static ServerPlayer plain(GameTestHelper h) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		p.moveTo(h.absoluteVec(new Vec3(2.5, 2.0, 2.5)));
		p.getInventory().clearContent();
		return p;
	}

	private static ItemStack worn(int i) {
		ItemStack s = new ItemStack(DIAMOND[i]);
		s.setDamageValue(WEAR);
		return s;
	}

	private static void wearDiamond(ServerPlayer p) {
		for (int i = 0; i < 4; i++) {
			p.setItemSlot(SLOTS[i], worn(i));
		}
	}

	private static int slotsWith(ServerPlayer p, Item[] set) {
		int n = 0;
		for (int i = 0; i < 4; i++) {
			n += p.getItemBySlot(SLOTS[i]).is(set[i]) ? 1 : 0;
		}
		return n;
	}

	private static int carried(ServerPlayer p, Item[] set) {
		int n = 0;
		for (Item i : set) {
			n += p.getInventory().countItem(i); // worn pieces included
		}
		return n;
	}

	/** A dispenser under the player's feet shoots {@code piece} up at them. True if it dressed somebody. */
	private static boolean dispense(GameTestHelper h, Item piece) {
		BlockPos at = new BlockPos(2, 1, 2);
		h.setBlock(at, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.UP));
		BlockPos abs = h.absolutePos(at);
		boolean dressed = ArmorItem.dispenseArmor(new BlockSource(h.getLevel(), abs, h.getLevel().getBlockState(abs),
				(DispenserBlockEntity) h.getLevel().getBlockEntity(abs)), new ItemStack(piece));
		h.setBlock(at, Blocks.STONE);
		return dressed;
	}

	/** Every way of putting armour on, tried while {@code id} has the player's body. {@code command}: also with /item replace. */
	private static void nothingGoesOn(GameTestHelper h, ServerPlayer p, String id, boolean command) {
		p.getInventory().selected = 8; // an empty hand: the stowed set is in the first slots
		h.assertTrue(p.getMainHandItem().isEmpty(), id + ": precondition, a free hand");
		for (int i = 0; i < 4; i++) {
			ItemStack before = p.getItemBySlot(SLOTS[i]).copy();
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(IRON[i]));
			p.getMainHandItem().use(p.level(), p, InteractionHand.MAIN_HAND);
			h.assertTrue(ItemStack.isSameItemSameComponents(p.getItemBySlot(SLOTS[i]), before), id + ": right-click changes nothing in " + SLOTS[i]);
			int slot = 8 - SLOTS[i].getIndex();
			h.assertFalse(p.inventoryMenu.getSlot(slot).mayPlace(new ItemStack(IRON[i])), id + ": the " + SLOTS[i] + " slot refuses it");
			int hotbar = p.getInventory().selected;
			p.inventoryMenu.quickMoveStack(p, 36 + hotbar);
			h.assertTrue(slotsWith(p, IRON) == 0, id + ": shift-click doesn't put it on");
			for (int s = 0; s < 36; s++) { // wherever the shift-click put it
				if (p.getInventory().items.get(s).is(IRON[i])) {
					p.getInventory().items.set(s, ItemStack.EMPTY);
				}
			}
			p.getInventory().items.set(hotbar, new ItemStack(IRON[i]));
			p.inventoryMenu.clicked(slot, hotbar, ClickType.SWAP, p);
			h.assertTrue(slotsWith(p, IRON) == 0, id + ": nor does the hot-key");
			for (int s = 0; s < 36; s++) {
				if (p.getInventory().items.get(s).is(IRON[i])) {
					p.getInventory().items.set(s, ItemStack.EMPTY);
				}
			}
			h.assertFalse(dispense(h, IRON[i]), id + ": a dispenser doesn't dress them with " + IRON[i]);
		}
		h.assertTrue(p.inventoryMenu.getSlot(5).mayPlace(new ItemStack(Items.CARVED_PUMPKIN)), id + ": a pumpkin is fine");
		h.assertTrue(p.inventoryMenu.getSlot(6).mayPlace(new ItemStack(Items.ELYTRA)), id + ": an elytra is fine");
		for (Item piece : new Item[] { SpaceSuit.CHESTPLATE, SpaceSuit.BOOTS }) {
			ItemStack s = new ItemStack(piece);
			boolean free = p.getItemBySlot(((ArmorItem) piece).getEquipmentSlot()).isEmpty();
			h.assertTrue(TransformArmourLock.refuses(p, s) == !free, id + ": a Space Suit piece goes in a free slot only: " + s);
		}
		if (command) {
			p.server.getCommands().performPrefixedCommand(p.server.createCommandSourceStack().withSuppressedOutput(),
					"item replace entity " + p.getUUID() + " armor.feet with minecraft:iron_boots");
			h.assertTrue(p.getItemBySlot(EquipmentSlot.FEET).is(Items.IRON_BOOTS), id + ": precondition, the command forces the boots on");
			h.assertTrue(TransformArmourLock.tick(p) == 1 && slotsWith(p, IRON) == 0, id + ": and the next tick takes them off");
			h.assertTrue(p.getInventory().countItem(Items.IRON_BOOTS) == 1, id + ": into the inventory");
			for (int s = 0; s < 36; s++) {
				if (p.getInventory().items.get(s).is(Items.IRON_BOOTS)) {
					p.getInventory().items.set(s, ItemStack.EMPTY); // (they would go back on instead of the diamond ones)
				}
			}
		}
	}

	private static void walk(GameTestHelper h, ServerPlayer p, String id, boolean command, Consumer<ServerPlayer> on, Consumer<ServerPlayer> off) {
		h.assertTrue(TransformArmourLock.activeSource(p) == null, id + ": precondition, not changed yet: " + TransformArmourLock.activeSource(p));
		wearDiamond(p);
		h.assertTrue(TransformArmourLock.tick(p) == 0 && slotsWith(p, DIAMOND) == 4, id + ": armour is fine before");
		on.accept(p);
		TransformArmourLock.Source s = TransformArmourLock.activeSource(p);
		h.assertTrue(s != null && s.id().equals(id), id + ": the rule is on, got " + s);
		TransformArmourLock.tick(p);
		h.assertTrue(slotsWith(p, DIAMOND) == 0 && carried(p, DIAMOND) == 4, id + ": the set is in the inventory, worn "
				+ slotsWith(p, DIAMOND) + ", carried " + carried(p, DIAMOND));
		nothingGoesOn(h, p, id, command);
		h.assertTrue(carried(p, DIAMOND) == 4, id + ": the set is still there");
		off.accept(p);
		h.succeedWhen(() -> {
			TransformArmourLock.tick(p);
			for (int i = 0; i < 4; i++) {
				h.assertTrue(ItemStack.isSameItemSameComponents(p.getItemBySlot(SLOTS[i]), worn(i)), id + ": the same " + SLOTS[i]
						+ " piece is back on, got " + p.getItemBySlot(SLOTS[i]));
			}
			h.assertTrue(carried(p, DIAMOND) == 4, id + ": and no copies, " + carried(p, DIAMOND));
		});
	}

	// ---------------------------------------------------------------- one per power

	@GameTest(template = EMPTY_STRUCTURE)
	public void theSentrysSuitOfLight(GameTestHelper h) {
		ServerPlayer p = plain(h);
		h.assertTrue(Sentry.grant(p), "granted");
		walk(h, p, "sentry", true, q -> h.assertTrue(SentrySuit.toggle(q), "H"), q -> {
			SentryGameTests.edit(q, s -> s.suitChangedAt -= SentryConfig.SUIT_UP_TICKS + 1); // formed
			h.assertTrue(SentrySuit.toggle(q), "H again");
			h.assertTrue(TransformArmourLock.activeSource(q) != null, "still coming apart: not yet");
			SentryGameTests.edit(q, s -> s.suitChangedAt -= 400);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theVoid(GameTestHelper h) {
		ServerPlayer p = plain(h);
		h.assertTrue(Sentry.grant(p), "granted");
		walk(h, p, "the_void", true, q -> SentryGameTests.edit(q, s -> s.voidForm = true), Sentry::leaveVoid);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void cyborgAndHisHologram(GameTestHelper h) {
		ServerPlayer p = plain(h);
		h.assertTrue(Cyborg.grant(p), "granted");
		Cyborg.hologramOn(p);
		walk(h, p, "cyborg", true, Cyborg::dropHologram, Cyborg::hologramOn);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void visionAndHisHologram(GameTestHelper h) {
		ServerPlayer p = plain(h);
		h.assertTrue(Vision.grant(p), "granted");
		Vision.toggleHologram(p);
		walk(h, p, "vision", true, Vision::toggleHologram, Vision::toggleHologram);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void astaOnlyInDevilUnion(GameTestHelper h) {
		ServerPlayer p = plain(h);
		h.assertTrue(Asta.grant(p), "granted");
		for (AstaForm f : AstaForm.values()) {
			Asta.setForm(p, f);
			h.assertTrue(TransformArmourLock.locked(p) == (f == AstaForm.DEVIL_UNION), f + " locks: " + TransformArmourLock.locked(p));
		}
		Asta.setForm(p, AstaForm.BASE);
		walk(h, p, "asta", true, q -> Asta.setForm(q, AstaForm.DEVIL_UNION), q -> Asta.setForm(q, AstaForm.BASE));
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void ravenDuringTrigonsWrath(GameTestHelper h) {
		ServerPlayer p = plain(h);
		h.assertTrue(Raven.grant(p), "granted");
		// the state alone: the move itself throws everything within 12 blocks about, other tests too
		walk(h, p, "raven", true, q -> wrath(q, q.level().getGameTime() + RavenConfig.WRATH_TICKS), q -> wrath(q, 0L));
	}

	private static void wrath(ServerPlayer p, long until) {
		RavenState n = Raven.state(p).copy();
		n.wrathUntil = until;
		p.setAttached(ModAttachments.RAVEN_STATE, n);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void darkShadowsBlackAnkh(GameTestHelper h) {
		ServerPlayer p = plain(h);
		h.assertTrue(Quirks.grant(p, Quirk.DARK_SHADOW), "granted");
		walk(h, p, "dark_shadow", true, q -> h.assertTrue(DarkShadowMoves.toggleAnkh(q), "on"), q -> h.assertFalse(DarkShadowMoves.toggleAnkh(q), "off"));
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void thorsArmour(GameTestHelper h) {
		ServerPlayer p = plain(h);
		com.projecthero.mod.worthiness.Worthiness.setScore(p, com.projecthero.mod.worthiness.Worthiness.TEST_WORTHY_SCORE);
		ItemStack hammer = new ItemStack(com.projecthero.mod.item.ModItems.MJOLNIR);
		p.setItemInHand(InteractionHand.MAIN_HAND, hammer);
		com.projecthero.mod.power.ThorPowers.toggleBinding(p, hammer);
		p.getInventory().selected = 1; // the walk empties the hand it uses
		walk(h, p, "thor", true, q -> {
			ThorArmor.toggle(q);
			h.assertTrue(ThorArmor.fullSetWorn(q), "the conjured set is on");
		}, ThorArmor::strip);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 140)
	public void theFlashSuitOutOfItsRing(GameTestHelper h) {
		ServerPlayer p = plain(h);
		var power = com.projecthero.mod.hero.Powers.byKey(com.projecthero.mod.hero.power.p04.SuperSpeedHandlers.KEY);
		com.projecthero.mod.hero.ExperimentalPowers.grant(p, power);
		ItemStack ring = new ItemStack(FlashSuit.RING);
		ring.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(FlashSuit.HELMET),
				new ItemStack(FlashSuit.CHESTPLATE), new ItemStack(FlashSuit.LEGGINGS), new ItemStack(FlashSuit.BOOTS))));
		walk(h, p, "flash", true, q -> {
			h.assertTrue(FlashRing.putOn(q, ring), "the ring goes on (the finger: a chestplate is worn)");
			FlashRing.toggle(q);
			h.assertTrue(FlashSuit.wearsFull(q), "the suit is out");
		}, q -> {
			q.removeAttached(ModAttachments.FLASH_FX); // the suit-up has played
			FlashRing.toggle(q);
		});
	}

	/** Pieces of the Flash Suit put on by hand, no ring: ordinary armour, mixed as the player likes. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void aHandWornFlashPieceIsOrdinaryArmour(GameTestHelper h) {
		ServerPlayer p = plain(h);
		com.projecthero.mod.hero.ExperimentalPowers.grant(p,
				com.projecthero.mod.hero.Powers.byKey(com.projecthero.mod.hero.power.p04.SuperSpeedHandlers.KEY));
		p.setItemSlot(EquipmentSlot.FEET, new ItemStack(FlashSuit.BOOTS));
		p.setItemSlot(EquipmentSlot.CHEST, worn(1));
		h.assertTrue(TransformArmourLock.tick(p) == 0 && p.getItemBySlot(EquipmentSlot.CHEST).is(Items.DIAMOND_CHESTPLATE), "both stay on");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theAntManSuitFromItsMiniature(GameTestHelper h) {
		ReleaseGate.forceForTests(true);
		try {
			ServerPlayer p = plain(h);
			// no command: one piece replaced and it is no suit any more, so there is nothing left to keep the boots off
			walk(h, p, "ant_man", false, q -> {
				q.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AntManItems.SCOTT_MINIATURE));
				AntManSuitUp.unpack(q, InteractionHand.MAIN_HAND);
				h.assertTrue(AntManItems.suitWorn(q) == AntManState.SUIT_SCOTT, "the suit is on");
			}, q -> {
				for (EquipmentSlot s : SLOTS) {
					q.setItemSlot(s, ItemStack.EMPTY);
				}
			});
		} finally {
			ReleaseGate.forceForTests(null);
		}
	}

	/** A whole suit on Tony Stark: nothing swaps a piece out. Suits going on or coming off part by part are left alone. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void aFullIronManSuit(GameTestHelper h) {
		ServerPlayer p = EraThreeTestKit.suited(h, "mark_6");
		p.moveTo(h.absoluteVec(new Vec3(2.5, 2.0, 2.5)));
		h.assertTrue("iron_man".equals(TransformArmourLock.activeSource(p).id()), "the rule is on");
		h.assertTrue(TransformArmourLock.tick(p) == 0 && IronManArmor.wearingFullSuit(p, "mark_6"), "the suit's own pieces stay");
		nothingGoesOn(h, p, "iron_man", false);
		h.assertTrue(IronManArmor.wearingFullSuit(p, "mark_6"), "still whole");
		p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
		h.assertTrue(TransformArmourLock.activeSource(p) == null, "one part off: not a full suit, no rule");
		h.succeed();
	}

	// ---------------------------------------------------------------- nobody ever loses armour

	/** An old save: already in the suit and armoured, inventory full. Then the power is lost: the piece that fitted goes back on. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void anArmouredSentryWithAFullInventoryLosesNothing(GameTestHelper h) {
		ServerPlayer p = plain(h);
		h.assertTrue(Sentry.grant(p), "granted");
		SentryGameTests.edit(p, s -> s.suitOn = true);
		for (int i = 1; i < 36; i++) {
			p.getInventory().items.set(i, new ItemStack(Items.COBBLESTONE, 64));
		}
		wearDiamond(p); // one free slot for four pieces
		h.assertTrue(TransformArmourLock.tick(p) == 4 && slotsWith(p, DIAMOND) == 0, "all four come off");
		int ground = h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, p.getBoundingBox().inflate(4),
				e -> e.getItem().getDamageValue() == WEAR && e.getItem().getItem() instanceof ArmorItem).size();
		h.assertTrue(carried(p, DIAMOND) == 1 && ground == 3, "one in the inventory, three at the feet: " + carried(p, DIAMOND) + ", " + ground);
		Sentry.revoke(p);
		TransformArmourLock.tick(p);
		h.assertTrue(slotsWith(p, DIAMOND) == 1, "the power is gone: the carried piece is on again");
		h.succeed();
	}

	private static final Set<java.util.UUID> SAVED = java.util.concurrent.ConcurrentHashMap.newKeySet();

	static {
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> !SAVED.contains(entity.getUUID()));
	}

	/** A death something else stops (a squad knockdown, a second life) keeps the marks; a real one clears them. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void aStoppedDeathStillGivesTheArmourBack(GameTestHelper h) {
		ServerPlayer p = plain(h);
		h.assertTrue(Vision.grant(p), "granted");
		wearDiamond(p);
		h.assertTrue(TransformArmourLock.tick(p) == 4, "off");
		SAVED.add(p.getUUID());
		boolean dies = ServerLivingEntityEvents.ALLOW_DEATH.invoker().allowDeath(p, p.damageSources().generic(), 100f);
		SAVED.remove(p.getUUID());
		h.assertFalse(dies, "saved");
		h.assertTrue(TransformArmourLock.awaiting(p, EquipmentSlot.CHEST), "the chestplate still knows its slot");
		Vision.toggleHologram(p);
		TransformArmourLock.tick(p);
		h.assertTrue(slotsWith(p, DIAMOND) == 4, "all back on");
		h.succeed();
	}

	// ---------------------------------------------------------------- every power there is

	/** Every hero has to be decided: locked by a source that exists, or left alone with a reason. A new power fails here until it is. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void everyHeroIsDecided(GameTestHelper h) {
		Set<String> sources = TransformArmourLock.sources().stream().map(TransformArmourLock.Source::id).collect(Collectors.toSet());
		h.assertTrue(sources.size() == TransformArmourLock.sources().size(), "no source is registered twice");
		Set<String> heroes = new java.util.TreeSet<>(HeroTiers.HERO_KEYS);
		heroes.addAll(HeroNames.suitIds());
		for (String hero : heroes) {
			String by = TransformArmourLockSources.LOCKED_BY.get(hero);
			String why = TransformArmourLockSources.NOT_LOCKED.get(hero);
			h.assertTrue((by == null) != (why == null), hero + ": put it in TransformArmourLockSources, in LOCKED_BY (it puts a suit, armour or a"
					+ " new body on the player) or in NOT_LOCKED with the reason; now locked by " + by + ", left alone because " + why);
			h.assertTrue(by == null || sources.contains(by), hero + ": its source " + by + " is registered");
		}
		for (String s : sources) {
			h.assertTrue(s.equals("power_armour") || s.equals("potara") || TransformArmourLockSources.LOCKED_BY.containsValue(s), s + ": some hero uses it");
		}
		JsonObject lang = lang();
		for (String s : sources) {
			h.assertTrue(lang.has("projecthero.armour_lock.power." + s), s + ": has its action-bar name");
		}
		for (String page : new String[] { "sentry", "cyborg", "vision", "asta", "raven", "quirk.dark_shadow", "thor", "speed_force_speedster", "ant_man",
				"iron_man" }) {
			String line = TransformArmourLockSources.guideLine("projecthero.guide." + page);
			h.assertTrue(line != null && lang.has(line), page + ": its Guidebook page has the armour line, " + line);
		}
		h.succeed();
	}

	private static JsonObject lang() {
		JsonObject all = new JsonObject();
		var mod = net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer("projecthero").orElseThrow();
		for (java.nio.file.Path root : mod.getRootPaths()) { // some powers keep their text in a namespace of their own (Doom, Asta)
			java.nio.file.Path assets = root.resolve("assets");
			if (!java.nio.file.Files.isDirectory(assets)) {
				continue;
			}
			try (var spaces = java.nio.file.Files.list(assets)) {
				for (java.nio.file.Path space : spaces.toList()) {
					java.nio.file.Path file = space.resolve("lang/en_us.json");
					if (java.nio.file.Files.exists(file)) {
						JsonParser.parseString(java.nio.file.Files.readString(file)).getAsJsonObject().asMap().forEach(all::add);
					}
				}
			} catch (java.io.IOException e) {
				throw new java.io.UncheckedIOException(e);
			}
		}
		return all;
	}
}
