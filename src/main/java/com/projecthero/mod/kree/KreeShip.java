package com.projecthero.mod.kree;

import java.util.List;

import com.projecthero.mod.kree.block.EnergyShieldBlock;
import com.projecthero.mod.kree.block.KreeBlocks;
import com.projecthero.mod.kree.block.KreeVaultSealBlock;
import com.projecthero.mod.kree.block.ShieldGeneratorBlock;
import com.projecthero.mod.kree.block.ShieldGroup;
import com.projecthero.mod.kree.entity.KreeCommanderBoss;
import com.projecthero.mod.loot.HeroVault;
import com.projecthero.mod.space.mob.SpaceBoltEntity;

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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: the Kree Warship's progress events and shared rules, all static and stateless (the ship's state is its blocks:
 * a dropped shield stays dropped, an opened vault stays open).
 * <ul>
 * <li>{@link #generatorDown}: a shield generator was destroyed -- once its group has none left nearby, that group's
 * energy-shield doors drop.</li>
 * <li>{@link #consolePowered}: a power console took a cell -- its group's doors drop.</li>
 * <li>{@link #commanderDefeated}: the commander fell -- the vault shield drops and every sealed strongbox becomes a Tier 4
 * Hero Vault; title + chat within 64.</li>
 * <li>{@link #pokeSeal}: a sealed strongbox used while no commander is near opens anyway (never stuck).</li>
 * </ul>
 * The crew (soldiers, the commander, turret and soldier bolts) carry {@link #CREW_TAG}: their bolts pass each other, the
 * vents and gravity plates ignore them.
 */
public final class KreeShip {
	public static final int COLOUR = KreeWarshipMod.COLOUR;
	public static final String CREW_TAG = "projecthero.kree_crew";
	/** Kree plasma: a green-gold bolt. */
	public static final int BOLT_COLOUR = 0x9CFF4A;
	public static final int GENERATOR_SEARCH = 40;
	public static final int DOOR_SEARCH = 48;
	public static final int VAULT_SEARCH = 16;
	public static final double COMMANDER_SEARCH = 96.0;

	private KreeShip() {
	}

	public static boolean isCrew(Entity e) {
		return e.getTags().contains(CREW_TAG);
	}

	/** A bolt the ship itself fired (turrets, soldiers, the commander). */
	public static boolean isShipFire(Entity projectile) {
		return projectile.getTags().contains(CREW_TAG) || (projectile instanceof net.minecraft.world.entity.projectile.Projectile p
				&& p.getOwner() != null && isCrew(p.getOwner()));
	}

	/** Fires a Kree plasma bolt (a {@link SpaceBoltEntity} in the ship's colour, tagged crew so it passes the crew). */
	public static SpaceBoltEntity fireBolt(ServerLevel level, LivingEntity shooter, Vec3 from, Vec3 at, float speed, float inaccuracy, float damage) {
		SpaceBoltEntity b = SpaceBoltEntity.fire(level, shooter, from, at, speed, inaccuracy, damage, BOLT_COLOUR);
		if (b != null) {
			b.addTag(CREW_TAG);
		}
		return b;
	}

	/** A {@code group} generator at {@code pos} went down (the block itself may still be there): drop the doors once none are left. */
	public static boolean generatorDown(ServerLevel level, BlockPos pos, ShieldGroup group) {
		int left = 0;
		int r = GENERATOR_SEARCH;
		for (BlockPos p : BlockPos.betweenClosed(pos.offset(-r, -10, -r), pos.offset(r, 10, r))) {
			if (p.equals(pos)) {
				continue;
			}
			BlockState s = level.getBlockState(p);
			if (s.is(KreeBlocks.GENERATOR) && s.getValue(ShieldGeneratorBlock.GROUP) == group) {
				left++;
			}
		}
		if (left > 0) {
			Component msg = Component.translatable("projecthero.kree.generators_left", left).withStyle(c -> c.withColor(COLOUR));
			for (ServerPlayer p : playersNear(level, pos, 40)) {
				p.displayClientMessage(msg, true);
			}
			return false;
		}
		int n = EnergyShieldBlock.open(level, pos, group, DOOR_SEARCH);
		Component msg = Component.translatable("projecthero.kree.shield_down." + group.getSerializedName()).withStyle(c -> c.withColor(COLOUR).withBold(true));
		for (ServerPlayer p : playersNear(level, pos, 56)) {
			p.displayClientMessage(msg, false);
		}
		return n > 0;
	}

	/** A {@code group} console took a cell: its doors drop. */
	public static int consolePowered(ServerLevel level, BlockPos pos, ShieldGroup group) {
		int n = EnergyShieldBlock.open(level, pos, group, 24);
		Component msg = Component.translatable("projecthero.kree.shield_down." + group.getSerializedName()).withStyle(c -> c.withColor(COLOUR).withBold(true));
		for (ServerPlayer p : playersNear(level, pos, 48)) {
			p.displayClientMessage(msg, false);
		}
		return n;
	}

	/** The commander, bound to {@code home}, has died. */
	public static void commanderDefeated(ServerLevel level, BlockPos home) {
		EnergyShieldBlock.open(level, home, ShieldGroup.VAULT, 32);
		int opened = unsealVaults(level, home);
		level.playSound(null, home, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.2f, 1.0f);
		Component title = Component.translatable("projecthero.kree.cleared.title").withStyle(s -> s.withColor(COLOUR).withBold(true));
		Component sub = Component.translatable("projecthero.kree.cleared.sub").withStyle(ChatFormatting.GRAY);
		for (ServerPlayer p : playersNear(level, home, 64)) {
			com.projecthero.mod.thoracquire.Valor.add(p, com.projecthero.mod.thoracquire.Valor.Source.CLEARED);
			p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 70, 20));
			p.connection.send(new ClientboundSetTitleTextPacket(title));
			p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
			p.displayClientMessage(Component.translatable("projecthero.kree.cleared.chat").withStyle(s -> s.withColor(COLOUR)), false);
			if (opened > 0) {
				p.displayClientMessage(Component.translatable("projecthero.kree.cleared.vaults", opened).withStyle(ChatFormatting.AQUA), false);
			}
		}
	}

	/** Every sealed strongbox near {@code centre} becomes an open Tier 4 Hero Vault. Returns how many. */
	public static int unsealVaults(ServerLevel level, BlockPos centre) {
		int n = 0;
		int r = 24;
		for (BlockPos m : BlockPos.betweenClosed(centre.offset(-r, -8, -r), centre.offset(r, 8, r))) {
			BlockState s = level.getBlockState(m);
			if (s.is(KreeBlocks.VAULT_SEAL)) {
				BlockPos at = m.immutable();
				HeroVault.place(level, at, 4, s.getValue(KreeVaultSealBlock.FACING));
				level.sendParticles(ParticleTypes.END_ROD, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 30, 0.5, 0.5, 0.5, 0.05);
				level.playSound(null, at, SoundEvents.VAULT_OPEN_SHUTTER, SoundSource.BLOCKS, 1.5f, 0.8f);
				n++;
			}
		}
		return n;
	}

	/** Someone used a sealed strongbox: say who guards it, or open them if the commander is gone. */
	public static void pokeSeal(ServerLevel level, BlockPos pos, Player player) {
		if (commanderNear(level, pos) == null) {
			EnergyShieldBlock.open(level, pos, ShieldGroup.VAULT, 16);
			unsealVaults(level, pos);
			return;
		}
		player.displayClientMessage(Component.translatable("block.projecthero.kree_vault_seal.locked").withStyle(s -> s.withColor(COLOUR)), true);
	}

	public static KreeCommanderBoss commanderNear(ServerLevel level, BlockPos pos) {
		List<KreeCommanderBoss> list = level.getEntitiesOfClass(KreeCommanderBoss.class, new AABB(pos).inflate(COMMANDER_SEARCH), KreeCommanderBoss::isAlive);
		return list.isEmpty() ? null : list.get(0);
	}

	public static List<ServerPlayer> playersNear(ServerLevel level, BlockPos pos, double radius) {
		return level.getPlayers(p -> p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= radius * radius);
	}
}
