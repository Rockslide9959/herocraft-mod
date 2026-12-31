package com.projecthero.mod.ironman.extremis;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.dampener.PowersOff;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManIntegrity;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.era1.ExtremisArsenal;
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.ironman.suit.EraFour;
import com.projecthero.mod.ironman.suit.SuitDefence;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.11 the Extremis virus (docs/EXTREMIS_PLAN.md): an upgrade of the Tony Stark power, saved with it ({@link TonyStarkState#extremis}),
 * kept through death and lost only with the power. It heals him slowly out of fights, and makes the Mk XVI Extremis the best suit there is:
 * Resistance IV, a quarter more damage, the fastest flight, and it heals him even in a fight and slowly mends itself up to 60%. A Power Dampener or an EMP
 * cuts the link ({@link #active}): no bonuses until it is over.
 */
public final class Extremis {
	public static final String SUIT = EraFour.EXTREMIS;
	public static final int RESISTANCE = 4;
	public static final float DAMAGE = 1.25f;
	/** The Mk XVI's flight with the virus: 32 / 86 / 125 blocks a second, more than the Mk VIII's boost. */
	public static final double FLIGHT = 1.6;
	/** Out of fights: health every {@link #HEAL_EVERY} ticks. In the suit twice as much, and half of that in a fight. */
	public static final float HEAL = 1f;
	public static final int HEAL_EVERY = 40;
	/** The worn suit mends itself (user, v0.18.11): this share of its whole integrity every {@link #REPAIR_EVERY} ticks (3.5 s), in a fight or not, and never past {@link #REPAIR_UP_TO}. */
	public static final float REPAIR = 0.01f, REPAIR_UP_TO = 0.6f;
	public static final int REPAIR_EVERY = 70;
	/** How long each helping of Regeneration I lasts; it is renewed at half. */
	public static final int REGEN_TICKS = 300;
	/** An EMP cuts the link this long. */
	public static final int CUT_TICKS = 160;

	/** Until when an EMP cuts his link: a cooldown entry, so it is saved and the client knows it. */
	private static final String CUT = "extremis_cut";

	private Extremis() {
	}

	public static void initialize() {
		ExtremisScene.initialize();
		Undersheath.initialize();
		ExtremisCall.initialize();
		ExtremisPlates.initialize();
		ExtremisPayload.initialize();
		SuitDefence.change((p, suit, level) -> SUIT.equals(suit) && active(p) && !ExtremisArsenal.platesOut(p) ? Math.max(level, RESISTANCE) : level);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			ExtremisCall.forget(handler.getPlayer());
			EveryMark.forget(handler.getPlayer());
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> server.getPlayerList().getPlayers().forEach(Extremis::tick));
	}

	/** Either side: is the virus in him? */
	public static boolean has(Player p) {
		TonyStarkState s = p == null ? null : p.getAttachedOrElse(ModAttachments.TONY_STARK_STATE, null);
		return s != null && s.hasPower && s.extremis;
	}

	/** Either side: is it in him and working (no dampener, no EMP)? */
	public static boolean active(Player p) {
		return has(p) && !PowersOff.off(p) && !cut(p);
	}

	public static boolean cut(Player p) {
		TonyStarkState s = p.getAttachedOrElse(ModAttachments.TONY_STARK_STATE, null);
		Long until = s == null ? null : s.abilityReadyAt.get(SUIT + "/" + CUT);
		return until != null && until > p.level().getGameTime();
	}

	/** An EMP hit him. */
	public static void emp(ServerPlayer p) {
		if (has(p) && !com.projecthero.mod.ironman.ability.era1.EndoSymMoves.immune(p)) { // (the living Mk XVIII shrugs an EMP off)
			TonyStark.triggerCooldown(p, SUIT, CUT, CUT_TICKS);
			say(p, "cut");
		}
	}

	static void say(ServerPlayer p, String key) {
		p.displayClientMessage(Component.translatable("message.projecthero.extremis." + key).withStyle(ChatFormatting.GOLD), true);
	}

	/** The virus goes in, for good. */
	public static void give(ServerPlayer p) {
		TonyStarkState s = TonyStark.state(p).copy();
		s.extremis = true;
		p.setAttached(ModAttachments.TONY_STARK_STATE, s);
	}

	/** The virus is driven out of him (he puts the living Mk XVIII on): all it gave him goes, his suits stay his, and a new serum works again. */
	public static void remove(ServerPlayer p) {
		if (!has(p)) {
			return;
		}
		TonyStarkState s = TonyStark.state(p).copy();
		s.extremis = false;
		s.abilityReadyAt.remove(SUIT + "/" + CUT);
		p.setAttached(ModAttachments.TONY_STARK_STATE, s);
		p.removeAttached(Undersheath.STATE); // (its plating goes with the next tick; a split, a mind link and calls under way end there too)
		p.removeAttached(Undersheath.COLOUR);
		MobEffectInstance now = p.getEffect(MobEffects.REGENERATION);
		if (now != null && now.getAmplifier() == 0 && !now.isVisible() && !now.showIcon() && now.getDuration() <= REGEN_TICKS) {
			p.removeEffect(MobEffects.REGENERATION);
		}
	}

	/** {@code IronManDamage}, outgoing. */
	public static float outgoing(ServerPlayer p) {
		return SUIT.equals(IronManArmor.wornSuitId(p)) && active(p) ? DAMAGE : 1f;
	}

	/** Client: how much faster this suit flies. */
	public static double flight(Player p, String suitId) {
		return SUIT.equals(suitId) && active(p) ? FLIGHT : 1.0;
	}

	/** v0.18.11 (user): Regeneration I at all times, an EMP or not; without particles or an icon. A stronger one is left alone. */
	private static void regenerate(ServerPlayer p) {
		MobEffectInstance now = p.getEffect(MobEffects.REGENERATION);
		if (now == null || now.getAmplifier() == 0 && !now.isInfiniteDuration() && now.getDuration() <= REGEN_TICKS / 2) {
			p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, REGEN_TICKS, 0, false, false, false)); // (it heals at every 50th tick that is left)
		}
	}

	/** One tick for this player. Public for the gametests. */
	public static void tick(ServerPlayer p) {
		Undersheath.tick(p);
		ExtremisPlates.tick(p);
		ExtremisCall.tick(p);
		EveryMark.tick(p);
		MindLink.tick(p);
		if (p.tickCount % 20 == 0 && p.isAlive() && has(p) && !PowersOff.off(p)) {
			regenerate(p);
		}
		if (p.tickCount % REPAIR_EVERY == 0 && p.isAlive() && SUIT.equals(IronManArmor.wornSuitId(p)) && active(p)) {
			float now = IronManEnergy.integrity(p, SUIT), max = IronManEnergy.maxIntegrity(SUIT), upTo = max * REPAIR_UP_TO;
			if (now < upTo) {
				IronManEnergy.setIntegrity(p, SUIT, Math.min(upTo, now + max * REPAIR));
			}
		}
		if (p.tickCount % 20 != 0 || !p.isAlive() || !active(p)) {
			return;
		}
		boolean calm = IronManIntegrity.outOfCombat(p), suited = SUIT.equals(IronManArmor.wornSuitId(p));
		if (p.getHealth() < p.getMaxHealth() && (calm || suited) && (p.tickCount % HEAL_EVERY == 0 || calm && suited)) {
			p.heal(HEAL);
		}
	}
}
