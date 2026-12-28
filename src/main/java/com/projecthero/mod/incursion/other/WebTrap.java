package com.projecthero.mod.incursion.other;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.mojang.serialization.Codec;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.doctordoom.DoomFx;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: somebody caught in the Superior Spider-Man's webs. They can't move. A marker slides along a bar; three clicks in the green tear the
 * web, two beside it and whatever he wanted happens. A friend cuts them free with one blow. After {@link #LONGEST} the web gives by itself.
 */
public final class WebTrap {
	public static final int LONGEST = 200, HITS = 3, MISSES = 2;
	/** Drawn on everybody who is caught. */
	public static final AttachmentType<Boolean> CAUGHT = AttachmentRegistry.create(ProjectHeroMod.id("superior_web_caught"), b -> b.initializer(() -> false).syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

	private static final class Caught {
		int age, hits, misses, seed, last;
		Vec3 at;
		Runnable lost;
	}

	private static final Map<UUID, Caught> ALL = new HashMap<>();

	private WebTrap() {
	}

	static void initialize() {
		PayloadTypeRegistry.playS2C().register(WebBarPayload.TYPE, WebBarPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(WebBarPayload.TYPE, WebBarPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(WebBarPayload.TYPE, (m, c) -> click(c.player(), m.hits() == 1));
		AttackEntityCallback.EVENT.register((p, level, hand, target, hit) -> {
			if (!level.isClientSide && target instanceof ServerPlayer who && who != p && ALL.containsKey(who.getUUID())) {
				free(who);
				return InteractionResult.SUCCESS;
			}
			return InteractionResult.PASS;
		});
		ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> ALL.remove(h.getPlayer().getUUID()));
	}

	static void clear() {
		ALL.clear();
	}

	public static boolean caught(ServerPlayer p) {
		return ALL.containsKey(p.getUUID());
	}

	/** {@code lost} runs when they miss twice. False: they are caught already. */
	public static boolean wrap(ServerPlayer p, Runnable lost) {
		if (caught(p) || !p.isAlive() || p.isCreative() || p.isSpectator()) {
			return false;
		}
		Caught c = new Caught();
		c.at = p.position();
		c.lost = lost;
		c.seed = p.getRandom().nextInt(1 << 20);
		ALL.put(p.getUUID(), c);
		p.setAttached(CAUGHT, true);
		p.stopRiding();
		send(p, c, 1);
		DoomFx.sound(p.serverLevel(), p.position(), SoundEvents.COBWEB_PLACE, 1.4f, 0.7f);
		p.displayClientMessage(Component.translatable("message.projecthero.web_bar.hint").withStyle(ChatFormatting.RED), true);
		for (ServerPlayer o : p.serverLevel().players()) {
			if (o != p && o.distanceToSqr(p) < 32 * 32) {
				o.displayClientMessage(Component.translatable("message.projecthero.web_bar.friend", p.getDisplayName()).withStyle(ChatFormatting.GREEN), true);
			}
		}
		return true;
	}

	private static void send(ServerPlayer p, Caught c, int open) {
		if (ServerPlayNetworking.canSend(p, WebBarPayload.TYPE)) {
			ServerPlayNetworking.send(p, new WebBarPayload(open, c.hits, c.misses, c.seed));
		}
	}

	public static void click(ServerPlayer p, boolean hit) {
		Caught c = ALL.get(p.getUUID());
		if (c == null || c.age - c.last < 5) {
			return;
		}
		c.last = c.age;
		if (hit) {
			c.hits++;
		} else {
			c.misses++;
		}
		DoomFx.sound(p.serverLevel(), p.position(), hit ? SoundEvents.COBWEB_BREAK : SoundEvents.NOTE_BLOCK_BASS.value(), 1, hit ? 1.2f : 0.6f);
		if (c.hits >= HITS) {
			free(p);
		} else if (c.misses >= MISSES) {
			Runnable lost = c.lost;
			free(p);
			if (lost != null) {
				lost.run();
			}
		} else {
			send(p, c, 1);
		}
	}

	public static void free(ServerPlayer p) {
		Caught c = ALL.remove(p.getUUID());
		if (c != null) {
			p.setAttached(CAUGHT, false);
			send(p, c, 0);
			DoomFx.sound(p.serverLevel(), p.position(), SoundEvents.COBWEB_BREAK, 1.4f, 0.8f);
			DoomFx.forced(p.serverLevel(), ParticleTypes.CLOUD, p.position().add(0, 1, 0), 10, 0.4, 0.05);
		}
	}

	static void tick(MinecraftServer server) {
		for (UUID id : List.copyOf(ALL.keySet())) {
			ServerPlayer p = server.getPlayerList().getPlayer(id);
			Caught c = ALL.get(id);
			if (p == null) {
				ALL.remove(id);
				continue;
			}
			if (++c.age > LONGEST || !p.isAlive() || p.isSpectator() || p.distanceToSqr(c.at) > 64 || com.projecthero.mod.cinematic.Cinematics.playing(p)) {
				free(p);
				continue;
			}
			c.at = new Vec3(c.at.x, p.onGround() ? p.getY() : Math.min(p.getY(), c.at.y), c.at.z); // down, never away
			if (p.position().subtract(c.at).horizontalDistanceSqr() > 0.02 || p.getY() > c.at.y + 0.2) {
				p.teleportTo(c.at.x, c.at.y, c.at.z);
			}
			p.setDeltaMovement(0, Math.min(0, p.getDeltaMovement().y), 0);
			p.hurtMarked = true;
		}
	}
}
