package com.projecthero.mod.ironman.endosym;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManBlocks;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManFlight;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.IronManSuitTicker;
import com.projecthero.mod.ironman.IronManSuitUpSounds;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.era1.EraFourCommon;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.SentryCatch;
import com.projecthero.mod.ironman.fabricator.StarkFabricatorBlock;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.nanite.EraFourUnit;
import com.projecthero.mod.ironman.nanite.Nanites;
import com.projecthero.mod.ironman.nano.NanoUnit;
import com.projecthero.mod.ironman.storage.StorageCall;
import com.projecthero.mod.ironman.suit.EraThreeCall;
import com.projecthero.mod.ironman.suit.IronManSuitUpManager;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.ironman.suit.SuitErrands;
import com.projecthero.mod.ironman.suit.SuitStatus;
import com.projecthero.mod.network.SuitStatusPayload;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Mk XVIII Endo-Sym (user: "a living mass of metal connected to the player"): where the living suit is. Worn, it is four armour pieces like any suit;
 * otherwise it is its owner's {@link Home}: the four real stacks and the place it stands, saved with the player and kept through death. What
 * stands there ({@link EndoSymEntity}) is only its body. So it answers from anywhere, loaded or not, and there is never a second one.
 *
 * <p>It never opens and nobody steps into it: it takes hold of the nearest part of them and flows on ({@link EndoSymClip}), and flows off the same
 * way. Worn from the first tick, taken off at the last, all four pieces at once.
 */
public final class EndoSymSuit {
	public static final String SUIT = "mark_18";
	/** Seconds on and off; half that in a fight or falling. */
	public static final float ON = 3.6f, OFF = 3.0f;
	private static final float RUSH = 2f;
	/** The last ripple after it, as a share of the clip. */
	private static final float TAIL = 0.12f;
	/** Further away than this it doesn't fly the whole way: it turns up at {@link #ARRIVE} blocks. */
	private static final double NEAR = 64, ARRIVE = 34;
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };

	/** The suit when it isn't worn: the four stacks and where it stands. */
	public record Home(List<ItemStack> pieces, ResourceKey<Level> level, Vec3 at, float yaw) {
		public static final Codec<Home> CODEC = RecordCodecBuilder.create(i -> i.group(ItemStack.CODEC.listOf().fieldOf("pieces").forGetter(Home::pieces),
				ResourceKey.codec(Registries.DIMENSION).fieldOf("level").forGetter(Home::level), Vec3.CODEC.fieldOf("at").forGetter(Home::at),
				Codec.FLOAT.fieldOf("yaw").forGetter(Home::yaw)).apply(i, Home::new));
	}

	/** Owner to their suit's body; and until when they want a suit that is still in a store or a case (server ticks). Ids and numbers only. */
	private static final Map<UUID, UUID> BODIES = new HashMap<>();
	private static final Map<UUID, Integer> WANTED = new HashMap<>();
	/** Mk XVIIIs in Sentry Mode of the old kind that have just come into the world. */
	private static final Map<UUID, ResourceKey<Level>> OLD = new HashMap<>();

	private EndoSymSuit() {
	}

	public static void initialize() {
		ServerEntityEvents.ENTITY_LOAD.register((e, level) -> {
			if (e instanceof IronManSentryEntity s && SUIT.equals(s.suitId())) {
				OLD.put(s.getUUID(), level.dimension());
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!OLD.isEmpty()) {
				OLD.entrySet().removeIf(o -> {
					ServerLevel level = server.getLevel(o.getValue());
					return level == null || !(level.getEntity(o.getKey()) instanceof IronManSentryEntity s) || adopt(s);
				});
			}
		});
	}

	/** {@code ServerStateReset}. */
	public static void clearSessionState() {
		BODIES.clear();
		WANTED.clear();
		OLD.clear();
	}

	// ------------------------------------------------------------------ state

	public static Home home(ServerPlayer p) {
		return p.getAttached(ModAttachments.ENDO_SYM_HOME);
	}

	public static boolean running(Player p) {
		return EndoSymClip.of(p).running();
	}

	public static EndoSymEntity body(ServerPlayer p) {
		UUID id = BODIES.get(p.getUUID());
		return id != null && p.serverLevel().getEntity(id) instanceof EndoSymEntity e && !e.isRemoved() ? e : null;
	}

	static boolean isBody(ServerPlayer p, EndoSymEntity e) {
		return e.getUUID().equals(BODIES.get(p.getUUID()));
	}

	static void forget(ServerPlayer p) {
		BODIES.remove(p.getUUID());
	}

	/** Is it on its way to {@code p}? */
	public static boolean coming(ServerPlayer p) {
		EndoSymEntity e = body(p);
		return e != null && e.state() == EndoSymEntity.FLY;
	}

	private static EndoSymEntity body(ServerPlayer p, Vec3 at, float yaw, int state, int span) {
		EndoSymEntity was = body(p);
		if (was != null) {
			was.discard();
		}
		EndoSymEntity e = EndoSymEntity.spawn(p, at, yaw, state, span);
		BODIES.put(p.getUUID(), e.getUUID());
		return e;
	}

	/** 0..1 of its nanites. */
	static float nanites(ServerPlayer p) {
		Home h = home(p);
		return h == null ? 0f : IronManEnergy.stackIntegrity(h.pieces.get(0), SUIT) / IronManEnergy.maxIntegrity(SUIT);
	}

	private static List<ItemStack> stamped(List<ItemStack> in, float energy, float nanites) {
		List<ItemStack> out = new ArrayList<>();
		for (ItemStack s : in) {
			ItemStack c = s.copy();
			IronManEnergy.stampStack(c, energy, nanites);
			out.add(c);
		}
		return List.copyOf(out);
	}

	private static void settle(ServerPlayer p, List<ItemStack> pieces, Vec3 at, float yaw) {
		p.setAttached(ModAttachments.ENDO_SYM_HOME, new Home(pieces, p.level().dimension(), at, yaw));
	}

	/** Its body stands somewhere else now. */
	static void moved(ServerPlayer p, EndoSymEntity e) {
		Home h = home(p);
		if (h != null) {
			settle(p, h.pieces, e.position(), e.getYRot());
		}
	}

	/** Hit while it stands there. True when nothing is left of it; it grows back. */
	static boolean lose(ServerPlayer p, float nanites) {
		Home h = home(p);
		if (h == null) {
			return false;
		}
		float left = Math.max(0f, IronManEnergy.stackIntegrity(h.pieces.get(0), SUIT) - nanites);
		p.setAttached(ModAttachments.ENDO_SYM_HOME, new Home(stamped(h.pieces, IronManEnergy.stackEnergy(h.pieces.get(0), SUIT), left), h.level, h.at, h.yaw));
		return left <= 0f;
	}

	/**
	 * v0.18.11 (user): a new one, still in the Workbench at {@code bench}: it crawls out, stands up, looks for its maker, flies to them and goes on over
	 * whatever they are wearing (that goes into their inventory). From this moment it is theirs and saved, beside the Workbench.
	 */
	public static boolean hatch(ServerPlayer p, List<ItemStack> pieces, BlockPos bench) {
		BlockState state = p.serverLevel().getBlockState(bench);
		if (pieces.size() != 4 || home(p) != null || running(p) || !state.is(IronManBlocks.STARK_FABRICATOR)) {
			return false;
		}
		BlockPos main = StarkFabricatorBlock.mainPos(state, bench);
		state = p.serverLevel().getBlockState(main);
		Vec3 desk = StarkFabricatorBlock.deskCentre(state, main);
		float yaw = state.getValue(StarkFabricatorBlock.FACING).toYRot();
		Vec3 at = room(p.serverLevel(), new Vec3(desk.x, main.getY(), desk.z), yaw, 1.45, 0, 180, 40, -40, 90, -90);
		if (at == null) {
			at = spot(p, 90);
		}
		settle(p, List.copyOf(pieces), at, yaw);
		EndoSymEntity e = body(p, at, yaw, EndoSymEntity.CLIMB, EndoSymEntity.CLIMB_TICKS);
		e.newborn = true;
		e.bench(main);
		p.serverLevel().playSound(null, desk.x, desk.y, desk.z, IronManSuitUpSounds.NANO_SPREAD_A, net.minecraft.sounds.SoundSource.PLAYERS, 1f, 0.7f);
		say(p, "born", ChatFormatting.AQUA);
		return true;
	}

	/** Can {@code e} go onto {@code p}? One just made takes the place of other armour, an Iron Man suit too, only not of a Hulkbuster. */
	static boolean takes(ServerPlayer p, EndoSymEntity e) {
		if (!e.newborn) {
			return canWear(p);
		}
		String worn = IronManArmor.wornSuitId(p);
		return home(p) != null && p.isAlive() && !p.isSpectator() && TonyStark.hasPower(p) && !IronManSuitUpManager.inTransition(p) && !p.isPassenger() && (worn == null || !HEAVY.contains(worn) && !SUIT.equals(worn));
	}

	private static final java.util.Set<String> HEAVY = java.util.Set.of(com.projecthero.mod.ironman.gantry.StarkGantry.HULKBUSTER, com.projecthero.mod.ironman.suit.EraThree.HULKBUSTER);

	/** Is any piece of it on them? */
	public static boolean touches(Player p) {
		for (EquipmentSlot slot : SLOTS) {
			if (p.getItemBySlot(slot).getItem() instanceof IronManArmorItem a && SUIT.equals(a.suitId())) {
				return true;
			}
		}
		return false;
	}

	/** v0.18.11 (user): every time it goes on, however it does, the Extremis goes out of them; the two are never in one body. True when it was there. */
	private static boolean purge(ServerPlayer p) {
		if (!com.projecthero.mod.ironman.extremis.Extremis.has(p)) {
			return false;
		}
		com.projecthero.mod.ironman.extremis.Extremis.remove(p);
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.endo_sym.virus_gone").withStyle(ChatFormatting.GOLD), false);
		return true;
	}

	/** A new one: it flows out at {@code from} and stands up beside {@code p}, theirs. False when they have one already. */
	public static boolean born(ServerPlayer p, List<ItemStack> pieces, Vec3 from) {
		if (pieces.size() != 4 || home(p) != null || running(p)) {
			return false;
		}
		Vec3 at = spot(p, 90);
		settle(p, List.copyOf(pieces), at, p.getYRot());
		body(p, at, p.getYRot(), EndoSymEntity.FORM, Math.round(OFF * 20));
		p.serverLevel().playSound(null, from.x, from.y, from.z, IronManSuitUpSounds.NANO_SPREAD_A, net.minecraft.sounds.SoundSource.PLAYERS, 1f, 0.8f);
		say(p, "born", ChatFormatting.AQUA);
		return true;
	}

	private static void say(ServerPlayer p, String key, ChatFormatting colour) {
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.endo_sym." + key).withStyle(colour), true);
	}

	private static void show(ServerPlayer p, EndoSymClip c) {
		if (!c.equals(EndoSymClip.of(p))) {
			p.setAttached(ModAttachments.ENDO_SYM_CLIP, c);
		}
	}

	// ------------------------------------------------------------------ off

	/** H held: it runs together on the arm on that side, lets go, flies over as one mass and stands up there ({@link EndoSymEntity#LEAVE}). False when it can't (with a line saying why). */
	public static boolean flowOff(ServerPlayer p) {
		if (!SUIT.equals(Nanites.worn(p)) || !p.isAlive() || p.isSpectator() || !TonyStark.hasPower(p) || IronManSuitUpManager.inTransition(p)
				|| com.projecthero.mod.ultron.contagion.SuitHijack.blocksAbilities(p, true)) {
			return false;
		}
		String no = !IronManArmor.wearingFullSuit(p, SUIT) ? "need_full" : IronManFlight.isFlying(p) ? "land_first" : null;
		if (no != null) {
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.sentry." + no).withStyle(ChatFormatting.RED), true);
			return false;
		}
		if (home(p) != null) {
			say(p, "second", ChatFormatting.RED);
			return false;
		}
		EraFourCommon.collapse(p);
		IronManSuitTicker.shutDownAllSystems(p, TonyStark.state(p), IronManSuits.byId(SUIT));
		p.setAttached(ModAttachments.IRON_MAN_FACEPLATE_OPEN, false);
		EndoSymClip.Touch side = EndoSymClip.facing(p, spot(p, 90).add(0, 1.1, 0));
		show(p, new EndoSymClip(-1, p.level().getGameTime(), ticks(p, OFF), false, side, p.getRandom().nextInt(100), false));
		return true;
	}

	private static int ticks(ServerPlayer p, float seconds) {
		return Math.round(seconds * 20f / (NanoUnit.fighting(p) || SentryCatch.falling(p) ? RUSH : 1f));
	}

	/** Half of the time it takes to leave, the last of it is still running together on the wearer. */
	private static int leaving(EndoSymClip c) {
		return c.ticks() < OFF * 20 ? EndoSymEntity.LEAVE_TICKS / 2 : EndoSymEntity.LEAVE_TICKS;
	}

	/** Which way from the wearer it lets go (degrees from where they look). */
	private static int side(EndoSymClip.Touch t) {
		return switch (t.part()) {
			case EndoSymClip.LARM, EndoSymClip.LLEG -> -90;
			case EndoSymClip.RARM, EndoSymClip.RLEG -> 90;
			default -> t.face() == EndoSymClip.F ? 0 : 180;
		};
	}

	/** Room to stand beside them, first on the side {@code first} of them, then right, left, behind, in front; else where they are. */
	private static Vec3 spot(ServerPlayer p, int first) {
		Vec3 at = room(p.serverLevel(), p.position(), p.yBodyRot, 1.7, first, 90, -90, 180, 0, 135, -135);
		return at == null ? p.position() : at;
	}

	private static Vec3 room(ServerLevel level, Vec3 mid, float yaw, double far, int... turns) {
		for (int turn : turns) {
			Vec3 at = mid.add(Vec3.directionFromRotation(0f, yaw + turn).scale(far));
			for (int up : new int[] { 0, 1, -1, -2 }) {
				BlockPos b = BlockPos.containing(at.x, mid.y + 0.01 + up, at.z);
				if (level.getBlockState(b).getCollisionShape(level, b).isEmpty() && level.getBlockState(b.above()).getCollisionShape(level, b.above()).isEmpty()
						&& !level.getBlockState(b.below()).getCollisionShape(level, b.below()).isEmpty()) {
					return new Vec3(at.x, b.getY(), at.z);
				}
			}
		}
		return null;
	}

	private static List<ItemStack> takeOff(ServerPlayer p) {
		IronManSuitTicker.shutDownAllSystems(p, TonyStark.state(p), IronManSuits.byId(SUIT));
		List<ItemStack> in = new ArrayList<>();
		for (EquipmentSlot slot : SLOTS) {
			in.add(p.getItemBySlot(slot).copy());
		}
		List<ItemStack> out = stamped(in, IronManEnergy.energy(p, SUIT), IronManEnergy.integrity(p, SUIT));
		for (EquipmentSlot slot : SLOTS) {
			p.setItemSlot(slot, ItemStack.EMPTY);
		}
		TonyStark.setActiveSuit(p, "");
		p.containerMenu.broadcastChanges();
		return out;
	}

	// ------------------------------------------------------------------ on

	static boolean canWear(ServerPlayer p) {
		return home(p) != null && p.isAlive() && !p.isSpectator() && TonyStark.hasPower(p) && !IronManArmor.wearingAnyIronMan(p) && !IronManSuitUpManager.inTransition(p);
	}

	/** It comes, wherever it is. False when it can't; {@code tell}: with a line saying why. */
	public static boolean call(ServerPlayer p, boolean tell) {
		if (!canWear(p) || coming(p)) {
			return false;
		}
		if (nanites(p) <= 0f) {
			if (tell) {
				say(p, "regrowing", ChatFormatting.RED);
			}
			return false;
		}
		Home h = home(p);
		EndoSymEntity e = body(p);
		if (e == null || e.distanceTo(p) > NEAR) {
			e = body(p, arrival(p, h), h.yaw, EndoSymEntity.FLY, 0);
		}
		e.comeTo();
		IronManSounds.play(p, IronManSounds.HUD_ON, 0.6f, 1.2f);
		return true;
	}

	/** Where it comes into sight from far away: up in the open towards where it stood, else just behind them (it finds its way through). */
	private static Vec3 arrival(ServerPlayer p, Home h) {
		ServerLevel level = p.serverLevel();
		double to = h.level == level.dimension() ? Math.atan2(h.at.z - p.getZ(), h.at.x - p.getX()) : p.getRandom().nextDouble() * Math.PI * 2;
		boolean falling = SentryCatch.falling(p);
		for (int i = 0; i < 14; i++) {
			double a = to + (i + 1) / 2 * 0.45 * (i % 2 == 0 ? 1 : -1), far = falling ? 14 : ARRIVE - i;
			Vec3 at = p.position().add(Math.cos(a) * far, falling ? 12 : 9, Math.sin(a) * far);
			if (level.isLoaded(BlockPos.containing(at)) && EndoSymPath.kind(level, BlockPos.containing(at)) == EndoSymPath.OPEN) {
				return at;
			}
		}
		return p.position().subtract(Vec3.directionFromRotation(0f, p.getYRot()).scale(8)).add(0, 1, 0);
	}

	/** It is there and has taken hold: worn from this tick on. */
	static boolean arrived(ServerPlayer p, EndoSymEntity e, EndoSymClip.Touch touch) {
		if (!takes(p, e)) {
			return false;
		}
		if (e.newborn && IronManArmor.wearingAnyIronMan(p)) { // what they wear shuts down first; every piece goes into the pack with its charge as the new one takes its place
			String worn = IronManArmor.wornSuitId(p);
			IronManSuitTicker.shutDownAllSystems(p, TonyStark.state(p), worn == null ? null : IronManSuits.byId(worn));
			p.setAttached(ModAttachments.IRON_MAN_FACEPLATE_OPEN, false);
		}
		List<ItemStack> pieces = home(p).pieces;
		p.removeAttached(ModAttachments.ENDO_SYM_HOME);
		on(p, pieces, touch);
		return true;
	}

	private static void on(ServerPlayer p, List<ItemStack> pieces, EndoSymClip.Touch touch) {
		boolean falling = SentryCatch.falling(p);
		int ticks = ticks(p, ON);
		IronManEnergy.loadFromStack(p, SUIT, pieces.get(0));
		for (ItemStack s : pieces) {
			ItemStack c = s.copy();
			if (!IronManSuitUpManager.wearClosed(p, c)) {
				IronManSuitUpManager.giveBack(p, c);
			}
		}
		p.containerMenu.broadcastChanges();
		show(p, new EndoSymClip(1, p.level().getGameTime(), ticks, false, touch, p.getRandom().nextInt(100), purge(p)));
		if (falling) {
			SentryCatch.caught(p); // no fall any more; the boots fire above the ground
		}
	}

	/**
	 * Would a tap of H bring it? It stands near, or nothing else of theirs would come; falling, always. With the Extremis in them a fall is no
	 * reason to choose it over their other suits: it would cost them the virus.
	 */
	public static boolean answers(ServerPlayer p) {
		if (!canWear(p) || coming(p) || nanites(p) <= 0f) {
			return false;
		}
		EndoSymEntity e = body(p);
		boolean falling = SentryCatch.falling(p), virus = com.projecthero.mod.ironman.extremis.Extremis.has(p);
		return e != null && e.distanceTo(p) < NEAR && !(falling && virus) || falling && !virus
				|| !EraThreeCall.anyParked(p) && p.getInventory().items.stream().noneMatch(s -> s.getItem() instanceof IronManArmorItem);
	}

	/** H tapped with no suit on. */
	public static boolean tap(ServerPlayer p) {
		return coming(p) || answers(p) && call(p, true);
	}

	// ------------------------------------------------------------------ the suit-up menu

	/** Its line in the menu, or null when it is worn, in a store, or not theirs. */
	public static SuitStatusPayload.Row row(ServerPlayer p) {
		Home h = home(p);
		if (h == null) {
			return null;
		}
		boolean here = h.level == p.level().dimension();
		EndoSymEntity e = body(p);
		Vec3 at = e == null ? h.at : e.position();
		return new SuitStatusPayload.Row(SUIT, (coming(p) ? SuitStatus.State.COMING : nanites(p) <= 0f ? SuitStatus.State.BROKEN : SuitStatus.State.PARKED).ordinal(), -1,
				here ? (int) at.distanceTo(p.position()) : -1, -1, SuitStatus.share(IronManEnergy.stackEnergy(h.pieces.get(0), SUIT), IronManEnergy.capacity(SUIT)),
				Math.round(nanites(p) * 100f), here ? "" : h.level.location().toString(), List.of(), false);
	}

	/** Why it can't come now (the end of a lang key, see {@code SuitSummon}); null = it can, and needs no Micro-Repeaters for it. */
	public static String cantCall(ServerPlayer p, SuitStatusPayload.Row r) {
		SuitStatus.State st = SuitStatus.State.of(r.state());
		if (st == SuitStatus.State.WORN) {
			return "worn";
		}
		if (IronManArmor.wearingAnyIronMan(p)) {
			return "take_off";
		}
		if (st == SuitStatus.State.COMING || running(p) || StorageCall.leaving(p, SUIT) || SuitErrands.waiting(p, SUIT)) {
			return "coming";
		}
		if (home(p) != null) {
			return nanites(p) <= 0f ? "wrecked" : null;
		}
		return switch (st) {
			case IN_PACK -> r.source() < 0 ? "incomplete" : null;
			case UNKNOWN -> "unknown";
			case IN_CASE, IN_CRATE -> "unpack";
			case LENT, BUSY, PARTY -> "busy";
			default -> !r.where().isEmpty() ? "other_dimension" : r.integrity() == 0 ? "wrecked" : null;
		};
	}

	/** The menu's pick, {@link #cantCall} was null. */
	public static void callFrom(ServerPlayer p, SuitStatusPayload.Row r) {
		if (home(p) != null) {
			call(p, true);
		} else if (SuitStatus.State.of(r.state()) == SuitStatus.State.IN_PACK) {
			fromPack(p);
		} else { // out of a store or off a platform: as soon as it stands there it is itself again ({@link #adopt})
			WANTED.put(p.getUUID(), p.server.getTickCount() + 500);
			SuitErrands.send(p, SUIT, null);
		}
	}

	/** Carried as four pieces: they run together and flow on. */
	private static void fromPack(ServerPlayer p) {
		if (IronManArmor.wearingAnyIronMan(p) || IronManSuitUpManager.inTransition(p) || !TonyStark.hasPower(p)) {
			return;
		}
		List<ItemStack> pieces = new ArrayList<>();
		var items = p.getInventory().items;
		for (EquipmentSlot slot : SLOTS) {
			for (ItemStack s : items) {
				if (s.getItem() instanceof IronManArmorItem a && SUIT.equals(a.suitId()) && IronManSuitUpManager.slotFor(a.getType()) == slot) {
					pieces.add(s);
					break;
				}
			}
		}
		if (pieces.size() == 4) {
			List<ItemStack> on = pieces.stream().map(ItemStack::copy).toList();
			pieces.forEach(s -> s.setCount(0));
			on(p, on, EndoSymClip.BACK);
		}
	}

	/** Sneak and use it: it goes into the pack as four pieces, for a store or a friend. */
	static void pack(ServerPlayer p) {
		Home h = home(p);
		if (h == null) {
			return;
		}
		p.removeAttached(ModAttachments.ENDO_SYM_HOME);
		EndoSymEntity e = body(p);
		forget(p);
		if (e != null) {
			e.discard();
		}
		h.pieces.forEach(s -> IronManSuitUpManager.giveBack(p, s.copy()));
		say(p, "packed", ChatFormatting.AQUA);
	}

	/** A Mk XVIII standing in Sentry Mode the old way becomes the living suit, with all that is in it. True once there is nothing to wait for. */
	private static boolean adopt(IronManSentryEntity s) {
		if (s.isRemoved() || !SUIT.equals(s.suitId())) {
			return true;
		}
		if (s.ownerId() == null || !(s.level().getPlayerByUUID(s.ownerId()) instanceof ServerPlayer p)) {
			return false; // (until they come, or its land goes to sleep)
		}
		if (home(p) != null || SUIT.equals(IronManArmor.wornSuitId(p))) {
			return true; // a second one stays an ordinary suit
		}
		if (s.pieceCount() < 4 || (s.phase() != IronManSentryEntity.PHASE_IDLE || s.duty() != null) && !s.calledIn()) {
			return s.pieceCount() < 4;
		}
		Integer until = WANTED.remove(p.getUUID());
		boolean come = s.calledIn() || until != null && until >= p.server.getTickCount();
		List<ItemStack> in = new ArrayList<>();
		for (int i = 0; i < 4; i++) {
			in.add(s.stack(i));
		}
		List<ItemStack> pieces = stamped(in, s.reactorCharge(), s.integrity());
		s.discard();
		settle(p, pieces, s.position(), s.getYRot());
		body(p, s.position(), s.getYRot(), EndoSymEntity.STAND, 0);
		if (come) {
			call(p, true);
		}
		return true;
	}

	// ------------------------------------------------------------------ every tick

	/** From {@code EraFourUnit.tick}, for every player. */
	public static void tick(ServerPlayer p) {
		Home h = home(p);
		if (h != null && p.isAlive()) {
			stand(p, h);
		}
		EndoSymClip c = EndoSymClip.of(p);
		if (c.dir() == 0) {
			if (com.projecthero.mod.ironman.extremis.Extremis.has(p) && touches(p)) {
				purge(p); // put on another way than by itself, or logged in with it on
			}
			return;
		}
		long age = p.level().getGameTime() - c.start();
		if (c.done()) {
			if (!p.isAlive() || age < 0 || age >= Math.ceil(c.ticks() * (1f + TAIL)) || c.dir() > 0 != SUIT.equals(Nanites.worn(p))) {
				show(p, EndoSymClip.IDLE);
			}
			return;
		}
		if (!p.isAlive() || p.isSpectator() || age < 0 || !IronManArmor.wearingFullSuit(p, SUIT)) {
			show(p, EndoSymClip.IDLE); // cut short: whatever is worn stays worn
			EndoSymEntity e = body(p);
			if (e != null && h == null) {
				forget(p);
				e.discard();
			}
			return;
		}
		if (c.dir() < 0 && age >= c.ticks() - leaving(c) / 2 && body(p) == null) { // it has run together: it begins to let go
			body(p, spot(p, side(c.touch())), p.yBodyRot, EndoSymEntity.LEAVE, leaving(c)).touch(c.touch());
		}
		if (age < c.ticks()) {
			return;
		}
		if (c.dir() > 0) {
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.nanotech.online").withStyle(ChatFormatting.AQUA), true);
			IronManSounds.play(p, IronManSounds.HUD_ON, 0.8f, 1.1f);
		} else {
			EndoSymEntity e = body(p);
			Vec3 at = e == null ? spot(p, side(c.touch())) : e.position();
			settle(p, takeOff(p), at, e == null ? p.getYRot() : e.getYRot());
			say(p, "standing", ChatFormatting.AQUA);
		}
		show(p, new EndoSymClip(c.dir(), c.start(), c.ticks(), true, c.touch(), c.seed(), c.virus()));
	}

	/** The suit without its wearer: it grows back, and its body is there whenever its place is. */
	private static void stand(ServerPlayer p, Home h) {
		if (!TonyStark.hasPower(p)) {
			pack(p);
			return;
		}
		if (p.tickCount % 20 == 0) {
			float max = IronManEnergy.maxIntegrity(SUIT), now = IronManEnergy.stackIntegrity(h.pieces.get(0), SUIT), cap = IronManEnergy.capacity(SUIT),
					charge = IronManEnergy.stackEnergy(h.pieces.get(0), SUIT);
			if (now < max || charge < cap) {
				h = new Home(stamped(h.pieces, Math.min(cap, charge + IronManEnergy.standingEnergyPerSecond(SUIT, false)), Math.min(max, now + max / Nanites.REGROW_SECONDS)), h.level, h.at, h.yaw);
				p.setAttached(ModAttachments.ENDO_SYM_HOME, h);
			}
		}
		if (p.tickCount % 10 == 0 && body(p) == null && h.level == p.level().dimension() && p.serverLevel().isPositionEntityTicking(BlockPos.containing(h.at))) {
			body(p, h.at, h.yaw, nanites(p) <= 0f ? EndoSymEntity.PUDDLE : EndoSymEntity.STAND, 0);
		}
	}

	/** Its wearer died ({@code SuitAfterDeath}): it lets go of them and stands there, waiting to be called. False = not the living suit, or no safe ground near (then it comes back with them like any other). */
	public static boolean left(ServerPlayer p, String suitId, List<ItemStack> pieces, Vec3 spot) {
		if (spot == null || !SUIT.equals(suitId) || home(p) != null || pieces.size() != 4 || pieces.stream().anyMatch(ItemStack::isEmpty)) {
			return false;
		}
		settle(p, pieces.stream().map(ItemStack::copy).toList(), spot, p.getYRot());
		show(p, EndoSymClip.IDLE);
		return true;
	}
}
