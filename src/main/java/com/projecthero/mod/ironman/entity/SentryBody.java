package com.projecthero.mod.ironman.entity;

import java.util.List;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: standing suits "can be hit"): what a mob fights when it fights a standing suit. Mobs, bosses and most attacks only know
 * living things, and the suit isn't one; this stands exactly where the suit does, belongs to the suit's owner (so it is spared like a pet of
 * theirs) and hands every hit to {@link IronManSentryEntity#hurt}. Server only: never sent to a client, never saved, never in anybody's way.
 */
public final class SentryBody extends LivingEntity implements OwnableEntity {
	private IronManSentryEntity suit;

	public SentryBody(EntityType<? extends SentryBody> type, Level level) {
		super(type, level);
		noPhysics = true;
		blocksBuilding = false;
		setNoGravity(true);
		setSilent(true);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return LivingEntity.createLivingAttributes().add(Attributes.MAX_HEALTH, 100.0).add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
	}

	/** The suit it stands in for. */
	public IronManSentryEntity suit() {
		return suit;
	}

	static SentryBody of(IronManSentryEntity suit) {
		SentryBody b = new SentryBody(IronManEntityTypes.SENTRY_BODY, suit.level());
		b.suit = suit;
		b.follow();
		return b;
	}

	/** Where the suit is, as big as it is. */
	void follow() {
		if (getBbHeight() != suit.getBbHeight()) {
			refreshDimensions();
		}
		setPos(suit.position());
		setDeltaMovement(suit.getDeltaMovement());
		setYRot(suit.getYRot());
		yBodyRot = yHeadRot = suit.getYRot();
		setOnGround(suit.onGround());
	}

	@Override
	public void tick() {
		if (level().isClientSide()) {
			return;
		}
		if (suit == null || suit.isRemoved() || suit.body() != this) {
			discard();
			return;
		}
		tickCount++;
		xo = getX();
		yo = getY();
		zo = getZ();
		follow();
	}

	@Override
	public EntityDimensions getDefaultDimensions(Pose pose) {
		return suit == null ? super.getDefaultDimensions(pose) : suit.getDimensions(Pose.STANDING);
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		// what nobody did (a fire, a fall, a cactus) meets the suit itself
		return suit != null && !suit.isRemoved() && source.getEntity() != null && suit.hurt(source, amount);
	}

	@Override
	public void kill() {
		discard();
	}

	@Override
	public UUID getOwnerUUID() {
		return suit == null ? null : suit.ownerId();
	}

	@Override
	public boolean broadcastToPlayer(ServerPlayer player) {
		return false;
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	public boolean isPickable() {
		return false; // a blow or a shot meets the suit itself
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void doPush(Entity other) {
	}

	@Override
	public void knockback(double strength, double x, double z) {
	}

	@Override
	public void push(double x, double y, double z) {
	}

	@Override
	public boolean startRiding(Entity vehicle, boolean force) {
		return false;
	}

	@Override
	public boolean canBeAffected(MobEffectInstance effect) {
		return false;
	}

	@Override
	public boolean isAffectedByPotions() {
		return false;
	}

	@Override
	public boolean fireImmune() {
		return true;
	}

	@Override
	public boolean isIgnoringBlockTriggers() {
		return true;
	}

	@Override
	public boolean canChangeDimensions(Level from, Level to) {
		return false;
	}

	@Override
	protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
	}

	@Override
	public void travel(Vec3 input) {
	}

	@Override
	public Iterable<ItemStack> getArmorSlots() {
		return List.of();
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

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
	}
}
