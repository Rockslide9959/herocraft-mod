package com.projecthero.mod.viltrumite;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.viltrumite.gear.ViltrumGear;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "make the rewards better please"): who gets what from the invasion.
 *
 * <ul>
 * <li><b>Named Viltrumites:</b> everyone who really fought one ({@link ViltrumiteBossEntity#earned}: {@link #SHARE} of its health in
 * damage) gets their own full roll of its loot table, straight into the inventory, plus its trophy and its special item
 * ({@link #prizes}). Nothing lies on the ground to be grabbed by somebody else.</li>
 * <li><b>Outposts:</b> everyone who helped bring one down (broke a pylon or the core, or hurt its crew or boss) gets their own Viltrumite
 * Cache ({@code chests/viltrumite_cache}, the fortified one for fortified and boss outposts).</li>
 * <li><b>Nothing for free:</b> only the first {@link #CREW_WITH_LOOT} soldiers of an outpost carry Plating (it sends new ones for as long
 * as it stands), and beating Thragg again in his arena doesn't give his trophy and cuirass a second time.</li>
 * <li><b>Dead or logged out</b> when it is handed out: it is kept in {@link ViltrumState#pending} (saved) until they are back.</li>
 * </ul>
 */
public final class ViltrumRewards {
	/** The share of a boss's max health a player must have dealt to count as having fought it. */
	public static final float SHARE = 0.02f;
	/** The share of a soldier's health that makes a player a helper against its outpost. */
	public static final float CREW_SHARE = 0.1f;
	/** How many soldiers of one outpost carry Plating. */
	public static final int CREW_WITH_LOOT = 12;

	private ViltrumRewards() {
	}

	/** What {@code k} always leaves besides its loot table: the trophy and, for some, a special item. */
	public static List<Item> prizes(ViltrumKind k) {
		List<Item> out = new ArrayList<>();
		if (ViltrumGear.TROPHIES.containsKey(k)) {
			out.add(ViltrumGear.TROPHIES.get(k).asItem());
		}
		switch (k) {
			case THULA -> out.add(ViltrumGear.BRAID_BLADE);
			case CONQUEST -> out.add(ViltrumGear.CONQUESTS_GAUNTLET);
			case THRAGG -> out.add(ViltrumGear.REGENT_CUIRASS);
			default -> {
			}
		}
		return out;
	}

	/** A named Viltrumite died: every fighter's own share. */
	static void boss(ServerLevel level, ViltrumiteBossEntity b, DamageSource source) {
		ViltrumState st = ViltrumState.get(level);
		for (UUID u : b.earned()) {
			LootParams.Builder params = new LootParams.Builder(level).withParameter(LootContextParams.THIS_ENTITY, b)
					.withParameter(LootContextParams.ORIGIN, b.position()).withParameter(LootContextParams.DAMAGE_SOURCE, source);
			List<ItemStack> loot = new ArrayList<>(level.getServer().reloadableRegistries().getLootTable(b.getLootTable())
					.getRandomItems(params.create(LootContextParamSets.ENTITY)));
			boolean again = b.kind() == ViltrumKind.THRAGG && !st.beatThragg.add(u) && b.arena() != null;
			if (!again) {
				for (Item i : prizes(b.kind())) {
					loot.add(new ItemStack(i));
				}
			}
			give(level.getServer(), u, loot, Component.translatable("chat.projecthero.viltrum.share", Component.translatable(b.kind().langKey())));
			award(level.getServer(), u, b.kind() == ViltrumKind.SCOUT ? "viltrum_scout" : b.kind() == ViltrumKind.THRAGG ? "viltrum_thragg" : "viltrum_named");
		}
	}

	/** An outpost fell: a cache for every helper. */
	static void cache(ServerLevel level, ViltrumState.Outpost o) {
		boolean big = o.fortified || o.hasBoss();
		Vec3 at = Vec3.atCenterOf(o.core).add(0, 0.5, 0);
		ResourceKey<LootTable> table = ResourceKey.create(Registries.LOOT_TABLE, ProjectHeroMod.id(big ? "chests/viltrumite_cache_fortified" : "chests/viltrumite_cache"));
		for (UUID u : List.copyOf(o.helpers)) {
			List<ItemStack> loot = level.getServer().reloadableRegistries().getLootTable(table)
					.getRandomItems(new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, at).create(LootContextParamSets.CHEST));
			give(level.getServer(), u, loot, Component.translatable(big ? "chat.projecthero.viltrum.cache_big" : "chat.projecthero.viltrum.cache"));
			ServerPlayer p = level.getServer().getPlayerList().getPlayer(u);
			if (p != null) {
				p.giveExperiencePoints(big ? 240 : 120);
			}
			award(level.getServer(), u, "viltrum_outpost");
		}
		o.helpers.clear();
		level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, at.x, at.y, at.z, 40, 0.6, 0.8, 0.6, 0.4);
	}

	/** A soldier of an outpost died: may it drop its Plating (counts it)? Soldiers without an outpost always may. */
	static boolean crewDrops(ServerLevel level, UUID outpost) {
		ViltrumState st = ViltrumState.get(level);
		ViltrumState.Outpost o = outpost == null ? null : st.outpost(outpost);
		if (o == null) {
			return true;
		}
		if (o.crewLooted >= CREW_WITH_LOOT) {
			return false;
		}
		o.crewLooted++;
		st.setDirty();
		return true;
	}

	static void helped(ServerLevel level, UUID outpost, Collection<UUID> who) {
		ViltrumState st = ViltrumState.get(level);
		ViltrumState.Outpost o = outpost == null ? null : st.outpost(outpost);
		if (o != null && !o.collapsing) {
			o.helpers.addAll(who);
			st.setDirty();
		}
	}

	// ---------------------------------------------------------------- handing it over

	/** Gives {@code loot} to {@code u} now, or as soon as they are online and alive. */
	public static void give(MinecraftServer server, UUID u, List<ItemStack> loot, Component why) {
		ViltrumState st = ViltrumState.get(server);
		List<ItemStack> wait = st.pending.computeIfAbsent(u, k -> new ArrayList<>());
		for (ItemStack s : loot) {
			if (!s.isEmpty()) {
				wait.add(s);
			}
		}
		st.setDirty();
		ServerPlayer p = server.getPlayerList().getPlayer(u);
		if (p != null && why != null) {
			p.sendSystemMessage(why.copy().withStyle(ChatFormatting.GOLD));
		}
		deliver(server, u);
	}

	/** Every second: whoever has something waiting and can take it now. */
	static void tick(MinecraftServer server) {
		if (server.getTickCount() % 20 != 0) {
			return;
		}
		ViltrumState st = ViltrumState.get(server);
		if (!st.pending.isEmpty()) {
			for (UUID u : List.copyOf(st.pending.keySet())) {
				deliver(server, u);
			}
		}
	}

	static void deliver(MinecraftServer server, UUID u) {
		ServerPlayer p = server.getPlayerList().getPlayer(u);
		if (p == null || !p.isAlive() || p.isRemoved()) {
			return;
		}
		ViltrumState st = ViltrumState.get(server);
		List<ItemStack> loot = st.pending.remove(u);
		st.setDirty();
		if (loot == null) {
			return;
		}
		for (ItemStack s : loot) {
			boolean room = !p.hasInfiniteMaterials() || p.getInventory().getFreeSlot() >= 0; // creative deletes what doesn't fit
			if (!room || !p.getInventory().add(s) || !s.isEmpty()) {
				if (s.isEmpty()) {
					continue;
				}
				ItemEntity e = p.drop(s, false);
				if (e != null) {
					e.setNoPickUpDelay();
					e.setTarget(u); // a full inventory: at their feet, and only theirs
					e.setUnlimitedLifetime();
				}
			}
		}
		p.inventoryMenu.broadcastChanges();
	}

	private static void award(MinecraftServer server, UUID u, String id) {
		ServerPlayer p = server.getPlayerList().getPlayer(u);
		var a = server.getAdvancements().get(ProjectHeroMod.id(id));
		if (p != null && a != null) {
			p.getAdvancements().award(a, "code_trigger");
		}
	}
}
