package com.projecthero.mod.ironman.entity;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManDamage;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManFlight;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.IronManSuitUpSounds;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuitUpManager;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.network.IronManBeamPayload;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.15.9 Sentry Mode (the Mark 8's C, {@link com.projecthero.mod.ironman.ability.IronManMark8#SENTRY}): the empty suit
 * standing on its own. Generic over any full Iron Man suit -- it carries whatever four pieces it was deployed from.
 *
 * <h2>Where the suit lives</h2>
 * The four real armour stacks leave the owner's armour slots and live <b>only</b> in this entity (with the suit's energy
 * and integrity), saved with it. They leave it in exactly three ways: closing around the owner again ({@link #equipOnto}),
 * {@code /kill} or falling out of the world without an owner around (dropped / docked as stamped stacks). Integrity
 * reaching zero never destroys the suit: it powers down where it stands and can still be stepped into.
 *
 * <h2>Using it</h2>
 * <ul>
 *   <li><b>Deploy</b> ({@link #deploy}): the back opens, the owner steps out ~1 block forward, the back closes.</li>
 *   <li><b>Right-click</b> (owner only): open the back / close it again.</li>
 *   <li><b>Sneak + right-click on the open suit</b>: step in -- you are walked into it over {@link #STEP_TICKS} ticks
 *       (input locked, unhurtable), turned to its facing, and the back closes around you, equipping it.</li>
 *   <li><b>Sneak + right-click on the closed suit</b>: cycle the mode {@link #REGULAR} <-> {@link #DEFENSIVE}; held for a second
 *       it powers the suit down, or wakes it ({@link SentryPower}).</li>
 * </ul>
 * Hits on it take integrity 1:1 with the damage and it never repairs itself.
 * Regular stands idle. Defensive walks after the owner (flies when far / blocked), lights up the area and shoots repulsors at the threats around
 * the owner -- whoever hurt the owner most recently first, then the {@link HeroTargets#isHostile hostile} closest to the
 * owner -- or punches one that is right next to it; every shot costs the suit's energy and at zero energy it just stands
 * there. In Defensive mode it flies to the owner and closes around them when they drop to 4 hearts or less.
 *
 * <p>The light is one vanilla {@code minecraft:light} block at the suit's chest, moved with it and removed when it
 * moves, powers down, switches to Regular or is removed for good; its position is saved so a reload can clean it up.
 *
 * <h2>v0.15.15 (user requests)</h2>
 * <ul>
 *   <li>Only the <b>back</b> opens (two panels hinged at the sides of the back, like doors); the front stays whole.</li>
 *   <li>Deploy: the back opens, the owner <b>walks backwards</b> out of it (moved by velocity, so the client plays its
 *       own walk cycle and the body is locked to the suit's facing), then it closes.</li>
 *   <li>Step-in: the owner is walked round to the spot behind the suit, turned to its facing, and walks into the open
 *       back with arms a little out -- the same arms-out pose the open suit holds -- so it closes on the right parts.</li>
 *   <li>It walks with a real walk cycle (the client now interpolates the entity, so it sees the motion) and takes
 *       off in the Iron Man flight pose to catch up -- far behind, a big height gap, a gap in the ground, stuck --
 *       landing near its owner and walking again.</li>
 *   <li>No mode costs anything by itself, only shots and flying do ({@link SentryPower}); at zero it drops to Regular and stands dark.</li>
 *   <li>Auto-defend: the owner hurt by a mob or player -> Defensive; {@value #CALM_TICKS} ticks with no hits and no
 *       hostile within {@value #CALM_RADIUS} blocks -> back to the mode it was in.</li>
 *   <li>{@link #flyIn}: a Mark 8 call arrives whole as one flying sentry that lands 2 blocks in front of its owner,
 *       facing them, closed, in Regular ({@link #PHASE_ARRIVE}).</li>
 *   <li>{@link #sendHome}: send-home on the worn Mark 8 -- deploy, step out, close, then fly to the platform
 *       ({@link #PHASE_HOME}; the part-courier rules: unreachable / unloaded dock -> climb and the return queue).</li>
 * </ul>
 *
 * <h2>v0.18.11 (user: "change how the player enters and exits the suit in sentry mode ... according to whats in the video")</h2>
 * Every suit but the Hulkbuster (which keeps its climb) opens at the <b>front</b>, plate by plate ({@link SentryPlates}):
 * <ul>
 *   <li>Out: the faceplate lifts, the front opens, the owner walks FORWARD out of it, and it seals itself behind them
 *       ({@link #tickSealing}), eyes lighting, a palm coming up on guard.</li>
 *   <li>In: the owner stands in front of it, turns round ({@link #STEP_TURN_TICKS}) and steps BACKWARDS in, arms going into
 *       the suit's arms; arms, legs, chest and helmet close round them and the faceplate drops last.</li>
 *   <li>In from behind ({@link #back}): an owner who right-clicks it standing at its BACK walks forward into it through its back,
 *       which opens on the same clock and seals at the nape last ({@link #sideFor}); the faceplate never moves.</li>
 *   <li>A called suit and a rescue land BEHIND the owner, facing their way, already opening.</li>
 *   <li>No room in front (a wall, a drop): the suit turns on the spot to the nearest side with room first
 *       ({@link #turnToRoom}).</li>
 * </ul>
 */
public class IronManSentryEntity extends Entity {
	// ---- modes (cycle order) ----
	public static final int REGULAR = 0;
	public static final int DEFENSIVE = 1;
	public static final int MODE_COUNT = 2;
	/** Follow, which there is no more (user, v0.18.11): old saves that have it guard their owner instead. */
	private static final int OLD_FOLLOW = 2;

	// ---- phases (server) ----
	public static final int PHASE_IDLE = 0;
	public static final int PHASE_EJECT = 1;
	public static final int PHASE_WRAP = 2;
	public static final int PHASE_RESCUE = 3;
	public static final int PHASE_STEP_IN = 4;
	/** v0.15.15: a Mark 8 call flying in whole, landing in front of its owner. */
	public static final int PHASE_ARRIVE = 5;
	/** v0.15.15: send-home -- flying back to its Suit Platform. */
	public static final int PHASE_HOME = 6;
	/** v0.18.11: diving after its falling owner and closing round them in the air ({@link SentryCatch}). */
	public static final int PHASE_CATCH = 7;
	/** v0.18.11: sent to a squad mate ({@link SentryLend}): over to them, round them, off them, back. */
	public static final int PHASE_LEND = 8;
	/** v0.18.11: beside its owner, wherever they are going, and on to them ({@link SentryFlyOn}). */
	public static final int PHASE_FLY_ON = 10;
	/** v0.18.11 (user): the Mk XIII on its way to its owner through dimensions ({@link SentryCross}). */
	public static final int PHASE_CROSS = 11;
	/** v0.18.11 (user): coming off its owner, who changes into another suit; then it flies home. */
	public static final int PHASE_SLIP = 12;
	/** v0.18.11 (user): out of power or destroyed at a House Party, and down ({@link SentryFall}). */
	public static final int PHASE_DOWN = 13;
	private SentryCross cross;
	/** It has come through and is on the last stretch. */
	private boolean fromAfar;
	/** Its trip was broken off somewhere in the air: down to a place to stand first. */
	private boolean settling;
	private int settleTicks;
	private Vec3 settleAt;

	// ---- v0.15.15: who is being walked out of / into the suit (synced for the player's pose and body lock) ----
	public static final int STEP_NONE = 0;
	/** Walking forward out of the open front (v0.18.11). */
	public static final int STEP_OUT = 1;
	/** Walking round to the spot in front of the suit (the Hulkbuster: behind it), free body. */
	public static final int STEP_APPROACH = 2;
	/** In front of the open suit: turning their back to it, then stepping backwards in (v0.18.11). */
	public static final int STEP_IN = 3;
	/** Standing in it while it closes. */
	public static final int STEP_WRAP = 4;
	/** v0.16.7 (user): climbing up and out of a Hulkbuster's open back ({@link HulkbusterClimb#out}), riding the suit. */
	public static final int STEP_CLIMB_OUT = 5;
	/** v0.16.7 (user): climbing up into a Hulkbuster's open back ({@link HulkbusterClimb#in}), riding the suit. */
	public static final int STEP_CLIMB_IN = 6;
	/** v0.18.11 mid-air catch: the suit is diving after them ({@link #catchTicks} long), their body their own... */
	public static final int STEP_DIVE = 7;
	/** ...and closing round them as they both fall. */
	public static final int STEP_CATCH = 8;
	/** v0.18.11: shut round a squad mate, who moves about freely in it; drawn on them, not here. */
	public static final int STEP_LENT = 9;
	/** v0.18.11: just blown open by a suit that broke ({@link #wreck}): the front plates go in order, three times as fast. Nobody is held. */
	public static final int STEP_BLOWN = 10;
	private static final int BLOWN_TICKS = 16;
	/** v0.18.11: rebuilding itself plate by plate as armour on a dog ({@link SentryPet}, {@link PetPlates}); the dog is the stepper... */
	public static final int STEP_PET_ON = 11;
	/** ...worn by it, nothing of the standing suit left... */
	public static final int STEP_PET = 12;
	/** ...and coming off it again. */
	public static final int STEP_PET_OFF = 13;
	/** v0.18.11: in twelve parts on the way to somebody ({@link LentParts}). */
	public static final int STEP_PARTS = 14;
	/** v0.18.11: in twelve parts on the way home, onto its own place. */
	public static final int STEP_PARTS_BACK = 15;
	/** v0.18.11: building an arm off the dog and pulling itself up on it ({@link PetClimb}); quick when its owner wants it on. */
	public static final int STEP_PET_RISE = 16, STEP_PET_RISE_QUICK = 17;
	/** v0.18.11 ({@link SentryFlyOn}): flying level with somebody who goes on as they were, opening, and on to them... */
	public static final int STEP_FLY_ON = 20;
	/** ...closing round them as they move... */
	public static final int STEP_ROUND = 21;
	/** ...or opening and slipping off an owner who sends it to somebody. None of the three holds, turns or slows anybody. */
	public static final int STEP_SLIP_OFF = 22;
	/** v0.18.11: coming down on a pet from above ({@link PetAbove}), and called back half way: the same backwards (its own stepper once the pet is gone). */
	public static final int STEP_PET_ABOVE = 18, STEP_PET_ABOVE_OFF = 19;

	/**
	 * v0.16.7 (user) Hulkbuster fixes: a wrecked Hulkbuster (its integrity ran out while worn and it threw its pilot out,
	 * {@link #wreck}) stays down this long -- no stepping in -- before it reboots, standing, at 0 integrity (the Replacement
	 * Pod or a Suit Platform repairs it, as before).
	 */
	public static final int WRECK_COOLDOWN_TICKS = 60 * 20;

	/**
	 * Owners being walked into / closed into their suit right now: nothing hurts them meanwhile (as during a suit-up).
	 * Static scratch state -- cleared on server stop through {@code ServerStateReset}.
	 */
	private static final java.util.Set<UUID> STEPPING = java.util.concurrent.ConcurrentHashMap.newKeySet();

	/** True while {@code player} is being walked into / closed into a Sentry Mode suit (damage immunity). */
	public static boolean steppingIn(Player player) {
		return STEPPING.contains(player.getUUID());
	}

	/** {@code ServerStateReset}. */
	public static void clearSessionState() {
		STEPPING.clear();
	}

	/** Indices of the carried stacks: helmet, chestplate, leggings, boots. */
	public static final ArmorItem.Type[] TYPES = {
			ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS };
	public static final EquipmentSlot[] SLOTS = {
			EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };

	// ---- tuning ----
	/** Deploy: the front opens (owner held inside) until this tick, then they start walking forward out of it... */
	public static final int EJECT_PUSH_TICK = 11;
	/** ...over this many ticks... */
	public static final int STEP_OUT_TICKS = 22;
	/** ...this far (blocks)... */
	public static final double STEP_OUT_DIST = 1.3;
	/** ...it starts to shut itself while they are still walking... */
	public static final int EJECT_SHUT_TICK = 25;
	/** ...and they are clear of it, and let go, at this one. */
	public static final int EJECT_CLOSE_TICK = EJECT_PUSH_TICK + STEP_OUT_TICKS + 2;
	/** Wrap-on: the owner is held inside the open suit; it shuts at this tick... */
	public static final int WRAP_CLOSE_TICK = 4;
	/** ...and the pieces are on at this one. */
	public static final int WRAP_DONE_TICK = 14;
	/** v0.18.11: the front starts to close round the owner at this tick of the wrap... */
	public static final int FRONT_CLOSE_TICK = 2;
	/** ...and the pieces are on once the faceplate is down. */
	public static final int FRONT_DONE_TICK = FRONT_CLOSE_TICK + SentryPlates.CLOSE_TICKS + 1;
	/** v0.18.11 step-in: turning their back to the open suit takes this long... */
	public static final int STEP_TURN_TICKS = 6;
	/** ...then they step backwards into it over this many ticks. */
	public static final int STEP_TICKS = 16;
	/** Step-in: the spot in front of the suit the owner is walked to first (blocks). */
	public static final double STEP_FRONT = 1.3;
	/** Step-in: the walk round to that spot gives up (and places them there) after this long. */
	public static final int STEP_APPROACH_MAX = 40;
	/** Owner walking speed while being walked round / into / out of the suit (blocks a tick). */
	public static final double STEP_WALK_SPEED = 0.2;
	/** An owner this far off where the walk-in / walk-out wants them is put there (blocked, or a client that lags). */
	public static final double STEP_SNAP = 0.8;
	/** Step-in only starts from within this distance of the suit. */
	public static final double STEP_REACH = 5.0;
	/** A Defensive rescue lands this far BEHIND its owner, facing their way, already opening (v0.18.11); a called suit: {@link SentryCallSide}. */
	public static final double LAND_BEHIND = 1.3;
	/** v0.15.15 auto-defend: the owner must be within this range of the suit for a hit on them to count. */
	public static final double AUTO_DEFEND_RANGE = 64.0;
	/** v0.15.15 auto-defend: combat is over after this long with no hit on the owner... */
	public static final int CALM_TICKS = 100;
	/** ...and no hostile within this radius of them. */
	public static final double CALM_RADIUS = 16.0;
	/** v0.15.15: a called Mark 8 lands this far in front of its owner. */
	public static final double ARRIVE_FRONT = 2.0;
	/** v0.16.7: the straight-down orbital drop (when the 10-22 block ring has no sight line) starts up to this high. */
	public static final double OVERHEAD_UP = 14.0;
	/** v0.15.15: an arriving suit that hasn't landed after this long (stuck in a cave, say) is set down on the spot. */
	public static final int ARRIVE_TIMEOUT = 400;
	/** v0.15.15 send-home: stands this long once closed, then takes off. */
	public static final int HOME_HOLD_TICKS = SentryPlates.CLOSE_TICKS + 3;
	/** v0.15.15 send-home: an unreachable dock -- climbs this high, then goes on the return queue. */
	public static final double HOME_SKY_CLIMB = 40.0;
	private static final int HOME_MAX_FLIGHT = 1200;
	/** Defensive: closes around the owner at or below this health (4 hearts). */
	public static final float RESCUE_HEALTH = 8.0f;
	/** Defensive: only comes to the rescue from within this range. */
	public static final double RESCUE_RANGE = 64.0;
	/** Rescue flight gives up after this long. */
	public static final int RESCUE_TIMEOUT = 200;
	/** Defensive: threats are looked for within this radius of the owner... */
	public static final double DEFEND_RADIUS = 20.0;
	/** ...and must be within this range of the suit to be engaged. */
	public static final double ENGAGE_RANGE = 28.0;
	/** A target this close is punched instead of shot. */
	public static final double MELEE_RANGE = 2.4;
	/** Shots are never closer together than this, whatever the suit's own repulsor tap cooldown is. */
	public static final int MIN_SHOT_COOLDOWN = 20;
	public static final float PUNCH_ENERGY = 3.0f;
	public static final int PUNCH_COOLDOWN = 15;
	/** Follow / Defensive: farther than this from the owner and the suit teleports beside them (like a pet). */
	public static final double TELEPORT_RANGE = 48.0;
	/** A suit called into the squad obeys from this near its commander. */
	private static final double JOINED = 30.0;
	/** Follow / Defensive: farther than this and it flies instead of walking. */
	public static final double FLY_RANGE = 12.0;
	/** Starts walking after the owner beyond this distance... */
	public static final double FOLLOW_START = 4.0;
	/** ...and stops once this close. */
	public static final double FOLLOW_STOP = 2.5;
	public static final double WALK_SPEED = 0.24;
	/** Ticks a walking suit may make no progress before it takes off instead. */
	public static final int STUCK_TICKS = 30;
	/** Client: the back opens / closes over this many ticks. */
	public static final int OPEN_ANIM_TICKS = 8;
	private static final int FIRE_POSE_TICKS = 10;
	private static final int RETARGET_TICKS = 5;
	private static final String MODE_TAG = "ProjectHeroSentryMode";

	private static final EntityDataAccessor<ItemStack> HEAD = SynchedEntityData.defineId(IronManSentryEntity.class, EntityDataSerializers.ITEM_STACK);
	private static final EntityDataAccessor<ItemStack> CHEST = SynchedEntityData.defineId(IronManSentryEntity.class, EntityDataSerializers.ITEM_STACK);
	private static final EntityDataAccessor<ItemStack> LEGS = SynchedEntityData.defineId(IronManSentryEntity.class, EntityDataSerializers.ITEM_STACK);
	private static final EntityDataAccessor<ItemStack> FEET = SynchedEntityData.defineId(IronManSentryEntity.class, EntityDataSerializers.ITEM_STACK);
	private static final EntityDataAccessor<Float> ENERGY = SynchedEntityData.defineId(IronManSentryEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> INTEGRITY = SynchedEntityData.defineId(IronManSentryEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Byte> MODE = SynchedEntityData.defineId(IronManSentryEntity.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Boolean> OPEN = SynchedEntityData.defineId(IronManSentryEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> FIRING = SynchedEntityData.defineId(IronManSentryEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> FLYING = SynchedEntityData.defineId(IronManSentryEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Optional<UUID>> OWNER = SynchedEntityData.defineId(IronManSentryEntity.class, EntityDataSerializers.OPTIONAL_UUID);
	/** Entity id of the current Defensive target (-1 = none): the client turns head and arm towards it. */
	private static final EntityDataAccessor<Integer> TARGET_ID = SynchedEntityData.defineId(IronManSentryEntity.class, EntityDataSerializers.INT);
	/** Shots + punches so far: each change is one recoil on the client. */
	private static final EntityDataAccessor<Integer> SHOTS = SynchedEntityData.defineId(IronManSentryEntity.class, EntityDataSerializers.INT);
	/** True while the owner is being walked in / closed in (the suit holds still and faces its front). */
	private static final EntityDataAccessor<Boolean> BUSY = SynchedEntityData.defineId(IronManSentryEntity.class, EntityDataSerializers.BOOLEAN);
	/** v0.15.15: entity id of the player being walked out of / into the suit (-1 = none). */
	private static final EntityDataAccessor<Integer> STEPPER = SynchedEntityData.defineId(IronManSentryEntity.class, EntityDataSerializers.INT);
	/** v0.18.11 (user: "enter from the back and the front"): it is the back that is (or was last) open, not the front. */
	private static final EntityDataAccessor<Boolean> BACK = SynchedEntityData.defineId(IronManSentryEntity.class, EntityDataSerializers.BOOLEAN);
	/** v0.15.15: which part of the walk ({@link #STEP_OUT} .. {@link #STEP_WRAP}). */
	private static final EntityDataAccessor<Byte> STEP_KIND = SynchedEntityData.defineId(IronManSentryEntity.class, EntityDataSerializers.BYTE);
	/** v0.15.15: in Defensive because its owner got hurt (it goes back to its old mode once the fight is over). */
	private static final EntityDataAccessor<Boolean> AUTO = SynchedEntityData.defineId(IronManSentryEntity.class, EntityDataSerializers.BOOLEAN);
	/** v0.16.7 (user): the tick of the Hulkbuster climb out / in ({@link #STEP_CLIMB_OUT}, {@link #STEP_CLIMB_IN}). */
	private static final EntityDataAccessor<Integer> STEP_TICK = SynchedEntityData.defineId(IronManSentryEntity.class, EntityDataSerializers.INT);
	/** v0.16.7 (user): a wrecked Hulkbuster, down on one knee and smoking until it reboots ({@link #wreck}). */
	/** v0.18.11 (synced): on a trip with no way in right now: it waits outside. */
	private static final EntityDataAccessor<Boolean> WAITING = SynchedEntityData.defineId(IronManSentryEntity.class, EntityDataSerializers.BOOLEAN);
	/** v0.18.11 (user): the parked Mk XII's cloak is switched on (X, {@link #toggleCloak}); whether it hides right now is {@link #isInvisible}. */
	private static final EntityDataAccessor<Boolean> CLOAK = SynchedEntityData.defineId(IronManSentryEntity.class, EntityDataSerializers.BOOLEAN);
	/** v0.18.11: what is in its reactor, dark or not. */
	private static final EntityDataAccessor<Float> CHARGE = SynchedEntityData.defineId(IronManSentryEntity.class, EntityDataSerializers.FLOAT);
	/** v0.18.11 (user): powered down by its owner ({@link #off}). */
	private static final EntityDataAccessor<Boolean> OFF = SynchedEntityData.defineId(IronManSentryEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> WRECKED = SynchedEntityData.defineId(IronManSentryEntity.class, EntityDataSerializers.BOOLEAN);
	/** v0.18.11 (user): how it went down and what it is going through ({@link SentryFall#synced}); 0 = it stands. */
	private static final EntityDataAccessor<Integer> DOWN = SynchedEntityData.defineId(IronManSentryEntity.class, EntityDataSerializers.INT);
	/** It bends down to one that lies there, or to set it on its platform. */
	private static final EntityDataAccessor<Boolean> REACHING = SynchedEntityData.defineId(IronManSentryEntity.class, EntityDataSerializers.BOOLEAN);
	/** v0.18.11 (user): down on one knee with its palm on somebody who is knocked down. */
	private static final EntityDataAccessor<Boolean> KNEELING = SynchedEntityData.defineId(IronManSentryEntity.class, EntityDataSerializers.BOOLEAN);
	/** The platform it is being set on. */
	private static final EntityDataAccessor<Optional<BlockPos>> RACK = SynchedEntityData.defineId(IronManSentryEntity.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
	@SuppressWarnings("unchecked")
	private static final EntityDataAccessor<ItemStack>[] STACK_DATA = new EntityDataAccessor[] { HEAD, CHEST, LEGS, FEET };

	private final ItemStack[] stacks = { ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY };
	private UUID ownerId;
	private String suitId = "";
	private float energy;
	/**
	 * v0.16.7 (user) Era II: the suit's REAL reactor charge while it stands as a sentry (the sentry's own {@link #energy}
	 * stays the always-full v0.16.1 value its modes run on). Stamped back onto the pieces / the wearer when they leave it;
	 * -1 = unknown (an old save): read as full.
	 */
	private float reactor = -1f;
	private float integrity;
	private BlockPos lightPos;

	// server-only bookkeeping (never saved: a reload starts the suit idle)
	private int phase = PHASE_IDLE;
	private int phaseTicks;
	/** v0.18.11 Mk XIV Airstrike: the run it is flying ({@code at, way}, how high) and where it goes back to; null = none. */
	private Vec3 strikeAt, strikeWay, strikeHome;
	private double strikeHeight;
	private int strikeAge;
	private float strikeYaw;
	private int fireCooldown;
	private int firePose;
	/** v0.18.11 step-in: how far in front of the suit there is room to stand. */
	private double stepInDist = STEP_FRONT;
	private Vec3 stepFrom = Vec3.ZERO;
	private float stepYawFrom;
	private int stuckTicks;
	/** After closing around its owner: ticks left before the (already empty) suit vanishes. */
	private int linger;
	private static final int LINGER_TICKS = 4;
	private boolean flying;
	private boolean walking;
	private boolean rescueArmed;
	private LivingEntity target;
	private int shotsFired;
	private int punches;
	// v0.15.15 step-in / step-out
	private int stepStage;
	private int stepStageAt;
	private Vec3 stepLastPos;
	private int stepStill;
	private boolean stepReleased;
	/** v0.18.11: ticks into sealing its front behind an owner who just stepped out; -1 = not sealing. */
	private int sealing = -1;
	/** v0.18.11 step-out: how far forward there is room to walk (blocks). */
	private double stepOutDist = STEP_OUT_DIST;
	// v0.15.15 auto-defend
	private int prevMode = -1;
	private int lastCombatTick;
	private int seenHurtStamp = Integer.MIN_VALUE;
	// v0.15.15 call arrival / send-home
	/** v0.18.11: the real flight of a called suit, block by block ({@code SuitFlight}); null when it isn't on one. Never saved: it stands where it is. */
	private com.projecthero.mod.ironman.suit.flight.SuitFlight flight;
	private int flightKnocks, flightShut;
	/** How long it has hung about outside with no way in; and has it hopped on this call? */
	private int waitedOut;
	private boolean hopped;
	private Vec3 arriveBest;
	private int arriveStuck;
	private BlockPos homeDock;
	private boolean homeSkyward;
	/** v0.18.11 (user): sent home from the menu (or done with its orders): it flies the whole way itself, however far, and looks for another platform if this one is taken. */
	private boolean homeWhole;
	/** v0.18.11 (user): the platform the Mk XIV's order called it off; when it has no order left it flies home by itself. */
	private BlockPos fromDock;
	/** v0.18.11 (user): it comes to take the place of the suit its owner has on ({@link SuitSwap}). */
	private boolean swap;
	/** Its owner is nearly dead ({@link SuitEmergency}): who hurts them, and how long it has stood in between. */
	private boolean emergency;
	private boolean saidLow;
	private UUID shieldFrom;
	private int shieldTicks;
	private static final int SHIELD_TICKS = 14;
	private static final double SHIELD_RANGE = 12;
	/** Still on its way from there to its commander. */
	private boolean joining;
	/** Its firing place in a fight, since when, and who hit it last. */
	private Vec3 firePlace;
	private int firePlaceAt;
	private UUID hitMe;
	private int hitMeAt;
	/** Somebody stands near its target: no blasts. */
	private boolean tight;
	/** Its platform is taken and there is no other: where it goes to stand instead. */
	private Vec3 homeStand;
	private double homeSpeed;
	/** v0.18.11 mid-air catch: from the owner to where the suit was when it began, and how long its dive takes. */
	private Vec3 catchFrom = Vec3.ZERO;
	private double catchStartY;
	private int catchLength;
	private boolean catchRush;
	/** v0.18.11 Era III: called with C -- it lands with its back to its owner, opens and they walk in; its mode is kept for later. */
	private boolean calledIn;
	/** v0.18.11: which side of its owner a called suit comes down on, and so which of its own sides opens. */
	private SentryCallSide callSide = new SentryCallSide();
	/** v0.18.11: where it is on its way on to (or off) somebody; null when it isn't. Server and client each keep their own. */
	private SentryFlyOn flyOn;
	private int calledMode;
	/** v0.18.11 Era III: it ran dry -- dark until its reactor is back to {@code EraThree.WAKE_AT}. */
	private boolean asleep;
	private int quietTicks;
	/** The Starbound in Stay is up in the air until then. */
	private int lookoutUntil;
	/** v0.18.11 Era III: ticks until its own job (the Sentinel's dome) is ready again. */
	private int jobCooldown;
	/** v0.18.11: where a suit in Stay was left -- what the Starbound hovers over. */
	private Vec3 post;
	/** v0.18.11: what the Mk XIV Legion Command told this suit to do; null = its own mode. Never saved. */
	private com.projecthero.mod.ironman.ability.era1.EraThreeLegion.Command command;
	/** Near enough to its commander for the Command Link. */
	private boolean linked;
	/** Its order is over: on the way back to its post. */
	private boolean returning;
	private int returnTicks;
	/** v0.16.7 (user) Era II: standing in a Hulkbuster drop crate (plain right-click steps in, no auto-defend). */
	private boolean crated;
	/** v0.16.7 (user): game time a wrecked Hulkbuster reboots at (0 = not wrecked); saved as ticks left. */
	private long wreckUntil;
	/** v0.16.7 (user): the climb-in is done -- the rider gets off INSIDE the suit (not at the drop spot behind it). */
	private boolean climbedIn;

	// client-only interpolation (a plain Entity's lerpTo is a hard setPos: no motion between ticks, no walk cycle)
	private int lerpSteps;
	private double lerpX;
	private double lerpY;
	private double lerpZ;
	private float lerpYRot;

	// client-only animation state
	public float openAnim;
	public float openAnimO;
	/** v0.18.11: how far open each plate was when they were last told to open or shut ({@link SentryPlates}), and the ticks since. */
	private final float[] plateFrom = new float[SentryPlates.COUNT];
	private boolean plateBack;
	private int plateClock, plateRate = 1, plateLead;
	private boolean plateOpening;
	private boolean platesSet;
	/** v0.18.11: client ticks spent in the current {@link #stepKind}. */
	private int stepAge;
	private int stepAgeKind = STEP_NONE;
	/** Client: which way somebody got out of it ({@link SentryMoves}), -1 = nobody just did, and the ticks since it started to open. */
	private int outMove = -1, outAge;
	/** Client: which of the films' moves its limbs follow in this tick, and for how long already. */
	private int filmMove = -1, filmFor;
	private float drag, dragO;
	public float walkPos;
	public float walkAmt;
	public float walkAmtO;

	// ---- client pose channels (degrees unless noted), eased towards a per-state target every tick ----
	public static final int P_HEAD_X = 0, P_HEAD_Y = 1, P_RARM_X = 2, P_RARM_Y = 3, P_RARM_Z = 4, P_LARM_X = 5,
			P_LARM_Y = 6, P_LARM_Z = 7, P_RLEG_X = 8, P_LLEG_X = 9, P_RLEG_Z = 10, P_LLEG_Z = 11, P_LEAN = 12,
			P_BOB = 13, P_FLASH = 14;
	public static final int POSE_CHANNELS = 15;
	/** Client: this tick's pose and last tick's (the renderer interpolates between them). */
	public final float[] pose = new float[POSE_CHANNELS];
	public final float[] poseO = new float[POSE_CHANNELS];
	private final float[] poseWant = new float[POSE_CHANNELS];
	private int lastMode = -1;
	private int lastShots = -1;
	private int flourish;
	private float recoil;
	private boolean posed;
	private static final int FLOURISH_TICKS = 16;

	public IronManSentryEntity(EntityType<? extends IronManSentryEntity> type, Level level) {
		super(type, level);
	}

	// ------------------------------------------------------------------ deploy

	/**
	 * Server: step out of the worn suit and leave it standing as a sentry. Needs the full set of one suit on, no suit-up /
	 * suit-down running and no repulsor flight. The four real stacks (charge + integrity stamped on) move into the entity;
	 * nothing is copied. Returns the sentry, or null (with a message) if refused.
	 */
	public static IronManSentryEntity deploy(ServerPlayer player) {
		return deploy(player, true);
	}

	/** v0.18.11 (user: "yes, make it fly straight to them please"): the worn suit straight off its owner and to {@code to} ({@link SentrySend} did the checks). */
	static IronManSentryEntity shed(ServerPlayer player, LivingEntity to) {
		return deploy(player, false, to);
	}

	private static IronManSentryEntity deploy(ServerPlayer player, boolean announce) {
		return deploy(player, announce, null);
	}

	private static IronManSentryEntity deploy(ServerPlayer player, boolean announce, LivingEntity straightTo) {
		String suitId = IronManArmor.wornSuitId(player);
		IronManSuit suit = suitId == null ? null : IronManSuits.byId(suitId);
		if (suit == null || !TonyStark.hasPower(player) || com.projecthero.mod.ironman.suit.EraFour.nano(suitId)) { // v0.18.11 Era IV: a nanotech suit has no Sentry Mode
			return null;
		}
		if (!IronManArmor.wearingFullSuit(player, suitId)) {
			player.displayClientMessage(Component.translatable("message.projecthero.ironman.sentry.need_full")
					.withStyle(ChatFormatting.RED), true);
			return null;
		}
		if (IronManSuitUpManager.inTransition(player)) {
			return null;
		}
		if (IronManFlight.isFlying(player) || player.isPassenger()) {
			player.displayClientMessage(Component.translatable("message.projecthero.ironman.sentry.land_first")
					.withStyle(ChatFormatting.RED), true);
			return null;
		}
		ServerLevel level = player.serverLevel();
		if (straightTo == null && !suit.hulkbuster() && !com.projecthero.mod.ironman.HulkbusterInnerSuit.outer(suitId)
				&& player.getKnownMovement().horizontalDistance() > STRIDE_SPEED) { // v0.18.11 (user): on the move they walk on out of it
			return stride(player, announce);
		}
		float energy = IronManEnergy.energy(player, suitId);
		float integrity = IronManEnergy.integrity(player, suitId);
		ItemStack[] pieces = new ItemStack[4];
		for (int i = 0; i < 4; i++) {
			ItemStack worn = player.getItemBySlot(SLOTS[i]);
			pieces[i] = worn.copy();
			IronManEnergy.stampStack(pieces[i], energy, integrity);
			player.setItemSlot(SLOTS[i], ItemStack.EMPTY);
		}
		IronManSentryEntity s = new IronManSentryEntity(IronManEntityTypes.SENTRY, level);
		s.ownerId = player.getUUID();
		s.getEntityData().set(OWNER, Optional.of(player.getUUID()));
		s.suitId = suitId;
		for (int i = 0; i < 4; i++) {
			s.setStack(i, pieces[i]);
		}
		s.setEnergy(energy);
		s.reactor = energy;
		s.setIntegrity(integrity);
		s.setMode(rememberedMode(pieces[1]));
		float yaw = player.getYRot();
		s.moveTo(player.getX(), player.getY(), player.getZ(), yaw, 0f);
		s.setYHeadRot(yaw);
		if (straightTo != null) {
			TonyStark.setActiveSuit(player, "");
			player.inventoryMenu.broadcastChanges();
			s.fromWorn = true;
			s.shedFrom = player;
			if (straightTo instanceof ServerPlayer mate) {
				s.lendTo(mate);
			} else {
				s.lendToPet(straightTo);
			}
			s.shedFrom = null;
			level.addFreshEntity(s);
			s.recordPosition(level);
			return s;
		}
		// v0.18.11 (user): out of the front; with an enemy in front of them out of the back, and the suit stays between
		boolean behind = !s.hulkbuster() && !s.outer() && enemyAhead(player) && s.roomAt(level, player, true);
		s.stepOutDist = s.hulkbuster() || behind ? STEP_OUT_DIST : s.turnToRoom(level, player, STEP_OUT_DIST);
		s.setOpen(true);
		s.getEntityData().set(BACK, behind); // (after setOpen, which picks the front)
		s.setPhase(PHASE_EJECT);
		if (!s.hulkbuster()) {
			s.setStepper(player, STEP_WRAP); // v0.18.11: known from the first frame, so its plates open from shut
		}
		level.addFreshEntity(s);
		s.recordPosition(level); // v0.17.7: recallable by the Micro-Repeaters from the moment it stands
		TonyStark.setActiveSuit(player, "");
		if (!s.hulkbuster()) {
			com.projecthero.mod.ironman.HulkbusterInnerSuit.tick(player); // v0.18.11: out of a Hulkbuster V2 in what they wore under it
		}
		player.inventoryMenu.broadcastChanges();
		if (s.hulkbuster()) {
			IronManSounds.play(s, IronManSounds.RELEASE, 0.9f, 0.9f);
			IronManSounds.play(s, IronManSounds.SERVO, 0.7f, 0.8f);
		} else { // v0.18.11: the film's own opening
			IronManSuitUpSounds.play(s, IronManSuitUpSounds.SUIT_OPEN, 1.0f, 1.0f);
		}
		if (announce) {
			player.displayClientMessage(Component.translatable("message.projecthero.ironman.sentry.deployed",
					s.modeLabel()).withStyle(ChatFormatting.AQUA), true);
		}
		return s;
	}

	/** Faster than this over the ground (blocks a tick) they are on the move. */
	private static final double STRIDE_SPEED = 0.08;
	/** An enemy this near in front of them, in sight, makes them leave by the back. */
	private static final double AHEAD_RANGE = 12.0;

	private static boolean enemyAhead(ServerPlayer player) {
		Vec3 look = Vec3.directionFromRotation(0f, player.getYRot());
		return HeroTargets.hostiles(player.level(), player, HeroTargets.around(player.position(), AHEAD_RANGE)).stream().anyMatch(e -> {
			Vec3 to = e.position().subtract(player.position()).multiply(1, 0, 1);
			return to.length() <= AHEAD_RANGE && to.normalize().dot(look) > 0.6 && player.hasLineOfSight(e);
		});
	}

	/** v0.18.11 (user): the suit opens in their stride, they walk on out of it, it takes one more step and stands guard there. */
	private static IronManSentryEntity stride(ServerPlayer player, boolean announce) {
		Vec3 by = player.getKnownMovement();
		boolean front = by.dot(Vec3.directionFromRotation(0f, player.getYRot())) < -0.05; // walking backwards: out of its back
		IronManSentryEntity s = slipOff(player, front);
		s.setMode(rememberedMode(s.stacks[1]));
		s.flyOn = SentryFlyOn.stride(player.getYRot(), front);
		s.getEntityData().set(STEP_TICK, 1);
		s.stay = true;
		com.projecthero.mod.ironman.HulkbusterInnerSuit.tick(player);
		if (announce) {
			player.displayClientMessage(Component.translatable("message.projecthero.ironman.sentry.deployed",
					s.modeLabel()).withStyle(ChatFormatting.AQUA), true);
		}
		return s;
	}

	/** Slipping off somebody who left it on the move: it stands where that ends (or goes home, {@link #homeDock}). */
	private boolean stay;

	/**
	 * v0.15.15 (user): a called Mark 8 comes in WHOLE -- the four real stacks (taken off the platform / out of the pack by
	 * the caller) ride in one sentry that flies from {@code from} (null = in from the sky round the owner) and lands
	 * {@link #ARRIVE_FRONT} blocks in front of its owner, facing them, closed, in Regular mode. Returns the sentry.
	 */
	public static IronManSentryEntity flyIn(ServerPlayer owner, String suitId, List<ItemStack> pieces, Vec3 from,
			float energy, float integrity) {
		ServerLevel level = owner.serverLevel();
		IronManSentryEntity s = new IronManSentryEntity(IronManEntityTypes.SENTRY, level);
		s.ownerId = owner.getUUID();
		s.getEntityData().set(OWNER, Optional.of(owner.getUUID()));
		s.suitId = suitId;
		for (ItemStack piece : pieces) {
			if (piece.getItem() instanceof ArmorItem a) {
				for (int i = 0; i < 4; i++) {
					if (TYPES[i] == a.getType() && s.stacks[i].isEmpty()) {
						s.setStack(i, piece);
						break;
					}
				}
			}
		}
		s.setEnergy(energy);
		s.reactor = energy;
		s.setIntegrity(integrity);
		s.setMode(REGULAR);
		s.setOpen(false);
		Vec3 start = from != null ? from : skyStart(level, owner, s);
		float yaw = (float) (Mth.atan2(owner.getZ() - start.z, owner.getX() - start.x) * (180.0 / Math.PI)) - 90f;
		s.moveTo(start.x, start.y, start.z, yaw, 0f);
		s.setYHeadRot(yaw);
		s.flying = true;
		s.setNoGravity(true);
		s.getEntityData().set(FLYING, true);
		s.setPhase(PHASE_ARRIVE);
		level.addFreshEntity(s);
		IronManSounds.play(s, IronManSounds.THRUSTER, 1.0f, 1.0f);
		return s;
	}

	/** Somewhere up in the air round the owner, in ticking, open air (then straight overhead, then closer in under a low roof / in a cave). */
	private static Vec3 skyStart(ServerLevel level, ServerPlayer owner, IronManSentryEntity s) {
		var dims = s.bodyDims();
		for (int attempt = 0; attempt < 8; attempt++) {
			double ang = level.random.nextDouble() * Math.PI * 2;
			double r = attempt < 4 ? 22.0 : 10.0;
			double up = attempt < 4 ? 12 + level.random.nextDouble() * 4 : 4.0;
			Vec3 c = owner.position().add(Math.cos(ang) * r, up, Math.sin(ang) * r);
			if (com.projecthero.mod.ironman.suit.IronManChunkTickets.entityTicking(level, c)
					&& level.noCollision(s, dims.makeBoundingBox(c))
					&& level.clip(new ClipContext(c.add(0, 1, 0), owner.getEyePosition(), ClipContext.Block.COLLIDER,
							ClipContext.Fluid.NONE, owner)).getType() == HitResult.Type.MISS) {
				return c;
			}
		}
		// v0.16.7: the Hulkbuster is an orbital drop, so before giving up and walking in from behind, try a drop straight
		// down onto the owner -- from up to OVERHEAD_UP blocks above, or from just under whatever roof is in the way. The
		// ring needs a clear sight line from 10-22 blocks out (a forest, a canyon, a walled yard or the gametest barrier
		// cage all block it) while the column right overhead is usually open. Only counts if it's a real drop (>= 3 blocks).
		Vec3 eye = owner.getEyePosition();
		var roof = level.clip(new ClipContext(eye, eye.add(0, OVERHEAD_UP, 0), ClipContext.Block.COLLIDER,
				ClipContext.Fluid.NONE, owner));
		double topY = roof.getType() == HitResult.Type.MISS ? owner.getY() + OVERHEAD_UP : roof.getLocation().y - dims.height() - 0.05;
		Vec3 over = new Vec3(owner.getX(), Math.min(owner.getY() + OVERHEAD_UP, topY), owner.getZ());
		if (over.y >= owner.getY() + 3.0 && level.noCollision(s, dims.makeBoundingBox(over))) {
			return over;
		}
		Vec3 back = Vec3.directionFromRotation(0f, owner.getYRot()).scale(-4.0);
		Vec3 c = owner.position().add(back).add(0, 1.0, 0);
		return level.noCollision(s, dims.makeBoundingBox(c)) ? c : owner.position().add(0, 0.5, 0);
	}

	/**
	 * v0.15.15 (user): send-home on the worn Mark 8 -- the suit opens, its owner steps out backwards, it closes, then it
	 * flies itself to the Suit Platform at {@code dock}. Returns the sentry, or null (nothing done) if it can't deploy.
	 */
	public static IronManSentryEntity sendHome(ServerPlayer player, BlockPos dock) {
		if (dock == null) {
			return null;
		}
		boolean air = IronManFlight.isFlying(player) && IronManArmor.wearingFullSuit(player, IronManArmor.wornSuitId(player))
				&& !IronManSuitUpManager.inTransition(player);
		if (air) {
			IronManFlight.setFlying(player, false);
		}
		IronManSentryEntity s = air ? slipOff(player, true) : deploy(player, false);
		if (s != null) {
			s.homeDock = dock.immutable();
		}
		return s;
	}

	/**
	 * v0.16.7 (user) Era II: the Hulkbuster stands up inside its landed drop crate ({@code HulkbusterCrateEntity}) --
	 * closed, Regular, facing {@code yaw}, holding the four stacks the crate brought down. The crate opens its back.
	 */
	public static IronManSentryEntity standInCrate(ServerLevel level, UUID owner, String suitId, List<ItemStack> pieces, Vec3 at,
			float yaw, float integrity) {
		IronManSentryEntity s = new IronManSentryEntity(IronManEntityTypes.SENTRY, level);
		s.ownerId = owner;
		s.getEntityData().set(OWNER, Optional.ofNullable(owner));
		s.suitId = suitId;
		for (ItemStack piece : pieces) {
			if (piece.getItem() instanceof ArmorItem a) {
				for (int i = 0; i < 4; i++) {
					if (TYPES[i] == a.getType() && s.stacks[i].isEmpty()) {
						s.setStack(i, piece);
						break;
					}
				}
			}
		}
		s.setEnergy(IronManEnergy.FULL);
		float charge = IronManEnergy.capacity(suitId);
		for (ItemStack piece : pieces) {
			if (piece.getItem() instanceof ArmorItem) {
				charge = Math.min(charge, IronManEnergy.stackEnergy(piece, suitId));
			}
		}
		s.reactor = charge; // v0.16.7 (user): the crate brought the suit down with its charge
		s.setIntegrity(integrity);
		s.setMode(REGULAR);
		s.setOpen(false);
		s.crated = true;
		s.moveTo(at.x, at.y, at.z, yaw, 0f);
		s.setYHeadRot(yaw);
		level.addFreshEntity(s);
		return s;
	}

	/** v0.18.11 (user): called off its Suit Platform for the Mk XIV's squad: it lifts off {@code dock} whole, and racks itself there again when its orders end. */
	public static IronManSentryEntity offPlatform(ServerLevel level, ServerPlayer owner, String suitId, List<ItemStack> pieces, Vec3 at, float energy, float integrity,
			BlockPos dock) {
		IronManSentryEntity s = standInCrate(level, owner.getUUID(), suitId, pieces, at, owner.getYRot(), integrity);
		s.crated = false;
		s.setEnergy(energy);
		s.reactor = energy;
		s.setIntegrity(integrity);
		s.fromDock = dock.immutable();
		s.recordPosition(level);
		return s;
	}

	/** v0.18.11 (user): put together beside the container at {@code box} its pieces came out of ({@code storage.StorageCall}). */
	public static IronManSentryEntity outOfBox(ServerLevel level, ServerPlayer owner, String suitId, List<ItemStack> pieces, Vec3 at, float yaw, BlockPos box) {
		ItemStack chest = pieces.stream().filter(st -> st.getItem() instanceof ArmorItem a && a.getType() == ArmorItem.Type.CHESTPLATE).findFirst().orElse(pieces.get(0));
		float energy = IronManEnergy.stackEnergy(chest, suitId), integrity = IronManEnergy.stackIntegrity(chest, suitId);
		IronManSentryEntity s = standInCrate(level, owner.getUUID(), suitId, pieces, at, yaw, integrity);
		s.crated = false;
		s.setEnergy(energy);
		s.reactor = energy;
		s.fromDock = box.immutable(); // (its orders over: to a platform, the nearer to here the better)
		s.recordPosition(level);
		return s;
	}

	/** Is there room for a suit to stand at {@code feet}? */
	public static boolean roomAt(ServerLevel level, Vec3 feet) {
		return level.noCollision(IronManEntityTypes.SENTRY.getDimensions().makeBoundingBox(feet).deflate(0.02));
	}

	/**
	 * v0.18.11: a call given up while the suit's parts waited outside -- they put it together again where they are ({@code at}), standing
	 * in Sentry Mode. Null (nothing done) when there is no room to stand there.
	 */
	public static IronManSentryEntity standAgain(ServerPlayer owner, String suitId, List<ItemStack> pieces, Vec3 at, float yaw, float integrity) {
		ServerLevel level = owner.serverLevel();
		var dims = IronManEntityTypes.SENTRY.getDimensions();
		for (Vec3 c : new Vec3[] { at.subtract(0, 0.9, 0), at.subtract(0, 0.3, 0), at.subtract(0, 1.5, 0) }) {
			if (level.isPositionEntityTicking(BlockPos.containing(c)) && level.noCollision(dims.makeBoundingBox(c).deflate(0.01))) {
				IronManSentryEntity s = standInCrate(level, owner.getUUID(), suitId, pieces, c, yaw, integrity);
				s.crated = false;
				s.recordPosition(level);
				return s;
			}
		}
		return null;
	}

	/**
	 * v0.16.7 (user) Era II: the Hulkbuster fold -- its wearer steps out backwards (the ordinary eject) into the crate that
	 * came down round them; the suit stands facing {@code yaw}, in Regular, and the crate takes it. Null if it can't.
	 */
	public static IronManSentryEntity ejectIntoCrate(ServerPlayer player, float yaw) {
		IronManSentryEntity s = deploy(player, false);
		if (s != null) {
			s.setMode(REGULAR);
			s.crated = true;
			s.moveTo(s.getX(), s.getY(), s.getZ(), yaw, 0f);
			s.setYHeadRot(yaw);
		}
		return s;
	}

	/** v0.16.7 (user) Era II: the crate has shut round the suit -- the four stamped stacks leave with it; the sentry is gone. */
	public List<ItemStack> packIntoCrate() {
		List<ItemStack> out = new java.util.ArrayList<>();
		if (level().isClientSide() || isRemoved()) {
			return out;
		}
		for (ItemStack st : takeAll()) {
			if (!st.isEmpty()) {
				out.add(st);
			}
		}
		finish();
		return out;
	}

	/** v0.16.7 (user) Era II: is this suit standing in its drop crate? */
	public boolean crated() {
		return crated;
	}

	public void setCrated(boolean crated) {
		this.crated = crated;
	}

	private static int rememberedMode(ItemStack chest) {
		CustomData data = chest.get(DataComponents.CUSTOM_DATA);
		if (data == null) {
			return REGULAR;
		}
		return known(data.copyTag().getInt(MODE_TAG));
	}

	/** A mode out of a save. */
	private static int known(int m) {
		return m == OLD_FOLLOW ? DEFENSIVE : m >= 0 && m < MODE_COUNT ? m : REGULAR;
	}

	// ------------------------------------------------------------------ accessors

	public UUID ownerId() {
		return level().isClientSide() ? getEntityData().get(OWNER).orElse(null) : ownerId;
	}

	public boolean isOwner(Player player) {
		UUID id = ownerId();
		return id != null && id.equals(player.getUUID());
	}

	/** v0.18.11: the suit's own size -- everyone's, but the Hulkbuster V2 stands twice as tall. */
	private net.minecraft.world.entity.EntityDimensions bodyDims() {
		return getDimensions(getPose());
	}

	@Override
	public net.minecraft.world.entity.EntityDimensions getDimensions(net.minecraft.world.entity.Pose pose) {
		var d = super.getDimensions(pose);
		if (suitId != null && stacks != null && fallen()) { // v0.18.11: a tumbling suit is a small thing, a lying one low and wide
			int st = downStage();
			return st == SentryFall.REST ? net.minecraft.world.entity.EntityDimensions.scalable(1.5f, 0.6f)
					: st == SentryFall.FALL || st == SentryFall.LAND ? net.minecraft.world.entity.EntityDimensions.scalable(0.6f, 0.6f) : d;
		}
		return suitId != null && stacks != null && com.projecthero.mod.ironman.hulkbuster2.HulkbusterWall.is(this) ? d.scale(com.projecthero.mod.ironman.suit.EraThree.HULKBUSTER_SCALE) : d;
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (level().isClientSide()) {
			refreshDimensions(); // the size comes with the suit's pieces
		}
	}

	public String suitId() {
		if (suitId.isEmpty()) {
			for (int i = 0; i < 4; i++) {
				if (stack(i).getItem() instanceof IronManArmorItem p) {
					return p.suitId();
				}
			}
		}
		return suitId;
	}

	public IronManSuit suit() {
		return IronManSuits.byId(suitId());
	}

	/** Server: the real stack; client: the synced copy. */
	public ItemStack stack(int i) {
		return level().isClientSide() ? getEntityData().get(STACK_DATA[i]) : stacks[i];
	}

	void setStack(int i, ItemStack s) {
		stacks[i] = s == null ? ItemStack.EMPTY : s;
		getEntityData().set(STACK_DATA[i], stacks[i].copy());
		refreshDimensions();
	}

	/**
	 * v0.16.7 (user): the owner calls the Hulkbuster's Replacement Pod to this suit (sharing the worn move's 180 s cooldown).
	 * Public for the gametests.
	 */
	public boolean callPod(ServerPlayer owner) {
		String key = "mk8_replacement_pod";
		if (!TonyStark.abilityReady(owner, suitId(), key)) {
			owner.displayClientMessage(Component.translatable("message.projecthero.ironman.on_cooldown",
					String.format(java.util.Locale.ROOT, "%.1f", TonyStark.abilityCooldownRemaining(owner, suitId(), key) / 20.0f)), true);
			return false;
		}
		if (HulkbusterPodEntity.callRepair(owner, this) == null) {
			return false;
		}
		com.projecthero.mod.ironman.ability.IronManComicKit.Move m = com.projecthero.mod.ironman.ability.IronManComicKit.byId(key);
		TonyStark.triggerCooldown(owner, suitId(), key, m == null ? 180 * 20 : m.cooldownTicks());
		return true;
	}

	/**
	 * v0.17.7 (user: "player can shift+right click the armour to consume all 3 pod charges to repair the armour for 15% and make it functional
	 * again, 3 armour pieces also get repaired"). Public for the gametests.
	 */
	public boolean fieldRepair(ServerPlayer owner) {
		ItemStack chest = stack(1);
		long now = level().getGameTime();
		float repaired = com.projecthero.mod.ironman.HulkbusterParts.fieldRepair(chest, integrity(), now, random);
		if (repaired < 0f) {
			owner.displayClientMessage(Component.translatable("message.projecthero.ironman.hb_field_repair.charges",
					com.projecthero.mod.ironman.HulkbusterParts.podCharges(chest, now), com.projecthero.mod.ironman.HulkbusterParts.POD_CHARGES_MAX)
					.withStyle(ChatFormatting.RED), true);
			return false;
		}
		setStack(1, chest);
		setIntegrity(repaired);
		wreckUntil = 0L;
		getEntityData().set(WRECKED, false);
		if (level() instanceof ServerLevel sl) {
			Vec3 c = position().add(0, 1.6, 0);
			sl.sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 40, 0.6, 1.0, 0.6, 0.2);
			IronManSounds.playAt(sl, c.x, c.y, c.z, IronManSounds.POWER_UP, 1.0f, 0.8f);
		}
		owner.displayClientMessage(Component.translatable("message.projecthero.ironman.hb_field_repair.done",
				Math.round(repaired)).withStyle(ChatFormatting.GREEN), true);
		return true;
	}

	/** v0.16.7 (user): a wrecked Hulkbuster repaired by its Replacement Pod reboots at once. */
	public void rebootNow() {
		if (wreckUntil > 0L) {
			wreckUntil = level().getGameTime();
		}
	}

	public int pieceCount() {
		int n = 0;
		for (int i = 0; i < 4; i++) {
			n += stack(i).isEmpty() ? 0 : 1;
		}
		return n;
	}

	/** v0.16.7 (user): the suit's real reactor charge (full when unknown / a suit without a reactor). */
	public float reactorCharge() {
		return reactor < 0f ? IronManEnergy.capacity(suitId()) : reactor;
	}

	public float energy() {
		return level().isClientSide() ? getEntityData().get(ENERGY) : energy;
	}

	/** v0.18.11 (synced): what its gauge shows -- a dark suit's charge too, so it can be seen filling up. */
	public float shownCharge() {
		return realCharge() ? getEntityData().get(CHARGE) : energy();
	}

	public float integrity() {
		return level().isClientSide() ? getEntityData().get(INTEGRITY) : integrity;
	}

	/** v0.18.11: does it run on what is really in its reactor as it stands? Every suit with Stay and Defense. */
	public boolean realCharge() {
		return eraThree() || modeSentry() && IronManEnergy.real(suitId());
	}

	public void setEnergy(float v) {
		if (realCharge()) { // v0.18.11: a parked suit runs on its real reactor, and goes dark when it is empty
			float cap = IronManEnergy.capacity(suitId());
			reactor = Math.max(0f, Math.min(cap, v));
			asleep = reactor <= 0f || asleep && reactor < cap * com.projecthero.mod.ironman.suit.EraThree.WAKE_AT;
			energy = asleep ? 0f : reactor;
			getEntityData().set(ENERGY, energy);
			getEntityData().set(CHARGE, reactor);
			return;
		}
		energy = IronManEnergy.FULL; // v0.16.1: no suit energy -- always full (old saves' values ignored)
		getEntityData().set(ENERGY, energy);
	}

	/** v0.17.7 (user: "Hukbuster paper doll is missing the glowing eyes and chest reactor"): the HUD doll's stand-in wears the pilot's chestplate (its broken / ejected pieces). Display entities only. */
	public void setDisplayChest(ItemStack chest) {
		setStack(1, chest == null ? ItemStack.EMPTY : chest.copy());
	}

	public void setIntegrity(float v) {
		integrity = Math.max(0f, Math.min(IronManEnergy.maxIntegrity(suitId()), v));
		getEntityData().set(INTEGRITY, integrity);
		if (stacks != null && (com.projecthero.mod.ironman.HulkbusterHealth.follow(stacks[1], integrity) // v0.18.11: repaired in full, all its parts are back
				|| com.projecthero.mod.ironman.PartDamage.follow(stacks[1], integrity))) { // v0.18.12: the same parts as when it is worn
			getEntityData().set(STACK_DATA[1], stacks[1].copy());
		}
	}

	/** v0.18.11: an Era III (Sentry Age) suit -- real charge, its own guns and job, the C call. */
	public boolean eraThree() {
		return com.projecthero.mod.ironman.suit.EraThree.standing(suitId());
	}

	@Override
	protected net.minecraft.network.chat.Component getTypeName() {
		return eraThree() && suit() != null ? com.projecthero.mod.ironman.ui.IronManSuitPage.fullName(suit()) : super.getTypeName();
	}

	/** v0.18.11 Era III: out of charge and dark (it wakes by itself). */
	public boolean asleep() {
		return asleep;
	}

	/** v0.18.11 Era III: flying in on a C call, about to open for its owner. */
	public boolean calledIn() {
		return calledIn;
	}

	/** v0.18.11: fly over to {@code owner} and open for them (an Era III suit's call; any suit off a squad mate or a dog). */
	public void callTo(ServerPlayer owner, float cost) {
		quick = com.projecthero.mod.ironman.extremis.Extremis.SUIT.equals(suitId()) && com.projecthero.mod.ironman.extremis.Extremis.active(owner); // the virus calls it
		charge(-IronManEnergy.capacity(suitId()) * cost);
		forgetHome(); // (called back on its way home)
		fromDock = null; // theirs now
		joining = false;
		calledIn = true;
		walkRefused = false;
		swap = false;
		emergency = false;
		callSide = new SentryCallSide();
		calledMode = mode();
		command = null;
		returning = false;
		target = null;
		clearLight();
		setOpen(false);
		flying = true;
		setNoGravity(true);
		arriveBest = null;
		arriveStuck = 0;
		flight = null;
		flightShut = 0;
		waitedOut = 0;
		hopped = false;
		setPhase(PHASE_ARRIVE);
		IronManSounds.play(this, IronManSounds.THRUSTER, 1.0f, 1.0f);
	}

	/** v0.18.11 (user): called while its owner has another suit on. */
	public void forSwap() {
		swap = true;
	}

	/** v0.18.11 (user): called because its owner is nearly dead. */
	public void forEmergency(ServerPlayer owner) {
		emergency = true;
		shieldTicks = 0;
		LivingEntity by = owner.getLastHurtByMob();
		shieldFrom = by == null ? null : by.getUUID();
	}

	public boolean swapping() {
		return swap;
	}

	/** Has it stood between its owner and whoever hurts them? (Gametests.) */
	public int shieldedFor() {
		return shieldTicks;
	}

	/** Close to them and somebody is after them: in between first, for a moment, and that one is pushed back. True while it does that. */
	private boolean shield(ServerLevel level, ServerPlayer owner) {
		LivingEntity t = shieldFrom == null ? null : level.getEntity(shieldFrom) instanceof LivingEntity e && e.isAlive() ? e : null;
		if (shieldTicks >= SHIELD_TICKS || t == null || t.distanceTo(owner) > SHIELD_RANGE || SentryCatch.falling(owner)) {
			emergency = false;
			return false;
		}
		if (distanceTo(owner) > SentryFlyOn.REACH) {
			return false;
		}
		Vec3 to = blockSpot(owner, t).subtract(position());
		Vec3 next = position().add(to.length() > 0.9 ? to.normalize().scale(0.9) : to);
		if (!clearTo(next)) {
			emergency = false;
			return false;
		}
		if (shieldTicks++ == 0 && HeroTargets.canHarm(owner, t)) {
			Vec3 away = t.position().subtract(owner.position());
			t.knockback(1.1, -away.x, -away.z);
			t.hurtMarked = true;
			IronManSounds.play(this, IronManSounds.CLAMP, 1.0f, 0.8f);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 1.2, getZ(), 16, 0.4, 0.5, 0.4, 0.2);
		}
		STEPPING.add(owner.getUUID()); // (it takes the hits)
		flight = null;
		carry(next);
		faceTowards(t.position());
		return true;
	}

	/** The suit {@code player} wears, off them while another comes on: it slips off {@code front}wards and then flies home. */
	static IronManSentryEntity slipOff(ServerPlayer player, boolean front) {
		String suitId = IronManArmor.wornSuitId(player);
		ServerLevel level = player.serverLevel();
		float energy = IronManEnergy.energy(player, suitId), integrity = IronManEnergy.integrity(player, suitId);
		List<ItemStack> pieces = new java.util.ArrayList<>();
		for (int i = 0; i < 4; i++) {
			ItemStack piece = player.getItemBySlot(SLOTS[i]).copy();
			IronManEnergy.stampStack(piece, energy, integrity);
			pieces.add(piece);
			player.setItemSlot(SLOTS[i], ItemStack.EMPTY);
		}
		IronManSentryEntity s = standInCrate(level, player.getUUID(), suitId, pieces, player.position(), player.getYRot(), integrity);
		s.crated = false;
		s.setEnergy(energy);
		s.reactor = energy;
		s.setIntegrity(integrity);
		s.setMode(REGULAR);
		TonyStark.setActiveSuit(player, "");
		s.flyOn = SentryFlyOn.off(player.getYRot(), front);
		s.setOpen(true);
		s.getEntityData().set(BACK, front);
		s.getEntityData().set(BUSY, true);
		s.noPhysics = true;
		s.setNoGravity(true);
		s.setPhase(PHASE_SLIP);
		s.setStepper(player, STEP_SLIP_OFF);
		s.recordPosition(level);
		player.inventoryMenu.broadcastChanges();
		IronManSuitUpSounds.play(s, IronManSuitUpSounds.SUIT_OPEN, 1.0f, 1.0f);
		return s;
	}

	/** v0.18.11 Extremis: called by the virus, three times as fast. */
	private boolean quick;
	/** Extremis: where it goes once it is off its wearer, or that it stays and fights beside them. */
	private SentryDuty sendTo;
	private boolean fightOn;

	/** Could the worn suit step off {@code p} now? */
	public static boolean canLeave(ServerPlayer p) {
		return !IronManFlight.isFlying(p) && !p.isPassenger() && !p.isSpectator() && !IronManSuitUpManager.inTransition(p);
	}

	/** The nearest platform of theirs with room for {@code suitId}, or null. */
	public static BlockPos dock(ServerLevel level, ServerPlayer p, String suitId) {
		return SentrySendHome.dock(level, p.getUUID(), suitId, null, p.blockPosition(), new java.util.UUID(0L, 0L));
	}

	/** The whole worn suit off {@code player}: to {@code to} (null: home to a platform), or with {@code fight} to stay and fight beside them. */
	public static IronManSentryEntity sendOff(ServerPlayer player, SentryDuty to, boolean fight) {
		IronManSentryEntity s = slipOff(player, true);
		s.sendTo = to;
		s.fightOn = fight;
		return s;
	}

	/** v0.18.11 Extremis: the worn suit has left {@code player} in pieces; here it is again at {@code at}, on its way ({@code to}; null = its platform). */
	public static IronManSentryEntity sendApart(ServerPlayer player, Vec3 at, SentryDuty to) {
		String suitId = IronManArmor.wornSuitId(player);
		ServerLevel level = player.serverLevel();
		IronManSentryEntity s = strip(player, at, player.getYRot());
		if (!s.powered()) {
			return s; // it stays there
		}
		BlockPos dock = to != null ? null : SentrySendHome.dock(level, s.ownerId, suitId, s, s.blockPosition(), s.getUUID());
		if (to != null) {
			s.giveDuty(to, 0f);
		} else if (dock != null) {
			s.flyHome(dock);
		}
		return s;
	}

	/** The four worn pieces off {@code player} and into a suit of their own at {@code at}. */
	private static IronManSentryEntity strip(ServerPlayer player, Vec3 at, float yaw) {
		String suitId = IronManArmor.wornSuitId(player);
		ServerLevel level = player.serverLevel();
		float energy = IronManEnergy.energy(player, suitId), integrity = IronManEnergy.integrity(player, suitId);
		List<ItemStack> pieces = new java.util.ArrayList<>();
		for (EquipmentSlot slot : SLOTS) {
			ItemStack piece = player.getItemBySlot(slot).copy();
			IronManEnergy.stampStack(piece, energy, integrity);
			pieces.add(piece);
			player.setItemSlot(slot, ItemStack.EMPTY);
		}
		IronManSentryEntity s = standInCrate(level, player.getUUID(), suitId, pieces, at, yaw, integrity);
		s.crated = false;
		s.setEnergy(energy);
		s.reactor = energy;
		s.setIntegrity(integrity);
		s.setMode(REGULAR);
		TonyStark.setActiveSuit(player, "");
		player.inventoryMenu.broadcastChanges();
		s.recordPosition(level);
		return s;
	}

	/** {@link #homeInParts}: the mode it goes back to, and the platform it steps onto, once it is whole again. */
	private int partsMode = -1;
	private BlockPos partsDock;

	/** Is the land at {@code at} there? Asks for it if not. */
	public static boolean landReady(ServerLevel level, Vec3 at) {
		return SentryLend.ready(level, at);
	}

	/**
	 * v0.18.11 Extremis (user: the same in reverse): the worn suit comes off {@code player} piece by piece, the pieces fly to {@code home} and
	 * put it together again there; then it is in {@code mode} again, or steps onto its platform at {@code dock}. The land there is loaded. Null
	 * (nothing done) when it can't leave in pieces.
	 */
	public static IronManSentryEntity homeInParts(ServerPlayer player, Vec3 home, float yaw, int mode, BlockPos dock) {
		if (com.projecthero.mod.ironman.suit.flight.SuitFlight.sealedIn(player, player.position(), player.position())) {
			return null;
		}
		Vec3 feet = player.position();
		float was = player.yBodyRot;
		IronManSentryEntity s = strip(player, home, yaw);
		s.joinUp(home, yaw, mode, dock, player, feet, was);
		return s;
	}

	/** The same for a Mk I to V that stands somewhere with nobody in it. False (nothing done) when it is shut in there. */
	public static boolean homeInParts(ServerPlayer owner, com.projecthero.mod.ironman.crate.StandingSuitEntity from, Vec3 home, float yaw, BlockPos dock) {
		Vec3 feet = from.position();
		if (com.projecthero.mod.ironman.suit.flight.SuitFlight.sealedIn(owner, feet, feet)) {
			return false;
		}
		float was = from.getYRot(), energy = from.energy(), integrity = from.integrity();
		String suitId = from.suitId();
		IronManSentryEntity s = standInCrate(owner.serverLevel(), owner.getUUID(), suitId, from.takeAll(), home, yaw, integrity);
		s.crated = false;
		s.setEnergy(energy);
		s.reactor = energy;
		s.recordPosition(owner.serverLevel());
		s.joinUp(home, yaw, REGULAR, dock, null, feet, was);
		return true;
	}

	/** v0.18.11 Extremis: every piece belongs to the orbit slot {@code slot} from now on. */
	public void linkTo(java.util.UUID slot) {
		for (int i = 0; i < 4; i++) {
			ItemStack st = stacks[i].copy();
			com.projecthero.mod.ironman.crate.HulkbusterOrbit.link(st, slot);
			setStack(i, st);
		}
	}

	/** Unseen at {@code home} until its pieces, off {@code wearer} or from {@code feet}, have put it together there. */
	private void joinUp(Vec3 home, float yaw, int mode, BlockPos dock, LivingEntity wearer, Vec3 feet, float was) {
		IronManSentryEntity s = this;
		s.partsMode = mode;
		s.partsDock = dock;
		s.lendHome = home;
		s.lendHomeYaw = yaw;
		s.setPhase(PHASE_LEND);
		s.parts = LentParts.begin(s, s, wearer, feet, was);
		if (s.parts == null) {
			s.standReady(); // (can't be: it was looked at just now)
			return;
		}
		s.getEntityData().set(BUSY, true);
		s.noPhysics = true;
		s.flying = false;
		s.setNoGravity(true);
		s.setDeltaMovement(Vec3.ZERO);
		s.setStepper(s, STEP_PARTS_BACK);
		s.lendStage(LEND_PARTS_BACK);
	}

	private void tickSlip(ServerLevel level, ServerPlayer owner) {
		setDeltaMovement(Vec3.ZERO);
		if (owner != null && owner.distanceToSqr(this) < 64 && phaseTicks < SHED_TICKS && flyOn != null) {
			flyOn.tick(level(), owner.position(), owner.getYRot());
			Vec3 at = owner.position().add(flyOn.offset(1f));
			moveTo(at.x, at.y, at.z, flyOn.yaw(1f), 0f);
			setYHeadRot(getYRot());
			return;
		}
		flyOn = null;
		setStepper(null, STEP_NONE);
		getEntityData().set(BUSY, false);
		noPhysics = false;
		setOpen(false);
		if (!level.noCollision(this) && owner != null) {
			moveTo(owner.getX(), owner.getY(), owner.getZ(), getYRot(), 0f);
		}
		getEntityData().set(STEP_TICK, 0);
		if (stay && homeDock == null) {
			stay = false;
			flying = false;
			setNoGravity(false);
			sealing = 0;
			rescueArmed = owner != null && owner.getHealth() > RESCUE_HEALTH;
			setPhase(PHASE_IDLE);
			recordPosition(level);
			return;
		}
		stay = false;
		if (!powered()) { // it stays where it came off
			setNoGravity(false);
			setPhase(PHASE_IDLE);
			return;
		}
		if (sendTo != null || fightOn) { // v0.18.11 Extremis
			SentryDuty next = sendTo;
			sendTo = null;
			setNoGravity(false);
			setPhase(PHASE_IDLE);
			if (next != null) {
				giveDuty(next, 0f);
			} else {
				setMode(DEFENSIVE);
				recordPosition(level);
			}
			fightOn = false;
			return;
		}
		BlockPos dock = homeDock != null ? homeDock : SentrySendHome.dock(level, ownerId, suitId(), this, blockPosition(), getUUID());
		if (dock != null && flyHome(dock)) {
			return;
		}
		if (owner != null) {
			SuitSwap.say(owner, ChatFormatting.GOLD, "no_platform", com.projecthero.mod.ironman.suit.EraThreeCall.name(suitId()));
		}
		flying = true;
		flight = null;
		setPhase(PHASE_ARRIVE); // nowhere to go: down next to them, on guard
	}

	/** v0.18.11 (user): off through dimensions to {@code owner}, for {@code cost} of its charge. */
	public void crossTo(ServerPlayer owner, float cost, java.util.Collection<com.projecthero.mod.ironman.suit.StarboundRoute.Leg> legs) {
		callTo(owner, cost); // (off its post, its orders and its way home, shut and in the air)
		calledIn = false;
		callSide = null;
		cross = new SentryCross(this, owner.level().dimension(), legs);
		setPhase(PHASE_CROSS);
		recordPosition((ServerLevel) level());
	}

	/** This is that suit, on the other side. */
	void crossed(SentryCross on) {
		cross = on;
		calledMode = mode();
		flying = true;
		setNoGravity(true);
		setOpen(false);
		setPhase(PHASE_CROSS);
		recordPosition((ServerLevel) level());
	}

	/** In its owner's dimension: from here on it is a call like any other. */
	void comeDown(ServerPlayer owner) {
		cross = null;
		trip = null;
		if (after != null) { // v0.18.11 (user): it was not coming to them, but to a place here
			SentryDuty next = after;
			after = null;
			calledIn = false;
			setPhase(PHASE_IDLE);
			giveDuty(next, 0f);
			return;
		}
		int was = calledMode;
		callTo(owner, 0f);
		calledMode = was;
		fromAfar = true;
		recordPosition((ServerLevel) level());
	}

	/** No further: it comes down where it is and stands there. {@code why}: the line its owner gets, or null. */
	void breakOff(String why) {
		ServerPlayer p = com.projecthero.mod.ironman.suit.StarboundCall.owner(((ServerLevel) level()).getServer(), ownerId);
		if (p != null && why != null) {
			com.projecthero.mod.ironman.suit.StarboundCall.no(p, why);
		}
		cross = null;
		trip = null;
		flight = null;
		calledIn = false;
		setMode(calledMode);
		setOpen(false);
		setPhase(PHASE_IDLE);
		settling = true;
		settleTicks = 0;
		settleAt = null;
		recordPosition((ServerLevel) level());
	}

	// ------------------------------------------------------------------ v0.18.11 (user): a job of its own (SentryDuty)

	/** The House Party (user): it is down; null = it stands. */
	private SentryFall fall;

	/** Either side: down on the ground, on its way there, or being brought home from there. */
	public boolean fallen() {
		return getEntityData().get(DOWN) != 0;
	}

	/** Either side: {@link SentryFall#EMPTY} or {@link SentryFall#DESTROYED}; 0 = it stands. */
	public int downKind() {
		return SentryFall.kindOf(getEntityData().get(DOWN));
	}

	public int downStage() {
		return SentryFall.stageOf(getEntityData().get(DOWN));
	}

	public int downPose() {
		return SentryFall.poseOf(getEntityData().get(DOWN));
	}

	/** It has come to a House Party: its next repairs take long. */
	void wornOut() {
		com.projecthero.mod.ironman.suit.PartyWear.mark(stacks[1]);
		getEntityData().set(STACK_DATA[1], stacks[1].copy());
	}

	/** Either side: bending down with its arms out. */
	public boolean reaching() {
		return getEntityData().get(REACHING);
	}

	void reaching(boolean on) {
		getEntityData().set(REACHING, on);
	}

	/** Either side: on one knee beside somebody who is down. */
	public boolean kneeling() {
		return getEntityData().get(KNEELING);
	}

	void kneeling(boolean on) {
		if (kneeling() != on) {
			getEntityData().set(KNEELING, on);
		}
	}

	void turnTo(float yaw) {
		setYRot(Mth.approachDegrees(getYRot(), yaw, 12f));
		setYHeadRot(getYRot());
		setYBodyRot(getYRot());
	}

	private static final String REVIVE_AT = "projecthero_revive_again_at";

	/** The game time from which it can get somebody up again (kept on its chestplate, so that a platform changes nothing). */
	public long reviveAgainAt() {
		var data = stacks[1].get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
		return data == null || !data.contains(REVIVE_AT) ? 0L : data.copyTag().getLong(REVIVE_AT);
	}

	public void reviveAgainAt(long time) {
		if (!stacks[1].isEmpty()) {
			net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA, stacks[1], tag -> tag.putLong(REVIVE_AT, time));
		}
	}

	/** Standing about, or on its way to its owner: that can wait when they are down. */
	boolean canDropForRevive() {
		return !busy() && (phase == PHASE_IDLE || phase == PHASE_RESCUE || phase == PHASE_CATCH || phase == PHASE_ARRIVE);
	}

	void dropForRevive() {
		if (phase == PHASE_ARRIVE) {
			breakOff(null);
		} else if (phase != PHASE_IDLE) {
			setOpen(false);
			setPhase(PHASE_IDLE);
		}
	}

	public Optional<BlockPos> rackAt() {
		return getEntityData().get(RACK);
	}

	void rackAt(BlockPos dock) {
		getEntityData().set(RACK, Optional.ofNullable(dock));
	}

	/** Server: how it is down, or null. */
	public SentryFall fall() {
		return fall;
	}

	/** The fallen suit in its arms, or null. */
	public IronManSentryEntity load() {
		return getFirstPassenger() instanceof IronManSentryEntity s ? s : null;
	}

	void fallChanged() {
		boolean was = noPhysics;
		noPhysics = true; // (or the new size would push it about)
		getEntityData().set(DOWN, fall == null ? 0 : fall.synced());
		refreshDimensions();
		noPhysics = was;
	}

	void jets(boolean on) {
		flying = on;
	}

	void dockAt(BlockPos dock) {
		homeDock = dock == null ? null : dock.immutable();
		if (level() instanceof ServerLevel sl) {
			recordPosition(sl);
		}
	}

	/** Empty or destroyed at the party {@code party}: down it goes. Public for the gametests. */
	public void goDown(int kind, long party) {
		ejectPassengers(); // (what it carried falls beside it)
		reaching(false);
		kneeling(false);
		setPhase(PHASE_DOWN);
		command = null;
		target = null;
		firePlace = null;
		fromDock = null;
		joining = false;
		returning = false;
		post = null;
		trip = null;
		flight = null;
		slamAt = null;
		slamTicks = 0;
		forgetHome();
		clearLight();
		setOpen(false);
		endAuto();
		setMode(REGULAR);
		setInvisible(false);
		setNoGravity(true); // (its fall is its own)
		flying = false;
		getEntityData().set(TARGET_ID, -1);
		getEntityData().set(WAITING, false);
		fall = new SentryFall(this, kind, party);
		fall.begin((ServerLevel) level());
		recordPosition((ServerLevel) level());
	}

	/** On its feet again where it lay: repaired, or stood up by its owner. */
	private void getUp() {
		fall = null;
		fallChanged();
		rackAt(null);
		noPhysics = false;
		for (int i = 0; i < 8 && !level().noCollision(this); i++) {
			setPos(getX(), getY() + 0.125, getZ());
		}
		forgetHome();
		setNoGravity(false);
		setDeltaMovement(Vec3.ZERO);
		setPhase(PHASE_IDLE);
		wake();
		recordPosition((ServerLevel) level());
		IronManSounds.play(this, IronManSounds.SERVO, 0.8f, 0.8f);
	}

	/** Its four pieces on to the platform it was brought to. */
	void rackFallen(ServerLevel level, boolean byDrones) {
		BlockPos dock = homeDock;
		if (dock == null || !SentrySendHome.takes(level, dock, ownerId, suitId())
				|| !(level.getBlockEntity(dock) instanceof com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity)) {
			if (dock == null) {
				fall.bringHome(level, owner(level));
			}
			stopRiding();
			fall.again(); // somebody was quicker: down, and once more
			return;
		}
		stopRiding();
		Vec3 at = Vec3.atBottomCenterOf(dock.above());
		moveTo(at.x, at.y, at.z, getYRot(), 0f);
		if (!byDrones) {
			arriveHome(level);
			return;
		}
		drawnOut = SentryFall.AWAY_TICKS;
		arriveHome(level);
	}

	/** Its pieces are gone already, and it is only there for the drones that fly off. */
	private int drawnOut;

	/** Straight to its platform, however shut in it is. */
	void queueFallen(ServerLevel level) {
		stopRiding();
		if (homeDock != null) {
			queueHome(level);
		}
	}

	/** At the House Party or carrying one home from it, and empty or destroyed: down. */
	private boolean fallsNow() {
		if (duty == null || !duty.heavyDuty()) {
			return false;
		}
		int kind = integrity() <= 0f ? SentryFall.DESTROYED : reactorCharge() <= 0f || energy() <= 0f ? SentryFall.EMPTY : 0;
		if (kind == 0) {
			return false;
		}
		long party = duty.partyId();
		goDown(kind, party);
		com.projecthero.mod.ironman.suit.HouseParty.fell(this, kind);
		return true;
	}

	/** The one thing it is doing by itself, or null. */
	private SentryDuty duty;
	/** The Mk XIII on its way through dimensions: what it does once it is through, instead of coming to its owner. */
	private SentryDuty after;

	public SentryDuty duty() {
		return duty;
	}

	void endDuty() {
		kneeling(false);
		duty = null;
	}

	SentryDuty after() {
		return after;
	}

	/** Once it is through the dimensions it does {@code d}. */
	public void afterwards(SentryDuty d) {
		after = d;
	}

	/** Off on {@code d}, for {@code cost} of its charge; whatever it was doing is over. */
	public void giveDuty(SentryDuty d, float cost) {
		setOff(false);
		kneeling(false);
		charge(-IronManEnergy.capacity(suitId()) * cost);
		command = null;
		fromDock = null;
		joining = false;
		returning = false;
		settling = false;
		post = null;
		target = null;
		trip = null;
		flight = null;
		clearLight();
		setOpen(false);
		crated = false;
		endAuto();
		setMode(REGULAR); // (a mode of its own only once it is there)
		duty = d;
		entranceDue = true;
		slamAt = null;
		slamTicks = 0;
		roundFrom = null;
		wake();
		IronManSounds.play(this, IronManSounds.THRUSTER, 1.0f, 1.0f);
		recordPosition((ServerLevel) level());
	}

	/** Down on {@code spot}: here it is on duty from now on. */
	void standAt(Vec3 spot, float yaw, int mode) {
		boolean space = com.projecthero.mod.space.SpaceDimensions.isSpace(level().dimension());
		flying = false;
		setNoGravity(space);
		setDeltaMovement(Vec3.ZERO);
		moveTo(spot.x, spot.y, spot.z, yaw, 0f);
		setYHeadRot(yaw);
		setYBodyRot(yaw);
		setMode(mode);
		post = mode == REGULAR ? spot : null;
		recordPosition((ServerLevel) level());
	}

	/** It can't get there: down to the nearest place to stand, and on guard. */
	void comeToRest() {
		trip = null;
		flight = null;
		settling = true;
		settleTicks = 0;
		settleAt = null;
	}

	/** Nearly empty, and told to look after itself: home to a platform, and its owner's orders remember where from. False when it can't. */
	public boolean goHomeToCharge() {
		ServerPlayer p = level() instanceof ServerLevel sl ? com.projecthero.mod.ironman.suit.StarboundCall.owner(sl.getServer(), ownerId) : null;
		BlockPos dock = p == null || !powered() ? null : SentrySendHome.dock((ServerLevel) level(), ownerId, suitId(), this, blockPosition(), getUUID());
		if (dock == null || duty != null && !duty.lasting()) {
			return false; // (busy with something that ends by itself)
		}
		int mode = prevMode >= 0 ? prevMode : mode();
		Vec3 at = duty != null ? duty.spot() : post != null ? post : position();
		String name = duty != null ? duty.name() : "";
		com.projecthero.mod.ironman.data.SuitOrders.Post back = new com.projecthero.mod.ironman.data.SuitOrders.Post(
				net.minecraft.core.GlobalPos.of(level().dimension(), BlockPos.containing(at)), mode, getYRot(), name, duty != null && duty.job() == SentryDuty.Job.PATROL);
		if (!flyHome(dock)) {
			return false;
		}
		com.projecthero.mod.ironman.data.SuitOrders.change(p, o -> o.post(suitId(), back));
		return true;
	}

	/** On its feet where it is. */
	void standStill() {
		target = null;
		walk(Vec3.ZERO);
	}

	void forgetTrip() {
		trip = null;
	}

	/** What is in its cargo hold from now on ({@link com.projecthero.mod.ironman.suit.SuitHold}: written on the chestplate, so it is never anywhere twice). */
	public void hold(List<ItemStack> all) {
		ItemStack chest = stacks[1].copy();
		com.projecthero.mod.ironman.suit.SuitHold.write(chest, all);
		setStack(1, chest);
	}

	/** Where it left its round for a fight. */
	private Vec3 roundFrom;

	/** On its rounds: something to fight round here? Then that is what it does this tick. */
	boolean fightHere(ServerLevel level, ServerPlayer owner) {
		if (boltCooldown > 0) {
			boltCooldown--;
		}
		if (target == null || !target.isAlive() || tickCount % RETARGET_TICKS == 0) {
			LivingEntity was = target;
			target = SentryFight.round(this, level, owner, was == null || roundFrom == null ? position() : roundFrom);
			if (target == null) {
				roundFrom = null;
				if (was != null) {
					firePlace = null;
					trip = null;
				}
			} else if (roundFrom == null) {
				roundFrom = position();
				trip = null;
			}
		}
		if (target == null) {
			return false;
		}
		quietTicks = 0;
		fightRound(level, owner, this, target);
		fireAt(level, owner, 1f);
		return true;
	}

	/** The House Party: with its owner, on whatever threatens them. */
	void besideOwner(ServerLevel level, ServerPlayer owner, int slot) {
		if (boltCooldown > 0) {
			boltCooldown--;
		}
		quietTicks = 0;
		if (entrance(level, owner, owner.position())) {
			return;
		}
		if (target == null || !target.isAlive() || target.distanceTo(owner) > SentryFight.PARTY + 6 || !HeroTargets.isHostile(owner, target)) {
			target = SentryFight.party(this, level, owner, slot);
		}
		if (distanceTo(owner) > JOINED || travelling() && trip.fits(owner)) {
			com.projecthero.mod.ironman.suit.EraThreeCall.escort(this);
			travel(owner, landingSpot(level, owner));
			return;
		}
		if (target != null) {
			fightRound(level, owner, owner, target);
			fireAt(level, owner, 1f);
			return;
		}
		firePlace = null;
		double a = Math.toRadians(owner.getYRot() - 90) + slot * Math.PI * 0.2; // a ring, the first one behind them
		Vec3 spot = owner.position().add(Math.cos(a) * 3.6, 0, Math.sin(a) * 3.6);
		if (!owner.onGround() && !owner.isInWater()) {
			flyTowards(spot, Math.min(2.4, 0.35 + spot.distanceTo(position()) * 0.12));
		} else {
			goTo(com.projecthero.mod.ironman.ability.EraOneMk34Access.groundAt(owner, spot.add(0, 0.8, 0)), owner.getEyePosition().add(owner.getLookAngle().scale(20)));
		}
	}

	// ------------------------------------------------------------------ v0.18.11 (user): coming down hard into a fight

	/** It has just been sent into something: the next enemy near where it is going gets it on the head. */
	private boolean entranceDue;
	private Vec3 slamAt, slamTop;
	private int slamTicks;

	/** On its way to {@code to}: is it coming down on somebody? True = that was this tick. */
	boolean entrance(ServerLevel level, ServerPlayer owner, Vec3 to) {
		if (slamTicks < 0) { // down, one knee on the ground
			slamTicks++;
			standStill();
			return true;
		}
		if (slamAt != null) {
			com.projecthero.mod.ironman.suit.EraThreeCall.escort(this); // (or, far from everybody, it dives into land that stands still and hangs there)
			if (slamTop != null && (position().distanceTo(slamTop) < 1.2 || slamTicks > 14)) {
				slamTop = null;
			}
			flyTowards(slamTop == null ? slamAt : slamTop, slamTop == null ? 1.7 : 1.1);
			double off = position().distanceTo(slamAt);
			if (slamTop == null && (off < 0.8 || verticalCollisionBelow && off < 4)) {
				slamAt = null;
				slamTicks = -SentryArrival.KNEEL;
				flying = false;
				setNoGravity(false);
				setDeltaMovement(Vec3.ZERO);
				SentryArrival.land(this, level, owner);
			} else if (++slamTicks > 40) {
				slamAt = null; // something is in the way after all
				slamTicks = 0;
			}
			return true;
		}
		if (!entranceDue || !flying || distanceToSqr(to) > 26 * 26 || tickCount % 3 != 0) {
			return false;
		}
		slamAt = SentryArrival.spot(this, level, owner, to);
		if (slamAt == null) {
			return false;
		}
		slamTop = getY() < slamAt.y + SentryArrival.HIGH ? SentryArrival.top(this, slamAt) : null;
		entranceDue = false;
		slamTicks = 0;
		trip = null;
		target = null;
		return true;
	}

	/** Client: ticks it still kneels after a hard landing. */
	private int kneel;
	/** v0.18.11: it was hit; client: how much of the jolt is left. */
	private static final byte FLINCH_EVENT = 72;
	private float flinch;
	/** When it was hit last and how hard. */
	private int struckAt = -100;
	private float struckBy;
	private final SentryPower power = new SentryPower(this);
	private final SentryGuard draws = new SentryGuard(this);

	boolean drew(net.minecraft.world.entity.Mob m) {
		return draws.holds(m);
	}
	private SentryBody body;

	@Override
	public void handleEntityEvent(byte id) {
		if (id == SentryArrival.EVENT) {
			kneel = SentryArrival.KNEEL;
		} else if (id == FLINCH_EVENT) {
			flinch = 1f;
		} else {
			super.handleEntityEvent(id);
		}
	}

	/** Hanging in the air. */
	void hang() {
		flying = true;
		setNoGravity(true);
		setDeltaMovement(Vec3.ZERO);
	}

	/** After a trip that was broken off: down to the nearest place to stand (in space it just stays). With none, it hangs on until it is called. */
	private void settleDown(ServerLevel level) {
		if (com.projecthero.mod.space.SpaceDimensions.isSpace(level.dimension())) {
			settling = false;
			flying = false;
			setDeltaMovement(Vec3.ZERO);
			return;
		}
		if (settleAt == null) {
			hang();
			if (settleTicks++ % 100 == 0 && (settleAt = SentryCross.standing(level, this)) == null) {
				return;
			}
		}
		if (settleAt != null) {
			if (travel(null, settleAt)) {
				settling = false;
				flying = false;
				setNoGravity(false);
				recordPosition(level);
			} else if (tripShutIn() || tripWaited() > 200) {
				trip = null;
				settleAt = null;
			}
		}
	}

	/** Gametests: is it still looking for a place to stand? */
	public boolean settling() {
		return settling;
	}

	/** v0.18.11, once a second: standing it fills back up, in the air it runs down ({@link SentryPower}). */
	private void tickReactor(ServerPlayer owner) {
		hideWraith();
		quietTicks = target == null ? quietTicks + 1 : 0;
		if (jobCooldown > 0) {
			jobCooldown--;
		}
		if (tickCount % 20 != 0 || integrity() <= 0f) {
			return;
		}
		float cap = IronManEnergy.capacity(suitId());
		if (!flying) {
			boolean was = asleep;
			if (reactorCharge() < cap) {
				setEnergy(reactorCharge() + IronManEnergy.standingEnergyPerSecond(suitId(), off()));
			}
			if (was && !asleep && !off()) {
				IronManSounds.play(this, IronManSounds.POWER_UP, 0.8f, 1.0f);
			}
		} else if (duty == null && powered()) { // (a round pays for its own flying) led by the Legion Command, at half the cost in its link
			setEnergy(reactorCharge() - cap * SentryPower.FLY_COST * (command != null && linked ? com.projecthero.mod.ironman.ability.era1.EraThreeLegion.LINK_ENERGY : 1f));
			if (asleep && owner != null) {
				ranDry(owner);
			}
		}
	}

	private void ranDry(ServerPlayer owner) {
		setMode(REGULAR);
		target = null;
		clearLight();
		flying = false;
		setNoGravity(false);
		IronManSounds.play(this, IronManSounds.POWER_FAIL, 0.9f, 1.0f);
		owner.displayClientMessage(Component.translatable("message.projecthero.ironman.sentry.drained").withStyle(ChatFormatting.RED), true);
	}

	/** Energy and integrity both above zero: it can move, light up and fight. */
	public boolean powered() {
		return energy() > 0f && integrity() > 0f && !fallen() && !off();
	}

	/** v0.18.11 (user, synced): powered down by its owner -- dark and slumped, no light, no guarding, and it charges faster. It keeps its mode for when it wakes. */
	public boolean off() {
		return getEntityData().get(OFF);
	}

	/** Dark only because it was switched off: a call or an order wakes it. */
	public boolean canWake() {
		return off() && energy() > 0f && integrity() > 0f && !fallen();
	}

	private void setOff(boolean off) {
		if (off() != off) {
			getEntityData().set(OFF, off);
		}
	}

	/** Can Shift + right-click be held on it (to switch it off or on)? Otherwise a click counts at once. */
	public boolean holds() {
		return modeSentry() && !hulkbuster() && !isRemoved() && !isOpen() && !broken() && !fallen() && !busy() && !away() && !onPet()
				&& (level().isClientSide() || phase == PHASE_IDLE && strikeHome == null && sealing < 0);
	}

	/** v0.18.11 (user): power it down where it stands, or wake it. */
	public void switchOff(ServerPlayer owner, boolean off) {
		if (off == off()) {
			return;
		}
		if (off) {
			endDuty();
			command = null;
			linked = false;
			returning = false;
			fromDock = null;
			settling = false;
			trip = null;
			target = null;
			endAuto();
			clearLight();
			flying = false;
			setNoGravity(false);
		}
		setOff(off);
		IronManSounds.play(this, off ? IronManSounds.POWER_FAIL : IronManSounds.POWER_UP, 0.8f, 1.0f);
		if (owner != null) {
			owner.displayClientMessage((off ? Component.translatable("message.projecthero.ironman.sentry.off")
					: asleep ? Component.translatable("message.projecthero.ironman.sentry.on_empty")
					: Component.translatable("message.projecthero.ironman.sentry.on", modeLabel())).withStyle(ChatFormatting.AQUA), true);
		}
	}

	/** The word that its owner let go of Shift + right-click. */
	public SentryPower power() {
		return power;
	}

	/** v0.18.11: what mobs and bosses fight when they fight this suit; null while there is nothing to fight. */
	public SentryBody body() {
		return body;
	}

	/** In Defense, and able to. */
	public boolean guarding() {
		return phase == PHASE_IDLE && mode() == DEFENSIVE && command == null && duty == null && powered() && !isOpen() && !hulkbuster();
	}

	private void tickBody(ServerLevel level) {
		boolean want = !isRemoved() && phase == PHASE_IDLE && linger == 0 && integrity > 0f && !isInvisible() && !fallen() && !away() && !onPet() && pieceCount() > 0;
		if (want && (body == null || body.isRemoved())) {
			body = SentryBody.of(this);
			level.addFreshEntity(body);
		} else if (!want && body != null) {
			body.discard();
			body = null;
		} else if (want) {
			body.follow();
		}
	}

	public int mode() {
		return Mth.clamp(getEntityData().get(MODE), 0, MODE_COUNT - 1);
	}

	public void setMode(int m) {
		getEntityData().set(MODE, (byte) Math.floorMod(m, MODE_COUNT));
	}

	public boolean isOpen() {
		return getEntityData().get(OPEN);
	}

	/** v0.18.11: is it the back that opens (or is closing), not the front? Never the Hulkbuster, whose climb is its own. */
	public boolean back() {
		return getEntityData().get(BACK);
	}

	public void setOpen(boolean open) {
		if (open && !isOpen()) {
			getEntityData().set(BACK, false); // the front, unless its owner is about to walk in from behind (beginStepIn)
		}
		if (open && isInvisible()) {
			setInvisible(false); // a cloaked Mk XII shows itself as it opens, or its owner shows through its plates until it is on
		}
		getEntityData().set(OPEN, open);
	}

	/** Client: the synced Defensive target id (-1 = none). */
	public int targetId() {
		return getEntityData().get(TARGET_ID);
	}

	/** Client: shots + punches so far (a change = recoil). */
	public int shotCounter() {
		return getEntityData().get(SHOTS);
	}

	/** Client: the owner is being walked / closed into the suit. */
	public boolean busy() {
		return getEntityData().get(BUSY) || strikeHome != null;
	}

	public boolean firing() {
		return getEntityData().get(FIRING);
	}

	public boolean flying() {
		return getEntityData().get(FLYING);
	}

	public int phase() {
		return phase;
	}

	/** v0.18.11: is it on an Airstrike run (or on its way back from one)? */
	public boolean striking() {
		return strikeHome != null;
	}

	/** v0.18.11 Mk XIV Airstrike: fly {@code strike}'s line, then stand guard near the end of it (back to a place or a round it was sent to). */
	public void strafe(ServerPlayer owner, ArsenalEntity strike) {
		strikeHome = position();
		strikeYaw = getYRot();
		strikeAt = strike.position();
		strikeWay = strike.along();
		strikeHeight = strike.size();
		strikeAge = 0;
		spend(owner, com.projecthero.mod.ironman.ability.era1.EraThreeArsenal.STRIKE_SUIT_COST);
		IronManSounds.play(this, IronManSounds.FLIGHT_BURST, 1.0f, 1.1f);
	}

	private void endStrike() {
		strikeHome = null;
		strikeOn = false;
		noPhysics = false;
		setNoGravity(false);
		flying = false;
	}

	/** v0.18.11: flying the line itself (else on its way there or back). */
	private boolean strikeOn;

	/** Out to the line and home along an open way ({@link SentryTrip}); the run itself is a set line, over what stands in it. */
	private void tickStrike() {
		int warn = com.projecthero.mod.ironman.ability.era1.EraThreeArsenal.STRIKE_WARN_TICKS, run = com.projecthero.mod.ironman.ability.era1.EraThreeArsenal.STRIKE_RUN_TICKS;
		strikeAge++;
		setNoGravity(true);
		flying = true;
		if (strikeAge > warn + run) { // home
			strikeOn = false;
			if (!sentSomewhere()) {
				endStrike();
				if (mode() == REGULAR) {
					restHere();
				}
				return;
			}
			if (travel(null, strikeHome)) {
				setYRot(strikeYaw);
				setYHeadRot(strikeYaw);
				endStrike();
				IronManSounds.play(this, IronManSounds.CLAMP, 0.6f, 0.8f);
			} else if (trip.shutIn() || trip.waited() > HOME_WAIT) {
				post = null; // its place was built over meanwhile: here will do
				endStrike();
			}
			return;
		}
		Vec3 to = com.projecthero.mod.ironman.ability.era1.EraThreeArsenal.strikePath(strikeAt, strikeWay, strikeHeight, Math.max(warn, strikeAge));
		if (level() instanceof ServerLevel sl && !sl.isPositionEntityTicking(BlockPos.containing(to))) {
			to = position(); // the edge of the running world: it would freeze out there, so it waits here for the way back
		}
		if (!strikeOn) {
			strikeOn = travel(null, to) || distanceToSqr(to) < 9 && clearTo(to);
			return;
		}
		if (strikeAge > warn) {
			getEntityData().set(FIRING, true);
			firePose = 6;
		}
		Vec3 line = to;
		for (int up = 2; up <= 8 && !clearTo(to); up += 2) {
			to = line.add(0, up, 0);
		}
		if (!clearTo(to)) {
			to = position(); // under a roof, behind a hill: it holds, and flies on when the line is in the open again
		}
		Vec3 v = to.subtract(position());
		setDeltaMovement(Vec3.ZERO);
		if (v.horizontalDistanceSqr() > 0.0025) {
			setYRot((float) (Mth.atan2(v.z, v.x) * (180.0 / Math.PI)) - 90f);
			setYHeadRot(getYRot());
		}
		setPos(to.x, to.y, to.z);
	}

	// ------------------------------------------------------------------ v0.18.11 (user): trips never go through blocks

	/** A place it can't get back to for this long isn't its place any more. */
	private static final int HOME_WAIT = 200;
	private SentryTrip trip;

	/** How fast its trips are, of the usual speed: slower with a load, or on the drones' cables. */
	float pace() {
		return fallen() ? SentryFall.DRONE_PACE : load() != null ? SentryFall.CARRY_PACE : calledIn && quick ? com.projecthero.mod.ironman.extremis.ExtremisCall.PACE : 1f;
	}

	/** One tick of the way to {@code who} (or, null, to a place), coming down at {@code spot}: only ever through open air. True once there. */
	boolean travel(Entity who, Vec3 spot) {
		if (!travelling() || !trip.fits(who)) {
			trip = new SentryTrip(this, who, spot);
			IronManSounds.play(this, IronManSounds.THRUSTER, fallen() ? 0.3f : 0.7f, fallen() ? 1.8f : load() != null ? 0.8f : 1.1f);
		}
		SentryTrip t = trip;
		t.last = tickCount;
		boolean there = t.tick(spot);
		getEntityData().set(WAITING, !there && t.waiting());
		if (there) {
			trip = null;
			setDeltaMovement(Vec3.ZERO);
		}
		return there;
	}

	/** On such a trip (ticked this tick or the last)? */
	boolean travelling() {
		return trip != null && trip.last >= tickCount - 1;
	}

	/** Its trip can't even begin: it is walled in where it stands. */
	boolean tripShutIn() {
		return trip != null && trip.shutIn();
	}

	/** Ticks its trip has had no way on. */
	int tripWaited() {
		return trip == null ? 0 : trip.waited();
	}

	/** Gametests and trials: the trip it is on, in a line. */
	public String tripForTests() {
		return flight != null ? "call " + flight.describe() + " waited " + waitedOut + " shut " + flightShut : travelling() ? trip.describe() : "no trip";
	}

	/** The trip's own step. */
	void carry(Vec3 feet) {
		Vec3 v = feet.subtract(position());
		flying = true;
		setNoGravity(true);
		setDeltaMovement(v);
		setPos(feet.x, feet.y, feet.z);
		outOfTheFloor();
		if (v.horizontalDistanceSqr() > 0.0025) {
			setYRot(Mth.approachDegrees(getYRot(), (float) (Mth.atan2(v.z, v.x) * (180.0 / Math.PI)) - 90f, 25f));
			setYHeadRot(getYRot());
		}
		if (tickCount % 20 == 0 && !fallen()) {
			IronManSounds.play(this, IronManSounds.THRUSTER, 0.35f, load() != null ? 0.75f : 1.0f);
		}
	}

	/** A flying suit is reckoned a hair shorter than it is: its feet can be in the floor, and let go like that it would sink through. */
	private void outOfTheFloor() {
		for (double up = 0.035; up < 0.11 && !level().noCollision(this); up += 0.035) {
			var box = getBoundingBox().move(0, up, 0);
			if (level().noCollision(this, box)) {
				setPos(getX(), getY() + up, getZ());
			}
		}
	}

	/** The trip ran into something. */
	void bumped() {
		((ServerLevel) level()).sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 1.0, getZ(), 12, 0.3, 0.6, 0.3, 0.15);
		IronManSounds.play(this, IronManSounds.CLAMP, 0.8f, 1.1f);
	}

	/** Can its body go in a straight line to {@code feet} without touching a block? */
	boolean clearTo(Vec3 feet) {
		Vec3 d = feet.subtract(position());
		int n = Math.max(1, Mth.ceil(d.length() / 0.5));
		var box = getDimensions(getPose()).makeBoundingBox(position()).deflate(0.02);
		for (int i = 1; i <= n; i++) {
			if (!level().noCollision(this, box.move(d.scale(i / (double) n)))) {
				return false;
			}
		}
		return true;
	}

	/** v0.18.11 (synced): it is on its way somewhere and there is no way in right now. */
	public boolean waitingOutside() {
		return getEntityData().get(WAITING);
	}

	private void setPhase(int p) {
		if (guest != null && p != PHASE_STEP_IN && p != PHASE_WRAP) {
			dropGuest(); // (something else came first)
		}
		phase = p;
		phaseTicks = 0;
		fromAfar = false;
		settling = false;
		if (p != PHASE_IDLE) {
			duty = null; // v0.18.11 (user): called, put on, lent or sent home: that ends what it was doing by itself
		}
		if (p != PHASE_IDLE) {
			setOff(false); // called, put on or sent: that wakes it
			wake();
		}
	}

	/**
	 * v0.18.11: whatever it is told to do, it must be able to do. Past the simulation distance a suit is there but stands still: a call,
	 * or being taken off a pet, was answered and never happened. Its land ticks for a while from now (in flight it keeps asking).
	 */
	private void wake() {
		if (level() instanceof ServerLevel && !isRemoved()) {
			com.projecthero.mod.ironman.suit.EraThreeCall.escort(this);
		}
	}

	/** Does it get its ticks where it stands? */
	boolean awake() {
		return level() instanceof ServerLevel sl && sl.isPositionEntityTicking(blockPosition());
	}

	/** Server: repulsor shots fired since this entity was created (gametests). */
	public int shotsFired() {
		return shotsFired;
	}

	/** Server: punches thrown since this entity was created (gametests). */
	public int punches() {
		return punches;
	}

	/** Server: the light block this suit currently placed, or null. */
	public BlockPos lightPos() {
		return lightPos;
	}

	public LivingEntity currentTarget() {
		return target;
	}

	public static Component modeName(int mode) {
		return Component.translatable("message.projecthero.ironman.sentry.mode." + switch (mode) {
			case DEFENSIVE -> "defensive";
			default -> "regular";
		});
	}

	/** v0.17.7 (user): this sentry's mode name -- the Silver Centurion calls its modes Stay and Defense. */
	public Component modeLabel() {
		if (!modeSentry()) {
			return modeName(mode());
		}
		return Component.translatable("message.projecthero.ironman.sentry.mode." + switch (mode()) {
			case DEFENSIVE -> "defense";
			default -> "stay";
		});
	}

	/**
	 * v0.17.7 (user): is this the Mk VII Silver Centurion? It keeps the shared sentry (step out, powered, walk back in) with its own rules
	 * ({@link #tickCenturion}): Stay ({@link #REGULAR}) holds its spot and shoots hostiles that come in range, Defense ({@link #DEFENSIVE})
	 * goes with its owner and guards them -- shoots whatever hurts them or whatever they attack, plants itself in front of them and draws it
	 * off them. No auto-defend switching (the owner picks the mode).
	 */
	public boolean centurion() {
		return com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.SUIT.equals(suitId());
	}

	/**
	 * v0.17.7 Mk VI round (user: "give it the same sentry as the Mark 7 ... using this suit's model and weapons"): the Centurion's
	 * sentry rules generalised by suit ({@code EraOneMk7Moves.MODE_SENTRY_SUITS}: the Mk VII and the Mk VI) -- powered and lit, Stay /
	 * Defense, right-click walks you in, the unsuited C / Sneak+C controls. Only the guns differ ({@link #engageCenturion}).
	 */
	public boolean modeSentry() {
		return com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.MODE_SENTRY_SUITS.contains(suitId());
	}

	/** v0.17.7 (user): the next mode (Sneak + right-click, or the Centurion's unsuited C), with its name on the action bar. */
	public void cycleMode(ServerPlayer owner) {
		command = null; // v0.18.11: a mode picked by hand ends the Legion Command's order
		returning = false;
		setMode(mode() + 1);
		endAuto(); // the owner picked a mode: no going back to the pre-fight one
		target = null;
		if (mode() == DEFENSIVE) {
			rescueArmed = owner.getHealth() > RESCUE_HEALTH;
		}
		IronManSounds.play(this, IronManSounds.WEAPON_SELECT, 0.8f, 1.0f + mode() * 0.1f);
		owner.displayClientMessage(Component.translatable("message.projecthero.ironman.sentry.mode", modeLabel())
				.withStyle(ChatFormatting.AQUA), true);
	}

	/**
	 * v0.17.7 (user) the Centurion's way back in (its plain right-click, or Sneak+C unsuited): within {@link #STEP_REACH} the back
	 * opens and the owner walks in (the shared step-in). False if it is busy or too far.
	 */
	public boolean recall(ServerPlayer owner) {
		if (phase != PHASE_IDLE || isRemoved() || !canWrap(owner) || owner.distanceTo(this) > STEP_REACH) {
			return false;
		}
		beginStepIn(owner, sideFor(owner));
		return true;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(HEAD, ItemStack.EMPTY);
		builder.define(CHEST, ItemStack.EMPTY);
		builder.define(LEGS, ItemStack.EMPTY);
		builder.define(FEET, ItemStack.EMPTY);
		builder.define(ENERGY, 0f);
		builder.define(INTEGRITY, 0f);
		builder.define(MODE, (byte) REGULAR);
		builder.define(OPEN, false);
		builder.define(BACK, false);
		builder.define(FIRING, false);
		builder.define(FLYING, false);
		builder.define(OFF, false);
		builder.define(CHARGE, 0f);
		builder.define(OWNER, Optional.empty());
		builder.define(TARGET_ID, -1);
		builder.define(SHOTS, 0);
		builder.define(BUSY, false);
		builder.define(STEPPER, -1);
		builder.define(STEP_KIND, (byte) STEP_NONE);
		builder.define(AUTO, false);
		builder.define(STEP_TICK, 0);
		builder.define(WRECKED, false);
		builder.define(CLOAK, true);
		builder.define(WAITING, false);
		builder.define(DOWN, 0);
		builder.define(REACHING, false);
		builder.define(KNEELING, false);
		builder.define(RACK, Optional.empty());
	}

	/**
	 * v0.16.7 (user) Hulkbuster fixes: a never-added, client-side stand-in drawn as {@code suitId}'s body -- the Suit
	 * Platform rack and the screens' previews draw the Hulkbuster this way (its real body, not the old player armour).
	 */
	public static IronManSentryEntity displayModel(Level level, String suitId) {
		IronManSentryEntity s = new IronManSentryEntity(IronManEntityTypes.SENTRY, level);
		s.suitId = suitId;
		s.setOnGround(true);
		s.setIntegrity(IronManEnergy.maxIntegrity(suitId));
		return s;
	}

	/** v0.16.7 (user): is this the Hulkbuster (its climb-out / climb-in, its wreck)? */
	public boolean hulkbuster() {
		return com.projecthero.mod.ironman.crate.HulkbusterCrate.SUIT_ID.equals(suitId());
	}

	/** v0.18.11: either Hulkbuster, which closes round whatever else is worn. */
	private boolean outer() {
		return com.projecthero.mod.ironman.HulkbusterInnerSuit.outer(suitId());
	}

	/** v0.18.11: only somebody with no suit on is rescued or caught (a Hulkbuster V2 could close round another suit). */
	private boolean canRescue(ServerPlayer p) {
		if (com.projecthero.mod.squad.SquadKnockdown.isKnocked(p)) {
			return false; // (they are helped up first: SentryRevive)
		}
		if (swap && IronManArmor.wearingAnyIronMan(p)) {
			return p.level() == level() && !broken() && SuitSwap.canLeave(p); // v0.18.11 (user): what they wear comes off for it
		}
		return canWrap(p) && !IronManArmor.wearingAnyIronMan(p);
	}

	/** v0.16.7 (user): the synced tick of the Hulkbuster climb out / in (see {@link #stepKind}). */
	public int climbTick() {
		return getEntityData().get(STEP_TICK);
	}

	/** v0.16.7 (user): a wrecked Hulkbuster still in its reboot cooldown. */
	public boolean wrecked() {
		return getEntityData().get(WRECKED);
	}

	/** v0.16.7 (user) (server): ticks until a wrecked Hulkbuster reboots, 0 when it is not wrecked. */
	public int wreckTicksLeft() {
		return wreckUntil <= 0L ? 0 : (int) Math.max(0L, wreckUntil - level().getGameTime());
	}

	/** v0.15.15: entity id of the player being walked out of / into this suit, or -1. */
	public int stepperId() {
		return getEntityData().get(STEPPER);
	}

	/** v0.15.15: {@link #STEP_NONE} .. {@link #STEP_WRAP}. */
	/**
	 * v0.17.7 (user: "when the player presses shift+C they immediately climb out of the armour and there is no animation"): the climb is
	 * started with Shift still held, and vanilla drops a sneaking passenger on the next tick -- so the climb-out (and climb-in) was cut
	 * to nothing. A climbing pilot can't sneak off ({@code PlayerMixin#wantsToStopRiding}); the whole animation plays.
	 */
	public boolean holdsClimber(Entity e) {
		int kind = stepKind();
		return hulkbuster() && e.getId() == stepperId() && (kind == STEP_CLIMB_OUT || kind == STEP_CLIMB_IN || kind == STEP_WRAP);
	}

	public int stepKind() {
		return getEntityData().get(STEP_KIND);
	}

	/** v0.18.11 (synced): not to be seen here: somebody has it on, or it is in the air in parts. */
	public boolean away() {
		int kind = stepKind();
		return kind == STEP_LENT || kind == STEP_PET || kind == STEP_PARTS || kind == STEP_PARTS_BACK || com.projecthero.mod.omnitrix.alien.upgrade.UpgradeSuits.pilot(this) != null;
	}

	/** Its parts have begun to go on. */
	boolean partsDocking() {
		return parts != null && parts.docking();
	}

	/** v0.18.11 (synced): going onto, worn by or coming off a dog. */
	public boolean onPet() {
		int kind = stepKind();
		return kind >= STEP_PET_ON && kind <= STEP_PET_OFF || risingOffPet() || overPet();
	}

	/** v0.18.11 (synced): over a pet, folding itself round it (or, called back, off it again). */
	public boolean overPet() {
		int kind = stepKind();
		return kind == STEP_PET_ABOVE || kind == STEP_PET_ABOVE_OFF;
	}

	/** v0.18.11 (synced): climbing off the dog. */
	boolean risingOffPet() {
		int kind = stepKind();
		return kind == STEP_PET_RISE || kind == STEP_PET_RISE_QUICK;
	}

	/** v0.15.15: in Defensive only because its owner got hurt. */
	public boolean autoDefending() {
		return getEntityData().get(AUTO);
	}

	/** v0.15.15 (server): the mode an auto-defend goes back to, or -1. */
	public int modeBeforeFight() {
		return prevMode;
	}

	/** v0.15.15 (server): the dock a send-home is flying to, or null. */
	public BlockPos homeDock() {
		return homeDock;
	}

	void setStepper(Entity p, int kind) {
		getEntityData().set(STEPPER, p == null || kind == STEP_NONE ? -1 : p.getId());
		getEntityData().set(STEP_KIND, (byte) (p == null && kind != STEP_BLOWN ? STEP_NONE : kind));
	}

	private void endAuto() {
		prevMode = -1;
		getEntityData().set(AUTO, false);
	}

	// ------------------------------------------------------------------ interaction

	@Override
	public InteractionResult interact(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND) {
			return InteractionResult.PASS;
		}
		if (level().isClientSide()) { // v0.18.12: an empty hand may be getting in (the server says)
			return isOwner(player) || player.getMainHandItem().isEmpty() ? InteractionResult.SUCCESS : InteractionResult.PASS;
		}
		if (!(player instanceof ServerPlayer sp)) {
			return InteractionResult.PASS;
		}
		ItemStack held = sp.getItemInHand(hand);
		if ((held.is(net.minecraft.world.item.Items.IRON_INGOT) || held.is(net.minecraft.world.item.Items.IRON_BLOCK)) && ironRepair(sp, held)) {
			return InteractionResult.SUCCESS;
		}
		if (!isOwner(sp)) { // v0.18.12 (user): a squad mate gets in by themselves
			return SentryGuests.click(sp, this) ? InteractionResult.SUCCESS : InteractionResult.CONSUME;
		}
		if (sp.isShiftKeyDown() && holds()) { // v0.18.11 (user): a second of it powers the suit down; let go sooner, it is the plain click
			power.press(sp);
			return InteractionResult.SUCCESS;
		}
		return use(sp, sp.isShiftKeyDown()) ? InteractionResult.SUCCESS : InteractionResult.CONSUME;
	}

	/** v0.18.11: a Sentry Mode suit at 0 integrity -- it can't be put on, called or sent until it is repaired. */
	public boolean broken() {
		return modeSentry() && !hulkbuster() && integrity() <= 0f;
	}

	/** v0.18.11: iron onto a broken Sentry Mode suit (owner or a squad mate), at the standing suit's rates. The rest is a Suit Platform's job. */
	public boolean ironRepair(ServerPlayer p, ItemStack iron) {
		ServerPlayer owner = level() instanceof ServerLevel sl ? owner(sl) : null;
		if (!broken() || phase != PHASE_IDLE && (fall == null || !fall.rests()) || !isOwner(p) && (owner == null || !com.projecthero.mod.squad.Squads.areAllies(owner, p))) {
			return false;
		}
		if (com.projecthero.mod.ironman.HulkbusterHealth.refusesRepairs(p)) {
			return true; // (user) no repairs out of a Hulkbuster; it has said so
		}
		float max = IronManEnergy.maxIntegrity(suitId());
		setIntegrity(Math.min(max, iron.is(net.minecraft.world.item.Items.IRON_BLOCK) ? com.projecthero.mod.ironman.crate.StandingSuitEntity.BLOCK_REPAIR
				: com.projecthero.mod.ironman.crate.StandingSuitEntity.INGOT_REPAIR));
		if (!p.getAbilities().instabuild) {
			iron.shrink(1);
		}
		((ServerLevel) level()).sendParticles(ParticleTypes.CRIT, getX(), getY() + 1.0, getZ(), 14, 0.3, 0.5, 0.3, 0.2);
		level().playSound(null, getX(), getY(), getZ(), SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.6f, 1.2f);
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.standing_suit.repaired", Math.round(integrity()), Math.round(max),
				Math.round(100f * integrity() / Math.max(1f, max))).withStyle(ChatFormatting.AQUA), true);
		if (fall != null) { // v0.18.11: up it gets, if there is anything in its reactor
			if (reactorCharge() > 0f) {
				getUp();
			} else {
				fall.nowEmpty();
			}
		}
		return true;
	}

	/**
	 * The owner's right-click (public for the gametests). Right-click opens / closes the back. Sneak + right-click: on the
	 * OPEN suit, step into it (the walk-in animation, then it closes around you); on the closed suit, cycle the mode.
	 * Ignored while the suit is busy (stepping out, closing around someone, flying to the rescue).
	 */
	public boolean use(ServerPlayer owner, boolean sneak) {
		if (fall != null && fall.rests() && !isRemoved()) { // v0.18.11 (user): lying there after a House Party
			if (sneak) {
				for (ItemStack piece : packIntoCrate()) {
					IronManSuitUpManager.giveBack(owner, piece);
				}
				IronManSounds.play(owner, IronManSounds.RELEASE, 0.8f, 0.8f);
				com.projecthero.mod.ironman.suit.EmergencyExit.say(owner, "packed");
				return true;
			}
			if (integrity() <= 0f) {
				com.projecthero.mod.ironman.suit.EmergencyExit.say(owner, "iron");
				return false;
			}
			getUp();
			return true;
		}
		if (phase != PHASE_IDLE || isRemoved() || strikeHome != null) {
			return false;
		}
		if (hulkbuster() && sneak && (wreckUntil > 0L || integrity() <= 0f)) {
			// v0.17.7 (user): Shift + right-click an emptied Hulkbuster -- all 3 pod charges for 15% and up to 3 pieces, working again
			return fieldRepair(owner);
		}
		if (broken()) { // v0.18.11: iron gets it going again; sneak + right-click takes it apart for a Suit Platform or a Gantry
			if (sneak) {
				for (ItemStack piece : packIntoCrate()) {
					IronManSuitUpManager.giveBack(owner, piece);
				}
				IronManSounds.play(owner, IronManSounds.RELEASE, 0.8f, 0.8f);
				com.projecthero.mod.ironman.suit.EmergencyExit.say(owner, "packed");
				return true;
			}
			com.projecthero.mod.ironman.suit.EmergencyExit.say(owner, "iron");
			return false;
		}
		if (wreckUntil > 0L) { // v0.16.7 (user): a wrecked Hulkbuster is down until it reboots
			owner.displayClientMessage(Component.translatable("message.projecthero.ironman.hb_wreck.rebooting",
					(wreckTicksLeft() + 19) / 20).withStyle(ChatFormatting.RED), true);
			return false;
		}
		if (hulkbuster()) {
			// v0.17.7 (user: "hulkbuster sentry mode should be an unpowered sentry mode similar to the mark 1"): a right-click (sneaking or
			// not) opens the back and you climb up and in -- no modes to cycle
			if (!canWrap(owner) || owner.distanceTo(this) > STEP_REACH) {
				owner.displayClientMessage(Component.translatable("message.projecthero.ironman.sentry.cant_enter")
						.withStyle(ChatFormatting.RED), true);
				return false;
			}
			if (!isOpen()) {
				setOpen(true);
				IronManSounds.play(this, IronManSounds.RELEASE, 0.8f, 1.0f);
			}
			beginStepIn(owner);
			return true;
		}
		if ((sneak || crated) && isOpen()) { // v0.16.7 (user): in its drop crate a plain right-click steps in too
			if (!canWrap(owner) || owner.distanceTo(this) > STEP_REACH) {
				owner.displayClientMessage(Component.translatable("message.projecthero.ironman.sentry.cant_enter")
						.withStyle(ChatFormatting.RED), true);
				return false;
			}
			beginStepIn(owner, sideFor(owner));
			return true;
		}
		if (sneak && off()) {
			owner.displayClientMessage(Component.translatable("message.projecthero.ironman.sentry.hold_to_wake").withStyle(ChatFormatting.AQUA), true);
			return true;
		}
		if (sneak) {
			cycleMode(owner);
			return true;
		}
		if (modeSentry()) {
			// v0.17.7 (user): the Silver Centurion's (and, Mk VI round, the Mk VI's) plain right-click walks you straight back in (like the Mk I / Mk II standing suit)
			if (!recall(owner)) {
				owner.displayClientMessage(Component.translatable("message.projecthero.ironman.sentry.cant_enter")
						.withStyle(ChatFormatting.RED), true);
				return false;
			}
			return true;
		}
		boolean open = !isOpen();
		setOpen(open);
		IronManSuitUpSounds.play(this, open ? IronManSuitUpSounds.SUIT_OPEN : IronManSuitUpSounds.SUIT_CLOSE, 1.0f, 1.0f);
		if (open) {
			owner.displayClientMessage(Component.translatable("message.projecthero.ironman.sentry.opened")
					.withStyle(ChatFormatting.AQUA), true);
		}
		return true;
	}

	// ------------------------------------------------------------------ tick

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			clientTick();
			return;
		}
		ServerLevel level = (ServerLevel) level();
		if (linger > 0) {
			if (--linger == 0) {
				discard();
			}
			return;
		}
		if (tickCount == 1 && staleCopy(level)) {
			return;
		}
		if (tickCount % 20 == 1) {
			recordPosition(level); // v0.17.7 (user): the Micro-Repeaters can recall it even once its chunk unloads
		}
		if (pieceCount() == 0) {
			discard();
			return;
		}
		if (com.projecthero.mod.ironman.item.RetiredLeviathanItem.isRetired(stacks[0], stacks[1], stacks[2], stacks[3])) {
			// v0.18.11: a Leviathan parked in an old world: its materials, to its owner or where it stood
			com.projecthero.mod.ironman.item.RetiredLeviathanItem.handOver(level, position(), owner(level), List.of(takeAll()));
			finish();
			return;
		}
		if (getY() < level.getMinBuildHeight() - 16) {
			onBelowWorld();
			return;
		}
		if (com.projecthero.mod.omnitrix.alien.upgrade.UpgradeSuits.holds(this)) { tickBody(level); return; } // v0.18.11: Ben 10's Upgrade is in it
		phaseTicks++;
		if (fireCooldown > 0) {
			fireCooldown--;
		}
		if (firePose > 0 && --firePose == 0) {
			getEntityData().set(FIRING, false);
		}
		ServerPlayer owner = owner(level);
		power.tick(owner);
		tickBody(level);
		if (wrecked()) {
			tickWreck(level, owner);
		}
		if (strikeHome != null && phase == PHASE_IDLE && !wrecked()) { // v0.18.11
			tickStrike();
			getEntityData().set(FLYING, flying);
			return;
		}
		if (strikeHome != null) {
			endStrike(); // called away, or wrecked on the run
		}
		if (load() != null && (phase != PHASE_IDLE || duty == null || !duty.heavyDuty())) {
			ejectPassengers(); // v0.18.11: called away with one in its arms: it lets go, and the drones come for that one
		}
		switch (phase) {
			case PHASE_EJECT -> {
				if (hulkbuster()) {
					tickClimbOut(level, owner); // v0.16.7 (user): out of the BACK, climbing
				} else {
					tickEject(level, owner);
				}
			}
			case PHASE_STEP_IN -> tickStepping(level, guest == null ? owner : guestHere(level));
			case PHASE_WRAP -> tickWrap(level, guest == null ? owner : guestHere(level));
			case PHASE_RESCUE -> tickRescue(level, owner);
			case PHASE_ARRIVE -> tickArrive(level, owner);
			case PHASE_HOME -> tickHome(level, owner);
			case PHASE_CATCH -> tickCatch(level, owner);
			case PHASE_FLY_ON -> tickFlyOn(level, owner);
			case PHASE_LEND -> tickLend(level, owner);
			case PHASE_SLIP -> tickSlip(level, owner);
			case PHASE_DOWN -> {
				if (fall != null) {
					fall.tick(level, owner);
				} else {
					setPhase(PHASE_IDLE);
				}
			}
			case PHASE_CROSS -> {
				if (cross != null) {
					cross.tick(level);
				} else {
					breakOff(null);
				}
			}
			default -> tickIdle(level, owner);
		}
		if (!isRemoved()) {
			getEntityData().set(FLYING, flying && (!fallen() || downStage() == SentryFall.SPUTTER)); // (nothing burns while the drones carry it)
			if (waitingOutside() && !travelling() && parts == null) {
				getEntityData().set(WAITING, false);
			}
		}
	}

	/**
	 * v0.18.11: only a crash between two saves can leave the same suit in two dimensions. Of the two, the one the record doesn't name goes, as
	 * soon as both are there to be seen.
	 */
	private boolean staleCopy(ServerLevel level) {
		var known = com.projecthero.mod.ironman.data.StarkSentryRegistry.get(level.getServer()).get(getUUID()).orElse(null);
		if (known == null || known.dimension() == level.dimension()) {
			return false;
		}
		ServerLevel other = level.getServer().getLevel(known.dimension());
		if (other == null || !(other.getEntity(getUUID()) instanceof IronManSentryEntity twin) || twin.isRemoved()) {
			return false;
		}
		com.projecthero.mod.ProjectHeroMod.LOGGER.warn("Iron Man suit {} is in {} already: the old copy in {} goes", getUUID(), known.dimension().location(),
				level.dimension().location());
		discard();
		twin.recordPosition(other);
		return true;
	}

	/** The owner if they are online, alive and in this dimension (found by level so mock players count), else null. */
	ServerPlayer owner(ServerLevel level) {
		if (ownerId == null) {
			return null;
		}
		Player p = level.getPlayerByUUID(ownerId);
		return p instanceof ServerPlayer sp && sp.isAlive() && !sp.isRemoved() && !sp.isSpectator() ? sp : null;
	}

	/** The suit's facing as a flat unit vector. */
	private Vec3 forward() {
		return Vec3.directionFromRotation(0f, getYRot());
	}

	/**
	 * v0.15.15: walk {@code owner} along a path -- {@code at} is where they should be this tick, {@code next} where they
	 * should be next tick. Moved by velocity (so their client plays its own walk cycle, smoothly); an owner who is
	 * {@link #STEP_SNAP} or more off the path (blocked, or not simulated at all) is put on it.
	 */
	private void guide(ServerLevel level, ServerPlayer owner, Vec3 at, Vec3 next, float yaw) {
		Vec3 off = at.subtract(owner.position());
		if (off.horizontalDistance() > STEP_SNAP || Math.abs(off.y) > 1.2) {
			owner.teleportTo(level, at.x, at.y, at.z, yaw, owner.getXRot());
			owner.setDeltaMovement(Vec3.ZERO);
			return;
		}
		Vec3 v = next.subtract(owner.position()).multiply(1, 0, 1);
		double len = v.length();
		if (len > STEP_WALK_SPEED * 1.5) {
			v = v.scale(STEP_WALK_SPEED * 1.5 / len);
		}
		owner.setDeltaMovement(v.x, owner.onGround() ? 0.0 : Math.min(0.0, owner.getDeltaMovement().y), v.z);
		owner.hurtMarked = true;
	}

	/**
	 * v0.18.11 (user, from the film): the front opens and the owner walks FORWARD out of it -- the body locked to the suit's
	 * facing (client), {@link #STEP_OUT_DIST} blocks over {@link #STEP_OUT_TICKS} -- then it closes behind them. An owner who
	 * has already got well clear (thrown, teleported) is just let go.
	 */
	private void tickEject(ServerLevel level, ServerPlayer owner) {
		walk(Vec3.ZERO);
		if (phaseTicks == EJECT_SHUT_TICK) { // v0.18.11: from the boots up, while they are still on their last steps
			setOpen(false);
			sealing = 0;
		}
		tickSealing();
		if (owner != null && !stepReleased && owner.distanceTo(this) > 2.6) {
			stepReleased = true;
		}
		if (owner != null && !stepReleased && phaseTicks < EJECT_CLOSE_TICK) {
			Vec3 fwd = forward().scale(back() ? -1.0 : 1.0);
			if (phaseTicks < EJECT_PUSH_TICK) {
				setStepper(owner, STEP_WRAP); // held inside while the front opens
				if (phaseTicks == 3 || phaseTicks == 6 || phaseTicks == 9) {
					IronManSuitUpSounds.playOn(this, 1.0, 0, IronManSuitUpSounds.UNLOCK, 0.6f, 0.9f + phaseTicks * 0.05f);
				}
				guide(level, owner, position(), position(), getYRot());
			} else {
				setStepper(owner, STEP_OUT);
				float t0 = Math.min(1f, (phaseTicks - EJECT_PUSH_TICK) / (float) STEP_OUT_TICKS);
				float t1 = Math.min(1f, (phaseTicks + 1 - EJECT_PUSH_TICK) / (float) STEP_OUT_TICKS);
				Vec3 at = position().add(fwd.scale(stepOutDist * smooth(t0)));
				Vec3 next = position().add(fwd.scale(stepOutDist * smooth(t1)));
				guide(level, owner, at, next, getYRot());
				if (t0 < 1f && phaseTicks % 7 == 0) {
					level.playSound(null, owner.getX(), owner.getY(), owner.getZ(), SoundEvents.ARMOR_EQUIP_IRON.value(),
							SoundSource.PLAYERS, 0.2f, 0.8f + level.random.nextFloat() * 0.2f);
				}
			}
		} else {
			setStepper(null, STEP_NONE);
		}
		if (phaseTicks >= EJECT_CLOSE_TICK) {
			if (owner != null && !stepReleased) {
				// v0.18.11: a client that lagged behind the walk is put clear of the plates before they close
				Vec3 clear = position().add(forward().scale(back() ? -stepOutDist : stepOutDist));
				if (owner.position().subtract(clear).horizontalDistance() > 0.35) {
					owner.teleportTo(level, clear.x, owner.getY(), clear.z, owner.getYRot(), owner.getXRot());
				}
			}
			closeAfterEject(owner);
		}
	}

	/**
	 * v0.18.11: is there room for {@code owner} {@code dist} blocks in front of the suit (and ground to stand on)? If not, turn
	 * on the spot to the nearest side that has it; else shorten the walk. Returns the distance to walk (0 = boxed in: the suit
	 * opens and closes round them where they stand and they are left on the spot).
	 */
	private double turnToRoom(ServerLevel level, ServerPlayer owner, double dist) {
		float base = getYRot();
		var dims = owner.getDimensions(net.minecraft.world.entity.Pose.STANDING);
		float[] turns = { 0f, 45f, -45f, 90f, -90f, 135f, -135f, 180f };
		for (int pass = 0; pass < 3; pass++) {
			double d = pass == 2 ? dist * 0.65 : dist;
			for (float turn : turns) {
				Vec3 fwd = Vec3.directionFromRotation(0f, base + turn);
				Vec3 at = position().add(fwd.scale(d));
				boolean clear = level.noCollision(owner, dims.makeBoundingBox(at.add(0, 0.05, 0)).deflate(0.02))
						&& level.noCollision(owner, dims.makeBoundingBox(position().add(fwd.scale(d * 0.5)).add(0, 0.05, 0)).deflate(0.02));
				boolean ground = !level.noCollision(owner, dims.makeBoundingBox(at.add(0, -1.1, 0)));
				if (clear && (ground || pass > 0)) {
					if (turn != 0f) {
						setYRot(base + turn);
						setYHeadRot(base + turn);
					}
					return d;
				}
			}
		}
		return 0.0;
	}

	/** v0.18.11: can {@code owner} stand {@link #STEP_FRONT} in front of (or behind) the suit as it faces now, on solid ground, with the way clear? */
	private boolean roomAt(ServerLevel level, ServerPlayer owner, boolean behind) {
		var dims = owner.getDimensions(net.minecraft.world.entity.Pose.STANDING);
		Vec3 way = forward().scale(behind ? -STEP_FRONT : STEP_FRONT);
		Vec3 at = position().add(way);
		return level.noCollision(owner, dims.makeBoundingBox(at.add(0, 0.05, 0)).deflate(0.02))
				&& level.noCollision(owner, dims.makeBoundingBox(position().add(way.scale(0.5)).add(0, 0.05, 0)).deflate(0.02))
				&& !level.noCollision(owner, dims.makeBoundingBox(at.add(0, -1.1, 0)));
	}

	/**
	 * v0.18.11 (user: "enter from the back and the front"): which side opens for {@code owner} -- true = the back. The one they are nearer
	 * to; the other if that one has no room; the front (which then turns to a side that has it, {@link #turnToRoom}) if neither has. A
	 * suit that already stands open, or is still shutting, keeps to its side.
	 */
	public boolean sideFor(ServerPlayer owner) {
		if (hulkbuster() || crated || !(level() instanceof ServerLevel level)) {
			return false;
		}
		if (isOpen()) {
			return back();
		}
		if (sealing()) {
			return false;
		}
		boolean behind = owner.position().subtract(position()).dot(forward()) < 0.0;
		return roomAt(level, owner, behind) ? behind : roomAt(level, owner, !behind) && !behind;
	}

	/** v0.18.11: a front plate locking home. */
	private void plateClick(float pitch) {
		IronManSuitUpSounds.playOn(this, 1.0, 0, IronManSuitUpSounds.LOCK, 0.6f, pitch);
	}

	/** v0.18.11: the closing's sounds, in step with the plates ({@link SentryPlates}); {@code t} ticks since it started. */
	private void closingSound(int t) {
		if (t == 1) {
			IronManSuitUpSounds.play(this, IronManSuitUpSounds.SUIT_CLOSE, 0.9f, 1.0f);
		}
		if (SentryPlates.clicks(t)) {
			plateClick(1.0f + t * 0.02f);
		}
		if (!back() && t == (catching() ? SentryPlates.CATCH_FACE_DROP : SentryPlates.FACE_DROP_TICK)) {
			IronManSuitUpSounds.playOn(this, 1.6, 0, IronManSuitUpSounds.SLIDE, 0.5f, 1.2f);
		}
		if (t == SentryPlates.lastShut(back(), catching())) {
			IronManSuitUpSounds.playOn(this, 1.6, 0, back() ? IronManSuitUpSounds.LOCK_HEAVY : IronManSuitUpSounds.FACEPLATE_SHUT, 1.0f, 1.0f); // from behind: the nape plate
		}
	}

	/** v0.18.11: is it still sealing its front behind the owner? It holds still until it has; any call back in stops it. */
	public boolean sealing() {
		return sealing >= 0;
	}

	private boolean tickSealing() {
		if (sealing < 0) {
			return false;
		}
		if (isOpen()) {
			sealing = -1;
			return false;
		}
		closingSound(++sealing);
		if (sealing >= SentryPlates.CLOSE_TICKS) {
			sealing = -1;
			if (powered()) {
				IronManSuitUpSounds.playOn(this, 1.2, 0, IronManSuitUpSounds.REACTOR_ON, 0.5f, 1.2f);
			}
		}
		flying = false;
		walk(Vec3.ZERO);
		return true;
	}

	/** The owner is out: the front closes, then it stands (or flies itself home on a send-home). */
	private void closeAfterEject(ServerPlayer owner) {
		setStepper(null, STEP_NONE);
		stepReleased = false;
		climbEnd = -1;
		setOpen(false);
		if (hulkbuster()) {
			IronManSounds.play(this, IronManSounds.CLAMP, 0.8f, 1.1f);
		} else if (sealing < 0) {
			sealing = 0;
		}
		rescueArmed = owner != null && owner.getHealth() > RESCUE_HEALTH;
		if (homeDock != null) {
			setPhase(PHASE_HOME); // send-home: closed, now it flies itself to its platform
			homeSpeed = 0.0;
			homeSkyward = false;
			clearLight();
		} else {
			setPhase(PHASE_IDLE);
		}
	}

	// ------------------------------------------------------------------ v0.16.7 (user): the Hulkbuster climb

	/** The climb-out finished (or was cut short) on this phase tick; -1 = still climbing. */
	private int climbEnd = -1;
	/** The back closes this many ticks after the pilot is down. */
	public static final int CLIMB_CLOSE_DELAY = 8;
	/** v0.16.7 (user): the phase tick a Hulkbuster climb-out (pilot still inside at deploy) has closed its back by. */
	public static final int CLIMB_OUT_CLOSE_TICK = HulkbusterClimb.OUT_TICKS + 1 + CLIMB_CLOSE_DELAY;

	/**
	 * v0.16.7 (user): "the player needs to come out from the back of the suit ... add an animation of the player climbing
	 * out the suit since its so big". The back swings open and the owner -- riding the suit, carried along
	 * {@link HulkbusterClimb#out} -- reaches up for the rim, pulls up and over it, crawls out along the open plate, hops
	 * off and drops to the ground {@link HulkbusterClimb#DROP_BACK} behind it, facing away; then the back closes. Their
	 * limbs are keyed to the same synced tick on every client ({@code HulkbusterClimbPose}). Unhurtable meanwhile; Sneak
	 * lets go early (they land at the drop spot).
	 */
	private void tickClimbOut(ServerLevel level, ServerPlayer owner) {
		walk(Vec3.ZERO);
		int climb = phaseTicks - 1;
		if (climb == 0 && owner != null && owner.getVehicle() != this && owner.distanceTo(this) < 1.2) {
			climbedIn = false;
			owner.stopRiding();
			getEntityData().set(STEP_TICK, 0);
			setStepper(owner, STEP_CLIMB_OUT);
			owner.setYRot(getYRot() + 180f); // looking out of the back (the ride's teleport carries it to the client)
			owner.setYHeadRot(getYRot() + 180f);
			if (owner.startRiding(this, true)) {
				STEPPING.add(owner.getUUID());
			} else {
				setStepper(null, STEP_NONE);
			}
		}
		boolean riding = owner != null && owner.getVehicle() == this;
		if (climbEnd < 0) {
			if (riding && climb < HulkbusterClimb.OUT_TICKS) {
				getEntityData().set(STEP_TICK, climb);
				climbSound(level, owner, climb, true);
				return;
			}
			if (riding) {
				owner.stopRiding(); // -> getDismountLocationForPassenger: the drop spot behind the suit
			}
			if (owner != null) {
				STEPPING.remove(owner.getUUID());
				if (riding || stepperId() == owner.getId()) {
					// facing away from the suit, the way they climbed out
					owner.teleportTo(level, owner.getX(), owner.getY(), owner.getZ(), getYRot() + 180f, owner.getXRot());
					owner.setDeltaMovement(Vec3.ZERO);
				}
			}
			setStepper(null, STEP_NONE);
			climbEnd = phaseTicks;
		}
		if (phaseTicks >= climbEnd + CLIMB_CLOSE_DELAY) {
			closeAfterEject(owner);
		}
	}

	/** The climb's foley, on its beats. */
	private void climbSound(ServerLevel level, ServerPlayer owner, int tick, boolean out) {
		net.minecraft.sounds.SoundEvent s = null;
		float vol = 0.35f;
		float pitch = 0.9f + level.random.nextFloat() * 0.15f;
		if (out) {
			if (tick == 9 || tick == 15) {
				s = SoundEvents.ARMOR_EQUIP_IRON.value(); // hands on the rim
			} else if (tick == 21) {
				s = SoundEvents.ARMOR_EQUIP_NETHERITE.value(); // hauling over it
			} else if (tick == 27 || tick == 31) {
				s = SoundEvents.NETHERITE_BLOCK_STEP; // knees on the plate
			} else if (tick == HulkbusterClimb.OUT_LAND) {
				s = SoundEvents.PLAYER_SMALL_FALL;
				vol = 0.6f;
			}
		} else {
			if (tick == HulkbusterClimb.IN_ON_PLATE || tick == 16) {
				s = SoundEvents.NETHERITE_BLOCK_STEP;
			} else if (tick == 20) {
				s = SoundEvents.ARMOR_EQUIP_IRON.value();
			} else if (tick == 28) {
				s = SoundEvents.ARMOR_EQUIP_NETHERITE.value();
			}
		}
		if (s != null) {
			level.playSound(null, owner.getX(), owner.getY(), owner.getZ(), s, SoundSource.PLAYERS, vol, pitch);
		}
	}

	/** v0.16.7 (user): carry the climbing pilot along the climb path (both sides run this off the synced tick). */
	@Override
	protected void positionRider(Entity passenger, Entity.MoveFunction move) {
		if (passenger instanceof IronManSentryEntity) { // v0.18.11 (user): a fallen suit in its arms (how it hangs there is the client's: FallenSuits)
			Vec3 to = position().add(forward().scale(0.45));
			move.accept(passenger, to.x, to.y + 1.15, to.z);
			return;
		}
		int kind = stepKind();
		if (passenger.getId() == stepperId() && (kind == STEP_CLIMB_OUT || kind == STEP_CLIMB_IN || kind == STEP_WRAP)) {
			net.minecraft.world.phys.Vec2 at = kind == STEP_CLIMB_OUT ? HulkbusterClimb.out(climbTick())
					: kind == STEP_CLIMB_IN ? HulkbusterClimb.in(climbTick()) : new net.minecraft.world.phys.Vec2(0f, HulkbusterClimb.INSIDE_Y);
			Vec3 fwd = forward();
			move.accept(passenger, getX() - fwd.x * at.x, getY() + at.y, getZ() - fwd.z * at.x);
			return;
		}
		super.positionRider(passenger, move);
	}

	/** v0.16.7 (user): a climb-out (or a climb-in let go of early) lands on the ground behind; a finished climb-in inside. */
	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
		if (climbedIn) {
			return position();
		}
		Vec3 fwd = forward();
		var box = passenger.getDimensions(net.minecraft.world.entity.Pose.STANDING);
		for (double k : new double[] { 1.0, 0.8, 0.6 }) {
			Vec3 at = position().subtract(fwd.scale(HulkbusterClimb.DROP_BACK * k));
			for (double up : new double[] { 0.0, 0.5, 1.0 }) {
				Vec3 p = at.add(0, up, 0);
				if (level().noCollision(passenger, box.makeBoundingBox(p))) {
					return p;
				}
			}
		}
		return super.getDismountLocationForPassenger(passenger);
	}

	// ------------------------------------------------------------------ v0.16.7 (user): the wreck

	/**
	 * v0.16.7 (user) Hulkbuster fixes: "instead of the player taking damage the hulkbuster takes the damage almost like a
	 * titan shifter". Its integrity ran out while worn: the back blows open and the pilot is thrown out of it, and the
	 * suit is left where it stood as a wrecked Sentry -- 0 integrity, down on one knee, smoking and sparking -- that can't
	 * be stepped into for {@link #WRECK_COOLDOWN_TICKS}. Then it reboots and stands (still at 0: the Replacement Pod or a
	 * Suit Platform repairs it, the existing rules). Returns the wreck, or null if {@code player} isn't in the full suit.
	 */
	public static IronManSentryEntity wreck(ServerPlayer player) {
		String suitId = IronManArmor.wornSuitId(player);
		IronManSuit suit = suitId == null ? null : IronManSuits.byId(suitId);
		// v0.18.11: every Sentry Mode suit leaves a wreck, not just the Hulkbuster (EmergencyExit throws its wearer clear)
		boolean hb = suit != null && suit.hulkbuster();
		if (suit == null || !hb && !com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.MODE_SENTRY_SUITS.contains(suitId)
				|| !IronManArmor.wearingFullSuit(player, suitId)) {
			return null;
		}
		ServerLevel level = player.serverLevel();
		if (IronManFlight.isFlying(player)) {
			IronManFlight.setFlying(player, false);
		}
		if (player.isPassenger()) {
			player.stopRiding();
		}
		float energy = IronManEnergy.energy(player, suitId);
		IronManSentryEntity s = new IronManSentryEntity(IronManEntityTypes.SENTRY, level);
		s.ownerId = player.getUUID();
		s.getEntityData().set(OWNER, Optional.of(player.getUUID()));
		s.suitId = suitId;
		for (int i = 0; i < 4; i++) {
			ItemStack piece = player.getItemBySlot(SLOTS[i]).copy();
			IronManEnergy.stampStack(piece, energy, 0f);
			player.setItemSlot(SLOTS[i], ItemStack.EMPTY);
			s.setStack(i, piece);
		}
		s.setEnergy(energy);
		s.setIntegrity(0f);
		s.setMode(REGULAR);
		float yaw = player.getYRot();
		s.moveTo(player.getX(), player.getY(), player.getZ(), yaw, 0f);
		s.setYHeadRot(yaw);
		s.setDeltaMovement(player.getDeltaMovement().multiply(0.3, 0.5, 0.3));
		s.setOpen(true);
		s.getEntityData().set(WRECKED, true);
		if (hb) {
			s.wreckUntil = level.getGameTime() + WRECK_COOLDOWN_TICKS;
		} else {
			s.reactor = energy;
			s.setStepper(null, STEP_BLOWN);
		}
		level.addFreshEntity(s);
		IronManEnergy.setIntegrity(player, suitId, 0f);
		TonyStark.setActiveSuit(player, "");
		player.inventoryMenu.broadcastChanges();
		if (!hb) {
			s.recordPosition(level);
			return s;
		}
		// thrown out of the back
		Vec3 back = s.forward().scale(-1.0);
		var dims = player.getDimensions(net.minecraft.world.entity.Pose.STANDING);
		Vec3 out = s.position().add(back.scale(0.8)).add(0, 1.2, 0);
		if (!level.noCollision(player, dims.makeBoundingBox(out))) {
			out = s.position().add(back.scale(0.8));
			if (!level.noCollision(player, dims.makeBoundingBox(out))) {
				out = s.position();
			}
		}
		player.teleportTo(level, out.x, out.y, out.z, player.getYRot(), player.getXRot());
		player.setDeltaMovement(back.scale(0.5).add(0, 0.38, 0));
		player.hurtMarked = true;
		player.resetFallDistance();
		Vec3 hatch = s.position().add(back.scale(0.4)).add(0, 1.6, 0);
		level.sendParticles(ParticleTypes.EXPLOSION, hatch.x, hatch.y, hatch.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, hatch.x, hatch.y, hatch.z, 30, 0.4, 0.5, 0.4, 0.04);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, hatch.x, hatch.y, hatch.z, 40, 0.5, 0.6, 0.5, 0.25);
		level.playSound(null, s.getX(), s.getY(), s.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.0f, 0.75f);
		level.playSound(null, s.getX(), s.getY(), s.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.7f, 0.5f);
		IronManSounds.play(s, IronManSounds.POWER_FAIL, 1.0f, 0.7f);
		player.displayClientMessage(Component.translatable("message.projecthero.ironman.hb_wreck.wrecked", WRECK_COOLDOWN_TICKS / 20)
				.withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
		return s;
	}

	/** The wreck smokes and sparks until it reboots. */
	private void tickWreck(ServerLevel level, ServerPlayer owner) {
		Vec3 back = forward().scale(-0.35);
		if (tickCount % (hulkbuster() ? 3 : 9) == 0) { // v0.18.11: a smaller suit, a thinner smoke -- it has to be seen kneeling there
			level.sendParticles(ParticleTypes.LARGE_SMOKE, getX() + back.x, getY() + 1.7, getZ() + back.z, 1, 0.2, 0.2, 0.2, 0.01);
			level.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 1.2, getZ(), hulkbuster() ? 2 : 1, 0.4, 0.5, 0.4, 0.01);
		}
		if (random.nextInt(14) == 0) {
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 1.0 + random.nextDouble(), getZ(), 8, 0.4, 0.3, 0.4, 0.2);
			level.playSound(null, getX(), getY() + 1.2, getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.NEUTRAL, 0.2f, 1.8f);
		}
		if (!hulkbuster()) {
			if (stepKind() == STEP_BLOWN) {
				if (tickCount <= 8 && tickCount % 2 == 0) { // plate after plate
					Vec3 front = position().add(forward().scale(0.4));
					level.sendParticles(ParticleTypes.CRIT, front.x, front.y + 0.5 + tickCount * 0.17, front.z, 8, 0.25, 0.1, 0.25, 0.4);
					level.playSound(null, getX(), getY(), getZ(), SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.PLAYERS, 0.9f, 0.7f + tickCount * 0.08f);
				}
				if (tickCount == 9) { // down on its knees
					level.playSound(null, getX(), getY(), getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.6f, 0.6f);
				}
				if (tickCount > BLOWN_TICKS) {
					setStepper(null, STEP_NONE);
				}
			}
			if (integrity() > 0f) { // repaired: shut and up again
				getEntityData().set(WRECKED, false);
				setOpen(false);
				IronManSounds.play(this, IronManSounds.POWER_UP, 0.8f, 1.0f);
			}
			return;
		}
		if (level.getGameTime() >= wreckUntil) {
			wreckUntil = 0L;
			getEntityData().set(WRECKED, false);
			IronManSounds.play(this, IronManSounds.POWER_UP, 0.8f, 0.7f);
			if (owner != null) {
				owner.displayClientMessage(Component.translatable("message.projecthero.ironman.hb_wreck.rebooted")
						.withStyle(ChatFormatting.GOLD), true);
			}
		}
	}

	private static float smooth(float t) {
		t = Mth.clamp(t, 0f, 1f);
		return t * t * (3f - 2f * t);
	}

	private void tickIdle(ServerLevel level, ServerPlayer owner) {
		if (fallsNow()) {
			return; // v0.18.11 (user)
		}
		getEntityData().set(TARGET_ID, target != null && target.isAlive() ? target.getId() : -1);
		if (hulkbuster()) {
			// v0.17.7 (user): the empty Hulkbuster stands unpowered, like the Mk I standing suit -- no Stay / Defense, no
			// auto-defend, no light, no shots; it just stands there until you climb back in or the Uplink's pod takes it
			target = null;
			clearLight();
			flying = false;
			walk(Vec3.ZERO);
			if (mode() != REGULAR) {
				setMode(REGULAR);
				endAuto();
			}
			return;
		}
		if (realCharge()) {
			tickReactor(owner); // v0.18.11
			boolean low = !off() && reactorCharge() < IronManEnergy.capacity(suitId()) * com.projecthero.mod.ironman.suit.SuitWarnings.LOW;
			if (low && !saidLow) {
				com.projecthero.mod.ironman.suit.SuitWarnings.warn(this, "low"); // v0.18.11 (user): once, until it has charged again
			}
			saidLow = low;
		}
		if (settling) {
			settleDown(level);
			return;
		}
		if (tickSealing()) {
			return; // v0.18.11: its front is still closing behind its owner
		}
		if (command != null && (!powered() || owner == null)) {
			setCommand(null); // v0.18.11
		}
		if (fromDock != null && goBackToRack(level, owner)) {
			return;
		}
		if (kneeling() && !powered()) {
			kneeling(false);
		}
		if (owner != null && tickCount % 40 == 0 && fromDock == null && (duty == null || duty.job() != SentryDuty.Job.REVIVE) && powered() && !isOpen() && Math.min(energy(), reactorCharge())
				< IronManEnergy.capacity(suitId()) * com.projecthero.mod.ironman.suit.SuitWarnings.LOW && com.projecthero.mod.ironman.suit.SuitErrands.goHomeLow(owner, this)) {
			return; // v0.18.11 (user): to its platform, to charge
		}
		if (duty != null && powered() && command == null && duty.tick(this, level, owner)) {
			return;
		}
		if (!powered()) {
			target = null;
			clearLight();
			flying = false;
			walk(Vec3.ZERO);
			if (energy <= 0f && mode() != REGULAR) {
				setMode(REGULAR); // v0.15.15: drained -- it drops to Regular and stands powered down
				endAuto();
			}
			return;
		}
		if (!crated && !modeSentry()) {
			autoDefend(level, owner); // v0.16.7 (user): a crated Hulkbuster stays put in its crate; v0.17.7: the Centurion's owner picks
		}
		int mode = mode();
		if (owner != null && mode == DEFENSIVE && !hulkbuster() && !isOpen() && canRescue(owner) && distanceTo(owner) <= RESCUE_RANGE
				&& SentryCatch.deadly(owner) && SentryCatch.inTime(owner, distanceTo(owner))) {
			beginCatch(owner); // v0.18.11: Defense does not let its owner fall to their death
			owner.displayClientMessage(Component.translatable("message.projecthero.ironman.sentry.rescue")
					.withStyle(ChatFormatting.GOLD), true);
			return;
		}
		if (owner != null && modeSentry()) {
			tickCenturion(level, owner, mode); // v0.17.7 (user): Stay / Defense, powered on
			return;
		}
		if (owner == null || mode == REGULAR) {
			target = null;
			clearLight();
			walk(Vec3.ZERO);
			return;
		}
		updateLight(level);
		if (isOpen()) {
			walk(Vec3.ZERO); // waiting for its owner to step in
			if (!back()) {
				faceTowards(owner.position());
			}
			return;
		}
		if (mode == DEFENSIVE) {
			if (owner.getHealth() > RESCUE_HEALTH) {
				rescueArmed = true;
			} else if (rescueArmed && canRescue(owner) && distanceTo(owner) <= RESCUE_RANGE) {
				target = null;
				callSide = new SentryCallSide();
				setPhase(PHASE_RESCUE);
				IronManSounds.play(this, IronManSounds.THRUSTER, 0.9f, 1.2f);
				owner.displayClientMessage(Component.translatable("message.projecthero.ironman.sentry.rescue")
						.withStyle(ChatFormatting.GOLD), true);
				return;
			}
			if (target == null || !target.isAlive() || tickCount % RETARGET_TICKS == 0) {
				target = pickTarget(level, owner);
			}
		} else {
			target = null;
		}
		follow(level, owner);
		if (target != null) {
			engage(level, owner, target);
		}
	}

	/**
	 * v0.15.15 (user): the owner hurt by a mob or a player (a threat by {@link HeroTargets#isHostile}) switches a powered
	 * suit within {@link #AUTO_DEFEND_RANGE} to Defensive; once {@link #CALM_TICKS} pass with no hit on them and no
	 * hostile within {@link #CALM_RADIUS} blocks of them, it goes back to the mode it was in. Choosing a mode by hand in
	 * between keeps that mode.
	 */
	private void autoDefend(ServerLevel level, ServerPlayer owner) {
		if (owner == null) {
			return;
		}
		int stamp = owner.getLastHurtByMobTimestamp();
		if (seenHurtStamp == Integer.MIN_VALUE) {
			seenHurtStamp = stamp; // whatever hit them before this suit was watching does not count
		}
		LivingEntity attacker = owner.getLastHurtByMob();
		if (stamp != seenHurtStamp) {
			seenHurtStamp = stamp;
			if (attacker != null && attacker != owner && attacker.isAlive() && distanceTo(owner) <= AUTO_DEFEND_RANGE
					&& owner.tickCount - stamp <= 5 && HeroTargets.isHostile(owner, attacker)) {
				lastCombatTick = tickCount;
				if (mode() != DEFENSIVE) {
					prevMode = mode();
					setMode(DEFENSIVE);
					getEntityData().set(AUTO, true);
					rescueArmed = owner.getHealth() > RESCUE_HEALTH;
					target = validTarget(owner, attacker) ? attacker : null;
					if (isOpen() && phase == PHASE_IDLE) {
						setOpen(false);
						IronManSounds.play(this, IronManSounds.CLAMP, 0.8f, 1.1f);
					}
					IronManSounds.play(this, IronManSounds.WEAPON_SELECT, 0.9f, 1.2f);
					owner.displayClientMessage(Component.translatable("message.projecthero.ironman.sentry.auto_defend")
							.withStyle(ChatFormatting.GOLD), true);
				}
			}
		}
		if (prevMode < 0) {
			return;
		}
		if (mode() != DEFENSIVE) {
			endAuto();
			return;
		}
		if (!HeroTargets.hostiles(level, owner, HeroTargets.around(owner.position(), CALM_RADIUS)).isEmpty()) {
			lastCombatTick = tickCount;
		}
		if (tickCount - lastCombatTick >= CALM_TICKS) {
			int back = prevMode;
			endAuto();
			setMode(back);
			target = null;
			IronManSounds.play(this, IronManSounds.WEAPON_SELECT, 0.8f, 0.9f);
			owner.displayClientMessage(Component.translatable("message.projecthero.ironman.sentry.combat_over",
					modeName(back)).withStyle(ChatFormatting.AQUA), true);
		}
	}

	/**
	 * Start the step-in: the suit is (or opens) open and holds still. v0.18.11 (user, from the film): its owner is walked
	 * round to the spot {@link #STEP_FRONT} in front of it, turns their back to it (their body then locked to its facing), and
	 * steps BACKWARDS into the open front over {@link #STEP_TICKS}, arms going into the suit's arms, so it closes on the right
	 * parts ({@link #beginWrap}). They can't be hurt from here until the suit is on (or the step-in is abandoned).
	 */
	private void beginStepIn(ServerPlayer owner) {
		beginStepIn(owner, false);
	}

	/** {@code behind} = v0.18.11: in through its back, walking forward ({@link #sideFor}). */
	private void beginStepIn(ServerPlayer owner, boolean behind) {
		target = null;
		flying = false;
		setNoGravity(false);
		setDeltaMovement(Vec3.ZERO);
		sealing = -1;
		if (!hulkbuster()) {
			stepInDist = behind ? stepBehind(owner) : turnToRoom((ServerLevel) level(), owner, STEP_FRONT);
		}
		boolean shut = !isOpen();
		setOpen(true);
		getEntityData().set(BACK, behind);
		stepFrom = owner.position();
		stepYawFrom = owner.getYRot();
		stepStage = 0;
		stepStageAt = 0;
		stepLastPos = owner.position();
		stepStill = 0;
		setPhase(PHASE_STEP_IN);
		if (outer() && !hulkbuster()) { // v0.18.11: into the Hulkbuster V2 with the inner suit's helmet shut, no bare head in it
			owner.setAttached(com.projecthero.mod.attachment.ModAttachments.IRON_MAN_FACEPLATE_OPEN, false);
		}
		getEntityData().set(BUSY, true);
		setStepper(owner, STEP_APPROACH);
		STEPPING.add(owner.getUUID());
		if (hulkbuster()) {
			IronManSounds.play(this, IronManSounds.SERVO, 0.8f, 0.9f);
		} else if (shut) {
			IronManSuitUpSounds.play(this, IronManSuitUpSounds.SUIT_OPEN, 1.0f, 1.0f);
		}
	}

	/** v0.18.11: how far behind it they walk in from: {@link #STEP_FRONT}, or from where they stand when there is no room for that. */
	private double stepBehind(ServerPlayer owner) {
		if (roomAt((ServerLevel) level(), owner, true)) {
			return STEP_FRONT;
		}
		Vec3 off = position().subtract(owner.position()).multiply(1, 0, 1);
		double along = off.dot(forward());
		return off.lengthSqr() - along * along < 0.25 ? Mth.clamp(along, 0.0, STEP_FRONT) : 0.0;
	}

	/** The spot the owner gets into the suit from: in front of its open front, or behind its open back (v0.18.11); the Hulkbuster: behind its open back. */
	public Vec3 entrySpot() {
		return position().add(forward().scale(hulkbuster() ? -HulkbusterClimb.DROP_BACK : back() ? -stepInDist : stepInDist)); // v0.16.7: the climb's spot
	}

	private void tickStepping(ServerLevel level, ServerPlayer owner) {
		if (!mayEnter(owner)) {
			abandonStep(owner);
			return;
		}
		walk(Vec3.ZERO);
		Vec3 fwd = forward();
		Vec3 entry = entrySpot();
		if (stepStage == 0) {
			// walk round to the spot in front of the suit (the Hulkbuster: behind it), past its side if they start on the wrong one
			Vec3 to = entry.subtract(owner.position());
			if (to.horizontalDistance() < 0.3 || phaseTicks > STEP_APPROACH_MAX) {
				stepStage = 1;
				stepStageAt = phaseTicks;
				stepFrom = entry;
				if (!hulkbuster()) {
					setStepper(owner, STEP_IN); // v0.18.11: turns round on the spot (their client eases the view), then steps back in
					return;
				}
				// turned to the suit's facing on the spot (a hair's move at most), arms coming out
				owner.teleportTo(level, entry.x, entry.y, entry.z, getYRot(), 10f);
				owner.setDeltaMovement(Vec3.ZERO);
				// v0.16.7 (user): up onto the open back plate and in over the rim (HulkbusterClimb#in), riding the suit
				climbedIn = false;
				getEntityData().set(STEP_TICK, 0);
				setStepper(owner, STEP_CLIMB_IN);
				if (!owner.startRiding(this, true)) {
					setStepper(owner, STEP_IN);
				}
				return;
			}
			Vec3 rel = owner.position().subtract(position());
			Vec3 right = new Vec3(-fwd.z, 0, fwd.x);
			Vec3 aim = entry;
			double way = hulkbuster() || back() ? -1.0 : 1.0; // which side of the suit they get in from
			if (rel.dot(fwd) * way < 0.6 && rel.horizontalDistance() < 3.0) {
				double side = rel.dot(right) >= 0 ? 1 : -1;
				aim = position().add(right.scale(side * 1.2)).add(fwd.scale(0.7 * way)); // round the side, clear of the suit
			}
			Vec3 d = aim.subtract(owner.position()).multiply(1, 0, 1);
			double len = d.length();
			Vec3 v = len < 1.0e-4 ? Vec3.ZERO : d.scale(Math.min(STEP_WALK_SPEED, len) / len);
			if (owner.position().distanceToSqr(stepLastPos) < 1.0e-4) {
				stepStill++;
			} else {
				stepStill = 0;
			}
			stepLastPos = owner.position();
			if (stepStill >= 3) {
				// not moving under the push (blocked, or a player nothing simulates): carry them along the way
				Vec3 at = owner.position().add(v);
				float yaw = len < 1.0e-4 ? owner.getYRot() : (float) (Mth.atan2(d.z, d.x) * (180.0 / Math.PI)) - 90f;
				owner.teleportTo(level, at.x, at.y, at.z, yaw, owner.getXRot());
			} else {
				owner.setDeltaMovement(v.x, owner.onGround() ? 0.0 : Math.min(0.0, owner.getDeltaMovement().y), v.z);
				owner.hurtMarked = true;
			}
			return;
		}
		if (stepKind() == STEP_CLIMB_IN) {
			int climb = phaseTicks - stepStageAt;
			if (owner.getVehicle() != this) {
				abandonStep(owner); // let go (Sneak): they land behind it again, the suit stays open
				return;
			}
			getEntityData().set(STEP_TICK, Math.min(climb, HulkbusterClimb.IN_TICKS));
			climbSound(level, owner, climb, false);
			if (climb >= HulkbusterClimb.IN_TICKS) {
				climbedIn = true;
				beginWrap(owner);
			}
			return;
		}
		// v0.18.11: their back to the open suit, then backwards into it (at its open back: squared up to it, then forward)
		int stepped = phaseTicks - stepStageAt - (hulkbuster() ? 0 : STEP_TURN_TICKS);
		float t0 = Mth.clamp(stepped / (float) STEP_TICKS, 0f, 1f);
		float t1 = Mth.clamp((stepped + 1) / (float) STEP_TICKS, 0f, 1f);
		Vec3 at = stepFrom.lerp(position(), smooth(t0));
		Vec3 next = stepFrom.lerp(position(), smooth(t1));
		if (walkIn && offTheWay(owner)) {
			walkIn = false;
			walkRefused = true; // v0.18.11: they would rather go on: it comes after them and closes round them as they go
			letOn(owner, ownerId);
			flight = null;
			ownerStill = 0;
			setPhase(PHASE_ARRIVE);
			return;
		}
		guide(level, owner, at, next, getYRot());
		if (stepped >= 0 && stepped % 7 == 0 && t0 < 1f) {
			level.playSound(null, owner.getX(), owner.getY(), owner.getZ(), SoundEvents.ARMOR_EQUIP_IRON.value(),
					SoundSource.PLAYERS, 0.25f, 0.8f + level.random.nextFloat() * 0.2f);
		}
		if (t0 >= 1f) {
			beginWrap(owner);
		}
	}

	/** Walking in, they turned off the way to the suit, went back or jumped. Behind on it is only a slow connection: {@link #guide} takes them along. */
	private boolean offTheWay(ServerPlayer owner) {
		Vec3 way = position().subtract(stepFrom).multiply(1, 0, 1), on = owner.position().subtract(stepFrom).multiply(1, 0, 1);
		double t = way.lengthSqr() < 1.0e-6 ? 0.0 : Mth.clamp(on.dot(way) / way.lengthSqr(), 0.0, 1.0);
		return on.distanceTo(way.scale(t)) > 0.45 || Math.abs(owner.getY() - stepFrom.y) > 0.3;
	}

	/** The step-in / close-in can't finish (owner gone, died, put something else on): the suit just stays open, one that was called in shuts. */
	private void abandonStep(ServerPlayer owner) {
		if (walkIn) {
			walkIn = false;
			calledIn = false;
			setOpen(false); // (it opened for this only)
		}
		climbedIn = false;
		if (owner != null && owner.getVehicle() == this) {
			owner.stopRiding(); // v0.16.7: off the Hulkbuster's climb, back down behind it
		}
		if (owner != null) {
			STEPPING.remove(owner.getUUID());
		} else if (ownerId != null && guest == null) {
			STEPPING.remove(ownerId);
		}
		IronManSuitUpSounds.cut(this);
		getEntityData().set(BUSY, false);
		setStepper(null, STEP_NONE);
		if (guest != null) { // v0.18.12: nothing has changed hands: it shuts and stands as it did
			SentryDuty was = guestDuty;
			float yaw = lendHomeYaw;
			dropGuest();
			setOpen(false);
			setYRot(yaw);
			setYHeadRot(yaw);
			setPhase(PHASE_IDLE);
			duty = was != null && was.job() == SentryDuty.Job.PLACE ? was : null;
			return;
		}
		setPhase(PHASE_IDLE);
	}

	private boolean mayEnter(ServerPlayer p) {
		return guest == null ? canWrap(p) : SentryGuests.still(p, this);
	}

	/** Can the suit close around {@code p} right now? (Tony Stark, no other Iron Man armour on unless this is a Hulkbuster, no suit-up running.) */
	public boolean canWrap(ServerPlayer p) {
		// v0.16.7 (user): a Hulkbuster closes round another worn suit too (it is kept as the inner suit, HulkbusterInnerSuit)
		// v0.18.11 (user): the V2 as well; never one Hulkbuster inside the other
		boolean free = p != null && (outer() ? !com.projecthero.mod.ironman.HulkbusterInnerSuit.wearingOuter(p) : !IronManArmor.wearingAnyIronMan(p));
		return p != null && p.isAlive() && p.level() == level() && TonyStark.hasPower(p) && !broken()
				&& free && !IronManSuitUpManager.inTransition(p);
	}

	private void beginWrap(ServerPlayer owner) {
		target = null;
		if (walkIn) {
			walkIn = false;
			calledIn = false;
		}
		setOpen(true);
		setPhase(PHASE_WRAP);
		getEntityData().set(BUSY, true);
		STEPPING.add(owner.getUUID());
		setStepper(owner, STEP_WRAP);
		flying = false;
		setDeltaMovement(Vec3.ZERO);
		pin(owner);
		if (hulkbuster()) { // the others: closingSound
			IronManSounds.play(this, IronManSounds.SERVO, 0.8f, 1.0f);
		}
	}

	private void pin(ServerPlayer owner) {
		if (owner.getVehicle() == this) {
			return; // v0.16.7: a Hulkbuster pilot is held inside by the ride (positionRider) until the suit is on
		}
		Vec3 here = position();
		if (owner.position().distanceToSqr(here) > 0.0025 || Math.abs(Mth.wrapDegrees(owner.getYRot() - getYRot())) > 1f) {
			owner.teleportTo((ServerLevel) level(), here.x, here.y, here.z, getYRot(), owner.getXRot());
		}
		owner.setDeltaMovement(Vec3.ZERO);
	}

	private void tickWrap(ServerLevel level, ServerPlayer owner) {
		if (!mayEnter(owner)) {
			abandonStep(owner); // they left / died / put on something else: it just stays open
			return;
		}
		pin(owner);
		if (!hulkbuster()) {
			// v0.18.11 (user, from the film): arms, legs, chest, belly, helmet, a short pause, the faceplate -- then it is on
			if (phaseTicks == FRONT_CLOSE_TICK) {
				setOpen(false);
			}
			if (phaseTicks > FRONT_CLOSE_TICK) {
				closingSound(phaseTicks - FRONT_CLOSE_TICK);
			}
			if (phaseTicks >= FRONT_DONE_TICK) {
				if (guest != null) {
					guestIn(owner); // v0.18.12 (user): theirs to use, not to keep
				} else {
					equipOnto(owner);
				}
			}
			return;
		}
		if (phaseTicks == WRAP_CLOSE_TICK) {
			setOpen(false);
			IronManSounds.play(this, IronManSounds.CLAMP, 0.9f, 1.0f);
		}
		if (phaseTicks >= WRAP_DONE_TICK) {
			equipOnto(owner);
		}
	}

	private void tickRescue(ServerLevel level, ServerPlayer owner) {
		if (owner == null || !canRescue(owner) || phaseTicks > RESCUE_TIMEOUT) {
			setOpen(false);
			flying = false;
			setPhase(PHASE_IDLE);
			return;
		}
		if (!hulkbuster() && SentryCatch.falling(owner) && SentryCatch.inTime(owner, distanceTo(owner)) && clearTo(owner.position())) {
			beginCatch(owner);
			return;
		}
		if (!hulkbuster()) {
			comeTo(owner); // v0.18.11: round them where they are, whatever they are doing
			return;
		}
		Vec3 spot = owner.position().add(Vec3.directionFromRotation(0f, owner.getYRot()).scale(-LAND_BEHIND));
		if (!level.noCollision(this, bodyDims().makeBoundingBox(spot))) {
			spot = owner.position();
		}
		Vec3 to = spot.subtract(position());
		double dist = to.length();
		if (dist < 5.0) {
			setOpen(true);
		}
		if (dist < 0.9) {
			moveTo(spot.x, spot.y, spot.z, owner.getYRot(), 0f);
			setYHeadRot(owner.getYRot());
			flying = false;
			beginStepIn(owner);
			return;
		}
		if (dist > TELEPORT_RANGE) {
			teleportNear(level, owner);
			return;
		}
		flyTowards(spot.add(0, 0.3, 0), Math.min(1.1, 0.35 + dist * 0.08));
	}

	// ------------------------------------------------------------------ v0.18.11: on to somebody who goes on as they were

	/** Beside {@code who}, on the side it is coming from. */
	private Vec3 beside(ServerPlayer who) {
		callSide.watch(position(), who.position(), who.getYRot());
		return SentryFlyOn.beside(level(), who.position(), who.getYRot(), callSide.front());
	}

	/** Near enough, with the way free: from now on it is placed from {@code who} ({@link #comeOn}). */
	private boolean startOn(ServerPlayer who) {
		if (distanceTo(who) > SentryFlyOn.REACH) {
			return false;
		}
		callSide.watch(position(), who.position(), who.getYRot());
		boolean front = callSide.front();
		if (SentryFlyOn.room(level(), who.position(), who.getYRot(), front) < 0.6
				&& SentryFlyOn.room(level(), who.position(), who.getYRot(), !front) > 1.0) {
			front = !front; // a wall on that side
		}
		if (front && !who.onGround() && !who.isInWater() && SentryFlyOn.room(level(), who.position(), who.getYRot(), false) > 1.0) {
			front = false; // v0.18.11 (user): in the air it always catches them from behind
		}
		SentryFlyOn on = SentryFlyOn.on(position().subtract(who.position()), getYRot(), who.getYRot(), front);
		if (!on.clear(level(), who.position())) {
			return false;
		}
		flyOn = on;
		callSide.settle();
		clearLight();
		target = null;
		flying = true;
		noPhysics = true;
		setNoGravity(true);
		setOpen(false);
		getEntityData().set(BACK, front);
		getEntityData().set(BUSY, true);
		setStepper(who, STEP_FLY_ON);
		return true;
	}

	/** One tick beside {@code who} and on to them: 1 = it is round them, -1 = something came between, 0 = still on its way. */
	private int comeOn(ServerPlayer who) {
		flyOn.tick(level(), who.position(), who.getYRot());
		Vec3 at = who.position().add(flyOn.offset(1f));
		if (at.distanceToSqr(position()) > 100.0 || flyOn.lost(level(), who.position())) {
			return -1; // they teleported, or went round a corner: after them again, the ordinary way
		}
		Vec3 v = at.subtract(position());
		moveTo(at.x, at.y, at.z, flyOn.yaw(1f), 0f);
		setYHeadRot(getYRot());
		setDeltaMovement(v);
		if (flyOn.age() == flyOn.openAt()) {
			setOpen(true);
			getEntityData().set(BACK, flyOn.front());
			IronManSuitUpSounds.playOn(who, 1.0, 0, IronManSuitUpSounds.SUIT_OPEN, 0.9f, 1.0f);
		}
		if (flyOn.gliding()) {
			STEPPING.add(who.getUUID()); // nothing hurts them from here on
		}
		if (!flyOn.done()) {
			return 0;
		}
		flying = false;
		setStepper(who, STEP_ROUND);
		return 1;
	}

	/** Closing round {@code who}, {@code t} ticks into it, wherever they are; true once the faceplate is down. */
	private boolean closeRound(ServerPlayer who, int t) {
		STEPPING.add(who.getUUID());
		who.resetFallDistance();
		moveTo(who.getX(), who.getY(), who.getZ(), who.getYRot(), 0f);
		setYHeadRot(getYRot());
		setDeltaMovement(Vec3.ZERO);
		if (t == FRONT_CLOSE_TICK) {
			setOpen(false);
		}
		if (t > FRONT_CLOSE_TICK) {
			closingSound(t - FRONT_CLOSE_TICK);
		}
		return t >= FRONT_DONE_TICK;
	}

	/** Not on to them after all: shut again, somewhere it fits. Nothing changed hands. */
	private void letOn(Entity who, UUID id) {
		if (id != null) {
			STEPPING.remove(id);
		}
		flyOn = null;
		callSide = new SentryCallSide();
		setStepper(null, STEP_NONE);
		getEntityData().set(BUSY, false);
		noPhysics = false;
		setOpen(false);
		if (!level().noCollision(this) && who != null && who.level() == level()) {
			moveTo(who.getX(), who.getY(), who.getZ(), getYRot(), 0f); // there is room where a player was
		}
	}

	/** A called suit, or Defense's own rescue: on to {@code owner} if it can from here. */
	private boolean beginFlyOn(ServerPlayer owner) {
		if (!startOn(owner)) {
			return false;
		}
		flight = null;
		flightShut = 0;
		setPhase(PHASE_FLY_ON);
		return true;
	}

	/** The rescue's way there. */
	private void comeTo(ServerPlayer owner) {
		if (!beginFlyOn(owner)) {
			travel(owner, beside(owner));
		}
	}

	/** Its owner stood still this long (ticks), and where. */
	private int ownerStill;
	private Vec3 ownerWas;
	/** It came down in front of somebody who stood still, and they are walking into its open back: moving off, or a jump, ends that. */
	private boolean walkIn;
	/** They didn't want to, this time: it closes round them where they are. */
	private boolean walkRefused;

	/** v0.18.11 (user): down in front of them with its back open, and they stand still with nobody after them: they walk in. False = it goes on to them. */
	private boolean letWalkIn(ServerPlayer owner) {
		if (!hasPlates() || walkRefused || swap || emergency || !calledIn || ownerStill < SentryFlyOn.COME_TICKS - 2 || !canWrap(owner) || hulkbuster() || outer()
				|| Math.abs(Mth.wrapDegrees(owner.getYRot() - getYRot())) > 30f || Math.abs(getY() - owner.getY()) > 0.1
				|| !level().noCollision(this) || level().noCollision(this, getBoundingBox().move(0, -0.2, 0))) {
			return false;
		}
		Vec3 off = position().subtract(owner.position()).multiply(1, 0, 1);
		if (off.length() < 0.8 || off.normalize().dot(forward()) < 0.8) {
			return false;
		}
		flyOn = null;
		flying = false;
		noPhysics = false;
		setNoGravity(false);
		setDeltaMovement(Vec3.ZERO);
		setMode(calledMode);
		sealing = -1;
		stepInDist = off.length();
		stepFrom = owner.position();
		stepStage = 1;
		stepStageAt = 2 - STEP_TURN_TICKS;
		stepStill = 0;
		walkIn = true;
		setPhase(PHASE_STEP_IN);
		setStepper(owner, STEP_IN);
		STEPPING.add(owner.getUUID());
		IronManSounds.play(this, IronManSounds.CLAMP, 0.5f, 0.8f);
		return true;
	}

	private void tickFlyOn(ServerLevel level, ServerPlayer owner) {
		if (owner == null || !canRescue(owner)) { // gone, dead, in another suit: it comes down where it is
			letOn(owner, ownerId);
			if (owner != null) {
				SuitSwap.letGo(owner, false);
			}
			setPhase(calledIn ? PHASE_ARRIVE : PHASE_IDLE);
			return;
		}
		if (swap && flyOn != null && flyOn.age() >= flyOn.openAt() && IronManArmor.wearingAnyIronMan(owner)) {
			SuitSwap.hold(owner); // v0.18.11 (user): it is open: the old one off the other way, now
			STEPPING.add(owner.getUUID()); // between two suits nothing hurts them
			slipOff(owner, !flyOn.front());
		}
		if (stepKind() == STEP_ROUND) {
			if (closeRound(owner, phaseTicks)) {
				if (calledIn) {
					setMode(calledMode);
				}
				boolean dropping = SentryCatch.dropping(owner);
				equipOnto(owner);
				SuitSwap.letGo(owner, true);
				calledIn = false;
				swap = false;
				flyOn = null;
				setStepper(owner, STEP_ROUND); // drawn on them until the worn one shows
				if (dropping) {
					SentryCatch.caught(owner);
				}
			}
			return;
		}
		if (!swap && SentryCatch.falling(owner) && SentryCatch.inTime(owner, distanceTo(owner))) {
			letOn(null, ownerId);
			beginCatch(owner); // they went off a cliff meanwhile: quicker
			return;
		}
		ownerStill = ownerWas != null && owner.onGround() && owner.position().distanceToSqr(ownerWas) < 1.0e-5 ? ownerStill + 1 : 0;
		ownerWas = owner.position();
		if (flyOn != null && flyOn.front() && flyOn.age() == SentryFlyOn.COME_TICKS && letWalkIn(owner)) {
			return;
		}
		int now = comeOn(owner);
		if (now > 0) {
			phaseTicks = 0;
		} else if (now < 0) {
			letOn(owner, ownerId);
			SuitSwap.letGo(owner, false);
			setPhase(calledIn ? PHASE_ARRIVE : PHASE_RESCUE);
		}
	}

	// ------------------------------------------------------------------ v0.18.11: the mid-air catch

	/** There is time ({@link SentryCatch#inTime}): dive after the falling owner. Called suits and Defense's own rescue alike. */
	private void beginCatch(ServerPlayer owner) {
		target = null;
		command = null;
		returning = false;
		clearLight();
		catchFrom = position().subtract(owner.position());
		catchStartY = getY();
		catchRush = SentryCatch.rushed(owner, catchFrom.length());
		catchLength = SentryCatch.diveTicks(catchFrom.length(), catchRush);
		catchMove = catchRush ? 0 : getRandom().nextInt(SentryCatch.MOVES); // v0.18.11 (user)
		getEntityData().set(STEP_TICK, (catchRush ? -1 : 1) * (catchLength + 100 * catchMove));
		setOpen(false);
		flying = true;
		setNoGravity(true);
		noPhysics = true;
		setPhase(PHASE_CATCH);
		getEntityData().set(BUSY, true);
		setStepper(owner, STEP_DIVE);
		IronManSounds.play(this, IronManSounds.FLIGHT_BURST, 1.0f, 1.0f);
		IronManSounds.play(owner, IronManSounds.THRUSTER, 1.0f, 1.3f);
	}

	/**
	 * The dive and the closing. The suit is placed relative to its owner every tick -- they fall on as they were, their client in
	 * charge of it -- so it can neither overshoot nor be outrun. The real pieces stay in it until the faceplate is down. Anything
	 * that ends the fall early (a ledge, water, wings, another suit on) turns it back into an ordinary call; if the ground comes
	 * up faster than it should have, it closes on them at once, and nothing hurts them from there on.
	 */
	private void tickCatch(ServerLevel level, ServerPlayer owner) {
		boolean closing = stepKind() == STEP_CATCH;
		if (owner == null || !canRescue(owner)) {
			endCatch(owner);
			return;
		}
		if (!closing) {
			boolean down = SentryCatch.falling(owner) && SentryCatch.ticksToGround(owner, 3) < 3;
			if (!down && !SentryCatch.falling(owner)) {
				endCatch(owner);
				return;
			}
			float k = SentryCatch.ease(phaseTicks / (float) catchLength);
			Vec3 straight = SentryCatch.divePlace(owner.position(), catchFrom, catchStartY, k), at = straight.add(SentryCatch.detour(catchMove, k, owner.getYRot()));
			if (catchMove != 0 && !clearTo(at)) {
				at = straight; // no room for the fancy way
			}
			if (at.distanceToSqr(owner.position()) > 2.25 && !clearTo(at)) { // a wall came between: round it, the ordinary way
				endCatch(owner);
				return;
			}
			moveTo(at.x, at.y, at.z, owner.getYRot(), 0f);
			setYHeadRot(owner.getYRot());
			if (phaseTicks == Math.max(1, catchLength - SentryCatch.OPEN_BEFORE)) {
				setOpen(true);
				IronManSuitUpSounds.play(owner, IronManSuitUpSounds.SUIT_OPEN, 0.9f, 1.1f);
			}
			if (phaseTicks % 8 == 0) {
				IronManSounds.play(owner, IronManSounds.THRUSTER, 0.6f, 1.3f);
			}
			if (phaseTicks < catchLength && !down) {
				return;
			}
			setOpen(true);
			phaseTicks = 0;
			STEPPING.add(owner.getUUID());
			setStepper(owner, STEP_CATCH);
			IronManSuitUpSounds.play(owner, IronManSuitUpSounds.SUIT_CLOSE, 0.9f, 1.1f);
			return;
		}
		owner.resetFallDistance();
		moveTo(owner.getX(), owner.getY(), owner.getZ(), owner.getYRot(), 0f);
		setYHeadRot(owner.getYRot());
		if (phaseTicks == SentryCatch.DRAW_IN_TICKS) {
			setOpen(false);
		}
		if (phaseTicks > SentryCatch.DRAW_IN_TICKS) {
			for (int i = SentryCatch.plateSpeed(catchRush) - 1; i >= 0; i--) {
				closingSound((phaseTicks - SentryCatch.DRAW_IN_TICKS) * SentryCatch.plateSpeed(catchRush) - i);
			}
		}
		if (phaseTicks >= SentryCatch.closeTicks(catchRush)) {
			if (calledIn) {
				setMode(calledMode);
			}
			equipOnto(owner);
			SentryCatch.caught(owner);
			discard(); // it falls with them: no lingering behind in the air
		}
	}

	/** The fall ended some other way: a called suit comes in as usual, Defense's goes back to its own work. Nothing changed hands. */
	private void endCatch(ServerPlayer owner) {
		if (ownerId != null) {
			STEPPING.remove(ownerId);
		}
		setStepper(null, STEP_NONE);
		getEntityData().set(BUSY, false);
		noPhysics = false;
		setOpen(false);
		if (!level().noCollision(this)) {
			Vec3 out = owner != null ? owner.position() : position().subtract(catchFrom);
			moveTo(out.x, out.y, out.z, getYRot(), 0f); // caught mid-wall: come out where there was room for a player
		}
		arriveBest = null;
		arriveStuck = 0;
		setPhase(calledIn ? PHASE_ARRIVE : PHASE_IDLE);
	}

	/** v0.18.11 (synced): how long the dive of a catch takes. */
	public int catchTicks() {
		return Math.abs(getEntityData().get(STEP_TICK)) % 100;
	}

	private int catchMove;

	/** v0.18.11 (user, synced): which of the {@link SentryCatch#MOVES} ways it catches them. */
	public int catchMove() {
		return Math.abs(getEntityData().get(STEP_TICK)) / 100;
	}

	/** Gametests and films: this catch is that move. */
	public void catchMoveForTests(int move) {
		catchMove = move;
		getEntityData().set(STEP_TICK, (catchRush ? -1 : 1) * (catchLength + 100 * move));
	}

	/** v0.18.11 (synced): the quick version of the catch, when the ground is near? */
	public boolean catchRushed() {
		return getEntityData().get(STEP_TICK) < 0;
	}

	/** v0.18.11: is this suit in the middle of a mid-air catch? */
	public boolean catching() {
		int kind = stepKind();
		return kind == STEP_DIVE || kind == STEP_CATCH;
	}

	/** Client: where the suit started its dive, from its owner (kept from the first frame of it). */
	private Vec3 diveFrom = Vec3.ZERO;
	private double diveStartY;

	/**
	 * Client: where to draw a catching suit from its owner's own drawn position -- both sides run the same sum, so nothing lags a
	 * fall at three blocks a tick. It comes in at their back (which, pitched forward, is above them) and is drawn in from there.
	 */
	public Vec3 catchOffset(float partialTick) {
		boolean closing = stepKind() == STEP_CATCH;
		float age = stepAge(partialTick);
		float pitch = (float) Math.toRadians(SentryCatch.pitch(closing, age, catchTicks(), catchRushed(), catchMove()));
		double near = closing ? 1f - SentryCatch.ease(age / SentryCatch.DRAW_IN_TICKS) : SentryCatch.ease(age / (float) Math.max(1, catchTicks()));
		Vec3 fwd = forward();
		// "behind" in a body pitched forward by this much
		Vec3 back = fwd.scale(-Mth.cos(pitch)).add(0, Mth.sin(pitch), 0).scale(0.95 * near);
		if (closing) {
			return back;
		}
		Entity who = level().getEntity(stepperId());
		Vec3 at = who == null ? Vec3.ZERO : who.getPosition(partialTick);
		return SentryCatch.divePlace(at, diveFrom, who == null ? diveFrom.y : diveStartY, SentryCatch.ease(age / (float) Math.max(1, catchTicks())))
				.subtract(at).add(SentryCatch.detour(catchMove(), SentryCatch.ease(age / (float) Math.max(1, catchTicks())), who == null ? 0f : who.getYRot())).add(back);
	}

	@Override
	public net.minecraft.world.phys.AABB getBoundingBoxForCulling() {
		return catching() ? getBoundingBox().inflate(24.0) : flyOn() != null || fallen() ? getBoundingBox().inflate(downStage() == SentryFall.COME || downStage() == SentryFall.AWAY ? 28.0 : 4.0) : super.getBoundingBoxForCulling(); // drawn at its owner, not where it is
	}

	// ------------------------------------------------------------------ v0.18.11: suiting up a squad mate

	static final int LEND_FLY = 0;
	static final int LEND_CLOSE = 1;
	static final int LEND_WORN = 2;
	static final int LEND_OPEN = 3;
	static final int LEND_BACK = 4;
	/** v0.18.11: its owner wears Micro-Repeaters: on its way over, or home, in twelve parts ({@link LentParts}); this entity itself is unseen. */
	static final int LEND_PARTS = 5;
	static final int LEND_PARTS_BACK = 6;
	/** v0.18.11: it was sent straight off its owner: it opens round them, slips off forwards as they go on ({@link SentryFlyOn#off}) and sets off. */
	static final int LEND_SHED = 7;
	private static final int SHED_OPEN = SentryFlyOn.OFF_OPEN, SHED_TICKS = SentryFlyOn.OFF_TICKS;
	private ServerPlayer shedFrom;
	/** Never stood anywhere: called back, its place is next to its owner. */
	private boolean fromWorn;
	private LentParts parts;
	/** v0.18.12 (user): the squad mate who is stepping into it by themselves ({@link SentryGuests}), until it has shut. */
	private UUID guest;
	/** v0.18.12: nobody sent it, whoever has it got in themselves: what brings it back to where it stood (saved); null for a suit that was sent. */
	private SentryDuty guestDuty;
	/** v0.18.12: sent from the Armour menu: with no way out, no other suit goes in its place. */
	private boolean picked;
	/** Its owner called it back (not: let go, worn out, stepped out of), and since when it has been waiting for its place to be there. */
	private boolean called;
	private int calledFor;
	/** v0.18.12 (user): off whoever has it, and straight home to a platform. */
	private boolean homeAfter;

	/** The squad mate (or the dog, {@link #pet}) this suit was sent to, where it stood before, and how far along it is. */
	private UUID lentTo;
	private int lendStage;
	private Vec3 lendHome;
	private float lendHomeYaw;
	private int lendSneak;
	/** On a dog instead of a squad mate; saved, so a reload finds them together. */
	private SentryPet pet;
	private LentFlight lentFlight;
	/** Its owner's C: off whoever has it, and it stands ready to be called. */
	private boolean lendRecall;
	private long lentSince;
	private long lastTaken = Long.MIN_VALUE / 2;
	private float lastTakenAmount;

	/** Standing about, whole and powered: can it be sent to somebody? */
	public boolean canLend() {
		return phase == PHASE_IDLE && SentrySend.kind(suitId()) && !hulkbuster() && !crated && !busy() && !isOpen() && !sealing() && powered() && !asleep
				&& pieceCount() == 4;
	}

	public boolean lending() {
		return phase == PHASE_LEND && lendStage != LEND_BACK && lendStage != LEND_PARTS_BACK;
	}

	/** The pet it is all on right now, or null. */
	LivingEntity wornPet() {
		return pet == null || isRemoved() || phase != PHASE_LEND || lendStage != LEND_WORN ? null : pet.wearer();
	}

	private ServerPlayer guestHere(ServerLevel level) {
		return level.getPlayerByUUID(guest) instanceof ServerPlayer sp && sp.isAlive() && !sp.isRemoved() && !sp.isSpectator() ? sp : null;
	}

	private void dropGuest() {
		STEPPING.remove(guest);
		guest = null;
		guestDuty = null;
		lendHome = null;
	}

	/** v0.18.12 (user): {@code friend} gets in by themselves, the way its owner does ({@link SentryGuests#click} did the checks). */
	void letIn(ServerPlayer friend) {
		SentryDuty back = duty != null && duty.job() == SentryDuty.Job.PLACE ? duty : SentryDuty.back(position(), getYRot(), mode());
		beginStepIn(friend, sideFor(friend));
		lendHome = back.spot();
		lendHomeYaw = back.yaw();
		guestDuty = back;
		guest = friend.getUUID();
	}

	/** It has shut round them: from here on it is a lent suit. */
	private void guestIn(ServerPlayer friend) {
		guest = null; // (before the phase changes)
		STEPPING.remove(friend.getUUID());
		roundThem(friend);
		SentryGuests.tellBoth(friend, this);
	}

	/** v0.18.12 (user): the living Mk XVIII has flowed onto a squad mate of {@code owner}'s ({@code EndoSymSuit}): while they have it, it is a lent suit like any other. */
	public static IronManSentryEntity flowedOnto(ServerPlayer owner, ServerPlayer mate, String suitId, List<ItemStack> pieces) {
		ItemStack chest = pieces.stream().filter(st -> st.getItem() instanceof ArmorItem a && a.getType() == ArmorItem.Type.CHESTPLATE).findFirst().orElse(pieces.get(0));
		float energy = IronManEnergy.stackEnergy(chest, suitId);
		IronManSentryEntity s = standInCrate(mate.serverLevel(), owner.getUUID(), suitId, pieces, mate.position(), mate.getYRot(), IronManEnergy.stackIntegrity(chest, suitId));
		s.crated = false;
		s.setEnergy(energy);
		s.reactor = energy;
		s.roundThem(mate);
		s.recordPosition(mate.serverLevel());
		SentryLend.say(mate, ChatFormatting.AQUA, "in_done", SentryLend.who(owner), SentryLend.name(s), Component.keybind("key.sneak"));
		SentryLend.say(owner, ChatFormatting.AQUA, "on_them", SentryLend.name(s), SentryLend.who(mate));
		return s;
	}

	private void roundThem(ServerPlayer friend) {
		homeAfter = false;
		lentTo = friend.getUUID();
		lentFlight = new LentFlight(this);
		pet = null;
		parts = null;
		flyOn = null;
		command = null;
		returning = false;
		fromDock = null;
		fromWorn = false;
		picked = false;
		clearLight();
		called = false;
		lendRecall = false;
		calledFor = 0;
		lentSince = level().getGameTime();
		lendSneak = friend.isShiftKeyDown() ? -1 : 0;
		SentryLend.LENT.put(lentTo, this);
		flying = false;
		setNoGravity(true);
		getEntityData().set(BUSY, true);
		shutRound(friend);
	}

	/** v0.18.12: did whoever has it get in by themselves? */
	public boolean ownWill() {
		return guestDuty != null;
	}

	boolean picked() {
		return picked;
	}

	/** v0.18.12: whoever has it or is about to (null: nobody), and is it still on its way to them? */
	public UUID holder() {
		return phase == PHASE_LEND ? lentTo : null;
	}

	public boolean onItsWayToThem() {
		return phase == PHASE_LEND && (lendStage == LEND_FLY || lendStage == LEND_PARTS || lendStage == LEND_SHED);
	}

	/** v0.18.12: the Armour menu sends it: awake, shut and free of whatever it was doing. False = it can't go. */
	boolean makeReady() {
		if (phase != PHASE_IDLE || busy() || fighting()) {
			return false;
		}
		setOff(false);
		endDuty();
		settling = false;
		sealing = -1;
		setOpen(false);
		return canLend();
	}

	void pickedFor(LivingEntity who, float cost) {
		charge(-IronManEnergy.capacity(suitId()) * cost);
		if (who instanceof ServerPlayer mate) {
			lendTo(mate);
		} else {
			lendToPet(who);
		}
		picked = true;
	}

	/** Off to {@code friend} ({@link SentryLend#use} did the checks). */
	void lendTo(ServerPlayer friend) {
		lentFlight = new LentFlight(this);
		sendOff(friend);
	}

	/** Off to a dog. */
	void lendToPet(LivingEntity dog) {
		pet = new SentryPet(this, dog.getUUID());
		sendOff(dog);
	}

	private void sendOff(LivingEntity who) {
		picked = false;
		guestDuty = null;
		homeAfter = false;
		target = null;
		command = null;
		returning = false;
		fromDock = null; // (off a platform for them: afterwards it stays near them too)
		clearLight();
		setInvisible(false); // (a Wraith on guard is cloaked)
		lentTo = who.getUUID();
		lendRecall = false;
		lentSince = level().getGameTime();
		called = false;
		calledFor = 0;
		lendHome = position();
		lendHomeYaw = getYRot();
		lendSneak = 0;
		callSide = new SentryCallSide();
		SentryLend.LENT.put(lentTo, this);
		flying = true;
		setNoGravity(true);
		getEntityData().set(BUSY, true);
		if (shedFrom == null) {
			fromWorn = false;
		}
		parts = LentParts.apply(shedFrom != null ? shedFrom : owner((ServerLevel) level()), this) ? LentParts.begin(this, who, shedFrom) : null;
		if (parts != null) {
			flying = false;
			noPhysics = true;
			setDeltaMovement(Vec3.ZERO);
			setStepper(who, STEP_PARTS);
			lendStage(LEND_PARTS);
			return;
		}
		if (shedFrom != null) {
			boolean front = SentryFlyOn.room(level(), position(), getYRot(), true) > 0.6 || SentryFlyOn.room(level(), position(), getYRot(), false) <= 0.6;
			flyOn = SentryFlyOn.off(getYRot(), front); // forwards, unless there is a wall
			flying = false;
			setOpen(true);
			getEntityData().set(BACK, front);
			STEPPING.add(ownerId);
			setStepper(shedFrom, STEP_SLIP_OFF);
			lendStage(LEND_SHED);
			IronManSuitUpSounds.play(this, IronManSuitUpSounds.SUIT_OPEN, 1.0f, 1.0f);
			return;
		}
		lendStage(LEND_FLY);
		IronManSounds.play(this, IronManSounds.THRUSTER, 1.0f, 1.0f);
	}

	/** Its back opens, it moves off its owner forwards -- they go on as they were -- shuts and flies. */
	private void tickShed(ServerPlayer owner) {
		noPhysics = true;
		setDeltaMovement(Vec3.ZERO);
		boolean here = owner != null && owner.isAlive() && !owner.isRemoved() && owner.distanceToSqr(this) < 64; // (however fast they go; a teleport leaves it behind)
		if (here && phaseTicks < SHED_TICKS && flyOn != null) {
			flyOn.tick(level(), owner.position(), owner.getYRot());
			Vec3 at = owner.position().add(flyOn.offset(1f));
			moveTo(at.x, at.y, at.z, flyOn.yaw(1f), 0f);
			setYHeadRot(getYRot());
			if (phaseTicks == SHED_OPEN) {
				STEPPING.remove(ownerId);
			}
			return;
		}
		STEPPING.remove(ownerId);
		flyOn = null;
		setStepper(null, STEP_NONE);
		noPhysics = false;
		setOpen(false);
		flying = true;
		lendStage(LEND_FLY);
		IronManSounds.play(this, IronManSounds.THRUSTER, 1.0f, 1.0f);
	}

	/** v0.18.11 (user): off a friend or a pet it stands guard near them, not where it once stood; no ground there: near its owner. */
	private void restNear(Entity who) {
		if (guestDuty != null && lendHome != null) {
			return; // v0.18.12: nobody sent it: back to where it stood
		}
		ServerLevel level = (ServerLevel) level();
		Vec3 at = SentryRest.near(level, this, position(), who);
		ServerPlayer owner = at == null ? owner(level) : null;
		if (owner != null) {
			at = SentryRest.near(level, this, owner.position(), owner);
		}
		if (at != null) {
			lendHome = at;
			lendHomeYaw = getYRot();
		}
	}

	/** The parts' tick on their way to somebody; true once they are all on and shut. */
	boolean partsOn() {
		setDeltaMovement(Vec3.ZERO);
		if (!parts.tick()) {
			getEntityData().set(WAITING, parts.stuck());
			if (parts.shutIn() && phaseTicks > SentryLend.REACH_TICKS) {
				LivingEntity who = ((ServerLevel) level()).getEntity(lentTo) instanceof LivingEntity e ? e : null;
				lendDone();
				SentrySend.cantGo(this, who);
			}
			return false;
		}
		parts.end(true);
		parts = null;
		return true;
	}

	/** Film tools: where its parts are on their way to somebody, or null. */
	public Vec3 partsAtForTests() {
		return parts == null ? null : parts.where();
	}

	/** Its owner wants it back: with Micro-Repeaters on, it comes off part by part. */
	void callBack() {
		called = true;
		lendRecall = false;
		homeAfter = false;
		endLend();
	}

	/**
	 * v0.18.12 (user: "it couldnt be sent home straight off them, i first had to put the suit back into sentry mode"): off whoever has it, as when it
	 * is called back (in the air it sets them down first), and from there home to a platform.
	 */
	public void homeOffThem() {
		if (phase != PHASE_LEND) {
			return;
		}
		lendRecall = false;
		if (lendStage == LEND_BACK) {
			homeNow(Math.max(0, SentryPlates.CLOSE_TICKS + 2 - phaseTicks));
			return;
		}
		homeAfter = true;
		if (lendStage != LEND_PARTS_BACK) { // (that one goes as soon as it is whole)
			called = true;
			endLend();
		}
	}

	/** Free of everybody: home it flies, in {@code wait} ticks. No platform in this dimension: to one of its owner's in another. False = it can't (a line says so). */
	private boolean homeNow(int wait) {
		ServerLevel level = (ServerLevel) level();
		net.minecraft.core.GlobalPos dock = powered() ? SentrySendHome.anyDock(level, ownerId, suitId(), this, blockPosition(), getUUID()) : null;
		if (dock == null) {
			ServerPlayer mine = SentryGuests.owner(this);
			if (mine != null) {
				SentrySendHome.tell(mine, !powered() ? integrity() <= 0f ? "wrecked" : "no_charge" : "no_platform", suitId());
			}
			return false;
		}
		lendHome = null;
		guestDuty = null;
		setNoGravity(false);
		setPhase(PHASE_IDLE);
		if (dock.dimension() == level.dimension()) {
			if (flyHome(dock.pos())) {
				phaseTicks -= wait;
			}
			return true;
		}
		ServerLevel there = level.getServer().getLevel(dock.dimension());
		if (com.projecthero.mod.ironman.suit.IronManChunkTickets.loadPlatform(there, dock.pos()) == null || !SentrySendHome.takes(there, dock.pos(), ownerId, suitId())) {
			return true; // (gone since it was noted down: it stands guard here)
		}
		level.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.4, getZ(), 14, 0.3, 0.2, 0.3, 0.05);
		IronManSounds.play(this, IronManSounds.THRUSTER, 1.0f, 1.2f);
		com.projecthero.mod.ironman.suit.IronManPlatformReturn.depositNow(level.getServer(), ownerId, dock, homeStacks());
		finish();
		return true;
	}

	/** Its owner, if they are in this world. */
	ServerPlayer ownerInWorld() {
		return owner((ServerLevel) level());
	}

	boolean calledBack() {
		return called;
	}

	/**
	 * Off {@code who} in twelve parts: onto its owner, if they called it to them, else home. False when it has to come off whole (no
	 * Micro-Repeaters, no way out, its place can't be loaded); true also while its place is still loading.
	 */
	boolean partsBack(LivingEntity who) {
		ServerLevel level = (ServerLevel) level();
		ServerPlayer owner = owner(level);
		if (!called || homeAfter || lendStage != LEND_WORN || !powered() || !LentParts.apply(owner, this)) {
			return false;
		}
		if (lendRecall) {
			return partsToOwner(owner, who);
		}
		restNear(who);
		if (lendHome == null) {
			return false;
		}
		if (!SentryLend.ready(level, lendHome)) {
			return ++calledFor < 200;
		}
		Vec3 from = position();
		moveTo(lendHome.x, lendHome.y, lendHome.z, lendHomeYaw, 0f);
		setYHeadRot(lendHomeYaw);
		parts = LentParts.begin(this, this, who);
		if (parts == null) {
			moveTo(from.x, from.y, from.z, getYRot(), 0f);
			return false;
		}
		letGoOf();
		noPhysics = true;
		flying = false;
		setNoGravity(true);
		setDeltaMovement(Vec3.ZERO);
		setStepper(this, STEP_PARTS_BACK);
		lendStage(LEND_PARTS_BACK);
		return true;
	}

	/** An Era III suit called while somebody has it: straight onto its owner, as any suit the Micro-Repeaters call. */
	private boolean partsToOwner(ServerPlayer owner, LivingEntity who) {
		int stage = lendStage, kind = stepKind();
		setPhase(PHASE_IDLE);
		getEntityData().set(BUSY, false);
		setStepper(null, STEP_NONE);
		moveTo(who.getX(), who.getY(), who.getZ(), who.yBodyRot, 0f);
		setDeltaMovement(Vec3.ZERO);
		if (com.projecthero.mod.ironman.suit.MicroRepeaterCall.callSentry(owner, this, who)) {
			letGoOf();
			return true;
		}
		getEntityData().set(BUSY, true);
		setStepper(who, kind);
		lendStage(stage);
		return false;
	}

	/** Nobody's any more: they are out of it. */
	private void letGoOf() {
		if (lentTo == null) {
			return;
		}
		STEPPING.remove(lentTo);
		SentryLend.LENT.remove(lentTo, this);
		if (pet == null && level().getServer() != null && level().getServer().getPlayerList().getPlayer(lentTo) != null) {
			LentFlight.release(level().getServer().getPlayerList().getPlayer(lentTo));
		}
		lentTo = null;
		pet = null;
		lentFlight = null;
		getEntityData().set(TARGET_ID, -1);
	}

	/** On its way home in parts: they put it together again where it stood. */
	private void tickPartsBack(ServerLevel level) {
		setDeltaMovement(Vec3.ZERO);
		if (phaseTicks % 40 == 0) {
			SentryLend.ticket(level, blockPosition());
		}
		boolean whole = parts == null || parts.tick();
		getEntityData().set(WAITING, !whole && parts.stuck());
		if (whole || parts.stuck() && phaseTicks > SentryLend.REACH_TICKS) {
			if (!whole) { // no way home: it pulls itself together where its parts are
				Vec3 at = parts.where().subtract(0, 1, 0);
				if (level.noCollision(this, getDimensions(getPose()).makeBoundingBox(at).deflate(0.01))) {
					moveTo(at.x, at.y, at.z, getYRot(), 0f);
				}
				if (owner(level) != null) {
					SentryLend.say(owner(level), ChatFormatting.RED, "no_way_home", com.projecthero.mod.ironman.suit.EraThreeCall.name(suitId()));
				}
			}
			if (parts != null) {
				parts.end(true);
				parts = null;
			}
			noPhysics = false;
			getEntityData().set(BUSY, false);
			setStepper(null, STEP_NONE);
			IronManSuitUpSounds.playOn(this, 1.0, 0, IronManSuitUpSounds.LOCK_HEAVY, 0.7f, 1.0f);
			standReady();
		}
	}

	/** Gametests: how many of the twelve parts are on whoever they fly to, or -1 when it isn't in parts. */
	public int partsForTests() {
		return parts == null ? -1 : parts.count();
	}

	/** Gametests: not a spark left in its reactor. */
	public void emptyForTests() {
		charge(-1.0e6f);
	}

	/** Gametests: as if this many ticks had gone by while somebody had it. */
	public void ageForTests(int ticks) {
		phaseTicks += ticks;
		tickCount += ticks;
	}

	/** Who has it, or null. */
	UUID lentTo() {
		return lentTo;
	}

	LentFlight lentFlight() {
		return lentFlight;
	}

	public int lendStage() {
		return lendStage;
	}

	int stageTicks() {
		return phaseTicks;
	}

	void lendStage(int stage) {
		lendStage = stage;
		setPhase(PHASE_LEND);
	}

	/** When it was sent off. */
	long lentSince() {
		return lentSince;
	}

	/** Is it already coming off somebody to go to its owner? */
	boolean recalling() {
		return phase == PHASE_LEND && lendRecall;
	}

	/** v0.18.11: its owner calls it (H) while somebody has it: off them, and it stands there ready to come. */
	public void recall() {
		if (phase != PHASE_LEND) {
			return;
		}
		homeAfter = false;
		wake();
		if (lendStage == LEND_BACK) {
			lendRecall = true;
			standReady();
		} else if (lendStage == LEND_PARTS_BACK) {
			lendRecall = true; // it comes as soon as it is whole
		} else {
			called = true;
			lendRecall = true;
			endLend();
		}
	}

	/** Called back, let go, or worn out: down first if they are in the air, then open and let them out (or, not there yet, turn round). */
	public void endLend() {
		if (!lending()) {
			return;
		}
		wake();
		if (lendStage == LEND_SHED) {
			lendDone();
			return;
		}
		if (pet != null) {
			pet.end();
			return;
		}
		ServerPlayer friend = level().getPlayerByUUID(lentTo) instanceof ServerPlayer sp && sp.isAlive() ? sp : null;
		if (lendStage == LEND_WORN && friend != null && !friend.isPassenger() && !friend.isInWater() && !friend.isSpectator()) {
			if (!friend.onGround() || IronManFlight.isFlying(friend)) {
				lentFlight.land(friend);
				return; // tickLend opens it once they stand
			}
			if (com.projecthero.mod.ironman.endosym.EndoSymSuit.takesBack(this)) {
				lendDone(); // v0.18.12: the living suit never opens, it flows off them
				return;
			}
			if (partsBack(friend)) {
				return;
			}
			noPhysics = false;
			moveTo(friend.getX(), friend.getY(), friend.getZ(), friend.getYRot(), 0f);
			setYHeadRot(friend.getYRot());
			stepOutDist = turnToRoom((ServerLevel) level(), friend, STEP_OUT_DIST);
			setOpen(true);
			getEntityData().set(BACK, false);
			STEPPING.add(lentTo);
			setStepper(friend, STEP_WRAP);
			friend.removeAttached(com.projecthero.mod.attachment.ModAttachments.LENT_SUIT);
			IronManSounds.play(this, IronManSounds.RELEASE, 0.9f, 1.0f);
			lendStage(LEND_OPEN);
		} else if (lendStage != LEND_OPEN) {
			lendDone(); // in a boat, in the water, gone, or never in it: it simply comes off
		}
	}

	/** Nobody in it any more: close, and on guard near them. */
	void lendDone() {
		Entity had = lentTo == null ? null : ((ServerLevel) level()).getEntity(lentTo); // v0.18.12
		boolean home = homeAfter;
		int shut = lendStage == LEND_OPEN || lendStage == LEND_CLOSE ? SentryPlates.CLOSE_TICKS + 2 : 0;
		homeAfter = false;
		if (lendStage == LEND_SHED) {
			STEPPING.remove(ownerId);
		}
		if (parts != null) { // broken off half way: it pulls itself together where its parts are, if there is room
			Vec3 at = parts.where().subtract(0, 1, 0);
			parts.end(false);
			parts = null;
			if (level().isLoaded(BlockPos.containing(at)) && level().noCollision(getDimensions(getPose()).makeBoundingBox(at).deflate(0.01))) {
				moveTo(at.x, at.y, at.z, getYRot(), 0f);
			}
			flying = true;
		}
		restNear(lentTo == null ? null : ((ServerLevel) level()).getEntity(lentTo));
		if (lentTo != null) {
			STEPPING.remove(lentTo);
			SentryLend.LENT.remove(lentTo, this);
			if (pet == null && level().getServer() != null && level().getServer().getPlayerList().getPlayer(lentTo) != null) {
				LentFlight.release(level().getServer().getPlayerList().getPlayer(lentTo));
			}
			lentTo = null;
		}
		if (pet != null && integrity <= 0f) {
			PetGuard.release(pet.wearer());
		}
		boolean onDog = pet != null && (stepKind() == STEP_PET || stepKind() == STEP_NONE) && lendStage == LEND_WORN;
		pet = null;
		lentFlight = null;
		flyOn = null;
		setStepper(null, STEP_NONE);
		getEntityData().set(TARGET_ID, -1);
		getEntityData().set(BUSY, false);
		noPhysics = false;
		setOpen(false);
		arriveBest = null;
		arriveStuck = 0;
		if (onDog && !level().noCollision(this)) { // it was in the dog, not beside it
			setPos(getX(), getY() + 0.05, getZ());
		}
		if (com.projecthero.mod.ironman.endosym.EndoSymSuit.backFrom(this, had, lendHome != null ? lendHome : position(), lendRecall, home)) {
			return; // v0.18.12: it lives again
		}
		if (home && !lendRecall && homeNow(shut)) {
			return;
		}
		if (lendRecall) {
			standReady();
		} else if (powered()) {
			lendStage(LEND_BACK);
		} else {
			standReady(); // out of integrity: it stays where they left it
		}
	}

	private void standReady() {
		flying = false;
		setNoGravity(false);
		setDeltaMovement(Vec3.ZERO);
		lendHome = null;
		boolean call = lendRecall;
		lendRecall = false;
		SentryDuty was = guestDuty;
		guestDuty = null;
		setPhase(PHASE_IDLE);
		if (!call && was != null && was.job() == SentryDuty.Job.PLACE && was.spot().distanceToSqr(position()) < 1.0) {
			duty = was; // v0.18.12: on guard there as before
		}
		int mode = partsMode; // v0.18.11 Extremis: back from its wearer
		BlockPos dock = partsDock;
		partsMode = -1;
		partsDock = null;
		if (mode >= 0 && !call && powered()) {
			setMode(mode);
			recordPosition((ServerLevel) level());
			if (dock != null && flyHome(dock)) {
				phaseTicks -= LentParts.LINGER + 4; // (its last plates are still going on, on every screen)
			}
		}
		if (homeAfter) { // v0.18.12: sent home while its parts were on their way back
			homeAfter = false;
			if (!call) {
				homeNow(LentParts.LINGER + 4);
			}
		}
		if (call && owner((ServerLevel) level()) != null) {
			com.projecthero.mod.ironman.suit.EraThreeCall.bring(owner((ServerLevel) level()), this);
		}
	}

	/** On a dog: with it, wherever it goes. */
	void follow(LivingEntity dog) {
		noPhysics = true;
		flying = false;
		setNoGravity(true);
		if (stepperId() != dog.getId() || stepKind() != STEP_PET) {
			setStepper(dog, STEP_PET); // after a reload
		}
		moveTo(dog.getX(), dog.getY(), dog.getZ(), dog.getYRot(), 0f);
		setDeltaMovement(Vec3.ZERO);
		showCharge();
	}

	/** Whoever has it teleported: after them. */
	void jumpTo(Entity who) {
		moveTo(who.getX(), who.getY(), who.getZ(), who.getYRot(), 0f);
		setDeltaMovement(Vec3.ZERO);
	}

	/** Over a pet: it hangs there by its jets, wherever the pet goes. */
	void hangOver(Vec3 at, float yaw) {
		flying = false;
		noPhysics = true;
		setNoGravity(true);
		setDeltaMovement(Vec3.ZERO);
		moveTo(at.x, at.y, at.z, yaw, 0f);
		setYHeadRot(yaw);
	}

	/** Whole and in the air already: off it goes, with nothing to close and no coming down first. */
	void homeFromTheAir() {
		lendDone();
		if (lendStage == LEND_BACK && phase == PHASE_LEND) {
			phaseTicks = SentryPlates.CLOSE_TICKS + 2;
			flying = true;
			setNoGravity(true);
			setDeltaMovement(Vec3.ZERO);
		}
	}

	void landed() {
		flying = false;
		setDeltaMovement(Vec3.ZERO);
	}

	/** After everything has ticked: the dog looks at what it shoots. */
	void petLook() {
		if (pet != null && !isRemoved()) {
			pet.look();
		}
	}

	void petTarget(LivingEntity t) {
		getEntityData().set(TARGET_ID, t == null ? -1 : t.getId());
	}

	void petShot() {
		shotsFired++;
		getEntityData().set(SHOTS, getEntityData().get(SHOTS) + 1);
	}

	/** Out of its reactor (every suit that can be lent has a real one); false once it is empty. */
	public boolean drain(float amount) {
		charge(-amount);
		return reactorCharge() > 0f;
	}

	void charge(float amount) {
		float now = Mth.clamp(reactorCharge() + amount, 0f, IronManEnergy.capacity(suitId()));
		if (realCharge()) {
			setEnergy(now);
		} else {
			reactor = now;
		}
	}

	private void showCharge() {
		if (tickCount % 20 == 0 || getEntityData().get(STEP_TICK) == 0) {
			chargeNow();
		}
	}

	/** What its wearer's screen shows of the charge, from this tick on (so it never starts at 0). */
	void chargeNow() {
		getEntityData().set(STEP_TICK, Mth.ceil(100f * reactorCharge() / Math.max(1f, IronManEnergy.capacity(suitId()))));
	}

	/**
	 * A hit on whoever it was sent to: how much of it still lands on them. Closing and opening nothing does; worn, a squad mate takes it as
	 * its owner would, through its armour ({@link LentArmour}; {@link #wornHit} is what it costs). A pet is never hurt at all: every kind of hit is the suit's ({@link PetGuard}).
	 */
	public float takeFor(LivingEntity friend, DamageSource source, float amount) {
		boolean onPet = pet != null;
		if (PetGuard.absolute(source) || lendStage == LEND_FLY || lendStage == LEND_PARTS) {
			return amount;
		}
		if (lendStage != LEND_WORN || !onPet && source.is(net.minecraft.tags.DamageTypeTags.IS_FALL)) {
			friend.resetFallDistance();
			return 0f;
		}
		if (!onPet) {
			return LentArmour.passes((ServerPlayer) friend, this, source, amount); // v0.18.11 (user): as its owner takes it
		}
		PetGuard.remember(this, friend, source);
		long now = level().getGameTime();
		float fresh = amount;
		if (now - lastTaken < 10) {
			fresh = amount - lastTakenAmount;
			if (fresh <= 0f) {
				return 0f;
			}
		} else {
			lastTaken = now;
		}
		lastTakenAmount = amount;
		if (integrity <= 0f) {
			return 0f; // broken already, only setting them down
		}
		float left = integrity - fresh;
		setIntegrity(Math.max(0f, left));
		struck(friend, left <= 0f);
		return 0f;
	}

	/** v0.18.11 (user): a hit has got through its armour to the squad mate in it: their health and its integrity both lose that much. */
	public float wornHit(ServerPlayer friend, DamageSource source, float taken) {
		if (taken <= 0f || integrity <= 0f || lendStage != LEND_WORN || !com.projecthero.mod.ironman.IronManDamage.absorbable(source)) {
			return 0f;
		}
		float lost = Math.min(integrity, taken * com.projecthero.mod.ironman.IronManDamage.hullShare(suit()));
		setIntegrity(integrity - lost);
		struck(friend, integrity <= 0f);
		return lost;
	}

	/** After the armour: what its Resistance and Protection leave of a hit on the squad mate in it. */
	public float afterArmour(ServerPlayer friend, DamageSource source, float landed) {
		return lendStage == LEND_WORN && pet == null ? LentArmour.after(friend, this, source, landed) : landed;
	}

	private void struck(LivingEntity friend, boolean broken) {
		ServerLevel level = (ServerLevel) level();
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, friend.getX(), friend.getY() + friend.getBbHeight() * 0.55, friend.getZ(), 8, 0.3, friend.getBbHeight() * 0.28, 0.3, 0.08);
		level.playSound(null, friend.getX(), friend.getY(), friend.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.25f, 1.8f);
		if (!broken) {
			return;
		}
		IronManSounds.play(friend, IronManSounds.POWER_FAIL, 1.0f, 1.0f);
		if (friend instanceof ServerPlayer sp) {
			SentryLend.say(sp, ChatFormatting.RED, "worn_out");
		} else if (owner((ServerLevel) level()) != null) {
			SentryLend.say(owner((ServerLevel) level()), ChatFormatting.RED, "pet_worn_out", friend.getDisplayName());
		}
	}

	private void tickLend(ServerLevel level, ServerPlayer owner) {
		if (lendStage == LEND_SHED) {
			tickShed(owner);
			return;
		}
		if (guestDuty != null) {
			owner = SentryGuests.owner(this); // v0.18.12: wherever they are, as long as they are online
		}
		if ((lendStage == LEND_FLY || lendStage == LEND_PARTS) && phaseTicks % 20 == 0) { // a long way: both ends stay loaded
			SentryLend.ticket(level, blockPosition());
			LivingEntity dog = pet == null ? null : pet.wearer();
			if (dog != null) {
				SentryLend.ticket(level, dog.blockPosition());
			}
		}
		if (lendStage == LEND_BACK) {
			tickLendBack(level, owner);
			return;
		}
		if (lendStage == LEND_PARTS_BACK) {
			tickPartsBack(level);
			return;
		}
		if (pet != null) {
			pet.tick(level, owner);
			return;
		}
		Player at = lentTo == null ? null : level.getPlayerByUUID(lentTo);
		ServerPlayer friend = at instanceof ServerPlayer sp && sp.isAlive() && !sp.isRemoved() && !sp.isSpectator() ? sp : null;
		if (friend == null) {
			lendDone(); // they left, died or changed dimension: the suit has everything it came with
			return;
		}
		if (owner == null && lendStage != LEND_OPEN) {
			endLend();
			return;
		}
		switch (lendStage) {
			case LEND_FLY -> {
				if (tripShutIn()) {
					lendDone();
					SentrySend.cantGo(this, friend); // v0.18.11: the next closest one instead
					return;
				}
				if (!SentryLend.fits(friend)) {
					SentryLend.say(owner, ChatFormatting.RED, "cant_reach", SentryLend.who(friend));
					lendDone();
					return;
				}
				if (flyOn == null && !startOn(friend)) {
					travel(friend, beside(friend)); // round whatever is in the way; no way in: it waits there until there is one, or it is called back
					return;
				}
				int now = comeOn(friend); // v0.18.11: they go on as they were
				if (now > 0) {
					lendSneak = 0;
					lendStage(LEND_CLOSE);
				} else if (now < 0) {
					letOn(friend, lentTo);
					getEntityData().set(BUSY, true);
				}
			}
			case LEND_PARTS -> {
				if (!SentryLend.fits(friend)) {
					SentryLend.say(owner, ChatFormatting.RED, "cant_reach", SentryLend.who(friend));
					lendDone();
				} else if (partsOn()) {
					shutRound(friend);
				}
			}
			case LEND_CLOSE -> {
				if (!SentryLend.fits(friend)) { // they got into a boat, a bed or another suit meanwhile: nothing has changed hands
					SentryLend.say(owner, ChatFormatting.RED, "cant_reach", SentryLend.who(friend));
					lendDone();
					return;
				}
				if (closeRound(friend, phaseTicks)) {
					lendSneak = 0;
					STEPPING.remove(lentTo);
					flyOn = null;
					shutRound(friend);
				}
			}
			case LEND_WORN -> {
				moveTo(friend.getX(), friend.getY(), friend.getZ(), friend.getYRot(), 0f);
				setYHeadRot(friend.getYRot());
				setDeltaMovement(Vec3.ZERO);
				showCharge();
				lentFlight.tick(friend);
				boolean grounded = friend.onGround() && !IronManFlight.isFlying(friend);
				if (grounded && tickCount % 20 == 0 && suit() != null) {
					charge(suit().energyRegenPerSecond()); // as when it is worn
				}
				// in the air sneak flies down; still held at touchdown it means nothing until it has been let go
				lendSneak = !friend.isShiftKeyDown() ? 0 : !grounded || lendSneak < 0 ? -1 : lendSneak + 1;
				if (called || integrity <= 0f || lendSneak >= SentryLend.LEAVE_TICKS || !SentryLend.fits(friend) || lentFlight.landing()
						|| com.projecthero.mod.ironman.endosym.EndoSymSuit.SUIT.equals(suitId()) && com.projecthero.mod.ironman.extremis.Extremis.has(friend) // v0.18.12: never in one body with it
						|| tickCount % 20 == 0 && !com.projecthero.mod.squad.Squads.areAllies(owner, friend)) {
					endLend();
				}
			}
			default -> tickLendOpen(level, friend);
		}
	}

	/** It is on them. */
	private void shutRound(ServerPlayer friend) {
		noPhysics = true;
		moveTo(friend.getX(), friend.getY(), friend.getZ(), friend.getYRot(), 0f);
		chargeNow();
		setStepper(friend, STEP_LENT);
		friend.setAttached(com.projecthero.mod.attachment.ModAttachments.LENT_SUIT, suitId());
		IronManSounds.play(friend, IronManSounds.POWER_UP, 0.9f, 1.0f);
		lendStage(LEND_WORN);
	}

	/** The front opens and they walk out of it, as an owner does. */
	private void tickLendOpen(ServerLevel level, ServerPlayer friend) {
		Vec3 fwd = forward();
		if (phaseTicks < EJECT_PUSH_TICK) {
			if (phaseTicks % 3 == 0) {
				IronManSuitUpSounds.playOn(this, 1.0, 0, IronManSuitUpSounds.UNLOCK, 0.6f, 0.9f + phaseTicks * 0.05f);
			}
			guide(level, friend, position(), position(), getYRot());
			return;
		}
		if (phaseTicks < EJECT_CLOSE_TICK) {
			setStepper(friend, STEP_OUT);
			float t0 = Math.min(1f, (phaseTicks - EJECT_PUSH_TICK) / (float) STEP_OUT_TICKS);
			float t1 = Math.min(1f, (phaseTicks + 1 - EJECT_PUSH_TICK) / (float) STEP_OUT_TICKS);
			guide(level, friend, position().add(fwd.scale(stepOutDist * smooth(t0))), position().add(fwd.scale(stepOutDist * smooth(t1))), getYRot());
			return;
		}
		Vec3 clear = position().add(fwd.scale(stepOutDist));
		if (friend.position().subtract(clear).horizontalDistance() > 0.35) {
			friend.teleportTo(level, clear.x, friend.getY(), clear.z, friend.getYRot(), friend.getXRot());
		}
		lendDone();
	}

	/** To its place near whoever had it ({@link #restNear}); and if it can't get there, there it is. */
	private void tickLendBack(ServerLevel level, ServerPlayer owner) {
		if (phaseTicks < SentryPlates.CLOSE_TICKS + 2) {
			walk(Vec3.ZERO); // closing up first
			return;
		}
		if (guestDuty != null && lendHome != null && lendHome.distanceTo(position()) > 0.6) { // v0.18.12: however far that is, as on any order
			SentryDuty back = guestDuty.again();
			guestDuty = null;
			lendHome = null;
			setPhase(PHASE_IDLE);
			giveDuty(back, 0f);
			return;
		}
		Vec3 spot = lendHome;
		if (spot == null) {
			spot = owner == null ? position() : landingSpot(level, owner);
		}
		if (spot.distanceTo(position()) > 0.6 && !travel(null, spot)) {
			if ((trip.shutIn() || trip.waited() > HOME_WAIT) && !hop(spot, null)) { // walled up since: here will do
				if (owner != null) {
					SentryLend.say(owner, ChatFormatting.RED, "no_way_home", com.projecthero.mod.ironman.suit.EraThreeCall.name(suitId()));
				}
				standReady();
			}
			return;
		}
		if (Math.abs(Mth.wrapDegrees(getYRot() - lendHomeYaw)) > 3f) { // the way it stood first, then down
			setDeltaMovement(Vec3.ZERO);
			setYRot(Mth.approachDegrees(getYRot(), lendHomeYaw, 22f));
			setYHeadRot(getYRot());
			setYBodyRot(getYRot());
			return;
		}
		if (settle(spot, null)) {
			flying = false;
			setNoGravity(false);
			setDeltaMovement(Vec3.ZERO);
			lendHome = null;
			SentryDuty was = guestDuty;
			guestDuty = null;
			setPhase(PHASE_IDLE);
			duty = was != null && was.job() == SentryDuty.Job.PLACE ? was : null;
			IronManSounds.play(this, IronManSounds.POD_LAND, 0.5f, 1.3f);
		}
	}

	/** v0.18.11 (synced, once a second): percent of its reactor, while somebody else has it. */
	public int lentCharge() {
		return stepKind() == STEP_LENT || stepKind() == STEP_PET ? getEntityData().get(STEP_TICK) : 0;
	}

	// ------------------------------------------------------------------ movement

	/** Ground movement: gravity, steps up a block, hops if it walks into something. */
	private void walk(Vec3 want) {
		flying = false;
		setNoGravity(false);
		Vec3 v = getDeltaMovement();
		double hx = Mth.lerp(0.5, v.x, want.x);
		double hz = Mth.lerp(0.5, v.z, want.z);
		boolean space = com.projecthero.mod.space.SpaceDimensions.isSpace(level().dimension()); // v0.18.11: there it stands where it was left
		double vy = space ? v.y * 0.8 : v.y - 0.08;
		if (horizontalCollision && onGround() && want.horizontalDistanceSqr() > 1.0e-4) {
			ServerPlayer mine = level() instanceof ServerLevel sl ? owner(sl) : null;
			if (mine == null || !com.projecthero.mod.ironman.suit.flight.FlightDoors.ahead((ServerLevel) level(), mine, this, want)) { // a door is opened, not climbed
				vy = 0.42;
			}
		}
		setDeltaMovement(hx, vy, hz);
		move(MoverType.SELF, getDeltaMovement());
		Vec3 after = getDeltaMovement();
		setDeltaMovement(after.x * 0.91, after.y * 0.98, after.z * 0.91);
	}

	/** Fly towards {@code dest} (the suit's feet), climbing over whatever is in the way. Thruster fx are client-side. */
	void flyTowards(Vec3 dest, double speed) {
		if (!flying) {
			IronManSounds.play(this, IronManSounds.THRUSTER, 0.7f, 1.1f); // take-off
		}
		flying = true;
		setNoGravity(true);
		Vec3 to = dest.subtract(position());
		Vec3 want = to.lengthSqr() < 1.0e-6 ? Vec3.ZERO : to.normalize().scale(Math.min(speed, to.length()));
		if (horizontalCollision) {
			want = new Vec3(want.x * 0.3, Math.max(want.y, 0.45), want.z * 0.3); // climb over what is in the way
		}
		Vec3 vel = getDeltaMovement().lerp(want, 0.3);
		setDeltaMovement(vel);
		move(MoverType.SELF, vel);
		if (vel.horizontalDistanceSqr() > 0.0025) {
			float want2 = (float) (Mth.atan2(vel.z, vel.x) * (180.0 / Math.PI)) - 90f;
			setYRot(Mth.approachDegrees(getYRot(), want2, 25f));
			setYHeadRot(getYRot());
		}
		if (tickCount % 20 == 0) {
			IronManSounds.play(this, IronManSounds.THRUSTER, 0.35f, 1.0f);
		}
	}

	/**
	 * Settle down onto the ground at {@code spot} (thrusters still on): eases over it and sinks, turning to face
	 * {@code face}. Returns true once it is standing.
	 */
	private boolean settle(Vec3 spot, Vec3 face) {
		flying = true;
		setNoGravity(true);
		Vec3 to = spot.subtract(position());
		Vec3 vel = new Vec3(to.x * 0.3, Mth.clamp(to.y * 0.3 - 0.06, -0.4, 0.2), to.z * 0.3);
		setDeltaMovement(vel);
		move(MoverType.SELF, vel);
		if (face != null) {
			faceTowards(face);
		}
		if (onGround() || verticalCollisionBelow || (Math.abs(to.y) < 0.08 && to.horizontalDistance() < 0.2)) {
			flying = false;
			setNoGravity(false);
			setDeltaMovement(Vec3.ZERO);
			if (level() instanceof ServerLevel sl) {
				sl.sendParticles(ParticleTypes.POOF, getX(), getY() + 0.05, getZ(), 8, 0.3, 0.02, 0.3, 0.02);
			}
			IronManSounds.play(this, IronManSounds.CLAMP, 0.6f, 0.8f);
			return true;
		}
		return false;
	}

	/** v0.15.15: walking towards the owner, the ground ahead drops away (a ravine, a cliff, open water): fly instead. */
	private boolean gapAhead(ServerLevel level, Vec3 dir) {
		if (!onGround() || dir.lengthSqr() < 1.0e-4) {
			return false;
		}
		Vec3 n = dir.normalize();
		BlockPos p = BlockPos.containing(getX() + n.x * 1.1, getY() - 0.2, getZ() + n.z * 1.1);
		for (int i = 0; i < 4; i++) {
			BlockPos q = p.below(i);
			if (!level.getFluidState(q).isEmpty()) {
				return true; // water / lava: hop over it
			}
			if (!level.getBlockState(q).getCollisionShape(level, q).isEmpty()) {
				return false;
			}
		}
		return true;
	}

	/**
	 * Follow / Defensive movement. v0.15.15 (user): walks with a real walk cycle; takes off (Iron Man flight pose,
	 * thrusters) when the owner is far ahead, well above / below it, across a gap in the ground, or it is stuck -- and
	 * lands near them to walk again. Past {@link #TELEPORT_RANGE} it still teleports beside them.
	 */
	private void follow(ServerLevel level, ServerPlayer owner) {
		double dist = distanceTo(owner);
		if (dist > TELEPORT_RANGE && hulkbuster()) {
			teleportNear(level, owner);
			return;
		}
		Vec3 flat = owner.position().subtract(position()).multiply(1, 0, 1);
		if (!hulkbuster() && (travelling() || dist > TELEPORT_RANGE || (flying && horizontalCollision || stuckTicks > 10) && !clearTo(owner.position().add(0, 0.1, 0)))) {
			Vec3 by = followLanding(level, owner, flat);
			if (travel(owner, by)) { // v0.18.11: far off or something in the way: round it
				walking = false;
				stuckTicks = 0;
			} else if ((tripShutIn() || tripWaited() > HOME_WAIT) && dist < 200 && hop(by, owner)) { // no way at all
				walking = false;
				stuckTicks = 0;
			}
			return;
		}
		boolean high = Math.abs(owner.getY() - getY()) > 3.5;
		boolean far = flat.length() > FLY_RANGE;
		// v0.18.11: near a Power Dampener it keeps its feet on the ground, unless it is stuck there
		boolean dampened = com.projecthero.mod.dampener.DampenerFields.covers(this);
		if (!flying && (stuckTicks > STUCK_TICKS || !dampened && (far || high
				|| (walking && flat.length() > FOLLOW_STOP + 0.5 && gapAhead(level, flat))))) {
			flying = true;
			stuckTicks = 0;
			IronManSounds.play(this, IronManSounds.THRUSTER, 0.8f, 1.1f);
			setDeltaMovement(getDeltaMovement().add(0, 0.35, 0)); // lift off
		}
		if (flying) {
			Vec3 spot = followLanding(level, owner, flat); // ground near them (not thin air off a ledge)
			double hd = spot.subtract(position()).horizontalDistance();
			boolean ownerAirborne = !owner.onGround() && !owner.isInWater();
			if (hd < 1.0 && !ownerAirborne && Math.abs(spot.y - getY()) < 3.0) {
				if (settle(spot, owner.position())) {
					walking = false;
					stuckTicks = 0;
				}
				return;
			}
			// cruise a little above the line to them, coming down on the last stretch
			double over = Math.min(2.0, 0.6 + hd * 0.12);
			flyTowards(spot.add(0, over, 0), Math.min(1.2, 0.35 + dist * 0.07));
			return;
		}
		Vec3 clear = dist > 1.2 ? outOfDoorway(owner) : null;
		if (dist > FOLLOW_START || clear != null || (walking && dist > FOLLOW_STOP)) {
			walking = true;
			Vec3 dir = clear != null ? clear : owner.position().subtract(position()).multiply(1, 0, 1);
			Vec3 want = dir.lengthSqr() < 1.0e-4 ? Vec3.ZERO : dir.normalize().scale(WALK_SPEED);
			Vec3 before = position();
			walk(want);
			if (target == null) {
				faceTowards(position().add(want));
			}
			if (position().subtract(before).horizontalDistanceSqr() < 0.0016) { // (hopping at a wall is not getting on)
				stuckTicks++;
			} else {
				stuckTicks = 0;
			}
		} else {
			walking = false;
			stuckTicks = 0;
			walk(Vec3.ZERO);
			if (target == null) {
				faceTowards(owner.position());
			}
		}
	}

	/** v0.18.11: it never stops in a doorway, or the door couldn't shut behind it: the way straight through, to {@code owner}'s side. Null = it stands in none. */
	private Vec3 outOfDoorway(ServerPlayer owner) {
		var box = getBoundingBox().inflate(0.06, 0, 0.06);
		for (BlockPos q : BlockPos.betweenClosed(BlockPos.containing(box.minX, getY() + 0.1, box.minZ), BlockPos.containing(box.maxX, getY() + 0.1, box.maxZ))) {
			var s = level().getBlockState(q);
			boolean door = s.getBlock() instanceof net.minecraft.world.level.block.DoorBlock;
			if (!door && !(s.getBlock() instanceof net.minecraft.world.level.block.FenceGateBlock) || !s.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN)) {
				continue;
			}
			var axis = s.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING).getAxis();
			double mid = q.get(axis) + 0.5, side = owner.position().get(axis) - mid;
			if (Math.abs(side) < 0.9) { // (they stand in it themselves)
				side = position().get(axis) - mid;
			}
			double to = side < 0 ? -1 : 1;
			return axis == net.minecraft.core.Direction.Axis.X ? new Vec3(to, 0, 0) : new Vec3(0, 0, to);
		}
		return null;
	}

	private void teleportNear(ServerLevel level, ServerPlayer owner) {
		Vec3 back = Vec3.directionFromRotation(0f, owner.getYRot()).scale(-2.0);
		Vec3[] tries = { owner.position().add(back), owner.position().add(back.z, 0, -back.x),
				owner.position().add(-back.z, 0, back.x), owner.position() };
		Vec3 at = owner.position();
		for (Vec3 c : tries) {
			if (level.noCollision(this, bodyDims().makeBoundingBox(c))) {
				at = c;
				break;
			}
		}
		clearLight();
		moveTo(at.x, at.y, at.z, owner.getYRot(), 0f);
		setDeltaMovement(Vec3.ZERO);
		flying = false;
		stuckTicks = 0;
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 1.0, at.z, 10, 0.3, 0.6, 0.3, 0.05);
	}

	// ------------------------------------------------------------------ v0.15.15: a called Mark 8 flying in

	/** Where a called suit lands: {@link #ARRIVE_FRONT} in front of the owner (else nearer / beside them), on the ground. */
	public Vec3 landingSpot(ServerLevel level, ServerPlayer owner) {
		Vec3 fwd = Vec3.directionFromRotation(0f, owner.getYRot());
		Vec3 right = new Vec3(-fwd.z, 0, fwd.x);
		Vec3[] tries = { fwd.scale(ARRIVE_FRONT), fwd.scale(1.4), fwd.scale(1.4).add(right.scale(1.2)),
				fwd.scale(1.4).add(right.scale(-1.2)), right.scale(1.6), right.scale(-1.6) };
		Vec3 found = groundNear(level, owner, tries);
		return found != null ? found : owner.position().add(fwd.scale(ARRIVE_FRONT));
	}

	/** v0.15.15 Follow: where to come down near the owner -- standing ground at their level, on this side of them. */
	private Vec3 followLanding(ServerLevel level, ServerPlayer owner, Vec3 flat) {
		Vec3 back = flat.lengthSqr() < 1.0e-4 ? Vec3.directionFromRotation(0f, owner.getYRot()).scale(-1) : flat.normalize().scale(-1);
		Vec3 right = new Vec3(-back.z, 0, back.x);
		Vec3[] tries = { back.scale(FOLLOW_STOP), back.scale(1.5), right.scale(1.5), right.scale(-1.5),
				back.scale(1.0).add(right.scale(1.0)), back.scale(1.0).add(right.scale(-1.0)), back.scale(0.8) };
		Vec3 found = groundNear(level, owner, tries);
		return found != null ? found : owner.position().add(back.scale(FOLLOW_STOP));
	}

	/** The first of {@code offsets} (from the owner) with standing ground within a block up / three down of their feet. */
	private Vec3 groundNear(ServerLevel level, ServerPlayer owner, Vec3[] tries) {
		var dims = bodyDims();
		for (Vec3 off : tries) {
			Vec3 c = owner.position().add(off);
			// find the ground under it (a step up or a short drop)
			for (int dy = 1; dy >= -3; dy--) {
				Vec3 at = new Vec3(c.x, Math.floor(owner.getY()) + dy, c.z);
				BlockPos below = BlockPos.containing(at.x, at.y - 0.5, at.z);
				if (!level.getBlockState(below).getCollisionShape(level, below).isEmpty()
						&& level.noCollision(this, dims.makeBoundingBox(at))) {
					double top = below.getY() + level.getBlockState(below).getCollisionShape(level, below).max(net.minecraft.core.Direction.Axis.Y);
					Vec3 on = new Vec3(at.x, top, at.z);
					if (level.noCollision(this, dims.makeBoundingBox(on))) {
						return on;
					}
				}
			}
		}
		return null;
	}

	/**
	 * v0.15.15: the called suit's flight in, onto the landing spot by the owner. v0.18.11: a real flight ({@code SuitFlight}) with
	 * no clock and no teleport; only the Hulkbuster keeps the old one. Owner gone: it just comes down where it is.
	 */
	private void tickArrive(ServerLevel level, ServerPlayer owner) {
		if (owner == null && fromAfar) {
			breakOff(null); // v0.18.11: it may be high over the void
			return;
		}
		if (owner == null) {
			flight = null; // v0.18.11: they are gone (logged out, another dimension): it comes down where it is and stands there
			if (settle(position().add(0, -1.0, 0), null) || phaseTicks > ARRIVE_TIMEOUT) {
				land(null);
			}
			return;
		}
		if (calledIn && !canRescue(owner)) {
			swap = false;
			calledIn = false; // v0.18.11: they put another suit on -- it lands and stands as a sentry
			setOpen(false);
		}
		if (calledIn && !swap && com.projecthero.mod.ironman.extremis.ExtremisPlates.near(this, owner)) { // v0.18.11 (user): the Mk XVI comes apart and flies onto them
			setMode(calledMode);
			Vec3 from = position().subtract(owner.position());
			equipOnto(owner);
			SuitSwap.letGo(owner, true);
			discard();
			com.projecthero.mod.ironman.extremis.ExtremisPlates.on(owner, from);
			return;
		}
		if (calledIn && !swap && !hulkbuster() && SentryCatch.falling(owner) && SentryCatch.inTime(owner, distanceTo(owner)) && clearTo(owner.position())) {
			flight = null;
			beginCatch(owner);
			return;
		}
		if (!hulkbuster()) { // (the Hulkbuster still drops out of orbit, below)
			if (flight == null) {
				flight = com.projecthero.mod.ironman.suit.flight.SuitFlight.whole(owner, position(), getYRot());
				flightKnocks = 0;
			}
			if (flight != null) {
				flyHere(level, owner);
			} else if (++flightShut > 60) {
				noWayHere(level, owner);
			}
			return;
		}
		Vec3 spot = landingSpot(level, owner);
		double hd = spot.subtract(position()).horizontalDistance();
		if (arriveBest == null || hd < arriveBest.x - 0.05) {
			arriveBest = new Vec3(hd, 0, 0);
			arriveStuck = 0;
		} else {
			arriveStuck++;
		}
		if (phaseTicks > ARRIVE_TIMEOUT || arriveStuck > 80) {
			clearLight();
			moveTo(spot.x, spot.y, spot.z, getYRot(), 0f);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, spot.x, spot.y + 1.0, spot.z, 10, 0.3, 0.6, 0.3, 0.05);
			land(owner);
			return;
		}
		if (hd > 0.5) {
			double over = Math.min(3.0, 0.4 + hd * 0.15);
			flyTowards(spot.add(0, over, 0), Math.min(1.3, 0.3 + hd * 0.1));
			return;
		}
		// v0.18.11 Era III: a called suit faces their way, its front already opening
		if (calledIn) {
			setOpen(true);
		}
		if (settle(spot, calledIn ? spot.add(Vec3.directionFromRotation(0f, owner.getYRot()).scale(4.0)) : owner.position())) {
			land(owner);
		}
	}

	/** v0.18.11: one tick of the real flight: round, over and through whatever is in the way, never through a block. */
	private void flyHere(ServerLevel level, ServerPlayer owner) {
		double dist = distanceTo(owner);
		if (emergency && calledIn && shield(level, owner)) {
			return;
		}
		if (calledIn && beginFlyOn(owner)) {
			return;
		}
		if (swap && calledIn && keepUp(level, owner, dist)) {
			return;
		}
		Vec3 spot = dist >= 24 ? null : calledIn ? beside(owner) : landingSpot(level, owner);
		flight.pace = pace();
		boolean there = flight.tickWhole(owner, spot);
		Vec3 to = flight.feet(), v = to.subtract(position());
		flying = true;
		setNoGravity(true);
		setDeltaMovement(v);
		setPos(to.x, to.y, to.z);
		outOfTheFloor();
		float yaw = getYRot();
		if (dist < 5) {
			yaw = (float) (Mth.atan2(owner.getZ() - getZ(), owner.getX() - getX()) * (180.0 / Math.PI)) - 90f;
		} else if (v.horizontalDistanceSqr() > 0.0025) {
			yaw = (float) (Mth.atan2(v.z, v.x) * (180.0 / Math.PI)) - 90f;
		}
		setYRot(Mth.approachDegrees(getYRot(), yaw, 25f));
		setYHeadRot(getYRot());
		if (tickCount % 20 == 0) {
			IronManSounds.play(this, IronManSounds.THRUSTER, 0.35f, 1.0f);
		}
		if (flight.knocks() != flightKnocks) {
			flightKnocks = flight.knocks();
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 1.0, getZ(), 12, 0.3, 0.6, 0.3, 0.15);
			IronManSounds.play(this, IronManSounds.CLAMP, 0.8f, 1.1f);
		}
		flight.send(owner, suitId());
		com.projecthero.mod.ironman.suit.EraThreeCall.escort(this);
		waitedOut = flight.waiting() ? waitedOut + 1 : 0;
		if (calledIn && there) { // beside them, but no room to be round them (they are in a hole): it waits, and says so in the end
			if (++flightShut > 300) {
				cantCome(owner);
			}
			return;
		}
		if (there) {
			if (spot != null && position().distanceTo(spot) < 0.6) {
				setPos(spot.x, spot.y, spot.z);
			}
			flight = null;
			land(owner);
		} else if (flight.shutIn() && ++flightShut > 100 || waitedOut > HOME_WAIT) {
			noWayHere(level, owner);
		}
	}

	/** v0.18.11 (user: "should never get stuck or shut in"): it has really looked and there is no way to its owner: it hops over what is in between, once. */
	private void noWayHere(ServerLevel level, ServerPlayer owner) {
		waitedOut = 0;
		flightShut = 0;
		Vec3 at = hopped || fromAfar ? null : openNear(level, owner);
		if (at == null || !hop(at, owner)) {
			cantCome(owner);
			return;
		}
		hopped = true;
		flight = null;
		flying = true;
		setNoGravity(true);
	}

	/** A place in the open that sees {@code owner} and has room for the suit: behind them and a little up if there is one. */
	private Vec3 openNear(ServerLevel level, ServerPlayer owner) {
		var dims = getDimensions(net.minecraft.world.entity.Pose.STANDING);
		for (double far : new double[] { 7, 5, 3.5, 2.4, 1.6 }) {
			for (double up : new double[] { 2.5, 1.2, 0.1 }) {
				for (int turn : new int[] { 180, 140, 220, 100, 260, 60, 300, 0 }) {
					Vec3 at = owner.position().add(Vec3.directionFromRotation(0f, owner.getYRot() + turn).scale(far)).add(0, up, 0);
					if (level.isLoaded(BlockPos.containing(at)) && level.noCollision(this, dims.makeBoundingBox(at).inflate(0.05))
							&& level.clip(new ClipContext(at.add(0, 1, 0), owner.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS) {
						return at;
					}
				}
			}
		}
		return null;
	}

	/** The last resort where there is no way at all: up and away in a burst of its thrusters, and down at {@code at}. False when it has no room there. */
	boolean hop(Vec3 at, ServerPlayer owner) {
		if (!(level() instanceof ServerLevel level) || !level.isLoaded(BlockPos.containing(at))
				|| !level.noCollision(this, getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(at).deflate(0.02))) {
			return false;
		}
		thrusterBurst(level);
		clearLight();
		trip = null;
		flight = null;
		moveTo(at.x, at.y, at.z, getYRot(), 0f);
		setDeltaMovement(Vec3.ZERO);
		if (owner != null) {
			faceTowards(owner.position());
		}
		flying = false;
		setNoGravity(false);
		thrusterBurst(level);
		recordPosition(level);
		return true;
	}

	private void thrusterBurst(ServerLevel level) {
		level.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.1, getZ(), 24, 0.3, 0.05, 0.3, 0.08);
		level.sendParticles(ParticleTypes.POOF, getX(), getY() + 0.9, getZ(), 16, 0.3, 0.6, 0.3, 0.02);
		IronManSounds.play(this, IronManSounds.THRUSTER, 1.0f, 0.9f);
	}

	/** Its owner flies faster than a called suit does: near them, with the way free, it goes as fast as they do and a bit more. */
	private boolean keepUp(ServerLevel level, ServerPlayer owner, double dist) {
		Vec3 theirs = owner.getKnownMovement();
		if (dist > 48 || theirs.lengthSqr() < 0.36 || !clearTo(owner.position())) {
			return false;
		}
		Vec3 to = owner.position().subtract(position());
		carry(position().add(theirs).add(to.normalize().scale(Math.min(to.length(), 0.8 + dist * 0.08))));
		faceTowards(owner.position());
		flight = null;
		if (tickCount % 20 == 0) {
			IronManSounds.play(this, IronManSounds.THRUSTER, 0.5f, 1.2f);
		}
		com.projecthero.mod.ironman.suit.EraThreeCall.escort(this);
		return true;
	}

	/** Shut in where it stands: it says so and stays there. */
	private void cantCome(ServerPlayer owner) {
		swap = false;
		STEPPING.remove(ownerId);
		com.projecthero.mod.ironman.suit.EraThreeCall.shutIn(owner, suitId());
		if (fromAfar) {
			breakOff(null); // (it may hang over the void)
			return;
		}
		flight = null;
		flying = false;
		setNoGravity(false);
		setDeltaMovement(Vec3.ZERO);
		if (calledIn) {
			calledIn = false;
			setMode(calledMode);
		}
		setOpen(false);
		setPhase(PHASE_IDLE);
	}

	/** Down and standing, closed, in Regular mode, facing its owner. */
	private void land(ServerPlayer owner) {
		swap = false;
		if (shieldTicks > 0) {
			STEPPING.remove(ownerId);
		}
		flight = null;
		flying = false;
		setNoGravity(false);
		setDeltaMovement(Vec3.ZERO);
		if (calledIn) { // v0.18.11: they are gone: it stands where it came down
			calledIn = false;
			setMode(calledMode);
			arriveBest = null;
			arriveStuck = 0;
			setPhase(PHASE_IDLE);
			IronManSounds.play(this, IronManSounds.POD_LAND, 0.5f, 1.3f);
			setOpen(false);
			return;
		}
		if (owner != null) {
			double dx = owner.getX() - getX();
			double dz = owner.getZ() - getZ();
			if (dx * dx + dz * dz > 1.0e-4) {
				float yaw = (float) (Mth.atan2(dz, dx) * (180.0 / Math.PI)) - 90f;
				setYRot(yaw);
				setYHeadRot(yaw);
			}
		}
		setMode(REGULAR);
		setOpen(false);
		arriveBest = null;
		arriveStuck = 0;
		setPhase(PHASE_IDLE);
		IronManSounds.play(this, IronManSounds.POD_LAND, 0.5f, 1.3f);
	}

	// ------------------------------------------------------------------ v0.15.15: send-home

	/**
	 * Fly home to {@link #homeDock}, the part couriers' rules: lift off, streak to the platform and rack the four
	 * pieces. A dock that isn't somewhere entities tick (unloaded, or gone) -- or a flight path into such terrain --
	 * and it climbs out of sight and hands the stacks to the platform at once ({@link
	 * com.projecthero.mod.ironman.suit.IronManPlatformReturn#depositNow}) or the return queue. Never lost.
	 */
	private void tickHome(ServerLevel level, ServerPlayer owner) {
		if (homeDock == null) {
			setPhase(PHASE_IDLE);
			return;
		}
		tickSealing();
		if (phaseTicks < HOME_HOLD_TICKS) {
			walk(Vec3.ZERO);
			return;
		}
		int flight = phaseTicks - HOME_HOLD_TICKS;
		if (flight == 0) {
			IronManSounds.play(this, IronManSounds.THRUSTER, 0.9f, 1.15f);
		}
		if (homeWhole) {
			homewardWhole(level, owner);
			return;
		}
		if (!hulkbuster()) {
			homeward(level, owner, flight);
			return;
		}
		flying = true;
		setNoGravity(true);
		noPhysics = true;
		if (flight > HOME_MAX_FLIGHT) {
			queueHome(level);
			return;
		}
		boolean reachable = !homeSkyward && level.isLoaded(homeDock)
				&& com.projecthero.mod.ironman.suit.IronManChunkTickets.entityTicking(level, homeDock)
				&& level.getBlockEntity(homeDock) instanceof com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity;
		if (!reachable) {
			homeSkyward = true;
		}
		homeSpeed = Math.min(1.6, homeSpeed + 0.06);
		Vec3 dir;
		if (homeSkyward) {
			dir = new Vec3(0, 1, 0);
			if (flight * 1.2 > HOME_SKY_CLIMB) {
				queueHome(level);
				return;
			}
		} else {
			Vec3 to = Vec3.atBottomCenterOf(homeDock.above());
			Vec3 d = to.subtract(position());
			double dist = d.length();
			if (dist <= Math.max(0.35, homeSpeed)) {
				setPos(to.x, to.y, to.z);
				arriveHome(level);
				return;
			}
			dir = d.normalize();
			if (flight < 14 && dist > 4.0) {
				dir = dir.add(0, 1.2 - flight / 12.0, 0).normalize(); // lift off first, then streak home
			}
			homeSpeed = Math.min(homeSpeed, Math.max(0.25, dist * 0.3)); // ease into the dock
		}
		Vec3 next = position().add(dir.scale(homeSpeed));
		if (!com.projecthero.mod.ironman.suit.IronManChunkTickets.entityTicking(level, next)) {
			queueHome(level); // flying into unloaded terrain: hand over instead of freezing there
			return;
		}
		if (dir.horizontalDistanceSqr() > 1.0e-4) {
			float yaw = (float) (Mth.atan2(dir.z, dir.x) * (180.0 / Math.PI)) - 90f;
			setYRot(Mth.approachDegrees(getYRot(), yaw, 30f));
			setYHeadRot(getYRot());
		}
		setDeltaMovement(next.subtract(position()));
		setPos(next.x, next.y, next.z);
	}

	/** v0.18.11: farther than this it isn't followed all the way: once under the open sky and away, it is handed over. */
	private static final double HOME_FAR = 192.0;

	/** The way home to its platform, through open air only. No way there: it stays a sentry where it is. */
	private void homeward(ServerLevel level, ServerPlayer owner, int flight) {
		Vec3 dock = Vec3.atBottomCenterOf(homeDock.above());
		if (!homeSkyward) {
			boolean ready = dock.distanceTo(position()) < HOME_FAR && SentryLend.ready(level, dock);
			if (ready ? !(level.getBlockEntity(homeDock) instanceof com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity)
					: dock.distanceTo(position()) >= HOME_FAR || flight > 100) {
				homeSkyward = true;
			} else if (!ready) {
				walk(Vec3.ZERO);
				return;
			}
		}
		boolean roofed = level.dimensionType().hasCeiling();
		Vec3 to = !homeSkyward ? dock : roofed ? position().add(dock.subtract(position()).multiply(1, 0, 1).normalize().scale(20))
				: new Vec3(getX(), Math.max(getY(), level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, getBlockX(), getBlockZ())) + 30, getZ());
		if (travel(null, to)) {
			if (homeSkyward) {
				queueHome(level);
			} else {
				arriveHome(level);
			}
			return;
		}
		if (homeSkyward && flight > HOME_HOLD_TICKS + (roofed ? 60 : HOME_MAX_FLIGHT)
				|| homeSkyward && !roofed && trip.waited() == 0 && level.canSeeSky(blockPosition()) && owner != null && distanceTo(owner) > 40) {
			queueHome(level);
			return;
		}
		if (trip.shutIn() || trip.waited() > HOME_WAIT) {
			if (hop(Vec3.atBottomCenterOf(homeDock.above()), null)) {
				arriveHome(level);
				return;
			}
			homeDock = null;
			flying = false;
			setNoGravity(false);
			setDeltaMovement(Vec3.ZERO);
			setPhase(PHASE_IDLE);
			if (owner != null) {
				SentryLend.say(owner, ChatFormatting.RED, "no_way_home", com.projecthero.mod.ironman.suit.EraThreeCall.name(suitId()));
			}
		}
	}

	/** v0.18.11 (user): on its way home on its own account? A call turns it round. */
	public boolean homebound() {
		return phase == PHASE_HOME && homeWhole;
	}

	/** v0.18.11 (user): off to the platform at {@code dock}. False when it can't leave: the Hulkbuster V2 goes straight up, so under open sky only. */
	public boolean flyHome(BlockPos dock) {
		if (heavy() && !level().canSeeSky(BlockPos.containing(getX(), getBoundingBox().maxY, getZ()))) {
			return false;
		}
		command = null;
		fromDock = null;
		joining = false;
		returning = false;
		post = null;
		target = null;
		if (autoDefending()) {
			setMode(prevMode >= 0 ? prevMode : REGULAR);
		}
		endAuto();
		clearLight();
		setOpen(false);
		crated = false;
		trip = null;
		homeDock = dock.immutable();
		homeWhole = true;
		homeStand = null;
		homeSkyward = false;
		homeSpeed = 0.0;
		setPhase(PHASE_HOME);
		phaseTicks = HOME_HOLD_TICKS - 1; // (nobody to close behind)
		if (level() instanceof ServerLevel sl) {
			recordPosition(sl);
			SentryLend.ticket(sl, homeDock);
		}
		return true;
	}

	/** Not going home after all (called, or no platform left). */
	private void forgetHome() {
		homeDock = null;
		homeWhole = false;
		homeStand = null;
		homeSkyward = false;
	}

	private boolean heavy() {
		return com.projecthero.mod.ironman.hulkbuster2.HulkbusterWall.is(this);
	}

	/** Every block of the way, however far: the land under it and at the platform is held by short tickets. */
	private void homewardWhole(ServerLevel level, ServerPlayer owner) {
		if (phaseTicks % 40 == 0) {
			SentryLend.ticket(level, homeDock);
		}
		Vec3 dock = Vec3.atBottomCenterOf(homeDock.above());
		double dist = dock.distanceTo(position());
		boolean there = level.isPositionEntityTicking(homeDock);
		if (homeStand == null && there && (dist < 4 || tickCount % 20 == 0) && !SentrySendHome.takes(level, homeDock, ownerId, suitId())) {
			BlockPos other = SentrySendHome.dock(level, ownerId, suitId(), this, blockPosition(), getUUID());
			if (other != null) {
				homeDock = other.immutable();
				recordPosition(level);
				return;
			}
			homeStand = SentrySendHome.beside(level, this, homeDock);
			if (owner != null) {
				SentrySendHome.say(owner, ChatFormatting.RED, "taken", suitId());
			}
			if (homeStand == null) {
				stayHere(level);
				return;
			}
		}
		if (heavy()) {
			climbHome(level);
			return;
		}
		if (!there && dist < HOME_FAR && phaseTicks < HOME_HOLD_TICKS + 100) {
			walk(Vec3.ZERO); // (the land it is going to is still coming)
			return;
		}
		if (travel(null, homeStand != null ? homeStand : dock)) {
			if (homeStand != null) {
				stayHere(level);
			} else if (there) {
				arriveHome(level);
			}
			return;
		}
		if (trip != null && (trip.shutIn() || trip.waited() > HOME_WAIT)) {
			if (hop(homeStand != null ? homeStand : dock, null)) {
				if (homeStand != null) {
					stayHere(level);
				} else {
					arriveHome(level);
				}
				return;
			}
			stayHere(level);
			if (owner != null) {
				SentryLend.say(owner, ChatFormatting.RED, "no_way_home", com.projecthero.mod.ironman.suit.EraThreeCall.name(suitId()));
			}
		}
	}

	/** The Hulkbuster V2 fits down no path: up out of sight, and Veronica sets it on its platform. */
	private void climbHome(ServerLevel level) {
		flying = true;
		setNoGravity(true);
		homeSpeed = Math.min(1.4, homeSpeed + 0.05);
		Vec3 up = new Vec3(0, homeSpeed, 0);
		if (!level.noCollision(this, getBoundingBox().expandTowards(up))) {
			stayHere(level);
			return;
		}
		setDeltaMovement(up);
		setPos(getX(), getY() + homeSpeed, getZ());
		if (phaseTicks - HOME_HOLD_TICKS > 60 && homeStand == null) {
			queueHome(level);
		}
	}

	/** It stands guard where it is. */
	private void stayHere(ServerLevel level) {
		forgetHome();
		trip = null;
		flying = false;
		setNoGravity(false);
		setDeltaMovement(Vec3.ZERO);
		setPhase(PHASE_IDLE);
		recordPosition(level);
	}

	/** The four stacks for the platform (stamped with the charge, their home stamp dropped). */
	private List<ItemStack> homeStacks() {
		List<ItemStack> out = new java.util.ArrayList<>();
		for (ItemStack s : takeAll()) {
			if (!s.isEmpty()) {
				com.projecthero.mod.ironman.suit.IronManPlatformReturn.clearHome(s);
				out.add(s);
			}
		}
		return out;
	}

	private void arriveHome(ServerLevel level) {
		List<ItemStack> stacks = homeStacks();
		if (level.getBlockEntity(homeDock) instanceof com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity be
				&& (be.owner().isEmpty() || ownerId == null || be.owner().get().equals(ownerId))) {
			if (be.owner().isEmpty() && ownerId != null) {
				be.bindTo(ownerId);
			}
			List<ItemStack> left = new java.util.ArrayList<>();
			for (ItemStack s : stacks) {
				if (!be.store(s) && !s.isEmpty()) {
					left.add(s);
				}
			}
			IronManSounds.play(this, IronManSounds.CLAMP, 0.9f, 0.8f); // (v0.18.11, user: no sparkle)
			homeFallback(level, left);
			return;
		}
		homeFallback(level, stacks);
	}

	private void queueHome(ServerLevel level) {
		List<ItemStack> stacks = homeStacks();
		if (ownerId != null && !stacks.isEmpty()) {
			net.minecraft.core.GlobalPos gp = net.minecraft.core.GlobalPos.of(level.dimension(), homeDock);
			if (com.projecthero.mod.ironman.suit.IronManPlatformReturn.depositNow(level.getServer(), ownerId, gp, stacks)) {
				finish();
				return;
			}
			int mask = 0;
			for (ItemStack s : stacks) {
				if (s.getItem() instanceof ArmorItem a) {
					mask |= switch (a.getType()) {
						case HELMET -> 1;
						case CHESTPLATE -> 2;
						case LEGGINGS -> 4;
						default -> 8;
					};
				}
			}
			com.projecthero.mod.ironman.data.StarkSuitReturnQueue.get(level).enqueue(ownerId, gp, suitId(), mask,
					energy, integrity, stacks);
			finish();
			return;
		}
		homeFallback(level, stacks);
	}

	/** Last resort: back to the owner, or dropped where it is -- never destroyed. */
	private void homeFallback(ServerLevel level, List<ItemStack> stacks) {
		ServerPlayer owner = owner(level);
		for (ItemStack s : stacks) {
			if (s.isEmpty()) {
				continue;
			}
			if (owner != null) {
				IronManSuitUpManager.giveBack(owner, s);
			} else {
				spawnAtLocation(s, 0.5f);
			}
		}
		finish();
	}

	private void faceTowards(Vec3 p) {
		double dx = p.x - getX();
		double dz = p.z - getZ();
		if (dx * dx + dz * dz < 1.0e-4) {
			return;
		}
		float want = (float) (Mth.atan2(dz, dx) * (180.0 / Math.PI)) - 90f;
		setYRot(Mth.approachDegrees(getYRot(), want, 20f));
		setYHeadRot(getYRot());
	}

	@Override
	public float maxUpStep() {
		return fallen() ? 0f : 1.0f;
	}

	// ------------------------------------------------------------------ defending

	// ------------------------------------------------------------------ v0.17.7 (user) the Silver Centurion's modes

	private int boltCooldown;

	/**
	 * One idle tick of a powered Silver Centurion sentry (lit: eyes, reactor and the light block). Stay holds its spot and shoots
	 * hostiles within {@code SENTRY_STAY_RANGE} of itself, and whatever hits it; Defense goes with its owner, shoots whatever hurts them, then
	 * whatever they attack, then what threatens them, plants itself in front of them ({@link #guard}) and draws it off them ({@link SentryGuard}). Guns: a Repulsor Blast every
	 * 1.5 s, a Pulse Bolt every 4 s at a target past 8 blocks, a punch up close (EraOneMk7Moves). Never the owner / squad / pets.
	 */
	private void tickCenturion(ServerLevel level, ServerPlayer owner, int mode) {
		if (mode != REGULAR) {
			post = null;
			returning = false;
		} else if (post == null || command == null && !returning && post.distanceToSqr(position()) > 64 * 64) {
			post = position();
		}
		boolean wraith = com.projecthero.mod.ironman.ability.era1.EraThreeWraith.SUIT.equals(suitId());
		if (!wraith) {
			updateLight(level);
		}
		if (boltCooldown > 0) {
			boltCooldown--;
		}
		if (isOpen()) {
			walk(Vec3.ZERO); // waiting for its owner to step in
			faceTowards(owner.position());
			return;
		}
		boolean retarget = target == null || !target.isAlive() || tickCount % RETARGET_TICKS == 0;
		if (command != null) {
			runCommand(level, owner, retarget); // v0.18.11: the Legion Command's order comes before its own mode
			return;
		}
		if (returning) {
			target = null;
			if (goTo(post, null)) {
				returning = false;
			} else if (travelling() && (trip.shutIn() || trip.waited() > HOME_WAIT)) { // walled off since: it hops back, or here is its place now
				post = hop(post, null) ? post : null;
				returning = false;
				flying = false;
				setNoGravity(false);
			}
			return;
		}
		if (wraith && tickCount % com.projecthero.mod.ironman.ability.era1.EraThreeWraith.SCOUT_EVERY == 0) {
			com.projecthero.mod.ironman.ability.era1.EraThreeWraith.sentryScout(this, owner);
		}
		boolean holdFire = wraith && mode != DEFENSIVE; // the scout stays hidden until something hits its owner
		boolean star = com.projecthero.mod.ironman.ability.era1.EraThreeStarbound.SUIT.equals(suitId());
		if (mode == REGULAR) {
			if (star) {
				if (retarget || distanceTo(target) > stayRange() || tickCount % 5 == 0) {
					target = watchTarget(level, owner);
				}
			} else if (holdFire) {
				target = hurtOwner(owner);
			} else if (retarget || distanceTo(target) > stayRange()) {
				target = pickStayTarget(level, owner);
			}
			if (star && target != null) {
				lookoutUntil = tickCount + com.projecthero.mod.ironman.suit.EraThree.QUIET_TICKS;
			}
			if (star && tickCount < lookoutUntil) {
				highWatch(level, owner); // (up only while there is something to shoot at)
			} else if (star && (flying || post.distanceTo(position()) > 0.6 && !onGround())) {
				settle(post, null);
			} else {
				walk(Vec3.ZERO); // Stay: it holds its spot
			}
			if (target == null) {
				target = hitMe(level, owner);
			}
		} else {
			if (holdFire) {
				target = hurtOwner(owner);
			} else if (retarget) {
				LivingEntity marked = star ? com.projecthero.mod.ironman.ability.era1.EraThreeStarbound.sentryMark(this, owner, e -> canSee(level, e)) : null;
				target = marked != null ? marked : pickGuardTarget(level, owner);
			}
			if (target == null || distanceTo(owner) >= SentryGuard.RANGE || travelling() || !guard(level, owner, target)) {
				follow(level, owner);
			}
			draws.tick(level, owner);
		}
		if (com.projecthero.mod.ironman.ability.era1.EraThreeSentinel.SUIT.equals(suitId()) && jobCooldown <= 0 && tickCount % 10 == 0
				&& com.projecthero.mod.ironman.ability.era1.EraThreeSentinel.sentryDome(this, owner)) { // v0.18.11: the Sentinel's job
			jobCooldown = com.projecthero.mod.ironman.ability.era1.EraThreeSentinel.SENTRY_DOME_COOLDOWN_TICKS;
			spend(owner, com.projecthero.mod.ironman.ability.era1.EraThreeSentinel.SENTRY_DOME_COST);
		}
		if (com.projecthero.mod.ironman.hulkbuster2.HulkbusterWall.is(this) && com.projecthero.mod.ironman.hulkbuster2.HulkbusterWall.tick(this, owner, jobCooldown <= 0)) { // v0.18.11: the Hulkbuster V2's job
			jobCooldown = com.projecthero.mod.ironman.hulkbuster2.HulkbusterWall.STAMP_EVERY_TICKS;
			spend(owner, com.projecthero.mod.ironman.suit.EraThree.SHOT_COST);
		}
		if (com.projecthero.mod.ironman.ability.era1.EraThreeLegion.SUIT.equals(suitId())) { // v0.18.11: the field commander sends the parked suits near it at the same target
			float cost = com.projecthero.mod.ironman.ability.era1.EraThreeLegion.sentryCommand(this, owner, target);
			if (cost > 0f) {
				setEnergy(reactorCharge() - cost);
				if (asleep) {
					ranDry(owner);
					return;
				}
			}
		}
		if (target != null) {
			fireAt(level, owner, 1f);
		}
	}

	private void fireAt(ServerLevel level, ServerPlayer owner, float link) {
		tight = false;
		if (command != null || duty != null) { // v0.18.11 (user): never into a friend, a pet or a villager
			if (SentryFight.friendInLine(this, level, owner, getEyePosition(), target, com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.SUIT.equals(suitId()))) {
				faceTowards(target.position());
				return;
			}
			tight = SentryFight.friendNear(this, level, owner, target);
			if (tight && "mark_9".equals(suitId()) && distanceTo(target) > MELEE_RANGE) {
				faceTowards(target.position());
				return; // its fire spreads
			}
		}
		com.projecthero.mod.ironman.ability.era1.EraThreeCommon.sentryActing = true;
		com.projecthero.mod.ironman.ability.era1.EraThreeCommon.linkFactor = link;
		try {
			int before = shotsFired + punches;
			LivingEntity at = target;
			engageCenturion(level, owner, target);
			if (shotsFired + punches != before) {
				SentryGuard.answer(this, owner, at);
			}
		} finally {
			com.projecthero.mod.ironman.ability.era1.EraThreeCommon.sentryActing = false;
			com.projecthero.mod.ironman.ability.era1.EraThreeCommon.linkFactor = 1f;
		}
	}

	// ------------------------------------------------------------------ v0.18.11: led by the Mk XIV Legion Command (EraThreeLegion)

	public com.projecthero.mod.ironman.ability.era1.EraThreeLegion.Command command() {
		return command;
	}

	/** A new order, or null: back to its own mode, in Stay on guard right there (user); only a place or a round it was sent to is gone back to. */
	public void setCommand(com.projecthero.mod.ironman.ability.era1.EraThreeLegion.Command c) {
		boolean rest = false;
		if (c == null && command != null && mode() == REGULAR && post != null) {
			returning = sentSomewhere();
			returnTicks = 0;
			rest = !returning && fromDock == null;
		} else if (c != null) {
			returning = false;
		}
		command = c;
		linked = false;
		if (c != null || returning) {
			wake(); // told to hold and left behind, then told to regroup
		}
		target = null;
		stuckTicks = 0;
		if (rest) {
			restHere();
		}
	}

	/** Its owner sent it to a place or on a round, and it is still on that. */
	private boolean sentSomewhere() {
		return duty != null && (duty.job() == SentryDuty.Job.PLACE || duty.job() == SentryDuty.Job.PATROL);
	}

	/** v0.18.11 (user): what it did is over: on guard near where it is now. */
	private void restHere() {
		if (off() || !powered()) {
			post = null; // here
			comeToRest();
		} else {
			giveDuty(SentryDuty.here(REGULAR), 0f);
		}
	}

	/** On its way back to its post after an order. */
	public boolean returning() {
		return returning;
	}

	/** Focus Fire: turn to the spot. */
	public void aimAt(Vec3 at) {
		faceTowards(at);
	}

	/** Focus Fire: this suit's part of it (the commander's fire does the damage). */
	public void partyShot(ServerPlayer owner, Vec3 at) {
		faceTowards(at);
		shotsFired++;
		getEntityData().set(SHOTS, getEntityData().get(SHOTS) + 1);
		firePose = FIRE_POSE_TICKS;
		getEntityData().set(FIRING, true);
		IronManSounds.play(this, IronManSounds.REPULSOR_BLAST, 1.0f, 0.8f);
		if (eraThree()) {
			spend(owner, com.projecthero.mod.ironman.suit.EraThree.SHOT_COST);
		}
	}

	/** Trade Places: it stands here now. */
	public void tradeTo(Vec3 at) {
		moveTo(at.x, at.y, at.z, getYRot(), 0f);
		setDeltaMovement(Vec3.ZERO);
		returning = false;
		if (mode() == REGULAR) {
			post = at;
		}
		if (command != null && command.kind() == com.projecthero.mod.ironman.ability.era1.EraThreeLegion.Kind.HOLD) {
			command = new com.projecthero.mod.ironman.ability.era1.EraThreeLegion.Command(command.kind(), command.by(), null, at, command.slot(), 0L, null);
		}
	}

	private void runCommand(ServerLevel level, ServerPlayer owner, boolean retarget) {
		Entity chief = com.projecthero.mod.ironman.ability.era1.EraThreeLegion.commander(this, owner);
		boolean regroup = command.kind() == com.projecthero.mod.ironman.ability.era1.EraThreeLegion.Kind.REGROUP;
		if (chief != null && entrance(level, owner, owner.position())) {
			joining = false;
			return;
		}
		if (chief != null && joining) {
			double d = distanceTo(owner);
			if (d > JOINED && !(travelling() && (trip.shutIn() || trip.waited() > HOME_WAIT))) {
				target = null;
				linked = false;
				travel(owner, landingSpot(level, owner));
				return;
			}
			joining = false;
			trip = null;
			if (d > JOINED) { // no way to them
				com.projecthero.mod.ironman.suit.EraThreeCall.shutIn(owner, suitId());
				setCommand(null);
				return;
			}
		}
		if (chief == null || !regroup && distanceTo(chief) > com.projecthero.mod.ironman.ability.era1.EraThreeLegion.LOST_RANGE) {
			setCommand(null);
			return;
		}
		linked = distanceTo(chief) <= com.projecthero.mod.ironman.ability.era1.EraThreeLegion.LINK_RANGE;
		switch (command.kind()) {
			case ATTACK -> {
				LivingEntity t = level.getEntity(command.target()) instanceof LivingEntity e && e.isAlive() && HeroTargets.canHarm(owner, e) ? e : null;
				if (t == null || command.until() > 0L && level.getGameTime() > command.until()) {
					// a brief attack hands back what it was doing; an ordered one regroups
					setCommand(command.until() > 0L ? command.before()
							: new com.projecthero.mod.ironman.ability.era1.EraThreeLegion.Command(com.projecthero.mod.ironman.ability.era1.EraThreeLegion.Kind.REGROUP, command.by(), null, null, command.slot(), 0L, null));
					return;
				}
				target = t;
				fightRound(level, owner, chief, t);
			}
			case HOLD -> {
				if (retarget || distanceTo(target) > stayRange()) {
					target = pickStayTarget(level, owner);
				}
				goTo(command.at(), null);
			}
			case REGROUP -> {
				if (retarget) {
					target = SentryFight.pick(this, level, owner, hitMe != null && tickCount - hitMeAt < HeroTargets.RECENT_ATTACK_TICKS
							&& level.getEntity(hitMe) instanceof LivingEntity e ? e : null);
				}
				if (distanceTo(owner) > TELEPORT_RANGE || travelling() && trip.fits(owner)) {
					travel(owner, landingSpot(level, owner));
					return;
				}
				if (target != null) {
					fightRound(level, owner, chief, target);
					break;
				}
				firePlace = null;
				Vec3 spot = com.projecthero.mod.ironman.ability.era1.EraThreeLegion.formation(owner, command.slot());
				if (!owner.onGround() && !owner.isInWater()) {
					flyTowards(spot, Math.min(2.4, 0.35 + spot.distanceTo(position()) * 0.12));
				} else {
					goTo(com.projecthero.mod.ironman.ability.EraOneMk34Access.groundAt(owner, spot.add(0, 0.8, 0)), target == null ? owner.getEyePosition().add(owner.getLookAngle().scale(20)) : null);
				}
			}
		}
		if (target != null) {
			fireAt(level, owner, linked ? com.projecthero.mod.ironman.ability.era1.EraThreeLegion.LINK_DAMAGE : 1f);
		}
	}

	/** v0.18.11 (user: "fight with ai"): from firing place to firing place round {@code t}; with none in reach it finds its way to it. */
	private void fightRound(ServerLevel level, ServerPlayer owner, Entity chief, LivingEntity t) {
		if (SentryFight.moveOn(this, level, owner, t, firePlace, tickCount - firePlaceAt) && (firePlace == null || tickCount - firePlaceAt >= 6)) {
			firePlace = SentryFight.place(this, level, owner, chief, t, command == null ? 0 : command.slot());
			firePlaceAt = tickCount;
		}
		if (firePlace != null) {
			trip = null;
			double d = firePlace.distanceTo(position());
			flyTowards(firePlace, Math.min(1.1, 0.12 + d * 0.16));
		} else if (canSee(level, t) && distanceTo(t) < ENGAGE_RANGE - 6) {
			if (flying) {
				flyTowards(position().add(0, 0.01, 0), 0.05); // nowhere better: it hangs there and fires
			} else {
				walk(Vec3.ZERO);
			}
		} else {
			travel(t, null);
		}
	}

	/** The squad has called: over to its commander first, then the order. */
	public void joinSquad() {
		joining = true;
		entranceDue = true;
		IronManSounds.play(this, IronManSounds.THRUSTER, 1.0f, 0.9f);
	}

	public boolean joiningSquad() {
		return joining;
	}

	/** Has it somebody to fight right now? */
	public boolean fighting() {
		return target != null && target.isAlive();
	}

	/** Called off a platform by the Mk XIV: where it goes when it is done; null for a parked suit. */
	public BlockPos fromDock() {
		return fromDock;
	}

	/** Its orders are over, or it is nearly empty or broken: home onto its rack (on whatever it has left). True when it is off. */
	public boolean goBackToRack(ServerLevel level, ServerPlayer owner) {
		boolean low = reactorCharge() <= IronManEnergy.capacity(suitId()) * com.projecthero.mod.ironman.ability.era1.LegionCalls.LOW;
		boolean worn = integrity() <= IronManEnergy.maxIntegrity(suitId()) * com.projecthero.mod.ironman.ability.era1.LegionCalls.WORN;
		if (fromDock == null || phase != PHASE_IDLE || busy() || isOpen() || command != null && !low && !worn) {
			return false;
		}
		if (owner != null && (low || worn)) {
			owner.displayClientMessage(Component.translatable("message.projecthero.ironman.e3mk15." + (worn ? "home_worn" : "home_low"),
					com.projecthero.mod.ironman.suit.EraThreeCall.name(suitId())).withStyle(ChatFormatting.GOLD), true);
		}
		BlockPos dock = SentrySendHome.dock(level, ownerId, suitId(), this, fromDock, getUUID());
		fromDock = null;
		joining = false;
		command = null;
		returning = false;
		if (dock != null && flyHome(dock)) {
			return true;
		}
		post = null; // nowhere to go: it stands guard here, listed like any parked suit
		recordPosition(level);
		if (owner != null) {
			SentrySendHome.say(owner, ChatFormatting.RED, "no_platform", suitId());
		}
		return false;
	}

	/** Walk (a short way on the level) or fly to stand at {@code spot}; true once it is there. */
	private boolean goTo(Vec3 spot, Vec3 face) {
		Vec3 d = spot.subtract(position());
		double h = d.horizontalDistance();
		if (!flying) {
			if (h < 1.0 && Math.abs(d.y) < 1.6) {
				walk(Vec3.ZERO);
				stuckTicks = 0;
				if (target == null && face != null) {
					faceTowards(face);
				}
				return true;
			}
			if (h < 8.0 && Math.abs(d.y) < 1.6 && stuckTicks <= STUCK_TICKS) {
				Vec3 was = position();
				walk(d.multiply(1, 0, 1).normalize().scale(WALK_SPEED * 1.3));
				stuckTicks = position().distanceToSqr(was) < 0.0016 ? stuckTicks + 1 : 0;
				if (target == null) {
					faceTowards(spot);
				}
				return false;
			}
		}
		if (h < 1.0) {
			if (settle(spot, face)) {
				stuckTicks = 0;
				return true;
			}
			return false;
		}
		if (travelling() || (horizontalCollision || verticalCollision || h > 24) && !clearTo(spot.add(0, 0.1, 0))) {
			travel(null, spot); // v0.18.11: something is in the way: round it
			return false;
		}
		flyTowards(spot.add(0, Math.min(3.0, 0.6 + h * 0.12), 0), Math.min(1.3, 0.4 + d.length() * 0.07));
		return false;
	}

	/** v0.18.11 Mk XIII Starbound in Stay: its owner's Star Mark first, then whoever hit them, then the enemy nearest its post. */
	private LivingEntity watchTarget(ServerLevel level, ServerPlayer owner) {
		LivingEntity marked = com.projecthero.mod.ironman.ability.era1.EraThreeStarbound.sentryMark(this, owner, e -> canSee(level, e));
		if (marked != null) {
			return marked;
		}
		LivingEntity by = owner.getLastHurtByMob();
		if (by != null && owner.tickCount - owner.getLastHurtByMobTimestamp() < HeroTargets.RECENT_ATTACK_TICKS && by.isAlive() && by.level() == level
				&& HeroTargets.isHostile(owner, by) && distanceTo(by) <= stayRange() && canSee(level, by)) {
			return by;
		}
		LivingEntity best = null;
		for (LivingEntity e : HeroTargets.hostiles(level, owner, HeroTargets.around(post, com.projecthero.mod.ironman.ability.era1.EraThreeStarbound.POST_RANGE))) {
			if (e.position().distanceTo(post) <= com.projecthero.mod.ironman.ability.era1.EraThreeStarbound.POST_RANGE && canSee(level, e)
					&& (best == null || e.distanceToSqr(post) < best.distanceToSqr(post))) {
				best = e;
			}
		}
		return best;
	}

	/** v0.18.11 Mk XIII Starbound: hovers over its post (lower under a roof) and comes down while its owner stands by the post. */
	private void highWatch(ServerLevel level, ServerPlayer owner) {
		Vec3 to = owner.position().subtract(post);
		if (to.horizontalDistance() < com.projecthero.mod.ironman.ability.era1.EraThreeStarbound.COME_DOWN && Math.abs(to.y) < 6) {
			if (position().distanceTo(post) < 0.6 || onGround() && !flying) {
				walk(Vec3.ZERO);
				if (target == null) {
					faceTowards(owner.position());
				}
			} else {
				settle(post, target == null ? owner.position() : null);
			}
			return;
		}
		Vec3 top = post.add(0, com.projecthero.mod.ironman.ability.era1.EraThreeStarbound.WATCH_HEIGHT, 0);
		HitResult roof = level.clip(new ClipContext(post.add(0, 1.9, 0), top.add(0, 2.2, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		if (roof.getType() != HitResult.Type.MISS) {
			top = new Vec3(post.x, Math.max(post.y, roof.getLocation().y - 2.4), post.z);
		}
		swim(top.add(0, Math.sin(tickCount * 0.06) * 0.15, 0), null);
	}

	private void swim(Vec3 to, Vec3 face) {
		flying = true;
		setNoGravity(true);
		Vec3 d = to.subtract(position());
		Vec3 want = d.lengthSqr() < 0.04 ? Vec3.ZERO : d.normalize().scale(Math.min(0.45, d.length()));
		if (horizontalCollision) {
			want = new Vec3(want.x, Math.max(want.y, 0.3), want.z);
		}
		Vec3 vel = getDeltaMovement().lerp(want, 0.25);
		setDeltaMovement(vel);
		move(MoverType.SELF, vel);
		if (target == null) {
			if (face != null) {
				faceTowards(face);
			} else if (vel.horizontalDistanceSqr() > 0.0025) {
				faceTowards(position().add(vel.x, 0, vel.z));
			}
		}
		if (tickCount % 3 == 0 && isInWater()) {
			((ServerLevel) level()).sendParticles(net.minecraft.core.particles.ParticleTypes.BUBBLE, getX(), getY() + 0.6, getZ(), 3, 0.2, 0.3, 0.2, 0.02);
		}
	}

	/** v0.18.11 Mk XII Wraith: whoever hit the owner lately, near enough to shoot; null = nobody. */
	private LivingEntity hurtOwner(ServerPlayer owner) {
		LivingEntity e = owner.getLastHurtByMob();
		return e != null && owner.tickCount - owner.getLastHurtByMobTimestamp() < HeroTargets.RECENT_ATTACK_TICKS && validTarget(owner, e)
				&& distanceTo(e) <= com.projecthero.mod.ironman.ability.era1.EraThreeWraith.SCOUT_RANGE ? e : null;
	}

	/** v0.18.11: a parked, running Mk XII Wraith can't be seen; its owner and their squad see a ghost of it ({@code IronManSentryRenderer}). */
	private void hideWraith() {
		boolean hide = canCloak() && getEntityData().get(CLOAK) && phase == PHASE_IDLE && powered() && !isOpen() && !busy();
		if (isInvisible() != hide) {
			setInvisible(hide);
		}
	}

	/** Is this a Mk XII, the suit whose standing cloak X switches? */
	public boolean canCloak() {
		return com.projecthero.mod.ironman.ability.era1.EraThreeWraith.SUIT.equals(suitId());
	}

	/** Either side: is its cloak switched on (it still shows while it opens, travels or is out of charge)? */
	public boolean cloakOn() {
		return canCloak() && getEntityData().get(CLOAK);
	}

	/** v0.18.11 (user): X without a suit on -- the standing Mk XII cloaks or uncloaks. False when it is not standing there ready. */
	public boolean toggleCloak(ServerPlayer owner) {
		if (!canCloak() || phase != PHASE_IDLE || isOpen() || busy() || isRemoved()) {
			return false;
		}
		if (!powered()) {
			owner.displayClientMessage(Component.translatable("message.projecthero.ironman.e3mk12.sentry_no_power").withStyle(ChatFormatting.RED), true);
			return true;
		}
		boolean on = !cloakOn();
		getEntityData().set(CLOAK, on);
		hideWraith();
		ServerLevel level = (ServerLevel) level();
		level.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 1, getZ(), 14, 0.3, 0.7, 0.3, 0.01);
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 0.3f, on ? 1.6f : 0.9f);
		owner.displayClientMessage(Component.translatable("message.projecthero.ironman.e3mk12." + (on ? "sentry_cloaked" : "sentry_uncloaked"))
				.withStyle(ChatFormatting.LIGHT_PURPLE), true);
		return true;
	}

	/** v0.18.11 Era III: pay a share of the full charge; the last of it sends the suit dark. */
	private void spend(ServerPlayer owner, float share) {
		setEnergy(reactorCharge() - IronManEnergy.capacity(suitId()) * share * (command != null && linked ? com.projecthero.mod.ironman.ability.era1.EraThreeLegion.LINK_ENERGY : 1f));
		if (asleep) {
			ranDry(owner);
		}
	}

	/** Stay's reach from where the suit stands. */
	private double stayRange() {
		com.projecthero.mod.ironman.suit.EraThree.SentryDef d = com.projecthero.mod.ironman.suit.EraThree.sentry(suitId());
		return d == null ? com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.SENTRY_STAY_RANGE : d.stayRange();
	}

	/** v0.18.11 Era III: shoulder rockets at a target past the Mk VI's rocket range, else a Repulsor Blast (numbers: {@code EraThree}). */
	private void engageEraThree(ServerLevel level, ServerPlayer owner, LivingEntity t, Vec3 origin, Vec3 end, Vec3 shoulders, Vec3 right) {
		com.projecthero.mod.ironman.suit.EraThree.SentryDef d = com.projecthero.mod.ironman.suit.EraThree.sentry(suitId());
		if (d.rocketTicks() > 0 && boltCooldown <= 0 && !tight && distanceTo(t) > com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.SENTRY_ROCKET_MIN_RANGE) {
			com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.sentryRockets(owner, shoulders, right, t, d.rocket());
			boltCooldown = d.rocketTicks();
			fireCooldown = MIN_SHOT_COOLDOWN;
			IronManSounds.play(this, IronManSounds.MISSILE_LAUNCH, 0.9f, 1.3f);
		} else {
			IronManBeamPayload beam = new IronManBeamPayload(origin, end, com.projecthero.mod.ironman.ability.era1.EraThreeStarbound.SUIT.equals(suitId()) ? com.projecthero.mod.ironman.ability.era1.EraThreeStarbound.BEAM_STAR : 0);
			for (ServerPlayer viewer : level.players()) {
				if (viewer.distanceToSqr(this) < 128 * 128 && ServerPlayNetworking.canSend(viewer, IronManBeamPayload.TYPE)) {
					ServerPlayNetworking.send(viewer, beam);
				}
			}
			com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.sentryRepulsor(owner, origin, t, d.repulsor());
			fireCooldown = d.repulsorTicks();
			if (!com.projecthero.mod.ironman.ability.era1.EraThreeWraith.SUIT.equals(suitId())) { // the Wraith's shots are silent
				IronManSounds.play(this, IronManSounds.REPULSOR_BLAST, 0.9f, 0.9f);
			}
		}
		shotsFired++;
		getEntityData().set(SHOTS, getEntityData().get(SHOTS) + 1);
		firePose = FIRE_POSE_TICKS;
		getEntityData().set(FIRING, true);
		spend(owner, com.projecthero.mod.ironman.suit.EraThree.SHOT_COST);
	}

	/** Stay: the hostile nearest the suit within its range that it can see. */
	private LivingEntity pickStayTarget(ServerLevel level, ServerPlayer owner) {
		double r = stayRange();
		LivingEntity best = null;
		double bestSq = r * r;
		for (LivingEntity e : HeroTargets.hostiles(level, owner, HeroTargets.around(position(), r))) {
			double d = e.distanceToSqr(this);
			if (d < bestSq && validTarget(owner, e) && canSee(level, e)) {
				bestSq = d;
				best = e;
			}
		}
		return best;
	}

	/** Defense: whoever hurt the owner lately, else what the owner is attacking, else the hostile nearest the owner. */
	private LivingEntity pickGuardTarget(ServerLevel level, ServerPlayer owner) {
		LivingEntity hurtBy = owner.getLastHurtByMob();
		if (hurtBy != null && owner.tickCount - owner.getLastHurtByMobTimestamp() < HeroTargets.RECENT_ATTACK_TICKS
				&& validTarget(owner, hurtBy)) {
			return hurtBy;
		}
		LivingEntity attacking = owner.getLastHurtMob();
		if (attacking != null && owner.tickCount - owner.getLastHurtMobTimestamp() < HeroTargets.RECENT_ATTACK_TICKS
				&& validTarget(owner, attacking)) {
			return attacking;
		}
		double r = com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.SENTRY_GUARD_RANGE;
		LivingEntity best = null;
		double bestSq = r * r;
		for (LivingEntity e : HeroTargets.hostiles(level, owner, HeroTargets.around(owner.position(), r))) {
			double d = e.distanceToSqr(owner);
			if (d < bestSq && validTarget(owner, e)) {
				bestSq = d;
				best = e;
			}
		}
		return best;
	}

	/** Stay: whoever hit it last, from however far. */
	private LivingEntity hitMe(ServerLevel level, ServerPlayer owner) {
		return hitMe != null && tickCount - hitMeAt < HeroTargets.RECENT_ATTACK_TICKS && level.getEntity(hitMe) instanceof LivingEntity e
				&& e.isAlive() && e != owner && distanceTo(e) <= ENGAGE_RANGE * 1.5 && HeroTargets.canHarm(owner, e) && canSee(level, e) ? e : null;
	}

	/** How far in front of its owner it stands: about half way to the threat, never out of reach of them. */
	private static final double GUARD_NEAR = com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.SENTRY_BLOCK_GAP, GUARD_FAR = 6.0, GUARD_LEAD = 0.45;
	/** A guard this far from its place flies there. */
	private static final double GUARD_DASH = 5.0;

	/**
	 * Defense (user: "goes in front of the player and guards"): into its place between its owner and {@code threat}, facing it; on foot when it is
	 * near, else a short flight. False when it can't get there: then it stays with its owner instead.
	 */
	private boolean guard(ServerLevel level, ServerPlayer owner, LivingEntity threat) {
		Vec3 ahead = blockSpot(owner, threat).subtract(owner.position());
		Vec3 spot = groundNear(level, owner, new Vec3[] { ahead, ahead.scale(0.75), ahead.scale(0.5), ahead.scale(0.3) });
		if (spot == null || stuckTicks > STUCK_TICKS) {
			return false;
		}
		Vec3 go = spot.subtract(position());
		double flat = go.horizontalDistance();
		if (flying) {
			if (flat < 0.8 && Math.abs(go.y) < 3) {
				if (settle(spot, threat.position())) {
					walking = false;
				}
			} else {
				Vec3 was = position();
				flyTowards(spot.add(0, Math.min(1.2, flat * 0.2), 0), Math.min(1.1, 0.35 + flat * 0.1));
				stuckTicks = position().distanceToSqr(was) < 0.0016 ? stuckTicks + 1 : 0;
			}
			return true;
		}
		if ((flat > GUARD_DASH || Math.abs(go.y) > 1.6 || flat > 1.5 && gapAhead(level, go)) && !com.projecthero.mod.dampener.DampenerFields.covers(this)) {
			flying = true;
			IronManSounds.play(this, IronManSounds.THRUSTER, 0.8f, 1.2f);
			setDeltaMovement(getDeltaMovement().add(0, 0.25, 0));
			return true;
		}
		Vec3 was = position();
		boolean there = flat < 0.35;
		walk(there ? Vec3.ZERO : go.multiply(1, 0, 1).normalize().scale(Math.min(WALK_SPEED * 1.5, Math.max(0.12, flat * 0.5))));
		stuckTicks = !there && position().distanceToSqr(was) < 0.0016 ? stuckTicks + 1 : 0;
		faceTowards(threat.position());
		return true;
	}

	/** Public for the gametests: the Defense spot for {@code threat} (off the owner on its side). */
	public Vec3 blockSpot(ServerPlayer owner, LivingEntity threat) {
		Vec3 toward = threat.position().subtract(owner.position()).multiply(1, 0, 1);
		double far = toward.length();
		return far < 1.0e-2 ? owner.position() : owner.position().add(toward.scale(Mth.clamp(far * GUARD_LEAD, GUARD_NEAR, GUARD_FAR) / far));
	}

	private void engageCenturion(ServerLevel level, ServerPlayer owner, LivingEntity t) {
		faceTowards(t.position());
		if (fireCooldown > 0 || energy <= 0f) {
			return;
		}
		if (distanceTo(t) <= MELEE_RANGE) {
			punch(level, owner, t);
			return;
		}
		if (!canSee(level, t)) {
			return;
		}
		Vec3 end = t.position().add(0, t.getBbHeight() * 0.5, 0);
		Vec3 eye = getEyePosition();
		Vec3 look = end.subtract(eye).normalize();
		Vec3 right = Vec3.directionFromRotation(0f, getYRot() + 90f);
		Vec3 origin = eye.add(look.scale(0.6)).add(right.scale(0.35)).add(0, -0.35, 0);
		if (eraThree()) { // v0.18.11
			engageEraThree(level, owner, t, origin, end, eye.add(look.scale(0.3)).add(0, -0.2, 0), right);
			return;
		}
		// v0.17.7 (user): the Mk VIII Space fires Repulsor Blasts + Solar Lance shots, the Mk IX Inferno its Fire Blast
		if (com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.SUIT.equals(suitId()) || "mark_9".equals(suitId())) {
			engageSpaceOrInferno(level, owner, t, origin, end);
			spend(owner, com.projecthero.mod.ironman.suit.EraThree.SHOT_COST);
			return;
		}
		// v0.17.7 Mk VI round (user): the same sentry, this suit's weapons -- the Mk VII's Pulse Bolt, the Mk VI's Mini Rockets
		boolean mk6 = com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.SUIT.equals(suitId());
		double heavyMin = mk6 ? com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.SENTRY_ROCKET_MIN_RANGE
				: com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.SENTRY_BOLT_MIN_RANGE;
		if (boltCooldown <= 0 && !tight && distanceTo(t) > heavyMin) {
			if (mk6) {
				Vec3 shoulders = eye.add(look.scale(0.3)).add(0, -0.2, 0);
				com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.sentryRockets(owner, shoulders, right, t);
				boltCooldown = com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.SENTRY_ROCKET_TICKS;
				IronManSounds.play(this, IronManSounds.MISSILE_LAUNCH, 0.9f, 1.3f);
			} else {
				com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.launchBolt(owner, origin, look, com.projecthero.mod.ironman.ability.era1.EraThreeCommon.linkFactor, t); // homes on its target
				boltCooldown = com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.SENTRY_BOLT_TICKS;
				IronManSounds.play(this, IronManSounds.REPULSOR_CHARGE, 0.7f, 1.6f);
			}
			fireCooldown = MIN_SHOT_COOLDOWN;
		} else {
			IronManBeamPayload beam = new IronManBeamPayload(origin, end, 0);
			com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves.igniteOil(level, owner, origin, end, t); // v0.17.7 (user): sentry shots light oil too
			for (ServerPlayer viewer : level.players()) {
				if (viewer.distanceToSqr(this) < 128 * 128 && ServerPlayNetworking.canSend(viewer, IronManBeamPayload.TYPE)) {
					ServerPlayNetworking.send(viewer, beam);
				}
			}
			if (mk6) {
				com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.sentryRepulsor(owner, origin, t);
				fireCooldown = com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.SENTRY_REPULSOR_TICKS;
			} else {
				com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.sentryRepulsor(owner, origin, t);
				fireCooldown = com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.SENTRY_REPULSOR_TICKS;
			}
			IronManSounds.play(this, IronManSounds.REPULSOR_BLAST, 0.9f, mk6 ? 1.05f : 0.95f);
		}
		spend(owner, com.projecthero.mod.ironman.suit.EraThree.SHOT_COST);
		shotsFired++;
		getEntityData().set(SHOTS, getEntityData().get(SHOTS) + 1);
		firePose = FIRE_POSE_TICKS;
		getEntityData().set(FIRING, true);
	}

	/**
	 * v0.17.7 (user): the Mk VIII / Mk IX sentry's guns (in range, in sight, its fire cooldown done). Mk VIII: a Solar Lance shot
	 * ({@code EraTwoMk8Moves.sentryLance}) every 3 s at a target past 6 blocks, else a Repulsor Blast (16) every 1.5 s. Mk IX: its
	 * Fire Blast ({@code EraTwoMk9Moves.sentryFireBlast}, 18 + fire, splash 8) every 1.2 s.
	 */
	private void engageSpaceOrInferno(ServerLevel level, ServerPlayer owner, LivingEntity t, Vec3 origin, Vec3 end) {
		boolean mk8 = com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.SUIT.equals(suitId());
		if (mk8 && boltCooldown <= 0 && distanceTo(t) > com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.SENTRY_LANCE_MIN_RANGE) {
			com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.sentryLance(owner, this, origin, t);
			boltCooldown = com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.SENTRY_LANCE_TICKS;
			fireCooldown = MIN_SHOT_COOLDOWN;
			IronManSounds.play(this, IronManSounds.LASER, 0.8f, 1.7f);
		} else {
			int kind = mk8 ? 0 : com.projecthero.mod.ironman.ability.era1.EraTwoMk9Moves.SENTRY_BEAM_KIND;
			IronManBeamPayload beam = new IronManBeamPayload(origin, end, kind);
			com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves.igniteOil(level, owner, origin, end, t); // v0.17.7 (user): sentry shots light oil too
			for (ServerPlayer viewer : level.players()) {
				if (viewer.distanceToSqr(this) < 128 * 128 && ServerPlayNetworking.canSend(viewer, IronManBeamPayload.TYPE)) {
					ServerPlayNetworking.send(viewer, beam);
				}
			}
			if (mk8) {
				com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.sentryRepulsor(owner, origin, t);
				fireCooldown = com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.SENTRY_REPULSOR_TICKS;
				IronManSounds.play(this, IronManSounds.REPULSOR_BLAST, 0.9f, 1.0f);
			} else {
				com.projecthero.mod.ironman.ability.era1.EraTwoMk9Moves.sentryFireBlast(owner, origin, t);
				fireCooldown = com.projecthero.mod.ironman.ability.era1.EraTwoMk9Moves.SENTRY_BLAST_TICKS;
				level.playSound(null, getX(), getY(), getZ(), net.minecraft.sounds.SoundEvents.BLAZE_SHOOT,
						net.minecraft.sounds.SoundSource.NEUTRAL, 0.9f, 0.85f);
			}
		}
		shotsFired++;
		getEntityData().set(SHOTS, getEntityData().get(SHOTS) + 1);
		firePose = FIRE_POSE_TICKS;
		getEntityData().set(FIRING, true);
	}

	/** Gametests: run {@code n} idle ticks of this sentry now (as its owner sees it). */
	public void idleTicksForTests(int n) {
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		for (int i = 0; i < n; i++) {
			tickCount++;
			if (fireCooldown > 0) {
				fireCooldown--;
			}
			tickIdle(level, owner(level));
		}
	}

	/** Gametests: a called suit that came down where it is and stands there. */
	public void finishArriveForTests() {
		calledIn = false;
		flight = null;
		flying = false;
		setNoGravity(false);
		setDeltaMovement(Vec3.ZERO);
		setPhase(PHASE_IDLE);
	}

	/** Gametests: skip the step-out (the suit closed and idle). */
	public void finishEjectForTests() {
		if (phase == PHASE_EJECT && level() instanceof ServerLevel level) {
			ServerPlayer o = owner(level);
			if (o != null) {
				closeAfterEject(o);
				STEPPING.remove(o.getUUID());
			}
			setPhase(PHASE_IDLE);
			setOpen(false);
			sealing = -1;
		}
	}

	/** Whoever hurt the owner most recently (still a threat, in range), else the threat closest to the owner. */
	private LivingEntity pickTarget(ServerLevel level, ServerPlayer owner) {
		LivingEntity last = owner.getLastHurtByMob();
		if (last != null && owner.tickCount - owner.getLastHurtByMobTimestamp() < HeroTargets.RECENT_ATTACK_TICKS
				&& validTarget(owner, last)) {
			return last;
		}
		List<LivingEntity> near = HeroTargets.hostiles(level, owner, HeroTargets.around(owner.position(), DEFEND_RADIUS));
		LivingEntity best = null;
		double bestSq = Double.MAX_VALUE;
		for (LivingEntity e : near) {
			if (!validTarget(owner, e)) {
				continue;
			}
			double d = e.distanceToSqr(owner);
			if (d < bestSq) {
				bestSq = d;
				best = e;
			}
		}
		return best;
	}

	private boolean validTarget(ServerPlayer owner, LivingEntity e) {
		return e.isAlive() && e != owner && e.level() == level() && distanceTo(e) <= ENGAGE_RANGE
				&& HeroTargets.isHostile(owner, e);
	}

	private void engage(ServerLevel level, ServerPlayer owner, LivingEntity t) {
		faceTowards(t.position());
		if (fireCooldown > 0 || energy <= 0f) {
			return;
		}
		if (distanceTo(t) <= MELEE_RANGE) {
			punch(level, owner, t);
		} else if (canSee(level, t)) {
			shoot(level, owner, t);
		}
	}

	private boolean canSee(ServerLevel level, LivingEntity t) {
		Vec3 from = getEyePosition();
		Vec3 to = t.getEyePosition();
		return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this))
				.getType() == HitResult.Type.MISS;
	}

	/** Pay {@code cost} (the last shot may take the suit to exactly zero). */
	private void pay(float cost) {
		setEnergy(energy - Math.min(cost, energy));
	}

	private void shoot(ServerLevel level, ServerPlayer owner, LivingEntity t) {
		IronManSuit suit = suit();
		float cost = suit == null ? 10f : suit.repulsorTapEnergy() * suit.energyCostMultiplier();
		pay(cost);
		fireCooldown = Math.max(MIN_SHOT_COOLDOWN, suit == null ? 20 : suit.repulsorTapCooldownTicks());
		float damage = suit == null ? 10f : suit.repulsorDamage();

		Vec3 end = t.position().add(0, t.getBbHeight() * 0.5, 0);
		Vec3 eye = getEyePosition();
		Vec3 look = end.subtract(eye).normalize();
		Vec3 right = Vec3.directionFromRotation(0f, getYRot() + 90f);
		Vec3 origin = eye.add(look.scale(0.6)).add(right.scale(0.35)).add(0, -0.35, 0);
		IronManBeamPayload beam = new IronManBeamPayload(origin, end, 0);
		com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves.igniteOil(level, owner, origin, end, t); // v0.17.7 (user): sentry shots light oil too
		for (ServerPlayer viewer : level.players()) {
			if (viewer.distanceToSqr(this) < 128 * 128 && ServerPlayNetworking.canSend(viewer, IronManBeamPayload.TYPE)) {
				ServerPlayNetworking.send(viewer, beam);
			}
		}
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, end.x, end.y, end.z, 12, 0.3, 0.3, 0.3, 0.05);
		IronManSounds.play(this, IronManSounds.REPULSOR_BLAST, 0.9f, 1.05f);
		IronManSounds.playAt(level, end.x, end.y, end.z, IronManSounds.ENERGY_IMPACT, 0.5f, 1.0f);
		if (AbilityHelpers.hurt(owner, t, damage)) {
			AbilityHelpers.knockbackFrom(t, position(), 1.1);
		}
		shotsFired++;
		getEntityData().set(SHOTS, getEntityData().get(SHOTS) + 1);
		firePose = FIRE_POSE_TICKS;
		getEntityData().set(FIRING, true);
	}

	private void punch(ServerLevel level, ServerPlayer owner, LivingEntity t) {
		IronManSuit suit = suit();
		pay(PUNCH_ENERGY * (suit == null ? 1f : suit.energyCostMultiplier()));
		fireCooldown = PUNCH_COOLDOWN;
		float damage = (6.0f + (suit == null ? 0f : suit.strengthBonus())) * com.projecthero.mod.ironman.ability.era1.EraThreeCommon.linkFactor;
		if (AbilityHelpers.hurt(owner, t, damage)) {
			AbilityHelpers.knockbackFrom(t, position(), 0.8);
		}
		IronManSounds.play(this, IronManSounds.PUNCH, 0.9f, 1.0f);
		level.sendParticles(ParticleTypes.CRIT, t.getX(), t.getY() + t.getBbHeight() * 0.6, t.getZ(), 8, 0.2, 0.2, 0.2, 0.1);
		punches++;
		getEntityData().set(SHOTS, getEntityData().get(SHOTS) + 1);
		firePose = FIRE_POSE_TICKS;
		getEntityData().set(FIRING, true);
	}

	// ------------------------------------------------------------------ light

	private void updateLight(ServerLevel level) {
		BlockPos want = BlockPos.containing(getX(), getY() + 1.2, getZ());
		if (want.equals(lightPos)) {
			return;
		}
		clearLight();
		for (BlockPos p : new BlockPos[] { want, want.above(), want.below() }) {
			if (level.isLoaded(p) && level.getBlockState(p).isAir()) {
				level.setBlock(p, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 15), 3);
				lightPos = p;
				return;
			}
		}
	}

	/** Remove the light block this suit placed (only if it is still our light block). */
	public void clearLight() {
		if (lightPos == null || !(level() instanceof ServerLevel level)) {
			return;
		}
		if (level.isLoaded(lightPos)) {
			BlockState st = level.getBlockState(lightPos);
			if (st.is(Blocks.LIGHT)) {
				level.setBlock(lightPos, Blocks.AIR.defaultBlockState(), 3);
			}
		}
		lightPos = null;
	}

	// ------------------------------------------------------------------ damage

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (level().isClientSide() || isRemoved() || linger > 0 || isInvulnerableTo(source) || amount <= 0f || away() || onPet() || fallen()) {
			return false; // v0.18.11: round a squad mate it is hit through them (takeFor), never twice
		}
		Entity attacker = source.getEntity();
		if (attacker != null && ownerId != null && (attacker.getUUID().equals(ownerId) || ownerId.equals(HeroTargets.ownerOf(attacker)))) {
			return false; // never your own suit
		}
		if (attacker instanceof Player p && ownerId != null && (!HeroTargets.pvpOn(p) || com.projecthero.mod.squad.Squads.protectsPet(p, ownerId))) {
			return false; // spared like a pet of theirs
		}
		// v0.18.11 (user: "can be hit"): whatever somebody does to it counts in full, bullets and arrows too. Fire it merely stands in does not.
		IronManSuit suit = suit();
		if (attacker == null && suit != null && suit.arrowFireImmune() && energy > 0f && IronManDamage.isArrowOrFire(source)) {
			return false;
		}
		if (attacker != null) { // as with everything alive: half a second in which only a harder blow does more (and a blast that meets its stand-in too counts once)
			boolean again = tickCount - struckAt < 10 && tickCount >= struckAt;
			if (again && amount <= struckBy) {
				return false;
			}
			float whole = amount;
			if (again) {
				amount -= struckBy;
			} else {
				struckAt = tickCount;
			}
			struckBy = whole;
		}
		if (attacker instanceof LivingEntity) { // v0.18.11: it fights back, and doesn't wait for the next one where it is
			hitMe = attacker.getUUID();
			hitMeAt = tickCount;
			firePlace = null;
			if (phase == PHASE_IDLE && command == null) {
				com.projecthero.mod.ironman.suit.SuitWarnings.warn(this, "attacked"); // v0.18.11 (user)
			}
		}
		float before = integrity;
		// v0.15.9 (user): integrity takes 100% of the damage dealt, 1:1, and never regenerates
		float bleed = com.projecthero.mod.ironman.hulkbuster2.HulkbusterWall.is(this) && powered() ? amount * com.projecthero.mod.ironman.hulkbuster2.HulkbusterWall.TAKES : amount;
		float left = Math.max(0f, integrity - bleed);
		if (com.projecthero.mod.ironman.HulkbusterHealth.struck(stacks[1], integrity, left, // v0.18.11: a part breaks for every 15%, parked too
				com.projecthero.mod.ironman.HulkbusterAim.weights(position(), getYRot(), getBbHeight(), source, random), random) != 0) {
			getEntityData().set(STACK_DATA[1], stacks[1].copy());
		}
		setIntegrity(left);
		ServerLevel level = (ServerLevel) level();
		level.broadcastEntityEvent(this, FLINCH_EVENT); // it reacts
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 1.0, getZ(), 8, 0.3, 0.5, 0.3, 0.08);
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.ANVIL_LAND, SoundSource.NEUTRAL, 0.25f, 1.8f);
		if (before > 0f && integrity <= 0f) {
			// powered down where it stands -- never destroyed, still equippable
			level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1.0, getZ(), 20, 0.4, 0.6, 0.4, 0.03);
			IronManSounds.play(this, IronManSounds.POWER_FAIL, 1.0f, 1.0f);
			target = null;
			clearLight();
			ServerPlayer owner = owner(level);
			if (owner != null) {
				owner.displayClientMessage(Component.translatable("message.projecthero.ironman.sentry.integrity_failed")
						.withStyle(ChatFormatting.RED), true);
			}
		}
		return true;
	}

	@Override
	public boolean isPickable() {
		return !isRemoved() && !catching() && !away() && !onPet() // v0.18.11: never in the way of whoever is in it
				&& (!fallen() || downStage() == SentryFall.REST);
	}

	@Override
	public boolean isAttackable() {
		return !fallen();
	}

	/** v0.18.11: shots go over one that is down. */
	@Override
	public boolean canBeHitByProjectile() {
		return !fallen() && super.canBeHitByProjectile();
	}

	@Override
	public boolean fireImmune() {
		return true;
	}

	@Override
	public boolean canChangeDimensions(Level from, Level to) {
		return false;
	}

	@Override
	public boolean shouldBeSaved() {
		return !isRemoved() && linger == 0 && pieceCount() > 0 && !(getVehicle() instanceof IronManSentryEntity); // (one in another's arms is saved with that one)
	}

	// ------------------------------------------------------------------ the only ways the suit leaves the sentry

	private ItemStack[] takeAll() {
		return takeAll(false);
	}

	/** {@code keepLook}: the synced copies stay, so the (now empty) suit still draws for its last few ticks. */
	private ItemStack[] takeAll(boolean keepLook) {
		ItemStack[] out = new ItemStack[4];
		for (int i = 0; i < 4; i++) {
			out[i] = stacks[i];
			if (!out[i].isEmpty()) {
				IronManEnergy.stampStack(out[i], reactorCharge(), integrity);
			}
			if (keepLook) {
				stacks[i] = ItemStack.EMPTY;
			} else {
				setStack(i, ItemStack.EMPTY);
			}
		}
		return out;
	}

	/**
	 * Close around {@code owner}: the four pieces go straight into their armour slots (whatever other armour was there goes
	 * to the pack), the suit's charge and integrity carry over, and the sentry is gone. The current mode is remembered on
	 * the chestplate for the next deploy.
	 */
	public void equipOnto(ServerPlayer owner) {
		if (level().isClientSide() || isRemoved()) {
			return;
		}
		String sid = suitId();
		float e = reactorCharge(); // v0.16.7 (user): the real reactor charge, not the sentry's always-full value
		float i = integrity;
		int mode = prevMode >= 0 ? prevMode : mode(); // v0.15.15: an auto-defend remembers the mode it came from
		if (owner.getVehicle() == this) {
			climbedIn = true;
			owner.stopRiding(); // v0.16.7: off the ride, standing right where the suit stands
			owner.teleportTo((ServerLevel) level(), getX(), getY(), getZ(), getYRot(), owner.getXRot());
			owner.setDeltaMovement(Vec3.ZERO);
		}
		climbedIn = false;
		STEPPING.remove(owner.getUUID());
		setStepper(null, STEP_NONE);
		if (outer()) {
			com.projecthero.mod.ironman.HulkbusterInnerSuit.stash(owner); // v0.16.7 (user): whatever they wear goes on underneath
		}
		ItemStack[] pieces = takeAll(true);
		if (!pieces[1].isEmpty()) {
			CustomData.update(DataComponents.CUSTOM_DATA, pieces[1], tag -> tag.putInt(MODE_TAG, mode));
		}
		for (ItemStack piece : pieces) {
			if (!piece.isEmpty() && !(hulkbuster() ? IronManSuitUpManager.receivePart(owner, piece, false)
					: IronManSuitUpManager.wearClosed(owner, piece)) && !piece.isEmpty()) {
				IronManSuitUpManager.giveBack(owner, piece);
			}
		}
		IronManEnergy.setEnergy(owner, sid, e);
		IronManEnergy.setIntegrity(owner, sid, i);
		countsAtOnce(owner);
		owner.inventoryMenu.broadcastChanges();
		if (hulkbuster()) {
			IronManSounds.play(owner, IronManSounds.POWER_UP, 0.9f, 1.0f);
			((ServerLevel) level()).sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 1.0, getZ(), 10, 0.3, 0.5, 0.3, 0.05);
		} else if (!com.projecthero.mod.ironman.extremis.Extremis.SUIT.equals(sid) || distanceTo(owner) < 2) {
			IronManSuitUpSounds.reactor(owner, 0.9f, 1.0f); // (the Mk XVI's lights up once its plates are shut)
		}
		// the suit stays drawn, shut around its owner, for a few ticks while the worn pieces come into view (a freshly
		// equipped piece is hidden for ~3 ticks on the client), then it is gone; the real stacks are already on them
		clearLight();
		STEPPING.remove(owner.getUUID());
		linger = LINGER_TICKS;
		getEntityData().set(BUSY, true);
	}

	/** v0.18.11: vanilla only counts new armour from its wearer's next tick on, and a hit in between killed somebody a rescue had just saved. */
	private static void countsAtOnce(ServerPlayer owner) {
		for (EquipmentSlot slot : SLOTS) {
			owner.getItemBySlot(slot).forEachModifier(slot, (attribute, modifier) -> {
				var a = owner.getAttribute(attribute);
				if (a != null) {
					a.removeModifier(modifier.id());
					a.addTransientModifier(modifier);
				}
			});
		}
	}

	/** Fall inert as the four pieces right here (stamped). Only {@code /kill} does this. */
	public void dropPieces() {
		if (level().isClientSide() || isRemoved()) {
			return;
		}
		for (ItemStack s : takeAll()) {
			if (!s.isEmpty()) {
				for (ItemStack in : com.projecthero.mod.ironman.suit.SuitHold.read(s)) { // v0.18.11: what it carried lies beside it
					if (!in.isEmpty()) {
						spawnAtLocation(in, 0.5f);
					}
				}
				com.projecthero.mod.ironman.suit.SuitHold.write(s, List.of());
				spawnAtLocation(s, 0.5f);
			}
		}
		finish();
	}

	private void finish() {
		clearLight();
		if (drawnOut > 0 && pieceCount() == 0) { // v0.18.11: racked; the drones still have to fly off
			linger = drawnOut;
			fall.away();
			if (level() instanceof ServerLevel sl && sl.getServer() != null) {
				com.projecthero.mod.ironman.data.StarkSentryRegistry.get(sl.getServer()).remove(getUUID());
			}
			return;
		}
		discard();
	}

	@Override
	protected void onBelowWorld() {
		if (level().isClientSide()) {
			super.onBelowWorld();
			return;
		}
		ServerLevel level = (ServerLevel) level();
		if (fall != null && fall.lost(level)) {
			return; // v0.18.11: it fell out of the world at the party
		}
		ServerPlayer owner = owner(level);
		if (owner != null) {
			for (ItemStack s : takeAll()) {
				if (!s.isEmpty()) {
					IronManSuitUpManager.giveBack(owner, s);
				}
			}
			owner.inventoryMenu.broadcastChanges();
			finish();
			return;
		}
		// nobody to give it to: stand it back up at the world spawn rather than lose it
		clearLight();
		BlockPos spawn = level.getSharedSpawnPos();
		BlockPos top = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, spawn);
		moveTo(top.getX() + 0.5, top.getY(), top.getZ() + 0.5, getYRot(), 0f);
		setDeltaMovement(Vec3.ZERO);
	}

	@Override
	public void kill() {
		if (!level().isClientSide() && !isRemoved()) {
			dropPieces();
			return;
		}
		super.kill();
	}

	/** v0.17.7: write this sentry's last known place to {@link com.projecthero.mod.ironman.data.StarkSentryRegistry}. */
	public void recordPosition(ServerLevel level) {
		if (ownerId != null && pieceCount() > 0 && level.getServer() != null) {
			com.projecthero.mod.ironman.data.StarkSentryRegistry.get(level.getServer()).put(getUUID(), ownerId, suitId(), level.dimension(),
					blockPosition(), level.getGameTime(), phase == PHASE_HOME || phase == PHASE_EJECT || phase == PHASE_DOWN ? homeDock : fromDock);
			com.projecthero.mod.ironman.data.StarkSentryRegistry.get(level.getServer()).condition(getUUID(),
					com.projecthero.mod.ironman.suit.SuitStatus.share(reactorCharge(), IronManEnergy.capacity(suitId())),
					com.projecthero.mod.ironman.suit.SuitStatus.share(integrity(), IronManEnergy.maxIntegrity(suitId())));
		}
	}

	@Override
	public void remove(RemovalReason reason) {
		if (!level().isClientSide() && reason.shouldDestroy()) {
			clearLight();
		}
		if (!level().isClientSide() && level() instanceof ServerLevel sl && sl.getServer() != null) {
			// v0.17.7: really gone (killed / discarded: crated, stepped into, called back) -> out of the registry; unloaded with its
			// chunk -> its last place is kept (written now) so it can still be recalled
			if (reason.shouldDestroy()) {
				com.projecthero.mod.ironman.data.StarkSentryRegistry.get(sl.getServer()).remove(getUUID());
			} else if (reason == RemovalReason.UNLOADED_TO_CHUNK || reason == RemovalReason.UNLOADED_WITH_PLAYER) {
				recordPosition(sl);
			}
		}
		if (!level().isClientSide() && guest != null) {
			STEPPING.remove(guest);
		}
		if (!level().isClientSide() && lentTo != null) {
			if (lendStage == LEND_SHED && ownerId != null) {
				STEPPING.remove(ownerId);
			}
			STEPPING.remove(lentTo);
			SentryLend.LENT.remove(lentTo, this);
		}
		if (!level().isClientSide() && ownerId != null && (phase == PHASE_STEP_IN || phase == PHASE_WRAP || phase == PHASE_EJECT || phase == PHASE_CATCH || phase == PHASE_FLY_ON || shieldTicks > 0)) {
			STEPPING.remove(ownerId); // v0.16.7: + a Hulkbuster climb-out
		}
		if (!level().isClientSide()) {
			ejectPassengers(); // v0.16.7: a climbing pilot is a passenger
		}
		super.remove(reason);
	}

	// ------------------------------------------------------------------ client

	/**
	 * v0.15.15: a plain {@link Entity}'s {@code lerpTo} is a hard {@code setPos}, and the client sets the old position to
	 * the new one before ticking -- so the suit hopped tick to tick and the client never saw it move (no walk cycle).
	 * Store the target and glide to it over the packet's steps instead, like a mob.
	 */
	@Override
	public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
		if (!level().isClientSide()) {
			super.lerpTo(x, y, z, yRot, xRot, steps);
			return;
		}
		if (tickCount < 2 || distanceToSqr(x, y, z) > 64.0) {
			super.lerpTo(x, y, z, yRot, xRot, steps); // first sight or a teleport: snap
			lerpSteps = 0;
			return;
		}
		lerpX = x;
		lerpY = y;
		lerpZ = z;
		lerpYRot = yRot;
		lerpSteps = Math.max(1, steps);
	}

	@Override
	public double lerpTargetX() {
		return lerpSteps > 0 ? lerpX : getX();
	}

	@Override
	public double lerpTargetY() {
		return lerpSteps > 0 ? lerpY : getY();
	}

	@Override
	public double lerpTargetZ() {
		return lerpSteps > 0 ? lerpZ : getZ();
	}

	@Override
	public float lerpTargetYRot() {
		return lerpSteps > 0 ? lerpYRot : getYRot();
	}

	private void clientLerp() {
		if (lerpSteps <= 0) {
			return;
		}
		double k = 1.0 / lerpSteps;
		double nx = getX() + (lerpX - getX()) * k;
		double ny = getY() + (lerpY - getY()) * k;
		double nz = getZ() + (lerpZ - getZ()) * k;
		setYRot(getYRot() + Mth.wrapDegrees(lerpYRot - getYRot()) * (float) k);
		setPos(nx, ny, nz);
		lerpSteps--;
	}

	/** Client: how it is coming on to (or off) somebody right now, or null ({@link SentryFlyOn}). */
	public SentryFlyOn flyOn() {
		int kind = stepKind();
		if (kind != STEP_FLY_ON && kind != STEP_ROUND && kind != STEP_SLIP_OFF || !level().isClientSide()) {
			flyOn = level().isClientSide() ? null : flyOn;
			return null;
		}
		if (flyOn == null) {
			if (!(level().getEntity(stepperId()) instanceof LivingEntity who)) {
				return null;
			}
			flyOn = kind == STEP_SLIP_OFF ? getEntityData().get(STEP_TICK) == 1 ? SentryFlyOn.stride(who.yBodyRot, back()) : SentryFlyOn.off(who.yBodyRot, back()) : SentryFlyOn.on(position().subtract(who.position()), getYRot(), who.yBodyRot, back());
			if (kind == STEP_ROUND) {
				flyOn.there();
			}
		}
		return flyOn;
	}

	/** Client: it goes with its wearer, not a few ticks after them. */
	private boolean clientFlyOn() {
		SentryFlyOn on = flyOn();
		if (on == null || !(level().getEntity(stepperId()) instanceof LivingEntity who)) {
			return false;
		}
		on.tick(level(), who.position(), who.yBodyRot);
		Vec3 at = who.position().add(on.offset(1f));
		setPos(at.x, at.y, at.z);
		setYRot(on.yaw(1f));
		lerpSteps = 0;
		return true;
	}

	private void clientTick() {
		if (!clientFlyOn()) {
			clientLerp();
		}
		openAnimO = openAnim;
		float want = isOpen() ? 1f : 0f;
		float step = 1f / OPEN_ANIM_TICKS;
		openAnim = openAnim < want ? Math.min(want, openAnim + step) : Math.max(want, openAnim - step);
		tickPlates();
		double moved = Math.sqrt(position().distanceToSqr(xo, yo, zo));
		dragO = drag;
		drag += ((moved > 3.0 ? 0f : Math.min(14f, (float) moved * 48f)) - drag) * 0.4f;
		walkAmtO = walkAmt;
		double dx = getX() - xo;
		double dz = getZ() - zo;
		float hspeed = (float) Math.sqrt(dx * dx + dz * dz);
		float speed = flying() ? 0f : hspeed;
		// v0.15.15: a proper walk cycle -- amount from the speed (a full stride at walking pace), the legs' phase advanced
		// by the distance covered, like vanilla's limb swing
		walkAmt += (Math.min(1f, speed * 5f) - walkAmt) * 0.5f;
		walkPos += speed * 3.2f;
		if (flying()) {
			thrusterFx(hspeed);
		}
		animate(hspeed);
	}

	/** v0.18.11: the plates' clock, and what it is in the middle of (client). */
	private void tickPlates() {
		boolean open = isOpen();
		int kind = stepKind();
		// first seen standing open: already open; first seen letting its owner out: opens from shut
		boolean fresh = !platesSet && (kind == STEP_WRAP || kind == STEP_BLOWN || kind == STEP_SLIP_OFF);
		if (!platesSet) {
			platesSet = true;
			plateBack = back();
			plateOpening = open;
			plateClock = open && fresh ? 0 : 100;
			java.util.Arrays.fill(plateFrom, open && !fresh ? 1f : 0f);
		}
		if (kind != stepAgeKind || fresh) {
			if (open && (kind == STEP_WRAP && stepAgeKind != STEP_IN && stepAgeKind != STEP_CLIMB_IN || kind == STEP_SLIP_OFF)) {
				outMove = kind == STEP_SLIP_OFF ? SentryMoves.STRIDE : back() ? SentryMoves.OUT_BACK : SentryMoves.OUT_FRONT;
				outAge = 0;
			} else if (kind != STEP_OUT && kind != STEP_NONE) {
				outMove = -1;
			}
		}
		if (back() != plateBack) { // the other side opens: from shut
			plateBack = back();
			java.util.Arrays.fill(plateFrom, 0f);
			plateOpening = open;
			plateClock = 0;
		} else if (open != plateOpening) {
			for (int i = 0; i < plateFrom.length; i++) {
				plateFrom[i] = plateAt(i, plateClock);
			}
			plateOpening = open;
			plateClock = 0;
		}
		if (plateClock == 0) {
			plateLead = outMove < 0 || back() ? 0 : outMove == SentryMoves.STRIDE ? 2 : SentryPlates.MASK_FIRST; // getting out, the faceplate goes up first
		}
		// in a mid-air catch the same plates go at double speed
		plateRate = catching() ? SentryCatch.plateSpeed(catchRushed()) : kind == STEP_BLOWN ? 3 : 1;
		plateClock = Math.min(1000, plateClock + plateRate);
		if (kind == STEP_DIVE && stepAgeKind != STEP_DIVE) {
			Entity who = level().getEntity(stepperId());
			diveFrom = who == null ? Vec3.ZERO : position().subtract(who.position());
			diveStartY = getY();
		}
		stepAge = kind == stepAgeKind ? stepAge + 1 : 0;
		stepAgeKind = kind;
		if (outMove >= 0) {
			outAge++;
			if (kind == STEP_NONE && (open || flying() || walkAmt > 0.05f || targetId() >= 0 || !powered() || outTime(1f) > SentryMoves.end(outMove))) {
				outMove = -1; // done, or something to do
			}
		}
	}

	private float plateAt(int i, float clock) {
		return SentryPlates.at(i, plateFrom[i], plateOpening, clock, plateBack, plateLead, catching());
	}

	/** v0.18.11 (user): nanotech never opens (a second or an old Mk XVIII can still stand here); its wearer just steps in and out. */
	public boolean hasPlates() {
		return !com.projecthero.mod.ironman.suit.EraFour.nano(suitId());
	}

	/** Client: is any plate off its seat? */
	public boolean platesMoving() {
		if (!hasPlates()) {
			return false;
		}
		if (plateOpening) {
			return true;
		}
		if (plateClock > SentryPlates.CLOSE_TICKS) {
			return false;
		}
		for (float p : plateFrom) {
			if (p > 0.001f) {
				return true;
			}
		}
		return false;
	}

	/** Client: how far open plate {@code i} is ({@link SentryPlates}), 0 shut .. 1 open. */
	public float plate(int i, float partialTick) {
		return hasPlates() ? plateAt(i, plateClock - plateRate * (1f - partialTick)) : 0f;
	}

	/** Client: how far moving air pushes its open plates round (degrees). */
	public float drag(float partialTick) {
		return Mth.lerp(partialTick, dragO, drag);
	}

	/** Client: how somebody is getting out of it, or just did ({@link SentryMoves}); -1 = nobody. */
	public int outMove() {
		return outMove;
	}

	/** Client: how far into that, in the film's seconds. */
	public float outTime(float partialTick) {
		float age = Math.max(0f, outAge - 1f + partialTick);
		return outMove == SentryMoves.STRIDE ? SentryMoves.stride(age) : SentryMoves.out(age);
	}

	/** Client: the light in the palm it raises after its owner left by the back. */
	public float palmLight(float partialTick) {
		return outMove == SentryMoves.OUT_BACK && powered() ? SentryMoves.palm(outTime(partialTick)) : 0f;
	}

	/** Client: its eyes are off while it is open for somebody, and come on once its last plate is home. */
	public boolean eyesOut() {
		return !hulkbuster() && !outer() && (stepKind() != STEP_NONE || outMove >= 0) && platesMoving()
				&& (plateOpening || plateClock <= SentryPlates.lastShut(plateBack, catching()) + 1);
	}

	/** Client: its limbs as in the approved film of what it is doing right now; false = nothing of that kind. */
	private boolean film(float[] w) {
		int kind = stepKind(), move = -1;
		float t = 0f, age = stepAge(1f);
		if (hasPlates() && !hulkbuster() && !outer() && !fallen() && !wrecked() && !risingOffPet() && !overPet()) {
			if (outMove >= 0) {
				move = outMove;
				t = outTime(1f);
			} else {
				switch (kind) {
					case STEP_FLY_ON -> {
						move = back() ? SentryMoves.WALK_IN : SentryMoves.BEHIND;
						t = SentryMoves.comeOn(back(), age);
					}
					case STEP_APPROACH -> {
						move = back() ? SentryMoves.WALK_IN : -1;
						t = 1.25f;
					}
					case STEP_IN -> {
						move = back() ? SentryMoves.WALK_IN : -1;
						t = SentryMoves.walkIn(age, STEP_TICKS + 3f);
					}
					case STEP_WRAP -> {
						move = SentryMoves.WALK_IN;
						t = SentryMoves.wrap(age);
					}
					case STEP_DIVE, STEP_CATCH -> {
						move = SentryMoves.AIR;
						t = SentryMoves.air(kind == STEP_CATCH, age, catchTicks(), SentryCatch.closeTicks(catchRushed()));
					}
					default -> {
					}
				}
			}
		}
		filmFor = move >= 0 && move == filmMove ? filmFor + 1 : 0;
		filmMove = move;
		if (move < 0) {
			return false;
		}
		w[P_RARM_X] = -SentryMoves.suit(move, SentryMoves.R_ARM, 0, t);
		w[P_RARM_Z] = SentryMoves.suit(move, SentryMoves.R_ARM, 1, t);
		w[P_LARM_X] = -SentryMoves.suit(move, SentryMoves.L_ARM, 0, t);
		w[P_LARM_Z] = -SentryMoves.suit(move, SentryMoves.L_ARM, 1, t);
		w[P_RLEG_X] = -SentryMoves.suit(move, SentryMoves.R_LEG, 0, t);
		w[P_RLEG_Z] = SentryMoves.suit(move, SentryMoves.R_LEG, 1, t) - 1f;
		w[P_LLEG_X] = -SentryMoves.suit(move, SentryMoves.L_LEG, 0, t);
		w[P_LLEG_Z] = 1f - SentryMoves.suit(move, SentryMoves.L_LEG, 1, t);
		w[P_HEAD_X] = -SentryMoves.suit(move, SentryMoves.HEAD, 0, t);
		w[P_HEAD_Y] = SentryMoves.suit(move, SentryMoves.HEAD, 1, t);
		w[P_LEAN] = SentryMoves.suit(move, SentryMoves.LEAN, 0, t);
		w[P_BOB] = SentryMoves.suit(move, SentryMoves.LIFT, 0, t) / 16f;
		return true;
	}

	/** Client: ticks spent in the current {@link #stepKind}. */
	public float stepAge(float partialTick) {
		return stepKind() == stepAgeKind ? stepAge + partialTick : 0f; // (a new kind can be there a few frames before the tick that starts its clock)
	}

	/** v0.15.15: boot + palm thrusters, following the flight lean (client). */
	private void thrusterFx(float hspeed) {
		if (isInvisible()) {
			return;
		}
		if (catching()) { // v0.18.11: burning after its owner, wherever that is by now
			Entity who = level().getEntity(stepperId());
			if (who != null && stepKind() == STEP_DIVE) {
				Vec3 at = who.position().add(catchOffset(0f)).add(0, 1.0, 0);
				for (int i = 0; i < 4; i++) {
					thruster(ParticleTypes.FLAME, at.add((random.nextFloat() - 0.5) * 0.4, random.nextFloat() * 0.8, (random.nextFloat() - 0.5) * 0.4),
							new Vec3(0, 0.05, 0), 8);
				}
				thruster(ParticleTypes.CLOUD, at.add(0, 0.6, 0), new Vec3(0, 0.05, 0), 10);
			}
			return;
		}
		float lean = (float) Math.toRadians(pose[P_LEAN]);
		Vec3 fwd = forward();
		Vec3 right = new Vec3(-fwd.z, 0, fwd.x);
		// the body's "down" once leant forward about the hips (pivot 1 block up)
		Vec3 down = new Vec3(0, -Mth.cos(lean), 0).subtract(fwd.scale(Mth.sin(lean)));
		Vec3 pivot = position().add(0, 1.0, 0);
		for (int side = -1; side <= 1; side += 2) {
			// boots (1 block below the pivot) and palms (~0.3 below it, out at the sides)
			Vec3 boot = pivot.add(down.scale(1.0)).add(right.scale(side * 0.12));
			Vec3 palm = pivot.add(down.scale(0.3)).add(right.scale(side * 0.4));
			Vec3 jet = down.scale(0.12);
			// v0.15.15 follow-up: short-lived jets (they used to drift down and sit on the grass as little fires); right
			// above the ground they splay out sideways instead of piling up on it
			boolean low = onGround() || boot.y - Math.floor(boot.y) < 0.35 && !level().getBlockState(
					BlockPos.containing(boot.x, boot.y - 0.5, boot.z)).isAir();
			if (low) {
				jet = new Vec3(jet.x + (random.nextDouble() - 0.5) * 0.12, 0.01, jet.z + (random.nextDouble() - 0.5) * 0.12);
			}
			int life = low ? 3 : 5;
			if (random.nextFloat() < 0.7f) {
				thruster(ParticleTypes.FLAME, boot, jet, life);
			}
			if (random.nextFloat() < 0.35f) {
				thruster(ParticleTypes.SMALL_FLAME, palm, jet.scale(0.6), life - 1);
			}
			if (random.nextFloat() < 0.1f) {
				thruster(ParticleTypes.SMOKE, boot, jet.scale(0.5), life + 3);
			}
		}
	}

	/** v0.15.15: client particle hook that can set a particle's lifetime (set by the client; null on a server). */
	public interface ThrusterSink {
		void spawn(net.minecraft.core.particles.ParticleOptions type, Vec3 at, Vec3 velocity, int lifetimeTicks);
	}

	public static ThrusterSink thrusterSink;

	private void thruster(net.minecraft.core.particles.ParticleOptions type, Vec3 at, Vec3 v, int life) {
		if (thrusterSink != null) {
			thrusterSink.spawn(type, at, v, life);
		} else {
			level().addParticle(type, at.x, at.y, at.z, v.x, v.y, v.z);
		}
	}

	/**
	 * Client: ease every pose channel towards this state's target -- powered-down slump, open (arms out of the way),
	 * hover-flight, walk cycle, Regular's slow look-around, Defensive's combat stance / scanning sweep / aimed palm with
	 * recoil, and the mode-switch flourish (arms up, eyes flash). Nothing snaps: every channel moves 30% of the way a tick.
	 */
	private void animate(float hspeed) {
		System.arraycopy(pose, 0, poseO, 0, POSE_CHANNELS);
		float[] w = poseWant;
		java.util.Arrays.fill(w, 0f);
		int t = tickCount;
		int mode = mode();
		if (mode != lastMode) {
			if (lastMode >= 0) {
				flourish = FLOURISH_TICKS;
			}
			lastMode = mode;
		}
		int shots = shotCounter();
		if (shots != lastShots) {
			if (lastShots >= 0) {
				recoil = 1f;
			}
			lastShots = shots;
		}
		recoil *= 0.72f;
		float breath = Mth.sin(t * 0.09f);
		boolean resting = false;
		if (film(w)) { // v0.18.11 (user): the approved step-in and step-out films
			flourish = 0;
		} else if (fallen()) { // v0.18.11 (user)
			limp(w, t);
			flourish = 0;
		} else if (reaching() || load() != null) {
			// v0.18.11 (user): bent down to a fallen suit with its arms out, or with it across them
			boolean down = reaching() && load() == null, up = load() != null && !reaching();
			float cruise = up && flying() ? Mth.clamp((hspeed - 0.08f) / 0.5f, 0f, 1f) : 0f;
			w[P_RARM_X] = down ? -62f : -56f;
			w[P_LARM_X] = down ? -62f : -56f;
			w[P_RLEG_X] = down ? -34f : flying() ? 8f + cruise * 6f : 0f;
			w[P_LLEG_X] = down ? 16f : flying() ? -6f + cruise * 12f : 0f;
			w[P_LEAN] = down ? 42f : reaching() ? 16f : cruise * 26f;
			w[P_BOB] = down ? -0.14f : 0f;
			w[P_HEAD_X] = down ? 14f : reaching() ? 18f : -cruise * 18f;
			flourish = 0;
		} else if (wrecked() && !hulkbuster()) {
			// v0.18.11: thrown open, then down on its knees with its arms hanging and its head on its chest
			boolean down = stepKind() != STEP_BLOWN || tickCount > 5;
			w[P_HEAD_X] = down ? 38f : -20f;
			w[P_RARM_X] = down ? -14f : -50f;
			w[P_LARM_X] = down ? -8f : -50f;
			w[P_RARM_Z] = down ? 10f : 34f;
			w[P_LARM_Z] = down ? -10f : -34f;
			w[P_RLEG_X] = down ? 82f : 0f;
			w[P_LLEG_X] = down ? 82f : 0f;
			w[P_LEAN] = down ? 10f : -8f;
			w[P_BOB] = down ? -0.6f : 0f;
			flourish = 0;
		} else if (!powered()) {
			// slumped: head down, arms hanging forward, a forward stoop
			w[P_HEAD_X] = 30f;
			w[P_RARM_X] = 16f;
			w[P_LARM_X] = 16f;
			w[P_RARM_Z] = 3f;
			w[P_LARM_Z] = -3f;
			w[P_LEAN] = 8f;
			w[P_BOB] = -0.04f;
			flourish = 0;
		} else if (kneeling()) {
			// v0.18.11 (user): on one knee beside them, a palm on their chest, looking down at them
			kneel = 0;
			w[P_RLEG_X] = 62f;
			w[P_LLEG_X] = -58f;
			w[P_LEAN] = 30f;
			w[P_RARM_X] = -58f + breath * 2f;
			w[P_RARM_Y] = -10f;
			w[P_LARM_X] = -26f;
			w[P_LARM_Z] = -8f;
			w[P_BOB] = -0.5f;
			w[P_HEAD_X] = 26f;
			flourish = 0;
		} else if (kneel > 0) {
			// v0.18.11 (user): down hard: one knee and one fist on the ground, the other arm back, then the head comes up
			kneel--;
			w[P_RLEG_X] = 62f;
			w[P_LLEG_X] = -58f;
			w[P_LEAN] = 26f;
			w[P_RARM_X] = -34f;
			w[P_RARM_Z] = 6f;
			w[P_LARM_X] = 58f;
			w[P_LARM_Z] = -26f;
			w[P_BOB] = -0.5f;
			w[P_HEAD_X] = kneel > SentryArrival.KNEEL / 2 ? 24f : -26f;
			flourish = 0;
		} else if (!hulkbuster() && !risingOffPet() && !overPet() && (platesMoving() || isOpen() || busy())) {
			// v0.18.11: waiting for its owner its arms are held out to the sides; they come down once the arm plates have shut
			boolean shut = !isOpen() && plateClock > 9;
			w[P_RARM_X] = shut ? 0f : -10f + breath;
			w[P_LARM_X] = shut ? 0f : -10f + breath;
			w[P_RARM_Z] = shut ? 5f : 38f;
			w[P_LARM_Z] = shut ? -5f : -38f;
		} else if (!risingOffPet() && !overPet() && (isOpen() || busy())) {
			// open back: arms eased out to the sides so the shell can part, head level
			w[P_RARM_Z] = 14f;
			w[P_LARM_Z] = -14f;
			w[P_RARM_X] = -6f + breath;
			w[P_LARM_X] = -6f + breath;
		} else if (flying() || overPet()) {
			// v0.15.15: the Iron Man flight pose. Hovering / climbing: upright, arms down and out with the palms pushing
			// at the ground, a knee bent. Cruising: leant far forward into the flight, arms straight back along the
			// body (palm repulsors trailing), legs together and straight -- blended by the horizontal speed.
			float cruise = Mth.clamp((hspeed - 0.08f) / 0.5f, 0f, 1f);
			float hover = 1f - cruise;
			float wob = Mth.sin(t * 0.25f) * 1.5f * hover;
			w[P_RARM_X] = hover * (10f + wob) + cruise * 12f;
			w[P_LARM_X] = hover * (10f - wob) + cruise * 12f;
			w[P_RARM_Z] = hover * 24f + cruise * 9f;
			w[P_LARM_Z] = -hover * 24f - cruise * 9f;
			w[P_RLEG_X] = hover * -12f + cruise * 4f;
			w[P_LLEG_X] = hover * 6f + cruise * 4f;
			w[P_RLEG_Z] = hover * 3f;
			w[P_LLEG_Z] = -hover * 3f;
			w[P_HEAD_X] = -cruise * 55f; // head up, looking where it is going
			w[P_LEAN] = cruise * 72f;
			w[P_BOB] = Mth.sin(t * 0.2f) * 0.03f * hover;
		} else {
			float sw = Mth.sin(walkPos) * walkAmt;
			w[P_RARM_X] = -sw * 38f + breath * 1.5f;
			w[P_LARM_X] = sw * 38f + breath * 1.5f;
			w[P_RARM_Z] = 3f + breath * 0.8f;
			w[P_LARM_Z] = -3f - breath * 0.8f;
			w[P_RLEG_X] = sw * 42f;
			w[P_LLEG_X] = -sw * 42f;
			w[P_LEAN] = walkAmt * 5f;
			w[P_BOB] = breath * 0.006f + Math.abs(Mth.cos(walkPos)) * walkAmt * 0.05f;
			Entity tg = targetId() >= 0 ? level().getEntity(targetId()) : null;
			if (mode == REGULAR && tg == null) { // v0.18.11 (user): at rest, arms and head down, only its light on
				resting = true;
				w[P_HEAD_X] = 24f + breath * 0.8f;
				w[P_RARM_X] = 2f + breath * 0.6f;
				w[P_LARM_X] = 2f + breath * 0.6f;
				w[P_RARM_Z] = 2.5f;
				w[P_LARM_Z] = -2.5f;
				w[P_LEAN] = 2f;
			} else {
				float still = 1f - walkAmt;
				w[P_RLEG_Z] = 5f * still; // feet apart: combat stance
				w[P_LLEG_Z] = -5f * still;
				if (tg != null) {
					Vec3 from = position().add(0, 1.4, 0);
					Vec3 to = tg.position().add(0, tg.getBbHeight() * 0.5, 0).subtract(from);
					float yawTo = (float) (Mth.atan2(to.z, to.x) * (180.0 / Math.PI)) - 90f;
					float rel = Mth.clamp(Mth.wrapDegrees(yawTo - getYRot()), -70f, 70f);
					float pitch = Mth.clamp((float) -(Mth.atan2(to.y, Math.sqrt(to.x * to.x + to.z * to.z)) * (180.0 / Math.PI)), -45f, 45f);
					w[P_HEAD_Y] = rel;
					w[P_HEAD_X] = pitch;
					w[P_RARM_X] = -90f + pitch - recoil * 24f; // palm aimed at the target, kicking up on each shot
					w[P_RARM_Y] = Mth.clamp(rel, -40f, 40f);
					w[P_RARM_Z] = 0f;
					w[P_LARM_X] = -32f + breath; // guard
					w[P_LARM_Y] = 12f;
					w[P_LARM_Z] = -10f;
					w[P_LEAN] = 4f - recoil * 3f;
				} else {
					w[P_HEAD_Y] = Mth.sin(t * 0.06f) * 65f; // scanning sweep
					w[P_HEAD_X] = 3f;
					w[P_RARM_X] += -22f;
					w[P_LARM_X] += -22f;
					w[P_RARM_Z] = 12f;
					w[P_LARM_Z] = -12f;
				}
			}
		}
		if (flourish > 0) {
			float env = Mth.sin((float) Math.PI * (FLOURISH_TICKS - flourish) / FLOURISH_TICKS);
			w[P_RARM_X] -= 50f * env;
			w[P_LARM_X] -= 50f * env;
			w[P_RARM_Z] += 22f * env;
			w[P_LARM_Z] -= 22f * env;
			w[P_HEAD_X] -= 12f * env;
			w[P_FLASH] = env;
			flourish--;
		}
		if (flinch > 0.02f) { // v0.18.11: hit: it rocks back and comes up again
			w[P_LEAN] -= 13f * flinch;
			w[P_HEAD_X] -= 16f * flinch;
			w[P_RARM_X] -= 14f * flinch;
			w[P_LARM_X] -= 14f * flinch;
			w[P_RARM_Z] += 12f * flinch;
			w[P_LARM_Z] -= 12f * flinch;
			flinch *= 0.8f;
		} else {
			flinch = 0f;
		}
		if (!posed) {
			posed = true;
			System.arraycopy(w, 0, pose, 0, POSE_CHANNELS); // first tick: start in pose, no swoop from zero
			if (stepKind() == STEP_WRAP && !hulkbuster() && level().getEntity(stepperId()) instanceof LivingEntity wearer) {
				// v0.18.11: the helmet starts where its wearer was looking and eases level
				pose[P_HEAD_X] = wearer.getXRot();
				pose[P_HEAD_Y] = Mth.clamp(Mth.wrapDegrees(wearer.yHeadRot - getYRot()), -60f, 60f);
			}
			System.arraycopy(pose, 0, poseO, 0, POSE_CHANNELS);
		}
		// v0.15.15: the walk cycle's limbs follow almost directly (a 30% ease flattened the swing to a shuffle)
		boolean striding = walkAmt > 0.05f && !flying() && !isOpen() && !busy() && powered();
		for (int i = 0; i < POSE_CHANNELS; i++) {
			boolean limb = i == P_RARM_X || i == P_LARM_X || i == P_RLEG_X || i == P_LLEG_X || i == P_BOB;
			float k = filmMove >= 0 ? Math.min(1f, 0.3f + 0.14f * filmFor) : striding && limb ? 0.75f : flinch > 0.3f ? 0.5f : resting || off() ? 0.12f : 0.3f;
			pose[i] = i == P_FLASH ? w[i] : pose[i] + (w[i] - pose[i]) * k;
		}
	}

	/** Nobody holds these limbs. */
	private void limp(float[] w, int t) {
		float swing = Mth.sin(t * 0.22f + getId());
		switch (downStage()) {
			case SentryFall.SPUTTER -> { // it grabs at the air
				w[P_RARM_X] = -30f + Mth.sin(t * 1.1f) * 26f;
				w[P_LARM_X] = -18f + Mth.sin(t * 1.3f + 2f) * 26f;
				w[P_RARM_Z] = 38f + swing * 10f;
				w[P_LARM_Z] = -34f + swing * 10f;
				w[P_RLEG_X] = Mth.sin(t * 0.9f) * 20f;
				w[P_LLEG_X] = -Mth.sin(t * 0.9f) * 20f;
				w[P_HEAD_X] = 16f + Mth.sin(t * 1.7f) * 9f;
				w[P_HEAD_Y] = Mth.sin(t * 1.2f) * 14f;
			}
			case SentryFall.FALL, SentryFall.LAND -> { // everything trails behind
				w[P_RARM_X] = -34f + Mth.sin(t * 0.5f) * 24f;
				w[P_LARM_X] = 18f + Mth.sin(t * 0.45f + 1.4f) * 28f;
				w[P_RARM_Z] = 62f;
				w[P_LARM_Z] = -54f;
				w[P_RLEG_X] = 18f + Mth.sin(t * 0.4f) * 14f;
				w[P_LLEG_X] = -16f + Mth.sin(t * 0.38f + 2f) * 14f;
				w[P_RLEG_Z] = 6f;
				w[P_LLEG_Z] = -8f;
				w[P_HEAD_X] = 20f;
				w[P_HEAD_Y] = 18f;
			}
			case SentryFall.REST, SentryFall.COME -> {
				switch (downPose()) {
					case SentryFall.BACK -> {
						w[P_RARM_Z] = 58f;
						w[P_LARM_Z] = -26f;
						w[P_RLEG_Z] = 11f;
						w[P_LLEG_Z] = -7f;
						w[P_HEAD_Y] = 38f;
					}
					case SentryFall.BACK_ARM -> { // one arm fell across its chest
						w[P_RARM_Z] = 96f;
						w[P_LARM_X] = -38f;
						w[P_LARM_Y] = 42f;
						w[P_RLEG_Z] = 3f;
						w[P_LLEG_Z] = -16f;
						w[P_HEAD_Y] = -34f;
					}
					case SentryFall.FRONT -> {
						w[P_RARM_Z] = 24f;
						w[P_LARM_Z] = -48f;
						w[P_RLEG_Z] = 5f;
						w[P_LLEG_Z] = -13f;
						w[P_HEAD_Y] = 52f;
					}
					case SentryFall.FRONT_REACH -> { // one arm stretched out past its head
						w[P_RARM_Z] = 152f;
						w[P_LARM_Z] = -18f;
						w[P_RLEG_Z] = 14f;
						w[P_LLEG_Z] = -4f;
						w[P_HEAD_Y] = -48f;
					}
					default -> { // sitting against the wall of a hole
						w[P_RARM_X] = -14f;
						w[P_LARM_X] = -8f;
						w[P_RARM_Z] = 10f;
						w[P_LARM_Z] = -12f;
						w[P_RLEG_X] = -76f;
						w[P_LLEG_X] = -82f;
						w[P_RLEG_Z] = 7f;
						w[P_LLEG_Z] = -6f;
						w[P_HEAD_X] = 40f;
						w[P_HEAD_Y] = 14f;
					}
				}
			}
			case SentryFall.HELD -> { // on its back across two arms: what is over the edge hangs
				w[P_RARM_X] = 58f + swing * 5f;
				w[P_RARM_Z] = 6f;
				w[P_LARM_X] = -24f;
				w[P_LARM_Y] = 30f;
				w[P_RLEG_X] = 26f + swing * 4f;
				w[P_LLEG_X] = 18f - swing * 4f;
				w[P_HEAD_X] = -32f + swing * 3f;
				w[P_HEAD_Y] = 10f;
			}
			default -> { // under the drones, or being stood on its platform
				w[P_RARM_X] = swing * 7f;
				w[P_LARM_X] = -swing * 7f;
				w[P_RARM_Z] = 9f;
				w[P_LARM_Z] = -9f;
				w[P_RLEG_X] = -swing * 5f;
				w[P_LLEG_X] = swing * 6f;
				w[P_HEAD_X] = downStage() == SentryFall.PLACE ? 12f : 36f;
			}
		}
	}

	/** Client: pose channel {@code i} at {@code partialTick}. */
	public float pose(int i, float partialTick) {
		return Mth.lerp(partialTick, poseO[i], pose[i]);
	}

	/** Client: the back's opening, 0 (shut) .. 1 (open), eased. */
	public float openProgress(float partialTick) {
		float t = Mth.lerp(partialTick, openAnimO, openAnim);
		return t * t * (3f - 2f * t);
	}

	// ------------------------------------------------------------------ save / load

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
		if (tag.hasUUID("Owner")) {
			ownerId = tag.getUUID("Owner");
			getEntityData().set(OWNER, Optional.of(ownerId));
		}
		suitId = tag.getString("Suit");
		for (int i = 0; i < 4; i++) {
			String key = "Piece" + i;
			setStack(i, tag.contains(key) ? ItemStack.parseOptional(registryAccess(), tag.getCompound(key)) : ItemStack.EMPTY);
		}
		setEnergy(tag.getFloat("Energy"));
		reactor = tag.contains("Reactor") ? tag.getFloat("Reactor") : -1f; // v0.16.7 (user)
		if (realCharge()) { // v0.18.11: the real charge, and whether it was dark
			asleep = tag.getBoolean("Asleep");
			setEnergy(reactorCharge());
		}
		// v0.17.7: saved against a different max (or before the max was saved) = rescaled proportionally
		setIntegrity(tag.contains("Integrity") ? IronManEnergy.rescale(suitId(), tag.getFloat("Integrity"), tag.contains("IntegrityMax") ? tag.getFloat("IntegrityMax") : null) : IronManEnergy.maxIntegrity(suitId()));
		setMode(known(tag.getInt("Mode")));
		setOff(tag.getBoolean("Off")); // v0.18.11
		getEntityData().set(CLOAK, !tag.getBoolean("Uncloaked")); // v0.18.11
		setOpen(tag.getBoolean("Open"));
		getEntityData().set(BACK, tag.getBoolean("OpenBack")); // v0.18.11
		crated = tag.getBoolean("Crated");
		if (tag.contains("StrikeHomeY")) { // v0.18.11: saved in the middle of an Airstrike: back where it stood
			setPos(tag.getDouble("StrikeHomeX"), tag.getDouble("StrikeHomeY"), tag.getDouble("StrikeHomeZ"));
		}
		post = tag.contains("PostY") ? new Vec3(tag.getDouble("PostX"), tag.getDouble("PostY"), tag.getDouble("PostZ")) : null; // v0.18.11
		returning = post != null && tag.getBoolean("Returning");
		int wreckLeft = tag.getInt("WreckTicks"); // v0.16.7 (user)
		wreckUntil = wreckLeft > 0 ? level().getGameTime() + wreckLeft : 0L;
		getEntityData().set(WRECKED, wreckLeft > 0 || tag.getBoolean("Wrecked"));
		lightPos = tag.contains("Light") ? BlockPos.of(tag.getLong("Light")) : null;
		setPhase(PHASE_IDLE);
		settling = tag.getBoolean("Settling"); // v0.18.11
		duty = tag.contains("Duty") ? SentryDuty.load(tag.getCompound("Duty")) : null; // v0.18.11
		if (returning && !sentSomewhere()) { // saved under an order: here will do
			returning = false;
			post = null;
			settling = true;
		}
		fromDock = tag.contains("FromDock") ? BlockPos.of(tag.getLong("FromDock")) : null;
		if (tag.contains("HomeDock")) {
			// v0.15.15: saved mid send-home -- carry on flying home
			homeDock = BlockPos.of(tag.getLong("HomeDock"));
			homeWhole = tag.getBoolean("HomeWhole"); // v0.18.11
			setOpen(false);
			setPhase(PHASE_HOME);
		}
		if (tag.contains("LendHomeY")) { // v0.18.11: saved while a squad mate or a dog had it
			lendHome = new Vec3(tag.getDouble("LendHomeX"), tag.getDouble("LendHomeY"), tag.getDouble("LendHomeZ"));
			lendHomeYaw = tag.getFloat("LendHomeYaw");
			lentSince = tag.getLong("LentSince");
			fromWorn = tag.getBoolean("LendFromWorn");
			guestDuty = tag.contains("LendGuest") ? SentryDuty.load(tag.getCompound("LendGuest")) : null; // v0.18.12
			setOpen(false);
			if (tag.hasUUID("LendPet")) { // still on the dog
				lentTo = tag.getUUID("LendPet");
				pet = new SentryPet(this, lentTo);
				getEntityData().set(BUSY, true);
				setNoGravity(true);
				noPhysics = true;
				lendStage(LEND_WORN);
			} else {
				lendStage(LEND_BACK);
			}
		}
		if (tag.contains("Fall")) { // v0.18.11 (user): down at a House Party, or on its way home from there
			fall = SentryFall.load(this, tag.getCompound("Fall"));
			setPhase(PHASE_DOWN);
			noPhysics = fall.stage() != SentryFall.FALL;
			fallChanged();
		} else {
			fall = null;
			getEntityData().set(DOWN, 0);
		}
		if (phase == PHASE_IDLE && isNoGravity() && mode() == REGULAR && !hulkbuster() && duty == null && !returning && fromDock == null) {
			settling = true; // v0.18.11: saved in flight to its owner or closing round them: it comes down instead of drifting off
			setDeltaMovement(Vec3.ZERO);
		}
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
		if (ownerId != null) {
			tag.putUUID("Owner", ownerId);
		}
		tag.putString("Suit", suitId());
		for (int i = 0; i < 4; i++) {
			if (!stacks[i].isEmpty()) {
				tag.put("Piece" + i, stacks[i].save(registryAccess()));
			}
		}
		tag.putFloat("Energy", energy);
		if (asleep) {
			tag.putBoolean("Asleep", true); // v0.18.11 Era III
		}
		if (off()) {
			tag.putBoolean("Off", true); // v0.18.11
		}
		if (canCloak() && !cloakOn()) {
			tag.putBoolean("Uncloaked", true); // v0.18.11
		}
		if (reactor >= 0f) {
			tag.putFloat("Reactor", reactor); // v0.16.7 (user) Era II
		}
		tag.putFloat("Integrity", integrity);
		tag.putFloat("IntegrityMax", IronManEnergy.maxIntegrity(suitId())); // v0.17.7
		tag.putInt("Mode", prevMode >= 0 ? prevMode : mode()); // v0.15.15: an auto-defend saves the mode it came from
		tag.putBoolean("Open", isOpen());
		tag.putBoolean("OpenBack", isOpen() && back());
		tag.putBoolean("Crated", crated);
		if (duty != null) {
			tag.put("Duty", duty.save()); // v0.18.11
		}
		if (fall != null) {
			tag.put("Fall", fall.save()); // v0.18.11
		}
		if (strikeHome != null) {
			tag.putDouble("StrikeHomeX", strikeHome.x);
			tag.putDouble("StrikeHomeY", strikeHome.y);
			tag.putDouble("StrikeHomeZ", strikeHome.z);
		}
		tag.putBoolean("Returning", returning || command != null && mode() == REGULAR); // v0.18.11: an order never outlives the session
		if (post != null) { // v0.18.11
			tag.putDouble("PostX", post.x);
			tag.putDouble("PostY", post.y);
			tag.putDouble("PostZ", post.z);
		}
		if (wrecked() && !hulkbuster()) {
			tag.putBoolean("Wrecked", true); // v0.18.11
		}
		if (wreckUntil > 0L) {
			tag.putInt("WreckTicks", Math.max(1, wreckTicksLeft())); // v0.16.7 (user)
		}
		if (settling || phase == PHASE_CROSS || phase == PHASE_ARRIVE && fromAfar) {
			tag.putBoolean("Settling", true); // v0.18.11: saved on its way through dimensions: it comes down where it is
		}
		if (fromDock != null) {
			tag.putLong("FromDock", fromDock.asLong()); // v0.18.11: its order isn't saved, so it goes home when it is loaded again
		}
		if (homeDock != null) {
			tag.putLong("HomeDock", homeDock.asLong());
			tag.putBoolean("HomeWhole", homeWhole);
		}
		if (phase == PHASE_LEND && lendHome != null) { // v0.18.11
			tag.putDouble("LendHomeX", lendHome.x);
			tag.putDouble("LendHomeY", lendHome.y);
			tag.putDouble("LendHomeZ", lendHome.z);
			tag.putFloat("LendHomeYaw", lendHomeYaw);
			tag.putLong("LentSince", lentSince);
			tag.putBoolean("LendFromWorn", fromWorn);
			if (guestDuty != null) {
				tag.put("LendGuest", guestDuty.save());
			}
			if (pet != null && (lendStage == LEND_CLOSE || lendStage == LEND_WORN)) {
				tag.putUUID("LendPet", pet.id);
			}
		}
		if (lightPos != null) {
			tag.putLong("Light", lightPos.asLong());
		}
	}
}
