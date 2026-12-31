package com.projecthero.mod.ironman.extremis;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * v0.18.11: where the suits are that are no Sentry Mode suits: a Mk I to V left standing ({@code crate.StandingSuitEntity}), and one that is being
 * carried ({@link SuitCarrierEntity}). Notes only, never the pieces; so that they can be found and called also when their land isn't loaded.
 */
public final class SuitSpots extends SavedData {
	private static final String FILE_ID = ProjectHeroMod.MOD_ID + "_suit_spots";

	/** {@code carried}: on its way, {@code dock} = to that platform, else to its owner. Charge and integrity in percent. */
	public record Spot(UUID entity, UUID owner, String suitId, GlobalPos at, int charge, int integrity, boolean carried, Optional<BlockPos> dock) {
		static final Codec<Spot> CODEC = RecordCodecBuilder.create(i -> i.group(UUIDUtil.CODEC.fieldOf("entity").forGetter(Spot::entity),
				UUIDUtil.CODEC.fieldOf("owner").forGetter(Spot::owner), Codec.STRING.fieldOf("suit").forGetter(Spot::suitId), GlobalPos.CODEC.fieldOf("at").forGetter(Spot::at),
				Codec.INT.fieldOf("charge").forGetter(Spot::charge), Codec.INT.fieldOf("integrity").forGetter(Spot::integrity),
				Codec.BOOL.fieldOf("carried").forGetter(Spot::carried), BlockPos.CODEC.optionalFieldOf("dock").forGetter(Spot::dock)).apply(i, Spot::new));
	}

	private final Map<UUID, Spot> all = new HashMap<>();

	public static SuitSpots get(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(SuitSpots::new, SuitSpots::load, null), FILE_ID);
	}

	private static SuitSpots load(CompoundTag tag, HolderLookup.Provider registries) {
		SuitSpots s = new SuitSpots();
		Spot.CODEC.listOf().parse(NbtOps.INSTANCE, tag.get("Spots")).resultOrPartial(ProjectHeroMod.LOGGER::warn).ifPresent(l -> l.forEach(x -> s.all.put(x.entity(), x)));
		return s;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		Spot.CODEC.listOf().encodeStart(NbtOps.INSTANCE, List.copyOf(all.values())).resultOrPartial(ProjectHeroMod.LOGGER::warn).ifPresent(t -> tag.put("Spots", t));
		return tag;
	}

	public void put(Spot s) {
		if (!s.equals(all.put(s.entity(), s))) {
			setDirty();
		}
	}

	public void remove(UUID entity) {
		if (all.remove(entity) != null) {
			setDirty();
		}
	}

	public List<Spot> of(UUID owner) {
		return all.values().stream().filter(s -> s.owner().equals(owner)).toList();
	}

	/** The platforms something is being carried to. */
	public Set<BlockPos> docks(ServerLevel level) {
		Set<BlockPos> out = new HashSet<>();
		for (Spot s : all.values()) {
			if (s.at().dimension() == level.dimension()) {
				s.dock().ifPresent(out::add);
			}
		}
		return out;
	}
}
