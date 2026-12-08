package com.projecthero.mod.space.mars.trials;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.quirk.fx.QuirkCamera;
import com.projecthero.mod.space.SpaceBlocks;
import com.projecthero.mod.space.mars.api.TrialArena;
import com.projecthero.mod.space.mars.api.TrialHazards;
import com.projecthero.mod.space.mars.api.TrialMatch;
import com.projecthero.mod.space.mars.trials.place.ArenaShape;
import com.projecthero.mod.space.mars.trials.place.TrialsPlan;
import com.projecthero.mod.squad.SquadKnockdown;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** v0.18.2 Trials of Ares: one running match: the arena the match code sees ({@link TrialArena}) and the floor's tricks ({@link TrialHazards}). */
public final class ArenaRun implements TrialArena, TrialHazards {
	/** The team stands there and the crowd screams before anything comes out. */
	public static final int INTRO = 80;
	private static final ResourceLocation SCALE = ProjectHeroMod.id("trials_scale");
	private static final int COLLAPSE_TICKS = 60;
	private static final double COLLAPSE_R = 57;
	/** Minecraft's own raiders, pitched down, are the crowd. */
	private static final SoundEvent[] VOICES = {SoundEvents.PILLAGER_CELEBRATE, SoundEvents.VINDICATOR_CELEBRATE, SoundEvents.EVOKER_CELEBRATE,
			SoundEvents.RAVAGER_CELEBRATE};

	private final ServerLevel level;
	private final TrialTeam team;
	private final TrialMatch match;
	private final int slot, size;
	private final RandomSource random = RandomSource.create();

	private int time = -INTRO;
	private Boolean over;
	private boolean finished;

	private final List<Entity> enemies = new ArrayList<>();
	private final List<Entity> others = new ArrayList<>();
	private final Map<Entity, Float> sent = new IdentityHashMap<>();
	private float sentTotal;

	private float dealt;
	private int tricks;
	private boolean somebodyDown;
	private float excited = 0.5f;
	private int hush;
	private final Map<UUID, Integer> inStands = new HashMap<>();

	private float storm, lava, lavaDamage;
	private int collapse = -1;
	private final Gate[] gates = new Gate[TrialsPlan.GATES];
	private final List<Spikes> spikes = new ArrayList<>();
	private final Map<Integer, Pillar> pillars = new HashMap<>();
	private int nextPillar = 1;

	ArenaRun(ServerLevel level, TrialTeam team, TrialMatch match, int size) {
		this.level = level;
		this.team = team;
		this.match = match;
		this.slot = team.slot;
		this.size = Math.max(1, size);
		announce(Component.translatable("projecthero.trials.match", team.match, match.title()).withStyle(ChatFormatting.GOLD), match.hint());
		roar();
	}

	// ---------------------------------------------------------------- the clock

	void tick() {
		if (over != null) {
			return;
		}
		hush = Math.max(0, hush - 1);
		excited = Math.max(0.3f, excited - 0.004f);
		if (hush == 0 && random.nextFloat() < 0.02f + excited * 0.1f) {
			shout(1, 0.45f + excited * 0.5f);
		}
		List<ServerPlayer> fighters = fighters();
		if (fighters.isEmpty()) {
			over = false;
			return;
		}
		for (ServerPlayer p : fighters) {
			somebodyDown |= SquadKnockdown.isKnocked(p);
			if (time % 10 == 0) {
				stands(p);
			}
		}
		if (time == -40 || time == -20) {
			fighters.forEach(p -> p.playNotifySound(SoundEvents.NOTE_BLOCK_BASEDRUM.value(), SoundSource.AMBIENT, 1.4f, 0.5f));
		}
		if (time == 0) {
			fighters.forEach(p -> p.playNotifySound(SoundEvents.RAID_HORN.value(), SoundSource.AMBIENT, 12f, 1f));
			match.start(this);
		} else if (time > 0) {
			match.tick(this, time);
		}
		tickGates();
		for (Spikes s : List.copyOf(spikes)) {
			if (s.tick()) {
				spikes.remove(s);
			}
		}
		for (Map.Entry<Integer, Pillar> e : List.copyOf(pillars.entrySet())) {
			if (e.getValue().tick()) {
				pillars.remove(e.getKey());
			}
		}
		if (lava > 0 && time % 10 == 0) {
			tickLava(fighters);
		}
		if (collapse >= 0) {
			tickCollapse(fighters);
		}
		if (time % 20 == 0) {
			strays();
		}
		if (time > 20 && match.finished(this)) {
			over = true;
		}
		time++;
	}

	/** Enemies the fight threw out of the arena come back. */
	private void strays() {
		others.removeIf(Entity::isRemoved);
		for (Entity e : enemies()) {
			if (!TrialsPlan.inArena(TrialsPlan.local(e.position()), collapsed())) {
				Vec3 c = Vec3.atBottomCenterOf(centre());
				e.teleportTo(c.x, c.y + 0.5, c.z);
				e.setDeltaMovement(Vec3.ZERO);
			}
		}
	}

	/** Nobody sits the fight out in the stands: the crowd throws them back. */
	private void stands(ServerPlayer p) {
		Vec3 l = TrialsPlan.local(p.position());
		double r = Math.hypot(l.x, l.z);
		if (r <= 81 || l.y <= TrialsPlan.WALL_TOP - 1 || !p.onGround()) {
			inStands.remove(p.getUUID());
			return;
		}
		if (inStands.merge(p.getUUID(), 1, Integer::sum) >= 5) {
			inStands.remove(p.getUUID());
			double power = Mth.clamp((r - 70) / 22, 0.9, 3.4);
			p.setDeltaMovement(-l.x / r * power, 0.7, -l.z / r * power);
			p.hurtMarked = true;
			p.fallDistance = -200;
			p.displayClientMessage(Component.translatable("projecthero.trials.thrown_back").withStyle(ChatFormatting.RED), true);
			level.playSound(null, p.blockPosition(), SoundEvents.PILLAGER_CELEBRATE, SoundSource.HOSTILE, 1.5f, 0.7f);
		}
	}

	/** {@code /marstrials win|lose}. */
	void decide(boolean won) {
		over = won;
	}

	Boolean over() {
		return over;
	}

	/** The match's own clean-up, then everything it made. */
	void finish(boolean won) {
		if (finished) {
			return;
		}
		finished = true;
		try {
			match.cleanup(this, won);
		} catch (RuntimeException e) {
			ProjectHeroMod.LOGGER.error("[trials] match {} cleanup", team.match, e);
		}
		List<Entity> all = new ArrayList<>(enemies);
		all.addAll(others);
		enemies.clear();
		others.clear();
		for (Entity e : all) {
			if (!e.isRemoved()) {
				level.sendParticles(ParticleTypes.POOF, e.getX(), e.getY() + e.getBbHeight() / 2, e.getZ(), 12, e.getBbWidth() / 2, e.getBbHeight() / 3, e.getBbWidth() / 2, 0.02);
				e.discard();
			}
		}
		storm = 0;
		lava = 0;
		Trials.syncAll(level.getServer(), team);
	}

	void close() {
		finish(false);
	}

	// ---------------------------------------------------------------- the arena

	@Override
	public ServerLevel level() {
		return level;
	}

	@Override
	public RandomSource random() {
		return random;
	}

	private int floorY() {
		return collapsed() ? TrialsPlan.PIT_FLOOR : TrialsPlan.FLOOR;
	}

	@Override
	public BlockPos centre() {
		return TrialsPlan.blockPos(slot, 0, floorY(), 0);
	}

	@Override
	public int floorRadius() {
		return collapsed() ? TrialsPlan.PIT_R - 3 : TrialsPlan.FLOOR_R;
	}

	/** Up to the tip of the great crystal. */
	@Override
	public int airHeight() {
		return 148 - floorY();
	}

	@Override
	public List<ServerPlayer> fighters() {
		List<ServerPlayer> out = new ArrayList<>();
		for (ServerPlayer p : team.online(level.getServer())) {
			TrialTeam.Member m = team.members.get(p.getUUID());
			if (m.inMatch && !m.fallen && p.isAlive() && p.level() == level && !p.isSpectator()) {
				out.add(p);
			}
		}
		return out;
	}

	@Override
	public List<ServerPlayer> standing() {
		return fighters().stream().filter(p -> !SquadKnockdown.isKnocked(p)).toList();
	}

	@Override
	public int teamSize() {
		return size;
	}

	@Override
	public int losses() {
		return team.losses;
	}

	@Override
	public boolean champion() {
		return team.champion;
	}

	private double mercy() {
		return Math.max(0.5, 1 - 0.1 * team.losses);
	}

	@Override
	public double ease() {
		return mercy() * (team.champion ? 1.6 : 1);
	}

	@Override
	public double bossHealth() {
		return ease() * (1 + 0.75 * (size - 1));
	}

	@Override
	public double damage() {
		return mercy() * (team.champion ? 1.4 : 1);
	}

	@Override
	public int count(int base) {
		return (int) Math.round(base * Math.min(4, 1 + 0.5 * (size - 1)));
	}

	@Override
	public <T extends Entity> T spawn(T entity, Vec3 pos, float yaw) {
		return spawn(entity, pos, yaw, ease());
	}

	@Override
	public <T extends Entity> T spawnBoss(T entity, Vec3 pos, float yaw) {
		return spawn(entity, pos, yaw, bossHealth());
	}

	private <T extends Entity> T spawn(T entity, Vec3 pos, float yaw, double health) {
		entity.moveTo(pos.x, pos.y, pos.z, yaw, 0);
		entity.setYHeadRot(yaw);
		if (entity instanceof LivingEntity l) {
			l.yBodyRot = yaw;
			scale(l.getAttribute(Attributes.MAX_HEALTH), health);
			scale(l.getAttribute(Attributes.ATTACK_DAMAGE), damage());
			l.setHealth(l.getMaxHealth());
		}
		track(entity, true);
		level.addFreshEntity(entity);
		return entity;
	}

	private static void scale(AttributeInstance a, double by) {
		if (a != null) {
			a.addOrReplacePermanentModifier(new AttributeModifier(SCALE, by - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
	}

	@Override
	public void track(Entity e, boolean enemy) {
		if (enemies.contains(e)) {
			return;
		}
		e.addTag(TrialsGuard.OURS);
		TrialsGuard.adopt(e);
		if (e instanceof Mob m) {
			m.setPersistenceRequired();
		}
		(enemy ? enemies : others).add(e);
		if (enemy && e instanceof LivingEntity l) {
			sent.put(e, l.getMaxHealth());
			sentTotal += l.getMaxHealth();
		}
	}

	@Override
	public List<Entity> enemies() {
		enemies.removeIf(e -> e.isRemoved() || !e.isAlive());
		return List.copyOf(enemies);
	}

	@Override
	public float enemyHealth() {
		if (sentTotal <= 0) {
			return 1;
		}
		float left = 0;
		for (Entity e : enemies()) {
			if (e instanceof LivingEntity l) {
				left += Math.min(l.getHealth(), sent.getOrDefault(e, l.getMaxHealth()));
			}
		}
		return Mth.clamp(left / sentTotal, 0, 1);
	}

	@Override
	public int time() {
		return time;
	}

	float bar() {
		return over != null || time < 0 ? -1 : match.progress(this);
	}

	// ---------------------------------------------------------------- gates

	private final class Gate {
		/** The bars by height: x, z, x, z, ... */
		final List<IntArrayList> rows = new ArrayList<>();
		int open, until;

		Gate(int i) {
			int h = TrialsPlan.gateHeight(i), reach = TrialsPlan.gateHalfWidth(i) + 4;
			Vec3 mid = TrialsPlan.polar(82.5, TrialsPlan.gateAngle(i), 0);
			for (int up = 0; up <= h; up++) {
				rows.add(new IntArrayList());
			}
			for (int x = Mth.floor(mid.x) - reach; x <= mid.x + reach; x++) {
				for (int z = Mth.floor(mid.z) - reach; z <= mid.z + reach; z++) {
					ArenaShape.Col c = ArenaShape.col(x, z);
					for (int up = 0; up <= h; up++) {
						if (ArenaShape.gateBar(c, TrialsPlan.FLOOR + up)) {
							rows.get(up).add(x);
							rows.get(up).add(z);
						}
					}
				}
			}
		}

		void row(int up, boolean clear) {
			IntArrayList l = rows.get(up);
			for (int k = 0; k < l.size(); k += 2) {
				if (clear) {
					TrialsWorld.clear(level, slot, l.getInt(k), TrialsPlan.FLOOR + up, l.getInt(k + 1));
				} else {
					TrialsWorld.restore(level, slot, l.getInt(k), TrialsPlan.FLOOR + up, l.getInt(k + 1));
				}
			}
		}
	}

	@Override
	public int gates() {
		return TrialsPlan.GATES;
	}

	@Override
	public Vec3 gate(int i) {
		Vec3 p = TrialsPlan.polar(75, TrialsPlan.gateAngle(Math.floorMod(i, 8)), TrialsPlan.FLOOR);
		return TrialsPlan.world(slot, p.x + 0.5, p.y, p.z + 0.5);
	}

	@Override
	public float gateYaw(int i) {
		return TrialsPlan.inwardYaw(TrialsPlan.gateAngle(Math.floorMod(i, 8)));
	}

	@Override
	public void openGate(int i, int ticks) {
		int g = Math.floorMod(i, 8);
		if (gates[g] == null) {
			gates[g] = new Gate(g);
		}
		gates[g].until = Math.max(gates[g].until, time + ticks);
		Vec3 p = gate(g);
		level.playSound(null, p.x, p.y + 3, p.z, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 5f, 0.5f);
		level.playSound(null, p.x, p.y + 3, p.z, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 5f, 0.5f);
	}

	private void tickGates() {
		for (int i = 0; i < gates.length; i++) {
			Gate g = gates[i];
			if (g == null) {
				continue;
			}
			for (int s = i == 4 ? 2 : 1; s > 0; s--) {
				if (time < g.until && g.open < g.rows.size()) {
					g.row(g.open++, true);
				} else if (time >= g.until && g.open > 0) {
					if (g.open == g.rows.size()) {
						clearGate(i);
						Vec3 p = gate(i);
						level.playSound(null, p.x, p.y + 3, p.z, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 3f, 0.5f);
					}
					g.row(--g.open, false);
				}
			}
		}
	}

	/** Whoever still stands in the tunnel as the bars come down is put out of it. */
	private void clearGate(int i) {
		double a = TrialsPlan.gateAngle(i);
		Vec3 out = gate(i);
		List<Entity> all = new ArrayList<>(enemies());
		all.addAll(fighters());
		for (Entity e : all) {
			Vec3 l = TrialsPlan.local(e.position());
			double v = -l.x * Math.sin(a) + l.z * Math.cos(a), u = l.x * Math.cos(a) + l.z * Math.sin(a);
			if (v > 80.5 && Math.abs(u) < TrialsPlan.gateHalfWidth(i) + 2 && l.y < TrialsPlan.FLOOR + TrialsPlan.gateHeight(i) + 1) {
				shift(e, out);
			}
		}
	}

	private static void shift(Entity e, Vec3 to) {
		if (e instanceof ServerPlayer p) {
			p.connection.teleport(to.x, to.y, to.z, p.getYRot(), p.getXRot(), RelativeMovement.ROTATION);
		} else {
			e.teleportTo(to.x, to.y, to.z);
		}
	}

	// ---------------------------------------------------------------- the show

	@Override
	public TrialHazards hazards() {
		return this;
	}

	@Override
	public void cheer(int points) {
		tricks += Math.max(0, points);
		excited = Math.min(1, excited + 0.1f + points * 0.06f);
		if (points >= 3 && hush == 0) {
			shout(4, 1f);
		}
	}

	/** One of the enemies was hurt by somebody of the team. */
	void hit(Entity enemy, float amount, boolean killed) {
		if (!enemies.contains(enemy) && !sent.containsKey(enemy)) {
			return;
		}
		dealt += amount;
		excited = Math.min(1, excited + Math.min(0.12f, amount / Math.max(200, sentTotal) * 2) + (killed ? 0.25f : 0));
		if (killed && hush == 0) {
			shout(4, 1f);
		}
	}

	/** What the crowd gives for the match so far: up to 45. */
	int bonus() {
		float share = sentTotal <= 0 ? 0 : Math.min(1, dealt / sentTotal);
		return Math.round(share * 20) + Math.min(15, tricks) + (over != null && over && !somebodyDown ? 10 : 0);
	}

	@Override
	public void hush(int ticks) {
		hush = Math.max(hush, ticks);
	}

	float excitement() {
		return hush > 0 ? -1 : excited;
	}

	@Override
	public void roar() {
		excited = 1;
		if (over != null) {
			hush = 0; // even after Kharak's silence the stands go wild at the end
		}
		if (hush == 0) {
			shout(14, 1.4f);
		}
	}

	/** Voices from all round the stands. */
	private void shout(int voices, float volume) {
		for (int i = 0; i < voices; i++) {
			Vec3 p = TrialsPlan.polar(88 + random.nextInt(50), random.nextDouble() * Math.PI * 2, 85 + random.nextInt(30));
			level.playSound(null, TrialsPlan.originX(slot) + p.x, p.y, p.z, VOICES[random.nextInt(VOICES.length)], SoundSource.AMBIENT, 9f * volume,
					0.55f + random.nextFloat() * 0.35f);
		}
	}

	@Override
	public void announce(Component title, Component subtitle) {
		for (ServerPlayer p : team.online(level.getServer())) {
			p.connection.send(new ClientboundSetTitlesAnimationPacket(8, 55, 18));
			p.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
			p.connection.send(new ClientboundSetTitleTextPacket(title));
		}
	}

	private static DustParticleOptions dust(float r, float g, float b, float size) {
		return new DustParticleOptions(new org.joml.Vector3f(r, g, b), size);
	}

	/** Every few ticks after a win: fireworks over the stands, red and gold raining down. */
	void celebrate() {
		Vec3 p = TrialsPlan.polar(30 + random.nextInt(60), random.nextDouble() * Math.PI * 2, 100 + random.nextInt(30));
		ItemStack rocket = new ItemStack(Items.FIREWORK_ROCKET);
		rocket.set(DataComponents.FIREWORKS, new Fireworks(0, List.of(new FireworkExplosion(FireworkExplosion.Shape.LARGE_BALL, IntList.of(0xD8341C, 0xFFB43A),
				IntList.of(0x7A1208), true, false))));
		level.addFreshEntity(new FireworkRocketEntity(level, TrialsPlan.originX(slot) + p.x, p.y, p.z, rocket));
		for (ServerPlayer o : fighters()) {
			level.sendParticles(dust(0.85f, 0.15f, 0.1f, 1.6f), o.getX(), o.getY() + 8, o.getZ(), 40, 7, 3, 7, 0);
			level.sendParticles(dust(1f, 0.75f, 0.25f, 1.3f), o.getX(), o.getY() + 8, o.getZ(), 25, 7, 3, 7, 0);
		}
		if (random.nextBoolean()) {
			shout(2, 1.2f);
		}
	}

	/** The lid over the lift's shaft. */
	static void hatch(ServerLevel level, int slot, boolean closed) {
		int r = Mth.ceil(TrialsPlan.LIFT_R);
		for (int x = -r; x <= r; x++) {
			for (int z = -r; z <= r; z++) {
				double d = x * x + z * z;
				if (d > TrialsPlan.LIFT_R * TrialsPlan.LIFT_R) {
					continue;
				}
				if (closed) {
					BlockState s = (d > 17 ? Blocks.POLISHED_BLACKSTONE : d < 2 ? Blocks.GOLD_BLOCK : Blocks.CUT_RED_SANDSTONE).defaultBlockState();
					TrialsWorld.set(level, slot, x, TrialsPlan.FLOOR - 1, TrialsPlan.LIFT_Z + z, s, true);
				} else {
					TrialsWorld.restore(level, slot, x, TrialsPlan.FLOOR - 1, TrialsPlan.LIFT_Z + z);
				}
			}
		}
	}

	/** Slot-local spot for fighter {@code i}. */
	Vec3 entry(int i) {
		if (collapsed()) {
			return new Vec3(0.5 + (i % 4 - 1.5) * 2, TrialsPlan.PIT_FLOOR, 30.5 + i / 4 * 2);
		}
		return new Vec3(0.5 + (i % 4 - 1.5) * 2, TrialsPlan.FLOOR, TrialsPlan.LIFT_Z - 1.5 + i / 4 % 3 * 1.5);
	}

	// ---------------------------------------------------------------- hazards

	/** Seen from far away. */
	private void particles(ParticleOptions type, double x, double y, double z, int n, double spread, double speed) {
		for (ServerPlayer p : team.online(level.getServer())) {
			level.sendParticles(p, type, true, x, y, z, n, spread, 0.1, spread, speed);
		}
	}

	private final class Spikes {
		final Vec3 at;
		final float radius, damage;
		final int warn, up;
		final List<BlockPos> placed = new ArrayList<>();
		int age;

		Spikes(Vec3 at, float radius, int warn, int up, float damage) {
			this.at = at;
			this.radius = radius;
			this.warn = Math.max(1, warn);
			this.up = Math.max(1, up);
			this.damage = damage;
		}

		/** True when it is over. */
		boolean tick() {
			if (age == 0) {
				level.playSound(null, at.x, at.y, at.z, SoundEvents.DEEPSLATE_BREAK, SoundSource.HOSTILE, 2.5f, 0.5f);
			}
			if (age < warn && age % 3 == 0) {
				int n = 8 + (int) (radius * 3);
				for (int i = 0; i < n; i++) {
					double a = random.nextDouble() * Math.PI * 2, r = i % 3 == 0 ? radius : Math.sqrt(random.nextDouble()) * radius;
					ParticleOptions type = i % 2 == 0 ? dust(1f, 0.15f, 0.05f, 1.6f) : new BlockParticleOption(ParticleTypes.BLOCK, SpaceBlocks.MARTIAN_ROCK.defaultBlockState());
					particles(type, at.x + Math.cos(a) * r, floorY() + 0.15, at.z + Math.sin(a) * r, 1, 0.05, 0.02);
				}
			}
			if (age == warn) {
				burst();
			}
			if (age == warn + up) {
				remove();
				return true;
			}
			age++;
			return false;
		}

		void burst() {
			level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 3f, 0.5f);
			level.playSound(null, at.x, at.y, at.z, SoundEvents.TRIDENT_HIT_GROUND, SoundSource.HOSTILE, 3f, 0.5f);
			AABB box = new AABB(at.x - radius, floorY() - 0.5, at.z - radius, at.x + radius, floorY() + 2.5, at.z + radius);
			List<LivingEntity> near = level.getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive() && !e.isSpectator());
			for (LivingEntity e : near) {
				if (Math.hypot(e.getX() - at.x, e.getZ() - at.z) > radius + e.getBbWidth() / 2) {
					continue;
				}
				boolean enemy = enemies.contains(e);
				if (e.hurt(level.damageSources().cactus(), (float) (enemy ? damage / 4 : damage * damage())) && !enemy) {
					e.setDeltaMovement(e.getDeltaMovement().add(0, 0.75, 0));
					e.hurtMarked = true;
				}
			}
			int cx = Mth.floor(at.x), cz = Mth.floor(at.z), r = Mth.ceil(radius), ox = TrialsPlan.originX(slot);
			for (int x = cx - r; x <= cx + r && placed.size() < 220; x++) {
				for (int z = cz - r; z <= cz + r; z++) {
					double d = Math.hypot(x + 0.5 - at.x, z + 0.5 - at.z);
					if (d > radius || random.nextFloat() > 0.3f || Math.hypot(x - ox, z) > floorRadius() - 1) {
						continue;
					}
					int h = 1 + (int) ((1 - d / radius) * 2.4 + random.nextFloat() * 1.4);
					AABB col = new AABB(x, floorY(), z, x + 1, floorY() + h + 1, z + 1).inflate(0.1);
					if (near.stream().anyMatch(e -> e.getBoundingBox().intersects(col))) {
						continue; // never inside somebody
					}
					for (int y = 0; y <= h; y++) {
						BlockPos p = new BlockPos(x, floorY() + y, z);
						if (!level.getBlockState(p).isAir()) {
							break;
						}
						TrialsWorld.set(level, slot, x - ox, p.getY(), z, y < h ? Blocks.RED_STAINED_GLASS.defaultBlockState()
								: SpaceBlocks.ARES_CRYSTAL_CLUSTER.defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.UP), true);
						placed.add(p);
					}
				}
			}
		}

		void remove() {
			int ox = TrialsPlan.originX(slot);
			for (BlockPos p : placed) {
				TrialsWorld.clear(level, slot, p.getX() - ox, p.getY(), p.getZ());
				if (random.nextInt(4) == 0) {
					particles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.RED_STAINED_GLASS.defaultBlockState()), p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 4, 0.3, 0.05);
				}
			}
			if (!placed.isEmpty()) {
				level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.HOSTILE, 2f, 0.6f);
			}
			placed.clear();
		}
	}

	@Override
	public void spikes(Vec3 at, float radius, int warnTicks, int upTicks, float damage) {
		spikes.add(new Spikes(at, radius, warnTicks, upTicks, damage));
	}

	private final class Pillar {
		/** Slot-local middle. */
		final int x, z;
		final int radius, height, base;
		double rows, speed;
		int shown;
		boolean sinking;

		Pillar(int x, int z, int radius, int height, int ticks) {
			this.x = x;
			this.z = z;
			this.radius = radius;
			this.height = height;
			this.base = floorY();
			this.speed = height / (double) Math.max(1, ticks);
		}

		boolean in(int dx, int dz) {
			return dx * dx + dz * dz <= (radius + 0.4) * (radius + 0.4);
		}

		/** True when it has sunk away. */
		boolean tick() {
			rows = Mth.clamp(rows + (sinking ? -speed : speed), 0, height);
			int want = sinking ? Mth.ceil(rows) : Mth.floor(rows + 1e-6);
			while (shown < want) {
				row(shown++, true);
			}
			while (shown > want) {
				row(--shown, false);
			}
			if ((sinking || shown != height) && time % 5 == 0) {
				Vec3 c = top();
				level.playSound(null, c.x, base, c.z, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 2f, 0.5f);
				particles(new BlockParticleOption(ParticleTypes.BLOCK, SpaceBlocks.MARTIAN_ROCK.defaultBlockState()), c.x, base + 0.2, c.z, 24, radius * 0.8, 0.1);
			}
			return sinking && shown == 0;
		}

		Vec3 top() {
			return TrialsPlan.world(slot, x + 0.5, base + shown, z + 0.5);
		}

		void row(int up, boolean place) {
			int y = base + up;
			if (place) {
				// whoever stands there rides up with it
				Vec3 c = TrialsPlan.world(slot, x + 0.5, y, z + 0.5);
				AABB box = new AABB(c.x - radius - 1, y - 0.1, c.z - radius - 1, c.x + radius + 1, y + 0.95, c.z + radius + 1);
				for (Entity e : level.getEntities((Entity) null, box, e -> !e.isSpectator() && !(e instanceof Projectile))) {
					if (Math.hypot(e.getX() - c.x, e.getZ() - c.z) < radius + 0.5 + e.getBbWidth() / 2) {
						shift(e, new Vec3(e.getX(), y + 1.02, e.getZ()));
						e.fallDistance = 0;
					}
				}
			}
			for (int dx = -radius; dx <= radius; dx++) {
				for (int dz = -radius; dz <= radius; dz++) {
					if (!in(dx, dz)) {
						continue;
					}
					if (place) {
						boolean edge = !in(dx + 1, dz) || !in(dx - 1, dz) || !in(dx, dz + 1) || !in(dx, dz - 1);
						BlockState s = (up == height - 1 ? edge ? Blocks.GILDED_BLACKSTONE : Blocks.CUT_RED_SANDSTONE : up % 5 == 4 ? Blocks.POLISHED_BLACKSTONE
								: Math.floorMod(up + dx * 3 + dz, 4) == 0 ? SpaceBlocks.POLISHED_MARTIAN_ROCK : SpaceBlocks.MARTIAN_ROCK_BRICKS).defaultBlockState();
						TrialsWorld.set(level, slot, x + dx, y, z + dz, s, true);
					} else {
						TrialsWorld.clear(level, slot, x + dx, y, z + dz);
					}
				}
			}
		}
	}

	@Override
	public int raisePillar(BlockPos base, int radius, int height, int ticks) {
		int x = base.getX() - TrialsPlan.originX(slot), z = base.getZ();
		if (Math.hypot(x, z) + radius > floorRadius() - 2) {
			return -1;
		}
		for (Pillar p : pillars.values()) {
			if (Math.hypot(p.x - x, p.z - z) < p.radius + radius + 1) {
				return -1;
			}
		}
		pillars.put(nextPillar, new Pillar(x, z, radius, height, ticks));
		return nextPillar++;
	}

	@Override
	public void sinkPillar(int id, int ticks) {
		Pillar p = pillars.get(id);
		if (p != null && !p.sinking) {
			p.sinking = true;
			p.rows = p.shown;
			p.speed = p.height / (double) Math.max(1, ticks);
		}
	}

	@Override
	public void breakPillar(int id) {
		Pillar p = pillars.remove(id);
		if (p == null) {
			return;
		}
		Vec3 c = p.top();
		while (p.shown > 0) {
			p.row(--p.shown, false);
			particles(new BlockParticleOption(ParticleTypes.BLOCK, SpaceBlocks.MARTIAN_ROCK_BRICKS.defaultBlockState()), c.x, p.base + p.shown + 0.5, c.z, 30, p.radius * 0.7, 0.25);
		}
		particles(ParticleTypes.EXPLOSION, c.x, p.base + 2, c.z, 6, p.radius, 0);
		particles(ParticleTypes.CAMPFIRE_COSY_SMOKE, c.x, p.base + 1, c.z, 20, p.radius, 0.03);
		level.playSound(null, c.x, p.base + 2, c.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 3f, 0.6f);
		level.playSound(null, c.x, p.base + 2, c.z, SoundEvents.DEEPSLATE_BREAK, SoundSource.BLOCKS, 3f, 0.5f);
	}

	@Override
	public int pillarAt(Vec3 pos, double margin) {
		double lx = pos.x - TrialsPlan.originX(slot) - 0.5, lz = pos.z - 0.5;
		for (Map.Entry<Integer, Pillar> e : pillars.entrySet()) {
			Pillar p = e.getValue();
			if (Math.hypot(lx - p.x, lz - p.z) <= p.radius + 0.5 + margin && pos.y >= p.base - 1 && pos.y <= p.base + p.shown + margin) {
				return e.getKey();
			}
		}
		return -1;
	}

	@Override
	public List<Integer> pillars() {
		return pillars.entrySet().stream().filter(e -> !e.getValue().sinking).map(Map.Entry::getKey).toList();
	}

	@Override
	public Vec3 pillarTop(int id) {
		Pillar p = pillars.get(id);
		return p == null ? null : p.top();
	}

	@Override
	public void lava(float height, float damage) {
		lava = Math.max(0, height);
		lavaDamage = damage;
	}

	private void tickLava(List<ServerPlayer> fighters) {
		double top = floorY() + lava;
		for (ServerPlayer p : fighters) {
			if (p.getY() >= top - 0.15) {
				continue;
			}
			// fireproof people still feel half of it: the match is about getting off the floor
			boolean cool = p.fireImmune() || p.hasEffect(MobEffects.FIRE_RESISTANCE);
			p.hurt(cool ? level.damageSources().generic() : level.damageSources().lava(), (float) (lavaDamage * damage() * (cool ? 0.5 : 1)));
			if (!cool) {
				p.igniteForSeconds(3);
			}
			p.playNotifySound(SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.5f, 1f);
		}
	}

	float lavaHeight() {
		return lava;
	}

	@Override
	public void storm(float strength) {
		storm = Mth.clamp(strength, 0, 1);
	}

	float stormTarget() {
		return storm;
	}

	@Override
	public void collapse() {
		if (collapse >= 0) {
			return;
		}
		spikes.forEach(Spikes::remove);
		spikes.clear();
		List.copyOf(pillars.keySet()).forEach(this::breakPillar);
		lava = 0;
		collapse = 0;
		for (ServerPlayer p : team.online(level.getServer())) {
			p.playNotifySound(SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 2f, 0.5f);
			QuirkCamera.shake(p, 6f, COLLAPSE_TICKS + 20);
		}
		Trials.syncAll(level.getServer(), team);
	}

	@Override
	public boolean collapsed() {
		return collapse >= 0;
	}

	private static double ring(int t) {
		return t == 0 ? -1 : COLLAPSE_R * Math.pow(t / (double) COLLAPSE_TICKS, 0.8);
	}

	private void tickCollapse(List<ServerPlayer> fighters) {
		if (collapse < COLLAPSE_TICKS) {
			double from = ring(collapse), to = ring(collapse + 1);
			int r = Mth.ceil(to);
			for (int x = -r; x <= r; x++) {
				for (int z = -r; z <= r; z++) {
					double d = Math.sqrt(x * x + z * z);
					if (d <= from || d > to) {
						continue;
					}
					if (random.nextInt(90) == 0) {
						rubble(x, z);
					}
					for (int y = TrialsPlan.FLOOR - 4; y < TrialsPlan.FLOOR; y++) {
						TrialsWorld.clear(level, slot, x, y, z);
					}
				}
			}
			if (collapse % 4 == 0) {
				for (int i = 0; i < 10; i++) {
					Vec3 p = TrialsPlan.polar(to, random.nextDouble() * Math.PI * 2, TrialsPlan.FLOOR);
					particles(ParticleTypes.CAMPFIRE_COSY_SMOKE, TrialsPlan.originX(slot) + p.x, p.y, p.z, 3, 1.5, 0.03);
				}
				level.playSound(null, centre().above(50), SoundEvents.DEEPSLATE_BREAK, SoundSource.BLOCKS, 8f, 0.5f);
			}
		}
		collapse++;
		List<Entity> all = new ArrayList<>(enemies());
		all.addAll(fighters);
		for (Entity e : all) {
			if (collapse < 260) {
				e.fallDistance = 0;
			}
			Vec3 l = TrialsPlan.local(e.position());
			double r = Math.hypot(l.x, l.z);
			// the ledge that is left is no place to stand
			if (collapse <= COLLAPSE_TICKS || collapse % 5 != 0 || r <= COLLAPSE_R - 1 || l.y <= TrialsPlan.FLOOR - 4 || !e.onGround()) {
				continue;
			}
			if (collapse > COLLAPSE_TICKS + 80) {
				shift(e, Vec3.atBottomCenterOf(centre()).add(l.x / r * 40, 0.5, l.z / r * 40));
			} else {
				e.setDeltaMovement(-l.x / r * 0.9, 0.35, -l.z / r * 0.9);
				e.hurtMarked = true;
			}
			e.fallDistance = 0;
		}
	}

	/** A block of the floor on its way down. It breaks where it lands. */
	private void rubble(int x, int z) {
		BlockState s = level.getBlockState(TrialsPlan.blockPos(slot, x, TrialsPlan.FLOOR - 1, z));
		if (s.isAir()) {
			return;
		}
		CompoundTag t = new CompoundTag();
		t.put("BlockState", NbtUtils.writeBlockState(s));
		t.putInt("Time", 1);
		t.putBoolean("DropItem", false);
		t.putBoolean("CancelDrop", true);
		FallingBlockEntity f = new FallingBlockEntity(EntityType.FALLING_BLOCK, level);
		f.load(t);
		Vec3 p = TrialsPlan.world(slot, x + 0.5, TrialsPlan.FLOOR - 1, z + 0.5);
		f.moveTo(p.x, p.y, p.z, 0, 0);
		level.addFreshEntity(f);
	}
}
