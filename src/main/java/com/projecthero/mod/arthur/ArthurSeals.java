package com.projecthero.mod.arthur;

import java.util.List;

import com.projecthero.mod.arthur.data.ArthurState;
import com.projecthero.mod.event.EventManager;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 Arthur Pendragon: the <b>13 Seals</b> on Excalibur (the Restraints of the Round Table). The user's rule: they open <b>in big
 * fights</b> -- bosses, raids and world events (the "saving the world" rule). See {@code docs/ARTHUR_PENDRAGON_DESIGN.md}.
 *
 * <ul>
 *   <li>A big fight: he's a participant of an active {@code event/} raid / world event or inside one's radius, a vanilla raid runs
 *   where he stands, or a boss ({@code c:bosses} / 150+ max health, hostile or hunting a player) is within 48 blocks. Checked twice a
 *   second; it lingers 30 s after the last check that found one.</li>
 *   <li>The fight starting opens Seal I (Arthur's own). Then every 40 Resolve opens the next: +1/s in the fight, +0.5 per damage dealt
 *   (x2 to a boss), +1.5 per damage taken. The Red Dragon strike opens one more.</li>
 *   <li>When the fight ends the seals close again, one a second, and Resolve is lost.</li>
 * </ul>
 * No static state.
 */
public final class ArthurSeals {
	/** The knight who approves each seal (I..XIII), for the messages, the HUD and the Guidebook. */
	public static final String[] KNIGHTS = { "arthur", "bedivere", "gareth", "gawain", "kay", "tristan", "lancelot", "lamorak", "gaheris",
			"agravain", "percival", "mordred", "galahad" };

	private ArthurSeals() {
	}

	/** Roman numeral 1..13. */
	public static String roman(int n) {
		String[] r = { "", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI", "XII", "XIII" };
		return n >= 0 && n < r.length ? r[n] : String.valueOf(n);
	}

	/** Is this a big fight for {@code player} right now? Public for the tests. */
	public static boolean detect(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level)) {
			return false;
		}
		BlockPos pos = player.blockPosition();
		if (EventManager.forPlayer(player) != null || EventManager.at(level, pos) != null) {
			return true;
		}
		if (level.getRaidAt(pos) != null) {
			return true;
		}
		return bossNear(player) != null;
	}

	/** The nearest boss that makes this a big fight, or null. */
	public static LivingEntity bossNear(ServerPlayer player) {
		double r = ArthurConfig.BOSS_RANGE;
		List<LivingEntity> list = player.level().getEntitiesOfClass(LivingEntity.class, new AABB(player.position(), player.position()).inflate(r),
				e -> e != player && e.isAlive() && !(e instanceof Player) && Arthur.isBoss(e) && hostile(e));
		LivingEntity best = null;
		double bd = r * r;
		for (LivingEntity e : list) {
			double d = e.distanceToSqr(player);
			if (d <= bd) {
				bd = d;
				best = e;
			}
		}
		return best;
	}

	private static boolean hostile(LivingEntity e) {
		if (e instanceof Enemy) {
			return true;
		}
		return e instanceof Mob m && m.getTarget() instanceof Player;
	}

	public static void tick(ServerPlayer player) {
		ArthurState s = Arthur.state(player);
		long now = Arthur.now(player);
		boolean wasFighting = s.fightUntil > now;
		if (now % ArthurConfig.FIGHT_CHECK_INTERVAL == 0 && detect(player)) {
			s.fightUntil = now + ArthurConfig.FIGHT_LINGER;
			if (!wasFighting) {
				Arthur.save(player, s.copy());
				Arthur.say(player, "message.projecthero.arthur.fight_begins", ChatFormatting.GOLD);
			}
		}
		s = Arthur.state(player);
		if (s.fightUntil > now) {
			if (s.seals == 0) {
				openSeal(player);
				return;
			}
			addResolve(player, ArthurConfig.RESOLVE_PER_SECOND / 20f);
			return;
		}
		// the fight is over: Resolve is lost and the seals close one a second
		s.resolve = 0f;
		if (s.seals > 0 && now - s.sealChangeAt >= ArthurConfig.SEAL_CLOSE_INTERVAL) {
			ArthurState n = s.copy();
			n.seals--;
			n.sealChangeAt = now;
			Arthur.save(player, n);
			Arthur.sound(player, SoundEvents.CHAIN_PLACE, 0.6f, 0.8f + 0.04f * n.seals);
			if (n.seals == 0) {
				Arthur.say(player, "message.projecthero.arthur.sealed_again", ChatFormatting.GRAY);
			}
		}
	}

	/** Resolve toward the next seal (only in a big fight); opens as many seals as it pays for. */
	public static void addResolve(ServerPlayer player, float amount) {
		ArthurState s = Arthur.state(player);
		if (s.fightUntil <= Arthur.now(player) || s.seals >= ArthurConfig.SEALS || amount <= 0f) {
			return;
		}
		s.resolve += amount;
		while (s.resolve >= ArthurConfig.SEAL_RESOLVE && s.seals < ArthurConfig.SEALS) {
			s.resolve -= ArthurConfig.SEAL_RESOLVE;
			openSeal(player);
			s = Arthur.state(player);
		}
		if (s.seals >= ArthurConfig.SEALS) {
			s.resolve = 0f;
		}
	}

	/** His move dealt {@code dealt} to {@code target}. */
	static void onDealt(ServerPlayer player, LivingEntity target, float dealt) {
		if (Arthur.excaliburFiring(player)) {
			return; // Excalibur's own light builds no Resolve (it chained 7 -> 11 seals on a group, film run)
		}
		addResolve(player, dealt * ArthurConfig.RESOLVE_PER_DAMAGE_DEALT * (Arthur.isBoss(target) ? ArthurConfig.RESOLVE_BOSS_MULT : 1f));
	}

	/** He took {@code amount}. */
	static void onTaken(ServerPlayer player, float amount) {
		addResolve(player, amount * ArthurConfig.RESOLVE_PER_DAMAGE_TAKEN);
	}

	/** The next seal breaks: the knight's approval, a chime and a ring of light. Returns false if all 13 are already open. */
	public static boolean openSeal(ServerPlayer player) {
		ArthurState s = Arthur.state(player);
		if (s.seals >= ArthurConfig.SEALS) {
			return false;
		}
		ArthurState n = s.copy();
		n.seals++;
		n.sealChangeAt = Arthur.now(player);
		Arthur.save(player, n);
		int k = n.seals;
		String knight = KNIGHTS[k - 1];
		player.displayClientMessage(Component.translatable("message.projecthero.arthur.seal_open", roman(k),
				Component.translatable("projecthero.arthur.knight." + knight),
				Component.translatable("projecthero.arthur.seal." + knight)).withStyle(ChatFormatting.GOLD), true);
		ServerLevel level = (ServerLevel) player.level();
		Vec3 c = player.position().add(0, 1.0, 0);
		Arthur.sound(level, c, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.8f, 0.7f + 0.06f * k);
		Arthur.sound(level, c, SoundEvents.CHAIN_BREAK, 0.6f, 1.2f);
		for (int i = 0; i < 16; i++) {
			double a = i * Math.PI * 2 / 16;
			level.sendParticles(Arthur.dust(Arthur.GOLD, 1.0f), c.x + Math.cos(a) * 1.1, c.y, c.z + Math.sin(a) * 1.1, 1, 0, 0, 0, 0);
		}
		// v0.18.7 the Fate unlock order: Caliburn shatters at the 5th Seal; the first Full Release with Excalibur gives Avalon
		if (k >= ArthurConfig.CALIBURN_BREAK_SEALS && n.swordStage == ArthurState.CALIBURN) {
			Arthur.breakCaliburn(player);
		}
		if (k >= ArthurConfig.SEALS && n.swordStage == ArthurState.EXCALIBUR && n.swordDueAt <= 0L) {
			Arthur.unlockAvalon(player);
		}
		if (k == ArthurConfig.EXCALIBUR_SEALS) {
			player.displayClientMessage(Component.translatable("message.projecthero.arthur.excalibur_ready").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD), false);
			Arthur.sound(level, c, SoundEvents.BEACON_POWER_SELECT, 0.8f, 1.4f);
		} else if (k == ArthurConfig.SEALS) {
			player.displayClientMessage(Component.translatable("message.projecthero.arthur.full_release").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), false);
			Arthur.sound(level, c, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.6f, 1.2f);
			level.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 40, 0.5, 1.0, 0.5, 0.1);
		}
		return true;
	}
}
