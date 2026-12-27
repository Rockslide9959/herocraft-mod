package com.projecthero.mod.incursion.machines;

import java.util.Comparator;
import java.util.List;

import com.projecthero.mod.cinematic.Cinematics;
import com.projecthero.mod.doctordoom.DoomFx;
import com.projecthero.mod.incursion.IncursionState;
import com.projecthero.mod.incursion.other.OtherEarth;
import com.projecthero.mod.incursion.other.OtherPlan;
import com.projecthero.mod.incursion.other.SuperiorEntity;
import com.projecthero.mod.incursion.other.WebTrap;

import net.minecraft.ChatFormatting;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: he said no, and somebody brings a machine to his Earth. He comes for the carrier, webs them, and if they don't tear free he swings off
 * with it to his laboratory, where he needs {@link #WORK} ticks to take it apart. Every solid blow on the way or there makes him drop it.
 */
final class Thief {
	static final int WORK = 1200, WAITS = 300, ALONE = 600;
	private static int has = -1, since, webs, left;

	private Thief() {
	}

	static void clear() {
		has = -1;
		since = webs = left = 0;
	}

	static void tick(MinecraftServer server, IncursionState st, MachineState m) {
		if (st.answer != OtherEarth.NO || st.superiorDown > 0) {
			if (has >= 0) { // beaten with it in his arms
				SuperiorEntity s = Machines.him(server);
				Machines.lies(server, has, true, s == null ? Vec3.atBottomCenterOf(OtherEarth.plan(server).square) : s.position());
				Machines.tell(server, "dropped", ChatFormatting.GREEN);
				if (s != null) {
					s.errand(null, false);
				}
				clear();
			}
			return;
		}
		if (has >= 0) {
			runs(server, m);
			return;
		}
		ServerLevel level = OtherEarth.level(server);
		OtherPlan plan = OtherEarth.plan(server);
		for (int i = 0; i < 2; i++) {
			if (Machines.carrier(server, i) instanceof ServerPlayer p && OtherEarth.here(p)) {
				stalks(server, level, p, i);
				return;
			}
		}
		for (int i = 0; i < 2; i++) { // one stands or lies about, and nobody watches it
			if (m.where[i] == MachineState.THERE || m.where[i] == MachineState.LIES && m.there[i]) {
				Vec3 at = Vec3.atBottomCenterOf(m.at[i]);
				boolean watched = level.players().stream().anyMatch(p -> p.isAlive() && !p.isSpectator() && p.distanceToSqr(at) < 32 * 32);
				if (watched || level.players().isEmpty()) {
					left = 0;
				} else if (++left == ALONE - 300) {
					Machines.tell(server, "he_looks", ChatFormatting.RED);
				} else if (left >= ALONE) {
					SuperiorEntity s = OtherEarth.comes(level, at, 1);
					if (s != null || !level.isPositionEntityTicking(m.at[i])) {
						takes(server, i, plan);
					}
				}
				return;
			}
		}
		since = left = 0;
	}

	private static void stalks(MinecraftServer server, ServerLevel level, ServerPlayer p, int i) {
		if (Cinematics.playing(p)) {
			return;
		}
		if (since++ == 40) {
			p.sendSystemMessage(SuperiorEntity.words("stalk1"));
			Machines.say(p, "he_comes", ChatFormatting.RED);
		}
		if (since < WAITS) {
			return;
		}
		SuperiorEntity s = Machines.him(server);
		if (s == null || s.distanceToSqr(p) > 56 * 56 && since % 60 == 0) {
			s = OtherEarth.comes(level, p.position(), (int) level.players().stream().filter(q -> q.isAlive() && !q.isSpectator()).count());
			if (s != null) {
				s.say("stalk2");
				webs = 80;
			}
			return;
		}
		s.post(p.position());
		if (--webs <= 0 && s.distanceToSqr(p) < 26 * 26 && s.hasLineOfSight(p) && s.action() == SuperiorEntity.IDLE && p.getVehicle() == null) {
			webs = 340;
			SuperiorEntity him = s;
			s.begin(level, SuperiorEntity.YANK, p);
			WebTrap.wrap(p, () -> {
				if (Machines.carried(p) == i && him.isAlive() && him.hostile()) {
					takes(server, i, OtherEarth.plan(server));
				}
			});
		}
	}

	static boolean busy() {
		return has >= 0 || since > WAITS;
	}

	static void takes(MinecraftServer server, int i, OtherPlan plan) {
		Machines.stolen(server, i);
		has = i;
		since = left = 0;
		Machines.tell(server, "stolen", ChatFormatting.RED);
		if (Machines.him(server) instanceof SuperiorEntity s) {
			s.errand(plan.onRoof(0, 0, 0), true);
			s.say("mine");
		}
	}

	/** On his way to his roof with it, then at work on it. */
	private static void runs(MinecraftServer server, MachineState m) {
		OtherPlan plan = OtherEarth.plan(server);
		ServerLevel level = OtherEarth.level(server);
		Vec3 roof = plan.onRoof(0, 0, 0);
		SuperiorEntity s = Machines.him(server);
		since++;
		boolean arrived = s == null ? since > 200 : s.distanceToSqr(roof) < 36;
		if (s != null && !arrived && since > 600) {
			s.teleportTo(roof.x, roof.y, roof.z);
			arrived = true;
		}
		if (s == null && level.players().stream().anyMatch(p -> p.isAlive() && p.position().distanceToSqr(roof) < 60 * 60)) { // they come up while he works
			s = OtherEarth.comes(level, roof, 1);
			if (s != null) {
				s.teleportTo(roof.x, roof.y, roof.z);
				s.errand(roof, true);
			}
		}
		if (s != null && s.drops()) {
			s.errand(null, false);
			Machines.lies(server, has, true, s.position());
			Machines.tell(server, "dropped", ChatFormatting.GREEN);
			s.say("dropped");
			clear();
			since = WAITS - 200;
			return;
		}
		if (!arrived) {
			return;
		}
		if (left++ % 200 == 0) {
			Machines.tell(server, "he_works", ChatFormatting.RED, (WORK - left) / 20 + 1);
		}
		if (left % 14 == 0) {
			DoomFx.sound(level, roof, SoundEvents.ANVIL_USE, 1, 1.5f);
		}
		if (left >= WORK) {
			int i = has;
			if (s != null) {
				s.errand(null, false);
				s.say("broke");
			}
			clear();
			Machines.broken(server, i);
		}
	}

	static List<ServerPlayer> sorted(List<ServerPlayer> l, Vec3 at) {
		return l.stream().sorted(Comparator.comparingDouble(p -> p.distanceToSqr(at))).toList();
	}
}
