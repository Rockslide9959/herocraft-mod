package com.projecthero.mod.space.mars.city;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.SpaceItems;
import com.projecthero.mod.space.mars.api.MarsFreedom;
import com.projecthero.mod.space.mars.api.MarsTrials;
import com.projecthero.mod.space.mars.city.CityFolk.Job;
import com.projecthero.mod.space.mars.city.CityFolk.Resident;
import com.projecthero.mod.space.mars.city.CityFolk.Use;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;

/**
 * v0.18.2: the life of the Martian cities: brings the people of a {@link CityPlan} out near players, greets or throws out visitors,
 * keeps the law (who is wanted and for how long), and plays the far-off drums.
 */
public final class CityLife {
	public static final EntityType<MartianEntity> MARTIAN = Registry.register(BuiltInRegistries.ENTITY_TYPE, ProjectHeroMod.id("martian"),
			EntityType.Builder.<MartianEntity>of(MartianEntity::new, MobCategory.MISC).sized(0.6f, 1.9f).eyeHeight(1.65f).clientTrackingRange(6).noSave().build("martian"));

	/** People come out this near a player and go away again past the second distance; at most so many round one player, those on the streets first. */
	private static final int NEAR = 72, FAR = 100, MOST = 140, STREET = 100, PER_STEP = 20;
	/** Someone killed is replaced after this long. */
	private static final int MOURN = 24_000;
	/** A stranger is thrown out after this long in a forbidden place. */
	public static final int LOOK_TICKS = 240;
	/** Wanted: a minute for a blow, four for a killing, ten at most. */
	private static final int BLOW = 1_200, KILLING = 4_800, MOST_WANTED = 12_000;
	private static final int CONFIRM = 120;

	/**
	 * Until the Trials take trespassers away, the guards throw them out. {@code space/mars/trials} turns this off when it switches the
	 * kidnapping on.
	 */
	public static volatile boolean throwOutStrangers = true;

	private record Home(int cx, int cz, int id) {
	}

	private static final class Visit {
		CityPlan city;
		boolean approach;
		int inside, stranger;
		BlockPos last = BlockPos.ZERO;
		long told, titled = Long.MIN_VALUE / 2, warned = Long.MIN_VALUE / 2;
		UUID asked;
		long askedAt;
	}

	private static final Map<Home, MartianEntity> OUT = new HashMap<>();
	private static final Map<Home, Long> DEAD = new HashMap<>();
	private static final Map<UUID, Visit> VISITS = new HashMap<>();
	private static final Map<UUID, Long> WANTED = new HashMap<>();

	private CityLife() {
	}

	static void initialize() {
		CityCrowd.initialize();
		com.projecthero.mod.space.mars.api.TrialCast.register(com.projecthero.mod.space.mars.api.TrialCast.Role.RULER, (level, variant) -> MartianEntity.makeRuler(level));
		FabricDefaultAttributeRegistry.register(MARTIAN, MartianEntity.createAttributes());
		ServerTickEvents.END_SERVER_TICK.register(CityLife::tick);
		// the guards never kill: whoever they beat wakes up outside
		ServerLivingEntityEvents.ALLOW_DEATH.register((e, source, amount) -> {
			if (e instanceof ServerPlayer p && source.getEntity() instanceof MartianEntity && !MarsTrials.captive(p)) {
				p.setHealth(Math.max(1, p.getMaxHealth() * 0.3f));
				WANTED.remove(p.getUUID());
				throwOut(p, "beaten");
				return false;
			}
			return true;
		});
	}

	static void clear() {
		OUT.clear();
		DEAD.clear();
		VISITS.clear();
		WANTED.clear();
		MartianTrades.clear();
	}

	/** Free to walk the streets and trade. */
	public static boolean welcome(Player p) {
		return MarsFreedom.isFree(p) || p.isCreative() || p.isSpectator();
	}

	// ------------------------------------------------------------------ the tick

	private static void tick(MinecraftServer server) {
		ServerLevel level = server.getLevel(SpaceDimensions.MARS);
		if (level == null || server.getTickCount() % 10 != 0) {
			return;
		}
		for (ServerPlayer p : level.players()) {
			visit(level, p);
		}
		for (Iterator<MartianEntity> it = OUT.values().iterator(); it.hasNext();) {
			MartianEntity m = it.next();
			if (m.isRemoved()) {
				it.remove();
			} else if (level.getNearestPlayer(m.getX(), m.getY(), m.getZ(), FAR, false) == null) {
				m.discard();
				it.remove();
			}
		}
	}

	private static void visit(ServerLevel level, ServerPlayer p) {
		BlockPos at = p.blockPosition();
		Visit v = VISITS.computeIfAbsent(p.getUUID(), k -> new Visit());
		if (at.getY() > 160) {
			v.city = null;
			v.inside = v.stranger = 0;
			v.approach = false;
			return;
		}
		long now = level.getGameTime();
		CityPlan city = MarsCities.cityAt(level, at);
		boolean ghost = p.isSpectator() || !p.isAlive() || MarsTrials.captive(p);
		if (city != null) {
			v.inside = v.last.closerThan(at, 24) ? v.inside + 10 : 0; // a fast flier or a teleport counts as just arriving
			v.last = at;
			if (v.city != city && !ghost && now - v.titled > 2_400) {
				v.titled = now;
				arrive(p, city);
			}
			people(level, p, city, v.inside < 60);
			if (v.city != city || now - v.told >= 100 || now < v.told) { // again now and then: the client forgets when it leaves
				v.told = now;
				if (ServerPlayNetworking.canSend(p, CityCrowd.Payload.TYPE)) {
					ServerPlayNetworking.send(p, new CityCrowd.Payload(city.arenas));
				}
			}
			if (!ghost && level.random.nextInt(34) == 0) {
				music(level, p);
			}
			if (!ghost && wanted(p)) {
				chase(level, p);
			}
		} else {
			v.inside = 0;
		}
		v.city = city;
		boolean approach = city == null && MarsCities.approach(level, at);
		if (approach && !v.approach && !ghost && !welcome(p) && now - v.warned > 1_200) {
			v.warned = now;
			p.displayClientMessage(Component.translatable("message.projecthero.martian.warning").withStyle(ChatFormatting.RED), true);
			drums(p, 0.6f);
		}
		v.approach = approach;
		if (throwOutStrangers && !com.projecthero.mod.space.mars.trials.MarsTrialsMod.kidnapping(level.getServer()) && !ghost && !welcome(p) && (city != null || MarsCities.forbidden(level, at))) {
			if (v.stranger == 0) {
				p.displayClientMessage(Component.translatable("message.projecthero.martian.stranger").withStyle(ChatFormatting.RED), false);
				p.playNotifySound(SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 40f, 0.7f);
			}
			v.stranger += 10;
			if (v.stranger == LOOK_TICKS - 40) {
				p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0, false, false));
				drums(p, 1f);
			} else if (v.stranger >= LOOK_TICKS) {
				v.stranger = 0;
				throwOut(p, "thrown_out");
			}
		} else {
			v.stranger = 0;
		}
	}

	private static void arrive(ServerPlayer p, CityPlan city) {
		p.connection.send(new ClientboundSetTitlesAnimationPacket(20, 70, 30));
		p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("title.projecthero.martian_city." + city.style.name().toLowerCase(java.util.Locale.ROOT))
				.withStyle(ChatFormatting.GOLD)));
		p.connection.send(new ClientboundSetTitleTextPacket(name(city).withStyle(ChatFormatting.RED)));
		drums(p, 0.8f);
		award(p, "martian_city");
	}

	static void award(ServerPlayer p, String id) {
		var a = p.server.getAdvancements().get(ProjectHeroMod.id(id));
		if (a != null) {
			p.getAdvancements().award(a, "code_trigger");
		}
	}

	public static net.minecraft.network.chat.MutableComponent name(CityPlan city) {
		return Component.translatable("name.projecthero.martian_city." + Math.floorMod(city.seed >> 5, 12L));
	}

	private static void drums(ServerPlayer p, float volume) {
		p.playNotifySound(SoundEvents.NOTE_BLOCK_BASEDRUM.value(), SoundSource.AMBIENT, volume, 0.5f);
		p.playNotifySound(SoundEvents.WARDEN_HEARTBEAT, SoundSource.AMBIENT, volume, 0.6f);
	}

	/** Something far off: drums, a horn, a crowd. */
	private static void music(ServerLevel level, ServerPlayer p) {
		RandomSource r = level.random;
		double a = r.nextDouble() * Math.PI * 2, x = p.getX() + 30 * Math.cos(a), z = p.getZ() + 30 * Math.sin(a);
		switch (r.nextInt(3)) {
			case 0 -> level.playSound(null, x, p.getY(), z, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), SoundSource.AMBIENT, 2.6f, 0.5f);
			case 1 -> level.playSound(null, x, p.getY() + 10, z, SoundEvents.GOAT_HORN_SOUND_VARIANTS.get(r.nextInt(4)).value(), SoundSource.AMBIENT, 2.2f, 0.6f);
			default -> {
				level.playSound(null, x, p.getY(), z, SoundEvents.VILLAGER_CELEBRATE, SoundSource.AMBIENT, 2.2f, 0.6f);
				level.playSound(null, x, p.getY(), z, SoundEvents.RAVAGER_CELEBRATE, SoundSource.AMBIENT, 2f, 0.5f);
			}
		}
	}

	// ------------------------------------------------------------------ people

	private static void people(ServerLevel level, ServerPlayer p, CityPlan city, boolean arriving) {
		long now = level.getGameTime();
		List<Resident> near = new ArrayList<>();
		for (Resident r : city.people) {
			BlockPos q = r.main().pos();
			if (Math.abs(q.getX() - p.getX()) < NEAR && Math.abs(q.getZ() - p.getZ()) < NEAR && Math.abs(q.getY() - p.getY()) < 44) {
				near.add(r);
			}
		}
		near.sort(Comparator.comparingDouble(r -> r.main().pos().distSqr(p.blockPosition())));
		List<Resident> street = near.stream().filter(r -> r.main().use() == Use.STAND).limit(STREET).toList();
		near.removeIf(r -> r.main().use() == Use.STAND);
		near.addAll(0, street);
		int made = 0;
		for (int i = 0; i < Math.min(MOST, near.size()) && made < PER_STEP; i++) {
			Resident r = near.get(i);
			Home h = new Home(city.cx, city.cz, r.id());
			MartianEntity there = OUT.get(h);
			if (there != null && !there.isRemoved() || DEAD.getOrDefault(h, Long.MIN_VALUE) > now) {
				continue;
			}
			BlockPos at = r.main().pos();
			// nobody appears out of thin air right in front of you
			if (!level.isPositionEntityTicking(at) || !arriving && at.closerThan(p.blockPosition(), 26) && sees(level, p, at) || !fits(level, at, r.main().use())) {
				continue;
			}
			MartianEntity m = MARTIAN.create(level);
			if (m == null) {
				return;
			}
			m.be(city, r);
			m.moveTo(at.getX() + 0.5, at.getY() + 0.01, at.getZ() + 0.5, r.main().yaw(), 0);
			m.yBodyRot = m.yHeadRot = r.main().yaw();
			level.addFreshEntity(m);
			OUT.put(h, m);
			made++;
		}
	}

	private static boolean sees(ServerLevel level, ServerPlayer p, BlockPos at) {
		return at.closerThan(p.blockPosition(), 8) || level.clip(new net.minecraft.world.level.ClipContext(p.getEyePosition(), at.getCenter().add(0, 1, 0),
				net.minecraft.world.level.ClipContext.Block.VISUAL, net.minecraft.world.level.ClipContext.Fluid.NONE, p)).getType() == net.minecraft.world.phys.HitResult.Type.MISS;
	}

	private static boolean fits(ServerLevel level, BlockPos at, Use use) {
		BlockState feet = level.getBlockState(at);
		boolean seat = use == Use.SIT || use == Use.BED || use == Use.WATCH;
		return (seat || feet.getCollisionShape(level, at).isEmpty()) && level.getBlockState(at.above()).getCollisionShape(level, at.above()).isEmpty()
				&& (seat || !level.getBlockState(at.below()).getCollisionShape(level, at.below()).isEmpty()) && level.getFluidState(at).isEmpty();
	}

	static void died(MartianEntity m) {
		if (m.who != null) {
			DEAD.put(new Home(m.city.cx, m.city.cz, m.who.id()), m.level().getGameTime() + MOURN);
		}
	}

	private static void say(MartianEntity m, ServerPlayer p, String what, int lines) {
		p.displayClientMessage(Component.translatable("message.projecthero.martian." + what + "." + m.getRandom().nextInt(lines)).withStyle(ChatFormatting.GOLD), true);
	}

	/** Right-clicked. */
	static void talk(MartianEntity m, ServerPlayer p) {
		if (!welcome(p)) {
			m.playSound(SoundEvents.VILLAGER_NO, 0.9f, m.getVoicePitch());
			say(m, p, "no_stranger", 3);
			return;
		}
		Job job = m.job();
		if (wanted(p)) {
			if (job.soldier()) {
				fine(m, p);
			} else {
				m.playSound(SoundEvents.VILLAGER_NO, 0.9f, m.getVoicePitch());
				say(m, p, "wanted", 2);
			}
			return;
		}
		m.playSound(SoundEvents.VILLAGER_YES, 0.6f, m.getVoicePitch());
		if (m.age() == 1) {
			say(m, p, "child", 4);
		} else if (job.trades()) {
			new MartianTrades.Session(m, p).open();
		} else if (job == Job.GATEKEEPER || job == Job.HERALD) {
			Visit v = VISITS.computeIfAbsent(p.getUUID(), k -> new Visit());
			long now = m.level().getGameTime();
			if (m.getUUID().equals(v.asked) && now - v.askedAt < CONFIRM) {
				v.asked = null;
				if (job == Job.HERALD) {
					MarsTrials.enterAsChampion(p);
				} else {
					lift(p, "lifted");
				}
			} else {
				v.asked = m.getUUID();
				v.askedAt = now;
				p.displayClientMessage(Component.translatable("message.projecthero.martian." + job.id()).withStyle(ChatFormatting.GOLD), true);
			}
		} else {
			switch (job) {
				case GUARD -> say(m, p, "guard", 4);
				case FIGHTER -> say(m, p, "fighter", 4);
				case SCHOLAR -> say(m, p, "scholar", 5);
				default -> say(m, p, "folk", 10);
			}
		}
	}

	// ------------------------------------------------------------------ the law

	public static boolean wanted(ServerPlayer p) {
		Long until = WANTED.get(p.getUUID());
		return until != null && until > p.server.overworld().getGameTime() && !p.isCreative() && !p.isSpectator() && p.isAlive() && !MarsTrials.captive(p);
	}

	static void attacked(MartianEntity m, ServerPlayer p, boolean killed) {
		if (p.isCreative() || m.city == null || MarsTrials.captive(p)) {
			return;
		}
		long now = p.server.overworld().getGameTime(), old = Math.max(now, WANTED.getOrDefault(p.getUUID(), 0L));
		if (old == now) {
			p.displayClientMessage(Component.translatable("message.projecthero.martian.now_wanted").withStyle(ChatFormatting.RED), false);
			p.playNotifySound(SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 30f, 0.8f);
		}
		// a flurry of blows is one crime
		WANTED.put(p.getUUID(), killed ? Math.min(now + MOST_WANTED, old + KILLING) : Math.max(old, now + BLOW));
		if (m.trading.contains(p)) {
			p.closeContainer();
		}
		chase(p.serverLevel(), p);
	}

	private static void chase(ServerLevel level, ServerPlayer p) {
		for (MartianEntity g : level.getEntitiesOfClass(MartianEntity.class, p.getBoundingBox().inflate(32, 14, 32), e -> e.job() == Job.GUARD && e.getTarget() == null)) {
			g.setTarget(p);
		}
	}

	/** A crystal for every minute left. */
	private static void fine(MartianEntity m, ServerPlayer p) {
		int cost = (int) Math.ceil((WANTED.get(p.getUUID()) - p.server.overworld().getGameTime()) / 1_200.0);
		if (p.getInventory().countItem(SpaceItems.ARES_CRYSTAL) < cost) {
			p.displayClientMessage(Component.translatable("message.projecthero.martian.fine", cost).withStyle(ChatFormatting.RED), true);
			return;
		}
		p.getInventory().clearOrCountMatchingItems(s -> s.is(SpaceItems.ARES_CRYSTAL), cost, p.inventoryMenu.getCraftSlots());
		WANTED.remove(p.getUUID());
		m.playSound(SoundEvents.VILLAGER_YES, 0.9f, m.getVoicePitch());
		p.displayClientMessage(Component.translatable("message.projecthero.martian.fine_paid", cost).withStyle(ChatFormatting.GOLD), true);
	}

	/** Harmlessly back to the surface, by the nearest way down. */
	static void throwOut(ServerPlayer p, String why) {
		lift(p, why);
		p.removeEffect(MobEffects.DARKNESS);
		p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0, false, false));
	}

	private static void lift(ServerPlayer p, String why) {
		ServerLevel level = p.serverLevel();
		CityPlan city = MarsCities.nearest(level, p.blockPosition());
		BlockPos to = p.blockPosition();
		double best = Double.MAX_VALUE;
		for (CityPlan.Way w : city == null ? List.<CityPlan.Way>of() : city.ways) {
			double d = Math.hypot(w.x() - p.getX(), w.z() - p.getZ());
			if (w.open() && d < best) {
				best = d;
				to = new BlockPos(w.x() + CityPlan.turnX(0, w.door() + 8, w.turn()), 0, w.z() + CityPlan.turnZ(0, w.door() + 8, w.turn()));
			}
		}
		to = MarsCities.surfaceAbove(level, to);
		p.stopRiding();
		p.closeContainer();
		p.clearFire();
		p.setAirSupply(p.getMaxAirSupply());
		com.projecthero.mod.space.suit.SpaceSuit.fill(p, Integer.MAX_VALUE); // nobody is put out on the sand to choke
		p.teleportTo(level, to.getX() + 0.5, to.getY() + 0.1, to.getZ() + 0.5, p.getYRot(), 0);
		p.resetFallDistance();
		p.displayClientMessage(Component.translatable("message.projecthero.martian." + why).withStyle(ChatFormatting.GOLD), false);
		level.playSound(null, to, SoundEvents.PLAYER_TELEPORT, SoundSource.PLAYERS, 0.7f, 0.6f);
	}
}
