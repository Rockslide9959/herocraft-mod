package com.projecthero.mod.space.mars.trials;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.projecthero.mod.space.mars.trials.TrialTeam.Phase;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;

/**
 * v0.18.2 Trials of Ares (user: "have the bars be boss bars on top of your screen"): two vanilla boss bars per team. The match's fills with
 * {@code TrialMatch.progress} (a boss's own health, or what is left of the enemies; -1 hides it), the crowd's has ten notches.
 */
final class TrialsBars {
	private static final Map<Integer, TrialsBars> ALL = new HashMap<>();

	private final ServerBossEvent match = new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS);
	private final ServerBossEvent crowd = new ServerBossEvent(Component.translatable("projecthero.trials.hud.crowd").withStyle(ChatFormatting.GOLD),
			BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_10);

	private TrialsBars() {
	}

	static void clearSessionState() {
		ALL.clear();
	}

	/** {@code seen}: the team's players who are awake in the prison or the arena. Everybody else loses the bars. */
	static void update(TrialTeam t, List<ServerPlayer> seen, Component title, float crowd) {
		if (seen.isEmpty()) {
			remove(t);
			return;
		}
		TrialsBars b = ALL.computeIfAbsent(t.id, k -> new TrialsBars());
		float left = t.phase == Phase.FIGHT && t.run != null ? t.run.bar() : 1;
		b.match.setName(Component.translatable("projecthero.trials.hud.match", t.match, title));
		b.match.setProgress(Mth.clamp(left, 0, 1));
		boolean show = left >= 0 && t.phase != Phase.AFTER;
		if (show && !b.match.isVisible()) {
			b.crowd.setVisible(false); // the client stacks bars as they come: the match's stays on top
		}
		b.match.setVisible(show);
		b.crowd.setVisible(true);
		b.crowd.setProgress(Mth.clamp(crowd / 100, 0, 1));
		b.audience(b.match, seen);
		b.audience(b.crowd, seen);
	}

	private void audience(ServerBossEvent bar, List<ServerPlayer> seen) {
		for (ServerPlayer p : List.copyOf(bar.getPlayers())) {
			if (!seen.contains(p)) {
				bar.removePlayer(p);
			}
		}
		seen.forEach(bar::addPlayer);
	}

	/** They leave the Trials or log out. */
	static void drop(TrialTeam t, ServerPlayer p) {
		TrialsBars b = ALL.get(t.id);
		if (b != null) {
			b.match.removePlayer(p);
			b.crowd.removePlayer(p);
		}
	}

	static void remove(TrialTeam t) {
		TrialsBars b = ALL.remove(t.id);
		if (b != null) {
			b.match.removeAllPlayers();
			b.crowd.removeAllPlayers();
		}
	}
}
