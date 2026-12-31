package com.projecthero.mod.ironman.fabricator;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.ironman.TonyStark;

import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * v0.18.11 (user: the Workbench keeps crafting while you walk away): suit pieces that were finished while the player who
 * pressed Fabricate was offline. They get the credit ({@link TonyStark#recordSuitPiece}: built before, the next blueprint,
 * the tech level) when they next join. Saved with the overworld ({@code projecthero_workbench_credits}).
 */
public final class WorkbenchCredits extends SavedData {
	private static final SavedData.Factory<WorkbenchCredits> FACTORY = new SavedData.Factory<>(WorkbenchCredits::new, WorkbenchCredits::load,
			DataFixTypes.SAVED_DATA_RANDOM_SEQUENCES);

	/** Player -> "suit/piece" of every piece still to be credited. */
	private final Map<UUID, List<String>> owed = new HashMap<>();

	public static void register() {
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> server.execute(() -> deliver(handler.getPlayer())));
	}

	public static WorkbenchCredits get(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(FACTORY, "projecthero_workbench_credits");
	}

	/** Credit a finished piece to {@code owner}: now if they are online, wherever they are, else when they next join. */
	static void give(MinecraftServer server, UUID owner, String suitId, ArmorItem.Type type) {
		ServerPlayer player = server.getPlayerList().getPlayer(owner);
		if (player != null) {
			if (TonyStark.hasPower(player)) {
				TonyStark.recordSuitPiece(player, suitId, type);
			}
			return;
		}
		WorkbenchCredits credits = get(server);
		List<String> list = credits.owed.computeIfAbsent(owner, id -> new ArrayList<>());
		String key = suitId + "/" + type.getName();
		if (!list.contains(key)) {
			list.add(key);
			credits.setDirty();
		}
	}

	/** What is still owed to {@code owner} ("suit/piece"). */
	public List<String> owed(UUID owner) {
		return List.copyOf(owed.getOrDefault(owner, List.of()));
	}

	/** Hand {@code player} everything finished while they were away. */
	public static void deliver(ServerPlayer player) {
		WorkbenchCredits credits = get(player.server);
		List<String> list = credits.owed.remove(player.getUUID());
		if (list == null) {
			return;
		}
		credits.setDirty();
		if (!TonyStark.hasPower(player)) {
			return;
		}
		for (String key : list) {
			int cut = key.lastIndexOf('/');
			for (int piece = 1; piece <= 4; piece++) {
				ArmorItem.Type type = StarkWorkbench.pieceType(piece);
				if (type.getName().equals(key.substring(cut + 1))) {
					TonyStark.recordSuitPiece(player, key.substring(0, cut), type);
				}
			}
		}
		player.displayClientMessage(Component.translatable("message.projecthero.stark_workbench.while_offline", list.size())
				.withStyle(ChatFormatting.AQUA), false);
	}

	private static WorkbenchCredits load(CompoundTag tag, HolderLookup.Provider registries) {
		WorkbenchCredits out = new WorkbenchCredits();
		for (Tag t : tag.getList("Owed", Tag.TAG_COMPOUND)) {
			CompoundTag one = (CompoundTag) t;
			List<String> list = new ArrayList<>();
			one.getList("Pieces", Tag.TAG_STRING).forEach(p -> list.add(p.getAsString()));
			out.owed.put(one.getUUID("Player"), list);
		}
		return out;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		ListTag all = new ListTag();
		owed.forEach((player, list) -> {
			CompoundTag one = new CompoundTag();
			one.putUUID("Player", player);
			ListTag pieces = new ListTag();
			list.forEach(p -> pieces.add(StringTag.valueOf(p)));
			one.put("Pieces", pieces);
			all.add(one);
		});
		tag.put("Owed", all);
		return tag;
	}
}
