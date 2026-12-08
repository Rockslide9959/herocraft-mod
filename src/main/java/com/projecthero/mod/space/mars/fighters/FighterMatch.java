package com.projecthero.mod.space.mars.fighters;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.hero.HeroTiers;
import com.projecthero.mod.space.mars.api.TrialArena;
import com.projecthero.mod.space.mars.api.TrialMatch;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

/**
 * v0.18.2 Mars: what all ten matches share (docs/MARS_FIGHTERS_REFERENCE.md).
 * <ul>
 *   <li>Enemies come out of the gates in {@link #waves}, and the fight is won when the last wave is down. A wave wiped out in seconds
 *       makes the next one bigger ({@link #surge}).</li>
 *   <li>A team with powers meets tougher enemies ({@link #power}), on top of the arena's own scaling.</li>
 *   <li>Nobody wins from the ceiling: five seconds in the air brings a warning, then the crowd's chains pull you down, and shots from up
 *       there or from right across the ring do less ({@link #damageRule}).</li>
 *   <li>Enemies never leave the floor, are never saved, and go with the match.</li>
 * </ul>
 */
abstract class FighterMatch implements TrialMatch {
	/** Feet this far over the floor (and not standing on anything) count as flying. */
	private static final double HIGH = 4.5;
	private static final int AIR_WARNING = 100, AIR_CHAIN = 150, CHAIN_TICKS = 40;

	private final String key;
	private TrialArena arena;
	protected final List<TrialMob> mobs = new ArrayList<>();
	private final Map<UUID, Integer> air = new HashMap<>(), chained = new HashMap<>();
	private double health = 1, damage = 1;
	protected int wave;
	private int waveAt, rest;
	protected float surge = 1;

	protected FighterMatch(String key) {
		this.key = key;
	}

	// ---------------------------------------------------------------- TrialMatch

	@Override
	public Component title() {
		return Component.translatable("projecthero.mars_match." + key);
	}

	@Override
	public Component hint() {
		return Component.translatable("projecthero.mars_match." + key + ".hint");
	}

	@Override
	public final void start(TrialArena arena) {
		this.arena = arena;
		double[] p = power(arena.fighters());
		health = p[0];
		damage = p[1];
		begin(arena);
	}

	@Override
	public final void tick(TrialArena arena, int time) {
		this.arena = arena;
		mobs.removeIf(m -> m.isRemoved() || !m.isAlive() && !lingers(m));
		for (TrialMob m : mobs) {
			m.beat();
			leash(m);
		}
		for (ServerPlayer p : arena.fighters()) {
			grounded(p);
		}
		if (wave < waves() && alive() == 0 && time >= firstWave()) {
			if (wave > 0 && rest == 0) {
				int took = time - waveAt;
				surge = took < 60 ? 2.2f : took < 140 ? 1.5f : 1;
				arena.roar();
			}
			if (wave == 0 || ++rest > 40) {
				rest = 0;
				waveAt = time;
				wave(arena, wave++);
			}
		}
		fight(arena, time);
	}

	@Override
	public boolean finished(TrialArena arena) {
		return wave >= waves() && alive() == 0;
	}

	@Override
	public void cleanup(TrialArena arena, boolean won) {
		for (TrialMob m : mobs) {
			if (!m.isRemoved() && (m.isAlive() || !won)) {
				m.discard();
			}
		}
		mobs.clear();
		air.clear();
		chained.clear();
	}

	@Override
	public float progress(TrialArena arena) {
		return waves() == 0 ? arena.enemyHealth() : Mth.clamp((waves() - wave + (alive() == 0 ? 0 : healthLeft())) / (float) waves(), 0, 1);
	}

	// ---------------------------------------------------------------- for the matches

	TrialArena arena() {
		return arena;
	}

	protected ServerLevel level() {
		return arena.level();
	}

	protected void begin(TrialArena arena) {
	}

	/** How many waves; 0 = the match sends its own enemies and says itself when it is over. */
	protected int waves() {
		return 1;
	}

	protected int firstWave() {
		return 10;
	}

	protected void wave(TrialArena arena, int n) {
	}

	/** Every tick, after the shared rules. */
	protected void fight(TrialArena arena, int time) {
	}

	/** A dead one that stays for its own scene. */
	protected boolean lingers(TrialMob m) {
		return false;
	}

	protected int alive() {
		int n = 0;
		for (TrialMob m : mobs) {
			n += m.isAlive() ? 1 : 0;
		}
		return n;
	}

	/** 0..1 over the enemies in the ring. */
	private float healthLeft() {
		float now = 0, all = 0;
		for (TrialMob m : mobs) {
			now += m.isAlive() ? m.getHealth() : 0;
			all += m.getMaxHealth();
		}
		return all == 0 ? 0 : now / all;
	}

	/** Health and damage factors for a team: 1 and 1 without powers, up to 2 and 1.4 when everybody is a hero. */
	static double[] power(List<ServerPlayer> team) {
		double h = 0;
		for (ServerPlayer p : team) {
			h += HeroTiers.heroCount(p) > 0 ? 1 : HeroTiers.hasAnyPower(p) ? 0.5 : 0;
		}
		h = team.isEmpty() ? 0 : h / team.size();
		return new double[] { 1 + h, 1 + 0.4 * h };
	}

	/** Damage a match deals by hand, scaled like everything else. */
	protected float hurtFor(double base) {
		return (float) (base * arena.damage() * damage);
	}

	/** For damage the arena itself deals: it scales that for losses on its own. */
	protected float hazardFor(double base) {
		return (float) (base * damage);
	}

	protected int count(int base) {
		return Math.min(24, Math.round(arena.count(base) * surge));
	}

	/** Sends one in through a gate, {@code side} blocks off its middle and {@code back} blocks behind it. */
	protected <T extends TrialMob> T send(EntityType<T> type, int gate, double side, double back) {
		return send(type, gate, side, back, false);
	}

	protected <T extends TrialMob> T send(EntityType<T> type, int gate, double side, double back, boolean boss) {
		float yaw = arena.gateYaw(gate);
		Vec3 in = Vec3.directionFromRotation(0, yaw), off = new Vec3(-in.z, 0, in.x).scale(side), at = arena.gate(gate).add(off);
		T m = place(type, at.subtract(in.scale(back)), yaw, boss);
		m.march(at.add(in.scale(8 + back * 0.3)));
		return m;
	}

	protected <T extends TrialMob> T place(EntityType<T> type, Vec3 at, float yaw, boolean boss) {
		T m = type.create(level());
		if (m == null) {
			throw new IllegalStateException("No " + type);
		}
		AttributeInstance hp = m.getAttribute(Attributes.MAX_HEALTH), dmg = m.getAttribute(Attributes.ATTACK_DAMAGE);
		hp.setBaseValue(hp.getBaseValue() * health);
		dmg.setBaseValue(dmg.getBaseValue() * damage);
		m.enlist(this);
		if (boss) {
			arena.spawnBoss(m, at, yaw);
		} else {
			arena.spawn(m, at, yaw);
		}
		m.setHealth(m.getMaxHealth());
		m.yBodyRot = m.yHeadRot = yaw;
		mobs.add(m);
		return m;
	}

	/** A gate to send the next ones through: one of the three nearest to somebody (the ring is huge), never the great one. */
	protected int anyGate() {
		return gatesNearby().get(arena.random().nextInt(3));
	}

	/** The side gates, nearest first. */
	protected List<Integer> gatesNearby() {
		List<ServerPlayer> team = arena.standing();
		Vec3 from = team.isEmpty() ? arena.centre().getBottomCenter() : team.get(arena.random().nextInt(team.size())).position();
		List<Integer> g = new ArrayList<>(List.of(1, 2, 3, 5, 6, 7));
		g.sort(Comparator.comparingDouble(i -> arena.gate(i).distanceToSqr(from)));
		return g;
	}

	/** A spot on the floor, {@code min} to {@code max} blocks from {@code from} and inside the ring. */
	protected Vec3 spot(Vec3 from, double min, double max) {
		Vec3 c = arena.centre().getBottomCenter();
		for (int i = 0; i < 12; i++) {
			double a = arena.random().nextDouble() * Math.PI * 2, d = min + arena.random().nextDouble() * (max - min);
			Vec3 p = new Vec3(from.x + Math.cos(a) * d, c.y, from.z + Math.sin(a) * d);
			if (p.subtract(c).horizontalDistance() < arena.floorRadius() - 3) {
				return p;
			}
		}
		return c;
	}

	protected void sound(Vec3 at, SoundEvent s, float volume, float pitch) {
		level().playSound(null, at.x, at.y, at.z, s, SoundSource.HOSTILE, volume, pitch);
	}

	// ---------------------------------------------------------------- who fights whom

	/** Is this a fighter of the team, or something of theirs? */
	boolean fights(LivingEntity e) {
		if (e instanceof Player) {
			return e instanceof ServerPlayer p && arena.standing().contains(p);
		}
		UUID owner = HeroTargets.ownerOf(e);
		return owner != null && arena.standing().stream().anyMatch(p -> p.getUUID().equals(owner));
	}

	/** Who a mob goes for: the nearest on their feet, seen or not, looking again now and then so a team shares them out. */
	@Nullable
	LivingEntity targetFor(TrialMob m) {
		LivingEntity now = m.getTarget();
		boolean good = now != null && now.isAlive() && now.level() == m.level() && fights(now);
		if (good && (m instanceof GiantFighter g && !g.threat.isEmpty() || m.busy() || m.tickCount % 30 != m.getId() % 30)) {
			return now;
		}
		LivingEntity hitter = m.getLastHurtByMob();
		if (hitter != null && hitter.isAlive() && m.tickCount - m.getLastHurtByMobTimestamp() < 60 && fights(hitter) && m.gap(hitter) < 24) {
			return hitter;
		}
		ServerPlayer best = null;
		double least = Double.MAX_VALUE;
		for (ServerPlayer p : arena.standing()) {
			double d = m.gap(p);
			for (TrialMob o : mobs) {
				d += o != m && o.getTarget() == p ? 4 : 0;
			}
			if (d < least) {
				least = d;
				best = p;
			}
		}
		return best;
	}

	/** How many enemies may be mid-attack on {@code e} at once: the rest wait their turn. */
	boolean turn(TrialMob m, LivingEntity e, int most) {
		int n = 0;
		for (TrialMob o : mobs) {
			n += o != m && o.isAlive() && o.busy() && o.getTarget() == e ? 1 : 0;
		}
		return n < most;
	}

	/** What a hit on an enemy is worth: nothing from outsiders, less from the air and from across the ring. */
	float damageRule(TrialMob m, DamageSource source) {
		Entity by = source.getEntity();
		if (by == null) {
			return source.getDirectEntity() == null && m.marching() ? 0 : 1;
		}
		ServerPlayer p = by instanceof ServerPlayer s ? s : null;
		if (p == null && by instanceof LivingEntity l && HeroTargets.ownerOf(l) != null) {
			p = level().getServer().getPlayerList().getPlayer(HeroTargets.ownerOf(l));
		}
		if (p == null) {
			return 1;
		}
		if (!arena.fighters().contains(p)) {
			return 0;
		}
		double away = m.gap(p);
		float k = away > 40 ? 0.4f : 1;
		if (air.getOrDefault(p.getUUID(), 0) > 40 && (away > 6 || m.above(p) > 6)) {
			k = Math.min(k, 0.35f);
		}
		return k;
	}

	// ---------------------------------------------------------------- keeping it on the sand

	/** The height people fight at (the lava match lifts it). */
	protected double floor() {
		return arena.centre().getY();
	}

	private void grounded(ServerPlayer p) {
		if (p.isCreative() || p.isSpectator()) {
			return;
		}
		UUID id = p.getUUID();
		double over = p.getY() - floor();
		int pull = chained.getOrDefault(id, 0);
		if (pull > 0) {
			chained.put(id, over < 1.5 || p.onGround() ? 0 : pull - 1);
			pull(p, pull);
			return;
		}
		boolean up = over > HIGH && !p.onGround() && !(p.getVehicle() instanceof com.projecthero.mod.space.mars.rover.RoverVehicle);
		int t = Mth.clamp(air.getOrDefault(id, 0) + (up ? over > 14 ? 2 : 1 : p.onGround() ? -20 : -2), 0, AIR_CHAIN);
		air.put(id, t);
		if (up && t >= AIR_WARNING && t < AIR_CHAIN && t % 10 < 2) {
			p.displayClientMessage(Component.translatable("projecthero.mars_match.grounded").withStyle(ChatFormatting.RED), true);
		}
		if (t >= AIR_CHAIN) {
			air.put(id, 0);
			chained.put(id, CHAIN_TICKS);
			p.hurt(level().damageSources().generic(), hurtFor(5));
			sound(p.position(), SoundEvents.TRIDENT_HIT, 2, 0.7f);
			sound(p.position(), SoundEvents.CHAIN_PLACE, 2, 0.6f);
		}
	}

	/** The crowd's chains: first a drag, then, for something that flies against it, straight down. */
	private void pull(ServerPlayer p, int left) {
		if (p.getAbilities().flying) {
			p.getAbilities().flying = false;
			p.onUpdateAbilities();
		}
		p.stopRiding();
		if (p.isFallFlying()) {
			p.stopFallFlying();
		}
		p.resetFallDistance();
		if (left > CHAIN_TICKS / 2) {
			p.setDeltaMovement(0, -1.3, 0);
			p.hurtMarked = true;
		} else if (p.getY() > floor() + 2) {
			double y = Math.max(floor() + 0.2, p.getY() - Math.max(2, (p.getY() - floor()) / left));
			if (level().noBlockCollision(p, p.getBoundingBox().move(0, y - p.getY(), 0))) {
				p.teleportTo(p.getX(), y, p.getZ());
			}
		}
		Vec3 from = p.position().add(0, p.getBbHeight() * 0.5, 0), to = new Vec3(p.getX() + 3, floor(), p.getZ() + 3);
		for (int i = 0; i < 14; i++) {
			Vec3 at = from.lerp(to, i / 14.0);
			TrialMob.far(level(), ParticleTypes.CRIT, at, 1, 0, 0, 0, 0);
		}
		if (left % 6 == 0) {
			sound(p.position(), SoundEvents.CHAIN_STEP, 1.5f, 0.6f);
		}
	}

	/** An enemy that got thrown, teleported or dropped out of the ring comes back to it. */
	private void leash(TrialMob m) {
		Vec3 c = arena.centre().getBottomCenter();
		double out = m.position().subtract(c).horizontalDistance() - arena.floorRadius(), y = m.getY() - c.y;
		boolean lost = out > (m.marching() ? 24 : 4) || y < -6 && !arena.hazards().collapsed() || y > 60 || m.level() != level();
		if (lost && m.level() == level() && !(m instanceof GiantFighter)) {
			Vec3 to = spot(c, 4, arena.floorRadius() * 0.5);
			m.teleportTo(to.x, floor() + 0.1, to.z);
			m.setDeltaMovement(Vec3.ZERO);
		}
	}
}
