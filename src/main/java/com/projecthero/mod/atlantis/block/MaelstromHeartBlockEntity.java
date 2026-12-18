package com.projecthero.mod.atlantis.block;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.atlantis.AtlantisClearing;
import com.projecthero.mod.atlantis.AtlantisEntityTypes;
import com.projecthero.mod.atlantis.entity.AtlanteanSoldier;
import com.projecthero.mod.atlantis.entity.CharybdisBoss;
import com.projecthero.mod.network.RaidSkyPayload;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 Charybdis rework: <b>the Ritual of the Maw</b>. Four Abyssal Chanters at four {@link TideAltarBlock Tide Altars} round the Maw
 * (the great basin south of the city) are calling Charybdis up from the abyss. The beats:
 * <ol>
 * <li><b>Dormant</b>: the chanters chant, the water is calm. Kill one (or break its altar) and that altar goes dark.</li>
 * <li><b>The Ritual</b>: a survival player comes within {@link #WAKE_RADIUS} of the pit. A purple boss bar "The Ritual" fills over
 * {@link #RITUAL_TICKS} (it can't be stopped). The sea turns into a slow whirlpool round the pit that pulls harder as it fills, the
 * water darkens toward violet, every lit altar throws out a <b>Tide Pulse</b> every {@link #PULSE_EVERY} ticks (telegraphed: bubbles,
 * then a shove and {@link #PULSE_DAMAGE}), the chanters fire tide bolts, and at a third and two thirds soldiers rise to defend them.</li>
 * <li><b>She rises</b>: the bar is full. The remaining chanters give themselves to the sea, the title reads "Charybdis Rises", and she
 * swims up out of the pit ({@link CharybdisBoss#beginRise}) with {@link #SILENCED_SHARE} less health for every silenced altar.</li>
 * <li><b>Risen / slain</b>: the heart watches its beast; her death ends the darkness. If nobody comes for {@link #LONELY_TICKS} while
 * the ritual runs, it fades back to dormant (silenced altars stay silenced).</li>
 * </ol>
 * All state is in this block entity (saved with the chunk), so a dungeon reset, which puts a fresh heart back, starts it over.
 * No static state.
 */
public class MaelstromHeartBlockEntity extends BlockEntity {
	public static final int RITUAL_TICKS = 1500;
	public static final double WAKE_RADIUS = 40.0;
	public static final double BASIN_RADIUS = 40.0;
	public static final double TINT_RADIUS = 56.0;
	public static final int PULSE_EVERY = 160;
	public static final int PULSE_WARN = 20;
	public static final double PULSE_RADIUS = 7.0;
	public static final float PULSE_DAMAGE = 4f;
	public static final int LONELY_TICKS = 200;
	public static final float SILENCED_SHARE = 0.10f;
	public static final int ALTARS = 4;
	/** The water's colour as the ritual fills: the deep sea toward the abyss's violet-black. */
	public static final int TINT_FROM = 0x1C3E5C, TINT_TO = 0x0B0519;

	public enum Phase {
		DORMANT, RITUAL, RISEN, SLAIN
	}

	private Phase phase = Phase.DORMANT;
	private int progress;
	private int lonely;
	private int missing;
	private int waves;
	private UUID beast;
	/** Offsets from this block: the palace anchor (clearing), the basin's floor centre, the four altars. */
	private BlockPos anchor = BlockPos.ZERO;
	private BlockPos floor = new BlockPos(0, 18, 0);
	private final List<BlockPos> altars = new ArrayList<>();
	private final boolean[] silenced = new boolean[ALTARS];
	private final int[] missingChanter = new int[ALTARS];

	private ServerBossEvent bar;
	private final Set<UUID> tinted = new HashSet<>();

	public MaelstromHeartBlockEntity(BlockPos pos, BlockState state) {
		super(AtlantisBlocks.MAELSTROM_HEART_BE, pos, state);
	}

	// ---------------------------------------------------------------- layout (the builder)

	/** The builder's layout, as offsets from this block. */
	public void setLayout(BlockPos anchorOffset, BlockPos floorOffset, List<BlockPos> altarOffsets) {
		anchor = anchorOffset.immutable();
		floor = floorOffset.immutable();
		altars.clear();
		altarOffsets.forEach(a -> altars.add(a.immutable()));
		setChanged();
	}

	public BlockPos anchor() {
		return worldPosition.offset(anchor);
	}

	public BlockPos floorCentre() {
		return worldPosition.offset(floor);
	}

	public List<BlockPos> altars() {
		List<BlockPos> out = new ArrayList<>();
		altars.forEach(a -> out.add(worldPosition.offset(a)));
		return out;
	}

	public Phase phase() {
		return phase;
	}

	public int progress() {
		return progress;
	}

	public float fraction() {
		return Mth.clamp(progress / (float) RITUAL_TICKS, 0f, 1f);
	}

	public UUID beast() {
		return beast;
	}

	public int silencedCount() {
		int n = 0;
		for (boolean s : silenced) {
			n += s ? 1 : 0;
		}
		return n;
	}

	public boolean silenced(int i) {
		return i >= 0 && i < ALTARS && silenced[i];
	}

	/** The share of her health Charybdis rises with: one {@link #SILENCED_SHARE} less for each dark altar. */
	public float riseShare() {
		return 1f - SILENCED_SHARE * silencedCount();
	}

	// ---------------------------------------------------------------- tick

	public static void serverTick(Level level, BlockPos pos, BlockState state, MaelstromHeartBlockEntity be) {
		if (level instanceof ServerLevel server) {
			be.tick(server);
		}
	}

	/** One tick. */
	public void tick(ServerLevel level) {
		tick(level, level.getGameTime());
	}

	private long testClock;

	/** Test seam: run the heart for {@code ticks} ticks on its own clock (a gametest calls this many times within one game tick). */
	public void stepForTest(ServerLevel level, int ticks) {
		for (int i = 0; i < ticks; i++) {
			tick(level, ++testClock);
		}
	}

	private void tick(ServerLevel level, long t) {
		if (t % 20 == 0 && phase != Phase.SLAIN && phase != Phase.RISEN) {
			checkAltars(level);
		}
		switch (phase) {
			case DORMANT -> {
				if (t % 10 == 0) {
					if (anyoneNear(level, WAKE_RADIUS)) {
						begin(level);
					} else if (t % 40 == 0) {
						ambient(level);
					}
				}
			}
			case RITUAL -> tickRitual(level, t);
			case RISEN -> {
				if (t % 20 == 0) {
					watchBeast(level);
				}
				if (t % 40 == 0) {
					tint(level, 1f);
				}
			}
			case SLAIN -> {
				if (!tinted.isEmpty() && t % 20 == 0) {
					clearTint(level);
				}
			}
		}
	}

	private void begin(ServerLevel level) {
		phase = Phase.RITUAL;
		progress = 0;
		lonely = 0;
		waves = 0;
		setChanged();
		level.playSound(null, floorCentre(), SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.HOSTILE, 3.0f, 0.4f);
		Component msg = Component.translatable("projecthero.atlantis.ritual.begin").withStyle(ChatFormatting.LIGHT_PURPLE);
		Component hint = Component.translatable("projecthero.atlantis.ritual.hint", ALTARS - silencedCount()).withStyle(ChatFormatting.GRAY);
		for (ServerPlayer p : AtlantisClearing.playersNear(level, floorCentre(), TINT_RADIUS)) {
			p.displayClientMessage(msg, false);
			p.displayClientMessage(hint, false);
		}
	}

	private void tickRitual(ServerLevel level, long t) {
		progress++;
		ServerBossEvent b = bar();
		b.setProgress(fraction());
		if (t % 10 == 0) {
			refreshBar(level, b);
			if (anyoneNear(level, TINT_RADIUS + 8)) {
				lonely = 0;
			} else {
				lonely += 10;
				if (lonely >= LONELY_TICKS) {
					fade(level);
					return;
				}
			}
		}
		if (t % 40 == 0) {
			tint(level, fraction());
		}
		whirl(level);
		// the tide pulses: a warning, then the shove
		int k = progress % PULSE_EVERY;
		if (k == PULSE_EVERY - PULSE_WARN) {
			for (int i = 0; i < altars.size() && i < ALTARS; i++) {
				if (!silenced[i]) {
					BlockPos a = worldPosition.offset(altars.get(i));
					level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, a.getX() + 0.5, a.getY() + 1.2, a.getZ() + 0.5, 40, 1.2, 0.6, 1.2, 0.3);
					level.playSound(null, a, SoundEvents.CONDUIT_AMBIENT_SHORT, SoundSource.HOSTILE, 2.0f, 0.5f);
				}
			}
		} else if (k == 0) {
			pulse(level);
		}
		// defenders rise at a third and two thirds
		int due = progress >= RITUAL_TICKS * 2 / 3 ? 2 : progress >= RITUAL_TICKS / 3 ? 1 : 0;
		if (due > waves) {
			waves = due;
			raiseDefenders(level, 2);
		}
		if (progress >= RITUAL_TICKS) {
			rise(level);
		}
	}

	/** The whirlpool round the pit (test seam too): pulls swimmers inward and round. Returns how many it moved. */
	public int whirl(ServerLevel level) {
		Vec3 c = Vec3.atCenterOf(floorCentre());
		double strength = 0.008 + 0.032 * fraction();
		int n = 0;
		for (ServerPlayer p : AtlantisClearing.playersNear(level, floorCentre(), BASIN_RADIUS + 12)) {
			if (!enemy(p) || !p.isInWater() || p.getY() < c.y - 2) {
				continue;
			}
			Vec3 off = new Vec3(c.x - p.getX(), 0, c.z - p.getZ());
			double d = off.length();
			if (d > BASIN_RADIUS || d < 1.0) {
				continue;
			}
			Vec3 in = off.scale(1 / d);
			Vec3 round = new Vec3(-in.z, 0, in.x);
			Vec3 push = in.scale(strength).add(round.scale(strength * 0.8)).add(0, -strength * 0.35, 0);
			p.push(push.x, push.y, push.z);
			p.hurtMarked = true;
			n++;
		}
		if (level.getGameTime() % 3 == 0) {
			double a0 = level.getGameTime() * 0.11;
			double r = 6 + 28 * fraction();
			for (int arm = 0; arm < 4; arm++) {
				for (int i = 0; i < 8; i++) {
					double rr = r * (i + 1) / 8.0, ang = a0 + arm * Math.PI / 2 + i * 0.45;
					level.sendParticles(ParticleTypes.BUBBLE, c.x + Math.cos(ang) * rr, c.y + 1 + i * 0.6, c.z + Math.sin(ang) * rr, 1, 0.1, 0.1, 0.1, 0);
				}
			}
			level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, c.x, c.y + 1, c.z, 6, 2.0, 0.5, 2.0, 0.2);
		}
		return n;
	}

	/** Every lit altar shoves the players near it back (test seam too). Returns how many it struck. */
	public int pulse(ServerLevel level) {
		int n = 0;
		for (int i = 0; i < altars.size() && i < ALTARS; i++) {
			if (silenced[i]) {
				continue;
			}
			BlockPos a = worldPosition.offset(altars.get(i));
			Vec3 at = Vec3.atCenterOf(a).add(0, 1, 0);
			level.sendParticles(ParticleTypes.SONIC_BOOM, at.x, at.y, at.z, 1, 0, 0, 0, 0);
			level.playSound(null, a, SoundEvents.CONDUIT_ATTACK_TARGET, SoundSource.HOSTILE, 2.0f, 0.6f);
			for (ServerPlayer p : AtlantisClearing.playersNear(level, a, PULSE_RADIUS + 1)) {
				if (!enemy(p) || p.position().distanceTo(at) > PULSE_RADIUS) {
					continue;
				}
				Vec3 away = p.position().subtract(at).multiply(1, 0, 1);
				away = away.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : away.normalize();
				p.hurt(level.damageSources().magic(), PULSE_DAMAGE);
				p.push(away.x * 1.2, 0.35, away.z * 1.2);
				p.hurtMarked = true;
				n++;
			}
		}
		return n;
	}

	private void raiseDefenders(ServerLevel level, int count) {
		Vec3 c = Vec3.atBottomCenterOf(floorCentre());
		for (int i = 0; i < count; i++) {
			double ang = level.random.nextDouble() * Math.PI * 2;
			BlockPos at = BlockPos.containing(c.x + Math.cos(ang) * 18, c.y + 1, c.z + Math.sin(ang) * 18);
			AtlanteanSoldier s = AtlantisEntityTypes.SOLDIER.create(level);
			if (s == null) {
				continue;
			}
			s.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.random.nextFloat() * 360f, 0f);
			s.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.MOB_SUMMONED, null);
			s.setPersistenceRequired();
			s.restrictTo(floorCentre(), 36);
			level.addFreshEntity(s);
			level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, s.getX(), s.getY() + 0.5, s.getZ(), 30, 0.4, 0.8, 0.4, 0.3);
		}
		Component msg = Component.translatable("projecthero.atlantis.ritual.defenders").withStyle(ChatFormatting.DARK_AQUA);
		for (ServerPlayer p : AtlantisClearing.playersNear(level, floorCentre(), TINT_RADIUS)) {
			p.displayClientMessage(msg, true);
		}
	}

	/** The ritual completes: she rises (test seam too). Returns her. */
	public CharybdisBoss rise(ServerLevel level) {
		progress = RITUAL_TICKS;
		phase = Phase.RISEN;
		missing = 0;
		setChanged();
		removeBar();
		// the chanters that are left give themselves to the sea
		for (int i = 0; i < altars.size() && i < ALTARS; i++) {
			BlockPos a = worldPosition.offset(altars.get(i));
			for (AtlanteanSoldier s : chantersAt(level, a)) {
				level.sendParticles(ParticleTypes.BUBBLE_POP, s.getX(), s.getY() + 1, s.getZ(), 40, 0.4, 0.8, 0.4, 0.05);
				level.sendParticles(ParticleTypes.SCULK_SOUL, s.getX(), s.getY() + 1, s.getZ(), 8, 0.3, 0.6, 0.3, 0.02);
				s.discard();
			}
			BlockState st = level.getBlockState(a);
			if (st.is(AtlantisBlocks.TIDE_ALTAR) && st.getValue(TideAltarBlock.LIT)) {
				level.setBlock(a, st.setValue(TideAltarBlock.LIT, false), 3);
			}
		}
		CharybdisBoss boss = AtlantisEntityTypes.CHARYBDIS.create(level);
		if (boss == null) {
			return null;
		}
		Vec3 start = Vec3.atBottomCenterOf(worldPosition.above(2));
		boss.moveTo(start.x, start.y, start.z, level.random.nextFloat() * 360f, -90f);
		boss.finalizeSpawn(level, level.getCurrentDifficultyAt(worldPosition), MobSpawnType.EVENT, null);
		boss.beginRise(worldPosition, anchor(), floorCentre(), riseShare());
		level.addFreshEntity(boss);
		beast = boss.getUUID();
		level.playSound(null, floorCentre(), SoundEvents.WARDEN_EMERGE, SoundSource.HOSTILE, 4.0f, 0.4f);
		Component title = Component.translatable("projecthero.atlantis.ritual.rises").withStyle(s -> s.withColor(0xB46CFF).withBold(true));
		Component sub = Component.translatable(silencedCount() > 0 ? "projecthero.atlantis.ritual.rises_weak" : "projecthero.atlantis.ritual.rises_full",
				silencedCount()).withStyle(ChatFormatting.GRAY);
		for (ServerPlayer p : AtlantisClearing.playersNear(level, floorCentre(), TINT_RADIUS + 16)) {
			p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 60, 20));
			p.connection.send(new ClientboundSetTitleTextPacket(title));
			p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
		}
		return boss;
	}

	private void watchBeast(ServerLevel level) {
		Entity e = beast == null ? null : level.getEntity(beast);
		if (e instanceof CharybdisBoss b && b.isAlive()) {
			missing = 0;
			return;
		}
		if (e instanceof CharybdisBoss b && b.isDeadOrDying()) {
			return; // she is sinking: her death reports in
		}
		// she can be in an unloaded chunk at the basin's edge: only count while someone is here to keep it all loaded
		if (anyoneNear(level, 32) && level.isPositionEntityTicking(floorCentre())) {
			missing += 20;
			if (missing >= 600) {
				phase = Phase.DORMANT; // she vanished without dying: the ritual can be run again
				progress = 0;
				beast = null;
				setChanged();
			}
		}
	}

	/** Her death: the darkness lifts (called by {@link CharybdisBoss}). */
	public void onSlain(ServerLevel level) {
		phase = Phase.SLAIN;
		beast = null;
		setChanged();
		removeBar();
		clearTint(level);
	}

	private void fade(ServerLevel level) {
		phase = Phase.DORMANT;
		progress = 0;
		lonely = 0;
		setChanged();
		removeBar();
		clearTint(level);
	}

	private void ambient(ServerLevel level) {
		for (int i = 0; i < altars.size() && i < ALTARS; i++) {
			if (!silenced[i]) {
				BlockPos a = worldPosition.offset(altars.get(i));
				level.sendParticles(ParticleTypes.NAUTILUS, a.getX() + 0.5, a.getY() + 1.6, a.getZ() + 0.5, 4, 0.4, 0.4, 0.4, 0.3);
			}
		}
	}

	// ---------------------------------------------------------------- altars

	/** Dark altars: the block broken or unlit, or its chanter gone for two checks running (test seam too). */
	public void checkAltars(ServerLevel level) {
		for (int i = 0; i < altars.size() && i < ALTARS; i++) {
			if (silenced[i]) {
				continue;
			}
			BlockPos a = worldPosition.offset(altars.get(i));
			if (!level.isLoaded(a)) {
				continue;
			}
			BlockState st = level.getBlockState(a);
			boolean dark = !st.is(AtlantisBlocks.TIDE_ALTAR) || !st.getValue(TideAltarBlock.LIT);
			if (!dark) {
				// a chanter's chunk may still be loading its entities: only miss one where its entities are surely in
				boolean loaded = level.isPositionEntityTicking(a) && level.areEntitiesLoaded(ChunkPos.asLong(a));
				if (loaded && chantersAt(level, a).isEmpty()) {
					dark = ++missingChanter[i] >= 2;
				} else {
					missingChanter[i] = 0;
				}
			}
			if (dark) {
				silence(level, i, a, st);
			}
		}
	}

	private void silence(ServerLevel level, int i, BlockPos a, BlockState st) {
		silenced[i] = true;
		setChanged();
		if (st.is(AtlantisBlocks.TIDE_ALTAR) && st.getValue(TideAltarBlock.LIT)) {
			level.setBlock(a, st.setValue(TideAltarBlock.LIT, false), 3);
		}
		level.sendParticles(ParticleTypes.SMOKE, a.getX() + 0.5, a.getY() + 1.2, a.getZ() + 0.5, 30, 0.5, 0.5, 0.5, 0.02);
		level.playSound(null, a, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 2.0f, 0.6f);
		Component msg = Component.translatable("projecthero.atlantis.ritual.silenced", silencedCount(), ALTARS).withStyle(ChatFormatting.AQUA);
		for (ServerPlayer p : AtlantisClearing.playersNear(level, floorCentre(), TINT_RADIUS + 16)) {
			p.displayClientMessage(msg, false);
		}
	}

	public static List<AtlanteanSoldier> chantersAt(ServerLevel level, BlockPos altar) {
		return level.getEntitiesOfClass(AtlanteanSoldier.class, new AABB(altar).inflate(5, 4, 5), s -> s.isAlive() && s.chanter());
	}

	// ---------------------------------------------------------------- players, bar, tint

	static boolean enemy(ServerPlayer p) {
		return p.isAlive() && !p.isCreative() && !p.isSpectator();
	}

	private boolean anyoneNear(ServerLevel level, double radius) {
		BlockPos f = floorCentre();
		for (ServerPlayer p : level.players()) {
			if (!enemy(p)) {
				continue;
			}
			double dx = p.getX() - (f.getX() + 0.5), dz = p.getZ() - (f.getZ() + 0.5);
			if (dx * dx + dz * dz <= radius * radius && p.getY() > worldPosition.getY() - 4 && p.getY() < f.getY() + 64) {
				return true;
			}
		}
		return false;
	}

	private ServerBossEvent bar() {
		if (bar == null) {
			bar = new ServerBossEvent(Component.translatable("projecthero.atlantis.ritual.bar").withStyle(ChatFormatting.LIGHT_PURPLE),
					BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);
			bar.setDarkenScreen(true);
		}
		return bar;
	}

	private void refreshBar(ServerLevel level, ServerBossEvent b) {
		Set<ServerPlayer> want = new HashSet<>(AtlantisClearing.playersNear(level, floorCentre(), TINT_RADIUS + 8));
		for (ServerPlayer p : List.copyOf(b.getPlayers())) {
			if (!want.contains(p)) {
				b.removePlayer(p);
			}
		}
		for (ServerPlayer p : want) {
			if (!p.isSpectator()) {
				b.addPlayer(p);
			}
		}
	}

	private void removeBar() {
		if (bar != null) {
			bar.removeAllPlayers();
		}
	}

	/** The water darkens toward violet as the ritual fills ({@code RaidSkyPayload}, the raid sky's fog tint). */
	private void tint(ServerLevel level, float k) {
		int colour = lerpColour(TINT_FROM, TINT_TO, k);
		BlockPos f = floorCentre();
		RaidSkyPayload on = new RaidSkyPayload(true, f.getX(), f.getY(), f.getZ(), (float) BASIN_RADIUS, colour);
		Set<UUID> near = new HashSet<>();
		for (ServerPlayer p : AtlantisClearing.playersNear(level, f, TINT_RADIUS + 64)) {
			double dx = p.getX() - f.getX(), dz = p.getZ() - f.getZ();
			if (dx * dx + dz * dz <= TINT_RADIUS * TINT_RADIUS) {
				near.add(p.getUUID());
				if (ServerPlayNetworking.canSend(p, RaidSkyPayload.TYPE)) {
					ServerPlayNetworking.send(p, on);
				}
			}
		}
		for (UUID id : List.copyOf(tinted)) {
			if (!near.contains(id)) {
				ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
				if (p != null && ServerPlayNetworking.canSend(p, RaidSkyPayload.TYPE)) {
					ServerPlayNetworking.send(p, RaidSkyPayload.CLEAR);
				}
				tinted.remove(id);
			}
		}
		tinted.addAll(near);
	}

	private void clearTint(ServerLevel level) {
		for (UUID id : tinted) {
			ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
			if (p != null && ServerPlayNetworking.canSend(p, RaidSkyPayload.TYPE)) {
				ServerPlayNetworking.send(p, RaidSkyPayload.CLEAR);
			}
		}
		tinted.clear();
	}

	static int lerpColour(int a, int b, float k) {
		int r = (int) Mth.lerp(k, (a >> 16) & 255, (b >> 16) & 255);
		int g = (int) Mth.lerp(k, (a >> 8) & 255, (b >> 8) & 255);
		int bl = (int) Mth.lerp(k, a & 255, b & 255);
		return (r << 16) | (g << 8) | bl;
	}

	@Override
	public void setRemoved() {
		removeBar();
		if (level instanceof ServerLevel server) {
			clearTint(server);
		}
		super.setRemoved();
	}

	// ---------------------------------------------------------------- save

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		tag.putString("Phase", phase.name());
		tag.putInt("Progress", progress);
		tag.putInt("Waves", waves);
		if (beast != null) {
			tag.putUUID("Beast", beast);
		}
		tag.put("Anchor", NbtUtils.writeBlockPos(anchor));
		tag.put("Floor", NbtUtils.writeBlockPos(floor));
		ListTag list = new ListTag();
		for (int i = 0; i < altars.size(); i++) {
			CompoundTag a = new CompoundTag();
			a.put("At", NbtUtils.writeBlockPos(altars.get(i)));
			a.putBoolean("Silenced", i < ALTARS && silenced[i]);
			list.add(a);
		}
		tag.put("Altars", list);
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		try {
			phase = Phase.valueOf(tag.getString("Phase"));
		} catch (IllegalArgumentException e) {
			phase = Phase.DORMANT;
		}
		progress = tag.getInt("Progress");
		waves = tag.getInt("Waves");
		beast = tag.hasUUID("Beast") ? tag.getUUID("Beast") : null;
		NbtUtils.readBlockPos(tag, "Anchor").ifPresent(p -> anchor = p);
		NbtUtils.readBlockPos(tag, "Floor").ifPresent(p -> floor = p);
		altars.clear();
		ListTag list = tag.getList("Altars", Tag.TAG_COMPOUND);
		for (int i = 0; i < list.size(); i++) {
			CompoundTag a = list.getCompound(i);
			NbtUtils.readBlockPos(a, "At").ifPresent(altars::add);
			if (i < ALTARS) {
				silenced[i] = a.getBoolean("Silenced");
			}
		}
	}
}
