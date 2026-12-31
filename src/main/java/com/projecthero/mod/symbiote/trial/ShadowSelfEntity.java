package com.projecthero.mod.symbiote.trial;

import java.util.Collections;
import java.util.Optional;
import java.util.UUID;

import com.projecthero.mod.symbiote.SymbioteSounds;

import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: the dark copy of the player in the second part of the mind trial. It walks at them, draws back an arm for a moment (step away),
 * swipes; or crouches and leaps, and lies open for a while when it misses. Every blow of theirs counts for one, whatever they hold, so
 * everyone fights it with the same strength. {@link SymbioteTrial} decides when it is beaten.
 */
public class ShadowSelfEntity extends LivingEntity {
	/** What it is doing; the client draws the pose from it and from how long it lasts. */
	public static final int WALK = 0, DRAW = 1, SWIPE = 2, CROUCH = 3, LEAP = 4, OPEN = 5, SINK = 6, RISE = 7, GONE = 8;
	public static final int DRAW_TICKS = 15, SWIPE_TICKS = 9, CROUCH_TICKS = 17, LEAP_TICKS = 11, OPEN_TICKS = 34, SINK_TICKS = 14, RISE_TICKS = 16;
	private static final double REACH = 2.6, WALK_SPEED = 0.135;
	/** The shortest time between two of the player's blows that count. */
	private static final int HIT_GAP = 7;
	/** After this many blows in a row it melts away and rises somewhere else. */
	private static final int MELT_AFTER = 4;

	private static final EntityDataAccessor<Optional<UUID>> OWNER = SynchedEntityData.defineId(ShadowSelfEntity.class,
			EntityDataSerializers.OPTIONAL_UUID);
	private static final EntityDataAccessor<Integer> DOING = SynchedEntityData.defineId(ShadowSelfEntity.class, EntityDataSerializers.INT);

	private int since;
	private int hits, row, lastHit = -100, untilLeap = 60;
	private Vec3 leap = Vec3.ZERO;
	private boolean landed;
	/** Client: ticks since {@link #DOING} changed. */
	public int clientSince;

	public ShadowSelfEntity(EntityType<? extends LivingEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return LivingEntity.createLivingAttributes().add(Attributes.MAX_HEALTH, 100.0).add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(OWNER, Optional.empty());
		builder.define(DOING, RISE);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (DOING.equals(key)) {
			clientSince = 0;
		}
	}

	public void setOwner(UUID owner) {
		this.entityData.set(OWNER, Optional.of(owner));
	}

	public Optional<UUID> ownerId() {
		return this.entityData.get(OWNER);
	}

	public int doing() {
		return this.entityData.get(DOING);
	}

	private void begin(int what) {
		this.entityData.set(DOING, what);
		since = 0;
	}

	/** Blows it has taken. */
	public int hits() {
		return hits;
	}

	/** Beaten: it comes apart. */
	void fallApart() {
		begin(GONE);
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			clientSince++;
		} else if (tickCount % 5 == 0 && !SymbioteTrial.live(ownerId().orElse(null), getUUID())) {
			discard();
		}
	}

	/** One tick of the fight, from {@link SymbioteTrial}. {@code middle}: the floor's middle. */
	void fight(ServerPlayer p, Vec3 middle, double radius) {
		since++;
		Vec3 to = p.position().subtract(position());
		double gap = Math.hypot(to.x, to.z);
		Vec3 dir = gap < 1.0e-3 ? Vec3.ZERO : new Vec3(to.x / gap, 0, to.z / gap);
		int doing = doing();
		if (doing != LEAP && doing != GONE && gap > 0.2) {
			face((float) (Mth.atan2(dir.z, dir.x) * Mth.RAD_TO_DEG) - 90f, doing == OPEN || doing == SWIPE ? 2f : 16f);
		}
		Vec3 step = Vec3.ZERO;
		switch (doing) {
			case WALK -> {
				untilLeap--;
				if (gap < REACH - 0.5) {
					begin(DRAW);
					SymbioteSounds.organic((ServerLevel) level(), getX(), getY() + 1, getZ(), 0.7f, 1.3f);
				} else if (untilLeap <= 0 && gap > 3.5) {
					begin(CROUCH);
					SymbioteSounds.organic((ServerLevel) level(), getX(), getY() + 1, getZ(), 0.9f, 0.6f);
				} else {
					step = dir.scale(WALK_SPEED);
				}
			}
			case DRAW -> {
				step = gap > 1.6 ? dir.scale(WALK_SPEED * 0.45) : Vec3.ZERO;
				if (since >= DRAW_TICKS) {
					begin(SWIPE);
					landed = false;
				}
			}
			case SWIPE -> {
				if (since <= 3) {
					step = dir.scale(0.16);
				}
				if (!landed && since >= 2 && since <= 5 && gap < REACH && Math.abs(to.y) < 2) {
					landed = true;
					SymbioteTrial.struck(p, this, SymbioteTrial.SWIPE_COST);
				}
				if (since >= SWIPE_TICKS) {
					begin(landed ? WALK : OPEN);
				}
			}
			case CROUCH -> {
				if (since >= CROUCH_TICKS) {
					leap = dir.scale(Math.min(gap + 1.5, 9) / LEAP_TICKS);
					landed = false;
					begin(LEAP);
				}
			}
			case LEAP -> {
				step = leap;
				if (!landed && gap < 1.5 && Math.abs(to.y) < 2) {
					landed = true;
					SymbioteTrial.struck(p, this, SymbioteTrial.LEAP_COST);
				}
				if (since >= LEAP_TICKS) {
					untilLeap = (hits * 2 >= SymbioteTrial.SHADOW_HITS ? 60 : 90) + random.nextInt(50);
					begin(landed ? WALK : OPEN);
				}
			}
			case OPEN -> {
				if (since >= OPEN_TICKS) {
					begin(WALK);
				}
			}
			case SINK -> {
				if (since >= SINK_TICKS) {
					// up again behind the player, never outside the floor
					Vec3 back = p.position().subtract(Vec3.directionFromRotation(0, p.getYRot()).scale(5.5));
					Vec3 off = new Vec3(back.x - middle.x, 0, back.z - middle.z);
					double far = off.length();
					Vec3 at = middle.add(far > radius - 1.5 ? off.scale((radius - 1.5) / far) : off);
					teleportTo(at.x, middle.y, at.z);
					begin(RISE);
				}
			}
			case RISE -> {
				if (since >= RISE_TICKS) {
					untilLeap = Math.max(untilLeap, 25);
					begin(WALK);
				}
			}
			default -> {
			}
		}
		Vec3 next = position().add(step);
		if (Math.hypot(next.x - middle.x, next.z - middle.z) > radius) {
			step = Vec3.ZERO;
		}
		move(MoverType.SELF, new Vec3(step.x, 0, step.z));
	}

	private void face(float yaw, float most) {
		float y = Mth.approachDegrees(getYRot(), yaw, most);
		setYRot(y);
		yBodyRot = y;
		yHeadRot = y;
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (level().isClientSide() || !(source.getEntity() instanceof ServerPlayer p) || !p.getUUID().equals(ownerId().orElse(null))) {
			return false;
		}
		int doing = doing();
		if (tickCount - lastHit < HIT_GAP || doing == SINK || doing == RISE || doing == GONE) {
			return false;
		}
		lastHit = tickCount;
		hits += doing == OPEN ? 2 : 1; // missed, and wide open: that is the moment
		row++;
		Vec3 away = position().subtract(p.position()).multiply(1, 0, 1);
		if (away.lengthSqr() > 1.0e-4 && doing != LEAP) {
			move(MoverType.SELF, away.normalize().scale(0.35));
		}
		hurtTime = hurtDuration = 8;
		level().broadcastEntityEvent(this, (byte) 60);
		if (row >= MELT_AFTER) {
			row = 0;
			begin(SINK);
		} else if (doing == DRAW && since < DRAW_TICKS - 4) {
			begin(WALK); // a quick blow breaks its swing
		}
		SymbioteTrial.shadowHit(p, this);
		return true;
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == 60) {
			hurtTime = hurtDuration = 8;
		} else {
			super.handleEntityEvent(id);
		}
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void doPush(net.minecraft.world.entity.Entity entity) {
	}

	@Override
	public boolean isNoGravity() {
		return true;
	}

	@Override
	public boolean canBeSeenAsEnemy() {
		return false;
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	public Iterable<ItemStack> getArmorSlots() {
		return NonNullList.withSize(4, ItemStack.EMPTY);
	}

	@Override
	public Iterable<ItemStack> getHandSlots() {
		return Collections.emptyList();
	}

	@Override
	public ItemStack getItemBySlot(EquipmentSlot slot) {
		return ItemStack.EMPTY;
	}

	@Override
	public void setItemSlot(EquipmentSlot slot, ItemStack stack) {
	}

	@Override
	public HumanoidArm getMainArm() {
		return HumanoidArm.RIGHT;
	}
}
