package com.projecthero.mod.ironman.entity;

import java.util.List;
import java.util.UUID;

import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.nanite.EraFourUnit;
import com.projecthero.mod.ironman.suit.EraFour;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user): what lies where somebody died in a suit that can't stand by itself: the Mk III's or V's case, a nanotech suit's chest unit,
 * or odd pieces ({@code suit.SuitAfterDeath}). Not an item entity, so nothing collects it: no hopper, no magnet, no other player. It has no
 * lifetime, nothing hurts it and it stays where it was put. Its owner walks over it or right-clicks it.
 */
public class LeftSuitEntity extends Entity {
	private static final EntityDataAccessor<ItemStack> SHOWN = SynchedEntityData.defineId(LeftSuitEntity.class, EntityDataSerializers.ITEM_STACK);
	private UUID owner;
	private List<ItemStack> holds = List.of();

	public LeftSuitEntity(EntityType<? extends LeftSuitEntity> type, Level level) {
		super(type, level);
		setNoGravity(true);
	}

	/** Put {@code stacks} down for {@code owner}. False if the world wouldn't take it. */
	public static boolean leave(ServerLevel level, Vec3 at, float yaw, UUID owner, List<ItemStack> stacks) {
		if (stacks.isEmpty()) {
			return false;
		}
		LeftSuitEntity e = new LeftSuitEntity(IronManEntityTypes.LEFT_SUIT, level);
		e.moveTo(at.x, at.y, at.z, yaw, 0f);
		e.owner = owner;
		e.hold(stacks);
		return level.addFreshEntity(e);
	}

	private void hold(List<ItemStack> stacks) {
		holds = stacks.stream().map(ItemStack::copy).toList();
		ItemStack show = holds.isEmpty() ? ItemStack.EMPTY : holds.get(0);
		for (ItemStack s : holds) {
			if (s.getItem() instanceof IronManArmorItem a && a.getType() == net.minecraft.world.item.ArmorItem.Type.CHESTPLATE) {
				show = s;
			}
		}
		entityData.set(SHOWN, show.copy());
	}

	public ItemStack shown() {
		return entityData.get(SHOWN);
	}

	public List<ItemStack> holds() {
		return holds;
	}

	public UUID ownerId() {
		return owner;
	}

	/** The owner takes it: a nanotech suit goes back on their chest as its unit, the rest into the inventory. False if there is no room. */
	public boolean take(ServerPlayer p) {
		if (isRemoved() || holds.isEmpty() || !p.isAlive() || p.isSpectator() || owner != null && !owner.equals(p.getUUID())) {
			return false;
		}
		boolean unit = holds.size() == 4 && holds.get(0).getItem() instanceof IronManArmorItem a && EraFour.nano(a.suitId()) && EraFourUnit.takeIn(p, holds);
		if (!unit) {
			long free = p.getInventory().items.stream().filter(ItemStack::isEmpty).count();
			if (free < holds.size()) {
				if (p.tickCount % 40 == 0) {
					p.displayClientMessage(Component.translatable("message.projecthero.ironman.death.no_room", holds.size()).withStyle(ChatFormatting.GOLD), true);
				}
				return false;
			}
			holds.forEach(s -> p.getInventory().add(s.copy()));
		}
		holds = List.of();
		p.containerMenu.broadcastChanges();
		level().playSound(null, getX(), getY(), getZ(), SoundEvents.ITEM_PICKUP, net.minecraft.sounds.SoundSource.PLAYERS, 0.6f, 0.8f);
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.death." + (unit ? "unit_taken" : "taken")).withStyle(ChatFormatting.AQUA), true);
		discard();
		return true;
	}

	@Override
	public void playerTouch(Player player) {
		if (player instanceof ServerPlayer p) {
			take(p);
		}
	}

	@Override
	public InteractionResult interact(Player player, InteractionHand hand) {
		if (player instanceof ServerPlayer p && !take(p) && owner != null && !owner.equals(p.getUUID())) {
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.standing_suit.not_yours").withStyle(ChatFormatting.GOLD), true);
		}
		return InteractionResult.sidedSuccess(level().isClientSide());
	}

	@Override
	public void tick() {
		// it lies there: no gravity, no pushing, no lifetime
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		return false;
	}

	@Override
	public boolean isPickable() {
		return !isRemoved();
	}

	@Override
	public PushReaction getPistonPushReaction() {
		return PushReaction.IGNORE;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(SHOWN, ItemStack.EMPTY);
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
		owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
		hold(tag.getList("Holds", Tag.TAG_COMPOUND).stream().map(t -> ItemStack.parseOptional(registryAccess(), (CompoundTag) t)).filter(s -> !s.isEmpty()).toList());
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
		if (owner != null) {
			tag.putUUID("Owner", owner);
		}
		ListTag all = new ListTag();
		holds.forEach(s -> all.add(s.save(registryAccess())));
		tag.put("Holds", all);
	}
}
