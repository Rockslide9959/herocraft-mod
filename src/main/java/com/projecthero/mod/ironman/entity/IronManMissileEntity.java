package com.projecthero.mod.ironman.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A single Iron Man missile-type projectile: flies mostly straight with mild homing toward the
 * nearest hostile, and on impact makes its own small no-block-damage explosion. Never destroys
 * terrain (uses {@link Level.ExplosionInteraction#NONE}).
 *
 * <p>Shared by two abilities that differ only in payload: Micro-Missiles (spec "changes 8", several
 * fired at once, {@code 8} direct / {@code 4} splash) and the Mark 1/2 Rocket ("changes 12", one
 * fired, {@code 15} direct -- see {@link #withDamage}).
 */
public class IronManMissileEntity extends AbstractHurtingProjectile {
	private int life;
	private float directDamage = 8.0f;
	private float splashDamage = 4.0f;
	private boolean homing = false; // "changes 14": rockets / micro-missiles fly where they were aimed
	private float blastRadius = 1.4f;
	/** v0.11.13: the Mark 1/2 Rocket opts into this -- Micro-Missiles never does. */
	private boolean breaksBlocks = false;
	/** v0.14.21 round two: the entity a Homing Missiles volley locked on to (not saved -- a reload falls back to nearest-hostile homing). */
	private int lockedTargetId = -1;
	// v0.16.1 comic kit: the Mark 1 Cluster Rocket (splits into bomblets), the Mark 7 Vacuum Micro-missiles (pull
	// everything near the blast in), the Hydro Torpedo (keeps its speed underwater). Not saved -- a reloaded one is a
	// plain missile.
	private int clusterCount;
	private float clusterDamage;
	private boolean vacuum;
	/** v0.16.7 (user) Era II stage 3: the Mk IX Firestorm -- the blast sets everything it splashes burning. Not saved. */
	private boolean incendiary;
	private boolean torpedo;
	/** v0.16.7 Era I (user): the Mk IV Hydro torpedo drops out of the air (it only runs straight in water). */
	private boolean sinksOnLand;
	/**
	 * v0.17.7 (user) Mk I Arm Rocket: an exact blast -- no vanilla explosion and no falloff: the creature it strikes takes only
	 * {@code directDamage}, everything else within {@code blastRadius} of the impact takes exactly {@code splashDamage}. Never
	 * breaks blocks. Not saved.
	 */
	private boolean exactBlast;
	/** v0.17.7 (user) Mk VI Mini Rockets: the exact blast without the terrain blast. Not saved. */
	private boolean noTerrain;
	/** v0.17.7 (user) Mk VI Mini Rockets: the direct hit ignores the target's hurt cooldown (a volley can land 4 on one). Not saved. */
	private boolean ignoreIframes;
	private LivingEntity struck;
	/** Where it really struck (vanilla calls onHit before the tick's move, up to a step short of the target). Not saved. */
	private Vec3 impact;
	/** v0.15.12: Ultron's missiles (the Heavy's barrage, the Sentry's missile rain) are drawn with a red tint and trail. */
	private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> DATA_RED = net.minecraft.network.syncher.SynchedEntityData
			.defineId(IronManMissileEntity.class, net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);

	public IronManMissileEntity(EntityType<? extends IronManMissileEntity> type, Level level) {
		super(type, level);
	}

	public IronManMissileEntity(Level level, LivingEntity owner, Vec3 movement) {
		super(IronManEntityTypes.MISSILE, owner, movement, level);
	}

	/** Set once, right after {@link #IronManMissileEntity(Level, LivingEntity, Vec3)}, before spawning. */
	@Override
	protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_RED, false);
	}

	/** v0.15.12: an Ultron missile -- red tint, red trail. */
	public IronManMissileEntity withRedTint() {
		entityData.set(DATA_RED, true);
		return this;
	}

	public boolean isRedTinted() {
		return entityData.get(DATA_RED);
	}

	public IronManMissileEntity withDamage(float direct, float splash) {
		this.directDamage = direct;
		this.splashDamage = splash;
		return this;
	}

	/** Give this missile mild in-flight homing toward the nearest hostile (off by default -- "changes 14"). */
	public IronManMissileEntity withHoming() {
		this.homing = true;
		return this;
	}

	/**
	 * v0.14.21 round two (Homing Missiles): steer hard onto this specific entity while it lives. Implies
	 * {@link #withHoming()}; once it is gone the missile falls back to the nearest hostile.
	 */
	public IronManMissileEntity withTarget(LivingEntity target) {
		this.homing = true;
		this.lockedTargetId = target == null ? -1 : target.getId();
		return this;
	}

	/** The locked target, if it still exists and lives. */
	/** v0.14.27: the direct-hit damage (for tests / tooling). */
	public float directDamage() {
		return directDamage;
	}

	public LivingEntity lockedTarget() {
		return lockedTargetId >= 0 && level().getEntity(lockedTargetId) instanceof LivingEntity le && le.isAlive() ? le : null;
	}

	/** v0.18.12: fired from a worn suit: what it picks by itself in flight follows the wearer's {@code IronManTargetFilter}. */
	public IronManMissileEntity withFilter() {
		this.filtered = true;
		return this;
	}

	private boolean filtered;

	public boolean isHoming() {
		return homing;
	}

	/** v0.16.1: on impact, throw out {@code count} bomblets of {@code damage} each (the Mark 1 Cluster Rocket). */
	public IronManMissileEntity withCluster(int count, float damage) {
		this.clusterCount = count;
		this.clusterDamage = damage;
		return this;
	}

	/** v0.16.1: the blast first sucks everything within a few blocks into it (Mark 7 Vacuum Micro-missiles). */
	public IronManMissileEntity withVacuum() {
		this.vacuum = true;
		return this;
	}

	/** v0.16.7 (user) Era II stage 3: an incendiary warhead (the Mk IX Firestorm) -- the splash sets things burning 6 s. */
	public IronManMissileEntity withIncendiary() {
		this.incendiary = true;
		return this;
	}

	/** v0.16.1: a torpedo -- no water drag, a bubble trail (the Hydro armour). */
	public IronManMissileEntity withTorpedo() {
		this.torpedo = true;
		return this;
	}

	/** v0.16.7 Era I (user): out of the water this torpedo falls (gravity), in water it runs straight. */
	public IronManMissileEntity withSinking() {
		this.sinksOnLand = true;
		return this;
	}

	public boolean isTorpedo() {
		return torpedo;
	}

	public int clusterCount() {
		return clusterCount;
	}

	@Override
	protected float getLiquidInertia() {
		return torpedo ? 0.99f : super.getLiquidInertia();
	}

	/** v0.17.7 (user) Mk I Arm Rocket: the exact direct / splash blast (see {@link #exactBlast}). */
	public IronManMissileEntity withExactBlast() {
		this.exactBlast = true;
		return this;
	}

	/** v0.18.11: one of a swarm. A small flash instead of a big cloud, so ten of them do not hide the fight. */
	public IronManMissileEntity withSmallFlash() {
		this.smallFlash = true;
		return this;
	}

	private boolean smallFlash;

	/** v0.17.7 (user) Mk VI Mini Rockets: never break blocks, even with an exact blast. */
	public IronManMissileEntity withoutTerrain() {
		this.noTerrain = true;
		return this;
	}

	/** v0.17.7 (user) Mk VI Mini Rockets: the direct hit lands through the target's hurt cooldown. */
	public IronManMissileEntity ignoringIframes() {
		this.ignoreIframes = true;
		return this;
	}

	/** Set the blast size of the on-impact AoE explosion (default 1.4). */
	public IronManMissileEntity withBlastRadius(float radius) {
		this.blastRadius = radius;
		return this;
	}

	/**
	 * "changes 14"'s class javadoc used to promise this entity type "never destroys terrain" -- v0.11.13,
	 * explicit user request, gives the Mark 1/2 Rocket an opt-in exception: a TNT-style block-breaking
	 * blast, still respecting {@code HeroConfig.abilityTerrainDamage} like every other terrain effect in
	 * the mod (see {@link #detonate}). Every other caller of this entity (Micro-Missiles) leaves this off.
	 */
	public IronManMissileEntity withBreaksBlocks() {
		this.breaksBlocks = true;
		return this;
	}

	@Override
	protected boolean shouldBurn() {
		return false;
	}

	@Override
	protected float getInertia() {
		return 0.98f;
	}

	@Override
	public void tick() {
		Vec3 before = position();
		super.tick();
		if (!level().isClientSide() && isAlive() && contactFuse(before)) {
			return;
		}
		if (level().isClientSide()) {
			level().addParticle(ParticleTypes.SMOKE, getX(), getY(), getZ(), 0, 0, 0);
			level().addParticle(ParticleTypes.FLAME, getX(), getY(), getZ(), 0, 0, 0);
			return;
		}
		if (sinksOnLand && !isInWater() && life > 3) {
			setDeltaMovement(getDeltaMovement().add(0, -0.04, 0)); // v0.16.7 Era I: a torpedo on land drops
			hurtMarked = true;
		}
		if (++life > 100) {
			detonate();
			return;
		}
		// mild homing toward the nearest hostile within 12 blocks -- only when explicitly enabled
		// ("changes 14": rockets and micro-missiles are dumb-fire, they hit where they were aimed).
		if (homing) {
			LivingEntity locked = lockedTarget();
			LivingEntity target = locked != null ? locked : nearestTarget();
			if (target != null) {
				Vec3 want = target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(position()).normalize();
				// a locked missile turns hard (and keeps its pace up) after a short 4-tick fan-out
				double turn = locked != null ? (life < 4 ? 0.1 : 0.35) : 0.15;
				double speed = locked != null ? Math.max(1.1, getDeltaMovement().length()) : getDeltaMovement().length();
				Vec3 v = getDeltaMovement().normalize().scale(1.0 - turn).add(want.scale(turn)).normalize()
						.scale(speed);
				setDeltaMovement(v);
			}
		}
		((ServerLevel) level()).sendParticles(torpedo && isInWater() ? ParticleTypes.BUBBLE : ParticleTypes.SMOKE, getX(), getY(), getZ(), 2,
				0.02, 0.02, 0.02, 0.0);
		if (isRedTinted()) {
			((ServerLevel) level()).sendParticles(com.projecthero.mod.ultron.UltronFx.RED, getX(), getY(), getZ(), 1, 0.03, 0.03, 0.03, 0.0);
		}
	}

	/**
	 * v0.15.3, explicit user request: a rocket / missile explodes on <b>contact with a creature</b>, not only on blocks.
	 * Vanilla's swept hit test misses a target the missile starts inside (a point-blank shot spawns it a block in front
	 * of the shoulder -- inside anything standing there) and can slip past a thin box at speed, so after every move the
	 * missile also checks the whole stretch it just flew (and where it is now), with a little margin, for anything it may
	 * hit ({@link #canHitEntity}: {@code HeroTargets} rules -- never the shooter, a squadmate, a pet, the shooter's suit
	 * parts / pod / drone). The nearest one along the path takes the direct hit and the usual blast goes off there.
	 */
	private boolean contactFuse(Vec3 from) {
		Vec3 to = position();
		AABB sweep = getBoundingBox().minmax(getBoundingBox().move(from.subtract(to))).inflate(FUSE_MARGIN);
		LivingEntity best = null;
		double bestSq = Double.MAX_VALUE;
		for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, sweep, this::canHitEntity)) {
			AABB box = e.getBoundingBox().inflate(FUSE_MARGIN);
			boolean touched = box.intersects(getBoundingBox()) || box.contains(from) || box.clip(from, to).isPresent();
			double d = e.distanceToSqr(from);
			if (touched && d < bestSq) {
				bestSq = d;
				best = e;
			}
		}
		if (best == null) {
			return false;
		}
		onHitEntity(new EntityHitResult(best, to));
		return true;
	}

	/** v0.15.3: how close (blocks) a missile must pass a creature's box to set off on it. */
	public static final double FUSE_MARGIN = 0.3;

	private LivingEntity nearestTarget() {
		LivingEntity best = null;
		double bestSq = 144.0;
		for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(12.0),
				this::canHomeOn)) {
			double d = e.distanceToSqr(this);
			if (d < bestSq) {
				bestSq = d;
				best = e;
			}
		}
		return best;
	}

	/**
	 * The same "who counts as an enemy" rule the rest of the mod's abilities use
	 * ({@code AbilityHelpers.enemiesAround}): never the shooter, never an armour stand, and never
	 * another player unless server PvP <em>and</em> the mod's own ability-PvP switch are both on.
	 *
	 * <p>The missile used to home onto -- and blow up -- literally any living thing, which meant a
	 * volley fired on a peaceful server would steer itself into the nearest bystander. The launch-time
	 * target list already respected this rule; only the in-flight homing and the blast did not.
	 */
	private boolean canTargetLiving(LivingEntity e) {
		// v0.14.20: the shared rule 1 (HeroTargets#canHarm) for what it hits and what its blast catches
		return com.projecthero.mod.combat.HeroTargets.canHarm(getOwner(), e);
	}

	/** v0.14.20: the in-flight homing picks only threats (rule 2, HeroTargets#isHostile). */
	private boolean canHomeOn(LivingEntity e) {
		if (filtered && getOwner() instanceof net.minecraft.world.entity.player.Player p) {
			return com.projecthero.mod.ironman.IronManTargetFilter.picks(p, e);
		}
		return com.projecthero.mod.combat.HeroTargets.isHostile(getOwner(), e);
	}

	@Override
	protected void onHitEntity(EntityHitResult hit) {
		super.onHitEntity(hit);
		if (!level().isClientSide() && hit.getEntity() instanceof LivingEntity le && canTargetLiving(le)) {
			struck = le;
			// the point of its box nearest the rocket = where the blast goes off
			AABB b = le.getBoundingBox();
			impact = new Vec3(net.minecraft.util.Mth.clamp(getX(), b.minX, b.maxX), net.minecraft.util.Mth.clamp(getY(), b.minY, b.maxY),
					net.minecraft.util.Mth.clamp(getZ(), b.minZ, b.maxZ));
			if (ignoreIframes) {
				le.invulnerableTime = 0;
			}
			le.hurt(damageSources().mobProjectile(this, getOwner() instanceof LivingEntity o ? o : null), directDamage);
		}
		detonate();
	}

	@Override
	protected void onHitBlock(net.minecraft.world.phys.BlockHitResult hit) {
		super.onHitBlock(hit);
		if (impact == null) {
			impact = hit.getLocation();
		}
		detonate();
	}

	@Override
	protected void onHit(HitResult hit) {
		if (hit.getType() != HitResult.Type.MISS) {
			super.onHit(hit);
		}
	}

	private void detonate() {
		if (level().isClientSide() || !isAlive()) {
			return;
		}
		ServerLevel level = (ServerLevel) level();
		if (exactBlast) {
			exactDetonate(level);
			return;
		}
		if (vacuum) {
			// v0.16.1: the vacuum warhead drags everything nearby into the blast first
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(5.0), this::canTargetLiving)) {
				Vec3 to = position().subtract(e.position());
				double len = Math.max(0.5, to.length());
				e.setDeltaMovement(to.scale(Math.min(1.2, len * 0.35) / len).add(0, 0.15, 0));
				e.hurtMarked = true;
			}
			level.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY(), getZ(), 30, 1.5, 1.5, 1.5, 0.3);
		}
		if (clusterCount > 0 && getOwner() instanceof LivingEntity owner) {
			// v0.16.1: the cluster rocket breaks into bomblets that scatter and go off where they land
			for (int i = 0; i < clusterCount; i++) {
				double a = Math.PI * 2 * i / clusterCount + random.nextDouble() * 0.6;
				Vec3 dir = new Vec3(Math.cos(a) * 0.5, -0.3, Math.sin(a) * 0.5); // sprayed down and out around the impact
				IronManMissileEntity b = new IronManMissileEntity(level, owner, dir).withDamage(clusterDamage, clusterDamage * 0.7f)
						.withBlastRadius(1.4f);
				b.setPos(getX(), getY() + 1.6, getZ());
				level.addFreshEntity(b);
			}
		}
		Level.ExplosionInteraction interaction = breaksBlocks && com.projecthero.mod.hero.power.AbilityHelpers.canGrief()
				? Level.ExplosionInteraction.MOB : Level.ExplosionInteraction.NONE;
		level.explode(this, getX(), getY(), getZ(), blastRadius, interaction);
		level.sendParticles(ParticleTypes.EXPLOSION, getX(), getY(), getZ(), 1, 0, 0, 0, 0);
		com.projecthero.mod.ironman.IronManSounds.playAt(level, getX(), getY(), getZ(), com.projecthero.mod.ironman.IronManSounds.MISSILE_IMPACT, 1.0f, 1.0f);
		// AoE splash damage, scaled with the blast size, falling off toward the edge
		double aoe = blastRadius + 1.0;
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class,
				new AABB(getX() - aoe, getY() - aoe, getZ() - aoe, getX() + aoe, getY() + aoe, getZ() + aoe),
				this::canTargetLiving)) {
			double dist = Math.sqrt(e.distanceToSqr(getX(), getY(), getZ()));
			float falloff = (float) Math.max(0.25, 1.0 - dist / (aoe + 1.0));
			e.hurt(damageSources().explosion(this, getOwner() instanceof LivingEntity o ? o : null), splashDamage * falloff);
			if (incendiary && e != getOwner()) {
				e.setRemainingFireTicks(Math.max(e.getRemainingFireTicks(), 120));
			}
		}
		if (incendiary) {
			level.sendParticles(ParticleTypes.FLAME, getX(), getY(), getZ(), 24, 0.8, 0.5, 0.8, 0.06);
			level.sendParticles(ParticleTypes.LAVA, getX(), getY(), getZ(), 5, 0.5, 0.3, 0.5, 0.0);
		}
		discard();
	}

	/**
	 * v0.17.7 (user) Mk I Arm Rocket: the exact blast -- {@code splashDamage} to everything but the creature it struck within
	 * {@code blastRadius} of the impact (shoved away a little), an explosion's look and sound, no vanilla explosion (so no
	 * block damage and no extra hurt).
	 */
	private void exactDetonate(ServerLevel level) {
		if (impact != null) {
			setPos(impact.x, impact.y, impact.z);
		}
		double r = blastRadius;
		LivingEntity owner = getOwner() instanceof LivingEntity o ? o : null;
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(r + 1.0), this::canTargetLiving)) {
			if (e == struck || e == owner) {
				continue;
			}
			Vec3 c = e.position().add(0, e.getBbHeight() * 0.5, 0);
			if (c.distanceTo(position()) > r) {
				continue;
			}
			int inv = e.invulnerableTime;
			e.invulnerableTime = 0;
			if (!e.hurt(damageSources().explosion(this, owner), splashDamage)) {
				e.invulnerableTime = inv;
			}
			Vec3 away = c.subtract(position());
			Vec3 flat = new Vec3(away.x, 0, away.z);
			flat = flat.lengthSqr() < 1.0e-4 ? Vec3.ZERO : flat.normalize();
			e.setDeltaMovement(e.getDeltaMovement().add(flat.scale(0.5)).add(0, 0.25, 0));
			e.hurtMarked = true;
		}
		if (!noTerrain) {
			breakBlocksExactly(level, owner);
		}
		if (smallFlash) {
			level.sendParticles(ParticleTypes.EXPLOSION, getX(), getY(), getZ(), 1, 0, 0, 0, 0);
			level.sendParticles(ParticleTypes.FLAME, getX(), getY(), getZ(), 8, 0.2, 0.2, 0.2, 0.08);
			com.projecthero.mod.ironman.IronManSounds.playAt(level, getX(), getY(), getZ(), com.projecthero.mod.ironman.IronManSounds.MISSILE_IMPACT, 0.6f, 1.2f);
			discard();
			return;
		}
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY(), getZ(), 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.FLAME, getX(), getY(), getZ(), 24, 0.6, 0.4, 0.6, 0.08);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY(), getZ(), 16, 0.8, 0.5, 0.8, 0.03);
		level.sendParticles(ParticleTypes.LAVA, getX(), getY(), getZ(), 4, 0.4, 0.3, 0.4, 0.0);
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.1f, 1.15f);
		com.projecthero.mod.ironman.IronManSounds.playAt(level, getX(), getY(), getZ(), com.projecthero.mod.ironman.IronManSounds.MISSILE_IMPACT,
				1.0f, 0.9f);
		discard();
	}

	/**
	 * v0.17.7 round 4 (user: "make the rocket destroy blocks"): the Arm Rocket's terrain blast, power
	 * {@link #EXACT_BLOCK_POWER} (TNT is 4, a creeper 3), dropping blocks like any mob explosion. It is a second, vanilla
	 * explosion that only breaks blocks -- {@link #BLOCKS_ONLY} deals no damage and no knockback to anything (items lying
	 * there survive too), so the exact 16 / 8 above stays exact. Off when terrain damage is off in the mod config
	 * ({@code AbilityHelpers.canGrief}) and, through {@link Level.ExplosionInteraction#MOB}, when the {@code mobGriefing}
	 * gamerule is off; blocks inside the server's spawn protection (for a player who could not build there) are kept.
	 */
	private void breakBlocksExactly(ServerLevel level, LivingEntity owner) {
		if (!com.projecthero.mod.hero.power.AbilityHelpers.canGrief()
				|| !level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING)) {
			return;
		}
		net.minecraft.world.level.ExplosionDamageCalculator calc = owner instanceof net.minecraft.server.level.ServerPlayer sp
				&& sp.getServer() != null ? new BlocksOnly(sp) : BLOCKS_ONLY;
		level.explode(this, null, calc, getX(), getY(), getZ(), EXACT_BLOCK_POWER, false, Level.ExplosionInteraction.MOB,
				ParticleTypes.EXPLOSION, ParticleTypes.EXPLOSION_EMITTER, SoundEvents.GENERIC_EXPLODE);
	}

	/** v0.17.7 round 4: the Arm Rocket's block-breaking power (the exact damage is separate). */
	public static final float EXACT_BLOCK_POWER = 2.2f;

	/** An explosion that only breaks blocks: no damage, no knockback. */
	private static class BlocksOnly extends net.minecraft.world.level.ExplosionDamageCalculator {
		private final net.minecraft.server.level.ServerPlayer builder;

		BlocksOnly(net.minecraft.server.level.ServerPlayer builder) {
			this.builder = builder;
		}

		@Override
		public boolean shouldDamageEntity(net.minecraft.world.level.Explosion explosion, net.minecraft.world.entity.Entity entity) {
			return false;
		}

		@Override
		public float getKnockbackMultiplier(net.minecraft.world.entity.Entity entity) {
			return 0f;
		}

		@Override
		public boolean shouldBlockExplode(net.minecraft.world.level.Explosion explosion, net.minecraft.world.level.BlockGetter getter,
				net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state, float power) {
			if (builder != null && getter instanceof ServerLevel sl && builder.getServer() != null
					&& builder.getServer().isUnderSpawnProtection(sl, pos, builder)) {
				return false;
			}
			return super.shouldBlockExplode(explosion, getter, pos, state, power);
		}
	}

	private static final BlocksOnly BLOCKS_ONLY = new BlocksOnly(null);

	@Override
	protected boolean canHitEntity(net.minecraft.world.entity.Entity entity) {
		// v0.15.3: never on the shooter's own Iron Man hardware (suit pieces flying in, the delivery pod, the drone)
		if (entity instanceof IronManSuitPartEntity || entity instanceof IronManDeliveryPodEntity
				|| entity instanceof com.projecthero.mod.ironman.drone.IronManDroneEntity || entity instanceof IronManMissileEntity) {
			return false;
		}
		// v0.15.12: Ultron's missiles pass through his own robots
		if (getOwner() instanceof com.projecthero.mod.ultron.entity.UltronRobot && entity instanceof com.projecthero.mod.ultron.entity.UltronRobot) {
			return false;
		}
		return super.canHitEntity(entity)
				&& (!(entity instanceof LivingEntity le) || canTargetLiving(le));
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		if (tag.contains("DirectDamage")) {
			directDamage = tag.getFloat("DirectDamage");
		}
		if (tag.contains("SplashDamage")) {
			splashDamage = tag.getFloat("SplashDamage");
		}
		homing = tag.getBoolean("Homing");
		if (tag.contains("BlastRadius")) {
			blastRadius = tag.getFloat("BlastRadius");
		}
		breaksBlocks = tag.getBoolean("BreaksBlocks");
		entityData.set(DATA_RED, tag.getBoolean("UltronRed"));
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putFloat("DirectDamage", directDamage);
		tag.putFloat("SplashDamage", splashDamage);
		tag.putBoolean("Homing", homing);
		tag.putFloat("BlastRadius", blastRadius);
		tag.putBoolean("BreaksBlocks", breaksBlocks);
		tag.putBoolean("UltronRed", isRedTinted());
	}
}
