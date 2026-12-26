package com.projecthero.mod.squad;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.projecthero.mod.network.SquadFriendlyFirePayload;
import com.projecthero.mod.network.SquadInfoPayload;
import com.projecthero.mod.network.SquadKickPayload;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * The squad feature's server half: friendly-fire suppression, the live sync that feeds the squad
 * screen, and the small helpers the command uses.
 *
 * <h2>Friendly fire</h2>
 * Hooked on {@link ServerLivingEntityEvents#ALLOW_DAMAGE} rather than on this mod's own
 * {@link com.projecthero.mod.hero.power.HeroDamageRules}, deliberately: that class only ever runs for a
 * player who currently has an experimental power selected, whereas a squad has to protect ordinary
 * swords, arrows, TNT and every hero ability alike, for members with no powers at all.
 *
 * <p>Indirect damage counts. The attacker is resolved through {@link DamageSource#getEntity()} (the
 * <em>owner</em>, not the projectile), so a squadmate's arrow, thrown grenade, repulsor beam or falling
 * boulder is just as harmless as their sword. Explicit self-harm is untouched, and so is anything with
 * no attacker behind it -- a squad does not make you fireproof.
 */
public final class Squads {
	/** How often each squad member's client is refreshed with the roster. */
	private static final int SYNC_EVERY_TICKS = 10;

	private Squads() {
	}

	public static void initialize() {
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !blocks(entity, source));
		// v0.14.16: the squad screen's friendly-fire button (leader only, re-checked here)
		PayloadTypeRegistry.playC2S().register(SquadFriendlyFirePayload.TYPE, SquadFriendlyFirePayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(SquadFriendlyFirePayload.TYPE, (payload, context) -> {
			Component refused = setFriendlyFire(context.player(), payload.on());
			if (refused != null) {
				context.player().displayClientMessage(refused.copy().withStyle(ChatFormatting.RED), true);
			}
		});
		// v0.18.5: the squad screen's Kick button (leader only, re-checked here; by UUID so an offline member can go too)
		PayloadTypeRegistry.playC2S().register(SquadKickPayload.TYPE, SquadKickPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(SquadKickPayload.TYPE, (payload, context) -> {
			Component refused = kick(context.player(), payload.target());
			if (refused != null) {
				context.player().displayClientMessage(refused.copy().withStyle(ChatFormatting.RED), true);
			}
		});
		// v0.18.5: someone kicked while they were away hears about it as they arrive
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> server.execute(() -> {
			ServerPlayer joined = handler.getPlayer();
			String from = SquadManager.get(server).takeKickNotice(joined.getUUID());
			if (from != null) {
				joined.sendSystemMessage(Component.translatable("commands.projecthero.squad.kicked_offline", from)
						.withStyle(ChatFormatting.YELLOW));
			}
		}));
	}

	/**
	 * v0.18.5 (user): {@code leader} kicks the member {@code target} out of their squad -- the squad screen's Kick button
	 * and {@code /squad kick}. By UUID, so it works just the same on a member who is offline. Only the leader may, never on
	 * themselves (they leave or disband instead), and a target who already left (a stale screen) is refused with a fresh
	 * roster. Everyone online in the squad is told and gets a fresh roster at once; the kicked player, if online, is told
	 * and sees their squad screen and locator bar empty straight away (friendly-fire protection and knockdown revives read
	 * the roster live, so they end that tick). Offline, they are told on their next login.
	 *
	 * @return null when they were kicked, else why not
	 */
	public static Component kick(ServerPlayer leader, UUID target) {
		MinecraftServer server = leader.server;
		SquadManager manager = SquadManager.get(server);
		Squad squad = manager.squadOf(leader.getUUID());
		if (squad == null) {
			return Component.translatable("commands.projecthero.squad.none");
		}
		if (!squad.leader().equals(leader.getUUID())) {
			return Component.translatable("commands.projecthero.squad.not_leader");
		}
		if (target == null || target.equals(leader.getUUID())) {
			return Component.translatable("commands.projecthero.squad.kick_self");
		}
		if (!squad.has(target)) {
			refresh(server, squad); // the screen was out of date: show them who is really left
			return Component.translatable("commands.projecthero.squad.kick_gone");
		}
		String name = nameOf(server, target);
		manager.removeMember(squad, target);
		broadcast(leader, squad, Component.translatable("commands.projecthero.squad.kicked", name, squad.name())
				.withStyle(ChatFormatting.GRAY));
		ServerPlayer kicked = server.getPlayerList().getPlayer(target);
		if (kicked != null) {
			manager.clearInvites(target);
			kicked.sendSystemMessage(Component.translatable("commands.projecthero.squad.kicked_you",
					leader.getGameProfile().getName(), squad.name()).withStyle(ChatFormatting.YELLOW));
			if (ServerPlayNetworking.canSend(kicked, SquadInfoPayload.TYPE)) {
				ServerPlayNetworking.send(kicked, SquadInfoPayload.none()); // screen + locator bar empty now, not in 5 s
			}
		} else {
			manager.noteKick(target, squad.name());
		}
		refresh(server, squad);
		return null;
	}

	/** v0.18.5: send every online member of {@code squad} a fresh roster now. */
	private static void refresh(MinecraftServer server, Squad squad) {
		for (UUID id : squad.members()) {
			ServerPlayer member = server.getPlayerList().getPlayer(id);
			if (member != null && ServerPlayNetworking.canSend(member, SquadInfoPayload.TYPE)) {
				ServerPlayNetworking.send(member, snapshot(member, squad));
			}
		}
	}

	/**
	 * v0.18.5: a player's name, online or not -- the live profile, else the server's profile cache (everyone who ever
	 * joined), else the first 8 characters of the UUID.
	 */
	public static String nameOf(MinecraftServer server, UUID id) {
		ServerPlayer online = server.getPlayerList().getPlayer(id);
		if (online != null) {
			return online.getGameProfile().getName();
		}
		var cached = server.getProfileCache();
		if (cached != null) {
			var profile = cached.get(id);
			if (profile.isPresent()) {
				return profile.get().getName();
			}
		}
		return id.toString().substring(0, 8);
	}

	/**
	 * v0.14.16: {@code player} sets their squad's friendly fire. Only the leader may; everyone online in the squad is
	 * told, and gets a fresh roster at once so an open squad screen flips straight away.
	 *
	 * @return null when it was set, else why not (not in a squad, not the leader, already that way)
	 */
	public static Component setFriendlyFire(ServerPlayer player, boolean on) {
		SquadManager manager = SquadManager.get(player.server);
		Squad squad = manager.squadOf(player.getUUID());
		if (squad == null) {
			return Component.translatable("commands.projecthero.squad.none");
		}
		if (!squad.leader().equals(player.getUUID())) {
			return Component.translatable("commands.projecthero.squad.not_leader");
		}
		if (squad.friendlyFire() == on) {
			return Component.translatable(on ? "commands.projecthero.squad.friendly_fire.already_on"
					: "commands.projecthero.squad.friendly_fire.already_off");
		}
		manager.setFriendlyFire(squad, on);
		broadcast(player, squad, Component.translatable(on ? "commands.projecthero.squad.friendly_fire.on"
						: "commands.projecthero.squad.friendly_fire.off", player.getGameProfile().getName())
				.withStyle(on ? ChatFormatting.RED : ChatFormatting.GREEN));
		for (UUID id : squad.members()) {
			ServerPlayer member = player.server.getPlayerList().getPlayer(id);
			if (member != null && ServerPlayNetworking.canSend(member, SquadInfoPayload.TYPE)) {
				ServerPlayNetworking.send(member, snapshot(member, squad));
			}
		}
		return null;
	}

	/** True when this hit is one squadmate striking another and must not land. */
	private static boolean blocks(LivingEntity victim, DamageSource source) {
		// Never intercept the "you cannot survive this" sources -- /kill and the void are not attacks.
		if (source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypes.FELL_OUT_OF_WORLD)) {
			return false;
		}
		if (!(victim instanceof ServerPlayer hurt)) {
			// v0.15.11: a squadmate's pet is as safe from you as the squadmate -- sword, arrow or power
			return source.getEntity() instanceof Player dealer
					&& protectsPet(dealer, com.projecthero.mod.combat.HeroTargets.petOwnerOf(victim));
		}
		Entity attacker = source.getEntity();
		if (!(attacker instanceof Player dealer) || dealer.getUUID().equals(hurt.getUUID())) {
			return false;
		}
		return shields(dealer, hurt);
	}

	/**
	 * v0.14.3: does squad membership protect {@code victim} from {@code dealer}? Same squad -- unless one of them is a
	 * Hulk on an unwilling rampage. He no longer knows friend from foe and hits his squad too (v0.14.3), and v0.14.4
	 * lets them fight back: while he rampages the protection is gone in <em>both</em> directions between him and his
	 * squad-mates. Everyone else in the squad still protects everyone else.
	 */
	public static boolean shields(Player dealer, Player victim) {
		if (dealer == null || victim == null || dealer == victim || dealer.getServer() == null
				|| !SquadManager.get(dealer.getServer()).sameSquad(dealer.getUUID(), victim.getUUID())) {
			return false;
		}
		// v0.14.16: the leader turned friendly fire on -- squadmates' hits land on each other
		if (friendlyFireOn(dealer)) {
			return false;
		}
		return !rampageBreaksSquad(dealer, victim);
	}

	/**
	 * v0.15.11: does squad membership protect a pet owned by {@code petOwner} from {@code dealer}? True when the owner is
	 * a different player in the dealer's squad (online or not -- the squad is checked by id). The squad's friendly-fire
	 * switch does not change this: it is for sparring between squadmates, never for their animals. A rampaging Hulk is
	 * nobody's ally, so the dealer rampaging cancels it, like it does for the squadmates themselves. Your own pets are not
	 * covered here (vanilla lets you strike your own animal; abilities already skip them via
	 * {@link com.projecthero.mod.combat.HeroTargets#canHarm}).
	 */
	public static boolean protectsPet(Player dealer, UUID petOwner) {
		if (dealer == null || petOwner == null || petOwner.equals(dealer.getUUID()) || dealer.getServer() == null
				|| !SquadManager.get(dealer.getServer()).sameSquad(dealer.getUUID(), petOwner)) {
			return false;
		}
		return !com.projecthero.mod.hulk.HulkControl.rampaging(dealer)
				&& !com.projecthero.mod.sentry.Sentry.inTakeover(dealer); // v0.17.5: the Void attacks pets too
	}

	/**
	 * v0.14.16: is friendly fire switched on in {@code player}'s squad? It only ever lets <em>damage</em> through (this
	 * class's veto, every ability damage check that asks {@link #shields}, and since v0.17.7 every harmful ability's
	 * targeting via {@link #sparesFromHarm}); {@link #areAllies} itself is untouched, so heals, buffs, carries and the
	 * GL dome's let-through keep treating squadmates as friends.
	 */
	public static boolean friendlyFireOn(Player player) {
		if (player == null || player.getServer() == null) {
			return false;
		}
		if (com.projecthero.mod.space.mars.trials.TrialsGuard.state(player) != com.projecthero.mod.space.mars.trials.TrialsGuard.NONE) {
			return false; // v0.18.2: never inside a Trials team
		}
		Squad squad = SquadManager.get(player.getServer()).squadOf(player.getUUID());
		return squad != null && squad.friendlyFire();
	}

	/** v0.14.4: is either of the two a rampaging Hulk, which cancels squad protection between them? */
	private static boolean rampageBreaksSquad(Player a, Player b) {
		return com.projecthero.mod.hulk.HulkControl.rampaging(a) || com.projecthero.mod.hulk.HulkControl.rampaging(b)
				|| com.projecthero.mod.sentry.Sentry.inTakeover(a) || com.projecthero.mod.sentry.Sentry.inTakeover(b); // v0.17.5: the Void knows no squad
	}

	/** v0.13.21: public face of {@link #blocks} -- would this hit be swallowed as squad friendly fire? */
	public static boolean isFriendlyFire(LivingEntity victim, DamageSource source) {
		return blocks(victim, source);
	}

	/**
	 * v0.13.21: are {@code a} and {@code b} two different players in the same squad? The one check an ability
	 * uses to leave squadmates alone entirely -- no damage, no slow, no grab, no shove -- rather than relying on
	 * the friendly-fire veto above, which only ever stops the damage itself. Null-safe, and false for anything
	 * that is not a player (a squad has no pets) or when there is no server to ask.
	 *
	 * <p>v0.14.4: a rampaging Hulk is nobody's ally -- every ability that passes squad-mates by (AoE blasts, grabs,
	 * turrets, summoned servants, ...) hits him like anyone else, so his squad can fight back. Only the rampaging Hulk
	 * loses ally status; his squad-mates stay allies of each other.
	 */
	public static boolean areAllies(Entity a, Entity b) {
		if (a == null || b == null || a == b || !(a instanceof Player pa) || !(b instanceof Player pb)
				|| pa.getServer() == null) {
			return false;
		}
		return SquadManager.get(pa.getServer()).sameSquad(pa.getUUID(), pb.getUUID()) && !rampageBreaksSquad(pa, pb);
	}

	/**
	 * v0.17.7: the ONE "should this harmful ability pass {@code victim} by because they are {@code dealer}'s squadmate?"
	 * check. {@link #areAllies} and friendly fire off. Every damage, crowd-control, grab, shove, debuff, DOT, projectile,
	 * summon or decoy path uses this in place of a raw {@link #areAllies}, so a squad that switched friendly fire on can
	 * spar with any power (a player reported Thor and Shazam skipping squadmates with it on). Heals, buffs, carries,
	 * let-throughs and "aim at my squadmate" moves keep asking {@link #areAllies}: friendly fire never turns those off.
	 * Accepts any entities: false unless both are players in the same squad.
	 */
	public static boolean sparesFromHarm(Entity dealer, Entity victim) {
		return areAllies(dealer, victim) && !friendlyFireOn((Player) dealer);
	}

	// ---------------- sync ----------------

	/** Called once per player per server tick from the mod's own tick hook. */
	public static void serverTick(ServerPlayer player) {
		if (player.tickCount % SYNC_EVERY_TICKS != 0) {
			return;
		}
		SquadManager manager = SquadManager.get(player.server);
		Squad squad = manager.squadOf(player.getUUID());
		if (squad == null) {
			// Only tell a squadless client so once, when it has just left one, rather than every tick.
			if (player.tickCount % (SYNC_EVERY_TICKS * 10) == 0) {
				ServerPlayNetworking.send(player, SquadInfoPayload.none());
			}
			return;
		}
		ServerPlayNetworking.send(player, snapshot(player, squad));
	}

	/** Build this viewer's view of their squad: who is where, how hurt they are, and what they are. */
	public static SquadInfoPayload snapshot(ServerPlayer viewer, Squad squad) {
		List<SquadInfoPayload.Member> out = new ArrayList<>();
		for (UUID id : squad.members()) {
			ServerPlayer member = viewer.server.getPlayerList().getPlayer(id);
			if (member == null) {
				out.add(new SquadInfoPayload.Member(id, offlineName(viewer, id), false, 0.0f, 0.0f, 0.0f,
						0, 0, 0, "", "", id.equals(squad.leader())));
				continue;
			}
			out.add(new SquadInfoPayload.Member(
					id,
					member.getGameProfile().getName(),
					true,
					member.getHealth(),
					member.getMaxHealth(),
					member.getAbsorptionAmount(),
					member.getBlockX(), member.getBlockY(), member.getBlockZ(),
					member.level().dimension().location().getPath(),
					member == viewer ? HeroIdentity.describe(member) : HeroIdentity.shown(member),
					id.equals(squad.leader()),
					SquadKnockdown.ticksLeft(member), // v0.17.5: shown on the roster and the locator bar
					com.projecthero.mod.hero.HeroNames.heroName(member))); // v0.18.11
		}
		return new SquadInfoPayload(squad.name(), out, squad.friendlyFire());
	}

	private static String offlineName(ServerPlayer viewer, UUID id) {
		return nameOf(viewer.server, id);
	}

	// ---------------- messaging ----------------

	/** Tell everybody currently online in {@code squad} something. */
	public static void broadcast(ServerPlayer anyMember, Squad squad, Component message) {
		for (UUID id : squad.members()) {
			ServerPlayer member = anyMember.server.getPlayerList().getPlayer(id);
			if (member != null) {
				member.sendSystemMessage(message);
			}
		}
	}
}
