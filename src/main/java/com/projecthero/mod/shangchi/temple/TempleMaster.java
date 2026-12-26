package com.projecthero.mod.shangchi.temple;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.joml.Vector3f;

import com.projecthero.mod.shangchi.ShangAnim;
import com.projecthero.mod.shangchi.ShangChi;
import com.projecthero.mod.shangchi.ShangTable;
import com.projecthero.mod.shangchi.item.TenRingsItem;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Shang-Chi: the <b>Temple Master</b>, who keeps the Ten Rings. He waits in the middle of his courtyard. Right-click: he tells the
 * rules; again: the fight. He only takes on who already has the kung fu ({@link ShangChi#hasPower}). Beaten, he gives the rings to the one
 * who asked for the fight and rests for {@link #REST} ticks.
 *
 * <p>Four phases, a quarter of his health each, and each makes another place of the court ({@link #PHASE}, begun at {@link #since}):
 * <ol><li>the whip, the ring shield, and rings that roll through the court like wheels;
 * <li>the rings tear up the floor round the middle ({@link CourtBlock}): six slabs of it ride round over the pit on a ring each;
 * <li>the floor is back, and a storm of eight rings closes in and opens again, with two arms of lightning sweeping the ground or bolts from above;
 * <li>stones rise out of the ground, he goes up into the air and gathers the energy ball, and the dragon comes down on whoever is not behind a stone.
 * Then he is spent for a while.</ol>
 * Everything is announced before it hurts ({@link #court}: what the client draws), and where things are is worked out from the game time alone, the
 * same on both sides.
 */
public class TempleMaster extends KungFuFoe {
	public static final double HEALTH = 440, COURT = 15.5;
	/** One blow takes at most this much off him. */
	public static final float MOST = 20f;
	public static final int REST = 24000, PHASES = 4;
	private static final float[] COMBO = { 7, 8, 9, 13 };
	private static final float PALM = 16, LEAP = 12, THROWN = 10, SHOT = 7, WHIP = 11, WHEEL = 10, PIT = 6, WALL = 6, SWEEP = 8, BOLT = 12, DRAGON = 24;
	public static final int SHOT_FLY = 8, SHOT_BACK = 9;
	public static final double SHOT_RANGE = 15;
	/** Ticks: between two phases; a lane or a mark is shown before it is struck; a wheel's way; a hop. */
	public static final int CHANGE_TICKS = 64, LANE_WARN = 26, LANE_ROLL = 34, MARK_WARN = 24, HOP = 14, HOP_WARN = 10, WHIP_WARN = 14;
	public static final double LANE = 30, WHEEL_R = 1.15, WHIP_REACH = 6.8;
	/** Phase 2: the hole's inner and outer edge, and the slabs in it. */
	public static final double INNER = 4.3, OUTER = 9.3, SLAB_R = 6.8, SLAB_HALF = 1.5;
	public static final int SLABS = 6, DEEP = 3;
	/** Phase 4: rising, gathering, and the dragon out of his hands. */
	public static final int UP = 14, GATHER = 34, AIMED = 84, FLIES = AIMED + 22, DOWN = FLIES + 34;
	public static final double HIGH = 5.5;

	private static final EntityDataAccessor<Boolean> GAVE = SynchedEntityData.defineId(TempleMaster.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Vector3f> AIM = SynchedEntityData.defineId(TempleMaster.class, EntityDataSerializers.VECTOR3);
	private static final EntityDataAccessor<BlockPos> PEDESTAL = SynchedEntityData.defineId(TempleMaster.class, EntityDataSerializers.BLOCK_POS);
	private static final EntityDataAccessor<BlockPos> MIDDLE = SynchedEntityData.defineId(TempleMaster.class, EntityDataSerializers.BLOCK_POS);
	private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(TempleMaster.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> SINCE = SynchedEntityData.defineId(TempleMaster.class, EntityDataSerializers.INT);
	/** What is about to happen: "Lanes" and "Marks" ({@code T} game time, {@code X Y Z}, {@code U W} the way), "Dragon". */
	private static final EntityDataAccessor<CompoundTag> OMENS = SynchedEntityData.defineId(TempleMaster.class, EntityDataSerializers.COMPOUND_TAG);

	private enum Act {
		NONE, COMBO, PALM, LEAP, COUNTER, SHOTS, WHIP, CHANGE, DRAGON, SPENT
	}

	/** Everyone who is in a fight: whose slabs are underfoot. A list for each side: an entity and its copy on the client are equal (the same id). */
	private static final Set<TempleMaster> HERE = ConcurrentHashMap.newKeySet(), CLIENT = ConcurrentHashMap.newKeySet();

	private final Map<UUID, Long> told = new HashMap<>();
	private final Map<UUID, Integer> burnt = new HashMap<>(), fallen = new HashMap<>();
	private final Set<BlockPos> changed = new HashSet<>();
	private Act act = Act.NONE, before = Act.NONE;
	private int actTick, step, stepAt, pause, counterCd, leapCd, palmCd, shotCd, whipCd, laneCd, dragonCd, slab = -1;
	private boolean wind, strikes;
	private Vec3 line = Vec3.ZERO, hopFrom = Vec3.ZERO, hopTo = Vec3.ZERO;
	/** Client: when he took the rings, and whatever the renderer keeps of them. */
	public double ringsSeen = -1;
	public Object rings;

	public TempleMaster(EntityType<? extends TempleMaster> type, Level level) {
		super(type, level, BossEvent.BossBarColor.RED);
	}

	public static void clearSessionState() {
		HERE.clear();
		CLIENT.clear();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, HEALTH).add(Attributes.ARMOR, 6).add(Attributes.ATTACK_DAMAGE, 6)
				.add(Attributes.MOVEMENT_SPEED, 0.32).add(Attributes.KNOCKBACK_RESISTANCE, 0.9).add(Attributes.FOLLOW_RANGE, 40)
				.add(Attributes.STEP_HEIGHT, 1.0).add(Attributes.SAFE_FALL_DISTANCE, 1000);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		super.defineSynchedData(b);
		b.define(GAVE, false).define(AIM, new Vector3f()).define(PEDESTAL, BlockPos.ZERO).define(MIDDLE, BlockPos.ZERO).define(PHASE, 0).define(SINCE, 0)
				.define(OMENS, new CompoundTag());
	}

	@Override
	protected String who() {
		return "temple_master";
	}

	@Override
	protected float most() {
		return MOST;
	}

	@Override
	protected boolean busy() {
		return act != Act.NONE;
	}

	// ================================================================ what the client reads

	/** 0 = no fight, 1..{@link #PHASES}. */
	public int phase() {
		return entityData.get(PHASE);
	}

	/** The rings are his (else on their pedestal). */
	public boolean ringed() {
		return phase() > 0;
	}

	/** Game ticks since this phase began. */
	public double since(double now) {
		return now - entityData.get(SINCE);
	}

	/** He has just given them away: the pedestal is empty until he has rested. */
	public boolean gave() {
		return entityData.get(GAVE);
	}

	public Vec3 aim() {
		return new Vec3(entityData.get(AIM));
	}

	public BlockPos pedestal() {
		return entityData.get(PEDESTAL);
	}

	public CompoundTag court() {
		return entityData.get(OMENS);
	}

	/** The middle of the court, on the floor. */
	public Vec3 middle() {
		return Vec3.atBottomCenterOf(entityData.get(MIDDLE));
	}

	/** The client's. */
	public static Set<TempleMaster> courts() {
		return CLIENT;
	}

	private static Set<TempleMaster> courts(Level level) {
		return level.isClientSide() ? CLIENT : HERE;
	}

	// ================================================================ where things are, by the game time (both sides)

	private static double ease(double k) {
		k = Mth.clamp(k, 0, 1);
		return k * k * (3 - 2 * k);
	}

	/** Phase 2: the middle of slab {@code i}'s top. They lie where the floor was and slowly start to go round. */
	public Vec3 slab(int i, double now) {
		double t = Math.max(0, since(now) - CHANGE_TICKS), a = i * Mth.TWO_PI / SLABS + 0.0085 * (t < 60 ? t * t / 120 : t - 30);
		return middle().add(Math.cos(a) * SLAB_R, 0, Math.sin(a) * SLAB_R);
	}

	/** Phase 3: how wide the storm is. */
	public double storm(double now) {
		double t = since(now) - CHANGE_TICKS;
		return t < 0 ? 13 : 9.6 + 3.2 * Math.cos(t * Mth.TWO_PI / 420);
	}

	/** Phase 3: the ground's lightning arms, 0 = none, up to 0.3 = only a warning, 1 = they burn. */
	public float arms(double now) {
		double t = since(now) - CHANGE_TICKS;
		if (t < 0) {
			return 0;
		}
		t %= 460;
		return t < 30 ? 0.25f : t < 230 ? 1 : 0;
	}

	public double armsAngle(double now) {
		return since(now) * 0.031;
	}

	/** The slabs near {@code e}, as floor ({@code ShangRingFloorMixin}). Both sides. */
	public static List<AABB> floors(Entity e, AABB near) {
		if (courts(e.level()).isEmpty()) {
			return List.of();
		}
		List<AABB> out = null;
		for (TempleMaster m : courts(e.level())) {
			if (m.level() != e.level() || m.phase() != 2 || m.distanceToSqr(e) > 60 * 60) {
				continue;
			}
			for (int i = 0; i < SLABS; i++) {
				Vec3 s = m.slab(i, e.level().getGameTime());
				double w = SLAB_HALF + (e.level().isClientSide() ? 0 : 0.35);
				AABB box = new AABB(s.x - w, s.y - 1, s.z - w, s.x + w, s.y, s.z + w);
				if (e.getY() >= s.y - 0.3 && box.intersects(near.inflate(0.1, 0.3, 0.1))) {
					(out == null ? out = new ArrayList<>() : out).add(box);
				}
			}
		}
		return out == null ? List.of() : out;
	}

	/** Which slab {@code at} stands on, or -1. */
	public int slabUnder(Vec3 at, double now, double more) {
		if (phase() == 2 && Math.abs(at.y - middle().y) < 0.3) {
			for (int i = 0; i < SLABS; i++) {
				Vec3 s = slab(i, now);
				if (Math.abs(at.x - s.x) < SLAB_HALF + more && Math.abs(at.z - s.z) < SLAB_HALF + more) {
					return i;
				}
			}
		}
		return -1;
	}

	/** The local player rides the slab they stand on (client, once a tick, after the level). */
	public static void carry(Player p) {
		for (TempleMaster m : CLIENT) {
			if (m.level() == p.level() && p.onGround()) {
				long now = p.level().getGameTime();
				int i = m.slabUnder(p.position(), now - 1, 0.3);
				if (i >= 0) {
					Vec3 d = m.slab(i, now).subtract(m.slab(i, now - 1));
					p.setPos(p.getX() + d.x, p.getY(), p.getZ() + d.z);
				}
			}
		}
	}

	/** Over the hole of phase 2? */
	private boolean overPit(Vec3 at) {
		double r = at.subtract(middle()).horizontalDistance();
		return phase() == 2 && r > INNER && r < OUTER;
	}

	@Override
	public void tick() {
		super.tick();
		if (phase() > 0 && !isRemoved()) {
			courts(level()).add(this);
		} else {
			courts(level()).remove(this);
		}
	}

	@Override
	public void onClientRemoval() {
		courts(level()).remove(this);
		super.onClientRemoval();
	}

	@Override
	public void remove(RemovalReason reason) {
		courts(level()).remove(this);
		super.remove(reason);
	}

	// ================================================================ his place

	public void settle(BlockPos home, float yaw, BlockPos gate, BlockPos pedestal) {
		settle(home, yaw, gate);
		entityData.set(PEDESTAL, pedestal.immutable());
	}

	/** In the courtyard: within {@link #COURT} blocks of its middle, and not far above it. */
	@Override
	public boolean inCourt(Vec3 at) {
		Vec3 m = Vec3.atBottomCenterOf(home());
		return Math.abs(at.x - m.x) <= COURT && Math.abs(at.z - m.z) <= COURT + 4 && at.y > m.y - 6 && at.y < m.y + 14;
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putLong("Pedestal", pedestal().asLong());
		tag.putBoolean("Gave", gave());
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		entityData.set(PEDESTAL, BlockPos.of(tag.getLong("Pedestal")));
		entityData.set(GAVE, tag.getBoolean("Gave"));
	}

	// ================================================================ asking for it

	/** Right-click: the rules the first time, the fight the second. Public for the tests. */
	@Override
	public void talk(ServerPlayer p) {
		long now = level().getGameTime();
		if (fighters.contains(p.getUUID())) {
			return;
		}
		if (mode() == RESTING) {
			say(p, "resting", Math.max(1, (int) ((restUntil - now) / 1200)));
			return;
		}
		if (p.isCreative() || p.isSpectator()) {
			say(p, "creative");
			return;
		}
		if (MasterTrial.in(p)) {
			return;
		}
		if (!ShangChi.hasPower(p)) {
			say(p, "learn");
			return;
		}
		Long at = told.get(p.getUUID());
		if (at == null || now - at > 1200) {
			told.put(p.getUUID(), now);
			say(p, mode() == FIGHTING ? "join" : "greet");
			rules(p, 4);
			say(p, "again");
			return;
		}
		if (now - at >= 10) { // (not the same click held down)
			enter(p);
		}
	}

	@Override
	protected void begins(ServerPlayer p) {
		entityData.set(MIDDLE, home());
		act = before = Act.NONE;
		counterCd = 200;
		leapCd = 60;
		palmCd = 100;
		whipCd = 40;
		shotCd = 60;
		laneCd = 120;
		change(1);
	}

	@Override
	protected void ends() {
		restore();
		act = Act.NONE;
		slab = -1;
		noPhysics = false;
		burnt.clear();
		fallen.clear();
		entityData.set(PHASE, 0);
		entityData.set(OMENS, new CompoundTag());
		courts(level()).remove(this);
	}

	@Override
	protected void rested() {
		entityData.set(GAVE, false);
	}

	/** Beaten. */
	@Override
	protected void concede() {
		List<ServerPlayer> all = present();
		ServerPlayer to = winner(all);
		boolean gives = to != null && !ShangChi.hasRings(to);
		for (ServerPlayer p : all) {
			say(p, p != to ? "beaten" : gives ? "give" : "spar");
			p.giveExperiencePoints(200);
		}
		stand(RESTING, REST);
		if (!onGround()) { // (beaten in the air)
			teleportTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
		}
		entityData.set(GAVE, gives);
		sound(SoundEvents.BELL_BLOCK, 1.6f, 0.8f);
		if (level() instanceof ServerLevel l) {
			l.sendParticles(ParticleTypes.CHERRY_LEAVES, getX(), getY() + 2.4, getZ(), 40, 1.6, 0.8, 1.6, 0.02);
		}
		if (gives) {
			ItemStack rings = new ItemStack(TenRingsItem.TEN_RINGS);
			if (!to.getInventory().add(rings)) {
				var drop = to.drop(rings, false);
				if (drop != null) {
					drop.setNoPickUpDelay();
					drop.setTarget(to.getUUID());
				}
			}
			level().playSound(null, to.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, getSoundSource(), 0.8f, 1f);
		}
	}

	// ================================================================ being hit

	@Override
	protected float meet(ServerPlayer from, float amount, boolean thrown) {
		if (act == Act.CHANGE || act == Act.DRAGON) {
			sound(SoundEvents.AMETHYST_BLOCK_HIT, 1, 0.7f); // the rings are round him
			return 0;
		}
		if (act == Act.COUNTER && actTick >= 6) {
			if (thrown) {
				sound(SoundEvents.SHIELD_BLOCK, 1, 1.5f);
			} else {
				counter(from);
			}
			return 0;
		}
		return super.meet(from, amount, thrown);
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		boolean hit = super.hurt(source, amount);
		int p = phase();
		if (hit && mode() == FIGHTING && p > 0 && p < PHASES) {
			float floor = getMaxHealth() * (PHASES - p) / PHASES;
			if (getHealth() <= floor) { // every phase is seen, whoever hits him
				setHealth(floor);
				change(p + 1);
			}
		}
		return hit;
	}

	private void counter(ServerPlayer p) {
		act = Act.NONE;
		pause = 22;
		counterCd = 220;
		face(p, 180);
		play(ShangAnim.COUNTER);
		sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1, 0.8f);
		blow(p, THROWN);
		shove(p, 1.1, 0.42);
	}

	// ================================================================ the court

	/** The next phase: he goes back to the middle, everyone gets their breath back, and the rings make another place of the court. */
	private void change(int to) {
		done(0);
		begin(Act.CHANGE);
		step = to;
		slab = -1;
		entityData.set(OMENS, new CompoundTag());
	}

	/** For the tests and the film: straight on to that phase. */
	public void skipTo(int phase) {
		setHealth(getMaxHealth() * (PHASES + 1 - phase) / PHASES);
		change(phase);
	}

	private void changing() {
		if (actTick == 0) {
			hop(home().getBottomCenter(), false);
		}
		if (actTick < HOP) {
			hopping();
			return;
		}
		if (actTick == HOP) {
			land();
			restore();
			entityData.set(PHASE, step);
			entityData.set(SINCE, (int) level().getGameTime());
			play(step == 2 ? ShangAnim.STOMP : ShangAnim.CALL);
			sound(SoundEvents.BEACON_POWER_SELECT, 1.2f, 1.1f + 0.1f * step);
			for (ServerPlayer p : present()) {
				say(p, "phase" + step);
				if (step > 1) {
					p.heal(p.getMaxHealth() * 0.35f);
				}
			}
		}
		int t = actTick - HOP;
		if (step == 2 && t >= 10 && t < 40) {
			tear(t - 10, 30);
		} else if (step == 4 && t >= 10) {
			dragonCd = 30;
		}
		if (t % 14 == 13 && t < 50) {
			play(ShangAnim.CALL);
		}
		if (t >= CHANGE_TICKS) {
			done(10);
			leapCd = Math.min(leapCd, 60);
		}
	}

	/** Phase 2 begins: the floor round the middle falls, a bit at a time all the way round. */
	private void tear(int t, int of) {
		ServerLevel l = (ServerLevel) level();
		BlockPos m = home().below();
		int n = Mth.ceil(OUTER);
		if (t % 5 == 0) {
			sound(SoundEvents.GENERIC_EXPLODE.value(), 0.5f, 0.6f + 0.05f * t / 5);
		}
		for (int x = -n; x <= n; x++) {
			for (int z = -n; z <= n; z++) {
				double r = Math.sqrt(x * x + z * z), a = (Math.atan2(z, x) / Mth.TWO_PI + 1) % 1;
				if (r <= INNER || r >= OUTER || (int) (a * of) != t) {
					continue;
				}
				for (int y = 0; y < DEEP; y++) {
					BlockPos at = m.offset(x, -y, z);
					var was = level().getBlockState(at);
					if (CourtBlockEntity.change(l, at, this, false)) {
						changed.add(at);
						if (y == 0) {
							l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, was), at.getX() + 0.5, at.getY() + 0.9, at.getZ() + 0.5, 3, 0.3, 0.2, 0.3, 0.1);
						}
					}
				}
			}
		}
	}

	/** Phase 4: the stones, a layer at a time ({@code y} 0..2). Not where somebody stands. */
	private void stones(int y) {
		ServerLevel l = (ServerLevel) level();
		for (int i = 0; i < 6; i++) {
			double a = Math.PI / 6 + i * Math.PI / 3, c = Math.cos(a), s = Math.sin(a);
			for (int w = -1; w <= 1; w++) {
				BlockPos at = home().offset(Mth.floor(c * 7.5 - s * w * 1.05 + 0.5), y, Mth.floor(s * 7.5 + c * w * 1.05 + 0.5));
				boolean free = l.getEntitiesOfClass(LivingEntity.class, new AABB(at)).isEmpty();
				if (free && (y == 0 || holds(at.below())) && CourtBlockEntity.change(l, at, this, true)) {
					changed.add(at);
					l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.POLISHED_ANDESITE.defaultBlockState()), at.getX() + 0.5, at.getY() + 0.1, at.getZ() + 0.5, 4, 0.3, 0.1,
							0.3, 0.1);
				}
			}
		}
		sound(SoundEvents.DEEPSLATE_BREAK, 1.2f, 0.6f);
	}

	private void shatter(Vec3 at, double r) {
		ServerLevel l = (ServerLevel) level();
		for (BlockPos p : List.copyOf(changed)) {
			if (Vec3.atCenterOf(p).distanceToSqr(at) < r * r) {
				changed.remove(p);
				CourtBlockEntity.restore(l, p);
				l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.POLISHED_ANDESITE.defaultBlockState()), p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 14, 0.3, 0.3, 0.3, 0.15);
				l.playSound(null, p, SoundEvents.DEEPSLATE_BREAK, getSoundSource(), 0.8f, 0.8f);
			}
		}
	}

	/** Everything back, and nobody left inside the floor. */
	private void restore() {
		if (changed.isEmpty() || !(level() instanceof ServerLevel l)) {
			return;
		}
		List<BlockPos> all = List.copyOf(changed);
		changed.clear();
		for (BlockPos p : all) {
			CourtBlockEntity.restore(l, p);
		}
		Vec3 m = Vec3.atBottomCenterOf(home());
		for (Entity e : l.getEntities(this, new AABB(m, m).inflate(OUTER + 1, DEEP + 1, OUTER + 1).move(0, -1, 0))) {
			if (e.getY() < m.y && e.position().subtract(m).horizontalDistance() < OUTER + 1) {
				e.teleportTo(e.getX(), m.y + 0.05, e.getZ());
			}
		}
	}

	/** Is {@code pos} still changed for this fight ({@link CourtBlockEntity})? */
	boolean holds(BlockPos pos) {
		return mode() == FIGHTING && !isRemoved() && changed.contains(pos);
	}

	public int changedBlocks() {
		return changed.size();
	}

	private void omen(String list, Vec3 at, Vec3 way) {
		CompoundTag o = court().copy(), t = new CompoundTag();
		int now = (int) level().getGameTime();
		ListTag old = o.getList(list, Tag.TAG_COMPOUND), l = new ListTag();
		for (Tag q : old) {
			if (now - ((CompoundTag) q).getInt("T") < 80) {
				l.add(q);
			}
		}
		t.putInt("T", now);
		t.putFloat("X", (float) at.x);
		t.putFloat("Y", (float) at.y);
		t.putFloat("Z", (float) at.z);
		t.putFloat("U", (float) way.x);
		t.putFloat("V", (float) way.y);
		t.putFloat("W", (float) way.z);
		l.add(t);
		o.put(list, l);
		entityData.set(OMENS, o);
	}

	public static Vec3 at(CompoundTag t) {
		return new Vec3(t.getFloat("X"), t.getFloat("Y"), t.getFloat("Z"));
	}

	public static Vec3 way(CompoundTag t) {
		return new Vec3(t.getFloat("U"), t.getFloat("V"), t.getFloat("W"));
	}

	/** What the court itself does to them, every tick. */
	private void arena() {
		long now = level().getGameTime();
		Vec3 m = middle();
		boolean calm = act == Act.CHANGE;
		List<ServerPlayer> all = present();
		// the wheels
		if (phase() == 1 && !calm && --laneCd <= 0 && !all.isEmpty()) {
			laneCd = 130;
			ServerPlayer p = all.get(random.nextInt(all.size()));
			double a = random.nextDouble() * Mth.TWO_PI;
			Vec3 way = new Vec3(Math.cos(a), 0, Math.sin(a)), at = new Vec3(p.getX(), m.y, p.getZ()).subtract(way.scale(LANE / 2));
			omen("Lanes", at, way);
			if (getHealth() < getMaxHealth() * 0.88f) { // two, crossing
				Vec3 other = new Vec3(-way.z, 0, way.x);
				omen("Lanes", new Vec3(p.getX(), m.y, p.getZ()).subtract(other.scale(LANE / 2)), other);
			}
			sound(SoundEvents.BELL_RESONATE, 0.8f, 1.7f);
		}
		for (Tag q : court().getList("Lanes", Tag.TAG_COMPOUND)) {
			CompoundTag t = (CompoundTag) q;
			long in = now - t.getInt("T") - LANE_WARN;
			if (in == 0) {
				sound(SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.8f, 0.8f);
			}
			if (in >= 0 && in <= LANE_ROLL) {
				Vec3 way = way(t), at = at(t).add(way.scale(LANE * in / LANE_ROLL)).add(0, WHEEL_R, 0);
				for (ServerPlayer p : all) {
					Vec3 d = p.getBoundingBox().getCenter().subtract(at);
					if (Math.abs(d.x * way.x + d.z * way.z) < 1.1 && Math.abs(d.x * way.z - d.z * way.x) < 0.75 && Math.abs(d.y) < WHEEL_R + 0.8 && burn(p, 20)) {
						blow(p, WHEEL);
						throwBy(p, way.scale(0.7), 0.5);
					}
				}
			}
		}
		// marks: bolts from above
		for (Tag q : court().getList("Marks", Tag.TAG_COMPOUND)) {
			CompoundTag t = (CompoundTag) q;
			if (now - t.getInt("T") == MARK_WARN && t.getFloat("V") < 0.5f) { // (not where he only comes down)
				Vec3 at = at(t);
				level().playSound(null, BlockPos.containing(at), SoundEvents.TRIDENT_THUNDER.value(), getSoundSource(), 0.7f, 1.5f);
				for (ServerPlayer p : all) {
					if (p.position().subtract(at).horizontalDistance() < 1.9 && p.getY() < at.y + 3) {
						blow(p, BOLT);
						throwBy(p, flat(p).scale(0.3), 0.5);
					}
				}
			}
		}
		if (phase() == 2) {
			for (ServerPlayer p : all) {
				pit(p, m);
			}
		} else if (phase() == 3) {
			storm(all, m, now, calm);
		}
	}

	/** In the hole: the lightning down there burns once, and the rings throw them out again. */
	private void pit(ServerPlayer p, Vec3 m) {
		Vec3 d = p.position().subtract(m);
		double r = d.horizontalDistance();
		if (p.getY() > m.y - 1.2 || r > OUTER + 1) {
			fallen.remove(p.getUUID());
			return;
		}
		int n = fallen.merge(p.getUUID(), 1, Integer::sum);
		if (n < 7 || (n - 7) % 26 != 0) {
			return;
		}
		blow(p, PIT);
		Vec3 out = r < 0.1 ? new Vec3(1, 0, 0) : new Vec3(d.x / r, 0, d.z / r);
		double to = r < (INNER + OUTER) / 2 ? INNER - 1.6 - r : OUTER + 1.4 - r;
		p.setDeltaMovement(out.x * to * 0.085, 1.02, out.z * to * 0.085);
		p.hurtMarked = true;
		p.resetFallDistance();
		level().playSound(null, p.blockPosition(), SoundEvents.TRIDENT_RIPTIDE_2.value(), getSoundSource(), 0.7f, 1.4f);
	}

	private void storm(List<ServerPlayer> all, Vec3 m, long now, boolean calm) {
		double wide = storm(now), a = armsAngle(now);
		boolean burns = arms(now) >= 1 && !calm;
		int t = (int) since(now) - CHANGE_TICKS;
		for (ServerPlayer p : all) {
			Vec3 d = p.position().subtract(m);
			double r = d.horizontalDistance();
			if (r > wide - 0.7) {
				Vec3 in = d.multiply(-1 / Math.max(0.1, r), 0, -1 / Math.max(0.1, r));
				if (!calm && burn(p, 16)) {
					blow(p, WALL);
				}
				throwBy(p, in.scale(r > wide + 1 ? 0.9 : 0.6), 0.2);
			}
			if (burns && r > 1.9 && r < wide && p.getY() < m.y + 0.5) {
				double off = Math.abs(d.x * Math.sin(a) - d.z * Math.cos(a));
				if (off < 0.45 && burn(p, 20)) {
					blow(p, SWEEP);
					throwBy(p, Vec3.ZERO, 0.45);
				}
			}
			if (!calm && !burns && t % 460 > 240 && t % 44 == 0) {
				omen("Marks", new Vec3(p.getX(), m.y, p.getZ()), Vec3.ZERO);
			}
		}
	}

	/** Not twice within {@code ticks}. */
	private boolean burn(ServerPlayer p, int ticks) {
		if (burnt.getOrDefault(p.getUUID(), 0) > tickCount) {
			return false;
		}
		burnt.put(p.getUUID(), tickCount + ticks);
		return true;
	}

	private void throwBy(ServerPlayer p, Vec3 way, double up) {
		p.setDeltaMovement(way.x, up, way.z);
		p.hurtMarked = true;
	}

	// ================================================================ the fight

	@Override
	protected void fight(LivingEntity t) {
		arena();
		if (mode() != FIGHTING) {
			return;
		}
		counterCd--;
		leapCd--;
		palmCd--;
		shotCd--;
		whipCd--;
		dragonCd--;
		long now = level().getGameTime();
		if (slab >= 0 && phase() == 2) { // he rides it
			Vec3 d = slab(slab, now).subtract(slab(slab, now - 1));
			setPos(getX() + d.x, getY(), getZ() + d.z);
		}
		if (act != Act.NONE) {
			run(t);
			actTick++;
			return;
		}
		if (getY() < middle().y - 0.8 || phase() == 2 && overPit(position()) && slabUnder(position(), now, 0) < 0) { // into his own hole
			begin(Act.LEAP);
			hop(home().getBottomCenter(), true);
			return;
		}
		roam(t);
	}

	/** Can he walk to {@code t}? */
	private boolean reach(LivingEntity t) {
		return phase() != 2 || slab < 0 && !overPit(t.position()) && (t.position().subtract(middle()).horizontalDistance() < INNER) == (position().subtract(middle()).horizontalDistance() < INNER);
	}

	private void roam(LivingEntity t) {
		getLookControl().setLookAt(t, 40, 40);
		double d = distanceTo(t);
		boolean walk = reach(t);
		if (pause > 0) {
			pause--;
			// circles just out of reach while he gets his breath: that is when to hit him
			if (slab >= 0 || !walk) {
				getNavigation().stop();
			} else if (d < 2.4) {
				getMoveControl().strafe(-0.5f, 0.35f);
			} else if (d > 5) {
				getNavigation().moveTo(t, 1.0);
			} else {
				getNavigation().stop();
				getMoveControl().strafe(0, tickCount / 40 % 2 == 0 ? 0.35f : -0.35f);
			}
			return;
		}
		boolean sees = hasLineOfSight(t);
		if (phase() == 4 && dragonCd <= 0) {
			begin(Act.DRAGON);
		} else if (d < 3.1) {
			if (counterCd <= 0 && before != Act.COUNTER && random.nextInt(3) == 0) {
				begin(Act.COUNTER);
			} else if (whipCd <= 0 && before != Act.WHIP && random.nextInt(3) > 0) { // the rings first, his fists while they come back
				begin(Act.WHIP);
			} else if (palmCd <= 0 && random.nextInt(2) == 0) {
				begin(Act.PALM);
			} else {
				begin(Act.COMBO);
			}
		} else if (sees && whipCd <= 0 && d < WHIP_REACH - 0.5) {
			begin(Act.WHIP);
		} else if (sees && shotCd <= 0 && d < SHOT_RANGE && random.nextInt(4) == 0) {
			begin(Act.SHOTS);
		} else if (leapCd <= 0 && (d > 4.5 || !walk)) {
			begin(Act.LEAP);
		} else if (slab >= 0) { // back to the middle, where he can wait for them
			begin(Act.LEAP);
			hop(home().getBottomCenter(), true);
		} else if (walk) {
			getNavigation().moveTo(t, 1.3);
		} else if (sees && shotCd <= 0) {
			begin(Act.SHOTS);
		}
	}

	private void begin(Act a) {
		act = before = a;
		actTick = step = stepAt = 0;
		struck.clear();
		getNavigation().stop();
		getMoveControl().strafe(0, 0);
		wind = random.nextBoolean();
		strikes = true;
		hopTo = null;
	}

	private void done(int rest) {
		act = Act.NONE;
		noPhysics = false;
		setNoGravity(false);
		pause = Math.max(4, rest - 3 * phase());
	}

	/** From here to {@code to} in {@link #HOP} ticks, on rings that come and go under his feet. {@code quiet}: not to strike. */
	private void hop(Vec3 to, boolean quiet) {
		hopFrom = position();
		hopTo = to;
		strikes = !quiet;
		slab = -1;
		play(ShangAnim.STEPS);
		sound(SoundEvents.ENDER_DRAGON_FLAP, 0.7f, 1.5f);
	}

	private void hopping() {
		noPhysics = true;
		setNoGravity(true);
		double k = Mth.clamp((actTick % 1000 + 1) / (double) HOP, 0, 1);
		if (act == Act.LEAP) {
			k = Mth.clamp((actTick - stepAt + 1) / (double) HOP, 0, 1);
		}
		Vec3 at = hopFrom.lerp(hopTo, k).add(0, Math.sin(k * Math.PI) * 2.6, 0);
		setDeltaMovement(Vec3.ZERO);
		setPos(at);
	}

	private void land() {
		noPhysics = false;
		setNoGravity(false);
		setPos(hopTo);
		setOnGround(true);
		slab = slabUnder(position(), level().getGameTime(), 0);
	}

	/** Where to come down on {@code t}. */
	private Vec3 landing(LivingEntity t) {
		Vec3 m = middle(), at = t.position();
		if (overPit(at)) {
			Vec3 best = null;
			for (int i = 0; i < SLABS; i++) {
				Vec3 s = slab(i, level().getGameTime() + HOP_WARN + HOP);
				if (best == null || s.distanceToSqr(at) < best.distanceToSqr(at)) {
					best = s;
				}
			}
			return best;
		}
		HitResult hit = level().clip(new ClipContext(at.add(0, 0.5, 0), at.add(0, -6, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		Vec3 to = hit.getType() == HitResult.Type.MISS ? new Vec3(at.x, m.y, at.z) : hit.getLocation();
		return new Vec3(Mth.clamp(to.x, m.x - 14, m.x + 14), to.y, Mth.clamp(to.z, m.z - 15, m.z + 15));
	}

	private void run(LivingEntity t) {
		switch (act) {
			case CHANGE -> changing();
			case COMBO -> {
				int first = wind ? ShangAnim.WIND_1 : ShangAnim.FIST_1, blows = 4, id = first + step;
				if (actTick == stepAt) {
					face(t, 90);
					play(id);
					Vec3 to = flat(t);
					if (distanceTo(t) > 1.7 && slab < 0 && !overPit(position().add(to.scale(1.4)))) {
						setDeltaMovement(to.x * 0.42, getDeltaMovement().y, to.z * 0.42);
					}
					sound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.6f, 0.9f + step * 0.1f);
				}
				if (actTick == stepAt + ShangAnim.hit(id)) {
					strike(3.1, 0.45, COMBO[step], step < blows - 1 ? 0.12 : 0.8);
				}
				if (actTick >= stepAt + ShangAnim.length(id)) {
					stepAt = actTick + 1;
					if (++step >= blows) {
						done(26);
					}
				}
			}
			case PALM -> {
				if (actTick == 0) {
					play(ShangAnim.PALM_HOLD);
					sound(SoundEvents.BEACON_AMBIENT, 1.2f, 1.6f);
				}
				if (actTick < 20) {
					face(t, 14);
					puff(1);
				} else if (actTick == 24) {
					play(ShangAnim.PALM);
				} else if (actTick == 24 + ShangAnim.hit(ShangAnim.PALM)) {
					struck.clear();
					strike(6.5, 0.7, PALM, phase() == 2 ? 0.7 : 1.5);
					sound(SoundEvents.WIND_CHARGE_BURST.value(), 1.2f, 0.7f);
					((ServerLevel) level()).sendParticles(ParticleTypes.GUST, getX() + getLookAngle().x * 2, getY() + 1.1, getZ() + getLookAngle().z * 2, 2, 0.3, 0.2, 0.3, 0);
				} else if (actTick > 44) {
					palmCd = 180;
					done(24);
				}
			}
			case LEAP -> {
				if (actTick == 0 && hopTo == null) {
					hopTo = landing(t);
					play(ShangAnim.CALL);
					omen("Marks", hopTo, new Vec3(0, 1, 0)); // (V = 1: his landing, no bolt)
					stepAt = HOP_WARN;
				}
				if (actTick < stepAt) {
					face(t, 40);
					return;
				}
				if (actTick == stepAt && stepAt > 0) {
					hop(hopTo, false);
				}
				if (actTick < stepAt + HOP) {
					hopping();
					return;
				}
				if (actTick == stepAt + HOP) {
					land();
					play(ShangAnim.STOMP);
					if (strikes) {
						sound(SoundEvents.GENERIC_EXPLODE.value(), 0.5f, 1.5f);
						((ServerLevel) level()).sendParticles(ParticleTypes.GUST, getX(), getY() + 0.3, getZ(), 2, 0.4, 0.1, 0.4, 0);
						for (ServerPlayer p : present()) {
							if (p.distanceToSqr(this) < 2.5 * 2.5 && p.getY() < getY() + 1.6) {
								blow(p, LEAP);
								shove(p, phase() == 2 ? 0.45 : 0.9, 0.35);
							}
						}
					}
				} else if (actTick > stepAt + HOP + 8) {
					leapCd = phase() == 2 ? 70 : 130;
					done(20);
				}
			}
			case WHIP -> {
				if (actTick == 0) {
					play(ShangAnim.CALL);
					CompoundTag o = court().copy(); // (which of his calls is the whip's)
					o.putInt("Whip", animKey());
					entityData.set(OMENS, o);
					sound(SoundEvents.CHAIN_PLACE, 1.4f, 0.6f);
				}
				if (actTick < WHIP_WARN) {
					face(t, 30);
				} else if (actTick == WHIP_WARN) {
					play(ShangAnim.WHIP);
					sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.2f, 0.5f);
				} else if (actTick >= WHIP_WARN + 5 && actTick <= WHIP_WARN + 11) { // from his right to his left, low: jump over it
					double yaw = Math.toRadians(Mth.lerp((actTick - WHIP_WARN - 5) / 6.0, 105, -100));
					Vec3 f = Vec3.directionFromRotation(0, getYRot());
					for (ServerPlayer p : present()) {
						Vec3 to = p.position().subtract(position());
						double r = to.horizontalDistance(), at = Math.atan2(f.z * to.x - f.x * to.z, f.x * to.x + f.z * to.z);
						if (r < WHIP_REACH && p.getY() < getY() + 0.75 && p.getY() > getY() - 1.5 && (r < 1 || Math.abs(Mth.wrapDegrees(Math.toDegrees(at + yaw))) < 26) && hasLineOfSight(p)
								&& struck.add(p.getUUID())) {
							blow(p, WHIP);
							shove(p, phase() == 2 ? 0.3 : 0.6, 0.3);
						}
					}
				} else if (actTick > WHIP_WARN + 20) {
					whipCd = 150;
					done(24);
				}
			}
			case COUNTER -> {
				if (actTick == 0) {
					play(ShangAnim.SHIELD);
					sound(SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2f, 0.8f);
				}
				face(t, 20);
				if (actTick % 4 == 0) {
					puff(3); // hands off while he shines
				}
				if (actTick > 40) {
					counterCd = 200;
					play(ShangAnim.NONE);
					done(16);
				}
			}
			case SHOTS -> {
				int gap = 13, k = actTick / gap, in = actTick % gap;
				if (k >= 3) {
					if (actTick > 3 * gap + 10) {
						shotCd = 120;
						done(14);
					}
					return;
				}
				if (in == 0) {
					face(t, 180);
					struck.clear();
					Vec3 from = position().add(0, 1.3, 0), to = t.position().add(0, t.getBbHeight() * 0.55, 0);
					line = to.subtract(from).normalize().scale(SHOT_RANGE);
					entityData.set(AIM, line.toVector3f());
					play(k % 2 == 0 ? ShangAnim.SHOOT_R : ShangAnim.SHOOT_L);
					sound(SoundEvents.TRIDENT_THROW.value(), 0.8f, 1.5f);
				} else if (in > 2 && in <= 2 + SHOT_FLY) {
					Vec3 from = position().add(0, 1.3, 0), a = from.add(line.scale((in - 3) / (double) SHOT_FLY)), b = from.add(line.scale((in - 2) / (double) SHOT_FLY));
					for (ServerPlayer p : present()) {
						if (!struck.contains(p.getUUID()) && p.getBoundingBox().inflate(0.35).clip(a, b).isPresent() && hasLineOfSight(p)) {
							struck.add(p.getUUID());
							blow(p, SHOT);
							shove(p, 0.35, 0.1);
						}
					}
				}
			}
			case DRAGON -> dragon(t);
			case SPENT -> {
				if (actTick == 0) {
					play(ShangAnim.KNEEL);
				} else if (actTick > 90) {
					dragonCd = 260;
					done(6);
				}
			}
			default -> act = Act.NONE;
		}
	}

	private void dragon(LivingEntity t) {
		Vec3 m = home().getBottomCenter(), top = m.add(0, HIGH, 0);
		if (actTick == 0) {
			hop(m, true);
		}
		if (actTick < UP) {
			hopping();
			return;
		}
		if (actTick == UP) {
			play(ShangAnim.PALM_HOLD);
			sound(SoundEvents.BEACON_ACTIVATE, 1.4f, 0.7f);
			for (ServerPlayer p : present()) {
				p.displayClientMessage(Component.translatable("message.projecthero.temple_master.hide").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD), true);
			}
		}
		if (actTick >= UP + 4 && actTick <= UP + 12 && (actTick - UP) % 4 == 0) {
			stones((actTick - UP) / 4 - 1);
		}
		if (actTick < DOWN) {
			noPhysics = true;
			setNoGravity(true);
			setDeltaMovement(Vec3.ZERO);
			setPos(m.lerp(top, ease((actTick - UP) / (double) (GATHER - UP))));
		}
		if (actTick < AIMED) {
			face(t, 16);
			if (actTick % 12 == 0) {
				sound(SoundEvents.BEACON_AMBIENT, 1.4f, 0.8f + actTick / 100f);
			}
		} else if (actTick == AIMED) {
			face(t, 180);
			Vec3 from = position().add(0, 1.3, 0);
			line = t.position().add(0, 0.6, 0).subtract(from).normalize();
			CompoundTag o = new CompoundTag(), d = new CompoundTag();
			d.putInt("T", (int) level().getGameTime());
			d.putFloat("X", (float) from.x);
			d.putFloat("Y", (float) from.y);
			d.putFloat("Z", (float) from.z);
			d.putFloat("U", (float) line.x);
			d.putFloat("V", (float) line.y);
			d.putFloat("W", (float) line.z);
			o.put("Dragon", d);
			entityData.set(OMENS, o);
			play(ShangAnim.DRAGON);
		} else if (actTick >= FLIES && actTick < DOWN) {
			if (actTick == FLIES) {
				sound(SoundEvents.ENDER_DRAGON_GROWL, 1.4f, 1.3f);
			}
			dragonFlies(actTick - FLIES);
		} else if (actTick >= DOWN) {
			noPhysics = false;
			setNoGravity(false);
			if (onGround() || actTick > DOWN + 30) {
				begin(Act.SPENT);
				actTick = -1;
			}
		}
	}

	/** Its head goes down the line and through the ground; whoever has a stone between them and him is safe, the stone is not. */
	private void dragonFlies(int t) {
		Vec3 from = position().add(0, 1.3, 0), a = from.add(line.scale(ShangTable.DRAGON_RANGE * t / ShangTable.DRAGON_FLY)), b = from.add(line.scale(ShangTable.DRAGON_RANGE * (t + 1) / ShangTable.DRAGON_FLY + 1.5));
		if (a.y < middle().y - 2) {
			return;
		}
		for (ServerPlayer p : present()) {
			if (struck.contains(p.getUUID()) || !p.getBoundingBox().inflate(b.y < middle().y + 1 ? 3.2 : 2.2).clip(a, b).isPresent() && !p.getBoundingBox().inflate(2.2).contains(b)) {
				continue;
			}
			struck.add(p.getUUID());
			if (level().clip(new ClipContext(from, p.getBoundingBox().getCenter(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS) {
				blow(p, DRAGON);
				throwBy(p, new Vec3(line.x, 0, line.z).normalize().scale(1.1), 0.6);
			}
		}
		shatter(b, 2.6);
	}

	private void puff(int n) {
		((ServerLevel) level()).sendParticles(ParticleTypes.WAX_ON, getX(), getY() + 1.1, getZ(), n, 0.5, 0.5, 0.5, 0.2);
	}

}
