package com.projecthero.mod.gambit;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.gambit.data.GambitAttachments;

import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * v0.18.2: Royal Flush opens for everyone who took part in beating Master Mold (the Sentinel Purge calls {@link #masterMoldBeaten}),
 * Gambit or not, alive or down, and it stays open for good. Anyone offline at that moment is written down and gets it when they join.
 */
public final class GambitRoyalFlush {
	private GambitRoyalFlush() {
	}

	/** Client-safe for the local player. */
	public static boolean unlocked(Player p) {
		return p.getAttachedOrElse(GambitAttachments.ROYAL_FLUSH, false);
	}

	public static void masterMoldBeaten(MinecraftServer server, Collection<UUID> fighters) {
		for (UUID id : fighters) {
			ServerPlayer p = server.getPlayerList().getPlayer(id);
			if (p != null) {
				unlock(p);
			} else {
				Pending data = pending(server);
				if (data.ids.add(id)) {
					data.setDirty();
				}
			}
		}
	}

	/** False if it was open already. Tells them only if they are Gambit now (the others read it when they become him). */
	public static boolean unlock(ServerPlayer p) {
		if (unlocked(p)) {
			return false;
		}
		p.setAttached(GambitAttachments.ROYAL_FLUSH, true);
		if (Gambit.hasPower(p)) {
			p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(
					Component.translatable("message.projecthero.gambit.royal_unlocked").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)));
			p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(
					Component.translatable("message.projecthero.gambit.royal_unlocked.sub").withStyle(ChatFormatting.GRAY)));
			Gambit.sound(p, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1.1f);
			Gambit.sound(p, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.0f, 1.4f);
			GambitMoves.flare(p, 10, true);
			p.serverLevel().sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1.2, p.getZ(), 16, 0.5, 0.6, 0.5, 0.06);
		}
		return true;
	}

	static void onJoin(ServerPlayer p) {
		Pending data = pending(p.server);
		if (data.ids.remove(p.getUUID())) {
			data.setDirty();
			unlock(p);
		}
	}

	private static Pending pending(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Pending::new, Pending::load, null), "projecthero_royal_flush");
	}

	private static final class Pending extends SavedData {
		final Set<UUID> ids = new HashSet<>();

		static Pending load(CompoundTag tag, HolderLookup.Provider registries) {
			Pending p = new Pending();
			for (Tag t : tag.getList("players", Tag.TAG_INT_ARRAY)) {
				p.ids.add(NbtUtils.loadUUID(t));
			}
			return p;
		}

		@Override
		public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
			ListTag list = new ListTag();
			ids.forEach(id -> list.add(NbtUtils.createUUID(id)));
			tag.put("players", list);
			return tag;
		}
	}
}
