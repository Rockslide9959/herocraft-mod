package com.projecthero.mod.leviathan.entity;

import java.util.List;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.syndicate.entity.SyndicateCriminal;
import com.projecthero.mod.syndicate.entity.SyndicateSkin;
import com.projecthero.mod.syndicate.entity.SyndicateThug;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: a <b>drowned cultist</b> of Leviathan's Graveyard -- a player-model human in a detailed skin (drawn by the
 * Syndicate player-model renderer with its own texture), who breathes water and swims as fast as it walks. Three kinds:
 * <ul>
 * <li>{@link Kind#CULTIST}: kelp-wrapped robes, barnacled skin, a trident (for show: the hit is the cultist's own).</li>
 * <li>{@link Kind#BONEMASK}: a Leviathan-tooth mask and rib-bone armour; tougher, hits harder, slower.</li>
 * <li>{@link Kind#PRIEST}: a coral crown and a nautilus; every 5 s mends the cult around it (4 health within 8).</li>
 * </ul>
 * Not an alarm guard (the graveyard has no alarm). No float goal: they stay down in the deep instead of bobbing up.
 */
public class DrownedCultist extends SyndicateThug {
	private static final EntityDataAccessor<Byte> DATA_KIND = SynchedEntityData.defineId(DrownedCultist.class, EntityDataSerializers.BYTE);
	public static final int PRIEST_HEAL_INTERVAL = 100;
	public static final float PRIEST_HEAL = 4.0f;

	// v0.18.7 borrowed skins (The Skindex, shipped publicly like every other skin; the _glow layers are made from them):
	//   textures/entity/leviathan/cultist_a.png <- https://www.minecraftskins.com/skin/16853235/ocean-cultist-remastered/
	//   textures/entity/leviathan/bonemask.png <- https://www.minecraftskins.com/skin/24065080/skull-face/
	//   textures/entity/leviathan/tide_priest.png <- https://www.minecraftskins.com/skin/23438758/drowned-man--with-driftwood-crown-/
	public enum Kind {
		CULTIST("cultist_a", 34, 6, 5.5, 0.30), BONEMASK("bonemask", 46, 10, 7.0, 0.26), PRIEST("tide_priest", 30, 4, 4.0, 0.30);

		private final ResourceLocation texture;
		public final double health;
		public final double armour;
		public final double damage;
		public final double speed;

		Kind(String skin, double health, double armour, double damage, double speed) {
			this.texture = ProjectHeroMod.id("textures/entity/leviathan/" + skin + ".png");
			this.health = health;
			this.armour = armour;
			this.damage = damage;
			this.speed = speed;
		}

		public ResourceLocation texture() {
			return texture;
		}
	}

	public DrownedCultist(EntityType<? extends DrownedCultist> type, Level level) {
		super(type, level);
		this.xpReward = 10;
		this.moveControl = new SwimMoveControl(this);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 34.0)
				.add(Attributes.MOVEMENT_SPEED, 0.30)
				.add(Attributes.ATTACK_DAMAGE, 5.5)
				.add(Attributes.ARMOR, 6.0)
				.add(Attributes.FOLLOW_RANGE, 32.0)
				.add(Attributes.STEP_HEIGHT, 1.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_KIND, (byte) 0);
	}

	@Override
	protected PathNavigation createNavigation(Level level) {
		return new AmphibiousPathNavigation(this, level);
	}

	@Override
	protected void registerGoals() {
		// no FloatGoal: a drowned cultist keeps to the bottom like the drowned do
		goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, false));
		goalSelector.addGoal(7, new RandomStrollGoal(this, 0.7));
		goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 12.0f));
		goalSelector.addGoal(9, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this, SyndicateCriminal.class).setAlertOthers(DrownedCultist.class));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	public Kind kind() {
		int i = entityData.get(DATA_KIND);
		Kind[] all = Kind.values();
		return i >= 0 && i < all.length ? all[i] : Kind.CULTIST;
	}

	/** Sets the kind: its look, its stats and what it holds. */
	public void setKind(Kind kind) {
		entityData.set(DATA_KIND, (byte) kind.ordinal());
		var hp = getAttribute(Attributes.MAX_HEALTH);
		if (hp != null) {
			hp.setBaseValue(kind.health);
		}
		var ar = getAttribute(Attributes.ARMOR);
		if (ar != null) {
			ar.setBaseValue(kind.armour);
		}
		var dmg = getAttribute(Attributes.ATTACK_DAMAGE);
		if (dmg != null) {
			dmg.setBaseValue(kind.damage);
		}
		var sp = getAttribute(Attributes.MOVEMENT_SPEED);
		if (sp != null) {
			sp.setBaseValue(kind.speed);
		}
		setHealth(getMaxHealth());
		ItemStack held = switch (kind) {
			case CULTIST -> new ItemStack(Items.TRIDENT);
			case BONEMASK -> new ItemStack(Items.BONE);
			case PRIEST -> new ItemStack(Items.NAUTILUS_SHELL);
		};
		held.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY); // the look only: the hit is the cultist's
		arm(held);
		setDropChance(EquipmentSlot.MAINHAND, 0f);
	}

	public ResourceLocation texture() {
		return kind().texture();
	}

	@Override
	protected SyndicateSkin defaultSkin() {
		return SyndicateSkin.THUG_A; // only decides the arm width (wide); the texture is the cultist's own
	}

	@Override
	public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, SpawnGroupData data) {
		SpawnGroupData out = super.finalizeSpawn(level, difficulty, reason, data);
		setSkin(SyndicateSkin.THUG_A);
		setKind(Kind.CULTIST);
		return out;
	}

	// ---------------------------------------------------------------- water

	@Override
	public boolean isPushedByFluid() {
		return false;
	}

	@Override
	public void travel(Vec3 input) {
		if (isControlledByLocalInstance() && isInWater()) {
			moveRelative(0.02f, input);
			move(MoverType.SELF, getDeltaMovement());
			setDeltaMovement(getDeltaMovement().scale(0.9));
		} else {
			super.travel(input);
		}
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!(level() instanceof ServerLevel server) || !isAlive()) {
			return;
		}
		if (kind() == Kind.PRIEST && tickCount % PRIEST_HEAL_INTERVAL == 0) {
			mendCult(server);
		}
		if (isInWater() && tickCount % 40 == 0) {
			server.sendParticles(ParticleTypes.BUBBLE, getX(), getY() + 1.7, getZ(), 2, 0.15, 0.1, 0.15, 0.02);
		}
	}

	/** The priest's mending: {@link #PRIEST_HEAL} to every hurt cultist (itself included) within 8. Returns how many. */
	public int mendCult(ServerLevel level) {
		List<DrownedCultist> near = level.getEntitiesOfClass(DrownedCultist.class, getBoundingBox().inflate(8),
				c -> c.isAlive() && c.getHealth() < c.getMaxHealth());
		for (DrownedCultist c : near) {
			c.heal(PRIEST_HEAL);
			level.sendParticles(ParticleTypes.GLOW, c.getX(), c.getY() + 1.2, c.getZ(), 6, 0.3, 0.5, 0.3, 0.02);
		}
		if (!near.isEmpty()) {
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.CONDUIT_AMBIENT_SHORT, getSoundSource(), 1.0f, 1.4f);
		}
		return near.size();
	}

	@Override
	public boolean doHurtTarget(net.minecraft.world.entity.Entity target) {
		boolean hit = super.doHurtTarget(target);
		if (hit && kind() == Kind.BONEMASK && target instanceof LivingEntity l) {
			l.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 40, 0), this);
		}
		return hit;
	}

	// ---------------------------------------------------------------- sounds

	@Override
	protected SoundEvent getAmbientSound() {
		return isInWater() ? SoundEvents.DROWNED_AMBIENT_WATER : SoundEvents.DROWNED_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return isInWater() ? SoundEvents.DROWNED_HURT_WATER : SoundEvents.DROWNED_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return isInWater() ? SoundEvents.DROWNED_DEATH_WATER : SoundEvents.DROWNED_DEATH;
	}

	// ---------------------------------------------------------------- save

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putByte("CultKind", entityData.get(DATA_KIND));
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		if (tag.contains("CultKind")) {
			entityData.set(DATA_KIND, tag.getByte("CultKind"));
		}
	}

	/** The drowned's swimming, for a melee mob: steer toward the path point in 3D while in water. */
	static final class SwimMoveControl extends MoveControl {
		private final DrownedCultist cultist;

		SwimMoveControl(DrownedCultist mob) {
			super(mob);
			this.cultist = mob;
		}

		@Override
		public void tick() {
			if (!cultist.isInWater()) {
				super.tick();
				return;
			}
			LivingEntity target = cultist.getTarget();
			if (target != null && target.getY() > cultist.getY() + 0.5) {
				cultist.setDeltaMovement(cultist.getDeltaMovement().add(0, 0.004, 0));
			}
			if (operation != MoveControl.Operation.MOVE_TO || cultist.getNavigation().isDone()) {
				cultist.setSpeed(0f);
				if (!cultist.onGround()) {
					cultist.setDeltaMovement(cultist.getDeltaMovement().add(0, -0.006, 0));
				}
				return;
			}
			double dx = wantedX - cultist.getX();
			double dy = wantedY - cultist.getY();
			double dz = wantedZ - cultist.getZ();
			double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
			if (d < 1.0e-5) {
				cultist.setSpeed(0f);
				return;
			}
			dy /= d;
			float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0f;
			cultist.setYRot(rotlerp(cultist.getYRot(), yaw, 90.0f));
			cultist.yBodyRot = cultist.getYRot();
			float want = (float) (speedModifier * cultist.getAttributeValue(Attributes.MOVEMENT_SPEED));
			float s = Mth.lerp(0.125f, cultist.getSpeed(), want);
			cultist.setSpeed(s);
			cultist.setDeltaMovement(cultist.getDeltaMovement().add(s * dx * 0.005, s * dy * 0.1, s * dz * 0.005));
		}
	}

	/** Every live cultist is a {@link Mob}: a helper for tests. */
	public static boolean isCultist(Mob m) {
		return m instanceof DrownedCultist;
	}
}
