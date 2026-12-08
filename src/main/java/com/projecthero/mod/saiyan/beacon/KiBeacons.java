package com.projecthero.mod.saiyan.beacon;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.squad.SquadManager;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringUtil;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Every Ki Beacon in the world (saved with the Overworld), so the Instant Transmission menu can list them while their chunks are
 * unloaded. The block adds and removes its own entry; {@link KiTransmission} drops one whose block turns out to be gone.
 */
public final class KiBeacons extends SavedData {
	public static final int MAX_EACH = 16;
	public static final int MAX_NAME = 24;

	private static final String FILE_ID = ProjectHeroMod.MOD_ID + "_ki_beacons";
	private static final SavedData.Factory<KiBeacons> FACTORY = new SavedData.Factory<>(KiBeacons::new, KiBeacons::load,
			DataFixTypes.SAVED_DATA_RANDOM_SEQUENCES);

	public record Beacon(GlobalPos at, UUID owner, String ownerName, String name) {
	}

	private final Map<GlobalPos, Beacon> beacons = new LinkedHashMap<>();

	public static KiBeacons get(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(FACTORY, FILE_ID);
	}

	@Nullable
	public Beacon at(GlobalPos at) {
		return beacons.get(at);
	}

	public int count(UUID owner) {
		return (int) beacons.values().stream().filter(b -> b.owner().equals(owner)).count();
	}

	/** New, named after the owner's first free number. */
	public Beacon add(GlobalPos at, ServerPlayer owner) {
		int n = 1;
		while (taken(owner.getUUID(), "Beacon " + n)) {
			n++;
		}
		Beacon b = new Beacon(at, owner.getUUID(), owner.getGameProfile().getName(), "Beacon " + n);
		beacons.put(at, b);
		setDirty();
		return b;
	}

	private boolean taken(UUID owner, String name) {
		return beacons.values().stream().anyMatch(b -> b.owner().equals(owner) && b.name().equals(name));
	}

	public void remove(GlobalPos at) {
		if (beacons.remove(at) != null) {
			setDirty();
		}
	}

	/** A name a player typed: no control or colour characters, trimmed, at most {@link #MAX_NAME} long. Empty if nothing is left. */
	public static String clean(String name) {
		String s = StringUtil.filterText(name).strip();
		return s.length() > MAX_NAME ? s.substring(0, MAX_NAME).strip() : s;
	}

	/** Renames one that {@code by} may change. An empty name changes nothing. */
	public boolean rename(GlobalPos at, ServerPlayer by, String name) {
		Beacon b = beacons.get(at);
		String clean = clean(name);
		if (b == null || clean.isEmpty() || !mayChange(b, by)) {
			return false;
		}
		beacons.put(at, new Beacon(at, b.owner(), b.ownerName(), clean));
		setDirty();
		return true;
	}

	/** Its owner, or an op: rename and break. */
	public static boolean mayChange(Beacon b, ServerPlayer p) {
		return b.owner().equals(p.getUUID()) || p.hasPermissions(2);
	}

	/** Its owner and the owner's squad: travel to it. */
	public static boolean mayUse(Beacon b, ServerPlayer p) {
		return b.owner().equals(p.getUUID()) || SquadManager.get(p.server).sameSquad(b.owner(), p.getUUID());
	}

	/** The player's own first, then the squad's, each in the order they were placed. */
	public List<Beacon> usable(ServerPlayer p) {
		List<Beacon> out = new ArrayList<>();
		for (boolean own : new boolean[] { true, false }) {
			for (Beacon b : beacons.values()) {
				if (b.owner().equals(p.getUUID()) == own && mayUse(b, p)) {
					out.add(b);
				}
			}
		}
		return out;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		ListTag list = new ListTag();
		for (Beacon b : beacons.values()) {
			CompoundTag t = new CompoundTag();
			t.putString("dim", b.at().dimension().location().toString());
			t.putLong("pos", b.at().pos().asLong());
			t.putUUID("owner", b.owner());
			t.putString("owner_name", b.ownerName());
			t.putString("name", b.name());
			list.add(t);
		}
		tag.put("beacons", list);
		return tag;
	}

	public static KiBeacons load(CompoundTag tag, HolderLookup.Provider registries) {
		KiBeacons out = new KiBeacons();
		for (Tag e : tag.getList("beacons", Tag.TAG_COMPOUND)) {
			CompoundTag t = (CompoundTag) e;
			ResourceLocation dim = ResourceLocation.tryParse(t.getString("dim"));
			if (dim != null && t.hasUUID("owner")) {
				GlobalPos at = GlobalPos.of(ResourceKey.create(Registries.DIMENSION, dim), BlockPos.of(t.getLong("pos")));
				out.beacons.put(at, new Beacon(at, t.getUUID("owner"), t.getString("owner_name"), t.getString("name")));
			}
		}
		return out;
	}
}
