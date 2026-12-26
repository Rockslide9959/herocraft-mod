package com.projecthero.mod.dampener;

import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * v0.18.11: the Power Dampener's insides: one fuel slot (redstone), the switch, its health and its owner. While it runs it tells
 * {@link DampenerFields} so every tick; everything else follows from that.
 */
public class DampenerBlockEntity extends BaseContainerBlockEntity {
	/** {@link #status} values. */
	public static final int OFF = 0, RUNNING = 1, NO_FUEL = 2;
	/** A blow lands at most this often: hammering the button isn't faster than a swing. */
	private static final int BLOW_GAP = 10;

	private NonNullList<ItemStack> items = NonNullList.withSize(1, ItemStack.EMPTY);
	private boolean on;
	private int fuel;
	private float health;
	private UUID owner;
	private long lastHit = -10000, lastBlow = -10000;

	/** Client only, for the renderer: the rings' eased speed and turn. */
	public float spin, spinO, speed;

	private final ContainerData data = new ContainerData() {
		@Override
		public int get(int i) {
			return switch (i) {
				case 0 -> status();
				case 1 -> Math.min(Short.MAX_VALUE, secondsLeft());
				case 2 -> Math.round(health * 10f);
				case 3 -> Math.round(maxHealth() * 10f);
				default -> radius() * 2;
			};
		}

		@Override
		public void set(int i, int v) {
		}

		@Override
		public int getCount() {
			return 5;
		}
	};

	public DampenerBlockEntity(BlockPos pos, BlockState state) {
		super(Dampeners.BLOCK_ENTITY, pos, state);
		health = maxHealth();
	}

	private boolean large() {
		return getBlockState().getBlock() instanceof DampenerBlock b && b.large;
	}

	public int radius() {
		return getBlockState().getBlock() instanceof DampenerBlock b ? b.radius() : 25;
	}

	public float maxHealth() {
		DampenerConfig.Machine m = DampenerConfig.machine();
		return large() ? m.largeHealth : m.smallHealth;
	}

	public float health() {
		return health;
	}

	public boolean whole() {
		return health >= maxHealth() - 0.01f;
	}

	public int status() {
		return !on ? OFF : fuel > 0 || fuelOf(items.get(0)) > 0 ? RUNNING : NO_FUEL;
	}

	/** Switched on with something to burn. */
	public boolean running() {
		return status() == RUNNING;
	}

	/** Dust and blocks of redstone, in dusts. */
	public static int fuelOf(ItemStack s) {
		return s.is(Items.REDSTONE) ? 1 : s.is(Items.REDSTONE_BLOCK) ? 9 : 0;
	}

	private int ticksPerDust() {
		DampenerConfig.Machine m = DampenerConfig.machine();
		return Math.max(1, large() ? m.largeSecondsPerDust : m.smallSecondsPerDust) * 20;
	}

	public int secondsLeft() {
		ItemStack s = items.get(0);
		return (int) Math.min(Integer.MAX_VALUE, (fuel + (long) fuelOf(s) * s.getCount() * ticksPerDust()) / 20);
	}

	public int signal() {
		return running() ? 1 + Math.min(14, items.get(0).getCount() * 14 / 64) : 0;
	}

	void owner(UUID id) {
		owner = id;
		setChanged();
	}

	/** Whoever placed it, and anybody in creative or with operator rights. */
	public boolean isOwner(Player p) {
		return owner == null || owner.equals(p.getUUID()) || p.isCreative() || p.hasPermissions(2);
	}

	/** The switch. Anyone who gets to it can flip it. */
	public void flip(boolean to) {
		if (on == to) {
			return;
		}
		on = to;
		setChanged();
		if (level != null && !level.isClientSide) {
			if (!to) {
				DampenerFields.gone(level, worldPosition);
			}
			level.playSound(null, worldPosition, to ? SoundEvents.BEACON_ACTIVATE : SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1f, large() ? 0.6f : 0.9f);
			serverTick(level, worldPosition, getBlockState(), this);
		}
	}

	public boolean isOn() {
		return on;
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, DampenerBlockEntity be) {
		boolean runs = false;
		if (be.on) {
			if (be.fuel <= 0) {
				int dusts = fuelOf(be.items.get(0));
				if (dusts > 0) {
					be.fuel = dusts * be.ticksPerDust();
					be.items.get(0).shrink(1);
					be.setChanged();
				}
			}
			if (be.fuel > 0) {
				be.fuel--;
				runs = true;
				DampenerFields.beat((ServerLevel) level, pos, be.radius());
				if (be.fuel % 200 == 0) {
					be.setChanged();
				}
			} else {
				DampenerFields.gone(level, pos);
			}
		}
		if (runs != state.getValue(DampenerBlock.LIT)) {
			level.setBlock(pos, state.setValue(DampenerBlock.LIT, runs), Block.UPDATE_ALL);
			if (!runs && be.on) {
				level.playSound(null, pos, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1f, 0.7f); // ran dry
			}
		}
		long now = level.getGameTime();
		if (be.health < be.maxHealth() && now - be.lastHit > 200 && now % (Math.max(1, DampenerConfig.machine().secondsPerMend) * 20L) == 0) {
			be.health = Math.min(be.maxHealth(), be.health + 1f);
			be.setChanged();
			be.cracks();
		}
	}

	public static void clientTick(Level level, BlockPos pos, BlockState state, DampenerBlockEntity be) {
		boolean lit = state.getValue(DampenerBlock.LIT);
		be.speed += ((lit ? 1f : 0f) - be.speed) * (lit ? 0.05f : 0.03f);
		be.spinO = be.spin;
		be.spin += be.speed * 6f;
		ClientFields.beat(level, pos, lit ? be.radius() : 0);
	}

	// ---------------------------------------------------------------- its health

	static int crackId(BlockPos pos) {
		return 0x50440000 ^ pos.hashCode();
	}

	private void cracks() {
		float hurt = 1f - health / maxHealth();
		level.destroyBlockProgress(crackId(worldPosition), worldPosition, hurt <= 0.02f ? -1 : Math.min(9, (int) (hurt * 10f)));
	}

	/** One swing at it: the attacker's weapon damage, powers off or on alike. */
	void blow(ServerPlayer p) {
		long now = level.getGameTime();
		if (now - lastBlow < BLOW_GAP && now >= lastBlow) {
			return;
		}
		lastBlow = now;
		// a power doesn't count here: only what the hand holds
		double base = 1.0;
		for (var e : p.getMainHandItem().getOrDefault(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS,
				net.minecraft.world.item.component.ItemAttributeModifiers.EMPTY).modifiers()) {
			if (e.attribute().is(Attributes.ATTACK_DAMAGE) && e.modifier().operation() == net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE) {
				base += e.modifier().amount();
			}
		}
		hit((float) Math.min(15.0, Math.max(1.0, base)), p);
	}

	/** Takes {@code damage} off the machine; at nothing it falls apart. */
	public void hit(float damage, ServerPlayer by) {
		if (!(level instanceof ServerLevel sl) || damage <= 0f || isRemoved()) {
			return;
		}
		health -= damage;
		lastHit = sl.getGameTime();
		setChanged();
		double x = worldPosition.getX() + 0.5, y = worldPosition.getY() + 0.6, z = worldPosition.getZ() + 0.5;
		if (health <= 0f) {
			sl.sendParticles(ParticleTypes.EXPLOSION, x, y, z, 1, 0, 0, 0, 0);
			sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y, z, 40, 0.4, 0.5, 0.4, 0.25);
			sl.sendParticles(ParticleTypes.LARGE_SMOKE, x, y, z, 14, 0.3, 0.3, 0.3, 0.02);
			sl.playSound(null, worldPosition, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 0.7f, 1.4f);
			sl.playSound(null, worldPosition, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1f, 0.5f);
			sl.destroyBlock(worldPosition, false, by);
			Dampeners.scrap(sl, worldPosition, large());
			return;
		}
		sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y, z, 8, 0.4, 0.4, 0.4, 0.15);
		sl.playSound(null, worldPosition, SoundEvents.NETHERITE_BLOCK_HIT, SoundSource.BLOCKS, 1f, 0.8f + 0.4f * health / maxHealth());
		cracks();
		if (by != null) {
			by.displayClientMessage(Component.translatable("projecthero.dampener.hit", Math.round(health), Math.round(maxHealth())), true);
		}
	}

	// ---------------------------------------------------------------- container

	@Override
	public int getContainerSize() {
		return 1;
	}

	@Override
	protected NonNullList<ItemStack> getItems() {
		return items;
	}

	@Override
	protected void setItems(NonNullList<ItemStack> items) {
		this.items = items;
	}

	@Override
	public boolean canPlaceItem(int slot, ItemStack stack) {
		return fuelOf(stack) > 0;
	}

	@Override
	protected Component getDefaultName() {
		return getBlockState().getBlock().getName();
	}

	@Override
	protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
		return new DampenerMenu(id, inventory, this, data);
	}

	// ---------------------------------------------------------------- save

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		items = NonNullList.withSize(1, ItemStack.EMPTY);
		ContainerHelper.loadAllItems(tag, items, registries);
		on = tag.getBoolean("On");
		fuel = tag.getInt("Fuel");
		health = tag.contains("Health") ? Math.min(tag.getFloat("Health"), maxHealth()) : maxHealth();
		owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		ContainerHelper.saveAllItems(tag, items, registries);
		tag.putBoolean("On", on);
		tag.putInt("Fuel", fuel);
		tag.putFloat("Health", health);
		if (owner != null) {
			tag.putUUID("Owner", owner);
		}
	}

	@Override
	public ClientboundBlockEntityDataPacket getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}
}
