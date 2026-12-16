package com.projecthero.mod.subpen;

import java.util.List;

import com.projecthero.mod.loot.HeroVault;
import com.projecthero.mod.subpen.block.SubPenBlocks;
import com.projecthero.mod.subpen.block.SubPenSealBlock;
import com.projecthero.mod.subpen.entity.SubCommanderBoss;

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
 * v0.18.7: clearing the Sunken Submarine Pen.
 * <ul>
 * <li>Commander Varga dies -> {@link #bossDefeated}: the pen is cleared for good ({@link SubPenState}), every
 * Commander's Strongbox near his bunker opens into a Tier 3 Hero Vault (per-player loot), title + chat within 64.</li>
 * <li>Someone uses a strongbox while Varga is gone without dying -> {@link #pokeSeal} opens it anyway.</li>
 * </ul>
 * Static methods only, no state.
 */
public final class SubPenClearing {
	public static final int VAULT_SEARCH = 24;
	public static final double GUARDIAN_SEARCH = 96.0;
	public static final int COLOUR = 0x3FB8C8;

	private SubPenClearing() {
	}

	/** Commander Varga, whose bunker centre is {@code home}, has died. */
	public static void bossDefeated(ServerLevel level, BlockPos home) {
		boolean first = SubPenState.get(level).markCleared(home, level.getGameTime());
		int opened = unsealVaults(level, home);
		if (!first) {
			return;
		}
		level.playSound(null, home, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.2f, 1.0f);
		Component title = Component.translatable("projecthero.sub_pen.cleared.title").withStyle(s -> s.withColor(COLOUR).withBold(true));
		Component sub = Component.translatable("projecthero.sub_pen.cleared.sub").withStyle(ChatFormatting.GRAY);
		for (ServerPlayer p : playersNear(level, home, 64)) {
			com.projecthero.mod.thoracquire.Valor.add(p, com.projecthero.mod.thoracquire.Valor.Source.CLEARED);
			p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 70, 20));
			p.connection.send(new ClientboundSetTitleTextPacket(title));
			p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
			p.displayClientMessage(Component.translatable("projecthero.sub_pen.cleared.chat").withStyle(s -> s.withColor(COLOUR)), false);
			if (opened > 0) {
				p.displayClientMessage(Component.translatable("projecthero.sub_pen.cleared.vaults", opened).withStyle(ChatFormatting.AQUA), false);
			}
		}
	}

	/** Every strongbox within reach of {@code home} becomes an open Tier 3 Hero Vault. Returns how many. */
	public static int unsealVaults(ServerLevel level, BlockPos home) {
		int n = 0;
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		for (int dx = -VAULT_SEARCH; dx <= VAULT_SEARCH; dx++) {
			for (int dy = -8; dy <= 8; dy++) {
				for (int dz = -VAULT_SEARCH; dz <= VAULT_SEARCH; dz++) {
					m.set(home.getX() + dx, home.getY() + dy, home.getZ() + dz);
					BlockState s = level.getBlockState(m);
					if (s.is(SubPenBlocks.SEAL)) {
						BlockPos at = m.immutable();
						HeroVault.place(level, at, 3, s.getValue(SubPenSealBlock.FACING));
						level.sendParticles(ParticleTypes.BUBBLE_POP, at.getX() + 0.5, at.getY() + 0.8, at.getZ() + 0.5, 30, 0.5, 0.5, 0.5, 0.05);
						level.sendParticles(ParticleTypes.END_ROD, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 20, 0.5, 0.5, 0.5, 0.05);
						level.playSound(null, at, SoundEvents.VAULT_OPEN_SHUTTER, SoundSource.BLOCKS, 1.5f, 0.8f);
						n++;
					}
				}
			}
		}
		return n;
	}

	/** Someone used the strongbox at {@code pos}: say who guards it, or open it if Varga is gone or beaten. */
	public static void pokeSeal(ServerLevel level, BlockPos pos, Player player) {
		SubCommanderBoss boss = guardianNear(level, pos);
		if (boss == null) {
			BlockPos home = pos;
			SubPenState state = SubPenState.get(level);
			SubPenState.Entry e = state.clearedNear(pos, VAULT_SEARCH + 8);
			if (e != null) {
				home = e.anchor;
			} else {
				state.markCleared(pos, level.getGameTime()); // the guardian vanished without dying: give up on him
			}
			unsealVaults(level, home);
			return;
		}
		player.displayClientMessage(Component.translatable("block.projecthero.sub_pen_seal.locked").withStyle(s -> s.withColor(COLOUR)), true);
	}

	public static SubCommanderBoss guardianNear(ServerLevel level, BlockPos pos) {
		List<SubCommanderBoss> list = level.getEntitiesOfClass(SubCommanderBoss.class, new AABB(pos).inflate(GUARDIAN_SEARCH), SubCommanderBoss::isAlive);
		return list.isEmpty() ? null : list.get(0);
	}

	public static List<ServerPlayer> playersNear(ServerLevel level, BlockPos pos, double radius) {
		return level.getPlayers(p -> p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= radius * radius);
	}
}
