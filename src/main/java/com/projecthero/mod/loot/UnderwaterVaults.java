package com.projecthero.mod.loot;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * v0.18.7: underwater dungeons hold richer vaults. A Hero Vault opened inside a structure listed in
 * {@code #projecthero:underwater_dungeons} ({@code data/projecthero/tags/worldgen/structure/underwater_dungeons.json})
 * rolls {@link #bonusTable(int)} on top of its normal tier table: one extra Valuables roll, one extra Extras roll, better
 * odds on serums / Celestial Cores / notched apples, a guaranteed ocean pool and Deep Pearls.
 *
 * <p>A structure joins by adding its id to the tag (use {@code {"id": "...", "required": false}} for one that may be
 * missing). No code needed. The lookup is the same start-box check the alarm zones use
 * ({@code StructureManager.getStructureAt}).
 */
public final class UnderwaterVaults {
	public static final TagKey<Structure> TAG = TagKey.create(Registries.STRUCTURE, ProjectHeroMod.id("underwater_dungeons"));

	/**
	 * Test seam: packed block positions treated as inside an underwater dungeon (gametests add their vault's position and
	 * remove it after). Positions only, no world refs; cleared by {@link LootMod#clearSessionState}.
	 */
	public static final Set<Long> TEST_RICH = ConcurrentHashMap.newKeySet();

	private UnderwaterVaults() {
	}

	/** {@code projecthero:chests/vault_underwater_tier<N>} -- the bonus rolled on top of {@link HeroVault#lootTable}. */
	public static ResourceKey<LootTable> bonusTable(int tier) {
		return ResourceKey.create(Registries.LOOT_TABLE,
				ProjectHeroMod.id("chests/vault_underwater_tier" + Mth.clamp(tier, HeroVault.MIN_TIER, HeroVault.MAX_TIER)));
	}

	/** Whether a vault at {@code pos} gets the underwater bonus. */
	public static boolean isRich(ServerLevel level, BlockPos pos) {
		return TEST_RICH.contains(pos.asLong()) || inTaggedStructure(level, pos);
	}

	/** The real lookup: is {@code pos} inside the start box of any structure in {@link #TAG}? */
	public static boolean inTaggedStructure(ServerLevel level, BlockPos pos) {
		if (!level.isLoaded(pos)) {
			return false;
		}
		var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
		var members = registry.getTag(TAG);
		if (members.isEmpty()) {
			return false;
		}
		for (Holder<Structure> s : members.get()) {
			StructureStart start = level.structureManager().getStructureAt(pos, s.value());
			if (start != null && start.isValid()) {
				return true;
			}
		}
		return false;
	}
}
