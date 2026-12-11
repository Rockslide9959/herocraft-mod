package com.projecthero.mod.ultron.contagion.entity;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.ultron.UltronCombat;
import com.projecthero.mod.ultron.contagion.ContagionConfig;
import com.projecthero.mod.ultron.contagion.item.ContagionItems;
import com.projecthero.mod.ultron.entity.UltronRobot;
import com.projecthero.mod.ultron.entity.UltronSkin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * v0.18.4: an <b>Ultron Grunt</b> -- the cheap, basic robot every grown Ultron Nexus stamps out while a player is near
 * ({@link UltronNexusEntity}: before its Override {@link ContagionConfig.Minions#gruntBatchSize} at once, up to {@link ContagionConfig.Minions#gruntMaxAlive}, a batch every
 * {@link ContagionConfig.Minions#gruntIntervalTicks}). Melee only: it walks up and punches. Drops Ultron Scrap and, now and
 * then, a Nanite Sample -- the first way into the Override Spike recipe. When its Nexus falls it collapses.
 */
public class UltronGruntEntity extends NexusMinionEntity {
	public UltronGruntEntity(EntityType<? extends UltronGruntEntity> type, Level level) {
		super(type, level);
		this.xpReward = 5;
	}

	public static AttributeSupplier.Builder createAttributes() {
		ContagionConfig.Minions cfg = ContagionConfig.minions();
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, cfg.gruntHealth)
				.add(Attributes.ARMOR, cfg.gruntArmor)
				.add(Attributes.ATTACK_DAMAGE, cfg.gruntDamage)
				.add(Attributes.MOVEMENT_SPEED, cfg.gruntSpeed)
				.add(Attributes.FOLLOW_RANGE, 32.0)
				.add(Attributes.STEP_HEIGHT, 1.0);
	}

	@Override
	public UltronSkin skin() {
		return UltronSkin.GRUNT;
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, false));
		goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.8));
		goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 12.0f));
		goalSelector.addGoal(9, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this, UltronRobot.class));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
		targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, IronGolem.class, true));
	}

	@Override
	public boolean doHurtTarget(Entity target) {
		boolean hit = super.doHurtTarget(target);
		if (hit && target instanceof ServerPlayer sp) {
			UltronCombat.drainSuit(sp, (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
		}
		return hit;
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (level() instanceof ServerLevel server && !isDeadOrDying() && tickCount % 40 == 0 && nexusGone(server)) {
			kill(); // its Nexus fell: the link is cut and it drops where it stands
			return;
		}
		if (!level().isClientSide() && !isNoAi()) {
			LivingEntity t = getTarget();
			setAction(t != null && distanceToSqr(t) < 9 ? ACTION_AIM : ACTION_NONE);
		}
	}

	/**
	 * Its Nexus fell: every loaded Grunt bound to {@code nexusId} within 128 blocks of {@code centre} collapses now (ticking or
	 * not). Grunts in unloaded chunks catch up through their own check when they load. Returns how many fell.
	 */
	public static int collapseFor(ServerLevel level, java.util.UUID nexusId, net.minecraft.world.phys.Vec3 centre) {
		int n = 0;
		for (UltronGruntEntity g : level.getEntitiesOfClass(UltronGruntEntity.class, new net.minecraft.world.phys.AABB(centre, centre).inflate(128),
				g -> g.isAlive() && !g.isDeadOrDying() && nexusId.equals(g.nexusId()))) {
			g.kill();
			n++;
		}
		return n;
	}

	/** What one Grunt drops: {@code scrapMin..scrapMax} Ultron Scrap, plus a Nanite Sample on a {@code sampleChance} roll. */
	public static List<ItemStack> rollDrops(RandomSource random) {
		ContagionConfig.Minions cfg = ContagionConfig.minions();
		List<ItemStack> out = new ArrayList<>();
		int scrap = cfg.gruntScrapMin + random.nextInt(Math.max(1, cfg.gruntScrapMax - cfg.gruntScrapMin + 1));
		if (scrap > 0) {
			out.add(new ItemStack(ContagionItems.ULTRON_SCRAP, scrap));
		}
		if (random.nextDouble() < cfg.gruntSampleChance) {
			out.add(new ItemStack(ContagionItems.NANITE_SAMPLE, 1));
		}
		return out;
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
		super.dropCustomDeathLoot(level, source, recentlyHit);
		for (ItemStack s : rollDrops(random)) {
			spawnAtLocation(s, 0.5f);
		}
	}
}
