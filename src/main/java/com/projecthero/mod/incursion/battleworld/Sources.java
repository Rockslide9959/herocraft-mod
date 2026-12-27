package com.projecthero.mod.incursion.battleworld;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.doctordoom.DoomFx;
import com.projecthero.mod.incursion.entity.LoadEntity;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: the three power sources that lit Doom's machines. Each lies in the vault of one of the other lands. They are carried, not owned: a
 * source is an entity behind its carrier's back, never an item. Whoever carries one glows, is seen by the patrols from afar and can't jump
 * from place to place: then it falls and lies there for two minutes before it goes back to its vault.
 */
public final class Sources {
	static final int LIES = 2400;
	/** Farther than this in one tick is no way of walking, riding or flying. */
	private static final double JUMP = 16;
	/** The source in the world, by its land; only while somebody has it or it lies about. */
	private static final LoadEntity[] OUT = new LoadEntity[4];
	private static final Map<UUID, Vec3> LAST = new HashMap<>();

	private Sources() {
	}

	static void clear() {
		for (int i = 0; i < 4; i++) {
			if (OUT[i] != null) {
				OUT[i].discard();
			}
			OUT[i] = null;
		}
		LAST.clear();
	}

	static boolean carries(ServerPlayer p) {
		return !carried(p).isEmpty();
	}

	/** The lands whose sources {@code p} carries. */
	static List<Integer> carried(ServerPlayer p) {
		List<Integer> l = new ArrayList<>();
		for (int i = 0; i < 4; i++) {
			if (OUT[i] != null && p.getUUID().equals(OUT[i].carrier)) {
				l.add(i);
			}
		}
		return l;
	}

	static void tick(ServerLevel level, BattleworldState st) {
		for (int l = 0; l < 4; l++) {
			LoadEntity e = OUT[l];
			if (st.sources[l] != BattleworldState.CARRIED || GodThrone.running()) {
				if (e != null) {
					e.discard();
					OUT[l] = null;
				}
				continue;
			}
			if (e == null || e.isRemoved()) {
				home(level, st, l);
				continue;
			}
			if (e.carrier != null) {
				if (!(level.getPlayerByUUID(e.carrier) instanceof ServerPlayer p) || !p.isAlive() || p.isSpectator()) {
					fall(level, l, LAST.getOrDefault(e.carrier, e.position()));
					continue;
				}
				Vec3 was = LAST.get(p.getUUID());
				if (was != null && was.distanceToSqr(p.position()) > JUMP * JUMP) {
					WarSoldiers.say(p, "source_jump", ChatFormatting.RED);
					fall(level, l, was);
					continue;
				}
				p.addEffect(new MobEffectInstance(MobEffects.GLOWING, 30, 0, true, false, false));
			} else if (e.lies > 20) {
				ServerPlayer p = level.players().stream().filter(q -> q.isAlive() && !q.isSpectator() && q.distanceToSqr(e) < 2.6 * 2.6).findFirst().orElse(null);
				if (p != null) {
					e.place = carried(p).size();
					e.take(p);
					told(p, l);
				} else if (e.lies > LIES || e.getY() < 20) {
					home(level, st, l);
				}
			}
		}
		LAST.keySet().removeIf(u -> level.getPlayerByUUID(u) == null);
		for (ServerPlayer p : level.players()) {
			LAST.put(p.getUUID(), p.position());
		}
		if (level.getGameTime() % 20 == 0) {
			show(level, st);
		}
	}

	private static void told(ServerPlayer p, int land) {
		p.sendSystemMessage(Component.translatable("message.projecthero.battleworld.source_taken", Battleworld.land(land)).withStyle(ChatFormatting.GOLD));
		p.playNotifySound(SoundEvents.BEACON_POWER_SELECT, net.minecraft.sounds.SoundSource.PLAYERS, 1, 1.2f);
	}

	private static void fall(ServerLevel level, int land, Vec3 at) {
		LoadEntity e = OUT[land];
		e.drop();
		BlockPos g = Battleworld.ground(level, at.x, at.z);
		e.setPos(at.x, at.y > 20 ? Math.max(at.y, g.getY() > at.y + 6 ? at.y : g.getY()) + 0.8 : 100, at.z);
		Battleworld.tell(level.getServer(), Component.translatable("message.projecthero.battleworld.source_fell", Battleworld.land(land)).withStyle(ChatFormatting.RED));
	}

	/** Back to where it came from; its witch as well. */
	static void home(ServerLevel level, BattleworldState st, int land) {
		if (OUT[land] != null) {
			OUT[land].discard();
			OUT[land] = null;
		}
		st.sources[land] = BattleworldState.VAULT;
		st.witches[land] = false;
		st.setDirty();
		Battleworld.tell(level.getServer(), Component.translatable("message.projecthero.battleworld.source_home", Battleworld.land(land)).withStyle(ChatFormatting.RED));
	}

	/** {@code p} leaves the game: what they carried goes back. */
	static void left(ServerPlayer p) {
		if (!ClosedWorld.closed(p.server) || GodThrone.running()) {
			return;
		}
		ServerLevel level = ClosedWorld.level(p.server);
		for (int l : carried(p)) {
			home(level, BattleworldState.get(p.server), l);
		}
		LAST.remove(p.getUUID());
	}

	// ================================================================ the pedestals

	private static final int[] CAMP_X = { -3, 0, 3 };

	private static BlockPos campPedestal(BattleworldState st, int i) {
		return Lands.feet(st.epoch, Lands.CAMPS[st.faction], CAMP_X[i], 22).above();
	}

	private static BlockPos vaultPedestal(BattleworldState st, int land) {
		return Lands.feet(st.epoch, Lands.VAULTS[land], 0, 0).above(2);
	}

	/** Which land's source belongs on the camp's {@code i}th pedestal. */
	static int landOf(BattleworldState st, int i) {
		return i < st.faction ? i : i + 1;
	}

	private static void show(ServerLevel level, BattleworldState st) {
		for (int i = 0; i < 3; i++) {
			int l = landOf(st, i);
			lay(level, campPedestal(st, i), st.sources[l] == BattleworldState.CAMP ? l + 1 : 0);
			lay(level, vaultPedestal(st, l), st.sources[l] == BattleworldState.VAULT ? l + 1 : 0);
		}
	}

	private static void lay(ServerLevel level, BlockPos pos, int source) {
		if (!level.isLoaded(pos)) {
			return;
		}
		BlockState s = level.getBlockState(pos);
		if (s.is(BattleworldBlocks.PEDESTAL) && s.getValue(BattleworldBlocks.SOURCE) != source) {
			level.setBlock(pos, s.setValue(BattleworldBlocks.SOURCE, source), 3);
		}
	}

	static void pedestal(ServerPlayer p, BattleworldState st, BlockPos pos) {
		ServerLevel level = p.serverLevel();
		for (int i = 0; i < 3; i++) {
			int l = landOf(st, i);
			if (pos.equals(vaultPedestal(st, l))) {
				if (st.sources[l] != BattleworldState.VAULT) {
					WarSoldiers.say(p, "source_gone", ChatFormatting.GRAY);
				} else if (!st.witches[l]) {
					WarSoldiers.say(p, "source_guarded", ChatFormatting.RED);
				} else {
					take(level, st, p, l, pos);
				}
				show(level, st);
				return;
			}
			if (pos.equals(campPedestal(st, i))) {
				if (st.sources[l] == BattleworldState.CAMP) {
					take(level, st, p, l, pos);
				} else {
					List<Integer> has = carried(p);
					if (has.isEmpty()) {
						p.displayClientMessage(Component.translatable("message.projecthero.battleworld.source_place", Battleworld.land(l)).withStyle(ChatFormatting.GRAY), true);
						return;
					}
					for (int l2 : has) { // each on its own pedestal
						st.sources[l2] = BattleworldState.CAMP;
						OUT[l2].discard();
						OUT[l2] = null;
						Battleworld.tell(level.getServer(), Component.translatable("message.projecthero.battleworld.source_safe", Battleworld.land(l2)).withStyle(ChatFormatting.GREEN));
					}
					st.setDirty();
					DoomFx.sound(level, Vec3.atCenterOf(pos), SoundEvents.BEACON_ACTIVATE, 1.2f, 1.2f);
				}
				show(level, st);
				return;
			}
		}
		WarSoldiers.say(p, "source_gone", ChatFormatting.GRAY);
	}

	private static void take(ServerLevel level, BattleworldState st, ServerPlayer p, int land, BlockPos pos) {
		OUT[land] = LoadEntity.create(level, Vec3.atCenterOf(pos), land, p, carried(p).size());
		if (OUT[land] == null) {
			return;
		}
		st.sources[land] = BattleworldState.CARRIED;
		st.setDirty();
		LAST.put(p.getUUID(), p.position());
		told(p, land);
		DoomFx.sound(level, Vec3.atCenterOf(pos), SoundEvents.BEACON_DEACTIVATE, 1.2f, 1.4f);
	}

	/** For operators: {@code p} holds all three. */
	static boolean all(ServerPlayer p, BattleworldState st) {
		if (p.level().dimension() != ClosedWorld.BATTLEWORLD || GodThrone.running()) {
			return false;
		}
		for (int l = 0; l < 4; l++) {
			if (l != st.faction && OUT[l] == null) {
				take(p.serverLevel(), st, p, l, p.blockPosition());
			}
		}
		return true;
	}

	/** Carried by somebody within {@code range} of {@code at}: how many of the three. */
	static int near(ServerLevel level, Vec3 at, double range) {
		int n = 0;
		for (LoadEntity e : OUT) {
			n += e != null && e.carrier != null && level.getPlayerByUUID(e.carrier) instanceof ServerPlayer p && p.distanceToSqr(at) < range * range ? 1 : 0;
		}
		return n;
	}
}
