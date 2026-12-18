package com.projecthero.mod.doctordoom.entity;

import java.util.UUID;

import com.projecthero.mod.doctordoom.DoomClockEvent;
import com.projecthero.mod.doctordoom.DoomCombat;
import com.projecthero.mod.doctordoom.DoomFx;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: a floating rift crystal you have to break:
 * <ul>
 *   <li>{@link #ANCHOR} -- a <b>Rift Anchor</b> holding the multiverse open; each one destroyed slows the Doomsday Clock;</li>
 *   <li>{@link #TETHER} -- phase 3's <b>rift tether</b> over Doom, feeding one of his variants; break it to weaken that variant;</li>
 *   <li>{@link #LOCK} -- the Latverian Embassy's <b>vault lock</b>; break it and the vault opens.</li>
 * </ul>
 * It never moves on its own (a tether follows Doom), never falls, takes no knockback and ignores Doom's own side's attacks.
 */
public class DoomCoreEntity extends Mob {
	/** v0.18.8: INCURSION (seal it to turn the clock back), AEGIS (God Emperor's Judgement: hide behind it). */
	public static final byte ANCHOR = 0, TETHER = 1, LOCK = 2, INCURSION = 3, AEGIS = 4;
	private static final String[] NAMES = { "anchor", "tether", "lock", "incursion", "aegis" };
	private static final EntityDataAccessor<Byte> KIND = SynchedEntityData.defineId(DoomCoreEntity.class, EntityDataSerializers.BYTE);

	private UUID eventId, doomId, linkId;
	private Vec3 offset = Vec3.ZERO;

	public DoomCoreEntity(EntityType<? extends DoomCoreEntity> type, Level level) {
		super(type, level);
		setNoGravity(true);
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 400.0).add(Attributes.KNOCKBACK_RESISTANCE, 1.0).add(Attributes.ARMOR, 4.0);
	}

	public static DoomCoreEntity spawn(ServerLevel level, byte kind, Vec3 at, double health, UUID eventId) {
		DoomCoreEntity c = DoomEntityTypes.CORE.create(level);
		c.entityData.set(KIND, kind);
		c.eventId = eventId;
		c.moveTo(at.x, at.y, at.z, 0f, 0f);
		c.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
		c.setHealth((float) health);
		c.setCustomName(Component.translatable("entity.projecthero.doom_core." + NAMES[Math.max(0, Math.min(NAMES.length - 1, kind))]));
		level.addFreshEntity(c);
		return c;
	}

	public byte kind() {
		return entityData.get(KIND);
	}

	public UUID eventId() {
		return eventId;
	}

	public UUID linkId() {
		return linkId;
	}

	/** A tether: rides along {@code offset} from Doom, feeding {@code variant}. */
	public void tether(DoctorDoomEntity doom, Entity variant, Vec3 offset) {
		this.doomId = doom.getUUID();
		this.linkId = variant.getUUID();
		this.offset = offset;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(KIND, ANCHOR);
	}

	@Override
	public void tick() {
		super.tick();
		setDeltaMovement(Vec3.ZERO);
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		if (kind() == TETHER) {
			Entity doom = doomId == null ? null : level.getEntity(doomId);
			Entity link = linkId == null ? null : level.getEntity(linkId);
			if (doom == null || !doom.isAlive() || link == null || !link.isAlive()) {
				discard();
				return;
			}
			Vec3 at = doom.position().add(offset);
			setPos(at.x, at.y, at.z);
			if (tickCount % 3 == 0) {
				// the tether itself: a purple line to its variant
				DoomFx.line(level, DoomFx.RIFT, position().add(0, 0.7, 0), link.position().add(0, link.getBbHeight() * 0.6, 0), 0.9);
			}
		} else if (tickCount % 10 == 0) {
			DoomFx.forced(level, kind() == LOCK || kind() == AEGIS ? DoomFx.GOLD : DoomFx.RIFT, getX(), getY() + 0.7, getZ(), 4, 0.5, 0.5, 0.5, 0.02);
		}
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (DoomCombat.isDoomSide(source.getEntity()) || source.is(net.minecraft.tags.DamageTypeTags.IS_FALL)
				|| source.is(net.minecraft.tags.DamageTypeTags.IS_DROWNING)) {
			return false;
		}
		boolean hit = super.hurt(source, amount);
		if (hit && level() instanceof ServerLevel level) {
			DoomFx.forced(level, ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 0.7, getZ(), 6, 0.4, 0.4, 0.4, 0.2);
			if (source.getEntity() instanceof ServerPlayer p) {
				p.displayClientMessage(Component.translatable("message.projecthero.doom.core_hp", getCustomName(),
						(int) Math.ceil(getHealth()), (int) getMaxHealth()).withStyle(ChatFormatting.LIGHT_PURPLE), true);
			}
		}
		return hit;
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		DoomFx.forced(level, DoomFx.RIFT_BIG, getX(), getY() + 0.7, getZ(), 40, 0.8, 0.8, 0.8, 0.1);
		DoomFx.forced(level, ParticleTypes.EXPLOSION, getX(), getY() + 0.7, getZ(), 2, 0.3, 0.3, 0.3, 0.0);
		DoomFx.sound(level, position(), SoundEvents.GLASS_BREAK, 2.0f, 0.5f);
		DoomFx.sound(level, position(), SoundEvents.BEACON_DEACTIVATE, 2.0f, 0.7f);
		if (kind() == TETHER) {
			if (doomId != null && level.getEntity(doomId) instanceof DoctorDoomEntity d) {
				d.onTetherBroken(level, this);
			}
		} else if (kind() == AEGIS) {
			// a shard broken by a player: one less place to hide from Judgement
		} else {
			DoomClockEvent e = DoomClockEvent.find(level.getServer(), eventId);
			if (e != null) {
				e.onCoreDestroyed(level, this);
			}
		}
		discard();
	}

	@Override
	protected void dropAllDeathLoot(ServerLevel level, DamageSource source) {
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void doPush(Entity entity) {
	}

	@Override
	public boolean removeWhenFarAway(double d) {
		return false;
	}

	@Override
	public void checkDespawn() {
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putByte("Kind", kind());
		if (eventId != null) {
			tag.putUUID("Event", eventId);
		}
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		entityData.set(KIND, tag.getByte("Kind"));
		eventId = tag.hasUUID("Event") ? tag.getUUID("Event") : null;
		if (kind() == TETHER || kind() == AEGIS) {
			discard(); // tethers and Aegis shards belong to a live fight; a reload ends them
		}
	}
}
