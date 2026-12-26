package com.projecthero.mod.dampener;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.hero.PowerSuppression;
import com.projecthero.mod.spider.SpiderWrap;
import com.projecthero.mod.squad.SquadKnockdown;
import com.projecthero.mod.squad.Squads;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * v0.18.11: the Power Cuffs. A cuffed player has no powers ({@link PowersOff}), can't attack, break, place, use or sprint; walking, talking,
 * eating and doors work.
 * <ul>
 *   <li><b>On</b>: hold right-click for two seconds on someone weak ({@link #refusal}).</li>
 *   <li><b>Led</b>: whoever put them on right-clicks with an empty hand to take the lead, and again to let go.</li>
 *   <li><b>Off</b>: the key at once; anyone else holding right-click for three seconds (whoever put them on: while sneaking); tapping jump;
 *       three minutes; death. The end time is a point in world time, so logging out never makes it longer.</li>
 * </ul>
 */
public final class Cuffs {
	/** Who is wearing them. {@code until} is the overworld's game time. */
	public record Worn(UUID by, String byName, long until) {
		public static final Codec<Worn> CODEC = RecordCodecBuilder.create(i -> i.group(UUIDUtil.CODEC.fieldOf("by").forGetter(Worn::by),
				Codec.STRING.fieldOf("by_name").forGetter(Worn::byName), Codec.LONG.fieldOf("until").forGetter(Worn::until)).apply(i, Worn::new));
		public static final StreamCodec<RegistryFriendlyByteBuf, Worn> STREAM_CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC, Worn::by,
				ByteBufCodecs.STRING_UTF8, Worn::byName, ByteBufCodecs.VAR_LONG, Worn::until, Worn::new);
	}

	public static final AttachmentType<Worn> WORN = AttachmentRegistry.create(ProjectHeroMod.id("power_cuffs"),
			b -> b.persistent(Worn.CODEC).syncWith(Worn.STREAM_CODEC, AttachmentSyncPredicate.all()));
	/** Entity id of whoever holds the lead of a cuffed player or criminal. */
	public static final AttachmentType<Integer> LED_BY = AttachmentRegistry.create(ProjectHeroMod.id("power_cuffs_led_by"),
			b -> b.syncWith(ByteBufCodecs.VAR_INT.cast(), AttachmentSyncPredicate.all()));
	/** How far a cuffed player has struggled, in percent, for their own screen. */
	public static final AttachmentType<Integer> STRUGGLE = AttachmentRegistry.create(ProjectHeroMod.id("power_cuffs_struggle"),
			b -> b.syncWith(ByteBufCodecs.VAR_INT.cast(), AttachmentSyncPredicate.targetOnly()));

	/** A right-click held on somebody sends a packet every four ticks. */
	private static final int HOLD_GAP = 7;
	/** The share of health somebody may win back while being cuffed (eating well heals about this much in two seconds). */
	private static final double HEALING_SPARE = 0.2;
	private static final int TAP_GAP = 4, FRESH_TICKS = 200;
	private static final double LEASH = 4.0, LEASH_SNAPS = 14.0;
	private static final int CELL_BLOCKS = 150;

	private static final class Hold {
		int target, start, last;
	}

	private static final class Struggle {
		float done;
		int lastTap = -100;
		boolean cell;
	}

	private static final Map<UUID, Hold> HOLDS = new HashMap<>();
	private static final Map<UUID, Struggle> STRUGGLES = new HashMap<>();
	/** Broke out until this server tick: can't be cuffed again at once. */
	private static final Map<UUID, Integer> FRESH = new HashMap<>();

	private Cuffs() {
	}

	/** The jump key, tapped while cuffed. */
	public record TapPayload() implements net.minecraft.network.protocol.common.custom.CustomPacketPayload {
		public static final Type<TapPayload> TYPE = new Type<>(ProjectHeroMod.id("cuff_struggle"));
		public static final StreamCodec<RegistryFriendlyByteBuf, TapPayload> CODEC = StreamCodec.unit(new TapPayload());

		@Override
		public Type<TapPayload> type() {
			return TYPE;
		}
	}

	static void initialize() {
		PayloadTypeRegistry.playC2S().register(TapPayload.TYPE, TapPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(TapPayload.TYPE, (payload, context) -> tap(context.player()));

		AttackEntityCallback.EVENT.addPhaseOrdering(DampenerMod.EARLY, Event.DEFAULT_PHASE);
		AttackEntityCallback.EVENT.register(DampenerMod.EARLY, (p, level, hand, e, hit) -> PowersOff.cuffed(p) ? InteractionResult.FAIL : InteractionResult.PASS);
		AttackBlockCallback.EVENT.addPhaseOrdering(DampenerMod.EARLY, Event.DEFAULT_PHASE);
		AttackBlockCallback.EVENT.register(DampenerMod.EARLY, (p, level, hand, pos, dir) -> PowersOff.cuffed(p) ? InteractionResult.FAIL : InteractionResult.PASS);
		PlayerBlockBreakEvents.BEFORE.register((level, p, pos, state, be) -> !PowersOff.cuffed(p));
		UseItemCallback.EVENT.addPhaseOrdering(DampenerMod.EARLY, Event.DEFAULT_PHASE);
		UseItemCallback.EVENT.register(DampenerMod.EARLY, (p, level, hand) -> {
			ItemStack held = p.getItemInHand(hand);
			return PowersOff.cuffed(p) && !eats(p, held) ? InteractionResultHolder.fail(held) : InteractionResultHolder.pass(held);
		});
		UseBlockCallback.EVENT.addPhaseOrdering(DampenerMod.EARLY, Event.DEFAULT_PHASE);
		UseBlockCallback.EVENT.register(DampenerMod.EARLY, (p, level, hand, hit) -> {
			if (!PowersOff.cuffed(p)) {
				return InteractionResult.PASS;
			}
			BlockState s = level.getBlockState(hit.getBlockPos());
			if (s.getBlock() instanceof DoorBlock || s.getBlock() instanceof TrapDoorBlock || s.getBlock() instanceof FenceGateBlock || s.getBlock() instanceof ButtonBlock) {
				InteractionResult r = s.useWithoutItem(level, p, hit);
				return r == InteractionResult.PASS ? InteractionResult.FAIL : r;
			}
			ItemStack held = p.getItemInHand(hand);
			// a bite while looking at a wall
			return eats(p, held) && !(held.getItem() instanceof BlockItem) && level.getBlockEntity(hit.getBlockPos()) == null ? InteractionResult.PASS : InteractionResult.FAIL;
		});
		UseEntityCallback.EVENT.addPhaseOrdering(DampenerMod.EARLY, Event.DEFAULT_PHASE);
		UseEntityCallback.EVENT.register(DampenerMod.EARLY, Cuffs::useOn);

		ServerLivingEntityEvents.AFTER_DEATH.register((e, source) -> {
			if (worn(e) != null) {
				off(e, true, null);
			}
		});
	}

	private static boolean eats(Player p, ItemStack s) {
		UseAnim a = s.getUseAnimation();
		return (s.has(DataComponents.FOOD) || a == UseAnim.EAT || a == UseAnim.DRINK) && !DampenerMod.refusesItem(p, s);
	}

	// ---------------------------------------------------------------- questions

	public static Worn worn(Entity e) {
		return e == null ? null : e.getAttached(WORN);
	}

	static boolean cuffed(ServerPlayer p) {
		return worn(p) != null;
	}

	/** Whoever leads {@code e}, on either side, or null. */
	public static LivingEntity leader(Entity e) {
		Integer id = e.getAttached(LED_BY);
		return id != null && e.level().getEntity(id) instanceof LivingEntity l ? l : null;
	}

	/** Beaten, stunned, webbed up or already without powers. */
	public static boolean weak(LivingEntity e) {
		return weak(e, 0);
	}

	private static boolean weak(LivingEntity e, double spare) {
		MobEffectInstance slow = e.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
		return e.getHealth() <= e.getMaxHealth() * (DampenerConfig.cuffs().healthShare + spare) || SquadKnockdown.isKnocked(e) || SpiderWrap.isWrapped(e)
				|| PowerSuppression.isSuppressed(e) || DampenerFields.covers(e) || slow != null && slow.getAmplifier() >= 3;
	}

	/** Can {@code e} wear cuffs at all: a player, or a criminal still at it. */
	public static boolean fits(Entity e) {
		return e instanceof Player || e instanceof Mob m && Arrests.criminal(m);
	}

	/** Why {@code by} can't cuff {@code target} now (a message key), or null. */
	public static String refusal(ServerPlayer by, LivingEntity target) {
		return refusal(by, target, 0);
	}

	/** Once the cuffing has begun: a full stomach's healing doesn't save anybody, a real heal does. */
	static String refusalWhileCuffing(ServerPlayer by, LivingEntity target) {
		return refusal(by, target, HEALING_SPARE);
	}

	private static String refusal(ServerPlayer by, LivingEntity target, double spare) {
		if (!fits(target) || !target.isAlive() || target == by || PowersOff.cuffed(by)) {
			return "projecthero.cuffs.cant";
		}
		if (worn(target) != null) {
			return "projecthero.cuffs.already";
		}
		if (target instanceof ServerPlayer p) {
			if (!DampenerMod.cuffsOnPlayers(by.serverLevel())) {
				return "projecthero.cuffs.rule_off";
			}
			if (p.isCreative() || p.isSpectator() || !by.server.isPvpAllowed() || !by.canHarmPlayer(p) || Squads.shields(by, p)) {
				return "projecthero.cuffs.cant";
			}
			if (FRESH.getOrDefault(p.getUUID(), 0) > by.server.getTickCount()) {
				return "projecthero.cuffs.fresh";
			}
		}
		return weak(target, spare) ? null : "projecthero.cuffs.too_strong";
	}

	// ---------------------------------------------------------------- on and off

	private static long time(LivingEntity e) {
		return e.getServer().overworld().getGameTime();
	}

	/** Locks the cuffs on {@code target}. */
	public static void put(ServerPlayer by, LivingEntity target) {
		boolean mob = target instanceof Mob;
		long until = time(target) + 20L * (mob ? DampenerConfig.arrests().slipAwaySeconds : DampenerConfig.cuffs().lastSeconds);
		target.setAttached(WORN, new Worn(by.getUUID(), by.getGameProfile().getName(), until));
		target.stopUsingItem();
		target.stopRiding();
		target.setSprinting(false);
		sound(target, SoundEvents.CHAIN_PLACE, 1.2f);
		sound(target, SoundEvents.IRON_TRAPDOOR_CLOSE, 1.6f);
		if (target instanceof Mob m) {
			Arrests.arrest(by, m);
		} else if (target instanceof ServerPlayer p) {
			p.closeContainer();
			STRUGGLES.put(p.getUUID(), new Struggle());
			p.setAttached(STRUGGLE, 0);
			p.displayClientMessage(Component.translatable("projecthero.cuffs.you_are_cuffed", by.getDisplayName()).withStyle(ChatFormatting.RED), false);
		}
		Hold h = HOLDS.computeIfAbsent(by.getUUID(), k -> new Hold()); // the button is still down: that isn't a click on the lead
		h.target = target.getId();
		h.start = h.last = by.server.getTickCount();
		by.displayClientMessage(Component.translatable("projecthero.cuffs.cuffed", target.getDisplayName()).withStyle(ChatFormatting.GREEN), true);
	}

	/** Takes them off; {@code kept}: the cuffs are still good and go to {@code to}, or drop where they came off. */
	public static void off(LivingEntity e, boolean kept, ServerPlayer to) {
		if (worn(e) == null) {
			return;
		}
		e.removeAttached(WORN);
		e.removeAttached(LED_BY);
		e.removeAttached(STRUGGLE);
		STRUGGLES.remove(e.getUUID());
		if (kept) {
			ItemStack s = new ItemStack(Dampeners.CUFFS);
			if (to == null || !to.getInventory().add(s)) {
				e.spawnAtLocation(s);
			}
			sound(e, SoundEvents.CHAIN_BREAK, 1.4f);
		} else {
			sound(e, SoundEvents.ITEM_BREAK, 0.8f);
			sound(e, SoundEvents.CHAIN_BREAK, 0.7f);
		}
	}

	private static void sound(Entity e, SoundEvent s, float pitch) {
		e.level().playSound(null, e.getX(), e.getY() + 1, e.getZ(), s, SoundSource.PLAYERS, 1f, pitch);
	}

	/** Every right-click on somebody, before any other "use a player" action. */
	private static InteractionResult useOn(Player player, Level level, net.minecraft.world.InteractionHand hand, Entity target, net.minecraft.world.phys.EntityHitResult hit) {
		if (PowersOff.cuffed(player)) {
			return InteractionResult.FAIL;
		}
		if (player.isSpectator() || !(target instanceof LivingEntity e)) {
			return InteractionResult.PASS;
		}
		ItemStack held = player.getItemInHand(hand);
		Worn w = worn(e);
		if (w == null) {
			if (!held.is(Dampeners.CUFFS) || !fits(e)) {
				return InteractionResult.PASS;
			}
			if (player instanceof ServerPlayer sp && !sp.isUsingItem()) {
				String no = refusal(sp, e);
				if (no != null) {
					sp.displayClientMessage(Component.translatable(no, e.getDisplayName()).withStyle(ChatFormatting.RED), true);
					return InteractionResult.CONSUME;
				}
				CuffsItem.aim(sp, e);
				sp.startUsingItem(hand);
				sound(e, SoundEvents.CHAIN_STEP, 1.3f);
			}
			return InteractionResult.CONSUME; // the server's word on it: its item use shows the arms
		}
		if (hand != net.minecraft.world.InteractionHand.MAIN_HAND && !held.is(Dampeners.KEY)) {
			return InteractionResult.PASS;
		}
		if (!(player instanceof ServerPlayer sp)) {
			return InteractionResult.CONSUME;
		}
		if (held.is(Dampeners.KEY)) {
			free(sp, e);
			return InteractionResult.CONSUME;
		}
		int now = sp.server.getTickCount();
		Hold h = HOLDS.computeIfAbsent(sp.getUUID(), k -> new Hold());
		boolean going = h.target == e.getId() && now - h.last <= HOLD_GAP && now >= h.last;
		if (!going) {
			h.start = now;
			h.target = e.getId();
		}
		h.last = now;
		if (w.by().equals(sp.getUUID()) && !sp.isSecondaryUseActive()) {
			h.start = now;
			if (!going) {
				lead(sp, e);
			}
			return InteractionResult.CONSUME;
		}
		int need = (int) (DampenerConfig.cuffs().freeSeconds * 20), did = now - h.start;
		if (did >= need) {
			HOLDS.remove(sp.getUUID());
			free(sp, e);
		} else {
			sp.displayClientMessage(Component.translatable("projecthero.cuffs.freeing", e.getDisplayName(), did * 100 / need), true);
			if (did % 12 < 4) {
				sound(e, SoundEvents.CHAIN_HIT, 1.5f);
			}
		}
		return InteractionResult.CONSUME;
	}

	private static void free(ServerPlayer by, LivingEntity e) {
		off(e, true, by);
		by.displayClientMessage(Component.translatable("projecthero.cuffs.freed", e.getDisplayName()).withStyle(ChatFormatting.GREEN), true);
		if (e instanceof ServerPlayer p) {
			p.displayClientMessage(Component.translatable("projecthero.cuffs.freed_by", by.getDisplayName()).withStyle(ChatFormatting.GREEN), true);
		} else if (e instanceof Mob m) {
			Arrests.slipAway(m);
		}
	}

	/** Takes {@code e}'s lead, or lets go of it. */
	public static void lead(ServerPlayer by, LivingEntity e) {
		boolean mine = leader(e) == by;
		if (mine) {
			e.removeAttached(LED_BY);
		} else {
			e.setAttached(LED_BY, by.getId());
		}
		sound(e, mine ? SoundEvents.LEASH_KNOT_BREAK : SoundEvents.LEASH_KNOT_PLACE, 1f);
		by.displayClientMessage(Component.translatable(mine ? "projecthero.cuffs.let_go" : "projecthero.cuffs.leading", e.getDisplayName()), true);
	}

	// ---------------------------------------------------------------- struggling

	/** One tap of the jump key. */
	public static void tap(ServerPlayer p) {
		Worn w = worn(p);
		if (w == null) {
			return;
		}
		Struggle s = STRUGGLES.computeIfAbsent(p.getUUID(), k -> new Struggle());
		int now = p.server.getTickCount();
		if (now - s.lastTap < TAP_GAP && now >= s.lastTap) {
			return;
		}
		s.lastTap = now;
		s.done += 1f / (s.cell ? Math.max(1, DampenerConfig.cuffs().cellStruggleFactor) : 1);
		sound(p, SoundEvents.CHAIN_HIT, 0.9f + p.getRandom().nextFloat() * 0.4f);
		if (s.done >= DampenerConfig.cuffs().strugglePresses) {
			FRESH.put(p.getUUID(), now + FRESH_TICKS);
			off(p, false, null);
			p.displayClientMessage(Component.translatable("projecthero.cuffs.broke_free").withStyle(ChatFormatting.GREEN), true);
			ServerPlayer by = p.server.getPlayerList().getPlayer(w.by());
			if (by != null) {
				by.displayClientMessage(Component.translatable("projecthero.cuffs.they_broke_free", p.getDisplayName()).withStyle(ChatFormatting.RED), true);
			}
		} else {
			show(p, s);
		}
	}

	private static void show(ServerPlayer p, Struggle s) {
		int percent = Math.min(99, (int) (s.done * 100 / Math.max(1, DampenerConfig.cuffs().strugglePresses)));
		if (p.getAttachedOrElse(STRUGGLE, -1) != percent) {
			p.setAttached(STRUGGLE, percent);
		}
	}

	static void tick(MinecraftServer server) {
		int now = server.getTickCount();
		HOLDS.values().removeIf(h -> now - h.last > 40);
		FRESH.values().removeIf(t -> t <= now);
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			Worn w = worn(p);
			if (w == null || !p.isAlive()) {
				continue;
			}
			Struggle s = STRUGGLES.computeIfAbsent(p.getUUID(), k -> new Struggle());
			if ((now + p.getId()) % 20 == 0) {
				s.cell = DampenerMod.prisonCells(p.serverLevel()) && PowersOff.dampened(p) && shutIn(p.level(), p.blockPosition());
				if (s.cell) { // the clock stands still in a cell
					w = new Worn(w.by(), w.byName(), Math.min(w.until() + 20, time(p) + 20L * DampenerConfig.cuffs().lastSeconds));
					p.setAttached(WORN, w);
				}
				if (now - s.lastTap > 30 && s.done > 0f) {
					s.done = Math.max(0f, s.done - 1f);
				}
				show(p, s);
			}
			if (p.isCreative() || p.isSpectator() || time(p) >= w.until()) {
				off(p, false, null);
				p.displayClientMessage(Component.translatable("projecthero.cuffs.gave_out").withStyle(ChatFormatting.GREEN), true);
				continue;
			}
			if (p.isPassenger()) {
				p.stopRiding();
			}
			pull(p);
		}
	}

	// ---------------------------------------------------------------- the lead

	/** Whoever holds {@code e}'s lead, if they still can; lets go of it otherwise. */
	static LivingEntity holder(LivingEntity e) {
		Integer id = e.getAttached(LED_BY);
		if (id == null) {
			return null;
		}
		LivingEntity by = leader(e);
		if (by == null || !by.isAlive() || PowersOff.cuffed(by) || SquadKnockdown.isKnocked(by) || by.distanceTo(e) > LEASH_SNAPS) {
			e.removeAttached(LED_BY);
			sound(e, SoundEvents.LEASH_KNOT_BREAK, 1f);
			return null;
		}
		return by;
	}

	private static void pull(ServerPlayer p) {
		LivingEntity by = holder(p);
		if (by == null) {
			return;
		}
		Vec3 to = by.position().subtract(p.position());
		double d = to.length();
		if (d <= LEASH) {
			return;
		}
		p.resetFallDistance(); // nobody is dragged to their death
		double speed = Math.min(0.55, (d - LEASH) * 0.18 + 0.05);
		Vec3 flat = new Vec3(to.x, 0, to.z).normalize().scale(speed);
		double y = p.getKnownMovement().y;
		if (p.onGround()) {
			// a step in the way is climbed
			boolean blocked = !p.level().noCollision(p, p.getBoundingBox().move(flat.normalize().scale(0.5)));
			y = blocked || to.y > 1.5 ? 0.42 : 0;
		} else if (to.y > 2 && d > LEASH + 2) {
			y = Math.max(y, 0.25); // hanging from it
		}
		p.setDeltaMovement(flat.x, y, flat.z);
		p.hurtMarked = true;
	}

	// ---------------------------------------------------------------- the cell

	/** Is {@code from} in a small room with every door shut? */
	public static boolean shutIn(Level level, BlockPos from) {
		Set<BlockPos> seen = new HashSet<>();
		ArrayDeque<BlockPos> next = new ArrayDeque<>();
		next.add(from.immutable());
		seen.add(from.immutable());
		while (!next.isEmpty()) {
			BlockPos p = next.poll();
			for (Direction d : Direction.values()) {
				BlockPos n = p.relative(d);
				if (seen.contains(n) || wall(level, n)) {
					continue;
				}
				seen.add(n);
				if (seen.size() > CELL_BLOCKS) {
					return false;
				}
				next.add(n);
			}
		}
		return true;
	}

	private static boolean wall(Level level, BlockPos pos) {
		BlockState s = level.getBlockState(pos);
		if (s.hasProperty(BlockStateProperties.OPEN) && s.getValue(BlockStateProperties.OPEN)) {
			return false;
		}
		VoxelShape shape = s.getCollisionShape(level, pos);
		return !shape.isEmpty() && shape.max(Direction.Axis.Y) >= 0.9;
	}

	static void clearSessionState() {
		HOLDS.clear();
		STRUGGLES.clear();
		FRESH.clear();
		CuffsItem.clear();
		Arrests.clearSessionState();
	}
}
