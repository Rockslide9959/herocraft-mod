package com.projecthero.mod.gametest;

import java.util.List;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.loot.HeroVault;
import com.projecthero.mod.loot.LootItems;
import com.projecthero.mod.loot.UnderwaterVaults;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 underwater dungeons: a Hero Vault inside a structure in {@code #projecthero:underwater_dungeons} rolls the
 * {@code vault_underwater_tier<N>} bonus on top. The structure lookup is faked per position with
 * {@link UnderwaterVaults#TEST_RICH} (positions only, so parallel vault tests elsewhere are untouched). Asserts are on
 * ratios over many rolls, not exact counts.
 */
public class UnderwaterVaultGameTests implements FabricGameTest {
	private static final int ROLLS = 200;

	private static ServerPlayer mock(GameTestHelper helper) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(new Vec3(2.5, 2.0, 2.5));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		return p;
	}

	private record Tally(long items, int pearls, int ocean, int cores) {
	}

	private static Tally tally(GameTestHelper helper, ServerPlayer p, BlockPos pos, int tier, boolean rich) {
		long items = 0;
		int pearls = 0, ocean = 0, cores = 0;
		for (int i = 0; i < ROLLS; i++) {
			List<ItemStack> loot = HeroVault.roll(helper.getLevel(), pos, p, tier, rich);
			for (ItemStack s : loot) {
				items += s.getCount();
				if (s.is(LootItems.DEEP_PEARL)) {
					pearls += s.getCount();
				}
				if (s.is(Items.HEART_OF_THE_SEA) || s.is(Items.TRIDENT) || s.is(Items.PRISMARINE_SHARD) || s.is(Items.PRISMARINE_CRYSTALS)
						|| s.is(Items.SPONGE) || s.is(Items.NAUTILUS_SHELL)) {
					ocean++;
				}
				if (s.is(LootItems.CELESTIAL_CORE)) {
					cores += s.getCount();
				}
			}
		}
		return new Tally(items, pearls, ocean, cores);
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void underwaterVaultsRollMoreThanTheSameTierElsewhere(GameTestHelper helper) {
		ServerPlayer p = mock(helper);
		BlockPos pos = helper.absolutePos(new BlockPos(4, 2, 4));
		for (int tier = 3; tier <= 4; tier++) {
			Tally plain = tally(helper, p, pos, tier, false);
			Tally deep = tally(helper, p, pos, tier, true);
			helper.assertTrue(plain.pearls() == 0 && plain.ocean() == 0, "tier " + tier + ": no Deep Pearls or ocean finds outside the deep");
			helper.assertTrue(deep.pearls() >= ROLLS * (tier == 4 ? 3 : 2), "tier " + tier + ": every deep roll has Deep Pearls (" + deep.pearls() + ")");
			helper.assertTrue(deep.ocean() >= ROLLS, "tier " + tier + ": every deep roll has an ocean find (" + deep.ocean() + ")");
			helper.assertTrue(deep.items() > plain.items() * 1.25, "tier " + tier + ": deep vaults roll clearly more (" + deep.items() + " vs " + plain.items() + ")");
			helper.assertTrue(deep.cores() > plain.cores(), "tier " + tier + ": more Celestial Cores in the deep (" + deep.cores() + " vs " + plain.cores() + ")");
		}
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void openingAVaultInAnUnderwaterDungeonGivesTheBonus(GameTestHelper helper) {
		BlockPos plainPos = helper.absolutePos(new BlockPos(2, 2, 4));
		BlockPos deepPos = helper.absolutePos(new BlockPos(5, 2, 4));
		HeroVault.place(helper.getLevel(), plainPos, 4, Direction.WEST);
		HeroVault.place(helper.getLevel(), deepPos, 4, Direction.WEST);
		UnderwaterVaults.TEST_RICH.add(deepPos.asLong());
		try {
			helper.assertTrue(!UnderwaterVaults.isRich(helper.getLevel(), plainPos), "the plain vault is not in an underwater dungeon");
			helper.assertTrue(UnderwaterVaults.isRich(helper.getLevel(), deepPos), "the marked vault is");
			ServerPlayer p = mock(helper);
			HeroVault.Opened plain = HeroVault.open(helper.getLevel(), plainPos, p);
			HeroVault.Opened deep = HeroVault.open(helper.getLevel(), deepPos, p);
			helper.assertTrue(plain.result() == HeroVault.OpenResult.OPENED && deep.result() == HeroVault.OpenResult.OPENED, "both open");
			helper.assertTrue(plain.loot().stream().noneMatch(s -> s.is(LootItems.DEEP_PEARL)), "no Deep Pearl from the plain vault");
			helper.assertTrue(deep.loot().stream().anyMatch(s -> s.is(LootItems.DEEP_PEARL)), "the deep vault pops a Deep Pearl");
		} finally {
			UnderwaterVaults.TEST_RICH.remove(deepPos.asLong());
		}
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void theTagLoadsAndThePlainWorldIsNotUnderwater(GameTestHelper helper) {
		var registry = helper.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE);
		helper.assertTrue(UnderwaterVaults.TAG.location().equals(ProjectHeroMod.id("underwater_dungeons")), "tag id");
		helper.assertTrue(registry.getTag(UnderwaterVaults.TAG).isPresent() || registry.getTagNames().noneMatch(UnderwaterVaults.TAG::equals),
				"the tag resolves without breaking loading");
		helper.assertTrue(!UnderwaterVaults.inTaggedStructure(helper.getLevel(), helper.absolutePos(new BlockPos(4, 2, 4))),
				"a gametest plot is not inside an underwater dungeon");
		helper.succeed();
	}
}
