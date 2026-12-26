package com.projecthero.mod.gametest;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

import com.mojang.brigadier.StringReader;
import com.projecthero.mod.allmight.AllMight;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.beastboy.BeastBoy;
import com.projecthero.mod.beastboy.BeastBoyConfig;
import com.projecthero.mod.beastboy.BeastForm;
import com.projecthero.mod.beastboy.data.BeastBoyState;
import com.projecthero.mod.blackpanther.BlackPanther;
import com.projecthero.mod.blackpanther.BlackPantherConfig;
import com.projecthero.mod.bluebeetle.BlueBeetle;
import com.projecthero.mod.bluebeetle.BlueBeetleConfig;
import com.projecthero.mod.cosmetic.ArmourLook;
import com.projecthero.mod.cosmetic.CosmeticsMod;
import com.projecthero.mod.cosmetic.HeroTitles;
import com.projecthero.mod.flash.FlashSuit;
import com.projecthero.mod.ghostrider.GhostRider;
import com.projecthero.mod.ghostrider.GhostRiderConfig;
import com.projecthero.mod.hero.HeroConfig;
import com.projecthero.mod.hero.HeroNames;
import com.projecthero.mod.hulk.Hulk;
import com.projecthero.mod.hulk.HulkConfig;
import com.projecthero.mod.ironman.ability.era1.EraOneMk5Cloak;
import com.projecthero.mod.ironman.ability.era1.EraThreeWraith;
import com.projecthero.mod.ironman.scan.IronManScan;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.squad.HeroIdentity;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import com.projecthero.mod.kryptonian.SupermanSuit;
import com.projecthero.mod.miraculous.Kwami;
import com.projecthero.mod.miraculous.Miraculous;
import com.projecthero.mod.network.SquadInfoPayload;
import com.projecthero.mod.nova.Nova;
import com.projecthero.mod.nova.NovaConfig;
import com.projecthero.mod.space.mars.fighters.GladiatorGear;
import com.projecthero.mod.spider.item.SpiderItems;
import com.projecthero.mod.spin.GyroSuitItem;
import com.projecthero.mod.squad.Squad;
import com.projecthero.mod.squad.SquadManager;
import com.projecthero.mod.squad.Squads;
import com.projecthero.mod.supersoldier.item.SuperSoldierItems;
import com.projecthero.mod.symbiote.item.SymbioteHostItems;
import com.projecthero.mod.thorarmor.ThorArmorItems;
import com.projecthero.mod.wolverine.item.WolverineItems;

import io.netty.buffer.Unpooled;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

/** v0.18.11 (user): wearing any super suit changes your name to that hero ({@link HeroNames}). */
public class HeroNamesGameTests implements FabricGameTest {
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	/** Every server message while a test listens (null: nobody is); tests run on one thread, so a test opens and closes it in one go. */
	private static List<Component> heard;
	private static boolean listening;

	private static ServerPlayer mock(GameTestHelper h) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		p.getInventory().clearContent();
		return p;
	}

	private static void wear(ServerPlayer p, Item... pieces) {
		for (EquipmentSlot s : SLOTS) {
			p.setItemSlot(s, ItemStack.EMPTY);
		}
		for (Item piece : pieces) {
			p.setItemSlot(((ArmorItem) piece).getEquipmentSlot(), new ItemStack(piece));
		}
	}

	private static String own(ServerPlayer p) {
		return p.getGameProfile().getName();
	}

	/** Is {@code key}'s text (or the key itself, if the lang file is not loaded) what this says? */
	private static boolean says(Component c, String key) {
		return c != null && c.getString().equals(Component.translatable(key).getString());
	}

	private static String hero(String id) {
		return "projecthero.hero_name." + id;
	}

	private static void named(GameTestHelper h, ServerPlayer p, String key) {
		h.assertTrue(says(HeroNames.heroName(p), key), key + " expected, got " + HeroNames.heroName(p));
		h.assertTrue(says(p.getDisplayName(), key), "the name tag, chat and messages: " + p.getDisplayName().getString());
		h.assertTrue(says(p.getTabListDisplayName(), key), "the tab list: " + p.getTabListDisplayName());
	}

	private static void ownName(GameTestHelper h, ServerPlayer p, String why) {
		h.assertTrue(HeroNames.heroName(p) == null, why + ": no hero, got " + HeroNames.heroName(p));
		h.assertTrue(p.getDisplayName().getString().equals(own(p)), why + ": your own name, got " + p.getDisplayName().getString());
		h.assertTrue(p.getTabListDisplayName() == null, why + ": the plain tab list entry");
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aWholeSetGivesTheNameAndOnePieceShortDoesNot(GameTestHelper h) {
		ServerPlayer p = mock(h);
		Map<String, Item[]> sets = new LinkedHashMap<>();
		sets.put("flash", new Item[] { FlashSuit.HELMET, FlashSuit.CHESTPLATE, FlashSuit.LEGGINGS, FlashSuit.BOOTS });
		sets.put("spider_man", new Item[] { SpiderItems.SUIT_HELMET, SpiderItems.SUIT_CHESTPLATE, SpiderItems.SUIT_LEGGINGS, SpiderItems.SUIT_BOOTS });
		sets.put("thor", new Item[] { ThorArmorItems.CHESTPLATE, ThorArmorItems.LEGGINGS, ThorArmorItems.BOOTS });
		sets.put("superman", new Item[] { SupermanSuit.CHESTPLATE, SupermanSuit.LEGGINGS });
		sets.put("captain_america", new Item[] { SuperSoldierItems.HELMET, SuperSoldierItems.CHESTPLATE, SuperSoldierItems.LEGGINGS, SuperSoldierItems.BOOTS });
		sets.put("wolverine", new Item[] { WolverineItems.SUIT_HELMET, WolverineItems.SUIT_CHESTPLATE, WolverineItems.SUIT_LEGGINGS, WolverineItems.SUIT_BOOTS });
		sets.put("agent_venom", new Item[] { SymbioteHostItems.AGENT_VENOM_HELMET, SymbioteHostItems.AGENT_VENOM_CHESTPLATE,
				SymbioteHostItems.AGENT_VENOM_LEGGINGS, SymbioteHostItems.AGENT_VENOM_BOOTS });
		sets.put("venom", new Item[] { SymbioteHostItems.HELMET, SymbioteHostItems.CHESTPLATE, SymbioteHostItems.LEGGINGS, SymbioteHostItems.BOOTS });
		sets.put("gyro", new Item[] { GyroSuitItem.HAT, GyroSuitItem.COAT, GyroSuitItem.TROUSERS, GyroSuitItem.BOOTS });
		ownName(h, p, "nothing worn");
		sets.forEach((id, pieces) -> {
			wear(p, pieces);
			named(h, p, hero(id));
			for (Item piece : pieces) { // any one piece missing
				EquipmentSlot slot = ((ArmorItem) piece).getEquipmentSlot();
				ItemStack was = p.getItemBySlot(slot);
				p.setItemSlot(slot, ItemStack.EMPTY);
				ownName(h, p, id + " without its " + slot.getName());
				p.setItemSlot(slot, was);
			}
			named(h, p, hero(id));
			wear(p);
			ownName(h, p, id + " taken off");
		});
		EraThreeTestKit.leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void everyMarkIsIronManButAMixIsNobody(GameTestHelper h) {
		ServerPlayer p = EraThreeTestKit.tony(h);
		ownName(h, p, "having the power is not enough");
		for (String mark : new String[] { "mark_2", "mark_6", "mark_8", EraThree.SENTINEL }) {
			EraThreeTestKit.wear(p, mark);
			named(h, p, hero("iron_man"));
		}
		ItemStack boots = p.getItemBySlot(EquipmentSlot.FEET);
		EraThreeTestKit.wear(p, "mark_6");
		p.setItemSlot(EquipmentSlot.FEET, boots);
		ownName(h, p, "two different Marks");
		EraThreeTestKit.leave(h, p);
		h.succeed();
	}

	/** (user) "your name stays as iron man when it should go back to normal" */
	@GameTest(template = EMPTY_STRUCTURE, batch = "hero_names_cloak") // alone: other tests clear every suit state mid-way
	public void aCloakedSuitGivesTheAccountNameBack(GameTestHelper h) {
		for (String mark : new String[] { "mark_v", EraThree.WRAITH }) {
			ServerPlayer p = EraThreeTestKit.suited(h, mark);
			named(h, p, hero("iron_man"));
			h.assertTrue(EraOneMk5Cloak.choose(p, EraOneMk5Cloak.CLOAK), mark + " cloaks");
			ownName(h, p, mark + " cloaked");
			h.assertTrue(HeroIdentity.shown(p).isEmpty() && !HeroIdentity.describe(p).isEmpty(), mark + ": scanners and squads are told nothing");
			ServerPlayer rival = EraThreeTestKit.suited(h, "mark_6");
			IronManScan.Result cloaked = IronManScan.assess(rival, IronManSuits.byId("mark_6"), p);
			h.assertTrue(cloaked.identity().isEmpty(), mark + ": no power line on an Iron Man's scan");
			named(h, rival, hero("iron_man")); // everybody else's suit is still one
			// somebody who joins now is told the account name
			var row = ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(p)).entries().get(0);
			h.assertTrue(row.displayName() == null, mark + ": a newcomer's tab list");
			HeroNames.tick(p);
			h.assertTrue(p.getAttached(HeroNames.SHOWN) == null, mark + ": and nothing on the clients");
			EraOneMk5Cloak.choose(p, EraOneMk5Cloak.DECLOAK);
			named(h, p, hero("iron_man"));
			h.assertTrue(IronManScan.assess(rival, IronManSuits.byId("mark_6"), p).yourHits() >= cloaked.yourHits(), mark + ": and the scan sees the plates again");
			EraThreeTestKit.leave(h, rival);
			EraThreeTestKit.leave(h, p);
		}
		ServerPlayer p = EraThreeTestKit.suited(h, EraThree.WRAITH);
		h.assertTrue(EraOneMk5Cloak.choose(p, EraOneMk5Cloak.CLOAK), "on");
		EraOneMk5Cloak.damagedForTests(p, 20f);
		named(h, p, hero("iron_man")); // 20 damage broke it
		EraThreeTestKit.leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "hero_names_cloak2")
	public void fullCloakTooUntilAnAttackShowsHim(GameTestHelper h) {
		ServerPlayer p = EraThreeTestKit.suited(h, EraThree.WRAITH);
		var m = EraThreeTestKit.mob(h, p.position().add(0, 0, 4));
		EraThreeTestKit.tap(p, com.projecthero.mod.hero.AbilitySlot.SLOT_3, true);
		h.assertTrue(EraThreeWraith.cloakHidden(p), "gone");
		ownName(h, p, "Full Cloak");
		m.hurt(p.damageSources().playerAttack(p), 5f);
		h.assertFalse(EraThreeWraith.cloakHidden(p), "the hit shows him");
		named(h, p, hero("iron_man"));
		EraThreeTestKit.leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "hero_names_cloak3")
	public void killedCloakedHeLiesThereUnderHisOwnName(GameTestHelper h) {
		ServerPlayer p = EraThreeTestKit.suited(h, EraThree.WRAITH);
		HeroNames.tick(p);
		h.assertTrue(EraOneMk5Cloak.choose(p, EraOneMk5Cloak.CLOAK), "on");
		HeroNames.tick(p);
		p.setHealth(0f);
		p.die(p.damageSources().genericKill());
		EraOneMk5Cloak.tickForTests(p);
		HeroNames.tick(p);
		ownName(h, p, "dead in a cloaked suit");
		EraThreeTestKit.leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
	public void aLentIronManSuitMakesTheFriendIronMan(GameTestHelper h) {
		IronManLendGameTests.Pair t = IronManLendGameTests.pair(h, EraThree.SENTINEL);
		h.assertTrue(com.projecthero.mod.ironman.entity.SentryLend.use(t.owner(), t.friend()), "sent");
		ownName(h, t.friend(), "still on its way");
		IronManLendGameTests.untilWorn(h, t, () -> {
			named(h, t.friend(), hero("iron_man"));
			h.assertTrue(com.projecthero.mod.ironman.entity.SentryLend.use(t.owner(), t.friend()), "called back");
			ownName(h, t.friend(), "out of it");
			t.end();
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aTransformationCountsWhileItIsOut(GameTestHelper h) {
		ServerPlayer p = mock(h);
		var s = Hulk.state(p).copy();
		s.hasPower = true;
		Hulk.save(p, s);
		ownName(h, p, "Bruce Banner is not the Hulk");
		wear(p, FlashSuit.HELMET, FlashSuit.CHESTPLATE, FlashSuit.LEGGINGS, FlashSuit.BOOTS);
		s = s.copy();
		s.hulk = true;
		Hulk.save(p, s);
		named(h, p, hero("hulk")); // over whatever he wears
		Hulk.revert(p, false);
		h.assertFalse(Hulk.isHulk(p), "turning back");
		named(h, p, hero("hulk")); // big and green for another second and a half
		s = Hulk.state(p).copy();
		s.formChangedAt = p.level().getGameTime() - HulkConfig.GROWTH_TICKS + 1;
		Hulk.save(p, s);
		named(h, p, hero("hulk")); // to the last tick of it
		s = s.copy();
		s.formChangedAt--;
		Hulk.save(p, s);
		named(h, p, hero("flash"));
		wear(p);
		ownName(h, p, "back");
		EraThreeTestKit.leave(h, p);
		h.succeed();
	}

	/** Out: the name. Turned back just now: still the name. The change back over, or never made: your own. */
	private static void leaves(GameTestHelper h, ServerPlayer p, String key, int ticks, BiConsumer<Boolean, Long> set) {
		long now = p.level().getGameTime();
		set.accept(false, 0L);
		ownName(h, p, key + " never out");
		set.accept(true, now);
		named(h, p, key);
		set.accept(false, now);
		named(h, p, key);
		set.accept(false, now - ticks + 1);
		named(h, p, key);
		set.accept(false, now - ticks);
		ownName(h, p, key + " gone");
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aFormKeepsItsNameUntilItsLookIsGone(GameTestHelper h) {
		ServerPlayer p = mock(h);
		leaves(h, p, hero("ghost_rider"), GhostRiderConfig.REVERT_TICKS, (on, at) -> {
			var s = GhostRider.state(p).copy();
			s.hasPower = true;
			s.transformed = on;
			s.formChangeAt = at;
			p.setAttached(ModAttachments.GHOST_RIDER_STATE, s);
		});
		p.removeAttached(ModAttachments.GHOST_RIDER_STATE);
		leaves(h, p, hero("black_panther"), BlackPantherConfig.SUIT_DOWN_TICKS, (on, at) -> {
			var s = BlackPanther.state(p).copy();
			s.hasPower = true;
			s.suited = on;
			s.suitChangeAt = at;
			p.setAttached(ModAttachments.BLACK_PANTHER_STATE, s);
		});
		p.removeAttached(ModAttachments.BLACK_PANTHER_STATE);
		leaves(h, p, hero("blue_beetle"), BlueBeetleConfig.SUIT_DOWN_TICKS, (on, at) -> {
			var s = BlueBeetle.state(p).copy();
			s.hasPower = true;
			s.suited = on;
			s.suitChangeAt = at;
			p.setAttached(ModAttachments.BLUE_BEETLE_STATE, s);
		});
		p.removeAttached(ModAttachments.BLUE_BEETLE_STATE);
		leaves(h, p, hero("nova"), NovaConfig.SUIT_DOWN_TICKS, (on, at) -> {
			var s = Nova.state(p).copy();
			s.hasPower = true;
			s.suited = on;
			s.suitChangeAt = at;
			p.setAttached(ModAttachments.NOVA_STATE, s);
		});
		p.removeAttached(ModAttachments.NOVA_STATE);
		leaves(h, p, hero("beast_boy"), BeastBoyConfig.MORPH_TICKS, (on, at) -> {
			var s = BeastBoy.state(p).copy();
			s.hasPower = true;
			s.form = (on ? BeastForm.GORILLA : BeastForm.HUMAN).ordinal();
			s.morph = at == 0L ? BeastBoyState.Morph.NONE : new BeastBoyState.Morph((on ? BeastForm.HUMAN : BeastForm.GORILLA).ordinal(), at);
			p.setAttached(ModAttachments.BEAST_BOY_STATE, s);
		});
		p.removeAttached(ModAttachments.BEAST_BOY_STATE);
		EraThreeTestKit.leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void allMightKeepsHisNameWhileHeShrinks(GameTestHelper h) {
		ServerPlayer p = mock(h);
		var s = AllMight.state(p).copy();
		s.hasPower = true;
		p.setAttached(ModAttachments.ALL_MIGHT_STATE, s);
		ownName(h, p, "the Base Form");
		var size = p.getAttribute(Attributes.SCALE);
		size.addOrUpdateTransientModifier(new AttributeModifier(AllMight.SCALE_ID, 0.2, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
		named(h, p, hero("all_might"));
		size.removeModifier(AllMight.SCALE_ID);
		ownName(h, p, "back to his own size");
		EraThreeTestKit.leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void chatTabTeamTitleAndEveryClientAgree(GameTestHelper h) {
		ServerPlayer p = mock(h);
		h.assertTrue(HeroNames.SHOWN.isSynced() && !HeroNames.SHOWN.isPersistent() && !HeroNames.SHOWN.copyOnDeath(), "synced, never saved");
		wear(p, FlashSuit.HELMET, FlashSuit.CHESTPLATE, FlashSuit.LEGGINGS, FlashSuit.BOOTS);
		h.assertTrue(p.getAttached(HeroNames.SHOWN) == null, "not sent before the tick");
		HeroNames.tick(p);
		HeroNames.Shown sent = p.getAttached(HeroNames.SHOWN);
		h.assertTrue(sent != null && says(sent.name(), hero("flash")), "sent to every client");
		HeroNames.tick(p);
		h.assertTrue(p.getAttached(HeroNames.SHOWN) == sent, "and not again while nothing changes");

		Component chat = ChatType.bind(ChatType.CHAT, p).name();
		h.assertTrue(says(chat, hero("flash")), "the name in front of a chat line: " + chat.getString());
		h.assertTrue(chat.getStyle().getClickEvent() != null && chat.getStyle().getClickEvent().getValue().contains(own(p)), "a click still whispers to the account");
		h.assertTrue(chat.getStyle().getHoverEvent() != null && own(p).equals(chat.getStyle().getInsertion()), "hover and shift-click still work");

		Scoreboard board = h.getLevel().getScoreboard();
		PlayerTeam red = board.addPlayerTeam("hero_names_test");
		red.setColor(ChatFormatting.RED);
		red.setPlayerPrefix(Component.literal("[R] "));
		PlayerTeam before = board.getPlayersTeam(p.getScoreboardName());
		board.addPlayerToTeam(p.getScoreboardName(), red);
		String flash = Component.translatable(hero("flash")).getString();
		h.assertTrue(p.getDisplayName().getString().equals("[R] " + flash) && p.getTabListDisplayName().getString().equals("[R] " + flash), "team prefix kept");
		h.assertTrue(p.getDisplayName().getStyle().getColor().getValue() == ChatFormatting.RED.getColor(), "team colour kept");
		board.removePlayerTeam(red);
		if (before != null) {
			board.addPlayerToTeam(p.getScoreboardName(), before);
		}

		p.setAttached(GladiatorGear.TITLE, false);
		h.assertTrue(HeroTitles.select(p, HeroTitles.ARES_CHAMPION.id()), "a title");
		String titled = p.getDisplayName().getString();
		h.assertTrue(titled.endsWith(flash) && titled.length() > flash.length() && p.getTabListDisplayName().getString().equals(titled), "the title stays in front: " + titled);
		HeroTitles.select(p, "");

		wear(p);
		HeroNames.tick(p);
		h.assertTrue(p.getAttached(HeroNames.SHOWN) == null, "taken off: gone from every client too");
		EraThreeTestKit.leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theDeathMessageNamesTheHero(GameTestHelper h) {
		if (!listening) {
			listening = true;
			ServerMessageEvents.GAME_MESSAGE.register((server, message, overlay) -> {
				if (heard != null) {
					heard.add(message);
				}
			});
		}
		ServerPlayer p = mock(h);
		wear(p, FlashSuit.HELMET, FlashSuit.CHESTPLATE, FlashSuit.LEGGINGS, FlashSuit.BOOTS);
		HeroNames.tick(p);
		heard = new ArrayList<>();
		p.hurt(h.getLevel().damageSources().genericKill(), Float.MAX_VALUE);
		List<Component> said = heard;
		heard = null;
		h.assertTrue(p.isDeadOrDying(), "dead");
		String flash = Component.translatable(hero("flash")).getString();
		h.assertTrue(said.stream().anyMatch(m -> m.getString().contains(flash)), "the death message: " + said);
		h.assertFalse(said.stream().anyMatch(m -> m.getString().contains(own(p))), "and not the account: " + said);
		wear(p); // whatever the death does to the suit
		HeroNames.tick(p);
		h.assertTrue(says(HeroNames.heroName(p), hero("flash")), "still The Flash while he lies there");
		EraThreeTestKit.leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theServerSwitchTurnsThemAllOff(GameTestHelper h) {
		h.assertTrue(HeroConfig.get().heroNames, "on by default");
		ServerPlayer p = mock(h);
		wear(p, FlashSuit.HELMET, FlashSuit.CHESTPLATE, FlashSuit.LEGGINGS, FlashSuit.BOOTS);
		ServerPlayer cat = mock(h);
		Miraculous.grant(cat, Kwami.PLAGG);
		Miraculous.edit(cat, n -> { n.hungry = false; n.transformed = true; });
		HeroNames.tick(p);
		boolean was = HeroConfig.get().heroNames;
		HeroConfig.get().heroNames = false;
		try {
			ownName(h, p, "switched off");
			ownName(h, cat, "Miraculous too");
			HeroNames.tick(p);
			h.assertTrue(p.getAttached(HeroNames.SHOWN) == null, "and the clients are told");
		} finally {
			HeroConfig.get().heroNames = was;
		}
		named(h, p, hero("flash"));
		h.assertTrue(says(HeroNames.heroName(cat), "projecthero.hero_tier.cat_noir"), "Cat Noir again");
		EraThreeTestKit.leave(h, p);
		EraThreeTestKit.leave(h, cat);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void commandsAndSquadsStillUseTheAccount(GameTestHelper h) throws Exception {
		ServerPlayer p = mock(h);
		String account = own(p);
		wear(p, FlashSuit.HELMET, FlashSuit.CHESTPLATE, FlashSuit.LEGGINGS, FlashSuit.BOOTS);
		String flash = Component.translatable(hero("flash")).getString();
		h.assertTrue(p.getName().getString().equals(account) && p.getScoreboardName().equals(account) && own(p).equals(account), "the account name is untouched");
		h.assertTrue(p.server.getPlayerList().getPlayerByName(account) != null && p.server.getPlayerList().getPlayerByName(flash) == null, "looked up by account only");
		ServerPlayer found = EntityArgument.player().parse(new StringReader(account)).findSinglePlayer(p.createCommandSourceStack().withPermission(4));
		h.assertTrue(own(found).equals(account), "a command finds the account");

		SquadManager m = SquadManager.get(p.server);
		Squad squad = m.create("hn" + p.getUUID().toString().substring(0, 8), p.getUUID());
		SquadInfoPayload.Member row = Squads.snapshot(p, squad).members().get(0);
		h.assertTrue(row.name().equals(account) && row.shownName().getString().equals(flash), "the squad screen shows the hero and keeps the account");
		RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess());
		SquadInfoPayload.CODEC.encode(buf, Squads.snapshot(p, squad));
		h.assertTrue(SquadInfoPayload.CODEC.decode(buf).members().get(0).shownName().getString().equals(flash) && !buf.isReadable(), "over the network");
		wear(p);
		h.assertTrue(Squads.snapshot(p, squad).members().get(0).shownName().getString().equals(account), "out of the suit: the account name");
		m.disband(squad);
		EraThreeTestKit.leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void armourLookIsNotASuitAndEveryNameIsWritten(GameTestHelper h) {
		ServerPlayer p = mock(h);
		wear(p, FlashSuit.HELMET, FlashSuit.CHESTPLATE, FlashSuit.LEGGINGS, FlashSuit.BOOTS);
		p.setAttached(CosmeticsMod.ARMOUR_LOOK, ArmourLook.DEFAULT.withMaster(0));
		named(h, p, hero("flash")); // worn is worn, however it is drawn
		wear(p);
		ownName(h, p, "a look alone");

		h.assertTrue(new HashSet<>(HeroNames.suitIds()).size() == HeroNames.suitIds().size(), "no suit listed twice");
		Language lang = Language.getInstance();
		List<String> missing = new ArrayList<>();
		List<String> grouped = List.of("titan", "ranger", "quirk", "saiyan"); // their names are other keys
		for (String id : HeroNames.suitIds()) {
			if (!grouped.contains(id) && !lang.has(hero(id))) {
				missing.add(id);
			}
		}
		for (String key : new String[] { hero("mr_knight"), hero("goku"), hero("vegeta"), "projecthero.titan_shifter.type.generic_titan" }) {
			if (!lang.has(key)) {
				missing.add(key);
			}
		}
		for (var e : com.projecthero.mod.dinocharge.Energem.values()) {
			if (!lang.has("projecthero.hero_tier." + e.heroKey)) {
				missing.add(e.heroKey);
			}
		}
		for (var s : com.projecthero.mod.quirk.item.QuirkSuits.Suit.values()) {
			if (!lang.has("projecthero.quirk." + s.quirk.id + ".hero")) {
				missing.add(s.id);
			}
		}
		h.assertTrue(missing.isEmpty(), "names with no text: " + missing);
		EraThreeTestKit.leave(h, p);
		h.succeed();
	}
}
