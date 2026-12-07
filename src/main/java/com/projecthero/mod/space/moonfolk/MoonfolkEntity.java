package com.projecthero.mod.space.moonfolk;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.space.village.MoonVillageSounds;
import com.projecthero.mod.space.village.VillageHeartBlockEntity;
import com.projecthero.mod.space.village.VillagePlan;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;

/**
 * v0.18.2: one of the Moonfolk: tall, pale, big dark eyes, woven robes. They keep their village's hours ({@link VillagePlan}): work,
 * sit by the Hearth, stroll over the bridges and sleep, each on their own clock, so a village is never all asleep. They never jump
 * (the Moon would carry them off): a high step takes them anywhere their own paths go.
 */
public class MoonfolkEntity extends PathfinderMob {
	public static final int IDLE = 0, WORK = 1, SIT = 2, SLEEP = 3, CHEER = 4;
	/** One of their days, and how much of it they sleep. */
	private static final int DAY = 24_000, NIGHT = 6_000;
	/** How long one you hit won't deal with you. */
	private static final int GRUDGE_TICKS = 1_200;

	private static final EntityDataAccessor<Byte> JOB = SynchedEntityData.defineId(MoonfolkEntity.class, EntityDataSerializers.BYTE);
	/** Bit 1 a woman, bit 2 a child, the rest the look. */
	private static final EntityDataAccessor<Byte> LOOK = SynchedEntityData.defineId(MoonfolkEntity.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Byte> ACTION = SynchedEntityData.defineId(MoonfolkEntity.class, EntityDataSerializers.BYTE);

	private record Stock(int[] used, long refillAt) {
	}

	private BlockPos home;
	private int slot = -1;
	private int bed = -1;
	private final Map<UUID, Stock> stock = new HashMap<>();
	private final Map<UUID, Long> grudges = new HashMap<>();
	private final Set<ServerPlayer> trading = new HashSet<>();
	private int cheerTicks, awakeTicks;
	private long lastSale;
	private LifeGoal life;

	public MoonfolkEntity(EntityType<? extends MoonfolkEntity> type, Level level) {
		super(type, level);
		setPersistenceRequired();
		getNavigation().setMaxVisitedNodesMultiplier(4f);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return createMobAttributes().add(Attributes.MAX_HEALTH, 24).add(Attributes.MOVEMENT_SPEED, 0.24).add(Attributes.FOLLOW_RANGE, 64)
				.add(Attributes.STEP_HEIGHT, 1.1);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		super.defineSynchedData(b);
		b.define(JOB, (byte) MoonfolkJob.FOLK.ordinal());
		b.define(LOOK, (byte) 0);
		b.define(ACTION, (byte) IDLE);
	}

	@Override
	protected void registerGoals() {
		life = new LifeGoal();
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(1, new PanicGoal(this, 1.7));
		goalSelector.addGoal(2, life);
		goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 7f, 0.05f) {
			@Override
			public boolean canUse() {
				return action() != SLEEP && super.canUse();
			}
		});
		goalSelector.addGoal(4, new RandomLookAroundGoal(this) {
			@Override
			public boolean canUse() {
				return action() == IDLE && super.canUse();
			}
		});
	}

	// ------------------------------------------------------------------ who

	/** Makes this the village's resident number {@code slot}. */
	public void settle(VillagePlan.Resident r, BlockPos heart, int slot) {
		be(r.job(), r.female(), r.child(), r.look());
		this.home = heart;
		this.slot = slot;
		this.bed = r.bed();
	}

	public void be(MoonfolkJob job, boolean female, boolean child, int look) {
		entityData.set(JOB, (byte) job.ordinal());
		entityData.set(LOOK, (byte) ((female ? 1 : 0) | (child ? 2 : 0) | look << 2));
		getAttribute(Attributes.SCALE).setBaseValue(child ? 0.6 : 0.96 + (look * 5 + job.ordinal() * 3) % 7 * 0.01);
	}

	public MoonfolkJob job() {
		return MoonfolkJob.byIndex(entityData.get(JOB));
	}

	public boolean female() {
		return (entityData.get(LOOK) & 1) != 0;
	}

	public boolean child() {
		return (entityData.get(LOOK) & 2) != 0;
	}

	public int look() {
		return entityData.get(LOOK) >> 2;
	}

	public int action() {
		return entityData.get(ACTION);
	}

	private void act(int a) {
		entityData.set(ACTION, (byte) a);
	}

	@Override
	protected Component getTypeName() {
		return Component.translatable("entity.projecthero.moonfolk." + (child() ? "child" : job().id()));
	}

	/** From a spawn egg: someone, without a village. */
	@Override
	public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance d, MobSpawnType type, SpawnGroupData data) {
		be(MoonfolkJob.byIndex(random.nextInt(6)), random.nextBoolean(), false, random.nextInt(4));
		return super.finalizeSpawn(level, d, type, data);
	}

	private VillageHeartBlockEntity heart() {
		return home != null && level().isLoaded(home) && level().getBlockEntity(home) instanceof VillageHeartBlockEntity h ? h : null;
	}

	// ------------------------------------------------------------------ the day

	/** Is it this one's night? */
	private boolean night() {
		return job() != MoonfolkJob.ELDER && bed >= 0 && Math.floorMod(level().getGameTime() + slot * 6_700L, DAY) < NIGHT;
	}

	public void cheer(int ticks) {
		cheerTicks = ticks;
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		trading.removeIf(p -> p.isRemoved() || distanceToSqr(p) > 144);
		cheerTicks = Math.max(0, cheerTicks - 1);
		awakeTicks = Math.max(0, awakeTicks - 1);
		if (!trading.isEmpty()) {
			getLookControl().setLookAt(trading.iterator().next(), 30, 30);
		}
		if (cheerTicks > 0 && random.nextInt(90) == 0) {
			playSound(MoonVillageSounds.FOLK_CHEER, 0.7f, getVoicePitch());
			if (random.nextBoolean() && level() instanceof ServerLevel sl) {
				MoonfolkQuest.rocket(sl, this, random.nextInt(2));
			}
		}
		if (action() == WORK && random.nextInt(70) == 0) {
			workSound();
		}
		if (tickCount % 100 == 0) {
			VillageHeartBlockEntity h = heart();
			if (h != null && !h.holds(slot, getUUID())) {
				discard(); // someone else has taken this place since
			} else if (h != null && (distanceToSqr(home.getCenter()) > 80 * 80 || getY() > home.getY() + 46)) {
				goHome(h);
			}
		}
	}

	private void workSound() {
		switch (job()) {
			case MINER -> playSound(SoundEvents.STONE_HIT, 0.5f, 0.8f + random.nextFloat() * 0.2f);
			case SMITH -> playSound(SoundEvents.ANVIL_USE, 0.12f, 1.5f + random.nextFloat() * 0.2f);
			case FARMER -> playSound(SoundEvents.FUNGUS_STEP, 0.5f, 1f);
			case AIR_KEEPER -> playSound(SoundEvents.AZALEA_LEAVES_HIT, 0.5f, 1.2f);
			default -> {
			}
		}
	}

	/** Straight back to bed (or the Hearth), for someone who got lost. */
	private void goHome(VillageHeartBlockEntity h) {
		List<VillagePlan.Spot> all = h.plan().spots;
		if (all.isEmpty()) {
			return;
		}
		BlockPos p = all.get(bed >= 0 && bed < all.size() ? bed : 0).pos();
		getNavigation().stop();
		teleportTo(p.getX() + 0.5, p.getY() + 0.1, p.getZ() + 0.5);
	}

	/** Work, sit, stroll, sleep: walk to the place for it, then stay a while. */
	private final class LifeGoal extends Goal {
		private VillagePlan.Spot spot;
		private int stay, tries, repath;
		private boolean there, sleeping;

		LifeGoal() {
			setFlags(EnumSet.of(Flag.MOVE));
		}

		@Override
		public boolean canUse() {
			return true;
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void stop() {
			act(IDLE);
			getNavigation().stop();
			there = false;
			repath = 0;
		}

		void wake() {
			spot = null;
			act(IDLE);
		}

		@Override
		public void tick() {
			if (cheerTicks > 0 && trading.isEmpty() && home != null && home.distToCenterSqr(position()) > 36 + 9 * (slot % 5)) {
				// everyone comes to the Hearth
				act(IDLE);
				if (getNavigation().isDone() || --repath <= 0) {
					repath = 60;
					if (!getNavigation().moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 1.25)) {
						act(CHEER);
					}
				}
				return;
			}
			if (cheerTicks > 0 || !trading.isEmpty()) {
				getNavigation().stop();
				act(cheerTicks > 0 ? CHEER : action() == SIT ? SIT : IDLE);
				repath = 10;
				return;
			}
			boolean night = night() && awakeTicks == 0;
			if (--stay <= 0 || spot != null && night != sleeping) {
				choose(night);
			}
			if (spot == null) {
				act(IDLE);
				return;
			}
			BlockPos p = spot.pos();
			double dx = getX() - p.getX() - 0.5, dz = getZ() - p.getZ() - 0.5, d = dx * dx + dz * dz;
			boolean level = Math.abs(getY() - p.getY()) < 1.2;
			if (there) {
				if (level && d < 2) {
					settleIn();
				} else {
					there = false; // pushed away
				}
			} else if (level && (d < 0.06 || d < 1.5 && tries > 2)) {
				there = true;
				tries = 0;
				getNavigation().stop();
			} else if (level && d < 1.5) {
				// the last step, straight there
				getNavigation().stop();
				getMoveControl().setWantedPosition(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 0.8);
				if (--repath <= 0) {
					repath = 20;
					tries++;
				}
			} else if (getNavigation().isDone() && --repath <= 0) {
				repath = 30 + random.nextInt(20);
				act(IDLE);
				getNavigation().moveTo(getNavigation().createPath(p, 0), 1.0);
				if (++tries > 8) {
					tries = 0;
					if (level().getNearestPlayer(MoonfolkEntity.this, 24) == null) {
						teleportTo(p.getX() + 0.5, p.getY() + 0.1, p.getZ() + 0.5);
					} else {
						stay = 0;
					}
				}
			}
		}

		private void settleIn() {
			int a = switch (spot.use()) {
				case BED -> SLEEP;
				case SIT, ELDER -> SIT;
				case STROLL -> IDLE;
				default -> WORK;
			};
			act(a);
			if (a != IDLE) {
				setPos(spot.pos().getX() + 0.5, getY(), spot.pos().getZ() + 0.5);
				setYRot(spot.yaw());
				yBodyRot = spot.yaw();
				if (a == SLEEP) {
					setYHeadRot(spot.yaw());
					setXRot(0);
				}
			}
		}

		private void choose(boolean night) {
			VillageHeartBlockEntity h = heart();
			there = false;
			tries = 0;
			repath = 0;
			sleeping = night;
			spot = null;
			getNavigation().stop();
			if (h == null) {
				stay = 100;
				return;
			}
			if (night && bed < h.plan().spots.size()) {
				spot = h.plan().spots.get(bed);
				stay = NIGHT;
				return;
			}
			float f = random.nextFloat();
			VillagePlan.Use work = job().work(), use;
			if (work != null && f < (job() == MoonfolkJob.ELDER ? 0.92f : 0.7f)) {
				use = work;
				stay = 900 + random.nextInt(1_800);
			} else if (f > (child() ? 0.9f : work == null ? 0.5f : 0.85f)) {
				use = VillagePlan.Use.SIT;
				stay = 500 + random.nextInt(900);
			} else {
				use = VillagePlan.Use.STROLL;
				stay = 300 + random.nextInt(child() ? 100 : 400);
			}
			List<VillagePlan.Spot> all = h.spots(use);
			List<MoonfolkEntity> others = level().getEntitiesOfClass(MoonfolkEntity.class, getBoundingBox().inflate(80, 40, 80), e -> e != MoonfolkEntity.this);
			for (int i = 0; i < 6 && !all.isEmpty(); i++) {
				VillagePlan.Spot s = all.get(random.nextInt(all.size()));
				if (others.stream().noneMatch(e -> e.life.spot != null && e.life.spot.pos().equals(s.pos()))) {
					spot = s;
					return;
				}
			}
			stay = 60;
		}
	}

	// ------------------------------------------------------------------ people

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND || !isAlive() || player.getItemInHand(hand).getItem() instanceof SpawnEggItem) {
			return super.mobInteract(player, hand);
		}
		if (player instanceof ServerPlayer p) {
			if (action() == SLEEP) {
				awakeTicks = 1_200;
				life.wake();
			}
			getLookControl().setLookAt(p, 60, 60);
			if (refuses(p)) {
				playSound(MoonVillageSounds.FOLK_NO, 1f, getVoicePitch());
				say(p, "refuse", 1);
			} else if (job() == MoonfolkJob.ELDER) {
				playSound(MoonVillageSounds.FOLK_YES, 0.8f, 0.8f);
				MoonfolkQuest.talk(p, this);
			} else if (job().trades()) {
				playSound(MoonVillageSounds.FOLK_YES, 0.6f, getVoicePitch());
				new MoonfolkTrades.Session(this, p).open();
			} else {
				playSound(MoonVillageSounds.FOLK_AMBIENT, 0.8f, getVoicePitch());
				if (child()) {
					say(p, "child", 3);
				} else if (MoonfolkQuest.state(p).beaten()) {
					say(p, "thanks", 2);
				} else {
					say(p, "folk", 6);
				}
			}
		}
		return InteractionResult.sidedSuccess(level().isClientSide);
	}

	private void say(ServerPlayer p, String what, int lines) {
		p.displayClientMessage(Component.translatable("message.projecthero.moonfolk." + what + "." + random.nextInt(lines)).withStyle(ChatFormatting.AQUA), true);
	}

	boolean refuses(ServerPlayer p) {
		return grudges.getOrDefault(p.getUUID(), 0L) > level().getGameTime();
	}

	void trading(ServerPlayer p) {
		trading.add(p);
	}

	void doneTrading(ServerPlayer p) {
		trading.remove(p);
	}

	/** How much of each offer this player has bought since the last restock, or null. */
	int[] used(ServerPlayer p) {
		Stock s = stock.get(p.getUUID());
		return s == null || s.refillAt <= level().getGameTime() ? null : s.used;
	}

	void sold(ServerPlayer p, int offer, int offers) {
		int[] u = used(p);
		long now = level().getGameTime();
		Stock s = u != null && u.length == offers ? stock.get(p.getUUID()) : new Stock(new int[offers], now + MoonfolkTrades.RESTOCK_TICKS);
		if (offer >= 0 && offer < offers) {
			s.used[offer]++;
		}
		stock.put(p.getUUID(), s);
		if (now - lastSale > 8) {
			playSound(MoonVillageSounds.FOLK_YES, 0.8f, getVoicePitch());
		}
		lastSale = now;
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (source.is(net.minecraft.world.damagesource.DamageTypes.FIREWORKS)) {
			return false; // their own party
		}
		boolean hit = super.hurt(source, amount);
		if (hit && !level().isClientSide) {
			life.wake();
			awakeTicks = 600;
			if (source.getEntity() instanceof ServerPlayer p && !p.isCreative()) {
				grudges.put(p.getUUID(), level().getGameTime() + GRUDGE_TICKS);
				if (trading.contains(p)) {
					p.closeContainer();
				}
				MoonfolkQuest.wronged(p, !isAlive());
			}
		}
		return hit;
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		VillageHeartBlockEntity h = level().isClientSide ? null : heart();
		if (h != null) {
			h.lost(slot, getUUID(), level().getGameTime());
		}
	}

	@Override
	public boolean isPushable() {
		return action() != SLEEP && super.isPushable();
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	public boolean canBeLeashed() {
		return false;
	}

	@Override
	public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	protected boolean canRide(Entity vehicle) {
		return false;
	}

	// ------------------------------------------------------------------ voices

	@Override
	protected SoundEvent getAmbientSound() {
		return action() == SLEEP ? null : MoonVillageSounds.FOLK_AMBIENT;
	}

	@Override
	public int getAmbientSoundInterval() {
		return 400;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return MoonVillageSounds.FOLK_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return MoonVillageSounds.FOLK_DEATH;
	}

	@Override
	protected float getSoundVolume() {
		return 0.6f;
	}

	@Override
	public float getVoicePitch() {
		return (child() ? 1.45f : female() ? 1.15f : 0.92f) + (random.nextFloat() - 0.5f) * 0.1f;
	}

	// ------------------------------------------------------------------ saving

	@Override
	public void addAdditionalSaveData(CompoundTag t) {
		super.addAdditionalSaveData(t);
		t.putByte("Job", entityData.get(JOB));
		t.putByte("Look", entityData.get(LOOK));
		t.putInt("Slot", slot);
		t.putInt("Bed", bed);
		if (home != null) {
			t.put("Home", NbtUtils.writeBlockPos(home));
		}
		ListTag l = new ListTag();
		stock.forEach((id, s) -> {
			if (s.refillAt > level().getGameTime()) {
				CompoundTag c = new CompoundTag();
				c.putUUID("Id", id);
				c.putIntArray("Used", s.used);
				c.putLong("RefillAt", s.refillAt);
				l.add(c);
			}
		});
		t.put("Stock", l);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag t) {
		super.readAdditionalSaveData(t);
		entityData.set(JOB, t.getByte("Job"));
		entityData.set(LOOK, t.getByte("Look"));
		slot = t.contains("Slot") ? t.getInt("Slot") : -1;
		bed = t.contains("Bed") ? t.getInt("Bed") : -1;
		home = NbtUtils.readBlockPos(t, "Home").orElse(null);
		stock.clear();
		for (Tag x : t.getList("Stock", Tag.TAG_COMPOUND)) {
			CompoundTag c = (CompoundTag) x;
			stock.put(c.getUUID("Id"), new Stock(c.getIntArray("Used"), c.getLong("RefillAt")));
		}
	}
}
