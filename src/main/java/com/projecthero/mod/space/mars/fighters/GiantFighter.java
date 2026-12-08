package com.projecthero.mod.space.mars.fighters;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.projecthero.mod.entity.BigHitboxes;
import com.projecthero.mod.event.boss.BossThreat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

/**
 * v0.18.2 Mars: Gorehorn and Kharak. They move themselves (no pathfinder, no physics: the ring's floor is flat and they walk round the
 * pillars), {@link FighterPart}s round the posed body are what gets hit, and they pick whoever hurts them most ({@link BossThreat}).
 */
public abstract class GiantFighter extends TrialBeast implements BigHitboxes.Big {
	private record Blow(Entity by, Entity direct, Holder<DamageType> type) {
	}

	/** A ring running out along the floor: jump it. */
	private static final class Wave {
		final Vec3 centre;
		final double reach;
		final float share;
		double radius;
		final Set<Integer> hit = new HashSet<>();

		Wave(Vec3 centre, double from, double reach, float share) {
			this.centre = centre;
			this.radius = from;
			this.reach = reach;
			this.share = share;
		}
	}

	/** One per cell of the model; null where nothing is drawn. */
	private FighterPart[] parts = {};
	private BodyPose pose;
	/** The middle of its trunk, from its feet. */
	private Vec3 core;
	protected final BossThreat threat = new BossThreat(this).range(400).filter(e -> match == null || match.fights(e)).holdWhile(this::busy);
	private final List<Wave> waves = new ArrayList<>();
	/** This tick's attacks, so that one blast reaching ten of its boxes is one hit. */
	private final Map<Blow, Map<Entity, Integer>> blows = new HashMap<>();
	private long blowTick;
	/** The part being hit, while a hit is worked out. */
	@Nullable
	protected String hitBone;
	/** Its feet stay on the floor. */
	protected boolean grounded = true;

	protected GiantFighter(EntityType<? extends GiantFighter> type, Level level) {
		super(type, level);
		noPhysics = true;
		noCulling = true;
		setNoGravity(true);
		setPersistenceRequired();
	}

	abstract BodyRig rig();

	/** The box inside its trunk: half its width, half its height, and its middle's height over the feet. */
	protected abstract double[] trunk();

	protected Set<String> hiddenBones() {
		return Set.of();
	}

	// ---------------------------------------------------------------- vanilla knobs

	@Override
	protected void registerGoals() {
	}

	@Override
	protected BodyRotationControl createBodyControl() {
		return new BodyRotationControl(this) {
			@Override
			public void clientTick() {
			}
		};
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void doPush(Entity e) {
	}

	@Override
	protected void pushEntities() {
	}

	@Override
	public void knockback(double strength, double x, double z) {
	}

	@Override
	public boolean canBeLeashed() {
		return false;
	}

	@Override
	protected boolean canRide(Entity vehicle) {
		return false;
	}

	@Override
	public boolean addEffect(MobEffectInstance effect, Entity source) {
		return false;
	}

	@Override
	public void travel(Vec3 input) {
		setDeltaMovement(Vec3.ZERO);
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double d) {
		return d < 220 * 220;
	}

	@Override
	public AABB getBoundingBoxForCulling() {
		return getDimensions(getPose()).makeBoundingBox(position()).inflate(6);
	}

	/** A box inside the trunk, wherever the pose puts that. */
	@Override
	protected AABB makeBoundingBox() {
		double[] s = trunk();
		Vec3 c = core == null ? position().add(0, s[2], 0) : position().add(core);
		return new AABB(c, c).inflate(s[0], s[1], s[0]);
	}

	// ---------------------------------------------------------------- body

	BodyPose pose() {
		return pose == null ? pose = new BodyPose(this, rig()) : pose;
	}

	@Override
	protected void play(String name) {
		super.play(name);
		boolean hold = false;
		for (String m : moves()) {
			hold |= m.equals("!" + name);
		}
		pose().play(name, hold ? null : resting());
	}

	@Override
	protected void begin(String name) {
		super.begin(name);
		pose().play(resting(), resting());
	}

	@Override
	protected void end() {
		boolean was = busy();
		super.end();
		if (was) {
			pose().play(resting(), resting());
		}
	}

	@Override
	protected void rest(String name) {
		if (!resting().equals(name)) {
			super.rest(name);
			pose().rest(name);
		}
	}

	boolean owns(FighterPart part) {
		for (FighterPart p : parts) {
			if (p == part) {
				return true;
			}
		}
		return false;
	}

	/** Puts its hit-boxes where its body is, and makes (or remakes) any that are missing. */
	private void fit(ServerLevel level) {
		pose().hide(hiddenBones());
		core = pose().spot("chest").subtract(position());
		setBoundingBox(makeBoundingBox());
		int n = rig().cells().size();
		if (parts.length != n) {
			parts = new FighterPart[n];
		}
		for (int i = 0; i < n; i++) {
			AABB box = pose().box(i);
			FighterPart p = parts[i];
			if (box == null) {
				if (p != null) {
					parts[i] = null;
					p.discard();
				}
			} else if (p == null || p.isRemoved() || !p.isAlive()) {
				parts[i] = new FighterPart(this, box);
				parts[i].bone = rig().cells().get(i).bone();
				parts[i].invulnerableTime = invulnerableTime;
				if (p != null) {
					p.discard();
				}
				level.addFreshEntity(parts[i]);
			} else {
				p.fit(box);
			}
		}
	}

	/** For the tests: hold this moment of a clip, hit-boxes and all. */
	public void hold(ServerLevel level, String clip, float share) {
		pose().set(clip, rig().clips().get(clip).length() * share);
		fit(level);
	}

	public Set<String> clips() {
		return rig().clips().keySet();
	}

	public Map<String, List<Vec3>> skin() {
		return pose().skin();
	}

	public List<FighterPart> parts() {
		List<FighterPart> out = new ArrayList<>();
		for (FighterPart p : parts) {
			if (p != null) {
				out.add(p);
			}
		}
		return out;
	}

	// ---------------------------------------------------------------- being hit

	boolean hurtPart(FighterPart part, DamageSource source, float amount) {
		return hit(part, source, amount);
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		return source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) ? super.hurt(source, amount) : hit(this, source, amount);
	}

	/** Nothing hurts it now (its entrance, a fall, its death). */
	protected boolean untouchable() {
		return false;
	}

	/** The same attack reaching yet another of its boxes? Only a box hit more often than any other so far this tick is a new hit. */
	private boolean again(Entity box, DamageSource source) {
		if (blowTick != level().getGameTime()) {
			blowTick = level().getGameTime();
			blows.clear();
		}
		Map<Entity, Integer> seen = blows.computeIfAbsent(new Blow(source.getEntity(), source.getDirectEntity(), source.typeHolder()), k -> new HashMap<>());
		int most = seen.values().stream().mapToInt(i -> i).max().orElse(0);
		return seen.merge(box, 1, Integer::sum) <= most;
	}

	private boolean hit(Entity box, DamageSource source, float amount) {
		if (level().isClientSide || untouchable() || source.getEntity() == this || source.getEntity() == null && source.getDirectEntity() == null) {
			return false;
		}
		boolean again = again(box, source);
		int keep = invulnerableTime;
		if (again) {
			if (source.is(DamageTypeTags.BYPASSES_COOLDOWN)) {
				return false;
			}
			for (FighterPart p : parts()) {
				keep = Math.max(keep, p.invulnerableTime);
			}
			invulnerableTime = 20; // vanilla's rule for a second hit: only what is stronger than the first counts
		} else {
			// an attack that clears the hurt time of what it hit clears the whole body's
			for (FighterPart p : parts()) {
				if (p.invulnerableTime < invulnerableTime - 2) {
					invulnerableTime = p.invulnerableTime;
				}
			}
		}
		hitBone = box instanceof FighterPart p ? p.bone : null;
		boolean done = super.hurt(source, amount);
		hitBone = null;
		if (again) {
			invulnerableTime = keep;
		}
		for (FighterPart p : parts()) {
			p.invulnerableTime = invulnerableTime;
		}
		return done;
	}

	@Override
	protected void actuallyHurt(DamageSource source, float amount) {
		super.actuallyHurt(source, amount);
		threat.record(source, amount);
	}

	@Override
	public void remove(RemovalReason reason) {
		for (FighterPart p : parts()) {
			p.discard();
		}
		parts = new FighterPart[0];
		super.remove(reason);
	}

	// ---------------------------------------------------------------- tick

	@Override
	public void tick() {
		super.tick();
		yBodyRot = yHeadRot = getYRot();
		if (level() instanceof ServerLevel level && !isRemoved()) {
			pose().tick();
			fit(level);
			ripple(level);
		}
	}

	@Override
	protected void customServerAiStep() {
		threat.tick();
		super.customServerAiStep();
	}

	/** The floor here. */
	protected double floor() {
		if (match != null) {
			return match.arena().centre().getY();
		}
		BlockPos.MutableBlockPos m = blockPosition().mutable().move(0, 3, 0);
		for (int i = 0; i < 24; i++, m.move(0, -1, 0)) {
			if (!level().getBlockState(m).getCollisionShape(level(), m).isEmpty()) {
				return m.getY() + 1;
			}
		}
		return getY();
	}

	/** Slides over the floor. Keeps inside the ring and goes round the pillars; false if something stopped it. */
	protected boolean slide(Vec3 step, double girth) {
		Vec3 to = position().add(step.x, 0, step.z);
		boolean free = true;
		if (match != null) {
			Vec3 c = match.arena().centre().getBottomCenter(), d = to.subtract(c).multiply(1, 0, 1);
			double edge = match.arena().floorRadius() - girth;
			if (d.length() > edge && !marching()) {
				to = c.add(d.normalize().scale(Math.max(edge, Math.min(d.length(), position().subtract(c).horizontalDistance()) - 0.1)));
				free = false;
			}
			var h = match.arena().hazards();
			int id = h.pillarAt(new Vec3(to.x, floor() + 1, to.z), girth);
			Vec3 top = id < 0 ? null : h.pillarTop(id);
			if (top != null) {
				Vec3 away = to.subtract(top).multiply(1, 0, 1), side = new Vec3(-away.z, 0, away.x).normalize();
				if (side.dot(step) < 0) {
					side = side.scale(-1);
				}
				to = position().add(side.scale(step.horizontalDistance())).add(away.normalize().scale(0.08));
				free = false;
			}
		}
		setPos(to.x, grounded ? floor() : getY(), to.z);
		return free;
	}

	/** Walks toward a spot: turns at most {@code turn} degrees, then goes the way it faces. */
	protected void stride(Vec3 to, double speed, float turn, double girth) {
		face(to, turn);
		slide(facing().scale(Math.min(speed * Mth.clamp(ahead(to), 0, 1), flat(to))), girth);
	}

	protected void wave(Vec3 at, double from, double reach, float share) {
		waves.add(new Wave(new Vec3(at.x, floor(), at.z), from, reach, share));
	}

	private void ripple(ServerLevel level) {
		for (var it = waves.iterator(); it.hasNext();) {
			Wave w = it.next();
			w.radius += 0.8;
			if (w.radius > w.reach || !isAlive()) {
				it.remove();
				continue;
			}
			int n = (int) (w.radius * 3.2);
			for (int i = 0; i < n; i++) {
				double a = Math.PI * 2 * i / n;
				Vec3 at = w.centre.add(Math.cos(a) * w.radius, 0, Math.sin(a) * w.radius);
				dust(level, at, 2, 0.2, 0.25);
				if (i % 4 == 0) {
					far(level, ParticleTypes.CLOUD, at.add(0, 0.3, 0), 1, 0.1, 0.1, 0.1, 0.02);
				}
			}
			for (LivingEntity v : victims(new AABB(w.centre, w.centre).inflate(w.radius + 3, 2, w.radius + 3))) {
				double d = v.position().subtract(w.centre).horizontalDistance(), half = v.getBbWidth() / 2;
				if (v.getY() - w.centre.y < 0.9 && d + half > w.radius - 0.9 && d - half < w.radius + 0.5 && w.hit.add(v.getId())) {
					strike(v, w.share, 0.5, 0.42, v.position().subtract(w.centre));
				}
			}
		}
	}

	/** Hits everyone whose box comes within {@code reach} of a spot (a hammer's head, a fist). */
	protected List<LivingEntity> blow(Vec3 at, double reach, float share, double push, double lift) {
		List<LivingEntity> out = new ArrayList<>();
		for (LivingEntity v : victims(new AABB(at, at).inflate(reach))) {
			AABB b = v.getBoundingBox();
			Vec3 near = new Vec3(Mth.clamp(at.x, b.minX, b.maxX), Mth.clamp(at.y, b.minY, b.maxY), Mth.clamp(at.z, b.minZ, b.maxZ));
			if (near.distanceTo(at) <= reach && strike(v, share, push, lift)) {
				out.add(v);
			}
		}
		return out;
	}
}
