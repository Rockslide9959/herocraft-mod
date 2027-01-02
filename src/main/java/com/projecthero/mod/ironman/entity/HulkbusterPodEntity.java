package com.projecthero.mod.ironman.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.joml.Vector3f;

import com.projecthero.mod.ironman.HulkbusterInnerSuit;
import com.projecthero.mod.ironman.HulkbusterParts;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManFlight;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.hulkbuster1.WorkshopClip;
import com.projecthero.mod.ironman.hulkbuster1.WorkshopRoom;
import com.projecthero.mod.ironman.hulkbuster1.WorkshopTime;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.suit.IronManSuitUpManager;

import net.minecraft.ChatFormatting;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * v0.16.7 (user) Hulkbuster "Veronica" overhaul: the Hulkbuster's support pod (the Mark VII delivery pod's model, drawn
 * 1.6x). One entity, one synced clock ({@link #START} + {@link #MODE}), two jobs -- every viewer draws the same frame.
 *
 * <h2>Replacement Pod (REPAIR)</h2>
 * "calling in a replacement pod will call in a pod that floats 10 blocks above where the player called it and then
 * replacement parts will come and you can visually see the armour pieces get repaired, the pod being called should take 3
 * seconds and then the repair pieces fly to you and it should take about 8 seconds to actually repair you".
 * <ul>
 *   <li>0 .. {@link #ARRIVE_TICKS} (3 s): the pod streaks in from high up and settles {@link #HOVER_UP} blocks above the
 *       spot it was called to, opening.</li>
 *   <li>.. + {@link #REPAIR_TICKS} (8 s): {@link #plates} replacement plates leave it one at a time, each arcing to a
 *       damaged part (worst first, round robin), landing {@link #PLATE_FLIGHT} ticks later and welding on (sparks) until
 *       the next one lands. Each landed plate's part loses its damage gradually over its weld (the damage textures clear
 *       tier by tier), and the integrity climbs in step; at the end the suit is whole and full.</li>
 *   <li>.. + {@link #DEPART_TICKS}: it shuts and climbs away.</li>
 * </ul>
 * The pilot may keep moving and fighting (the plates home on the part wherever it is). It also works on a Sentry / a
 * wrecked suit: sneak + right-click your wrecked Hulkbuster to call it (the wreck reboots once repaired).
 *
 * <h2>The suit-up and the take-off (BUILD, TAKEOFF)</h2>
 * v0.18.11: "the pod is the workshop". It comes down behind the pilot (flies up behind them in the air), its arms take them inside and
 * build the suit round them, and they step out of it; taking the suit off is the same thing backwards. Everything that is seen and heard
 * is played by each client from this entity's synced start ({@link com.projecthero.mod.ironman.hulkbuster1.WorkshopTime}); the server
 * only holds the pilot still and moves the four pieces, once each way. The armour underneath is kept as the inner suit
 * ({@link HulkbusterInnerSuit}). A logout / another dimension puts the suit on at once, a death sends it back to orbit. Never lost.
 */
public class HulkbusterPodEntity extends Entity implements GeoEntity {
	public static final int MODE_REPAIR = 0, MODE_BUILD = 1;
	/** v0.17.7 (user-approved moveset): one replacement part, built on plate by plate (PLAN = the part). */
	public static final int MODE_PART = 2;
	/** MODE_PART: in from the sky over 2 s, hovering this high over the suit. */
	public static final int PART_ARRIVE = 40;
	public static final double PART_HOVER_UP = 6.0;
	/** v0.17.7 (user): MODE_PART lands this far to the pilot's side (on the ground when they stand) and waits 5 s, attackable. */
	public static final double PART_SIDE = 3.5;
	/** v0.17.7 (user: "dealing 20 damage to the pod stops the replacement"): its health while it waits. */
	public static final float PART_POD_HEALTH = 20f;
	/**
	 * v0.17.7 (user: "using the uplink again calls in the pod to bring away the suit"): MODE_RECALL -- a pod comes down over the
	 * empty standing suit (in {@link #RECALL_ARRIVE}), hovers {@link #RECALL_HOVER_UP} up, draws it up into its hatch over
	 * {@link #RECALL_LIFT_TICKS} and takes it back to orbit.
	 */
	public static final int MODE_RECALL = 3;
	/** v0.17.7 (user): MODE_DELIVER -- lands on the ground, opens, the standing suit is there; then it lifts away. */
	public static final int MODE_DELIVER = 4;
	/** v0.18.11: MODE_TAKEOFF -- the workshop pod comes back for the worn suit and takes it to orbit (the suit-up backwards). */
	public static final int MODE_TAKEOFF = 5;
	public static final int DELIVER_ARRIVE = 50, DELIVER_OPEN = 12, DELIVER_LEAVE = 30;
	public static final int RECALL_ARRIVE = 50;
	public static final double RECALL_HOVER_UP = 6.0;
	public static final int RECALL_LIFT_TICKS = 30;

	public static final int ARRIVE_TICKS = 60;
	public static final int REPAIR_TICKS = 160;
	public static final int DEPART_TICKS = 34;
	public static final int PLATE_FLIGHT = 14;
	public static final double HOVER_UP = 10.0;
	public static final double SKY_UP = 46.0;

	/** v0.18.11: the pilot is let go this long after the call (8.15 s, unhurried), in the finished suit: the clip's own end. */
	public static final int BUILD_DONE = 163;
	/** Further off their spot than this, the pilot was carried away: whatever is running ends at once. */
	private static final double CARRIED_OFF = 4.0;
	private static final double DANGER_RANGE = 24.0;
	private static final int DANGER_MEMORY_TICKS = 100;

	private static final EntityDataAccessor<Byte> MODE = SynchedEntityData.defineId(HulkbusterPodEntity.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Long> START = SynchedEntityData.defineId(HulkbusterPodEntity.class, EntityDataSerializers.LONG);
	private static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(HulkbusterPodEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Vector3f> FROM = SynchedEntityData.defineId(HulkbusterPodEntity.class, EntityDataSerializers.VECTOR3);
	private static final EntityDataAccessor<Vector3f> ANCHOR = SynchedEntityData.defineId(HulkbusterPodEntity.class, EntityDataSerializers.VECTOR3);
	private static final EntityDataAccessor<Vector3f> HOLD = SynchedEntityData.defineId(HulkbusterPodEntity.class, EntityDataSerializers.VECTOR3);
	private static final EntityDataAccessor<Float> BUILD_YAW = SynchedEntityData.defineId(HulkbusterPodEntity.class, EntityDataSerializers.FLOAT);
	/** REPAIR: bits 0-3 = plate count, then 3 bits per damaged part (worst first), the part count in bits 28-30. */
	private static final EntityDataAccessor<Integer> PLAN = SynchedEntityData.defineId(HulkbusterPodEntity.class, EntityDataSerializers.INT);
	/** BUILD / TAKEOFF: the world time it began to hurry (0 = it doesn't). */
	private static final EntityDataAccessor<Long> RUSHED = SynchedEntityData.defineId(HulkbusterPodEntity.class, EntityDataSerializers.LONG);
	private static final EntityDataAccessor<Boolean> DONE = SynchedEntityData.defineId(HulkbusterPodEntity.class, EntityDataSerializers.BOOLEAN);

	/** Players a build or take-off is running round (their inner suit waits, they are held). Cleared in {@code ServerStateReset}. */
	private static final Set<UUID> BUILDING = ConcurrentHashMap.newKeySet();

	private static final RawAnimation FLY = RawAnimation.begin().thenLoop("animation.iron_man_delivery_pod.fly");
	private static final RawAnimation OPEN = RawAnimation.begin().thenPlayAndHold("animation.iron_man_delivery_pod.open");
	private static final RawAnimation CLOSE = RawAnimation.begin().thenPlayAndHold("animation.iron_man_delivery_pod.close");
	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

	// server
	private UUID ownerId;
	private UUID targetUuid;
	private final ItemStack[] pieces = { ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY };
	private float integrityStart = -1f;
	private float[] rawStart;
	private boolean wasFlying;
	/** BUILD / TAKEOFF: the pilot has been let go. */
	private boolean released;
	private long loadedAge = -1;

	public HulkbusterPodEntity(EntityType<? extends HulkbusterPodEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
		setNoGravity(true);
	}

	public static void clearSessionState() {
		BUILDING.clear();
	}

	/** Is a Hulkbuster suit-up or take-off running round {@code p} (server)? */
	public static boolean building(Player p) {
		return BUILDING.contains(p.getUUID());
	}

	// ======================================================================== the clock (both sides)

	public int mode() {
		return entityData.get(MODE);
	}

	public float age(float partial) {
		return Math.max(0f, level().getGameTime() - entityData.get(START) + partial);
	}

	/** BUILD / TAKEOFF: played as a clip, not flown as a pod. */
	public boolean workshop() {
		return mode() == MODE_BUILD || mode() == MODE_TAKEOFF;
	}

	/** BUILD / TAKEOFF: is the suit going on (not coming off)? */
	public boolean goingOn() {
		return mode() == MODE_BUILD;
	}

	public WorkshopTime.Plan plan() {
		return WorkshopTime.Plan.of(entityData.get(PLAN));
	}

	public WorkshopClip.Track track() {
		return WorkshopClip.track(plan().variant());
	}

	/** BUILD / TAKEOFF: the clip time at world time {@code now}. */
	public float clip(double now) {
		return WorkshopTime.clip(now, entityData.get(START), entityData.get(RUSHED), goingOn(), track());
	}

	public boolean rushed() {
		return entityData.get(RUSHED) != 0L;
	}

	public int targetId() {
		return entityData.get(TARGET);
	}

	public Vec3 anchor() {
		Vector3f v = entityData.get(ANCHOR);
		return new Vec3(v.x, v.y, v.z);
	}

	public Vec3 hold() {
		Vector3f v = entityData.get(HOLD);
		return new Vec3(v.x, v.y, v.z);
	}

	public Vec3 from() {
		Vector3f v = entityData.get(FROM);
		return new Vec3(v.x, v.y, v.z);
	}

	public float buildYaw() {
		return entityData.get(BUILD_YAW);
	}

	public boolean done() {
		return entityData.get(DONE);
	}

	/** When it starts to leave. */
	public int departAt() {
		return mode() == MODE_DELIVER ? DELIVER_ARRIVE + DELIVER_LEAVE : mode() == MODE_RECALL ? RECALL_ARRIVE + RECALL_LIFT_TICKS + 8 : mode() == MODE_PART ? com.projecthero.mod.ironman.HulkbusterCallSchedule.partDone(part()) + 4 : ARRIVE_TICKS + REPAIR_TICKS + 6;
	}

	public int arriveTicks() {
		return mode() == MODE_PART ? PART_ARRIVE : mode() == MODE_RECALL ? RECALL_ARRIVE : mode() == MODE_DELIVER ? DELIVER_ARRIVE : ARRIVE_TICKS;
	}

	/** Where the pod is at {@code age}: in from the sky (eased out), hovering with a slow bob, then climbing away. */
	public Vec3 podAt(float age) {
		return podAt(age, 1f);
	}

	/** v0.18.11: MODE_PART keeps up with a suit that flies off: never more than this far (blocks) from where it would wait beside it. */
	public static final double LEASH = 8;

	private Vec3 leash(float partial) {
		Entity suit = mode() == MODE_PART ? level().getEntity(targetId()) : null;
		if (suit == null) {
			return Vec3.ZERO;
		}
		Vec3 off = suit.getPosition(partial).subtract(anchor());
		double far = off.length();
		return far <= LEASH ? Vec3.ZERO : off.scale(1 - LEASH / far);
	}

	/** {@link #podAt} between two ticks. */
	public Vec3 podAt(float age, float partial) {
		if (workshop()) {
			return hold();
		}
		Vec3 leash = leash(partial);
		Vec3 a = anchor().add(leash);
		int arrive = arriveTicks();
		if (repairsInPlace() && age >= arrive) { // v0.18.11: from beside the suit onto it, and along with it
			Entity suit = level().getEntity(targetId());
			return suit == null ? a : a.lerp(com.projecthero.mod.ironman.hulkbuster1.RepairTime.podPos(suit, part(), age - arrive), com.projecthero.mod.ironman.hulkbuster1.RepairTime.swing(age - arrive));
		}
		if (age < arrive) {
			float u = age / arrive;
			float e = 1f - (1f - u) * (1f - u) * (1f - u);
			Vec3 f = from().add(leash);
			Vec3 p = f.add(a.subtract(f).scale(e));
			// a little overshoot below the hover point that settles back (it brakes hard)
			double settle = u > 0.75f ? -0.35 * Mth.sin((u - 0.75f) / 0.25f * Mth.PI) : 0.0;
			return p.add(0, settle, 0);
		}
		double bob = 0.12 * Mth.sin((age - arrive) * 0.12f);
		int depart = departAt();
		if (age < depart) {
			return a.add(0, bob, 0);
		}
		float u = Math.min(1f, (age - depart) / DEPART_TICKS);
		return a.add(0, bob + SKY_UP * u * u * u, 0);
	}

	/** MODE_PART: the part being replaced. */
	public int part() {
		return Math.floorMod(entityData.get(PLAN), HulkbusterParts.PIECES); // v0.17.7: one of the 12 pieces
	}

	/** v0.18.11: MODE_PART for the chest / helmet: it hooks onto the suit and repairs it ({@link com.projecthero.mod.ironman.hulkbuster1.RepairTime}). */
	public boolean repairsInPlace() {
		return mode() == MODE_PART && com.projecthero.mod.ironman.hulkbuster1.RepairTime.repairs(part());
	}

	/** REPAIR: the plan -- the plate count. */
	public int plates() {
		return entityData.get(PLAN) & 15;
	}

	/** REPAIR: the part plate {@code j} goes to. */
	public int plateTarget(int j) {
		int plan = entityData.get(PLAN);
		int n = Math.max(1, (plan >>> 28) & 7);
		int k = j % n;
		return (plan >>> (4 + 3 * k)) & 7;
	}

	/** REPAIR: the gap between two plates leaving (ticks). */
	public float plateInterval() {
		return (REPAIR_TICKS - PLATE_FLIGHT) / (float) Math.max(1, plates());
	}

	public float plateLaunch(int j) {
		return ARRIVE_TICKS + j * plateInterval();
	}

	/** REPAIR: how far plate {@code j}'s weld is at {@code age} (0 not landed .. 1 welded). */
	public float weld(int j, float age) {
		float land = plateLaunch(j) + PLATE_FLIGHT;
		return Mth.clamp((age - land) / plateInterval(), 0f, 1f);
	}

	public static int packPlan(int[] parts, int plates) {
		int plan = Math.min(15, plates);
		int n = Math.min(6, parts.length);
		for (int k = 0; k < n; k++) {
			plan |= (parts[k] & 7) << (4 + 3 * k);
		}
		return plan | (n << 28);
	}

	// ======================================================================== calling (server)

	/** {@code owner}'s repair pod already on its way / at work, or null. */
	public static HulkbusterPodEntity activeRepair(ServerPlayer owner) {
		for (HulkbusterPodEntity pod : owner.serverLevel().getEntities(IronManEntityTypes.HULKBUSTER_POD,
				p -> !p.isRemoved() && p.mode() == MODE_REPAIR && owner.getUUID().equals(p.ownerId))) {
			return pod;
		}
		return null;
	}

	/** {@code owner}'s part pod on its way / docking, or null. */
	public static HulkbusterPodEntity activePart(ServerPlayer owner) {
		for (HulkbusterPodEntity pod : owner.serverLevel().getEntities(IronManEntityTypes.HULKBUSTER_POD,
				p -> !p.isRemoved() && p.mode() == MODE_PART && !p.done() && owner.getUUID().equals(p.ownerId))) {
			return pod;
		}
		return null;
	}

	/**
	 * v0.17.7 (user-approved moveset): a Veronica pod with a new {@code part} for {@code owner}'s worn Hulkbuster -- it drops
	 * out of the sky over {@link #PART_ARRIVE}, hovers {@link #PART_HOVER_UP} up and the part flies out and builds on plate by
	 * plate ({@code HulkbusterPlateSchedule#partOffset}); docked = {@code HulkbusterParts#restore}. Costs one pod charge (when it is on). Null
	 * (with a reason) with no charge left or one already on its way.
	 */
	public static HulkbusterPodEntity callPart(ServerPlayer owner, int part) {
		if (!HulkbusterParts.wearing(owner)) {
			return null;
		}
		if (activePart(owner) != null) {
			owner.displayClientMessage(Component.translatable("message.projecthero.ironman.hb_pod.busy").withStyle(ChatFormatting.GRAY), true);
			return null;
		}
		ItemStack chest = owner.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST);
		if (HulkbusterParts.podCharges(chest, owner.level().getGameTime()) <= 0) { // v0.18.11: spent once the new part is on, or the pod is shot down
			owner.displayClientMessage(Component.translatable("message.projecthero.ironman.hb_pod.no_charges").withStyle(ChatFormatting.RED), true);
			return null;
		}
		com.projecthero.mod.ironman.IronManFaceplate.autoClose(owner); // v0.18.11 (user): nothing of the pilot shows in a swap
		ServerLevel level = owner.serverLevel();
		HulkbusterPodEntity pod = new HulkbusterPodEntity(IronManEntityTypes.HULKBUSTER_POD, level);
		pod.ownerId = owner.getUUID();
		pod.targetUuid = owner.getUUID();
		Vec3 call = owner.position();
		Vec3 side = Vec3.directionFromRotation(0f, owner.getYRot() + 90f).scale(PART_SIDE);
		Vec3 anchor = landingSpot(level, call.add(side), owner.onGround());
		if (com.projecthero.mod.ironman.hulkbuster1.RepairTime.repairs(part)) {
			anchor = anchor.add(0, com.projecthero.mod.ironman.hulkbuster1.RepairTime.HOVER, 0); // it never lands
		}
		double a = owner.getRandom().nextDouble() * Math.PI * 2;
		Vec3 from = anchor.add(Math.cos(a) * 4, SKY_UP, Math.sin(a) * 4);
		pod.entityData.set(MODE, (byte) MODE_PART);
		pod.entityData.set(TARGET, owner.getId());
		pod.entityData.set(ANCHOR, new Vector3f((float) anchor.x, (float) anchor.y, (float) anchor.z));
		pod.entityData.set(FROM, new Vector3f((float) from.x, (float) from.y, (float) from.z));
		pod.entityData.set(PLAN, part);
		pod.start(level, from, owner.getYRot());
		IronManSounds.play(owner, IronManSounds.TARGET_LOCK, 1.0f, 0.6f);
		owner.displayClientMessage(Component.translatable("message.projecthero.ironman.hb_pod.part_inbound",
				Component.translatable("hud.projecthero.ironman.hb_piece." + HulkbusterParts.pieceName(part)), HulkbusterParts.podCharges(owner) - 1)
				.withStyle(ChatFormatting.AQUA), true);
		return pod;
	}

	/**
	 * The Replacement Pod for {@code target} -- {@code owner} wearing the Hulkbuster, or {@code owner}'s Hulkbuster Sentry
	 * (wrecked or not). Null (with a reason) when there is nothing to repair or one is already working.
	 */
	public static HulkbusterPodEntity callRepair(ServerPlayer owner, Entity target) {
		float max = IronManEnergy.maxIntegrity(HulkbusterParts.SUIT_ID);
		float integrity;
		float[] raw;
		if (target instanceof IronManSentryEntity s && s.hulkbuster()) {
			integrity = s.integrity();
			raw = HulkbusterParts.of(s.stack(1), integrity / Math.max(1f, max));
		} else if (target == owner && HulkbusterParts.wearing(owner)) {
			integrity = IronManEnergy.integrity(owner, HulkbusterParts.SUIT_ID);
			raw = HulkbusterParts.of(owner);
		} else {
			return null;
		}
		int[] order = HulkbusterParts.damagedOrder(raw);
		if (integrity >= max - 0.01f && order.length == 0) {
			owner.displayClientMessage(Component.translatable("message.projecthero.ironman.comic.pod_not_needed"), true);
			return null;
		}
		if (activeRepair(owner) != null) {
			owner.displayClientMessage(Component.translatable("message.projecthero.ironman.hb_pod.busy").withStyle(ChatFormatting.GRAY), true);
			return null;
		}
		if (order.length == 0) {
			order = new int[] { HulkbusterParts.TORSO, HulkbusterParts.LARM, HulkbusterParts.RARM };
		}
		int plates = Math.min(12, Math.max(6, order.length * 2));
		ServerLevel level = owner.serverLevel();
		HulkbusterPodEntity pod = new HulkbusterPodEntity(IronManEntityTypes.HULKBUSTER_POD, level);
		pod.ownerId = owner.getUUID();
		pod.targetUuid = target.getUUID();
		pod.integrityStart = integrity;
		pod.rawStart = raw;
		Vec3 call = target.position();
		Vec3 anchor = call.add(0, HOVER_UP, 0);
		double a = owner.getRandom().nextDouble() * Math.PI * 2;
		// mostly straight down out of the sky (a short slant: it stays over chunks that tick)
		Vec3 from = anchor.add(Math.cos(a) * 4, SKY_UP, Math.sin(a) * 4);
		pod.entityData.set(MODE, (byte) MODE_REPAIR);
		pod.entityData.set(TARGET, target.getId());
		pod.entityData.set(ANCHOR, new Vector3f((float) anchor.x, (float) anchor.y, (float) anchor.z));
		pod.entityData.set(FROM, new Vector3f((float) from.x, (float) from.y, (float) from.z));
		pod.entityData.set(PLAN, packPlan(order, plates));
		pod.start(level, from, (float) Math.toDegrees(Math.atan2(call.z - anchor.z, call.x - anchor.x)) - 90f);
		IronManSounds.play(owner, IronManSounds.TARGET_LOCK, 1.0f, 0.6f);
		owner.displayClientMessage(Component.translatable("message.projecthero.ironman.comic.pod_inbound").withStyle(ChatFormatting.AQUA), true);
		return pod;
	}

	/**
	 * v0.18.11: the pod comes for {@code p} with {@code stacks} (the orbit slot's four, stamped) and builds them on, wherever they are.
	 * Null if it can't start (nothing happens then -- the caller keeps the suit in orbit).
	 */
	public static HulkbusterPodEntity callBuild(ServerPlayer p, List<ItemStack> stacks) {
		if (building(p) || p.isPassenger() || stacks.isEmpty()) {
			return null;
		}
		HulkbusterPodEntity pod = new HulkbusterPodEntity(IronManEntityTypes.HULKBUSTER_POD, p.serverLevel());
		float integrity = IronManEnergy.maxIntegrity(HulkbusterParts.SUIT_ID);
		for (ItemStack s : stacks) {
			if (s.getItem() instanceof IronManArmorItem a) {
				int i = com.projecthero.mod.ironman.item.SuitcaseContents.slotOf(a.getType());
				if (i >= 0 && pod.pieces[i].isEmpty()) {
					pod.pieces[i] = s;
					integrity = Math.min(integrity, IronManEnergy.stackIntegrity(s, HulkbusterParts.SUIT_ID));
				}
			}
		}
		pod.open(p, MODE_BUILD, integrity);
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.hb_pod.build_inbound").withStyle(ChatFormatting.AQUA), true);
		return pod;
	}

	/** v0.18.11: the pod comes back for the Hulkbuster {@code p} wears (the caller has checked they may take it off here). */
	public static HulkbusterPodEntity callTakeOff(ServerPlayer p) {
		if (building(p) || p.isPassenger() || !IronManArmor.wearingFullSuit(p, HulkbusterParts.SUIT_ID)) {
			return null;
		}
		HulkbusterPodEntity pod = new HulkbusterPodEntity(IronManEntityTypes.HULKBUSTER_POD, p.serverLevel());
		pod.open(p, MODE_TAKEOFF, IronManEnergy.integrity(p, HulkbusterParts.SUIT_ID));
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.hb_pod.takeoff_inbound").withStyle(ChatFormatting.AQUA), true);
		return pod;
	}

	/** Both ways: find the pod its room, hold the pilot there and start the clock. */
	private void open(ServerPlayer p, int mode, float integrity) {
		ServerLevel level = p.serverLevel();
		ownerId = p.getUUID();
		targetUuid = p.getUUID();
		wasFlying = mode == MODE_BUILD && (IronManFlight.isFlying(p) || com.projecthero.mod.ironman.item.HulkbusterUplinkItem.airborne(p));
		WorkshopRoom.Spot spot = WorkshopRoom.find(p);
		if (IronManFlight.isFlying(p)) {
			IronManFlight.setFlying(p, false);
		}
		if (spot.at().distanceToSqr(p.position()) > 1.0e-4) {
			p.teleportTo(spot.at().x, spot.at().y, spot.at().z);
		}
		p.setDeltaMovement(Vec3.ZERO);
		p.hurtMarked = true;
		p.resetFallDistance();
		p.stopUsingItem();
		Vector3f at = spot.at().toVector3f();
		entityData.set(MODE, (byte) mode);
		entityData.set(TARGET, p.getId());
		entityData.set(ANCHOR, at);
		entityData.set(FROM, at);
		entityData.set(HOLD, at);
		entityData.set(BUILD_YAW, spot.yaw());
		int tier = com.projecthero.mod.ironman.IronManDamageTiers.tier(integrity / Math.max(1f, IronManEnergy.maxIntegrity(HulkbusterParts.SUIT_ID)));
		entityData.set(PLAN, new WorkshopTime.Plan(spot.variant(), spot.hovering(), tier).pack());
		if (inDanger(p)) {
			entityData.set(RUSHED, level.getGameTime());
		}
		BUILDING.add(p.getUUID());
		entityData.set(START, level.getGameTime());
		moveTo(at.x, at.y, at.z, spot.yaw(), 0f);
		level.addFreshEntity(this);
		IronManSounds.play(p, IronManSounds.TARGET_LOCK, 1.0f, 0.7f);
	}

	/** Somebody is after this player: a hit in the last seconds, or a mob that has picked them. */
	private static boolean inDanger(ServerPlayer p) {
		if (p.getLastHurtByMob() != null && p.tickCount - p.getLastHurtByMobTimestamp() < DANGER_MEMORY_TICKS) {
			return true;
		}
		return !p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(DANGER_RANGE),
				m -> m.isAlive() && m.getTarget() == p).isEmpty();
	}

	private void start(ServerLevel level, Vec3 at, float yaw) {
		entityData.set(START, level.getGameTime());
		moveTo(at.x, at.y, at.z, yaw, 0f);
		level.addFreshEntity(this);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST_FAR, SoundSource.NEUTRAL, 3f, 0.6f);
	}

	// ======================================================================== state

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(MODE, (byte) MODE_REPAIR);
		builder.define(START, 0L);
		builder.define(TARGET, -1);
		builder.define(FROM, new Vector3f());
		builder.define(ANCHOR, new Vector3f());
		builder.define(HOLD, new Vector3f());
		builder.define(BUILD_YAW, 0f);
		builder.define(PLAN, 0);
		builder.define(RUSHED, 0L);
		builder.define(DONE, false);
	}

	// ======================================================================== tick

	@Override
	public void tick() {
		super.tick();
		if (workshop()) {
			tickWorkshop();
			return;
		}
		float age = age(0f);
		Vec3 at = podAt(age);
		setPos(at.x, at.y, at.z);
		if (level().isClientSide()) {
			return;
		}
		ServerLevel level = (ServerLevel) level();
		if (loadedAge >= 0 && mode() == MODE_PART) {
			discard(); // v0.18.11: cut off by the save; its charge was never spent, so it is simply called again
			return;
		}
		if (loadedAge >= 0) {
			entityData.set(START, level.getGameTime() - loadedAge);
			loadedAge = -1;
		}
		int t = (int) age;
		if (t == arriveTicks() - 8) {
			IronManSounds.playAt(level, at.x, at.y, at.z, IronManSounds.THRUSTER, 2.0f, 0.7f);
		}
		if (t == arriveTicks() && !repairsInPlace()) {
			level.playSound(null, at.x, at.y, at.z, SoundEvents.PISTON_EXTEND, SoundSource.NEUTRAL, 1.0f, 0.6f);
			IronManSounds.playAt(level, at.x, at.y, at.z, IronManSounds.RELEASE, 1.0f, 0.8f);
		}
		if (t % 3 == 0 && age < arriveTicks() && !repairsInPlace()) {
			level.sendParticles(ParticleTypes.FLAME, at.x, at.y - 0.2, at.z, 3, 0.15, 0.1, 0.15, 0.01);
			level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 0.6, at.z, 2, 0.2, 0.3, 0.2, 0.01);
		}
		if (mode() == MODE_PART) {
			tickPart(level, t);
		} else if (mode() == MODE_RECALL) {
			tickRecall(level, t);
		} else if (mode() == MODE_DELIVER) {
			tickDeliver(level, t);
		} else {
			tickRepair(level, age);
		}
		if (t == departAt() && !repairsInPlace()) {
			IronManSounds.playAt(level, at.x, at.y, at.z, IronManSounds.CLAMP, 1.0f, 0.8f);
			IronManSounds.playAt(level, at.x, at.y, at.z, IronManSounds.THRUSTER, 2.0f, 0.8f);
		}
		if (t >= departAt() + DEPART_TICKS) {
			discard();
		}
	}

	private ServerPlayer owner(ServerLevel level) {
		if (ownerId == null) {
			return null;
		}
		Player p = level.getPlayerByUUID(ownerId);
		return p instanceof ServerPlayer sp && !sp.isRemoved() ? sp : null;
	}

	// ---------------- DELIVER (v0.17.7)

	/** The grounded call: a pod with the suit lands on {@code ground}. Null when it can't come. */
	public static HulkbusterPodEntity callDeliver(ServerPlayer owner, List<ItemStack> stacks, float integrity, Vec3 ground) {
		ServerLevel level = owner.serverLevel();
		HulkbusterPodEntity pod = new HulkbusterPodEntity(IronManEntityTypes.HULKBUSTER_POD, level);
		pod.ownerId = owner.getUUID();
		pod.targetUuid = owner.getUUID();
		pod.integrityStart = integrity;
		for (ItemStack s : stacks) {
			if (s.getItem() instanceof IronManArmorItem a) {
				int i = com.projecthero.mod.ironman.item.SuitcaseContents.slotOf(a.getType());
				if (i >= 0 && pod.pieces[i].isEmpty()) {
					pod.pieces[i] = s;
				}
			}
		}
		Vec3 d = ground.subtract(owner.position());
		float yaw = (float) (Math.toDegrees(Math.atan2(d.z, d.x)) + 90.0); // the suit faces the caller
		Vec3 from = ground.add(0, SKY_UP, 0);
		pod.entityData.set(MODE, (byte) MODE_DELIVER);
		pod.entityData.set(TARGET, owner.getId());
		pod.entityData.set(ANCHOR, new Vector3f((float) ground.x, (float) ground.y, (float) ground.z));
		pod.entityData.set(HOLD, new Vector3f((float) ground.x, (float) ground.y, (float) ground.z));
		pod.entityData.set(FROM, new Vector3f((float) from.x, (float) from.y, (float) from.z));
		pod.entityData.set(BUILD_YAW, yaw);
		pod.start(level, from, yaw);
		IronManSounds.play(owner, IronManSounds.TARGET_LOCK, 1.0f, 0.7f);
		return pod;
	}

	private void tickDeliver(ServerLevel level, int t) {
		if (done() || t < DELIVER_ARRIVE + DELIVER_OPEN) {
			if (t == DELIVER_ARRIVE) {
				Vec3 h = hold();
				level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, h.x, h.y + 0.2, h.z, 12, 1.2, 0.1, 1.2, 0.02);
				level.playSound(null, h.x, h.y, h.z, SoundEvents.ANVIL_LAND, SoundSource.NEUTRAL, 1.0f, 0.5f);
			}
			return;
		}
		entityData.set(DONE, true);
		Vec3 h = hold();
		List<ItemStack> stacks = new ArrayList<>();
		for (int i = 0; i < 4; i++) {
			if (!pieces[i].isEmpty()) {
				stacks.add(pieces[i]);
			}
			pieces[i] = ItemStack.EMPTY;
		}
		if (!stacks.isEmpty()) {
			IronManSentryEntity s = IronManSentryEntity.standInCrate(level, ownerId, HulkbusterParts.SUIT_ID, stacks, h, buildYaw(),
					integrityStart < 0f ? IronManEnergy.maxIntegrity(HulkbusterParts.SUIT_ID) : integrityStart);
			s.setCrated(false); // standing free, unpowered: right-click it to climb in
		}
		level.playSound(null, h.x, h.y, h.z, SoundEvents.PISTON_EXTEND, SoundSource.NEUTRAL, 1.2f, 0.6f);
		IronManSounds.playAt(level, h.x, h.y, h.z, IronManSounds.RELEASE, 1.0f, 0.8f);
	}

	/** Gametests: land and open the delivery pod now. */
	public void finishDeliverForTests() {
		if (level() instanceof ServerLevel level && mode() == MODE_DELIVER) {
			entityData.set(START, level.getGameTime() - DELIVER_ARRIVE - DELIVER_OPEN);
			tickDeliver(level, (int) age(0f));
		}
	}

	// ---------------- RECALL (v0.17.7)

	/** {@code s}'s recall pod already coming, or null. */
	public static HulkbusterPodEntity recalling(ServerLevel level, IronManSentryEntity s) {
		for (HulkbusterPodEntity pod : level.getEntities(IronManEntityTypes.HULKBUSTER_POD,
				p -> !p.isRemoved() && p.mode() == MODE_RECALL && !p.done() && s.getUUID().equals(p.targetUuid))) {
			return pod;
		}
		return null;
	}

	/**
	 * v0.17.7 (user): the Uplink used again with the suit standing empty -- a Veronica pod comes down over it and takes it back to
	 * orbit. Null (with the reason as a lang key tail in the caller) when the suit is busy or a pod is already on its way.
	 */
	public static HulkbusterPodEntity callRecall(ServerPlayer owner, IronManSentryEntity s) {
		if (s.phase() != IronManSentryEntity.PHASE_IDLE || s.busy() || s.isVehicle() || s.flying() || !(s.level() instanceof ServerLevel level)
				|| recalling(level, s) != null) {
			return null;
		}
		HulkbusterPodEntity pod = new HulkbusterPodEntity(IronManEntityTypes.HULKBUSTER_POD, level);
		pod.ownerId = owner.getUUID();
		pod.targetUuid = s.getUUID();
		Vec3 anchor = s.position().add(0, RECALL_HOVER_UP, 0);
		double a = owner.getRandom().nextDouble() * Math.PI * 2;
		Vec3 from = anchor.add(Math.cos(a) * 4, SKY_UP, Math.sin(a) * 4);
		pod.entityData.set(MODE, (byte) MODE_RECALL);
		pod.entityData.set(TARGET, s.getId());
		pod.entityData.set(ANCHOR, new Vector3f((float) anchor.x, (float) anchor.y, (float) anchor.z));
		Vec3 hold = s.position();
		pod.entityData.set(HOLD, new Vector3f((float) hold.x, (float) hold.y, (float) hold.z));
		pod.entityData.set(FROM, new Vector3f((float) from.x, (float) from.y, (float) from.z));
		pod.start(level, from, s.getYRot());
		s.setMode(IronManSentryEntity.REGULAR); // it stands still for the pod
		IronManSounds.play(owner, IronManSounds.TARGET_LOCK, 1.0f, 0.6f);
		return pod;
	}

	private void tickRecall(ServerLevel level, int t) {
		if (done()) {
			return;
		}
		IronManSentryEntity s = targetUuid != null && level.getEntity(targetUuid) instanceof IronManSentryEntity e && !e.isRemoved() ? e : null;
		if (s == null || s.isVehicle()) {
			entityData.set(DONE, true); // stepped into / gone meanwhile: the empty pod leaves
			long start = level.getGameTime() - departAt();
			if (start > entityData.get(START)) {
				entityData.set(START, start);
			}
			return;
		}
		if (t < RECALL_ARRIVE) {
			return;
		}
		Vec3 h = hold();
		float u = Math.min(1f, (t - RECALL_ARRIVE) / (float) RECALL_LIFT_TICKS);
		float e = u * u * (3f - 2f * u);
		// drawn up into the hatch (the pod's underside is ~0.4 below its anchor; the suit is 3 tall)
		double y = h.y + (RECALL_HOVER_UP - 3.4) * e;
		s.setNoGravity(true);
		s.setDeltaMovement(Vec3.ZERO);
		s.setPos(h.x, y, h.z);
		if (t == RECALL_ARRIVE) {
			IronManSounds.playAt(level, h.x, h.y + 2, h.z, IronManSounds.CLAMP, 1.0f, 0.7f);
		}
		if (t % 4 == 0) {
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, h.x, y + 1.5, h.z, 6, 0.6, 1.2, 0.6, 0.05);
		}
		if (u >= 1f) {
			float integrity = s.integrity();
			List<ItemStack> pieces = s.packIntoCrate();
			com.projecthero.mod.ironman.crate.HulkbusterCrate.toOrbit(level, owner(level), ownerId, pieces, integrity, position());
			entityData.set(DONE, true);
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.PISTON_CONTRACT, SoundSource.NEUTRAL, 1.0f, 0.6f);
		}
	}

	/** Gametests: run a recall pod to the end now. */
	public void finishRecallForTests() {
		if (level() instanceof ServerLevel level && mode() == MODE_RECALL) {
			entityData.set(START, level.getGameTime() - RECALL_ARRIVE - RECALL_LIFT_TICKS);
			tickRecall(level, (int) age(0f));
		}
	}

	// ---------------- PART (v0.17.7)

	/** Where a part pod sets down: on the ground under {@code at} (a few blocks of drop at most), or right there when flying. */
	private static Vec3 landingSpot(ServerLevel level, Vec3 at, boolean grounded) {
		if (!grounded) {
			return at;
		}
		net.minecraft.core.BlockPos.MutableBlockPos m = net.minecraft.core.BlockPos.containing(at.x, at.y + 2, at.z).mutable();
		for (int i = 0; i < 8; i++, m.move(0, -1, 0)) {
			if (!level.getBlockState(m.below()).getCollisionShape(level, m.below()).isEmpty() && level.getBlockState(m).getCollisionShape(level, m).isEmpty()) {
				return new Vec3(at.x, m.getY(), at.z);
			}
		}
		return at;
	}

	/** The old part has blown off (server). */
	private boolean oldOff;

	/** The damage the waiting part pod has taken (server). */
	private float podDamage;

	/** Is this a part pod still waiting to launch (attackable)? Either side. */
	public boolean waiting() {
		return mode() == MODE_PART && !done() && age(0f) >= PART_ARRIVE - 2 && age(0f) < com.projecthero.mod.ironman.HulkbusterPlateSchedule.PART_LAUNCH;
	}

	@Override
	public boolean isPickable() {
		return waiting();
	}

	@Override
	public boolean isAttackable() {
		return waiting();
	}

	/**
	 * v0.17.7 (user: "during this the pod can be attacked, dealing 20 damage to the pod stops the replacement from happening and player is
	 * left with 1 less limb"): hits on a waiting part pod by anything but its owner add up; at {@link #PART_POD_HEALTH} it is destroyed.
	 */
	@Override
	public boolean hurt(net.minecraft.world.damagesource.DamageSource source, float amount) {
		if (level().isClientSide() || !waiting() || amount <= 0f || isInvulnerableTo(source)) {
			return false;
		}
		Entity by = source.getEntity();
		if (by != null && ownerId != null && ownerId.equals(by.getUUID())) {
			return false; // never its own pilot's blows / shots
		}
		return damagePod((ServerLevel) level(), amount);
	}

	/** Damage the waiting pod (public for the gametests). True when it took it; destroyed at {@link #PART_POD_HEALTH}. */
	public boolean damagePod(ServerLevel level, float amount) {
		if (!waiting()) {
			return false;
		}
		podDamage += amount;
		Vec3 c = position().add(0, 1.5, 0);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 10, 0.4, 0.8, 0.4, 0.15);
		level.playSound(null, c.x, c.y, c.z, SoundEvents.IRON_GOLEM_HURT, SoundSource.NEUTRAL, 0.8f, 1.4f);
		if (podDamage >= PART_POD_HEALTH) {
			destroyed(level);
		}
		return true;
	}

	/** Destroyed before it could launch: no replacement (the charge is spent), the pilot is told, it blows up. */
	private void destroyed(ServerLevel level) {
		entityData.set(DONE, true);
		Vec3 c = position().add(0, 1.5, 0);
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y, c.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y, c.z, 30, 0.6, 1.0, 0.6, 0.05);
		level.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.NEUTRAL, 1.2f, 0.9f);
		ServerPlayer owner = owner(level);
		if (owner != null) {
			if (HulkbusterParts.wearing(owner)) {
				HulkbusterParts.spendPodCharge(owner.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST), level.getGameTime());
			}
			owner.displayClientMessage(Component.translatable("message.projecthero.ironman.hb_pod.destroyed",
					Component.translatable("hud.projecthero.ironman.hb_piece." + HulkbusterParts.pieceName(part()))).withStyle(ChatFormatting.RED), true);
			IronManSounds.play(owner, IronManSounds.POWER_FAIL, 0.8f, 0.9f);
		}
		discard();
	}

	/** Gametests: has this pod been destroyed / how much damage has it taken? */
	public float podDamageForTests() {
		return podDamage;
	}

	private void tickPart(ServerLevel level, int t) {
		if (done()) {
			return;
		}
		ServerPlayer owner = owner(level);
		if (owner == null || !HulkbusterParts.wearing(owner) || !owner.isAlive()) {
			entityData.set(DONE, true); // the suit is gone: it leaves (v0.18.11: with its charge unspent)
			if (repairsInPlace()) {
				discard(); // it was hanging on it
				return;
			}
			long start = level.getGameTime() - departAt();
			if (start > entityData.get(START)) {
				entityData.set(START, start);
			}
			return;
		}
		int part = part();
		int launch = com.projecthero.mod.ironman.HulkbusterPlateSchedule.PART_LAUNCH;
		boolean repair = repairsInPlace();
		if (repair && t == PART_ARRIVE) {
			owner.displayClientMessage(Component.translatable("message.projecthero.ironman.hb_pod.repairing",
					Component.translatable("hud.projecthero.ironman.hb_piece." + HulkbusterParts.pieceName(part))).withStyle(ChatFormatting.AQUA), true);
		}
		if (!repair && t >= PART_ARRIVE && t < launch) {
			// the countdown: a charging hum rising, a ring of light climbing the pod, the seconds on the pilot's bar
			Vec3 c = position();
			float k = (t - PART_ARRIVE) / (float) (launch - PART_ARRIVE);
			if (t % 4 == 0) {
				for (int i = 0; i < 8; i++) {
					double a = i * Math.PI / 4 + t * 0.1;
					level.sendParticles(ParticleTypes.END_ROD, c.x + Math.cos(a) * 1.0, c.y + 0.2 + 3.0 * k, c.z + Math.sin(a) * 1.0, 1, 0, 0, 0, 0);
				}
			}
			if ((t - PART_ARRIVE) % 20 == 0) {
				int secs = (launch - t + 19) / 20;
				IronManSounds.playAt(level, c.x, c.y + 1.5, c.z, IronManSounds.REPULSOR_CHARGE, 0.8f, 0.6f + 0.25f * k);
				owner.displayClientMessage(Component.translatable("message.projecthero.ironman.hb_pod.countdown",
						Component.translatable("hud.projecthero.ironman.hb_piece." + HulkbusterParts.pieceName(part)), secs).withStyle(ChatFormatting.AQUA), true);
			}
		}
		if (!repair && t == launch) {
			// replace the "1 s" countdown on the action bar (it would otherwise linger ~3 s while vanilla fades it)
			owner.displayClientMessage(Component.translatable("message.projecthero.ironman.hb_pod.launched",
					Component.translatable("hud.projecthero.ironman.hb_piece." + HulkbusterParts.pieceName(part))).withStyle(ChatFormatting.AQUA), true);
		}
		// (v0.17.7 (user): the old piece is ejected 2.5 s after the call by the Uplink itself -- even if this pod is shot down)
		// (v0.18.11: his dock clip clamps on its tick 24: with a limb that is the tick the limb rams home)
		if (!repair && t == launch + com.projecthero.mod.ironman.HulkbusterCallSchedule.LIMB_LOCK - 24) {
			com.projecthero.mod.ironman.IronManAbilityFx.play(owner, com.projecthero.mod.ironman.IronManAbilityFx.HBM_DOCK, com.projecthero.mod.ironman.IronManAbilityFx.HBM_DOCK_TICKS);
		}
		if (t >= com.projecthero.mod.ironman.HulkbusterCallSchedule.partDone(part)) {
			HulkbusterParts.restore(owner, part);
			HulkbusterParts.spendPodCharge(owner.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST), level.getGameTime());
			entityData.set(DONE, true);
			Vec3 c = HulkbusterParts.partPos(owner, HulkbusterParts.partOf(part));
			if (!repair) {
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 20, 0.4, 0.4, 0.4, 0.15);
			}
			IronManSounds.playAt(level, c.x, c.y, c.z, IronManSounds.POWER_UP, 0.8f, 1.1f);
			owner.displayClientMessage(Component.translatable("message.projecthero.ironman.hb_pod." + (repair ? "part_repaired" : "part_docked"),
					Component.translatable("hud.projecthero.ironman.hb_piece." + HulkbusterParts.pieceName(part))).withStyle(ChatFormatting.GREEN), true);
		}
	}

	/** Gametests: run a part pod to its dock now. */
	public void finishPartForTests() {
		if (level() instanceof ServerLevel level && mode() == MODE_PART) {
			entityData.set(START, level.getGameTime() - com.projecthero.mod.ironman.HulkbusterCallSchedule.partDone(part()));
			tickPart(level, (int) age(0f));
		}
	}

	// ---------------- REPAIR

	private Entity target(ServerLevel level) {
		if (targetUuid == null) {
			return null;
		}
		Entity e = level.getEntity(targetUuid);
		if (e instanceof ServerPlayer sp) {
			return HulkbusterParts.wearing(sp) && sp.isAlive() ? sp : null;
		}
		return e instanceof IronManSentryEntity s && !s.isRemoved() && s.hulkbuster() && s.pieceCount() > 0 ? s : null;
	}

	private void tickRepair(ServerLevel level, float age) {
		if (done() || age < ARRIVE_TICKS) {
			return;
		}
		Entity target = target(level);
		if (target == null || rawStart == null || integrityStart < 0f) {
			finishRepair(level, null, false); // the suit is gone (taken off, folded away): it leaves with what it did
			return;
		}
		int n = plates();
		float max = IronManEnergy.maxIntegrity(HulkbusterParts.SUIT_ID);
		// the integrity climbs with the plates that are welded; a broken part works again once all of its own are on
		float total = 0f;
		int unfinished = 0;
		for (int j = 0; j < n; j++) {
			float w = weld(j, age);
			total += w;
			if (w < 1f) {
				unfinished |= 1 << plateTarget(j);
			}
		}
		apply(target, integrityStart + (max - integrityStart) * (total / Math.max(1, n)), unfinished);
		// plate landings: a clang, a burst of sparks at the part
		for (int j = 0; j < n; j++) {
			int land = Math.round(plateLaunch(j) + PLATE_FLIGHT);
			int launch = Math.round(plateLaunch(j));
			if ((int) age == launch) {
				Vec3 p = podAt(age);
				level.playSound(null, p.x, p.y, p.z, SoundEvents.DISPENSER_LAUNCH, SoundSource.NEUTRAL, 0.8f, 0.7f);
			}
			if ((int) age == land) {
				Vec3 at = partPos(target, plateTarget(j));
				level.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.45f, 1.3f);
				IronManSounds.playAt(level, at.x, at.y, at.z, IronManSounds.CLAMP, 0.8f, 1.1f);
			}
			if ((int) age > land && (int) age < land + plateInterval() && ((int) age - land) % 6 == 0) {
				Vec3 at = partPos(target, plateTarget(j));
				level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.15f, 1.9f);
			}
		}
		if (age >= ARRIVE_TICKS + REPAIR_TICKS) {
			finishRepair(level, target, true);
		}
	}

	/** {@code unfinished}: the parts still being plated (a bit each); a broken one that isn't works again. */
	private static void apply(Entity target, float integrity, int unfinished) {
		net.minecraft.world.item.ItemStack chest = target instanceof ServerPlayer sp ? sp.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST)
				: target instanceof IronManSentryEntity s ? s.stack(1) : net.minecraft.world.item.ItemStack.EMPTY;
		int broken = HulkbusterParts.brokenPieces(chest), left = broken & unfinished;
		if (left != broken) {
			net.minecraft.world.item.ItemStack mended = chest.copy();
			HulkbusterParts.setPieces(mended, left, HulkbusterParts.missingPieces(chest) & left);
			if (target instanceof ServerPlayer sp) {
				sp.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, mended);
			} else if (target instanceof IronManSentryEntity s) {
				s.setStack(1, mended);
			}
		}
		if (target instanceof ServerPlayer sp) {
			IronManEnergy.setIntegrity(sp, HulkbusterParts.SUIT_ID, integrity);
		} else if (target instanceof IronManSentryEntity s) {
			s.setIntegrity(integrity);
		}
	}

	private void finishRepair(ServerLevel level, Entity target, boolean whole) {
		entityData.set(DONE, true);
		if (target != null && whole) {
			apply(target, IronManEnergy.maxIntegrity(HulkbusterParts.SUIT_ID), 0);
			if (target instanceof IronManSentryEntity s) {
				s.rebootNow();
			}
			Vec3 c = target.position().add(0, 1.5, 0);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 30, 0.6, 1.0, 0.6, 0.15);
			IronManSounds.playAt(level, c.x, c.y, c.z, IronManSounds.POWER_UP, 1.0f, 1.0f);
			ServerPlayer owner = owner(level);
			if (owner != null) {
				owner.displayClientMessage(Component.translatable("message.projecthero.ironman.hb_pod.repaired").withStyle(ChatFormatting.GREEN),
						true);
			}
		}
		// jump the clock to the departure (it was mid-weld if the suit went away)
		long start = level.getGameTime() - departAt();
		if (start > entityData.get(START)) {
			entityData.set(START, start);
		}
	}

	/** A rough position of {@code part} on a worn suit / a Sentry (server sounds, tests). */
	public static Vec3 partPos(Entity target, int part) {
		if (target instanceof Player p) {
			return HulkbusterParts.partPos(p, part);
		}
		double h = 3.0;
		double yaw = Math.toRadians(target.getYRot());
		Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
		return switch (part) {
			case HulkbusterParts.HEAD -> target.position().add(0, h * 0.9, 0);
			case HulkbusterParts.LARM -> target.position().add(right.scale(-0.75)).add(0, h * 0.6, 0);
			case HulkbusterParts.RARM -> target.position().add(right.scale(0.75)).add(0, h * 0.6, 0);
			case HulkbusterParts.LLEG -> target.position().add(right.scale(-0.3)).add(0, h * 0.2, 0);
			case HulkbusterParts.RLEG -> target.position().add(right.scale(0.3)).add(0, h * 0.2, 0);
			default -> target.position().add(0, h * 0.62, 0);
		};
	}

	// ---------------- BUILD

	private void tickWorkshop() {
		Vec3 h = hold();
		setPos(h.x, h.y, h.z);
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		if (loadedAge >= 0) {
			discard(); // cut off by the save: what is still aboard goes back to orbit (remove), what was worn is worn
			return;
		}
		WorkshopClip.Track track = track();
		float t = clip(level.getGameTime());
		if (!released) {
			// anywhere on the server (a portal half-way ends it where they went; a logout ends it first, completeFor)
			ServerPlayer p = ownerId == null ? null : level.getServer().getPlayerList().getPlayer(ownerId);
			if (p == null) {
				p = owner(level);
			}
			if (p == null || !p.isAlive() || p.isSpectator()) {
				returnToOrbit(level); // died (or gone): v0.16.7 (user) what is still aboard goes back up -- never lost
				entityData.set(DONE, true);
				release(p);
			} else if (p.level() != level || p.position().distanceTo(h) > CARRIED_OFF
					|| !goingOn() && !done() && !IronManArmor.wearingFullSuit(p, HulkbusterParts.SUIT_ID)) {
				finishNow(level, p);
			} else {
				holdPilot(level, p, h);
				if (!done() && (goingOn() ? t >= track.eyes : t <= track.visor)) {
					handOver(level, p);
				}
				if (!WorkshopTime.held(t, goingOn(), track)) {
					release(p);
				}
			}
			t = clip(level.getGameTime());
		}
		if (released && (WorkshopTime.over(t, goingOn(), track) || !track.pod())) {
			discard();
		}
	}

	/** The pilot stands (or hangs) still in the pod's arms; nothing can make them fall. */
	private void holdPilot(ServerLevel level, ServerPlayer p, Vec3 h) {
		p.setDeltaMovement(Vec3.ZERO);
		p.resetFallDistance();
		p.setSprinting(false);
		if (p.connection != null) {
			((com.projecthero.mod.mixin.FloatingTicksAccessor) p.connection).projecthero$setFloatingTicks(0); // held up: no cheater
			if (p.position().distanceTo(h) > 0.35) {
				p.connection.teleport(h.x, h.y, h.z, p.getYRot(), p.getXRot());
			}
		}
		if (!rushed() && level.getGameTime() % 10 == 0 && inDanger(p)) {
			entityData.set(RUSHED, level.getGameTime());
		}
	}

	/** The one moment the four pieces change hands: onto the pilot, or off them and up to orbit. */
	private void handOver(ServerLevel level, ServerPlayer p) {
		if (done()) {
			return;
		}
		entityData.set(DONE, true);
		if (goingOn()) {
			putOn(p);
		} else {
			takeOff(level, p);
		}
	}

	private void putOn(ServerPlayer p) {
		HulkbusterInnerSuit.stash(p); // whatever they wear stays on underneath
		float integrity = -1f;
		float energy = IronManEnergy.capacity(HulkbusterParts.SUIT_ID);
		for (int i = 0; i < 4; i++) {
			ItemStack s = pieces[i];
			pieces[i] = ItemStack.EMPTY;
			if (s.isEmpty()) {
				continue;
			}
			integrity = integrity < 0f ? IronManEnergy.stackIntegrity(s, HulkbusterParts.SUIT_ID)
					: Math.min(integrity, IronManEnergy.stackIntegrity(s, HulkbusterParts.SUIT_ID));
			energy = Math.min(energy, IronManEnergy.stackEnergy(s, HulkbusterParts.SUIT_ID));
			if (!IronManSuitUpManager.wearClosed(p, s)) {
				IronManSuitUpManager.giveBack(p, s);
			}
		}
		if (integrity >= 0f) {
			IronManEnergy.setIntegrity(p, HulkbusterParts.SUIT_ID, integrity);
			IronManEnergy.setEnergy(p, HulkbusterParts.SUIT_ID, energy);
		}
		p.inventoryMenu.broadcastChanges();
	}

	private void takeOff(ServerLevel level, ServerPlayer p) {
		if (!IronManArmor.wearingFullSuit(p, HulkbusterParts.SUIT_ID)) {
			return; // something else took a piece off meanwhile: what is left is simply worn
		}
		float integrity = IronManEnergy.integrity(p, HulkbusterParts.SUIT_ID), energy = IronManEnergy.energy(p, HulkbusterParts.SUIT_ID);
		List<ItemStack> worn = new ArrayList<>();
		for (net.minecraft.world.entity.EquipmentSlot slot : new net.minecraft.world.entity.EquipmentSlot[] { net.minecraft.world.entity.EquipmentSlot.HEAD,
				net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET }) {
			ItemStack s = p.getItemBySlot(slot).copy();
			IronManEnergy.stampStack(s, energy, integrity);
			worn.add(s);
			p.setItemSlot(slot, ItemStack.EMPTY);
		}
		TonyStark.setActiveSuit(p, "");
		com.projecthero.mod.ironman.crate.HulkbusterCrate.toOrbit(level, p, worn, integrity, p.position());
		HulkbusterInnerSuit.restore(p); // back in what they wore underneath, already while the plates come off
		p.inventoryMenu.broadcastChanges();
	}

	/** Let the pilot go ({@code p} may be gone). */
	private void release(ServerPlayer p) {
		released = true;
		if (ownerId != null) {
			BUILDING.remove(ownerId);
		}
		if (p == null || !p.isAlive()) {
			return;
		}
		p.resetFallDistance();
		if (goingOn() && IronManArmor.wearingFullSuit(p, HulkbusterParts.SUIT_ID)) {
			if (wasFlying && p.level() == level() && !p.onGround()) {
				IronManFlight.setFlying(p, true);
			}
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.hb_pod.build_done").withStyle(ChatFormatting.AQUA), true);
		}
	}

	/** Cut short: the pieces change hands now, the pilot is free and the pod leaves. */
	private void finishNow(ServerLevel level, ServerPlayer p) {
		handOver(level, p);
		if (released) {
			return;
		}
		release(p);
		// the clip jumps on to where the pod shuts and leaves
		WorkshopClip.Track track = track();
		float left = goingOn() ? track.end : track.length - WorkshopTime.releaseAt(false, track);
		long start = level.getGameTime() - (long) Math.ceil(goingOn() ? left : left / WorkshopTime.DOWN_RATE);
		entityData.set(RUSHED, 0L);
		entityData.set(START, start);
	}

	/** Gametests: end a suit-up or take-off now. */
	public void finishBuild(ServerLevel level, ServerPlayer p) {
		finishNow(level, p);
	}

	/** The logout / dimension-change hooks (idempotent). */
	private static boolean hooked;

	public static void initialize() {
		if (hooked) {
			return;
		}
		hooked = true;
		net.minecraft.Util.backgroundExecutor().execute(WorkshopClip::get); // read before anybody needs it, off the game's own thread
		net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			ServerPlayer p = handler.getPlayer();
			if (!server.isStopped()) {
				server.execute(() -> loggedOut(server, p)); // (the event can come on the network's own thread, in the middle of a hand-over)
			}
		});
	}

	/** On the server's own thread. Too late (they are saved and gone): the pod finds nobody and takes what is still aboard back to orbit. */
	private static void loggedOut(net.minecraft.server.MinecraftServer server, ServerPlayer p) {
		if (server.getPlayerList().getPlayer(p.getUUID()) == p) {
			completeFor(p);
		}
	}

	/** Logout / server stop half-way: it ends now -- the suit is on, or in orbit. */
	public static void completeFor(ServerPlayer p) {
		if (!building(p)) {
			return;
		}
		for (HulkbusterPodEntity pod : p.serverLevel().getEntities(IronManEntityTypes.HULKBUSTER_POD,
				e -> !e.isRemoved() && e.workshop() && p.getUUID().equals(e.ownerId))) {
			pod.finishNow(p.serverLevel(), p);
		}
		BUILDING.remove(p.getUUID());
	}

	@Override
	protected boolean canAddPassenger(Entity passenger) {
		return false;
	}

	// ======================================================================== misc

	@Override
	public AABB getBoundingBoxForCulling() {
		return getBoundingBox().inflate(workshop() ? 28.0 : 14.0);
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double d) {
		return d < 256 * 256;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean fireImmune() {
		return true;
	}

	@Override
	public boolean canChangeDimensions(Level from, Level to) {
		return false;
	}

	/**
	 * v0.16.7 (user) "its only supposed to happen when the suit gets called over and builds itself onto the player while
	 * the player is wearing another iron man armour": does a pod build onto {@code p} play the gantry-style per-texel
	 * build-on? Only over another Iron Man suit (any Iron Man piece worn that isn't the Hulkbuster). A bare player gets the
	 * pieces flying on whole; stepping into the Sentry / crate is never a pod build, so it never builds on at all.
	 */
	public static boolean buildsOnOverArmour(net.minecraft.world.entity.player.Player p) {
		for (net.minecraft.world.entity.EquipmentSlot slot : new net.minecraft.world.entity.EquipmentSlot[] {
				net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST,
				net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET }) {
			if (p.getItemBySlot(slot).getItem() instanceof IronManArmorItem a
					&& !com.projecthero.mod.ironman.crate.HulkbusterCrate.SUIT_ID.equals(a.suitId())) {
				return true;
			}
		}
		return false;
	}

	/** v0.16.7 (user): a build cut short -- the pieces still aboard go back into their orbit slot (or a new one), as they are. */
	private void returnToOrbit(ServerLevel level) {
		java.util.List<ItemStack> aboard = new java.util.ArrayList<>();
		for (int i = 0; i < 4; i++) {
			if (!pieces[i].isEmpty()) {
				aboard.add(pieces[i]);
				pieces[i] = ItemStack.EMPTY;
			}
		}
		if (aboard.isEmpty()) {
			return;
		}
		float integrity = com.projecthero.mod.ironman.IronManEnergy.stackIntegrity(aboard.get(0),
				com.projecthero.mod.ironman.crate.HulkbusterCrate.SUIT_ID);
		for (ItemStack s : aboard) {
			integrity = Math.min(integrity, com.projecthero.mod.ironman.IronManEnergy.stackIntegrity(s,
					com.projecthero.mod.ironman.crate.HulkbusterCrate.SUIT_ID));
		}
		com.projecthero.mod.ironman.crate.HulkbusterCrate.toOrbit(level, null, ownerId, aboard, integrity, position());
	}

	/** v0.16.7 (user): the orbit slot of the suit this pod still carries (a build on its way), or null. */
	public UUID carriedLink() {
		for (ItemStack s : pieces) {
			UUID id = s.isEmpty() ? null : com.projecthero.mod.ironman.crate.HulkbusterOrbit.linkOf(s);
			if (id != null) {
				return id;
			}
		}
		return null;
	}

	@Override
	public void remove(RemovalReason reason) {
		if (!level().isClientSide() && reason.shouldDestroy()) {
			// never strand a build: v0.16.7 (user) what is still aboard goes back up to orbit
			returnToOrbit((ServerLevel) level());
			if (ownerId != null && workshop() && !released) {
				BUILDING.remove(ownerId);
			}
		}
		super.remove(reason);
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
		entityData.set(MODE, tag.getByte("Mode"));
		if (tag.hasUUID("Owner")) {
			ownerId = tag.getUUID("Owner");
		}
		if (tag.hasUUID("Target")) {
			targetUuid = tag.getUUID("Target");
		}
		loadedAge = tag.getLong("Age");
		entityData.set(DONE, tag.getBoolean("Done"));
		entityData.set(PLAN, tag.getInt("Plan"));
		entityData.set(BUILD_YAW, tag.getFloat("Yaw"));
		for (String k : new String[] { "Anchor", "From", "Hold" }) {
			ListTag l = tag.getList(k, Tag.TAG_FLOAT);
			if (l.size() == 3) {
				Vector3f v = new Vector3f(l.getFloat(0), l.getFloat(1), l.getFloat(2));
				entityData.set(k.equals("Anchor") ? ANCHOR : k.equals("From") ? FROM : HOLD, v);
			}
		}
		integrityStart = tag.contains("IntegrityStart") ? tag.getFloat("IntegrityStart") : -1f;
		if (tag.contains("RawStart")) {
			ListTag l = tag.getList("RawStart", Tag.TAG_FLOAT);
			rawStart = new float[HulkbusterParts.COUNT];
			for (int i = 0; i < Math.min(l.size(), HulkbusterParts.COUNT); i++) {
				rawStart[i] = l.getFloat(i);
			}
		}
		ListTag items = tag.getList("Pieces", Tag.TAG_COMPOUND);
		for (int i = 0; i < Math.min(4, items.size()); i++) {
			pieces[i] = ItemStack.parseOptional(registryAccess(), items.getCompound(i));
		}
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
		tag.putByte("Mode", entityData.get(MODE));
		if (ownerId != null) {
			tag.putUUID("Owner", ownerId);
		}
		if (targetUuid != null) {
			tag.putUUID("Target", targetUuid);
		}
		tag.putLong("Age", (long) age(0f));
		tag.putBoolean("Done", done());
		tag.putInt("Plan", entityData.get(PLAN));
		tag.putFloat("Yaw", buildYaw());
		for (String k : new String[] { "Anchor", "From", "Hold" }) {
			Vector3f v = entityData.get(k.equals("Anchor") ? ANCHOR : k.equals("From") ? FROM : HOLD);
			ListTag l = new ListTag();
			l.add(net.minecraft.nbt.FloatTag.valueOf(v.x));
			l.add(net.minecraft.nbt.FloatTag.valueOf(v.y));
			l.add(net.minecraft.nbt.FloatTag.valueOf(v.z));
			tag.put(k, l);
		}
		if (integrityStart >= 0f) {
			tag.putFloat("IntegrityStart", integrityStart);
		}
		if (rawStart != null) {
			ListTag l = new ListTag();
			for (float f : rawStart) {
				l.add(net.minecraft.nbt.FloatTag.valueOf(f));
			}
			tag.put("RawStart", l);
		}
		ListTag items = new ListTag();
		for (ItemStack s : pieces) {
			items.add(s.isEmpty() ? new CompoundTag() : s.save(registryAccess()));
		}
		tag.put("Pieces", items);
	}

	// ======================================================================== GeckoLib

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<>(this, "main", 3, state -> {
			float a = age(state.getPartialTick());
			if (a >= arriveTicks() - 4 && a < departAt()) {
				return state.setAndContinue(OPEN);
			}
			if (a >= departAt()) {
				return state.setAndContinue(CLOSE);
			}
			return state.setAndContinue(FLY);
		}));
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return cache;
	}

	/** Unused helper kept for symmetry with the crate (the build's pieces are drawn by the client). */
	public List<ItemStack> piecesForTests() {
		List<ItemStack> out = new ArrayList<>();
		for (ItemStack s : pieces) {
			if (!s.isEmpty()) {
				out.add(s);
			}
		}
		return out;
	}

	public UUID ownerUuid() {
		return ownerId;
	}

	public Optional<UUID> owner() {
		return Optional.ofNullable(ownerId);
	}

	static boolean isTony(ServerPlayer p) {
		return TonyStark.hasPower(p);
	}
}
