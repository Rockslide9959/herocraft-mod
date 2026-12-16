package com.projecthero.mod.abyssalrig;

import java.util.List;

import com.projecthero.mod.abyssalrig.block.RigBlocks;
import com.projecthero.mod.abyssalrig.block.RigVaultSealBlock;
import com.projecthero.mod.abyssalrig.entity.DoctorBenthosBoss;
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

/**
 * v0.18.7 Abyssal Research Rig: what happens when Doctor Benthos falls -- every sealed Specimen Vault near his home
 * becomes a Tier 4 Hero Vault, a title for everyone within 64. Stateless (the vaults themselves remember who looted).
 */
public final class RigClearing {
	public static final int VAULT_SEARCH = 24;
	public static final double BOSS_SEARCH = 96.0;

	private RigClearing() {
	}

	/** Doctor Benthos, bound to {@code home}, has died. */
	public static void bossDefeated(ServerLevel level, BlockPos home) {
		int opened = unsealVaults(level, home);
		level.playSound(null, home, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.2f, 1.0f);
		Component title = Component.translatable("projecthero.abyssal_rig.cleared.title").withStyle(s -> s.withColor(RigPressure.COLOUR).withBold(true));
		Component sub = Component.translatable("projecthero.abyssal_rig.cleared.sub").withStyle(ChatFormatting.GRAY);
		for (ServerPlayer p : playersNear(level, home, 64)) {
			p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 70, 20));
			p.connection.send(new ClientboundSetTitleTextPacket(title));
			p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
			if (opened > 0) {
				p.displayClientMessage(Component.translatable("projecthero.abyssal_rig.cleared.vaults", opened).withStyle(ChatFormatting.AQUA), false);
			}
		}
	}

	/** Every sealed Specimen Vault near {@code home} becomes an open Tier 4 Hero Vault. Returns how many. */
	public static int unsealVaults(ServerLevel level, BlockPos home) {
		int n = 0;
		for (BlockPos m : BlockPos.betweenClosed(home.offset(-VAULT_SEARCH, -8, -VAULT_SEARCH), home.offset(VAULT_SEARCH, 8, VAULT_SEARCH))) {
			BlockState s = level.getBlockState(m);
			if (s.is(RigBlocks.VAULT_SEAL)) {
				BlockPos at = m.immutable();
				HeroVault.place(level, at, 4, s.getValue(RigVaultSealBlock.FACING));
				level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 30, 0.5, 0.5, 0.5, 0.1);
				level.sendParticles(ParticleTypes.END_ROD, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 20, 0.5, 0.5, 0.5, 0.05);
				level.playSound(null, at, SoundEvents.VAULT_OPEN_SHUTTER, SoundSource.BLOCKS, 1.5f, 0.8f);
				n++;
			}
		}
		return n;
	}

	/** Someone used a sealed vault: say who guards it, or open them if Benthos is gone. */
	public static void pokeSeal(ServerLevel level, BlockPos pos, Player player) {
		if (bossNear(level, pos) == null) {
			unsealVaults(level, pos);
			return;
		}
		player.displayClientMessage(Component.translatable("block.projecthero.rig_vault_seal.locked").withStyle(s -> s.withColor(RigPressure.COLOUR)), true);
	}

	public static DoctorBenthosBoss bossNear(ServerLevel level, BlockPos pos) {
		List<DoctorBenthosBoss> list = level.getEntitiesOfClass(DoctorBenthosBoss.class, new AABB(pos).inflate(BOSS_SEARCH), DoctorBenthosBoss::isAlive);
		return list.isEmpty() ? null : list.get(0);
	}

	public static List<ServerPlayer> playersNear(ServerLevel level, BlockPos pos, double radius) {
		return level.getPlayers(p -> p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= radius * radius);
	}
}
