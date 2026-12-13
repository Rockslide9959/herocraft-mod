package com.projecthero.mod.viltrumite;

import java.util.List;

import com.projecthero.mod.squad.SquadKnockdown;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: Thragg's side of the Viltrum arena (the arena itself is the planet half's {@code space/viltrum/ViltrumArena}). The arena calls
 * {@link #start} with its centre and the squad that walked in; Thragg comes down over the centre, his health scaled to that squad, and
 * fights them with the threat table. He dies: every fighter gets Viltrumite Blood, the arena is told ({@code onDuelEnded(..., true)})
 * and the Earth invasion ends at once ({@link ViltrumInvasion#endByArena}). Every fighter down (dead, knocked or gone 64+ blocks) for
 * 10 s: he leaves and the arena is told they lost.
 *
 * <p>{@link #ended} is the arena's {@code onDuelEnded}; {@link #initialize} wires both directions when the arena class is there.
 */
public final class ThraggDuel {
	/** The arena's end callback: {@code (level, centre, playersWon)}. */
	public interface Ended {
		void ended(ServerLevel level, BlockPos centre, boolean playersWon);
	}

	static Ended ended = (level, centre, won) -> {
	};

	private ThraggDuel() {
	}

	public static void initialize() {
		ArenaLink.wire();
	}

	/** The arena's duel starter: Thragg over {@code centre} against {@code fighters}. */
	public static ViltrumiteBossEntity start(ServerLevel level, BlockPos centre, List<ServerPlayer> fighters) {
		ViltrumiteBossEntity t = ViltrumiteMod.boss(ViltrumKind.THRAGG).create(level);
		if (t == null) {
			return null;
		}
		Vec3 at = Vec3.atBottomCenterOf(centre).add(0, 8, 0);
		t.moveTo(at.x, at.y, at.z, 0, 0);
		t.setArena(centre);
		t.setHome(centre, 40, null);
		t.scaleForFighters(Math.max(1, fighters.size()));
		t.freeze(40);
		if (!fighters.isEmpty()) {
			t.setTarget(fighters.get(0));
		}
		level.addFreshEntity(t);
		for (ServerPlayer p : fighters) {
			p.sendSystemMessage(Component.translatable("chat.projecthero.thragg.arena").withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC));
		}
		return t;
	}

	/** Thragg died in the arena. */
	static void died(ServerLevel level, ViltrumiteBossEntity t) {
		ended.ended(level, t.arena(), true);
		ViltrumInvasion.endByArena(level.getServer());
	}

	/** Called by Thragg every second in the arena: true when the fighters have lost (he then leaves). */
	static boolean checkLost(ViltrumiteBossEntity t, int[] emptyFor) {
		boolean standing = false;
		for (ServerPlayer p : ((ServerLevel) t.level()).players()) {
			if (!p.isSpectator() && !p.isCreative() && p.isAlive() && !SquadKnockdown.isKnocked(p) && p.distanceToSqr(t) < 64 * 64) {
				standing = true;
				break;
			}
		}
		emptyFor[0] = standing ? 0 : emptyFor[0] + 1;
		if (emptyFor[0] >= 10) {
			ended.ended((ServerLevel) t.level(), t.arena(), false);
			return true;
		}
		return false;
	}
}
