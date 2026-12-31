package com.projecthero.mod.ironman.crate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.item.HulkbusterUplinkItem;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.item.SuitcaseContents;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * v0.16.7 (user): "the uplink is reusable and the suit goes back to orbit". Where a Hulkbuster I lives while it is in
 * orbit: a server-wide {@link SavedData} (on the overworld, like {@code StarkSuitReturnQueue}) of <b>orbit slots</b>.
 *
 * <p>Why a server store and not the Uplink item itself (the decision): the suit has to get back to orbit from places the
 * Uplink can't be reached -- a fold while the Uplink sits in a chest, a crate reaching the top of its lift while its
 * owner is offline, a wreck recalled by someone else's key. So the real four stacks (integrity, per-part damage and
 * charge on them, every component) live here, and the {@link IronManItems#HULKBUSTER_UPLINK Uplink} is only a <b>key</b>:
 * the slot id plus a generation number in its {@code custom_data}. Every piece of the suit carries the slot id too, so
 * whatever brings the suit back up (a fold, a recall, a crate cleared away) knows which slot it goes into.
 *
 * <p>Anti-dupe: the stacks are only ever <em>moved</em> (orbit -> crate / pod -> worn / Sentry -> crate -> orbit), never
 * copied; a slot holds them or it doesn't ({@link Slot#inOrbit}). Copying the Uplink (creative) copies a key, not a suit.
 * A lost Uplink is replaced at a Suit Platform ("Re-link"), which bumps the slot's generation: every older key goes dead,
 * so there is only ever one live key.
 */
public final class HulkbusterOrbit extends SavedData {
	private static final String FILE_ID = ProjectHeroMod.MOD_ID + "_hulkbuster_orbit";
	/** custom_data keys: the slot id (on the Uplink and on every piece) and the key's generation (on the Uplink). */
	public static final String LINK_KEY = "projecthero_hb_orbit", GEN_KEY = "projecthero_hb_orbit_gen";
	/** custom_data keys of the Uplink's last-known view (for the tooltip): 1 in orbit, 2 down, 3 unlinked; integrity %. */
	public static final String VIEW_KEY = "projecthero_hb_view", PCT_KEY = "projecthero_hb_pct";
	public static final int VIEW_ORBIT = 1, VIEW_DOWN = 2, VIEW_UNLINKED = 3;
	/** v0.17.7 (user) the Uplink HUD line: called since it left the platform, its integrity % and pod charges (the last known). */
	public static final String HUD_CALLED_KEY = "projecthero_hb_called", HUD_PCT_KEY = "projecthero_hb_hud_pct", HUD_PODS_KEY = "projecthero_hb_hud_pods";

	/** One orbiting (or deployed) Hulkbuster. */
	public static final class Slot {
		public final UUID id;
		/** v0.18.11 (user): which suit waits here: the Hulkbuster I, or the Hulkbuster V2. A slot never changes suits. */
		public final String suit;
		public UUID owner;
		public int gen;
		/** True while the four stacks are up here; false while the suit is down (crate, pod, worn, Sentry). */
		public boolean inOrbit;
		/** Helmet, chest, legs, boots (empty while down). */
		public final ItemStack[] stacks = { ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY };
		public float integrity;
		/** v0.17.7 (user): called down at least once since it left the suit platform (a racked suit gets a fresh slot). */
		public boolean called;

		Slot(UUID id, UUID owner, String suit) {
			this.id = id;
			this.suit = suit;
			this.owner = owner;
		}

		public List<ItemStack> pieces() {
			List<ItemStack> out = new ArrayList<>();
			for (ItemStack s : stacks) {
				if (!s.isEmpty()) {
					out.add(s);
				}
			}
			return out;
		}

		/** The suit's charge (the emptiest piece's). */
		public float energy() {
			float e = IronManEnergy.capacity(suit);
			for (ItemStack s : stacks) {
				if (!s.isEmpty()) {
					e = Math.min(e, IronManEnergy.stackEnergy(s, suit));
				}
			}
			return e;
		}

		public int integrityPct() {
			return Math.round(100f * integrity / Math.max(1f, IronManEnergy.maxIntegrity(suit)));
		}
	}

	private final Map<UUID, Slot> slots = new LinkedHashMap<>();

	private static final SavedData.Factory<HulkbusterOrbit> FACTORY = new SavedData.Factory<>(HulkbusterOrbit::new, HulkbusterOrbit::load,
			DataFixTypes.SAVED_DATA_RANDOM_SEQUENCES);

	public static HulkbusterOrbit get(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(FACTORY, FILE_ID);
	}

	// ------------------------------------------------------------------ slots

	public Slot slot(UUID id) {
		return id == null ? null : slots.get(id);
	}

	public java.util.Collection<Slot> all() {
		return Collections.unmodifiableCollection(slots.values());
	}

	/** A new slot for {@code owner} holding {@code pieces} in orbit (each piece stamped with the slot). */
	public Slot create(UUID owner, List<ItemStack> pieces, float integrity) {
		Slot s = new Slot(UUID.randomUUID(), owner, suitOf(pieces));
		slots.put(s.id, s);
		store(s, pieces, integrity);
		return s;
	}

	/** v0.18.11 Extremis: a slot for a suit that is still down here (it never had an Uplink): it goes up into this one. */
	public Slot open(UUID owner, String suit) {
		Slot s = new Slot(UUID.randomUUID(), owner, suit);
		s.called = true;
		slots.put(s.id, s);
		setDirty();
		return s;
	}

	/** The suit these pieces are of (the Hulkbuster I if they say nothing). */
	public static String suitOf(List<ItemStack> pieces) {
		for (ItemStack p : pieces) {
			if (p.getItem() instanceof com.projecthero.mod.ironman.item.IronManArmorItem a) {
				return a.suitId();
			}
		}
		return HulkbusterCrate.SUIT_ID;
	}

	/** The slot these pieces are stamped with, if it is one for their suit; else null. */
	public Slot slotOfPieces(List<ItemStack> pieces) {
		Slot s = slot(linkOf(pieces));
		return s != null && s.suit.equals(suitOf(pieces)) ? s : null;
	}

	/** The four stacks go up into {@code s} (stamped with their shared charge and {@code integrity}). */
	public void store(Slot s, List<ItemStack> pieces, float integrity) {
		float energy = IronManEnergy.capacity(s.suit);
		for (ItemStack p : pieces) {
			if (p.getItem() instanceof ArmorItem && !p.isEmpty()) {
				energy = Math.min(energy, IronManEnergy.stackEnergy(p, s.suit));
			}
		}
		for (ItemStack p : pieces) {
			if (p.getItem() instanceof ArmorItem a && !p.isEmpty()) {
				int i = SuitcaseContents.slotOf(a.getType());
				if (i >= 0) {
					IronManEnergy.stampStack(p, energy, integrity);
					link(p, s.id);
					s.stacks[i] = p;
				}
			}
		}
		s.integrity = integrity;
		s.inOrbit = true;
		setDirty();
	}

	/** The suit leaves orbit: its stacks (taken out of the slot), the slot staying as "down". */
	public List<ItemStack> takeDown(Slot s) {
		List<ItemStack> out = s.pieces();
		for (int i = 0; i < 4; i++) {
			s.stacks[i] = ItemStack.EMPTY;
		}
		s.inOrbit = false;
		s.called = true; // every call takes it down
		setDirty();
		return out;
	}

	/** The slot is closed (the suit was racked on a platform): its pieces stop carrying it. */
	public void remove(Slot s) {
		slots.remove(s.id);
		setDirty();
	}

	/** A new key generation (Re-link): every older Uplink for {@code s} goes dead. */
	public int bump(Slot s) {
		s.gen++;
		setDirty();
		return s.gen;
	}

	// ------------------------------------------------------------------ the custom_data stamps

	/** Stamp {@code piece} with the slot it belongs to. */
	public static void link(ItemStack piece, UUID id) {
		CustomData.update(DataComponents.CUSTOM_DATA, piece, tag -> tag.putUUID(LINK_KEY, id));
	}

	/** Drop a piece's (or a key's) slot stamp. */
	public static void unlink(ItemStack stack) {
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		if (data != null && (data.contains(LINK_KEY) || data.contains(GEN_KEY) || data.contains(VIEW_KEY))) {
			CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
				tag.remove(LINK_KEY);
				tag.remove(GEN_KEY);
				tag.remove(VIEW_KEY);
				tag.remove(PCT_KEY);
			});
		}
	}

	/** The slot a piece / key carries, or null. */
	public static UUID linkOf(ItemStack stack) {
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		if (data == null || !data.contains(LINK_KEY)) {
			return null;
		}
		CompoundTag tag = data.copyTag();
		return tag.hasUUID(LINK_KEY) ? tag.getUUID(LINK_KEY) : null;
	}

	/** The slot linked by any of {@code pieces}, or null. */
	public static UUID linkOf(List<ItemStack> pieces) {
		for (ItemStack p : pieces) {
			UUID id = linkOf(p);
			if (id != null) {
				return id;
			}
		}
		return null;
	}

	public static int genOf(ItemStack key) {
		CustomData data = key.get(DataComponents.CUSTOM_DATA);
		return data == null ? 0 : data.copyTag().getInt(GEN_KEY);
	}

	/** Make {@code key} (an Uplink) the live key of {@code s}. */
	public static void bindKey(ItemStack key, Slot s) {
		key.remove(DataComponents.CONTAINER); // a key, not a case (an older Uplink held the stacks itself)
		CustomData.update(DataComponents.CUSTOM_DATA, key, tag -> {
			tag.putUUID(LINK_KEY, s.id);
			tag.putInt(GEN_KEY, s.gen);
		});
		view(key, s);
	}

	/** Is {@code key} an Uplink bound to some slot (live or not)? */
	public static boolean isKey(ItemStack key) {
		return HulkbusterUplinkItem.suitOf(key) != null && linkOf(key) != null;
	}

	/** The slot {@code key} is the LIVE key of (right id and generation), or null. */
	public Slot slotOfKey(ItemStack key) {
		String suit = HulkbusterUplinkItem.suitOf(key);
		if (suit == null) {
			return null;
		}
		Slot s = slot(linkOf(key));
		return s != null && s.gen == genOf(key) && s.suit.equals(suit) ? s : null;
	}

	/** Refresh the key's tooltip view (only written when it changed, so nothing re-syncs every tick). */
	public static void view(ItemStack key, Slot s) {
		int v = s == null ? VIEW_UNLINKED : s.inOrbit ? VIEW_ORBIT : VIEW_DOWN;
		int pct = s == null || !s.inOrbit ? -1 : s.integrityPct();
		CustomData data = key.get(DataComponents.CUSTOM_DATA);
		CompoundTag tag = data == null ? new CompoundTag() : data.copyTag();
		if (tag.getInt(VIEW_KEY) == v && (!tag.contains(PCT_KEY) ? -1 : tag.getInt(PCT_KEY)) == pct) {
			return;
		}
		CustomData.update(DataComponents.CUSTOM_DATA, key, t -> {
			t.putInt(VIEW_KEY, v);
			if (pct >= 0) {
				t.putInt(PCT_KEY, pct);
			} else {
				t.remove(PCT_KEY);
			}
		});
	}

	/**
	 * v0.17.7 (user: "show that it is available ... it should also show its armour integrity and how many pods it has remaining but
	 * it should only show this information if the hulkbuster has been called once already since being taken out of the suit platform"):
	 * stamp the Uplink with what its HUD line shows -- called or not, and (once called) the suit's integrity % and pod charges, read
	 * from orbit, from the owner wearing it, or from it standing as a Sentry nearby; otherwise the last known values stay. Only
	 * written when something changed, so the item does not re-sync every second.
	 */
	public static void hudView(ItemStack key, Slot s, ServerPlayer owner) {
		boolean called = s != null && s.called;
		int pct = -1, pods = -1;
		if (s != null) {
			long now = owner.level().getGameTime();
			float max = Math.max(1f, IronManEnergy.maxIntegrity(s.suit));
			if (s.inOrbit) {
				pct = s.integrityPct();
				pods = com.projecthero.mod.ironman.HulkbusterParts.podCharges(s.stacks[1], now);
			} else if (com.projecthero.mod.ironman.IronManArmor.wearingFullSuit(owner, s.suit)
					&& s.id.equals(linkOf(owner.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST)))) {
				pct = Math.round(100f * IronManEnergy.integrity(owner, s.suit) / max);
				pods = com.projecthero.mod.ironman.HulkbusterParts.podCharges(owner);
			} else {
				for (com.projecthero.mod.ironman.entity.IronManSentryEntity e : owner.serverLevel().getEntitiesOfClass(
						com.projecthero.mod.ironman.entity.IronManSentryEntity.class, owner.getBoundingBox().inflate(128.0),
						x -> s.suit.equals(x.suitId()) && s.id.equals(linkOf(x.stack(1))))) {
					pct = Math.round(100f * e.integrity() / max);
					pods = com.projecthero.mod.ironman.HulkbusterParts.podCharges(e.stack(1), now);
					break;
				}
			}
		}
		CustomData data = key.get(DataComponents.CUSTOM_DATA);
		CompoundTag tag = data == null ? new CompoundTag() : data.copyTag();
		int oldPct = tag.contains(HUD_PCT_KEY) ? tag.getInt(HUD_PCT_KEY) : -1, oldPods = tag.contains(HUD_PODS_KEY) ? tag.getInt(HUD_PODS_KEY) : -1;
		int newPct = !called ? -1 : pct >= 0 ? Math.max(0, Math.min(100, pct)) : oldPct;
		int newPods = !called ? -1 : pods >= 0 ? pods : oldPods;
		if (tag.getBoolean(HUD_CALLED_KEY) == called && oldPct == newPct && oldPods == newPods) {
			return;
		}
		CustomData.update(DataComponents.CUSTOM_DATA, key, t -> {
			if (called) {
				t.putBoolean(HUD_CALLED_KEY, true);
			} else {
				t.remove(HUD_CALLED_KEY);
			}
			if (newPct >= 0) {
				t.putInt(HUD_PCT_KEY, newPct);
			} else {
				t.remove(HUD_PCT_KEY);
			}
			if (newPods >= 0) {
				t.putInt(HUD_PODS_KEY, newPods);
			} else {
				t.remove(HUD_PODS_KEY);
			}
		});
	}

	/** Does {@code player} carry a live key of {@code s}? */
	public boolean carriesKey(ServerPlayer player, Slot s) {
		for (ItemStack st : player.getInventory().items) {
			if (slotOfKey(st) == s) {
				return true;
			}
		}
		for (ItemStack st : player.getInventory().offhand) {
			if (slotOfKey(st) == s) {
				return true;
			}
		}
		return false;
	}

	/** {@code owner}'s first slot whose live key they don't carry (Re-link offers it), or null. */
	public Slot keyless(ServerPlayer owner) {
		for (Slot s : slots.values()) {
			if (owner.getUUID().equals(s.owner) && !carriesKey(owner, s)) {
				return s;
			}
		}
		return null;
	}

	// ------------------------------------------------------------------ save / load

	/** Public for the gametests. */
	public static HulkbusterOrbit load(CompoundTag tag, HolderLookup.Provider registries) {
		HulkbusterOrbit o = new HulkbusterOrbit();
		ListTag list = tag.getList("Slots", Tag.TAG_COMPOUND);
		for (int i = 0; i < list.size(); i++) {
			CompoundTag t = list.getCompound(i);
			if (!t.hasUUID("Id")) {
				continue;
			}
			Slot s = new Slot(t.getUUID("Id"), t.hasUUID("Owner") ? t.getUUID("Owner") : null,
					t.contains("Suit") ? t.getString("Suit") : HulkbusterCrate.SUIT_ID); // before v0.18.11 only the Hulkbuster I could be up here
			s.gen = t.getInt("Gen");
			s.inOrbit = t.getBoolean("InOrbit");
			s.called = t.getBoolean("Called");
			// v0.17.7: saved against a different max (or before the max was saved) = rescaled proportionally
			s.integrity = com.projecthero.mod.ironman.IronManEnergy.rescale(s.suit, t.getFloat("Integrity"),
					t.contains("IntegrityMax") ? t.getFloat("IntegrityMax") : null);
			ListTag pieces = t.getList("Pieces", Tag.TAG_COMPOUND);
			for (int k = 0; k < 4 && k < pieces.size(); k++) {
				s.stacks[k] = ItemStack.parseOptional(registries, pieces.getCompound(k));
			}
			o.slots.put(s.id, s);
		}
		return o;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		ListTag list = new ListTag();
		for (Slot s : slots.values()) {
			CompoundTag t = new CompoundTag();
			t.putUUID("Id", s.id);
			if (s.owner != null) {
				t.putUUID("Owner", s.owner);
			}
			t.putString("Suit", s.suit);
			t.putInt("Gen", s.gen);
			t.putBoolean("InOrbit", s.inOrbit);
			t.putBoolean("Called", s.called);
			t.putFloat("Integrity", s.integrity);
			t.putFloat("IntegrityMax", com.projecthero.mod.ironman.IronManEnergy.maxIntegrity(s.suit)); // v0.17.7
			ListTag pieces = new ListTag();
			for (ItemStack st : s.stacks) {
				pieces.add(st.isEmpty() ? new CompoundTag() : st.save(registries));
			}
			t.put("Pieces", pieces);
			list.add(t);
		}
		tag.put("Slots", list);
		return tag;
	}
}
