package com.projecthero.mod.leviathan;

import java.util.List;

import com.projecthero.mod.leviathan.block.LeviathanBlocks;
import com.projecthero.mod.leviathan.block.ReliquarySealBlock;
import com.projecthero.mod.leviathan.entity.BoneLeviathanBoss;
import com.projecthero.mod.loot.HeroVault;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * v0.18.7: Leviathan's Graveyard's progress events, all static and stateless (cleared graveyards live in
 * {@link LeviathanState}).
 * <ul>
 * <li>{@link #openSecret}: the Litany puzzle is solved -- the bone seals over the skull's secret chamber crumble.</li>
 * <li>{@link #bossDefeated}: the Bone Leviathan fell -- cleared for good, every Reliquary Seal becomes a Tier 4 Hero
 * Vault; title + chat within 64.</li>
 * <li>{@link #pokeSeal}: a sealed reliquary used while no Leviathan is near opens anyway (never stuck).</li>
 * </ul>
 */
public final class LeviathanClearing {
	public static final int SECRET_SEARCH = 14;
	public static final int VAULT_SEARCH = 28;
	public static final double GUARDIAN_SEARCH = 96.0;

	private LeviathanClearing() {
	}

	/** The Litany is complete at {@code pos}: every bone seal within {@link #SECRET_SEARCH} crumbles. Returns how many. */
	public static int openSecret(ServerLevel level, BlockPos pos) {
		int n = 0;
		for (BlockPos p : BlockPos.betweenClosed(pos.offset(-SECRET_SEARCH, -6, -SECRET_SEARCH), pos.offset(SECRET_SEARCH, 10, SECRET_SEARCH))) {
			if (level.getBlockState(p).is(LeviathanBlocks.BONE_SEAL)) {
				BlockPos at = p.immutable();
				level.destroyBlock(at, false);
				BlockState below = level.getBlockState(at.below());
				// a hatch over a ladder: the ladder runs on up through it
				level.setBlock(at, below.is(Blocks.LADDER) ? below : Blocks.AIR.defaultBlockState(), 3);
				level.sendParticles(ParticleTypes.GLOW, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 12, 0.4, 0.4, 0.4, 0.02);
				n++;
			}
		}
		level.playSound(null, pos, SoundEvents.CONDUIT_ACTIVATE, SoundSource.BLOCKS, 2.0f, 0.8f);
		Component msg = Component.translatable("projecthero.leviathan.litany.solved").withStyle(s -> s.withColor(LeviathanMod.COLOUR));
		for (ServerPlayer p : playersNear(level, pos, 32)) {
			p.displayClientMessage(msg, false);
		}
		return n;
	}

	/** The Bone Leviathan, bound to {@code home}, has died. */
	public static void bossDefeated(ServerLevel level, BlockPos home) {
		boolean first = LeviathanState.get(level).markCleared(home, level.getGameTime());
		int opened = unsealVaults(level, home);
		if (!first) {
			return;
		}
		level.playSound(null, home, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.2f, 1.0f);
		Component title = Component.translatable("projecthero.leviathan.cleared.title").withStyle(s -> s.withColor(LeviathanMod.COLOUR));
		Component sub = Component.translatable("projecthero.leviathan.cleared.sub").withStyle(ChatFormatting.GRAY);
		for (ServerPlayer p : playersNear(level, home, 64)) {
			com.projecthero.mod.thoracquire.Valor.add(p, com.projecthero.mod.thoracquire.Valor.Source.CLEARED);
			p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 70, 20));
			p.connection.send(new ClientboundSetTitleTextPacket(title));
			p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
			p.displayClientMessage(Component.translatable("projecthero.leviathan.cleared.chat").withStyle(s -> s.withColor(LeviathanMod.COLOUR)), false);
			if (opened > 0) {
				p.displayClientMessage(Component.translatable("projecthero.leviathan.cleared.vaults", opened).withStyle(ChatFormatting.AQUA), false);
			}
		}
	}

	/** Every Reliquary Seal near {@code home} becomes an open Tier 4 Hero Vault. Returns how many. */
	public static int unsealVaults(ServerLevel level, BlockPos home) {
		int n = 0;
		for (BlockPos m : BlockPos.betweenClosed(home.offset(-VAULT_SEARCH, -8, -VAULT_SEARCH), home.offset(VAULT_SEARCH, 12, VAULT_SEARCH))) {
			BlockState s = level.getBlockState(m);
			if (s.is(LeviathanBlocks.RELIQUARY_SEAL)) {
				BlockPos at = m.immutable();
				HeroVault.place(level, at, 4, s.getValue(ReliquarySealBlock.FACING));
				level.sendParticles(ParticleTypes.GLOW, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 30, 0.5, 0.5, 0.5, 0.05);
				level.playSound(null, at, SoundEvents.VAULT_OPEN_SHUTTER, SoundSource.BLOCKS, 1.5f, 0.8f);
				n++;
			}
		}
		return n;
	}

	/** Someone used a Reliquary Seal: say what guards it, or open them if the Leviathan is gone or beaten. */
	public static void pokeSeal(ServerLevel level, BlockPos pos, Player player) {
		BoneLeviathanBoss boss = guardianNear(level, pos);
		if (boss == null) {
			LeviathanState state = LeviathanState.get(level);
			LeviathanState.Entry e = state.clearedNear(pos, VAULT_SEARCH + 8);
			BlockPos home = e != null ? e.anchor : pos;
			if (e == null) {
				state.markCleared(pos, level.getGameTime()); // the Leviathan vanished without dying: give up on it
			}
			unsealVaults(level, home);
			return;
		}
		player.displayClientMessage(Component.translatable("block.projecthero.reliquary_seal.locked").withStyle(s -> s.withColor(LeviathanMod.COLOUR)), true);
	}

	public static BoneLeviathanBoss guardianNear(ServerLevel level, BlockPos pos) {
		List<BoneLeviathanBoss> list = level.getEntitiesOfClass(BoneLeviathanBoss.class, new AABB(pos).inflate(GUARDIAN_SEARCH), BoneLeviathanBoss::isAlive);
		return list.isEmpty() ? null : list.get(0);
	}

	public static List<ServerPlayer> playersNear(ServerLevel level, BlockPos pos, double radius) {
		return level.getPlayers(p -> p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= radius * radius);
	}
}
