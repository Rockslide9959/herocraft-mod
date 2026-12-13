package com.projecthero.mod.viltrumite;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.event.boss.BossThreat;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * v0.18.7: the named Viltrumites -- the scout, Anissa, Lucan and Vidor, Kregg, Thula, Conquest and Thragg. Each has its own skin, its
 * kind's numbers ({@link ViltrumKind}), a boss bar for everyone within 64 blocks, the shared {@link BossThreat} table (it switches
 * targets to whoever hurts it most) and its signature moves on top of the soldier's combo, grab, dive and clap:
 *
 * <ul>
 * <li><b>Anissa</b>: six-hit combos, short dash cooldowns, the <b>chain dive</b> (three dive slams in a row).</li>
 * <li><b>Lucan and Vidor</b>: the <b>pincer</b> (both dash through the target from opposite sides); when one dies the other is
 * enraged (+35% damage, +25% speed).</li>
 * <li><b>Kregg</b>: the <b>quake</b> (a ground slam, radius 7, hits everyone on the ground), and his grab drives you into the ground
 * instead of throwing you. Slow and heavy.</li>
 * <li><b>Thula</b>: stays in the air above you, <b>chain dives</b>, and the <b>scream</b> (a clap reaching 16 blocks).</li>
 * <li><b>Conquest</b>: all of it, the <b>rampage</b> (an eight-hit combo) and, below half health, his armour off: faster and harder,
 * but he takes 10% more.</li>
 * <li><b>Thragg</b>: three phases (66% and 33%): phase 2 calls two soldiers and claps more; phase 3 the rampage and the <b>planet
 * breaker</b> (he rises 22 blocks, a red ring marks where he will land, radius 10). His health grows with the number of fighters
 * ({@link #scaleForFighters}).</li>
 * </ul>
 * Bosses never flee. One hit takes at most {@link ViltrumKind#hitCap} of their max health.
 */
public class ViltrumiteBossEntity extends ViltrumiteEntity {
	private static final int S_CHAIN = 1, S_QUAKE = 2, S_PINCER = 3, S_RAMPAGE = 4, S_SCREAM = 5, S_BREAKER = 6, S_SUMMON = 7;

	private final ViltrumKind kind;
	private final BossThreat threat = new BossThreat(this).range(64).holdWhile(() -> act != Act.NONE);
	private final ServerBossEvent bar;
	private final Set<UUID> fighters = new HashSet<>();
	private int special, chainLeft, specialCd = 60, summonsLeft;
	private Vec3 breakerAt;
	private UUID partner;
	private boolean enraged, armourOff;
	private int phase = 1;
	/** Thragg: the most fighters his health was scaled for. */
	private int scaledFor = 1;
	/** Frozen in a cutscene (the scout's speech, Thragg's arrival): no brain. */
	private int frozenT;
	/** Flying away (the scout escaping, Thragg leaving a fight he won). */
	private boolean leaving;
	private int leaveT;
	/** Thragg in the Viltrum arena: the arena centre, else null. */
	private BlockPos arena;
	private final int[] arenaEmpty = { 0 };

	public ViltrumiteBossEntity(EntityType<? extends ViltrumiteBossEntity> type, Level level, ViltrumKind kind) {
		super(type, level);
		this.kind = kind;
		this.comboHits = kind == ViltrumKind.ANISSA ? 6 : kind == ViltrumKind.KREGG ? 3 : 4;
		this.summonsLeft = kind == ViltrumKind.THRAGG ? 1 : 0;
		this.bar = new ServerBossEvent(Component.translatable(kind.langKey()), kind == ViltrumKind.THRAGG ? BossEvent.BossBarColor.RED
				: BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);
		this.xpReward = kind == ViltrumKind.THRAGG ? 1500 : 400;
		setPersistenceRequired();
	}

	@Override
	public ViltrumKind kind() {
		return kind;
	}

	public BossThreat threat() {
		return threat;
	}

	public Set<UUID> fighters() {
		return fighters;
	}

	public int phase() {
		return phase;
	}

	public void setPartner(UUID partner) {
		this.partner = partner;
	}

	public boolean enraged() {
		return enraged;
	}

	public void freeze(int ticks) {
		frozenT = ticks;
	}

	public boolean frozen() {
		return frozenT > 0;
	}

	public void leave() {
		leaving = true;
		leaveT = 0;
		setTarget(null);
		dropEverything();
	}

	public boolean leaving() {
		return leaving;
	}

	public void setArena(BlockPos centre) {
		this.arena = centre;
	}

	public BlockPos arena() {
		return arena;
	}

	@Override
	protected boolean canFlee() {
		return false;
	}

	// ---------------------------------------------------------------- Thragg's health

	/** Thragg: max health = base x (1 + 0.65 per extra fighter), only ever growing, the share of health kept. */
	public void scaleForFighters(int n) {
		n = Math.max(1, n);
		if (n <= scaledFor && getMaxHealth() > 0 && tickCount > 1) {
			return;
		}
		float share = getMaxHealth() > 0 ? getHealth() / getMaxHealth() : 1f;
		double max = healthFor(kind, n);
		getAttribute(Attributes.MAX_HEALTH).setBaseValue(max);
		setHealth((float) (max * share));
		scaledFor = n;
	}

	public static double healthFor(ViltrumKind kind, int fighters) {
		return kind.health * (1 + 0.65 * (Math.max(1, fighters) - 1));
	}

	public int scaledFor() {
		return scaledFor;
	}

	// ---------------------------------------------------------------- the brain

	@Override
	protected boolean serverOverride() {
		if (leaving) {
			leaveT++;
			setPoseId(POSE_RISE);
			setDeltaMovement(new Vec3(0, Math.min(2.0, 0.2 + leaveT * 0.05), 0));
			if (level() instanceof ServerLevel sl && leaveT % 2 == 0) {
				sl.sendParticles(ParticleTypes.CLOUD, getX(), getY(), getZ(), 3, 0.2, 0.2, 0.2, 0.02);
			}
			if (leaveT > 90 || getY() > level().getMaxBuildHeight() + 32) {
				discard();
			}
			return true;
		}
		if (frozenT > 0) {
			frozenT--;
			setDeltaMovement(getDeltaMovement().scale(0.5));
			setPoseId(POSE_CROSSED);
			return true;
		}
		tickBar();
		threat.tick(); // the shared table: whoever hurts it most becomes the target
		if (tickCount % 20 == 0) {
			if (arena != null && ThraggDuel.checkLost(this, arenaEmpty)) {
				leave();
				return true;
			}
			checkPhases();
			if (kind == ViltrumKind.THRAGG && arena == null) {
				scaleForFighters(countFighters(64));
			}
			if (partner != null && !enraged && level() instanceof ServerLevel sl) {
				Entity p = sl.getEntity(partner);
				if (p == null || !p.isAlive()) {
					enrage();
				}
			}
		}
		specialCd--;
		return false;
	}


	public int countFighters(double range) {
		int n = 0;
		for (Player p : level().players()) {
			if (!p.isSpectator() && !p.isCreative() && p.isAlive() && p.distanceToSqr(this) < range * range) {
				n++;
			}
		}
		return n;
	}

	private void tickBar() {
		if (tickCount % 10 != 0 || !(level() instanceof ServerLevel sl)) {
			return;
		}
		bar.setProgress(getHealth() / getMaxHealth());
		MutableName name = new MutableName();
		bar.setName(name.of());
		for (ServerPlayer p : sl.players()) {
			if (p.distanceToSqr(this) < 64 * 64 && p.isAlive()) {
				bar.addPlayer(p);
			} else {
				bar.removePlayer(p);
			}
		}
		for (ServerPlayer p : Set.copyOf(bar.getPlayers())) {
			if (p.level() != level()) {
				bar.removePlayer(p);
			}
		}
	}

	private final class MutableName {
		Component of() {
			Component n = Component.translatable(kind.langKey());
			if (enraged) {
				return Component.empty().append(n).append(Component.translatable("boss.projecthero.viltrumite.enraged").withStyle(ChatFormatting.RED));
			}
			if (kind == ViltrumKind.THRAGG && phase > 1) {
				return Component.empty().append(n).append(Component.translatable("boss.projecthero.thragg.phase", phase));
			}
			return n;
		}
	}

	private void checkPhases() {
		float share = getHealth() / getMaxHealth();
		if (kind == ViltrumKind.THRAGG) {
			int want = share < 0.33f ? 3 : share < 0.66f ? 2 : 1;
			if (want > phase) {
				phase = want;
				roar();
				if (phase == 2) {
					special = S_SUMMON;
					start(Act.SPECIAL);
				}
			}
		} else if (kind == ViltrumKind.CONQUEST && share < 0.5f && !armourOff) {
			armourOff = true;
			phase = 2;
			roar();
			getAttribute(Attributes.ARMOR).setBaseValue(kind.armour * 0.5);
			getAttribute(Attributes.FLYING_SPEED).setBaseValue(kind.speed * 1.3);
			if (level() instanceof ServerLevel sl) {
				sl.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1, getZ(), 30, 0.5, 0.8, 0.5, 0.05);
			}
		}
	}

	private void roar() {
		playSound(SoundEvents.RAVAGER_ROAR, 3f, 0.7f);
		slam(6, punch() * 0.4f, 0.6);
	}

	private void enrage() {
		enraged = true;
		getAttribute(Attributes.FLYING_SPEED).setBaseValue(kind.speed * 1.25);
		roar();
	}

	@Override
	protected float punch() {
		float p = super.punch();
		if (enraged) {
			p *= 1.35f;
		}
		if (armourOff) {
			p *= 1.25f;
		}
		if (kind == ViltrumKind.THRAGG && phase == 3) {
			p *= 1.2f;
		}
		return p;
	}

	@Override
	protected int comboGap() {
		return kind == ViltrumKind.ANISSA || special == S_RAMPAGE ? 3 : kind == ViltrumKind.KREGG ? 7 : 5;
	}

	@Override
	protected double diveHeight() {
		return chainLeft > 0 ? 6 : kind == ViltrumKind.THULA ? 12 : 10;
	}

	@Override
	protected double slamRadius() {
		return kind == ViltrumKind.KREGG || kind == ViltrumKind.CONQUEST || kind == ViltrumKind.THRAGG ? 6 : 4.5;
	}

	@Override
	protected void chase(LivingEntity t) {
		if (kind == ViltrumKind.THULA && act == Act.NONE && distanceTo(t) < 20) {
			// she keeps to the air: hover 7 above and circle
			face(t.getEyePosition());
			double a = tickCount * 0.04;
			Vec3 spot = t.position().add(Math.cos(a) * 5, 7, Math.sin(a) * 5);
			setPoseId(POSE_HOVER);
			steer(spot, speed(), 0.2);
			if (!pickMove(t, distanceTo(t))) {
				if (distanceTo(t) < 3.2) {
					pickBasic(t, distanceTo(t));
				}
			}
			return;
		}
		super.chase(t);
	}

	@Override
	protected boolean pickMove(LivingEntity t, double dist) {
		if (specialCd > 0) {
			return false;
		}
		int pick = 0;
		switch (kind) {
			case ANISSA -> pick = dist > 4 && dist < 18 && random.nextInt(25) == 0 ? S_CHAIN : 0;
			case LUCAN, VIDOR -> pick = partner != null && !enraged && dist < 14 && random.nextInt(40) == 0 ? S_PINCER : 0;
			case KREGG -> pick = dist < 8 && random.nextInt(25) == 0 ? S_QUAKE : 0;
			case THULA -> pick = random.nextInt(30) == 0 ? (random.nextBoolean() ? S_CHAIN : S_SCREAM) : 0;
			case CONQUEST -> pick = random.nextInt(25) != 0 ? 0 : dist < 3.5 ? S_RAMPAGE : dist < 9 ? S_QUAKE : S_CHAIN;
			case THRAGG -> {
				if (random.nextInt(phase == 3 ? 18 : 28) == 0) {
					pick = phase == 3 && random.nextInt(3) == 0 ? S_BREAKER : dist < 3.5 && phase >= 2 ? S_RAMPAGE : dist < 9 ? S_QUAKE : S_CHAIN;
				}
			}
			default -> {
			}
		}
		if (pick == 0) {
			return false;
		}
		startSpecial(pick);
		if (pick == S_PINCER && level() instanceof ServerLevel sl && sl.getEntity(partner) instanceof ViltrumiteBossEntity mate && mate.act == Act.NONE) {
			mate.setTarget(t);
			mate.startSpecial(S_PINCER);
		}
		return true;
	}

	void startSpecial(int s) {
		special = s;
		specialCd = s == S_BREAKER ? 300 : 120;
		if (s == S_CHAIN) {
			chainLeft = 2;
			start(Act.DIVE_RISE);
		} else if (s == S_RAMPAGE) {
			comboHits = 8;
			start(Act.COMBO);
		} else if (s == S_SCREAM) {
			start(Act.CLAP_WIND);
		} else {
			start(Act.SPECIAL);
		}
	}

	@Override
	protected void endAct() {
		if (act == Act.SLAM_REST && chainLeft > 0) {
			chainLeft--;
			start(Act.DIVE_RISE);
			return;
		}
		if (special == S_RAMPAGE) {
			comboHits = kind == ViltrumKind.ANISSA ? 6 : kind == ViltrumKind.KREGG ? 3 : 4;
		}
		special = 0;
		super.endAct();
	}

	@Override
	protected void tickClap(LivingEntity t, double range, double cone) {
		if (special == S_SCREAM || kind == ViltrumKind.THULA) {
			super.tickClap(t, 16, 0.65);
		} else {
			super.tickClap(t, range, cone);
		}
	}

	@Override
	protected void tickSpecial(LivingEntity t) {
		switch (special) {
			case S_QUAKE -> tickQuake();
			case S_PINCER -> tickPincer(t);
			case S_BREAKER -> tickBreaker(t);
			case S_SUMMON -> tickSummon();
			default -> endAct();
		}
	}

	/** Down to the ground, a 20-tick ring of dust, then the slam: everyone on the ground within the radius. */
	private void tickQuake() {
		double r = kind == ViltrumKind.KREGG ? 7 : 9;
		setPoseId(actT < 20 ? POSE_RISE : POSE_SLAM);
		if (actT < 20) {
			setDeltaMovement(new Vec3(0, onGround() ? 0 : -0.6, 0));
			if (level() instanceof ServerLevel sl && actT % 4 == 0) {
				ring(sl, position(), r, new DustParticleOptions(new Vector3f(0.6f, 0.45f, 0.3f), 1.5f));
			}
			return;
		}
		if (actT == 20) {
			slam(r, punch() * 0.9f, 1.0);
		}
		if (actT >= 32) {
			endAct();
		}
	}

	/** Both twins take a side of the target, then dash through them. */
	private void tickPincer(LivingEntity t) {
		if (t == null) {
			endAct();
			return;
		}
		Vec3 side = new Vec3(-(t.getZ() - getZ()), 0, t.getX() - getX()).normalize();
		if (kind == ViltrumKind.VIDOR) {
			side = side.scale(-1);
		}
		if (actT < 20) {
			setPoseId(POSE_HOVER);
			steer(t.position().add(side.scale(5)).add(0, 1, 0), speed() * 2, 0.4);
			face(t.getEyePosition());
			return;
		}
		setPoseId(POSE_FLY);
		steer(t.position().add(side.scale(-6)).add(0, 1, 0), 2.0, 0.7);
		if (actT < 32 && distanceTo(t) < 2.2 && actT % 4 == 0) {
			hitWith(t, punch() * 1.1f, 1.2, 0.3);
		}
		if (actT >= 34) {
			endAct();
		}
	}

	/** Thragg's planet breaker: up 22, a red ring where he'll land, the dive, a radius-10 blast. */
	private void tickBreaker(LivingEntity t) {
		if (actT == 1) {
			breakerAt = t != null ? t.position() : position();
			playSound(SoundEvents.WITHER_SPAWN, 2f, 0.6f);
		}
		if (breakerAt == null) {
			endAct();
			return;
		}
		if (level() instanceof ServerLevel sl && actT % 3 == 0) {
			ring(sl, breakerAt.add(0, 0.2, 0), 10, new DustParticleOptions(new Vector3f(1f, 0.1f, 0.1f), 2f));
		}
		if (actT < 40) {
			setPoseId(POSE_RISE);
			steer(breakerAt.add(0, 22, 0), 1.2, 0.3);
			return;
		}
		setPoseId(POSE_DIVE);
		steer(breakerAt, 2.6, 0.8);
		if (onGround() || verticalCollision || position().distanceToSqr(breakerAt) < 4 || actT > 75) {
			slam(10, punch() * 1.2f, 1.4);
			if (level() instanceof ServerLevel sl) {
				sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY(), getZ(), 4, 3, 0.5, 3, 0);
			}
			breakerAt = null;
			act = Act.SLAM_REST;
			actT = 0;
		}
	}

	/** Thragg calls two soldiers down. */
	private void tickSummon() {
		setPoseId(POSE_CROSSED);
		setDeltaMovement(getDeltaMovement().scale(0.5));
		if (actT == 10 && summonsLeft > 0 && level() instanceof ServerLevel sl) {
			summonsLeft--;
			for (int i = 0; i < 2; i++) {
				ViltrumiteEntity v = ViltrumiteMod.VILTRUMITE.create(sl);
				if (v != null) {
					double a = random.nextDouble() * Math.PI * 2;
					v.moveTo(getX() + Math.cos(a) * 6, getY() + 8, getZ() + Math.sin(a) * 6, 0, 0);
					v.setVariant(random.nextInt(VARIANTS));
					v.addTag(TAG);
					v.setPersistenceRequired();
					v.setTarget(getTarget());
					sl.addFreshEntity(v);
				}
			}
			sl.playSound(null, getX(), getY(), getZ(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 2f, 1.2f);
		}
		if (actT >= 30) {
			endAct();
		}
	}

	private static void ring(ServerLevel sl, Vec3 c, double r, DustParticleOptions dust) {
		int n = (int) (r * 6);
		for (int i = 0; i < n; i++) {
			double a = i * Math.PI * 2 / n;
			sl.sendParticles(dust, c.x + Math.cos(a) * r, c.y + 0.1, c.z + Math.sin(a) * r, 1, 0, 0, 0, 0);
		}
	}

	@Override
	protected void onGrabRelease(LivingEntity g) {
		if (kind != ViltrumKind.KREGG) {
			super.onGrabRelease(g);
			return;
		}
		if (actT == 24) {
			// Kregg drives them into the ground
			g.hurt(damageSources().mobAttack(this), punch() * 0.6f);
			g.setDeltaMovement(0, -2.5, 0);
			g.hurtMarked = true;
			if (level() instanceof ServerLevel sl) {
				sl.sendParticles(ParticleTypes.EXPLOSION, g.getX(), g.getY(), g.getZ(), 2, 0.3, 0.1, 0.3, 0);
			}
			playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.2f, 0.8f);
		}
	}

	// ---------------------------------------------------------------- hurt and death

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (frozenT > 0 || leaving) {
			return false;
		}
		float cap = getMaxHealth() * kind.hitCap;
		if (cap > 0) {
			amount = Math.min(amount, cap);
		}
		if (armourOff) {
			amount *= 1.1f;
		}
		boolean hurt = super.hurt(source, amount);
		if (hurt) {
			threat.record(source, amount);
			if (source.getEntity() instanceof Player p) {
				fighters.add(p.getUUID());
			}
		}
		return hurt;
	}

	@Override
	public void remove(RemovalReason reason) {
		bar.removeAllPlayers();
		super.remove(reason);
	}


	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		if (partner != null) {
			tag.putUUID("Partner", partner);
		}
		tag.putBoolean("Enraged", enraged);
		tag.putInt("ScaledFor", scaledFor);
		if (arena != null) {
			tag.put("Arena", NbtUtils.writeBlockPos(arena));
		}
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		partner = tag.hasUUID("Partner") ? tag.getUUID("Partner") : null;
		enraged = tag.getBoolean("Enraged");
		scaledFor = Math.max(1, tag.getInt("ScaledFor"));
		arena = NbtUtils.readBlockPos(tag, "Arena").orElse(null);
	}
}
