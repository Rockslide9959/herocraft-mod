package com.projecthero.mod.space.viltrum;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import com.mojang.serialization.Codec;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.squad.Squad;
import com.projecthero.mod.squad.SquadManager;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * v0.18.7 Planet Viltrum: who knows the way. Viltrum shows in the rocket's flight computer as "Unknown coordinates" and its sky
 * refuses landings until it is unlocked (the Viltrum Star Chart).
 *
 * <p>The truth is the player's {@link #UNLOCKED} attachment (saved, kept through death, synced to its owner so the rocket screen
 * knows). A squad shares it: unlocking adds the squad to {@link Data}, every online member gets the attachment at once, and a
 * member who was offline or joins later gets it on their next check ({@link #reconcile}, every 5 s). Leaving the squad keeps it.
 */
public final class ViltrumUnlock {
	public static final AttachmentType<Boolean> UNLOCKED = AttachmentRegistry.create(ProjectHeroMod.id("viltrum_unlocked"),
			b -> b.persistent(Codec.BOOL).copyOnDeath().syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.targetOnly()));

	private ViltrumUnlock() {
	}

	/** Server: whether {@code p} (or their squad) has unlocked Viltrum. Operators in creative count too. */
	public static boolean isUnlocked(ServerPlayer p) {
		if (com.projecthero.mod.viltrumite.ViltrumiteMod.held()) {
			return false; // v0.18.7: Planet Viltrum is held back from the public release (ReleaseGate)
		}
		if (Boolean.TRUE.equals(p.getAttached(UNLOCKED))) {
			return true;
		}
		Squad s = SquadManager.get(p.server).squadOf(p.getUUID());
		return s != null && Data.get(p.server).squads.contains(s.id());
	}

	/** Client or server: the synced flag only (the client's rocket screen). */
	public static boolean known(Player p) {
		return !com.projecthero.mod.viltrumite.ViltrumiteMod.held() && Boolean.TRUE.equals(p.getAttached(UNLOCKED));
	}

	/**
	 * Unlocks Viltrum for {@code p} and their whole squad. Returns how many players newly got it (0 = everyone already had it).
	 */
	public static int unlock(ServerPlayer p) {
		if (com.projecthero.mod.viltrumite.ViltrumiteMod.held()) {
			return 0; // v0.18.7: held back from the public release
		}
		int fresh = give(p) ? 1 : 0;
		Squad s = SquadManager.get(p.server).squadOf(p.getUUID());
		if (s != null) {
			Data d = Data.get(p.server);
			if (d.squads.add(s.id())) {
				d.setDirty();
			}
			for (UUID id : s.members()) {
				ServerPlayer m = p.server.getPlayerList().getPlayer(id);
				if (m != null && m != p && give(m)) {
					fresh++;
					m.displayClientMessage(Component.translatable("message.projecthero.viltrum.unlocked_by", p.getDisplayName())
							.withStyle(ChatFormatting.GOLD), false);
				}
			}
		}
		return fresh;
	}

	/** Op command / tests: forgets it for {@code p} and their squad. */
	public static void lock(ServerPlayer p) {
		p.removeAttached(UNLOCKED);
		Squad s = SquadManager.get(p.server).squadOf(p.getUUID());
		if (s != null && Data.get(p.server).squads.remove(s.id())) {
			Data.get(p.server).setDirty();
		}
	}

	private static boolean give(ServerPlayer p) {
		if (Boolean.TRUE.equals(p.getAttached(UNLOCKED))) {
			return false;
		}
		p.setAttached(UNLOCKED, true);
		return true;
	}

	/** Every 5 s per player: a squad's unlock reaches members who were offline or joined since. */
	public static void reconcile(ServerPlayer p) {
		if (!known(p) && isUnlocked(p)) {
			p.setAttached(UNLOCKED, true);
			p.displayClientMessage(Component.translatable("message.projecthero.viltrum.unlocked_squad").withStyle(ChatFormatting.GOLD), false);
		}
	}

	/** The squads that know the way (saved in the Overworld's data). */
	public static final class Data extends SavedData {
		final Set<UUID> squads = new HashSet<>();

		private static final Factory<Data> FACTORY = new Factory<>(Data::new, Data::load, null);

		public static Data get(MinecraftServer server) {
			return server.overworld().getDataStorage().computeIfAbsent(FACTORY, "projecthero_viltrum");
		}

		private static Data load(CompoundTag tag, HolderLookup.Provider lookup) {
			Data d = new Data();
			ListTag list = tag.getList("Squads", Tag.TAG_INT_ARRAY);
			for (int i = 0; i < list.size(); i++) {
				d.squads.add(NbtUtils.loadUUID(list.get(i)));
			}
			return d;
		}

		@Override
		public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
			ListTag list = new ListTag();
			for (UUID id : squads) {
				list.add(NbtUtils.createUUID(id));
			}
			tag.put("Squads", list);
			return tag;
		}

		public boolean has(UUID squad) {
			return squads.contains(squad);
		}
	}
}
