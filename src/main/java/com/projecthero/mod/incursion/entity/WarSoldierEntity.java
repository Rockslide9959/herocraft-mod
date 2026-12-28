package com.projecthero.mod.incursion.entity;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import com.projecthero.mod.doctordoom.DoomFx;
import com.projecthero.mod.incursion.battleworld.BattleworldItems;
import com.projecthero.mod.incursion.battleworld.WarSoldiers;
import com.projecthero.mod.event.boss.BossTargets;
import com.projecthero.mod.event.boss.BossThreat;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: a soldier of one of Battleworld's four armies: the City's robots, the frozen realm, the Viltrumite colony, the dead. One class for
 * friend and foe; {@link #ours} says which it is to the players. They fight each other as well. Never saved: whoever leads them
 * ({@code War}, {@code WarSoldiers}) sends new ones.
 */
public class WarSoldierEntity extends Monster {
	public static final int FIGHTER = 0, SHOOTER = 1, COMMANDER = 2, HERO = 3;
	public static final int SLAM_WARNS = 26, SLAM_END = 52, AIMS = 22;
	private static final EntityDataAccessor<Integer> ARMY = SynchedEntityData.defineId(WarSoldierEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> ROLE = SynchedEntityData.defineId(WarSoldierEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> OURS = SynchedEntityData.defineId(WarSoldierEntity.class, EntityDataSerializers.BOOLEAN);
	/** Whom a shooter aims at (entity id), or -1; a commander's blow: -2. */
	private static final EntityDataAccessor<Integer> AIM = SynchedEntityData.defineId(WarSoldierEntity.class, EntityDataSerializers.INT);
	/** Health, damage, speed, size of the four armies. */
	private static final double[][] STATS = { { 30, 5, 0.29, 1 }, { 46, 7, 0.25, 1.3 }, { 60, 8, 0.36, 1 }, { 14, 4, 0.27, 1 } };

	private final BossThreat threat = new BossThreat(this).range(48).holdWhile(() -> this.slam > 0);
	private ServerBossEvent bar;
	/** Where it goes when nobody is near; null: it stays. */
	public Vec3 goal;
	/** It belongs to somebody's list: a patrol, a vault, a war. */
	public String group = "";
	/** In a champion's duel only this player counts. */
	public UUID duel;
	/** Whom a commander hunts before all others. */
	public UUID hunts;
	private int nextHit, slam, sinceSlam, aim;

	public WarSoldierEntity(EntityType<? extends WarSoldierEntity> type, Level level) {
		super(type, level);
		xpReward = 3;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 30).add(Attributes.MOVEMENT_SPEED, 0.29).add(Attributes.FOLLOW_RANGE, 40).add(Attributes.STEP_HEIGHT, 1.1)
				.add(Attributes.ATTACK_DAMAGE, 5).add(Attributes.ARMOR, 2);
	}

	public static WarSoldierEntity create(ServerLevel level, Vec3 at, int army, int role, boolean ours, String group) {
		WarSoldierEntity s = BattleworldItems.SOLDIER.create(level);
		if (s == null) {
			return null;
		}
		s.entityData.set(ARMY, army);
		s.entityData.set(ROLE, role);
		s.entityData.set(OURS, ours);
		s.group = group;
		double[] v = STATS[army];
		double health = role == COMMANDER ? 360 : role == HERO ? 160 : role == SHOOTER ? v[0] * 0.7 : v[0];
		s.base(Attributes.MAX_HEALTH, health);
		s.base(Attributes.ATTACK_DAMAGE, role == COMMANDER ? v[1] + 5 : role == HERO ? v[1] + 4 : v[1]);
		s.base(Attributes.MOVEMENT_SPEED, v[2]);
		s.base(Attributes.SCALE, v[3] * (role == COMMANDER ? 1.3 : 1));
		if (role == COMMANDER) {
			s.base(Attributes.KNOCKBACK_RESISTANCE, 0.9);
			s.base(Attributes.ARMOR, 8);
			s.xpReward = 60;
			s.bar = new ServerBossEvent(Component.translatable("entity.projecthero.war_soldier.commander." + army), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS);
		}
		net.minecraft.world.item.Item held = role == SHOOTER ? army == 0 || army == 2 ? null : net.minecraft.world.item.Items.CROSSBOW
				: army == 1 ? role == COMMANDER ? net.minecraft.world.item.Items.DIAMOND_AXE : net.minecraft.world.item.Items.IRON_AXE : army == 3 ? role == COMMANDER ? net.minecraft.world.item.Items.NETHERITE_SWORD : net.minecraft.world.item.Items.STONE_SWORD : null;
		if (held != null) { // only to look at: what it does comes from its own strength
			net.minecraft.world.item.ItemStack stack = new net.minecraft.world.item.ItemStack(held);
			stack.set(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS, net.minecraft.world.item.component.ItemAttributeModifiers.EMPTY);
			s.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, stack);
		}
		s.setHealth(s.getMaxHealth());
		s.moveTo(at.x, at.y, at.z, level.random.nextFloat() * 360, 0);
		level.addFreshEntity(s);
		return s;
	}

	private void base(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> a, double v) {
		if (getAttribute(a) != null) {
			getAttribute(a).setBaseValue(v);
		}
	}

	/** Harder to beat: {@code by} times the health. */
	public void tougher(double by) {
		base(Attributes.MAX_HEALTH, getMaxHealth() * by);
		setHealth(getMaxHealth());
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		super.defineSynchedData(b);
		b.define(ARMY, 0).define(ROLE, 0).define(OURS, false).define(AIM, -1);
	}

	public int army() {
		return entityData.get(ARMY);
	}

	public int role() {
		return entityData.get(ROLE);
	}

	public boolean ours() {
		return entityData.get(OURS);
	}

	public int aim() {
		return entityData.get(AIM);
	}

	/** On the players' side of this war? */
	private boolean foe(LivingEntity e) {
		if (e instanceof WarSoldierEntity s) {
			return s.ours() != ours() && s.duel == null && duel == null && s.isAlive();
		}
		return !ours() && e instanceof Player && (duel == null || e.getUUID().equals(duel)) && BossTargets.isPlayerVictim(this, e);
	}

	@Override
	protected Component getTypeName() {
		return Component.translatable("entity.projecthero.war_soldier." + (role() == COMMANDER ? "commander." : role() == HERO ? "hero." : role() == SHOOTER ? "shooter." : "") + army());
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		if (bar != null) {
			if (tickCount % 20 == 1) {
				bar();
			}
			bar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0, 1));
			threat.tick();
		}
		LivingEntity t = getTarget();
		if ((tickCount + getId()) % 12 == 0 || t != null && !foe(t)) {
			t = choose(level);
			setTarget(t);
		}
		if (slam > 0) {
			slam(level);
			return;
		}
		if (role() == SHOOTER && t != null) {
			shoot(level, t);
			return;
		}
		if ((tickCount + getId()) % 8 == 0) {
			if (t != null) {
				getNavigation().moveTo(t, role() == COMMANDER ? 1.15 : 1.1);
			} else if (goal != null && distanceToSqr(goal) > 9) {
				getNavigation().moveTo(goal.x, goal.y, goal.z, 1);
			}
		}
		if (t == null) {
			return;
		}
		getLookControl().setLookAt(t, 30, 30);
		if (army() == 2 && onGround() && tickCount % 30 == 0 && distanceToSqr(t) > 25 && distanceToSqr(t) < 200) { // Viltrumites leap at them
			Vec3 to = t.position().subtract(position()).multiply(1, 0, 1).normalize();
			setDeltaMovement(to.x * 1.1, 0.42, to.z * 1.1);
		}
		sinceSlam++;
		if (role() == COMMANDER && sinceSlam > 140 && distanceToSqr(t) < 36) {
			sinceSlam = 0;
			slam = 1;
			getNavigation().stop();
			entityData.set(AIM, -2);
			HexEntity h = HexEntity.open(level, HexEntity.MARK, position(), 0, 5, SLAM_WARNS, this);
			if (h != null) {
				h.tint(WarSoldiers.COLOURS[army()]);
			}
			playSound(SoundEvents.RAVAGER_ROAR, 1.2f, 0.7f);
			return;
		}
		double reach = getBbWidth() * 1.6 + 1.2;
		if (--nextHit <= 0 && distanceToSqr(t) < reach * reach && Math.abs(t.getY() - getY()) < 2.4) {
			nextHit = role() == COMMANDER ? 22 : 20 + random.nextInt(6);
			swing(InteractionHand.MAIN_HAND);
			strike(t, (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
		}
	}

	private void strike(LivingEntity t, float damage) {
		boolean hit = role() == COMMANDER && t instanceof Player ? HeliodorEntity.strike(t, damageSources().mobAttack(this), damage) : t.hurt(damageSources().mobAttack(this), t instanceof WarSoldierEntity ? damage * 0.8f : damage);
		if (hit && army() == 1) {
			t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, role() == COMMANDER ? 1 : 0), this);
		}
	}

	private LivingEntity choose(ServerLevel level) {
		if (bar != null) {
			if (hunts != null && level.getPlayerByUUID(hunts) instanceof Player p && foe(p) && p.distanceToSqr(this) < 60 * 60) {
				return p;
			}
			LivingEntity s = threat.strongest();
			if (s != null && foe(s)) {
				return s;
			}
		}
		double range = role() == SHOOTER ? 34 : 26;
		List<LivingEntity> l = level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(range, 14, range), this::foe);
		// who already fights somebody else is less interesting
		return l.stream().min(Comparator.comparingDouble(e -> distanceToSqr(e) * (e instanceof Player ? 1.3 : 1) + (e == getTarget() ? -20 : 0))).orElse(null);
	}

	private void slam(ServerLevel level) {
		getNavigation().stop();
		if (slam == SLAM_WARNS) {
			DoomFx.shake(level, position(), 0.6f, 12, 24);
			DoomFx.forced(level, ParticleTypes.EXPLOSION, position().add(0, 0.4, 0), 8, 2, 0);
			playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.6f, 0.7f);
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(6), this::foe)) {
				if (e.distanceToSqr(this) < 5.3 * 5.3 && e.getY() - getY() < 2) {
					strike(e, 13);
					Vec3 d = e.position().subtract(position()).multiply(1, 0, 1).normalize();
					e.push(d.x * 0.9, 0.5, d.z * 0.9);
					e.hurtMarked = true;
				}
			}
		}
		if (++slam > SLAM_END) { // out of breath
			slam = 0;
			entityData.set(AIM, -1);
		}
	}

	/** A line of light first, then the shot along it. */
	private void shoot(ServerLevel level, LivingEntity t) {
		getNavigation().stop();
		getLookControl().setLookAt(t, 60, 60);
		if (aim == 0) {
			if (--nextHit > 0 || !hasLineOfSight(t)) {
				if (!hasLineOfSight(t) && (tickCount + getId()) % 20 == 0 && goal == null) {
					getNavigation().moveTo(t, 1);
				}
				return;
			}
			aim = 1;
			entityData.set(AIM, t.getId());
			return;
		}
		if (++aim >= AIMS) {
			aim = 0;
			nextHit = 40 + random.nextInt(20);
			entityData.set(AIM, -1);
			if (hasLineOfSight(t)) {
				DoomFx.line(level, ParticleTypes.ELECTRIC_SPARK, getEyePosition().add(0, -0.2, 0), t.position().add(0, t.getBbHeight() * 0.6, 0), 0.9);
				playSound(SoundEvents.FIREWORK_ROCKET_BLAST, 1.2f, 1.5f);
				// whoever moves sideways in time is missed
				if (t.getDeltaMovement().multiply(1, 0, 1).lengthSqr() < 0.02 || random.nextInt(3) == 0) {
					t.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
				}
			}
		}
	}

	private void bar() {
		for (ServerPlayer p : ((ServerLevel) level()).players()) {
			if (p.distanceToSqr(this) < 48 * 48 && !p.isSpectator()) {
				bar.addPlayer(p);
			} else {
				bar.removePlayer(p);
			}
		}
	}

	/** A friend of the players: an empty hand binds its wounds. */
	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (!ours() || hand != InteractionHand.MAIN_HAND || !player.getMainHandItem().isEmpty()) {
			return InteractionResult.PASS;
		}
		if (player instanceof ServerPlayer p && getHealth() < getMaxHealth()) {
			WarSoldiers.heal(p, this);
		}
		return InteractionResult.sidedSuccess(level().isClientSide);
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (level().isClientSide || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return super.hurt(source, amount);
		}
		Entity by = source.getEntity();
		if (by instanceof WarSoldierEntity s && s.ours() == ours() || by instanceof Player p && (ours() || duel != null && !p.getUUID().equals(duel)) || by == null && role() == COMMANDER) {
			return false;
		}
		if (role() == COMMANDER) {
			amount = Math.min(amount, slam > SLAM_WARNS ? 45 : 24);
		}
		boolean hit = super.hurt(source, amount);
		if (hit && bar != null) {
			threat.record(source, amount);
		}
		return hit;
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (level() instanceof ServerLevel level) {
			WarSoldiers.fell(level, this, source.getEntity() instanceof ServerPlayer p ? p : null);
		}
	}

	/** Also when its land is unloaded: {@link #remove} isn't called then, and the bar would stay on the screen. */
	@Override
	public void stopSeenByPlayer(net.minecraft.server.level.ServerPlayer p) {
		super.stopSeenByPlayer(p);
		if (bar != null) {
			bar.removePlayer(p);
		}
	}

	@Override
	public void remove(RemovalReason reason) {
		if (bar != null) {
			bar.removeAllPlayers();
		}
		super.remove(reason);
	}

	/** Leaves without a fight. */
	public void leave() {
		if (level() instanceof ServerLevel level) {
			DoomFx.forced(level, ParticleTypes.POOF, position().add(0, 1, 0), 8, 0.3, 0.03);
		}
		discard();
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean byPlayer) {
	}

	@Override
	protected boolean shouldDropLoot() {
		return false;
	}

	@Override
	public boolean removeWhenFarAway(double d) {
		return false;
	}

	@Override
	protected boolean shouldDespawnInPeaceful() {
		return false;
	}

	@Override
	protected boolean isSunBurnTick() {
		return false;
	}

	@Override
	public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
		return army() != 2 && super.causeFallDamage(distance, multiplier * 0.5f, source);
	}

	@Override
	public boolean canChangeDimensions(Level from, Level to) {
		return false;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return switch (army()) {
			case 0 -> SoundEvents.IRON_GOLEM_HURT;
			case 3 -> SoundEvents.SKELETON_HURT;
			default -> SoundEvents.PLAYER_HURT;
		};
	}

	@Override
	protected SoundEvent getDeathSound() {
		return switch (army()) {
			case 0 -> SoundEvents.IRON_GOLEM_DEATH;
			case 3 -> SoundEvents.SKELETON_DEATH;
			default -> SoundEvents.PLAYER_DEATH;
		};
	}

	@Override
	protected float getSoundVolume() {
		return 0.5f;
	}

	/** For the tests and the renderer. */
	public static ChatFormatting ink(boolean ours) {
		return ours ? ChatFormatting.GREEN : ChatFormatting.RED;
	}
}
