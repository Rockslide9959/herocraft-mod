package com.projecthero.mod.space.loot;

import java.util.UUID;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.squad.Squad;
import com.projecthero.mod.squad.SquadManager;

import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.CompoundContainer;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.5 (space replayable for every team): every vanilla chest and barrel in a space structure gives each squad its own loot,
 * Lootr-style. A player in no squad counts as a squad of one. v0.18.7: widened to every Project Hero structure chest (dungeons, hideouts,
 * sites) for dungeon resets -- any {@code projecthero:chests/} table except {@code chests/finds/}; see docs/DUNGEON_RESET_REFERENCE.md.
 *
 * <ul>
 *   <li><b>Which containers:</b> a chest or barrel given a loot table under {@code projecthero:chests/space/} (structure templates, Moon
 *       villages, Mars finds) or {@code projecthero:chests/mars_*} (the Mars city). The table is taken away from vanilla the moment it is set
 *       ({@code SquadLootContainerMixin}) and kept in {@link SquadLootData}; the block's own inventory stays empty. Player-placed chests never
 *       get such a table, so they stay vanilla.</li>
 *   <li><b>Opening:</b> the first time a squad opens it, its copy is rolled from the table (seed: the chest's own seed mixed with the squad),
 *       and that squad's members see that copy from then on, in a menu of its own. Squadmates looking at once share one copy.</li>
 *   <li><b>Squad changes:</b> a player stays tied to the copy they first saw at that chest ({@link SquadLootData}), so hopping squads can't
 *       roll a chest twice; someone new to the chest sees their current squad's copy.</li>
 *   <li><b>Breaking:</b> survival and adventure players can't break one (it holds every squad's loot); creative players can. Explosions skip
 *       them ({@code SquadLootExplosionMixin}).</li>
 *   <li><b>Hoppers:</b> the block's own inventory is empty and refuses items, so hoppers and droppers can neither drain a squad's loot nor
 *       hide items in it; comparators read 0.</li>
 *   <li><b>Old worlds:</b> a chest nobody had opened still carries its loot table, so it becomes a squad chest when its chunk loads. One opened
 *       before 0.18.5 has already lost its table (vanilla clears it on opening) and stays an ordinary chest with whatever was left in it.</li>
 * </ul>
 */
public final class SquadLoot {
	public static final String NBT_KEY = "ProjectHeroSquadLoot";

	private SquadLoot() {
	}

	public static void initialize() {
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, be) -> {
			if (be != null && isSquadChest(be) && !player.isCreative()) {
				player.displayClientMessage(Component.translatable("message.projecthero.squad_loot.unbreakable").withStyle(ChatFormatting.GOLD), true);
				return false;
			}
			return true;
		});
	}

	/** Is this one of the space structure tables that roll per squad? */
	public static boolean isSquadTable(ResourceKey<LootTable> key) {
		if (key == null || !ProjectHeroMod.MOD_ID.equals(key.location().getNamespace())) {
			return false;
		}
		String p = key.location().getPath();
		// v0.18.7 (dungeon resets): every Project Hero structure chest, not just space ones -- hideouts, sites, dungeons.
		// World finds (chests/finds/...) stay first-come, first-served.
		return p.startsWith("chests/") && !p.startsWith("chests/finds/");
	}

	/** v0.18.7 dungeon resets: forget every squad's copy, so the next opener rolls fresh loot. True if it was a squad chest. */
	public static boolean resetCopies(BlockEntity be) {
		SquadLootData d = data(be);
		if (d == null) {
			return false;
		}
		d.clearRolls();
		be.setChanged();
		return true;
	}

	/** May this block entity become a squad chest (27 slots, a chest or a barrel)? */
	public static boolean canHold(Object be) {
		return be instanceof ChestBlockEntity || be instanceof BarrelBlockEntity;
	}

	public static SquadLootData data(BlockEntity be) {
		return be instanceof SquadLootHolder h ? h.projecthero$squadLoot() : null;
	}

	public static boolean isSquadChest(BlockEntity be) {
		return data(be) != null;
	}

	/** The loot table this container rolls: the squad chest's own, or the vanilla one (null if neither). */
	public static ResourceKey<LootTable> tableOf(BlockEntity be) {
		SquadLootData d = data(be);
		if (d != null) return d.table;
		return be instanceof net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity c ? c.getLootTable() : null;
	}

	/** Explosions leave squad chests standing. */
	public static boolean protectedAt(Level level, BlockPos pos) {
		return level.isLoaded(pos) && isSquadChest(level.getBlockEntity(pos));
	}

	/** {@code squad:<id>} for a squad member, {@code player:<uuid>} for anyone else. */
	public static String keyFor(ServerPlayer p) {
		Squad s = SquadManager.get(p.server).squadOf(p.getUUID());
		return s != null ? "squad:" + s.id() : "player:" + p.getUUID();
	}

	/** The copy {@code p} sees at this squad chest, rolled now if it is the first time for their squad. */
	public static SquadLootContainer open(RandomizableContainerBlockEntity be, ServerPlayer p) {
		SquadLootData d = data(be);
		UUID id = p.getUUID();
		String key = d.bound.get(id);
		if (key == null) {
			key = keyFor(p);
			d.bound.put(id, key);
			be.setChanged();
		}
		SquadLootContainer c = d.copies.get(key);
		if (c == null) {
			c = new SquadLootContainer(be, be.getContainerSize());
			roll(be, d, key, c, p);
			if (be.getLevel() instanceof ServerLevel sl) {
				com.projecthero.mod.dungeon.DungeonReset.touch(sl, be.getBlockPos(), com.projecthero.mod.dungeon.DungeonReset.Touch.LOOT); // v0.18.7
			}
			d.copies.put(key, c);
			be.setChanged();
		}
		return c;
	}

	private static void roll(RandomizableContainerBlockEntity be, SquadLootData d, String key, SquadLootContainer c, ServerPlayer p) {
		if (!(be.getLevel() instanceof ServerLevel level)) {
			return;
		}
		LootTable table = level.getServer().reloadableRegistries().getLootTable(d.table);
		LootParams params = new LootParams.Builder(level)
				.withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(be.getBlockPos()))
				.withParameter(LootContextParams.THIS_ENTITY, p)
				.withLuck(p.getLuck())
				.create(LootContextParamSets.CHEST);
		table.fill(c, params, seedFor(d.seed, key, level.random.nextLong()));
		CriteriaTriggers.GENERATE_LOOT.trigger(p, d.table);
	}

	/** Pure: the roll's seed. A chest without a seed (0) rolls at random; otherwise each squad gets a different, fixed seed. */
	public static long seedFor(long chestSeed, String key, long random) {
		return chestSeed == 0 ? random : chestSeed ^ (key.hashCode() * 0x9E3779B97F4A7C15L) ^ 0x5155414444L;
	}

	/** The menu a single chest or barrel opens for this player (null: vanilla's own, e.g. for spectators). */
	public static AbstractContainerMenu menu(RandomizableContainerBlockEntity be, int id, Inventory inv, Player player) {
		if (!(player instanceof ServerPlayer p) || p.isSpectator()) {
			return null;
		}
		return ChestMenu.threeRows(id, inv, open(be, p));
	}

	/** What this half of a chest shows {@code p}: their squad's copy, or (an ordinary chest) itself, unpacked as vanilla does. */
	private static Container view(ChestBlockEntity be, ServerPlayer p) {
		if (isSquadChest(be)) {
			return open(be, p);
		}
		be.unpackLootTable(p);
		return be;
	}

	/** A double chest with a squad half: both halves as this player's view of them. {@code first} is the half vanilla puts on top. */
	public static MenuProvider doubleChest(ChestBlockEntity first, ChestBlockEntity second, Component name) {
		return new MenuProvider() {
			@Override
			public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
				if (!first.canOpen(player) || !second.canOpen(player)) {
					return null;
				}
				if (!(player instanceof ServerPlayer p) || p.isSpectator()) {
					return ChestMenu.sixRows(id, inv, new CompoundContainer(first, second));
				}
				return ChestMenu.sixRows(id, inv, new CompoundContainer(view(first, p), view(second, p)));
			}

			@Override
			public Component getDisplayName() {
				return name;
			}
		};
	}
}
