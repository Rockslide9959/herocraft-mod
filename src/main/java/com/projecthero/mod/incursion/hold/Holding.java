package com.projecthero.mod.incursion.hold;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.mojang.serialization.Codec;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.cinematic.Cinematics;
import com.projecthero.mod.dampener.PowersOff;
import com.projecthero.mod.doctordoom.DoomFx;
import com.projecthero.mod.incursion.Incursion;
import com.projecthero.mod.incursion.IncursionState;
import com.projecthero.mod.incursion.battleworld.Battleworld;
import com.projecthero.mod.incursion.battleworld.ClosedWorld;
import com.projecthero.mod.incursion.hold.HoldRules.Strong;
import com.projecthero.mod.incursion.other.OtherEarth;
import com.projecthero.mod.shangchi.RingSky;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user): on the last day strong heroes hold up the other Earth, and the countdown runs slower for it: half as fast with one of them,
 * a quarter with two or more, on whichever of the two Earths they are. It never stands still and never runs back. The game itself is {@link Hold}.
 *
 * <p>Nobody is sent after them (user: "dont make doombots come and attack you"): while they hold, no boss, bot or patrol may choose them
 * ({@code BossTargets}, {@code LatveriaDefence}).
 */
public final class Holding {
	/** Holding right now, for everybody to see: the step of difficulty + 1. Not saved. */
	public static final AttachmentType<Integer> HOLDS = AttachmentRegistry.create(ProjectHeroMod.id("incursion_holds"), b -> b.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all()));
	/** Ticks (while online) until they may try again. */
	private static final AttachmentType<Integer> REST = AttachmentRegistry.create(ProjectHeroMod.id("incursion_hold_rest"), b -> b.persistent(Codec.INT).copyOnDeath());
	private static final ResourceLocation WEIGHTLESS = ProjectHeroMod.id("incursion_hold");
	public static final int RESTS = 3 * 60 * 20;
	/** Letting go before this costs no rest: it was a mistake. */
	private static final int BRIEF = 15 * 20;
	/** How long a thrown one falls without a say in it. */
	public static final int THROWN = 50;

	public enum End {
		LET_GO, THROWN,
		/** Death, log-out, another place, or no power any more. */
		LOST,
		/** The other Earth isn't on its way any more. */
		OVER
	}

	private static final class Run {
		final Hold hold;
		final Strong power;
		final ResourceKey<Level> dim;
		final Vec3 at;
		final float yaw;
		final long began = System.nanoTime();
		int ticks, hurt = -100;
		float sent = Hold.FULL;
		/** Shang-Chi's rings: how hard it pushed back when everybody was last told, and when that was. */
		float push;
		int told;

		Run(Hold hold, Strong power, ServerPlayer p) {
			this.hold = hold;
			this.power = power;
			dim = p.level().dimension();
			at = p.position();
			yaw = p.getYRot();
		}

		/** The most and the least time that can have passed on the player's computer. */
		int most() {
			return Math.max(ticks * 50, (int) ((System.nanoTime() - began) / 1_000_000));
		}

		/** How hard it pushes back: more with every step, and the weaker they are. */
		float push() {
			return Math.clamp(HoldChart.level(ticks * 50) * 0.13f + 0.55f * (1 - hold.strength() / Hold.FULL), 0, 1);
		}

		int least() {
			return Math.min(ticks * 50, (int) ((System.nanoTime() - began) / 1_000_000));
		}
	}

	private static final Map<UUID, Run> ALL = new HashMap<>();
	/** Thrown down, and the server tick from which they can fly again. */
	private static final Map<UUID, Integer> FALLS = new HashMap<>();
	private static float lift, sentLift;
	private static int sentAt;

	private Holding() {
	}

	public static void initialize() {
		HoldPayloads.register();
		ServerPlayNetworking.registerGlobalReceiver(HoldPayloads.Act.TYPE, (m, c) -> {
			if (m.begin()) {
				begin(c.player());
			} else {
				end(c.player(), End.LET_GO);
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(HoldPayloads.Answer.TYPE, (m, c) -> answer(c.player(), m.index(), m.result()));
		ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> end(h.getPlayer(), End.LOST));
		ServerPlayConnectionEvents.JOIN.register((h, sender, s) -> send(h.getPlayer(), HoldPayloads.OFF, null));
		ServerLivingEntityEvents.AFTER_DAMAGE.register((e, source, before, taken, blocked) -> {
			Run r = e instanceof ServerPlayer ? ALL.get(e.getUUID()) : null;
			if (r != null && taken > 0 && r.ticks - r.hurt >= 20) {
				r.hurt = r.ticks;
				r.hold.hurt();
			}
		});
	}

	public static void clearStatics() {
		ALL.clear();
		FALLS.clear();
		lift = sentLift = 0;
		sentAt = 0;
	}

	public static boolean holds(Entity e) {
		return e != null && !ALL.isEmpty() && ALL.containsKey(e.getUUID());
	}

	public static int count() {
		return ALL.size();
	}

	/** Thrown down and not in control yet. */
	public static boolean falls(ServerPlayer p) {
		return FALLS.getOrDefault(p.getUUID(), 0) > p.server.getTickCount();
	}

	public static int rest(ServerPlayer p) {
		Integer r = p.getAttached(REST);
		return r == null ? 0 : r;
	}

	/** Their game, for the tests. */
	public static Hold of(ServerPlayer p) {
		Run r = ALL.get(p.getUUID());
		return r == null ? null : r.hold;
	}

	/** Is there something to hold up? */
	public static boolean possible(MinecraftServer server) {
		IncursionState st = IncursionState.get(server);
		return st.phase == IncursionState.Phase.COUNTDOWN && !st.machines.running() && HoldRules.overhead(st.remaining, st.total) && !ClosedWorld.closed(server) && !Battleworld.crashing();
	}

	/** How fast the days pass with {@code holders} of them. */
	public static float pace(int holders) {
		return holders <= 0 ? 1 : holders == 1 ? 0.5f : 0.25f;
	}

	public static boolean begin(ServerPlayer p) {
		IncursionState st = IncursionState.get(p.server);
		if (holds(p) || falls(p) || Cinematics.playing(p) || !possible(p.server) || HoldRules.offer(p, st.remaining, st.total) != HoldRules.Offer.YES) {
			return false;
		}
		int rest = rest(p);
		if (rest > 0) {
			p.displayClientMessage(Component.translatable("message.projecthero.hold.rest", String.format("%d:%02d", (rest + 19) / 20 / 60, (rest + 19) / 20 % 60)).withStyle(ChatFormatting.RED), true);
			return false;
		}
		Strong power = HoldRules.able(p, st.remaining, st.total);
		if (power == HoldRules.RINGS && !RingSky.start(p)) {
			return false;
		}
		Run r = new Run(new Hold(p.getRandom().nextLong()), power, p);
		ALL.put(p.getUUID(), r);
		p.setAttached(HOLDS, 1);
		AttributeInstance g = p.getAttribute(Attributes.GRAVITY);
		if (g != null) { // never saved; without weight nobody is thrown out for floating
			g.addOrUpdateTransientModifier(new AttributeModifier(WEIGHTLESS, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
		p.setDeltaMovement(Vec3.ZERO);
		send(p, HoldPayloads.ON, r);
		if (power == HoldRules.RINGS) {
			sky(p, r, true);
		}
		pace(p.server);
		for (ServerPlayer o : p.server.getPlayerList().getPlayers()) {
			o.sendSystemMessage(Component.translatable("message.projecthero.hold.begins", p.getDisplayName()).withStyle(ChatFormatting.GREEN));
		}
		shake(p.server, 2.5f);
		DoomFx.sound(p.serverLevel(), p.position(), SoundEvents.WARDEN_SONIC_BOOM, 1.6f, 0.5f);
		return true;
	}

	public static void answer(ServerPlayer p, int index, int result) {
		Run r = ALL.get(p.getUUID());
		if (r == null || !r.hold.answer(index, result, r.most())) {
			return;
		}
		if (result == Hold.GOOD || result == Hold.PERFECT || result == Hold.KEPT) {
			lift = Math.min(1, lift + 0.012f);
			if (r.hold.hits() % 4 == 0) {
				DoomFx.forced(p.serverLevel(), ParticleTypes.END_ROD, p.position().add(0, 2.4, 0), 6, 0.5, 0.12);
			}
		} else if (result != Hold.STRAY) {
			lift = Math.max(0, lift - 0.06f);
			shake(p.server, 0.8f);
			DoomFx.forced(p.serverLevel(), ParticleTypes.CLOUD, p.position().add(0, 2.4, 0), 10, 0.7, 0.05);
		}
	}

	/** Lets go, whatever the reason. */
	public static void end(ServerPlayer p, End why) {
		Run r = ALL.remove(p.getUUID());
		if (r == null) {
			return;
		}
		p.removeAttached(HOLDS);
		AttributeInstance g = p.getAttribute(Attributes.GRAVITY);
		if (g != null) {
			g.removeModifier(WEIGHTLESS);
		}
		if (why != End.OVER && !(why == End.LET_GO && r.ticks < BRIEF)) {
			p.setAttached(REST, RESTS);
		}
		pace(p.server);
		boolean thrown = why == End.THROWN;
		if (r.power == HoldRules.RINGS) {
			RingSky.end(p, thrown);
			sky(p, r, false);
		}
		if (p.isAlive()) {
			p.setAttached(OtherEarth.FALLING, true); // the landing doesn't hurt
			p.resetFallDistance();
		}
		if (thrown) {
			FALLS.put(p.getUUID(), p.server.getTickCount() + THROWN);
			shake(p.server, 5);
			DoomFx.sound(p.serverLevel(), p.position(), SoundEvents.WARDEN_SONIC_BOOM, 3, 0.6f);
			DoomFx.sound(p.serverLevel(), p.position(), SoundEvents.GENERIC_EXPLODE.value(), 3, 0.5f);
			if (r.power == HoldRules.RINGS) { // it comes down on him from high up
				DoomFx.forced(p.serverLevel(), ParticleTypes.CLOUD, p.position().add(0, 0.1, 0), 24, 1.1, 0.12);
			} else {
				DoomFx.forced(p.serverLevel(), ParticleTypes.EXPLOSION, p.position().add(0, 2.4, 0), 8, 1.4, 0);
				DoomFx.forced(p.serverLevel(), ParticleTypes.CLOUD, p.position().add(0, 2, 0), 50, 1.2, 0.35);
			}
		}
		if (p.hasDisconnected()) {
			return;
		}
		send(p, thrown ? HoldPayloads.THROWN : HoldPayloads.OFF, r);
		int secs = r.ticks / 20;
		p.sendSystemMessage(Component.translatable(thrown ? r.power == HoldRules.RINGS ? "message.projecthero.hold.rings_down" : "message.projecthero.hold.thrown" : "message.projecthero.hold.over", String.format("%d:%02d", secs / 60, secs % 60)).withStyle(thrown ? ChatFormatting.RED : ChatFormatting.GRAY));
	}

	/** To everybody in the world he stands in: they see his rings from far away, where they don't know him any more. */
	private static void sky(ServerPlayer p, Run r, boolean up) {
		r.push = r.push();
		r.told = r.ticks;
		HoldPayloads.Sky m = new HoldPayloads.Sky(p.getUUID(), up, r.at, r.yaw, RingSky.colour(p), p.server.overworld().getGameTime() - r.ticks, r.push, 1 - r.hold.strength() / Hold.FULL);
		for (ServerPlayer o : p.server.getPlayerList().getPlayers()) {
			if (o.level().dimension() == r.dim) {
				send(o, m);
			}
		}
	}

	private static void send(ServerPlayer p, int state, Run r) {
		send(p, new HoldPayloads.State(state, r == null ? 0 : r.hold.seed, r == null ? 0 : r.hold.strength(), rest(p)));
	}

	private static void send(ServerPlayer p, CustomPacketPayload m) {
		if (p.connection != null && ServerPlayNetworking.canSend(p, m.type())) {
			ServerPlayNetworking.send(p, m);
		}
	}

	private static void shake(MinecraftServer server, float much) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			send(p, new HoldPayloads.Shake(much));
		}
	}

	private static void pace(MinecraftServer server) {
		IncursionState st = IncursionState.get(server);
		float want = possible(server) ? pace(ALL.size()) : 1;
		if (st.pace != want) {
			st.pace = want;
			st.setDirty();
			Incursion.sync(server);
		}
	}

	/** Before the countdown counts. */
	public static void serverTick(MinecraftServer server) {
		if (!server.tickRateManager().runsNormally()) {
			return;
		}
		boolean possible = possible(server);
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			int rest = rest(p);
			if (rest > 1) {
				p.setAttached(REST, rest - 1);
			} else if (rest == 1) {
				p.removeAttached(REST);
			}
		}
		for (UUID id : List.copyOf(ALL.keySet())) {
			Run r = ALL.get(id);
			ServerPlayer p = server.getPlayerList().getPlayer(id);
			if (p == null) {
				ALL.remove(id);
			} else if (!possible) {
				end(p, End.OVER);
			} else if (!p.isAlive() || p.isSpectator() || p.isPassenger() || p.level().dimension() != r.dim || p.position().distanceToSqr(r.at) > 64 || !r.power.has().test(p) || r.power == HoldRules.RINGS && !RingSky.up(p) || PowersOff.off(p) || Cinematics.playing(p)) {
				end(p, End.LOST);
			} else {
				tick(p, r);
			}
		}
		FALLS.values().removeIf(t -> t < server.getTickCount());
		pace(server);
		IncursionState st = IncursionState.get(server);
		if (ALL.isEmpty()) {
			lift = Math.max(0, lift - 0.002f);
		}
		if (possible && Math.abs(lift - sentLift) > 0.03f && server.getTickCount() - sentAt >= 10 || lift == 0 && st.lift > 0) {
			st.lift = sentLift = lift;
			sentAt = server.getTickCount();
			Incursion.sync(server);
		}
	}

	private static void tick(ServerPlayer p, Run r) {
		r.ticks++;
		r.hold.tick(r.least());
		p.resetFallDistance();
		if (p.position().distanceToSqr(r.at) > 1) {
			p.connection.teleport(r.at.x, r.at.y, r.at.z, p.getYRot(), p.getXRot());
		}
		p.setDeltaMovement(Vec3.ZERO);
		int level = HoldChart.level(r.ticks * 50) + 1;
		if (p.getAttachedOrElse(HOLDS, 0) != level) {
			p.setAttached(HOLDS, level);
			shake(p.server, 1.5f);
			DoomFx.sound(p.serverLevel(), p.position(), SoundEvents.WARDEN_ROAR, 1.2f, 0.5f);
		}
		if (r.power == HoldRules.RINGS) {
			if (r.ticks - r.told >= 40 || r.ticks - r.told >= 10 && Math.abs(r.push() - r.push) > 0.02f) {
				sky(p, r, true);
			}
			RingSky.tick(p, r.yaw, r.ticks, r.push);
		} else if (r.ticks % 60 == 0) {
			DoomFx.sound(p.serverLevel(), p.position(), SoundEvents.DEEPSLATE_BREAK, 1.4f, 0.4f);
			DoomFx.forced(p.serverLevel(), ParticleTypes.CAMPFIRE_COSY_SMOKE, p.position().add(0, 2.6, 0), 3, 0.8, 0.01);
		}
		if (r.hold.strength() <= 0) {
			end(p, End.THROWN);
		} else if (r.ticks % 10 == 0 && r.hold.strength() != r.sent) {
			r.sent = r.hold.strength();
			send(p, HoldPayloads.ON, r);
		}
	}
}
