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
 */
public final class ReleaseGate {
	/** The file in the config folder that turns the held-back features on (the test modpack has it). */
	public static final String PREVIEW_FILE = "projecthero-preview.txt";

	/** Hero-Tier keys held back: Rogue, Gambit, Adam Warlock, Arthur Pendragon and the five Dino Charge Rangers. */
	public static final Set<String> HELD_HERO_KEYS = Set.of("rogue", "gambit", "adam_warlock", "arthur", "red_ranger", "black_ranger",
			"blue_ranger", "green_ranger", "pink_ranger");

	/** The Guidebook chapters (title keys) held back. */
	public static final Set<String> HELD_GUIDE_KEYS = Set.of("projecthero.guide.rogue", "projecthero.guide.gambit",
			"projecthero.guide.adam_warlock", "projecthero.guide.arthur", "projecthero.guide.dino_charge");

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
				v = loader.isDevelopmentEnvironment() || java.nio.file.Files.exists(loader.getConfigDir().resolve(PREVIEW_FILE));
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

	/** The Guidebook chapter with this title key is held back and the gate is off. */
	public static boolean hidesGuideChapter(@Nullable String titleKey) {
		return titleKey != null && HELD_GUIDE_KEYS.contains(titleKey) && !enabled();
	}

	/** Every held-back item, as the creative tab would list them (JEI hides these; the tests check them). */
	public static List<ItemStack> heldItems() {
		List<ItemStack> out = new ArrayList<>();
		CreativeModeTab.Output collect = (stack, visibility) -> out.add(stack);
		addHeldToCreativeTab(collect, true);
		return out;
	}

	/** Adds the held-back items to a creative tab -- only while the gate is on (or always, with {@code ignoreGate}). */
	public static void addHeldToCreativeTab(CreativeModeTab.Output output, boolean ignoreGate) {
		if (!ignoreGate && !enabled()) {
			return;
		}
		com.projecthero.mod.rogue.RogueItems.addToCreativeTab(output);
		com.projecthero.mod.gambit.item.GambitSuitItem.addToCreativeTab(output);
		com.projecthero.mod.adamwarlock.AdamWarlockPod.addToCreativeTab(output);
		com.projecthero.mod.arthur.ArthurItems.addToCreativeTab(output);
		com.projecthero.mod.dinocharge.DinoChargeItems.addToCreativeTab(output);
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
