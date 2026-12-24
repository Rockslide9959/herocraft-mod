package com.projecthero.mod.antman;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.antman.data.AntManState;
import com.projecthero.mod.antman.entity.AntEntity;
import com.projecthero.mod.antman.item.PymParticlesItem;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.hero.PowerClass;
import com.projecthero.mod.hero.ReleaseGate;
import com.projecthero.mod.hero.power.PowerToggles;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.joml.Vector3f;

/**
 * v0.18.11 Ant-Man: the single server-side API ({@link AntManState} changes only here and in {@link AntManAbilities}). See
 * {@code docs/ANT_MAN_DESIGN.md}.
 *
 * <h2>A Secondary power from a suit</h2>
 * Wearing Hank Pym's or Scott Lang's suit in the chestplate slot gives the kit on top of any Primary (or none), the Falcon's terms:
 * while it is on ({@link #ownsKeys}) the kit owns R / G / Z / X / C / V ahead of every Primary, <b>H and N are the suit's</b>
 * (round 10, the user assigned them: H shrinks the suit into its miniature, N the helmet; V is the size), so the power selector waits until the suit comes off; the
 * Primary's passives keep running and its keys come back the moment the suit comes off. Power Armour comes first. Held back from
 * public builds ({@link ReleaseGate#ANT_MAN}): there the suit is an ordinary chestplate.
 *
 * <h2>Size</h2>
 * Vanilla {@code SCALE} (hitbox, camera, eye height), eased geometrically over {@link AntManConfig#RESIZE_TICKS} from wherever he
 * was: tiny 0.10, Giant-Man 3x (Hank) or 5x (Scott). Tiny: slower walk (still ~7 body lengths a second), lower jump and reach, no
 * fall damage, 40% of mob hits and arrows miss. Giant: +16 health, Resistance I, slower, big step, long reach, footfalls shake the
 * ground, and it burns Blue. Red pays for shrinking, Blue for growing; vials in the inventory top the tanks up by themselves.
 */
public final class AntMan {
	public static final String KEY = "ant_man";
	public static final PowerClass POWER_CLASS = PowerClass.SECONDARY;

	private static final ResourceLocation SCALE_ID = PowerToggles.id("antman_scale");
	private static final ResourceLocation SPEED_ID = PowerToggles.id("antman_speed");
	private static final ResourceLocation JUMP_ID = PowerToggles.id("antman_jump");
	private static final ResourceLocation REACH_ID = PowerToggles.id("antman_reach");
	private static final ResourceLocation BLOCK_REACH_ID = PowerToggles.id("antman_block_reach");
	private static final ResourceLocation STEP_ID = PowerToggles.id("antman_step");
	private static final ResourceLocation HEALTH_ID = PowerToggles.id("antman_health");

	public static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(1f, 0.18f, 0.22f), 0.8f);
	public static final DustParticleOptions BLUE = new DustParticleOptions(new Vector3f(0.3f, 0.55f, 1f), 0.8f);
	public static final DustParticleOptions SILVER = new DustParticleOptions(new Vector3f(0.78f, 0.85f, 0.95f), 1.0f);

	private static final Map<UUID, Long> LAST_MESSAGE = new ConcurrentHashMap<>();
	private static final Map<UUID, Long> LAST_STEP = new ConcurrentHashMap<>();

	private AntMan() {
	}

	public static void clearSessionState() {
		LAST_MESSAGE.clear();
		LAST_STEP.clear();
		AntManAbilities.clearSessionState();
	}

	// ---------------------------------------------------------------- state

	public static AntManState state(ServerPlayer player) {
		return player.getAttachedOrCreate(ModAttachments.ANTMAN_STATE);
	}

	static void save(ServerPlayer player, AntManState state) {
		player.setAttached(ModAttachments.ANTMAN_STATE, state);
	}

	public static AntManState peek(Player player) {
		return player.getAttachedOrElse(ModAttachments.ANTMAN_STATE, null);
	}

	public static boolean hasPower(Player player) {
		AntManState s = peek(player);
		return s != null && s.hasPower;
	}

	/** The suit owns R / G / Z / X / C / V and H / N: it is on and live, and Power Armour isn't running. Client-safe. */
	public static boolean ownsKeys(Player player) {
		AntManState s = peek(player);
		return s != null && s.hasPower && s.anim != AntManState.ANIM_SUIT_OFF && !com.projecthero.mod.powerarmour.PowerArmour.ownsKeys(player);
	}

	/** H is the suit's: the full set is on (packing it away), or it is going on / coming off. Client-safe. */
	public static boolean ownsH(Player player) {
		if (com.projecthero.mod.powerarmour.PowerArmour.ownsKeys(player) || AntManItems.HANK_SUIT == null) {
			return false;
		}
		AntManState s = peek(player);
		return AntManItems.suitWorn(player) != AntManState.SUIT_NONE || (s != null && s.anim == AntManState.ANIM_SUIT_OFF);
	}

	public static int size(Player player) {
		AntManState s = peek(player);
		return s == null || !s.hasPower ? AntManState.SIZE_NORMAL : s.size;
	}

	public static boolean tiny(Player player) {
		return size(player) == AntManState.SIZE_TINY;
	}

	public static boolean giant(Player player) {
		return size(player) == AntManState.SIZE_GIANT;
	}

	public static boolean scott(Player player) {
		AntManState s = peek(player);
		return s != null && s.suit == AntManState.SUIT_SCOTT;
	}

	/** The scale a size means in this suit. */
	public static float scaleOf(int size, int suit) {
		return switch (size) {
			case AntManState.SIZE_TINY -> (float) AntManConfig.TINY_SCALE;
			case AntManState.SIZE_GIANT -> (float) (suit == AntManState.SUIT_SCOTT ? AntManConfig.GIANT_SCALE_SCOTT : AntManConfig.GIANT_SCALE_HANK);
			default -> 1f;
		};
	}

	/** Where the eased scale is at {@code time} (game ticks, fractional on the client). Client-safe. */
	public static float scaleAt(AntManState s, double time) {
		float to = scaleOf(s.size, s.suit);
		float from = s.fromScale <= 0f ? 1f : s.fromScale;
		double t = Math.max(0.0, Math.min(1.0, (time - s.sizeStart) / AntManConfig.RESIZE_TICKS));
		return t >= 1.0 ? to : (float) (from * Math.pow(to / from, t));
	}

	/** The size is still easing. Client-safe. */
	public static boolean resizing(AntManState s, double time) {
		return time - s.sizeStart < AntManConfig.RESIZE_TICKS;
	}

	public static int cooldownRemaining(Player player, String id) {
		AntManState s = peek(player);
		if (s == null) {
			return 0;
		}
		Long ready = s.abilityReadyAt.get(id);
		return ready == null ? 0 : (int) Math.max(0L, ready - player.level().getGameTime());
	}

	static void say(ServerPlayer player, String key, ChatFormatting colour, Object... args) {
		long now = player.level().getGameTime();
		Long last = LAST_MESSAGE.get(player.getUUID());
		if (last != null && now - last < 10 && now >= last) {
			return;
		}
		LAST_MESSAGE.put(player.getUUID(), now);
		player.displayClientMessage(Component.translatable(key, args).withStyle(colour), true);
	}

	// ---------------------------------------------------------------- tanks

	/** Spends Red ({@code red}) or Blue; false (nothing spent, a message) if the tank is short. */
	public static boolean spend(ServerPlayer player, boolean red, float cost) {
		if (cost <= 0f || player.getAbilities().instabuild) {
			return true;
		}
		AntManState s = state(player);
		float have = red ? s.red : s.blue;
		if (have + 1.0e-3f < cost) {
			say(player, red ? "message.projecthero.antman.no_red" : "message.projecthero.antman.no_blue", ChatFormatting.GRAY);
			return false;
		}
		AntManState n = s.copy();
		if (red) {
			n.red = Math.max(0f, have - cost);
		} else {
			n.blue = Math.max(0f, have - cost);
		}
		save(player, n);
		return true;
	}

	public static void setTanks(ServerPlayer player, float red, float blue) {
		AntManState n = state(player).copy();
		n.red = Math.max(0f, Math.min(AntManConfig.TANK_MAX, red));
		n.blue = Math.max(0f, Math.min(AntManConfig.TANK_MAX, blue));
		save(player, n);
	}

	/** A vial in the inventory tops a low tank up. */
	private static void refill(ServerPlayer player) {
		AntManState s = state(player);
		boolean needRed = s.red <= AntManConfig.REFILL_AT, needBlue = s.blue <= AntManConfig.REFILL_AT;
		if (!needRed && !needBlue) {
			return;
		}
		var inv = player.getInventory();
		AntManState n = null;
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack st = inv.getItem(i);
			if (st.getItem() instanceof PymParticlesItem vial && (vial.red() ? needRed : needBlue)) {
				st.shrink(1);
				if (n == null) {
					n = s.copy();
				}
				if (vial.red()) {
					n.red = Math.min(AntManConfig.TANK_MAX, n.red + AntManConfig.VIAL_CHARGE);
					needRed = false;
				} else {
					n.blue = Math.min(AntManConfig.TANK_MAX, n.blue + AntManConfig.VIAL_CHARGE);
					needBlue = false;
				}
				player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BOTTLE_EMPTY, SoundSource.PLAYERS, 0.6f, 1.4f);
				if (!needRed && !needBlue) {
					break;
				}
			}
		}
		if (n != null) {
			save(player, n);
		}
	}

	// ---------------------------------------------------------------- grant / revoke

	public static boolean grant(ServerPlayer player, int suit) {
		return grant(player, suit, false);
	}

	/**
	 * The power comes on. {@code suitUp}: the miniature's suit-up just finished, so the helmet closes over his head now as its last
	 * step (user: "when the suitup animation is put on then the helmet should get put on aswell"); otherwise (piece by piece) the
	 * helmet he put on is simply on.
	 */
	public static boolean grant(ServerPlayer player, int suit, boolean suitUp) {
		AntManState s = state(player);
		if (s.hasPower) {
			return false;
		}
		AntManState n = s.copy();
		n.hasPower = true;
		n.blocked = false;
		n.suit = suit;
		n.size = AntManState.SIZE_NORMAL;
		n.fromScale = 1f;
		// well in the past: the client's clock runs a tick behind, and "still resizing" there left an afterimage as the power came on
		n.sizeStart = player.level().getGameTime() - AntManConfig.RESIZE_TICKS - 20;
		// the suit-up ends with the helmet closing; piece by piece it is just on. N folds it away.
		n.helmetOn = true;
		n.helmetStart = suitUp ? player.level().getGameTime() : n.sizeStart - AntManConfig.HELMET_TICKS;
		n.abilityReadyAt.remove(HELMET_FAST);
		boolean first = !n.introduced;
		n.introduced = true;
		save(player, n);
		player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(
				Component.translatable("message.projecthero.antman.title").withStyle(ChatFormatting.RED, ChatFormatting.BOLD)));
		player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(
				Component.translatable(suit == AntManState.SUIT_SCOTT ? "message.projecthero.antman.subtitle_scott" : "message.projecthero.antman.subtitle_hank")
						.withStyle(ChatFormatting.GRAY)));
		if (first) {
			player.displayClientMessage(Component.translatable("message.projecthero.antman.acquired").withStyle(ChatFormatting.RED, ChatFormatting.BOLD), false);
			player.displayClientMessage(Component.translatable("message.projecthero.antman.acquired_hint").withStyle(ChatFormatting.GRAY), false);
		}
		return true;
	}

	/** The suit came off (or Power Armour took over, or the gate shut): full size at once, ants home, the kit off. */
	public static void revoke(ServerPlayer player, boolean stillWorn) {
		AntManAbilities.clear(player);
		for (AntEntity a : AntEntity.summonsOf(player, 64)) {
			a.vanish();
		}
		if (player.isPassenger() && player.getVehicle() instanceof AntEntity) {
			player.stopRiding();
		}
		AntManState n = state(player).copy();
		n.hasPower = false;
		n.blocked = stillWorn && n.blocked;
		n.size = AntManState.SIZE_NORMAL;
		n.fromScale = 1f;
		n.trailUntil = 0L;
		if (n.anim != AntManState.ANIM_SUIT_OFF) {
			n.anim = AntManState.ANIM_NONE;
		}
		save(player, n);
		clearStats(player);
		forget(player.getUUID());
	}

	private static void forget(UUID id) {
		LAST_MESSAGE.remove(id);
		LAST_STEP.remove(id);
		AntManAbilities.forget(id);
	}

	// ---------------------------------------------------------------- size

	/** V (v0.18.11 round 10; was H): shrink, or back to full size. */
	public static void toggleTiny(ServerPlayer player) {
		int s = size(player);
		if (s == AntManState.SIZE_TINY) {
			setSize(player, AntManState.SIZE_NORMAL);
		} else if (s == AntManState.SIZE_GIANT) {
			setSize(player, AntManState.SIZE_NORMAL);
		} else if (spend(player, true, AntManConfig.shrinkCost(state(player).suit))) {
			setSize(player, AntManState.SIZE_TINY);
		}
	}

	/** Shift+V (v0.18.11 round 10; was Shift+H): Giant-Man, or back to full size. */
	public static void toggleGiant(ServerPlayer player) {
		int s = size(player);
		if (s == AntManState.SIZE_GIANT) {
			setSize(player, AntManState.SIZE_NORMAL);
			return;
		}
		float scale = scaleOf(AntManState.SIZE_GIANT, state(player).suit);
		if (!fits(player, scale)) {
			say(player, "message.projecthero.antman.no_room", ChatFormatting.GRAY);
			return;
		}
		if (spend(player, false, AntManConfig.growCost(state(player).suit))) {
			setSize(player, AntManState.SIZE_GIANT);
		}
	}

	/** Changes size (eased from wherever he is now), with the burst of dust and the whoomp. Free: callers pay. */
	public static void setSize(ServerPlayer player, int size) {
		AntManState s = state(player);
		if (!s.hasPower || s.size == size) {
			return;
		}
		long now = player.level().getGameTime();
		if (!helmetShut(s, now) && setHelmet(player, true, true)) {
			// a move that changes his size for a moment (Pym Leap, Shrink Strike, Giant Fist, ...): the helmet snaps shut in 4 ticks
			s = state(player);
		}
		float cur = scaleAt(s, now);
		AntManState n = s.copy();
		n.fromScale = cur;
		n.size = size;
		n.sizeStart = now;
		n.trailUntil = Math.max(n.trailUntil, now + AntManConfig.RESIZE_TICKS + 2);
		save(player, n);
		if (player.isPassenger() && player.getVehicle() instanceof AntEntity && size != AntManState.SIZE_TINY) {
			player.stopRiding();
		}
		applyStats(player, size, n.suit);
		// v0.18.11 (user: "remove the particles aswell only keep the afterimages"): no particles, no wind; the films' own sound
		float to = scaleOf(size, n.suit);
		boolean growing = to > cur;
		AntManSounds.play(player, growing, size == AntManState.SIZE_GIANT || s.size == AntManState.SIZE_GIANT);
	}

	/** Back to full size at once (no ease): Power Armour, the suit off, death. */
	public static void clearStats(ServerPlayer player) {
		PowerToggles.clearModifier(player, Attributes.SCALE, SCALE_ID);
		PowerToggles.clearModifier(player, Attributes.MOVEMENT_SPEED, SPEED_ID);
		PowerToggles.clearModifier(player, Attributes.JUMP_STRENGTH, JUMP_ID);
		PowerToggles.clearModifier(player, Attributes.ENTITY_INTERACTION_RANGE, REACH_ID);
		PowerToggles.clearModifier(player, Attributes.BLOCK_INTERACTION_RANGE, BLOCK_REACH_ID);
		PowerToggles.clearModifier(player, Attributes.STEP_HEIGHT, STEP_ID);
		PowerToggles.clearModifier(player, Attributes.MAX_HEALTH, HEALTH_ID);
		if (player.getHealth() > player.getMaxHealth()) {
			player.setHealth(player.getMaxHealth());
		}
	}

	private static void applyStats(ServerPlayer player, int size, int suit) {
		double speed = 0, jump = 0, reach = 0, blockReach = 0, step = 0, health = 0;
		if (size == AntManState.SIZE_TINY) {
			speed = AntManConfig.TINY_SPEED;
			jump = AntManConfig.TINY_JUMP;
			reach = AntManConfig.TINY_REACH;
			blockReach = AntManConfig.TINY_BLOCK_REACH;
		} else if (size == AntManState.SIZE_GIANT) {
			double scale = scaleOf(size, suit);
			speed = AntManConfig.GIANT_SPEED;
			jump = Math.sqrt(scale) - 1.0;
			// he looks down from his eyes at his height: reach about his height to touch what is at his feet
			reach = scale * 1.8 * 1.1 - 3.0;
			blockReach = scale * 1.8 - 3.5;
			step = AntManConfig.GIANT_STEP_PER_SCALE * scale - 0.6;
			health = AntManConfig.GIANT_HEALTH;
		}
		mod(player, Attributes.MOVEMENT_SPEED, SPEED_ID, speed, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
		mod(player, Attributes.JUMP_STRENGTH, JUMP_ID, jump, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
		mod(player, Attributes.ENTITY_INTERACTION_RANGE, REACH_ID, reach, AttributeModifier.Operation.ADD_VALUE);
		mod(player, Attributes.BLOCK_INTERACTION_RANGE, BLOCK_REACH_ID, blockReach, AttributeModifier.Operation.ADD_VALUE);
		mod(player, Attributes.STEP_HEIGHT, STEP_ID, step, AttributeModifier.Operation.ADD_VALUE);
		mod(player, Attributes.MAX_HEALTH, HEALTH_ID, health, AttributeModifier.Operation.ADD_VALUE);
		if (player.getHealth() > player.getMaxHealth()) {
			player.setHealth(player.getMaxHealth());
		}
	}

	private static void mod(ServerPlayer p, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attr, ResourceLocation id, double v,
			AttributeModifier.Operation op) {
		if (Math.abs(v) < 1.0e-6) {
			PowerToggles.clearModifier(p, attr, id);
		} else {
			PowerToggles.modifier(p, attr, id, v, op);
		}
	}

	private static void writeScale(ServerPlayer player, float scale) {
		var inst = player.getAttribute(Attributes.SCALE);
		AttributeModifier m = inst == null ? null : inst.getModifier(SCALE_ID);
		double cur = m == null ? 1.0 : 1.0 + m.amount();
		if (Math.abs(cur - scale) < 1.0e-4) {
			return;
		}
		mod(player, Attributes.SCALE, SCALE_ID, scale - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
	}

	/** Room to grow to {@code scale} where he stands. */
	public static boolean fits(ServerPlayer player, float scale) {
		AABB base = player.getBoundingBox();
		double cur = player.getScale();
		double k = scale / Math.max(0.01, cur);
		Vec3 c = base.getCenter();
		double hw = base.getXsize() / 2 * k * 0.9;
		AABB grown = new AABB(c.x - hw, base.minY + 0.05, c.z - hw, c.x + hw, base.minY + base.getYsize() * k, c.z + hw);
		return player.level().noCollision(player, grown);
	}

	// ---------------------------------------------------------------- helmet

	/** N: the helmet folds back into the collar, or comes back over the head. */
	/** A quick snap-shut (the moves that change size for a moment): its length is in the ability map under this key's value. */
	public static final String HELMET_FAST = "helmet_fast";

	/** How long the helmet's current fold takes: the full 16 ticks, or a 4-tick snap. Client-safe. */
	public static int helmetTicks(AntManState s) {
		Long fast = s.abilityReadyAt.get(HELMET_FAST);
		return fast != null && fast == s.helmetStart ? AntManConfig.HELMET_SNAP_TICKS : AntManConfig.HELMET_TICKS;
	}

	/** The helmet is all the way on (not opening, closing or off). */
	public static boolean helmetShut(AntManState s, long now) {
		return s.helmetOn && now - s.helmetStart >= helmetTicks(s);
	}

	/** N (user: "dont let the player ... take off the helmet" while shrunken). */
	public static void toggleHelmet(ServerPlayer player) {
		AntManState s = state(player);
		if (AntManLock.active(player)) {
			say(player, "message.projecthero.antman.grow_back_first", ChatFormatting.GRAY);
			return;
		}
		setHelmet(player, !s.helmetOn, false);
	}

	/** Opens or closes the helmet ({@code snap}: in 4 ticks). False if it is already moving. */
	public static boolean setHelmet(ServerPlayer player, boolean on, boolean snap) {
		AntManState s = state(player);
		long now = player.level().getGameTime();
		if (now - s.helmetStart < helmetTicks(s)) {
			return false; // let it finish
		}
		if (s.helmetOn == on) {
			return true;
		}
		AntManState n = s.copy();
		n.helmetOn = on;
		n.helmetStart = now;
		if (snap) {
			n.abilityReadyAt.put(HELMET_FAST, now);
		} else {
			n.abilityReadyAt.remove(HELMET_FAST);
		}
		save(player, n);
		helmetSound(player, n.helmetOn, 0, helmetTicks(n));
		return true;
	}

	/**
	 * Helmet v2: a sound for each stage as it starts (heard by everyone near). Opening: the seam's click, the jaw's servo, the top's
	 * servo, the collar's lock. Closing (the reverse): the top's servo, the jaw's servo, the seam's click shut, the lock.
	 */
	static void helmetSound(ServerPlayer player, boolean closing, int tick, int length) {
		int top = closing ? 0 : Math.round(0.45f * length);
		int jaw = closing ? Math.round(0.4f * length) : Math.round(0.12f * length);
		int seam = closing ? Math.round(0.8f * length) : 0;
		int lock = length - 1;
		if (length < AntManConfig.HELMET_TICKS) {
			// the snap: one click and the lock
			if (tick == 0) {
				player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(), SoundEvents.PISTON_CONTRACT, SoundSource.PLAYERS, 0.3f, 2f);
			}
			if (tick == lock) {
				player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(), SoundEvents.LEVER_CLICK, SoundSource.PLAYERS, 0.4f, 1.4f);
			}
			return;
		}
		var level = player.level();
		double x = player.getX(), y = player.getEyeY(), z = player.getZ();
		if (tick == seam) {
			level.playSound(null, x, y, z, SoundEvents.LEVER_CLICK, SoundSource.PLAYERS, 0.45f, closing ? 1.5f : 1.9f);
			level.playSound(null, x, y, z, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.PLAYERS, 0.25f, 1.9f);
		}
		if (tick == jaw) {
			level.playSound(null, x, y, z, SoundEvents.PISTON_EXTEND, SoundSource.PLAYERS, 0.28f, closing ? 1.75f : 1.95f);
		}
		if (tick == top) {
			level.playSound(null, x, y, z, SoundEvents.PISTON_CONTRACT, SoundSource.PLAYERS, 0.3f, closing ? 1.6f : 1.8f);
		}
		if (tick == lock) {
			level.playSound(null, x, y, z, SoundEvents.LEVER_CLICK, SoundSource.PLAYERS, 0.4f, 1.3f);
			level.playSound(null, x, y, z, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.PLAYERS, 0.3f, closing ? 1.4f : 1.7f);
		}
	}

	/** How far the helmet is folded away: 0 on the head, 1 in the collar. Client-safe. */
	public static float helmetFold(AntManState s, double time) {
		double t = Math.max(0.0, Math.min(1.0, (time - s.helmetStart) / helmetTicks(s)));
		return (float) (s.helmetOn ? 1.0 - t : t);
	}

	// ---------------------------------------------------------------- tick

	public static void tick(ServerPlayer player) {
		AntManState s = player.getAttachedOrElse(ModAttachments.ANTMAN_STATE, null);
		int worn = AntManItems.HANK_SUIT == null ? AntManState.SUIT_NONE : AntManItems.suitWorn(player);
		if (s == null) {
			if (worn == AntManState.SUIT_NONE || player.isSpectator()) {
				return;
			}
			s = state(player);
		}
		long helm = player.level().getGameTime() - s.helmetStart;
		if (helm > 0 && helm < helmetTicks(s) && s.hasPower) {
			helmetSound(player, s.helmetOn, (int) helm, helmetTicks(s));
		}
		if (s.anim == AntManState.ANIM_SUIT_OFF && player.level().getGameTime() == s.animStart
				&& player.level().getGameTime() - s.helmetStart == helmetTicks(s)) {
			AntManSuitUp.packSounds(player); // the helmet opened first; now the suit shrinks away
		}
		if (s.hasPower && s.size == AntManState.SIZE_TINY && AntManItems.suitWorn(player) == AntManState.SUIT_NONE) {
			setSize(player, AntManState.SIZE_NORMAL); // never stuck tiny without the suit (it went another way: death, /clear)
		}
		AntManAbilities.tickHelmetQueue(player);
		boolean packed = false;
		if (s.anim == AntManState.ANIM_SUIT_OFF && player.level().getGameTime() - s.animStart >= AntManConfig.SUIT_OFF_TICKS) {
			// v0.18.11 round 10: H's pack-away ended: the worn pieces become the miniature
			AntManSuitUp.commitPack(player);
			worn = AntManItems.suitWorn(player);
			s = state(player);
			packed = true;
		}
		if (worn == AntManState.SUIT_NONE || ReleaseGate.hidesFeature(ReleaseGate.ANT_MAN)) {
			if (s.anim == AntManState.ANIM_SUIT_ON) {
				AntManSuitUp.stop(player);
				s = state(player);
			}
			if (s.hasPower) {
				revoke(player, false);
				if (worn == AntManState.SUIT_NONE && !packed) {
					say(player, "message.projecthero.antman.suit_off", ChatFormatting.GRAY);
				}
			} else if (s.blocked && worn == AntManState.SUIT_NONE) {
				AntManState n = s.copy();
				n.blocked = false;
				save(player, n);
			}
			return;
		}
		if (com.projecthero.mod.powerarmour.PowerArmour.ownsKeys(player)) {
			if (s.hasPower) {
				revoke(player, true);
			}
			return;
		}
		if (!s.hasPower) {
			if (!s.blocked && player.isAlive() && !player.isSpectator()) {
				// user: "when putting on the armour 1 piece at a time like normal armour dont do the suitup animation": the suit-up
				// is the miniature's (right-click); a set completed piece by piece just switches the power on
				if (s.anim == AntManState.ANIM_SUIT_ON) {
					if (player.level().getGameTime() - s.animStart >= AntManConfig.SUIT_ON_TICKS) {
						AntManSuitUp.stop(player);
						grant(player, worn, true);
					}
				} else if (s.anim != AntManState.ANIM_SUIT_OFF) {
					grant(player, worn, false);
				}
			}
			return;
		}
		if (s.suit != worn) {
			AntManState n = s.copy();
			n.suit = worn;
			save(player, n);
			applyStats(player, n.size, worn);
			s = n;
		}
		long now = player.level().getGameTime();
		writeScale(player, scaleAt(s, now) * AntManAbilities.scaleBoost(player, now));
		if (s.size == AntManState.SIZE_GIANT) {
			// Hank: 1 Blue every 2 s; Scott: 1 every 3 s (the Size Surge burns faster from those)
			int every = s.suit == AntManState.SUIT_SCOTT ? 60 : 40;
			float rate = s.suit == AntManState.SUIT_SCOTT ? AntManConfig.SCOTT_GIANT_UPKEEP_PER_SECOND : AntManConfig.GIANT_UPKEEP_PER_SECOND;
			if (now % every == 0 && !spend(player, false, rate * (every / 20f)
					* (AntManAbilities.surging(player) ? AntManConfig.SURGE_BURN : 1f))) {
				setSize(player, AntManState.SIZE_NORMAL);
			}
			if (now % 30 == 0) {
				player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 50, 0, false, false, true));
			}
			footsteps(player, now);
		}
		if (s.size != AntManState.SIZE_NORMAL) {
			player.resetFallDistance();
		}
		if (now % 20 == 0) {
			refill(player);
		}
		AntManAbilities.tick(player);
	}

	/** Giant-Man's footfalls: a puff of dust and a thud each stride, heavier for Scott. */
	private static void footsteps(ServerPlayer player, long now) {
		if (!player.onGround()) {
			return;
		}
		Vec3 v = player.position();
		double moved = Math.hypot(player.getX() - player.xo, player.getZ() - player.zo);
		if (moved < 0.04) {
			return;
		}
		Long last = LAST_STEP.get(player.getUUID());
		if (last != null && now - last < 12) {
			return;
		}
		LAST_STEP.put(player.getUUID(), now);
		ServerLevel level = player.serverLevel();
		BlockState under = level.getBlockState(player.blockPosition().below());
		float scale = player.getScale();
		if (!under.isAir()) {
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, under), v.x, v.y + 0.1, v.z, (int) (10 * Math.min(scale, 4f)), 0.35 * scale, 0.05, 0.35 * scale, 0.1);
		}
		level.playSound(null, v.x, v.y, v.z, SoundEvents.RAVAGER_STEP, SoundSource.PLAYERS, 0.6f + 0.1f * scale, 0.5f);
	}

	// ---------------------------------------------------------------- lifecycle

	public static void onPlayerJoin(ServerPlayer player) {
		AntManState s = player.getAttachedOrElse(ModAttachments.ANTMAN_STATE, null);
		if (s == null) {
			return;
		}
		AntManState n = s.copy();
		n.trailUntil = 0L;
		n.abilityReadyAt.entrySet().removeIf(e -> e.getValue() > player.level().getGameTime() + 2400L);
		save(player, n);
		if (n.hasPower) {
			applyStats(player, n.size, n.suit);
		} else {
			clearStats(player);
		}
	}

	/** Death / logout / dimension change: moves and summons end; on death he comes back full size. */
	public static void clearTransient(ServerPlayer player, boolean died) {
		AntManAbilities.clear(player);
		for (AntEntity a : AntEntity.summonsOf(player, 64)) {
			a.vanish();
		}
		forget(player.getUUID());
		AntManState s = player.getAttachedOrElse(ModAttachments.ANTMAN_STATE, null);
		if (s != null && died) {
			AntManState n = s.copy();
			n.anim = AntManState.ANIM_NONE;
			n.hasPower = false;
			n.size = AntManState.SIZE_NORMAL;
			n.fromScale = 1f;
			save(player, n);
			clearStats(player);
		}
	}
}
