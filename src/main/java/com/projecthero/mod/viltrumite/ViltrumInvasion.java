package com.projecthero.mod.viltrumite;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.event.EventBossBar;
import com.projecthero.mod.squad.SquadKnockdown;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * v0.18.7: the <b>Viltrumite invasion</b> of Earth: a slow world event counted in Minecraft days (about 30), one per world, saved in
 * {@link ViltrumState} so it survives restarts. Overworld only, never on Peaceful (it pauses).
 *
 * <ul>
 * <li><b>Days</b> run at {@link #dayRate} -- 0.6x at no pressure up to 1.4x at full -- so pushing the pressure down slows the
 * countdown to Thragg.</li>
 * <li><b>Lone Viltrumites</b> appear one at a time near a player, every 7.5 minutes at first, every 2 by day 30, with more allowed
 * alive as the days pass ({@link #loneCap}).</li>
 * <li><b>Squads</b> land every 3-4 days (the first on day 3) and build an <b>outpost</b> ({@link ViltrumOutposts}) round a guarded
 * core; its <b>territory</b> grows every day; Viltrumites spawn and patrol inside it while a player is near.</li>
 * <li><b>Pressure</b> (the red bar on every overworld screen) rises {@link #PRESSURE_PER_DAY} a day plus 1 per 100 blocks of
 * territory radius held. Breaking a core: -{@link #CORE_PRESSURE} and its territory is gone. Beating a boss: -{@link #BOSS_PRESSURE}
 * and its outpost is wiped.</li>
 * <li><b>Bosses</b> land with their own outposts on days 5 (Anissa), 10 (Lucan and Vidor), 15 (Kregg, fortified), 18 (Thula) and 22
 * (Conquest, fortified). Each drops a Coordinate Fragment.</li>
 * <li><b>The finale</b> (day 30, or 100% pressure): Thragg comes with an army -- three waves (4, 6, 8) at a site by the
 * strongest player, then Thragg himself, his health scaled to the fighters. Won: every outpost collapses, the fleet leaves, every
 * fighter gets Viltrumite Blood. Lost (no fighter standing within 96 blocks for a minute, or nobody there for 5 minutes): he leaves,
 * and Earth stays <b>occupied</b> (the outposts stay, frozen; a lone Viltrumite every 20 minutes, at most 2) until Thragg is beaten on
 * Viltrum.</li>
 * <li><b>Beating Thragg in the Viltrum arena</b> ({@link ThraggDuel}) ends it at once: every outpost collapses, the fleet retreats.</li>
 * </ul>
 */
public final class ViltrumInvasion {
	public static final double FINALE_DAY = 30;
	public static final double PRESSURE_PER_DAY = 1.2, CORE_PRESSURE = 8, BOSS_PRESSURE = 12, START_PRESSURE = 5;
	/** The scheduled bosses in order (Vidor comes with Lucan). */
	public static final ViltrumKind[] SCHEDULE = { ViltrumKind.ANISSA, ViltrumKind.LUCAN, ViltrumKind.KREGG, ViltrumKind.THULA, ViltrumKind.CONQUEST };
	public static final String TAG_LONE = "projecthero_viltrum_lone";

	/** The pressure bar (players): cleared by {@code ServerStateReset}. */
	private static EventBossBar bar;

	private ViltrumInvasion() {
	}

	public static void clearStatics() {
		if (bar != null) {
			bar.clear();
		}
		bar = null;
	}

	// ---------------------------------------------------------------- pure rules (tests use these)

	/** Days gained per tick at {@code pressure} (0..100). */
	public static double dayRate(double pressure) {
		return (0.6 + 0.8 * Math.max(0, Math.min(100, pressure)) / 100.0) / 24000.0;
	}

	/** Pressure gained per invasion day with {@code totalRadius} blocks of territory radius held. */
	public static double pressurePerDay(int totalRadius) {
		return PRESSURE_PER_DAY + totalRadius / 100.0;
	}

	/** Ticks between lone Viltrumites on day {@code day}. */
	public static int loneInterval(double day) {
		double k = Math.max(0, Math.min(1, day / FINALE_DAY));
		return (int) (9000 + (2400 - 9000) * k);
	}

	/** How many lone Viltrumites may be about at once on day {@code day}. */
	public static int loneCap(double day) {
		return Math.min(7, 1 + (int) (day / 5));
	}

	/** The scheduled bosses due by day {@code day} that have not landed yet ({@code landed}: a bit per kind ordinal). */
	public static List<ViltrumKind> bossesDue(double day, int landed) {
		List<ViltrumKind> out = new ArrayList<>();
		for (ViltrumKind k : SCHEDULE) {
			if (day >= k.day && (landed & bit(k)) == 0) {
				out.add(k);
			}
		}
		return out;
	}

	public static int bit(ViltrumKind k) {
		return 1 << k.ordinal();
	}

	public static boolean finaleDue(ViltrumState st) {
		return st.day >= FINALE_DAY || st.pressure >= 100;
	}

	// ---------------------------------------------------------------- start and end

	public static boolean start(ServerLevel any) {
		if (ViltrumiteMod.held()) {
			return false; // v0.18.7: held back from the public release
		}
		MinecraftServer server = any.getServer();
		ViltrumState st = ViltrumState.get(server);
		if (st.stage.running()) {
			return false;
		}
		ViltrumScout.reset(server.overworld());
		st.resetInvasion();
		st.stage = ViltrumState.Stage.ACTIVE;
		st.pressure = START_PRESSURE;
		st.nextLoneAt = server.overworld().getGameTime() + 1200;
		st.setDirty();
		for (ServerPlayer p : server.overworld().players()) {
			title(p, Component.translatable("title.projecthero.viltrum.invasion").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
					Component.translatable("title.projecthero.viltrum.invasion.sub"));
			p.playNotifySound(SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 1f, 0.7f);
		}
		ProjectHeroMod.LOGGER.info("[ProjectHero] the Viltrumite invasion has begun");
		return true;
	}

	/** Ends everything now (the command): outposts collapse, the soldiers leave, the state goes back to nothing. */
	public static void end(ServerLevel any) {
		ServerLevel level = any.getServer().overworld();
		ViltrumState st = ViltrumState.get(level);
		collapseAll(level, st);
		removeSoldiers(level);
		ViltrumScout.reset(level);
		List<ViltrumState.Outpost> keep = new ArrayList<>(st.outposts);
		st.resetInvasion();
		for (ViltrumState.Outpost o : keep) {
			o.collapsing = true;
			st.outposts.add(o); // still taking their blocks down
		}
		clearStatics();
		sendTerritory(level, st);
	}

	/** Thragg was beaten on Viltrum: the Earth invasion is over at once. */
	public static void endByArena(MinecraftServer server) {
		ServerLevel level = server.overworld();
		ViltrumState st = ViltrumState.get(level);
		if (st.stage == ViltrumState.Stage.NONE || st.stage == ViltrumState.Stage.WON) {
			return;
		}
		if (st.thraggId != null && level.getEntity(st.thraggId) instanceof ViltrumiteBossEntity t) {
			t.leave();
		}
		win(level, st, Component.translatable("title.projecthero.viltrum.retreat.sub"));
	}

	// ---------------------------------------------------------------- the tick

	public static void tick(MinecraftServer server) {
		ServerLevel level = server.overworld();
		ViltrumState st = ViltrumState.get(server);
		tickCollapsing(level, st);
		if (!st.stage.running() && st.stage != ViltrumState.Stage.OCCUPIED) {
			return;
		}
		long now = level.getGameTime();
		boolean peaceful = level.getDifficulty() == Difficulty.PEACEFUL;
		if (st.stage == ViltrumState.Stage.ACTIVE && !peaceful) {
			double before = st.day;
			st.day += dayRate(st.pressure);
			if (now % 20 == 0) {
				st.setDirty();
			}
			if ((int) before != (int) st.day) {
				announceDay(level, st);
			}
		}
		for (ViltrumState.Outpost o : st.outposts) {
			if (!o.collapsing) {
				tickOutpostBuild(level, st, o, now);
			}
		}
		if (now % 20 != 0) {
			return;
		}
		if (peaceful) {
			updateBar(level, st);
			return;
		}
		if (st.stage == ViltrumState.Stage.ACTIVE) {
			st.pressure = Math.min(100, st.pressure + pressurePerDay(totalRadius(st)) * dayRate(st.pressure) * 20);
			if (st.day >= st.nextSquadDay) {
				if (landSquad(level, st, null)) {
					st.nextSquadDay += 3 + level.random.nextDouble();
				} else {
					st.nextSquadDay += 0.05; // nobody about / no clear ground: try again in a bit
				}
			}
			for (ViltrumKind k : bossesDue(st.day, st.bossesLanded)) {
				if (landSquad(level, st, k)) {
					st.bossesLanded |= bit(k);
				}
				break; // one at a time
			}
			if (finaleDue(st)) {
				startFinale(level, st);
			}
		}
		if (now >= st.nextLoneAt) {
			spawnLone(level, st);
			st.nextLoneAt = now + (st.stage == ViltrumState.Stage.OCCUPIED ? 24000 : loneInterval(st.day));
		}
		for (ViltrumState.Outpost o : new ArrayList<>(st.outposts)) {
			if (!o.collapsing) {
				tickOutpost(level, st, o, now);
			}
		}
		if (st.stage == ViltrumState.Stage.FINALE) {
			tickFinale(level, st, now);
		}
		updateBar(level, st);
		if (now % 40 == 0) {
			sendTerritory(level, st);
			borderParticles(level, st);
		}
		st.setDirty();
	}

	private static void announceDay(ServerLevel level, ViltrumState st) {
		for (ServerPlayer p : level.players()) {
			p.displayClientMessage(Component.translatable("chat.projecthero.viltrum.day", (int) st.day, (int) st.pressure).withStyle(ChatFormatting.RED), true);
		}
	}

	public static int totalRadius(ViltrumState st) {
		int r = 0;
		for (ViltrumState.Outpost o : st.outposts) {
			if (!o.collapsing) {
				r += ViltrumOutposts.radius(o, st.day);
			}
		}
		return r;
	}

	private static void updateBar(ServerLevel level, ViltrumState st) {
		if (!st.stage.running()) {
			if (bar != null) {
				bar.clear(level);
				bar = null;
			}
			return;
		}
		if (bar == null) {
			bar = new EventBossBar(UUID.nameUUIDFromBytes("projecthero:viltrum_pressure".getBytes()), BossEvent.BossBarColor.RED,
					BossEvent.BossBarOverlay.NOTCHED_10, false);
		}
		Component name = st.stage == ViltrumState.Stage.FINALE ? Component.translatable("bar.projecthero.viltrum.finale")
				: Component.translatable("bar.projecthero.viltrum.pressure", (int) st.day + 1, (int) Math.round(st.pressure), live(st));
		bar.update(level, level.getSharedSpawnPos(), 1.0e7, name, (float) (st.pressure / 100.0));
	}

	private static int live(ViltrumState st) {
		int n = 0;
		for (ViltrumState.Outpost o : st.outposts) {
			if (!o.collapsing) {
				n++;
			}
		}
		return n;
	}

	// ---------------------------------------------------------------- squads and outposts

	/** A squad (or a boss with its outpost) lands near a random overworld player. False when there was nowhere to land. */
	public static boolean landSquad(ServerLevel level, ViltrumState st, ViltrumKind boss) {
		List<ServerPlayer> players = fighters(level);
		if (players.isEmpty()) {
			return false;
		}
		ServerPlayer near = players.get(level.random.nextInt(players.size()));
		boolean fortified = boss == ViltrumKind.KREGG || boss == ViltrumKind.CONQUEST;
		BlockPos site = ViltrumOutposts.findSite(level, near.blockPosition(), fortified, level.random, st.outposts);
		if (site == null) {
			return false;
		}
		landAt(level, st, site, boss, fortified);
		return true;
	}

	/** Lands an outpost with its core at {@code core} (the command and tests use it directly). */
	public static ViltrumState.Outpost landAt(ServerLevel level, ViltrumState st, BlockPos core, ViltrumKind boss, boolean fortified) {
		ViltrumState.Outpost o = new ViltrumState.Outpost();
		o.id = UUID.randomUUID();
		o.core = core;
		o.landedDay = Math.floor(st.day);
		o.fortified = fortified;
		o.boss = boss == null ? "" : boss.id;
		o.landedTick = level.getGameTime();
		o.nextCrewAt = o.landedTick + 40;
		st.outposts.add(o);
		st.setDirty();
		Component where = Component.translatable("chat.projecthero.viltrum.landed.where", core.getX(), core.getZ());
		for (ServerPlayer p : level.players()) {
			if (boss != null) {
				p.sendSystemMessage(Component.translatable("chat.projecthero.viltrum.boss_landed", Component.translatable(boss.langKey()), where)
						.withStyle(ChatFormatting.DARK_RED));
			} else {
				p.sendSystemMessage(Component.translatable("chat.projecthero.viltrum.landed", where).withStyle(ChatFormatting.RED));
			}
			if (p.distanceToSqr(Vec3.atCenterOf(core)) < 256 * 256) {
				title(p, Component.empty(), Component.translatable(boss != null ? "title.projecthero.viltrum.boss_landing" : "title.projecthero.viltrum.landing",
						boss == null ? "" : Component.translatable(boss.langKey())).withStyle(ChatFormatting.RED));
			}
		}
		return o;
	}

	/** Every tick: the landing streak, then the build (24 blocks a tick while loaded). */
	private static void tickOutpostBuild(ServerLevel level, ViltrumState st, ViltrumState.Outpost o, long now) {
		long t = now - o.landedTick;
		if (!level.isLoaded(o.core)) {
			return;
		}
		if (t < 40) {
			// streaks falling out of the sky onto the site
			double y = o.core.getY() + 80 - t * 2;
			level.sendParticles(ParticleTypes.FLAME, o.core.getX() + 0.5, y, o.core.getZ() + 0.5, 6, 0.3, 0.6, 0.3, 0.02);
			level.sendParticles(ParticleTypes.LARGE_SMOKE, o.core.getX() + 0.5, y + 2, o.core.getZ() + 0.5, 3, 0.3, 0.6, 0.3, 0.02);
			return;
		}
		if (t == 40) {
			level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, o.core.getX() + 0.5, o.core.getY(), o.core.getZ() + 0.5, 2, 1, 0.2, 1, 0);
			level.playSound(null, o.core, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 4f, 0.5f);
			for (int i = 0; i < 3; i++) {
				spawnCrew(level, st, o);
			}
		}
		if (!ViltrumOutposts.built(o)) {
			ViltrumOutposts.buildSome(level, o, 24);
			st.setDirty();
		}
	}

	/** Every second: the core still standing, the crew topped up, the boss there. */
	private static void tickOutpost(ServerLevel level, ViltrumState st, ViltrumState.Outpost o, long now) {
		if (!level.isLoaded(o.core) || now - o.landedTick < 60) {
			return;
		}
		if (ViltrumOutposts.built(o) && !level.getBlockState(o.core).is(ViltrumiteMod.CORE)) {
			onCoreGone(level, st, o); // broken some other way
			return;
		}
		if (st.stage == ViltrumState.Stage.OCCUPIED) {
			return; // frozen
		}
		boolean near = false;
		for (ServerPlayer p : level.players()) {
			if (!p.isSpectator() && p.distanceToSqr(Vec3.atCenterOf(o.core)) < 96 * 96) {
				near = true;
				break;
			}
		}
		if (!near || !level.isPositionEntityTicking(o.core)) {
			return;
		}
		o.pylons = ViltrumOutposts.pylonsLeft(level, o);
		int r = ViltrumOutposts.radius(o, st.day);
		o.crew.removeIf(u -> !(level.getEntity(u) instanceof ViltrumiteEntity v) || !v.isAlive());
		for (UUID u : o.crew) {
			if (level.getEntity(u) instanceof ViltrumiteEntity v) {
				v.setHome(o.core, r, o.id);
			}
		}
		int want = Math.min(5, 2 + r / 32);
		if (o.crew.size() < want && now >= o.nextCrewAt) {
			spawnCrew(level, st, o);
			o.nextCrewAt = now + 400;
		}
		if (o.hasBoss()) {
			ViltrumKind k = ViltrumKind.byId(o.boss);
			if (k != null && (st.bossesBeaten & bit(k)) == 0) {
				boolean missing = o.bossId == null || !(level.getEntity(o.bossId) instanceof ViltrumiteBossEntity);
				if (missing && (o.bossId == null || now - o.landedTick > 200)) {
					spawnBoss(level, o, k);
				}
			}
		}
	}

	private static void spawnCrew(ServerLevel level, ViltrumState st, ViltrumState.Outpost o) {
		ViltrumiteEntity v = ViltrumiteMod.VILTRUMITE.create(level);
		if (v == null) {
			return;
		}
		double a = level.random.nextDouble() * Math.PI * 2;
		v.moveTo(o.core.getX() + 0.5 + Math.cos(a) * 4, o.core.getY() + 3 + level.random.nextInt(4), o.core.getZ() + 0.5 + Math.sin(a) * 4,
				level.random.nextFloat() * 360, 0);
		v.setVariant(level.random.nextInt(ViltrumiteEntity.VARIANTS));
		v.setHome(o.core, ViltrumOutposts.radius(o, st.day), o.id);
		v.addTag(ViltrumiteEntity.TAG);
		v.setPersistenceRequired();
		level.addFreshEntity(v);
		o.crew.add(v.getUUID());
	}

	private static void spawnBoss(ServerLevel level, ViltrumState.Outpost o, ViltrumKind k) {
		ViltrumiteBossEntity b = spawnNamed(level, k, Vec3.atCenterOf(o.core).add(0, 8, 0));
		if (b == null) {
			return;
		}
		b.setHome(o.core, ViltrumOutposts.radius(o, ViltrumState.get(level).day), o.id);
		o.bossId = b.getUUID();
		if (k == ViltrumKind.LUCAN) {
			ViltrumiteBossEntity v = spawnNamed(level, ViltrumKind.VIDOR, Vec3.atCenterOf(o.core).add(3, 8, 0));
			if (v != null) {
				v.setHome(o.core, 32, o.id);
				v.setPartner(b.getUUID());
				b.setPartner(v.getUUID());
				o.partnerId = v.getUUID();
			}
		}
	}

	/** A named Viltrumite at {@code at} (tagged, persistent). */
	public static ViltrumiteBossEntity spawnNamed(ServerLevel level, ViltrumKind k, Vec3 at) {
		ViltrumiteBossEntity b = ViltrumiteMod.boss(k).create(level);
		if (b == null) {
			return null;
		}
		b.moveTo(at.x, at.y, at.z, level.random.nextFloat() * 360, 0);
		b.addTag(ViltrumiteEntity.TAG);
		level.addFreshEntity(b);
		return b;
	}

	/** May {@code player} break this core: not while a Shield Pylon stands (v0.18.8), nor while its outpost's boss lives. */
	public static boolean mayBreakCore(ServerLevel level, BlockPos pos, Player player) {
		ViltrumState st = ViltrumState.get(level);
		for (ViltrumState.Outpost o : st.outposts) {
			if (o.core.equals(pos) && !o.collapsing) {
				int left = ViltrumOutposts.pylonsLeft(level, o);
				if (left > 0) {
					player.displayClientMessage(Component.translatable("message.projecthero.viltrum.core_shielded", left).withStyle(ChatFormatting.RED), true);
					level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.5f, 0.6f);
					return false;
				}
			}
		}
		for (ViltrumState.Outpost o : st.outposts) {
			if (o.core.equals(pos) && o.hasBoss() && !o.collapsing) {
				ViltrumKind k = ViltrumKind.byId(o.boss);
				if (k != null && (st.bossesBeaten & bit(k)) == 0) {
					player.displayClientMessage(Component.translatable("message.projecthero.viltrum.core_guarded", Component.translatable(k.langKey()))
							.withStyle(ChatFormatting.RED), true);
					return false;
				}
			}
		}
		return true;
	}

	/** A player broke a core: the outpost goes, and its cache spills out (v0.18.8). */
	public static void onCoreBroken(ServerLevel level, BlockPos pos, Player player) {
		ViltrumState st = ViltrumState.get(level);
		for (ViltrumState.Outpost o : st.outposts) {
			if (o.core.equals(pos) && !o.collapsing) {
				onCoreGone(level, st, o);
				dropCache(level, o);
				return;
			}
		}
	}

	/** v0.18.8: a player broke a Shield Pylon: the territory shrinks, and the whole crew comes for them. */
	public static void onPylonBroken(ServerLevel level, BlockPos pos, Player player) {
		ViltrumState st = ViltrumState.get(level);
		ViltrumState.Outpost o = ViltrumOutposts.owner(st, pos);
		if (o == null) {
			return;
		}
		o.pushback += ViltrumOutposts.PYLON_PUSHBACK;
		o.pylons = ViltrumOutposts.pylonsLeft(level, o);
		st.setDirty();
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 30, 0.4, 0.4, 0.4, 0.3);
		level.playSound(null, pos, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 2f, 1.4f);
		for (UUID u : o.crew) {
			if (level.getEntity(u) instanceof ViltrumiteEntity v && ViltrumiteEntity.validTarget(player)) {
				v.threat().add(player, 60f);
				if (v.getTarget() == null) {
					v.setTarget(player);
				}
			}
		}
		if (player instanceof ServerPlayer sp) {
			sp.displayClientMessage(Component.translatable(o.pylons > 0 ? "message.projecthero.viltrum.pylon_broken" : "message.projecthero.viltrum.core_exposed",
					o.pylons).withStyle(o.pylons > 0 ? ChatFormatting.GOLD : ChatFormatting.GREEN), true);
		}
		sendTerritory(level, st);
	}

	/**
	 * v0.18.8: the Viltrumite Cache a fallen outpost leaves at its core -- Viltrumite Plating, iron, gold, diamonds, a chance of
	 * netherite scrap (fortified ones twice as much and a sure scrap), and experience.
	 */
	public static void dropCache(ServerLevel level, ViltrumState.Outpost o) {
		Vec3 at = Vec3.atCenterOf(o.core).add(0, 0.5, 0);
		int k = o.fortified || o.hasBoss() ? 2 : 1;
		var rnd = level.random;
		List<ItemStack> loot = new ArrayList<>();
		loot.add(new ItemStack(com.projecthero.mod.space.viltrum.ViltrumItems.VILTRUMITE_PLATING, (3 + rnd.nextInt(3)) * k));
		loot.add(new ItemStack(net.minecraft.world.item.Items.IRON_INGOT, (4 + rnd.nextInt(5)) * k));
		loot.add(new ItemStack(net.minecraft.world.item.Items.GOLD_INGOT, (2 + rnd.nextInt(4)) * k));
		loot.add(new ItemStack(net.minecraft.world.item.Items.DIAMOND, (1 + rnd.nextInt(2)) * k));
		if (k == 2 || rnd.nextFloat() < 0.25f) {
			loot.add(new ItemStack(net.minecraft.world.item.Items.NETHERITE_SCRAP, k));
		}
		for (ItemStack s : loot) {
			net.minecraft.world.entity.item.ItemEntity e = new net.minecraft.world.entity.item.ItemEntity(level, at.x, at.y, at.z, s);
			e.setDeltaMovement((rnd.nextDouble() - 0.5) * 0.3, 0.35, (rnd.nextDouble() - 0.5) * 0.3);
			e.setDefaultPickUpDelay();
			level.addFreshEntity(e);
		}
		net.minecraft.world.entity.ExperienceOrb.award(level, at, 120 * k);
		level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, at.x, at.y, at.z, 40, 0.6, 0.8, 0.6, 0.4);
	}

	/** The core is gone: its territory goes, the pressure drops, the outpost collapses. */
	public static void onCoreGone(ServerLevel level, ViltrumState st, ViltrumState.Outpost o) {
		o.collapsing = true;
		st.pressure = Math.max(0, st.pressure - CORE_PRESSURE);
		st.setDirty();
		freeCrew(level, o);
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, o.core.getX() + 0.5, o.core.getY() + 0.5, o.core.getZ() + 0.5, 1, 0, 0, 0, 0);
		level.playSound(null, o.core, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 3f, 0.5f);
		for (ServerPlayer p : level.players()) {
			p.sendSystemMessage(Component.translatable("chat.projecthero.viltrum.core_broken", (int) st.pressure).withStyle(ChatFormatting.GREEN));
		}
		sendTerritory(level, st);
	}

	private static void freeCrew(ServerLevel level, ViltrumState.Outpost o) {
		for (UUID u : o.crew) {
			if (level.getEntity(u) instanceof ViltrumiteEntity v) {
				v.setHome(null, 24, null);
			}
		}
		o.crew.clear();
	}

	private static void tickCollapsing(ServerLevel level, ViltrumState st) {
		for (Iterator<ViltrumState.Outpost> it = st.outposts.iterator(); it.hasNext();) {
			ViltrumState.Outpost o = it.next();
			if (o.collapsing && ViltrumOutposts.collapseSome(level, o, 40)) {
				it.remove();
				st.setDirty();
			}
		}
	}

	private static void collapseAll(ServerLevel level, ViltrumState st) {
		for (ViltrumState.Outpost o : st.outposts) {
			o.collapsing = true;
			freeCrew(level, o);
		}
		st.setDirty();
	}

	/** Every loaded invasion Viltrumite flies off (named ones leave, soldiers vanish in a gust). */
	private static void removeSoldiers(ServerLevel level) {
		List<Entity> gone = new ArrayList<>();
		for (Entity e : level.getAllEntities()) {
			if (e instanceof ViltrumiteEntity && (e.getTags().contains(ViltrumiteEntity.TAG) || e.getTags().contains(TAG_LONE))) {
				gone.add(e);
			}
		}
		for (Entity e : gone) {
			if (e instanceof ViltrumiteBossEntity b && b.arena() == null) {
				b.leave();
			} else if (!(e instanceof ViltrumiteBossEntity)) {
				level.sendParticles(ParticleTypes.CLOUD, e.getX(), e.getY() + 1, e.getZ(), 12, 0.3, 0.6, 0.3, 0.1);
				e.discard();
			}
		}
	}

	// ---------------------------------------------------------------- lone Viltrumites

	private static void spawnLone(ServerLevel level, ViltrumState st) {
		List<ServerPlayer> players = fighters(level);
		if (players.isEmpty()) {
			return;
		}
		int cap = st.stage == ViltrumState.Stage.OCCUPIED ? 2 : loneCap(st.day);
		int alive = 0;
		for (Entity e : level.getAllEntities()) {
			if (e instanceof ViltrumiteEntity && e.getTags().contains(TAG_LONE) && e.isAlive()) {
				alive++;
			}
		}
		if (alive >= cap) {
			return;
		}
		ServerPlayer p = players.get(level.random.nextInt(players.size()));
		for (int i = 0; i < 8; i++) {
			double a = level.random.nextDouble() * Math.PI * 2, d = 40 + level.random.nextDouble() * 24;
			int x = (int) (p.getX() + Math.cos(a) * d), z = (int) (p.getZ() + Math.sin(a) * d);
			BlockPos at = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) + 14, z);
			if (!level.isPositionEntityTicking(at)) {
				continue;
			}
			ViltrumiteEntity v = ViltrumiteMod.VILTRUMITE.create(level);
			if (v == null) {
				return;
			}
			v.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.random.nextFloat() * 360, 0);
			v.setVariant(level.random.nextInt(ViltrumiteEntity.VARIANTS));
			v.setHome(p.blockPosition(), 32, null);
			v.addTag(TAG_LONE);
			level.addFreshEntity(v);
			level.sendParticles(ParticleTypes.CLOUD, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 20, 0.5, 0.5, 0.5, 0.1);
			return;
		}
	}

	/** Overworld players who can be fought (survival/adventure, alive). */
	public static List<ServerPlayer> fighters(ServerLevel level) {
		List<ServerPlayer> out = new ArrayList<>();
		for (ServerPlayer p : level.players()) {
			if (p.isAlive() && !p.isSpectator() && !p.isCreative()) {
				out.add(p);
			}
		}
		return out;
	}

	// ---------------------------------------------------------------- the finale

	public static void startFinale(ServerLevel level, ViltrumState st) {
		ServerPlayer best = null;
		double bestScore = -1;
		for (ServerPlayer p : fighters(level)) {
			double s = ViltrumiteEntity.powerScore(p);
			if (s > bestScore) {
				bestScore = s;
				best = p;
			}
		}
		if (best == null) {
			return; // nobody to come for yet
		}
		int x = best.getBlockX(), z = best.getBlockZ();
		st.finalePos = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
		st.stage = ViltrumState.Stage.FINALE;
		st.finaleWave = 0;
		st.finaleAt = level.getGameTime() + 600;
		st.finaleEmptySince = -1;
		st.setDirty();
		for (ServerPlayer p : level.players()) {
			title(p, Component.translatable("title.projecthero.viltrum.thragg").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
					Component.translatable("title.projecthero.viltrum.thragg.sub"));
			p.sendSystemMessage(Component.translatable("chat.projecthero.viltrum.finale", st.finalePos.getX(), st.finalePos.getZ()).withStyle(ChatFormatting.DARK_RED));
			p.playNotifySound(SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 0.8f, 0.6f);
		}
	}

	private static void tickFinale(ServerLevel level, ViltrumState st, long now) {
		if (st.finalePos == null) {
			return;
		}
		Vec3 site = Vec3.atCenterOf(st.finalePos);
		List<ServerPlayer> there = new ArrayList<>();
		boolean anyone = false;
		for (ServerPlayer p : fighters(level)) {
			if (p.distanceToSqr(site) < 96 * 96) {
				anyone = true;
				if (!SquadKnockdown.isKnocked(p)) {
					there.add(p);
				}
			}
		}
		// lost: no fighter standing for a minute once Thragg is down here, or nobody at all for five
		if (there.isEmpty()) {
			if (st.finaleEmptySince < 0) {
				st.finaleEmptySince = now;
			}
			long limit = st.finaleWave >= 4 && anyone ? 1200 : 6000;
			if (now - st.finaleEmptySince > limit) {
				lose(level, st);
				return;
			}
		} else {
			st.finaleEmptySince = -1;
		}
		if (!level.isPositionEntityTicking(st.finalePos)) {
			return; // waits for someone to be there
		}
		if (st.finaleWave < 4) {
			st.waveMobs.removeIf(u -> !(level.getEntity(u) instanceof ViltrumiteEntity v) || !v.isAlive());
			boolean due = st.finaleWave == 0 ? now >= st.finaleAt : st.waveMobs.size() <= 1 || now >= st.finaleAt;
			if (!due) {
				return;
			}
			st.finaleWave++;
			if (st.finaleWave <= 3) {
				int n = 2 + st.finaleWave * 2;
				for (int i = 0; i < n; i++) {
					double a = level.random.nextDouble() * Math.PI * 2, d = 20 + level.random.nextDouble() * 12;
					ViltrumiteEntity v = ViltrumiteMod.VILTRUMITE.create(level);
					if (v == null) {
						continue;
					}
					v.moveTo(site.x + Math.cos(a) * d, site.y + 20 + level.random.nextInt(8), site.z + Math.sin(a) * d, 0, 0);
					v.setVariant(level.random.nextInt(ViltrumiteEntity.VARIANTS));
					v.setHome(st.finalePos, 48, null);
					v.addTag(ViltrumiteEntity.TAG);
					v.setPersistenceRequired();
					level.addFreshEntity(v);
					st.waveMobs.add(v.getUUID());
				}
				st.finaleAt = now + 1800;
				for (ServerPlayer p : level.players()) {
					if (p.distanceToSqr(site) < 160 * 160) {
						p.displayClientMessage(Component.translatable("chat.projecthero.viltrum.wave", st.finaleWave).withStyle(ChatFormatting.RED), true);
					}
				}
			} else {
				thraggArrives(level, st, there, now);
			}
			st.setDirty();
			return;
		}
		// v0.18.8: the escort he came down with is sent away once the scene is over ("he is mine")
		if (!st.waveMobs.isEmpty() && now >= st.finaleAt) {
			for (UUID u : st.waveMobs) {
				if (level.getEntity(u) instanceof ViltrumiteEntity v && !(v instanceof ViltrumiteBossEntity)) {
					v.leave();
				}
			}
			st.waveMobs.clear();
		}
		// Thragg is here: missing for 10 s with the site ticking (a /kill without a death? a reload) brings him back
		if (st.thraggId == null || !(level.getEntity(st.thraggId) instanceof ViltrumiteBossEntity)) {
			if (now % 200 == 0) {
				ViltrumiteBossEntity t = spawnNamed(level, ViltrumKind.THRAGG, site.add(0, 14, 0));
				if (t != null) {
					t.scaleForFighters(Math.max(1, there.size()));
					st.thraggId = t.getUUID();
				}
			}
		}
	}

	/**
	 * v0.18.8: Thragg's arrival. Six soldiers come down into a ring round the site, then he descends slowly through it from 60 up and
	 * lands with a shockwave (effects only), all of it in a cutscene ({@link ViltrumScenes#THRAGG}) for every fighter within 160; then
	 * the fight, and the escort is sent away.
	 */
	public static ViltrumiteBossEntity thraggArrives(ServerLevel level, ViltrumState st, List<ServerPlayer> there, long now) {
		Vec3 site = Vec3.atBottomCenterOf(st.finalePos);
		ViltrumiteBossEntity t = spawnNamed(level, ViltrumKind.THRAGG, site.add(0, ViltrumScenes.THRAGG_DROP, 0));
		if (t == null) {
			return null;
		}
		t.setHome(st.finalePos, 48, null);
		t.scaleForFighters(Math.max(1, there.size()));
		t.freeze(ViltrumScenes.ARRIVE_END + 2);
		t.script(site, ViltrumScenes.THRAGG_LAND, ViltrumiteEntity.POSE_RISE, ViltrumiteEntity.POSE_CROSSED);
		ServerPlayer mark = null; // he faces the strongest fighter as he comes down
		for (ServerPlayer p : there) {
			if (mark == null || ViltrumiteEntity.powerScore(p) > ViltrumiteEntity.powerScore(mark)) {
				mark = p;
			}
		}
		if (mark != null) {
			t.scriptFace(mark.getEyePosition());
		}
		st.thraggId = t.getUUID();
		st.waveMobs.clear();
		for (int i = 0; i < 6; i++) {
			double a = i * Math.PI * 2 / 6;
			ViltrumiteEntity v = ViltrumiteMod.VILTRUMITE.create(level);
			if (v == null) {
				continue;
			}
			v.moveTo(site.x + Math.cos(a) * 11, site.y + 45, site.z + Math.sin(a) * 11, (float) Math.toDegrees(Math.atan2(Math.cos(a), -Math.sin(a))) + 180f, 0);
			v.setVariant(level.random.nextInt(ViltrumiteEntity.VARIANTS));
			v.addTag(ViltrumiteEntity.TAG);
			v.setPersistenceRequired();
			v.freeze(ViltrumScenes.ARRIVE_END + 40);
			v.script(site.add(Math.cos(a) * 11, 7, Math.sin(a) * 11), ViltrumScenes.ESCORT_LAND, ViltrumiteEntity.POSE_DIVE, ViltrumiteEntity.POSE_CROSSED);
			level.addFreshEntity(v);
			st.waveMobs.add(v.getUUID());
		}
		st.finaleAt = now + ViltrumScenes.ARRIVE_END;
		for (ServerPlayer p : level.players()) {
			if (p.distanceToSqr(site) < 160 * 160) {
				p.sendSystemMessage(Component.translatable("chat.projecthero.thragg.arrives").withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC));
				if (ViltrumiteEntity.validTarget(p) || com.projecthero.mod.squad.SquadKnockdown.isKnocked(p)) {
					playAbout(p, ViltrumScenes.THRAGG, site, t);
				}
			}
		}
		level.playSound(null, st.finalePos, SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 4f, 0.5f);
		st.setDirty();
		return t;
	}

	/** Plays {@code scene} for {@code p}, about a figure resting at {@code at} (packed relative to where they stand). */
	static void playAbout(ServerPlayer p, com.projecthero.mod.cinematic.CinematicScript scene, Vec3 at, Entity actor) {
		if (com.projecthero.mod.cinematic.Cinematics.playing(p)) {
			return;
		}
		Vec3 feet = p.position();
		double dx = at.x - feet.x, dz = at.z - feet.z;
		float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
		float extra = ViltrumScenes.pack(Math.sqrt(dx * dx + dz * dz), at.y - feet.y);
		com.projecthero.mod.cinematic.Cinematics.play(p, scene, feet, yaw, feet, extra, new int[] { actor.getId() }, null);
	}

	/** v0.18.8: Thragg took the killing blow on Earth: the defeat scene for everyone close, the fleet rises; he dies when it ends. */
	static void thraggDefeated(ServerLevel level, ViltrumiteBossEntity t) {
		Vec3 at = t.position();
		for (ServerPlayer p : level.players()) {
			if (p.distanceToSqr(at) < 96 * 96 && p.isAlive() && !p.isSpectator()) {
				playAbout(p, ViltrumScenes.DOWN, at, t);
			}
		}
	}

	/** v0.18.8: during the defeat scene, every soldier on Earth that can see it takes off. */
	static void fleetLeaves(ServerLevel level, Vec3 at) {
		for (ViltrumiteEntity v : level.getEntitiesOfClass(ViltrumiteEntity.class, new net.minecraft.world.phys.AABB(BlockPos.containing(at)).inflate(160),
				v -> !(v instanceof ViltrumiteBossEntity))) {
			v.leave();
		}
	}

	private static void win(ServerLevel level, ViltrumState st, Component sub) {
		st.stage = ViltrumState.Stage.WON;
		collapseAll(level, st);
		removeSoldiers(level);
		st.setDirty();
		for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
			title(p, Component.translatable("title.projecthero.viltrum.won").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), sub);
			p.playNotifySound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1f, 1f);
		}
		clearStatics();
		sendTerritory(level, st);
	}

	private static void lose(ServerLevel level, ViltrumState st) {
		if (st.thraggId != null && level.getEntity(st.thraggId) instanceof ViltrumiteBossEntity t) {
			t.leave();
		}
		st.stage = ViltrumState.Stage.OCCUPIED;
		st.thraggId = null;
		st.setDirty();
		for (ServerPlayer p : level.players()) {
			title(p, Component.translatable("title.projecthero.viltrum.lost").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
					Component.translatable("title.projecthero.viltrum.lost.sub"));
			p.sendSystemMessage(Component.translatable("chat.projecthero.thragg.leaves").withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC));
		}
		clearStatics();
		sendTerritory(level, st);
	}

	// ---------------------------------------------------------------- deaths

	static void onViltrumiteDied(ServerLevel level, ViltrumiteEntity v) {
		ViltrumState st = ViltrumState.get(level);
		// v0.18.8: every Viltrumite killed inside a territory pushes that outpost's border back
		if (st.stage == ViltrumState.Stage.ACTIVE || st.stage == ViltrumState.Stage.FINALE) {
			ViltrumState.Outpost in = ViltrumOutposts.territoryAt(st, v.getX(), v.getZ());
			if (in != null && v.getLastHurtByMob() instanceof Player) {
				int before = ViltrumOutposts.radius(in, st.day);
				in.pushback += ViltrumOutposts.KILL_PUSHBACK;
				st.setDirty();
				if (ViltrumOutposts.radius(in, st.day) < before && v.getLastHurtByMob() instanceof ServerPlayer sp) {
					sp.displayClientMessage(Component.translatable("message.projecthero.viltrum.pushed_back", ViltrumOutposts.radius(in, st.day))
							.withStyle(ChatFormatting.GREEN), true);
				}
				sendTerritory(level, st);
			}
		}
		if (!(v instanceof ViltrumiteBossEntity b)) {
			return;
		}
		switch (b.kind()) {
			case SCOUT -> ViltrumScout.onScoutDied(level, b);
			case THRAGG -> {
				giveBlood(level, b);
				if (b.arena() != null) {
					ThraggDuel.died(level, b);
				} else if (b.getUUID().equals(st.thraggId) && st.stage == ViltrumState.Stage.FINALE) {
					win(level, st, Component.translatable("title.projecthero.viltrum.won.sub"));
				}
			}
			default -> {
				for (ViltrumState.Outpost o : st.outposts) {
					if (b.getUUID().equals(o.bossId) || b.getUUID().equals(o.partnerId)) {
						bossDown(level, st, o, b);
						return;
					}
				}
				// a summoned one (a command): still counts if it is a scheduled kind
				if (b.kind().scheduled()) {
					st.bossesBeaten |= bit(b.kind() == ViltrumKind.VIDOR ? ViltrumKind.LUCAN : b.kind());
					st.setDirty();
				}
			}
		}
	}

	private static void bossDown(ServerLevel level, ViltrumState st, ViltrumState.Outpost o, ViltrumiteBossEntity b) {
		ViltrumKind k = ViltrumKind.byId(o.boss);
		if (k == null) {
			return;
		}
		if (k == ViltrumKind.LUCAN) {
			UUID other = b.getUUID().equals(o.bossId) ? o.partnerId : o.bossId;
			if (other != null && level.getEntity(other) instanceof ViltrumiteBossEntity mate && mate.isAlive()) {
				return; // one twin left
			}
		}
		st.bossesBeaten |= bit(k);
		if (k == ViltrumKind.CONQUEST) { // a big boss for the Doomsday Clock tally
			for (UUID u : b.fighters()) {
				ServerPlayer p = level.getServer().getPlayerList().getPlayer(u);
				if (p != null) {
					com.projecthero.mod.event.boss.BigBossKills.record(p, "conquest");
				}
			}
		}
		st.pressure = Math.max(0, st.pressure - BOSS_PRESSURE);
		o.collapsing = true;
		freeCrew(level, o);
		dropCache(level, o);
		st.setDirty();
		for (ServerPlayer p : level.players()) {
			p.sendSystemMessage(Component.translatable("chat.projecthero.viltrum.boss_beaten", Component.translatable(k == ViltrumKind.LUCAN
					? "entity.projecthero.lucan_and_vidor" : k.langKey()), (int) st.pressure).withStyle(ChatFormatting.GOLD));
		}
		sendTerritory(level, st);
	}

	/** Every fighter who hurt Thragg gets Viltrumite Blood. */
	static void giveBlood(ServerLevel level, ViltrumiteBossEntity thragg) {
		for (UUID u : thragg.fighters()) {
			ServerPlayer p = level.getServer().getPlayerList().getPlayer(u);
			if (p != null) {
				ItemStack blood = new ItemStack(ViltrumiteMod.VILTRUMITE_BLOOD);
				if (!p.getInventory().add(blood)) {
					p.drop(blood, false);
				}
				p.sendSystemMessage(Component.translatable("chat.projecthero.thragg.blood").withStyle(ChatFormatting.DARK_RED));
				com.projecthero.mod.event.boss.BigBossKills.record(p, "thragg"); // Earth or Viltrum; Conquest is credited in bossDown
			}
		}
	}

	// ---------------------------------------------------------------- the HUD

	public static void sendTerritory(ServerLevel level, ViltrumState st) {
		List<ViltrumNet.Zone> zones = new ArrayList<>();
		if (st.stage != ViltrumState.Stage.NONE && st.stage != ViltrumState.Stage.WON) {
			for (ViltrumState.Outpost o : st.outposts) {
				if (!o.collapsing) {
					ViltrumKind k = o.hasBoss() ? ViltrumKind.byId(o.boss) : null;
					boolean guarded = k != null && (st.bossesBeaten & bit(k)) == 0;
					int max = ViltrumOutposts.pylonsPlanned(o);
					int left = o.pylons < 0 ? (ViltrumOutposts.built(o) ? ViltrumOutposts.pylonsLeft(level, o) : max) : o.pylons;
					zones.add(new ViltrumNet.Zone(o.core.getX(), o.core.getY(), o.core.getZ(), ViltrumOutposts.radius(o, st.day), o.hasBoss(), left, max,
							o.crew.size(), o.boss, guarded));
				}
			}
		}
		ViltrumNet.Territory pkt = new ViltrumNet.Territory(st.stage.ordinal(), (float) st.day, (float) st.pressure, zones);
		for (ServerPlayer p : level.players()) {
			ServerPlayNetworking.send(p, pkt);
		}
	}

	/** A faint server-side red line along each border near players (the client draws its own denser one too). */
	private static void borderParticles(ServerLevel level, ViltrumState st) {
		DustParticleOptions red = new DustParticleOptions(new Vector3f(0.85f, 0.05f, 0.05f), 1.6f);
		for (ViltrumState.Outpost o : st.outposts) {
			if (o.collapsing) {
				continue;
			}
			int r = ViltrumOutposts.radius(o, st.day);
			for (ServerPlayer p : level.players()) {
				double d = Math.sqrt(p.distanceToSqr(o.core.getX() + 0.5, p.getY(), o.core.getZ() + 0.5));
				if (Math.abs(d - r) > 24) {
					continue;
				}
				double base = Math.atan2(p.getZ() - o.core.getZ(), p.getX() - o.core.getX());
				for (int i = -6; i <= 6; i++) {
					double a = base + i * 2.0 / r;
					double x = o.core.getX() + 0.5 + Math.cos(a) * r, z = o.core.getZ() + 0.5 + Math.sin(a) * r;
					int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(x), (int) Math.floor(z));
					level.sendParticles(p, red, false, x, y + 0.6, z, 1, 0, 0.3, 0, 0);
				}
			}
		}
	}

	static void title(ServerPlayer p, Component title, Component sub) {
		p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 70, 20));
		p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
		p.connection.send(new ClientboundSetTitleTextPacket(title));
	}
}
