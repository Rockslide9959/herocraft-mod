package com.projecthero.mod.spin;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.hero.visual.BarText;
import com.projecthero.mod.armor.PowerEquipmentLock;
import com.projecthero.mod.spin.data.SpinState;
import com.projecthero.mod.spin.quest.QuestHorses;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.horse.AbstractChestedHorse;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.animal.horse.Variant;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.3 the Spin, Shift+X: <b>Valkyrie</b>. She is one horse per player (her UUID in {@link SpinState#valkyrie}): tamed to him,
 * saddled, in diamond horse armour, 40 health and very fast (0.42 speed).
 * <ul>
 *   <li><b>Tap (the call).</b> No Valkyrie out: a new one comes round from behind him. Already out (user, 2026-11-12): <i>no second
 *   horse</i> -- the one he has runs to him (path-finding at a gallop) and he is put in the saddle when she reaches him. Further than
 *   {@link SpinConfig#VALKYRIE_FETCH_DISTANCE} she is first brought round behind him; stuck ({@link SpinConfig#VALKYRIE_STUCK_TICKS}
 *   without getting closer) or still not there after {@link SpinConfig#VALKYRIE_GALLOP_TICKS}, she is brought next to him and he
 *   mounts. In another dimension she can't follow: she leaves and a fresh Valkyrie comes (still only one).</li>
 *   <li><b>Hold 1 s (the dismissal, user 2026-11-12)</b>, only while she is out ({@link SpinAbilityManager} tells a tap from the
 *   hold): he is put down if riding her, she runs off away from him and is gone after {@link SpinConfig#VALKYRIE_LEAVE_TICKS} (sooner
 *   once she's out of his sight), and the call waits {@link SpinConfig#VALKYRIE_DISMISS_COOLDOWN}.</li>
 *   <li>If she dies, no whistling for 60 s; then a new Valkyrie comes.</li>
 * </ul>
 * v0.18.2: a player who won the Steel Ball Run whistles for the horse they won it on instead ({@link QuestHorses}: never copied, never
 * lost, keeps its looks, stats, name and armour); everyone else keeps Valkyrie.
 * A stray copy of her that loads in later (she was in an unloaded chunk when a new one came, or was leaving when he logged off)
 * is sent away ({@link #onLoad}); every call also sends away any other loaded Valkyrie of his ({@link #sweepStrays}).
 * {@link #CALLS} and {@link #LEAVING} hold horses; {@code ServerStateReset} clears them (via {@link Spin#clearSessionState}).
 *
 * <p><b>v0.18.5 (user): always the same horse.</b> "dont keep spawning in new horses, you must always call the same horse to your
 * location unless that horse died, never spawn in a duplicate horse". {@link SpinHorses} records where the horse is. A whistle
 * fetches that horse wherever it is: loaded anywhere in his dimension (as before), in an unloaded chunk (that chunk is loaded under
 * {@link #HORSE_TICKET} and the horse brought over, like the Micro-Repeaters' far sentries), or in another dimension (it is brought
 * across: same UUID, same gear). A sent-away horse is kept whole and comes back as itself. A new horse only comes once the horse's
 * death was recorded, or its chunk has loaded and it is confirmed not there. {@link #LOCATING} holds UUIDs only.
 */
public final class SpinValkyrie {
	/** A call running: the horse, ticks left, the best distance so far and when it last got better. */
	private record Call(AbstractHorse horse, int[] left, double[] best, int[] sinceBetter) {
	}

	/** A dismissed horse running off: ticks left. */
	private record Leave(AbstractHorse horse, int[] left) {
	}

	private static final Map<UUID, Call> CALLS = new ConcurrentHashMap<>();
	private static final Map<UUID, Leave> LEAVING = new ConcurrentHashMap<>();

	/** A far horse being fetched: its chunk is loading under {@link #HORSE_TICKET}. UUIDs and positions only. */
	private record Locating(UUID horse, ResourceKey<Level> dimension, BlockPos pos, long since) {
	}

	private static final Map<UUID, Locating> LOCATING = new ConcurrentHashMap<>();

	/** Ticks a far horse's chunk has to load and the horse to turn up before the whistle gives up (nothing new is made). */
	public static final int LOCATE_TICKS = 120;
	/** Our own ticket on a far horse's chunk (radius 2: entity-ticking, so the horse loads) while it is being fetched. */
	public static final TicketType<ChunkPos> HORSE_TICKET = TicketType.create("projecthero_spin_horse", java.util.Comparator.comparingLong(ChunkPos::toLong), 200);

	private SpinValkyrie() {
	}

	static void clearSessionState() {
		CALLS.clear();
		LEAVING.clear();
		LOCATING.clear();
	}

	/** He left: a horse still running off goes now; a call ends. */
	static void forget(UUID id) {
		CALLS.remove(id);
		LOCATING.remove(id);
		Leave leave = LEAVING.remove(id);
		if (leave != null && !leave.horse.isRemoved()) {
			leave.horse.discard();
		}
	}

	/** Is {@code e} somebody's Valkyrie (or the quest horse that took her place)? */
	public static boolean isValkyrie(Entity e) {
		return e instanceof AbstractHorse && (e.getTags().contains(SpinConfig.VALKYRIE_TAG) || QuestHorses.isQuestHorse(e));
	}

	/** A Valkyrie Shift+X whistled up (not the quest horse, whose gear is the player's own when they lose the Spin). */
	public static boolean isWhistled(Entity e) {
		return e instanceof AbstractHorse && e.getTags().contains(SpinConfig.VALKYRIE_TAG);
	}

	/** {@code player}'s Valkyrie if she is loaded anywhere on the server (null otherwise, or while she's leaving). */
	public static AbstractHorse find(ServerPlayer player) {
		String id = Spin.state(player).valkyrie;
		if (id == null || id.isEmpty()) {
			return null;
		}
		UUID uuid;
		try {
			uuid = UUID.fromString(id);
		} catch (IllegalArgumentException e) {
			return null;
		}
		for (ServerLevel level : player.server.getAllLevels()) {
			Entity e = level.getEntity(uuid);
			if (e instanceof AbstractHorse h && h.isAlive() && !h.getTags().contains(SpinConfig.VALKYRIE_LEAVING_TAG)) {
				return h;
			}
		}
		return null;
	}

	/** How many of {@code player}'s Valkyries are loaded in his level, leaving ones aside (for the tests: always 0 or 1). */
	public static int countLoaded(ServerPlayer player) {
		return player.serverLevel().getEntities(EntityTypeTest.forClass(AbstractHorse.class),
				h -> isValkyrie(h) && h.isAlive() && player.getUUID().equals(h.getOwnerUUID())
						&& !h.getTags().contains(SpinConfig.VALKYRIE_LEAVING_TAG)).size();
	}

	/** Shift+X tap. False (with the reason shown) if she can't come. */
	static boolean whistle(ServerPlayer player) {
		int dead = Spin.valkyrieCooldown(player);
		if (dead > 0) {
			Spin.say(player, "message.projecthero.spin.valkyrie_dead", ChatFormatting.RED, QuestHorses.name(player), (dead + 19) / 20);
			return false;
		}
		if (player.getVehicle() != null && isValkyrie(player.getVehicle())) {
			Spin.say(player, "message.projecthero.spin.valkyrie_riding", ChatFormatting.GRAY, QuestHorses.name(player));
			return false;
		}
		if (LOCATING.containsKey(player.getUUID())) {
			Spin.say(player, "message.projecthero.spin.valkyrie_far", ChatFormatting.GOLD, QuestHorses.name(player));
			return false; // already on its way from far off
		}
		ServerLevel level = (ServerLevel) player.level();
		AbstractHorse horse = find(player);
		if (horse == null) {
			horse = takeBackLeaving(player);
		}
		if (horse != null && horse.level() != level) {
			horse = bringAcross(player, horse, level); // v0.18.5: the same horse crosses over (vanilla's portal move keeps its UUID)
			if (horse == null) {
				Spin.say(player, "message.projecthero.spin.valkyrie_lost", ChatFormatting.RED, QuestHorses.name(player));
				return false;
			}
		}
		boolean running = horse != null;
		if (horse == null) {
			// v0.18.5: not loaded anywhere. Fetch the recorded horse; only a recorded death (or a confirmed loss) makes a new one
			SpinHorses.Entry e = SpinHorses.get(player.server).entryFor(player.getUUID(), Spin.state(player).valkyrie);
			if (e != null && e.dead) {
				long wait = e.deadAt + SpinConfig.VALKYRIE_DEAD_COOLDOWN - level.getGameTime();
				if (wait > 0) { // (it died while he was offline)
					Spin.say(player, "message.projecthero.spin.valkyrie_dead", ChatFormatting.RED, QuestHorses.name(player), (wait + 19) / 20);
					return false;
				}
			} else if (e != null && e.stowed()) {
				horse = unstash(player, level, e);
				running = horse != null;
			} else if (e != null) {
				return locate(player, e);
			}
			if (horse == null) {
				horse = spawn(player, level);
				if (horse == null) {
					return false;
				}
			}
		} else {
			horse.ejectPassengers();
			if (horse.isLeashed()) {
				horse.dropLeash(true, true);
			}
			if (horse.distanceTo(player) > SpinConfig.VALKYRIE_FETCH_DISTANCE) {
				horse = relocate(horse, level, behind(player, level), player.getYRot());
				if (horse == null) {
					Spin.say(player, "message.projecthero.spin.valkyrie_lost", ChatFormatting.RED, QuestHorses.name(player));
					return false;
				}
			}
		}
		return run(player, horse, running);
	}

	/** The horse is here (or on its way in): the run to him, the mount at the end. */
	private static boolean run(ServerPlayer player, AbstractHorse horse, boolean running) {
		lockOldArmour(player, horse);
		sweepStrays(player, horse);
		reach(horse);
		Spin.sound(player, SpinSounds.WHISTLE, 0.9f, 1.0f);
		double d = horse.distanceTo(player);
		CALLS.put(player.getUUID(), new Call(horse, new int[] { SpinConfig.VALKYRIE_GALLOP_TICKS }, new double[] { d }, new int[] { 0 }));
		SpinHorses.get(player.server).track(player.getUUID(), horse);
		player.displayClientMessage(Component.translatable(running ? "message.projecthero.spin.valkyrie_running" : "message.projecthero.spin.valkyrie_called", QuestHorses.name(player))
				.withStyle(ChatFormatting.GOLD), true);
		return true;
	}

	/** v0.18.5: the horse from another dimension, brought round behind him. Null if the move failed. */
	private static AbstractHorse bringAcross(ServerPlayer player, AbstractHorse horse, ServerLevel level) {
		horse.ejectPassengers();
		if (horse.isLeashed()) {
			horse.dropLeash(true, true);
		}
		Vec3 at = behind(player, level);
		Entity moved = horse.changeDimension(new DimensionTransition(level, at, Vec3.ZERO, player.getYRot(), 0f, DimensionTransition.DO_NOTHING));
		return moved instanceof AbstractHorse h && h.isAlive() ? h : null;
	}

	/**
	 * v0.18.5: the horse moved a long way within its level, the way vanilla moves one between dimensions: the old entity goes and an exact
	 * copy (same UUID, gear, name, health) comes in at {@code at}. A plain teleport left watching clients holding a frozen copy of her back
	 * where she was (in chunks they no longer had), so he rode an invisible horse; a fresh entity is sent to them cleanly. Falls back to the
	 * old body (teleported) if the copy can't be made.
	 */
	private static AbstractHorse relocate(AbstractHorse horse, ServerLevel level, Vec3 at, float yaw) {
		horse.ejectPassengers();
		if (horse.isLeashed()) {
			horse.dropLeash(true, true);
		}
		Entity made = horse.getType().create(level);
		if (!(made instanceof AbstractHorse copy)) {
			horse.teleportTo(at.x, at.y, at.z);
			return horse;
		}
		copy.restoreFrom(horse);
		copy.moveTo(at.x, at.y, at.z, yaw, 0f);
		copy.setDeltaMovement(Vec3.ZERO);
		horse.remove(Entity.RemovalReason.CHANGED_DIMENSION); // (not a death, not a discard: no drops, no records touched)
		if (!level.addFreshEntity(copy)) { // (her UUID is free again: the old body is gone)
			return null;
		}
		return copy;
	}

	/** v0.18.5: a whistle while a sent-away horse is still running off: it turns round and is his again. */
	private static AbstractHorse takeBackLeaving(ServerPlayer player) {
		Leave leave = LEAVING.get(player.getUUID());
		if (leave == null || leave.horse.isRemoved() || !leave.horse.isAlive()
				|| !leave.horse.getUUID().toString().equals(Spin.state(player).valkyrie)) {
			return null;
		}
		LEAVING.remove(player.getUUID());
		leave.horse.removeTag(SpinConfig.VALKYRIE_LEAVING_TAG);
		leave.horse.getNavigation().stop();
		QuestHorses.adopt(player, leave.horse);
		return leave.horse;
	}

	/** v0.18.5: the sent-away horse back in the world as itself (same UUID, looks, stats, name and gear). Null if it can't be. */
	private static AbstractHorse unstash(ServerPlayer player, ServerLevel level, SpinHorses.Entry e) {
		Vec3 at = behind(player, level);
		if (level.getEntity(e.horse) instanceof AbstractHorse h && h.isAlive()) {
			// its old body is still here (it was unloaded while running off): that is the horse
			h.removeTag(SpinConfig.VALKYRIE_LEAVING_TAG);
			QuestHorses.adopt(player, h);
			return relocate(h, level, at, player.getYRot());
		}
		Entity made = EntityType.create(e.stash.copy(), level).orElse(null);
		if (!(made instanceof AbstractHorse h)) {
			SpinHorses.get(player.server).forget(player.getUUID());
			return null;
		}
		h.removeTag(SpinConfig.VALKYRIE_LEAVING_TAG);
		h.moveTo(at.x, at.y, at.z, player.getYRot(), 0f);
		h.setDeltaMovement(Vec3.ZERO);
		QuestHorses.adopt(player, h); // before it joins: QuestHorses.onLoad keeps only the current body
		if (!level.addFreshEntity(h)) {
			return null;
		}
		return h;
	}

	/** v0.18.5: the horse is in an unloaded chunk (maybe another dimension): load it under our ticket and fetch it ({@link #tickLocating}). */
	private static boolean locate(ServerPlayer player, SpinHorses.Entry e) {
		ServerLevel there = player.server.getLevel(e.dimension);
		if (there == null) {
			// its dimension is gone (a removed datapack or mod): so is the horse
			SpinHorses.get(player.server).forget(player.getUUID());
			return whistle(player);
		}
		ChunkPos cp = new ChunkPos(e.pos);
		there.getChunkSource().addRegionTicket(HORSE_TICKET, cp, 2, cp);
		LOCATING.put(player.getUUID(), new Locating(e.horse, e.dimension, e.pos, player.level().getGameTime()));
		Spin.sound(player, SpinSounds.WHISTLE, 0.9f, 1.0f);
		player.displayClientMessage(Component.translatable("message.projecthero.spin.valkyrie_far", QuestHorses.name(player)).withStyle(ChatFormatting.GOLD), true);
		return true;
	}

	/** A far horse's chunk loading: the horse turns up and is brought round behind him, or is confirmed gone (then, and only then, a new one). */
	private static void tickLocating(ServerPlayer player) {
		Locating loc = LOCATING.get(player.getUUID());
		if (loc == null) {
			return;
		}
		ServerLevel there = player.server.getLevel(loc.dimension());
		ChunkPos cp = new ChunkPos(loc.pos());
		long waited = player.level().getGameTime() - loc.since();
		Entity ent = there == null ? null : there.getEntity(loc.horse());
		if (ent instanceof AbstractHorse h && h.isAlive()) {
			LOCATING.remove(player.getUUID());
			there.getChunkSource().removeRegionTicket(HORSE_TICKET, cp, 2, cp);
			if (!player.isAlive()) {
				return;
			}
			ServerLevel here = player.serverLevel();
			AbstractHorse horse = h;
			horse.removeTag(SpinConfig.VALKYRIE_LEAVING_TAG);
			if (horse.level() != here) {
				horse = bringAcross(player, horse, here);
			} else {
				horse.ejectPassengers();
				if (horse.isLeashed()) {
					horse.dropLeash(true, true);
				}
				horse = relocate(horse, here, behind(player, here), player.getYRot());
			}
			if (horse == null) {
				Spin.say(player, "message.projecthero.spin.valkyrie_lost", ChatFormatting.RED, QuestHorses.name(player));
				return;
			}
			run(player, horse, true);
			return;
		}
		if (there != null && waited >= 10 && there.areEntitiesLoaded(cp.toLong())) {
			// the chunk and its creatures are in and the horse is not: it is gone for good -- one new horse
			LOCATING.remove(player.getUUID());
			there.getChunkSource().removeRegionTicket(HORSE_TICKET, cp, 2, cp);
			SpinHorses.get(player.server).forget(player.getUUID());
			AbstractHorse fresh = player.isAlive() ? spawn(player, player.serverLevel()) : null;
			if (fresh != null) {
				run(player, fresh, false);
			}
			return;
		}
		if (there != null && waited % 40 == 39) {
			there.getChunkSource().addRegionTicket(HORSE_TICKET, cp, 2, cp); // keep the chunk while we wait
		}
		if (there == null || waited >= LOCATE_TICKS) {
			LOCATING.remove(player.getUUID());
			if (there != null) {
				there.getChunkSource().removeRegionTicket(HORSE_TICKET, cp, 2, cp);
			}
			Spin.say(player, "message.projecthero.spin.valkyrie_lost", ChatFormatting.RED, QuestHorses.name(player));
		}
	}

	/** A far horse is being fetched right now (for the tests). */
	public static boolean locating(ServerPlayer player) {
		return LOCATING.containsKey(player.getUUID());
	}

	/**
	 * A Valkyrie from before her armour was locked on: plain diamond horse armour is the set she came with. (If he put on his own, he
	 * took hers off first, so he is a set up, not down.) Any other, enchanted or renamed armour is his and stays as it is, and so does
	 * everything the horse he won the race on wears.
	 */
	private static void lockOldArmour(ServerPlayer player, AbstractHorse horse) {
		ItemStack armour = horse.getBodyArmorItem();
		if (horse.getTags().contains(SpinConfig.VALKYRIE_TAG) && !QuestHorses.isQuestHorse(horse)
				&& armour.is(Items.DIAMOND_HORSE_ARMOR) && armour.getComponentsPatch().isEmpty()) {
			horse.setBodyArmorItem(PowerEquipmentLock.lockHorseArmour(player, armour.copy()));
		}
	}

	/** Any other loaded Valkyrie of his (an old copy, one left over from before) leaves: only ever one. */
	private static void sweepStrays(ServerPlayer player, AbstractHorse keep) {
		for (ServerLevel level : player.server.getAllLevels()) {
			for (AbstractHorse h : level.getEntities(EntityTypeTest.forClass(AbstractHorse.class),
					h -> h != keep && !carriesGoods(h) && (h.getTags().contains(SpinConfig.VALKYRIE_TAG) || QuestHorses.isHis(player, h)) && player.getUUID().equals(h.getOwnerUUID()))) {
				Leave leave = LEAVING.get(player.getUUID());
				if (leave == null || leave.horse != h) {
					h.discard();
				}
			}
		}
	}

	/** v0.18.5: a donkey or mule with a chest on is never cleared away as a stray (its chest may hold things). */
	public static boolean carriesGoods(Entity e) {
		return e instanceof AbstractChestedHorse c && c.hasChest();
	}

	/** She plans her path far enough to reach him from {@link SpinConfig#VALKYRIE_FOLLOW_RANGE} away. */
	private static void reach(AbstractHorse horse) {
		AttributeInstance range = horse.getAttribute(Attributes.FOLLOW_RANGE);
		if (range != null && range.getBaseValue() < SpinConfig.VALKYRIE_FOLLOW_RANGE) {
			range.setBaseValue(SpinConfig.VALKYRIE_FOLLOW_RANGE);
		}
	}

	/** Where she comes round from: 10 blocks behind him on the ground (3 blocks behind underground). */
	private static Vec3 behind(ServerPlayer player, ServerLevel level) {
		Vec3 look = player.getViewVector(1f);
		Vec3 flat = new Vec3(look.x, 0, look.z);
		flat = flat.lengthSqr() < 1.0e-4 ? new Vec3(0, 0, 1) : flat.normalize();
		Vec3 far = player.position().subtract(flat.scale(10));
		BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(far));
		if (Math.abs(top.getY() - player.getY()) <= 6) {
			return new Vec3(far.x, top.getY(), far.z);
		}
		Vec3 near = player.position().subtract(flat.scale(3));
		return new Vec3(near.x, player.getY(), near.z);
	}

	private static AbstractHorse spawn(ServerPlayer player, ServerLevel level) {
		if (QuestHorses.has(player)) {
			return QuestHorses.restore(player, level, behind(player, level));
		}
		Horse horse = EntityType.HORSE.create(level);
		if (horse == null) {
			return null;
		}
		Vec3 at = behind(player, level);
		horse.moveTo(at.x, at.y, at.z, player.getYRot(), 0f);
		horse.setVariant(Variant.DARK_BROWN);
		horse.setTamed(true);
		horse.setOwnerUUID(player.getUUID());
		horse.getAttribute(Attributes.MAX_HEALTH).setBaseValue(SpinConfig.VALKYRIE_HEALTH);
		horse.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(SpinConfig.VALKYRIE_SPEED);
		horse.getAttribute(Attributes.JUMP_STRENGTH).setBaseValue(SpinConfig.VALKYRIE_JUMP);
		horse.setHealth(horse.getMaxHealth());
		horse.equipSaddle(new ItemStack(Items.SADDLE), null);
		horse.setBodyArmorItem(PowerEquipmentLock.lockHorseArmour(player, new ItemStack(Items.DIAMOND_HORSE_ARMOR)));
		horse.setCustomName(Component.translatable("entity.projecthero.valkyrie"));
		horse.addTag(SpinConfig.VALKYRIE_TAG);
		horse.setPersistenceRequired();
		// remember her BEFORE she joins the world: onLoad sends away any Valkyrie that isn't the owner's current one
		SpinState n = Spin.state(player).copy();
		String previous = n.valkyrie;
		n.valkyrie = horse.getUUID().toString();
		Spin.save(player, n);
		if (!level.addFreshEntity(horse)) {
			SpinState back = Spin.state(player).copy();
			back.valkyrie = previous;
			Spin.save(player, back);
			return null;
		}
		return horse;
	}

	// ---------------------------------------------------------------- the dismissal (hold Shift+X 1 s)

	/** The hold's progress on his action bar: "Sending away: Valkyrie" and a bar. */
	static void showDismissProgress(ServerPlayer player, int held) {
		player.displayClientMessage(Component.translatable("message.projecthero.spin.valkyrie_dismissing", QuestHorses.name(player),
				BarText.of(36, held / (float) Math.max(1, SpinConfig.VALKYRIE_DISMISS_HOLD), 0xFFAA00)).withStyle(ChatFormatting.GOLD), true);
	}

	/** Held 1 s: she runs off and is gone; the call waits 10 s. False if she isn't out. */
	public static boolean dismiss(ServerPlayer player) {
		AbstractHorse horse = find(player);
		if (horse == null) {
			return false;
		}
		CALLS.remove(player.getUUID());
		if (player.getVehicle() == horse) {
			player.stopRiding();
		}
		horse.ejectPassengers();
		QuestHorses.stow(horse);
		// v0.18.5 (user): the next call brings this same horse back, so keep it whole (UUID, looks, stats, name, gear)
		CompoundTag whole = new CompoundTag();
		if (horse.save(whole)) {
			whole.remove("Passengers");
			SpinHorses.get(player.server).stash(player.getUUID(), horse, whole);
		}
		horse.addTag(SpinConfig.VALKYRIE_LEAVING_TAG);
		SpinState n = Spin.state(player).copy();
		n.abilityReadyAt.put(SpinAbilityManager.VALKYRIE, Spin.now(player) + SpinConfig.VALKYRIE_DISMISS_COOLDOWN);
		Spin.save(player, n);
		if (horse.level() != player.level()) {
			horse.discard();
		} else {
			reach(horse);
			runAway(player, horse);
			Leave old = LEAVING.put(player.getUUID(), new Leave(horse, new int[] { SpinConfig.VALKYRIE_LEAVE_TICKS }));
			if (old != null && old.horse != horse && !old.horse.isRemoved()) {
				old.horse.discard();
			}
			player.level().playSound(null, horse.getX(), horse.getY(), horse.getZ(), net.minecraft.sounds.SoundEvents.HORSE_GALLOP, SoundSource.NEUTRAL,
					0.8f, 1.0f);
		}
		Spin.sound(player, SpinSounds.WHISTLE, 0.7f, 0.75f);
		player.displayClientMessage(Component.translatable("message.projecthero.spin.valkyrie_dismissed", QuestHorses.name(player)).withStyle(ChatFormatting.GOLD), true);
		return true;
	}

	/** Off she goes: a point 24 blocks straight away from him. */
	private static void runAway(ServerPlayer player, AbstractHorse horse) {
		Vec3 away = horse.position().subtract(player.position()).multiply(1, 0, 1);
		if (away.lengthSqr() < 1.0e-4) {
			Vec3 look = player.getViewVector(1f);
			away = new Vec3(look.x, 0, look.z);
			if (away.lengthSqr() < 1.0e-4) {
				away = new Vec3(0, 0, 1);
			}
		}
		Vec3 to = horse.position().add(away.normalize().scale(24));
		horse.getNavigation().moveTo(to.x, horse.getY(), to.z, 2.4);
	}

	/** A horse is leaving for him right now (for the tests). */
	public static boolean leaving(ServerPlayer player) {
		return LEAVING.containsKey(player.getUUID());
	}

	// ---------------------------------------------------------------- the tick

	/** Her run in and the mount; a dismissed horse running off. */
	static void tick(ServerPlayer player) {
		tickLeave(player);
		tickLocating(player);
		if (player.tickCount % 20 == 0) {
			AbstractHorse mine = find(player);
			if (mine != null) {
				SpinHorses.get(player.server).track(player.getUUID(), mine); // v0.18.5: where it is, for a far whistle
			}
		}
		Call call = CALLS.get(player.getUUID());
		if (call == null) {
			return;
		}
		AbstractHorse h = call.horse;
		if (!h.isAlive() || h.isRemoved() || h.level() != player.level() || !player.isAlive()) {
			CALLS.remove(player.getUUID());
			return;
		}
		call.left[0]--;
		double d = h.distanceTo(player);
		if (d < call.best[0] - 1.0) {
			call.best[0] = d;
			call.sinceBetter[0] = 0;
		} else {
			call.sinceBetter[0]++;
		}
		boolean stuck = call.sinceBetter[0] >= SpinConfig.VALKYRIE_STUCK_TICKS;
		if (d > 2.5 && call.left[0] > 0 && !stuck) {
			// running to him: re-plan every few ticks (he may be moving), or when the last path ran out
			if (h.getNavigation().isDone() || call.left[0] % 5 == 0) {
				h.getNavigation().moveTo(player, 2.4);
			}
			return;
		}
		CALLS.remove(player.getUUID());
		if (d > 3.0) {
			// stuck, or too slow: she is brought next to him
			h.teleportTo(player.getX() + 1.0, player.getY(), player.getZ());
		}
		h.getNavigation().stop();
		player.startRiding(h, true);
		player.level().playSound(null, h.getX(), h.getY(), h.getZ(), net.minecraft.sounds.SoundEvents.HORSE_GALLOP, SoundSource.NEUTRAL, 0.8f, 1.0f);
	}

	private static void tickLeave(ServerPlayer player) {
		Leave leave = LEAVING.get(player.getUUID());
		if (leave == null) {
			return;
		}
		AbstractHorse h = leave.horse;
		leave.left[0]--;
		boolean gone = h.isRemoved() || !h.isAlive() || h.level() != player.level();
		boolean outOfSight = !gone && h.distanceTo(player) > 16.0 && !player.hasLineOfSight(h);
		if (gone || outOfSight || leave.left[0] <= 0) {
			LEAVING.remove(player.getUUID());
			if (!h.isRemoved()) {
				h.discard();
			}
			return;
		}
		if (h.getNavigation().isDone()) {
			runAway(player, h);
		}
	}

	/** The running call ends where she is (for the tests). */
	public static void endCall(ServerPlayer player) {
		CALLS.remove(player.getUUID());
	}

	/** She is coming right now (for the tests). */
	public static boolean galloping(ServerPlayer player) {
		return CALLS.containsKey(player.getUUID());
	}

	/** Valkyrie died: 60 s before he can whistle again, and the next whistle brings a new horse. */
	static void onDeath(AbstractHorse horse) {
		if (!isValkyrie(horse) || horse.getServer() == null || horse.getOwnerUUID() == null || horse.getTags().contains(SpinConfig.VALKYRIE_LEAVING_TAG)) {
			return; // (a sent-away body running off is not the horse: the horse itself is kept in SpinHorses)
		}
		// v0.18.5: the death is recorded here, owner online or not -- never guessed from "can't find it"
		SpinHorses.get(horse.getServer()).markDead(horse.getOwnerUUID(), horse.getUUID(), horse.level().getGameTime());
		ServerPlayer owner = horse.getServer().getPlayerList().getPlayer(horse.getOwnerUUID());
		if (owner == null || !horse.getUUID().toString().equals(Spin.state(owner).valkyrie)) {
			return;
		}
		SpinState n = Spin.state(owner).copy();
		n.valkyrie = "";
		n.valkyrieDeadUntil = owner.level().getGameTime() + SpinConfig.VALKYRIE_DEAD_COOLDOWN;
		Spin.save(owner, n);
		CALLS.remove(owner.getUUID());
		owner.displayClientMessage(Component.translatable("message.projecthero.spin.valkyrie_fell", QuestHorses.name(owner)).withStyle(ChatFormatting.RED), false);
	}

	/** A Valkyrie that isn't her owner's current one (an old copy from an unloaded chunk, or one that was leaving) leaves. */
	static void onLoad(Entity e) {
		if (!isValkyrie(e) || e.getServer() == null || !(e instanceof AbstractHorse h) || h.getOwnerUUID() == null) {
			return;
		}
		if (e.getTags().contains(SpinConfig.VALKYRIE_LEAVING_TAG)) {
			Leave leave = LEAVING.get(h.getOwnerUUID());
			if ((leave == null || leave.horse != h) && !carriesGoods(h)) {
				e.discard();
			}
			return;
		}
		ServerPlayer owner = e.getServer().getPlayerList().getPlayer(h.getOwnerUUID());
		if (owner != null && e.getUUID().toString().equals(Spin.state(owner).valkyrie)) {
			SpinHorses.get(e.getServer()).track(owner.getUUID(), h);
		} else {
			SpinHorses.get(e.getServer()).trackIfRecorded(h.getOwnerUUID(), h);
		}
		if (QuestHorses.isQuestHorse(e)) {
			return; // QuestHorses.onLoad decides
		}
		if (owner != null && Spin.hasPower(owner) && !e.getUUID().toString().equals(Spin.state(owner).valkyrie) && !carriesGoods(h)) {
			e.discard();
		}
	}

	/** v0.18.5: its chunk is going to sleep: remember where (owner online or not). */
	static void onUnload(Entity e) {
		if (!isValkyrie(e) || e.getServer() == null || !(e instanceof AbstractHorse h) || h.getOwnerUUID() == null
				|| e.getTags().contains(SpinConfig.VALKYRIE_LEAVING_TAG)) {
			return;
		}
		Entity.RemovalReason why = e.getRemovalReason();
		if (why == Entity.RemovalReason.UNLOADED_TO_CHUNK || why == Entity.RemovalReason.UNLOADED_WITH_PLAYER) {
			SpinHorses.get(e.getServer()).trackIfRecorded(h.getOwnerUUID(), h);
		}
	}
}
