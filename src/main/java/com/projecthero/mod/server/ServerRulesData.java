package com.projecthero.mod.server;

import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * v0.18.2 server rules, saved with the world ({@code data/projecthero_server_rules.dat}, in the Overworld's storage):
 * <ul>
 * <li>{@link #borders}: the per-dimension world borders set with {@code /heroborder} (never the Overworld, whose border is
 * vanilla's own, and never space).</li>
 * <li>{@link #locks}: the locked dimensions from {@code /herolock}, each with the real-world time (epoch millis) it opens
 * again, or {@link #FOREVER}.</li>
 * </ul>
 * World storage, not a static map: nothing for {@code ServerStateReset}.
 */
public final class ServerRulesData extends SavedData {
	private static final String FILE_ID = ProjectHeroMod.MOD_ID + "_server_rules";
	private static final SavedData.Factory<ServerRulesData> FACTORY = new SavedData.Factory<>(ServerRulesData::new, ServerRulesData::load,
			DataFixTypes.SAVED_DATA_RANDOM_SEQUENCES);

	/** A lock with no opening time. */
	public static final long FOREVER = Long.MAX_VALUE;

	/** One dimension's border, in that dimension's own coordinates. */
	public record Border(double centerX, double centerZ, double size) {
	}

	private final Map<ResourceLocation, Border> borders = new TreeMap<>();
	private final Map<ResourceLocation, Long> locks = new TreeMap<>();

	public static ServerRulesData get(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(FACTORY, FILE_ID);
	}

	public Map<ResourceLocation, Border> borders() {
		return Collections.unmodifiableMap(borders);
	}

	public Border border(ResourceLocation dim) {
		return borders.get(dim);
	}

	public void setBorder(ResourceLocation dim, Border b) {
		if (b == null) {
			borders.remove(dim);
		} else {
			borders.put(dim, b);
		}
		setDirty();
	}

	public Map<ResourceLocation, Long> locks() {
		return Collections.unmodifiableMap(locks);
	}

	/** When {@code dim} opens (epoch millis, {@link #FOREVER} for never), or null when it isn't locked. */
	public Long lockedUntil(ResourceLocation dim) {
		return locks.get(dim);
	}

	public void setLock(ResourceLocation dim, Long until) {
		if (until == null) {
			locks.remove(dim);
		} else {
			locks.put(dim, until);
		}
		setDirty();
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		ListTag b = new ListTag();
		borders.forEach((dim, border) -> {
			CompoundTag t = new CompoundTag();
			t.putString("dim", dim.toString());
			t.putDouble("x", border.centerX());
			t.putDouble("z", border.centerZ());
			t.putDouble("size", border.size());
			b.add(t);
		});
		tag.put("borders", b);
		ListTag l = new ListTag();
		locks.forEach((dim, until) -> {
			CompoundTag t = new CompoundTag();
			t.putString("dim", dim.toString());
			t.putLong("until", until);
			l.add(t);
		});
		tag.put("locks", l);
		return tag;
	}

	private static ServerRulesData load(CompoundTag tag, HolderLookup.Provider registries) {
		ServerRulesData d = new ServerRulesData();
		for (Tag x : tag.getList("borders", Tag.TAG_COMPOUND)) {
			CompoundTag t = (CompoundTag) x;
			ResourceLocation dim = ResourceLocation.tryParse(t.getString("dim"));
			if (dim != null && t.getDouble("size") >= 1) {
				d.borders.put(dim, new Border(t.getDouble("x"), t.getDouble("z"), t.getDouble("size")));
			}
		}
		for (Tag x : tag.getList("locks", Tag.TAG_COMPOUND)) {
			CompoundTag t = (CompoundTag) x;
			ResourceLocation dim = ResourceLocation.tryParse(t.getString("dim"));
			if (dim != null) {
				d.locks.put(dim, t.getLong("until"));
			}
		}
		return d;
	}
}
