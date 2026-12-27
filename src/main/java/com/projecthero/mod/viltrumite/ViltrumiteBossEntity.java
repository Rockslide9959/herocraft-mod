package com.projecthero.mod.viltrumite;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * v0.18.7, revamped v0.18.8: the named Viltrumites -- the scout, Anissa, Lucan and Vidor, Kregg, Thula, Conquest and Thragg. Each has its
 * kind's numbers ({@link ViltrumKind}), a boss bar for everyone within 64 blocks, the shared
 * {@link com.projecthero.mod.event.boss.BossThreat} table (from {@link ViltrumiteEntity}: it switches targets to whoever hurts it most),
 * the soldier's whole kit (combo, grab and throw, Grab and Drag, Hammer Fist, dive, clap, dashes, the Clash) and, since
 * v0.18.8, its own signature moves and lines (see {@code docs/VILTRUM_INVASION_DESIGN.md}):
 *
 * <ul>
 * <li><b>Anissa</b> (cruel, quick): Chain Dive, <b>Backbreaker</b>.</li>
 * <li><b>Lucan and Vidor</b> (brothers): Pincer, <b>Ping-Pong</b> (they bat the target between them), <b>Twin Dive</b>; the survivor
 * enrages.</li>
 * <li><b>Kregg</b> (a brute): Quake, the ground-drive grab, <b>Pile Driver</b>, <b>Shoulder Charge</b>.</li>
 * <li><b>Thula</b> (a hunter in the sky): she circles you within reach and climbs for a Chain Dive every few seconds, Scream, <b>Talon Rake</b> (three flybys), <b>Sky Drop</b>.</li>
 * <li><b>Conquest</b> (a war-dog): Rampage, the long Grab and Drag, <b>Bring It</b> (a guard, then the answer), <b>Headbutt</b>; at
 * half health he stops holding back.</li>
 * <li><b>Thragg</b> (the Grand Regent): three phases, Planet Breaker, summons, <b>Regent's Command</b>, <b>Force Pulse</b>, and in
 * phase 3 <b>Bloodlust</b>. His health grows with the number of fighters ({@link #scaleForFighters}).</li>
 * </ul>
 * Rendered on the player model with PlanetMinecraft skins ({@code client/viltrumite/ViltrumiteRenderer}), the Scout on GeckoLib ({@code ViltrumiteBossRenderer}); the pose ids drive the limbs. One hit
 * takes at most {@link ViltrumKind#hitCap} of their max health; nobody flees.
 */
public class ViltrumiteBossEntity extends ViltrumiteEntity implements GeoEntity {
	static final int S_CHAIN = 1, S_QUAKE = 2, S_PINCER = 3, S_RAMPAGE = 4, S_SCREAM = 5, S_BREAKER = 6, S_SUMMON = 7,
			S_BACKBREAK = 9, S_PINGPONG = 10, S_TWINDIVE = 11, S_PILEDRIVER = 12, S_CHARGE = 13, S_RAKE = 14, S_SKYDROP = 15, S_BRINGIT = 17,
			S_HEADBUTT = 18, S_COMMAND = 19, S_PULSE = 20, S_RECEIVE = 21, S_LASH = 22;
	/** v0.18.8 Braid Lash: wind-up ticks, then the strike, the end, and the reach (blocks, centre to centre). */
	static final int LASH_WIND = 14, LASH_END = 26;
	static final double LASH_REACH = 4.2;

	/** Synced: the phase (Thragg 1..3; Conquest 2 = armour off) -- the renderer hides Conquest's armour and lights Thragg's bloodlust. */
	private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(ViltrumiteBossEntity.class, EntityDataSerializers.INT);
	/** v0.18.8: Thula's Braid Lash target (entity id), -1 when she is not lashing (the client swings the braid at it). */
	private static final EntityDataAccessor<Integer> LASH = SynchedEntityData.defineId(ViltrumiteBossEntity.class, EntityDataSerializers.INT);

	private final ViltrumKind kind;
	private final ServerBossEvent bar;
	private final Set<UUID> fighters = new HashSet<>();
	private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
	private int special, chainLeft, specialCd = 60, summonsLeft, rakeLeft, passes;
	private Vec3 breakerAt, chargeDir = Vec3.ZERO;
	private UUID partner;
	private boolean enraged, armourOff;
	/** Ping-Pong: whose turn it is to hit the target next. */
	private ViltrumiteBossEntity hitter;
	/** Bring It: who hit him during the guard and how hard. */
	private final Map<UUID, Float> guardHits = new HashMap<>();
	/** Thragg: the most fighters his health was scaled for. */
	private int scaledFor = 1;
	/** Thragg in the Viltrum arena: the arena centre, else null. */
	private BlockPos arena;
	private final int[] arenaEmpty = { 0 };
	/** Lines: the first one done, the next "move" line allowed at, the low-health line done, a queued reply (key, at tick). */
	private boolean saidOpen, saidLow;
	private int nextLineAt;
	private String replyKey;
	private int replyAt;
	/** Thragg beaten on Earth: the defeat scene runs, then he dies (v0.18.8). */
	private int defeatT = -1;
	private boolean allowDeath;

	public ViltrumiteBossEntity(EntityType<? extends ViltrumiteBossEntity> type, Level level, ViltrumKind kind) {
		super(type, level);
		this.kind = kind;
		this.comboHits = baseCombo();
		this.summonsLeft = kind == ViltrumKind.THRAGG ? 1 : 0;
		if (kind == ViltrumKind.CONQUEST) {
			dragTicks = 24;
		}
		this.bar = new ServerBossEvent(Component.translatable(kind.langKey()), kind == ViltrumKind.THRAGG ? BossEvent.BossBarColor.RED
				: BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);
		this.xpReward = kind == ViltrumKind.THRAGG ? 1500 : 400;
		setPersistenceRequired();
	}

	private int baseCombo() {
		return kind == ViltrumKind.ANISSA ? 5 : kind == ViltrumKind.KREGG ? 3 : 4;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(PHASE, 1);
		builder.define(LASH, -1);
	}

	/** Thula's Braid Lash target id, or -1 (client: the braid winds up and lashes at it). */
	public int lashTarget() {
		return entityData.get(LASH);
	}

	@Override
	public ViltrumKind kind() {
		return kind;
	}

	public Set<UUID> fighters() {
		return fighters;
	}

	/** v0.18.11: who earned a share: {@link ViltrumRewards#SHARE} of its max health in damage; if nobody did that much, everyone who hurt it. */
	public Set<UUID> earned() {
		Set<UUID> real = damagers(ViltrumRewards.SHARE);
		if (real.isEmpty()) {
			real.addAll(fighters);
			real.addAll(dealt.keySet()); // the killing blow is in here, not yet in fighters
		}
		return real;
	}

	/** v0.18.11: nothing on the ground: everyone who fought gets their own ({@link ViltrumRewards}). */
	@Override
	protected void dropFromLootTable(DamageSource source, boolean byPlayer) {
		if (level() instanceof ServerLevel sl) {
			ViltrumRewards.boss(sl, this, source);
		}
	}

	public int phase() {
		return entityData.get(PHASE);
	}

	private void setPhase(int p) {
		entityData.set(PHASE, p);
	}

	/** Conquest past half health: faster, hits harder, takes 10% more. Only the phase: none of them has any armour value (v0.18.11), and it isn't drawn. */
	public boolean armourOff() {
		return kind == ViltrumKind.CONQUEST && phase() >= 2;
	}

	public void setPartner(UUID partner) {
		this.partner = partner;
	}

	public boolean enraged() {
		return enraged;
	}

	public void setArena(BlockPos centre) {
		this.arena = centre;
	}

	public BlockPos arena() {
		return arena;
	}

	public boolean defeated() {
		return defeatT >= 0;
	}

	// ---------------------------------------------------------------- GeckoLib

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		// the bones are posed in code from the synced pose id (ViltrumiteBossRenderer): no keyframed clips
		controllers.add(new AnimationController<>(this, "pose", 0, state -> PlayState.STOP));
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return geoCache;
	}

	// ---------------------------------------------------------------- Thragg's health

	/** Thragg: max health = base x (1 + {@link #PER_FIGHTER} per extra fighter), only ever growing, the share of health kept. */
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

	/** Thragg's extra health for every fighter after the first. */
	public static final double PER_FIGHTER = 0.5;

	public static double healthFor(ViltrumKind kind, int fighters) {
		return kind.health * (1 + PER_FIGHTER * (Math.max(1, fighters) - 1));
	}

	public int scaledFor() {
		return scaledFor;
	}

	// ---------------------------------------------------------------- lines (v0.18.8)

	/** How many variants each line has ({@code taunt.projecthero.<id>.<event>.<1..n>}). */
	static final int LINE_VARIANTS = 3;

	/** Says one of this boss's {@code event} lines to every player within 48 (Lucan's get a reply from Vidor). */
	void say(String event) {
		if (!(level() instanceof ServerLevel sl)) {
			return;
		}
		if (kind == ViltrumKind.VIDOR && (event.equals("open") || event.equals("move")) && partner != null
				&& sl.getEntity(partner) instanceof ViltrumiteBossEntity mate && mate.isAlive()) {
			return; // while Lucan lives he speaks first and Vidor finishes his line
		}
		int n = 1 + random.nextInt(LINE_VARIANTS);
		speak(sl, "taunt.projecthero." + kind.id + "." + event + "." + n);
		if (kind == ViltrumKind.LUCAN && partner != null && sl.getEntity(partner) instanceof ViltrumiteBossEntity mate && mate.isAlive()
				&& (event.equals("open") || event.equals("move"))) {
			mate.replyKey = "taunt.projecthero.vidor.reply." + event + "." + n;
			mate.replyAt = mate.tickCount + 30;
		}
	}

	private void speak(ServerLevel sl, String key) {
		Component line = Component.empty().append(Component.translatable(kind.langKey()).withStyle(kind == ViltrumKind.THRAGG ? ChatFormatting.DARK_RED : ChatFormatting.RED,
				ChatFormatting.BOLD)).append(": ").append(Component.translatable(key).withStyle(ChatFormatting.WHITE, ChatFormatting.ITALIC));
		for (ServerPlayer p : sl.players()) {
			if (p.distanceToSqr(this) < 48 * 48) {
				p.sendSystemMessage(line);
			}
		}
	}

	private boolean saidKin;

	/** A signature-move line, at most one every 20 s. */
	private void moveLine() {
		if (tickCount >= nextLineAt) {
			nextLineAt = tickCount + 400;
			// v0.18.11: once a fight, the first time, about somebody who has their blood
			if (!saidKin && level() instanceof ServerLevel sl && getTarget() instanceof ServerPlayer p
					&& com.projecthero.mod.viltrumitepower.ViltrumitePower.hasPower(p)) {
				saidKin = true;
				speak(sl, "taunt.projecthero." + kind.id + ".kin");
				return;
			}
			say("move");
		}
	}

	// ---------------------------------------------------------------- the brain

	@Override
	protected boolean serverOverride() {
		if (defeatT >= 0) {
			tickDefeat();
			return true;
		}
		tickBar();
		if (replyKey != null && tickCount >= replyAt && level() instanceof ServerLevel sl) {
			speak(sl, replyKey);
			replyKey = null;
		}
		if (!saidOpen && getTarget() != null) {
			saidOpen = true;
			nextLineAt = tickCount + 300;
			say("open");
		}
		if (!saidLow && getHealth() < getMaxHealth() * 0.25f) {
			saidLow = true;
			say("low");
		}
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
		if (kind == ViltrumKind.THRAGG && phase() == 3 && level() instanceof ServerLevel sl && tickCount % 3 == 0) {
			sl.sendParticles(new DustParticleOptions(new Vector3f(0.85f, 0.05f, 0.05f), 1.6f), getX(), getY() + getBbHeight() * 0.5, getZ(), 2,
					getBbWidth() * 0.6, getBbHeight() * 0.4, getBbWidth() * 0.6, 0);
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
		bar.setName(barName());
		for (ServerPlayer p : sl.players()) {
			if (p.distanceToSqr(this) < 64 * 64 && p.isAlive() && !frozen()) {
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

	private Component barName() {
		Component n = Component.translatable(kind.langKey());
		if (enraged) {
			return Component.empty().append(n).append(Component.translatable("boss.projecthero.viltrumite.enraged").withStyle(ChatFormatting.RED));
		}
		if (armourOff) {
			return Component.empty().append(n).append(Component.translatable("boss.projecthero.conquest.unarmoured").withStyle(ChatFormatting.RED));
		}
		if (kind == ViltrumKind.THRAGG && phase() > 1) {
			return Component.empty().append(n).append(Component.translatable(phase() == 3 ? "boss.projecthero.thragg.bloodlust" : "boss.projecthero.thragg.phase",
					phase()));
		}
		if (staggered()) {
			return Component.empty().append(n).append(Component.translatable("boss.projecthero.viltrumite.staggered").withStyle(ChatFormatting.GOLD));
		}
		return n;
	}

	private void checkPhases() {
		float share = getHealth() / getMaxHealth();
		if (kind == ViltrumKind.THRAGG) {
			int want = share < 0.33f ? 3 : share < 0.66f ? 2 : 1;
			if (want > phase()) {
				setPhase(want);
				roar();
				say("phase");
				if (want == 2) {
					special = S_SUMMON;
					start(Act.SPECIAL);
				} else {
					getAttribute(Attributes.FLYING_SPEED).setBaseValue(kind.speed * 1.15); // Bloodlust
				}
			}
		} else if (kind == ViltrumKind.CONQUEST && share < 0.5f && !armourOff) {
			armourOff = true;
			setPhase(2);
			roar();
			say("phase");
			getAttribute(Attributes.FLYING_SPEED).setBaseValue(kind.speed * 1.3);
			if (level() instanceof ServerLevel sl) {
				sl.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1, getZ(), 30, 0.5, 0.8, 0.5, 0.05);
			}
		}
	}

	private void roar() {
		playSound(SoundEvents.RAVAGER_ROAR, 3f, kind == ViltrumKind.THRAGG ? 0.5f : 0.7f);
		slam(6, punch() * 0.4f, 0.6);
	}

	private void enrage() {
		enraged = true;
		getAttribute(Attributes.FLYING_SPEED).setBaseValue(kind.speed * 1.25);
		roar();
		say("phase");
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
		if (kind == ViltrumKind.THRAGG && phase() == 3) {
			p *= 1.2f;
		}
		return p;
	}

	@Override
	protected int comboGap() {
		return special == S_RAMPAGE ? 6 : kind == ViltrumKind.ANISSA ? 4 : kind == ViltrumKind.KREGG ? 7 : 5; // v0.18.11: no more flurries (3 before)
	}

	@Override
	protected int aloftCooldown() {
		return kind == ViltrumKind.THULA ? 130 : ALOFT_CD;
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
	protected float dragChance() {
		return switch (kind) {
			case CONQUEST -> 0.6f;
			case KREGG -> 0f; // his grab drives you into the ground
			case THRAGG -> 0.4f;
			default -> 0.33f;
		};
	}

	@Override
	protected void chase(LivingEntity t) {
		if (kind == ViltrumKind.THULA && act == Act.NONE && !opening() && distanceTo(t) < 12 && mine(t)) {
			if (reacting(t, distanceTo(t))) {
				return;
			}
			// v0.18.11: never on her feet, circling you just off the ground within reach (she used to hang 7 up, where no sword gets)
			face(t.getEyePosition());
			double a = tickCount * 0.04, sp = updateChase(distanceTo(t));
			Vec3 at = t.position().add(Math.cos(a) * 2.2, 0, Math.sin(a) * 2.2);
			double f = floor(at.x, at.z, levelOf(t) + 1.3, 2.6, !t.isInWater());
			Vec3 spot = new Vec3(at.x, (Double.isNaN(f) ? levelOf(t) : f) + 0.55 + Math.sin(tickCount * 0.09) * 0.3, at.z);
			setPoseId(POSE_HOVER);
			fly(aroundBlocks(t, spot, sp), sp, 0.2);
			if (watchForAttack(t)) {
				return;
			}
			if (!pickMove(t, distanceTo(t))) {
				if (distanceTo(t) < 3.2) {
					pickBasic(t, distanceTo(t));
				} else {
					pickDash(t, distanceTo(t));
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
		boolean mateFree = partner != null && !enraged && level() instanceof ServerLevel sl && sl.getEntity(partner) instanceof ViltrumiteBossEntity m
				&& m.act == Act.NONE && m.isAlive();
		switch (kind) {
			case ANISSA -> {
				if (random.nextInt(22) == 0) {
					pick = dist < 3.2 ? S_BACKBREAK : dist < 18 && dist > 4 ? S_CHAIN : 0;
				}
			}
			case LUCAN, VIDOR -> {
				if (mateFree && dist < 14 && random.nextInt(35) == 0) {
					pick = dist < 3.2 ? S_PINGPONG : random.nextBoolean() ? S_PINCER : S_TWINDIVE;
				}
			}
			case KREGG -> {
				if (random.nextInt(24) == 0) {
					pick = dist < 3.2 ? S_PILEDRIVER : dist < 8 ? S_QUAKE : dist < 26 ? S_CHARGE : 0;
				}
			}
			case THULA -> {
				if (random.nextInt(28) == 0) {
					int r = random.nextInt(5);
					pick = dist < 3.2 && r == 0 ? S_SKYDROP : r == 1 ? S_RAKE : r == 2 ? S_CHAIN : r == 4 && dist < 14 ? S_LASH : S_SCREAM;
				}
			}
			case CONQUEST -> {
				if (random.nextInt(22) == 0) {
					int r = random.nextInt(3);
					pick = dist < 2.8 && r == 0 ? S_HEADBUTT : dist < 3.5 ? (r == 1 ? S_BRINGIT : S_RAMPAGE) : dist < 9 ? S_QUAKE : S_CHAIN;
				}
			}
			case THRAGG -> {
				int ph = phase();
				if (random.nextInt(ph == 3 ? 12 : 26) == 0) { // Bloodlust: move after move
					int r = random.nextInt(4);
					pick = ph == 3 && r == 0 ? S_BREAKER : ph >= 2 && r == 1 ? S_COMMAND : dist < 6 && r == 2 ? S_PULSE
							: dist < 3.5 && ph >= 2 ? S_RAMPAGE : dist < 9 ? S_QUAKE : S_CHAIN;
				}
			}
			default -> {
			}
		}
		if (goesUp(pick) && !mayGoUp()) {
			pick = 0; // v0.18.11: it was up there a moment ago
		}
		if (pick != 0 && (grabs(pick) && !mayGrab(t) || !mayGoBig(t))) {
			pick = 0; // they were just grabbed, or another one is in the middle of a big move
		}
		if (pick == 0) {
			return false;
		}
		startSpecial(pick);
		if (level() instanceof ServerLevel sl && partner != null && sl.getEntity(partner) instanceof ViltrumiteBossEntity mate && mate.act == Act.NONE) {
			if (pick == S_PINCER || pick == S_TWINDIVE) {
				mate.setTarget(t);
				mate.beginTurn(t);
				mate.startSpecial(pick);
			} else if (pick == S_PINGPONG) {
				mate.setTarget(t);
				mate.beginTurn(t);
				mate.special = S_RECEIVE;
				mate.start(Act.SPECIAL);
			}
		}
		return true;
	}

	private static boolean grabs(int s) {
		return s == S_BACKBREAK || s == S_PILEDRIVER || s == S_SKYDROP || s == S_PINGPONG;
	}

	/** Lucan and Vidor's moves together: both attack, whoever else is at it. */
	private static boolean together(int s) {
		return s == S_PINCER || s == S_TWINDIVE || s == S_PINGPONG || s == S_RECEIVE;
	}

	@Override
	protected boolean inBigMove() {
		return super.inBigMove() || act == Act.COMBO && special == S_RAMPAGE;
	}

	@Override
	protected boolean picksItsOwnVictim() {
		return special == S_BRINGIT || together(special);
	}

	@Override
	protected void breakOff() {
		chainLeft = rakeLeft = 0;
		super.breakOff();
	}

	/** The specials that take it (or both of you) up: they share one cooldown and end with a moment on your level. */
	private static boolean goesUp(int s) {
		return s == S_CHAIN || s == S_TWINDIVE || s == S_RAKE || s == S_SKYDROP || s == S_BACKBREAK || s == S_PILEDRIVER || s == S_BREAKER;
	}

	void startSpecial(int s) {
		if (goesUp(s)) {
			goUp();
		}
		special = s;
		specialCd = s == S_BREAKER ? 300 : s == S_BRINGIT || s == S_CHARGE ? 160 : 120;
		if (kind == ViltrumKind.THRAGG && phase() == 3) {
			specialCd = specialCd * 3 / 4; // Bloodlust
		}
		switch (s) {
			case S_CHAIN -> {
				chainLeft = 2;
				start(Act.DIVE_RISE);
			}
			case S_TWINDIVE -> {
				chainLeft = 0;
				start(Act.DIVE_RISE);
			}
			case S_RAMPAGE -> {
				comboHits = 5;
				start(Act.COMBO);
			}
			case S_SCREAM -> start(Act.CLAP_WIND);
			case S_RAKE -> {
				rakeLeft = 2;
				windUp(Act.FLYBY);
			}
			default -> start(Act.SPECIAL);
		}
		if (s != S_RECEIVE && s != S_SUMMON) {
			moveLine();
		}
	}

	@Override
	protected void endAct() {
		if (act == Act.SLAM_REST && chainLeft > 0) {
			chainLeft--;
			start(Act.DIVE_RISE);
			return;
		}
		if (special == S_RAKE && rakeLeft > 0 && (act == Act.FLYBY_TURN || act == Act.FLYBY)) {
			rakeLeft--;
			windUp(Act.FLYBY);
			return;
		}
		if (special == S_RAMPAGE) {
			comboHits = baseCombo();
		}
		if (special == S_PINGPONG && level() instanceof ServerLevel sl && partner != null && sl.getEntity(partner) instanceof ViltrumiteBossEntity mate
				&& mate.special == S_RECEIVE) {
			mate.special = 0;
			mate.endActQuiet();
		}
		special = 0;
		hitter = null;
		guardHits.clear();
		entityData.set(LASH, -1);
		super.endAct();
	}

	private void endActQuiet() {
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
			case S_BACKBREAK -> tickCarry(t, 6, 0.9, false);
			case S_PILEDRIVER -> tickCarry(t, 16, 1.0, true);
			case S_SKYDROP -> tickSkyDrop(t);
			case S_PINGPONG -> tickPingPong(t);
			case S_RECEIVE -> tickReceive(t);
			case S_CHARGE -> tickCharge(t);
			case S_BRINGIT -> tickBringIt();
			case S_HEADBUTT -> tickHeadbutt(t);
			case S_COMMAND -> tickCommand(t);
			case S_PULSE -> tickPulse();
			case S_LASH -> tickLash(t);
			default -> endAct();
		}
	}

	/** Down to the ground, a 20-tick ring of dust, then the slam: everyone on the ground within the radius. */
	private void tickQuake() {
		double r = kind == ViltrumKind.KREGG ? 7 : 9;
		setPoseId(actT < 20 ? POSE_HAMMER : POSE_SLAM);
		if (actT < 20) {
			setDeltaMovement(new Vec3(0, onGround() ? 0 : -0.6, 0));
			if (level() instanceof ServerLevel sl && actT % 4 == 0) {
				ring(sl, position(), r, new DustParticleOptions(new Vector3f(0.6f, 0.45f, 0.3f), 1.5f));
			}
			return;
		}
		if (actT == 20) {
			slam(r, punch() * 0.9f, 1.0);
			if (level() instanceof ServerLevel sl) {
				shake(sl, position(), r * 3, 0.8f, 14);
			}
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
			steer(t.position().add(side.scale(5)).add(0, 0.3, 0), speed() * 2, 0.4);
			face(t.getEyePosition());
			return;
		}
		setPoseId(POSE_FLY);
		steer(t.position().add(side.scale(-6)).add(0, 0.3, 0), 2.0, 0.7);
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
			setPoseId(POSE_HAMMER);
			steer(breakerAt.add(0, 22, 0), 1.2, 0.3);
			return;
		}
		setPoseId(POSE_DIVE);
		steer(breakerAt, 2.6, 0.8);
		if (onGround() || verticalCollision || position().distanceToSqr(breakerAt) < 4 || actT > 75) {
			slam(10, punch() * 1.2f, 1.4);
			if (level() instanceof ServerLevel sl) {
				sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY(), getZ(), 4, 3, 0.5, 3, 0);
				shake(sl, position(), 48, 1.2f, 24);
			}
			breakerAt = null;
			act = Act.SLAM_REST;
			actT = 0;
		}
	}

	/** Thragg calls two soldiers down. */
	private void tickSummon() {
		setPoseId(POSE_THROW);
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

	/**
	 * Anissa's Backbreaker ({@code rise} 6, onto her knee) and Kregg's Pile Driver ({@code rise} 16, {@code headfirst} into the ground):
	 * grab, carry them up, then down at speed holding them under; the landing is a crash and a blow.
	 */
	private void tickCarry(LivingEntity t, double rise, double speedUp, boolean headfirst) {
		if (actT == 1) {
			if (t == null || distanceTo(t) > 3.2 || !mayGrab(t)) {
				endAct();
				return;
			}
			grabbed = t;
			hitWith(t, punch() * 0.2f, 0, 0);
			breakerAt = position().add(0, rise, 0);
		}
		LivingEntity g = grabbed;
		if (g == null || !g.isAlive() || breakerAt == null) {
			endAct();
			return;
		}
		if (actT < 4 + rise * 1.1) {
			setPoseId(POSE_GRAB);
			Vec3 up = breakerAt.subtract(position());
			setDeltaMovement(up.lengthSqr() < 0.25 ? Vec3.ZERO : up.normalize().scale(speedUp));
			Vec3 at = position().add(Vec3.directionFromRotation(0, getYRot()).scale(1.1)).add(0, 0.2, 0);
			if (level().noCollision(g, g.getDimensions(g.getPose()).makeBoundingBox(at))) {
				hold(g, at);
			}
			return;
		}
		// down, holding them under
		setPoseId(headfirst ? POSE_DIVE : POSE_SLAM);
		setDeltaMovement(new Vec3(0, -2.2, 0));
		Vec3 at = position().add(0, -g.getBbHeight() - 0.2, 0);
		boolean ground = !level().noCollision(g, g.getDimensions(g.getPose()).makeBoundingBox(at.add(0, -0.6, 0)));
		if (!ground && actT < 60) {
			if (level().noCollision(g, g.getDimensions(g.getPose()).makeBoundingBox(at))) {
				hold(g, at);
			}
			if (level() instanceof ServerLevel sl) {
				sl.sendParticles(ParticleTypes.CLOUD, getX(), getY(), getZ(), 2, 0.2, 0.2, 0.2, 0.02);
			}
			return;
		}
		g.invulnerableTime = 0;
		g.hurt(damageSources().mobAttack(this), punch() * (headfirst ? 1.4f : 1.2f));
		if (!headfirst) {
			g.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80, 1), this);
			g.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1), this);
		}
		crash(g, false);
		if (headfirst) {
			slam(6, punch() * 0.5f, 0.8);
		}
		grabbed = null;
		breakerAt = null;
		act = Act.SLAM_REST;
		actT = 0;
	}

	/** Thula's Sky Drop: grab, up 28 blocks with them, let go. */
	private void tickSkyDrop(LivingEntity t) {
		if (actT == 1) {
			if (t == null || distanceTo(t) > 3.2 || !mayGrab(t)) {
				endAct();
				return;
			}
			grabbed = t;
			hitWith(t, punch() * 0.2f, 0, 0);
			breakerAt = position().add(0, 28, 0);
		}
		LivingEntity g = grabbed;
		if (g == null || !g.isAlive() || breakerAt == null) {
			endAct();
			return;
		}
		setPoseId(POSE_RISE);
		setDeltaMovement(new Vec3(0, 1.0, 0));
		Vec3 at = position().add(0, -g.getBbHeight() - 0.1, 0);
		boolean free = level().noCollision(g, g.getDimensions(g.getPose()).makeBoundingBox(at)) && level().noCollision(this, getBoundingBox().move(0, 1.0, 0));
		if (free && getY() < breakerAt.y && actT < 40) {
			hold(g, at);
			return;
		}
		g.setDeltaMovement(new Vec3(0, 0.2, 0));
		g.hurtMarked = true;
		playSound(SoundEvents.PHANTOM_SWOOP, 2f, 1.4f);
		grabbed = null;
		breakerAt = null;
		act = Act.SLAM_REST;
		actT = 0;
	}

	/** Lucan and Vidor's Ping-Pong: one grabs and throws the target at the other, who bats them back; four passes, then up they go. */
	private void tickPingPong(LivingEntity t) {
		ViltrumiteBossEntity mate = level() instanceof ServerLevel sl && partner != null && sl.getEntity(partner) instanceof ViltrumiteBossEntity m ? m : null;
		if (t == null || mate == null || !mate.isAlive() || actT > 140) {
			endAct();
			return;
		}
		if (actT == 1) {
			if (distanceTo(t) > 3.2 || !mayGrab(t)) {
				endAct();
				return;
			}
			grabbed = t;
			passes = 0;
		}
		if (actT < 10 && grabbed != null) {
			setPoseId(POSE_GRAB);
			Vec3 at = position().add(Vec3.directionFromRotation(0, getYRot()).scale(1.1)).add(0, 0.2, 0);
			if (level().noCollision(t, t.getDimensions(t.getPose()).makeBoundingBox(at))) {
				hold(t, at);
			}
			face(mate.position());
			return;
		}
		if (actT == 10) {
			grabbed = null;
			bat(this, t, mate);
			hitter = mate;
			return;
		}
		if (hitter != null && hitter.distanceTo(t) < 3.2) {
			ViltrumiteBossEntity other = hitter == this ? mate : this;
			passes++;
			if (passes >= 4) {
				hitter.hitWith(t, punch() * 1.1f, 0.4, 1.6);
				launch(t, 25);
				endAct();
				return;
			}
			bat(hitter, t, other);
			hitter = other;
		}
	}

	/** {@code from} bats {@code t} towards {@code to}. */
	private void bat(ViltrumiteBossEntity from, LivingEntity t, ViltrumiteBossEntity to) {
		noteGrab(t);
		t.invulnerableTime = 0;
		from.setPoseId(from.random.nextBoolean() ? POSE_PUNCH_R : POSE_PUNCH_L);
		t.hurt(from.damageSources().mobAttack(from), from.punch() * 0.45f);
		Vec3 dir = to.position().add(0, 1, 0).subtract(t.position()).normalize();
		t.setDeltaMovement(dir.scale(1.6).add(0, 0.15, 0));
		t.hurtMarked = true;
		from.playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.6f, 0.8f);
		if (level() instanceof ServerLevel sl) {
			sl.sendParticles(ParticleTypes.CRIT, t.getX(), t.getY() + 1, t.getZ(), 10, 0.3, 0.3, 0.3, 0.3);
		}
	}

	/** The other twin in a Ping-Pong: hang there facing the target (the thrower drives the hits). */
	private void tickReceive(LivingEntity t) {
		setPoseId(POSE_HOVER);
		setDeltaMovement(getDeltaMovement().scale(0.5));
		if (t != null) {
			face(t.getEyePosition());
		}
		if (actT > 150) {
			endActQuiet();
		}
	}

	/** Kregg's Shoulder Charge: a tell, then a 3-second bull rush along the ground; whatever he hits is thrown three times as far. */
	private void tickCharge(LivingEntity t) {
		if (actT < 12) {
			setPoseId(POSE_DASH_WIND);
			setDeltaMovement(getDeltaMovement().scale(0.5));
			if (t != null) {
				face(t.getEyePosition());
				Vec3 d = t.position().subtract(position()).multiply(1, 0, 1);
				chargeDir = d.lengthSqr() < 1.0e-4 ? Vec3.directionFromRotation(0, getYRot()) : d.normalize();
			}
			if (actT == 1) {
				playSound(SoundEvents.RAVAGER_ROAR, 2f, 0.9f);
			}
			return;
		}
		boolean past = false;
		if (t != null) {
			// he turns a little towards them as he goes, never sharply
			Vec3 want = t.position().subtract(position()).multiply(1, 0, 1);
			// v0.18.11: well past them he stops, instead of running 50 blocks out (off the loaded part of the world, where he stood frozen)
			past = want.horizontalDistance() > 14 && want.dot(chargeDir) < 0;
			if (want.lengthSqr() > 1.0e-4) {
				chargeDir = chargeDir.lerp(want.normalize(), 0.06).normalize();
			}
		}
		setPoseId(POSE_FLY);
		double ground = groundUnder(getX(), getZ());
		double dy = (ground + 0.3 - getY()) * 0.3;
		setDeltaMovement(chargeDir.scale(speed() * 1.95).add(0, dy, 0));
		face(position().add(chargeDir));
		if (level() instanceof ServerLevel sl) {
			net.minecraft.world.level.block.state.BlockState st = sl.getBlockState(BlockPos.containing(getX(), ground - 1, getZ()));
			if (!st.isAir()) {
				sl.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, st), getX(), ground + 0.1, getZ(), 6, 0.4, 0.1, 0.4, 0.1);
			}
			for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(1.2), this::mayHarm)) {
				if (e.invulnerableTime <= 0 && hitWith(e, punch() * 1.0f, 3.0, 0.6)) {
					launch(e, 25);
					shake(sl, e.position(), 16, 0.7f, 10);
				}
			}
		}
		if (actT > 72 || past || horizontalCollision) {
			setDeltaMovement(getDeltaMovement().scale(0.2));
			if (horizontalCollision && level() instanceof ServerLevel sl) {
				shake(sl, position(), 20, 0.6f, 10); // ran into a hill: the effect only
				sl.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 1, getZ(), 1, 0, 0, 0, 0);
			}
			act = Act.SLAM_REST;
			actT = 0;
		}
	}

	/** Conquest's Bring It: a 2 s guard (hits do 20%), then one huge punch on whoever hit him hardest. */
	private void tickBringIt() {
		if (actT < 40) {
			setPoseId(POSE_GUARD);
			setDeltaMovement(getDeltaMovement().scale(0.5));
			if (actT == 1 && level() instanceof ServerLevel sl) {
				speak(sl, "taunt.projecthero.conquest.bringit");
			}
			return;
		}
		UUID best = null;
		float most = 0;
		for (Map.Entry<UUID, Float> e : guardHits.entrySet()) {
			if (e.getValue() > most) {
				most = e.getValue();
				best = e.getKey();
			}
		}
		Entity who = best != null && level() instanceof ServerLevel sl ? sl.getEntity(best) : null;
		if (!(who instanceof LivingEntity victim) || !validTarget(victim) || actT > 70) {
			endAct();
			return;
		}
		if (!attacksForTest(victim)) {
			if (!roomOn(victim)) {
				endAct(); // two others are on them already
				return;
			}
			beginTurn(victim);
		}
		setPoseId(POSE_FLY);
		face(victim.getEyePosition());
		steer(victim.position().add(0, 0.2, 0), 2.0, 0.8);
		if (distanceTo(victim) < 3) {
			victim.invulnerableTime = 0;
			setPoseId(POSE_PUNCH_R);
			if (hitWith(victim, punch() * 2.2f, 3.0, 0.8)) {
				launch(victim, 30);
				if (level() instanceof ServerLevel sl) {
					sl.sendParticles(ParticleTypes.FLASH, victim.getX(), victim.getY() + 1, victim.getZ(), 1, 0, 0, 0, 0);
					shake(sl, victim.position(), 24, 1.0f, 16);
				}
			}
			endAct();
		}
	}

	/** Conquest's Headbutt: a stun. */
	private void tickHeadbutt(LivingEntity t) {
		if (t == null) {
			endAct();
			return;
		}
		face(t.getEyePosition());
		setPoseId(actT < 6 ? POSE_DASH_WIND : POSE_FLY);
		if (actT == 6 && distanceTo(t) < 3.0) {
			t.invulnerableTime = 0;
			if (hitWith(t, punch() * 0.9f, 0.6, 0.2)) {
				t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 3), this);
				t.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0), this);
				playSound(SoundEvents.ANVIL_LAND, 1.2f, 0.6f);
			}
		}
		if (actT >= 12) {
			endAct();
		}
	}

	/** Thragg's Regent's Command: every soldier within 48 goes for his target. */
	private void tickCommand(LivingEntity t) {
		setPoseId(POSE_THROW);
		setDeltaMovement(getDeltaMovement().scale(0.5));
		if (actT == 4 && t != null && level() instanceof ServerLevel sl) {
			for (ViltrumiteEntity v : sl.getEntitiesOfClass(ViltrumiteEntity.class, getBoundingBox().inflate(48), v -> !(v instanceof ViltrumiteBossEntity))) {
				v.threat().add(t, 500f);
				if (v.act == Act.NONE) { // (one in the middle of a move finishes it first); they still take turns
					v.setTarget(t);
					v.threat().noteSwitched();
				}
			}
			sl.playSound(null, getX(), getY(), getZ(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 1.5f, 1.4f);
		}
		if (actT >= 20) {
			endAct();
		}
	}

	/**
	 * v0.18.8 Thula's Braid Lash: the long braid ends in a blade. She closes to about 3 blocks, brakes and rears back with the braid
	 * swinging overhead (the same tell as her dashes: a low sweep, a flash, sparks), then whips the blade at her target: her normal punch,
	 * a little knock back, if it is still within {@link #LASH_REACH} and in sight. The target is her threat target.
	 */
	private void tickLash(LivingEntity t) {
		if (t == null || !t.isAlive()) {
			endAct();
			return;
		}
		face(t.getEyePosition());
		entityData.set(LASH, t.getId()); // (follows a threat switch mid-lash)
		if (actT == 1) {
			playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.4f, 0.5f);
			if (level() instanceof ServerLevel sl) {
				sl.sendParticles(ParticleTypes.FLASH, getX(), getY() + 1.2, getZ(), 1, 0, 0, 0, 0);
				sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 1.2, getZ(), 14, 0.4, 0.5, 0.4, 0.15);
			}
		}
		if (actT < LASH_WIND) {
			// close to about 3 blocks, at her target's height, braking hard near the end of the wind-up
			Vec3 away = position().subtract(t.position()).multiply(1, 0, 1);
			away = away.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : away.normalize();
			Vec3 spot = t.position().add(away.scale(3.0)).add(0, 0.3, 0);
			setDeltaMovement(spot.subtract(position()).scale(actT < 9 ? 0.3 : 0.08));
			setPoseId(POSE_DASH_WIND);
			if (actT % 4 == 2) {
				playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 0.8f + actT * 0.04f);
			}
		} else {
			setDeltaMovement(getDeltaMovement().scale(0.5));
			setPoseId(POSE_THROW);
		}
		if (actT == LASH_WIND) {
			playSound(SoundEvents.TRIDENT_THROW.value(), 1.4f, 1.3f);
			if (distanceTo(t) <= LASH_REACH && hasLineOfSight(t)) {
				t.invulnerableTime = 0;
				if (hitWith(t, punch(), 0.7, 0.15)) {
					playSound(SoundEvents.PLAYER_ATTACK_STRONG, 1.3f, 0.9f);
					if (level() instanceof ServerLevel sl) {
						sl.sendParticles(ParticleTypes.SWEEP_ATTACK, t.getX(), t.getY() + t.getBbHeight() * 0.6, t.getZ(), 1, 0, 0, 0, 0);
					}
				}
			}
		}
		if (actT >= LASH_END) {
			endAct();
		}
	}

	/** Thragg's Force Pulse: he charges in the air, then a ring blast round him (radius 8). */
	private void tickPulse() {
		setPoseId(actT < 16 ? POSE_CLAP_WIND : POSE_CLAP);
		setDeltaMovement(getDeltaMovement().scale(0.4).add(0, 0.02, 0));
		if (!(level() instanceof ServerLevel sl)) {
			return;
		}
		if (actT < 16) {
			sl.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 1.2, getZ(), 8, 1.5, 1.2, 1.5, 0.1);
			return;
		}
		if (actT == 16) {
			sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + 1, getZ(), 1, 0, 0, 0, 0);
			ring(sl, position().add(0, 1, 0), 8, new DustParticleOptions(new Vector3f(1f, 0.85f, 0.85f), 2f));
			sl.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 3f, 0.6f);
			for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(8), this::mayHarm)) {
				double d = e.distanceTo(this);
				if (d > 8) {
					continue;
				}
				e.invulnerableTime = 0;
				if (e.hurt(damageSources().mobAttack(this), punch() * 0.7f)) {
					Vec3 away = e.position().subtract(position()).normalize();
					e.setDeltaMovement(away.scale(2.0).add(0, 0.4, 0));
					e.hurtMarked = true;
					launch(e, 25);
				}
			}
			shake(sl, position(), 32, 0.9f, 16);
		}
		if (actT >= 24) {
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
			launch(g, 20);
			playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.2f, 0.8f);
		}
	}

	/** Thragg's landing at the end of his descent: a shockwave, effects only (nobody is hurt in the scene, no block is touched). */
	@Override
	protected void onScriptLanded() {
		if (kind != ViltrumKind.THRAGG || !(level() instanceof ServerLevel sl)) {
			return;
		}
		sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY(), getZ(), 3, 2, 0.2, 2, 0);
		for (int i = 0; i < 48; i++) {
			double a = i * Math.PI * 2 / 48;
			sl.sendParticles(ParticleTypes.CLOUD, getX() + Math.cos(a) * 2, getY() + 0.3, getZ() + Math.sin(a) * 2, 0, Math.cos(a), 0.02, Math.sin(a), 1.2);
		}
		net.minecraft.world.level.block.state.BlockState st = sl.getBlockState(blockPosition().below());
		if (!st.isAir()) {
			sl.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, st), getX(), getY() + 0.2, getZ(), 120, 3, 0.3, 3, 0.4);
		}
		sl.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 5f, 0.4f);
		sl.playSound(null, getX(), getY(), getZ(), SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 3f, 0.3f);
		shake(sl, position(), 80, 1.3f, 30);
	}

	// ---------------------------------------------------------------- Thragg beaten on Earth (v0.18.8)

	/** The defeat scene's length: he kneels, says his last line, the fleet leaves, and then he dies. */
	public static final int DEFEAT_TICKS = ViltrumScenes.DOWN_END;

	private void beginDefeat() {
		defeatT = 0;
		setHealth(1f);
		setTarget(null);
		dropEverything();
		setDeltaMovement(Vec3.ZERO);
		bar.removeAllPlayers();
		if (level() instanceof ServerLevel sl) {
			ViltrumInvasion.thraggDefeated(sl, this);
		}
	}

	private void tickDefeat() {
		defeatT++;
		setPoseId(POSE_KNEEL);
		double ground = groundUnder(getX(), getZ());
		setDeltaMovement(new Vec3(0, Math.max(-0.6, (ground - getY()) * 0.3), 0));
		if (level() instanceof ServerLevel sl && defeatT % 4 == 0) {
			sl.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1.5, getZ(), 2, 0.4, 0.6, 0.4, 0.01);
		}
		if (defeatT == ViltrumScenes.DOWN_FLEET && level() instanceof ServerLevel sl) {
			ViltrumInvasion.fleetLeaves(sl, position());
		}
		if (defeatT >= DEFEAT_TICKS) {
			allowDeath = true;
			lastHurtByPlayerTime = 100;
			hurt(damageSources().genericKill(), Float.MAX_VALUE);
		}
	}

	// ---------------------------------------------------------------- hurt and death

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (allowDeath) {
			return super.hurt(source, amount);
		}
		if (defeatT >= 0) {
			return false;
		}
		float cap = getMaxHealth() * kind.hitCap;
		if (cap > 0) {
			// a Viltrumite weapon's extra comes on top further down: the most one blow takes stays the same
			amount = Math.min(amount, cap / Math.max(1f, blowFactor(source)));
		}
		if (armourOff) {
			amount *= 1.1f;
		}
		if (special == S_BRINGIT && act == Act.SPECIAL && actT < 40) {
			if (source.getEntity() instanceof LivingEntity a) {
				guardHits.merge(a.getUUID(), amount, Float::sum);
			}
			amount *= 0.2f;
			playSound(SoundEvents.SHIELD_BLOCK, 1.2f, 0.6f);
		}
		// Thragg on Earth (the finale): the killing blow starts the defeat scene instead
		if (kind == ViltrumKind.THRAGG && arena == null && !source.is(net.minecraft.world.damagesource.DamageTypes.GENERIC_KILL)
				&& level() instanceof ServerLevel sl && getUUID().equals(ViltrumState.get(sl).thraggId)
				&& amount * blowFactor(source) * (act == Act.STAGGER ? STAGGER_DAMAGE : 1f) >= getHealth()
				&& !frozen() && !leaving()) {
			if (source.getEntity() instanceof Player p) {
				fighters.add(p.getUUID());
				credit(p, getHealth());
				face(p.getEyePosition()); // he kneels facing whoever beat him
			}
			beginDefeat();
			return true;
		}
		boolean hurt = super.hurt(source, amount);
		if (hurt) {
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
	protected double savedMaxHealth(CompoundTag tag) {
		return healthFor(kind, tag.getInt("ScaledFor"));
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		if (partner != null) {
			tag.putUUID("Partner", partner);
		}
		tag.putBoolean("Enraged", enraged);
		tag.putBoolean("ArmourOff", armourOff);
		tag.putInt("Phase", phase());
		tag.putInt("ScaledFor", scaledFor);
		CompoundTag by = new CompoundTag();
		dealt.forEach((u, d) -> by.putFloat(u.toString(), d));
		tag.put("Dealt", by); // v0.18.11: a reload must not forget who fought
		if (arena != null) {
			tag.put("Arena", NbtUtils.writeBlockPos(arena));
		}
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		partner = tag.hasUUID("Partner") ? tag.getUUID("Partner") : null;
		enraged = tag.getBoolean("Enraged");
		armourOff = tag.getBoolean("ArmourOff");
		setPhase(Math.max(1, tag.getInt("Phase")));
		scaledFor = Math.max(1, tag.getInt("ScaledFor"));
		CompoundTag by = tag.getCompound("Dealt");
		for (String k : by.getAllKeys()) {
			UUID u = UUID.fromString(k);
			dealt.put(u, by.getFloat(k));
			fighters.add(u);
		}
		arena = NbtUtils.readBlockPos(tag, "Arena").orElse(null);
		saidOpen = true; // no opening line again after a reload
	}

	/** Test hooks (v0.18.8). */
	public void specialForTest(int s) {
		startSpecial(s);
	}

	public int specialNow() {
		return special;
	}

	/** Every scheduled kind's signature specials (tests check each one starts and ends cleanly). */
	public static int[] signatures(ViltrumKind k) {
		return switch (k) {
			case ANISSA -> new int[] { S_CHAIN, S_BACKBREAK };
			case LUCAN, VIDOR -> new int[] { S_PINCER, S_TWINDIVE };
			case KREGG -> new int[] { S_QUAKE, S_PILEDRIVER, S_CHARGE };
			case THULA -> new int[] { S_CHAIN, S_SCREAM, S_RAKE, S_SKYDROP };
			case CONQUEST -> new int[] { S_RAMPAGE, S_BRINGIT, S_HEADBUTT, S_QUAKE };
			case THRAGG -> new int[] { S_BREAKER, S_COMMAND, S_PULSE, S_QUAKE };
			default -> new int[0];
		};
	}

	/** The box of everyone a move could reach (tests). */
	AABB reach() {
		return getBoundingBox().inflate(10);
	}
}
