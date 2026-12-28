package com.projecthero.mod.incursion.latveria;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.mojang.serialization.Codec;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.cinematic.Cinematics;
import com.projecthero.mod.city.big.CitySites;
import com.projecthero.mod.doctordoom.DoomFx;
import com.projecthero.mod.doctordoom.entity.DoombotEntity;
import com.projecthero.mod.incursion.IncursionConfig;
import com.projecthero.mod.incursion.IncursionItems;
import com.projecthero.mod.incursion.IncursionState;
import com.projecthero.mod.incursion.entity.DoombotCaptainEntity;
import com.projecthero.mod.incursion.entity.HeliodorEntity;
import com.projecthero.mod.incursion.entity.HexEntity;
import com.projecthero.mod.incursion.entity.IncursionDoomEntity;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: who defends Latveria. <b>Before the Incursion</b> whoever enters is warned and then gets wave after wave: twelve Doombots in three
 * groups, their Captain, Heliodor, and Doom himself on the hill before his bridge. While the other Earth is on its way, <b>patrols</b> of three to
 * six bots hunt whoever is in the land instead. <b>A deadly blow</b> here throws you about 1500 blocks back the way you came
 * ({@link #thrown}) and his patrols are stronger against you for a day; if that happened to you in the last ten minutes, you die as anywhere ({@link #spares}). Beating him gives his trophy, once per player, and a day of quiet.
 *
 * <p>The fight itself isn't saved: after a restart it begins again with the warning. What must last is: {@link #HUNTED}, {@link #TROPHY}, {@link #SEEN},
 * {@link #BACK} on the player and the quiet days in {@link IncursionState}.
 */
public final class LatveriaDefence {
	public enum Step {
		NONE, WARNING, BOTS, CAPTAIN, WITCH, DOOM
	}

	public static final int GROUPS = 3, GROUP = 4, DAY = 24000;
	private static final String TAG = "projecthero.latveria_bot";
	private static final TicketType<ChunkPos> TICKET = TicketType.create("projecthero_latveria", Comparator.comparingLong(ChunkPos::toLong), 100);

	/** Ticks (while online) his patrols are stronger against this player. */
	public static final AttachmentType<Integer> HUNTED = AttachmentRegistry.create(ProjectHeroMod.id("latveria_hunted"), b -> b.persistent(Codec.INT).copyOnDeath().initializer(() -> 0));
	public static final AttachmentType<Boolean> TROPHY = AttachmentRegistry.create(ProjectHeroMod.id("latveria_trophy"), b -> b.persistent(Codec.BOOL).copyOnDeath().initializer(() -> false));
	public static final AttachmentType<Boolean> SEEN = AttachmentRegistry.create(ProjectHeroMod.id("latveria_seen"), b -> b.persistent(Codec.BOOL).copyOnDeath().initializer(() -> false));
	/** Where they came from through the shard's portal. */
	public static final AttachmentType<GlobalPos> BACK = AttachmentRegistry.create(ProjectHeroMod.id("latveria_back"), b -> b.persistent(GlobalPos.CODEC).copyOnDeath());

	/** When (overworld game time) he last threw them out instead of killing them. Nobody is told about it (user). */
	public static final AttachmentType<Long> SPARED = AttachmentRegistry.create(ProjectHeroMod.id("latveria_spared"), b -> b.persistent(Codec.LONG).copyOnDeath());
	/** For so long after that his blows kill. */
	public static final int SPARES = 12000;

	private record Later(long at, Runnable run) {
	}

	private static Step step = Step.NONE;
	private static int since, group, empty, patrol, away;
	private static boolean patrols, coming;
	private static final Set<UUID> BOTS = new HashSet<>();
	private static UUID boss;
	/** The Captain fell, or the witch fled: they weren't only left behind. */
	private static boolean bossDown;
	private static float doomLeft;
	private static final List<Later> LATER = new ArrayList<>();
	/** Where each of them came into the land; who has had the warning this time. */
	private static final Map<UUID, Vec3> ENTRY = new HashMap<>();
	private static final Set<UUID> WARNED = new HashSet<>();

	private LatveriaDefence() {
	}

	static void initialize() {
		LatveriaScenes.initialize();
		ResourceLocation first = ProjectHeroMod.id("latveria_fall");
		ServerLivingEntityEvents.ALLOW_DEATH.addPhaseOrdering(first, Event.DEFAULT_PHASE); // before powers that refuse to die: they fall too
		ServerLivingEntityEvents.ALLOW_DEATH.register(first, (e, source, amount) -> !(e instanceof ServerPlayer p && falls(p, source)));
		ServerLivingEntityEvents.AFTER_DEATH.register((e, source) -> {
			if (e instanceof ServerPlayer p && (ENTRY.containsKey(p.getUUID()) || WARNED.contains(p.getUUID()))) { // whoever comes back is warned again
				ENTRY.remove(p.getUUID());
				WARNED.remove(p.getUUID());
				com.projecthero.mod.incursion.machines.Machines.fell(p); // it stays where they fell, as when they are thrown out
			}
		});
		ServerEntityEvents.ENTITY_LOAD.register((e, level) -> {
			if (e instanceof DoombotEntity && e.getTags().contains(TAG) && !BOTS.contains(e.getUUID())) {
				later(level, 1, e::discard); // from before a restart
			}
		});
	}

	static void clear() {
		reset(null);
		BOTS.clear();
		LATER.clear();
		ENTRY.clear();
		WARNED.clear();
		patrols = false;
	}

	public static Step step() {
		return step;
	}

	public static void later(ServerLevel level, int ticks, Runnable r) {
		LATER.add(new Later(level.getServer().getTickCount() + ticks, r));
	}

	// ================================================================ every tick

	public static void serverTick(MinecraftServer server) {
		if (!LATER.isEmpty()) {
			List<Later> due = LATER.stream().filter(l -> l.at <= server.getTickCount()).toList();
			LATER.removeAll(due);
			due.forEach(l -> l.run.run());
		}
		ServerLevel level = LatveriaSite.home(server);
		if (level == null || !server.tickRateManager().runsNormally()) {
			return;
		}
		if (server.getTickCount() % 20 == 0) {
			for (ServerPlayer p : server.getPlayerList().getPlayers()) {
				int h = p.getAttachedOrElse(HUNTED, 0);
				if (h > 0) {
					p.setAttached(HUNTED, Math.max(0, h - 20));
				}
			}
		}
		IncursionState st = IncursionState.get(server);
		boolean on = IncursionConfig.get().latveriaDefends;
		List<ServerPlayer> in = on ? inside(level) : List.of();
		if (in.isEmpty()) {
			if (step != Step.NONE || patrols) {
				if (++empty > 200 && level.players().stream().noneMatch(Cinematics::playing) || !on) {
					reset(level);
				}
			}
			return;
		}
		empty = 0;
		for (ServerPlayer p : in) {
			ENTRY.putIfAbsent(p.getUUID(), p.position());
		}
		boolean incursion = st.phase == IncursionState.Phase.COUNTDOWN;
		if (incursion != patrols && (incursion || step == Step.NONE)) {
			reset(level);
			patrols = incursion;
			patrol = 300;
		}
		if (server.getTickCount() % 20 == 0) {
			follow(level, in);
			warnNew(level, in);
		}
		if (incursion) {
			LatveriaCastle.tick(level, in, st);
			if (!LatveriaCastle.busy()) {
				patrols(level, in);
			}
		} else if (st.phase == IncursionState.Phase.NONE && st.quiet <= 0) {
			waves(level, in);
		}
	}

	/** Who counts: in the land, alive, playing for real, in no scene. */
	private static List<ServerPlayer> inside(ServerLevel level) {
		List<ServerPlayer> l = new ArrayList<>();
		for (ServerPlayer p : level.players()) {
			if (p.isAlive() && !p.isSpectator() && !p.isCreative() && !Cinematics.playing(p) && !com.projecthero.mod.incursion.hold.Holding.holds(p) && Latveria.in(p)) {
				l.add(p);
			}
		}
		return l;
	}

	/** Everything back to before anybody came. */
	private static void reset(ServerLevel level) {
		LatveriaCastle.reset(level);
		if (level != null) {
			for (UUID id : BOTS) {
				if (level.getEntity(id) instanceof Entity e) {
					DoomFx.poof(level, e.position());
					e.discard();
				}
			}
			if (boss != null) {
				Entity b = level.getEntity(boss);
				if (b instanceof HeliodorEntity h) {
					h.slipAway();
				} else if (b instanceof IncursionDoomEntity d) {
					d.vanish();
				} else if (b != null) {
					b.discard();
				}
			}
		}
		BOTS.clear();
		boss = null;
		step = Step.NONE;
		since = group = away = 0;
		coming = bossDown = false;
		doomLeft = 0;
		ENTRY.clear();
		WARNED.clear();
	}

	// ================================================================ the warning

	/** Scene 3 for whoever sees Latveria for the first time, a title for everybody else. */
	private static void warnNew(ServerLevel level, List<ServerPlayer> in) {
		List<ServerPlayer> fresh = in.stream().filter(p -> !WARNED.contains(p.getUUID())).toList();
		if (fresh.isEmpty()) {
			return;
		}
		boolean scene = fresh.stream().anyMatch(p -> !p.getAttachedOrElse(SEEN, false));
		if (scene && !ready(level) && away++ < 60) {
			return; // the castle is still being loaded
		}
		boolean canSee = ready(level);
		away = 0;
		List<ServerPlayer> show = new ArrayList<>();
		for (ServerPlayer p : fresh) {
			WARNED.add(p.getUUID());
			if (canSee && !LatveriaSite.of(level).first() /* its scene shows today's castle */ && !p.getAttachedOrElse(SEEN, false)) {
				show.add(p);
			} else {
				title(p, Component.translatable("title.projecthero.latveria").withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD), Component.translatable("title.projecthero.latveria.sub"));
				p.sendSystemMessage(doom("warning"));
				p.playNotifySound(SoundEvents.WARDEN_AMBIENT, SoundSource.HOSTILE, 1, 0.5f);
			}
		}
		for (int i = 0; i < show.size(); i++) {
			ServerPlayer p = show.get(i);
			Vec3 was = p.position();
			float yaw = p.getYRot();
			p.setAttached(SEEN, true);
			stage(level, p, LatveriaScenes.FIRST, Latveria.places(level).hill(), i, true, who -> who.teleportTo(level, was.x, was.y, was.z, yaw, 0));
		}
	}

	/** Puts somebody in a scene that is set on the hill; {@code then} also runs if it is cut short. */
	static void stage(ServerLevel level, ServerPlayer p, LatveriaScenes.Cut scene, Vec3 foot, int i, boolean row, java.util.function.Consumer<ServerPlayer> then) {
		double[] r = LatveriaScenes.row(i);
		Vec3 focus = Latveria.at(level, foot), at = row ? focus.add(r[0], 0, r[1]) : focus;
		Vec3 body = at.add(scene.body(0, i));
		p.stopRiding();
		p.teleportTo(level, body.x, body.y, body.z, 180, 0);
		Cinematics.play(p, scene, at, 180, Latveria.at(level, Latveria.places(level).hillFrame()), i, null, new Cinematics.Director() {
			@Override
			public void finish(ServerPlayer who) {
				then.accept(who);
			}

			@Override
			public void abort(ServerPlayer who, Cinematics.Reason why) {
				if (who != null && why != Cinematics.Reason.DIMENSION && who.isAlive()) {
					then.accept(who);
				}
			}
		});
	}

	/** Keeps the castle and the hill loaded; true once all of it that a scene shows is there. */
	static boolean ready(ServerLevel level) {
		LatveriaSite.Place p = LatveriaSite.of(level);
		boolean all = true;
		for (LatveriaPlaces.Load l : p.plan().places.load()) {
			ChunkPos c = new ChunkPos(p.x() + l.u() >> 4, p.z() + l.v() >> 4);
			level.getChunkSource().addRegionTicket(TICKET, c, l.radius(), c);
			int r = l.radius() - 2;
			for (int x = -r; all && x <= r; x++) {
				for (int z = -r; all && z <= r; z++) {
					all = level.getChunkSource().getChunkNow(c.x + x, c.z + z) != null;
				}
			}
		}
		return all;
	}

	// ================================================================ before the Incursion: the waves

	private static void go(Step s) {
		step = s;
		since = 0;
		bossDown = false;
		boss = null;
	}

	/** The Captain or the witch is beaten. */
	public static void down(Entity e) {
		if (e.getUUID().equals(boss)) {
			bossDown = true;
		}
		LatveriaCastle.down(e);
	}

	private static void waves(ServerLevel level, List<ServerPlayer> in) {
		since++;
		BOTS.removeIf(id -> level.getEntity(id) instanceof Entity e ? !e.isAlive() : true);
		boolean bossThere = boss != null && level.getEntity(boss) instanceof Entity e && e.isAlive();
		switch (step) {
			case NONE -> {
				if (in.stream().anyMatch(p -> WARNED.contains(p.getUUID()))) {
					go(Step.WARNING);
				}
			}
			case WARNING -> {
				if (since > 200) {
					group = 0;
					tell(in, "message.projecthero.latveria.bots");
					go(Step.BOTS);
					since = 899;
				}
			}
			case BOTS -> {
				if (LATER.isEmpty() && (BOTS.size() <= 1 && since > 60 || since >= 900)) {
					if (group < GROUPS) {
						ServerPlayer p = any(level, in);
						int n = GROUP + in.size() - 1 + (hunted(in) ? 1 : 0);
						for (int i = 0; i < n; i++) {
							arrive(level, p.position(), 13 + level.random.nextInt(5), i == 0 && group == 2 ? DoombotEntity.SENTINEL : i == 1 && group > 0 ? DoombotEntity.BRUISER : DoombotEntity.BLASTER);
						}
						group++;
						since = 0;
					} else if (BOTS.isEmpty() && since > 100) {
						tell(in, "message.projecthero.latveria.captain");
						go(Step.CAPTAIN);
					}
				}
			}
			case CAPTAIN -> {
				if (since == 80) {
					Vec3 at = beside(level, any(level, in).position(), 14);
					HexEntity.open(level, HexEntity.DOOR, at, yaw(at, any(level, in).position()), 1.7f, 50, null);
					later(level, HexEntity.OPENS + 4, () -> {
						DoombotCaptainEntity c = DoombotCaptainEntity.spawn(level, at.add(0, 0.6, 0), in.size());
						boss = c == null ? null : c.getUUID();
					});
				} else if (since > 130 && !bossThere && !bossDown) {
					since = 60; // left behind: he comes again
				} else if (bossThere && since % 20 == 0 && level.getEntity(boss) instanceof DoombotEntity c && in.stream().noneMatch(p -> p.distanceToSqr(c) < 60 * 60)) {
					Vec3 to = any(level, in).position(), at = beside(level, to, 16);
					HexEntity.open(level, HexEntity.DOOR, at, yaw(at, to), 1.7f, 34, null);
					c.teleportTo(at.x, at.y + 0.6, at.z);
				} else if (since > 130 && bossDown && (BOTS.isEmpty() || since > 1800)) {
					tell(in, "message.projecthero.latveria.witch");
					go(Step.WITCH);
				}
			}
			case WITCH -> {
				if (since > 60 && since % 20 == 0) {
					ready(level); // his scene comes next
				}
				if (since == 100) {
					HeliodorEntity h = IncursionItems.HELIODOR.create(level);
					if (h != null) {
						Vec3 to = any(level, in).position(), at = beside(level, to, 12);
						h.guard = true;
						h.setHome(at, yaw(at, to));
						level.addFreshEntity(h);
						DoomFx.poof(level, at);
						boss = h.getUUID();
					}
				} else if (since > 140 && !bossThere && !bossDown) {
					since = 60; // nobody was near: she waits for them again
				} else if (since > 140 && !bossThere) {
					go(Step.DOOM);
				}
			}
			case DOOM -> doom(level, in, bossThere);
		}
	}

	private static void doom(ServerLevel level, List<ServerPlayer> in, boolean there) {
		if (!coming) {
			if (since % 20 == 0 && since >= 80 && (ready(level) || since > 1200)) {
				coming = true;
				since = 0;
				for (int i = 0; i < in.size(); i++) {
					int n = i;
					stage(level, in.get(i), LatveriaScenes.COMES, Latveria.places(level).hill(), n, true, who -> {
					});
				}
				later(level, LatveriaScenes.COMES.length + 1, () -> comes(level));
				for (ServerPlayer p : in) { // skipped: he is there at once
					ENTRY.putIfAbsent(p.getUUID(), p.position());
				}
			}
			return;
		}
		if (boss == null) {
			comes(level); // everybody is out of the scene again
		} else if (!there && since > 20) { // they were too fast for him: he steps out beside them
			Vec3 to = any(level, in).position(), at = beside(level, to, 8);
			HexEntity.open(level, HexEntity.DOOR, at, yaw(at, to), 1.7f, 30, null);
			stand(level, at, yaw(at, to));
		} else if (there && level.getEntity(boss) instanceof IncursionDoomEntity d && remember(d)) {
			return;
		} else if (there && since % 40 == 0 && level.getEntity(boss) instanceof IncursionDoomEntity d) {
			ServerPlayer near = in.stream().min(Comparator.comparingDouble(d::distanceToSqr)).orElse(null);
			if (near != null && near.distanceToSqr(d) > 52 * 52) { // he follows them
				Vec3 at = beside(level, near.position(), 8);
				HexEntity.open(level, HexEntity.DOOR, d.position(), d.getYRot(), 1.7f, 30, d);
				HexEntity.open(level, HexEntity.DOOR, at, yaw(at, near.position()), 1.7f, 30, d);
				d.teleportTo(at.x, at.y, at.z);
			}
		}
	}

	private static void comes(ServerLevel level) {
		if (step != Step.DOOM || !coming || boss != null) {
			return;
		}
		stand(level, Latveria.at(level, Latveria.places(level).strike()), 0);
	}

	private static boolean remember(IncursionDoomEntity d) {
		doomLeft = d.getHealth();
		return false;
	}

	private static void stand(ServerLevel level, Vec3 at, float yaw) {
		IncursionDoomEntity d = IncursionDoomEntity.spawn(level, at, yaw, Math.max(1, inside(level).size()), LatveriaDefence::beaten);
		if (d != null && doomLeft > 0) {
			d.setHealth(Math.min(doomLeft, d.getMaxHealth()));
		}
		boss = d == null ? null : d.getUUID();
		since = 0;
	}

	/** He kneels, says his piece and leaves. */
	static void beaten(ServerLevel level, IncursionDoomEntity doom) {
		List<ServerPlayer> in = new ArrayList<>(level.players().stream().filter(p -> p.isAlive() && !p.isSpectator() && !Cinematics.playing(p) && p.distanceToSqr(doom) < 72 * 72).toList());
		in.sort(Comparator.comparingDouble(p -> p.distanceToSqr(doom)));
		doom.discard();
		boolean there = level.getChunkSource().getChunkNow(BlockPos.containing(Latveria.at(level, Latveria.places(level).strike())).getX() >> 4, BlockPos.containing(Latveria.at(level, Latveria.places(level).strike())).getZ() >> 4) != null;
		IncursionState st = IncursionState.get(level.getServer());
		st.quiet = DAY;
		st.setDirty();
		for (int i = 0; i < in.size(); i++) {
			ServerPlayer p = in.get(i);
			p.setAttached(HUNTED, 0);
			if (there) {
				stage(level, p, LatveriaScenes.FALLS, Latveria.places(level).strike(), i, false, LatveriaDefence::reward);
			} else {
				reward(p);
			}
		}
		boss = null;
		reset(level);
		in.forEach(p -> WARNED.add(p.getUUID()));
	}

	/** The fight in the castle is over: nothing of his is left in the land, and nobody is warned again. */
	static void settle(ServerLevel level, List<ServerPlayer> in) {
		reset(level);
		patrols = false;
		in.forEach(p -> WARNED.add(p.getUUID()));
	}

	/** Once per player: his trophy. */
	public static void reward(ServerPlayer p) {
		if (!p.getAttachedOrElse(TROPHY, false)) {
			p.setAttached(TROPHY, true);
			ItemStack s = new ItemStack(IncursionItems.TROPHY_ITEM);
			if (!p.getInventory().add(s)) {
				p.drop(s, false);
			}
			p.sendSystemMessage(Component.translatable("message.projecthero.latveria.trophy").withStyle(ChatFormatting.GOLD));
		}
		ExperienceOrb.award(p.serverLevel(), p.position(), 1200);
		p.sendSystemMessage(Component.translatable("message.projecthero.latveria.quiet").withStyle(ChatFormatting.GREEN));
	}

	// ================================================================ while the other Earth is coming: patrols

	private static void patrols(ServerLevel level, List<ServerPlayer> in) {
		BOTS.removeIf(id -> level.getEntity(id) instanceof Entity e ? !e.isAlive() : true);
		if (BOTS.size() > 1 || !LATER.isEmpty() || --patrol > 0) {
			return;
		}
		ServerPlayer p = any(level, in);
		boolean hunted = p.getAttachedOrElse(HUNTED, 0) > 0;
		int n = 3 + level.random.nextInt(4) + (hunted ? 2 : 0);
		for (int i = 0; i < n; i++) {
			arrive(level, p.position(), 16 + level.random.nextInt(8), i == 0 && (hunted || n > 4) ? DoombotEntity.SENTINEL : i == 1 || i == 2 && hunted ? DoombotEntity.BRUISER : DoombotEntity.BLASTER);
		}
		if (hunted && level.random.nextInt(3) == 0) {
			Vec3 at = beside(level, p.position(), 16);
			later(level, 40, () -> {
				DoombotCaptainEntity c = DoombotCaptainEntity.spawn(level, at.add(0, 0.6, 0), in.size());
				if (c != null) {
					track(c);
				}
			});
		}
		tell(in, "message.projecthero.latveria.patrol");
		patrol = (hunted ? 400 : 800) + level.random.nextInt(600);
	}

	// ================================================================ the bots

	/** One Doombot steps out of a green portal about {@code away} blocks from {@code from}. */
	public static void arrive(ServerLevel level, Vec3 from, double away, byte role) {
		Vec3 at = beside(level, from, away);
		HexEntity.open(level, HexEntity.DOOR, at, yaw(at, from), 1.2f, 44, null);
		later(level, HexEntity.OPENS + level.random.nextInt(8), () -> {
			DoombotEntity b = DoombotEntity.spawn(level, at.add(0, 0.4, 0), role);
			if (b != null) {
				track(b);
			}
		});
	}

	private static void track(DoombotEntity b) {
		BOTS.add(b.getUUID());
		b.addTag(TAG);
		b.setPersistenceRequired();
	}

	/** They hunt whoever is in the land: a bot that lost them comes out near them again. */
	private static void follow(ServerLevel level, List<ServerPlayer> in) {
		for (UUID id : List.copyOf(BOTS)) {
			if (level.getEntity(id) instanceof DoombotEntity b && b.isAlive() && in.stream().noneMatch(p -> p.distanceToSqr(b) < 60 * 60)) {
				Vec3 to = any(level, in).position(), at = beside(level, to, 20);
				HexEntity.open(level, HexEntity.DOOR, at, yaw(at, to), 1.2f, 34, null);
				b.teleportTo(at.x, at.y + 0.5, at.z);
			}
		}
	}

	private static ServerPlayer any(ServerLevel level, List<ServerPlayer> in) {
		return in.get(level.random.nextInt(in.size()));
	}

	private static boolean hunted(List<ServerPlayer> in) {
		return in.stream().anyMatch(p -> p.getAttachedOrElse(HUNTED, 0) > 0);
	}

	/** Ground about {@code away} blocks from {@code from}, as level with it as there is any. */
	public static Vec3 beside(ServerLevel level, Vec3 from, double away) {
		Vec3 best = from;
		double fault = Double.MAX_VALUE;
		for (int i = 0; i < 12; i++) {
			double a = level.random.nextDouble() * Math.PI * 2, x = Math.floor(from.x + Math.cos(a) * away) + 0.5, z = Math.floor(from.z + Math.sin(a) * away) + 0.5;
			if (!level.isLoaded(BlockPos.containing(x, from.y, z))) {
				continue;
			}
			double y = DoombotEntity.groundAt(level, x, z, from.y), off = Math.abs(y - from.y);
			if (off < fault) {
				fault = off;
				best = new Vec3(x, y, z);
			}
			if (off < 3) {
				break;
			}
		}
		return best;
	}

	public static float yaw(Vec3 from, Vec3 to) {
		return (float) Math.toDegrees(Math.atan2(from.x - to.x, to.z - from.z));
	}

	// ================================================================ falling here

	private static boolean falls(ServerPlayer p, DamageSource source) {
		if (!IncursionConfig.get().latveriaDefends || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !Latveria.in(p) || Cinematics.playing(p) || step == Step.NONE && !patrols || !spares(p)) {
			return false;
		}
		thrown(p);
		return true;
	}

	/** Does he throw {@code p} out instead of killing them? At most once in ten minutes, which begin now if he does. */
	public static boolean spares(ServerPlayer p) {
		long now = p.server.overworld().getGameTime();
		Long last = p.getAttached(SPARED);
		if (last != null && now >= last && now - last < SPARES) {
			return false;
		}
		p.setAttached(SPARED, now);
		return true;
	}

	/** Out of the land, 1500 blocks back the way they came, on two hearts, with everything they own. From the castle's fights only to where the road enters. */
	public static void thrown(ServerPlayer p) {
		ServerLevel level = p.serverLevel();
		com.projecthero.mod.incursion.machines.Machines.fell(p);
		p.stopRiding();
		p.setHealth(Math.min(4, p.getMaxHealth()));
		for (MobEffectInstance e : List.copyOf(p.getActiveEffects())) {
			if (!e.getEffect().value().isBeneficial()) {
				p.removeEffect(e.getEffect());
			}
		}
		p.clearFire();
		boolean castle = patrols && LatveriaCastle.near(level, p.position());
		if (!castle) {
			p.setAttached(HUNTED, DAY);
		}
		GlobalPos to = castle ? GlobalPos.of(level.dimension(), BlockPos.containing(Latveria.at(level, Latveria.places(level).road()))) : landing(level, p);
		ServerLevel there = level.getServer().getLevel(to.dimension());
		ChunkPos c = new ChunkPos(to.pos());
		there.getChunkSource().addRegionTicket(TICKET, c, 4, c);
		ENTRY.remove(p.getUUID());
		WARNED.remove(p.getUUID());
		java.util.function.Consumer<ServerPlayer> land = who -> land(who, there, to.pos());
		boolean played = Cinematics.play(p, LatveriaScenes.THROW, p.position(), p.getYRot(), p.position(), 0, null, new Cinematics.Director() {
			@Override
			public void finish(ServerPlayer who) {
				land.accept(who);
			}

			@Override
			public void abort(ServerPlayer who, Cinematics.Reason why) {
				if (who != null) {
					land.accept(who);
				}
			}
		});
		if (!played) {
			land.accept(p);
		}
	}

	private static void land(ServerPlayer p, ServerLevel level, BlockPos about) {
		Vec3 at = firm(level, about);
		p.teleportTo(level, at.x, at.y, at.z, p.getYRot(), 0);
		p.setHealth(Math.min(4, p.getMaxHealth()));
		p.resetFallDistance();
		if (!Cinematics.play(p, LatveriaScenes.LAND, at, p.getYRot(), at, 0, null, new Cinematics.Director() {
			@Override
			public void finish(ServerPlayer who) {
				landed(who);
			}

			@Override
			public void abort(ServerPlayer who, Cinematics.Reason why) {
				if (who != null) {
					landed(who);
				}
			}
		})) {
			landed(p);
		}
	}

	private static void landed(ServerPlayer p) {
		p.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 100, 3, false, false));
		boolean near = Latveria.in(p);
		p.sendSystemMessage(Component.translatable(near ? "message.projecthero.castle.thrown" : "message.projecthero.latveria.thrown").withStyle(ChatFormatting.GREEN));
		if (!near) {
			p.sendSystemMessage(Component.translatable("message.projecthero.latveria.hunted").withStyle(ChatFormatting.GRAY));
		}
	}

	/** The way they came, 1500 blocks on: land, not water, no City, inside the border. */
	public static GlobalPos landing(ServerLevel level, ServerPlayer p) {
		if (level.dimension() == Latveria.DIMENSION) {
			GlobalPos b = p.getAttached(BACK);
			ServerLevel over = level.getServer().overworld();
			return b != null && level.getServer().getLevel(b.dimension()) != null && b.dimension() != Latveria.DIMENSION ? b : GlobalPos.of(over.dimension(), over.getSharedSpawnPos());
		}
		Vec3 middle = Vec3.atCenterOf(LatveriaSite.of(level).middle()), way = ENTRY.getOrDefault(p.getUUID(), p.position()).subtract(middle).multiply(1, 0, 1);
		double a0 = way.lengthSqr() < 100 ? Math.PI / 2 : Math.atan2(way.z, way.x);
		CitySites cities = CitySites.of(level);
		var chunks = level.getChunkSource();
		BlockPos dry = null;
		for (int i = 0; i < 90; i++) {
			double a = a0 + (i % 2 == 0 ? 1 : -1) * (i / 2) * 0.07, r = 1500 + level.random.nextInt(200) - 100;
			int x = (int) (p.getX() + Math.cos(a) * r), z = (int) (p.getZ() + Math.sin(a) * r);
			BlockPos at = new BlockPos(x, 64, z);
			if (!level.getWorldBorder().isWithinBounds(at) || Latveria.in(level, x, z) || cities != null && cities.cityNear(x >> 4, z >> 4, 2) != null) {
				continue;
			}
			if (dry == null) {
				dry = at;
			}
			int top = chunks.getGenerator().getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, chunks.randomState()),
					bed = chunks.getGenerator().getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, chunks.randomState());
			if (top == bed) {
				return GlobalPos.of(level.dimension(), at.atY(top));
			}
		}
		return GlobalPos.of(level.dimension(), dry != null ? dry : level.getSharedSpawnPos());
	}

	/** Somewhere to stand near there: open sky, no lava, no water if it can be helped. */
	private static Vec3 firm(ServerLevel level, BlockPos about) {
		BlockPos wet = null;
		for (int i = 0; i < 200; i++) {
			int r = i / 8, x = about.getX() + (i == 0 ? 0 : level.random.nextInt(2 * r + 3) - r - 1), z = about.getZ() + (i == 0 ? 0 : level.random.nextInt(2 * r + 3) - r - 1);
			BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
			var under = level.getBlockState(top.below());
			if (!under.getFluidState().isEmpty()) {
				if (wet == null && under.is(net.minecraft.world.level.block.Blocks.WATER)) {
					wet = top;
				}
				continue;
			}
			if (under.isFaceSturdy(level, top.below(), net.minecraft.core.Direction.UP) && !under.is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK) && level.getBlockState(top).getCollisionShape(level, top).isEmpty()) {
				return Vec3.atBottomCenterOf(top);
			}
		}
		return Vec3.atBottomCenterOf(wet != null ? wet : level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, about));
	}

	// ================================================================ the shard's portal

	/** Opens the way to the road into Latveria in front of {@code p}, or from there back to where they came from. False: not from here. */
	public static boolean openWay(ServerPlayer p) {
		ServerLevel from = p.serverLevel(), home = LatveriaSite.home(p.server);
		boolean back = home != null && from == home && Latveria.in(p);
		if (home == null || !back && com.projecthero.mod.server.HeroBorders.borderless(from.dimension()) || Cinematics.playing(p)) {
			return false;
		}
		Vec3 at = p.position().add(Vec3.directionFromRotation(0, p.getYRot()).scale(3)), ground = new Vec3(at.x, DoombotEntity.groundAt(from, at.x, at.z, p.getY()), at.z);
		if (Math.abs(ground.y - p.getY()) > 3) {
			ground = new Vec3(at.x, p.getY(), at.z);
		}
		Vec3 road = Latveria.at(home, Latveria.places(home).road());
		GlobalPos was = p.getAttached(BACK);
		ServerLevel to = back ? was == null || p.server.getLevel(was.dimension()) == null ? p.server.overworld() : p.server.getLevel(was.dimension()) : home;
		BlockPos spot = back ? was == null ? to.getSharedSpawnPos() : was.pos() : BlockPos.containing(road);
		ChunkPos c = new ChunkPos(spot);
		to.getChunkSource().addRegionTicket(TICKET, c, 4, c);
		HexEntity gate = HexEntity.open(from, HexEntity.GATE, ground, p.getYRot(), 1.6f, 400, p);
		if (gate == null) {
			return false;
		}
		gate.into(e -> {
			if (e instanceof ServerPlayer who) {
				who.stopRiding();
				com.projecthero.mod.incursion.other.OtherEarth.crosses(who);
				if (back) {
					Vec3 b = firm(to, spot);
					who.teleportTo(to, b.x, was == null ? b.y : spot.getY(), b.z, who.getYRot(), 0);
				} else {
					who.setAttached(BACK, GlobalPos.of(from.dimension(), who.blockPosition()));
					who.teleportTo(home, road.x + home.random.nextInt(3) - 1, road.y, road.z, 180, 0);
				}
				who.resetFallDistance();
				DoomFx.sound(who.serverLevel(), who.position(), SoundEvents.PORTAL_TRAVEL, 0.3f, 1.4f);
			}
		});
		return true;
	}

	// ================================================================ words

	static Component doom(String key) {
		return Component.translatable("message.projecthero.idoom.name").withStyle(ChatFormatting.GREEN).append(Component.translatable("message.projecthero.idoom." + key).withStyle(ChatFormatting.WHITE));
	}

	private static void tell(List<ServerPlayer> in, String key) {
		for (ServerPlayer p : in) {
			p.displayClientMessage(Component.translatable(key).withStyle(ChatFormatting.RED), false);
		}
	}

	private static void title(ServerPlayer p, Component title, Component sub) {
		p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 60, 20));
		p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
		p.connection.send(new ClientboundSetTitleTextPacket(title));
	}

	/** Commands and tests: jump to a step for whoever is in the land. */
	public static void force(ServerLevel level, Step s) {
		reset(level);
		for (ServerPlayer p : level.players()) {
			WARNED.add(p.getUUID());
		}
		go(s);
		if (s == Step.BOTS) {
			since = 899;
		}
	}
}
