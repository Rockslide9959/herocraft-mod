package com.projecthero.mod.saiyan.potara;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 Potara fusion, the user's pick: "You and a squadmate each wear one earring and stand close. You fuse into one stronger warrior
 * for 60 s [v0.18.5: 5 minutes]: both health bars added together, about +30% power, and a mix of both players' skins. The player who wore it first is in
 * control, and the other rides along watching. Afterwards you split and both get a cooldown."
 *
 * <p>All server-side. Two Saiyans with an earring on, within {@link PotaraConfig#RANGE} blocks in one dimension, fuse: the one who put
 * theirs on first (or the only one off cooldown first) is the <b>controller</b> and keeps their own form and Ki; the other, the
 * <b>partner</b>, becomes a spectator with the camera locked to the controller (hidden, can't be hurt, no collision, inventory left
 * alone). Their old game mode is kept in an entity tag too, so a crash or a disconnect never leaves them a spectator. The controller's
 * max health grows by the partner's (a transient modifier), and the partner's current health is added; Power % gains
 * {@link PotaraConfig#POWER_BONUS} ({@code Saiyan.power}). The fused body wears the Vegito suit with diamond protection, the controller's own armour kept safe ({@link PotaraSuit}). It ends
 * after {@link PotaraConfig#SECONDS} seconds, when the fused body would die (both halves are left at
 * {@link PotaraConfig#BEATEN_HEALTH}), or if either leaves the server or the dimension. On the split the health left is shared by max
 * health, the partner reappears beside the controller, both earrings are used up and both wait {@link PotaraConfig#COOLDOWN_MINUTES}
 * minutes. Every change is sent whole to every client ({@link PotaraSyncPayload}) for the skin, the name and the HUD clock.
 */
public final class Potara {
	private Potara() {
	}

	/** One fusion. Health numbers are the max healths at the start. */
	public record Fusion(UUID controller, UUID partner, String name, long start, long end, float controllerMax, float partnerMax) {
	}

	private static final ResourceLocation HEALTH_ID = ProjectHeroMod.id("potara_fusion_health");
	private static final String MODE_TAG = "projecthero.potara_mode.";

	/** Controller -> fusion (server). UUIDs only: nothing here holds a world or an entity. */
	private static final Map<UUID, Fusion> ACTIVE = new HashMap<>();
	/** When each wearer was first seen with an earring on (game time), for who controls. */
	private static final Map<UUID, Long> FIRST_WORN = new HashMap<>();
	private static final Map<UUID, Long> COOLDOWN = new HashMap<>();
	/** What the client was told (the client fills it from {@link PotaraSyncPayload}); read by the name and skin on that side. */
	public static final Map<UUID, PotaraSyncPayload.Entry> CLIENT = new ConcurrentHashMap<>();

	public static void initialize() {
		PotaraEarringItem.register();
		PotaraSuit.initialize(); // v0.18.5: the fused body wears the Vegito suit
		PayloadTypeRegistry.playS2C().register(PotaraSyncPayload.TYPE, PotaraSyncPayload.CODEC);
		ServerTickEvents.END_SERVER_TICK.register(Potara::tick);
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> !saveFromDeath(entity));
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> endFor(player.getServer(), player.getUUID()));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> endFor(server, handler.getPlayer().getUUID()));
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			for (Fusion f : new ArrayList<>(ACTIVE.values())) {
				split(server, f, false); // before the players are saved: nobody is left a spectator
			}
		});
		ServerPlayerEvents.JOIN.register(player -> {
			restoreLeftover(player);
			PotaraSuit.audit(player, ACTIVE.containsKey(player.getUUID())); // v0.18.5: armour kept through a crash goes back
			ServerPlayNetworking.send(player, payload());
		});
	}

	// ---------------------------------------------------------------- reading

	/** The fusion this player controls (server), or null. */
	public static Fusion controlling(Player p) {
		return ACTIVE.get(p.getUUID());
	}

	/** The fusion this player rides along in (server), or null. */
	public static Fusion ridingIn(Player p) {
		for (Fusion f : ACTIVE.values()) {
			if (f.partner.equals(p.getUUID())) {
				return f;
			}
		}
		return null;
	}

	/** Power % on top of the form: the controller's bonus, on whichever side asks. */
	public static float powerBonus(Player p) {
		boolean fused = p.level().isClientSide ? CLIENT.containsKey(p.getUUID()) : ACTIVE.containsKey(p.getUUID());
		return fused ? PotaraConfig.POWER_BONUS : 0f;
	}

	/** The fused name for a controller (both sides), or null. */
	public static Component fusedName(Player p) {
		if (p.level().isClientSide) {
			PotaraSyncPayload.Entry e = CLIENT.get(p.getUUID());
			return e == null ? null : Component.literal(e.name()).withStyle(ChatFormatting.GOLD);
		}
		Fusion f = ACTIVE.get(p.getUUID());
		return f == null ? null : Component.literal(f.name).withStyle(ChatFormatting.GOLD);
	}

	public static long cooldownLeft(Player p) {
		Long until = COOLDOWN.get(p.getUUID());
		return until == null ? 0L : Math.max(0L, until - p.level().getGameTime());
	}

	/** The first half of one name and the last two thirds of the other: Goku + Vegeta = Go + geta = Gogeta. */
	public static String fuseNames(String a, String b) {
		String head = a.substring(0, Math.max(1, (a.length() + 1) / 2));
		String tail = b.substring(b.length() / 3);
		return head + tail;
	}

	// ---------------------------------------------------------------- the tick

	public static void tick(MinecraftServer server) {
		// fusions running: keep the partner riding, end the ones that are over
		for (Fusion f : new ArrayList<>(ACTIVE.values())) {
			ServerPlayer c = server.getPlayerList().getPlayer(f.controller), q = server.getPlayerList().getPlayer(f.partner);
			if (c == null || q == null || !c.isAlive() || c.level() != q.level() || c.level().getGameTime() >= f.end) {
				split(server, f, false);
				continue;
			}
			if (q.gameMode.getGameModeForPlayer() != GameType.SPECTATOR) {
				q.setGameMode(GameType.SPECTATOR);
			}
			if (q.getCamera() != c) {
				q.setCamera(c); // sneaking out of the spectator camera is not allowed while fused
			}
		}
		// v0.18.5: the suit stays on the fused body and nowhere else; kept armour goes back to anyone not fused
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			PotaraSuit.audit(p, ACTIVE.containsKey(p.getUUID()));
		}
		// wearers: who put theirs on first, and any two close enough
		List<ServerPlayer> ready = new ArrayList<>();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			boolean wearing = PotaraEarringItem.worn(p) && PotaraEarringItem.mayWear(p) && p.isAlive() && !p.isSpectator();
			if (!wearing) {
				FIRST_WORN.remove(p.getUUID());
				continue;
			}
			FIRST_WORN.putIfAbsent(p.getUUID(), p.level().getGameTime());
			if (ACTIVE.containsKey(p.getUUID()) || ridingIn(p) != null) {
				continue;
			}
			long cool = cooldownLeft(p);
			if (cool > 0L) {
				if (p.tickCount % 40 == 0) {
					p.displayClientMessage(Component.translatable("message.projecthero.potara.cooldown", (cool + 19) / 20 / 60, ((cool + 19) / 20) % 60 < 10
							? "0" + ((cool + 19) / 20) % 60 : String.valueOf(((cool + 19) / 20) % 60)).withStyle(ChatFormatting.GRAY), true);
				}
				continue;
			}
			ready.add(p);
		}
		for (int i = 0; i < ready.size(); i++) {
			ServerPlayer a = ready.get(i);
			if (ACTIVE.containsKey(a.getUUID()) || ridingIn(a) != null) {
				continue;
			}
			for (int j = i + 1; j < ready.size(); j++) {
				ServerPlayer b = ready.get(j);
				if (b.level() == a.level() && b.distanceTo(a) <= PotaraConfig.RANGE && !ACTIVE.containsKey(b.getUUID()) && ridingIn(b) == null) {
					boolean aFirst = FIRST_WORN.getOrDefault(a.getUUID(), 0L) <= FIRST_WORN.getOrDefault(b.getUUID(), 0L);
					fuse(aFirst ? a : b, aFirst ? b : a);
					break;
				}
			}
		}
	}

	// ---------------------------------------------------------------- fusing and splitting

	/** Fuses the two now (the tick's rule, and the test hook). */
	public static Fusion fuse(ServerPlayer c, ServerPlayer q) {
		MinecraftServer server = c.getServer();
		long now = c.level().getGameTime();
		float cMax = c.getMaxHealth(), qMax = q.getMaxHealth(), qHealth = q.getHealth();
		Fusion f = new Fusion(c.getUUID(), q.getUUID(), fuseNames(c.getGameProfile().getName(), q.getGameProfile().getName()), now,
				now + PotaraConfig.TICKS, cMax, qMax);
		ACTIVE.put(c.getUUID(), f);
		// the partner rides along: a spectator locked to the fused body; the old mode survives a crash in a tag
		q.getTags().removeIf(t -> t.startsWith(MODE_TAG));
		q.addTag(MODE_TAG + q.gameMode.getGameModeForPlayer().getName());
		q.stopRiding();
		q.setGameMode(GameType.SPECTATOR);
		q.setCamera(c);
		// both health bars in one
		AttributeInstance max = c.getAttribute(Attributes.MAX_HEALTH);
		if (max != null) {
			max.removeModifier(HEALTH_ID);
			max.addTransientModifier(new AttributeModifier(HEALTH_ID, qMax, AttributeModifier.Operation.ADD_VALUE));
		}
		c.setHealth(Math.min(c.getMaxHealth(), c.getHealth() + qHealth));
		PotaraSuit.suitUp(c); // v0.18.5: their armour kept, the suit on
		flash((ServerLevel) c.level(), c.position(), 1.0f);
		Component msg = Component.translatable("message.projecthero.potara.fused", f.name).withStyle(ChatFormatting.GOLD);
		c.displayClientMessage(msg, true);
		q.displayClientMessage(msg, true);
		sync(server);
		return f;
	}

	/** Test hook: moves a running fusion's end to {@code gameTime} (the tick ends it once the clock reaches it). */
	public static void endAt(UUID controller, long gameTime) {
		Fusion f = ACTIVE.get(controller);
		if (f != null) {
			ACTIVE.put(controller, new Fusion(f.controller, f.partner, f.name, f.start, gameTime, f.controllerMax, f.partnerMax));
		}
	}

	/** Ends the fusion this player is in, either half (disconnect, dimension change). */
	public static void endFor(MinecraftServer server, UUID id) {
		for (Fusion f : new ArrayList<>(ACTIVE.values())) {
			if (f.controller.equals(id) || f.partner.equals(id)) {
				if (server != null) {
					split(server, f, false);
				} else {
					ACTIVE.remove(f.controller);
				}
			}
		}
	}

	/** The split: shares the health left, the partner comes back beside the controller, earrings used up, both on cooldown. */
	public static void split(MinecraftServer server, Fusion f, boolean beaten) {
		if (ACTIVE.remove(f.controller) == null) {
			return;
		}
		ServerPlayer c = server.getPlayerList().getPlayer(f.controller), q = server.getPlayerList().getPlayer(f.partner);
		float total = c != null ? c.getHealth() : f.controllerMax + f.partnerMax;
		float share = f.controllerMax / Math.max(1f, f.controllerMax + f.partnerMax);
		if (c != null) {
			AttributeInstance max = c.getAttribute(Attributes.MAX_HEALTH);
			if (max != null) {
				max.removeModifier(HEALTH_ID);
			}
			PotaraSuit.suitDown(c); // v0.18.5: the suit off, their own armour back
			c.setHealth(beaten ? PotaraConfig.BEATEN_HEALTH : Math.max(1f, Math.min(c.getMaxHealth(), total * share)));
			useUp(c);
			COOLDOWN.put(c.getUUID(), c.level().getGameTime() + PotaraConfig.COOLDOWN_TICKS);
			c.displayClientMessage(Component.translatable("message.projecthero.potara.split").withStyle(ChatFormatting.GOLD), true);
		}
		if (q != null) {
			restoreMode(q);
			q.setCamera(q);
			if (c != null) {
				Vec3 side = Vec3.directionFromRotation(0f, c.getYRot() + 90f).scale(1.2);
				Vec3 at = c.position().add(side);
				q.teleportTo((ServerLevel) c.level(), at.x, c.getY(), at.z, c.getYRot(), c.getXRot());
				flash((ServerLevel) c.level(), c.position().add(side.scale(0.5)), 0.6f);
			}
			q.fallDistance = 0f;
			q.setHealth(beaten ? PotaraConfig.BEATEN_HEALTH : Math.max(1f, Math.min(q.getMaxHealth(), total * (1f - share))));
			useUp(q);
			COOLDOWN.put(q.getUUID(), q.level().getGameTime() + PotaraConfig.COOLDOWN_TICKS);
			q.displayClientMessage(Component.translatable("message.projecthero.potara.split").withStyle(ChatFormatting.GOLD), true);
		}
		FIRST_WORN.remove(f.controller);
		FIRST_WORN.remove(f.partner);
		sync(server);
	}

	/** The fused body would die: split instead, both halves left low. True = the death is called off. */
	private static boolean saveFromDeath(LivingEntity e) {
		if (!(e instanceof ServerPlayer p)) {
			return false;
		}
		Fusion f = ACTIVE.get(p.getUUID());
		if (f == null) {
			return false;
		}
		p.setHealth(1f);
		split(p.getServer(), f, true);
		return true;
	}

	private static void useUp(ServerPlayer p) {
		ItemStack head = p.getItemBySlot(EquipmentSlot.HEAD);
		if (head.getItem() instanceof PotaraEarringItem) {
			p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
		}
	}

	/** Back to the game mode the tag kept (survival if it can't be read). */
	private static void restoreMode(ServerPlayer p) {
		GameType mode = GameType.SURVIVAL;
		for (String t : p.getTags()) {
			if (t.startsWith(MODE_TAG)) {
				mode = GameType.byName(t.substring(MODE_TAG.length()), GameType.SURVIVAL);
			}
		}
		p.getTags().removeIf(t -> t.startsWith(MODE_TAG));
		if (mode == GameType.SPECTATOR) {
			mode = GameType.SURVIVAL;
		}
		p.setGameMode(mode);
	}

	/** A partner who was a spectator when the server went down comes back in their own mode. */
	private static void restoreLeftover(ServerPlayer p) {
		if (ridingIn(p) == null && p.getTags().stream().anyMatch(t -> t.startsWith(MODE_TAG))) {
			restoreMode(p);
		}
	}

	private static void flash(ServerLevel level, Vec3 at, float size) {
		level.sendParticles(ParticleTypes.FLASH, at.x, at.y + 1.0, at.z, 2, 0.1, 0.2, 0.1, 0.0);
		level.sendParticles(ParticleTypes.END_ROD, at.x, at.y + 1.0, at.z, Math.round(40 * size), 0.6, 0.9, 0.6, 0.25);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.7f * size, 1.5f);
	}

	// ---------------------------------------------------------------- sync and reset

	private static PotaraSyncPayload payload() {
		List<PotaraSyncPayload.Entry> list = new ArrayList<>();
		for (Fusion f : ACTIVE.values()) {
			list.add(new PotaraSyncPayload.Entry(f.controller, f.partner, f.name, f.start, f.end));
		}
		return new PotaraSyncPayload(list);
	}

	private static void sync(MinecraftServer server) {
		if (server == null) {
			return;
		}
		PotaraSyncPayload p = payload();
		for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
			if (ServerPlayNetworking.canSend(sp, PotaraSyncPayload.TYPE)) {
				ServerPlayNetworking.send(sp, p);
			}
		}
	}

	/** {@code ServerStateReset}: the server stopped. Fusions can't outlive it (the partners' tags put them right on the next join). */
	public static void clearSessionState() {
		ACTIVE.clear();
		FIRST_WORN.clear();
		COOLDOWN.clear();
		CLIENT.clear();
	}
}
