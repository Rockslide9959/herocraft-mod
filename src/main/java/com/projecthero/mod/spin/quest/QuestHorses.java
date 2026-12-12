package com.projecthero.mod.spin.quest;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.spin.Spin;
import com.projecthero.mod.spin.SpinConfig;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2: the horse a player won the Steel Ball Run on -- the one Shift+X whistles for instead of Valkyrie. One record per player
 * in the overworld's saved data (so it keeps up while the owner is offline): which entity is the horse right now, and a snapshot of
 * it (looks, stats, name, saddle, armour).
 *
 * <p><b>Never two, never none.</b> Each horse carries a "soul" tag. When a whistle can't find it (its chunk is asleep, another
 * dimension, sent away, dead) it is made again from the snapshot under a new id; any older body with the same soul vanishes when its
 * chunk wakes ({@link #onLoad}). The snapshot is refreshed while the horse is loaded, as it unloads and before every save.
 *
 * <p><b>Death.</b> While the owner has the Spin the horse keeps its gear (nothing drops) and comes back after the usual 60 s. Without
 * the Spin it dies like any horse and drops its gear; if the owner learns the Spin again it returns with just a saddle.
 */
public final class QuestHorses extends SavedData {
	private static final String NAME = "projecthero_spin_quest_horses";
	private static final String SOUL = "projecthero_quest_horse_";

	private static final class Rec {
		String soul = "";
		/** The entity that is the horse now ("" = not in the world). */
		String uuid = "";
		boolean active;
		boolean dead;
		CompoundTag data = new CompoundTag();
	}

	private final Map<UUID, Rec> horses = new HashMap<>();

	public static QuestHorses get(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(QuestHorses::new, QuestHorses::load, null), NAME);
	}

	private static QuestHorses load(CompoundTag tag, HolderLookup.Provider registries) {
		QuestHorses q = new QuestHorses();
		CompoundTag all = tag.getCompound("horses");
		for (String key : all.getAllKeys()) {
			CompoundTag c = all.getCompound(key);
			Rec r = new Rec();
			r.soul = c.getString("soul");
			r.uuid = c.getString("uuid");
			r.active = c.getBoolean("active");
			r.dead = c.getBoolean("dead");
			r.data = c.getCompound("data");
			try {
				q.horses.put(UUID.fromString(key), r);
			} catch (IllegalArgumentException ignored) {
				// a damaged entry
			}
		}
		return q;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		CompoundTag all = new CompoundTag();
		horses.forEach((id, r) -> {
			CompoundTag c = new CompoundTag();
			c.putString("soul", r.soul);
			c.putString("uuid", r.uuid);
			c.putBoolean("active", r.active);
			c.putBoolean("dead", r.dead);
			c.put("data", r.data);
			all.put(id.toString(), c);
		});
		tag.put("horses", all);
		return tag;
	}

	// ---------------------------------------------------------------- reading

	private static String soulOf(Entity e) {
		if (!(e instanceof AbstractHorse)) {
			return null;
		}
		for (String t : e.getTags()) {
			if (t.startsWith(SOUL)) {
				return t.substring(SOUL.length());
			}
		}
		return null;
	}

	/** A horse somebody won the race on. */
	public static boolean isQuestHorse(Entity e) {
		return soulOf(e) != null;
	}

	private static Rec recOf(Entity e) {
		String soul = soulOf(e);
		if (soul == null || e.getServer() == null || ((AbstractHorse) e).getOwnerUUID() == null) {
			return null;
		}
		Rec r = get(e.getServer()).horses.get(((AbstractHorse) e).getOwnerUUID());
		return r != null && r.soul.equals(soul) ? r : null;
	}

	/** {@code player} has a quest horse (in the world or not). */
	public static boolean has(ServerPlayer player) {
		return get(player.server).horses.containsKey(player.getUUID());
	}

	/** {@code e} is an (old or current) body of {@code player}'s quest horse. */
	public static boolean isHis(ServerPlayer player, Entity e) {
		Rec r = get(player.server).horses.get(player.getUUID());
		return r != null && r.soul.equals(soulOf(e));
	}

	/** What to call the horse Shift+X brings: its name tag, "Your horse", or Valkyrie. */
	public static Component name(ServerPlayer player) {
		Rec r = get(player.server).horses.get(player.getUUID());
		if (r == null) {
			return Component.translatable("entity.projecthero.valkyrie");
		}
		if (r.data.contains("CustomName", Tag.TAG_STRING)) {
			try {
				Component c = Component.Serializer.fromJson(r.data.getString("CustomName"), player.registryAccess());
				if (c != null) {
					return c;
				}
			} catch (RuntimeException ignored) {
				// an unreadable name
			}
		}
		return Component.translatable("message.projecthero.spin_quest.your_horse");
	}

	// ---------------------------------------------------------------- the horse's life

	/** He won on {@code horse}: it is the one he whistles for from now on. */
	public static void bind(ServerPlayer player, AbstractHorse horse) {
		QuestHorses q = get(player.server);
		Rec r = new Rec();
		r.soul = Long.toString(player.getRandom().nextLong() & Long.MAX_VALUE, 36);
		clearTags(horse);
		horse.addTag(SOUL + r.soul);
		horse.setPersistenceRequired();
		r.uuid = horse.getUUID().toString();
		r.active = Spin.hasPower(player);
		r.data = snapshot(horse);
		q.horses.put(player.getUUID(), r);
		q.setDirty();
		if (r.active) {
			Spin.setValkyrie(player, r.uuid);
		}
	}

	private static void clearTags(AbstractHorse horse) {
		for (String t : java.util.List.copyOf(horse.getTags())) {
			if (t.startsWith(SOUL)) {
				horse.removeTag(t);
			}
		}
	}

	private static CompoundTag snapshot(AbstractHorse horse) {
		CompoundTag t = horse.saveWithoutId(new CompoundTag());
		for (String k : new String[] { "UUID", "Pos", "Motion", "Rotation", "Passengers", "leash", "FallDistance", "Fire", "DeathTime", "HurtTime",
				"HurtByTimestamp", "PortalCooldown", "OnGround", "TicksFrozen", "SleepingX", "SleepingY", "SleepingZ" }) {
			t.remove(k);
		}
		return t;
	}

	/** It is the live horse: remember how it looks now. */
	private static void refresh(AbstractHorse horse) {
		Rec r = recOf(horse);
		if (r != null && horse.isAlive() && r.uuid.equals(horse.getUUID().toString())) {
			r.data = snapshot(horse);
			get(horse.getServer()).setDirty();
		}
	}

	/** About to be taken out of the world on purpose (sent away, whistled from another dimension): keep it. */
	public static void stow(AbstractHorse horse) {
		refresh(horse);
		Rec r = recOf(horse);
		if (r != null && r.uuid.equals(horse.getUUID().toString())) {
			r.uuid = "";
			get(horse.getServer()).setDirty();
		}
	}

	/** The horse again from its snapshot, under a new id. Null if it couldn't be made. */
	public static AbstractHorse restore(ServerPlayer player, ServerLevel level, Vec3 at) {
		QuestHorses q = get(player.server);
		Rec r = q.horses.get(player.getUUID());
		if (r == null) {
			return null;
		}
		Horse horse = EntityType.HORSE.create(level);
		if (horse == null) {
			return null;
		}
		UUID fresh = horse.getUUID();
		horse.load(r.data.copy());
		horse.setUUID(fresh);
		horse.removeTag(SpinConfig.VALKYRIE_LEAVING_TAG);
		horse.moveTo(at.x, at.y, at.z, player.getYRot(), 0f);
		horse.setTamed(true);
		horse.setOwnerUUID(player.getUUID());
		if (r.dead || horse.getHealth() <= 0f) {
			horse.setHealth(horse.getMaxHealth());
			horse.removeAllEffects();
		}
		if (!horse.isSaddled()) {
			horse.equipSaddle(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SADDLE), null);
		}
		String old = r.uuid;
		r.uuid = fresh.toString(); // before it joins: onLoad sends away any body that isn't the current one
		if (!level.addFreshEntity(horse)) {
			r.uuid = old;
			return null;
		}
		r.dead = false;
		q.setDirty();
		Spin.setValkyrie(player, r.uuid);
		return horse;
	}

	/** v0.18.5: this body (back from being sent away, or turned round) is the horse again. */
	public static void adopt(ServerPlayer player, AbstractHorse horse) {
		QuestHorses q = get(player.server);
		Rec r = q.horses.get(player.getUUID());
		if (r != null && r.soul.equals(soulOf(horse))) {
			r.uuid = horse.getUUID().toString();
			r.dead = false;
			q.setDirty();
		}
	}

	/** He learned the Spin: the whistle is for this horse. */
	public static void onGranted(ServerPlayer player) {
		Rec r = get(player.server).horses.get(player.getUUID());
		if (r != null) {
			r.active = true;
			get(player.server).setDirty();
			Spin.setValkyrie(player, r.uuid);
		}
	}

	/** He lost the Spin: a horse that was sent away comes back to him, since he can't whistle any more. */
	public static void onRevoked(ServerPlayer player) {
		Rec r = get(player.server).horses.get(player.getUUID());
		if (r == null) {
			return;
		}
		r.active = false;
		get(player.server).setDirty();
		if (r.uuid.isEmpty() && !r.dead && player.isAlive()) {
			restore(player, player.serverLevel(), player.position());
		}
	}

	/** From {@code QuestHorseDeathMixin}, before anything drops. True = drop nothing. */
	public static boolean keepsGear(Entity e) {
		if (!isQuestHorse(e)) {
			return false;
		}
		if (e.getTags().contains(SpinConfig.VALKYRIE_LEAVING_TAG)) {
			return true; // its gear is in the snapshot already
		}
		Rec r = recOf(e);
		if (r == null || !r.uuid.equals(e.getUUID().toString())) {
			return false;
		}
		r.data = snapshot((AbstractHorse) e);
		r.dead = true;
		r.uuid = "";
		if (!r.active) {
			r.data.remove("body_armor_item"); // it falls on the ground now
			r.data.remove("SaddleItem");
		}
		get(e.getServer()).setDirty();
		return r.active;
	}

	/** An old body of a quest horse vanishes; a horse nobody's record knows becomes an ordinary one. */
	static void onLoad(Entity e) {
		if (!isQuestHorse(e) || e.getServer() == null || e.getTags().contains(SpinConfig.VALKYRIE_LEAVING_TAG)) {
			return;
		}
		Rec r = recOf(e);
		if (r == null) {
			clearTags((AbstractHorse) e);
		} else if (!r.uuid.equals(e.getUUID().toString()) && !com.projecthero.mod.spin.SpinValkyrie.carriesGoods(e)) {
			e.discard();
		}
	}

	static void onUnload(Entity e) {
		if (isQuestHorse(e) && e.getServer() != null) {
			refresh((AbstractHorse) e);
		}
	}

	/** Every loaded quest horse's snapshot, now. */
	static void refreshAll(MinecraftServer server) {
		for (Rec r : java.util.List.copyOf(get(server).horses.values())) {
			if (r.uuid.isEmpty()) {
				continue;
			}
			UUID id = UUID.fromString(r.uuid);
			for (ServerLevel level : server.getAllLevels()) {
				if (level.getEntity(id) instanceof AbstractHorse h) {
					refresh(h);
					break;
				}
			}
		}
	}

	/** The admin reset: no quest horse any more (the animal itself stays, as an ordinary horse). */
	static void forgetHorse(ServerPlayer player) {
		QuestHorses q = get(player.server);
		Rec r = q.horses.remove(player.getUUID());
		if (r == null) {
			return;
		}
		q.setDirty();
		if (!r.uuid.isEmpty()) {
			for (ServerLevel level : player.server.getAllLevels()) {
				if (level.getEntity(UUID.fromString(r.uuid)) instanceof AbstractHorse h) {
					clearTags(h);
				}
			}
		}
		Spin.setValkyrie(player, "");
	}
}
