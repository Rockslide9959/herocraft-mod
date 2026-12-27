package com.projecthero.mod.city.attack;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.city.CityBlast;
import com.projecthero.mod.crime.CrimeConfig;
import com.projecthero.mod.event.EventManager;
import com.projecthero.mod.event.boss.BossThreat;
import com.projecthero.mod.syndicate.entity.SyndicateCriminal;
import com.projecthero.mod.syndicate.entity.SyndicateSkin;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * City v2 part 7: a supervillain who attacks a City ({@link VillainKind}), in a player skin. While the plan runs they stay near it,
 * tear at the buildings around and can't be brought below a part of their health; afterwards it is them or the City. Three of the four
 * fly, but come down to the street after every few moves, so that nobody needs wings to fight them. Every big move shows first
 * where it lands. Shared {@link BossThreat} table: they go for whoever hurts them most, and switch.
 *
 * <ul>
 * <li><b>Crypt Lord</b>: soul bolts that follow, hands out of the ground, calls the dead.</li>
 * <li><b>Overload</b>: sparks that follow, a storm of lightning, a ring of current to jump over.</li>
 * <li><b>Cinder Queen</b>: a fan of fireballs, a line of flame pillars, a burning dive.</li>
 * <li><b>Landslide</b>: ground slam, a charge, thrown rubble, and leaps from place to place.</li>
 * </ul>
 */
public final class CityVillain extends SyndicateCriminal {
	/** What the model shows. */
	public static final byte ACTION_CHARGE = 2, ACTION_CAST = 3, ACTION_SLAM = 4, ACTION_DASH = 5, ACTION_LEAP = 6;

	enum Mode {
		ARRIVE, PLAN, SHOWDOWN, LEAVE
	}

	private static final int SMASH = 4, LEAP = 5;

	public static final EntityType<CityVillain> TYPE = Registry.register(BuiltInRegistries.ENTITY_TYPE, ResourceKey.create(Registries.ENTITY_TYPE, ProjectHeroMod.id("city_villain")),
			EntityType.Builder.<CityVillain>of(CityVillain::new, MobCategory.MONSTER).sized(0.6f, 1.8f).eyeHeight(1.62f).clientTrackingRange(12).updateInterval(2).fireImmune().build("city_villain"));

	private final BossThreat threat = new BossThreat(this).range(56).filter(e -> !(e instanceof AbstractVillager)).holdWhile(() -> this.move != 0);
	private final ServerBossEvent bar = new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
	private Mode mode = Mode.ARRIVE;
	private int modeTicks;
	private int move;
	private int moveTicks;
	private int cool = 60;
	private int smashIn = 100;
	private int sinceLanding;
	/** Ticks left on the ground, for those who fly. */
	private int landed;
	private int blocked;
	private boolean second;
	private boolean floorSaid;
	private Vec3 aim = Vec3.ZERO;
	private Vec3 from = Vec3.ZERO;
	private Vec3 dir = Vec3.ZERO;
	private final Set<Integer> hit = new HashSet<>();
	private final List<Shot> shots = new ArrayList<>();
	private final List<Mark> marks = new ArrayList<>();
	private final List<Wave> waves = new ArrayList<>();

	/** Something thrown. {@code blast} above 0 breaks the City's blocks where it lands. */
	private static final class Shot {
		Vec3 at;
		Vec3 v;
		final double gravity;
		final double blast;
		final float damage;
		final LivingEntity after;
		int left = 100;

		Shot(Vec3 at, Vec3 v, double gravity, double blast, float damage, LivingEntity after) {
			this.at = at;
			this.v = v;
			this.gravity = gravity;
			this.blast = blast;
			this.damage = damage;
			this.after = after;
		}
	}

	/** A ring on the ground that shows where something is about to happen. */
	private record Mark(Vec3 at, double r, int when, float damage) {
	}

	/** A ring that runs outwards over the ground: jump. */
	private static final class Wave {
		final Vec3 at;
		final double far;
		final float damage;
		final int since;
		final Set<Integer> hit = new HashSet<>();

		Wave(Vec3 at, double far, float damage, int since) {
			this.at = at;
			this.far = far;
			this.damage = damage;
			this.since = since;
		}
	}

	public CityVillain(EntityType<? extends CityVillain> type, Level level) {
		super(type, level);
		this.xpReward = 400;
		setPersistenceRequired();
	}

	static void initialize() {
		FabricDefaultAttributeRegistry.register(TYPE, Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 900).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.ATTACK_DAMAGE, 10).add(Attributes.ARMOR, 12)
				.add(Attributes.ARMOR_TOUGHNESS, 6).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.FOLLOW_RANGE, 56).add(Attributes.STEP_HEIGHT, 1.2).add(Attributes.SCALE, 1.4)
				.add(Attributes.SAFE_FALL_DISTANCE, 1000));
	}

	public VillainKind kind() {
		SyndicateSkin s = skin();
		for (VillainKind k : VillainKind.values()) {
			if (k.skin == s) {
				return k;
			}
		}
		return VillainKind.CRYPT_LORD;
	}

	/** Who this is, and how many they have to face. */
	void setKind(VillainKind k, int players) {
		setSkin(k.skin);
		getAttribute(Attributes.MAX_HEALTH).setBaseValue(k.health * Math.max(0.05, CrimeConfig.attacks().bossHealth) * (1 + 0.45 * Math.max(0, players - 1)));
		getAttribute(Attributes.SCALE).setBaseValue(k.scale);
		if (!k.flies) {
			getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.27);
			getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(12);
		}
		setHealth(getMaxHealth());
	}

	public BossThreat threat() {
		return threat;
	}

	public int move() {
		return move;
	}

	Mode mode() {
		return mode;
	}

	void mode(Mode m) {
		if (mode != m) {
			mode = m;
			modeTicks = 0;
			if (move == LEAP && m != Mode.LEAVE) {
				return; // (lands first)
			}
			end(40);
		}
	}

	private CityAttack attack() {
		return EventManager.owning(this) instanceof CityAttack a ? a : null;
	}

	/** In the air just now (the model shows it too). */
	public boolean aloft() {
		return isNoGravity();
	}

	@Override
	protected SyndicateSkin defaultSkin() {
		return SyndicateSkin.CITY_CRYPT_LORD;
	}

	@Override
	protected Component getTypeName() {
		return kind().title();
	}

	@Override
	protected void registerGoals() {
		super.registerGoals();
		targetSelector.removeAllGoals(g -> g instanceof HurtByTargetGoal); // the threat table picks
		goalSelector.removeAllGoals(g -> g instanceof WaterAvoidingRandomStrollGoal);
	}

	@Override
	protected void registerCombatGoals() {
		goalSelector.addGoal(1, new Moves());
		goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.2, true) {
			@Override
			public boolean canUse() {
				return !aloft() && fights() && super.canUse();
			}

			@Override
			public boolean canContinueToUse() {
				return !aloft() && move == 0 && super.canContinueToUse();
			}
		});
	}

	private boolean fights() {
		return mode == Mode.PLAN || mode == Mode.SHOWDOWN;
	}

	// ---------------------------------------------------------------- taking a beating

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return super.hurt(source, amount);
		}
		if (!fights()) {
			return false; // on the way in, or out
		}
		if (level() instanceof ServerLevel level) {
			CityAttack a = attack();
			if (a != null) {
				if (source.getEntity() instanceof ServerPlayer p) {
					a.struck(p, amount);
				}
				amount *= a.weakness();
				if (mode == Mode.PLAN) {
					float floor = getMaxHealth() * (float) CrimeConfig.attacks().planFloor;
					if (getHealth() <= floor + 0.01f) {
						threat.record(source, amount);
						if (!floorSaid) {
							floorSaid = true;
							a.say(level, kind().line("floor"));
						}
						if (tickCount % 4 == 0) {
							fx(level, dust(kind().colour, 1.6f), position().add(0, 1.2 * getScale(), 0), 14, 0.7 * getScale(), 0);
							sound(SoundEvents.SHIELD_BLOCK, 0.9f, 0.6f);
						}
						return false;
					}
				}
			}
			boolean hurt = super.hurt(source, amount);
			if (hurt) {
				threat.record(source, amount);
			}
			return hurt;
		}
		return super.hurt(source, amount);
	}

	@Override
	protected void actuallyHurt(DamageSource source, float amount) {
		super.actuallyHurt(source, amount);
		if (mode == Mode.PLAN && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && level() instanceof ServerLevel && attack() != null) {
			setHealth(Math.max(getHealth(), getMaxHealth() * (float) CrimeConfig.attacks().planFloor));
		}
	}

	/** Are they down to where only the end of the plan helps? */
	boolean atFloor() {
		return mode == Mode.PLAN && getHealth() <= getMaxHealth() * CrimeConfig.attacks().planFloor + 0.02;
	}

	@Override
	public boolean isInvulnerableTo(DamageSource s) {
		return s.is(DamageTypes.IN_WALL) || s.is(DamageTypes.LIGHTNING_BOLT) && kind() == VillainKind.OVERLOAD || super.isInvulnerableTo(s);
	}

	@Override
	public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	public void remove(Entity.RemovalReason reason) {
		bar.removeAllPlayers();
		super.remove(reason);
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		bar.removeAllPlayers();
		setNoGravity(false);
	}

	// ---------------------------------------------------------------- every tick

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		threat.tick();
		modeTicks++;
		cool = Math.max(0, cool - 1);
		landed = Math.max(0, landed - 1);
		shots(level);
		marks(level);
		waves(level);
		if (!second && mode == Mode.SHOWDOWN && getHealth() < getMaxHealth() * 0.5f) {
			second = true;
			sound(SoundEvents.WITHER_SPAWN, 1.2f, 1.3f);
			fx(level, dust(kind().colour, 3), position().add(0, getScale(), 0), 60, 1.6, 0.1);
		}
		if (kind().flies) {
			boolean up = mode == Mode.ARRIVE ? modeTicks > 0 : mode == Mode.LEAVE || landed == 0;
			if (up != isNoGravity()) {
				setNoGravity(up);
				if (up) {
					getNavigation().stop();
					setDeltaMovement(0, 0.6, 0);
					sound(SoundEvents.ENDER_DRAGON_FLAP, 1.5f, 0.8f);
				}
			}
			if (up) {
				fly(level);
			}
		} else if (mode == Mode.LEAVE && modeTicks > 10) {
			setNoGravity(true);
			noPhysics = true;
			setDeltaMovement(0, 1.6, 0);
		}
		if (tickCount % 2 == 0 && aloft()) {
			trail(level);
		}
		if (tickCount % 10 == 0) {
			bar(level);
		}
	}

	private void bar(ServerLevel level) {
		bar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0, 1));
		bar.setName(atFloor() ? Component.translatable("event.projecthero.attack.bar.protected", getTypeName()) : getTypeName());
		bar.setColor(kind().bar);
		bar.setDarkenScreen(mode == Mode.SHOWDOWN);
		for (ServerPlayer p : level.players()) {
			if (mode != Mode.LEAVE && p.distanceToSqr(getX(), p.getY(), getZ()) < 120 * 120) {
				bar.addPlayer(p);
			} else {
				bar.removePlayer(p);
			}
		}
	}

	/** Where they want to hang in the air. */
	private Vec3 perch(ServerLevel level) {
		CityAttack a = attack();
		Vec3 middle = a == null ? position() : a.anchor();
		if (mode == Mode.LEAVE) {
			return position().add(0, 20, 0);
		}
		LivingEntity t = getTarget();
		if (mode == Mode.SHOWDOWN && t != null) {
			middle = new Vec3(t.getX(), Math.max(t.getY(), middle.y), t.getZ());
		}
		double turn = tickCount * 0.012 + getId();
		double r = mode == Mode.ARRIVE ? 0 : 9;
		double high = mode == Mode.SHOWDOWN ? 6.5 : 10;
		return middle.add(Math.cos(turn) * r, high + Math.sin(tickCount * 0.07) * 0.6, Math.sin(turn) * r);
	}

	private void fly(ServerLevel level) {
		if (move != 0 && move != SMASH && kind() == VillainKind.CINDER_QUEEN && action() == ACTION_DASH) {
			return; // the dive has its own way
		}
		Vec3 to = perch(level).subtract(position());
		double far = to.length();
		double most = mode == Mode.LEAVE ? 1.2 : mode == Mode.ARRIVE ? 0.32 : 0.5;
		Vec3 v = far < 0.3 ? Vec3.ZERO : to.scale(Math.min(most, far * 0.09) / far);
		if (horizontalCollision) { // a house in the way: over it
			v = new Vec3(v.x * 0.3, 0.45, v.z * 0.3);
			blocked += 2;
		} else {
			blocked = Math.max(0, blocked - 1);
		}
		if (blocked > 160) { // caught under something
			blocked = 0;
			fx(level, dust(kind().colour, 2), position().add(0, 1, 0), 40, 0.8, 0.05);
			Vec3 p = perch(level);
			teleportTo(p.x, p.y + 8, p.z);
		}
		setDeltaMovement(getDeltaMovement().scale(0.7).add(v.scale(0.42)));
		LivingEntity t = getTarget();
		if (move == 0 && t != null) {
			face(t.position());
		}
	}


	private void trail(ServerLevel level) {
		Vec3 at = position().add(0, 0.2, 0);
		switch (kind()) {
			case CRYPT_LORD -> {
				fx(level, dust(0x9A3CF0, 2.2f), at.add(0, -0.4, 0), 5, 0.3, 0);
				fx(level, ParticleTypes.WITCH, at, 2, 0.3, 0);
			}
			case OVERLOAD -> {
				fx(level, ParticleTypes.ELECTRIC_SPARK, at.add(0, 1.2, 0), 6, 0.6, 0.2);
				fx(level, dust(0x7FE4FF, 1.6f), at.add(0, -0.3, 0), 3, 0.25, 0);
			}
			case CINDER_QUEEN -> {
				fx(level, ParticleTypes.FLAME, at.add(0, -0.2, 0), 7, 0.22, 0.03);
				fx(level, ParticleTypes.LARGE_SMOKE, at.add(0, -0.7, 0), 1, 0.2, 0.01);
			}
			default -> fx(level, ParticleTypes.CLOUD, at, 3, 0.6, 0.02);
		}
	}

	// ---------------------------------------------------------------- what is on its way

	private void shots(ServerLevel level) {
		for (Iterator<Shot> it = shots.iterator(); it.hasNext();) {
			Shot s = it.next();
			if (s.after != null && s.after.isAlive() && s.left > 40) { // turns a little: sideways out of its way helps
				Vec3 want = s.after.getEyePosition().add(0, -0.5, 0).subtract(s.at).normalize().scale(s.v.length());
				s.v = s.v.lerp(want, 0.07);
			}
			s.v = s.v.add(0, -s.gravity, 0);
			Vec3 next = s.at.add(s.v);
			var wall = level.clip(new ClipContext(s.at, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
			boolean stop = wall.getType() != HitResult.Type.MISS;
			if (stop) {
				next = wall.getLocation();
			}
			Vec3 to = next;
			boolean met = !level.getEntitiesOfClass(LivingEntity.class, new AABB(s.at, next).inflate(0.7), e -> victim(e) && e.getBoundingBox().inflate(0.6).clip(s.at, to).isPresent()).isEmpty();
			look(level, s, next);
			s.at = next;
			if (stop || met || --s.left <= 0) {
				it.remove();
				burst(level, s);
			}
		}
	}

	private void look(ServerLevel level, Shot s, Vec3 next) {
		boolean big = s.blast > 0;
		for (int i = 0; i < 3; i++) {
			Vec3 p = s.at.lerp(next, i / 3.0);
			switch (kind()) {
				case CRYPT_LORD -> fx(level, dust(i == 0 ? 0xD9A6FF : 0x8A2BE2, big ? 4 : 2), p, big ? 5 : 2, big ? 0.35 : 0.08, 0);
				case OVERLOAD -> {
					fx(level, dust(i == 0 ? 0xE8FBFF : 0x3CC8FF, big ? 4 : 1.8f), p, big ? 4 : 2, big ? 0.3 : 0.08, 0);
					fx(level, ParticleTypes.ELECTRIC_SPARK, p, 2, 0.25, 0.1);
				}
				case CINDER_QUEEN -> fx(level, big && i == 0 ? ParticleTypes.LAVA : ParticleTypes.FLAME, p, big ? 8 : 4, big ? 0.35 : 0.12, 0.01);
				default -> {
					fx(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()), p, 12, 0.4, 0);
					fx(level, dust(0x8C8C8C, 4), p, 3, 0.3, 0);
				}
			}
		}
	}

	private void burst(ServerLevel level, Shot s) {
		if (s.blast > 0) {
			broke(CityBlast.at(level, s.at, s.blast, s.damage, this));
			return;
		}
		fx(level, dust(kind().colour, 2), s.at, 14, 0.5, 0);
		level.playSound(null, s.at.x, s.at.y, s.at.z, kind() == VillainKind.CINDER_QUEEN ? SoundEvents.FIRECHARGE_USE : kind() == VillainKind.OVERLOAD ? SoundEvents.FIREWORK_ROCKET_TWINKLE : SoundEvents.SOUL_ESCAPE.value(),
				SoundSource.HOSTILE, 1.1f, 0.8f);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(s.at, 3.4, 3.4, 3.4), this::victim)) {
			strike(e, s.damage, true);
		}
	}

	private void broke(int n) {
		CityAttack a = attack();
		if (a != null) {
			a.broke(n);
		}
	}

	private void strike(LivingEntity e, float damage, boolean magic) {
		if (!e.hurt(magic ? damageSources().indirectMagic(this, this) : damageSources().mobAttack(this), damage)) {
			return;
		}
		switch (kind()) {
			case CRYPT_LORD -> e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0), this);
			case OVERLOAD -> e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 1), this);
			case CINDER_QUEEN -> e.igniteForSeconds(3);
			default -> {
			}
		}
	}

	private void marks(ServerLevel level) {
		for (Iterator<Mark> it = marks.iterator(); it.hasNext();) {
			Mark m = it.next();
			int left = m.when - tickCount;
			if (left > 0) {
				if (left <= 26 && left % 3 == 0) {
					ring(level, dust(kind().colour, 1.6f), m.at, m.r);
				}
				continue;
			}
			it.remove();
			switch (kind()) {
				case CRYPT_LORD -> {
					fx(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SOUL_SOIL.defaultBlockState()), m.at.add(0, 0.5, 0), 40, m.r * 0.4, 0.2);
					fx(level, ParticleTypes.SOUL, m.at.add(0, 0.6, 0), 12, m.r * 0.4, 0.05);
					level.playSound(null, m.at.x, m.at.y, m.at.z, SoundEvents.WITHER_SKELETON_AMBIENT, SoundSource.HOSTILE, 1.4f, 0.6f);
				}
				case OVERLOAD -> {
					LightningBolt b = EntityType.LIGHTNING_BOLT.create(level);
					b.moveTo(m.at);
					b.setVisualOnly(true);
					level.addFreshEntity(b);
				}
				case CINDER_QUEEN -> {
					for (int i = 0; i < 7; i++) {
						fx(level, ParticleTypes.FLAME, m.at.add(0, i * 0.7, 0), 12, m.r * 0.32, 0.03);
					}
					level.playSound(null, m.at.x, m.at.y, m.at.z, SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 1.2f, 0.7f);
				}
				default -> fx(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()), m.at.add(0, 0.5, 0), 40, m.r * 0.4, 0.2);
			}
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(m.at, m.at).inflate(m.r, 3.5, m.r), this::victim)) {
				if (Math.hypot(e.getX() - m.at.x, e.getZ() - m.at.z) < m.r && e.getY() < m.at.y + 3.5) {
					strike(e, m.damage, true);
					e.push(0, 0.45, 0);
					e.hurtMarked = true;
				}
			}
		}
	}

	private void waves(ServerLevel level) {
		for (Iterator<Wave> it = waves.iterator(); it.hasNext();) {
			Wave w = it.next();
			int q = tickCount - w.since;
			if (q < 0) {
				continue;
			}
			double r = 1.2 + q * 0.5;
			if (r > w.far) {
				it.remove();
				continue;
			}
			ring(level, kind() == VillainKind.OVERLOAD ? ParticleTypes.ELECTRIC_SPARK : kind() == VillainKind.CINDER_QUEEN ? ParticleTypes.FLAME : ParticleTypes.CLOUD, w.at, r);
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(w.at, w.at).inflate(r + 0.7, 1.4, r + 0.7), this::victim)) {
				double d = Math.hypot(e.getX() - w.at.x, e.getZ() - w.at.z);
				if (d > r - 0.8 && d < r + 0.6 && e.getY() < w.at.y + 0.5 && w.hit.add(e.getId())) {
					strike(e, w.damage, false);
					Vec3 out = e.position().subtract(w.at).multiply(1, 0, 1).normalize();
					e.push(out.x * 0.7, 0.5, out.z * 0.7);
					e.hurtMarked = true;
				}
			}
		}
	}

	// ---------------------------------------------------------------- helpers

	private boolean victim(LivingEntity e) {
		return e != this && e.isAlive() && !(e instanceof SyndicateCriminal) && !(e instanceof AbstractVillager) && !(e instanceof Player p && (p.isCreative() || p.isSpectator()));
	}

	private void sound(SoundEvent s, float volume, float pitch) {
		level().playSound(null, getX(), getY(), getZ(), s, SoundSource.HOSTILE, volume * 2, pitch);
	}

	/** Seen from the whole district, not only from close by. */
	static void fx(ServerLevel level, ParticleOptions p, Vec3 at, int n, double spread, double speed) {
		for (ServerPlayer pl : level.players()) {
			if (pl.distanceToSqr(at) < 110 * 110) {
				level.sendParticles(pl, p, true, at.x, at.y, at.z, n, spread, spread, spread, speed);
			}
		}
	}

	private static void ring(ServerLevel level, ParticleOptions p, Vec3 at, double r) {
		int n = Math.max(12, (int) (r * 6));
		for (int i = 0; i < n; i++) {
			double a = Math.PI * 2 * i / n;
			fx(level, p, at.add(Math.cos(a) * r, 0.15, Math.sin(a) * r), 1, 0, 0);
		}
	}

	private static DustParticleOptions dust(int colour, float size) {
		return new DustParticleOptions(Vec3.fromRGB24(colour).toVector3f(), Math.min(4, size));
	}

	private void face(Vec3 at) {
		Vec3 d = at.subtract(position());
		if (d.horizontalDistanceSqr() > 0.01) {
			setYRot((float) (Math.atan2(-d.x, d.z) * Mth.RAD_TO_DEG));
			setYBodyRot(getYRot());
			setYHeadRot(getYRot());
			setXRot((float) (-Math.atan2(d.y - getEyeHeight(), d.horizontalDistance()) * Mth.RAD_TO_DEG));
		}
	}

	private Vec3 hand() {
		return position().add(0, 1.35 * getScale(), 0).add(getLookAngle().multiply(1, 0, 1).normalize().scale(0.8 * getScale()));
	}

	/** The ground under (or a little above) a place, or null. */
	private Vec3 ground(ServerLevel level, double x, double y, double z) {
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(Mth.floor(x), Mth.floor(y) + 2, Mth.floor(z));
		for (int i = 0; i < 9; i++, p.move(0, -1, 0)) {
			if (!level.getBlockState(p).blocksMotion() && level.getBlockState(p.below()).blocksMotion()) {
				return new Vec3(x, p.getY(), z);
			}
		}
		return null;
	}

	private void mark(ServerLevel level, double x, double y, double z, double r, int in, float damage) {
		Vec3 g = ground(level, x, y, z);
		if (g != null) {
			marks.add(new Mark(g, r, tickCount + in, damage));
		}
	}

	private void throwAt(Vec3 to, double speed, double gravity, double blast, float damage, LivingEntity after) {
		Vec3 at = hand();
		Vec3 d = to.subtract(at);
		double t = Math.max(1, d.length() / speed);
		shots.add(new Shot(at, d.scale(1 / t).add(0, gravity * t / 2, 0), gravity, blast, damage, after));
	}

	// ---------------------------------------------------------------- the moves

	/** Starts a move (also for the tests): 1 to 3, 4 tears at a building. */
	public void start(int m) {
		move = m;
		moveTicks = 0;
		hit.clear();
		getNavigation().stop();
	}

	private void end(int ticks) {
		move = 0;
		cool = second ? ticks * 2 / 3 : ticks;
		setAction(ACTION_NONE);
	}

	private void done(int ticks) {
		sinceLanding++;
		if (kind().flies && landed == 0 && sinceLanding >= (mode == Mode.SHOWDOWN ? 2 : 3)) {
			sinceLanding = 0;
			landed = mode == Mode.SHOWDOWN ? 150 : 110; // down to the street
		}
		end(mode == Mode.PLAN ? ticks * 3 / 2 : ticks);
	}

	private void act(ServerLevel level) {
		moveTicks++;
		LivingEntity t = getTarget();
		if (!aloft() || move != LEAP) {
			getNavigation().stop();
		}
		if (move == SMASH) {
			smash(level);
			return;
		}
		if (move == LEAP) {
			leap(level);
			return;
		}
		if (t == null && moveTicks == 1) {
			end(20);
			return;
		}
		switch (kind()) {
			case CRYPT_LORD -> {
				switch (move) {
					case 1 -> volley(level, t, second ? 6 : 4, 0.62, 8);
					case 2 -> hands(level, t);
					default -> raise(level);
				}
			}
			case OVERLOAD -> {
				switch (move) {
					case 1 -> volley(level, t, second ? 7 : 5, 0.75, 6);
					case 2 -> storm(level, t);
					default -> pulse(level);
				}
			}
			case CINDER_QUEEN -> {
				switch (move) {
					case 1 -> fan(level, t);
					case 2 -> pillars(level, t);
					default -> dive(level, t);
				}
			}
			case LANDSLIDE -> {
				switch (move) {
					case 1 -> slam(level);
					case 2 -> charge(level, t);
					default -> rubble(level, t);
				}
			}
		}
	}

	private void pick(ServerLevel level, LivingEntity t) {
		double d = distanceTo(t);
		boolean sees = hasLineOfSight(t);
		List<Integer> can = new ArrayList<>();
		switch (kind()) {
			case CRYPT_LORD -> {
				if (sees) {
					can.add(1);
				}
				can.add(2);
				CityAttack a = attack();
				if (a != null && a.soldiers(level) < 4) {
					can.add(3);
				}
			}
			case OVERLOAD -> {
				if (sees) {
					can.add(1);
				}
				can.add(2);
				if (!aloft() && d < 9) {
					can.add(3);
					can.add(3);
				}
			}
			case CINDER_QUEEN -> {
				if (sees) {
					can.add(1);
					if (aloft() && d < 24) {
						can.add(3);
					}
				}
				can.add(2);
			}
			case LANDSLIDE -> {
				if (d < 8) {
					can.add(1);
				}
				if (d > 6 && d < 22 && sees) {
					can.add(2);
				}
				if (d > 7 && sees) {
					can.add(3);
				}
				if (can.isEmpty() && d > 12) {
					Vec3 g = ground(level, t.getX(), t.getY(), t.getZ());
					if (g != null) {
						aim = g;
						can.add(LEAP);
					}
				}
			}
		}
		if (!can.isEmpty()) {
			start(can.get(random.nextInt(can.size())));
		}
	}

	private void volley(ServerLevel level, LivingEntity t, int n, double speed, float damage) {
		if (t != null) {
			face(t.position());
		}
		if (moveTicks < 16) {
			setAction(ACTION_CHARGE);
			fx(level, dust(kind().colour, 1.5f), hand().add(0, 0.6 * getScale(), 0), 6, 0.35, 0);
			if (moveTicks == 1) {
				sound(kind() == VillainKind.OVERLOAD ? SoundEvents.BEACON_POWER_SELECT : SoundEvents.EVOKER_PREPARE_ATTACK, 1.2f, kind() == VillainKind.OVERLOAD ? 1.7f : 0.8f);
			}
			return;
		}
		setAction(ACTION_CAST);
		int k = moveTicks - 16;
		if (k % 5 == 0 && k / 5 < n && t != null) {
			swing(InteractionHand.MAIN_HAND, true);
			throwAt(t.getEyePosition().add(random.nextGaussian() * 1.2, random.nextGaussian() * 0.6, random.nextGaussian() * 1.2), speed, 0, 0, damage, t);
			sound(kind() == VillainKind.OVERLOAD ? SoundEvents.FIREWORK_ROCKET_BLAST : SoundEvents.EVOKER_CAST_SPELL, 0.8f, 1.3f);
		}
		if (k > n * 5 + 8) {
			done(60);
		}
	}

	private void hands(ServerLevel level, LivingEntity t) {
		setAction(ACTION_CHARGE);
		if (moveTicks == 1) {
			sound(SoundEvents.EVOKER_PREPARE_SUMMON, 1.3f, 0.6f);
		}
		if (t != null) {
			face(t.position());
			if (moveTicks % 7 == 1 && moveTicks < (second ? 36 : 22)) {
				mark(level, t.getX(), t.getY(), t.getZ(), 2.4, 24, 10);
				mark(level, t.getX() + random.nextGaussian() * 5, t.getY(), t.getZ() + random.nextGaussian() * 5, 2.4, 24, 10);
			}
		}
		if (moveTicks > 46) {
			done(60);
		}
	}

	private void raise(ServerLevel level) {
		setAction(ACTION_CHARGE);
		CityAttack a = attack();
		if (moveTicks == 1) {
			sound(SoundEvents.EVOKER_PREPARE_WOLOLO, 1.4f, 0.6f);
		}
		if (moveTicks == 20 && a != null) {
			for (int i = 0; i < 3; i++) {
				a.reinforce(level, blockPosition());
			}
		}
		if (moveTicks > 32) {
			done(80);
		}
	}

	private void storm(ServerLevel level, LivingEntity t) {
		setAction(ACTION_CHARGE);
		if (moveTicks == 1) {
			sound(SoundEvents.TRIDENT_THUNDER.value(), 1, 0.8f);
		}
		if (t != null && moveTicks % (second ? 5 : 7) == 1 && moveTicks < 44) {
			boolean near = moveTicks % 2 == 1;
			mark(level, t.getX() + (near ? 0 : random.nextGaussian() * 6), t.getY(), t.getZ() + (near ? 0 : random.nextGaussian() * 6), 2.6, 25, 9);
		}
		if (moveTicks > 60) {
			done(60);
		}
	}

	private void pulse(ServerLevel level) {
		if (moveTicks < 18) {
			setAction(ACTION_CHARGE);
			fx(level, ParticleTypes.ELECTRIC_SPARK, position().add(0, 1.5, 0), 10, 0.8, 0.2);
			if (moveTicks == 1) {
				sound(SoundEvents.BEACON_ACTIVATE, 1.2f, 1.8f);
			}
			return;
		}
		setAction(ACTION_SLAM);
		if (moveTicks == 18) {
			sound(SoundEvents.TRIDENT_THUNDER.value(), 1, 1.7f);
			for (int i = 0; i < (second ? 3 : 2); i++) {
				waves.add(new Wave(position(), 12, 10, tickCount + i * 14));
			}
		}
		if (moveTicks > 50) {
			done(50);
		}
	}

	private void fan(ServerLevel level, LivingEntity t) {
		if (t != null) {
			face(t.position());
		}
		if (moveTicks < 16) {
			setAction(ACTION_CHARGE);
			fx(level, ParticleTypes.FLAME, hand().add(0, 0.6, 0), 8, 0.3, 0.02);
			if (moveTicks == 1) {
				sound(SoundEvents.BLAZE_AMBIENT, 1.3f, 0.8f);
			}
			return;
		}
		setAction(ACTION_CAST);
		int k = moveTicks - 16;
		if (k % 12 == 0 && k / 12 < (second ? 3 : 2) && t != null) {
			sound(SoundEvents.BLAZE_SHOOT, 1.2f, 0.9f);
			swing(InteractionHand.MAIN_HAND, true);
			Vec3 to = t.getEyePosition().add(0, -0.5, 0);
			Vec3 d = to.subtract(position()).multiply(1, 0, 1);
			for (int i = -2; i <= 2; i++) {
				Vec3 side = d.yRot(i * 0.24f).subtract(d);
				throwAt(to.add(side), 0.85, 0, 0, 8, null);
			}
		}
		if (k > 40) {
			done(60);
		}
	}

	private void pillars(ServerLevel level, LivingEntity t) {
		setAction(ACTION_CHARGE);
		if (moveTicks == 1) {
			sound(SoundEvents.FIRECHARGE_USE, 1.3f, 0.6f);
			dir = t == null ? getLookAngle() : t.position().subtract(position()).multiply(1, 0, 1).normalize();
			from = t == null ? position() : t.position().subtract(dir.scale(8));
		}
		if (moveTicks % 3 == 0 && moveTicks <= 24) {
			Vec3 p = from.add(dir.scale(moveTicks / 3 * 2.4));
			mark(level, p.x, from.y, p.z, 2.1, 22, 9);
			if (second) {
				Vec3 q = from.add(dir.scale(8)).add(dir.yRot(Mth.HALF_PI).scale(moveTicks / 3 * 2.4 - 10.8));
				mark(level, q.x, from.y, q.z, 2.1, 22, 9);
			}
		}
		if (moveTicks > 50) {
			done(60);
		}
	}

	private void dive(ServerLevel level, LivingEntity t) {
		if (moveTicks < 20) {
			setAction(ACTION_CHARGE);
			if (moveTicks == 1) {
				sound(SoundEvents.BLAZE_BURN, 1.6f, 0.6f);
			}
			if (t != null && moveTicks < 14) {
				face(t.position());
				Vec3 g = ground(level, t.getX(), t.getY(), t.getZ());
				aim = g == null ? t.position() : g;
			}
			if (moveTicks % 3 == 0) {
				ring(level, dust(0xFF7A1E, 1.8f), aim, 3.6);
			}
			return;
		}
		setAction(ACTION_DASH);
		Vec3 d = aim.add(0, 0.4, 0).subtract(position());
		if (moveTicks == 20) {
			sound(SoundEvents.ENDER_DRAGON_SHOOT, 1.2f, 1.2f);
		}
		fx(level, ParticleTypes.FLAME, position().add(0, 1, 0), 16, 0.5, 0.03);
		if (d.length() < 1.6 || moveTicks > 50) {
			setDeltaMovement(0, 0, 0);
			sound(SoundEvents.GENERIC_EXPLODE.value(), 1.2f, 1.1f);
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(3.6, 2, 3.6), this::victim)) {
				strike(e, 11, false);
				e.push(0, 0.6, 0);
				e.hurtMarked = true;
			}
			waves.add(new Wave(position(), 9, 7, tickCount));
			landed = 130;
			sinceLanding = 0;
			end(50);
			return;
		}
		setDeltaMovement(d.normalize().scale(1.15));
	}

	private void slam(ServerLevel level) {
		if (moveTicks < 20) {
			setAction(ACTION_CHARGE);
			if (moveTicks == 1) {
				sound(SoundEvents.RAVAGER_ROAR, 1.2f, 0.7f);
			}
			if (moveTicks % 4 == 0) {
				ring(level, dust(0xE0B070, 2), position(), 5);
			}
			return;
		}
		setAction(ACTION_SLAM);
		if (moveTicks == 20) {
			landing(level, 5, 13);
			waves.add(new Wave(position(), 13, 9, tickCount + 2));
			if (second) {
				waves.add(new Wave(position(), 13, 9, tickCount + 18));
			}
		}
		if (moveTicks > 44) {
			done(55);
		}
	}

	private void landing(ServerLevel level, double r, float damage) {
		sound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.5f, 0.6f);
		sound(SoundEvents.GENERIC_EXPLODE.value(), 0.8f, 0.6f);
		fx(level, new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(blockPosition().below())), position().add(0, 0.3, 0), 120, 2, 0.3);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(r, 1.5, r), e -> victim(e) && e.distanceToSqr(this) < (r + 1) * (r + 1))) {
			strike(e, damage, false);
			Vec3 out = e.position().subtract(position()).multiply(1, 0, 1).normalize();
			e.push(out.x, 0.6, out.z);
			e.hurtMarked = true;
		}
	}

	private void charge(ServerLevel level, LivingEntity t) {
		if (moveTicks < 22) {
			setAction(ACTION_CHARGE);
			if (t != null && moveTicks < 15) {
				face(t.position());
				dir = t.position().subtract(position()).multiply(1, 0, 1).normalize();
			}
			if (moveTicks == 1) {
				sound(SoundEvents.RAVAGER_ROAR, 1.3f, 0.9f);
			}
			if (moveTicks % 4 == 0) {
				for (int i = 2; i < 18; i += 2) {
					fx(level, dust(0xE0B070, 1.6f), position().add(dir.scale(i)).add(0, 0.2, 0), 1, 0.05, 0);
				}
			}
			return;
		}
		setAction(ACTION_DASH);
		if (moveTicks > 44) {
			done(60);
			return;
		}
		if (horizontalCollision && moveTicks > 23) { // right through whatever the City has there
			Vec3 at = position().add(dir.scale(2.2)).add(0, 2, 0);
			int n = CityBlast.breakBlocks(level, at, 2.6);
			broke(n);
			sound(SoundEvents.GENERIC_EXPLODE.value(), 1, 0.8f);
			if (n == 0) {
				done(80); // (somebody's own wall: that one holds)
				return;
			}
		}
		setDeltaMovement(dir.x * 0.9, getDeltaMovement().y, dir.z * 0.9);
		fx(level, ParticleTypes.CLOUD, position().add(0, 0.3, 0), 4, 0.6, 0.02);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.8, 0.3, 0.8), this::victim)) {
			if (hit.add(e.getId())) {
				strike(e, 14, false);
				e.push(dir.x * 1.3, 0.6, dir.z * 1.3);
				e.hurtMarked = true;
			}
		}
	}

	private void rubble(ServerLevel level, LivingEntity t) {
		if (t != null) {
			face(t.position());
		}
		if (moveTicks < 18) {
			setAction(ACTION_CHARGE);
			if (moveTicks == 2) {
				sound(SoundEvents.STONE_BREAK, 2, 0.6f);
			}
			fx(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()), position().add(0, 2.5 * getScale(), 0), 10, 0.5, 0);
			return;
		}
		setAction(ACTION_CAST);
		if ((moveTicks - 18) % 14 == 0 && (moveTicks - 18) / 14 < (second ? 3 : 2) && t != null) {
			swing(InteractionHand.MAIN_HAND, true);
			sound(SoundEvents.PLAYER_ATTACK_STRONG, 1.5f, 0.5f);
			throwAt(t.position().add(t.getDeltaMovement().multiply(6, 0, 6)), 0.9, 0.05, budget() ? 2.2 : 0.01, 12, null);
		}
		if (moveTicks > 60) {
			done(60);
		}
	}

	private boolean budget() {
		CityAttack a = attack();
		return a == null || a.mayBreak();
	}

	/** Tears at a building of the City. */
	private void smash(ServerLevel level) {
		CityAttack a = attack();
		if (moveTicks == 1) {
			BlockPos at = a == null ? null : a.smashTarget(level, position());
			if (at == null) {
				end(20);
				return;
			}
			aim = Vec3.atCenterOf(at);
			sound(SoundEvents.WARDEN_SONIC_CHARGE, 1.4f, 0.9f);
		}
		face(aim);
		if (moveTicks < 26) {
			setAction(ACTION_CHARGE);
			Vec3 at = position().add(0, 2.4 * getScale(), 0);
			fx(level, dust(kind().colour, 1 + moveTicks * 0.11f), at, 5, 0.1 + moveTicks * 0.012, 0);
			if (kind() == VillainKind.CINDER_QUEEN) {
				fx(level, ParticleTypes.FLAME, at, 6, 0.3, 0.02);
			} else if (kind() == VillainKind.OVERLOAD) {
				fx(level, ParticleTypes.ELECTRIC_SPARK, at, 6, 0.5, 0.2);
			}
			return;
		}
		setAction(ACTION_CAST);
		if (moveTicks == 26) {
			swing(InteractionHand.MAIN_HAND, true);
			sound(SoundEvents.WARDEN_SONIC_BOOM, 1, 1.2f);
			throwAt(aim, 1.25, kind().flies ? 0 : 0.04, kind() == VillainKind.LANDSLIDE ? 4 : 3.6, 14, null);
		}
		if (moveTicks > 38) {
			end(20);
		}
	}

	/** Landslide: one great jump. */
	private void leap(ServerLevel level) {
		if (moveTicks < 12) {
			setAction(ACTION_LEAP);
			from = position();
			face(aim);
			if (moveTicks == 1) {
				sound(SoundEvents.RAVAGER_STEP, 2, 0.6f);
			}
			return;
		}
		int all = 26;
		double q = (moveTicks - 12) / (double) all;
		setAction(ACTION_LEAP);
		setNoGravity(true);
		if (q % 0.12 < 0.05) {
			ring(level, dust(0xE0B070, 2), aim, 4.5);
		}
		if (q >= 1) {
			setNoGravity(false);
			setPos(aim);
			setDeltaMovement(Vec3.ZERO);
			setAction(ACTION_SLAM);
			landing(level, 4.5, 13);
			end(45);
			return;
		}
		Vec3 p = from.lerp(aim, q);
		setPos(p.x, p.y + Math.sin(q * Math.PI) * (6 + from.distanceTo(aim) * 0.25), p.z);
		setDeltaMovement(Vec3.ZERO);
	}

	/** To where the plan is (Landslide has no wings). */
	void leapTo(Vec3 to) {
		if (move == 0 || move == SMASH) {
			aim = to;
			start(LEAP);
		}
	}

	private final class Moves extends Goal {
		Moves() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
		}

		@Override
		public boolean canUse() {
			if (move != 0) {
				return true;
			}
			if (!(level() instanceof ServerLevel level) || !fights() || !onGround() && !aloft()) {
				return false;
			}
			CityAttack a = attack();
			smashIn -= 2; // (asked every other tick)
			if (a != null && smashIn <= 0 && a.mayBreak()) {
				smashIn = a.smashEvery();
				CityVillain.this.start(SMASH);
				return true;
			}
			LivingEntity t = getTarget();
			if (cool == 0 && t != null && t.isAlive()) {
				pick(level, t);
			} else if (a != null && !kind().flies && t == null && a.anchor().distanceToSqr(position()) > 26 * 26) {
				Vec3 g = ground(level, a.anchor().x, a.anchor().y, a.anchor().z);
				if (g != null) {
					leapTo(g);
				}
			}
			return move != 0;
		}

		@Override
		public boolean canContinueToUse() {
			return move != 0 && isAlive();
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void tick() {
			if (level() instanceof ServerLevel l) {
				act(l);
			}
		}

		@Override
		public void stop() {
			if (move == LEAP && kind() == VillainKind.LANDSLIDE) {
				setNoGravity(false);
			}
			if (move != 0) {
				end(30);
			}
		}
	}

	@Override
	public void addAdditionalSaveData(CompoundTag t) {
		super.addAdditionalSaveData(t);
		t.putBoolean("Showdown", mode == Mode.SHOWDOWN);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag t) {
		super.readAdditionalSaveData(t);
		mode = t.getBoolean("Showdown") ? Mode.SHOWDOWN : Mode.PLAN;
	}
}
