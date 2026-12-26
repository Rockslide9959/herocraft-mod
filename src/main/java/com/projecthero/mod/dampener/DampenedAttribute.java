package com.projecthero.mod.dampener;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.resources.ResourceLocation;

/**
 * An attribute that can leave the powers' modifiers out of its sum ({@code DampenedAttributeMixin}). They stay on it, saved and all, so
 * switching back needs no bookkeeping, and a power that puts its modifier on again in the meantime changes nothing.
 */
public interface DampenedAttribute {
	void projecthero$dampen(boolean on);

	/**
	 * This mod's modifiers that are not a power of the player wearing them: machines, gear, blocks, things done to you by someone else, and
	 * the mod's own holds. Everything else in the {@code projecthero} namespace counts as a power, so a new power is covered without a line here.
	 */
	Set<String> KEPT = Set.of("archivist", "assimilated", "bled_out", "celestial_set_health", "crimsonite", "gilded_cane_knockback", "falcon_sprint",
			"fallen_mage", "glory", "glory_damage", "moonsteel_spear_reach", "punisher_set_knockback", "punisher_suppressive_slow", "rimed", "rime_touched", "second_wind", "spear_away",
			"spin_race_level", "star_alloy", "stinkfly_goo", "stinkfly_goo_jump", "stinkfly_goo_speed", "telekinesis_crush_slow", "tower_spell",
			"potara_armour_stash", "speed_force_drained_damage", "speed_force_drained_speed", "ghost_rider_blood_price", "carnage_snare_jump",
			"carnage_snare_speed", "prism_shield_slow", "city_cop_armor", "city_cop_health", "hulk_change_jump_lock", "hulk_change_lock");
	String[] KEPT_STARTS = {"alarm_", "arena_", "ares_", "casket_", "cuff", "dust_grip", "e1_", "gantry_", "sand_dash", "firearm_", "hulkbuster", "iron_man_", "ironman_", "stark_",
			"moonstep", "mutant_awakening", "possessed_", "power_armour", "repulsor", "shrunken", "squad_", "tusk_horse", "trials_", "vibranium_",
			"wind_suffocate", "walk_off", "suit_platform", "cyborg_maimed"};
	Map<ResourceLocation, Boolean> ANSWERS = new ConcurrentHashMap<>();

	static boolean isPower(ResourceLocation id) {
		return ProjectHeroMod.MOD_ID.equals(id.getNamespace()) && ANSWERS.computeIfAbsent(id, i -> {
			String path = i.getPath();
			if (KEPT.contains(path)) {
				return false;
			}
			for (String s : KEPT_STARTS) {
				if (path.startsWith(s)) {
					return false;
				}
			}
			return true;
		});
	}
}
