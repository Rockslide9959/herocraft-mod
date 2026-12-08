package com.projecthero.mod.saiyan.beacon;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.jetbrains.annotations.Nullable;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.event.EventManager;
import com.projecthero.mod.hero.PowerSuppression;
import com.projecthero.mod.miraculous.pegasus.PegasusTeleport;
import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.SaiyanAbilityManager;
import com.projecthero.mod.saiyan.item.SaiyanItems;
import com.projecthero.mod.saiyan.kit.SaiyanKit;
import com.projecthero.mod.saiyan.kit.SaiyanKitConfig;
import com.projecthero.mod.saiyan.network.KiBeaconNamePayload;
import com.projecthero.mod.saiyan.network.KiMenuPayload;
import com.projecthero.mod.saiyan.network.KiTravelPayload;
import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.mars.api.MarsTrials;
import com.projecthero.mod.space.oxygen.SpaceLifeSupport;
import com.projecthero.mod.space.oxygen.SpaceOxygen;
import com.projecthero.mod.squad.SquadKnockdown;
import com.projecthero.mod.squad.SquadManager;

import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * X held: the Instant Transmission menu. It lists online squadmates and the Ki Beacons the player may use, at any distance and in any
 * dimension; picking one starts a 2-second channel (damage or moving breaks it, which costs nothing), then the jump and a 30 s cooldown.
 *
 * <p>The client only sends back an entry's id: everything is looked up and checked again here, at the pick and at the jump. Nobody goes
 * into or out of the Trials of Ares, a raid or event in progress, a dragon fight, or any of the mod's own dimensions but the planets
 * ({@link #travelBlock}, {@link #spotBlock}). A place without air asks first.
 */
public final class KiTransmission {
	private static final String WHY = "message.projecthero.saiyan.transmit.";
	private static final TicketType<ChunkPos> TICKET = TicketType.create("projecthero_ki_transmission", Comparator.comparingLong(ChunkPos::toLong), 100);

	private record Trip(String id, boolean sure, Vec3 from) {
	}

	/** The channel each player is in. */
	private static final Map<UUID, Trip> TRIPS = new ConcurrentHashMap<>();

	/** A place to arrive, beside a beacon or a squadmate. {@code air}: they are off the ground, so it needs no floor. */
	private record Goal(ServerLevel level, Vec3 at, @Nullable GlobalPos beacon, boolean air, String blocked) {
	}

	private KiTransmission() {
	}

	public static void initialize() {
		PayloadTypeRegistry.playS2C().register(KiMenuPayload.TYPE, KiMenuPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(KiBeaconNamePayload.TYPE, KiBeaconNamePayload.CODEC);
		PayloadTypeRegistry.playC2S().register(KiBeaconNamePayload.TYPE, KiBeaconNamePayload.CODEC);
		PayloadTypeRegistry.playC2S().register(KiTravelPayload.TYPE, KiTravelPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(KiTravelPayload.TYPE, (payload, context) -> pick(context.player(), payload.id(), payload.sure()));
		ServerPlayNetworking.registerGlobalReceiver(KiBeaconNamePayload.TYPE, (payload, context) -> name(context.player(), payload.pos(), payload.name()));
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, be) -> {
			if (!state.is(SaiyanItems.KI_BEACON) || !(player instanceof ServerPlayer p)) {
				return true;
			}
			KiBeacons.Beacon b = KiBeacons.get(p.server).at(GlobalPos.of(level.dimension(), pos.immutable()));
			if (b == null || KiBeacons.mayChange(b, p)) {
				return true;
			}
			p.displayClientMessage(Component.translatable("message.projecthero.ki_beacon.not_yours", b.ownerName()).withStyle(ChatFormatting.RED), true);
			return false;
		});
	}

	public static void clearSessionState() {
		TRIPS.clear();
	}

	/** The naming screen's answer. */
	public static boolean name(ServerPlayer p, BlockPos pos, String name) {
		return p.canInteractWithBlock(pos, 4.0) && p.level().hasChunkAt(pos) && p.level().getBlockState(pos).is(SaiyanItems.KI_BEACON)
				&& KiBeacons.get(p.server).rename(GlobalPos.of(p.level().dimension(), pos.immutable()), p, name);
	}

	// ---------------------------------------------------------------- who may go where

	/** One of the mod's own places that isn't a planet (a boss arena, a vision, deep space): no way in or out. */
	public static boolean sealed(ResourceKey<Level> dim) {
		return dim.location().getNamespace().equals(ProjectHeroMod.MOD_ID) && !SpaceDimensions.isPlanet(dim);
	}

	/** Why nobody can transmit from or to this spot (the end of a {@code message.projecthero.saiyan.transmit.*} key), or empty. */
	public static String spotBlock(ServerLevel level, BlockPos at) {
		if (sealed(level.dimension())) {
			return "sealed";
		}
		if (level.getDragonFight() != null && (!level.getDragonFight().hasPreviouslyKilledDragon() || !level.getDragons().isEmpty())) {
			return "fight";
		}
		return EventManager.at(level, at) != null ? "fight" : "";
	}

	/** Why this player, as the traveller or the one travelled to, can't be part of it, or empty. */
	public static String travelBlock(ServerPlayer p) {
		if (MarsTrials.captive(p)) {
			return "captive";
		}
		if (EventManager.forPlayer(p) != null || com.projecthero.mod.thoracquire.TrialOfAsgard.running(p.getUUID()) != null
				|| com.projecthero.mod.shazam.journey.ShazamJourney.inJourney(p) || com.projecthero.mod.galactus.cinematic.GalactusCinematics.held(p)
				|| com.projecthero.mod.hulk.HulkMind.inSession(p) || com.projecthero.mod.blackpanther.plane.AncestralPlane.inPlane(p)) {
			return "fight";
		}
		return spotBlock(p.serverLevel(), p.blockPosition());
	}

	/** The traveller's own state on top of that. */
	private static String selfBlock(ServerPlayer p) {
		return SquadKnockdown.isKnocked(p) || p.isSleeping() || p.isPassenger() || p.isFallFlying() ? "busy" : travelBlock(p);
	}

	/** They would be out of breath there: no air, and no power, suit, or helmet with a tank to live on. */
	private static boolean airless(ServerPlayer p, ServerLevel level, double y) {
		return SpaceDimensions.airThinness(level.dimension(), y) > 0f && SpaceLifeSupport.of(p) == SpaceLifeSupport.Kind.NONE
				&& !(p.getItemBySlot(EquipmentSlot.HEAD).is(com.projecthero.mod.space.SpaceItems.SPACE_HELMET)
						&& !SpaceOxygen.bestTank(p.getInventory()).isEmpty());
	}

	/** A beacon's id in the menu. */
	public static String id(GlobalPos at) {
		return "b/" + at.dimension().location() + "/" + at.pos().asLong();
	}

	/** The entry with this id as it stands now, or null if it isn't theirs to use or no longer exists. */
	@Nullable
	private static Goal goal(ServerPlayer p, String id) {
		if (id.startsWith("m/")) {
			for (ServerPlayer m : mates(p)) {
				if (id.equals("m/" + m.getUUID())) {
					return new Goal(m.serverLevel(), m.position(), null, !m.onGround(), travelBlock(m));
				}
			}
			return null;
		}
		for (KiBeacons.Beacon b : KiBeacons.get(p.server).usable(p)) {
			ServerLevel level = p.server.getLevel(b.at().dimension());
			if (level != null && id.equals(id(b.at()))) {
				return new Goal(level, Vec3.atBottomCenterOf(b.at().pos()), b.at(), false, spotBlock(level, b.at().pos()));
			}
		}
		return null;
	}

	private static List<ServerPlayer> mates(ServerPlayer p) {
		List<ServerPlayer> out = new ArrayList<>();
		SquadManager squads = SquadManager.get(p.server);
		for (ServerPlayer m : p.server.getPlayerList().getPlayers()) {
			if (m != p && m.isAlive() && !m.isSpectator() && squads.sameSquad(p.getUUID(), m.getUUID())) {
				out.add(m);
			}
		}
		return out;
	}

	// ---------------------------------------------------------------- the menu

	/** Everything the menu shows {@code p}. */
	public static KiMenuPayload menu(ServerPlayer p) {
		List<KiMenuPayload.Entry> list = new ArrayList<>();
		for (ServerPlayer m : mates(p)) {
			add(list, p, "m/" + m.getUUID(), m.getGameProfile().getName(), "");
		}
		for (KiBeacons.Beacon b : KiBeacons.get(p.server).usable(p)) {
			add(list, p, id(b.at()), b.name(), b.owner().equals(p.getUUID()) ? "" : b.ownerName());
		}
		String why = selfBlock(p);
		return new KiMenuPayload(list, Saiyan.cooldownRemaining(p, SaiyanKit.TRANSMIT), why.isEmpty() ? "" : WHY + "self." + why);
	}

	private static void add(List<KiMenuPayload.Entry> list, ServerPlayer p, String id, String name, String owner) {
		Goal g = goal(p, id);
		if (g != null) {
			int far = g.level == p.level() ? (int) Math.round(g.at.distanceTo(p.position())) : -1;
			list.add(new KiMenuPayload.Entry(id, name, owner, g.level.dimension().location().toString(), far, g.blocked.isEmpty() ? "" : WHY + g.blocked,
					airless(p, g.level, g.at.y)));
		}
	}

	public static void open(ServerPlayer p) {
		if (p.connection != null) {
			ServerPlayNetworking.send(p, menu(p));
		}
	}

	/** A click in the menu. True if the channel began. */
	public static boolean pick(ServerPlayer p, String id, boolean sure) {
		if (!SaiyanAbilityManager.hasContext(p) || !SaiyanAbilityManager.canAct(p) || Saiyan.form(p).ape() || Saiyan.charging(p) || PowerSuppression.refuse(p)) {
			return false;
		}
		int wait = Saiyan.cooldownRemaining(p, SaiyanKit.TRANSMIT);
		if (wait > 0) {
			return no(p, "wait", (wait + 19) / 20);
		}
		Goal g = check(p, id, sure);
		if (g == null) {
			return false;
		}
		if (!p.onGround() && !p.isInWater() && !p.getAbilities().flying) {
			return no(p, "still");
		}
		ChunkPos c = new ChunkPos(BlockPos.containing(g.at));
		g.level.getChunkSource().addRegionTicket(TICKET, c, 2, c); // it loads while they concentrate
		TRIPS.put(p.getUUID(), new Trip(id, sure, p.position()));
		SaiyanKit.channel(p);
		return true;
	}

	/** Where this trip goes if it is allowed right now; otherwise it tells them why not. */
	@Nullable
	private static Goal check(ServerPlayer p, String id, boolean sure) {
		String self = selfBlock(p);
		Goal g = goal(p, id);
		if (!self.isEmpty()) {
			no(p, "self." + self);
		} else if (g == null) {
			no(p, "gone");
		} else if (!g.blocked.isEmpty()) {
			no(p, g.blocked);
		} else if (!sure && airless(p, g.level, g.at.y)) {
			no(p, "no_air");
		} else {
			return g;
		}
		return null;
	}

	private static boolean no(ServerPlayer p, String why, Object... args) {
		p.displayClientMessage(Component.translatable(WHY + why, args).withStyle(ChatFormatting.RED), true);
		return false;
	}

	/** Hurt or moved while concentrating. */
	public static void interrupt(ServerPlayer p) {
		if (SaiyanKit.TRANSMIT.equals(SaiyanKit.running(p))) {
			SaiyanKit.cancel(p);
			no(p, "broken");
		}
	}

	/** Every tick of the channel. */
	public static void tick(ServerPlayer p, long age) {
		Trip t = TRIPS.get(p.getUUID());
		if (t == null || p.position().distanceTo(t.from) > SaiyanKitConfig.TRANSMIT_STILL) {
			interrupt(p);
			return;
		}
		if (age < SaiyanKitConfig.TRANSMIT_CHANNEL) {
			return;
		}
		SaiyanKit.cancel(p);
		TRIPS.remove(p.getUUID());
		Goal g = PowerSuppression.refuse(p) ? null : check(p, t.id, t.sure);
		if (g == null) {
			return;
		}
		g.level.getChunk(BlockPos.containing(g.at));
		if (g.beacon != null && !g.level.getBlockState(g.beacon.pos()).is(SaiyanItems.KI_BEACON)) {
			KiBeacons.get(p.server).remove(g.beacon);
			no(p, "gone");
			return;
		}
		Vec3 spot = arrival(p, g);
		if (spot == null) {
			no(p, "no_room");
			return;
		}
		Saiyan.startCooldown(p, SaiyanKit.TRANSMIT, SaiyanKitConfig.TRANSMIT_COOLDOWN);
		Vec3 face = g.at.subtract(spot);
		SaiyanKit.transmit(p, g.level, spot, (float) Math.toDegrees(Math.atan2(-face.x, face.z)), 0f);
	}

	/** Beside the beacon or the squadmate: room to stand, nothing harmful, ground underfoot (or the air, if that is where they are). */
	@Nullable
	private static Vec3 arrival(ServerPlayer p, Goal g) {
		for (double r : new double[] { 1.5, 2.5, 3.5 }) {
			for (int up : new int[] { 0, 1, -1, 2, -2 }) {
				for (int k = 0; k < 8; k++) {
					Vec3 at = g.at.add(Math.cos(k * Math.PI / 4) * r, up, Math.sin(k * Math.PI / 4) * r);
					g.level.getChunk(BlockPos.containing(at));
					if (good(p, g, at)) {
						return at;
					}
				}
			}
		}
		Vec3 top = g.at.add(0, g.beacon != null ? 15.0 / 16.0 : 0.0, 0);
		return good(p, g, top) ? top : null;
	}

	private static boolean good(ServerPlayer p, Goal g, Vec3 at) {
		boolean water = g.level.getFluidState(BlockPos.containing(at)).is(FluidTags.WATER);
		return PegasusTeleport.fits(g.level, p, at) && SaiyanKit.harmless(g.level, at, g.air || water);
	}
}
