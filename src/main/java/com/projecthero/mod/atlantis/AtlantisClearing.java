package com.projecthero.mod.atlantis;

import java.util.List;

import com.projecthero.mod.atlantis.block.AtlanteanGateBlock;
import com.projecthero.mod.atlantis.block.AtlanteanVaultSealBlock;
import com.projecthero.mod.atlantis.block.AtlantisBlocks;
import com.projecthero.mod.atlantis.block.MaelstromHeartBlockEntity;
import com.projecthero.mod.atlantis.entity.CharybdisBoss;
import com.projecthero.mod.atlantis.worldgen.AtlantisPiece;
import com.projecthero.mod.loot.HeroVault;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * v0.18.7: the Sunken City's progress events, all static and stateless (cleared cities live in {@link AtlantisState}).
 * <ul>
 * <li>{@link #tidesTurned}: the three tide valves match their towers -- the Hall of Tides' floodgate into the palace opens.</li>
 * <li>{@link #bossDefeated}: Charybdis fell -- cleared for good, the treasury floodgate opens and every sealed Atlantean Vault
 * becomes a Tier 4 Hero Vault; title + chat within 64.</li>
 * <li>{@link #pokeSeal}: a sealed vault used while no Charybdis is near opens anyway (never stuck) -- unless the city's Ritual of the
 * Maw is still waiting for someone to face it (v0.18.7 rework: Charybdis isn't there until the ritual calls her up).</li>
 * </ul>
 */
public final class AtlantisClearing {
	public static final int GATE_SEARCH = 24;
	public static final int VAULT_SEARCH = 24;
	public static final double BOSS_SEARCH = 128.0;

	private AtlantisClearing() {
	}

	/** The valves near {@code pos} all match: open the tides floodgate. Returns whether any gate block opened. */
	public static boolean tidesTurned(ServerLevel level, BlockPos pos) {
		int n = AtlanteanGateBlock.open(level, pos, AtlanteanGateBlock.Group.TIDES, GATE_SEARCH);
		if (n > 0) {
			Component msg = Component.translatable("projecthero.atlantis.tides_turned").withStyle(c -> c.withColor(AtlantisMod.COLOUR).withBold(true));
			for (ServerPlayer p : playersNear(level, pos, 48)) {
				p.displayClientMessage(msg, false);
			}
		}
		return n > 0;
	}

	/** Charybdis, whose lair is {@code home}, has died. */
	public static void bossDefeated(ServerLevel level, BlockPos home) {
		boolean first = AtlantisState.get(level).markCleared(home, level.getGameTime());
		AtlanteanGateBlock.open(level, home, AtlanteanGateBlock.Group.VAULT, GATE_SEARCH);
		int opened = unsealVaults(level, home);
		if (!first) {
			return;
		}
		level.playSound(null, home, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.2f, 1.0f);
		Component title = Component.translatable("projecthero.atlantis.cleared.title").withStyle(s -> s.withColor(AtlantisMod.COLOUR).withBold(true));
		Component sub = Component.translatable("projecthero.atlantis.cleared.sub").withStyle(ChatFormatting.GRAY);
		for (ServerPlayer p : playersNear(level, home, 64)) {
			p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 70, 20));
			p.connection.send(new ClientboundSetTitleTextPacket(title));
			p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
			p.displayClientMessage(Component.translatable("projecthero.atlantis.cleared.chat").withStyle(s -> s.withColor(AtlantisMod.COLOUR)), false);
			if (opened > 0) {
				p.displayClientMessage(Component.translatable("projecthero.atlantis.cleared.vaults", opened).withStyle(ChatFormatting.AQUA), false);
			}
		}
	}

	/** Every sealed Atlantean Vault near {@code home} becomes an open Tier 4 Hero Vault. Returns how many. */
	public static int unsealVaults(ServerLevel level, BlockPos home) {
		int n = 0;
		for (BlockPos m : BlockPos.betweenClosed(home.offset(-VAULT_SEARCH, -8, -VAULT_SEARCH), home.offset(VAULT_SEARCH, 8, VAULT_SEARCH))) {
			BlockState s = level.getBlockState(m);
			if (s.is(AtlantisBlocks.VAULT_SEAL)) {
				BlockPos at = m.immutable();
				HeroVault.place(level, at, 4, s.getValue(AtlanteanVaultSealBlock.FACING));
				level.sendParticles(ParticleTypes.END_ROD, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 30, 0.5, 0.5, 0.5, 0.05);
				level.playSound(null, at, SoundEvents.VAULT_OPEN_SHUTTER, SoundSource.BLOCKS, 1.5f, 0.8f);
				n++;
			}
		}
		return n;
	}

	/** Someone used a sealed vault: say what guards it, or open them if Charybdis is gone or beaten. */
	public static void pokeSeal(ServerLevel level, BlockPos pos, Player player) {
		CharybdisBoss beast = bossNear(level, pos);
		if (beast == null && ritualPending(level, pos)) {
			player.displayClientMessage(Component.translatable("block.projecthero.atlantean_vault_seal.ritual").withStyle(s -> s.withColor(AtlantisMod.COLOUR)), true);
			return;
		}
		if (beast == null) {
			AtlantisState state = AtlantisState.get(level);
			AtlantisState.Entry e = state.clearedNear(pos, VAULT_SEARCH + 8);
			BlockPos home = e != null ? e.anchor : pos;
			if (e == null) {
				state.markCleared(pos, level.getGameTime()); // the beast vanished without dying: give up on it
			}
			AtlanteanGateBlock.open(level, home, AtlanteanGateBlock.Group.VAULT, GATE_SEARCH);
			unsealVaults(level, home);
			return;
		}
		player.displayClientMessage(Component.translatable("block.projecthero.atlantean_vault_seal.locked").withStyle(s -> s.withColor(AtlantisMod.COLOUR)), true);
	}

	/** The Sunken City piece that holds {@code pos}, or null (a city built by hand, a gametest's). */
	public static AtlantisPiece pieceAt(ServerLevel level, BlockPos pos) {
		Structure city = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(com.projecthero.mod.ProjectHeroMod.id("sunken_city"));
		if (city == null) {
			return null;
		}
		StructureStart start = level.structureManager().getStructureWithPieceAt(pos, city);
		if (start == null || !start.isValid()) {
			return null;
		}
		for (StructurePiece p : start.getPieces()) {
			if (p instanceof AtlantisPiece a) {
				return a;
			}
		}
		return null;
	}

	/** The city at {@code pos} has a Maelstrom Heart whose beast hasn't been beaten yet (or it can't be seen from here). */
	public static boolean ritualPending(ServerLevel level, BlockPos pos) {
		AtlantisPiece piece = pieceAt(level, pos);
		if (piece == null) {
			return false;
		}
		if (AtlantisState.get(level).cleared(piece.bossHome())) {
			return false;
		}
		BlockPos heart = piece.heart();
		if (!level.isLoaded(heart)) {
			return true;
		}
		return level.getBlockEntity(heart) instanceof MaelstromHeartBlockEntity be && be.phase() != MaelstromHeartBlockEntity.Phase.SLAIN;
	}

	public static CharybdisBoss bossNear(ServerLevel level, BlockPos pos) {
		List<CharybdisBoss> list = level.getEntitiesOfClass(CharybdisBoss.class, new AABB(pos).inflate(BOSS_SEARCH), CharybdisBoss::isAlive);
		return list.isEmpty() ? null : list.get(0);
	}

	public static List<ServerPlayer> playersNear(ServerLevel level, BlockPos pos, double radius) {
		return level.getPlayers(p -> p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= radius * radius);
	}
}
