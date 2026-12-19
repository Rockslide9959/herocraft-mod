package com.projecthero.mod.asta;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.asta.data.AstaState;
import com.projecthero.mod.cinematic.Cinematics;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.8 revamp (user: "make the forms obtainable via certain stuff and requirements similar to saiyan"): every form and sword past Base
 * and Demon-Slayer is earned, Saiyan-style. Training is gone.
 *
 * <pre>
 *   Demon-Dweller        cancel 25 magic attacks with Demon-Slayer drawn (parry or slice a spell, break a magic shield)
 *   Black Form           100 kills as Asta, then drop under 25% health in a boss fight -> the awakening cutscene (AstaScenes)
 *   Demon-Destroyer      beat the Archivist (a fresh Grimoire Tower) while in a Black form
 *   Black Form evolved   20 min in the Black Form, then 300 anti-magic hits (magic mobs, spells, shields)
 *   Demon-Slayer Katana  200 parries, any form (one a parry window)
 *   Devil Union          30 min in the evolved Black Form, then win the Inner Devil fight -> the Union cutscene
 * </pre>
 *
 * A "then" step only counts once the step before it is done. Progress lives in {@link AstaState}; the client-safe half ({@link #has},
 * {@link #progress}, {@link #nextForm}) feeds the HUD, the H wheel and the I menu. Static state here is a boss-fight clock and two
 * rate limits keyed by UUID, dropped by {@link Asta#forget} and {@code ServerStateReset}.
 */
public final class AstaUnlocks {
	public enum Unlock {
		DWELLER("dweller"),
		BLACK("black"),
		DESTROYER("destroyer"),
		EVOLVED("evolved"),
		KATANA("katana"),
		UNION("union");

		public final String id;

		Unlock(String id) {
			this.id = id;
		}

		/** What earns it (the Guidebook / I menu line). */
		public String needKey() {
			return "projecthero.asta.unlock." + id + ".need";
		}

		public String nameKey() {
			return "projecthero.asta.unlock." + id;
		}

		public boolean isSword() {
			return this == DWELLER || this == DESTROYER || this == KATANA;
		}

		public static Unlock byId(String id) {
			for (Unlock u : values()) {
				if (u.id.equals(id)) {
					return u;
				}
			}
			return null;
		}
	}

	/** The forms in the order they are earned (the HUD's "next" line). */
	private static final Unlock[] FORM_LADDER = { Unlock.BLACK, Unlock.EVOLVED, Unlock.UNION };
	private static final Unlock[] SWORD_LADDER = { Unlock.DWELLER, Unlock.DESTROYER, Unlock.KATANA };

	/** Last time each Asta traded blows with a boss (game time). */
	private static final Map<UUID, Long> BOSS_AT = new ConcurrentHashMap<>();
	/** Rate limits: the last anti-magic hit counted, the last shield break counted. */
	private static final Map<UUID, Long> LAST_ANTI_MAGIC = new ConcurrentHashMap<>();
	private static final Map<UUID, Long> LAST_PIERCE = new ConcurrentHashMap<>();

	private AstaUnlocks() {
	}

	static void clearSessionState() {
		BOSS_AT.clear();
		LAST_ANTI_MAGIC.clear();
		LAST_PIERCE.clear();
	}

	static void forget(UUID id) {
		BOSS_AT.remove(id);
		LAST_ANTI_MAGIC.remove(id);
		LAST_PIERCE.remove(id);
	}

	// ---------------------------------------------------------------- client-safe

	public static boolean has(AstaState s, Unlock u) {
		if (s == null || !s.hasPower) {
			return false;
		}
		return switch (u) {
			case DWELLER -> s.dweller;
			case BLACK -> s.black;
			case DESTROYER -> s.destroyer;
			case EVOLVED -> s.evolved;
			case KATANA -> s.katana;
			case UNION -> s.devilUnion;
		};
	}

	/** The Inner Devil fight is open: the evolved form's 30 minutes are done and Devil Union isn't his yet. */
	public static boolean heartOpen(AstaState s) {
		return s != null && s.hasPower && !s.devilUnion && s.evolved && s.evolvedTicks >= AstaConfig.UNION_EVOLVED_TICKS;
	}

	/** The next form to earn, or null when all three are his. */
	public static Unlock nextForm(AstaState s) {
		for (Unlock u : FORM_LADDER) {
			if (!has(s, u)) {
				return u;
			}
		}
		return null;
	}

	/** The next sword to earn, or null. */
	public static Unlock nextSword(AstaState s) {
		for (Unlock u : SWORD_LADDER) {
			if (!has(s, u)) {
				return u;
			}
		}
		return null;
	}

	/** {@code 12:05} from ticks. */
	public static String clock(int ticks) {
		int secs = Math.max(0, ticks) / 20;
		return secs / 60 + ":" + String.format("%02d", secs % 60);
	}

	/**
	 * Where {@code s} stands on {@code u} right now: "Kills 37 / 100", "Black Form 4:12 / 20:00", "Drop under 25% health in a boss
	 * fight"... {@code now} is the game time (the Inner Devil's retry wait).
	 */
	public static MutableComponent progress(AstaState s, Unlock u, long now) {
		String k = "projecthero.asta.unlock." + u.id + ".";
		if (has(s, u)) {
			return Component.translatable("projecthero.asta.unlock.done");
		}
		return switch (u) {
			case DWELLER -> Component.translatable(k + "count", s.cancels, AstaConfig.DWELLER_CANCELS);
			case BLACK -> s.kills < AstaConfig.BLACK_KILLS ? Component.translatable(k + "kills", s.kills, AstaConfig.BLACK_KILLS)
					: Component.translatable(k + "boss", Math.round(AstaConfig.BLACK_HEALTH * 100f));
			case DESTROYER -> !s.black ? Component.translatable("projecthero.asta.unlock.after", Component.translatable(Unlock.BLACK.nameKey()))
					: Component.translatable(k + "archivist");
			case EVOLVED -> !s.black ? Component.translatable("projecthero.asta.unlock.after", Component.translatable(Unlock.BLACK.nameKey()))
					: s.blackTicks < AstaConfig.EVOLVED_BLACK_TICKS
							? Component.translatable(k + "time", clock(s.blackTicks), clock(AstaConfig.EVOLVED_BLACK_TICKS))
							: Component.translatable(k + "hits", s.antiMagic, AstaConfig.EVOLVED_ANTI_MAGIC);
			case KATANA -> Component.translatable(k + "count", s.parries, AstaConfig.KATANA_PARRIES);
			case UNION -> !s.evolved ? Component.translatable("projecthero.asta.unlock.after", Component.translatable(Unlock.EVOLVED.nameKey()))
					: s.evolvedTicks < AstaConfig.UNION_EVOLVED_TICKS
							? Component.translatable(k + "time", clock(s.evolvedTicks), clock(AstaConfig.UNION_EVOLVED_TICKS))
							: s.heartReadyAt > now ? Component.translatable(k + "wait", (s.heartReadyAt - now + 19) / 20)
									: Component.translatable(k + "fight");
		};
	}

	/** The HUD's line: the next form (or, once all are his, the next sword) and its progress; null when everything is earned. */
	public static Component hudLine(AstaState s, long now) {
		Unlock u = nextForm(s);
		if (u == null) {
			u = nextSword(s);
		}
		if (u == null) {
			return null;
		}
		return Component.translatable("hud.projecthero.asta.next", Component.translatable(u.nameKey()), progress(s, u, now));
	}

	// ---------------------------------------------------------------- server: progress

	/** He traded blows with a boss: he counts as in a boss fight for {@link AstaConfig#BOSS_FIGHT_TICKS}. */
	public static void bossContact(ServerPlayer p) {
		BOSS_AT.put(p.getUUID(), p.level().getGameTime());
	}

	public static boolean inBossFight(ServerPlayer p) {
		Long at = BOSS_AT.get(p.getUUID());
		long now = p.level().getGameTime();
		return at != null && now >= at && now - at <= AstaConfig.BOSS_FIGHT_TICKS;
	}

	/** The awakening is due: 100 kills done, in a boss fight, no Black Form yet, no other scene. */
	public static boolean awakeningDue(ServerPlayer p) {
		AstaState s = Asta.state(p);
		return s.hasPower && !s.black && s.kills >= AstaConfig.BLACK_KILLS && inBossFight(p) && !Cinematics.playing(p) && p.isAlive();
	}

	/** A kill as Asta (any mob or player but himself). */
	public static void kill(ServerPlayer p) {
		AstaState s = Asta.state(p);
		if (!s.hasPower || s.black || s.kills >= AstaConfig.BLACK_KILLS) {
			return;
		}
		AstaState n = s.copy();
		n.kills++;
		Asta.save(p, n);
		if (n.kills == AstaConfig.BLACK_KILLS) {
			tell(p, "message.projecthero.asta.unlock.black.ready", Math.round(AstaConfig.BLACK_HEALTH * 100f));
		}
	}

	/** A magic attack cancelled (a spell sliced or parried, a magic shield broken): counts toward Demon-Dweller with Demon-Slayer drawn. */
	public static void cancelled(ServerPlayer p) {
		AstaState s = Asta.state(p);
		if (!s.hasPower || s.dweller || AstaSword.of(s.sword) != AstaSword.SLAYER) {
			return;
		}
		AstaState n = s.copy();
		n.cancels++;
		Asta.save(p, n);
		if (n.cancels >= AstaConfig.DWELLER_CANCELS) {
			grant(p, Unlock.DWELLER, true);
		}
	}

	/** An anti-magic hit (a magic mob struck, a spell cut, a shield broken): counts toward the evolved form once its 20 minutes are done. */
	public static void antiMagic(ServerPlayer p) {
		AstaState s = Asta.state(p);
		if (!s.hasPower || !s.black || s.evolved || s.blackTicks < AstaConfig.EVOLVED_BLACK_TICKS) {
			return;
		}
		long now = p.level().getGameTime();
		Long last = LAST_ANTI_MAGIC.get(p.getUUID());
		if (last != null && now - last < AstaConfig.ANTI_MAGIC_GAP && now >= last) {
			return;
		}
		LAST_ANTI_MAGIC.put(p.getUUID(), now);
		AstaState n = s.copy();
		n.antiMagic++;
		Asta.save(p, n);
		if (n.antiMagic >= AstaConfig.EVOLVED_ANTI_MAGIC) {
			grant(p, Unlock.EVOLVED, true);
		}
	}

	/** His anti-magic broke a magic shield (AntiMagic's pierce hook): a cancel and an anti-magic hit, once per few ticks. */
	static void pierced(ServerPlayer p) {
		long now = p.level().getGameTime();
		Long last = LAST_PIERCE.get(p.getUUID());
		if (last != null && now - last < AstaConfig.ANTI_MAGIC_GAP && now >= last) {
			return;
		}
		LAST_PIERCE.put(p.getUUID(), now);
		cancelled(p);
		antiMagic(p);
	}

	/** A parry worked: one count per parry window toward the katana. */
	public static void parried(ServerPlayer p) {
		AstaState s = Asta.state(p);
		if (!s.hasPower || s.katana || s.parryCounted == s.parryUntil) {
			return;
		}
		AstaState n = s.copy();
		n.parryCounted = s.parryUntil;
		n.parries++;
		Asta.save(p, n);
		if (n.parries >= AstaConfig.KATANA_PARRIES) {
			grant(p, Unlock.KATANA, true);
		}
	}

	/** The Archivist fell near him: Demon-Destroyer if he is in a Black form. */
	public static void archivistDown(ServerPlayer p) {
		AstaState s = Asta.state(p);
		if (s.hasPower && s.black && !s.destroyer && AstaForm.of(s.form).black()) {
			grant(p, Unlock.DESTROYER, true);
		}
	}

	/** Every tick, on the live state {@code s} (re-sent by Asta's tick): the Black Form and evolved-form clocks. */
	public static void tickClocks(ServerPlayer p, AstaState s, AstaForm f) {
		if (Cinematics.playing(p)) {
			return;
		}
		if (s.black && !s.evolved && (f == AstaForm.BLACK_PARTIAL || f == AstaForm.BLACK_FULL) && s.blackTicks < AstaConfig.EVOLVED_BLACK_TICKS) {
			s.blackTicks++;
			if (s.blackTicks == AstaConfig.EVOLVED_BLACK_TICKS) {
				tell(p, "message.projecthero.asta.unlock.evolved.ready", AstaConfig.EVOLVED_ANTI_MAGIC);
			}
		}
		if (s.evolved && !s.devilUnion && f == AstaForm.BLACK_FULL && s.evolvedTicks < AstaConfig.UNION_EVOLVED_TICKS) {
			s.evolvedTicks++;
			if (s.evolvedTicks == AstaConfig.UNION_EVOLVED_TICKS) {
				tell(p, "message.projecthero.asta.unlock.union.ready");
			}
		}
	}

	private static void tell(ServerPlayer p, String key, Object... args) {
		p.displayClientMessage(Component.translatable(key, args).withStyle(ChatFormatting.GOLD), false);
		Asta.sound(p, SoundEvents.BOOK_PAGE_TURN, 1.0f, 0.6f);
	}

	// ---------------------------------------------------------------- server: granting

	/**
	 * Gives {@code u}. With {@code fx}: its moment (a sword slides out of the grimoire, the second wing tears out); the Black Form and
	 * Devil Union have cutscenes instead ({@link AstaScenes}), which call this without fx. Already his: nothing.
	 */
	public static void grant(ServerPlayer p, Unlock u, boolean fx) {
		AstaState s = Asta.state(p);
		if (!s.hasPower || has(s, u)) {
			return;
		}
		AstaState n = s.copy();
		switch (u) {
			case DWELLER -> n.dweller = true;
			case BLACK -> {
				n.black = true;
				n.kills = Math.max(n.kills, AstaConfig.BLACK_KILLS);
			}
			case DESTROYER -> n.destroyer = true;
			case EVOLVED -> {
				n.black = true;
				n.evolved = true;
				n.blackTicks = Math.max(n.blackTicks, AstaConfig.EVOLVED_BLACK_TICKS);
			}
			case KATANA -> n.katana = true;
			case UNION -> {
				n.black = true;
				n.evolved = true;
				n.devilUnion = true;
				n.evolvedTicks = Math.max(n.evolvedTicks, AstaConfig.UNION_EVOLVED_TICKS);
			}
		}
		Asta.save(p, n);
		p.displayClientMessage(Component.translatable("message.projecthero.asta.unlock." + u.id).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), false);
		if (!fx) {
			return;
		}
		ServerLevel level = p.serverLevel();
		Vec3 hip = p.position().add(0, 0.8, 0);
		if (u.isSword()) {
			// the grimoire opens at his hip and the new blade slides out of its pages
			Asta.sound(level, hip, SoundEvents.BOOK_PAGE_TURN, 1.2f, 0.5f);
			Asta.sound(level, hip, SoundEvents.ENCHANTMENT_TABLE_USE, 1.0f, 0.7f);
			Asta.sound(level, hip, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 1.0f, 0.6f);
			level.sendParticles(ParticleTypes.ENCHANT, hip.x, hip.y + 0.3, hip.z, 60, 0.4, 0.5, 0.4, 0.6);
			level.sendParticles(Asta.dust(Asta.BLACK, 1.6f), hip.x, hip.y, hip.z, 30, 0.3, 0.6, 0.3, 0.0);
			level.sendParticles(Asta.dust(Asta.GOLD, 1.2f), hip.x, hip.y, hip.z, 16, 0.25, 0.25, 0.25, 0.0);
			AstaSword w = u == Unlock.DWELLER ? AstaSword.DWELLER : u == Unlock.DESTROYER ? AstaSword.DESTROYER : AstaSword.KATANA;
			Asta.setSword(p, w);
		} else if (u == Unlock.EVOLVED) {
			// the second wing tears out, both horns, and he takes to the air (v0.18.10: through the transformation orb)
			Asta.transform(p, AstaForm.BLACK_FULL);
			Vec3 c = p.position().add(0, 1.2, 0);
			level.sendParticles(Asta.dust(Asta.BLACK, 2.4f), c.x, c.y, c.z, 90, 0.9, 0.9, 0.9, 0.0);
			level.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y, c.z, 30, 0.6, 0.6, 0.6, 0.05);
			Asta.sound(level, c, SoundEvents.PHANTOM_FLAP, 1.4f, 0.5f);
			Asta.sound(level, c, SoundEvents.WITHER_SPAWN, 0.5f, 1.4f);
			p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(
					Component.translatable("message.projecthero.asta.unlock.evolved.title").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.BOLD)));
			p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(
					Component.translatable("message.projecthero.asta.unlock.evolved.subtitle").withStyle(ChatFormatting.GRAY)));
		}
	}

	/** The op command's {@code lock}: takes {@code u} back (the forms past it too), and drops him to Base / Demon-Slayer if he was using it. */
	public static void lock(ServerPlayer p, Unlock u) {
		AstaState n = Asta.state(p).copy();
		switch (u) {
			case DWELLER -> {
				n.dweller = false;
				n.cancels = 0;
			}
			case DESTROYER -> n.destroyer = false;
			case KATANA -> {
				n.katana = false;
				n.parries = 0;
			}
			case BLACK -> {
				n.black = n.evolved = n.devilUnion = false;
				n.kills = 0;
				n.blackTicks = n.antiMagic = n.evolvedTicks = 0;
			}
			case EVOLVED -> {
				n.evolved = n.devilUnion = false;
				n.blackTicks = n.antiMagic = n.evolvedTicks = 0;
			}
			case UNION -> {
				n.devilUnion = false;
				n.evolvedTicks = 0;
			}
		}
		Asta.save(p, n);
		AstaForm f = Asta.form(p);
		if (f != AstaForm.BASE && !Asta.unlocked(p, f)) {
			Asta.setForm(p, AstaForm.BASE);
		}
		AstaSword w = Asta.sword(p);
		if (!Asta.swordUnlocked(p, w)) {
			Asta.setSword(p, AstaSword.SLAYER);
		}
	}

	/** Client-safe for any player: {@link #has} on their synced state. */
	public static boolean has(Player p, Unlock u) {
		return has(Asta.peek(p), u);
	}
}
