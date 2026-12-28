package com.projecthero.mod.incursion.battleworld;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.cinematic.Cinematics;
import com.projecthero.mod.doctordoom.DoomFx;
import com.projecthero.mod.incursion.IncursionItems;
import com.projecthero.mod.incursion.entity.HaazarethEntity;
import com.projecthero.mod.incursion.entity.HeliodorEntity;
import com.projecthero.mod.incursion.entity.WarSoldierEntity;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: Battleworld's soldiers outside the wars: patrols in the lands of the others, the watch in the camps, whoever guards a cage or a vault (with
 * a witch of Doom's), and the waves of the pit. All of them are there only while a player is near; nothing is saved but what was achieved.
 */
public final class WarSoldiers {
	/** The four armies' colours. */
	public static final int[] COLOURS = { 0x4FC8FF, 0xBFEFFF, 0xFF4040, 0xB060FF };
	/** How many hold a vault, and how many a cage. */
	static final int VAULT_GUARDS = 8, CAGE_GUARDS = 3, PIT_WAVES = 3, PIT_PAY = 12;

	private record Pit(UUID who, int wave) {
	}

	private record Held(int left, long when) {
	}

	private static final Map<UUID, Integer> NEXT_PATROL = new HashMap<>();
	private static final UUID[] WITCHES = new UUID[4];
	/** Cages whose guards are out, and when a camp's or vault's guard was last filled up (game time). */
	private static final Map<String, Long> FILLED = new HashMap<>();
	/** How many still hold a vault or a cage: for a while the fallen stay fallen, also when everybody was thrown back to the camp. */
	private static final Map<String, Held> HELD = new HashMap<>();
	private static final int STAY_FALLEN = 6000, WITCH_COMES = 2;
	private static Pit pit;
	private static int pitWait;

	private WarSoldiers() {
	}

	static void clear() {
		NEXT_PATROL.clear();
		FILLED.clear();
		HELD.clear();
		java.util.Arrays.fill(WITCHES, null);
		pit = null;
		pitWait = 0;
	}

	// ================================================================ counting

	static List<WarSoldierEntity> group(ServerLevel level, String group, Vec3 at, double range) {
		return level.getEntitiesOfClass(WarSoldierEntity.class, new AABB(at, at).inflate(range, 60, range), s -> s.isAlive() && s.group.equals(group));
	}

	private static ServerPlayer near(ServerLevel level, Vec3 at, double range) {
		ServerPlayer best = null;
		double most = range * range;
		for (ServerPlayer p : level.players()) {
			double d = p.position().subtract(at).horizontalDistanceSqr();
			if (d < most && p.isAlive() && !p.isSpectator() && !Cinematics.playing(p)) {
				most = d;
				best = p;
			}
		}
		return best;
	}

	static WarSoldierEntity send(ServerLevel level, double x, double z, int army, int role, boolean ours, String group) {
		BlockPos at = Battleworld.ground(level, x, z);
		return at.getY() < 40 ? null : WarSoldierEntity.create(level, Vec3.atBottomCenterOf(at), army, role, ours, group);
	}

	// ================================================================ every tick

	static void tick(ServerLevel level, BattleworldState st) {
		if (level.getGameTime() % 20 != 0) {
			return;
		}
		int ox = Lands.originX(st.epoch);
		for (int l = 0; l < 4; l++) {
			boolean ours = l == st.faction;
			watch(level, st, Lands.CAMPS[l], ox, "camp" + l, ours ? 6 : 10, l, ours);
			if (!ours) {
				vault(level, st, l, ox);
			}
		}
		for (int i = 0; i < Lands.CAGES.length; i++) {
			Lands.Site c = Lands.CAGES[i];
			if (c.land() != st.faction && (st.cages & 1 << i) == 0) {
				watch(level, st, c, ox, "cage" + i, CAGE_GUARDS, c.land(), false);
			}
		}
		for (ServerPlayer p : level.players()) {
			patrol(level, st, p, ox);
		}
		pitTick(level, st, ox);
	}

	/** Fills up the guard of a place while somebody is near: whole when they come, and never while they fight there. */
	private static void watch(ServerLevel level, BattleworldState st, Lands.Site s, int ox, String group, int n, int army, boolean ours) {
		Vec3 mid = new Vec3(ox + s.x() + 0.5, s.y() + 1, s.z() + 0.5);
		if (near(level, mid, s.r() + 44) == null) {
			List<WarSoldierEntity> left = level.isLoaded(BlockPos.containing(mid)) ? group(level, group, mid, s.r() + 30) : List.of();
			left.forEach(WarSoldierEntity::leave);
			FILLED.remove(group);
			return;
		}
		if (!ours && FILLED.containsKey(group) && !s.kind().equals("camp")) {
			HELD.put(group, new Held(group(level, group, mid, s.r() + 30).size(), level.getGameTime()));
		}
		if (FILLED.containsKey(group) && (!ours || level.getGameTime() - FILLED.get(group) < 2400)) {
			return;
		}
		if (!level.isLoaded(BlockPos.containing(mid))) {
			return;
		}
		FILLED.put(group, level.getGameTime());
		Held held = HELD.get(group);
		if (held != null && level.getGameTime() - held.when < STAY_FALLEN) {
			n = Math.min(n, held.left);
		}
		for (int i = group(level, group, mid, s.r() + 30).size(); i < n; i++) {
			double a = i * Math.PI * 2 / n + 0.4, r = s.kind().equals("cage") ? 6 : s.kind().equals("vault") ? 11 : 26;
			WarSoldierEntity e = WarSoldierEntity.create(level, mid.add(Math.cos(a) * r, 0, Math.sin(a) * r), army, i % 4 == 3 ? WarSoldierEntity.SHOOTER : WarSoldierEntity.FIGHTER, ours, group);
			if (e != null) {
				e.goal = e.position();
			}
		}
	}

	// ================================================================ patrols

	private static void patrol(ServerLevel level, BattleworldState st, ServerPlayer p, int ox) {
		if (p.isSpectator() || p.isCreative() || Cinematics.playing(p) || War.busy(p)) {
			return;
		}
		double x = p.getX() - ox, z = p.getZ();
		int land = Lands.ruler(x, z);
		int wait = NEXT_PATROL.getOrDefault(p.getUUID(), 50) - (Sources.carries(p) ? 3 : 1); // who carries a source is seen from afar
		NEXT_PATROL.put(p.getUUID(), wait);
		if (wait > 0 || land < 0 || land == st.faction || Lands.site(x, z, 40) != null) {
			return;
		}
		NEXT_PATROL.put(p.getUUID(), 45 + level.random.nextInt(40));
		if (level.getEntitiesOfClass(WarSoldierEntity.class, p.getBoundingBox().inflate(60, 40, 60), s -> !s.ours()).size() > 6) {
			return;
		}
		double a = level.random.nextDouble() * Math.PI * 2;
		int n = land == Lands.DEAD ? 6 : land == Lands.COLONY ? 2 : 4;
		for (int i = 0; i < n; i++) {
			WarSoldierEntity s = send(level, p.getX() + Math.cos(a) * 30 + i % 3 * 1.6, z + Math.sin(a) * 30 + i / 3 * 1.6, land, i == 3 ? WarSoldierEntity.SHOOTER : WarSoldierEntity.FIGHTER, false, "patrol");
			if (s != null) {
				s.goal = p.position();
			}
		}
	}

	// ================================================================ the vaults and their witches

	/** Which witch waits in {@code land}'s vault: each of the three once. */
	static int witch(BattleworldState st, int land) {
		int n = 0;
		for (int l = 0; l < land; l++) {
			n += l == st.faction ? 0 : 1;
		}
		return n;
	}

	private static void vault(ServerLevel level, BattleworldState st, int land, int ox) {
		Lands.Site s = Lands.VAULTS[land];
		Vec3 mid = new Vec3(ox + s.x() + 0.5, s.y() + 1, s.z() + 0.5);
		if (st.sources[land] == BattleworldState.VAULT) {
			watch(level, st, s, ox, "vault" + land, st.weakened == land ? VAULT_GUARDS / 2 : VAULT_GUARDS, land, false);
		}
		ServerPlayer p = near(level, mid, 46);
		Entity e = WITCHES[land] == null ? null : level.getEntity(WITCHES[land]);
		if (st.witches[land]) {
			WITCHES[land] = null;
			return;
		}
		if (e != null && e.isAlive()) {
			if (e instanceof HaazarethEntity h && h.down()) {
				h.slipAway();
				beaten(level, st, land);
			} else if (near(level, mid, 70) == null) {
				if (e instanceof HaazarethEntity h) {
					h.slipAway();
				} else if (e instanceof HeliodorEntity h) {
					h.slipAway();
				}
				WITCHES[land] = null;
			}
			return;
		}
		if (WITCHES[land] != null && e == null) {
			WITCHES[land] = null;
		}
		if (p == null) {
			return;
		}
		String guard = "vault" + land;
		if (!FILLED.containsKey(guard) || group(level, guard, mid, s.r() + 30).size() > WITCH_COMES) {
			return; // she comes when her soldiers are nearly beaten
		}
		int which = witch(st, land);
		Vec3 at = mid.add(0, 0, 8);
		if (which == 2) {
			HeliodorEntity h = IncursionItems.HELIODOR.create(level);
			if (h != null) {
				h.guard = true;
				h.setHome(at, 0);
				level.addFreshEntity(h);
				WITCHES[land] = h.getUUID();
			}
		} else {
			EntityType<? extends HaazarethEntity> type = which == 0 ? IncursionItems.EMERALD : IncursionItems.AMETHYST;
			HaazarethEntity h = type.create(level);
			if (h != null) {
				h.setHome(at, 0, 1);
				level.addFreshEntity(h);
				WITCHES[land] = h.getUUID();
			}
		}
		DoomFx.poof(level, at);
	}

	private static void beaten(ServerLevel level, BattleworldState st, int land) {
		WITCHES[land] = null;
		st.witches[land] = true;
		st.setDirty();
		Lands.Site s = Lands.VAULTS[land];
		Vec3 mid = new Vec3(Lands.originX(st.epoch) + s.x(), s.y(), s.z());
		for (ServerPlayer p : level.players()) {
			if (p.distanceToSqr(mid) < 80 * 80) {
				p.sendSystemMessage(Component.translatable("message.projecthero.battleworld.vault_open", Battleworld.land(land)).withStyle(ChatFormatting.GOLD));
			}
		}
	}

	/** {@code HeliodorEntity}: she fled. True if she guarded a vault. */
	public static boolean fled(ServerLevel level, Entity e) {
		if (level.dimension() != ClosedWorld.BATTLEWORLD) {
			return false;
		}
		for (int l = 0; l < 4; l++) {
			if (e.getUUID().equals(WITCHES[l])) {
				beaten(level, BattleworldState.get(level.getServer()), l);
				return true;
			}
		}
		return true;
	}

	// ================================================================ cages

	static void unlock(ServerPlayer p, BattleworldState st, BlockPos pos) {
		double x = pos.getX() - Lands.originX(st.epoch), z = pos.getZ();
		for (int i = 0; i < Lands.CAGES.length; i++) {
			Lands.Site c = Lands.CAGES[i];
			if (c.away(x, z) > 6) {
				continue;
			}
			ServerLevel level = p.serverLevel();
			if (c.land() == st.faction || (st.cages & 1 << i) != 0) {
				say(p, "cage_empty", ChatFormatting.GRAY);
			} else if (!group(level, "cage" + i, Vec3.atCenterOf(pos), 40).isEmpty()) {
				say(p, "cage_guarded", ChatFormatting.RED);
			} else {
				st.cages |= 1 << i;
				st.heroes++;
				st.setDirty();
				pay(p, 4);
				DoomFx.sound(level, Vec3.atCenterOf(pos), SoundEvents.CHAIN_BREAK, 1.4f, 0.8f);
				WarSoldierEntity h = WarSoldierEntity.create(level, Vec3.atBottomCenterOf(pos).add(0, -1, 1.4), st.faction, WarSoldierEntity.HERO, true, "freed");
				if (h != null) {
					h.goal = h.position().add(0, 0, 60);
				}
				p.sendSystemMessage(Component.translatable("message.projecthero.battleworld.freed", st.heroes).withStyle(ChatFormatting.GREEN));
			}
			return;
		}
	}

	// ================================================================ the pit

	static void pit(ServerPlayer p, BattleworldState st, BlockPos pos) {
		Lands.Site s = Lands.PITS[st.faction];
		if (s.away(pos.getX() - Lands.originX(st.epoch), pos.getZ()) > 30) {
			say(p, "pit_enemy", ChatFormatting.RED);
		} else if (pit != null) {
			say(p, "pit_busy", ChatFormatting.GRAY);
		} else {
			pit = new Pit(p.getUUID(), 0);
			pitWait = 3;
			DoomFx.sound(p.serverLevel(), p.position(), SoundEvents.BELL_BLOCK, 2, 0.7f);
			p.sendSystemMessage(Component.translatable(st.pit.contains(p.getUUID()) ? "message.projecthero.battleworld.pit_again" : "message.projecthero.battleworld.pit_start").withStyle(ChatFormatting.GOLD));
		}
	}

	private static void pitTick(ServerLevel level, BattleworldState st, int ox) {
		if (pit == null) {
			return;
		}
		Lands.Site s = Lands.PITS[st.faction];
		Vec3 mid = new Vec3(ox + s.x() + 0.5, s.y() + 1, s.z() + 0.5);
		List<WarSoldierEntity> left = group(level, "pit", mid, 40);
		if (!(level.getPlayerByUUID(pit.who) instanceof ServerPlayer p) || !p.isAlive() || p.distanceToSqr(mid) > 26 * 26) {
			left.forEach(WarSoldierEntity::leave);
			pit = null;
			return;
		}
		if (!left.isEmpty() || --pitWait > 0) {
			return;
		}
		if (pit.wave == PIT_WAVES) {
			pit = null;
			if (st.pit.add(p.getUUID())) {
				st.setDirty();
				pay(p, PIT_PAY);
				p.sendSystemMessage(Component.translatable("message.projecthero.battleworld.pit_won", PIT_PAY).withStyle(ChatFormatting.GREEN));
			}
			DoomFx.sound(level, mid, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1, 1);
			return;
		}
		int army = Math.floorMod(st.faction + 1 + pit.wave, 4), n = 3 + pit.wave * 2;
		for (int i = 0; i < n; i++) {
			double a = i * Math.PI * 2 / n;
			WarSoldierEntity.create(level, mid.add(Math.cos(a) * 12, 0, Math.sin(a) * 12), army, i == 0 && pit.wave == 2 ? WarSoldierEntity.COMMANDER : WarSoldierEntity.FIGHTER, false, "pit");
		}
		pit = new Pit(pit.who, pit.wave + 1);
		pitWait = 3;
		p.displayClientMessage(Component.translatable("message.projecthero.battleworld.pit_wave", pit.wave, PIT_WAVES).withStyle(ChatFormatting.GOLD), true);
	}

	// ================================================================ who fell, who was healed, who is paid

	/** {@code WarSoldierEntity.die}. */
	public static void fell(ServerLevel level, WarSoldierEntity s, ServerPlayer by) {
		if (War.fell(level, s, by)) {
			return;
		}
		if (by != null && !s.ours() && !s.group.equals("pit") && level.dimension() == ClosedWorld.BATTLEWORLD) {
			if (s.role() == WarSoldierEntity.COMMANDER || level.random.nextInt(s.army() == Lands.DEAD ? 5 : 3) == 0) {
				pay(by, s.role() == WarSoldierEntity.COMMANDER ? 6 : 1);
			}
		}
	}

	public static void heal(ServerPlayer p, WarSoldierEntity s) {
		if (p.getCooldowns().isOnCooldown(net.minecraft.world.item.Items.PAPER)) { // the hand needs a moment; paper stands for a bandage
			return;
		}
		p.getCooldowns().addCooldown(net.minecraft.world.item.Items.PAPER, 25);
		s.heal(12);
		p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
		DoomFx.forced(p.serverLevel(), net.minecraft.core.particles.ParticleTypes.HEART, s.position().add(0, 1.6, 0), 4, 0.3, 0);
		War.worked(p, 0.7f);
	}

	static void pay(ServerPlayer p, int marks) {
		for (int left = marks; left > 0; left -= 64) {
			ItemStack stack = new ItemStack(BattleworldItems.MARK, Math.min(64, left));
			if (!p.getInventory().add(stack)) {
				p.drop(stack, false);
			}
		}
		p.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, net.minecraft.sounds.SoundSource.PLAYERS, 0.6f, 0.7f);
	}

	static void say(ServerPlayer p, String key, ChatFormatting ink) {
		p.displayClientMessage(Component.translatable("message.projecthero.battleworld." + key).withStyle(ink), true);
	}
}
