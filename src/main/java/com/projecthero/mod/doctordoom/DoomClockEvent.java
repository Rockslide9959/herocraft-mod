package com.projecthero.mod.doctordoom;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.doctordoom.entity.DoctorDoomEntity;
import com.projecthero.mod.doctordoom.entity.DoomCoreEntity;
import com.projecthero.mod.doctordoom.entity.DoomEntityTypes;
import com.projecthero.mod.doctordoom.entity.DoomRiftEntity;
import com.projecthero.mod.doctordoom.entity.DoombotEntity;
import com.projecthero.mod.event.EventBossBar;
import com.projecthero.mod.event.EventInstance;
import com.projecthero.mod.event.EventManager;
import com.projecthero.mod.event.boss.BigBossKills;
import com.projecthero.mod.squad.Squad;
import com.projecthero.mod.squad.SquadKnockdown;
import com.projecthero.mod.squad.SquadManager;
import com.projecthero.mod.waypoint.Guide;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: <b>the Doomsday Clock</b> -- Doctor Doom's world event (see {@code docs/DOCTOR_DOOM_REFERENCE.md} section 2).
 *
 * <p>World-wide: it runs while anyone is online, its bar shows to everyone in the Overworld. Stages:
 * <ol>
 * <li><b>OPENING</b> (60 s): the sky cracks, Doom speaks.</li>
 * <li><b>CLOCK</b> (~6 days at full speed): rifts open near players and send Doombot strike teams (variants late on); three
 * <b>Rift Anchors</b> rise (each destroyed slows the clock by a quarter, and points toward the Embassy); the <b>Latverian
 * Embassy</b> rises with Doom's <b>Time Platform</b> locked in its vault. Using the platform takes the squad to the Throne World
 * to fight a weaker Doom early (he can't become God Emperor). Beating him ends the event.</li>
 * <li><b>FINALE</b>: at zero Doom comes through the great rift at full power. At 15% he becomes God Emperor and takes the fight
 * into his rewritten Throne World (<b>GOD</b>).</li>
 * </ol>
 * Losing (everyone down, or the time limits): Doom leaves triumphant; nothing in the world is touched, the event just ends with a
 * longer cooldown. Every block the event places is a {@link TempBlocks} block and is put back.
 */
public final class DoomClockEvent extends EventInstance {
	public static final String TYPE_ID = "doom_clock";

	public enum Stage {
		OPENING, CLOCK, FINALE, THRONE, GOD
	}

	private static final class Anchor {
		BlockPos pos;
		UUID core;
		boolean down;
		long guardsAt;
	}

	private record Return(ResourceKey<Level> dim, double x, double y, double z) {
	}

	private Stage stage = Stage.OPENING;
	private double clockLeft = DoomTuning.CLOCK_TICKS;
	private long lastTime = -1;
	private long stageSince = -1;
	private int anchorsDown;
	private final List<Anchor> anchors = new ArrayList<>();
	private long nextAnchorTry;
	private BlockPos embassy, platform;
	private UUID lockCore;
	private boolean vaultOpen;
	private long platformColdUntil;
	private long embassyGuardsAt;
	private int hintsGiven;
	private long nextRiftAt;
	private UUID doomId;
	private float doomFraction = 1f;
	private int doomMissing;
	private UUID greatRift;
	private BlockPos greatRiftPos;
	private long finaleEngaged = -1;
	private int emptyTicks;
	private final Map<UUID, Return> returns = new HashMap<>();
	private final Set<UUID> fighters = new LinkedHashSet<>();
	private final Set<UUID> variants = new HashSet<>();
	private final TempBlocks temp = new TempBlocks();
	private ListTag pendingTemp;
	private boolean throneRewritten;
	private UUID platformUser;
	private long platformSpoolAt = -1;
	private UUID earnedBy;
	private final EventBossBar bar;
	// v0.18.8: strikes, incursions, sound of time, the arena
	private int strikesDone;
	private UUID incursionRift, incursionCore;
	private BlockPos incursionPos;
	private long incursionUntil = -1, incursionWaveAt;
	private double incursionStrike;
	private int incursionIndex;
	private int tollsPending;
	private long nextTollAt;
	private long lastHour = -1;
	private long lastSecond = -1;
	private boolean obelisks;
	private float earlyScale = 1f;
	private boolean hudDirty = true;

	public DoomClockEvent(UUID id) {
		super(id);
		bar = new EventBossBar(id, BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.NOTCHED_12, false);
	}

	public static void register() {
		com.projecthero.mod.event.EventTypes.register(TYPE_ID, DoomClockEvent::new);
	}

	/** It has its own arrow and list on the screen (and an Embassy that is a secret at first). */
	@Override
	protected void guide(ServerLevel level, Guide g) {
	}

	@Override
	public String typeId() {
		return TYPE_ID;
	}

	@Override
	public Component displayName() {
		return Component.translatable("event.projecthero.doom_clock");
	}

	public static DoomClockEvent find(MinecraftServer server, UUID id) {
		return id != null && EventManager.byId(server, id) instanceof DoomClockEvent e && e.state().active() ? e : null;
	}

	/** The running Doomsday Clock, if any (one per world). */
	public static DoomClockEvent active(MinecraftServer server) {
		for (EventInstance e : EventManager.active(server)) {
			if (e instanceof DoomClockEvent d) {
				return d;
			}
		}
		return null;
	}

	public Stage stage() {
		return stage;
	}

	public double clockLeft() {
		return clockLeft;
	}

	public double clockFraction() {
		return clockLeft / DoomTuning.CLOCK_TICKS;
	}

	public int anchorsDown() {
		return anchorsDown;
	}

	public double clockRate() {
		return DoomTuning.clockRate(anchorsDown);
	}

	public BlockPos embassy() {
		return embassy;
	}

	public BlockPos platform() {
		return platform;
	}

	public boolean vaultOpen() {
		return vaultOpen;
	}

	public UUID doomId() {
		return doomId;
	}

	public void setEarnedBy(UUID u) {
		earnedBy = u;
	}

	// ---------------------------------------------------------------- presence: world-wide

	@Override
	protected boolean offsitePresent(ServerLevel level) {
		for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
			if (!p.isSpectator()) {
				return true;
			}
		}
		return false;
	}

	@Override
	protected double presenceRadius() {
		return 30_000_000.0;
	}

	@Override
	protected double warnRadius() {
		return 30_000_000.0;
	}

	@Override
	public double radius() {
		return 30_000_000.0;
	}

	@Override
	protected void onPaused(ServerLevel level) {
	}

	@Override
	protected void onResumed(ServerLevel level) {
	}

	/** Messages go to everyone online. */
	public void tellAll(MinecraftServer server, Component msg) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			p.sendSystemMessage(msg);
		}
	}

	private void titleAll(MinecraftServer server, Component title, Component sub) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			DoctorDoomEntity.title(p, title, sub);
		}
	}

	private void doomSays(MinecraftServer server, String key) {
		tellAll(server, Component.translatable("message.projecthero.doom.say", Component.translatable("dialogue.projecthero.doom." + key))
				.withStyle(ChatFormatting.DARK_GREEN));
	}

	private List<ServerPlayer> overworldPlayers(ServerLevel level) {
		List<ServerPlayer> out = new ArrayList<>();
		for (ServerPlayer p : level.players()) {
			if (!p.isSpectator() && !p.isCreative() && p.isAlive()) {
				out.add(p);
			}
		}
		return out;
	}

	// ---------------------------------------------------------------- the tick

	@Override
	protected void onTick(ServerLevel level) {
		MinecraftServer server = level.getServer();
		long now = level.getGameTime();
		if (pendingTemp != null) {
			temp.load(level, pendingTemp);
			pendingTemp = null;
		}
		int dt = lastTime < 0 ? 10 : (int) Math.max(0, Math.min(200, now - lastTime));
		lastTime = now;
		if (stageSince < 0) {
			stageSince = now;
			opening(level);
		}
		// the clock runs in every stage but the finale (it is at zero then)
		if (stage == Stage.OPENING || stage == Stage.CLOCK || stage == Stage.THRONE) {
			clockLeft = Math.max(0, clockLeft - dt * clockRate());
		}
		for (UUID u : List.copyOf(variants)) {
			Entity e = findAnywhere(server, u);
			if (e instanceof Mob m && m.isAlive()) {
				DoomVariants.applyStats(m);
			} else if (e == null || !e.isAlive()) {
				variants.remove(u);
			}
		}
		switch (stage) {
			case OPENING -> {
				if (now - stageSince >= DoomTuning.OPENING_TICKS) {
					stage = Stage.CLOCK;
					stageSince = now;
					nextRiftAt = now + 600;
					doomSays(server, "clock_begins");
				}
			}
			case CLOCK -> tickClock(level, now);
			case THRONE -> tickThrone(level, now, false);
			case FINALE -> tickFinale(level, now);
			case GOD -> tickThrone(level, now, true);
		}
		if (state().finished()) {
			return;
		}
		tickBar(level);
		if (now % 40 < 10) {
			sendSky(server);
		}
		if (hudDirty || now % 40 < 10) {
			sendHud(server);
		}
		tickPlatformSpool(level, now);
		tickTolls(level, now);
		if (stage == Stage.FINALE && now % 40 < 10) {
			arenaBoundary(level);
		}
	}

	// ---------------------------------------------------------------- v0.18.8 the sound of time

	private void tickTolls(ServerLevel level, long now) {
		if (tollsPending > 0 && now >= nextTollAt) {
			tollsPending--;
			nextTollAt = now + 24;
			for (ServerPlayer p : level.players()) {
				level.playSound(null, p.getX(), p.getY() + 8, p.getZ(), SoundEvents.BELL_BLOCK, net.minecraft.sounds.SoundSource.AMBIENT, 2.0f, 0.5f);
				level.playSound(null, p.getX(), p.getY() + 8, p.getZ(), SoundEvents.BELL_RESONATE, net.minecraft.sounds.SoundSource.AMBIENT, 1.0f, 0.5f);
			}
		}
		if (stage != Stage.CLOCK && stage != Stage.THRONE) {
			return;
		}
		// a soft toll every in-game hour of clock
		long hour = (long) (clockLeft / 1000.0);
		if (lastHour >= 0 && hour < lastHour && clockLeft > 0) {
			for (ServerPlayer p : level.players()) {
				level.playSound(null, p.getX(), p.getY() + 6, p.getZ(), SoundEvents.BELL_BLOCK, net.minecraft.sounds.SoundSource.AMBIENT, 0.6f, 0.6f);
			}
		}
		lastHour = hour;
		// the last real minute: a tick every second, louder at the end
		double realLeft = clockLeft / Math.max(0.01, clockRate());
		long sec = (long) Math.ceil(realLeft / 20.0);
		if (realLeft <= 60 * 20 && sec != lastSecond && clockLeft > 0) {
			float vol = 0.4f + 0.6f * (float) (1.0 - realLeft / 1200.0);
			for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
				p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.NOTE_BLOCK_HAT.value(), net.minecraft.sounds.SoundSource.AMBIENT, vol,
						sec % 2 == 0 ? 0.5f : 0.6f);
			}
		}
		lastSecond = sec;
	}

	// ---------------------------------------------------------------- v0.18.8 strikes of the clock and incursions

	/** The clock strikes ({@code i} = 0..3: IX, X, XI, the final hour): three tolls, a title, and an Incursion opens. */
	private void strike(ServerLevel level, int i) {
		MinecraftServer server = level.getServer();
		tollsPending = 3;
		nextTollAt = level.getGameTime();
		titleAll(server, Component.translatable("title.projecthero.doom_clock.strike." + i).withStyle(ChatFormatting.DARK_GREEN, ChatFormatting.BOLD),
				Component.translatable("title.projecthero.doom_clock.strike.sub").withStyle(ChatFormatting.LIGHT_PURPLE));
		doomSays(server, "strike" + i);
		for (ServerPlayer p : level.players()) {
			DoomFx.shake(level, p.position(), 0.5f, 30, 4);
		}
		if (incursionUntil < 0) {
			openIncursion(level, i);
		}
		hudDirty = true;
		sendSky(server);
	}

	private void openIncursion(ServerLevel level, int strikeIndex) {
		BlockPos at = focusPos(level);
		BlockPos site = DoomStructures.findSite(level, at, DoomTuning.INCURSION_MIN, DoomTuning.INCURSION_MAX, 2, 6, level.random);
		if (site == null) {
			int x = at.getX() + DoomTuning.INCURSION_MIN, z = at.getZ();
			site = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
		}
		incursionPos = site;
		incursionIndex = strikeIndex;
		incursionStrike = DoomTuning.STRIKES_AT[strikeIndex];
		incursionUntil = level.getGameTime() + DoomTuning.INCURSION_LIFE;
		incursionWaveAt = level.getGameTime() + 40;
		Vec3 c = Vec3.atBottomCenterOf(site);
		DoomRiftEntity r = DoomRiftEntity.open(level, c.add(0, 3, 0), 3.2f, null, 0, "").life(DoomTuning.INCURSION_LIFE + 200);
		incursionRift = r.getUUID();
		int n = Math.max(1, overworldPlayers(level).size());
		DoomCoreEntity core = DoomCoreEntity.spawn(level, DoomCoreEntity.INCURSION, c.add(0, 2.2, 0),
				DoomTuning.INCURSION_HEALTH + DoomTuning.INCURSION_HEALTH_PER * (n - 1), id());
		incursionCore = core.getUUID();
		tellAll(level.getServer(), Component.translatable("message.projecthero.doom_clock.incursion", site.getX(), site.getY(), site.getZ(),
				DoomTuning.INCURSION_LIFE / 1200).withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
		hudDirty = true;
	}

	private void tickIncursion(ServerLevel level, long now) {
		if (incursionUntil < 0) {
			return;
		}
		if (now >= incursionUntil) {
			endIncursion(level, false);
			return;
		}
		if (now >= incursionWaveAt && incursionPos != null) {
			incursionWaveAt = now + DoomTuning.INCURSION_WAVE;
			int n = Math.max(1, overworldPlayers(level).size());
			Vec3 c = Vec3.atBottomCenterOf(incursionPos);
			int bots = Math.min(6, 2 + n);
			for (int i = 0; i < bots && ownedAlive(level) < DoomTuning.MAX_EVENT_MOBS; i++) {
				double a = i * Math.PI * 2 / bots + level.random.nextDouble();
				DoombotEntity b = DoombotEntity.spawn(level, c.add(Math.cos(a) * 3, 2, Math.sin(a) * 3), DoombotEntity.roleFor(i, 1.0 - clockFraction()));
				if (b != null) {
					own(b);
				}
			}
			// the later strikes send a variant boss through with the first wave
			if (incursionIndex >= 2 && now < incursionUntil - DoomTuning.INCURSION_LIFE + DoomTuning.INCURSION_WAVE) {
				Mob v = DoomVariants.spawn(level, DoomVariants.POOL.get(level.random.nextInt(DoomVariants.POOL.size())), c.add(0, 1, 0), false);
				if (v != null) {
					own(v);
					noteVariant(v);
				}
			}
			DoomFx.sound(level, c, SoundEvents.WITHER_SHOOT, 1.4f, 0.5f);
		}
	}

	/** The incursion ends: sealed (its core broken) turns the clock back; missed (time ran out) pushes it on. */
	private void endIncursion(ServerLevel level, boolean sealed) {
		MinecraftServer server = level.getServer();
		double before = clockLeft;
		clockLeft = DoomTuning.afterIncursion(clockLeft, sealed, incursionStrike);
		int hours = (int) Math.round(Math.abs(clockLeft - before) / 1000.0);
		if (incursionRift != null && level.getEntity(incursionRift) instanceof DoomRiftEntity r) {
			r.close(level);
		}
		if (incursionCore != null && level.getEntity(incursionCore) instanceof DoomCoreEntity c && c.isAlive()) {
			c.discard();
		}
		incursionRift = null;
		incursionCore = null;
		incursionUntil = -1;
		if (sealed) {
			titleAll(server, Component.translatable("title.projecthero.doom_clock.sealed").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
					Component.translatable("title.projecthero.doom_clock.sealed.sub", hours).withStyle(ChatFormatting.GRAY));
			doomSays(server, "incursion_sealed");
		} else {
			titleAll(server, Component.translatable("title.projecthero.doom_clock.missed").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
					Component.translatable("title.projecthero.doom_clock.missed.sub", hours).withStyle(ChatFormatting.GRAY));
			doomSays(server, "incursion_missed");
		}
		for (ServerPlayer p : level.players()) {
			level.playSound(null, p.blockPosition(), sealed ? SoundEvents.BEACON_DEACTIVATE : SoundEvents.WITHER_SPAWN, net.minecraft.sounds.SoundSource.HOSTILE,
					0.8f, sealed ? 1.4f : 0.5f);
		}
		hudDirty = true;
	}

	// ---------------------------------------------------------------- v0.18.8 the finale arena

	/** Twelve Latverian obelisks round the Great Rift (TempBlocks: air and natural ground only, all put back). */
	private void buildObelisks(ServerLevel level, BlockPos centre) {
		if (obelisks) {
			return;
		}
		obelisks = true;
		for (int i = 0; i < DoomTuning.OBELISKS; i++) {
			double a = i * Math.PI * 2 / DoomTuning.OBELISKS;
			int x = (int) Math.round(centre.getX() + Math.cos(a) * DoomTuning.OBELISK_RADIUS);
			int z = (int) Math.round(centre.getZ() + Math.sin(a) * DoomTuning.OBELISK_RADIUS);
			int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
			if (Math.abs(y - centre.getY()) > 16) {
				continue;
			}
			BlockPos base = new BlockPos(x, y, z);
			for (int h = 0; h < 4; h++) {
				temp.place(level, base.above(h), (h == 3 ? net.minecraft.world.level.block.Blocks.CHISELED_POLISHED_BLACKSTONE
						: net.minecraft.world.level.block.Blocks.POLISHED_BLACKSTONE_BRICKS).defaultBlockState());
			}
			temp.place(level, base.above(4), net.minecraft.world.level.block.Blocks.SOUL_LANTERN.defaultBlockState());
		}
	}

	/** The arena's edge: a green ring of light at the fighting radius. */
	private void arenaBoundary(ServerLevel level) {
		Entity d = doomId == null ? null : level.getEntity(doomId);
		Vec3 c = greatRiftPos == null ? null : Vec3.atBottomCenterOf(greatRiftPos);
		if (c == null) {
			return;
		}
		DoomFx.ring(level, DoomFx.GREEN, c.add(0, 1.2, 0), DoomTuning.FINALE_RADIUS, 120);
		if (d != null) {
			for (ServerPlayer p : level.players()) {
				if (p.distanceTo(d) > DoomTuning.FINALE_RADIUS && p.distanceTo(d) < DoomTuning.FINALE_RADIUS + 32) {
					p.displayClientMessage(Component.translatable("message.projecthero.doom_clock.outside").withStyle(ChatFormatting.YELLOW), true);
				}
			}
		}
	}

	// ---------------------------------------------------------------- v0.18.8 the HUD

	private void sendHud(MinecraftServer server) {
		hudDirty = false;
		int st = switch (stage) {
			case OPENING -> 0;
			case CLOCK -> 1;
			case THRONE -> 2;
			case FINALE -> 3;
			case GOD -> 4;
		};
		List<Long> standing = new ArrayList<>();
		for (Anchor a : anchors) {
			if (!a.down && a.pos != null) {
				standing.add(a.pos.asLong());
			}
		}
		int embState = embassy == null ? 0 : hintsGiven >= 2 || vaultOpen ? 2 : hintsGiven >= 1 ? 1 : 0;
		long emb = DoomClockPayload.NONE;
		if (embassy != null && embState == 2) {
			emb = embassy.asLong();
		} else if (embassy != null && embState == 1) {
			emb = new BlockPos(Math.round(embassy.getX() / 64f) * 64, embassy.getY(), Math.round(embassy.getZ() / 64f) * 64).asLong();
		}
		long now = server.overworld().getGameTime();
		int cold = (int) Math.max(0, Math.min(Integer.MAX_VALUE, platformColdUntil - now));
		Entity doom = doomId == null ? null : server.overworld().getEntity(doomId);
		DoomClockPayload pl = new DoomClockPayload(true, (float) clockFraction(), (float) clockRate(), st, anchorsDown, DoomTuning.ANCHOR_AT.length, standing,
				embState, emb, vaultOpen, cold, (float) DoomTuning.earlyScale(clockFraction()),
				incursionUntil >= 0 && incursionPos != null ? incursionPos.asLong() : DoomClockPayload.NONE,
				incursionUntil >= 0 ? (int) Math.max(0, incursionUntil - now) : 0, greatRiftPos == null ? DoomClockPayload.NONE : greatRiftPos.asLong(),
				stage == Stage.FINALE && doom != null ? doom.blockPosition().asLong() : DoomClockPayload.NONE);
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			boolean show = p.level().dimension() == Level.OVERWORLD || p.level().dimension() == ThroneWorld.DIMENSION;
			ServerPlayNetworking.send(p, show ? pl : DoomClockPayload.off());
		}
	}

	private void opening(ServerLevel level) {
		MinecraftServer server = level.getServer();
		DoomWorldState ws = DoomWorldState.get(server);
		ws.started++;
		ws.setDirty();
		titleAll(server, Component.translatable("title.projecthero.doom_clock").withStyle(ChatFormatting.DARK_GREEN, ChatFormatting.BOLD),
				Component.translatable("title.projecthero.doom_clock.sub").withStyle(ChatFormatting.GRAY));
		doomSays(server, "opening1");
		doomSays(server, "opening2");
		for (ServerPlayer p : level.players()) {
			level.playSound(null, p.blockPosition(), SoundEvents.END_PORTAL_SPAWN, net.minecraft.sounds.SoundSource.HOSTILE, 0.8f, 0.5f);
			level.playSound(null, p.blockPosition(), SoundEvents.WITHER_SPAWN, net.minecraft.sounds.SoundSource.HOSTILE, 0.6f, 0.6f);
		}
		sendSky(server);
	}

	private void tickClock(ServerLevel level, long now) {
		MinecraftServer server = level.getServer();
		double f = clockFraction();
		// Rift Anchors
		for (int i = 0; i < DoomTuning.ANCHOR_AT.length; i++) {
			if (f <= DoomTuning.ANCHOR_AT[i] && anchors.size() == i && now >= nextAnchorTry) {
				if (!spawnAnchor(level)) {
					nextAnchorTry = now + 600;
				}
			}
		}
		// the Embassy
		if (f <= DoomTuning.EMBASSY_AT && embassy == null && now >= nextAnchorTry) {
			if (!buildEmbassy(level)) {
				nextAnchorTry = now + 600;
			}
		}
		// rifts near players
		if (now >= nextRiftAt) {
			nextRiftAt = now + DoomTuning.RIFT_EVERY;
			openRifts(level, f);
		}
		// guards come back to the anchors and the embassy
		for (Anchor a : anchors) {
			if (!a.down && now >= a.guardsAt) {
				a.guardsAt = now + DoomTuning.GUARD_TOPUP;
				guard(level, a.pos, 2, false);
			}
		}
		if (embassy != null && !vaultOpen && now >= embassyGuardsAt) {
			embassyGuardsAt = now + DoomTuning.GUARD_TOPUP;
			guard(level, embassy, 3, true);
		}
		// v0.18.8: the clock strikes at 75 / 50 / 25 / 10% (each once), opening an Incursion
		while (strikesDone < DoomTuning.STRIKES_AT.length && f <= DoomTuning.STRIKES_AT[strikesDone]) {
			strike(level, strikesDone++);
		}
		tickIncursion(level, now);
		// the great rift opens near the end
		if (f <= DoomTuning.GREAT_RIFT_AT && greatRift == null) {
			openGreatRift(level);
		}
		if (clockLeft <= 0) {
			startFinale(level, now);
		}
		// a tick-down warning each in-game day
		long before = (long) ((clockLeft + 10 * clockRate()) / 24000L), after = (long) (clockLeft / 24000L);
		if (after < before && clockLeft > 0) {
			tellAll(server, Component.translatable("message.projecthero.doom_clock.day", after + 1).withStyle(ChatFormatting.GREEN));
		}
	}

	private BlockPos focusPos(ServerLevel level) {
		ServerPlayer p = earnedBy == null ? null : level.getServer().getPlayerList().getPlayer(earnedBy);
		if (p != null && p.level() == level) {
			return p.blockPosition();
		}
		List<ServerPlayer> ps = overworldPlayers(level);
		if (!ps.isEmpty()) {
			return ps.get(level.random.nextInt(ps.size())).blockPosition();
		}
		return center();
	}

	private boolean spawnAnchor(ServerLevel level) {
		BlockPos site = DoomStructures.findSite(level, focusPos(level), DoomTuning.ANCHOR_MIN, DoomTuning.ANCHOR_MAX, 3, 8, level.random);
		if (site == null) {
			return false;
		}
		BlockPos corePos = DoomStructures.anchor(level, temp, site);
		int n = Math.max(1, overworldPlayers(level).size());
		DoomCoreEntity core = DoomCoreEntity.spawn(level, DoomCoreEntity.ANCHOR, Vec3.atCenterOf(corePos),
				DoomTuning.ANCHOR_HEALTH + DoomTuning.ANCHOR_HEALTH_PER * (n - 1), id());
		Anchor a = new Anchor();
		a.pos = site;
		a.core = core.getUUID();
		a.guardsAt = level.getGameTime() + DoomTuning.GUARD_TOPUP;
		anchors.add(a);
		guard(level, site, 3, false);
		tellAll(level.getServer(), Component.translatable("message.projecthero.doom_clock.anchor", anchors.size(), site.getX(), site.getY(), site.getZ())
				.withStyle(ChatFormatting.LIGHT_PURPLE));
		return true;
	}

	private boolean buildEmbassy(ServerLevel level) {
		BlockPos site = DoomStructures.findSite(level, focusPos(level), DoomTuning.EMBASSY_MIN, DoomTuning.EMBASSY_MAX, 6, 11, level.random);
		if (site == null) {
			return false;
		}
		embassy = site;
		platform = DoomStructures.embassy(level, temp, site);
		DoomCoreEntity lock = DoomCoreEntity.spawn(level, DoomCoreEntity.LOCK, Vec3.atCenterOf(site.offset(0, 2, 1)), DoomTuning.LOCK_HEALTH, id());
		lockCore = lock.getUUID();
		guard(level, site, 4, true);
		embassyGuardsAt = level.getGameTime() + DoomTuning.GUARD_TOPUP;
		doomSays(level.getServer(), "embassy");
		tellAll(level.getServer(), Component.translatable("message.projecthero.doom_clock.embassy").withStyle(ChatFormatting.DARK_GREEN));
		giveHint(level);
		return true;
	}

	private void giveHint(ServerLevel level) {
		if (embassy == null || hintsGiven >= anchorsDown || hintsGiven >= 2) {
			return;
		}
		hintsGiven = Math.min(2, anchorsDown);
		if (hintsGiven >= 2) {
			tellAll(level.getServer(), Component.translatable("message.projecthero.doom_clock.hint_exact", embassy.getX(), embassy.getY(), embassy.getZ())
					.withStyle(ChatFormatting.GOLD));
		} else {
			Anchor last = anchors.isEmpty() ? null : anchors.get(anchors.size() - 1);
			BlockPos from = last == null ? center() : last.pos;
			for (Anchor a : anchors) {
				if (a.down) {
					from = a.pos;
				}
			}
			int dx = embassy.getX() - from.getX(), dz = embassy.getZ() - from.getZ();
			int dist = (int) Math.round(Math.sqrt(dx * dx + dz * dz) / 50.0) * 50;
			tellAll(level.getServer(), Component.translatable("message.projecthero.doom_clock.hint_rough", dist,
					Component.translatable("message.projecthero.doom_clock.dir." + compass(dx, dz)), from.getX(), from.getZ()).withStyle(ChatFormatting.GOLD));
		}
	}

	private static String compass(int dx, int dz) {
		double a = Math.toDegrees(Math.atan2(dx, -dz)); // 0 = north
		String[] dirs = { "n", "ne", "e", "se", "s", "sw", "w", "nw" };
		int i = (int) Math.round(((a + 360) % 360) / 45.0) % 8;
		return dirs[i];
	}

	private void guard(ServerLevel level, BlockPos at, int n, boolean elite) {
		if (ownedAlive(level) >= DoomTuning.MAX_EVENT_MOBS) {
			return;
		}
		int near = level.getEntitiesOfClass(DoombotEntity.class, new net.minecraft.world.phys.AABB(at).inflate(24), b -> b.side() == null).size();
		for (int i = near; i < n; i++) {
			double a = level.random.nextDouble() * Math.PI * 2;
			Vec3 p = Vec3.atBottomCenterOf(at).add(Math.cos(a) * 5, 2, Math.sin(a) * 5);
			DoombotEntity b = DoombotEntity.spawn(level, p, elite && i == 0);
			if (b != null) {
				own(b);
			}
		}
	}

	private void openRifts(ServerLevel level, double f) {
		for (ServerPlayer p : overworldPlayers(level)) {
			if (level.random.nextDouble() > DoomTuning.RIFT_CHANCE || ownedAlive(level) >= DoomTuning.MAX_EVENT_MOBS) {
				continue;
			}
			double a = level.random.nextDouble() * Math.PI * 2;
			double d = DoomTuning.RIFT_MIN + level.random.nextDouble() * (DoomTuning.RIFT_MAX - DoomTuning.RIFT_MIN);
			int x = (int) (p.getX() + Math.cos(a) * d), z = (int) (p.getZ() + Math.sin(a) * d);
			int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
			if (Math.abs(y - p.getY()) > 20) {
				y = (int) p.getY();
			}
			int bots = 2 + (int) ((1 - f) * 3) + level.random.nextInt(2);
			String variant = "";
			if (f <= DoomTuning.VARIANTS_FROM && level.random.nextDouble() < DoomTuning.VARIANT_CHANCE) {
				variant = DoomVariants.POOL.get(level.random.nextInt(DoomVariants.POOL.size()));
			}
			DoomRiftEntity.open(level, new Vec3(x + 0.5, y + 1, z + 0.5), variant.isEmpty() ? 1.2f : 2.0f, id(), bots, variant);
			p.displayClientMessage(Component.translatable("message.projecthero.doom_clock.rift").withStyle(ChatFormatting.LIGHT_PURPLE), true);
		}
	}

	private void openGreatRift(ServerLevel level) {
		BlockPos at = focusPos(level);
		BlockPos site = DoomStructures.findSite(level, at, 40, 80, 2, 6, level.random);
		if (site == null) {
			site = new BlockPos(at.getX() + 48, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX() + 48, at.getZ()), at.getZ());
		}
		greatRiftPos = site;
		DoomRiftEntity r = DoomRiftEntity.great(level, Vec3.atBottomCenterOf(site).add(0, 4, 0), id());
		greatRift = r.getUUID();
		tellAll(level.getServer(), Component.translatable("message.projecthero.doom_clock.great_rift", site.getX(), site.getY(), site.getZ())
				.withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD));
		doomSays(level.getServer(), "great_rift");
	}

	/** One of the event's cores died (an anchor or the Embassy lock). */
	public void onCoreDestroyed(ServerLevel level, DoomCoreEntity core) {
		MinecraftServer server = level.getServer();
		hudDirty = true;
		if (core.kind() == DoomCoreEntity.INCURSION) {
			if (core.getUUID().equals(incursionCore)) {
				incursionCore = null;
				endIncursion(level, true);
			}
			return;
		}
		if (core.kind() == DoomCoreEntity.LOCK) {
			vaultOpen = true;
			lockCore = null;
			if (platform != null) {
				DoomStructures.openVault(level, temp, platform);
			}
			tellAll(server, Component.translatable("message.projecthero.doom_clock.vault_open").withStyle(ChatFormatting.GOLD));
			return;
		}
		for (Anchor a : anchors) {
			if (core.getUUID().equals(a.core) && !a.down) {
				a.down = true;
				anchorsDown++;
				int pct = (int) Math.round(clockRate() * 100);
				tellAll(server, Component.translatable("message.projecthero.doom_clock.anchor_down", anchorsDown, DoomTuning.ANCHOR_AT.length, pct)
						.withStyle(ChatFormatting.AQUA));
				doomSays(server, "anchor_down");
				giveHint(level);
			}
		}
	}

	// ---------------------------------------------------------------- the Time Platform

	/** A player used the platform's gold block. True if it was ours (the click is consumed). */
	public boolean usePlatform(ServerPlayer p, BlockPos clicked) {
		if (platform == null || !clicked.equals(platform.below())) {
			return false;
		}
		ServerLevel level = p.serverLevel();
		long now = level.getGameTime();
		if (!vaultOpen) {
			p.displayClientMessage(Component.translatable("message.projecthero.doom_clock.platform_sealed").withStyle(ChatFormatting.RED), true);
		} else if (stage != Stage.CLOCK) {
			p.displayClientMessage(Component.translatable("message.projecthero.doom_clock.platform_busy").withStyle(ChatFormatting.RED), true);
		} else if (now < platformColdUntil) {
			p.displayClientMessage(Component.translatable("message.projecthero.doom_clock.platform_cold", (platformColdUntil - now) / 1200 + 1)
					.withStyle(ChatFormatting.RED), true);
		} else if (platformSpoolAt < 0) {
			platformUser = p.getUUID();
			platformSpoolAt = now + DoomTuning.PLATFORM_SPOOL;
			level.playSound(null, platform, SoundEvents.BEACON_ACTIVATE, net.minecraft.sounds.SoundSource.BLOCKS, 1.5f, 0.6f);
			p.displayClientMessage(Component.translatable("message.projecthero.doom_clock.platform_spool").withStyle(ChatFormatting.GREEN), true);
		}
		return true;
	}

	private void tickPlatformSpool(ServerLevel level, long now) {
		if (platformSpoolAt < 0 || platform == null) {
			return;
		}
		Vec3 c = Vec3.atBottomCenterOf(platform);
		DoomFx.ring(level, DoomFx.GREEN_BIG, c.add(0, 0.2, 0), 1.6, 20);
		DoomFx.forced(level, net.minecraft.core.particles.ParticleTypes.REVERSE_PORTAL, c.x, c.y + 1, c.z, 20, 1.0, 1.0, 1.0, 0.05);
		if (now < platformSpoolAt) {
			return;
		}
		platformSpoolAt = -1;
		ServerPlayer user = platformUser == null ? null : level.getServer().getPlayerList().getPlayer(platformUser);
		platformUser = null;
		if (user == null || stage != Stage.CLOCK) {
			return;
		}
		Set<ServerPlayer> going = new LinkedHashSet<>();
		going.add(user);
		Squad squad = SquadManager.get(level.getServer()).squadOf(user.getUUID());
		if (squad != null) {
			for (UUID m : squad.members()) {
				ServerPlayer mp = level.getServer().getPlayerList().getPlayer(m);
				if (mp != null && mp.isAlive() && !mp.isSpectator()) {
					going.add(mp);
				}
			}
		}
		for (ServerPlayer p : level.players()) {
			if (p.distanceToSqr(c) <= DoomTuning.PLATFORM_REACH * DoomTuning.PLATFORM_REACH && p.isAlive() && !p.isSpectator()) {
				going.add(p);
			}
		}
		startThrone(level, new ArrayList<>(going), false, 1f);
	}

	// ---------------------------------------------------------------- the Throne World

	/** Takes {@code who} to the Throne World and starts a Doom fight there (early: the weaker Doom; god: phase 5 at {@code fraction}). */
	public boolean startThrone(ServerLevel overworld, List<ServerPlayer> who, boolean god, float fraction) {
		MinecraftServer server = overworld.getServer();
		ServerLevel throne = ThroneWorld.build(server);
		if (throne == null || who.isEmpty()) {
			return false;
		}
		fighters.clear();
		int i = 0;
		for (ServerPlayer p : who) {
			if (p.level() != throne) {
				returns.putIfAbsent(p.getUUID(), new Return(p.level().dimension(), p.getX(), p.getY(), p.getZ()));
			}
			fighters.add(p.getUUID());
			if (god) {
				List<Vec3> isl = ThroneArena.islands(ThroneWorld.ORIGIN, ThroneArena.RADIUS);
				Vec3 at = isl.get(1 + (i % (isl.size() - 1))).add(0, 0.1, 0);
				p.teleportTo(throne, at.x, at.y, at.z, 180f, 0f);
				p.resetFallDistance();
			} else {
				ThroneWorld.sendIn(throne, p, i, who.size());
			}
			i++;
		}
		if (god) {
			ThroneArena.rewrite(throne, ThroneWorld.ORIGIN, ThroneArena.RADIUS);
			throneRewritten = true;
		}
		DoctorDoomEntity doom = DoomEntityTypes.DOCTOR_DOOM.create(throne);
		if (doom == null) {
			return false;
		}
		Vec3 at = Vec3.atBottomCenterOf(ThroneWorld.ORIGIN).add(0, god ? 3 : 2, god ? 0 : -6);
		doom.moveTo(at.x, at.y, at.z, 0f, 0f);
		doom.configure(id(), who.size(), god, !god);
		if (god) {
			doom.becomeGod(fraction);
		} else {
			// v0.18.8: the earlier you strike, the weaker he is
			earlyScale = (float) DoomTuning.earlyScale(clockFraction());
			doom.rescale(earlyScale);
			doom.arrive();
			tellAll(server, Component.translatable("message.projecthero.doom_clock.early_strength", Math.round(earlyScale * 100))
					.withStyle(ChatFormatting.GREEN));
		}
		throne.addFreshEntity(doom);
		doomId = doom.getUUID();
		doomMissing = 0;
		emptyTicks = 0;
		stage = god ? Stage.GOD : Stage.THRONE;
		stageSince = overworld.getGameTime();
		if (!god) {
			doom.say(throne, "throne_welcome");
		} else {
			doom.say(throne, "god_welcome");
		}
		return true;
	}

	private void tickThrone(ServerLevel overworld, long now, boolean god) {
		MinecraftServer server = overworld.getServer();
		ServerLevel throne = ThroneWorld.level(server);
		DoctorDoomEntity doom = throne == null ? null : findDoom(throne, god);
		if (doom == null) {
			return;
		}
		doomFraction = doom.getHealth() / doom.getMaxHealth();
		// anyone still standing?
		boolean anyone = false;
		for (ServerPlayer p : throne.players()) {
			if (p.isAlive() && !p.isSpectator() && !SquadKnockdown.isKnocked(p)) {
				anyone = true;
				fighters.add(p.getUUID());
			}
		}
		emptyTicks = anyone ? 0 : emptyTicks + 10;
		if (emptyTicks >= 30 * 20) {
			if (god) {
				lose(overworld);
			} else {
				earlyLoss(overworld, doom);
			}
		}
		if (!god) {
			tickIncursion(overworld, now); // an Incursion left open on Earth keeps counting down
		}
		// the clock still runs out while the early fight goes on
		if (!god && clockLeft <= 0) {
			sendAllHome(server);
			doom.cleanupSummons(throne);
			doom.discard();
			restoreThrone(server);
			startFinale(overworld, now);
		}
	}

	/** The Doom of the current fight; respawns him if his chunk lost him (a server restart) for 10 s. */
	private DoctorDoomEntity findDoom(ServerLevel level, boolean god) {
		if (doomId != null && level.getEntity(doomId) instanceof DoctorDoomEntity d && d.isAlive()) {
			doomMissing = 0;
			return d;
		}
		if (doomId != null) {
			level.getChunk(stage == Stage.FINALE && greatRiftPos != null ? greatRiftPos : ThroneWorld.ORIGIN);
		}
		doomMissing += 10;
		if (doomMissing < 200) {
			return null;
		}
		doomMissing = 0;
		DoctorDoomEntity doom = DoomEntityTypes.DOCTOR_DOOM.create(level);
		if (doom == null) {
			return null;
		}
		Vec3 at = stage == Stage.FINALE && greatRiftPos != null ? Vec3.atBottomCenterOf(greatRiftPos).add(0, 2, 0)
				: Vec3.atBottomCenterOf(ThroneWorld.ORIGIN).add(0, 3, 0);
		doom.moveTo(at.x, at.y, at.z, 0f, 0f);
		doom.configure(id(), Math.max(1, fighters.size()), stage != Stage.THRONE, stage == Stage.THRONE);
		if (stage == Stage.THRONE) {
			doom.rescale(earlyScale);
		}
		if (god) {
			doom.becomeGod(doomFraction);
		} else {
			doom.debugSetHealthFraction(doomFraction);
		}
		level.addFreshEntity(doom);
		doomId = doom.getUUID();
		return doom;
	}

	private void earlyLoss(ServerLevel overworld, DoctorDoomEntity doom) {
		MinecraftServer server = overworld.getServer();
		ServerLevel throne = ThroneWorld.level(server);
		doom.say(throne, "early_win");
		doom.cleanupSummons(throne);
		doom.discard();
		sendAllHome(server);
		restoreThrone(server);
		doomId = null;
		stage = Stage.CLOCK;
		stageSince = overworld.getGameTime();
		platformColdUntil = overworld.getGameTime() + DoomTuning.PLATFORM_COLD;
		tellAll(server, Component.translatable("message.projecthero.doom_clock.early_lost").withStyle(ChatFormatting.RED));
	}

	private void sendAllHome(MinecraftServer server) {
		ServerLevel throne = ThroneWorld.level(server);
		if (throne == null) {
			return;
		}
		for (ServerPlayer p : List.copyOf(throne.players())) {
			Return r = returns.remove(p.getUUID());
			ServerLevel dest = r == null ? null : server.getLevel(r.dim());
			if (dest == null) {
				dest = server.overworld();
				BlockPos spawn = dest.getSharedSpawnPos();
				p.teleportTo(dest, spawn.getX() + 0.5, dest.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spawn.getX(), spawn.getZ()), spawn.getZ() + 0.5,
						p.getYRot(), 0f);
			} else {
				p.teleportTo(dest, r.x(), r.y(), r.z(), p.getYRot(), 0f);
			}
			p.resetFallDistance();
		}
		returns.clear();
	}

	private void restoreThrone(MinecraftServer server) {
		ServerLevel throne = ThroneWorld.level(server);
		if (throne != null) {
			ThroneArena.restore(throne, ThroneWorld.ORIGIN, ThroneArena.RADIUS);
			// leftovers: projectiles, bots, imps, cores
			for (Entity e : throne.getEntities((Entity) null, new net.minecraft.world.phys.AABB(ThroneWorld.ORIGIN).inflate(80),
					e -> e.getTags().contains(DoomCombat.DOOM_SIDE) || e instanceof DoomCoreEntity || e instanceof DoomRiftEntity
							|| e instanceof com.projecthero.mod.doctordoom.entity.DoomProjectileEntity)) {
				if (e instanceof Mob m && DoomVariants.isVariant(m)) {
					DoomVariants.collapse(throne, m);
				} else {
					e.discard();
				}
			}
		}
		throneRewritten = false;
	}

	// ---------------------------------------------------------------- the finale

	private void startFinale(ServerLevel level, long now) {
		MinecraftServer server = level.getServer();
		if (greatRift == null || greatRiftPos == null) {
			openGreatRift(level);
		}
		stage = Stage.FINALE;
		stageSince = now;
		clockLeft = 0;
		if (incursionUntil >= 0) {
			endIncursion(level, false);
			clockLeft = 0;
		}
		hudDirty = true;
		buildObelisks(level, greatRiftPos);
		DoctorDoomEntity doom = DoomEntityTypes.DOCTOR_DOOM.create(level);
		if (doom == null) {
			return;
		}
		Vec3 at = Vec3.atBottomCenterOf(greatRiftPos).add(0, 2, 0);
		int n = 0;
		for (ServerPlayer p : level.players()) {
			if (p.distanceToSqr(at) < 96 * 96 && !p.isSpectator()) {
				n++;
			}
		}
		doom.moveTo(at.x, at.y, at.z, 0f, 0f);
		doom.configure(id(), Math.max(1, Math.max(n, overworldPlayers(level).size())), true, false);
		doom.arrive();
		level.addFreshEntity(doom);
		own(doom);
		doomId = doom.getUUID();
		titleAll(server, Component.translatable("title.projecthero.doom_clock.zero").withStyle(ChatFormatting.DARK_GREEN, ChatFormatting.BOLD),
				Component.translatable("title.projecthero.doom_clock.zero.sub", greatRiftPos.getX(), greatRiftPos.getZ()).withStyle(ChatFormatting.GRAY));
		doomSays(server, "finale");
		finaleEngaged = -1;
		emptyTicks = 0;
	}

	private void tickFinale(ServerLevel level, long now) {
		DoctorDoomEntity doom = findDoom(level, false);
		if (doom == null) {
			return;
		}
		doomFraction = doom.getHealth() / doom.getMaxHealth();
		boolean anyone = false;
		for (ServerPlayer p : level.players()) {
			if (p.distanceTo(doom) <= DoomTuning.FINALE_RADIUS && p.isAlive() && !p.isSpectator()) {
				fighters.add(p.getUUID());
				if (!SquadKnockdown.isKnocked(p)) {
					anyone = true;
				}
			}
		}
		if (anyone && finaleEngaged < 0) {
			finaleEngaged = now;
		}
		if (finaleEngaged >= 0) {
			emptyTicks = anyone ? 0 : emptyTicks + 10;
			if (emptyTicks >= 30 * 20 || now - finaleEngaged >= DoomTuning.FINALE_TIMEOUT) {
				lose(level);
			}
		} else if (now - stageSince >= DoomTuning.FINALE_WAIT) {
			lose(level);
		}
	}

	/** Earth Doom reached phase 5: he takes the fight into his rewritten Throne World as God Emperor. */
	public void onGodPhase(ServerLevel level, DoctorDoomEntity doom) {
		if (stage != Stage.FINALE) {
			return;
		}
		List<ServerPlayer> who = new ArrayList<>();
		for (ServerPlayer p : level.players()) {
			if (p.distanceTo(doom) <= DoomTuning.FINALE_RADIUS * 1.5 && p.isAlive() && !p.isSpectator()) {
				who.add(p);
			}
		}
		float fraction = doom.getHealth() / doom.getMaxHealth();
		titleAll(level.getServer(), Component.translatable("title.projecthero.doom.god").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
				Component.translatable("title.projecthero.doom.god.sub").withStyle(ChatFormatting.YELLOW));
		doom.cleanupSummons(level);
		disown(doom.getUUID());
		doom.discard();
		if (who.isEmpty() || !startThrone(level, who, true, fraction)) {
			// nobody to take: he stays on Earth, ascended in place
			DoctorDoomEntity d = DoomEntityTypes.DOCTOR_DOOM.create(level);
			if (d != null) {
				d.moveTo(doom.getX(), doom.getY(), doom.getZ(), doom.getYRot(), 0f);
				d.configure(id(), Math.max(1, fighters.size()), true, false);
				d.becomeGod(fraction);
				level.addFreshEntity(d);
				own(d);
				doomId = d.getUUID();
			}
		}
	}

	public void onDoomPhase(ServerLevel level, DoctorDoomEntity doom, int next) {
		// the cutscene and lines come from the boss; the event only notes it for the bar
	}

	/** The early (or a spawn-egg-free event) Doom was beaten at 15%. */
	public void onDoomBeaten(ServerLevel level, DoctorDoomEntity doom) {
		win(level.getServer().overworld());
	}

	/** God Emperor Doom fell. */
	public void onDoomSlain(ServerLevel level, DoctorDoomEntity doom) {
		win(level.getServer().overworld());
	}

	public void own(Entity e) {
		if (e instanceof Mob m) {
			super.own(m);
		}
	}

	public void noteVariant(Mob m) {
		variants.add(m.getUUID());
	}

	// ---------------------------------------------------------------- endings

	private void win(ServerLevel overworld) {
		if (state().finished()) {
			return;
		}
		MinecraftServer server = overworld.getServer();
		for (UUID u : fighters) {
			ServerPlayer p = server.getPlayerList().getPlayer(u);
			if (p == null) {
				continue;
			}
			BigBossKills.record(p, "doctor_doom");
			ItemStack shard = new ItemStack(DoomItems.SHARD);
			if (!p.getInventory().add(shard)) {
				p.drop(shard, false);
			}
			p.giveExperiencePoints(early() ? 1500 : 3000);
		}
		titleAll(server, Component.translatable("title.projecthero.doom_clock.won").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
				Component.translatable("title.projecthero.doom_clock.won.sub").withStyle(ChatFormatting.GRAY));
		tellAll(server, Component.translatable("message.projecthero.doom_clock.won").withStyle(ChatFormatting.GOLD));
		DoomWorldState ws = DoomWorldState.get(server);
		ws.wins++;
		ws.cooldownUntilDay = overworld.getDayTime() / 24000L + DoomTuning.COOLDOWN_DAYS_WIN;
		ws.setDirty();
		complete(overworld);
	}

	private boolean early() {
		return stage == Stage.THRONE;
	}

	private void lose(ServerLevel overworld) {
		MinecraftServer server = overworld.getServer();
		doomSays(server, "victory");
		DoomWorldState ws = DoomWorldState.get(server);
		ws.losses++;
		ws.cooldownUntilDay = overworld.getDayTime() / 24000L + DoomTuning.COOLDOWN_DAYS_LOSS;
		ws.setDirty();
		titleAll(server, Component.translatable("title.projecthero.doom_clock.lost").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
				Component.translatable("title.projecthero.doom_clock.lost.sub").withStyle(ChatFormatting.GRAY));
		fail(overworld.getServer().overworld(), Component.translatable("message.projecthero.doom_clock.lost").withStyle(ChatFormatting.RED));
	}

	@Override
	protected void onFinished(ServerLevel level, boolean success) {
		tearDown(level);
	}

	@Override
	protected void onAborted(ServerLevel level) {
		tearDown(level);
	}

	private void tearDown(ServerLevel level) {
		MinecraftServer server = level.getServer();
		ServerLevel overworld = server.overworld();
		// Doom, his cores and rifts, wherever they are
		for (ServerLevel l : new ServerLevel[] { overworld, ThroneWorld.level(server) }) {
			if (l == null) {
				continue;
			}
			if (doomId != null && l.getEntity(doomId) instanceof DoctorDoomEntity d && d.isAlive()) {
				d.cleanupSummons(l);
				DoomFx.poof(l, d.position());
				d.discard();
			}
			for (Anchor a : anchors) {
				if (a.core != null && l.getEntity(a.core) instanceof DoomCoreEntity c) {
					c.discard();
				}
			}
			if (lockCore != null && l.getEntity(lockCore) instanceof DoomCoreEntity c) {
				c.discard();
			}
			if (greatRift != null && l.getEntity(greatRift) instanceof DoomRiftEntity r) {
				r.discard();
			}
			for (UUID u : variants) {
				if (l.getEntity(u) instanceof Mob m) {
					DoomVariants.collapse(l, m);
				}
			}
		}
		variants.clear();
		sendAllHome(server);
		restoreThrone(server);
		if (pendingTemp != null) {
			temp.load(overworld, pendingTemp);
			pendingTemp = null;
		}
		temp.restore(overworld);
		bar.clear(overworld);
		if (incursionRift != null && overworld.getEntity(incursionRift) instanceof DoomRiftEntity r) {
			r.discard();
		}
		if (incursionCore != null && overworld.getEntity(incursionCore) instanceof DoomCoreEntity c) {
			c.discard();
		}
		incursionUntil = -1;
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			ServerPlayNetworking.send(p, new DoomSkyPayload(false, 0f, 0));
			ServerPlayNetworking.send(p, DoomClockPayload.off());
		}
		doomId = null;
	}

	// ---------------------------------------------------------------- bar and sky

	private void tickBar(ServerLevel level) {
		Component name;
		float progress;
		switch (stage) {
			case FINALE, GOD -> {
				name = Component.translatable("event.projecthero.doom_clock.bar.finale").withStyle(ChatFormatting.DARK_GREEN, ChatFormatting.BOLD);
				progress = 0f;
			}
			case THRONE -> {
				name = Component.translatable("event.projecthero.doom_clock.bar.throne", timeLeft()).withStyle(ChatFormatting.GREEN);
				progress = (float) clockFraction();
			}
			default -> {
				name = Component.translatable("event.projecthero.doom_clock.bar", timeLeft(), anchorsDown, DoomTuning.ANCHOR_AT.length,
						(int) Math.round(clockRate() * 100)).withStyle(ChatFormatting.GREEN);
				progress = (float) clockFraction();
			}
		}
		bar.update(level, center(), 30_000_000.0, name, Math.max(0f, Math.min(1f, progress)));
	}

	/** "2d 5h" of real clock left at the current rate (in-game days and hours). */
	private Component timeLeft() {
		double ticks = clockLeft / Math.max(0.01, clockRate());
		long hours = (long) (ticks / 1000.0);
		return Component.translatable("event.projecthero.doom_clock.time", hours / 24, hours % 24);
	}

	private void sendSky(MinecraftServer server) {
		float intensity = (float) Math.min(1.0, 0.25 + (1 - clockFraction()) * 0.75);
		int st = stage == Stage.FINALE || stage == Stage.GOD ? 1 : 0;
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			boolean on = p.level().dimension() == Level.OVERWORLD;
			ServerPlayNetworking.send(p, new DoomSkyPayload(on, intensity, st, strikesDone));
		}
	}

	private static Entity findAnywhere(MinecraftServer server, UUID u) {
		for (ServerLevel l : server.getAllLevels()) {
			Entity e = l.getEntity(u);
			if (e != null) {
				return e;
			}
		}
		return null;
	}

	// ---------------------------------------------------------------- debug

	/** {@code /projecthero raid advance doom}: OPENING -> CLOCK; in CLOCK a day off the clock (or into the finale near zero); FINALE -> Doom at the next threshold. */
	public String debugAdvance(ServerLevel level, ServerPlayer by) {
		long now = level.getGameTime();
		switch (stage) {
			case OPENING -> stageSince = now - DoomTuning.OPENING_TICKS;
			case CLOCK, THRONE -> {
				clockLeft = Math.max(0, clockLeft - 24000);
				if (clockLeft < 1) {
					clockLeft = 0;
				}
			}
			case FINALE, GOD -> {
				ServerLevel l = stage == Stage.GOD ? ThroneWorld.level(level.getServer()) : level;
				if (l != null && doomId != null && l.getEntity(doomId) instanceof DoctorDoomEntity d) {
					int p = d.phase();
					d.debugSetHealthFraction(p >= 5 ? 0.01f : DoomTuning.PHASE_AT[p] + 0.001f);
				}
			}
		}
		return stage + " clock " + String.format("%.2f", clockFraction()) + " anchors " + anchorsDown;
	}

	/** Test hook: sets the clock fraction directly. */
	public void debugSetClock(double fraction) {
		clockLeft = DoomTuning.CLOCK_TICKS * fraction;
	}

	/** Test hook: one clock step of {@code ticks} at the current rate (what {@link #onTick} does). */
	public double debugStep(int ticks) {
		double before = clockLeft;
		clockLeft = Math.max(0, clockLeft - ticks * clockRate());
		return before - clockLeft;
	}

	/** Test hook: an anchor came down. */
	public void debugAnchorDown() {
		anchorsDown++;
	}

	public int strikesDone() {
		return strikesDone;
	}

	public boolean incursionOpen() {
		return incursionUntil >= 0;
	}

	/** Test / film hook: the clock strikes now (the next strike), opening its Incursion. */
	public void debugStrike(ServerLevel level) {
		if (strikesDone < DoomTuning.STRIKES_AT.length) {
			clockLeft = Math.min(clockLeft, DoomTuning.CLOCK_TICKS * DoomTuning.STRIKES_AT[strikesDone]);
			strike(level, strikesDone++);
		}
	}

	/** Test hook: ends the open Incursion, sealed or missed. */
	public void debugEndIncursion(ServerLevel level, boolean sealed) {
		if (incursionUntil >= 0) {
			endIncursion(level, sealed);
		}
	}

	public BlockPos incursionPos() {
		return incursionPos;
	}

	/** Test / film hook: raises the Embassy at {@code site} with its vault already open. */
	public void debugEmbassyAt(ServerLevel level, BlockPos site) {
		embassy = site;
		platform = DoomStructures.embassy(level, temp, site);
		vaultOpen = true;
		DoomStructures.openVault(level, temp, platform);
	}

	/** Where the Rift Anchors stand. */
	public List<BlockPos> anchorPositions() {
		List<BlockPos> out = new ArrayList<>();
		for (Anchor an : anchors) {
			out.add(an.pos);
		}
		return out;
	}

	public void debugStage(Stage s) {
		stage = s;
	}

	/** A v0.18.7 save: count the strikes already passed so an old clock doesn't strike four times at once. */
	private static int struckBefore(double fraction) {
		int n = 0;
		for (double s : DoomTuning.STRIKES_AT) {
			if (fraction <= s) {
				n++;
			}
		}
		return n;
	}

	// ---------------------------------------------------------------- save

	@Override
	protected void saveExtra(CompoundTag tag) {
		tag.putString("Stage", stage.name());
		tag.putDouble("Clock", clockLeft);
		tag.putLong("StageSince", stageSince);
		tag.putInt("AnchorsDown", anchorsDown);
		ListTag al = new ListTag();
		for (Anchor a : anchors) {
			CompoundTag t = new CompoundTag();
			t.put("Pos", NbtUtils.writeBlockPos(a.pos));
			if (a.core != null) {
				t.putUUID("Core", a.core);
			}
			t.putBoolean("Down", a.down);
			al.add(t);
		}
		tag.put("Anchors", al);
		if (embassy != null) {
			tag.put("Embassy", NbtUtils.writeBlockPos(embassy));
		}
		if (platform != null) {
			tag.put("Platform", NbtUtils.writeBlockPos(platform));
		}
		if (lockCore != null) {
			tag.putUUID("Lock", lockCore);
		}
		tag.putBoolean("VaultOpen", vaultOpen);
		tag.putLong("PlatformCold", platformColdUntil);
		tag.putInt("Hints", hintsGiven);
		tag.putLong("NextRift", nextRiftAt);
		if (doomId != null) {
			tag.putUUID("Doom", doomId);
		}
		tag.putFloat("DoomFraction", doomFraction);
		if (greatRift != null) {
			tag.putUUID("GreatRift", greatRift);
		}
		if (greatRiftPos != null) {
			tag.put("GreatRiftPos", NbtUtils.writeBlockPos(greatRiftPos));
		}
		tag.putLong("Engaged", finaleEngaged);
		ListTag rl = new ListTag();
		returns.forEach((u, r) -> {
			CompoundTag t = new CompoundTag();
			t.putUUID("Id", u);
			t.putString("Dim", r.dim().location().toString());
			t.putDouble("X", r.x());
			t.putDouble("Y", r.y());
			t.putDouble("Z", r.z());
			rl.add(t);
		});
		tag.put("Returns", rl);
		ListTag fl = new ListTag();
		for (UUID u : fighters) {
			fl.add(NbtUtils.createUUID(u));
		}
		tag.put("Fighters", fl);
		ListTag vl = new ListTag();
		for (UUID u : variants) {
			vl.add(NbtUtils.createUUID(u));
		}
		tag.put("Variants", vl);
		tag.put("Temp", pendingTemp != null ? pendingTemp : temp.save());
		tag.putBoolean("Rewritten", throneRewritten);
		if (earnedBy != null) {
			tag.putUUID("EarnedBy", earnedBy);
		}
		tag.putInt("Strikes", strikesDone);
		if (incursionRift != null) {
			tag.putUUID("IncRift", incursionRift);
		}
		if (incursionCore != null) {
			tag.putUUID("IncCore", incursionCore);
		}
		if (incursionPos != null) {
			tag.put("IncPos", NbtUtils.writeBlockPos(incursionPos));
		}
		tag.putLong("IncUntil", incursionUntil);
		tag.putDouble("IncStrike", incursionStrike);
		tag.putInt("IncIndex", incursionIndex);
		tag.putBoolean("Obelisks", obelisks);
		tag.putFloat("EarlyScale", earlyScale);
	}

	@Override
	protected void loadExtra(CompoundTag tag) {
		try {
			stage = Stage.valueOf(tag.getString("Stage"));
		} catch (IllegalArgumentException ex) {
			stage = Stage.CLOCK;
		}
		clockLeft = tag.contains("Clock") ? tag.getDouble("Clock") : DoomTuning.CLOCK_TICKS;
		stageSince = tag.contains("StageSince") ? tag.getLong("StageSince") : -1;
		anchorsDown = tag.getInt("AnchorsDown");
		anchors.clear();
		ListTag al = tag.getList("Anchors", Tag.TAG_COMPOUND);
		for (int i = 0; i < al.size(); i++) {
			CompoundTag t = al.getCompound(i);
			Anchor a = new Anchor();
			a.pos = NbtUtils.readBlockPos(t, "Pos").orElse(BlockPos.ZERO);
			a.core = t.hasUUID("Core") ? t.getUUID("Core") : null;
			a.down = t.getBoolean("Down");
			anchors.add(a);
		}
		embassy = NbtUtils.readBlockPos(tag, "Embassy").orElse(null);
		platform = NbtUtils.readBlockPos(tag, "Platform").orElse(null);
		lockCore = tag.hasUUID("Lock") ? tag.getUUID("Lock") : null;
		vaultOpen = tag.getBoolean("VaultOpen");
		platformColdUntil = tag.getLong("PlatformCold");
		hintsGiven = tag.getInt("Hints");
		nextRiftAt = tag.getLong("NextRift");
		doomId = tag.hasUUID("Doom") ? tag.getUUID("Doom") : null;
		doomFraction = tag.contains("DoomFraction") ? tag.getFloat("DoomFraction") : 1f;
		greatRift = tag.hasUUID("GreatRift") ? tag.getUUID("GreatRift") : null;
		greatRiftPos = NbtUtils.readBlockPos(tag, "GreatRiftPos").orElse(null);
		finaleEngaged = tag.contains("Engaged") ? tag.getLong("Engaged") : -1;
		returns.clear();
		ListTag rl = tag.getList("Returns", Tag.TAG_COMPOUND);
		for (int i = 0; i < rl.size(); i++) {
			CompoundTag t = rl.getCompound(i);
			ResourceKey<Level> dim = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(t.getString("Dim")));
			returns.put(t.getUUID("Id"), new Return(dim, t.getDouble("X"), t.getDouble("Y"), t.getDouble("Z")));
		}
		fighters.clear();
		for (Tag t : tag.getList("Fighters", Tag.TAG_INT_ARRAY)) {
			fighters.add(NbtUtils.loadUUID(t));
		}
		variants.clear();
		for (Tag t : tag.getList("Variants", Tag.TAG_INT_ARRAY)) {
			variants.add(NbtUtils.loadUUID(t));
		}
		pendingTemp = TempBlocks.copy(tag, "Temp");
		throneRewritten = tag.getBoolean("Rewritten");
		earnedBy = tag.hasUUID("EarnedBy") ? tag.getUUID("EarnedBy") : null;
		strikesDone = tag.contains("Strikes") ? tag.getInt("Strikes") : struckBefore(clockLeft / DoomTuning.CLOCK_TICKS);
		incursionRift = tag.hasUUID("IncRift") ? tag.getUUID("IncRift") : null;
		incursionCore = tag.hasUUID("IncCore") ? tag.getUUID("IncCore") : null;
		incursionPos = NbtUtils.readBlockPos(tag, "IncPos").orElse(null);
		incursionUntil = tag.contains("IncUntil") ? tag.getLong("IncUntil") : -1;
		incursionStrike = tag.getDouble("IncStrike");
		incursionIndex = tag.getInt("IncIndex");
		obelisks = tag.getBoolean("Obelisks");
		earlyScale = tag.contains("EarlyScale") ? tag.getFloat("EarlyScale") : 1f;
		lastTime = -1;
		hudDirty = true;
	}
}
