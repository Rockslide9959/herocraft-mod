package com.projecthero.mod.arthur;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.arthur.data.ArthurAttachments;
import com.projecthero.mod.arthur.data.ArthurState;
import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.hero.HeroTiers;
import com.projecthero.mod.hero.power.PowerToggles;

import net.fabricmc.fabric.api.tag.convention.v2.ConventionalEntityTypeTags;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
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
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import org.joml.Vector3f;

/**
 * v0.18.2 Arthur Pendragon, the Prototype Saber: the single server-side API of the power. Nothing else changes {@link ArthurState}
 * (except {@link ArthurSeals} and {@link ArthurMoves}, through this class's helpers). Numbers are in {@link ArthurConfig}; see
 * {@code docs/ARTHUR_PENDRAGON_DESIGN.md}.
 *
 * <ul>
 *   <li><b>Passives</b>: 40 health, 15% off every hit; Magic Resistance (50% off magic, harmful effects wear off twice as fast);
 *   Riding (mount buffs, +25% from the saddle); Gigantic Beast Hunt (+35% to big targets); Instinct (projectile warning and a free
 *   sidestep every 12 s, {@link ArthurDamage}).</li>
 *   <li><b>Mana</b> (0..100) pays for the moves.</li>
 *   <li><b>The 13 Seals</b> on Excalibur open in big fights ({@link ArthurSeals}).</li>
 *   <li><b>Excalibur</b>, the item, is his alone ({@link #auditExcalibur}).</li>
 * </ul>
 */
public final class Arthur {
	public static final String KEY = "arthur";

	private static final ResourceLocation HEALTH_ID = PowerToggles.id("arthur_health");
	/** v0.18.7: the form's natural diamond-level armour (20) and toughness (8). Public for the tests. */
	public static final ResourceLocation ARMOUR_ID = PowerToggles.id("arthur_form_armour");
	public static final ResourceLocation TOUGHNESS_ID = PowerToggles.id("arthur_form_toughness");

	/** Excalibur's gold (the beam, the seals, the HUD). */
	public static final int GOLD = 0xFFD45A;
	public static final int WHITE_GOLD = 0xFFF6D8;
	/** The Holy Lance's white-blue. */
	public static final int LANCE_BLUE = 0xBFE4FF;
	/** Invisible Air's pale wind. */
	public static final int WIND = 0xDDEFFF;
	/** The Red Dragon's red. */
	public static final int DRAGON_RED = 0xE0281E;

	private static final Map<UUID, Long> LAST_MESSAGE = new ConcurrentHashMap<>();
	private static final Map<UUID, Long> LAST_TICK = new ConcurrentHashMap<>();

	private Arthur() {
	}

	public static void clearSessionState() {
		LAST_MESSAGE.clear();
		LAST_TICK.clear();
		ArthurAbilityManager.clearSessionState();
		ArthurMoves.clearSessionState();
	}

	static void forget(UUID id) {
		LAST_MESSAGE.remove(id);
		LAST_TICK.remove(id);
		ArthurAbilityManager.forget(id);
		ArthurMoves.forget(id);
	}

	// ---------------------------------------------------------------- state (client and server)

	public static ArthurState state(ServerPlayer player) {
		return player.getAttachedOrCreate(ArthurAttachments.STATE);
	}

	static void save(ServerPlayer player, ArthurState state) {
		player.setAttached(ArthurAttachments.STATE, state);
	}

	public static ArthurState peek(Player player) {
		return player.getAttachedOrElse(ArthurAttachments.STATE, null);
	}

	public static boolean hasPower(Player player) {
		ArthurState s = peek(player);
		return s != null && s.hasPower;
	}

	static long now(Player player) {
		return player.level().getGameTime();
	}

	/** v0.18.5: he is in the Arthur Pendragon form (H). The moves need it. Client-safe. */
	public static boolean inForm(Player player) {
		ArthurState s = peek(player);
		return s != null && s.hasPower && s.form;
	}

	/** v0.18.7: the Arthur uniform is switched on (N; the default). Client-safe. */
	public static boolean uniformOn(Player player) {
		ArthurState s = peek(player);
		return s == null || !s.uniformOff;
	}

	/**
	 * v0.18.7: he is in the form with the uniform on -- the knight's armour is drawn over his own skin and real armour can't be worn
	 * ({@code TransformArmourLockSources}). Client-safe.
	 */
	public static boolean uniformShows(Player player) {
		return inForm(player) && uniformOn(player);
	}

	/**
	 * v0.18.7 (user: "toggle the Arthur armour by pressing N"): the uniform on / off. Saved and synced to every client at once; works
	 * in or out of the form (it is a preference: out of it, it applies the next time he changes). Looks and the armour rule only: the
	 * uniform never gives armour or resistance. False if nothing changed.
	 */
	public static boolean setUniform(ServerPlayer player, boolean on) {
		if (state(player).uniformOff == !on) {
			return false;
		}
		ArthurState n = state(player).copy();
		n.uniformOff = !on;
		save(player, n);
		return true;
	}

	/** N: flips the uniform, with a sound and an action-bar line. */
	public static void toggleUniform(ServerPlayer player) {
		boolean on = !uniformOn(player);
		setUniform(player, on);
		player.displayClientMessage(Component.translatable(on ? "message.projecthero.arthur.uniform_on" : "message.projecthero.arthur.uniform_off")
				.withStyle(on ? ChatFormatting.GOLD : ChatFormatting.GRAY), true);
		if (inForm(player)) {
			ServerLevel level = (ServerLevel) player.level();
			Vec3 c = player.position().add(0, 1.0, 0);
			sound(level, c, on ? SoundEvents.ARMOR_EQUIP_NETHERITE.value() : SoundEvents.ARMOR_EQUIP_IRON.value(), 0.8f, on ? 1.0f : 0.7f);
			if (on) {
				level.sendParticles(dust(GOLD, 0.9f), c.x, c.y, c.z, 14, 0.35, 0.7, 0.35, 0.0);
			} else {
				level.sendParticles(ParticleTypes.WHITE_ASH, c.x, c.y, c.z, 14, 0.35, 0.7, 0.35, 0.0);
			}
		}
	}

	/**
	 * v0.18.5: how far into the current form change he is, 0..1 (1 = settled, in or out of the form). The client draws the armour
	 * forming / dissolving with it. Client-safe.
	 */
	public static float formChange(Player player, float partial) {
		ArthurState s = peek(player);
		if (s == null || !s.hasPower || s.formChangeAt <= 0L || player.level() == null) {
			return 1f;
		}
		float age = player.level().getGameTime() - s.formChangeAt + partial;
		return age < 0f ? 0f : Math.min(1f, age / ArthurConfig.FORM_TICKS);
	}

	public static float mana(Player player) {
		ArthurState s = peek(player);
		return s == null ? 0f : s.mana;
	}

	/** Open seals (0..13). Client-safe. */
	public static int seals(Player player) {
		ArthurState s = peek(player);
		return s == null || !s.hasPower ? 0 : s.seals;
	}

	/** He is in a big fight (a boss, a raid, a world event). Client-safe. */
	public static boolean inBigFight(Player player) {
		ArthurState s = peek(player);
		return s != null && s.hasPower && s.fightUntil > now(player);
	}

	/** V: Invisible Air is up. Client-safe. */
	public static boolean invisibleAir(Player player) {
		ArthurState s = peek(player);
		return s != null && s.hasPower && s.air;
	}

	/** Strike Air released the wind and it can't be raised yet. Client-safe. */
	public static boolean airReleased(Player player) {
		ArthurState s = peek(player);
		return s != null && s.hasPower && s.airReleasedUntil > now(player);
	}

	/** Shift+C: Mana Burst is on. Client-safe. */
	public static boolean manaBurst(Player player) {
		ArthurState s = peek(player);
		return s != null && s.hasPower && s.burstUntil > now(player);
	}

	/** v0.18.5 Shift+R: Wind Blade charges ready. Client-safe. */
	public static int windCharges(Player player) {
		ArthurState s = peek(player);
		return s == null || !s.hasPower ? 0 : s.windCharges;
	}

	/** v0.18.5 Shift+R: how many Wind Blade charges he can hold (3 from 5 open seals). Client-safe. */
	public static int windChargesMax(Player player) {
		return seals(player) >= ArthurConfig.SEALS_GALE ? ArthurConfig.WIND_BLADE_CHARGES_GALE : ArthurConfig.WIND_BLADE_CHARGES;
	}

	/** v0.18.5 right click: the guard is broken (it can't be raised). Client-safe. */
	public static boolean guardBroken(Player player) {
		ArthurState s = peek(player);
		return s != null && s.hasPower && s.guardBrokenUntil > now(player);
	}

	/** v0.18.5 right click: holding Excalibur's guard up in the form. Client-safe. */
	public static boolean guarding(Player player) {
		return inForm(player) && player.isUsingItem() && ArthurItems.isSword(player.getUseItem());
	}

	/** v0.18.5 Shift+G: Giant-Slayer winding up. Client-safe. */
	public static boolean giantWindingUp(Player player) {
		ArthurState s = peek(player);
		return s != null && s.hasPower && s.giantStart > 0L;
	}

	/** v0.18.5: all 13 seals open -- the Full Release state. Client-safe. */
	public static boolean fullRelease(Player player) {
		return seals(player) >= ArthurConfig.SEALS;
	}

	/** G: in the counter stance. Client-safe. */
	public static boolean countering(Player player) {
		ArthurState s = peek(player);
		return s != null && s.hasPower && s.counterUntil > now(player);
	}

	/** Z: Rhongomyniad charging. Client-safe. */
	public static boolean lanceCharging(Player player) {
		ArthurState s = peek(player);
		return s != null && s.hasPower && s.lanceStart > 0L;
	}

	/** Z: Rhongomyniad firing. Client-safe. */
	public static boolean lanceFiring(Player player) {
		ArthurState s = peek(player);
		return s != null && s.hasPower && s.lanceFireStart > 0L;
	}

	/** Shift+Z: Excalibur charging. Client-safe. */
	public static boolean excaliburCharging(Player player) {
		ArthurState s = peek(player);
		return s != null && s.hasPower && s.excaliburStart > 0L;
	}

	/** Shift+Z: Excalibur firing. Client-safe. */
	public static boolean excaliburFiring(Player player) {
		ArthurState s = peek(player);
		return s != null && s.hasPower && s.excaliburFireStart > 0L;
	}

	/** C: the Red Dragon's mana flood. Client-safe. */
	public static boolean dragonCharging(Player player) {
		ArthurState s = peek(player);
		return s != null && s.hasPower && s.dragonStart > 0L;
	}

	/** Shift+X: gliding on the Dazzling Journey. Client-safe. */
	public static boolean journeying(Player player) {
		ArthurState s = peek(player);
		return s != null && s.hasPower && s.journeyUntil > now(player);
	}

	/** Excalibur at {@code seals} open seals is the Full Release. */
	public static boolean fullRelease(int seals) {
		return seals >= ArthurConfig.SEALS;
	}

	public static int cooldownRemaining(Player player, String id) {
		ArthurState s = peek(player);
		if (s == null) {
			return 0;
		}
		Long ready = s.abilityReadyAt.get(id);
		return ready == null ? 0 : (int) Math.max(0L, ready - now(player));
	}

	public static void startCooldown(ServerPlayer player, String id, int ticks) {
		ArthurState n = state(player).copy();
		n.abilityReadyAt.put(id, now(player) + ticks);
		save(player, n);
	}

	public static void clearCooldowns(ServerPlayer player) {
		ArthurState n = state(player).copy();
		n.abilityReadyAt.clear();
		save(player, n);
	}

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

	public static DustParticleOptions dust(int rgb, float size) {
		return new DustParticleOptions(new Vector3f(((rgb >> 16) & 0xFF) / 255f, ((rgb >> 8) & 0xFF) / 255f, (rgb & 0xFF) / 255f), size);
	}

	// ---------------------------------------------------------------- mana

	/** Spends mana if there is enough ("Not enough mana" otherwise). Creative never pays. */
	public static boolean spend(ServerPlayer player, float amount) {
		ArthurState s = state(player);
		if (!s.hasPower) {
			return false;
		}
		if (player.getAbilities().instabuild || amount <= 0f) {
			return true;
		}
		if (s.mana + 1.0e-3f < amount) {
			say(player, "message.projecthero.arthur.no_mana", ChatFormatting.GRAY);
			return false;
		}
		ArthurState n = s.copy();
		n.mana = Math.max(0f, s.mana - amount);
		save(player, n);
		return true;
	}

	public static void setMana(ServerPlayer player, float value) {
		ArthurState n = state(player).copy();
		n.mana = Math.max(0f, Math.min(ArthurConfig.MANA_MAX, value));
		save(player, n);
	}

	/** {@code /projecthero power tune arthur seals <n>}: sets the open seals (and starts a big fight so they don't close at once). */
	public static void setSeals(ServerPlayer player, int seals) {
		ArthurState n = state(player).copy();
		n.seals = Math.max(0, Math.min(ArthurConfig.SEALS, seals));
		n.resolve = 0f;
		n.sealChangeAt = now(player);
		if (n.seals > 0) {
			n.fightUntil = Math.max(n.fightUntil, now(player) + ArthurConfig.FIGHT_LINGER);
		}
		save(player, n);
	}

	// ---------------------------------------------------------------- targets

	/** A boss for the seals: the {@code c:bosses} tag or 150+ max health. */
	public static boolean isBoss(LivingEntity e) {
		return e.getType().is(ConventionalEntityTypeTags.BOSSES) || e.getMaxHealth() >= ArthurConfig.BOSS_HEALTH;
	}

	/** Gigantic Beast Hunt: a boss, 100+ max health, or 2.5+ blocks tall. */
	public static boolean isGiant(LivingEntity e) {
		return isBoss(e) || e.getMaxHealth() >= ArthurConfig.GIANT_HEALTH || e.getBbHeight() >= ArthurConfig.GIANT_HEIGHT;
	}

	/** Every bonus on one of his hits: Mana Burst, Riding, Gigantic Beast Hunt. Public for the tests. */
	public static float bonus(ServerPlayer player, LivingEntity target, float amount) {
		if (manaBurst(player)) {
			amount *= ArthurConfig.BURST_MULT;
		}
		if (player.getVehicle() instanceof LivingEntity) {
			amount *= ArthurConfig.RIDING_BONUS;
		}
		if (target != null && isGiant(target)) {
			amount *= ArthurConfig.GIANT_BONUS;
		}
		if (fullRelease(player)) {
			amount *= ArthurConfig.FULL_RELEASE_MULT; // v0.18.5: the 13th seal's milestone
		}
		if (stage(player) == ArthurState.CALIBURN) {
			amount *= ArthurConfig.CALIBURN_MULT; // v0.18.7: Caliburn is the lesser sword
		}
		return amount;
	}

	/** One of his moves hits {@code target} for {@code amount} before bonuses (his own damage: squad rules and boss threat see him). */
	public static boolean hit(ServerPlayer player, LivingEntity target, float amount) {
		if (target == null || target == player || !target.isAlive() || !HeroTargets.canHarm(player, target)) {
			return false;
		}
		float dmg = bonus(player, target, amount);
		float before = com.projecthero.mod.ironman.HulkbusterShield.vitality(target);
		boolean landed = com.projecthero.mod.hero.power.AbilityHelpers.hurtBurst(player, target, player.damageSources().playerAttack(player), dmg);
		float dealt = Math.max(0f, before - com.projecthero.mod.ironman.HulkbusterShield.vitality(target));
		if (dealt > 0f) {
			ArthurSeals.onDealt(player, target, dealt);
		}
		return landed || dealt > 0f;
	}

	// ---------------------------------------------------------------- the power

	/** The Sword in the Stone, the command. False if he is already Arthur (or someone else is, unique powers). */
	public static boolean grant(ServerPlayer player) {
		ArthurState old = state(player);
		if (old.hasPower || com.projecthero.mod.hero.ReleaseGate.hidesHero(KEY)) { // v0.18.2: ReleaseGate
			return false;
		}
		if (com.projecthero.mod.hero.UniquePowers.refuse(player, KEY)) {
			return false;
		}
		HeroTiers.claimPrimary(player, KEY);
		ArthurState s = new ArthurState();
		s.hasPower = true;
		s.uniformOff = old.uniformOff; // v0.18.7: the N uniform choice is a preference
		s.swordStage = ArthurState.CALIBURN; // v0.18.7: the stone gives Caliburn (the Lady of the Lake gives Excalibur later)
		s.mana = ArthurConfig.MANA_MAX;
		s.air = true;
		// v0.18.5: drawing the sword transforms him straight away (H changes back and forth afterwards)
		s.form = true;
		s.formChangeAt = now(player);
		save(player, s);
		reconcile(player);
		giveExcalibur(player);
		player.setHealth(player.getMaxHealth());
		ServerLevel level = (ServerLevel) player.level();
		Vec3 c = player.position().add(0, 1.0, 0);
		sound(level, c, SoundEvents.BEACON_ACTIVATE, 0.5f, 1.1f);
		level.sendParticles(dust(GOLD, 1.5f), c.x, c.y, c.z, 50, 0.5, 0.9, 0.5, 0.0);
		player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(
				Component.translatable("message.projecthero.arthur.title").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)));
		player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(
				Component.translatable("message.projecthero.arthur.subtitle").withStyle(ChatFormatting.AQUA)));
		player.displayClientMessage(Component.translatable("message.projecthero.arthur.acquired").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), false);
		player.displayClientMessage(Component.translatable("message.projecthero.arthur.acquired_hint").withStyle(ChatFormatting.GRAY), false);
		return true;
	}

	public static void revoke(ServerPlayer player) {
		clearTransient(player);
		ArthurState fresh = new ArthurState();
		fresh.uniformOff = state(player).uniformOff; // v0.18.7: the N uniform choice is a preference
		save(player, fresh);
		reconcile(player);
		removeExcalibur(player, 0);
		forget(player.getUUID());
	}

	/** Death, a new world, leaving: the beams, the charges, the stance and the smash end. */
	public static void clearTransient(ServerPlayer player) {
		ArthurState s = peek(player);
		if (s == null || !s.hasPower) {
			return;
		}
		ArthurMoves.endAll(player);
		ArthurState n = state(player).copy();
		n.lanceStart = 0L;
		n.lanceFireStart = 0L;
		n.excaliburStart = 0L;
		n.excaliburFireStart = 0L;
		n.dragonStart = 0L;
		n.counterUntil = 0L;
		n.smashing = false;
		n.journeyUntil = 0L;
		save(player, n);
		ArthurMoves.forget(player.getUUID());
	}

	public static void onPlayerJoin(ServerPlayer player) {
		if (hasPower(player)) {
			clearTransient(player);
			reconcile(player);
		}
	}

	/** A death: mana full, the seals shut, Excalibur back in hand. */
	public static void onPlayerRespawn(ServerPlayer player) {
		if (!hasPower(player)) {
			return;
		}
		clearTransient(player);
		ArthurState n = state(player).copy();
		n.mana = ArthurConfig.MANA_MAX;
		n.seals = 0;
		n.resolve = 0f;
		n.fightUntil = 0L;
		n.burstUntil = 0L;
		n.untouchableUntil = 0L;
		save(player, n);
		reconcile(player);
		auditExcalibur(player);
	}

	public static void reconcile(ServerPlayer player) {
		ArthurState s = peek(player);
		if (s == null || !s.hasPower) {
			PowerToggles.clearModifier(player, Attributes.MAX_HEALTH, HEALTH_ID);
		} else {
			PowerToggles.modifier(player, Attributes.MAX_HEALTH, HEALTH_ID, ArthurConfig.HEALTH_BONUS, AttributeModifier.Operation.ADD_VALUE);
		}
		// v0.18.7 (user: "In this mode they should have diamond level Armour naturally"): the form, not the uniform, is a full diamond set
		if (s != null && s.hasPower && s.form) {
			PowerToggles.modifier(player, Attributes.ARMOR, ARMOUR_ID, ArthurConfig.FORM_ARMOUR, AttributeModifier.Operation.ADD_VALUE);
			PowerToggles.modifier(player, Attributes.ARMOR_TOUGHNESS, TOUGHNESS_ID, ArthurConfig.FORM_TOUGHNESS, AttributeModifier.Operation.ADD_VALUE);
		} else {
			PowerToggles.clearModifier(player, Attributes.ARMOR, ARMOUR_ID);
			PowerToggles.clearModifier(player, Attributes.ARMOR_TOUGHNESS, TOUGHNESS_ID);
		}
		if (player.getHealth() > player.getMaxHealth()) {
			player.setHealth(player.getMaxHealth());
		}
	}

	// ---------------------------------------------------------------- Excalibur, the item

	private static List<ItemStack> allStacks(Player player) {
		Inventory inv = player.getInventory();
		List<ItemStack> out = new ArrayList<>(inv.items);
		out.addAll(inv.offhand);
		out.addAll(inv.armor);
		return out;
	}

	/** v0.18.7: his sword stacks, Excalibur or Caliburn (the "always exactly one" rule counts both). */
	public static int excaliburCount(Player player) {
		int n = 0;
		for (ItemStack st : allStacks(player)) {
			if (ArthurItems.isSword(st)) {
				n += st.getCount();
			}
		}
		return n;
	}

	/** v0.18.7: the sword his stage gives, or null (Caliburn broken; the Lady of the Lake hasn't handed Excalibur over yet). */
	static net.minecraft.world.item.Item wantedSword(ServerPlayer player) {
		ArthurState s = peek(player);
		if (s == null || !s.hasPower) {
			return null;
		}
		return switch (s.swordStage) {
			case ArthurState.CALIBURN -> ArthurItems.CALIBURN;
			case ArthurState.BROKEN -> null;
			default -> s.swordDueAt > now(player) ? null : ArthurItems.EXCALIBUR;
		};
	}

	static void giveExcalibur(ServerPlayer player) {
		net.minecraft.world.item.Item want = wantedSword(player);
		if (want == null || excaliburCount(player) > 0) {
			return;
		}
		ItemStack sword = new ItemStack(want);
		Inventory inv = player.getInventory();
		if (inv.getSelected().isEmpty()) {
			inv.setItem(inv.selected, sword);
		} else {
			inv.add(sword);
		}
	}

	/** Removes his sword stacks beyond the first {@code keep} (v0.18.7: and any of the wrong kind for his stage). */
	private static boolean removeExcalibur(ServerPlayer player, int keep) {
		boolean removed = false;
		Inventory inv = player.getInventory();
		net.minecraft.world.item.Item want = wantedSword(player);
		int kept = 0;
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack st = inv.getItem(i);
			if (ArthurItems.isSword(st)) {
				if (kept < keep && st.is(want)) {
					kept++;
				} else {
					inv.setItem(i, ItemStack.EMPTY);
					removed = true;
				}
			}
		}
		ItemStack carried = player.containerMenu.getCarried();
		if (ArthurItems.isSword(carried) && (kept >= keep || !carried.is(want))) {
			player.containerMenu.setCarried(ItemStack.EMPTY);
			removed = true;
		}
		return removed;
	}

	/**
	 * Once a second: Arthur always has exactly one Excalibur (a lost one comes back); anyone else (not in Creative, testing) loses
	 * theirs. Dropped Excaliburs never become items in the world ({@code ArthurMod}'s entity-load hook).
	 */
	public static void auditExcalibur(ServerPlayer player) {
		if (hasPower(player)) {
			net.minecraft.world.item.Item want = wantedSword(player);
			if (want == null) {
				removeExcalibur(player, 0); // v0.18.7: Caliburn broken / Excalibur still in the Lady's hand
				auditFragments(player);
				return;
			}
			if (wrongSword(player, want)) {
				removeExcalibur(player, 1); // v0.18.7: a Caliburn left over after the Lady's gift (or a tuned stage)
			}
			if (excaliburCount(player) == 0 && !player.containerMenu.getCarried().is(want)) {
				giveExcalibur(player);
			} else if (excaliburCount(player) > 1) {
				removeExcalibur(player, 1);
			}
			if (want == ArthurItems.EXCALIBUR) {
				removeFragments(player);
			}
		} else if (!player.gameMode.getGameModeForPlayer().isCreative() && excaliburCount(player) > 0) {
			removeExcalibur(player, 0);
		}
	}

	private static boolean wrongSword(ServerPlayer player, net.minecraft.world.item.Item want) {
		for (ItemStack st : allStacks(player)) {
			if (ArthurItems.isSword(st) && !st.is(want)) {
				return true;
			}
		}
		return false;
	}

	// ---------------------------------------------------------------- v0.18.7: Caliburn -> Excalibur -> Avalon

	/** His sword stage ({@link ArthurState#CALIBURN} .. {@link ArthurState#AVALON}); -1 without the power. Client-safe. */
	public static int stage(Player player) {
		ArthurState s = peek(player);
		return s == null || !s.hasPower ? -1 : s.swordStage;
	}

	/** He holds Avalon (the passive heal and the once-per-10-minutes save). Client-safe. */
	public static boolean avalon(Player player) {
		return stage(player) == ArthurState.AVALON;
	}

	/** Avalon's save is ready. Client-safe. */
	public static boolean avalonReady(Player player) {
		ArthurState s = peek(player);
		return avalon(player) && s.avalonReadyAt <= now(player);
	}

	/** Untouchable after Avalon turned a killing blow aside. Client-safe. */
	public static boolean untouchable(Player player) {
		ArthurState s = peek(player);
		return s != null && s.hasPower && s.untouchableUntil > now(player);
	}

	/** The move is allowed by his sword stage: none with Caliburn broken, and not the locked ones with Caliburn. Client-safe. */
	public static boolean stageAllows(Player player, String id) {
		int st = stage(player);
		if (st == ArthurState.BROKEN) {
			return false;
		}
		return st != ArthurState.CALIBURN || !ArthurConfig.CALIBURN_LOCKED.contains(id);
	}

	/** The refusal line for a move his stage stops, or null. */
	static String stageRefusal(Player player, String id) {
		if (stageAllows(player, id)) {
			return null;
		}
		return stage(player) == ArthurState.BROKEN ? "message.projecthero.arthur.caliburn_broken_refuse" : "message.projecthero.arthur.caliburn_locked";
	}

	/**
	 * Caliburn shatters (the 5th Seal opened, {@link ArthurSeals#openSeal}): a burst of gold shards and a crack, a title, and the
	 * fragments in its place. Everything running stops. False if he isn't on Caliburn.
	 */
	public static boolean breakCaliburn(ServerPlayer player) {
		if (stage(player) != ArthurState.CALIBURN) {
			return false;
		}
		clearTransient(player);
		Inventory inv = player.getInventory();
		int slot = -1;
		for (int i = 0; i < inv.getContainerSize(); i++) {
			if (ArthurItems.isCaliburn(inv.getItem(i))) {
				slot = slot < 0 ? i : slot;
				inv.setItem(i, ItemStack.EMPTY);
			}
		}
		if (ArthurItems.isCaliburn(player.containerMenu.getCarried())) {
			player.containerMenu.setCarried(ItemStack.EMPTY);
		}
		ArthurState n = state(player).copy();
		n.swordStage = ArthurState.BROKEN;
		save(player, n);
		ItemStack shards = new ItemStack(ArthurItems.CALIBURN_FRAGMENTS);
		if (slot >= 0 && inv.getItem(slot).isEmpty()) {
			inv.setItem(slot, shards);
		} else if (!inv.add(shards)) {
			player.drop(shards, false);
		}
		ServerLevel level = (ServerLevel) player.level();
		Vec3 c = ArthurMoves.handPos(player);
		level.sendParticles(new net.minecraft.core.particles.ItemParticleOption(ParticleTypes.ITEM, new ItemStack(ArthurItems.CALIBURN)), c.x, c.y, c.z,
				40, 0.25, 0.25, 0.25, 0.25);
		level.sendParticles(dust(GOLD, 1.4f), c.x, c.y, c.z, 40, 0.5, 0.5, 0.5, 0.0);
		level.sendParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 1, 0, 0, 0, 0);
		sound(level, c, SoundEvents.ITEM_BREAK, 1.2f, 0.6f);
		sound(level, c, SoundEvents.GLASS_BREAK, 1.0f, 0.7f);
		sound(level, c, SoundEvents.ANVIL_LAND, 0.6f, 0.5f);
		player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(
				Component.translatable("message.projecthero.arthur.caliburn_breaks.title").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)));
		player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(
				Component.translatable("message.projecthero.arthur.caliburn_breaks.subtitle").withStyle(ChatFormatting.AQUA)));
		player.displayClientMessage(Component.translatable("message.projecthero.arthur.caliburn_breaks").withStyle(ChatFormatting.GOLD), false);
		return true;
	}

	/** Broken Caliburn: the fragments are never lost for good -- with none on him, none thrown near him and no scene playing, they come back. */
	private static void auditFragments(ServerPlayer player) {
		ArthurState s = state(player);
		if (s.swordStage != ArthurState.BROKEN) {
			return;
		}
		for (ItemStack st : allStacks(player)) {
			if (ArthurItems.isFragments(st)) {
				return;
			}
		}
		if (ArthurItems.isFragments(player.containerMenu.getCarried()) || !thrownFragments(player).isEmpty()) {
			return;
		}
		ItemStack shards = new ItemStack(ArthurItems.CALIBURN_FRAGMENTS);
		if (!player.getInventory().add(shards)) {
			player.drop(shards, false);
		}
	}

	private static void removeFragments(ServerPlayer player) {
		Inventory inv = player.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			if (ArthurItems.isFragments(inv.getItem(i))) {
				inv.setItem(i, ItemStack.EMPTY);
			}
		}
	}

	/** The fragments he threw (or any lying near him), as item entities within {@link ArthurConfig#FRAGMENT_RANGE}. */
	static List<net.minecraft.world.entity.item.ItemEntity> thrownFragments(ServerPlayer player) {
		return player.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
				player.getBoundingBox().inflate(ArthurConfig.FRAGMENT_RANGE),
				e -> e.isAlive() && ArthurItems.isFragments(e.getItem()) && (e.getOwner() == null || e.getOwner() == player));
	}

	/** Twice a second while broken: fragments sinking in a lake or the sea call the Lady of the Lake. */
	static void lakeCheck(ServerPlayer player) {
		for (net.minecraft.world.entity.item.ItemEntity e : thrownFragments(player)) {
			if (!e.isInWater()) {
				continue;
			}
			BlockPos surface = lakeSurface(e.level(), e.blockPosition());
			if (surface != null) {
				ladyOfTheLake(player, e, surface);
				return;
			}
		}
	}

	/**
	 * The top water block above {@code pos} if it is part of a lake or the sea: at least {@link ArthurConfig#LAKE_MIN_SURFACE}
	 * connected water sources on that level with open sky-side above (no water on top). Null otherwise. Public for the tests.
	 */
	public static BlockPos lakeSurface(net.minecraft.world.level.Level level, BlockPos pos) {
		BlockPos p = pos;
		if (!water(level, p)) {
			p = p.below();
			if (!water(level, p)) {
				return null;
			}
		}
		int up = 0;
		while (water(level, p.above()) && up++ < 64) {
			p = p.above();
		}
		java.util.ArrayDeque<BlockPos> queue = new java.util.ArrayDeque<>();
		java.util.Set<BlockPos> seen = new java.util.HashSet<>();
		queue.add(p);
		seen.add(p);
		int count = 0;
		while (!queue.isEmpty() && seen.size() < 512) {
			BlockPos q = queue.poll();
			if (!level.getFluidState(q).isSource() || water(level, q.above())) {
				continue;
			}
			if (++count >= ArthurConfig.LAKE_MIN_SURFACE) {
				return p;
			}
			for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
				BlockPos nq = q.relative(d);
				if (seen.add(nq) && water(level, nq)) {
					queue.add(nq);
				}
			}
		}
		return null;
	}

	private static boolean water(net.minecraft.world.level.Level level, BlockPos p) {
		return level.getFluidState(p).is(net.minecraft.tags.FluidTags.WATER);
	}

	/**
	 * The Lady of the Lake answers: the fragments sink, a hand rises from the water holding Excalibur ({@link ArthurItems.LadyHandEntity})
	 * and after {@link ArthurConfig#LADY_GIVE_AT} ticks the sword flies to him ({@link #tick} hands it over). Public for the tests.
	 */
	public static void ladyOfTheLake(ServerPlayer player, net.minecraft.world.entity.item.ItemEntity fragments, BlockPos surface) {
		if (stage(player) != ArthurState.BROKEN) {
			return;
		}
		if (fragments != null) {
			fragments.discard();
		}
		removeFragments(player);
		ArthurState n = state(player).copy();
		n.swordStage = ArthurState.EXCALIBUR;
		n.swordDueAt = now(player) + ArthurConfig.LADY_GIVE_AT;
		save(player, n);
		ServerLevel level = (ServerLevel) player.level();
		ArthurItems.LadyHandEntity hand = new ArthurItems.LadyHandEntity(ArthurItems.LADY_HAND, level);
		Vec3 at = Vec3.atBottomCenterOf(surface).add(0, 0.9, 0);
		Vec3 to = player.position().subtract(at);
		hand.moveTo(at.x, at.y, at.z, (float) Math.toDegrees(Math.atan2(-to.x, to.z)), 0f);
		hand.owner = player.getUUID();
		level.addFreshEntity(hand);
		player.displayClientMessage(Component.translatable("message.projecthero.arthur.lady_rises").withStyle(ChatFormatting.AQUA), false);
	}

	/** The Lady's hand has held the sword up long enough: Excalibur is his (the full kit). */
	private static void receiveExcalibur(ServerPlayer player) {
		ArthurState n = state(player).copy();
		n.swordDueAt = 0L;
		save(player, n);
		giveExcalibur(player);
		drawExcalibur(player);
		ServerLevel level = (ServerLevel) player.level();
		Vec3 c = player.position().add(0, 1.0, 0);
		sound(level, c, SoundEvents.BEACON_ACTIVATE, 0.8f, 1.3f);
		sound(level, c, SoundEvents.BELL_BLOCK, 1.0f, 0.9f);
		level.sendParticles(dust(GOLD, 1.6f), c.x, c.y, c.z, 50, 0.5, 0.9, 0.5, 0.0);
		level.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 30, 0.4, 0.8, 0.4, 0.05);
		player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(
				Component.translatable("message.projecthero.arthur.excalibur_given.title").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)));
		player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(
				Component.translatable("message.projecthero.arthur.excalibur_given.subtitle").withStyle(ChatFormatting.AQUA)));
		player.displayClientMessage(Component.translatable("message.projecthero.arthur.excalibur_given").withStyle(ChatFormatting.GOLD), false);
	}

	/** The first Full Release with Excalibur: Avalon, the scabbard, is his for good ({@link ArthurSeals#openSeal}). */
	public static boolean unlockAvalon(ServerPlayer player) {
		if (stage(player) != ArthurState.EXCALIBUR) {
			return false;
		}
		ArthurState n = state(player).copy();
		n.swordStage = ArthurState.AVALON;
		n.avalonReadyAt = 0L;
		save(player, n);
		ServerLevel level = (ServerLevel) player.level();
		Vec3 c = player.position().add(0, 1.0, 0);
		sound(level, c, SoundEvents.BEACON_POWER_SELECT, 1.0f, 0.8f);
		sound(level, c, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.0f, 0.5f);
		level.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 50, 0.6, 1.0, 0.6, 0.06);
		player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(
				Component.translatable("message.projecthero.arthur.avalon.title").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)));
		player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(
				Component.translatable("message.projecthero.arthur.avalon.subtitle").withStyle(ChatFormatting.GOLD)));
		player.displayClientMessage(Component.translatable("message.projecthero.arthur.avalon").withStyle(ChatFormatting.AQUA), false);
		return true;
	}

	/**
	 * Avalon turns a killing blow aside ({@code ArthurDamage}'s death hook): he is left on {@link ArthurConfig#AVALON_SAVE_HEALTH}
	 * and untouchable for {@link ArthurConfig#AVALON_UNTOUCHABLE} ticks; then it waits {@link ArthurConfig#AVALON_COOLDOWN}. False
	 * if it can't (no Avalon, or it isn't ready). Public for the tests.
	 */
	public static boolean avalonSave(ServerPlayer player) {
		if (!avalonReady(player)) {
			return false;
		}
		long now = now(player);
		ArthurState n = state(player).copy();
		n.avalonReadyAt = now + ArthurConfig.AVALON_COOLDOWN;
		n.untouchableUntil = now + ArthurConfig.AVALON_UNTOUCHABLE;
		save(player, n);
		player.setHealth(Math.min(player.getMaxHealth(), ArthurConfig.AVALON_SAVE_HEALTH));
		player.clearFire();
		ServerLevel level = (ServerLevel) player.level();
		Vec3 c = player.position().add(0, 1.0, 0);
		sound(level, c, SoundEvents.TOTEM_USE, 0.7f, 1.4f);
		sound(level, c, SoundEvents.BELL_RESONATE, 1.0f, 1.5f);
		level.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 60, 0.5, 1.0, 0.5, 0.08);
		level.sendParticles(dust(WHITE_GOLD, 1.5f), c.x, c.y, c.z, 40, 0.6, 1.0, 0.6, 0.0);
		player.displayClientMessage(Component.translatable("message.projecthero.arthur.avalon_save").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD), true);
		return true;
	}

	/** The command's {@code tune arthur stage}: straight to a stage (the right sword, the fragments, Avalon ready). */
	public static void setStage(ServerPlayer player, int stage) {
		ArthurState n = state(player).copy();
		n.swordStage = Math.max(ArthurState.CALIBURN, Math.min(ArthurState.AVALON, stage));
		n.swordDueAt = 0L;
		n.avalonReadyAt = 0L;
		n.untouchableUntil = 0L;
		save(player, n);
		if (n.swordStage == ArthurState.BROKEN) {
			auditExcalibur(player);
		} else {
			removeFragments(player);
			auditExcalibur(player);
		}
	}

	/** A sword move: if his sword is on the hotbar but not in hand, switch to it (the client follows). */
	public static void drawExcalibur(ServerPlayer player) {
		Inventory inv = player.getInventory();
		if (ArthurItems.isSword(inv.getSelected())) {
			return;
		}
		for (int i = 0; i < Inventory.getSelectionSize(); i++) {
			if (ArthurItems.isSword(inv.getItem(i))) {
				inv.selected = i;
				player.connection.send(new ClientboundSetCarriedItemPacket(i));
				return;
			}
		}
	}

	// ---------------------------------------------------------------- toggles

	/**
	 * v0.18.5 H: into the Arthur Pendragon form (the knight's armour forms from the feet up in a swirl of wind, {@link #formEffects})
	 * or out of it (it dissolves from the head down; his beams, charges and stance end). Refused while a change is still playing.
	 */
	public static boolean toggleForm(ServerPlayer player) {
		ArthurState s = state(player);
		if (!s.hasPower) {
			return false;
		}
		long now = now(player);
		if (s.formChangeAt > 0L && now - s.formChangeAt < ArthurConfig.FORM_TICKS && now >= s.formChangeAt) {
			return false;
		}
		if (s.form) {
			clearTransient(player);
		}
		ArthurState n = state(player).copy();
		n.form = !s.form;
		n.formChangeAt = now;
		save(player, n);
		reconcile(player); // v0.18.7: the form's armour comes and goes with it
		ServerLevel level = (ServerLevel) player.level();
		Vec3 c = player.position().add(0, 1.0, 0);
		if (n.form) {
			sound(level, c, SoundEvents.BREEZE_CHARGE, 0.9f, 0.8f);
			sound(level, c, SoundEvents.BREEZE_IDLE_GROUND, 0.8f, 1.3f);
		} else {
			sound(level, c, SoundEvents.BREEZE_IDLE_AIR, 0.8f, 0.7f);
			sound(level, c, SoundEvents.ARMOR_EQUIP_IRON.value(), 0.8f, 0.7f);
			level.sendParticles(ParticleTypes.SMALL_GUST, c.x, c.y, c.z, 6, 0.4, 0.6, 0.4, 0.0);
		}
		return true;
	}

	/**
	 * v0.18.5: the transform's sound and light while it plays: a ring of wind and gold motes climbing him with the armour line
	 * (falling with it on the way out), plate clanks as the greaves, the cuirass and the gauntlets lock on, and a bell when it is done.
	 */
	static void formEffects(ServerPlayer player, ArthurState s, long now) {
		if (s.formChangeAt <= 0L) {
			return;
		}
		long age = now - s.formChangeAt;
		if (age < 0L || age > ArthurConfig.FORM_TICKS) {
			return;
		}
		ServerLevel level = (ServerLevel) player.level();
		float t = age / (float) ArthurConfig.FORM_TICKS;
		double line = (s.form ? t : 1f - t) * player.getBbHeight();
		Vec3 base = player.position();
		if (age < ArthurConfig.FORM_TICKS) {
			for (int i = 0; i < 3; i++) {
				double a = age * 0.55 + i * (Math.PI * 2 / 3);
				double r = 0.75 - 0.2 * t;
				double x = base.x + Math.cos(a) * r, z = base.z + Math.sin(a) * r, y = base.y + line;
				level.sendParticles(dust(i == 0 ? GOLD : WHITE_GOLD, 0.9f), x, y, z, 1, 0.02, 0.02, 0.02, 0.0);
				if (i == 0 && age % 3 == 0) { // a thin wisp of wind, not a cloud bank (it hid the armour forming)
					level.sendParticles(ParticleTypes.WHITE_ASH, x, y, z, 2, 0.05, 0.05, 0.05, 0.0);
				}
			}
			if (age == 0) { // one burst of wind at his feet as it begins (more hid the armour forming)
				level.sendParticles(ParticleTypes.SMALL_GUST, base.x, base.y + 0.1, base.z, 2, 0.6, 0.0, 0.6, 0.0);
			}
		}
		Vec3 c = base.add(0, 1.0, 0);
		if (s.form) {
			if (age == 8 || age == 16 || age == 24) {
				sound(level, c, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 0.9f, 0.85f + age * 0.012f);
			}
			if (age == ArthurConfig.FORM_TICKS) {
				sound(level, c, SoundEvents.BELL_RESONATE, 0.5f, 1.6f);
				sound(level, c, SoundEvents.AMETHYST_BLOCK_CHIME, 1.0f, 1.2f);
				level.sendParticles(ParticleTypes.GUST, c.x, base.y + 0.2, c.z, 1, 0.0, 0.0, 0.0, 0.0);
				level.sendParticles(dust(GOLD, 1.3f), c.x, c.y, c.z, 30, 0.45, 0.8, 0.45, 0.0);
			}
		}
	}

	/** V: Invisible Air on / off. Refused while the wind is released (after Strike Air). */
	public static boolean toggleAir(ServerPlayer player) {
		ArthurState s = state(player);
		if (!s.hasPower) {
			return false;
		}
		if (!s.air && s.airReleasedUntil > now(player)) {
			say(player, "message.projecthero.arthur.air_released", ChatFormatting.GRAY);
			return false;
		}
		ArthurState n = s.copy();
		n.air = !s.air;
		save(player, n);
		ServerLevel level = (ServerLevel) player.level();
		Vec3 c = player.position().add(0, 1.0, 0);
		sound(level, c, SoundEvents.BREEZE_IDLE_GROUND, 0.6f, n.air ? 1.2f : 0.8f);
		level.sendParticles(ParticleTypes.CLOUD, c.x, c.y, c.z, 12, 0.4, 0.5, 0.4, 0.04);
		return true;
	}

	/** Strike Air spends the wind: Invisible Air drops and can't be raised for a while. */
	static void releaseAir(ServerPlayer player) {
		ArthurState n = state(player).copy();
		n.air = false;
		n.airReleasedUntil = now(player) + ArthurConfig.AIR_RELEASED_TICKS;
		save(player, n);
	}

	// ---------------------------------------------------------------- tick

	public static void tick(ServerPlayer player) {
		ArthurState s = player.getAttachedOrElse(ArthurAttachments.STATE, null);
		if (s == null || !s.hasPower) {
			if (player.tickCount % 20 == 0 && excaliburCount(player) > 0) {
				auditExcalibur(player);
			}
			return;
		}
		long now = now(player);
		Long prev = LAST_TICK.put(player.getUUID(), now);
		if (prev != null && prev == now) {
			return;
		}
		// mana
		float regen = s.seals > 0 ? ArthurConfig.MANA_REGEN_SEALED_OPEN : ArthurConfig.MANA_REGEN;
		if (s.seals >= ArthurConfig.SEALS) {
			regen *= 2f; // v0.18.5: Full Release
		}
		if (!s.hasPower || s.excaliburFireStart == 0L) {
			s.mana = Math.min(ArthurConfig.MANA_MAX, s.mana + regen / 20f);
		}
		ArthurSeals.tick(player);
		// v0.18.7: the Lady of the Lake hands Excalibur over; broken fragments in a lake; Avalon's heal and its ready again
		s = state(player);
		if (s.swordDueAt > 0L && now >= s.swordDueAt) {
			receiveExcalibur(player);
		}
		if (s.swordStage == ArthurState.BROKEN && player.tickCount % 10 == 0) {
			lakeCheck(player);
		}
		if (s.swordStage == ArthurState.AVALON) {
			if (now % ArthurConfig.AVALON_HEAL_INTERVAL == 0 && player.getHealth() < player.getMaxHealth() && player.isAlive()) {
				player.heal(ArthurConfig.AVALON_HEAL);
			}
			if (s.avalonReadyAt > 0L && now >= s.avalonReadyAt) {
				ArthurState n = state(player).copy();
				n.avalonReadyAt = 0L;
				save(player, n);
				player.displayClientMessage(Component.translatable("message.projecthero.arthur.avalon_ready").withStyle(ChatFormatting.AQUA), true);
			}
		}
		if (player.tickCount % 20 == 0) {
			reconcile(player);
			auditExcalibur(player);
			magicResistance(player);
		}
		riding(player);
		formEffects(player, s, now); // v0.18.5
		ArthurDamage.instinctWarn(player);
		ArthurMoves.tick(player);
		if (now % ArthurConfig.SYNC_INTERVAL == 0) {
			save(player, state(player).copy());
		}
	}

	/** Magic Resistance: every second, each harmful effect loses another second (they wear off twice as fast). */
	static void magicResistance(ServerPlayer player) {
		List<MobEffectInstance> harmful = new ArrayList<>();
		for (MobEffectInstance e : player.getActiveEffects()) {
			Holder<MobEffect> eff = e.getEffect();
			if (eff.value().getCategory() == MobEffectCategory.HARMFUL && !e.isInfiniteDuration() && e.getDuration() > 20) {
				harmful.add(e);
			}
		}
		for (MobEffectInstance e : harmful) {
			player.removeEffect(e.getEffect());
			player.addEffect(new MobEffectInstance(e.getEffect(), e.getDuration() - 20, e.getAmplifier(), e.isAmbient(), e.isVisible(), e.showIcon()));
		}
	}

	/** Riding: whatever he rides is faster, jumps higher, is tougher and never takes fall damage. */
	static void riding(ServerPlayer player) {
		Entity v = player.getVehicle();
		if (!(v instanceof LivingEntity mount)) {
			return;
		}
		mount.resetFallDistance();
		if (player.tickCount % 20 == 0) {
			mount.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 50, 1, true, false, false));
			mount.addEffect(new MobEffectInstance(MobEffects.JUMP, 50, 1, true, false, false));
			mount.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 50, 1, true, false, false));
		}
	}
}
