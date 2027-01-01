package com.projecthero.mod.ironman.crate;

import java.util.UUID;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.IronManSuitUpSounds;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.entity.IronManEntityTypes;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.item.SuitCrateItem;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuitUpManager;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.minecraft.ChatFormatting;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user: "change the eject ability for the suit, make it so that when the player ejects they shoot out the suit but
 * the suit doesn't become a crate immediately, the suit stays standing as the suit model, when the player right clicks they
 * manually open up each piece in the back and then step inside, the entire process should take 10 seconds, while the suit is
 * standing in this unpowered "sentry mode" the player can right click the armour with iron in order to repair it"): the
 * Mk I / Mk II (v0.17.7 round 3: + the Mk IV, its glass dome swung open while it stands) left STANDING after its Shift+C emergency eject ({@code EraOneEject#STANDING_EJECT}).
 *
 * <p>It holds the four real armour stacks (stamped with the suit's integrity and energy; synced for the renderer, saved with
 * the entity, so it survives relogs and restarts). They leave it in exactly these ways:
 * <ul>
 *   <li><b>Right-click, empty hand (owner)</b>: the {@link #ENTRY_TICKS} (10 s) entry -- the owner is held behind the suit and
 *       opens each back panel by hand (helmet, chest, legs, boots; {@link #OPEN_EACH_TICKS} apiece, latch clicks and iron
 *       clanks), steps in ({@link #STEP_START}..{@link #STEP_END}), the panels shut boots first, and the suit is worn again with
 *       the stand's integrity and energy. Sneaking during the entry (dismounting) cancels it; the panels swing shut.</li>
 *   <li>v0.17.7 (user: "you can shift+right click the mark 1 and 2 in sentry mode to turn them into the suit crates, i dont want
 *       that"): <b>sneak + right-click</b> no longer packs it into a Suit Crate -- it only shows the suit's state (every standing
 *       suit: the Mk I, Mk II and Mk IV).</li>
 *   <li>{@code /kill}, falling out of the world: dropped as a Suit Crate item -- the suit is never lost.</li>
 * </ul>
 * <b>Right-click with iron</b> (owner or a squadmate): an iron ingot = +{@link #INGOT_REPAIR} integrity, an iron block =
 * +{@link #BLOCK_REPAIR}, capped at the suit's max (one item used per click; refused at full). Sparks, an anvil ring and the
 * new integrity on the action bar; the renderer shows a small integrity readout above it to anyone close.
 * It is unpowered: lights off, no moves, and hits do nothing to it.
 */
public class StandingSuitEntity extends Entity {
	/** v0.17.7 (user): the whole entry takes 10 s. */
	public static final int ENTRY_TICKS = 200;
	/** Each back panel is opened by hand in turn (helmet, chest, legs, boots), this long apiece; it swings over the first part. */
	public static final int OPEN_EACH_TICKS = 30;
	public static final int OPEN_SWING_TICKS = 18;
	/** All four open by here; then the wearer steps forward into the open back... */
	public static final int STEP_START = 4 * OPEN_EACH_TICKS;
	public static final int STEP_END = STEP_START + 40;
	/** ...and the panels shut one by one, boots first. */
	public static final int CLOSE_EACH_TICKS = (ENTRY_TICKS - STEP_END) / 4;
	/** Where the wearer stands while opening it: this far behind the suit. */
	public static final double STEP_BEHIND = 1.0;
	/** Repairs: an iron ingot / an iron block. v0.17.7 (user, one armour system): 100 / 900 (was 150 / 1350; 400 / 3600 in 0.17.7 testing). */
	public static final float INGOT_REPAIR = 100f;
	public static final float BLOCK_REPAIR = 9 * INGOT_REPAIR;
	/** Right-click reach. */
	public static final double REACH = 5.0;
	/** Panel heights on the stand (helmet, chest, legs, boots) for the sparks / sounds. */
	private static final double[] PIECE_Y = { 1.7, 1.25, 0.75, 0.25 };
	private static final EquipmentSlot[] EQUIP = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };

	@SuppressWarnings("unchecked")
	private static final EntityDataAccessor<ItemStack>[] SLOTS = new EntityDataAccessor[] {
			SynchedEntityData.defineId(StandingSuitEntity.class, EntityDataSerializers.ITEM_STACK),
			SynchedEntityData.defineId(StandingSuitEntity.class, EntityDataSerializers.ITEM_STACK),
			SynchedEntityData.defineId(StandingSuitEntity.class, EntityDataSerializers.ITEM_STACK),
			SynchedEntityData.defineId(StandingSuitEntity.class, EntityDataSerializers.ITEM_STACK) };
	/** The entry's tick (-1 = nobody is getting in) and who (entity id). */
	private static final EntityDataAccessor<Integer> ENTRY = SynchedEntityData.defineId(StandingSuitEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> ENTERER = SynchedEntityData.defineId(StandingSuitEntity.class, EntityDataSerializers.INT);
	/** A cancelled entry's panels swinging shut again: ticks left (client draws it). */
	private static final EntityDataAccessor<Integer> SHUTTING = SynchedEntityData.defineId(StandingSuitEntity.class, EntityDataSerializers.INT);
	/**
	 * v0.17.7 (user: the wearer showed WITHOUT armour for a frame or two after the climb in): ticks since the suit was handed to
	 * the wearer, -1 before. The stand is not removed the moment the armour goes on: it stays (unusable, never saved) for
	 * {@link #HANDOVER_TICKS}, so its removal always reaches the client AFTER the equipped armour, and the client draws it until the
	 * wearer's own armour is there ({@code StandingSuitRenderer}) -- the suit never vanishes for a frame.
	 */
	private static final EntityDataAccessor<Integer> HANDOVER = SynchedEntityData.defineId(StandingSuitEntity.class, EntityDataSerializers.INT);
	/** The handed-over stand lingers this long (server ticks) before it is removed. */
	public static final int HANDOVER_TICKS = 5;
	/** v0.17.7 (user): where the Mk IV's dome lies when the stand has to lay it again (no fallen one): this far in front. */
	public static final double DOME_REST_AHEAD = 0.9;

	private UUID owner;
	/** v0.17.7 (user): the Mk IV's glass dome lying in front of it ({@link GlassDomeEntity}) and where it lies (local, saved). */
	private UUID dome;
	private double domeAhead = DOME_REST_AHEAD, domeSide, domeUp;
	private int airborne;
	/** The stacks have left (worn / packed / dropped): never drop them again. */
	private boolean emptied;

	public StandingSuitEntity(EntityType<? extends StandingSuitEntity> type, Level level) {
		super(type, level);
	}

	/** Stand the ejected suit at {@code at}, facing {@code yaw}, for {@code owner}. */
	public static StandingSuitEntity spawn(ServerLevel level, Vec3 at, float yaw, UUID owner, NonNullList<ItemStack> slots) {
		StandingSuitEntity e = new StandingSuitEntity(IronManEntityTypes.STANDING_SUIT, level);
		e.moveTo(at.x, at.y, at.z, yaw, 0f);
		e.setYHeadRot(yaw);
		e.owner = owner;
		for (int i = 0; i < 4; i++) {
			e.entityData.set(SLOTS[i], i < slots.size() ? slots.get(i).copy() : ItemStack.EMPTY);
		}
		level.addFreshEntity(e);
		return e;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		for (EntityDataAccessor<ItemStack> s : SLOTS) {
			builder.define(s, ItemStack.EMPTY);
		}
		builder.define(ENTRY, -1);
		builder.define(ENTERER, -1);
		builder.define(SHUTTING, 0);
		builder.define(HANDOVER, -1);
	}

	// ------------------------------------------------------------------ data

	public ItemStack stack(int i) {
		return entityData.get(SLOTS[i]);
	}

	public NonNullList<ItemStack> stacks() {
		NonNullList<ItemStack> out = NonNullList.withSize(4, ItemStack.EMPTY);
		for (int i = 0; i < 4; i++) {
			out.set(i, stack(i).copy());
		}
		return out;
	}

	public UUID ownerId() {
		return owner;
	}

	/** v0.18.11 Extremis: whole, {@code p}'s, and nobody getting into it? */
	public boolean free(ServerPlayer p) {
		if (!isAlive() || emptied || !p.getUUID().equals(owner) || entering() || handedOver()) {
			return false;
		}
		for (int i = 0; i < 4; i++) {
			if (!(stack(i).getItem() instanceof IronManArmorItem)) {
				return false;
			}
		}
		return true;
	}

	/** v0.18.11 Extremis: called away: its four pieces, and the stand is gone. */
	public java.util.List<ItemStack> takeAll() {
		java.util.List<ItemStack> out = java.util.List.copyOf(stacks());
		emptied = true;
		for (EntityDataAccessor<ItemStack> s : SLOTS) {
			entityData.set(s, ItemStack.EMPTY);
		}
		discard();
		return out;
	}

	/** v0.18.11: where it is, for calling it from land that isn't loaded. */
	private void note(ServerLevel sl) {
		String id = suitId();
		if (!emptied && owner != null && id != null) {
			com.projecthero.mod.ironman.extremis.SuitSpots.get(sl.getServer()).put(new com.projecthero.mod.ironman.extremis.SuitSpots.Spot(getUUID(), owner, id,
					net.minecraft.core.GlobalPos.of(sl.dimension(), blockPosition()), com.projecthero.mod.ironman.suit.SuitStatus.share(energy(), IronManEnergy.capacity(id)),
					com.projecthero.mod.ironman.suit.SuitStatus.share(integrity(), maxIntegrity()), false, java.util.Optional.empty()));
		}
	}

	public String suitId() {
		for (int i = 0; i < 4; i++) {
			if (stack(i).getItem() instanceof IronManArmorItem a) {
				return a.suitId();
			}
		}
		return null;
	}

	/** The piece the integrity / energy is read from: the chestplate, else any piece. */
	private ItemStack reference() {
		if (stack(1).getItem() instanceof IronManArmorItem) {
			return stack(1);
		}
		for (int i = 0; i < 4; i++) {
			if (stack(i).getItem() instanceof IronManArmorItem) {
				return stack(i);
			}
		}
		return ItemStack.EMPTY;
	}

	public float integrity() {
		String id = suitId();
		return id == null ? 0f : IronManEnergy.stackIntegrity(reference(), id);
	}

	public float maxIntegrity() {
		String id = suitId();
		return id == null ? 1f : IronManEnergy.maxIntegrity(id);
	}

	public float energy() {
		String id = suitId();
		return id == null ? 0f : IronManEnergy.stackEnergy(reference(), id);
	}

	/** Re-stamp every piece with {@code integrity} (each keeps its own energy). */
	public void setIntegrity(float integrity) {
		for (int i = 0; i < 4; i++) {
			ItemStack s = stack(i).copy();
			if (s.getItem() instanceof IronManArmorItem a) {
				IronManEnergy.stampStack(s, IronManEnergy.stackEnergy(s, a.suitId()), integrity);
				entityData.set(SLOTS[i], s);
			}
		}
	}

	/**
	 * v0.17.7 (user: "make the bowl on the head fall off the player forwards"): does this standing suit own a glass dome (a Mk IV
	 * with its helmet)? Its dome is never drawn on the helmet while it stands: it lies on the ground in front of it
	 * ({@link GlassDomeEntity}) until the climb in puts it back on the wearer's head.
	 */
	public boolean hasDome() {
		return com.projecthero.mod.ironman.ability.era1.EraOneEject.domed(suitId()) && stack(0).getItem() instanceof IronManArmorItem;
	}

	/** The dome lying in front of it, or null (none yet / not loaded). Server. */
	public GlassDomeEntity domeEntity() {
		if (dome == null || !(level() instanceof ServerLevel sl)) {
			return null;
		}
		return sl.getEntity(dome) instanceof GlassDomeEntity d && d.isAlive() ? d : null;
	}

	/** The eject: adopt the dome that just fell off {@code p}'s head (or lay one in front if it never fell). */
	public void adoptFallenDome(ServerPlayer p) {
		if (!hasDome() || !(level() instanceof ServerLevel sl)) {
			return;
		}
		GlassDomeEntity best = null;
		for (GlassDomeEntity d : sl.getEntitiesOfClass(GlassDomeEntity.class, getBoundingBox().inflate(6))) {
			if (d.isAlive() && d.falling() && p.getUUID().equals(d.ownerId()) && d.standId() == null) {
				best = d;
			}
		}
		if (best != null) {
			best.linkTo(this);
			dome = best.getUUID();
		} else {
			ensureDome(sl);
		}
	}

	/** A Mk IV standing without its dome entity (after a reload, or an eject that skipped the dome move): lay it where it lay. */
	private void ensureDome(ServerLevel sl) {
		if (!hasDome() || handedOver() || domeEntity() != null) {
			return;
		}
		GlassDomeEntity d = GlassDomeEntity.lying(sl, domeCentre(), getYRot(), stack(0), this);
		dome = d.getUUID();
	}

	/** Where the dome lies (its centre), from the remembered local offset. */
	private Vec3 domeCentre() {
		Vec3 fwd = forward();
		Vec3 side = new Vec3(-fwd.z, 0, fwd.x);
		return position().add(fwd.scale(domeAhead)).add(side.scale(domeSide)).add(0, domeUp + GlassDomeEntity.HALF, 0);
	}

	/** Remember where the (landed) dome lies, relative to the suit, for laying it again after a reload. */
	private void trackDome(GlassDomeEntity d) {
		if (!d.landed()) {
			return;
		}
		Vec3 rel = d.position().subtract(position());
		Vec3 fwd = forward();
		domeAhead = rel.x * fwd.x + rel.z * fwd.z;
		domeSide = rel.x * -fwd.z + rel.z * fwd.x;
		domeUp = rel.y;
	}

	/** The suit has been handed to the wearer (the climb in is done) and this stand is about to go. */
	public boolean handedOver() {
		return entityData.get(HANDOVER) >= 0;
	}

	/** The entry's tick, -1 when nobody is getting in. */
	public int entryTick() {
		return entityData.get(ENTRY);
	}

	public boolean entering() {
		return entryTick() >= 0;
	}

	public int entererId() {
		return entityData.get(ENTERER);
	}

	/**
	 * How far the back panel of piece {@code slot} (0 helmet .. 3 boots) is open, 0..1, at entry tick {@code t}: each opens by hand
	 * in turn, all stay open while the wearer steps in, then they shut boots first.
	 */
	public static float openAt(int slot, float t) {
		if (t < 0f) {
			return 0f;
		}
		float open = smooth((t - slot * OPEN_EACH_TICKS) / OPEN_SWING_TICKS);
		float closeAt = STEP_END + (3 - slot) * CLOSE_EACH_TICKS;
		float shut = smooth((t - closeAt) / CLOSE_EACH_TICKS);
		return open * (1f - shut);
	}

	/** v0.18.11: its wearer has just been thrown out of the back: the panels are flung open, and shut again one by one behind them, the boots last. */
	public static final int EJECT_TICKS = 34;

	public void burstOpen() {
		entityData.set(SHUTTING, -EJECT_TICKS);
	}

	/** How far open the panel of piece {@code slot} is, {@code t} ticks after the eject. */
	public static float ejectOpen(int slot, float t) {
		return smooth(t / 2.5f) * (1f - smooth((t - 8f - slot * 4f) / 12f));
	}

	/** Client: the panel's open fraction now (an entry, an eject, or a cancelled entry shutting). */
	public float openFraction(int slot, float partialTick) {
		int t = entryTick();
		if (t >= 0) {
			return openAt(slot, t + partialTick);
		}
		int shutting = entityData.get(SHUTTING);
		if (shutting < 0) {
			return ejectOpen(slot, EJECT_TICKS + shutting + partialTick);
		}
		return shutting > 0 ? Math.max(0f, (shutting - partialTick) / 10f) : 0f;
	}

	/** How far behind the suit (blocks) the wearer stands at entry tick {@code t}: behind it, then stepping in. */
	public static double riderBack(float t) {
		return STEP_BEHIND * (1.0 - smooth((t - STEP_START) / (float) (STEP_END - STEP_START)));
	}

	private static float smooth(float x) {
		x = Mth.clamp(x, 0f, 1f);
		return x * x * (3f - 2f * x);
	}

	private Vec3 forward() {
		return Vec3.directionFromRotation(0f, getYRot());
	}

	// ------------------------------------------------------------------ use

	@Override
	public InteractionResult interact(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND) {
			return InteractionResult.PASS;
		}
		if (level().isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (player instanceof ServerPlayer sp) {
			use(sp, sp.getMainHandItem(), sp.isSecondaryUseActive());
		}
		return InteractionResult.CONSUME;
	}

	/** Every right-click (public for the gametests): iron repairs, an empty hand climbs in, sneaking only shows its state. */
	public boolean use(ServerPlayer p, ItemStack held, boolean sneak) {
		if (!isAlive() || emptied || p.distanceTo(this) > REACH) {
			return false;
		}
		if (held.is(Items.IRON_INGOT) || held.is(Items.IRON_BLOCK)) {
			return repair(p, held);
		}
		if (!isOwner(p)) {
			boolean mate = p.getServer() != null && com.projecthero.mod.squad.SquadManager.get(p.getServer()).sameSquad(owner, p.getUUID());
			tell(p, "message.projecthero.ironman.standing_suit." + (mate ? "mate" : "not_yours"), ChatFormatting.GOLD); // v0.18.12
			return false;
		}
		if (held.isEmpty() && !sneak) { // v0.17.7 (user): sneak + right-click packs nothing any more (sneaking would cancel the climb anyway)
			return beginEntry(p);
		}
		info(p);
		return false;
	}

	public boolean isOwner(Player p) {
		return owner == null || owner.equals(p.getUUID());
	}

	/** Owner or a squadmate (of an online owner) may repair it. */
	private boolean mayRepair(ServerPlayer p) {
		if (isOwner(p)) {
			return true;
		}
		ServerPlayer o = p.server.getPlayerList().getPlayer(owner);
		return o != null && com.projecthero.mod.squad.Squads.areAllies(o, p);
	}

	/** Iron onto the standing suit: +{@link #INGOT_REPAIR} per ingot, +{@link #BLOCK_REPAIR} per block, capped; one item a click. */
	public boolean repair(ServerPlayer p, ItemStack iron) {
		String id = suitId();
		if (id == null || com.projecthero.mod.ironman.HulkbusterHealth.refusesRepairs(p)) {
			return false;
		}
		if (!mayRepair(p)) {
			tell(p, "message.projecthero.ironman.standing_suit.not_yours", ChatFormatting.GOLD);
			return false;
		}
		if (entering()) {
			tell(p, "message.projecthero.ironman.standing_suit.busy", ChatFormatting.GOLD);
			return false;
		}
		float max = maxIntegrity();
		float cur = integrity();
		if (cur >= max - 0.01f) {
			tell(p, "message.projecthero.ironman.standing_suit.repair_full", ChatFormatting.GRAY);
			return false;
		}
		float next = Math.min(max, cur + (iron.is(Items.IRON_BLOCK) ? BLOCK_REPAIR : INGOT_REPAIR));
		setIntegrity(next);
		if (!p.getAbilities().instabuild) {
			iron.shrink(1);
		}
		ServerLevel sl = (ServerLevel) level();
		Vec3 c = position().add(0, 1.1, 0);
		sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 18, 0.3, 0.5, 0.3, 0.12);
		sl.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 10, 0.3, 0.5, 0.3, 0.2);
		sl.sendParticles(ParticleTypes.LAVA, c.x, c.y, c.z, 2, 0.2, 0.3, 0.2, 0.0);
		sl.playSound(null, c.x, c.y, c.z, SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.6f, 1.1f + random.nextFloat() * 0.2f);
		sl.playSound(null, c.x, c.y, c.z, SoundEvents.SMITHING_TABLE_USE, SoundSource.PLAYERS, 0.7f, 1.0f);
		p.swing(InteractionHand.MAIN_HAND, true);
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.standing_suit.repaired", Math.round(next), Math.round(max),
				Math.round(100f * next / Math.max(1f, max))).withStyle(ChatFormatting.AQUA), true);
		return true;
	}

	private void info(ServerPlayer p) {
		String id = suitId();
		IronManSuit suit = id == null ? null : IronManSuits.byId(id);
		if (suit == null) {
			return;
		}
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.standing_suit.info", Component.translatable(suit.nameKey()),
				Math.round(integrity()), Math.round(maxIntegrity())).withStyle(ChatFormatting.AQUA), true);
	}

	/** Right-click with an empty hand: start the 10 s climb in. */
	public boolean beginEntry(ServerPlayer p) {
		if (entering()) {
			tell(p, "message.projecthero.ironman.standing_suit.busy", ChatFormatting.GOLD);
			return false;
		}
		if (!TonyStark.hasPower(p)) {
			tell(p, "message.projecthero.ironman.armor_rejects", ChatFormatting.RED);
			return false;
		}
		if (IronManArmor.wearingAnyIronMan(p) || IronManSuitUpManager.inTransition(p)) {
			tell(p, "message.projecthero.gantry.already_suited", ChatFormatting.GOLD);
			return false;
		}
		if (integrity() <= 0f) { // v0.18.11: it would only throw them out again
			tell(p, "message.projecthero.ironman.broken.iron", ChatFormatting.RED);
			return false;
		}
		if (!p.startRiding(this, true)) {
			return false;
		}
		entityData.set(ENTERER, p.getId());
		entityData.set(ENTRY, 0);
		entityData.set(SHUTTING, 0);
		IronManSounds.playAt(level(), getX(), getY() + 1.0, getZ(), IronManSounds.SERVO, 0.4f, 0.5f);
		tell(p, "message.projecthero.ironman.standing_suit.entering", ChatFormatting.AQUA);
		return true;
	}

	/** Gametests: is this player the one climbing in? */
	public boolean enteredBy(Player p) {
		return entering() && entererId() == p.getId();
	}

	// ------------------------------------------------------------------ riding (the wearer held behind, then stepping in)

	@Override
	protected boolean canAddPassenger(Entity passenger) {
		return getPassengers().isEmpty() && passenger instanceof Player;
	}

	@Override
	protected void positionRider(Entity passenger, Entity.MoveFunction move) {
		int t = entryTick();
		double back = t < 0 ? STEP_BEHIND : riderBack(t);
		Vec3 fwd = forward();
		move.accept(passenger, getX() - fwd.x * back, getY(), getZ() - fwd.z * back);
		if (passenger instanceof LivingEntity le) {
			le.setYBodyRot(getYRot());
		}
	}

	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
		int t = entryTick();
		if (t >= ENTRY_TICKS) {
			return position();
		}
		Vec3 fwd = forward();
		return position().subtract(fwd.scale(STEP_BEHIND + 0.2));
	}

	// ------------------------------------------------------------------ tick

	@Override
	public void tick() {
		super.tick();
		if (com.projecthero.mod.omnitrix.alien.upgrade.UpgradeSuits.pilot(this) != null) {
			return; // v0.18.11: Ben 10's Upgrade is in it and carries it along
		}
		if (!onGround()) {
			setDeltaMovement(getDeltaMovement().add(0.0, -0.08, 0.0).multiply(0.9, 0.98, 0.9));
		} else {
			setDeltaMovement(Vec3.ZERO);
		}
		if (getDeltaMovement().lengthSqr() > 1.0E-6) {
			move(MoverType.SELF, getDeltaMovement());
		}
		if (!(level() instanceof ServerLevel sl)) {
			return;
		}
		if (tickCount % 20 == 1) {
			note(sl);
		}
		int handover = entityData.get(HANDOVER);
		if (handover >= 0) {
			// the suit is on the wearer: linger until that has surely reached every client, then go (see HANDOVER)
			if (handover + 1 >= HANDOVER_TICKS) {
				discard();
			} else {
				entityData.set(HANDOVER, handover + 1);
			}
			return;
		}
		if (hasDome()) {
			GlassDomeEntity d = domeEntity();
			if (d == null) {
				ensureDome(sl);
			} else {
				trackDome(d);
			}
		}
		if (getY() < sl.getMinBuildHeight() - 8) {
			dropAsCrate(sl, true);
			return;
		}
		int shutting = entityData.get(SHUTTING);
		if (shutting > 0) {
			entityData.set(SHUTTING, shutting - 1);
		} else if (shutting < 0) {
			entityData.set(SHUTTING, shutting + 1);
			int t = EJECT_TICKS + shutting;
			for (int slot = 0; slot < 4; slot++) {
				if (t == 20 + slot * 4 && !stack(slot).isEmpty()) {
					IronManSounds.playAt(sl, getX(), getY() + PIECE_Y[slot], getZ(), IronManSounds.CLAMP, 0.6f, 1.05f - 0.08f * slot);
				}
			}
		}
		if (!onGround()) {
			airborne++;
		}
		if (entering()) {
			tickEntry(sl);
		} else if (tickCount % 40 == 0 && integrity() < maxIntegrity() * 0.35f) {
			// a battered suit smokes and sparks where it stands
			sl.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 1.4, getZ(), 2, 0.2, 0.3, 0.2, 0.01);
			sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 1.1, getZ(), 2, 0.2, 0.3, 0.2, 0.05);
		}
	}

	private void tickEntry(ServerLevel sl) {
		int t = entryTick();
		Entity e = sl.getEntity(entererId());
		if (!(e instanceof ServerPlayer p) || p.getVehicle() != this || !p.isAlive() || IronManArmor.wearingAnyIronMan(p)) {
			cancelEntry(sl, e instanceof ServerPlayer sp ? sp : null);
			return;
		}
		t++;
		entityData.set(ENTRY, t);
		Vec3 fwd = forward();
		// opening each back panel by hand
		for (int slot = 0; slot < 4; slot++) {
			int start = slot * OPEN_EACH_TICKS;
			Vec3 at = position().add(0, PIECE_Y[slot], 0).subtract(fwd.scale(0.3));
			if (t == start + 2 && !stack(slot).isEmpty()) {
				p.swing(InteractionHand.MAIN_HAND, true);
				sl.playSound(null, at.x, at.y, at.z, SoundEvents.LEVER_CLICK, SoundSource.PLAYERS, 0.6f, 0.7f);
			}
			if (t == start + 6 && !stack(slot).isEmpty()) {
				sl.playSound(null, at.x, at.y, at.z, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.PLAYERS, 0.8f, 0.75f + slot * 0.05f);
				sl.playSound(null, at.x, at.y, at.z, SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.6f, 0.8f);
				sl.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 6, 0.2, 0.1, 0.2, 0.1);
			}
			if (t == start + OPEN_SWING_TICKS && !stack(slot).isEmpty()) {
				IronManSuitUpSounds.playAt(sl, at.x, at.y, at.z, IronManSuitUpSounds.UNLOCK, 0.7f, 0.8f);
			}
			int closeAt = STEP_END + (3 - slot) * CLOSE_EACH_TICKS;
			if (t == closeAt + CLOSE_EACH_TICKS - 2 && !stack(slot).isEmpty()) {
				IronManSuitUpSounds.playAt(sl, at.x, at.y, at.z, IronManSuitUpSounds.LOCK_HEAVY, 0.8f, 0.8f + slot * 0.05f);
				sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 6, 0.25, 0.1, 0.25, 0.1);
			}
		}
		if (t == STEP_START + 4) {
			sl.playSound(null, getX(), getY(), getZ(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.PLAYERS, 0.8f, 0.8f);
		}
		// v0.17.7 round 3 (user: "remove climb percent for mark 1 and mark 2 suit entry"): no "Climbing in: x%" readout any more
		if (t >= ENTRY_TICKS) {
			finishEntry(sl, p);
		}
	}

	/** The panels are shut round the wearer: the suit is theirs to wear again, with this stand's integrity and energy. */
	private void finishEntry(ServerLevel sl, ServerPlayer p) {
		String id = suitId();
		float yaw = getYRot();
		Vec3 at = position();
		p.stopRiding();
		p.teleportTo(sl, at.x, at.y, at.z, yaw, p.getXRot());
		if (id != null) {
			IronManEnergy.loadFromStack(p, id, reference());
			TonyStark.setActiveSuit(p, id);
		}
		for (int i = 0; i < 4; i++) {
			ItemStack s = stack(i);
			if (!s.isEmpty()) {
				ItemStack old = p.getItemBySlot(EQUIP[i]);
				if (!old.isEmpty() && !p.getInventory().add(old.copy())) {
					p.drop(old.copy(), false);
				}
				IronManSuitUpSounds.wear(p, EQUIP[i], s.copy());
			}
		}
		emptied = true;
		sl.playSound(null, at.x, at.y + 1.0, at.z, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), SoundSource.PLAYERS, 1.0f, 0.8f);
		IronManSounds.playAt(sl, at.x, at.y + 1.0, at.z, IronManSounds.POWER_UP, 0.8f, 0.8f);
		sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 1.2, at.z, 16, 0.3, 0.5, 0.3, 0.1);
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.standing_suit.suited").withStyle(ChatFormatting.AQUA), true);
		// v0.17.7 (user: "then it gets put back on when going back inside the armour"): the wearer is in -- the dome lying in front
		// rises off the ground and seats back onto the head, then seals (EraOneEject.startDomeOn)
		if (com.projecthero.mod.ironman.ability.era1.EraOneEject.domed(id)) {
			GlassDomeEntity d = domeEntity();
			if (d == null && stack(0).getItem() instanceof IronManArmorItem) {
				d = GlassDomeEntity.lying(sl, domeCentre(), yaw, stack(0), this);
			}
			if (d != null) {
				d.beginRise(p);
			}
			dome = null;
			com.projecthero.mod.ironman.ability.era1.EraOneEject.startDomeOn(p);
		}
		// v0.17.7 (user): not discarded yet -- handed over; it lingers (drawn until the wearer's armour shows on the client), then goes
		entityData.set(HANDOVER, 0);
		entityData.set(SHUTTING, 0);
	}

	private void cancelEntry(ServerLevel sl, ServerPlayer p) {
		int t = entryTick();
		entityData.set(ENTRY, -1);
		entityData.set(ENTERER, -1);
		entityData.set(SHUTTING, t > 0 ? 10 : 0);
		if (p != null && p.getVehicle() == this) {
			p.stopRiding();
		}
		if (t > 0) {
			sl.playSound(null, getX(), getY() + 1.0, getZ(), SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.PLAYERS, 0.8f, 0.8f);
		}
		if (p != null) {
			tell(p, "message.projecthero.ironman.standing_suit.cancelled", ChatFormatting.GRAY);
		}
	}

	/** Gametests: run the entry to {@code tick} at once (still riding; the next tick carries on from there). */
	public void setEntryTickForTests(int tick) {
		entityData.set(ENTRY, tick);
	}

	private void dropAsCrate(ServerLevel sl, boolean safeSpot) {
		if (emptied) {
			discard();
			return;
		}
		emptied = true;
		double y = safeSpot ? sl.getMinBuildHeight() + 2 : getY() + 0.5;
		if (safeSpot) {
			net.minecraft.core.BlockPos top = sl.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,
					new net.minecraft.core.BlockPos(getBlockX(), sl.getMinBuildHeight() + 1, getBlockZ()));
			y = Math.max(y, top.getY() + 0.5);
		}
		sl.addFreshEntity(new ItemEntity(sl, getX(), y, getZ(), SuitCrateItem.of(stacks())));
		discard();
	}

	@Override
	public void remove(RemovalReason reason) {
		// v0.17.7 (user: packed into a crate / picked up -> "the dome goes with it"): its glass dome lying in front goes too (it is
		// only ever drawn; the helmet stack keeps the dome). Unloading also takes it -- the stand lays it again when it loads.
		GlassDomeEntity d = domeEntity();
		if (d != null && !d.rising()) {
			d.discard();
		}
		if (level() instanceof ServerLevel at) {
			if (reason.shouldDestroy()) {
				com.projecthero.mod.ironman.extremis.SuitSpots.get(at.getServer()).remove(getUUID());
			} else {
				note(at);
			}
		}
		// never lose the suit: killed / discarded any other way -> the Suit Crate item drops here
		if (!emptied && reason.shouldDestroy() && level() instanceof ServerLevel sl) {
			boolean any = false;
			for (int i = 0; i < 4; i++) {
				any |= !stack(i).isEmpty();
			}
			emptied = true;
			if (any) {
				sl.addFreshEntity(new ItemEntity(sl, getX(), getY() + 0.5, getZ(), SuitCrateItem.of(stacks())));
			}
		}
		super.remove(reason);
	}

	private static void tell(ServerPlayer p, String key, ChatFormatting colour) {
		p.displayClientMessage(Component.translatable(key).withStyle(colour), true);
	}

	// ------------------------------------------------------------------ entity basics

	@Override
	public boolean hurt(DamageSource source, float amount) {
		return false;
	}

	@Override
	public boolean isPickable() {
		return !isRemoved() && !handedOver() && com.projecthero.mod.omnitrix.alien.upgrade.UpgradeSuits.pilot(this) == null;
	}

	@Override
	public boolean shouldBeSaved() {
		return !emptied && super.shouldBeSaved(); // a handed-over stand (its stacks are on the wearer) must never come back from disk
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean canBeCollidedWith() {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
		ListTag list = tag.getList("Pieces", Tag.TAG_COMPOUND);
		for (int i = 0; i < 4 && i < list.size(); i++) {
			entityData.set(SLOTS[i], ItemStack.parseOptional(registryAccess(), list.getCompound(i)));
		}
		owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
		entityData.set(ENTRY, -1); // an entry never survives a reload: the wearer was put back on the ground
		if (tag.contains("DomeAhead")) {
			domeAhead = tag.getDouble("DomeAhead");
			domeSide = tag.getDouble("DomeSide");
			domeUp = tag.getDouble("DomeUp");
		}
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
		ListTag list = new ListTag();
		for (int i = 0; i < 4; i++) {
			ItemStack s = stack(i);
			list.add(s.isEmpty() ? new CompoundTag() : s.save(registryAccess()));
		}
		tag.put("Pieces", list);
		if (owner != null) {
			tag.putUUID("Owner", owner);
		}
		tag.putDouble("DomeAhead", domeAhead);
		tag.putDouble("DomeSide", domeSide);
		tag.putDouble("DomeUp", domeUp);
	}
}
