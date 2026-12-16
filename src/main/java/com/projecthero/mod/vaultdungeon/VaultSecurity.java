package com.projecthero.mod.vaultdungeon;

import java.util.List;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.alarm.GuardedPlaces;
import com.projecthero.mod.vaultdungeon.block.VaultBarrierBlock;
import com.projecthero.mod.vaultdungeon.block.VaultBlocks;
import com.projecthero.mod.vaultdungeon.block.VaultBreakerBlock;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * v0.17.7: The Vault's security systems on the two new floors, and its alarm profile.
 * <ul>
 * <li><b>The cell-block power</b> -- {@link #shutDown}: the Control Room breaker cuts it for good. Every blue
 * {@link VaultBarrierBlock.Kind#POWER} field within {@link #POWER_REACH} drops (the stair down to the Warden's Level
 * opens, and so do the Maximum Security pods: their inmates come out fighting),.</li>
 * <li><b>The Riot Captain's lock</b> -- {@link #captainDown}: the red {@link VaultBarrierBlock.Kind#CAPTAIN} fields
 * within {@link #CAPTAIN_REACH} of his post drop when he dies.</li>
 * </ul>
 * v0.18.7: no alarm (the Vault used to be an alarm zone); {@link #PROFILE} only names its Keycard.
 * No static per-world state.
 */
public final class VaultSecurity {
	public static final String PROFILE = "the_vault";
	/** Pod inmates (behind the blue fields in the Maximum Security hall). */
	public static final String POD_TAG = "projecthero.vault_pod";
	public static final int POWER_REACH = 34;
	public static final int CAPTAIN_REACH = 30;

	private VaultSecurity() {
	}

	/** Registers The Vault as a guarded place (its Keycard's name; from {@link VaultDungeonMod#initialize}). */
	public static void registerAlarm() {
		GuardedPlaces.register(PROFILE, 0xC0392B, Component.translatable("structure.projecthero.the_vault"));
		GuardedPlaces.registerStructure(ProjectHeroMod.id("the_vault"), PROFILE);
	}

	/**
	 * Cuts the cell-block power at the breaker {@code breaker}. Returns how many blue field blocks dropped (0 if the
	 * breaker was already off).
	 */
	public static int shutDown(ServerLevel level, BlockPos breaker, Player player) {
		BlockState s = level.getBlockState(breaker);
		if (s.is(VaultBlocks.BREAKER)) {
			if (!s.getValue(VaultBreakerBlock.POWERED)) {
				return 0;
			}
			level.setBlock(breaker, s.setValue(VaultBreakerBlock.POWERED, false), 3);
		}
		int fields = dropFields(level, breaker, POWER_REACH, 8, VaultBarrierBlock.Kind.POWER);
		// the pods are open: their inmates come out
		List<ServerPlayer> players = VaultClearing.playersNear(level, breaker, 48);
		for (Mob m : level.getEntitiesOfClass(Mob.class, new AABB(breaker).inflate(POWER_REACH, 10, POWER_REACH), m -> m.getTags().contains(POD_TAG))) {
			m.restrictTo(m.blockPosition(), 24);
			if (!players.isEmpty()) {
				m.setTarget(nearest(m, players));
			}
		}
		level.playSound(null, breaker, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 2.0f, 0.5f);
		level.playSound(null, breaker, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 0.6f, 1.8f);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, breaker.getX() + 0.5, breaker.getY() + 0.8, breaker.getZ() + 0.5, 40, 0.5, 0.5, 0.5, 0.3);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, breaker.getX() + 0.5, breaker.getY() + 1.0, breaker.getZ() + 0.5, 10, 0.3, 0.3, 0.3, 0.02);
		Component msg = Component.translatable("projecthero.vault.power_down").withStyle(ChatFormatting.GOLD);
		for (ServerPlayer p : players) {
			p.displayClientMessage(msg, false);
		}
		ProjectHeroMod.LOGGER.debug("Vault power down at {}: {} field blocks", breaker, fields);
		return fields;
	}

	/** The Riot Captain died at his post {@code home}: his red fields drop. Returns how many blocks dropped. */
	public static int captainDown(ServerLevel level, BlockPos home) {
		int n = dropFields(level, home, CAPTAIN_REACH, 8, VaultBarrierBlock.Kind.CAPTAIN);
		if (n > 0) {
			level.playSound(null, home, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 2.0f, 1.2f);
			Component msg = Component.translatable("projecthero.vault.captain_down").withStyle(ChatFormatting.GOLD);
			for (ServerPlayer p : VaultClearing.playersNear(level, home, 48)) {
				p.displayClientMessage(msg, false);
			}
		}
		return n;
	}

	/** Removes every field of {@code kind} within {@code r} (horizontal) / {@code dy} (vertical) of {@code centre}. */
	public static int dropFields(ServerLevel level, BlockPos centre, int r, int dy, VaultBarrierBlock.Kind kind) {
		int n = 0;
		for (BlockPos p : BlockPos.betweenClosed(centre.offset(-r, -dy, -r), centre.offset(r, dy, r))) {
			BlockState s = level.getBlockState(p);
			if (s.is(VaultBlocks.BARRIER) && s.getValue(VaultBarrierBlock.KIND) == kind) {
				level.removeBlock(p, false);
				if (n % 3 == 0) {
					level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 4, 0.3, 0.3, 0.3, 0.05);
				}
				n++;
			}
		}
		return n;
	}

	private static ServerPlayer nearest(Mob m, List<ServerPlayer> players) {
		ServerPlayer best = null;
		double bd = Double.MAX_VALUE;
		for (ServerPlayer p : players) {
			if (p.isCreative() || p.isSpectator()) {
				continue;
			}
			double d = p.distanceToSqr(m);
			if (d < bd) {
				bd = d;
				best = p;
			}
		}
		return best;
	}
}
