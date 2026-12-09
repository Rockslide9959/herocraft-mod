package com.projecthero.mod.space.mars.fighters;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.projecthero.mod.allmight.AllMightShockwave;
import com.projecthero.mod.space.mars.api.TrialHazards;
import com.projecthero.mod.squad.SquadKnockdown;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * v0.18.2 Mars, match 10: <b>Kharak the Unbroken</b>, champion of Ares, four-armed and five blocks tall (model and clips:
 * {@code scratchpad/mars_fighters/kharak*.js}).
 * <ol>
 *   <li><b>Four weapons</b>, down to {@link #RAGE_AT} of his health in four steps. Whichever weapon was hit most (or used most while he
 *       was hit) breaks, and its attacks go with it. A hit on a weapon counts half as much again.</li>
 *   <li><b>Rage</b>, down to {@link #PIT_AT}: he tears his armour off, leaps and throws pillars.</li>
 *   <li><b>The Pit</b>: he pounds the floor in. Below, in the dark, with his bare hands: charges (a wall dazes him) and grabs.</li>
 * </ol>
 * No hit takes him past the next step, however hard.
 */
public class KharakEntity extends GiantFighter {
	public static final double RAGE_AT = 0.55, PIT_AT = 0.24;
	/** The weapons, in the order of their bits in {@link #BROKEN}. */
	static final String[] WEAPONS = { "hammer", "spear", "sword", "shield" };
	private static final String[] ARMOUR = { "helm", "cuirass", "pauld_r", "pauld_l" };
	/** Every bone he can lose. */
	public static final List<String> LOSABLE = List.of("hammer", "spear", "sword", "shield", "helm", "cuirass", "pauld_r", "pauld_l");
	private static final int HELM = 16, CUIRASS = 32, THROWN = 64;
	private static final double GIRTH = 1.6;
	private static final float SOFT = 1.5f;
	private static final DustParticleOptions MARK = new DustParticleOptions(new Vector3f(1f, 0.2f, 0.12f), 2);
	/** Bits: the weapons, helm, cuirass, the spear while it is in the air. */
	private static final EntityDataAccessor<Integer> BROKEN = SynchedEntityData.defineId(KharakEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(KharakEntity.class, EntityDataSerializers.INT);

	private static final BodyRig RIG = new BodyRig("kharak", 12, new BodyRig.Group("hips cloth_f cloth_b", 16), new BodyRig.Group("chest torso gut cuirass mantle", 15),
			new BodyRig.Group("head jaw helm", 17), new BodyRig.Group("arm_# pauld_#", 20), new BodyRig.Group("fore_# hand_# chain_#", 13), new BodyRig.Group("arm2_# fore2_# hand2_#", 13),
			new BodyRig.Group("thigh_#", 18), new BodyRig.Group("shin_# foot_#", 14), new BodyRig.Group("hammer", 15), new BodyRig.Group("spear", 13), new BodyRig.Group("sword", 13),
			new BodyRig.Group("shield", 24));

	private final float[] tally = new float[4];
	private int using = -1, ready = 30, leapReady, pillarReady = 60, grabReady = 100, chargeReady = 60, fury;
	private String last = "";
	private Vec3 from = Vec3.ZERO, to = Vec3.ZERO;
	private int air = 1;
	@Nullable
	private LivingEntity held;
	private float struggle;
	private final Set<Integer> hit = new HashSet<>();

	public KharakEntity(EntityType<? extends KharakEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return stats(2600, 17, 0.3, 6, 1);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		super.defineSynchedData(b);
		b.define(BROKEN, 0);
		b.define(PHASE, 1);
	}

	@Override
	BodyRig rig() {
		return RIG;
	}

	@Override
	protected double[] trunk() {
		return new double[] { 0.7, 0.8, 3.4 };
	}

	@Override
	public String model() {
		return "kharak";
	}

	@Override
	protected String[] loops() {
		return new String[] { "idle", "walk", "idle_bare", "walk_bare", "run_bare", "charge", "leap_air", "fall", "daze", "drop" };
	}

	@Override
	protected String[] moves() {
		return new String[] { "roar", "roar_bare", "hammer", "thrust", "spear_throw", "slash", "bash", "stagger", "stagger_bare", "unarmour", "flurry", "!leap_ready", "land", "pillar", "!pound", "grab",
				"entrance", "!death" };
	}

	// ---------------------------------------------------------------- state

	public int phase() {
		return entityData.get(PHASE);
	}

	private int broken() {
		return entityData.get(BROKEN);
	}

	private void lose(int bits, boolean on) {
		entityData.set(BROKEN, on ? broken() | bits : broken() & ~bits);
	}

	public boolean has(int weapon) {
		return (broken() & 1 << weapon) == 0;
	}

	int brokenMask() {
		return broken() & 15;
	}

	/** How many of his weapons are broken. */
	public int brokenWeapons() {
		return Integer.bitCount(broken() & 15);
	}

	/** Bones that aren't drawn (both sides). */
	@Override
	public Set<String> hiddenBones() {
		Set<String> out = new HashSet<>();
		int b = broken();
		for (int i = 0; i < 4; i++) {
			if ((b & 1 << i) != 0 || i == 1 && (b & THROWN) != 0) {
				out.add(WEAPONS[i]);
			}
		}
		for (int i = 0; i < 4; i++) {
			if ((b & (i == 0 ? HELM : CUIRASS)) != 0) {
				out.add(ARMOUR[i]);
			}
		}
		return out;
	}

	/** Server: his health at the next step down; he can't be taken past it. */
	float stepAt() {
		double share = switch (phase()) {
			case 1 -> 1 - (1 - RAGE_AT) / 4 * Math.min(4, brokenWeapons() + 1);
			case 2 -> PIT_AT;
			default -> 0;
		};
		return (float) (getMaxHealth() * share);
	}

	/** Straight to a phase (a lost Kharak made again, tests, the film). */
	void restore(int phase, int broken, float health) {
		entityData.set(PHASE, phase);
		entityData.set(BROKEN, phase > 1 ? 15 | HELM | CUIRASS : broken & 15);
		rest(phase > 1 ? "idle_bare" : "idle");
		end();
		super.setHealth(health);
	}

	/** Powers that write his health straight down don't skip a step either; /kill does. */
	@Override
	public void setHealth(float h) {
		if (!level().isClientSide && !killed && phase() < 3 && h < getHealth()) {
			h = Math.max(h, stepAt());
		}
		super.setHealth(h);
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		killed |= source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
		return super.hurt(source, amount);
	}

	private String bare(String clip) {
		return phase() > 1 ? clip + "_bare" : clip;
	}

	/** Drops in from above. */
	void enter() {
		rest("drop");
		begin("drop");
		grounded = false;
		from = position();
		air = 26;
	}

	private void rested(int wait) {
		rest(bare("idle"));
		end();
		ready = fury() ? wait * 2 / 3 : wait;
		using = -1;
	}

	private boolean killed;

	private boolean fury() {
		return match != null && match.arena().champion() || phase() == 3 && getHealth() < getMaxHealth() * PIT_AT / 2;
	}

	// ---------------------------------------------------------------- picking a move

	private void go(String name) {
		last = name;
		play(name);
	}

	@Override
	protected void fight(ServerLevel level, LivingEntity v) {
		ready--;
		leapReady--;
		pillarReady--;
		grabReady--;
		chargeReady--;
		double d = flat(v.position()) - v.getBbWidth() / 2, a = ahead(v.position());
		if (phase() == 1 ? armed(v, d, a) : bareHanded(v, d, a)) {
			return;
		}
		boolean run = phase() > 1 && d > 7;
		rest(d < 2.4 ? bare("idle") : run ? "run_bare" : bare("walk"));
		if (d < 2.4) {
			face(v.position(), 7);
		} else {
			stride(v.position(), run ? 0.46 : 0.2, 7, GIRTH);
		}
		if (tickCount % (run ? 8 : 16) == 0 && d >= 2.4) {
			sound(SoundEvents.IRON_GOLEM_STEP, 2, 0.5f);
		}
	}

	private boolean armed(LivingEntity v, double d, double a) {
		if (ready > 0 || a < 0.3) {
			return false;
		}
		int r = random.nextInt(10);
		if (d > 13 && d < 60 && has(1)) {
			return use(1, "spear_throw");
		}
		if (d > 13) {
			return false;
		}
		if (d < 4.6 && has(3) && r < 3 && !last.equals("bash")) {
			return use(3, "bash");
		}
		if (d < 5 && has(2) && r < 7 && !last.equals("slash")) {
			return use(2, "slash");
		}
		if (d < 7.5 && has(1) && r < 8 && !last.equals("thrust")) {
			return use(1, "thrust");
		}
		if (d < 8 && has(0)) {
			return use(0, "hammer");
		}
		if (d < 5) {
			for (int i : new int[] { 2, 3, 1 }) {
				if (has(i)) {
					return use(i, i == 2 ? "slash" : i == 3 ? "bash" : "thrust");
				}
			}
		}
		return false;
	}

	private boolean use(int weapon, String clip) {
		using = weapon;
		go(clip);
		return true;
	}

	private boolean bareHanded(LivingEntity v, double d, double a) {
		if (ready > 0) {
			return false;
		}
		if (phase() == 3) {
			if (chargeReady <= 0 && d > 10 && a > 0.4) {
				chargeReady = 160;
				go("roar_bare"); // the wind-up: see act()
				return true;
			}
			if (grabReady <= 0 && d < 4.2 && a > 0.6) {
				grabReady = 200;
				go("grab");
				return true;
			}
		}
		if (pillarReady <= 0 && d > 12 && phase() == 2) {
			pillarReady = 150;
			go("pillar");
			return true;
		}
		if (leapReady <= 0 && d > 7 && d < 50) {
			leapReady = phase() == 3 ? 200 : 110;
			go("leap_ready");
			return true;
		}
		if (d < 4.6 && a > 0.4) {
			go("flurry");
			return true;
		}
		return false;
	}

	// ---------------------------------------------------------------- the moves

	@Override
	protected boolean act(ServerLevel level) {
		if (!busy()) {
			return false;
		}
		t++;
		LivingEntity v = getTarget();
		switch (move) {
			case "drop" -> {
				double k = t / (double) air;
				setPos(from.x, Mth.lerp(k * k, from.y, floor()), from.z);
				if (t >= air) {
					grounded = true;
					setPos(from.x, floor(), from.z);
					rest("idle");
					play("entrance");
					t = 0;
					thud(level, 2.5f);
					wave(position(), 2, 30, 0.2f);
				}
			}
			case "entrance" -> {
				if (t == 72) {
					roar();
					if (match != null) {
						match.arena().roar();
						match.arena().announce(Component.translatable("projecthero.mars_match.kharak.short"), Component.translatable("projecthero.mars_match.kharak.enter")); // short title: the full name overflows the title text on small screens
					}
				}
				if (t >= 126) {
					rested(10);
				}
			}
			case "hammer" -> {
				turn(v, 18, 5);
				if (t == 10) {
					sound(SoundEvents.RAVAGER_ROAR, 2, 0.6f);
				}
				if (t == 26) {
					Vec3 at = floored(pose().spot("hammer"), 4.8);
					sound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 4, 0.5f);
					thud(level, 2);
					dust(level, at, 60, 1.4, 0.35);
					blow(at.add(0, 0.8, 0), 2.9, 1.5f, 0.9, 0.5);
					wave(at, 2, 24, 0.65f);
				}
				done(66, 14);
			}
			case "thrust" -> {
				turn(v, 13, 6);
				if (t == 18) {
					sound(SoundEvents.TRIDENT_THROW.value(), 3, 0.5f);
					hit.clear();
					for (double f = 1.5; f < 9; f += 1.2) {
						poke(local(1, 2.2 - f * 0.12, f), 1.2, 1.15f, 1.1, 0.2);
					}
				}
				done(44, 12);
			}
			case "spear_throw" -> {
				turn(v, 18, 8);
				if (t == 20 && v != null) {
					lose(THROWN, true);
					GladiatorShot.greatSpear(this, local(1.6, 4.4, 1.5), v, 1.3f);
				}
				if (t == 44) {
					lose(THROWN, false);
					sound(SoundEvents.TRIDENT_RETURN, 2, 0.6f);
				}
				done(56, 22);
			}
			case "slash" -> {
				turn(v, 11, 7);
				if (t > 15 && t < 24) {
					turn(v, 24, 3);
				}
				if (t == 15 || t == 27) {
					sound(SoundEvents.PLAYER_ATTACK_SWEEP, 2.5f, 0.5f);
					slide(facing().scale(0.8), GIRTH);
					arc(4.9, -0.05, 1, 0.6, 0.15);
				}
				done(50, 12);
			}
			case "bash" -> {
				turn(v, 9, 8);
				if (t > 8 && t < 14) {
					slide(facing().scale(0.5), GIRTH);
				}
				if (t == 12) {
					sound(SoundEvents.SHIELD_BLOCK, 3, 0.5f);
					sound(SoundEvents.ANVIL_LAND, 1.2f, 0.6f);
					arc(4.4, 0.35, 0.7f, 2, 0.4);
				}
				done(34, 16);
			}
			case "stagger", "stagger_bare" -> {
				if (t >= 46) {
					if (phase() == 1 && brokenWeapons() == 4) {
						entityData.set(PHASE, 2);
						rest("idle_bare");
						play("unarmour");
					} else {
						rested(6);
					}
				}
			}
			case "unarmour" -> unarmour(level);
			case "flurry" -> {
				for (int h : new int[] { 8, 14, 20, 26, 36 }) {
					if (t > h - 5 && t < h - 1) {
						turn(v, 60, 7);
						slide(facing().scale(0.28), GIRTH);
					}
					if (t == h) {
						sound(SoundEvents.PLAYER_ATTACK_STRONG, 2, 0.5f);
						for (LivingEntity e : arc(3.9, 0.35, h == 36 ? 1.2f : 0.35f, h == 36 ? 1.6 : 0.2, h == 36 ? 0.5 : 0.05)) {
							e.invulnerableTime = Math.min(e.invulnerableTime, 13);
						}
					}
				}
				done(54, 34); // winded: hit him now
			}
			case "leap_ready" -> {
				turn(v, 14, 10);
				if (t >= 14) {
					Vec3 at = v == null ? local(0, 0, 10) : v.position().add(v.getDeltaMovement().multiply(6, 0, 6));
					from = position();
					to = inside(at, GIRTH + 0.5);
					air = Mth.clamp((int) (16 + from.distanceTo(to) * 0.45), 20, 34);
					grounded = false;
					rest("leap_air");
					begin("leap_air");
					sound(SoundEvents.BREEZE_JUMP, 3, 0.5f);
					dust(level, from, 40, 1.2, 0.3);
				}
			}
			case "leap_air" -> {
				double k = t / (double) air;
				Vec3 at = from.lerp(to, k);
				setPos(at.x, Mth.lerp(k, from.y, floor()) + 4 * (5 + from.distanceTo(to) * 0.16) * k * (1 - k), at.z);
				ring(level, to, 4.2, t);
				if (t >= air) {
					grounded = true;
					setPos(to.x, floor(), to.z);
					rest("idle_bare");
					play("land");
					t = 0;
					sound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 4, 0.5f);
					thud(level, 2.2f);
					dust(level, to, 80, 2, 0.4);
					blow(to.add(0, 0.6, 0), 4.2, 1.5f, 1, 0.6);
					wave(to, 4, 20, 0.6f);
				}
			}
			case "land" -> done(40, 8);
			case "pillar" -> pillar(level, v);
			case "pound" -> pound(level);
			case "fall" -> fall(level);
			case "roar", "roar_bare" -> {
				turn(v, 34, 6);
				if (t == 10) {
					roar();
				}
				if (phase() == 3 && t >= 34) {
					hit.clear();
					rest("charge");
					begin("charge");
				} else {
					done(60, 8);
				}
			}
			case "charge" -> charge(level, v);
			case "daze" -> {
				if (t % 10 == 0) {
					far(level, ParticleTypes.CRIT, position().add(0, 4.4, 0), 8, 0.5, 0.2, 0.5, 0.1);
				}
				if (t > 80) {
					rested(10);
				}
			}
			case "grab" -> grab(level, v);
			case "death" -> death(level);
			default -> rested(10);
		}
		return true;
	}

	private void turn(@Nullable LivingEntity v, int until, float degrees) {
		if (v != null && t < until) {
			face(v.position(), degrees);
		}
	}

	private void done(int length, int wait) {
		if (t >= length) {
			rested(wait);
		}
	}

	private void thud(ServerLevel level, float strength) {
		AllMightShockwave.shake(level, position(), strength, 14);
		sound(SoundEvents.GENERIC_EXPLODE.value(), 3, 0.5f);
	}

	private void roar() {
		sound(SoundEvents.RAVAGER_ROAR, 5, 0.45f);
		sound(SoundEvents.WARDEN_ROAR, 3, 0.8f);
	}

	/** Everyone in front of him within reach. */
	private List<LivingEntity> arc(double reach, double cos, float share, double push, double lift) {
		List<LivingEntity> out = victims(getBoundingBox().inflate(reach, 4, reach));
		out.removeIf(e -> flat(e.position()) - e.getBbWidth() / 2 > reach || e.getY() > getY() + 5.5 || ahead(e.position()) < cos && flat(e.position()) > 1.2 || !strike(e, share, push, lift));
		return out;
	}

	private void poke(Vec3 at, double reach, float share, double push, double lift) {
		for (LivingEntity e : victims(new net.minecraft.world.phys.AABB(at, at).inflate(reach))) {
			if (hit.add(e.getId())) {
				strike(e, share, push, lift, facing());
			}
		}
	}

	/** A bone's spot put on the floor, at most {@code reach} in front. */
	private Vec3 floored(Vec3 p, double reach) {
		Vec3 d = p.subtract(position()).multiply(1, 0, 1);
		return d.length() > reach ? position().add(d.normalize().scale(reach)) : new Vec3(p.x, floor(), p.z);
	}

	private Vec3 inside(Vec3 p, double girth) {
		if (match == null) {
			return new Vec3(p.x, floor(), p.z);
		}
		Vec3 c = match.arena().centre().getBottomCenter(), d = p.subtract(c).multiply(1, 0, 1);
		double edge = match.arena().floorRadius() - girth - 1;
		return d.length() > edge ? c.add(d.normalize().scale(edge)) : new Vec3(p.x, c.y, p.z);
	}

	/** Where he is about to come down. */
	private void ring(ServerLevel level, Vec3 at, double r, int t) {
		for (int i = 0; i < 16; i++) {
			double a = Math.PI * 2 * i / 16 + t * 0.05;
			far(level, MARK, at.add(Math.cos(a) * r, 0.15, Math.sin(a) * r), 1, 0, 0, 0, 0);
		}
	}

	private void shards(ServerLevel level, Vec3 at, int n) {
		far(level, new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.NETHERITE_SCRAP)), at, n, 0.5, 0.5, 0.5, 0.25);
		far(level, ParticleTypes.CRIT, at, n, 0.6, 0.6, 0.6, 0.4);
	}

	private void unarmour(ServerLevel level) {
		if (t == 22 || t == 48) {
			lose(t == 22 ? HELM : CUIRASS, true);
			sound(SoundEvents.ANVIL_LAND, 2.5f, 0.6f);
			sound(SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 3, 0.5f);
			shards(level, position().add(0, t == 22 ? 4.6 : 3.6, 0), 40);
		}
		if (t == 64) {
			roar();
			thud(level, 1.6f);
			wave(position(), 2, 26, 0.5f);
			if (match != null) {
				match.arena().roar();
				match.arena().announce(Component.empty(), Component.translatable("projecthero.mars_match.kharak.rage"));
			}
			if (match instanceof Matches.Champion c) {
				c.cover();
			}
		}
		if (t >= 104) {
			lose(HELM | CUIRASS, true);
			rested(6);
		}
	}

	/** Tears a pillar out of the ground (a standing one, if there is one near) and throws it. */
	private void pillar(ServerLevel level, @Nullable LivingEntity v) {
		turn(v, 38, 7);
		if (t == 6 && match != null) {
			TrialHazards h = match.arena().hazards();
			int best = -1;
			double least = 24;
			for (int id : h.pillars()) {
				Vec3 top = h.pillarTop(id);
				if (top != null && flat(top) < least) {
					least = flat(top);
					best = id;
				}
			}
			if (best >= 0) {
				h.breakPillar(best);
			}
			dust(level, local(0, 0, 1.6), 50, 1, 0.4);
			sound(SoundEvents.DEEPSLATE_BREAK, 4, 0.5f);
		}
		if (t == 19) {
			sound(SoundEvents.GRINDSTONE_USE, 2, 0.5f);
		}
		if (t >= 19 && t < 40 && v != null && t % 2 == 0) {
			ring(level, new Vec3(v.getX(), floor(), v.getZ()), 2.6, t);
		}
		if (t == 40) {
			Vec3 at = v == null ? local(0, 1, 20) : v.position().add(v.position().subtract(v.xOld, v.yOld, v.zOld).multiply(8, 0, 8)).add(0, 1, 0);
			GladiatorShot.pillar(this, local(0, 5.4, 1), at, 1.6f);
		}
		done(58, 14);
	}

	/** Both fists into the floor until it gives. */
	private void pound(ServerLevel level) {
		if (t == 14 || t == 26 || t == 38 || t == 50) {
			thud(level, 1.5f + t / 25f);
			sound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 4, 0.45f);
			dust(level, local(0, 0, 1.8), 70, 1.8 + t / 25.0, 0.4);
			wave(local(0, 0, 1.5), 2, 12 + t / 3.0, 0.5f);
		}
		if (t >= 62) {
			entityData.set(PHASE, 3);
			if (match != null) {
				match.arena().hazards().collapse();
				match.arena().hush(20 * 60 * 30);
			}
			from = position();
			grounded = false;
			fury = 0;
			rest("fall");
			begin("fall");
		}
	}

	/** Down with the floor. {@code fury} counts how fast he drops. */
	private void fall(ServerLevel level) {
		double floor = floor();
		if (match == null || t > 20 && floor < from.y - 2) {
			fury++;
			Vec3 at = match == null ? position() : inside(position(), 4);
			double y = getY() - Math.min(1.6, fury * 0.06);
			setPos(at.x, Math.max(floor, y), at.z);
			if (y <= floor) {
				grounded = true;
				rest("idle_bare");
				play("land");
				t = 0;
				chargeReady = 30;
				thud(level, 2.5f);
				dust(level, position(), 100, 2.5, 0.4);
				if (match != null) {
					match.arena().announce(Component.empty(), Component.translatable("projecthero.mars_match.kharak.pit"));
				}
			}
		} else if (t > 200) {
			grounded = true; // the floor didn't go: fight on up here
			rested(10);
		}
	}

	private void charge(ServerLevel level, @Nullable LivingEntity v) {
		if (v != null && t < 50 && ahead(v.position()) > 0.5) {
			face(v.position(), 1.6f);
		}
		if (t % 4 == 0) {
			sound(SoundEvents.IRON_GOLEM_STEP, 3, 0.5f);
			dust(level, position(), 10, 0.8, 0.2);
		}
		for (LivingEntity e : victims(getBoundingBox().inflate(3, 3, 3))) {
			if (flat(e.position()) - e.getBbWidth() / 2 < 2.1 && e.getY() < getY() + 5 && hit.add(e.getId()) && strike(e, 1.5f, 1.7, 0.55, facing())) {
				sound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 3, 0.5f);
			}
		}
		Vec3 next = position().add(facing().scale(0.8));
		boolean wall = match != null && next.subtract(match.arena().centre().getBottomCenter()).horizontalDistance() > match.arena().floorRadius() - GIRTH - 1;
		if (wall) {
			thud(level, 2);
			sound(SoundEvents.DEEPSLATE_BREAK, 4, 0.5f);
			dust(level, local(0, 2, 1.5), 60, 1, 0.3);
			rest("daze");
			begin("daze");
			match.arena().cheer(2);
		} else if (t > 70) {
			rested(8);
		} else {
			setPos(next.x, floor(), next.z);
		}
	}

	private void grab(ServerLevel level, @Nullable LivingEntity v) {
		turn(v, 9, 8);
		if (t == 12) {
			held = null;
			for (LivingEntity e : arc(3.9, 0.5, 0.4f, 0, 0)) {
				if (held == null && e.getBbHeight() < 3 && e.getBbWidth() < 1.6 && e.isAlive() && !SquadKnockdown.isKnocked(e)) {
					held = e;
				} else {
					shove(e, e.position().subtract(position()), 1, 0.3);
				}
			}
			struggle = 0;
			if (held != null) {
				held.stopRiding();
				held.startRiding(this, true);
				sound(SoundEvents.PLAYER_ATTACK_CRIT, 2, 0.5f);
			}
		}
		if (t > 12 && held != null) {
			if (!held.isAlive() || held.isRemoved() || SquadKnockdown.isKnocked(held) || held.level() != level()) {
				drop();
			} else if (struggle > getMaxHealth() * 0.012f) {
				sound(SoundEvents.RAVAGER_HURT, 3, 0.5f);
				drop();
				rested(26);
				return;
			} else if (held.getVehicle() != this) {
				held.startRiding(this, true);
			}
			if (held instanceof ServerPlayer p && t % 5 == 0) { // over the game's own "press Shift to dismount"
				p.displayClientMessage(Component.translatable("projecthero.mars_match.kharak.grabbed"), true);
			}
			if (held != null && t >= 22 && t <= 46 && t % 8 == 6) {
				strike(held, 0.35f, 0, 0);
				sound(SoundEvents.PLAYER_HURT_SWEET_BERRY_BUSH, 2, 0.6f);
			}
			if (held != null && t == 54) {
				LivingEntity e = held;
				drop();
				Vec3 at = local(0, 0.1, 2.6);
				e.teleportTo(at.x, at.y, at.z);
				e.invulnerableTime = 0;
				strike(e, 1.4f, 1.2, 0.5, facing());
				sound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 3, 0.6f);
				dust(level, at, 50, 1, 0.3);
			}
		}
		if (t == 14 && held == null) {
			t = 54; // closed on nothing
		}
		done(70, 20);
	}

	private void drop() {
		if (held != null) {
			LivingEntity e = held;
			held = null;
			if (e.getVehicle() == this) {
				e.stopRiding();
			}
		}
	}

	private void death(ServerLevel level) {
		if (t == 34 || t == 122) {
			thud(level, t == 34 ? 1.4f : 2.4f);
			dust(level, position(), t == 34 ? 40 : 100, 1.8, 0.3);
		}
		if (t == 84) {
			sound(SoundEvents.PLAYER_ATTACK_STRONG, 3, 0.4f); // a fist on his chest: the salute
		}
		if (t == 126 && match != null) {
			match.arena().hush(0);
			match.arena().roar();
		}
		if (t > 300) {
			far(level, ParticleTypes.POOF, position().add(0, 1, 0), 80, 2, 0.8, 2, 0.05);
			discard();
		}
	}

	/** The match may end now: he has had his scene. */
	boolean laidToRest() {
		return in("death") && t > 190;
	}

	// ---------------------------------------------------------------- being hit

	@Override
	protected boolean untouchable() {
		return in("drop") || in("entrance") || in("unarmour") || in("pound") || in("fall") || in("death");
	}

	private int weapon(@Nullable String bone) {
		for (int i = 0; i < 4; i++) {
			if (WEAPONS[i].equals(bone)) {
				return i;
			}
		}
		return -1;
	}

	@Override
	protected float taken(DamageSource source, float amount) {
		if (in("daze")) {
			return amount * SOFT;
		}
		if (phase() > 1) {
			return amount;
		}
		int w = weapon(hitBone);
		Vec3 at = source.getSourcePosition();
		float k = 1;
		if (w >= 0 && w != 3 || in("hammer") && t > 26 && t < 48) {
			k = SOFT; // on a weapon, or the hammer stuck in the floor
		} else if (has(3) && !busy() && at != null && ahead(at) > 0.3) {
			k = 0.5f;
			sound(SoundEvents.SHIELD_BLOCK, 1.5f, 0.5f);
		}
		int on = w >= 0 ? w : in("hammer") ? 0 : using >= 0 ? using : has(3) && k < 1 ? 3 : -1;
		if (on >= 0) {
			tally[on] += amount * (w >= 0 ? 3 : 1);
		}
		return amount * k;
	}

	@Override
	protected void actuallyHurt(DamageSource source, float amount) {
		super.actuallyHurt(source, amount);
		if (held != null && source.getEntity() != null) {
			struggle += amount;
		}
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !(level() instanceof ServerLevel level) || phase() == 3) {
			return;
		}
		if (getHealth() <= stepAt()) {
			setHealth(Math.max(1, stepAt()));
			boolean busyFalling = in("stagger") || in("stagger_bare") || in("leap_air") || in("leap_ready");
			if (!busyFalling) {
				if (phase() == 1) {
					breakWeapon(level);
				} else {
					lose(THROWN, true);
					play("pound");
				}
			}
		}
	}

	/** The weapon that took the most goes. */
	private void breakWeapon(ServerLevel level) {
		int worst = -1;
		for (int i = 0; i < 4; i++) {
			if (has(i) && (worst < 0 || tally[i] > tally[worst])) {
				worst = i;
			}
		}
		if (worst < 0) {
			return;
		}
		Vec3 at = pose().spot(WEAPONS[worst]);
		lose(1 << worst, true);
		lose(THROWN, false);
		tally[worst] = 0;
		using = -1;
		shards(level, at, 60);
		sound(SoundEvents.ITEM_BREAK, 4, 0.5f);
		sound(SoundEvents.ANVIL_DESTROY, 2.5f, 0.6f);
		sound(SoundEvents.RAVAGER_HURT, 4, 0.5f);
		play("stagger");
		if (match != null) {
			match.arena().cheer(5);
			match.arena().roar();
			match.arena().announce(Component.empty(), Component.translatable("projecthero.mars_match.kharak.break." + WEAPONS[worst]));
		}
	}

	@Override
	public void die(DamageSource source) {
		if (!in("death")) {
			drop();
			super.die(source);
			if (phase() < 3) {
				lose(15 | HELM | CUIRASS, true);
			}
			play("death");
			sound(SoundEvents.RAVAGER_DEATH, 4, 0.45f);
		}
	}

	@Override
	protected void tickDeath() {
		if (level() instanceof ServerLevel level) {
			if (!in("death")) {
				play("death");
			}
			if (getY() > floor()) {
				setPos(getX(), Math.max(floor(), getY() - 0.8), getZ());
			}
			act(level);
		}
	}

	@Override
	public void remove(RemovalReason reason) {
		drop();
		super.remove(reason);
	}

	// ---------------------------------------------------------------- holding somebody

	@Override
	protected boolean canAddPassenger(Entity e) {
		return getPassengers().isEmpty();
	}

	@Override
	public boolean hasExactlyOnePlayerPassenger() {
		return false; // or he would leave with a player who logs out in his grip
	}

	@Override
	protected void positionRider(Entity e, MoveFunction move) {
		Vec3 at = local(0, 2.9 - e.getBbHeight() * 0.35, 2);
		move.accept(e, at.x, at.y, at.z);
	}

	@Override
	public LivingEntity getControllingPassenger() {
		return null;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return random.nextInt(3) == 0 ? SoundEvents.RAVAGER_HURT : SoundEvents.PLAYER_ATTACK_STRONG;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return null;
	}

	@Override
	protected float getSoundVolume() {
		return 2;
	}

	@Override
	public float getVoicePitch() {
		return 0.5f;
	}
}
