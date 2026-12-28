package com.projecthero.mod.incursion.machines;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.cinematic.Cinematics;
import com.projecthero.mod.doctordoom.DoomFx;
import com.projecthero.mod.doctordoom.entity.DoombotEntity;
import com.projecthero.mod.incursion.IncursionConfig;
import com.projecthero.mod.incursion.IncursionState;
import com.projecthero.mod.incursion.entity.DoombotCaptainEntity;
import com.projecthero.mod.incursion.latveria.LatveriaLab;
import com.projecthero.mod.incursion.latveria.LatveriaSite;
import com.projecthero.mod.incursion.other.OtherEarth;
import com.projecthero.mod.incursion.other.SuperiorEntity;
import com.projecthero.mod.space.SpaceDimensions;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11, The Incursion part 6: Doom's two machines. They stand in his laboratory ({@link LatveriaLab}); whoever lifts one sets off the alarm. One is
 * carried on a player's back, slowly and without teleporting, one at a time; one goes near the world's spawn, the other on the square of the other
 * Earth. Started within ten seconds of each other they hold the crash off ({@link Defence}). If the Superior Spider-Man is against the players he
 * comes for the machine ({@link Thief}).
 */
public final class Machines {
	/** What somebody carries: 0 nothing, 1 or 2 that machine. */
	public static final AttachmentType<Integer> CARRIES = AttachmentRegistry.create(ProjectHeroMod.id("incursion_carries"), b -> b.initializer(() -> 0).syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all()));
	/** How near the spawn one goes; how near if the spawn itself is under water or a roof. */
	public static final int NEAR = 16, FAR = 64, TOGETHER = 200, NEW_ONE = 12000;
	private static final int LIES = 6000;
	private static final double JUMP = 24;
	private static final ResourceLocation SLOW = ProjectHeroMod.id("incursion_machine");
	private static final MachineEntity[] OUT = new MachineEntity[2];
	private static final int[] ARMED = new int[2], LAIN = new int[2];
	private static final UUID[] CARRIER = new UUID[2];
	private static final Map<UUID, GlobalPos> LAST = new HashMap<>();
	private static final Map<UUID, Vec3> SPOT = new HashMap<>();
	private static final List<UUID> BOTS = new ArrayList<>();
	private static int more;

	private Machines() {
	}

	public static void initialize() {
		MachineItems.initialize();
		commands();
		MachineScenes.initialize();
		PayloadTypeRegistry.playS2C().register(MachinePayload.TYPE, MachinePayload.CODEC);
		Defence.initialize();
		UseBlockCallback.EVENT.register((p, level, hand, hit) -> {
			if (p.isSpectator() || p.getAttachedOrElse(CARRIES, 0) == 0 || hand != net.minecraft.world.InteractionHand.MAIN_HAND) {
				return InteractionResult.PASS;
			}
			if (p instanceof ServerPlayer sp && hit.getDirection() == Direction.UP) {
				place(sp, hit.getBlockPos().above());
			}
			return hit.getDirection() == Direction.UP ? InteractionResult.sidedSuccess(level.isClientSide) : InteractionResult.PASS;
		});
		ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> {
			int i = carried(h.getPlayer());
			if (i >= 0) {
				back(s, i);
			}
			LAST.remove(h.getPlayer().getUUID());
			SPOT.remove(h.getPlayer().getUUID());
		});
	}

	public static void clearStatics() {
		OUT[0] = OUT[1] = null;
		CARRIER[0] = CARRIER[1] = null;
		ARMED[0] = ARMED[1] = LAIN[0] = LAIN[1] = more = 0;
		LAST.clear();
		SPOT.clear();
		BOTS.clear();
		Defence.clear();
		Thief.clear();
	}

	public static MachineState state(MinecraftServer server) {
		return IncursionState.get(server).machines;
	}

	static void dirty(MinecraftServer server) {
		IncursionState.get(server).setDirty();
	}

	/** Which machine {@code p} carries, or -1. */
	public static int carried(ServerPlayer p) {
		return p.getUUID().equals(CARRIER[0]) ? 0 : p.getUUID().equals(CARRIER[1]) ? 1 : -1;
	}

	static ServerPlayer carrier(MinecraftServer server, int i) {
		return CARRIER[i] == null ? null : server.getPlayerList().getPlayer(CARRIER[i]);
	}

	static MachineEntity out(int i) {
		return OUT[i] == null || OUT[i].isRemoved() ? null : OUT[i];
	}

	static void say(ServerPlayer p, String key, ChatFormatting how, Object... args) {
		p.displayClientMessage(Component.translatable("message.projecthero.machines." + key, args).withStyle(how), true);
	}

	public static void tell(MinecraftServer server, String key, ChatFormatting how, Object... args) {
		server.getPlayerList().broadcastSystemMessage(Component.translatable("message.projecthero.machines." + key, args).withStyle(how), false);
	}

	/** Side 0 is home, 1 the other Earth. */
	static ServerLevel level(MinecraftServer server, int side) {
		return side == 0 ? server.overworld() : OtherEarth.level(server);
	}

	// ================================================================ every tick

	public static void serverTick(MinecraftServer server) {
		IncursionState st = IncursionState.get(server);
		MachineState m = st.machines;
		if (!IncursionConfig.get().machines) {
			if (OUT[0] != null || OUT[1] != null || CARRIER[0] != null || CARRIER[1] != null) {
				ended(server);
			}
			return;
		}
		Defence.tick(server, st, m);
		for (int i = 0; i < 2; i++) {
			one(server, m, i);
		}
		if (!m.running()) {
			Thief.tick(server, st, m);
		}
		lab(server, m);
		LAST.clear();
		for (int i = 0; i < 2; i++) {
			if (carrier(server, i) instanceof ServerPlayer p) {
				LAST.put(p.getUUID(), GlobalPos.of(p.level().dimension(), p.blockPosition()));
				SPOT.put(p.getUUID(), p.position());
			}
		}
	}

	private static void one(MinecraftServer server, MachineState m, int i) {
		switch (m.where[i]) {
			case MachineState.LAB -> {
				ServerLevel l = LatveriaSite.home(server);
				if (l == null || m.lost) {
					remove(i);
					return;
				}
				stands(l, LatveriaLab.place(l, LatveriaLab.MACHINES[i]), i);
			}
			case MachineState.CARRIED -> carry(server, m, i);
			case MachineState.LIES -> {
				ServerLevel l = level(server, m.there[i] ? 1 : 0);
				stands(l, Vec3.atBottomCenterOf(m.at[i]), i);
				if (++LAIN[i] > LIES && !server.getPlayerList().getPlayers().isEmpty()) {
					back(server, i);
				}
			}
			case MachineState.HOME, MachineState.THERE -> {
				stands(level(server, m.where[i] - MachineState.HOME), Vec3.atBottomCenterOf(m.at[i]), i);
				if (OUT[i] != null && !m.running()) {
					if (ARMED[i] > 0 && --ARMED[i] == 0) {
						tell(server, "too_slow", ChatFormatting.RED);
					}
					OUT[i].work(ARMED[i] > 0 ? MachineEntity.ARMED : MachineEntity.QUIET);
				}
			}
			case MachineState.STOLEN -> remove(i);
			default -> {
				remove(i);
				if (!m.lost && !server.getPlayerList().getPlayers().isEmpty() && --m.wait[i] <= 0) {
					m.where[i] = MachineState.LAB;
					dirty(server);
					tell(server, "new_one", ChatFormatting.GREEN);
				}
			}
		}
	}

	/** Its entity, wherever its place is loaded. */
	private static void stands(ServerLevel level, Vec3 at, int i) {
		if (out(i) instanceof MachineEntity e) {
			if (e.level() == level && e.position().distanceToSqr(at) < 0.01) {
				return;
			}
			remove(i);
		}
		if (level.isPositionEntityTicking(BlockPos.containing(at))) {
			OUT[i] = MachineEntity.create(level, at, i);
		}
	}

	private static void remove(int i) {
		if (OUT[i] != null) {
			OUT[i].discard();
			OUT[i] = null;
		}
	}

	// ================================================================ on somebody's back

	private static void carry(MinecraftServer server, MachineState m, int i) {
		remove(i);
		ServerPlayer p = carrier(server, i);
		if (p == null) {
			back(server, i);
			return;
		}
		GlobalPos was = LAST.get(p.getUUID());
		Vec3 spot = SPOT.getOrDefault(p.getUUID(), p.position());
		if (!p.isAlive() || p.isSpectator()) {
			drop(server, p, was, spot, "fell");
			return;
		}
		if (was != null) {
			boolean other = was.dimension() != p.level().dimension(), way = OtherEarth.crossing(p) || was.dimension() == SpaceDimensions.SPACE || p.level().dimension() == SpaceDimensions.SPACE;
			if (other ? !way : !way && spot.distanceToSqr(p.position()) > JUMP * JUMP && !Cinematics.playing(p)) {
				drop(server, p, was, spot, "jump");
				return;
			}
		}
		slow(p, true);
		if (p.tickCount % 20 == 0) {
			p.addEffect(new MobEffectInstance(MobEffects.GLOWING, 40, 0, true, false, false));
			if (!Cinematics.playing(p)) {
				BlockPos goal = goal(server, p);
				if (goal != null) {
					say(p, m.on(0) >= 0 ? "carry_there" : m.on(1) >= 0 ? "carry_home" : "carry", ChatFormatting.AQUA, (int) Math.sqrt(p.blockPosition().distSqr(goal.atY(p.getBlockY()))));
				} else {
					say(p, "carry_far", ChatFormatting.AQUA);
				}
			}
		}
	}

	/** Where it belongs on the Earth they are on. */
	private static BlockPos goal(MinecraftServer server, ServerPlayer p) {
		return p.level().dimension() == Level.OVERWORLD ? server.overworld().getSharedSpawnPos() : p.level().dimension() == OtherEarth.DIMENSION ? OtherEarth.plan(server).square : null;
	}

	private static void slow(ServerPlayer p, boolean on) {
		for (var kind : List.of(Attributes.MOVEMENT_SPEED, Attributes.FLYING_SPEED)) {
			AttributeInstance a = p.getAttribute(kind);
			if (a != null && a.hasModifier(SLOW) != on) {
				if (on) {
					a.addTransientModifier(new AttributeModifier(SLOW, -0.3, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
				} else {
					a.removeModifier(SLOW);
				}
			}
		}
	}

	private static void off(MinecraftServer server, int i) {
		ServerPlayer p = carrier(server, i);
		CARRIER[i] = null;
		if (p != null) {
			p.setAttached(CARRIES, 0);
			slow(p, false);
		}
	}

	private static void drop(MinecraftServer server, ServerPlayer p, GlobalPos was, Vec3 spot, String why) {
		int i = carried(p);
		if (i < 0) {
			return;
		}
		boolean there = was != null ? was.dimension() == OtherEarth.DIMENSION : p.level().dimension() == OtherEarth.DIMENSION, home = was != null ? was.dimension() == Level.OVERWORLD : p.level().dimension() == Level.OVERWORLD;
		if (!there && !home) {
			back(server, i);
			return;
		}
		lies(server, i, there, spot);
		tell(server, why, ChatFormatting.RED, p.getDisplayName());
	}

	/** They were thrown out of a land: it stays behind. */
	public static void fell(ServerPlayer p) {
		drop(p.server, p, GlobalPos.of(p.level().dimension(), p.blockPosition()), p.position(), "fell");
	}

	/** The Superior Spider-Man's web held: if they carry a machine it is his. */
	public static boolean webbed(ServerPlayer p) {
		int i = carried(p);
		if (i < 0 || !OtherEarth.here(p)) {
			return false;
		}
		Thief.takes(p.server, i, OtherEarth.plan(p.server));
		return true;
	}

	/** The Superior Spider-Man is after a machine, or beside one, and not on his roof. */
	public static boolean away(MinecraftServer server) {
		return state(server).running() || Thief.busy();
	}

	/** On the ground at that place. */
	static void lies(MinecraftServer server, int i, boolean there, Vec3 at) {
		MachineState m = state(server);
		off(server, i);
		ServerLevel l = level(server, there ? 1 : 0);
		double y = DoombotEntity.groundAt(l, at.x, at.z, at.y);
		m.where[i] = MachineState.LIES;
		m.there[i] = there;
		m.at[i] = BlockPos.containing(at.x, y + 0.1, at.z);
		LAIN[i] = 0;
		dirty(server);
	}

	/** Back to the laboratory. */
	static void back(MinecraftServer server, int i) {
		off(server, i);
		remove(i);
		MachineState m = state(server);
		m.where[i] = MachineState.LAB;
		dirty(server);
		tell(server, "back", ChatFormatting.RED);
	}

	/** Broken by {@code him}: Doom builds a new one. */
	static void broken(MinecraftServer server, int i) {
		off(server, i);
		remove(i);
		MachineState m = state(server);
		m.where[i] = MachineState.BROKEN;
		m.wait[i] = NEW_ONE;
		dirty(server);
		tell(server, "broken", ChatFormatting.RED);
	}

	static void stolen(MinecraftServer server, int i) {
		off(server, i);
		remove(i);
		state(server).where[i] = MachineState.STOLEN;
		dirty(server);
	}

	// ================================================================ hands on it

	/** Right-click: lifts it, or starts it where it is set up (sneaking lifts it again). */
	static void touched(ServerPlayer p, MachineEntity e) {
		MinecraftServer server = p.server;
		MachineState m = state(server);
		int i = e.index();
		if (e != out(i) || m.running() || Cinematics.playing(p)) {
			return;
		}
		boolean set = m.where[i] == MachineState.HOME || m.where[i] == MachineState.THERE;
		if (set && !p.isShiftKeyDown()) {
			start(p, m, i);
			return;
		}
		if (carried(p) >= 0) {
			say(p, "one", ChatFormatting.RED);
			return;
		}
		boolean lab = m.where[i] == MachineState.LAB;
		CARRIER[i] = p.getUUID();
		ARMED[i] = 0;
		m.where[i] = MachineState.CARRIED;
		dirty(server);
		remove(i);
		p.stopRiding();
		p.setAttached(CARRIES, i + 1);
		slow(p, true);
		LAST.put(p.getUUID(), GlobalPos.of(p.level().dimension(), p.blockPosition()));
		SPOT.put(p.getUUID(), p.position());
		DoomFx.sound(p.serverLevel(), p.position(), SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 1, 0.7f);
		p.sendSystemMessage(Component.translatable("message.projecthero.machines.lifted").withStyle(ChatFormatting.AQUA));
		if (lab) {
			alarm(p.serverLevel(), m, p);
		}
	}

	private static void place(ServerPlayer p, BlockPos at) {
		MinecraftServer server = p.server;
		int i = carried(p);
		MachineState m = state(server);
		int side = p.level().dimension() == Level.OVERWORLD ? 0 : p.level().dimension() == OtherEarth.DIMENSION ? 1 : -1;
		if (i < 0 || side < 0) {
			say(p, "not_here", ChatFormatting.RED);
			return;
		}
		if (m.on(side) >= 0) {
			say(p, "has_one", ChatFormatting.RED);
			return;
		}
		ServerLevel level = p.serverLevel();
		BlockPos goal = goal(server, p);
		int reach = side == 0 && !fits(level, goal) ? FAR : NEAR;
		double far = Math.sqrt(goal.atY(0).distSqr(at.atY(0)));
		if (far > reach) {
			say(p, side == 0 ? "too_far_home" : "too_far_there", ChatFormatting.RED, reach, (int) far);
			return;
		}
		if (!level.noCollision(new AABB(at).inflate(0.4, 0, 0.4).expandTowards(0, 1.6, 0).move(0, 0.01, 0)) || !level.getFluidState(at).isEmpty() || !level.canSeeSky(at.above(2))) {
			say(p, "no_room", ChatFormatting.RED);
			return;
		}
		off(server, i);
		m.where[i] = MachineState.HOME + side;
		m.at[i] = at;
		dirty(server);
		DoomFx.sound(level, Vec3.atCenterOf(at), SoundEvents.ANVIL_LAND, 0.8f, 0.7f);
		tell(server, m.on(1 - side) >= 0 ? "both_set" : side == 0 ? "set_home" : "set_there", ChatFormatting.AQUA, p.getDisplayName());
	}

	/** Is the spawn's own column dry and under the open sky? */
	private static boolean fits(ServerLevel level, BlockPos spawn) {
		BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, spawn);
		return level.getFluidState(top.below()).isEmpty() && Math.abs(top.getY() - spawn.getY()) < 5;
	}

	private static void start(ServerPlayer p, MachineState m, int i) {
		MinecraftServer server = p.server;
		int side = m.where[i] - MachineState.HOME, o = 1 - i;
		if (m.where[o] != MachineState.HOME + 1 - side) {
			say(p, side == 0 ? "other_there" : "other_home", ChatFormatting.RED);
			return;
		}
		ARMED[i] = TOGETHER;
		DoomFx.sound(p.serverLevel(), p.position(), SoundEvents.BEACON_ACTIVATE, 1, 1.3f);
		if (ARMED[o] <= 0) {
			ServerLevel far = level(server, 1 - side);
			boolean somebody = far.players().stream().anyMatch(q -> q.isAlive() && !q.isSpectator());
			IncursionState st = IncursionState.get(server);
			if (somebody || side == 1) {
				tell(server, "armed", ChatFormatting.AQUA, p.getDisplayName(), TOGETHER / 20);
				return;
			}
			if (st.answer != OtherEarth.YES && st.superiorDown <= 0) { // he is up and against us, and nobody is there to stop him
				say(p, "nobody_there", ChatFormatting.RED);
				ARMED[i] = 0;
				return;
			}
			tell(server, st.answer == OtherEarth.YES ? "he_starts" : "starts_along", ChatFormatting.AQUA);
		}
		ARMED[0] = ARMED[1] = 0;
		Defence.begin(server, m);
	}

	// ================================================================ the laboratory

	/** Red light, and the robots in the walls wake up. The first time everybody in the hall sees it. */
	private static void alarm(ServerLevel level, MachineState m, ServerPlayer by) {
		if (LatveriaSite.of(level) == null) {
			return;
		}
		boolean first = !m.alarmed;
		m.alarmed = true;
		dirty(level.getServer());
		List<ServerPlayer> in = level.players().stream().filter(p -> p.isAlive() && !p.isSpectator() && !Cinematics.playing(p) && LatveriaLab.inside(level, p.position())).sorted(java.util.Comparator.comparingInt(p -> p == by ? 0 : 1)).toList();
		Runnable wake = () -> {
			LatveriaLab.alarm(level, true);
			int n = Math.min(12, 5 + 2 * in.size());
			for (int k = 0; k < n; k++) {
				robot(level, k);
			}
			if (first) {
				Vec3 door = LatveriaLab.place(level, new Vec3(32, 10, 66));
				DoombotCaptainEntity c = DoombotCaptainEntity.spawn(level, door, Math.max(1, in.size()));
				if (c != null) {
					BOTS.add(c.getUUID());
				}
			}
			more = 500;
		};
		DoomFx.sound(level, by.position(), SoundEvents.BELL_BLOCK, 3, 0.5f);
		if (!first || in.isEmpty()) {
			wake.run();
			return;
		}
		Vec3 o = LatveriaLab.place(level, Vec3.ZERO);
		boolean[] woke = { false };
		for (int k = 0; k < in.size(); k++) {
			ServerPlayer p = in.get(k);
			Vec3 at = LatveriaLab.place(level, new Vec3(30.6 + (k % 4) * 1.4, 10, 40 + (k / 4) * 1.6));
			p.stopRiding();
			p.teleportTo(level, at.x, at.y, at.z, 0, 0);
			Cinematics.play(p, MachineScenes.ALARM, at, 0, o, k, null, new Cinematics.Director() {
				@Override
				public void finish(ServerPlayer who) {
					once();
				}

				@Override
				public void abort(ServerPlayer who, Cinematics.Reason why) {
					once();
				}

				private void once() {
					if (!woke[0]) {
						woke[0] = true;
						wake.run();
					}
				}
			});
			SPOT.put(p.getUUID(), at);
		}
	}

	private static void robot(ServerLevel level, int k) {
		int bay = LatveriaLab.BAYS[LatveriaLab.BAYS.length - 1 - k / 2 % LatveriaLab.BAYS.length], s = k % 2 == 0 ? -1 : 1;
		Vec3 at = LatveriaLab.place(level, new Vec3(32 + s * (LatveriaLab.BAY_X - 1.4), 10, bay));
		if (!level.isPositionEntityTicking(BlockPos.containing(at))) {
			return;
		}
		DoombotEntity b = DoombotEntity.spawn(level, at, k % 5 == 4 ? DoombotEntity.SENTINEL : k % 3 == 1 ? DoombotEntity.BRUISER : DoombotEntity.BLASTER);
		if (b != null) {
			b.setPersistenceRequired();
			BOTS.add(b.getUUID());
		}
	}

	/** While the alarm is on and somebody is in the hall, more of them come out of the walls. */
	private static void lab(MinecraftServer server, MachineState m) {
		if (!LatveriaLab.alarm() || server.getTickCount() % 20 != 0) {
			return;
		}
		ServerLevel level = LatveriaSite.home(server);
		if (level == null) {
			return;
		}
		List<ServerPlayer> in = level.players().stream().filter(p -> p.isAlive() && !p.isSpectator() && LatveriaLab.inside(level, p.position())).toList();
		BOTS.removeIf(id -> !(level.getEntity(id) instanceof Entity e) || !e.isAlive());
		if (in.isEmpty()) {
			if ((more -= 20) < -600) { // everybody has been gone for a while: quiet again
				quiet(level);
			}
			return;
		}
		for (ServerPlayer p : in) {
			p.playNotifySound(SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.HOSTILE, 0.5f, server.getTickCount() % 40 == 0 ? 0.8f : 0.6f);
		}
		if (more > 0 && (more -= 20) <= 0) {
			more = 500;
			for (int k = 0; k < 2 + in.size() && BOTS.size() < 8 + 2 * in.size(); k++) {
				robot(level, level.random.nextInt(12));
			}
		}
		more = Math.max(more, 20);
	}

	private static void quiet(ServerLevel level) {
		LatveriaLab.alarm(level, false);
		for (UUID id : BOTS) {
			if (level.getEntity(id) instanceof Entity e) {
				e.discard();
			}
		}
		BOTS.clear();
		more = 0;
	}

	// ================================================================ the end

	/** The Incursion is over, however it went. */
	public static void ended(MinecraftServer server) {
		Defence.over(server);
		Thief.clear();
		for (int i = 0; i < 2; i++) {
			off(server, i);
			remove(i);
			ARMED[i] = 0;
		}
		if (LatveriaLab.alarm() && LatveriaSite.home(server) instanceof ServerLevel l) {
			quiet(l);
		}
		IncursionState st = IncursionState.get(server);
		st.machines.reset();
		st.setDirty();
	}

	/** For operators: {@code /incursionmachines set|start|sense|sense_there|soon|end}: both set up, running, noticed at home or there, half a minute left, back to the laboratory. */
	private static void commands() {
		net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((d, access, env) -> {
			var root = net.minecraft.commands.Commands.literal("incursionmachines").requires(s -> s.hasPermission(2));
			for (String verb : new String[] { "set", "start", "sense", "sense_there", "soon", "end" }) {
				root.then(net.minecraft.commands.Commands.literal(verb).executes(c -> {
					MinecraftServer server = c.getSource().getServer();
					MachineState m = state(server);
					boolean ok = switch (verb) {
						case "set" -> both(server);
						case "start" -> {
							boolean set = m.on(0) >= 0 && m.on(1) >= 0 || both(server);
							if (set && !m.running()) {
								Defence.begin(server, m);
							}
							yield set;
						}
						case "end" -> {
							Defence.over(server);
							m.reset();
							dirty(server);
							yield true;
						}
						default -> {
							if (m.running()) {
								if (verb.equals("soon")) {
									Defence.ahead(server, 600);
								} else {
									Defence.sense(server, verb.equals("sense") ? 0 : 1);
								}
							}
							yield m.running();
						}
					};
					if (!ok) {
						c.getSource().sendFailure(Component.literal("Not now: an Incursion must be counting down, and the machines must be running for sense and soon."));
						return 0;
					}
					c.getSource().sendSuccess(() -> Component.literal("Machines: " + (m.running() ? Defence.time(m.left).getString() + " left" : "not running") + "."), true);
					return 1;
				}));
			}
			d.register(root);
		});
	}

	/** For operators and films: both machines set up where they belong. */
	static boolean both(MinecraftServer server) {
		MachineState m = state(server);
		if (!OtherEarth.open(server) || m.running()) {
			return false;
		}
		for (int i = 0; i < 2; i++) {
			off(server, i);
			remove(i);
			ServerLevel l = level(server, i);
			BlockPos s = i == 0 ? l.getSharedSpawnPos() : OtherEarth.plan(server).square;
			l.getChunk(s);
			m.where[i] = MachineState.HOME + i;
			m.at[i] = i == 0 ? l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, s.offset(3, 0, 3)) : s.offset(4, 0, -4);
		}
		m.lost = false;
		dirty(server);
		return true;
	}

	static SuperiorEntity him(MinecraftServer server) {
		return OtherEarth.superior(OtherEarth.level(server));
	}

	static EntityType<?> type() {
		return MachineItems.MACHINE;
	}
}
