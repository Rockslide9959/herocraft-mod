package com.projecthero.mod.gametest;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.adamwarlock.AdamWarlock;
import com.projecthero.mod.arthur.Arthur;
import com.projecthero.mod.arthur.ArthurItems;
import com.projecthero.mod.dinocharge.Energem;
import com.projecthero.mod.dinocharge.Rangers;
import com.projecthero.mod.dinocharge.temple.DinoTempleStructure;
import com.projecthero.mod.gambit.Gambit;
import com.projecthero.mod.hero.ReleaseGate;
import com.projecthero.mod.hero.guide.HeroPackGuide;
import com.projecthero.mod.mutant.Mutants;
import com.projecthero.mod.rogue.Rogue;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

/**
 * v0.18.7 (user: "Unhide them for everyone" -- testers install the Drive jar with no preview file): Rogue, Gambit, Adam Warlock,
 * Arthur Pendragon and the five Dino Charge Rangers, held back by {@link ReleaseGate} in v0.18.2-v0.18.6, are reachable in every
 * install. Each check forces the gate OFF (a public install: no {@code config/projecthero-preview.txt}, not the dev environment)
 * within one synchronous block and asserts the five can still be granted, rolled by the X-Gene, crafted, found in the world, the
 * Guidebook, the creative tab and JEI.
 */
public class ReleaseGateGameTests implements FabricGameTest {
	private static final List<String> SHIPPED = List.of("rogue", "gambit", "adam_warlock", "arthur", "red_ranger", "black_ranger",
			"blue_ranger", "green_ranger", "pink_ranger");

	private static ServerPlayer player(GameTestHelper helper) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		return p;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void shippedPowersAreGrantableWithoutThePreviewFile(GameTestHelper helper) {
		// v0.18.8: only Asta and Luffy are held back (astaAndLuffyAreHeldBack); the v0.18.7 five stay public
		helper.assertTrue(ReleaseGate.HELD_HERO_KEYS.equals(java.util.Set.of("asta", "luffy")), "only Asta and Luffy are held back: " + ReleaseGate.HELD_HERO_KEYS);
		for (String k : List.of("projecthero.guide.rogue", "projecthero.guide.gambit", "projecthero.guide.adam_warlock", "projecthero.guide.arthur",
				"projecthero.guide.dino_charge")) {
			helper.assertFalse(ReleaseGate.HELD_GUIDE_KEYS.contains(k), k + " is not held back: " + ReleaseGate.HELD_GUIDE_KEYS);
		}
		ReleaseGate.forceForTests(false);
		try {
			for (String key : SHIPPED) {
				helper.assertFalse(ReleaseGate.hidesHero(key), key + " is not hidden with the gate off");
			}
			ServerPlayer r = player(helper);
			helper.assertTrue(Rogue.grant(r), "Rogue.grant works with the gate off");
			Rogue.revoke(r);
			ServerPlayer g = player(helper);
			helper.assertTrue(Gambit.grant(g), "Gambit.grant works with the gate off");
			Gambit.revoke(g);
			ServerPlayer a = player(helper);
			helper.assertTrue(AdamWarlock.grant(a), "AdamWarlock.grant works with the gate off");
			AdamWarlock.revoke(a);
			ServerPlayer k = player(helper);
			helper.assertTrue(Arthur.grant(k), "Arthur.grant works with the gate off");
			Arthur.revoke(k);
			ServerPlayer d = player(helper);
			helper.assertTrue(Rangers.grant(d, Energem.values()[0]), "an Energem grants its Ranger with the gate off");
			Rangers.revoke(d);
			List<String> pool = Mutants.candidates(player(helper)).stream().map(Mutants.Mutant::key).toList();
			helper.assertTrue(pool.contains("rogue") && pool.contains("gambit"), "the X-Gene pool has Rogue and Gambit: " + pool);
			helper.assertTrue(DinoTempleStructure.generates(), "Dino Charge Temples generate with the gate off");
			helper.assertTrue(ArthurItems.stoneGenerates(), "the Sword in the Stone generates with the gate off");
		} finally {
			ReleaseGate.forceForTests(null);
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void shippedRecipesHaveNoPreviewCondition(GameTestHelper helper) {
		for (String path : List.of("rogue_suit_boots", "rogue_suit_chestplate", "rogue_suit_helmet", "rogue_suit_leggings",
				"gambit_suit_boots", "gambit_suit_chestplate", "gambit_suit_helmet", "gambit_suit_leggings", "sovereign_birthing_pod")) {
			helper.assertTrue(helper.getLevel().getRecipeManager().byKey(ProjectHeroMod.id(path)).isPresent(), path + " loads");
			String file = "/data/projecthero/recipe/" + path + ".json";
			try (java.io.InputStream in = ReleaseGateGameTests.class.getResourceAsStream(file)) {
				helper.assertTrue(in != null, file + " is in the jar");
				String json = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
				helper.assertFalse(json.contains("projecthero:preview_enabled"), file + " loads in every install (no preview_enabled)");
			} catch (java.io.IOException e) {
				helper.fail(file + ": " + e);
			}
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void shippedChaptersStayInTheGuidebook(GameTestHelper helper) {
		int[] chapters = { HeroPackGuide.rogueChapterIndex(), HeroPackGuide.gambitChapterIndex(), HeroPackGuide.adamWarlockChapterIndex(),
				HeroPackGuide.arthurChapterIndex(), HeroPackGuide.dinoChargeChapterIndex() };
		ReleaseGate.forceForTests(false);
		try {
			for (int ch : chapters) {
				String title = HeroPackGuide.chapters().get(ch).title().getString();
				helper.assertFalse(HeroPackGuide.hidden(ch), title + " shows with the gate off");
				boolean linked = false;
				for (HeroPackGuide.Category c : HeroPackGuide.Category.values()) {
					for (HeroPackGuide.IndexEntry e : HeroPackGuide.categoryEntries(c)) {
						linked |= !e.isHeading() && e.chapterIndex() == ch;
					}
				}
				helper.assertTrue(linked, title + " is linked from a category page");
				helper.assertTrue(HeroPackGuide.search(title).stream().anyMatch(h -> h.chapter() == ch), "searching \"" + title + "\" finds it");
			}
		} finally {
			ReleaseGate.forceForTests(null);
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void shippedItemsStayInJeiAndTheCreativeTabs(GameTestHelper helper) {
		// v0.18.8: Asta's and Luffy's items are gated again (astaAndLuffyAreHeldBack); the rest are the v0.18.7 five's
		List<ItemStack> held = new ArrayList<>();
		com.projecthero.mod.asta.AstaItems.addToCreativeTab((stack, visibility) -> held.add(stack));
		com.projecthero.mod.luffy.LuffyItems.addToCreativeTab((stack, visibility) -> held.add(stack));
		List<ItemStack> items = ReleaseGate.gatedItems().stream().filter(s -> held.stream().noneMatch(h -> h.is(s.getItem()))).toList();
		helper.assertTrue(items.stream().anyMatch(s -> s.is(ArthurItems.EXCALIBUR)), "Excalibur is one of the five's items");
		helper.assertTrue(items.stream().anyMatch(s -> s.is(com.projecthero.mod.dinocharge.DinoChargeItems.RED_ENERGEM)), "so are the Energems");
		ServerLevel level = helper.getLevel();
		CreativeModeTab.ItemDisplayParameters params = new CreativeModeTab.ItemDisplayParameters(level.enabledFeatures(), true,
				level.registryAccess());
		ReleaseGate.forceForTests(false);
		try {
			helper.assertTrue(ReleaseGate.hiddenItems().stream().allMatch(s -> held.stream().anyMatch(h -> h.is(s.getItem()))),
					"with the gate off, JEI hides only Asta's and Luffy's items");
			List<ItemStack> shown = tabContents(params);
			for (ItemStack it : items) {
				helper.assertTrue(shown.stream().anyMatch(s -> s.is(it.getItem())), it.getItem() + " is in a creative tab with the gate off");
			}
		} finally {
			ReleaseGate.forceForTests(null);
			tabContents(params);
		}
		helper.succeed();
	}

	/**
	 * v0.18.7 release (user: ship everything "except Doctor Doom and his Doomsday Clock event and all the Viltrumite content"):
	 * with the gate off (a public install) neither event can start, Viltrum can't be unlocked or seen, their items leave the
	 * creative tabs and JEI, the Star Chart recipe carries the preview condition and their Guidebook chapters are hidden; with the
	 * gate on (testers) all of it is back.
	 */
	@GameTest(template = EMPTY_STRUCTURE)
	public void doomAndViltrumitesAreHeldBack(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		int[] chapters = { HeroPackGuide.doctorDoomChapterIndex(), HeroPackGuide.viltrumInvasionChapterIndex() };
		String[] titles = { HeroPackGuide.chapters().get(chapters[0]).title().getString(), HeroPackGuide.chapters().get(chapters[1]).title().getString() };
		CreativeModeTab.ItemDisplayParameters params = new CreativeModeTab.ItemDisplayParameters(level.enabledFeatures(), true,
				level.registryAccess());
		List<ItemStack> eventItems = ReleaseGate.featureItems();
		helper.assertTrue(eventItems.size() >= 10, "Doom + Viltrumite items listed: " + eventItems.size());
		ReleaseGate.forceForTests(false);
		try {
			helper.assertTrue(ReleaseGate.hidesFeature(ReleaseGate.DOCTOR_DOOM) && ReleaseGate.hidesFeature(ReleaseGate.VILTRUMITES),
					"both features hide with the gate off");
			helper.assertTrue(com.projecthero.mod.doctordoom.DoctorDoom.start(level.getServer().overworld(), null) == null,
					"the Doomsday Clock can't start");
			helper.assertFalse(com.projecthero.mod.viltrumite.ViltrumInvasion.start(level), "the Viltrumite invasion can't start");
			ServerPlayer p = player(helper);
			helper.assertTrue(com.projecthero.mod.space.viltrum.ViltrumUnlock.unlock(p) == 0, "Viltrum can't be unlocked");
			helper.assertFalse(com.projecthero.mod.space.viltrum.ViltrumUnlock.isUnlocked(p), "Viltrum stays locked");
			helper.assertFalse(com.projecthero.mod.space.SpaceBodies.present().contains(com.projecthero.mod.space.SpaceBodies.VILTRUM),
					"Viltrum leaves the space sky");
			helper.assertTrue(ReleaseGate.hiddenFeatureItems().size() == eventItems.size(), "JEI hides every Doom/Viltrumite item");
			List<ItemStack> shown = tabContents(params);
			for (ItemStack it : eventItems) {
				helper.assertFalse(shown.stream().anyMatch(s -> s.is(it.getItem())), it.getItem() + " is out of the creative tabs");
			}
			for (int i = 0; i < chapters.length; i++) {
				int ch = chapters[i];
				helper.assertTrue(HeroPackGuide.hidden(ch), titles[i] + " is hidden");
				for (HeroPackGuide.Category c : HeroPackGuide.Category.values()) {
					for (HeroPackGuide.IndexEntry e : HeroPackGuide.categoryEntries(c)) {
						helper.assertFalse(!e.isHeading() && e.chapterIndex() == ch, titles[i] + " is not linked from " + c);
					}
				}
				helper.assertFalse(HeroPackGuide.search(titles[i]).stream().anyMatch(h -> h.chapter() == ch), "search doesn't find " + titles[i]);
			}
			helper.assertFalse(level.getServer().getCommands().getDispatcher().getRoot().getChild("phviltrum") != null
					&& level.getServer().getCommands().getDispatcher().getRoot().getChild("phviltrum").canUse(level.getServer().createCommandSourceStack()),
					"/phviltrum is unavailable");
		} finally {
			ReleaseGate.forceForTests(null);
		}
		ReleaseGate.forceForTests(true);
		try {
			helper.assertFalse(ReleaseGate.hidesFeature(ReleaseGate.DOCTOR_DOOM) || ReleaseGate.hidesFeature(ReleaseGate.VILTRUMITES),
					"testers (preview file) keep both");
			helper.assertTrue(ReleaseGate.hiddenFeatureItems().isEmpty(), "JEI hides nothing for testers");
			helper.assertTrue(com.projecthero.mod.space.SpaceBodies.present().contains(com.projecthero.mod.space.SpaceBodies.VILTRUM), "testers see Viltrum");
			for (int ch : chapters) {
				helper.assertFalse(HeroPackGuide.hidden(ch), "chapter " + ch + " shows for testers");
			}
		} finally {
			ReleaseGate.forceForTests(null);
			tabContents(params);
		}
		try (java.io.InputStream in = ReleaseGateGameTests.class.getResourceAsStream("/data/projecthero/recipe/viltrum_star_chart.json")) {
			helper.assertTrue(in != null && new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).contains("projecthero:preview_enabled"),
					"the Viltrum Star Chart recipe only loads for testers");
		} catch (java.io.IOException e) {
			helper.fail("viltrum_star_chart.json: " + e);
		}
		helper.succeed();
	}

	/**
	 * v0.18.8 (user: "remove asta and luffy from the public release"): with the gate off neither power can be gained, their items
	 * leave JEI and their chapters the Guidebook; a player who already has one keeps the saved state but the power sleeps, and it
	 * is back as it was once the gate lets it through.
	 */
	@GameTest(template = EMPTY_STRUCTURE)
	public void astaAndLuffyAreHeldBack(GameTestHelper helper) {
		ServerPlayer asta = player(helper);
		com.projecthero.mod.asta.data.AstaState as = new com.projecthero.mod.asta.data.AstaState();
		as.hasPower = true;
		asta.setAttached(com.projecthero.mod.asta.data.AstaAttachments.STATE, as);
		ServerPlayer luffy = player(helper);
		com.projecthero.mod.luffy.data.LuffyState ls = new com.projecthero.mod.luffy.data.LuffyState();
		ls.hasPower = true;
		ls.ateFruit = true;
		luffy.setAttached(com.projecthero.mod.luffy.data.LuffyAttachments.STATE, ls);
		int[] chapters = { HeroPackGuide.astaChapterIndex(), HeroPackGuide.luffyChapterIndex() };
		ReleaseGate.forceForTests(false);
		try {
			helper.assertTrue(ReleaseGate.hidesHero("asta") && ReleaseGate.hidesHero("luffy"), "both hide with the gate off");
			helper.assertFalse(com.projecthero.mod.asta.Asta.hasPower(asta), "a held-back Asta is dormant");
			helper.assertFalse(com.projecthero.mod.luffy.Luffy.hasPower(luffy), "a held-back Luffy is dormant");
			com.projecthero.mod.asta.Asta.tick(asta);
			com.projecthero.mod.luffy.Luffy.tick(luffy);
			com.projecthero.mod.asta.Asta.reconcile(asta);
			com.projecthero.mod.luffy.Luffy.reconcile(luffy);
			helper.assertTrue(com.projecthero.mod.asta.Asta.state(asta).hasPower && com.projecthero.mod.luffy.Luffy.state(luffy).hasPower,
					"the saved state is untouched");
			ServerPlayer fresh = player(helper);
			helper.assertFalse(com.projecthero.mod.asta.Asta.grant(fresh), "Asta can not be granted");
			helper.assertFalse(com.projecthero.mod.luffy.Luffy.grant(fresh), "Luffy can not be granted");
			helper.assertTrue("message.projecthero.release_gate.held".equals(com.projecthero.mod.asta.AstaGrimoire.refusal(fresh)),
					"the grimoire stays shut");
			List<ItemStack> hidden = ReleaseGate.hiddenItems();
			helper.assertTrue(hidden.stream().anyMatch(s -> s.is(com.projecthero.mod.asta.AstaItems.FIVE_LEAF_GRIMOIRE))
					&& hidden.stream().anyMatch(s -> s.is(com.projecthero.mod.luffy.LuffyItems.GUM_GUM_FRUIT)), "JEI hides the grimoire and the fruit");
			for (int ch : chapters) {
				helper.assertTrue(HeroPackGuide.hidden(ch), "chapter " + ch + " is hidden");
			}
		} finally {
			ReleaseGate.forceForTests(null);
		}
		ReleaseGate.forceForTests(true);
		try {
			helper.assertTrue(com.projecthero.mod.asta.Asta.hasPower(asta) && com.projecthero.mod.luffy.Luffy.hasPower(luffy),
					"testers (and a later release) get both powers back as they were");
		} finally {
			ReleaseGate.forceForTests(null);
		}
		asta.removeAttached(com.projecthero.mod.asta.data.AstaAttachments.STATE);
		luffy.removeAttached(com.projecthero.mod.luffy.data.LuffyAttachments.STATE);
		helper.succeed();
	}

	/** Builds every Project Hero creative tab and returns what it lists. */
	private static List<ItemStack> tabContents(CreativeModeTab.ItemDisplayParameters params) {
		List<ItemStack> out = new ArrayList<>();
		for (var entry : BuiltInRegistries.CREATIVE_MODE_TAB.entrySet()) {
			if (!entry.getKey().location().getNamespace().equals(ProjectHeroMod.MOD_ID)) {
				continue;
			}
			CreativeModeTab tab = entry.getValue();
			tab.buildContents(params);
			out.addAll(tab.getDisplayItems());
		}
		return out;
	}
}
