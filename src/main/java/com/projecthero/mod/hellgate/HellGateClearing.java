package com.projecthero.mod.hellgate;

import java.util.List;

import com.projecthero.mod.hellgate.block.HellGateBlocks;
import com.projecthero.mod.hellgate.block.HellVaultSealBlock;
import com.projecthero.mod.hellgate.block.InfernalContractBlock;
import com.projecthero.mod.hellgate.block.InfernalGateBlock;
import com.projecthero.mod.hellgate.entity.MephistoBoss;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: the Hell Gate's progress events, all static and stateless.
 * <ul>
 * <li>{@link #contractBurned}: a contract burned in the Hall of Contracts -- a wrong one resets the hall and burns the player;
 * once every expired one is ash (and no owed one), the {@code THRONE} gate opens.</li>
 * <li>{@link #lordDefeated}: Mephisto fell -- the {@code VAULT} gate opens, every Sealed Infernal Hoard near him becomes a Tier 4
 * Hero Vault; title + chat within 64.</li>
 * <li>{@link #pokeSeal}: a sealed hoard used while no Mephisto is near opens anyway (never stuck).</li>
 * </ul>
 */
public final class HellGateClearing {
	public static final int CONTRACT_SEARCH = 24; // the hall's contracts sit 18 apart across it: reach all six from any one
	public static final int GATE_SEARCH = 24;
	public static final int VAULT_SEARCH = 24;
	public static final double LORD_SEARCH = 96.0;
	public static final float WRONG_BURN_DAMAGE = 6f;
	public static final int COLOUR = 0xFF5A1E;

	private HellGateClearing() {
	}

	/** The contract at {@code pos} just burned. Returns true if that opened the throne door. */
	public static boolean contractBurned(ServerLevel level, BlockPos pos, BlockState state, Player player) {
		if (!state.getValue(InfernalContractBlock.EXPIRED)) {
			// the soul still owes: the Gate wants its due -- every contract in the hall springs back unsigned
			resetContracts(level, pos);
			if (!player.isCreative()) {
				player.hurt(level.damageSources().magic(), WRONG_BURN_DAMAGE);
				player.igniteForSeconds(4);
				Vec3 push = player.position().subtract(Vec3.atCenterOf(pos)).multiply(1, 0, 1).normalize().scale(0.9);
				player.setDeltaMovement(push.x, 0.45, push.z);
				player.hurtMarked = true;
			}
			level.sendParticles(ParticleTypes.FLAME, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 40, 0.6, 0.6, 0.6, 0.08);
			level.playSound(null, pos, SoundEvents.GHAST_SCREAM, SoundSource.HOSTILE, 1.2f, 0.6f);
			for (ServerPlayer p : playersNear(level, pos, 32)) {
				p.displayClientMessage(Component.translatable("projecthero.hellgate.contract.wrong").withStyle(ChatFormatting.RED), false);
			}
			return false;
		}
		int[] left = count(level, pos);
		if (left[0] > 0) {
			Component msg = Component.translatable("projecthero.hellgate.contract.right", left[0]).withStyle(s -> s.withColor(COLOUR));
			for (ServerPlayer p : playersNear(level, pos, 32)) {
				p.displayClientMessage(msg, true);
			}
			return false;
		}
		int n = InfernalGateBlock.open(level, pos, InfernalGateBlock.Group.THRONE, GATE_SEARCH);
		Component msg = Component.translatable("projecthero.hellgate.contract.done").withStyle(s -> s.withColor(COLOUR).withBold(true));
		for (ServerPlayer p : playersNear(level, pos, 48)) {
			p.displayClientMessage(msg, false);
		}
		return n > 0;
	}

	/** {expired contracts not yet burned, owed contracts burned} around {@code pos}. */
	public static int[] count(ServerLevel level, BlockPos pos) {
		int due = 0;
		int wrong = 0;
		for (BlockPos p : BlockPos.betweenClosed(pos.offset(-CONTRACT_SEARCH, -4, -CONTRACT_SEARCH), pos.offset(CONTRACT_SEARCH, 4, CONTRACT_SEARCH))) {
			BlockState s = level.getBlockState(p);
			if (s.is(HellGateBlocks.CONTRACT)) {
				boolean burned = s.getValue(InfernalContractBlock.STAGE) == InfernalContractBlock.BURNED;
				if (s.getValue(InfernalContractBlock.EXPIRED) && !burned) {
					due++;
				} else if (!s.getValue(InfernalContractBlock.EXPIRED) && burned) {
					wrong++;
				}
			}
		}
		return new int[] { due, wrong };
	}

	/** Every contract near {@code pos} goes back to unsigned. */
	public static int resetContracts(ServerLevel level, BlockPos pos) {
		int n = 0;
		for (BlockPos p : BlockPos.betweenClosed(pos.offset(-CONTRACT_SEARCH, -4, -CONTRACT_SEARCH), pos.offset(CONTRACT_SEARCH, 4, CONTRACT_SEARCH))) {
			BlockState s = level.getBlockState(p);
			if (s.is(HellGateBlocks.CONTRACT) && s.getValue(InfernalContractBlock.STAGE) != InfernalContractBlock.UNSIGNED) {
				level.setBlock(p, s.setValue(InfernalContractBlock.STAGE, InfernalContractBlock.UNSIGNED), 3);
				level.sendParticles(ParticleTypes.SOUL, p.getX() + 0.5, p.getY() + 1.0, p.getZ() + 0.5, 4, 0.2, 0.2, 0.2, 0.02);
				n++;
			}
		}
		return n;
	}

	/** Mephisto, bound to {@code home}, has died (his own drops and the Ghost Riders' Torn Contracts are handled in his death). */
	public static void lordDefeated(ServerLevel level, BlockPos home) {
		InfernalGateBlock.open(level, home, InfernalGateBlock.Group.VAULT, GATE_SEARCH);
		int opened = unsealVaults(level, home);
		level.playSound(null, home, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.2f, 1.0f);
		Component title = Component.translatable("projecthero.hellgate.cleared.title").withStyle(s -> s.withColor(COLOUR).withBold(true));
		Component sub = Component.translatable("projecthero.hellgate.cleared.sub").withStyle(ChatFormatting.GRAY);
		for (ServerPlayer p : playersNear(level, home, 64)) {
			com.projecthero.mod.thoracquire.Valor.add(p, com.projecthero.mod.thoracquire.Valor.Source.CLEARED);
			p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 70, 20));
			p.connection.send(new ClientboundSetTitleTextPacket(title));
			p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
			p.displayClientMessage(Component.translatable("projecthero.hellgate.cleared.chat").withStyle(s -> s.withColor(COLOUR)), false);
			if (opened > 0) {
				p.displayClientMessage(Component.translatable("projecthero.hellgate.cleared.vaults", opened).withStyle(ChatFormatting.AQUA), false);
			}
		}
	}

	/** Every Sealed Infernal Hoard near {@code home} becomes an open Tier 4 Hero Vault. Returns how many. */
	public static int unsealVaults(ServerLevel level, BlockPos home) {
		int n = 0;
		for (BlockPos m : BlockPos.betweenClosed(home.offset(-VAULT_SEARCH, -8, -VAULT_SEARCH), home.offset(VAULT_SEARCH, 8, VAULT_SEARCH))) {
			BlockState s = level.getBlockState(m);
			if (s.is(HellGateBlocks.VAULT_SEAL)) {
				BlockPos at = m.immutable();
				HeroVault.place(level, at, 4, s.getValue(HellVaultSealBlock.FACING));
				level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 30, 0.5, 0.5, 0.5, 0.05);
				level.playSound(null, at, SoundEvents.VAULT_OPEN_SHUTTER, SoundSource.BLOCKS, 1.5f, 0.8f);
				n++;
			}
		}
		return n;
	}

	/** Someone used a sealed hoard: say who guards it, or open them if Mephisto is gone. */
	public static void pokeSeal(ServerLevel level, BlockPos pos, Player player) {
		if (lordNear(level, pos) == null) {
			InfernalGateBlock.open(level, pos, InfernalGateBlock.Group.VAULT, GATE_SEARCH);
			unsealVaults(level, pos);
			return;
		}
		player.displayClientMessage(Component.translatable("block.projecthero.infernal_vault_seal.locked").withStyle(s -> s.withColor(COLOUR)), true);
	}

	public static MephistoBoss lordNear(ServerLevel level, BlockPos pos) {
		List<MephistoBoss> list = level.getEntitiesOfClass(MephistoBoss.class, new AABB(pos).inflate(LORD_SEARCH), MephistoBoss::isAlive);
		return list.isEmpty() ? null : list.get(0);
	}

	public static List<ServerPlayer> playersNear(ServerLevel level, BlockPos pos, double radius) {
		return level.getPlayers(p -> p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= radius * radius);
	}
}
