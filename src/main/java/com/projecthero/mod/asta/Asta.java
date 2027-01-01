package com.projecthero.mod.asta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.asta.data.AstaAttachments;
import com.projecthero.mod.asta.data.AstaState;
import com.projecthero.mod.combat.AntiMagic;
import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.hero.HeroTiers;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.hero.power.PowerToggles;

import net.fabricmc.fabric.api.tag.convention.v2.ConventionalEntityTypeTags;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import org.joml.Vector3f;

/**
 * v0.18.7 Asta (Black Clover), the Five-Leaf Grimoire: the single server-side API of the power. Nothing else changes {@link AstaState}
 * (except {@link AstaMoves}, through this class's helpers). Numbers are in {@link AstaConfig}; see {@code docs/ASTA_DESIGN.md}.
 *
 * <ul>
 *   <li><b>v0.18.8 revamp</b>: Base is Super-Soldier strong (30% less), the Black forms 45% / 55%, Devil Union the A tier (60%)
 *   ({@link AstaDamage}), no fall damage ({@code HeroToughness}).</li>
 *   <li><b>Anti-Magic</b>: his hits cut magic shields ({@link AntiMagic}); C slices spells; in a Black form magic hurts far less.</li>
 *   <li><b>No mana</b>: Stamina (Meter) pays for the moves, and Devil Union lasts as long as it does. Forms and swords are earned
 *   ({@link AstaUnlocks}).</li>
 *   <li><b>The grimoire</b> floats at his hip; the swords are drawn from it (always exactly one in his inventory, {@link #auditSword}).</li>
 * </ul>
 */
public final class Asta {
	public static final String KEY = "asta";

	private static final ResourceLocation HEALTH_ID = PowerToggles.id("asta_health");
	private static final ResourceLocation SPEED_ID = PowerToggles.id("asta_speed");
	private static final ResourceLocation STEP_ID = PowerToggles.id("asta_step");

	/** Anti-magic black, the grimoire's dusty gold, Devil Union's red. */
	public static final int BLACK = 0x15131A;
	public static final int GOLD = 0xC8A85A;
	public static final int RED = 0xD01E2E;
	/** v0.18.10: the anti-magic violet of the transformation orb and the wing's torn edges. */
	public static final int VIOLET = 0x6A35A8;
	public static final int WHITE = 0xF2F0E8;

	private static final Map<UUID, Long> LAST_MESSAGE = new ConcurrentHashMap<>();

	private Asta() {
	}

	public static void clearSessionState() {
		LAST_MESSAGE.clear();
		AstaUnlocks.clearSessionState();
		AstaAbilityManager.clearSessionState();
		AstaMoves.clearSessionState();
	}

	static void forget(UUID id) {
		LAST_MESSAGE.remove(id);
		AstaUnlocks.forget(id);
		AstaAbilityManager.forget(id);
		AstaMoves.forget(id);
	}

	// ---------------------------------------------------------------- state (client and server)

	public static AstaState state(ServerPlayer player) {
		return player.getAttachedOrCreate(AstaAttachments.STATE);
	}

	static void save(ServerPlayer player, AstaState state) {
		player.setAttached(AstaAttachments.STATE, state);
	}

	public static AstaState peek(Player player) {
		if (com.projecthero.mod.hero.ReleaseGate.hidesHero(KEY)) {
			return null; // v0.18.8: held back -- the power sleeps, the saved state stays for when it ships
		}
		return player.getAttachedOrElse(AstaAttachments.STATE, null);
	}

	public static boolean hasPower(Player player) {
		AstaState s = peek(player);
		return s != null && s.hasPower;
	}

	public static AstaForm form(Player player) {
		AstaState s = peek(player);
		return s == null || !s.hasPower ? AstaForm.BASE : AstaForm.of(s.form);
	}

	public static AstaSword sword(Player player) {
		AstaState s = peek(player);
		return s == null ? AstaSword.SLAYER : AstaSword.of(s.sword);
	}

	public static float stamina(Player player) {
		AstaState s = peek(player);
		return s == null ? 0f : s.stamina;
	}

	public static float stored(Player player) {
		AstaState s = peek(player);
		return s == null ? 0f : s.stored;
	}

	public static boolean isFlying(Player player) {
		AstaState s = peek(player);
		return s != null && s.hasPower && s.flying;
	}

	public static boolean parrying(Player player) {
		AstaState s = peek(player);
		return s != null && s.hasPower && s.parryUntil > now(player);
	}

	public static boolean inUnion(Player player) {
		return hasPower(player) && form(player) == AstaForm.DEVIL_UNION;
	}

	static long now(Player player) {
		return player.level().getGameTime();
	}

	/** Has this form been earned? Client-safe. */
	public static boolean unlocked(Player player, AstaForm f) {
		AstaState s = peek(player);
		if (s == null || !s.hasPower) {
			return false;
		}
		return switch (f) {
			case BASE -> true;
			case BLACK_PARTIAL -> s.black;
			case BLACK_FULL -> s.evolved;
			case DEVIL_UNION -> s.devilUnion;
		};
	}

	/** The katana has come out of the grimoire. Client-safe. */
	public static boolean katanaUnlocked(Player player) {
		AstaState s = peek(player);
		return s != null && s.hasPower && s.katana;
	}

	/** v0.18.8: this sword has come out of the grimoire (Demon-Slayer always has). Client-safe. */
	public static boolean swordUnlocked(Player player, AstaSword w) {
		AstaState s = peek(player);
		if (s == null || !s.hasPower) {
			return false;
		}
		return switch (w) {
			case SLAYER -> true;
			case DWELLER -> s.dweller;
			case DESTROYER -> s.destroyer;
			case KATANA -> s.katana;
		};
	}

	/** He can be offered the Inner Devil fight (pick Devil Union on the wheel). Client-safe. */
	public static boolean heartOpen(Player player) {
		return AstaUnlocks.heartOpen(peek(player));
	}

	public static int cooldownRemaining(Player player, String id) {
		AstaState s = peek(player);
		if (s == null) {
			return 0;
		}
		Long at = s.readyAt.get(id);
		return at == null ? 0 : (int) Math.max(0L, at - now(player));
	}

	public static void startCooldown(ServerPlayer player, String id, int ticks) {
		AstaState n = state(player).copy();
		// v0.18.8 (user): the parry's 5 s is the same with every sword
		float scale = AstaAbilityManager.PARRY.equals(id) ? 1f : sword(player).cooldown;
		n.readyAt.put(id, now(player) + Math.max(1, Math.round(ticks * scale)));
		save(player, n);
	}

	public static void clearCooldowns(ServerPlayer player) {
		AstaState n = state(player).copy();
		n.readyAt.clear();
		n.unionReadyAt = 0L;
		n.heartReadyAt = 0L;
		save(player, n);
	}

	// ---------------------------------------------------------------- small helpers

	static void say(ServerPlayer player, String key, ChatFormatting colour, Object... args) {
		long now = now(player);
		Long last = LAST_MESSAGE.get(player.getUUID());
		if (last != null && now - last < 10 && now >= last) {
			return;
		}
		LAST_MESSAGE.put(player.getUUID(), now);
		player.displayClientMessage(Component.translatable(key, args).withStyle(colour), true);
	}

	static void sound(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
	}

	static void sound(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
		level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch);
	}

	/**
	 * v0.18.7 rework round 3: particles that hang on his own body go to everyone but him -- from his own eyes they were big squares over
	 * the screen.
	 */
	public static void forOthers(ServerLevel level, ServerPlayer self, net.minecraft.core.particles.ParticleOptions o, double x, double y, double z, int n,
			double dx, double dy, double dz, double speed) {
		for (ServerPlayer p : level.players()) {
			if (p != self) {
				level.sendParticles(p, o, false, x, y, z, n, dx, dy, dz, speed);
			}
		}
	}

	public static DustParticleOptions dust(int rgb, float size) {
		return new DustParticleOptions(new Vector3f(((rgb >> 16) & 0xFF) / 255f, ((rgb >> 8) & 0xFF) / 255f, (rgb & 0xFF) / 255f), size);
	}

	/** The colour of his slashes in this form. */
	public static int slashColour(AstaForm f) {
		return switch (f) {
			case BASE -> WHITE;
			case BLACK_PARTIAL, BLACK_FULL -> BLACK;
			case DEVIL_UNION -> RED;
		};
	}

	// ---------------------------------------------------------------- stamina

	/** Spends stamina if there is enough ("Out of stamina" otherwise). Creative never pays. */
	public static boolean spend(ServerPlayer player, float amount) {
		AstaState s = state(player);
		if (!s.hasPower) {
			return false;
		}
		if (player.getAbilities().instabuild || amount <= 0f) {
			return true;
		}
		if (s.stamina + 1.0e-3f < amount) {
			say(player, "message.projecthero.asta.no_stamina", ChatFormatting.GRAY);
			return false;
		}
		AstaState n = s.copy();
		n.stamina = Math.max(0f, s.stamina - amount);
		save(player, n);
		return true;
	}

	public static void setStamina(ServerPlayer player, float value) {
		AstaState n = state(player).copy();
		n.stamina = Math.max(0f, Math.min(AstaConfig.STAMINA_MAX, value));
		save(player, n);
	}

	// ---------------------------------------------------------------- bosses

	/** A boss (the awakening's boss fight): the {@code c:bosses} tag or 150+ max health. */
	public static boolean isBoss(LivingEntity e) {
		return e.getType().is(ConventionalEntityTypeTags.BOSSES) || e.getMaxHealth() >= 150f;
	}

	// ---------------------------------------------------------------- hits

	/**
	 * v0.18.7 rework: one hit of a move ({@code cast}, from {@link AstaDamageTable}) on {@code target}. {@code amount} is this hit's share
	 * before the sword; the cast never deals one target more than its row's number (the band), however many of its hits land. Every one is
	 * an anti-magic blow ({@link AntiMagic#strike}); squad rules and boss caps see him as the attacker.
	 */
	public static boolean hit(ServerPlayer player, LivingEntity target, float amount, AstaDamageTable.Cast cast) {
		if (target == null || target == player || !target.isAlive() || !HeroTargets.canHarm(player, target)) {
			return false;
		}
		AstaSword w = sword(player);
		final float dealt = Math.min(amount * AstaDamageTable.swordFactor(w), cast.left(target.getId()));
		if (dealt < 0.05f) {
			return false;
		}
		if (w == AstaSword.SLAYER && target instanceof Player victim && victim.isBlocking()) {
			victim.disableShield(); // the greatsword breaks shields
		}
		boolean[] landed = { false };
		float before = target.getHealth();
		AntiMagic.strike(() -> landed[0] = AbilityHelpers.hurtBurst(player, target, player.damageSources().playerAttack(player), dealt));
		boolean ok = landed[0] || target.getHealth() < before;
		if (ok) {
			cast.dealt(target.getId(), dealt);
			if (hitListener != null) {
				hitListener.accept(cast, dealt);
			}
			if (isBoss(target)) {
				AstaUnlocks.bossContact(player);
			}
			if (AntiMagic.isCaster(target)) {
				AstaUnlocks.antiMagic(player); // v0.18.8: a magic mob struck
			}
			if (w == AstaSword.DESTROYER) {
				cleanse(player, 8.0, false);
			}
		}
		return ok;
	}

	/** A whole cast in one hit (single-hit moves). */
	public static boolean hit(ServerPlayer player, LivingEntity target, AstaDamageTable.Cast cast) {
		return hit(player, target, cast.cap, cast);
	}

	/** v0.18.7 rework: starts body clip {@code anim} ({@link AstaAnim}) on every client. */
	public static void anim(ServerPlayer player, int anim) {
		AstaState n = state(player).copy();
		n.anim = anim;
		n.animAt = player.level().getGameTime();
		save(player, n);
	}

	/** Gametests: told about every hit that lands (cast, amount). Null in play. */
	public static java.util.function.BiConsumer<AstaDamageTable.Cast, Float> hitListener;

	/**
	 * Demon-Destroyer / Anti-Magic Cleanse: harmful effects off him and every ally within {@code radius}. {@code wide}: also strips
	 * beneficial effects from enemies there and slices any spell in the air.
	 */
	public static int cleanse(ServerPlayer player, double radius, boolean wide) {
		int n = 0;
		ServerLevel level = (ServerLevel) player.level();
		for (Player p : level.getEntitiesOfClass(Player.class, player.getBoundingBox().inflate(radius))) {
			if (p != player && !com.projecthero.mod.squad.Squads.areAllies(player, p)) {
				continue;
			}
			for (MobEffectInstance e : List.copyOf(p.getActiveEffects())) {
				if (e.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) {
					p.removeEffect(e.getEffect());
					n++;
				}
			}
		}
		if (wide) {
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(radius),
					t -> t != player && HeroTargets.canHarm(player, t))) {
				for (MobEffectInstance fx : List.copyOf(e.getActiveEffects())) {
					if (fx.getEffect().value().getCategory() == MobEffectCategory.BENEFICIAL) {
						e.removeEffect(fx.getEffect());
						n++;
					}
				}
			}
			for (Projectile pr : level.getEntitiesOfClass(Projectile.class, player.getBoundingBox().inflate(radius), AntiMagic::isMagicProjectile)) {
				slice(player, pr);
				n++;
			}
		}
		return n;
	}

	/** v0.18.8: a spell {@code by} cut apart: it counts as a magic attack cancelled and an anti-magic hit. */
	public static void slice(ServerPlayer by, Entity spell) {
		slice((ServerLevel) by.level(), spell);
		AstaUnlocks.cancelled(by);
		AstaUnlocks.antiMagic(by);
	}

	/** A spell cut apart: gone in a puff of black. */
	public static void slice(ServerLevel level, Entity spell) {
		Vec3 c = spell.position();
		level.sendParticles(dust(BLACK, 1.4f), c.x, c.y, c.z, 10, 0.2, 0.2, 0.2, 0.0);
		level.sendParticles(ParticleTypes.SWEEP_ATTACK, c.x, c.y, c.z, 1, 0, 0, 0, 0);
		spell.discard();
	}

	// ---------------------------------------------------------------- the power

	/** Nothing at all: no Primary, no mutation, no Symbiote, no Falcon gear. The grimoire only opens for one like this. */
	public static boolean powerless(ServerPlayer player) {
		return !HeroTiers.hasAnyPower(player) && !com.projecthero.mod.falcon.Falcon.hasPower(player);
	}

	/** The command, or beating the Grimoire's Devil. False if he is already Asta (or someone else is, unique powers). */
	public static boolean grant(ServerPlayer player) {
		AstaState old = state(player);
		if (old.hasPower || com.projecthero.mod.hero.ReleaseGate.hidesHero(KEY) || com.projecthero.mod.hero.UniquePowers.refuse(player, KEY)) { // v0.18.8: ReleaseGate
			return false;
		}
		HeroTiers.claimPrimary(player, KEY);
		AstaState s = new AstaState();
		s.hasPower = true;
		s.stamina = AstaConfig.STAMINA_MAX;
		s.formChangeAt = now(player);
		save(player, s);
		reconcile(player);
		giveSword(player);
		player.setHealth(player.getMaxHealth());
		ServerLevel level = (ServerLevel) player.level();
		Vec3 c = player.position().add(0, 1.0, 0);
		sound(level, c, SoundEvents.ENCHANTMENT_TABLE_USE, 1.0f, 0.6f);
		sound(level, c, SoundEvents.WITHER_SHOOT, 0.4f, 0.5f);
		level.sendParticles(dust(BLACK, 1.8f), c.x, c.y, c.z, 60, 0.6, 1.0, 0.6, 0.0);
		player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(
				Component.translatable("message.projecthero.asta.title").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.BOLD)));
		player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(
				Component.translatable("message.projecthero.asta.subtitle").withStyle(ChatFormatting.GOLD)));
		player.displayClientMessage(Component.translatable("message.projecthero.asta.acquired").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), false);
		player.displayClientMessage(Component.translatable("message.projecthero.asta.acquired_hint").withStyle(ChatFormatting.GRAY), false);
		return true;
	}

	public static void revoke(ServerPlayer player) {
		if (com.projecthero.mod.hero.ReleaseGate.hidesHero(KEY)) {
			return; // v0.18.11: held back -- a sleeping power's save is never wiped
		}
		clearTransient(player);
		save(player, new AstaState());
		reconcile(player);
		removeSwords(player, null);
		forget(player.getUUID());
	}

	/** Death, a new world, leaving: the parry, the flight and the running moves end; a Black form drops back to Base. */
	public static void clearTransient(ServerPlayer player) {
		AstaState s = peek(player);
		if (s == null || !s.hasPower) {
			return;
		}
		AstaMoves.endAll(player);
		stopFlight(player);
		AstaState n = state(player).copy();
		n.parryUntil = 0L;
		n.flying = false;
		if (n.form == AstaForm.DEVIL_UNION.ordinal()) {
			n.unionUntil = 0L;
			n.unionReadyAt = Math.max(n.unionReadyAt, now(player) + AstaConfig.UNION_COOLDOWN);
		}
		n.form = AstaForm.BASE.ordinal();
		save(player, n);
		reconcile(player);
	}

	public static void onPlayerJoin(ServerPlayer player) {
		if (com.projecthero.mod.hero.ReleaseGate.hidesHero(KEY)) {
			// v0.18.11: held back -- a flight saved in the air must not stay as free flight (the saved state is only read)
			AstaState saved = player.getAttachedOrElse(AstaAttachments.STATE, null);
			if (saved != null && saved.hasPower && saved.flying) {
				PowerToggles.dropSavedFlight(player);
			}
			return;
		}
		if (hasPower(player)) {
			clearTransient(player);
			reconcile(player);
		}
	}

	public static void onPlayerRespawn(ServerPlayer player) {
		if (!hasPower(player)) {
			return;
		}
		clearTransient(player);
		AstaState n = state(player).copy();
		n.stamina = AstaConfig.STAMINA_MAX;
		n.stored = 0f;
		n.orbForm = -1; // v0.18.10: an orb cut short by death never bursts after the respawn
		save(player, n);
		reconcile(player);
		auditSword(player);
	}

	public static void reconcile(ServerPlayer player) {
		AstaState s = peek(player);
		if (s == null || !s.hasPower) {
			PowerToggles.clearModifier(player, Attributes.MAX_HEALTH, HEALTH_ID);
			PowerToggles.clearModifier(player, Attributes.MOVEMENT_SPEED, SPEED_ID);
			PowerToggles.clearModifier(player, Attributes.STEP_HEIGHT, STEP_ID);
		} else {
			PowerToggles.modifier(player, Attributes.MAX_HEALTH, HEALTH_ID, AstaConfig.HEALTH_BONUS, AttributeModifier.Operation.ADD_VALUE);
			double speed = AstaConfig.SPEED_BONUS + (AstaForm.of(s.form) == AstaForm.BLACK_FULL || AstaForm.of(s.form) == AstaForm.DEVIL_UNION
					? AstaConfig.FULL_SPEED_BONUS : 0.0);
			PowerToggles.modifier(player, Attributes.MOVEMENT_SPEED, SPEED_ID, speed, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
			PowerToggles.modifier(player, Attributes.STEP_HEIGHT, STEP_ID, 0.5, AttributeModifier.Operation.ADD_VALUE);
		}
		if (player.getHealth() > player.getMaxHealth()) {
			player.setHealth(player.getMaxHealth());
		}
	}

	// ---------------------------------------------------------------- forms

	/** H tapped: the next unlocked form after this one (Base after the last). Devil Union is only ever picked on the wheel. */
	public static void nextForm(ServerPlayer player) {
		AstaForm cur = form(player);
		AstaForm[] all = AstaForm.values();
		for (int i = 1; i <= all.length; i++) {
			AstaForm f = all[(cur.ordinal() + i) % all.length];
			if (f == AstaForm.DEVIL_UNION || (f == AstaForm.BLACK_PARTIAL && unlocked(player, AstaForm.BLACK_FULL))) {
				continue; // Union only on the wheel; once evolved, the Black Form is the two-wing one
			}
			if (unlocked(player, f)) {
				pickForm(player, f);
				return;
			}
		}
	}

	/** The wheel's pick (the server re-checks everything). False if refused. */
	public static boolean pickForm(ServerPlayer player, AstaForm f) {
		AstaState s = state(player);
		if (!s.hasPower || f == AstaForm.of(s.form) || s.orbForm >= 0) {
			return false;
		}
		long now = now(player);
		if (f == AstaForm.DEVIL_UNION && !s.devilUnion) {
			if (!AstaUnlocks.heartOpen(s)) {
				say(player, "message.projecthero.asta.union_locked", ChatFormatting.RED);
				return false;
			}
			if (s.heartReadyAt > now) {
				say(player, "message.projecthero.asta.heart_wait", ChatFormatting.RED, (s.heartReadyAt - now + 19) / 20);
				return false;
			}
			return AstaHeart.begin(player);
		}
		if (!unlocked(player, f)) {
			say(player, "message.projecthero.asta.form_locked", ChatFormatting.RED);
			return false;
		}
		if (f == AstaForm.DEVIL_UNION && s.unionReadyAt > now) {
			say(player, "message.projecthero.asta.union_wait", ChatFormatting.RED, (s.unionReadyAt - now + 19) / 20);
			return false;
		}
		if (f.black() && s.stamina < AstaConfig.FORM_MIN_STAMINA && !player.getAbilities().instabuild) {
			say(player, "message.projecthero.asta.no_stamina", ChatFormatting.GRAY);
			return false;
		}
		transform(player, f);
		return true;
	}

	// ---------------------------------------------------------------- v0.18.10 the transformation orb

	/**
	 * v0.18.10 (user: "when he transforms into any of his forms he should get surrounded by a black orb for 2 seconds, then it explodes
	 * into anti magic energy revealing the transformed player"): every change into a Black form or Devil Union closes a black sphere round
	 * him for {@code AstaConfig.ORB_TICKS}; inside it he can't move or act and takes no harm; then it bursts and the form is his. Dropping
	 * back to Base is instant, as before.
	 */
	public static void transform(ServerPlayer player, AstaForm f) {
		if (f == AstaForm.BASE) {
			setForm(player, f);
			return;
		}
		startOrb(player, f);
	}

	/** The sphere closes round him; {@link #tick} bursts it {@code AstaConfig.ORB_TICKS} later. The cutscenes start it themselves. */
	public static void startOrb(ServerPlayer player, AstaForm f) {
		AstaState n = state(player).copy();
		if (!n.hasPower) {
			return;
		}
		n.orbForm = f.ordinal();
		n.orbAt = now(player);
		n.flying = false;
		save(player, n);
		stopFlight(player);
		AstaMoves.endAll(player);
		player.setDeltaMovement(Vec3.ZERO);
		player.hurtMarked = true;
		ServerLevel level = (ServerLevel) player.level();
		Vec3 c = player.position().add(0, 0.95, 0);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y, c.z, 30, 0.7, 0.9, 0.7, 0.01);
		sound(level, c, SoundEvents.BEACON_ACTIVATE, 1.0f, 0.5f);
		sound(level, c, SoundEvents.WITHER_AMBIENT, 0.5f, 0.6f);
	}

	/** In the sphere right now (the moves, the wheel and harm all wait). */
	public static boolean orbing(Player player) {
		AstaState s = peek(player); // v0.18.11: through peek, so a held-back Asta is never stuck in the orb
		return s != null && s.hasPower && s.orbForm >= 0;
	}

	/** The burst: anti-magic shards, a shockwave, a little push for anyone close, and the new form. No harm to anyone. */
	public static void finishOrb(ServerPlayer player) {
		AstaState s = state(player);
		if (s.orbForm < 0) {
			return;
		}
		AstaForm f = AstaForm.values()[s.orbForm];
		AstaState n = s.copy();
		n.orbForm = -1;
		n.orbAt = now(player) - AstaConfig.ORB_TICKS; // the client draws the shockwave from here
		save(player, n);
		setForm(player, f);
		ServerLevel level = (ServerLevel) player.level();
		Vec3 c = player.position().add(0, 0.95, 0);
		level.sendParticles(ParticleTypes.SQUID_INK, c.x, c.y, c.z, 45, 0.5, 0.6, 0.5, 0.45);
		level.sendParticles(dust(VIOLET, 1.6f), c.x, c.y, c.z, 70, 1.1, 1.1, 1.1, 0.0);
		level.sendParticles(dust(BLACK, 2.2f), c.x, c.y, c.z, 50, 1.3, 1.2, 1.3, 0.0);
		for (int k = 0; k < 40; k++) {
			double a = Math.PI * 2 * k / 40;
			level.sendParticles(ParticleTypes.LARGE_SMOKE, c.x + Math.cos(a) * 0.6, player.getY() + 0.15, c.z + Math.sin(a) * 0.6, 0,
					Math.cos(a), 0.02, Math.sin(a), 0.45);
		}
		sound(level, c, SoundEvents.WARDEN_SONIC_BOOM, 0.7f, 1.25f);
		sound(level, c, SoundEvents.GENERIC_EXPLODE.value(), 0.5f, 1.5f);
		for (LivingEntity e : AstaMoves.enemies(player, c, AstaConfig.ORB_PUSH_RADIUS)) {
			Vec3 d = e.position().subtract(player.position());
			e.knockback(AstaConfig.ORB_PUSH, -d.x, -d.z);
			e.hurtMarked = true;
		}
	}

	/** One orb tick: held where he is, the sphere swirling; it bursts when the time is up. */
	private static void tickOrb(ServerPlayer player, AstaState s, long now) {
		if (now - s.orbAt >= AstaConfig.ORB_TICKS) {
			finishOrb(player);
			return;
		}
		Vec3 v = player.getDeltaMovement();
		player.setDeltaMovement(0, Math.min(0, v.y) * 0.2, 0);
		player.hurtMarked = true;
		player.resetFallDistance();
		if (player.tickCount % 2 == 0) {
			ServerLevel level = (ServerLevel) player.level();
			double t = (now - s.orbAt) * 0.35;
			for (int k = 0; k < 3; k++) {
				double a = t + k * Math.PI * 2 / 3, y = Math.sin(t * 0.7 + k) * 1.1;
				double r = Math.sqrt(Math.max(0, 1.75 * 1.75 - y * y));
				level.sendParticles(dust(VIOLET, 0.9f), player.getX() + Math.cos(a) * r, player.getY() + 0.95 + y, player.getZ() + Math.sin(a) * r,
						1, 0, 0, 0, 0);
			}
		}
	}

	/** Puts him in {@code f} straight away (the tune command uses it too, skipping the unlocks). */
	public static void setForm(ServerPlayer player, AstaForm f) {
		AstaState s = state(player);
		AstaForm was = AstaForm.of(s.form);
		AstaState n = s.copy();
		long now = now(player);
		n.form = f.ordinal();
		n.formChangeAt = now;
		if (f != AstaForm.DEVIL_UNION && was == AstaForm.DEVIL_UNION) {
			n.unionUntil = 0L;
			n.unionReadyAt = now + AstaConfig.UNION_COOLDOWN;
		}
		if (!f.flies()) {
			n.flying = false;
		}
		save(player, n);
		if (!f.flies()) {
			stopFlight(player);
		}
		reconcile(player);
		ServerLevel level = (ServerLevel) player.level();
		Vec3 c = player.position().add(0, 1.0, 0);
		int col = f == AstaForm.BASE ? GOLD : f == AstaForm.DEVIL_UNION ? RED : BLACK;
		level.sendParticles(dust(col, 2.0f), c.x, c.y, c.z, f == AstaForm.BASE ? 20 : 60, 0.5, 0.9, 0.5, 0.0);
		if (f.black()) {
			level.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y, c.z, 20, 0.4, 0.8, 0.4, 0.02);
			sound(level, c, SoundEvents.WITHER_AMBIENT, 0.5f, f == AstaForm.DEVIL_UNION ? 0.5f : 1.3f);
		} else {
			sound(level, c, SoundEvents.BOOK_PAGE_TURN, 1.0f, 0.8f);
		}
		if (f != was) {
			player.displayClientMessage(Component.translatable("message.projecthero.asta.form", Component.translatable(f.nameKey()))
					.withStyle(f == AstaForm.DEVIL_UNION ? ChatFormatting.RED : ChatFormatting.GRAY), true);
		}
	}

	/** Devil Union is his at once (no scene): the tests and old callers. */
	public static void unlockDevilUnion(ServerPlayer player) {
		AstaUnlocks.grant(player, AstaUnlocks.Unlock.UNION, false);
	}

	// ---------------------------------------------------------------- flight (evolved Black Form, Devil Union)

	public static void toggleFlight(ServerPlayer player) {
		AstaState s = state(player);
		if (s.flying) {
			stopFlight(player);
			return;
		}
		if (!AstaForm.of(s.form).flies() || player.isPassenger() || player.isFallFlying()) {
			return;
		}
		AstaState n = s.copy();
		n.flying = true;
		save(player, n);
		com.projecthero.mod.flight.FlightLanding.started(player, KEY);
		if (!player.getAbilities().instabuild && !player.isSpectator()) {
			player.getAbilities().mayfly = true;
			player.getAbilities().flying = true;
			player.onUpdateAbilities();
		}
		if (player.onGround()) {
			AbilityHelpers.launchSelf(player, new Vec3(player.getDeltaMovement().x, 0.7, player.getDeltaMovement().z));
		}
		ServerLevel level = (ServerLevel) player.level();
		Vec3 c = player.position();
		level.sendParticles(dust(slashColour(AstaForm.of(s.form)), 1.8f), c.x, c.y + 1.0, c.z, 24, 0.6, 0.3, 0.6, 0.0);
		sound(level, c, SoundEvents.PHANTOM_FLAP, 1.0f, 0.6f);
	}

	public static void stopFlight(ServerPlayer player) {
		AstaState s = peek(player);
		boolean was = s != null && s.flying;
		if (was) {
			AstaState n = state(player).copy();
			n.flying = false;
			save(player, n);
			com.projecthero.mod.flight.FlightLanding.ended(player, KEY);
		}
		if (was && !player.getAbilities().instabuild && !player.isSpectator()) {
			player.getAbilities().mayfly = false;
			player.getAbilities().flying = false;
			player.onUpdateAbilities();
			player.resetFallDistance();
		}
	}

	// ---------------------------------------------------------------- the swords (items drawn from the grimoire)

	private static List<ItemStack> allStacks(Player player) {
		Inventory inv = player.getInventory();
		List<ItemStack> out = new ArrayList<>(inv.items);
		out.addAll(inv.offhand);
		out.addAll(inv.armor);
		return out;
	}

	public static int swordCount(Player player) {
		int n = 0;
		for (ItemStack st : allStacks(player)) {
			if (AstaItems.isSword(st)) {
				n += st.getCount();
			}
		}
		return n;
	}

	/** Every Asta sword stack except one of {@code keep}'s type (null: all of them). */
	private static void removeSwords(ServerPlayer player, AstaSword keep) {
		Inventory inv = player.getInventory();
		boolean kept = false;
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack st = inv.getItem(i);
			if (!AstaItems.isSword(st)) {
				continue;
			}
			if (keep != null && !kept && st.is(AstaItems.sword(keep))) {
				kept = true;
				if (st.getCount() > 1) {
					st.setCount(1);
				}
				continue;
			}
			inv.setItem(i, ItemStack.EMPTY);
		}
		inv.setChanged();
	}

	/** The current sword into his hand (or anywhere in his inventory) -- exactly one. */
	static void giveSword(ServerPlayer player) {
		AstaSword w = sword(player);
		removeSwords(player, w);
		if (swordCount(player) == 0) {
			ItemStack stack = new ItemStack(AstaItems.sword(w));
			Inventory inv = player.getInventory();
			if (inv.getSelected().isEmpty()) {
				inv.setItem(inv.selected, stack);
			} else if (!inv.add(stack)) {
				return; // a full inventory: the audit tries again
			}
			inv.setChanged();
		}
	}

	/** Every second: exactly one Asta sword, of the drawn type. */
	public static void auditSword(ServerPlayer player) {
		if (!hasPower(player) || player.isSpectator()) {
			return;
		}
		AstaSword w = sword(player);
		boolean right = true;
		int count = 0;
		for (ItemStack st : allStacks(player)) {
			if (AstaItems.isSword(st)) {
				count += st.getCount();
				right &= st.is(AstaItems.sword(w));
			}
		}
		if (count != 1 || !right) {
			giveSword(player);
		}
	}

	/** V: the next sword he has (the katana only once it's unlocked). It takes the old one's slot. */
	public static AstaSword switchSword(ServerPlayer player) {
		AstaState s = state(player);
		AstaSword next = AstaSword.of(s.sword);
		for (int i = 1; i <= AstaSword.values().length; i++) {
			AstaSword c = AstaSword.of((s.sword + i) % AstaSword.values().length);
			if (swordUnlocked(player, c)) {
				next = c;
				break;
			}
		}
		setSword(player, next);
		return next;
	}

	/** Draws {@code w} (the tune command may skip its unlock). */
	public static void setSword(ServerPlayer player, AstaSword w) {
		AstaState n = state(player).copy();
		n.sword = w.ordinal();
		save(player, n);
		Inventory inv = player.getInventory();
		boolean placed = false;
		for (int i = 0; i < inv.getContainerSize(); i++) {
			if (AstaItems.isSword(inv.getItem(i))) {
				inv.setItem(i, placed ? ItemStack.EMPTY : new ItemStack(AstaItems.sword(w)));
				placed = true;
			}
		}
		if (!placed) {
			giveSword(player);
		}
		inv.setChanged();
		ServerLevel level = (ServerLevel) player.level();
		Vec3 c = player.position().add(0, 0.7, 0); // at the hip, below his eyes (first person stays clear)
		level.sendParticles(dust(BLACK, 1.0f), c.x, c.y, c.z, 12, 0.3, 0.25, 0.3, 0.0);
		sound(level, c, SoundEvents.BOOK_PAGE_TURN, 1.0f, 1.2f);
		sound(level, c, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 0.6f, 0.8f);
		player.displayClientMessage(Component.translatable("message.projecthero.asta.sword", Component.translatable(w.nameKey()))
				.withStyle(ChatFormatting.GRAY), true);
	}

	/** Moves draw the sword: if it's in the hotbar, it's selected. */
	static void drawSword(ServerPlayer player) {
		Inventory inv = player.getInventory();
		if (AstaItems.isSword(inv.getSelected())) {
			return;
		}
		for (int i = 0; i < Inventory.getSelectionSize(); i++) {
			if (AstaItems.isSword(inv.getItem(i))) {
				inv.selected = i;
				player.connection.send(new ClientboundSetCarriedItemPacket(i));
				return;
			}
		}
	}

	// ---------------------------------------------------------------- the tick

	/**
	 * v0.18.11: Asta is held back (ReleaseGate). Nothing of his stays on: no anti-magic sword in the inventory (they are his grimoire's;
	 * {@link #auditSword} draws it again when the power wakes up). The saved state is not touched.
	 */
	private static void sleep(ServerPlayer player) {
		if (player.tickCount % 20 == 0 && swordCount(player) > 0) {
			removeSwords(player, null);
		}
	}

	public static void tick(ServerPlayer player) {
		if (com.projecthero.mod.hero.ReleaseGate.hidesHero(KEY)) {
			sleep(player);
			return;
		}
		AstaState s = peek(player);
		if (s == null || !s.hasPower) {
			return;
		}
		long now = now(player);
		if (s.orbForm >= 0) {
			tickOrb(player, s, now);
			s = state(player);
		}
		AstaForm f = AstaForm.of(s.form);
		boolean resend = player.tickCount % 5 == 0;
		// stamina: the Black forms and (v0.18.8) Devil Union drain it, anti-magic flight a little more; Base recovers it.
		// A cutscene holds it where it is.
		float delta;
		if (f.black()) {
			delta = -f.drain / 20f;
		} else {
			delta = AstaConfig.STAMINA_REGEN / 20f;
		}
		if (s.flying) {
			delta -= AstaConfig.FLIGHT_DRAIN / 20f;
		}
		if (player.getAbilities().instabuild || com.projecthero.mod.cinematic.Cinematics.playing(player)) {
			delta = Math.max(delta, 0f);
		}
		AstaUnlocks.tickClocks(player, s, f);
		float stamina = Math.max(0f, Math.min(AstaConfig.STAMINA_MAX, s.stamina + delta));
		if (stamina != s.stamina) {
			s.stamina = stamina; // in place: re-sent every 5 ticks
		}
		if (resend) {
			save(player, s.copy());
		}
		if ((f == AstaForm.BLACK_PARTIAL || f == AstaForm.BLACK_FULL) && s.stamina <= 0f) {
			say(player, "message.projecthero.asta.form_spent", ChatFormatting.GRAY);
			setForm(player, AstaForm.BASE);
		}
		if (f == AstaForm.DEVIL_UNION && s.stamina <= 0f) {
			player.displayClientMessage(Component.translatable("message.projecthero.asta.union_end").withStyle(ChatFormatting.RED), true);
			setForm(player, AstaForm.BASE);
		}
		// flight: ends on landing, when the form can't fly, or when the client dropped it
		if (s.flying) {
			if (!f.flies() || player.isSpectator() || player.isPassenger() || player.isFallFlying() || !player.isAlive()) {
				stopFlight(player);
			} else {
				player.resetFallDistance();
				if (!player.getAbilities().instabuild && (!player.getAbilities().mayfly || !player.getAbilities().flying)) {
					if (player.getAbilities().mayfly && !player.getAbilities().flying && now - s.formChangeAt > 10) {
						stopFlight(player);
					} else {
						player.getAbilities().mayfly = true;
						player.getAbilities().flying = true;
						player.onUpdateAbilities();
					}
				}
				if (player.tickCount % 3 == 0) {
					ServerLevel level = (ServerLevel) player.level();
					Vec3 back = player.position().add(0, 1.2, 0).subtract(player.getLookAngle().multiply(0.5, 0, 0.5));
					forOthers(level, player, dust(slashColour(f), 1.0f), back.x, back.y, back.z, 2, 0.3, 0.2, 0.3, 0.0);
				}
			}
		}
		// the parry window: spells in front are sliced, everything else thrown back
		if (s.parryUntil > now) {
			AstaMoves.parryTick(player);
		}
		// the Black forms' look: a little black smoke off him
		if (f.black() && player.tickCount % 4 == 0) {
			ServerLevel level = (ServerLevel) player.level();
			forOthers(level, player, dust(f == AstaForm.DEVIL_UNION ? RED : BLACK, 0.9f), player.getX(), player.getY() + 0.8, player.getZ(), 1, 0.3, 0.35, 0.3, 0.0);
		}
		AstaMoves.tick(player);
		if (player.tickCount % 20 == 0) {
			reconcile(player);
			auditSword(player);
		}
	}
}
