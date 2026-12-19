package com.projecthero.mod.asta;

import com.projecthero.mod.asta.entity.GrimoireDevil;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 the Dusty Five-Leaf Grimoire's rules (user's pick: <b>powerless only</b>). The altar (or the item in hand) asks {@link #offer}:
 * <ul>
 *   <li>a player with any power at all is turned away ("The grimoire won't open for one who already has power...") and can't take it;</li>
 *   <li>with the unique-powers rule on, a world that already has an Asta keeps the grimoire shut;</li>
 *   <li>otherwise taking it wakes the <b>Grimoire's Devil</b> ({@link GrimoireDevil}), bound to the challenger. Beat it and the grimoire
 *   opens: {@link #win} makes the challenger Asta. If the fight is abandoned the grimoire goes back on its altar.</li>
 * </ul>
 */
public final class AstaGrimoire {
	private AstaGrimoire() {
	}

	/** Why {@code player} can't take the grimoire (a lang key), or null if he can. Public for the tests. */
	public static String refusal(ServerPlayer player) {
		if (com.projecthero.mod.hero.ReleaseGate.hidesHero(Asta.KEY)) {
			return "message.projecthero.release_gate.held"; // v0.18.8: held back
		}
		if (Asta.hasPower(player)) {
			return "message.projecthero.asta.grimoire.already";
		}
		if (!Asta.powerless(player)) {
			return "message.projecthero.asta.grimoire.powered";
		}
		if (com.projecthero.mod.hero.UniquePowers.blockingHolder(player, Asta.KEY) != null) {
			return "message.projecthero.asta.grimoire.taken";
		}
		return null;
	}

	/**
	 * The altar at {@code altar} (null: the item in hand) offers itself. True if the Devil woke (the altar empties / the item is used up).
	 */
	public static boolean offer(ServerPlayer player, BlockPos altar) {
		String no = refusal(player);
		ServerLevel level = (ServerLevel) player.level();
		if (no != null) {
			player.displayClientMessage(Component.translatable(no).withStyle(ChatFormatting.DARK_RED), true);
			level.playSound(null, player.blockPosition(), SoundEvents.BOOK_PUT, net.minecraft.sounds.SoundSource.BLOCKS, 1.0f, 0.5f);
			return false;
		}
		for (GrimoireDevil d : level.getEntitiesOfClass(GrimoireDevil.class, player.getBoundingBox().inflate(64))) {
			if (player.getUUID().equals(d.challenger()) && d.isAlive()) {
				player.displayClientMessage(Component.translatable("message.projecthero.asta.grimoire.fighting").withStyle(ChatFormatting.RED), true);
				return false;
			}
		}
		GrimoireDevil devil = AstaItems.GRIMOIRE_DEVIL.create(level);
		if (devil == null) {
			return false;
		}
		Vec3 at = altar != null ? Vec3.atBottomCenterOf(altar).add(0, 1.0, -4.0) : player.position().add(player.getLookAngle().multiply(5, 0, 5));
		Vec3 spot = AstaMoves.safeSpot(level, at);
		if (spot == null) {
			spot = player.position();
		}
		devil.moveTo(spot.x, spot.y, spot.z, player.getYRot() + 180f, 0f);
		devil.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(spot)), MobSpawnType.EVENT, null);
		devil.bind(player.getUUID(), altar, false);
		devil.setTarget(player);
		level.addFreshEntity(devil);
		level.sendParticles(Asta.dust(Asta.BLACK, 2.5f), spot.x, spot.y + 1.5, spot.z, 120, 1.0, 1.6, 1.0, 0.0);
		level.sendParticles(ParticleTypes.SOUL, spot.x, spot.y + 1.0, spot.z, 30, 1.0, 1.0, 1.0, 0.02);
		level.playSound(null, spot.x, spot.y, spot.z, SoundEvents.WITHER_SPAWN, net.minecraft.sounds.SoundSource.HOSTILE, 0.7f, 0.6f);
		player.displayClientMessage(Component.translatable("message.projecthero.asta.grimoire.devil").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD), false);
		return true;
	}

	/** The Grimoire's Devil fell to {@code player}: the grimoire opens. */
	public static boolean win(ServerPlayer player) {
		if (refusal(player) != null) {
			return false;
		}
		player.displayClientMessage(Component.translatable("message.projecthero.asta.grimoire.opens").withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC), false);
		return Asta.grant(player);
	}
}
