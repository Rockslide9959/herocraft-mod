package com.projecthero.mod.hero;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import com.mojang.serialization.MapCodec;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.resource.conditions.v1.ResourceCondition;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditionType;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditions;
import net.fabricmc.loader.api.FabricLoader;

import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

/**
 * v0.18.2 release gate (user: "release the mod to the public please but exclude Power Rangers, Arthur Pendragon, Rogue, Gambit
 * and adam warlock"). Those five ship in the jar but stay out of reach in a public install, the same way the Omnitrix was held
 * back in v0.17.1 ({@code OmnitrixFeature}). Registries are untouched, so every item, block, entity and attachment still exists
 * and a world that already had one loads fine; only the ways to reach them are shut:
 * <ul>
 *   <li>grants: the powers' own {@code grant} methods refuse, {@code PowerGrants.grantHero} refuses, the random serums and the
 *       X-Gene pool ({@code Mutants.candidates}) skip them, the admin {@code /heropower} keys and the {@code /projecthero rogue|
 *       gambit|adam_warlock|arthur} commands are gone;</li>
 *   <li>items: no creative-tab or JEI entries, and their recipes and recipe advancements don't load (the
 *       {@code projecthero:preview_enabled} load condition; Rogue's advancement tab too);</li>
 *   <li>worldgen: no Dino Charge Temple (so no Energem Trial or Vivix) and no Sword in the Stone;</li>
 *   <li>the Guidebook: their chapters leave the category pages, search and the Rebalance list ({@code HeroPackGuide.hidden}).</li>
 * </ul>
 * It is on in the dev environment (runClient, the gametests) and wherever {@code config/projecthero-preview.txt} exists (the
 * user's test modpack). To ship them, make {@link #enabled()} return {@code true} (or delete the gate and its checks).
 *
 * <p>v0.18.3: the call sites ask by key ({@link #hidesHero} / {@link #hidesGuideChapter}), so only the listed powers hide. A test
 * build briefly made all five public (90cb7edcf); the user then changed their mind and they are held back again, from the release
 * and from the test modpack too (its preview file was renamed to {@code projecthero-preview.txt.disabled}). To hold back another
 * power: add its hero key and Guidebook title key here, its creative-tab adder to {@link #GATED_ITEMS}, and
 * {@code projecthero:preview_enabled} to its recipes. To ship one: take it out of these lists and drop that load condition.
 *
 * <p>v0.18.7: ALL FIVE SHIPPED (user: "Unhide them for everyone" -- friends test from the jar on Google Drive, which has no
 * preview file, so Arthur and the Rangers were unreachable for them). {@link #HELD_HERO_KEYS} and {@link #HELD_GUIDE_KEYS} are
 * empty and the {@code preview_enabled} condition was taken off their recipes and advancements, so every install -- the test
 * modpack, the Drive jar and the next public release -- has them, preview file or not. The gate itself stays, empty, so a future
 * power can be held back the same way (see the paragraph above). The JVM flag {@code -Dprojecthero.releaseGate.off=true} makes
 * {@link #enabled()} ignore the dev environment, to try a dev client the way a public install sees it.
 *
 * <p>v0.18.11 (2026-12-25, user: "dont make ant man held back anymore please"): Ant-Man ships to everyone -- the test modpack, the
 * Drive jar and the next public release, preview file or not. His {@code ANT_MAN} feature key, Guidebook key and item special case
 * are gone, and the {@code preview_enabled} condition is off his recipes; anthills generate, the Pym Workbench works and a worn suit
 * gives the power everywhere.
 *
 * <p>Later the same day (user: "make sure nothing is held back but dont release the update yet please"): EVERYTHING ships.
 * {@link #HELD_HERO_KEYS}, {@link #HELD_FEATURES} and {@link #HELD_GUIDE_KEYS} are empty and no resource carries the
 * {@code preview_enabled} condition any more (the gametest {@code nothingIsHeldBack} fails if either comes back). Asta and Luffy
 * wake up exactly as they were (their saved attachment was never touched); Doctor Doom's Doomsday Clock and the Viltrumite
 * invasion run under their own rules in every world; the Iron Man Era III (Sentry Age) suits, Ant-Man and the Star Chart are
 * reachable everywhere. The gate itself stays, empty, so a future feature can be held back the same way: add its key here and the
 * condition to its recipes, and its call sites ({@link #hidesHero}, {@link #hidesFeature}, {@link #hidesGuideChapter}) still work.
 *
 * <p>v0.18.11 release (2027-01-01, user: "Release the update but dont include asta and luffy in the update please"): Asta and Luffy
 * are held back again, and only those two ({@code ReleaseGateGameTests.onlyAstaAndLuffyAreHeldBack}). Everything the v0.18.8 gate
 * shut is shut, plus what was added or missed since: their JEI info pages, the Grimoire Tower line of the Guidebook's loot chapter,
 * the transformation orb, the admin remove command (it would have wiped a sleeping power's save), and the sword and the flight a
 * sleeping Asta or Luffy could have kept ({@code Asta.sleep}, {@code PowerToggles.dropSavedFlight}).
 */
public final class ReleaseGate {
	/** The file in the config folder that turns the held-back features on (the test modpack has it). */
	public static final String PREVIEW_FILE = "projecthero-preview.txt";

	/**
	 * Hero-Tier keys held back. Rogue, Gambit, Adam Warlock, Arthur Pendragon and the five Dino Charge Rangers (held back in
	 * v0.18.2-v0.18.6) ship to everyone since v0.18.7.
	 *
	 * <p>v0.18.8 (user: "remove asta and luffy from the public release please that wasnt supposed to be out yet", picked "Remove it
	 * entirely"): Asta and Luffy shipped in v0.18.7 by mistake and are held back again. Besides the usual shut doors (grants, the
	 * creative tab and JEI, the Guidebook, the commands, the Grimoire Tower and the Gum-Gum Fruit loot), a player who already has
	 * either power has it go <b>dormant</b>: {@code Asta.peek} / {@code Luffy.peek} answer null while the gate hides them, so every
	 * {@code hasPower} check, the HUD, the moves, the tick and the attributes treat him as powerless. The saved attachment is never
	 * touched, so the power (mastery, forms, Gears) comes back exactly as it was once the gate lets it through again.
	 */
	public static final Set<String> HELD_HERO_KEYS = Set.of("asta", "luffy"); // 2027-01-01: held back from the v0.18.11 release

	/** Doctor Doom and his Doomsday Clock event (held back from the v0.18.7 release). */
	public static final String DOCTOR_DOOM = "doctor_doom";
	/** The Viltrumite invasion, its scout, outposts and bosses, and Planet Viltrum with its Star Chart (held back from v0.18.7). */
	public static final String VILTRUMITES = "viltrumites";
	/**
	 * v0.18.11: the Iron Man Era III suits (the Sentry Age, {@code EraThree}), held back while they wear the Mk VI's body: no
	 * blueprint, no Workbench tab, no recipes, no Guidebook pages, not in the creative tab or JEI. A worn suit still works.
	 */
	public static final String SENTRY_AGE = "sentry_age";

	/**
	 * v0.18.7 release: whole events/bosses held back (user: ship everything "except Doctor Doom and his Doomsday Clock event and
	 * all the Viltrumite content"). With the gate off: the Doomsday Clock never gets scheduled or started ({@code DoctorDoom}),
	 * {@code /projecthero raid start doom} refuses; no planet clear ever informs Viltrum, the scout never comes and the
	 * invasion never starts or ticks ({@code ViltrumClears}, {@code ViltrumScout}, {@code ViltrumInvasion}), the
	 * {@code /projecthero viltrum} and {@code /phviltrum} commands are gone, Viltrum can't be unlocked, leaves the rocket's flight
	 * computer and the space sky/HUD, and the Star Chart recipe doesn't load; their items leave the creative tabs and JEI
	 * ({@link #hiddenFeatureItems}); their Guidebook chapters and the four Viltrum sections of the Space chapter are hidden.
	 * Registries are untouched, so a world that already has any of it still loads.
	 */
	public static final Set<String> HELD_FEATURES = Set.of(); // 2026-12-25: Doom, the Viltrumites, Ant-Man and the Sentry Age are public

	/** The Guidebook chapters (title keys) held back: Asta's and Luffy's since 2027-01-01 (v0.18.11). */
	public static final Set<String> HELD_GUIDE_KEYS = Set.of("projecthero.guide.asta", "projecthero.guide.luffy");

	/**
	 * The gate-able powers' creative-tab adders, by the hero key that decides whether they show. The creative tab calls the same
	 * adders in its own order; this map is what JEI and the tests use.
	 */
	private static final java.util.Map<String, java.util.function.Consumer<CreativeModeTab.Output>> GATED_ITEMS = java.util.Map.of(
			"rogue", o -> com.projecthero.mod.rogue.RogueItems.addToCreativeTab(o),
			"gambit", o -> com.projecthero.mod.gambit.item.GambitSuitItem.addToCreativeTab(o),
			"adam_warlock", o -> com.projecthero.mod.adamwarlock.AdamWarlockPod.addToCreativeTab(o),
			"arthur", o -> com.projecthero.mod.arthur.ArthurItems.addToCreativeTab(o),
			"red_ranger", o -> com.projecthero.mod.dinocharge.DinoChargeItems.addToCreativeTab(o),
			"asta", o -> com.projecthero.mod.asta.AstaItems.addToCreativeTab(o), // v0.18.8: held back again
			"luffy", o -> com.projecthero.mod.luffy.LuffyItems.addToCreativeTab(o)); // v0.18.8: held back again

	private static Boolean enabled;

	private ReleaseGate() {
	}

	/** Whether the held-back features are reachable: the dev environment, or the preview file in the config folder. */
	public static boolean enabled() {
		Boolean on = enabled;
		if (on == null) {
			boolean v;
			try {
				FabricLoader loader = FabricLoader.getInstance();
				// v0.18.7: -Dprojecthero.releaseGate.off=true ignores the dev environment (try a dev client as a public install)
				boolean dev = loader.isDevelopmentEnvironment() && !Boolean.getBoolean("projecthero.releaseGate.off");
				v = dev || java.nio.file.Files.exists(loader.getConfigDir().resolve(PREVIEW_FILE));
			} catch (RuntimeException e) {
				v = false;
			}
			enabled = on = v;
		}
		return on;
	}

	/** Gametests only: force the gate on or off ({@code null} = read it again). */
	public static void forceForTests(@Nullable Boolean on) {
		enabled = on;
	}

	/** {@code heroKey} is one of the held-back powers and the gate is off. */
	public static boolean hidesHero(@Nullable String heroKey) {
		return heroKey != null && HELD_HERO_KEYS.contains(heroKey) && !enabled();
	}

	/** {@code feature} ({@link #DOCTOR_DOOM}, {@link #VILTRUMITES}) is held back and the gate is off. */
	public static boolean hidesFeature(String feature) {
		return HELD_FEATURES.contains(feature) && !enabled();
	}

	/** Every item of a gate-able event (Doom, Viltrumites), hidden or not. */
	public static List<ItemStack> featureItems() {
		return collectFeatures(true);
	}

	/** The items of the events hidden right now -- JEI removes these too. */
	public static List<ItemStack> hiddenFeatureItems() {
		return collectFeatures(false);
	}

	private static List<ItemStack> collectFeatures(boolean all) {
		List<ItemStack> out = new ArrayList<>();
		if (all || hidesFeature(DOCTOR_DOOM)) {
			com.projecthero.mod.doctordoom.DoomItems.addToCreativeTab((stack, visibility) -> out.add(stack));
		}
		if (all || hidesFeature(VILTRUMITES)) {
			com.projecthero.mod.viltrumite.ViltrumiteMod.addToCreativeTab(item -> out.add(new ItemStack(item)));
			com.projecthero.mod.space.viltrum.ViltrumItems.addToCreativeTab(item -> out.add(new ItemStack(item)));
		}
		if (all || hidesFeature(SENTRY_AGE)) {
			com.projecthero.mod.ironman.item.IronManItems.eraThreeItems().forEach(item -> out.add(new ItemStack(item))); // v0.18.11
		}
		return out;
	}

	/** The Guidebook chapter with this title key is held back and the gate is off. */
	public static boolean hidesGuideChapter(@Nullable String titleKey) {
		return titleKey != null && HELD_GUIDE_KEYS.contains(titleKey) && !enabled();
	}

	/** Every item of a gate-able power, hidden or not (the tests check the list is right). */
	public static List<ItemStack> gatedItems() {
		return collect(true);
	}

	/** The items of the powers hidden right now -- JEI removes these. */
	public static List<ItemStack> hiddenItems() {
		return collect(false);
	}

	private static List<ItemStack> collect(boolean all) {
		List<ItemStack> out = new ArrayList<>();
		CreativeModeTab.Output sink = (stack, visibility) -> out.add(stack);
		GATED_ITEMS.forEach((key, adder) -> {
			if (all || hidesHero(key)) {
				adder.accept(sink);
			}
		});
		return out;
	}

	/** The load condition for the held-back recipes and advancements: they only load while the gate is on. */
	public record Condition() implements ResourceCondition {
		public static final MapCodec<Condition> CODEC = MapCodec.unit(Condition::new);
		public static final ResourceConditionType<Condition> TYPE = ResourceConditionType.create(ProjectHeroMod.id("preview_enabled"), CODEC);

		@Override
		public ResourceConditionType<?> getType() {
			return TYPE;
		}

		@Override
		public boolean test(@Nullable HolderLookup.Provider registryLookup) {
			return enabled();
		}
	}

	private static boolean initialized;

	/** Registers the load condition. Called once from {@code ProjectHeroMod}, before any datapack loads. */
	public static void initialize() {
		if (initialized) {
			return;
		}
		initialized = true;
		ResourceConditions.register(Condition.TYPE);
	}
}
