package com.projecthero.mod.shangchi.temple;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.event.boss.BossThreat;
import com.projecthero.mod.shangchi.ShangAnim;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Shang-Chi: somebody who fights with his kung fu and his clips ({@link ShangAnim}) in a place of their own, and only whoever asked
 * for it: the {@link TempleMaster} and the {@code MartialArtist}. Nobody can hurt them outside a fight. Everyone in one has their powers off
 * (Shang-Chi's kung fu without the rings stays); whoever would die is put outside, healed, with everything they had; walking out ends it too.
 * The shared {@link BossThreat} table picks whom they go for. The fight lives in the entity; only who is in one is also kept in {@link MasterTrial}.
 */
public abstract class KungFuFoe extends PathfinderMob implements Trial {
	public static final int WAITING = 0, FIGHTING = 1, RESTING = 2, /** the fight goes on somewhere else */ AWAY = 3;
	private static final EntityDataAccessor<Integer> ANIM = SynchedEntityData.defineId(KungFuFoe.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> MODE = SynchedEntityData.defineId(KungFuFoe.class, EntityDataSerializers.INT);

	protected final BossThreat threat = new BossThreat(this).range(40).holdWhile(this::busy);
	protected final ServerBossEvent bar;
	protected final Set<UUID> fighters = new LinkedHashSet<>();
	private final Map<UUID, Long> outside = new HashMap<>();
	protected final Set<UUID> struck = new HashSet<>();
	protected UUID starter;
	protected BlockPos home, gate;
	private float homeYaw;
	protected long restUntil;
	/** Client: when the clip now playing began, on whatever clock the renderer uses. */
	public double animSeen = -1e9;
	public int animSeenId;

	protected KungFuFoe(EntityType<? extends KungFuFoe> type, Level level, BossEvent.BossBarColor colour) {
		super(type, level);
		bar = new ServerBossEvent(type.getDescription(), colour, BossEvent.BossBarOverlay.PROGRESS);
		setPersistenceRequired();
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		super.defineSynchedData(b);
		b.define(ANIM, 0).define(MODE, WAITING);
	}

	// ================================================================ what each is

	/** The lang keys of what they say: {@code message.projecthero.<who>.<key>}. */
	protected abstract String who();

	/** One blow takes at most this much off them. */
	protected abstract float most();

	/** In the middle of something: the target stays. */
	protected abstract boolean busy();

	/** Is {@code at} still inside the place they fight in? */
	public abstract boolean inCourt(Vec3 at);

	/** Right-click, on the server. */
	public abstract void talk(ServerPlayer p);

	/** A fight begins with {@code p}. */
	protected abstract void begins(ServerPlayer p);

	/** One tick of it. */
	protected abstract void fight(LivingEntity target);

	/** Their last health is gone: they don't die, they yield. */
	protected abstract void concede();

	/** The fight is over, whichever way: everything it made is put away. */
	protected void ends() {
	}

	/** A blow about to land: 0 = nothing of it. */
	protected float meet(ServerPlayer from, float amount, boolean thrown) {
		return thrown ? amount * 0.5f : amount;
	}

	// ================================================================ what the client reads

	/** The clip, with a counter above it so that the same one twice is seen twice. */
	public int animKey() {
		return entityData.get(ANIM);
	}

	public int anim() {
		return animKey() & 255;
	}

	public int mode() {
		return entityData.get(MODE);
	}

	// ================================================================ their place

	public void settle(BlockPos home, float yaw, BlockPos gate) {
		this.home = home.immutable();
		this.homeYaw = yaw;
		this.gate = gate.immutable();
	}

	public BlockPos home() {
		return home == null ? blockPosition() : home;
	}

	public BlockPos gate() {
		return gate == null ? home() : gate;
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		if (home != null) {
			tag.putLong("Home", home.asLong());
			tag.putLong("Gate", gate.asLong());
			tag.putFloat("HomeYaw", homeYaw);
		}
		tag.putLong("RestUntil", restUntil);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		if (tag.contains("Home")) {
			home = BlockPos.of(tag.getLong("Home"));
			gate = BlockPos.of(tag.getLong("Gate"));
			homeYaw = tag.getFloat("HomeYaw");
			if (!level().isClientSide()) { // (saved in the middle of a leap)
				setPos(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
			}
		}
		setNoGravity(false);
		restUntil = tag.getLong("RestUntil");
		entityData.set(MODE, restUntil > 0 ? RESTING : WAITING);
		setHealth(getMaxHealth()); // no fight outlives a restart
	}

	// ================================================================ asking for it

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND) {
			return InteractionResult.PASS;
		}
		if (!(player instanceof ServerPlayer p)) {
			return InteractionResult.SUCCESS;
		}
		talk(p);
		return InteractionResult.CONSUME;
	}

	/** {@code p} is in the fight from now on. */
	public void enter(ServerPlayer p) {
		com.projecthero.mod.space.mars.trials.TrialsGuard.toBase(p);
		fighters.add(p.getUUID());
		MasterTrial.add(p, this);
		bar.addPlayer(p);
		if (mode() != FIGHTING) {
			starter = p.getUUID();
			entityData.set(MODE, FIGHTING);
			setHealth(getMaxHealth());
			threat.clear();
			setTarget(p);
			begins(p);
			sound(SoundEvents.BELL_BLOCK, 1.4f, 0.6f);
		}
		p.displayClientMessage(Component.translatable("message.projecthero.temple_master.begin").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), true);
	}

	/** He goes on with a fight that began elsewhere: the same people, his health as it was. */
	protected void takeOver(List<ServerPlayer> all, UUID starter, float health) {
		this.starter = starter;
		entityData.set(MODE, FIGHTING);
		setHealth(health);
		threat.clear();
		for (ServerPlayer p : all) {
			fighters.add(p.getUUID());
			MasterTrial.add(p, this);
			bar.addPlayer(p);
		}
		setTarget(all.isEmpty() ? null : all.get(0));
	}

	public void say(ServerPlayer p, String key, Object... args) {
		p.sendSystemMessage(Component.translatable("message.projecthero." + who() + ".name").withStyle(ChatFormatting.GOLD)
				.append(Component.translatable("message.projecthero." + who() + "." + key, args).withStyle(ChatFormatting.WHITE)));
	}

	protected void rules(ServerPlayer p, int n) {
		for (int i = 1; i <= n; i++) {
			p.sendSystemMessage(Component.literal(" • ").withStyle(ChatFormatting.GOLD)
					.append(Component.translatable("message.projecthero." + who() + ".rule" + i).withStyle(ChatFormatting.GRAY)));
		}
	}

	// ================================================================ the trial

	public Set<UUID> fighters() {
		return fighters;
	}

	@Override
	public Level trialLevel() {
		return level();
	}

	@Override
	public Vec3 trialPosition() {
		return position();
	}

	@Override
	public boolean over() {
		return isRemoved();
	}

	public List<ServerPlayer> present() {
		List<ServerPlayer> l = new ArrayList<>();
		for (UUID id : fighters) {
			if (getServer().getPlayerList().getPlayer(id) instanceof ServerPlayer p && p.level() == level()) {
				l.add(p);
			}
		}
		return l;
	}

	@Override
	public void leave(UUID id, ServerPlayer p, String key) {
		if (!fighters.remove(id)) {
			return;
		}
		outside.remove(id);
		MasterTrial.remove(id, p);
		if (p != null) {
			bar.removePlayer(p);
			if (key != null) {
				say(p, key);
			}
		}
		if (getTarget() == p) {
			setTarget(null);
		}
		if (fighters.isEmpty() && mode() == FIGHTING) {
			stand(WAITING, 0);
		}
	}

	/** Would have died: out of the gate, whole again, with everything they had. */
	@Override
	public void fall(ServerPlayer p) {
		mend(p);
		Vec3 at = Vec3.atBottomCenterOf(gate());
		p.teleportTo((ServerLevel) level(), at.x, at.y, at.z, p.getYRot(), 0);
		p.setDeltaMovement(Vec3.ZERO);
		p.hurtMarked = true;
		leave(p.getUUID(), p, "fell");
	}

	/** Whole again: health, fire, bad effects (good ones are theirs, they keep those), a little food. */
	public static void mend(ServerPlayer p) {
		p.setHealth(p.getMaxHealth());
		p.clearFire();
		for (var e : List.copyOf(p.getActiveEffects())) {
			if (!e.getEffect().value().isBeneficial()) {
				p.removeEffect(e.getEffect());
			}
		}
		p.getFoodData().setFoodLevel(Math.max(10, p.getFoodData().getFoodLevel()));
		p.stopRiding();
		p.resetFallDistance();
		p.invulnerableTime = 60;
	}

	protected void stand(int mode, int rest) {
		for (UUID id : List.copyOf(fighters)) {
			fighters.remove(id);
			ServerPlayer p = getServer().getPlayerList().getPlayer(id);
			MasterTrial.remove(id, p);
			if (p != null) {
				bar.removePlayer(p);
			}
		}
		bar.removeAllPlayers();
		outside.clear();
		starter = null;
		setTarget(null);
		threat.clear();
		ends();
		setNoGravity(false);
		entityData.set(MODE, mode);
		restUntil = rest > 0 ? level().getGameTime() + rest : 0;
		setHealth(getMaxHealth());
		clearFire();
		play(ShangAnim.NONE);
	}

	/** Whose win it is: who asked for the fight, else who did most. */
	protected ServerPlayer winner(List<ServerPlayer> all) {
		for (ServerPlayer p : all) {
			if (p.getUUID().equals(starter)) {
				return p;
			}
		}
		return threat.strongest() instanceof ServerPlayer p && all.contains(p) ? p : all.isEmpty() ? null : all.get(0);
	}

	// ================================================================ being hit

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (level().isClientSide()) {
			return false;
		}
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return super.hurt(source, amount);
		}
		if (mode() != FIGHTING || !(source.getEntity() instanceof ServerPlayer p) || !fighters.contains(p.getUUID())) {
			if (source.getEntity() instanceof ServerPlayer p && mode() != FIGHTING && !p.isCreative()) {
				sound(SoundEvents.PLAYER_ATTACK_NODAMAGE, 1, 1.2f); // turned aside
			}
			return false;
		}
		amount = Math.min(most(), meet(p, amount, source.getDirectEntity() instanceof Projectile));
		if (amount <= 0) {
			return false;
		}
		boolean hit = super.hurt(source, amount);
		if (hit) {
			threat.record(source, amount);
		}
		return hit;
	}

	@Override
	public void die(DamageSource source) {
		if (mode() == FIGHTING && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && level() instanceof ServerLevel) {
			setHealth(1);
			concede();
			return;
		}
		if (level() instanceof ServerLevel) {
			stand(WAITING, 0);
			setHealth(0);
		}
		super.die(source);
	}

	// ================================================================ their tick

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (home == null) {
			settle(blockPosition(), getYRot(), blockPosition());
		}
		if (mode() != FIGHTING) {
			if (mode() == RESTING && level().getGameTime() >= restUntil) {
				restUntil = 0;
				rested();
				entityData.set(MODE, WAITING);
			}
			idle();
			return;
		}
		guard();
		if (mode() != FIGHTING) {
			return;
		}
		bar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0, 1));
		threat.tick();
		LivingEntity t = getTarget();
		if (!(t instanceof ServerPlayer sp) || !fighters.contains(sp.getUUID()) || !t.isAlive()) {
			t = present().stream().min(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
			setTarget(t);
		}
		if (t == null) {
			return;
		}
		if (!inCourt(position())) { // knocked out of their own court
			getNavigation().stop();
			teleportTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
		}
		fight(t);
	}

	protected void rested() {
	}

	/** Who is still in it, and their powers off. */
	private void guard() {
		for (UUID id : List.copyOf(fighters)) {
			ServerPlayer p = getServer().getPlayerList().getPlayer(id);
			if (p != null && MasterTrial.of(p) instanceof Trial t && t != this) { // in another fight by now: not ours any more
				fighters.remove(id);
				outside.remove(id);
				bar.removePlayer(p);
				if (fighters.isEmpty()) {
					stand(WAITING, 0);
					return;
				}
				continue;
			}
			if (p == null || p.level() != level() || !p.isAlive() || p.isSpectator() || p.isCreative()) {
				leave(id, p, null);
				continue;
			}
			MasterTrial.hold(p);
			if (p.isFallFlying()) {
				p.stopFallFlying();
			}
			if (p.getAbilities().mayfly || p.getAbilities().flying) { // suits too
				p.getAbilities().mayfly = p.getAbilities().flying = false;
				p.onUpdateAbilities();
			}
			if (inCourt(p.position())) {
				outside.remove(id);
			} else {
				long now = level().getGameTime(), since = outside.computeIfAbsent(id, k -> now);
				if (now - since > 60) {
					leave(id, p, "left");
				} else if ((now - since) % 20 == 0) {
					p.displayClientMessage(Component.translatable("message.projecthero." + who() + ".leaving").withStyle(ChatFormatting.RED), true);
				}
			}
		}
	}

	protected void idle() {
		Vec3 h = Vec3.atBottomCenterOf(home());
		if (distanceToSqr(h) > 1.2) {
			if (distanceToSqr(h) > 40 * 40 || getNavigation().isDone() && tickCount % 40 == 0 && !getNavigation().moveTo(h.x, h.y, h.z, 0.7)) {
				teleportTo(h.x, h.y, h.z);
			} else if (getNavigation().isDone()) {
				getNavigation().moveTo(h.x, h.y, h.z, 0.7);
			}
			return;
		}
		getNavigation().stop();
		Player near = level().getNearestPlayer(this, 9);
		if (near != null) {
			getLookControl().setLookAt(near, 12, 30);
		} else {
			setYRot(Mth.approachDegrees(getYRot(), homeYaw, 6));
			setYHeadRot(getYRot());
		}
	}

	// ================================================================ blows

	protected void strike(double reach, double cos, float damage, double push) {
		Vec3 f = Vec3.directionFromRotation(0, getYRot());
		boolean any = false;
		for (ServerPlayer p : present()) {
			Vec3 to = p.position().subtract(position());
			double d = Math.sqrt(to.x * to.x + to.z * to.z);
			if (d > reach || Math.abs(to.y) > 2.5 || d > 0.6 && (to.x * f.x + to.z * f.z) / d < cos || !hasLineOfSight(p)) {
				continue;
			}
			any = true;
			blow(p, damage);
			shove(p, push, push > 0.5 ? 0.35 : 0.08);
		}
		if (any) {
			sound(SoundEvents.PLAYER_ATTACK_STRONG, 1, 0.9f);
		}
	}

	/** Hard skin and suits still feel him: at least a third of the blow gets through whatever they are made of (a shield stops all of it, and a nanotech suit keeps its share). */
	protected void blow(ServerPlayer p, float damage) {
		var source = damageSources().mobAttack(this);
		boolean suit = com.projecthero.mod.ironman.nanite.Nanites.shrugs(p, source); // before the hit: it may take the last nanites
		float had = com.projecthero.mod.ironman.HulkbusterShield.vitality(p) + p.getAbsorptionAmount();
		if (!p.hurt(source, damage) || suit || !fighters.contains(p.getUUID())) {
			return;
		}
		float lost = had - com.projecthero.mod.ironman.HulkbusterShield.vitality(p) - p.getAbsorptionAmount(), least = damage * 0.35f;
		if (lost >= 0 && lost < least && !p.isBlocking()) {
			p.setHealth(Math.max(1, p.getHealth() - (least - lost)));
		}
	}

	protected void shove(ServerPlayer p, double push, double up) {
		Vec3 f = flat(p);
		p.setDeltaMovement(p.getDeltaMovement().multiply(0.3, 0.3, 0.3).add(f.x * push, up, f.z * push));
		p.hurtMarked = true;
	}

	protected Vec3 flat(Entity to) {
		Vec3 d = to.position().subtract(position()).multiply(1, 0, 1);
		return d.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0, getYRot()) : d.normalize();
	}

	protected void face(Entity to, float most) {
		Vec3 d = flat(to);
		float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
		setYRot(Mth.approachDegrees(getYRot(), yaw, most));
		yBodyRot = getYRot();
		setYHeadRot(getYRot());
	}

	protected void play(int id) {
		entityData.set(ANIM, ((animKey() >> 8) + 1 & 0xFFFF) << 8 | id);
	}

	protected void sound(SoundEvent s, float volume, float pitch) {
		level().playSound(null, blockPosition(), s, getSoundSource(), volume, pitch);
	}

	// ================================================================ what he is not

	@Override
	public void remove(RemovalReason reason) {
		if (level() instanceof ServerLevel && !fighters.isEmpty()) {
			stand(WAITING, 0); // unloaded or removed: nobody stays without their powers
		}
		super.remove(reason);
	}

	@Override
	public boolean removeWhenFarAway(double d) {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean fireImmune() {
		return true;
	}

	@Override
	public boolean canBeLeashed() {
		return false;
	}

	@Override
	protected boolean canRide(Entity e) {
		return false;
	}

	@Override
	public boolean canUsePortal(boolean passengers) {
		return false;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource s) {
		return SoundEvents.PLAYER_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.PLAYER_BREATH;
	}

	@Override
	public int getMaxHeadYRot() {
		return 60;
	}
}
