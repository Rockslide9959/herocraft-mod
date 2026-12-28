package com.projecthero.mod.incursion.latveria;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import com.mojang.serialization.Codec;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.cinematic.Cinematics;
import com.projecthero.mod.doctordoom.DoomFx;
import com.projecthero.mod.doctordoom.DoomItems;
import com.projecthero.mod.event.boss.BigBossKills;
import com.projecthero.mod.incursion.Incursion;
import com.projecthero.mod.incursion.IncursionItems;
import com.projecthero.mod.incursion.IncursionState;
import com.projecthero.mod.incursion.entity.AmethystEntity;
import com.projecthero.mod.incursion.entity.EmeraldEntity;
import com.projecthero.mod.incursion.entity.HaazarethEntity;
import com.projecthero.mod.incursion.entity.HeliodorEntity;
import com.projecthero.mod.incursion.entity.HexEntity;
import com.projecthero.mod.incursion.entity.IncursionDoomEntity;
import com.projecthero.mod.incursion.entity.WitchHexEntity;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 The Incursion, part 3: Doom's castle while the other Earth is on its way. Heliodor holds the way to the bridge; Emerald and Amethyst
 * fight together in the courtyard, and Doom restores one who falls long before her sister; then he receives the players on his throne and fights
 * with all four stages. Beating him stops the Incursion. How far they got ({@link IncursionState#castle}) and how much of him is left are saved;
 * the fighters themselves aren't. Whoever is thrown out here lands at the edge of the land, not 1500 blocks away.
 */
public final class LatveriaCastle {
	/** {@link IncursionState#castle}: who stands in the way. */
	public static final int HELIODOR = 0, PAIR = 1, THRONE = 2;
	/** A witch who kneels this long while her sister still fights is raised again, once each. */
	public static final int RESTORES = 900;
	/** He got to his feet for them before: from then on they see the short one. */
	public static final AttachmentType<Boolean> SEEN = AttachmentRegistry.create(ProjectHeroMod.id("latveria_throne_seen"), b -> b.persistent(Codec.BOOL).copyOnDeath().initializer(() -> false));

	/** Seconds on the roof above the hall. */
	private static final java.util.Map<UUID, Integer> ROOF = new java.util.HashMap<>();
	private static UUID heliodor, emerald, amethyst, doom;
	private static boolean heliodorDown, fighting, scene;
	private static int kneels, empty, froze;

	private LatveriaCastle() {
	}

	static void initialize() {
		// the field registers it
	}

	static void clear() {
		heliodor = emerald = amethyst = doom = null;
		heliodorDown = fighting = scene = false;
		kneels = empty = froze = 0;
		ROOF.clear();
	}

	/** Everybody of his goes; how far the players got stays. */
	static void reset(ServerLevel level) {
		if (level != null) {
			if (get(level, heliodor) instanceof HeliodorEntity h) {
				h.slipAway();
			}
			for (UUID id : new UUID[] { emerald, amethyst }) {
				if (get(level, id) instanceof HaazarethEntity h) {
					h.slipAway();
				}
			}
			if (get(level, doom) instanceof IncursionDoomEntity d) {
				keep(level, d, 0.1f);
				d.vanish();
			}
		}
		clear();
	}

	private static Entity get(ServerLevel level, UUID id) {
		Entity e = id == null ? null : level.getEntity(id);
		return e != null && e.isAlive() ? e : null;
	}

	/** Heliodor fled from the bridge. */
	static void down(Entity e) {
		if (e.getUUID().equals(heliodor)) {
			heliodorDown = true;
		}
	}

	/** Somebody fights in the castle or before it: no patrols meanwhile. */
	static boolean busy() {
		return heliodor != null || emerald != null || amethyst != null || fighting || scene;
	}

	// ================================================================ where

	/** In the castle, on its bridge or on the hill before it. */
	public static boolean near(ServerLevel level, Vec3 p) {
		return Latveria.places(level).near().contains(Latveria.local(level, p));
	}

	private static boolean court(ServerLevel level, Entity e) {
		return Latveria.places(level).courtBox().contains(Latveria.local(level, e.position()));
	}

	private static boolean hall(ServerLevel level, Entity e) {
		return Latveria.places(level).hallBox().contains(Latveria.local(level, e.position()));
	}

	// ================================================================ every tick of the countdown

	static void tick(ServerLevel level, List<ServerPlayer> in, IncursionState st) {
		List<ServerPlayer> here = in.stream().filter(p -> near(level, p.position())).toList();
		if (here.isEmpty()) {
			if (busy() && level.players().stream().noneMatch(Cinematics::playing) && ++empty > 200) {
				reset(level);
			}
			return;
		}
		empty = 0;
		switch (st.castle) {
			case HELIODOR -> bridge(level, here, st);
			case PAIR -> courtyard(level, here, st);
			default -> throne(level, here, st);
		}
	}

	private static void next(ServerLevel level, List<ServerPlayer> here, IncursionState st, int castle, String key) {
		st.castle = castle;
		st.setDirty();
		tell(here, key);
		for (ServerPlayer p : here) {
			p.playNotifySound(SoundEvents.BELL_BLOCK, net.minecraft.sounds.SoundSource.HOSTILE, 1.2f, 0.5f);
		}
	}

	private static void bridge(ServerLevel level, List<ServerPlayer> here, IncursionState st) {
		if (heliodorDown) {
			heliodor = null;
			heliodorDown = false;
			next(level, here, st, PAIR, "message.projecthero.castle.court");
			return;
		}
		Vec3 hill = Latveria.at(level, Latveria.places(level).hill());
		if (get(level, heliodor) instanceof HeliodorEntity h) {
			ServerPlayer p = nearest(h, here);
			if (level.getGameTime() % 20 == 0 && p.distanceToSqr(h) > 44 * 44 && court(level, p)) { // past her, over the wall
				Vec3 at = Latveria.at(level, Latveria.places(level).court());
				DoomFx.poof(level, h.position());
				h.teleportTo(at.x, at.y, at.z);
				DoomFx.poof(level, at);
			}
			return;
		}
		heliodor = null;
		if (level.getGameTime() % 20 != 0) {
			return;
		}
		ServerPlayer who = here.stream().filter(p -> p.position().distanceToSqr(hill) < 34 * 34 || court(level, p) || hall(level, p)).findFirst().orElse(null);
		if (who == null) {
			return;
		}
		boolean inside = who.position().distanceToSqr(hill) >= 34 * 34;
		HeliodorEntity h = IncursionItems.HELIODOR.create(level);
		if (h == null) {
			return;
		}
		Vec3 at = inside ? Latveria.at(level, Latveria.places(level).court()) : Latveria.at(level, Latveria.places(level).strike());
		h.guard = true;
		h.setHome(at, 0);
		level.addFreshEntity(h);
		DoomFx.poof(level, at);
		heliodor = h.getUUID();
		tell(here, "message.projecthero.castle.bridge");
	}

	// ================================================================ the pair

	private static void courtyard(ServerLevel level, List<ServerPlayer> here, IncursionState st) {
		putOut(level, here);
		HaazarethEntity e = get(level, emerald) instanceof HaazarethEntity h ? h : null, a = get(level, amethyst) instanceof HaazarethEntity h ? h : null;
		if (e == null || a == null) {
			if (level.getGameTime() % 20 == 0 && here.stream().anyMatch(p -> court(level, p))) {
				emerald = raise(level, IncursionItems.EMERALD, Latveria.places(level).emerald(), here.size());
				amethyst = raise(level, IncursionItems.AMETHYST, Latveria.places(level).amethyst(), here.size());
				kneels = 0;
				tell(here, "message.projecthero.castle.pair");
			}
			return;
		}
		if (e.down() && a.down()) {
			e.slipAway();
			a.slipAway();
			emerald = amethyst = null;
			next(level, here, st, THRONE, "message.projecthero.castle.throne");
			return;
		}
		HaazarethEntity fallen = e.down() ? e : a.down() ? a : null;
		if (fallen == null) {
			kneels = 0;
		} else if (fallen.restored() == 0 && ++kneels >= RESTORES) {
			kneels = 0;
			fallen.restore(level, 0.5f);
			tell(here, "message.projecthero.castle.restored");
		}
		if (froze > 0) {
			froze--;
		} else if (!a.down() && a.action() == HaazarethEntity.IDLE) { // where one freezes them, the other's dead rise
			ServerPlayer held = here.stream().filter(p -> p.getVehicle() instanceof WitchHexEntity && p.distanceToSqr(a) < 40 * 40).findFirst().orElse(null);
			if (held != null) {
				a.begin(level, AmethystEntity.DEAD, held);
				froze = 200;
			}
		}
		if (level.getGameTime() % 40 == 0) { // they don't let themselves be left behind
			for (HaazarethEntity w : new HaazarethEntity[] { e, a }) {
				ServerPlayer p = nearest(w, here);
				if (!w.down() && p.distanceToSqr(w) > 40 * 40 && court(level, p)) {
					DoomFx.poof(level, w.position());
					Vec3 at = Latveria.at(level, w == e ? Latveria.places(level).emerald() : Latveria.places(level).amethyst()).add(0, 0, 10);
					w.teleportTo(at.x, at.y, at.z);
					DoomFx.poof(level, at);
				}
			}
		}
	}

	private static UUID raise(ServerLevel level, EntityType<? extends HaazarethEntity> type, Vec3 place, int fighters) {
		HaazarethEntity old = get(level, type == IncursionItems.EMERALD ? emerald : amethyst) instanceof HaazarethEntity h ? h : null;
		if (old != null) {
			return old.getUUID();
		}
		HaazarethEntity w = type.create(level);
		if (w == null) {
			return null;
		}
		w.setHome(Latveria.at(level, place), 0, fighters);
		level.addFreshEntity(w);
		DoomFx.poof(level, w.position());
		return w.getUUID();
	}

	/** Nobody gets to him past his witches. */
	private static void putOut(ServerLevel level, List<ServerPlayer> here) {
		for (ServerPlayer p : here) {
			if (hall(level, p)) {
				Vec3 at = Latveria.at(level, Latveria.places(level).court());
				HexEntity.open(level, HexEntity.DOOR, p.position(), p.getYRot(), 1.5f, 24, null);
				p.stopRiding();
				p.teleportTo(level, at.x, at.y, at.z, 180, 0);
				p.resetFallDistance();
				p.sendSystemMessage(LatveriaDefence.doom("witches"));
			}
		}
	}

	// ================================================================ Doom

	private static void throne(ServerLevel level, List<ServerPlayer> here, IncursionState st) {
		if (scene) {
			if (level.players().stream().noneMatch(p -> sees(p))) {
				rise(level, here, st);
			}
			return;
		}
		IncursionDoomEntity d = get(level, doom) instanceof IncursionDoomEntity x ? x : null;
		if (fighting) {
			if (d == null) { // lost with his chunk: he sits there again
				fighting = false;
				doom = null;
				return;
			}
			if (level.getGameTime() % 20 == 0) {
				keep(level, d, 0);
				fetch(level, here);
				if (nearest(d, here).distanceToSqr(d) > 52 * 52) {
					if (here.stream().anyMatch(p -> court(level, p))) {
						Vec3 at = Latveria.at(level, Latveria.places(level).outside());
						HexEntity.open(level, HexEntity.DOOR, d.position(), d.getYRot(), 1.7f, 30, d);
						HexEntity.open(level, HexEntity.DOOR, at, 0, 1.7f, 30, d);
						d.teleportTo(at.x, at.y, at.z);
					} else if (nearest(d, here).distanceToSqr(d) > Mth.square(Latveria.places(level).reach()) && ++froze > 15) { // nobody left in his house
						reset(level);
					}
				} else {
					froze = 0;
				}
			}
			return;
		}
		if (d == null) {
			Vec3 seat = Latveria.at(level, Latveria.places(level).seat());
			if (level.getGameTime() % 10 == 0 && level.isPositionEntityTicking(net.minecraft.core.BlockPos.containing(seat)) /* sooner he can't be found again, and a second one would sit there */ && here.stream().anyMatch(p -> Latveria.local(level, p.position()).z < Latveria.places(level).gateV())) {
				d = IncursionDoomEntity.throne(level, seat, here.size(), LatveriaCastle::beaten);
				doom = d == null ? null : d.getUUID();
			}
			return;
		}
		if (here.stream().noneMatch(p -> hall(level, p) && Latveria.local(level, p.position()).z < Latveria.places(level).sitV())) {
			return;
		}
		scene = true;
		boolean brief = here.stream().allMatch(p -> p.getAttachedOrElse(SEEN, false));
		LatveriaScenes.Cut cut = brief ? LatveriaScenes.THRONE_SHORT : LatveriaScenes.THRONE;
		Vec3 middle = Latveria.at(level, Latveria.places(level).hall());
		for (int i = 0; i < here.size(); i++) {
			ServerPlayer p = here.get(i);
			double[] r = LatveriaScenes.row(i);
			Vec3 at = middle.add(r[0], 0, r[1]), body = at.add(cut.body(0, i));
			p.stopRiding();
			p.setAttached(SEEN, true);
			p.teleportTo(level, body.x, body.y, body.z, 180, 0);
			p.resetFallDistance();
			Cinematics.play(p, cut, at, 180, Latveria.at(level, Latveria.places(level).hallFrame()), i, null, new Cinematics.Director() {
				@Override
				public void finish(ServerPlayer who) {
					who.teleportTo(level, at.x, at.y, at.z, 180, 0);
				}
			});
		}
	}

	private static boolean sees(ServerPlayer p) {
		String s = Cinematics.scene(p);
		return LatveriaScenes.THRONE.id.equals(s) || LatveriaScenes.THRONE_SHORT.id.equals(s);
	}

	/** Nobody hides from him on his own roof. */
	private static void fetch(ServerLevel level, List<ServerPlayer> here) {
		for (ServerPlayer p : here) {
			Vec3 c = Latveria.local(level, p.position());
			LatveriaPlaces q = Latveria.places(level);
			if (c.y < q.roofLow() || c.y > q.roofHigh() || !q.hallBox().contains(c.x, q.hall().y, c.z) || c.y < q.roofLow() + 10 && !p.onGround()) {
				ROOF.remove(p.getUUID());
			} else if (ROOF.merge(p.getUUID(), 1, Integer::sum) > 5) {
				ROOF.remove(p.getUUID());
				Vec3 at = Latveria.at(level, Latveria.places(level).hall());
				HexEntity.open(level, HexEntity.DOOR, p.position(), p.getYRot(), 1.5f, 24, null);
				p.stopRiding();
				p.teleportTo(level, at.x, at.y, at.z, 180, 0);
				p.resetFallDistance();
			}
		}
	}

	private static void rise(ServerLevel level, List<ServerPlayer> here, IncursionState st) {
		scene = false;
		if (get(level, doom) instanceof IncursionDoomEntity d) {
			d.rise(level, Latveria.at(level, Latveria.places(level).floor()), st.doomLeft > 0 ? st.doomLeft : 1);
			fighting = true;
			froze = 0;
		}
	}

	/** Remembers how much of him is left; {@code rests}: what he gets back because they are gone. */
	private static void keep(ServerLevel level, IncursionDoomEntity d, float rests) {
		if (fighting) {
			IncursionState st = IncursionState.get(level.getServer());
			st.doomLeft = Math.min(1, d.getHealth() / d.getMaxHealth() + rests);
			st.setDirty();
		}
	}

	/** Doom is beaten in his own house: the other Earth turns away. */
	private static void beaten(ServerLevel level, IncursionDoomEntity d) {
		List<ServerPlayer> in = new ArrayList<>(level.players().stream().filter(p -> p.isAlive() && !p.isSpectator() && !Cinematics.playing(p) && (p.distanceToSqr(d) < 72 * 72 || near(level, p.position()))).toList());
		in.sort(Comparator.comparingDouble(p -> p.distanceToSqr(d)));
		d.discard();
		clear();
		IncursionState st = IncursionState.get(level.getServer());
		st.quiet = LatveriaDefence.DAY;
		com.projecthero.mod.incursion.other.OtherEarth.saved(level.getServer());
		Incursion.end(level.getServer(), "message.projecthero.incursion.stopped");
		boolean there = LatveriaDefence.ready(level);
		for (int i = 0; i < in.size(); i++) {
			ServerPlayer p = in.get(i);
			p.setAttached(LatveriaDefence.HUNTED, 0);
			if (there) {
				LatveriaDefence.stage(level, p, LatveriaScenes.FALLS, Latveria.places(level).strike(), i, false, LatveriaCastle::reward);
			} else {
				reward(p);
			}
		}
		LatveriaDefence.settle(level, in);
	}

	/** The same as the Doomsday Clock gave: a Shard of Doom's armour, the tally, experience; and his trophy the first time. */
	public static void reward(ServerPlayer p) {
		BigBossKills.record(p, "doctor_doom");
		ItemStack shard = new ItemStack(DoomItems.SHARD);
		if (!p.getInventory().add(shard)) {
			p.drop(shard, false);
		}
		ExperienceOrb.award(p.serverLevel(), p.position(), 1800);
		LatveriaDefence.reward(p);
		p.sendSystemMessage(Component.translatable("message.projecthero.castle.won").withStyle(ChatFormatting.GOLD));
	}

	// ================================================================ helpers

	private static ServerPlayer nearest(Entity e, List<ServerPlayer> here) {
		return here.stream().min(Comparator.comparingDouble(e::distanceToSqr)).orElseThrow();
	}

	private static void tell(List<ServerPlayer> in, String key) {
		in.forEach(p -> p.sendSystemMessage(Component.translatable(key).withStyle(ChatFormatting.RED)));
	}

	/** Tests and commands: jumps to who stands in the way. */
	public static void force(ServerLevel level, int castle) {
		reset(level);
		IncursionState st = IncursionState.get(level.getServer());
		st.castle = castle;
		st.doomLeft = 0;
		st.setDirty();
	}

	/** Him, while he is there (tests). */
	public static IncursionDoomEntity doom(ServerLevel level) {
		return get(level, doom) instanceof IncursionDoomEntity d ? d : null;
	}

	public static HaazarethEntity witch(ServerLevel level, boolean green) {
		return get(level, green ? emerald : amethyst) instanceof HaazarethEntity h ? h : null;
	}
}
