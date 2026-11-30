package com.projecthero.mod.ironman.suit;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlock;
import com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity;
import com.projecthero.mod.ironman.gear.StarkGear;
import com.projecthero.mod.ironman.suit.MicroRepeaterSchedule.Part;

import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user): the <b>Subdermal Micro-Repeaters</b> suit call (server half). Worn in the Stark Gear slot (Shift + N), they
 * let a Mk VI or later suit ({@link #SUITS}) be called; the call ({@link IronManSuitCall#deliver}) then runs this instead of the
 * couriers: the suit steps off its platform (when that platform is loaded and in range, else its parts come in from the
 * platform's bearing), breaks into twelve parts ({@link MicroRepeaterSchedule}) that fly in one by one in a random order --
 * faceplate always last -- and build themselves onto the wearer. Each real armour piece goes on the tick its last part has
 * finished building ({@link MicroRepeaterSchedule.Timing#equipAt}).
 *
 * <p>The four real stacks ride on the player ({@link ModAttachments#MICRO_REPEATER_STACKS}, persistent) from the moment they
 * leave the rack until they are worn, so nothing can be lost or duplicated: logging out or changing dimension finishes the call
 * at once (everything goes on), death drops what was still on its way where the player died (kept with keepInventory) like the
 * rest of the suit, and a call saved mid-way (a crash) finishes on the next join. The timetable rides in
 * {@link ModAttachments#MICRO_REPEATER_CALL}, synced to every viewer. While it runs the usual suit-up transition holds the
 * abilities, flight and armour slots.
 *
 * <p>The Hulkbuster ({@code mark_8}) is not on the list: it keeps its own Veronica orbital call, and its 3-block body does not
 * split into these twelve player-sized parts.
 */
public final class MicroRepeaterCall {
	/** Mk VI ({@code mark_2}), Mk VII Centurion ({@code mark_6}), Mk VIII Space ({@code mark_vii}), Mk IX Inferno ({@code mark_9}). */
	public static final Set<String> SUITS = Set.of("mark_2", "mark_6", "mark_vii", "mark_9");
	/** A loaded platform within this range lets its suit visibly step off (the couriers' straight-flight range). */
	public static final double STEP_OFF_RANGE = IronManSuitCall.STRAIGHT_FLIGHT_RANGE;
	/** How far in front of the pad's centre the suit stands once it has stepped off (blocks). */
	public static final double STEP_DISTANCE = 1.1;
	/**
	 * The timetable stays synced this long after the faceplate has shut, so viewers keep drawing the last parts until the real
	 * helmet is showing (a fresh piece waits a few ticks for its clock, {@code IronManSuitReveal}).
	 */
	public static final int LINGER_TICKS = 8;
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final ArmorItem.Type[] TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS,
			ArmorItem.Type.BOOTS };

	private MicroRepeaterCall() {
	}

	/**
	 * The synced timetable of one call. {@code platform} is the pad the suit stepped off ({@code stepOff}), {@code origin} the
	 * point the parts leave from (the stepped-off suit's feet, or the far point on the platform's bearing). {@code equipped} has
	 * a bit per slot (0 head .. 3 feet) once its real piece is worn.
	 */
	public record State(String suitId, long start, long seed, int flight, boolean stepOff, Optional<BlockPos> platform,
			double ox, double oy, double oz, float facingYaw, int equipped) {
		public static final Codec<State> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.fieldOf("suit").forGetter(State::suitId),
				Codec.LONG.fieldOf("start").forGetter(State::start),
				Codec.LONG.fieldOf("seed").forGetter(State::seed),
				Codec.INT.fieldOf("flight").forGetter(State::flight),
				Codec.BOOL.fieldOf("step_off").forGetter(State::stepOff),
				BlockPos.CODEC.optionalFieldOf("platform").forGetter(State::platform),
				Codec.DOUBLE.fieldOf("ox").forGetter(State::ox),
				Codec.DOUBLE.fieldOf("oy").forGetter(State::oy),
				Codec.DOUBLE.fieldOf("oz").forGetter(State::oz),
				Codec.FLOAT.fieldOf("yaw").forGetter(State::facingYaw),
				Codec.INT.fieldOf("equipped").forGetter(State::equipped)).apply(i, State::new));

		public static final StreamCodec<RegistryFriendlyByteBuf, State> STREAM_CODEC = StreamCodec.of(State::write, State::read);

		private static void write(RegistryFriendlyByteBuf buf, State s) {
			buf.writeUtf(s.suitId);
			buf.writeLong(s.start);
			buf.writeLong(s.seed);
			buf.writeVarInt(s.flight);
			buf.writeBoolean(s.stepOff);
			buf.writeOptional(s.platform, (b, p) -> b.writeBlockPos(p));
			buf.writeDouble(s.ox);
			buf.writeDouble(s.oy);
			buf.writeDouble(s.oz);
			buf.writeFloat(s.facingYaw);
			buf.writeVarInt(s.equipped);
		}

		private static State read(RegistryFriendlyByteBuf buf) {
			return new State(buf.readUtf(), buf.readLong(), buf.readLong(), buf.readVarInt(), buf.readBoolean(),
					buf.readOptional(b -> b.readBlockPos()), buf.readDouble(), buf.readDouble(), buf.readDouble(),
					buf.readFloat(), buf.readVarInt());
		}

		public Vec3 origin() {
			return new Vec3(ox, oy, oz);
		}

		public MicroRepeaterSchedule.Timing timing() {
			return new MicroRepeaterSchedule.Timing(seed, flight, stepOff);
		}

		public boolean worn(EquipmentSlot slot) {
			return (equipped & (1 << bit(slot))) != 0;
		}

		State withEquipped(int mask) {
			return new State(suitId, start, seed, flight, stepOff, platform, ox, oy, oz, facingYaw, mask);
		}
	}

	public static void initialize() {
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> finishNow(handler.player));
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> finishNow(handler.player)); // saved mid-call
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, from, to) -> finishNow(player));
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer p) {
				onDeath(p);
			}
		});
	}

	// ---------------------------------------------------------------- queries

	public static State state(net.minecraft.world.entity.player.Player player) {
		return player.getAttached(ModAttachments.MICRO_REPEATER_CALL);
	}

	/** Is a Micro-Repeaters call running for this player? (Both sides.) */
	public static boolean active(net.minecraft.world.entity.player.Player player) {
		return state(player) != null;
	}

	/** Is {@code suitId} a suit the Micro-Repeaters can call (Mk VI or later, not the Hulkbuster)? */
	public static boolean callable(String suitId) {
		return suitId != null && SUITS.contains(suitId);
	}

	/** The real stacks still on their way (a copy, head / chest / legs / feet). */
	public static List<ItemStack> inFlight(ServerPlayer player) {
		List<ItemStack> list = player.getAttached(ModAttachments.MICRO_REPEATER_STACKS);
		List<ItemStack> out = new ArrayList<>();
		for (int i = 0; i < 4; i++) {
			out.add(list != null && i < list.size() ? list.get(i).copy() : ItemStack.EMPTY);
		}
		return out;
	}

	/**
	 * Does a call of {@code suit} off {@code be} go the Micro-Repeaters way? The repeaters are worn, the suit is on the list and
	 * the platform holds all four of its pieces (a partial rack, or pieces from the pack, fly in the ordinary way).
	 */
	public static boolean applies(ServerPlayer player, IronManSuit suit, IronManSuitPlatformBlockEntity be) {
		if (suit == null || be == null || !StarkGear.hasRepeaters(player) || !callable(suit.id()) || active(player)) {
			return false;
		}
		for (ArmorItem.Type t : TYPES) {
			if (!be.holds(suit.id(), t)) {
				return false;
			}
		}
		return true;
	}

	// ---------------------------------------------------------------- start

	/**
	 * Start the call: the four real stacks leave {@code be} for the player's in-flight store, the energy / integrity they carry
	 * becomes the worn suit's, and the timetable starts. {@code straight}: the platform is loaded, entity-ticking and in range,
	 * so the suit steps off it where it stands.
	 */
	public static boolean start(ServerPlayer player, IronManSuit suit, IronManSuitPlatformBlockEntity be, boolean straight) {
		ServerLevel level = player.serverLevel();
		String suitId = suit.id();
		if (be.owner().isEmpty()) {
			be.bindTo(player.getUUID());
		}
		float energyFrac = be.suitEnergy() / Math.max(1f, suit.energyCapacity());
		float integrity = be.suitIntegrity();
		List<ItemStack> taken = new ArrayList<>();
		for (ArmorItem.Type t : TYPES) {
			ItemStack stack = be.takePieceStack(suitId, t);
			if (!stack.isEmpty()) {
				IronManPlatformReturn.tagHome(stack, level, be.getBlockPos());
				IronManEnergy.stampStack(stack, energyFrac * suit.energyCapacity(), integrity);
			}
			taken.add(stack);
		}
		BlockPos pad = be.getBlockPos();
		Direction facing = be.getBlockState().hasProperty(IronManSuitPlatformBlock.FACING)
				? be.getBlockState().getValue(IronManSuitPlatformBlock.FACING) : Direction.NORTH;
		Vec3 origin;
		if (straight) {
			origin = new Vec3(pad.getX() + 0.5 + facing.getStepX() * STEP_DISTANCE, pad.getY() + 0.2,
					pad.getZ() + 0.5 + facing.getStepZ() * STEP_DISTANCE);
		} else {
			Vec3 d = new Vec3(pad.getX() + 0.5 - player.getX(), 0, pad.getZ() + 0.5 - player.getZ());
			if (d.lengthSqr() < 1.0e-4) {
				double ang = level.random.nextDouble() * Math.PI * 2;
				d = new Vec3(Math.cos(ang), 0, Math.sin(ang));
			}
			origin = player.position().add(d.normalize().scale(MicroRepeaterSchedule.FAR_ORIGIN_DISTANCE))
					.add(0, MicroRepeaterSchedule.FAR_ORIGIN_HEIGHT, 0);
		}
		int flight = MicroRepeaterSchedule.flightTicks(origin.distanceTo(player.position()));
		State st = new State(suitId, level.getGameTime(), level.random.nextLong(), flight, straight,
				straight ? Optional.of(pad) : Optional.empty(), origin.x, origin.y, origin.z, facing.toYRot(), 0);
		player.setAttached(ModAttachments.MICRO_REPEATER_STACKS, taken);
		player.setAttached(ModAttachments.MICRO_REPEATER_CALL, st);

		IronManEnergy.setEnergy(player, suitId, energyFrac * suit.energyCapacity());
		IronManEnergy.setIntegrity(player, suitId, integrity);
		IronManSuitCall.chargeCall(player, suit);

		int total = st.timing().total() + 2;
		TonyStarkState s = TonyStark.state(player);
		s.transitionSuit = suitId;
		s.transitionUp = true;
		s.transitionTotal = total;
		s.transitionTicks = total;
		s.transitionMask = 0;
		s.transitionReleaseMask = 0;
		s.transitionPlan = 0;
		s.transitionBracelet = false;
		// arms out to receive the parts (every viewer sees it); the parts' own build is drawn by MicroRepeaterClient
		IronManSuitFx.startPose(player, IronManSuitFx.POSE_RECEIVE, total, IronManSuitFx.STYLE_PLATES, 0);

		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.6f, 1.6f);
		if (straight) {
			level.playSound(null, origin.x, origin.y, origin.z, SoundEvents.NETHERITE_BLOCK_STEP, SoundSource.PLAYERS, 1.0f, 0.8f);
		}
		player.displayClientMessage(Component.translatable("message.projecthero.micro_repeaters.incoming",
				Component.translatable(suit.nameKey())).withStyle(ChatFormatting.AQUA), true);
		return true;
	}

	// ---------------------------------------------------------------- tick

	/** Every server tick for every player (from {@code IronManSuitTicker}): latch sounds, and each piece on at its tick. */
	public static void tick(ServerPlayer player) {
		State st = state(player);
		if (st == null) {
			return;
		}
		if (!player.isAlive()) {
			return; // AFTER_DEATH resolves it
		}
		MicroRepeaterSchedule.Timing t = st.timing();
		long age = player.level().getGameTime() - st.start();
		ServerLevel level = player.serverLevel();
		if (st.stepOff() && age == MicroRepeaterSchedule.STEP_WALK) {
			// the suit comes apart in front of its platform
			Vec3 o = st.origin();
			level.playSound(null, o.x, o.y + 1, o.z, IronManSounds.RELEASE, SoundSource.PLAYERS, 0.9f, 1.2f);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, o.x, o.y + 1.0, o.z, 14, 0.3, 0.5, 0.3, 0.08);
		}
		for (Part p : MicroRepeaterSchedule.PARTS) {
			if (age == t.launch(p)) {
				Vec3 o = st.origin();
				level.playSound(null, o.x, o.y + 1, o.z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 0.35f, 1.8f);
			}
			if (age == t.arrive(p)) {
				// the latch: a clank, a jolt of sparks at the body part
				double y = player.getY() + partHeight(p) * player.getScale();
				IronManSounds.play(player, IronManSounds.CLAMP, 0.8f, 0.9f + level.random.nextFloat() * 0.3f);
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), y, player.getZ(), 6, 0.2, 0.1, 0.2, 0.05);
			}
			if (age == t.arrive(p) + MicroRepeaterSchedule.LATCH_TICKS) {
				IronManSounds.play(player, IronManSounds.SERVO, 0.5f, 1.1f + level.random.nextFloat() * 0.3f);
			}
		}
		int mask = st.equipped();
		for (int i = 0; i < 4; i++) {
			if ((mask & (1 << i)) == 0 && age >= t.equipAt(SLOTS[i])) {
				equip(player, i);
				mask |= 1 << i;
			}
		}
		if (mask != st.equipped()) {
			st = st.withEquipped(mask);
			player.setAttached(ModAttachments.MICRO_REPEATER_CALL, st);
		}
		if (mask == 15 && age >= t.total() + LINGER_TICKS) {
			clear(player);
		}
	}

	/**
	 * The suit-up has finished ({@code IronManSuitUpManager.finish}): the faceplate already swung shut as the last part, so only the
	 * seal and power-up sound, the sparks for everyone else and the "online" line -- no second visor swing.
	 */
	public static void sealed(ServerPlayer player, String suitId) {
		if (!IronManArmor.wearingFullSuit(player, suitId)) {
			return;
		}
		player.setAttached(ModAttachments.IRON_MAN_FACEPLATE_OPEN, false);
		IronManSounds.play(player, IronManSounds.FACEPLATE_SEAL, 0.9f, 1.0f);
		IronManSounds.play(player, IronManSounds.POWER_UP, 0.7f, 1.0f);
		ServerLevel level = player.serverLevel();
		for (ServerPlayer viewer : level.players()) {
			if (viewer != player) {
				level.sendParticles(viewer, ParticleTypes.ELECTRIC_SPARK, false, player.getX(), player.getY() + 1.6, player.getZ(), 8, 0.2, 0.1,
						0.2, 0.05);
			}
		}
		player.displayClientMessage(Component.translatable("message.projecthero.ironman.suit_online",
				Component.translatable("projecthero.ironman.suit." + suitId + ".name")).withStyle(ChatFormatting.AQUA), true);
	}

	/** Rough height of a part on a standing player (blocks), for its latch sparks. */
	public static double partHeight(Part p) {
		return switch (p) {
			case HELMET, FACEPLATE -> 1.65;
			case CHEST, BACK, RIGHT_SHOULDER, LEFT_SHOULDER -> 1.25;
			case RIGHT_GAUNTLET, LEFT_GAUNTLET -> 0.85;
			case RIGHT_HIP, LEFT_HIP -> 0.6;
			case RIGHT_BOOT, LEFT_BOOT -> 0.15;
		};
	}

	/** Put the real piece for slot index {@code i} on (whole -- its parts already built it). */
	private static void equip(ServerPlayer player, int i) {
		List<ItemStack> list = new ArrayList<>(inFlight(player));
		ItemStack stack = list.get(i);
		if (stack.isEmpty()) {
			return;
		}
		list.set(i, ItemStack.EMPTY);
		player.setAttached(ModAttachments.MICRO_REPEATER_STACKS, list);
		if (!IronManSuitUpManager.receivePart(player, stack, false)) {
			IronManSuitUpManager.giveBack(player, stack);
		}
	}

	private static void clear(ServerPlayer player) {
		player.removeAttached(ModAttachments.MICRO_REPEATER_CALL);
		player.removeAttached(ModAttachments.MICRO_REPEATER_STACKS);
	}

	// ---------------------------------------------------------------- safety

	/** Logout, a dimension change or a join with a call saved mid-way: everything still on its way goes on now. */
	public static void finishNow(ServerPlayer player) {
		if (!active(player) && player.getAttached(ModAttachments.MICRO_REPEATER_STACKS) == null) {
			return;
		}
		for (int i = 0; i < 4; i++) {
			equip(player, i);
		}
		clear(player);
		TonyStarkState s = TonyStark.state(player);
		if (!s.transitionSuit.isEmpty() && s.transitionUp) {
			s.transitionTicks = Math.min(s.transitionTicks, 1); // the suit-up finishes next tick (faceplate seal, pose off)
		}
	}

	/**
	 * Death mid-call: what was still on its way drops where the player died like the worn pieces do (vanilla rule since
	 * v0.15.19), or goes into the inventory that keepInventory carries over.
	 */
	public static void onDeath(ServerPlayer player) {
		if (!active(player) && player.getAttached(ModAttachments.MICRO_REPEATER_STACKS) == null) {
			return;
		}
		List<ItemStack> left = inFlight(player);
		clear(player);
		boolean keep = player.serverLevel().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY);
		for (ItemStack stack : left) {
			if (stack.isEmpty()) {
				continue;
			}
			if (keep && player.getInventory().add(stack)) {
				continue;
			}
			ItemEntity item = new ItemEntity(player.level(), player.getX(), player.getY() + 0.5, player.getZ(), stack);
			item.setDefaultPickUpDelay();
			player.level().addFreshEntity(item);
		}
	}

	public static int bit(EquipmentSlot slot) {
		return switch (slot) {
			case HEAD -> 0;
			case CHEST -> 1;
			case LEGS -> 2;
			case FEET -> 3;
			default -> -1;
		};
	}
}
