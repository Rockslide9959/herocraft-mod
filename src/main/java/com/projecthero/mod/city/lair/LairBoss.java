package com.projecthero.mod.city.lair;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.joml.Vector3f;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.crime.CrimeConfig;
import com.projecthero.mod.event.boss.BossThreat;
import com.projecthero.mod.syndicate.SyndicateEntityTypes;
import com.projecthero.mod.syndicate.SyndicateGunfire;
import com.projecthero.mod.syndicate.entity.SyndicateCriminal;
import com.projecthero.mod.syndicate.entity.SyndicateGunman;
import com.projecthero.mod.syndicate.entity.SyndicateSkin;
import com.projecthero.mod.syndicate.entity.SyndicateThug;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.ChatFormatting;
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
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * City v2 part 6: who runs a hidden base. Four villains in player skins, each with moves of their own; every one of the big moves
 * shows first where it will land. Shared {@link BossThreat} table: they go for whoever hurts them most and switch.
 *
 * <ul>
 * <li><b>Commander Varga</b> (warehouse): arm cannon, ground slam, steel charge; calls his men twice.</li>
 * <li><b>Doctor Vex</b> (laboratory): acid flasks, a ring of current to jump over, slips away when cornered; the serum at half health.</li>
 * <li><b>Gutter King</b> (sewers, metro): pipe sweep, a cloud of gas, vermin, and he digs himself behind you.</li>
 * <li><b>Madame Onyx</b> (cellar, penthouse): twin pistols, smoke, a dagger dash; calls her bodyguards.</li>
 * </ul>
 */
public final class LairBoss extends SyndicateCriminal {
	public enum Kind {
		VARGA(SyndicateSkin.SUB_PEN_COMMANDER, 420, 1.25, 0.27, BossEvent.BossBarColor.RED),
		VEX(SyndicateSkin.DOCTOR_VEX, 360, 1.06, 0.27, BossEvent.BossBarColor.GREEN),
		GUTTER(SyndicateSkin.GUTTER_KING, 380, 1.3, 0.26, BossEvent.BossBarColor.YELLOW),
		ONYX(SyndicateSkin.MADAME_ONYX, 340, 1.04, 0.31, BossEvent.BossBarColor.PURPLE);

		public final SyndicateSkin skin;
		final double health;
		final double scale;
		final double speed;
		final BossEvent.BossBarColor colour;

		Kind(SyndicateSkin skin, double health, double scale, double speed, BossEvent.BossBarColor colour) {
			this.skin = skin;
			this.health = health;
			this.scale = scale;
			this.speed = speed;
			this.colour = colour;
		}

		public String key() {
			return name().toLowerCase(java.util.Locale.ROOT);
		}

		public Component title() {
			return Component.translatable("entity.projecthero.lair_boss." + key());
		}
	}

	/** What the model shows. */
	public static final byte ACTION_RAISE = 2, ACTION_DASH = 3, ACTION_THROW = 4, ACTION_SWEEP = 5, ACTION_CANNON = 6, ACTION_TWIN = 7, ACTION_DIG = 8;

	public static final EntityType<LairBoss> TYPE = Registry.register(BuiltInRegistries.ENTITY_TYPE, ResourceKey.create(Registries.ENTITY_TYPE, ProjectHeroMod.id("lair_boss")),
			EntityType.Builder.<LairBoss>of(LairBoss::new, MobCategory.MONSTER).sized(0.6f, 1.8f).eyeHeight(1.62f).clientTrackingRange(10).fireImmune().build("lair_boss"));

	private final BossThreat threat = new BossThreat(this).range(40).filter(e -> !(e instanceof AbstractVillager)).holdWhile(() -> this.move != 0);
	private final ServerBossEvent bar = new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
	private BlockPos home;
	/** 1 to 4: the four moves of a kind, in the order of its list above. */
	private int move;
	private int moveTicks;
	private final int[] wait = {0, 50, 80, 110, 60};
	private int called;
	private boolean second;
	private int hitsClose;
	private Vec3 aim = Vec3.ZERO;
	private Vec3 dir = Vec3.ZERO;
	private final Set<Integer> hit = new HashSet<>();
	private final List<Pool> pools = new ArrayList<>();

	private record Pool(Vec3 at, int from, int until, ParticleOptions dust, boolean gas) {
	}

	public LairBoss(EntityType<? extends LairBoss> type, Level level) {
		super(type, level);
		this.xpReward = 150;
		setPersistenceRequired();
	}

	static void initialize() {
		FabricDefaultAttributeRegistry.register(TYPE, Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 400).add(Attributes.MOVEMENT_SPEED, 0.28).add(Attributes.ATTACK_DAMAGE, 9).add(Attributes.ARMOR, 10)
				.add(Attributes.ARMOR_TOUGHNESS, 4).add(Attributes.KNOCKBACK_RESISTANCE, 0.85).add(Attributes.FOLLOW_RANGE, 40).add(Attributes.STEP_HEIGHT, 1).add(Attributes.SCALE, 1.1));
	}


	public Kind kind() {
		SyndicateSkin s = skin();
		for (Kind k : Kind.values()) {
			if (k.skin == s) {
				return k;
			}
		}
		return Kind.VARGA;
	}

	/** Who this is. Sets everything that goes with it. */
	public void setKind(Kind k) {
		setSkin(k.skin);
		getAttribute(Attributes.MAX_HEALTH).setBaseValue(k.health * Math.max(0.05, CrimeConfig.bases().bossHealth));
		getAttribute(Attributes.SCALE).setBaseValue(k.scale);
		getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(k.speed);
		setHealth(getMaxHealth());
		switch (k) {
			case GUTTER -> arm(new ItemStack(Items.LIGHTNING_ROD)); // a length of pipe
			case ONYX -> {
				arm(new ItemStack(SyndicateGunman.Kind.PISTOL.gun()));
				setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(SyndicateGunman.Kind.PISTOL.gun()));
				setDropChance(EquipmentSlot.OFFHAND, 0);
			}
			case VEX -> arm(new ItemStack(Items.EXPERIENCE_BOTTLE));
			default -> {
			}
		}
	}

	/** More of them, more to do: called once the players are counted. */
	public void forPlayers(int n) {
		getAttribute(Attributes.MAX_HEALTH).setBaseValue(getAttributeBaseValue(Attributes.MAX_HEALTH) * (1 + 0.4 * Math.max(0, n - 1)));
		setHealth(getMaxHealth());
	}

	void home(BlockPos at) {
		home = at;
	}

	public BossThreat threat() {
		return threat;
	}

	public int move() {
		return move;
	}

	@Override
	protected SyndicateSkin defaultSkin() {
		return SyndicateSkin.SUB_PEN_COMMANDER;
	}

	@Override
	protected Component getTypeName() {
		return kind().title();
	}

	@Override
	protected void registerGoals() {
		super.registerGoals();
		targetSelector.removeAllGoals(g -> g instanceof HurtByTargetGoal); // the threat table picks
	}

	@Override
	protected void registerCombatGoals() {
		goalSelector.addGoal(1, new Moves());
		goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.15, true));
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (move == 4 && kind() == Kind.GUTTER && moveTicks < 24 && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return false; // under the floor
		}
		boolean hurt = super.hurt(source, amount);
		if (hurt && level() instanceof ServerLevel) {
			threat.record(source, amount);
			if (source.getEntity() != null && source.getEntity().distanceToSqr(this) < 16) {
				hitsClose++;
			}
		}
		return hurt;
	}

	@Override
	public boolean isInvulnerableTo(DamageSource s) {
		return s.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL) || super.isInvulnerableTo(s);
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		threat.tick();
		for (int i = 1; i < wait.length; i++) {
			wait[i] = Math.max(0, wait[i] - (second ? 3 : 2));
		}
		pools(level);
		float left = getHealth() / getMaxHealth();
		if (!second && left < 0.5f) {
			secondWind(level);
		}
		if (called < 2 && left < (called == 0 ? 0.7f : 0.35f)) {
			called++;
			call(level);
		}
		bar.setProgress(Mth.clamp(left, 0, 1));
		if (tickCount % 10 == 0) {
			bar.setName(second ? Component.translatable("entity.projecthero.lair_boss.second", getTypeName()) : getTypeName());
			bar.setColor(kind().colour);
			for (ServerPlayer p : level.players()) {
				if (p.distanceToSqr(this) < 36 * 36 && Math.abs(p.getY() - getY()) < 10) {
					bar.addPlayer(p);
				} else {
					bar.removePlayer(p);
				}
			}
		}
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
	}

	// ---------------------------------------------------------------- half way

	private void secondWind(ServerLevel level) {
		second = true;
		getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(kind().speed * 1.15);
		if (kind() == Kind.VEX) { // the serum: he grows
			getAttribute(Attributes.SCALE).setBaseValue(1.5);
			getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(12);
			setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
			level.sendParticles(ParticleTypes.ITEM_SLIME, getX(), getY() + 1.2, getZ(), 80, 0.6, 0.9, 0.6, 0.1);
			sound(SoundEvents.WITCH_DRINK, 1.5f, 0.6f);
			sound(SoundEvents.RAVAGER_ROAR, 1.3f, 1.2f);
		} else {
			sound(SoundEvents.PILLAGER_CELEBRATE, 1.6f, 0.6f);
			level.sendParticles(ParticleTypes.ANGRY_VILLAGER, getX(), getEyeY() + 0.4, getZ(), 8, 0.5, 0.3, 0.5, 0);
		}
	}

	/** His own come running. (They are no guards of the base: they don't count.) */
	private void call(ServerLevel level) {
		Kind k = kind();
		sound(SoundEvents.PILLAGER_CELEBRATE, 2, 0.7f);
		if (k == Kind.VEX) {
			return; // he works alone
		}
		for (int i = 0; i < 2; i++) {
			BlockPos at = free(level, home == null ? blockPosition() : home, 5);
			Mob m;
			if (k == Kind.ONYX) {
				SyndicateGunman g = SyndicateEntityTypes.GUNMAN.create(level);
				g.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
				g.finalizeSpawn(level, level.getCurrentDifficultyAt(at), net.minecraft.world.entity.MobSpawnType.EVENT, null);
				g.setKind(SyndicateGunman.Kind.PISTOL);
				g.setSkin(SyndicateSkin.LAIR_GUARD);
				m = g;
			} else {
				SyndicateThug t = SyndicateEntityTypes.THUG.create(level);
				t.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
				t.finalizeSpawn(level, level.getCurrentDifficultyAt(at), net.minecraft.world.entity.MobSpawnType.EVENT, null);
				t.setSkin(k == Kind.GUTTER ? SyndicateSkin.CITY_ROBBER : SyndicateSkin.LAIR_GUARD);
				m = t;
			}
			m.setTarget(getTarget());
			Lairs.reinforce(level, this, m);
			level.addFreshEntity(m);
			level.sendParticles(ParticleTypes.POOF, m.getX(), m.getY() + 0.8, m.getZ(), 12, 0.3, 0.6, 0.3, 0.02);
		}
	}

	private BlockPos free(ServerLevel level, BlockPos around, int r) {
		for (int i = 0; i < 40; i++) {
			BlockPos p = around.offset(random.nextInt(2 * r + 1) - r, 0, random.nextInt(2 * r + 1) - r);
			if (level.getBlockState(p).getCollisionShape(level, p).isEmpty() && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty() && !level.getBlockState(p.below()).getCollisionShape(level, p.below()).isEmpty()) {
				return p;
			}
		}
		return blockPosition();
	}

	// ---------------------------------------------------------------- the moves

	private boolean victim(LivingEntity e) {
		return e != this && e.isAlive() && !(e instanceof SyndicateCriminal) && !(e instanceof AbstractVillager) && !(e instanceof Silverfish) && !(e instanceof Player p && (p.isCreative() || p.isSpectator()));
	}

	private List<LivingEntity> victims(double r) {
		return level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(r, 2, r), e -> victim(e) && e.distanceToSqr(this) < r * r);
	}

	private void sound(SoundEvent s, float volume, float pitch) {
		level().playSound(null, getX(), getY(), getZ(), s, SoundSource.HOSTILE, volume, pitch);
	}

	private void throwBack(LivingEntity e, double out, double up) {
		Vec3 d = e.position().subtract(position()).multiply(1, 0, 1).normalize();
		e.push(d.x * out, up, d.z * out);
		e.hurtMarked = true;
	}

	/** Starts a move (also for the tests). */
	public void start(int m) {
		move = m;
		moveTicks = 0;
		hit.clear();
		getNavigation().stop();
	}

	private void end(int ticks) {
		wait[move] = ticks * 2;
		for (int i = 1; i < wait.length; i++) {
			wait[i] = Math.max(wait[i], 50);
		}
		move = 0;
		setAction(ACTION_NONE);
		setInvisible(false);
	}

	private void pick(LivingEntity t) {
		double d = distanceTo(t);
		boolean sees = hasLineOfSight(t);
		List<Integer> can = new ArrayList<>();
		switch (kind()) {
			case VARGA -> {
				add(can, 1, d > 4 && sees);
				add(can, 2, d < 5);
				add(can, 3, d > 4 && d < 15 && sees);
			}
			case VEX -> {
				add(can, 1, d > 3 && sees);
				add(can, 2, d < 8);
				add(can, 3, hitsClose >= 5 && !second);
			}
			case GUTTER -> {
				add(can, 1, d < 4.5);
				add(can, 2, d < 12 && sees);
				add(can, 3, true);
				add(can, 4, d > 5);
			}
			case ONYX -> {
				add(can, 1, sees && d > 3);
				add(can, 2, d < 4 && hitsClose >= 4);
				add(can, 3, d > 3 && d < 14 && sees);
			}
		}
		if (!can.isEmpty()) {
			start(can.get(random.nextInt(can.size())));
		}
	}

	private void add(List<Integer> can, int m, boolean if_) {
		if (if_ && wait[m] <= 0) {
			can.add(m);
		}
	}

	private void act(ServerLevel level) {
		moveTicks++;
		LivingEntity t = getTarget();
		getNavigation().stop();
		if (t == null && moveTicks == 1) {
			end(40);
			return;
		}
		switch (kind()) {
			case VARGA -> {
				switch (move) {
					case 1 -> cannon(level, t);
					case 2 -> slam(level);
					default -> dash(level, t, 2, 11, 0.95);
				}
			}
			case VEX -> {
				switch (move) {
					case 1 -> flasks(level, t);
					case 2 -> ring(level);
					default -> slip(level);
				}
			}
			case GUTTER -> {
				switch (move) {
					case 1 -> sweep(level);
					case 2 -> gas(level, t);
					case 3 -> vermin(level, t);
					default -> dig(level, t);
				}
			}
			case ONYX -> {
				switch (move) {
					case 1 -> twin(level, t);
					case 2 -> smoke(level);
					default -> dash(level, t, 3, 8, 1.15);
				}
			}
		}
	}

	private void face(LivingEntity t) {
		if (t != null) {
			getLookControl().setLookAt(t, 40, 40);
			Vec3 d = t.position().subtract(position());
			setYRot((float) (Math.atan2(-d.x, d.z) * Mth.RAD_TO_DEG));
			setYBodyRot(getYRot());
		}
	}

	private static DustParticleOptions dust(int colour, float size) {
		Vector3f c = Vec3.fromRGB24(colour).toVector3f();
		return new DustParticleOptions(c, size);
	}

	/** Varga: a red line shows where the shot will go; it stands still for the last third of a second. */
	private void cannon(ServerLevel level, LivingEntity t) {
		setAction(ACTION_CANNON);
		if (moveTicks <= 20 && t != null) {
			face(t);
			aim = t.getEyePosition().add(0, -0.4, 0);
		}
		Vec3 from = getEyePosition().add(getLookAngle().scale(0.7)).add(0, -0.35, 0);
		Vec3 end = SyndicateGunfire.laserEnd(this, aim);
		if (moveTicks < 27) {
			if (moveTicks == 1) {
				sound(SoundEvents.BEACON_ACTIVATE, 1.4f, 1.7f);
			}
			Vec3 d = end.subtract(from);
			for (double q = 0; q < 1; q += 0.6 / Math.max(1, d.length())) {
				level.sendParticles(dust(moveTicks > 20 ? 0xFFD24A : 0xFF2A1A, moveTicks > 20 ? 0.9f : 0.5f), from.x + d.x * q, from.y + d.y * q, from.z + d.z * q, 1, 0, 0, 0, 0);
			}
		} else if (moveTicks == 27) {
			sound(SoundEvents.GENERIC_EXPLODE.value(), 1.2f, 1.5f);
			sound(SoundEvents.FIRECHARGE_USE, 1.4f, 0.7f);
			Vec3 d = end.subtract(from);
			for (double q = 0; q < 1; q += 0.4 / Math.max(1, d.length())) {
				level.sendParticles(ParticleTypes.FLAME, from.x + d.x * q, from.y + d.y * q, from.z + d.z * q, 1, 0.04, 0.04, 0.04, 0.01);
			}
			level.sendParticles(ParticleTypes.EXPLOSION, end.x, end.y, end.z, 3, 0.4, 0.4, 0.4, 0);
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, end).inflate(2.5), this::victim)) {
				boolean through = e.getBoundingBox().inflate(0.35).clip(from, end).isPresent();
				if (through || e.distanceToSqr(end) < 2.3 * 2.3) {
					e.hurt(damageSources().mobAttack(this), through ? 14 : 8);
					throwBack(e, 0.8, 0.35);
				}
			}
		} else if (moveTicks > 38) {
			end(70);
		}
	}

	private void slam(ServerLevel level) {
		int up = 22;
		double r = 6;
		setAction(moveTicks < up ? ACTION_RAISE : ACTION_SWEEP);
		if (moveTicks < up && moveTicks % 4 == 1) {
			circle(level, dust(0xFF5A1A, 1.1f), r);
			sound(SoundEvents.RAVAGER_STEP, 1.2f, 0.6f);
		} else if (moveTicks == up) {
			sound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.6f, 0.8f);
			BlockParticleOption b = new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(blockPosition().below()));
			for (int k = 1; k <= r; k++) {
				circle(level, b, k);
			}
			for (LivingEntity e : victims(r)) {
				if (e.onGround()) {
					e.hurt(damageSources().mobAttack(this), 12);
					throwBack(e, 0.7, 0.8);
				}
			}
		} else if (moveTicks > up + 14) {
			end(120);
		}
	}

	private void circle(ServerLevel level, ParticleOptions p, double r) {
		int n = (int) (r * 7);
		for (int i = 0; i < n; i++) {
			double a = Math.PI * 2 * i / n;
			level.sendParticles(p, getX() + Math.cos(a) * r, getY() + 0.12, getZ() + Math.sin(a) * r, 1, 0, 0.02, 0, 0);
		}
	}

	/** Varga's charge and Onyx's dagger dash: a line on the floor first, then along it, some times over. */
	private void dash(ServerLevel level, LivingEntity t, int times, int windup, double speed) {
		int one = windup + 11;
		int c = (moveTicks - 1) % one;
		int nr = (moveTicks - 1) / one;
		if (nr >= times + (second ? 1 : 0)) {
			end(130);
			return;
		}
		if (c == 0) {
			Vec3 d = t == null ? getLookAngle() : t.position().subtract(position());
			dir = new Vec3(d.x, 0, d.z).normalize();
			hit.clear();
			sound(kind() == Kind.ONYX ? SoundEvents.TRIDENT_RETURN : SoundEvents.RAVAGER_ROAR, 1.1f, 1.4f);
		}
		setYRot((float) (Math.atan2(-dir.x, dir.z) * Mth.RAD_TO_DEG));
		setYBodyRot(getYRot());
		if (c < windup) {
			setAction(ACTION_AIM);
			setDeltaMovement(0, getDeltaMovement().y, 0);
			for (double q = 1; q < 9; q += 0.7) {
				level.sendParticles(dust(kind() == Kind.ONYX ? 0xB45CFF : 0xFF5A1A, 0.8f), getX() + dir.x * q, getY() + 0.1, getZ() + dir.z * q, 1, 0, 0, 0, 0);
			}
			return;
		}
		setAction(ACTION_DASH);
		boolean stop = horizontalCollision && c > windup + 1;
		setDeltaMovement(stop ? 0 : dir.x * speed, getDeltaMovement().y, stop ? 0 : dir.z * speed);
		level.sendParticles(kind() == Kind.ONYX ? ParticleTypes.WITCH : ParticleTypes.CLOUD, getX(), getY() + 0.6, getZ(), 3, 0.2, 0.4, 0.2, 0.01);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.7, 0.2, 0.7), this::victim)) {
			if (hit.add(e.getId())) {
				e.hurt(damageSources().mobAttack(this), kind() == Kind.ONYX ? 7 : 11);
				if (kind() == Kind.ONYX) {
					e.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 0), this);
				} else {
					throwBack(e, 1.1, 0.45);
				}
				sound(SoundEvents.PLAYER_ATTACK_STRONG, 1.3f, 0.7f);
			}
		}
	}

	private void flasks(ServerLevel level, LivingEntity t) {
		setAction(ACTION_THROW);
		face(t);
		int every = second ? 7 : 10;
		if (t != null && moveTicks % every == 0 && moveTicks <= every * 3) {
			Vec3 to = t.position().add(t.getDeltaMovement().multiply(1, 0, 1).scale(8)).add(random.nextGaussian() * 0.8, 0, random.nextGaussian() * 0.8);
			swing(InteractionHand.MAIN_HAND, true);
			sound(SoundEvents.WITCH_THROW, 1.2f, 0.8f);
			Vec3 a = getEyePosition();
			for (int i = 0; i <= 14; i++) {
				double q = i / 14.0;
				level.sendParticles(ParticleTypes.ITEM_SLIME, Mth.lerp(q, a.x, to.x), Mth.lerp(q, a.y, to.y) + Math.sin(q * Math.PI) * 2, Mth.lerp(q, a.z, to.z), 1, 0, 0, 0, 0);
			}
			pools.add(new Pool(new Vec3(to.x, getY(), to.z), tickCount + 14, tickCount + 114, dust(0x5CF03A, 1.3f), false));
		}
		if (moveTicks > every * 3 + 10) {
			end(100);
		}
	}

	/** Pools of acid and clouds of gas: a ring shows where, half a second later they bite. */
	private void pools(ServerLevel level) {
		pools.removeIf(p -> tickCount > p.until);
		for (Pool p : pools) {
			double r = p.gas ? 3 : 2.2;
			if (tickCount < p.from) {
				if (tickCount % 3 == 0) {
					for (int i = 0; i < 14; i++) {
						double a = Math.PI * 2 * i / 14;
						level.sendParticles(p.dust, p.at.x + Math.cos(a) * r, p.at.y + 0.1, p.at.z + Math.sin(a) * r, 1, 0, 0, 0, 0);
					}
				}
				continue;
			}
			if (tickCount == p.from) {
				level.playSound(null, p.at.x, p.at.y, p.at.z, p.gas ? SoundEvents.PUFFER_FISH_BLOW_OUT : SoundEvents.SPLASH_POTION_BREAK, SoundSource.HOSTILE, 1.1f, 0.8f);
			}
			if (tickCount % 2 == 0) {
				level.sendParticles(p.dust, p.at.x, p.at.y + (p.gas ? 0.8 : 0.1), p.at.z, p.gas ? 12 : 8, r / 2, p.gas ? 0.5 : 0.03, r / 2, 0);
			}
			if (tickCount % 10 == 0) {
				for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(p.at, p.at).inflate(r, 1.6, r), this::victim)) {
					if (e.position().multiply(1, 0, 1).distanceToSqr(p.at.multiply(1, 0, 1)) < r * r) {
						e.hurt(damageSources().indirectMagic(this, this), p.gas ? 2 : 3.5f);
						e.addEffect(new MobEffectInstance(p.gas ? MobEffects.POISON : MobEffects.MOVEMENT_SLOWDOWN, 50, 0), this);
					}
				}
			}
		}
	}

	/** Vex: a ring of current runs out over the floor. Jump. */
	private void ring(ServerLevel level) {
		if (moveTicks < 16) {
			setAction(ACTION_RAISE);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 1.4, getZ(), 6, 0.6, 0.8, 0.6, 0.1);
			if (moveTicks == 1) {
				sound(SoundEvents.BEACON_POWER_SELECT, 1.3f, 1.8f);
			}
			return;
		}
		setAction(ACTION_SWEEP);
		int rings = second ? 2 : 1;
		int k = moveTicks - 16;
		if (k >= 26 + (rings - 1) * 14) {
			end(120);
			return;
		}
		for (int i = 0; i < rings; i++) {
			int q = k - i * 14;
			if (q < 0 || q >= 26) {
				continue;
			}
			double r = 1 + q * 0.4;
			if (q == 0) {
				sound(SoundEvents.TRIDENT_THUNDER.value(), 0.6f, 1.9f);
				hit.clear();
			}
			circle(level, ParticleTypes.ELECTRIC_SPARK, r);
			for (LivingEntity e : victims(r + 0.6)) {
				double d = Math.hypot(e.getX() - getX(), e.getZ() - getZ());
				if (d > r - 0.7 && e.getY() < getY() + 0.45 && hit.add(e.getId())) {
					e.hurt(damageSources().indirectMagic(this, this), 9);
					e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 2), this);
				}
			}
		}
	}

	/** Vex: gone in a cloud, and over there. */
	private void slip(ServerLevel level) {
		if (moveTicks == 1) {
			hitsClose = 0;
			level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1, getZ(), 40, 0.5, 0.8, 0.5, 0.02);
			sound(SoundEvents.ENDERMAN_TELEPORT, 1, 1.3f);
			BlockPos best = null;
			for (int i = 0; i < 12; i++) {
				BlockPos p = free(level, home == null ? blockPosition() : home, 7);
				if (best == null || p.distSqr(blockPosition()) > best.distSqr(blockPosition())) {
					best = p;
				}
			}
			teleportTo(best.getX() + 0.5, best.getY(), best.getZ() + 0.5);
			level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1, getZ(), 40, 0.5, 0.8, 0.5, 0.02);
		} else if (moveTicks > 8) {
			end(140);
		}
	}

	private void sweep(ServerLevel level) {
		int up = 14;
		if (moveTicks < up) {
			setAction(ACTION_THROW);
			face(getTarget());
			dir = getLookAngle().multiply(1, 0, 1).normalize();
			if (moveTicks % 4 == 1) {
				arc(level, dust(0xF2A93B, 1));
			}
			return;
		}
		setAction(ACTION_SWEEP);
		if (moveTicks == up || second && moveTicks == up + 10) {
			sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.4f, 0.6f);
			swing(InteractionHand.MAIN_HAND, true);
			arc(level, ParticleTypes.SWEEP_ATTACK);
			for (LivingEntity e : victims(4.6)) {
				Vec3 to = e.position().subtract(position()).multiply(1, 0, 1).normalize();
				if (to.dot(dir) > 0.1) {
					e.hurt(damageSources().mobAttack(this), 11);
					throwBack(e, 1.2, 0.4);
				}
			}
		}
		if (moveTicks > up + 20) {
			end(70);
		}
	}

	private void arc(ServerLevel level, ParticleOptions p) {
		double a = Math.atan2(dir.z, dir.x);
		for (int i = -8; i <= 8; i++) {
			double b = a + i * 0.17;
			level.sendParticles(p, getX() + Math.cos(b) * 4, getY() + 0.7, getZ() + Math.sin(b) * 4, 1, 0, 0, 0, 0);
		}
	}

	private void gas(ServerLevel level, LivingEntity t) {
		setAction(ACTION_THROW);
		face(t);
		if (moveTicks == 10 && t != null) {
			sound(SoundEvents.PUFFER_FISH_BLOW_UP, 1.3f, 0.6f);
			for (int i = 0; i < (second ? 3 : 2); i++) {
				Vec3 at = i == 0 ? t.position() : t.position().add(random.nextGaussian() * 3.5, 0, random.nextGaussian() * 3.5);
				pools.add(new Pool(new Vec3(at.x, getY(), at.z), tickCount + 15, tickCount + 135, dust(0xB8C832, 1.6f), true));
			}
		}
		if (moveTicks > 22) {
			end(130);
		}
	}

	private void vermin(ServerLevel level, LivingEntity t) {
		setAction(ACTION_RAISE);
		if (moveTicks == 1) {
			sound(SoundEvents.SILVERFISH_AMBIENT, 2, 0.6f);
		}
		if (moveTicks == 14) {
			long there = level.getEntitiesOfClass(Silverfish.class, getBoundingBox().inflate(24)).size();
			for (int i = 0; i < 4 - Math.min(4, there); i++) {
				Silverfish s = EntityType.SILVERFISH.create(level);
				BlockPos at = free(level, blockPosition(), 3);
				s.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, random.nextFloat() * 360, 0);
				s.setTarget(t);
				Lairs.reinforce(level, this, s);
				level.addFreshEntity(s);
			}
			level.sendParticles(ParticleTypes.SNEEZE, getX(), getY() + 0.4, getZ(), 30, 1.5, 0.3, 1.5, 0.02);
		}
		if (moveTicks > 24) {
			end(260);
		}
	}

	/** Gutter King: into the floor here, out of it behind you. The floor moves where he comes up. */
	private void dig(ServerLevel level, LivingEntity t) {
		BlockParticleOption b = new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(blockPosition().below()));
		if (moveTicks < 8) {
			setAction(ACTION_DIG);
			level.sendParticles(b, getX(), getY() + 0.2, getZ(), 14, 0.4, 0.2, 0.4, 0.1);
			if (moveTicks == 1) {
				sound(SoundEvents.WARDEN_DIG, 1, 1.4f);
			}
		} else if (moveTicks == 8) {
			setInvisible(true);
			if (t != null) {
				Vec3 back = t.position().subtract(t.getLookAngle().multiply(1, 0, 1).normalize().scale(1.8));
				BlockPos p = BlockPos.containing(back.x, getY() + 0.1, back.z);
				boolean ok = level.getBlockState(p).getCollisionShape(level, p).isEmpty() && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty();
				aim = ok ? new Vec3(back.x, getY(), back.z) : new Vec3(t.getX(), getY(), t.getZ());
				teleportTo(aim.x, aim.y, aim.z);
			}
		} else if (moveTicks < 24) {
			setDeltaMovement(0, 0, 0);
			level.sendParticles(b, getX(), getY() + 0.15, getZ(), 12, 0.6, 0.1, 0.6, 0.1);
			if (moveTicks % 3 == 0) {
				circle(level, dust(0xF2A93B, 1), 2.4);
			}
		} else if (moveTicks == 24) {
			setInvisible(false);
			setAction(ACTION_RAISE);
			sound(SoundEvents.WARDEN_EMERGE, 1, 1.6f);
			sound(SoundEvents.MACE_SMASH_GROUND, 1.2f, 0.8f);
			level.sendParticles(b, getX(), getY() + 0.3, getZ(), 70, 0.9, 0.5, 0.9, 0.2);
			for (LivingEntity e : victims(2.6)) {
				e.hurt(damageSources().mobAttack(this), 12);
				throwBack(e, 0.4, 0.95);
			}
		} else if (moveTicks > 36) {
			end(170);
		}
	}

	private void twin(ServerLevel level, LivingEntity t) {
		setAction(ACTION_TWIN);
		face(t);
		if (moveTicks == 1) {
			sound(SoundEvents.CROSSBOW_LOADING_END.value(), 1.2f, 1.4f);
		}
		if (moveTicks > 12 && moveTicks % 3 == 0 && t != null) {
			SyndicateGunfire.fire(level, this, t.getEyePosition().add(0, -0.4, 0), 30, 3, 0.05, 1, SyndicateGunfire.Report.PISTOL);
			level().broadcastEntityEvent(this, EVENT_GUNSHOT);
		}
		if (moveTicks > (second ? 40 : 31)) {
			end(80);
		}
	}

	private void smoke(ServerLevel level) {
		if (moveTicks == 1) {
			hitsClose = 0;
			sound(SoundEvents.FIREWORK_ROCKET_BLAST, 1.4f, 0.6f);
			level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getY() + 1, getZ(), 90, 1.6, 0.8, 1.6, 0.02);
			for (LivingEntity e : victims(5)) {
				e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 50, 0), this);
			}
			BlockPos p = blockPosition();
			for (int i = 0; i < 12; i++) {
				BlockPos q = free(level, home == null ? blockPosition() : home, 7);
				p = q.distSqr(blockPosition()) > p.distSqr(blockPosition()) ? q : p;
			}
			teleportTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
		} else if (moveTicks > 10) {
			end(160);
			wait[1] = 0; // and shoots out of it
		}
	}

	private final class Moves extends Goal {
		Moves() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
		}

		@Override
		public boolean canUse() {
			LivingEntity t = getTarget();
			if (move == 0 && t != null && t.isAlive() && onGround()) {
				pick(t);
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
			if (move != 0) {
				end(40);
			}
		}
	}

	@Override
	public void addAdditionalSaveData(CompoundTag t) {
		super.addAdditionalSaveData(t);
		t.putString("Boss", kind().key());
	}

	@Override
	public void readAdditionalSaveData(CompoundTag t) {
		super.readAdditionalSaveData(t);
		for (Kind k : Kind.values()) {
			if (k.key().equals(t.getString("Boss"))) {
				float h = getHealth();
				setKind(k);
				setHealth(Math.min(h, getMaxHealth()));
			}
		}
	}

	/** Said when they are beaten. */
	static Component lastWords(Kind k) {
		return Component.translatable("event.projecthero.lair.words." + k.key()).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC);
	}
}
