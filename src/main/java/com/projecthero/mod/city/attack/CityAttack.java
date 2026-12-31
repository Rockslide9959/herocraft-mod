package com.projecthero.mod.city.attack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.city.CityBlast;
import com.projecthero.mod.city.big.AttackPlaces;
import com.projecthero.mod.city.big.Citizen;
import com.projecthero.mod.city.big.Citizens;
import com.projecthero.mod.city.big.CityPlaces;
import com.projecthero.mod.city.big.CityStreets;
import com.projecthero.mod.city.crime.CityCrime;
import com.projecthero.mod.city.crime.CityCrimes;
import com.projecthero.mod.city.crime.TimeBombEntity;
import com.projecthero.mod.city.lair.Lairs;
import com.projecthero.mod.crime.CrimeAI;
import com.projecthero.mod.crime.CrimeConfig;
import com.projecthero.mod.crime.CrimeVillages;
import com.projecthero.mod.dampener.Arrests;
import com.projecthero.mod.event.EventBossBar;
import com.projecthero.mod.event.EventConfig;
import com.projecthero.mod.event.EventInstance;
import com.projecthero.mod.event.EventState;
import com.projecthero.mod.syndicate.SyndicateEntityTypes;
import com.projecthero.mod.syndicate.entity.SyndicateGunman;
import com.projecthero.mod.syndicate.entity.SyndicateThug;
import com.projecthero.mod.waypoint.Guide;
import com.projecthero.mod.waypoint.SoftMark;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * City v2 part 7: a supervillain and an army attack a district. First they arrive, then come the steps of their plan one after
 * another ({@link AttackGoal}), each with a clock; every one that is stopped makes the villain weaker, every one that isn't gives them
 * strength. After the plan it is the villain or the City. {@link CityAttacks} decides when it happens and what comes of it.
 */
public final class CityAttack extends EventInstance {
	public static final String TYPE_ID = "city_attack";

	public enum Stage {
		ARRIVAL, PLAN, SHOWDOWN, BEATEN, LEAVING
	}

	private VillainKind kind = VillainKind.CRYPT_LORD;
	private long city;
	private String district = "";
	private Stage stage = Stage.ARRIVAL;
	private int ticks;
	private int pause;
	private final List<AttackGoal> goals = new ArrayList<>();
	private int current = -1;
	private UUID villain;
	private int broken;
	private int run;
	private final Map<UUID, Float> helped = new HashMap<>();
	private EventBossBar bar;
	private List<BlockPos> shelters = List.of();
	private boolean told;

	public CityAttack(UUID id) {
		super(id);
	}

	void who(VillainKind k, long city, String district) {
		this.kind = k;
		this.city = city;
		this.district = district;
	}

	@Override
	public String typeId() {
		return TYPE_ID;
	}

	@Override
	public Component displayName() {
		return Component.translatable("event.projecthero.attack.name", kind.title());
	}

	public VillainKind kind() {
		return kind;
	}

	public long city() {
		return city;
	}

	public Stage stage() {
		return stage;
	}

	public int runTicks() {
		return run;
	}

	List<AttackGoal> goals() {
		return goals;
	}

	AttackGoal goal() {
		return stage == Stage.PLAN && current >= 0 && current < goals.size() ? goals.get(current) : null;
	}

	/** v0.18.11: where it is worst right now, for the City Map. */
	public BlockPos hotSpot(ServerLevel level) {
		AttackGoal g = goal();
		if (g != null && g.state == AttackGoal.State.RUNNING && g.type != AttackGoal.Type.RAMPAGE) {
			return g.at;
		}
		CityVillain v = villain(level);
		return v == null ? center() : v.blockPosition();
	}

	public int stopped() {
		return (int) goals.stream().filter(g -> g.state == AttackGoal.State.STOPPED).count();
	}

	public int broken() {
		return broken;
	}

	private static CrimeConfig.Attacks config() {
		return CrimeConfig.attacks();
	}

	Component districtName() {
		return district.isEmpty() ? Component.translatable("event.projecthero.attack.the_city") : Component.translatable(district);
	}

	// ---------------------------------------------------------------- the framework

	@Override
	protected double presenceRadius() {
		return 130;
	}

	@Override
	protected double warnRadius() {
		return 112;
	}

	@Override
	protected int failAfterEmptyTicks() {
		return config().nobodyThereTicks;
	}

	@Override
	protected void saveExtra(net.minecraft.nbt.CompoundTag tag) {
		tag.putLong("City", city);
		tag.putString("Villain", kind.key());
	}

	@Override
	protected void loadExtra(net.minecraft.nbt.CompoundTag tag) {
		city = tag.getLong("City");
		VillainKind k = VillainKind.of(tag.getString("Villain"));
		kind = k == null ? kind : k;
	}

	@Override
	protected void onPaused(ServerLevel level) {
		if (bar != null) {
			bar.clear(level);
		}
	}

	@Override
	protected void onResumed(ServerLevel level) {
	}

	@Override
	protected void onFinished(ServerLevel level, boolean success) {
		if (!told) { // nobody came: the villain has had their way
			told = true;
			CityAttacks.over(level, this, false);
		}
		cleanUp(level);
	}

	@Override
	protected void onAborted(ServerLevel level) {
		if (!told) {
			told = true;
			CityAttacks.calledOff(level, this);
		}
		cleanUp(level);
	}

	private void cleanUp(ServerLevel level) {
		if (bar != null) {
			bar.clear(level);
		}
		for (Mob m : liveOwnedMobs(level)) {
			poof(level, m);
		}
		for (AttackGoal g : goals) {
			clear(level, g);
		}
	}

	private static void poof(ServerLevel level, Entity m) {
		level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, m.getX(), m.getY() + 1, m.getZ(), 8, 0.3, 0.5, 0.3, 0.01);
	}

	@Override
	protected void onTick(ServerLevel level) {
		int step = Math.max(1, EventConfig.framework().tickIntervalTicks);
		if (state() == EventState.PENDING) {
			setState(EventState.RUNNING);
			arrive(level);
		} else if (villain == null) { // (from before the server was stopped)
			abort(level);
			return;
		}
		ticks += step;
		run += step;
		CityVillain v = villain(level);
		if (stage != Stage.BEATEN && stage != Stage.LEAVING && run > 40 && (v == null || v.isDeadOrDying() || Arrests.arrested(v))) {
			beaten(level);
		}
		if (run % 120 < step && (stage == Stage.ARRIVAL || stage == Stage.PLAN) || run % 360 < step && stage == Stage.SHOWDOWN) {
			CityAttacks.siren(level, center(), shelters);
		}
		switch (stage) {
			case ARRIVAL -> {
				if (ticks == 60) {
					say(level, kind.line("arrive"));
				}
				if (ticks >= 160 && v != null) {
					v.mode(CityVillain.Mode.PLAN);
					stage(goals.isEmpty() ? Stage.SHOWDOWN : Stage.PLAN);
				}
			}
			case PLAN -> plan(level, v, step);
			case SHOWDOWN -> {
				if (ticks >= config().showdownSeconds * 20) {
					leave(level, v);
				}
			}
			case BEATEN -> {
				if (ticks >= 40) {
					complete(level);
				}
			}
			case LEAVING -> {
				if (ticks >= 70) {
					complete(level);
				}
			}
		}
		if (state().finished()) {
			return;
		}
		if (run % 200 < step && (stage == Stage.PLAN || stage == Stage.SHOWDOWN) && soldiers(level) < army(level)) {
			reinforce(level, center());
		}
		if (run % 100 < step && district.isEmpty()) {
			CityAttacks.hide(level, center());
		}
		if (run % 100 < step) {
			tetherOwnedMobs(level, 60);
		}
		show(level);
	}

	private void stage(Stage s) {
		stage = s;
		ticks = 0;
	}

	/** Tests and commands: one step now. */
	public void step(ServerLevel level) {
		onTick(level);
	}

	// ---------------------------------------------------------------- arriving

	private void arrive(ServerLevel level) {
		shelters = AttackPlaces.shelters(level, center(), 170);
		CityVillain v = CityVillain.TYPE.create(level);
		v.setKind(kind, Math.max(1, participants().presentCount()));
		double up = kind.flies ? 34 : 26;
		v.moveTo(center().getX() + 0.5, center().getY() + up, center().getZ() + 0.5, 0, 0);
		v.finalizeSpawn(level, level.getCurrentDifficultyAt(center()), MobSpawnType.EVENT, null);
		v.setSkin(kind.skin);
		own(v);
		v.addTag(CityAttacks.TAG);
		CityAttacks.HELD.add(v.getUUID());
		villain = v.getUUID();
		level.addFreshEntity(v);
		for (int i = 0; i < army(level); i++) {
			reinforce(level, center());
		}
		choose(level);
		Citizens.shelter(city, center(), 190);
	}

	/** How many soldiers are in the streets, besides those the plan needs. */
	private int army(ServerLevel level) {
		return config().army + 2 * Math.max(0, participants().presentCount() - 1);
	}

	int soldiers(ServerLevel level) {
		int n = 0;
		for (Mob m : liveOwnedMobs(level)) {
			if (!m.getUUID().equals(villain) && goals.stream().noneMatch(g -> g.squad.contains(m.getUUID()))) {
				n++;
			}
		}
		return n;
	}

	/** One more soldier in the streets near {@code around}. */
	void reinforce(ServerLevel level, BlockPos around) {
		BlockPos at = CityStreets.pavement(level, around, 6, 26);
		if (at == null || !level.isPositionEntityTicking(at) || !CrimeVillages.standable(level, at)) {
			at = CrimeVillages.spotNear(level, around, 4, 20, level.random);
		}
		if (at != null) {
			soldier(level, at);
		}
	}

	private Mob soldier(ServerLevel level, BlockPos at) {
		Mob m;
		int n = level.random.nextInt(3);
		if (kind.guns && n == 0) {
			SyndicateGunman g = SyndicateEntityTypes.GUNMAN.create(level);
			place(level, g, at);
			g.setKind(level.random.nextInt(3) == 0 ? SyndicateGunman.Kind.SHOTGUN : SyndicateGunman.Kind.PISTOL);
			g.setSkin(kind.army);
			m = g;
		} else {
			SyndicateThug t = SyndicateEntityTypes.THUG.create(level);
			place(level, t, at);
			t.setSkin(kind.army);
			if (kind == VillainKind.CRYPT_LORD || n == 1) {
				t.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(kind == VillainKind.CRYPT_LORD ? Items.STONE_SWORD : Items.IRON_SWORD));
			}
			m = t;
		}
		m.setCustomName(Component.translatable("entity.projecthero.city_soldier." + kind.key()));
		own(m);
		m.addTag(CityAttacks.TAG);
		CityAttacks.HELD.add(m.getUUID());
		level.addFreshEntity(m);
		level.sendParticles(kind == VillainKind.CRYPT_LORD ? ParticleTypes.SOUL : kind == VillainKind.OVERLOAD ? ParticleTypes.ELECTRIC_SPARK : kind == VillainKind.CINDER_QUEEN ? ParticleTypes.FLAME : ParticleTypes.POOF,
				m.getX(), m.getY() + 0.8, m.getZ(), 16, 0.3, 0.6, 0.3, 0.03);
		return m;
	}

	private static void place(ServerLevel level, Mob m, BlockPos at) {
		m.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.random.nextFloat() * 360, 0);
		m.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null);
	}

	// ---------------------------------------------------------------- the plan

	/** Which steps it has: what the villain likes best, as far as there is a place for it near by. */
	private void choose(ServerLevel level) {
		for (AttackGoal.Type t : kind.plans) {
			if (goals.size() >= Math.max(0, config().goals)) {
				break;
			}
			AttackGoal g = find(level, t);
			if (g != null) {
				goals.add(g);
			}
		}
	}

	AttackGoal find(ServerLevel level, AttackGoal.Type t) {
		switch (t) {
			case BANK -> {
				CityPlaces.Job j = CityCrime.workplace(level, center(), 105, "old/city_bank");
				return j == null || !CrimeVillages.standable(level, j.stand()) ? null : new AttackGoal(t, j.stand(), List.of());
			}
			case BOMBS -> {
				for (String[] types : new String[][] {{"power_plant"}, {"city_hall", "factory", "lab", "lab_tower", "hospital", "old/hospital"}, {"skyscraper", "midrise", "supermarket", "warehouse", "old/office_tower"}}) {
					CityPlaces.Job j = CityCrime.workplace(level, center(), 105, types);
					List<BlockPos> s = j == null ? List.of() : CityCrime.stands(level, j.stand(), j.lot()).stream().filter(p -> level.isPositionEntityTicking(p) && CrimeVillages.standable(level, p)).toList();
					if (!s.isEmpty()) {
						return new AttackGoal(t, s.get(0), s);
					}
				}
				return null;
			}
			case HOSTAGES -> {
				for (int i = 0; i < 6; i++) {
					BlockPos p = CityStreets.pavement(level, center(), 8, 55);
					if (p != null && level.isPositionEntityTicking(p) && CrimeVillages.standable(level, p) && level.canSeeSky(p)) {
						return new AttackGoal(t, p, List.of());
					}
				}
				BlockPos p = CrimeVillages.spotNear(level, center(), 4, 24, level.random);
				return p == null ? null : new AttackGoal(t, p, List.of());
			}
			default -> {
				BlockPos p = weakSpot(level, Vec3.atCenterOf(center()), 48, null);
				return p == null ? null : new AttackGoal(t, p, List.of());
			}
		}
	}

	private void plan(ServerLevel level, CityVillain v, int step) {
		if (pause > 0) {
			pause -= step;
			return;
		}
		AttackGoal g = goal();
		if (g == null || g.over()) {
			current++;
			if (current >= goals.size()) {
				showdown(level, v);
				return;
			}
			begin(level, goals.get(current), v);
			return;
		}
		g.left = Math.max(0, g.left - step);
		boolean safe = switch (g.type) {
			case BANK -> squadGone(level, g);
			case HOSTAGES -> squadGone(level, g) || !g.things.isEmpty() && g.untied.containsAll(g.things);
			case BOMBS -> bombs(level, g);
			case RAMPAGE -> g.taken >= g.need;
		};
		if (safe) {
			stopped(level, g, v);
		} else if (g.left <= 0) {
			carriedOut(level, g, v);
		} else if (g.left % 20 < step) {
			work(level, g);
		}
	}

	private void begin(ServerLevel level, AttackGoal g, CityVillain v) {
		g.state = AttackGoal.State.RUNNING;
		g.total = g.left = 20 * switch (g.type) {
			case BANK -> config().bankSeconds;
			case HOSTAGES -> config().hostageSeconds;
			case BOMBS -> config().bombSeconds;
			case RAMPAGE -> config().rampageSeconds;
		};
		int squad = g.type == AttackGoal.Type.RAMPAGE ? 0 : config().squad + Math.max(0, participants().presentCount() - 1);
		for (int i = 0; i < squad; i++) {
			BlockPos near = g.spots.isEmpty() ? g.at : g.spots.get(i % g.spots.size());
			BlockPos s = CrimeVillages.spotNear(level, near, 1.5, 4.5, level.random);
			Mob m = soldier(level, s == null || Math.abs(s.getY() - near.getY()) > 2 ? near : s);
			m.restrictTo(g.at, 14);
			g.squad.add(m.getUUID());
		}
		switch (g.type) {
			case HOSTAGES -> hostages(level, g);
			case BOMBS -> plant(level, g);
			case RAMPAGE -> g.need = v == null ? 1 : v.getMaxHealth() * config().rampageHurt;
			default -> {
			}
		}
		for (ServerPlayer p : near(level)) {
			p.sendSystemMessage(Component.translatable("event.projecthero.attack.goal." + g.type.key() + ".start", kind.title(), CityStreets.address(level, g.at), CrimeVillages.hint(p.getX(), p.getZ(), g.at.getX(), g.at.getZ()))
					.withStyle(ChatFormatting.RED));
			p.sendSystemMessage(Component.translatable("event.projecthero.attack.goal." + g.type.key() + ".how", kind.title()).withStyle(ChatFormatting.YELLOW));
			p.playNotifySound(SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.HOSTILE, 1, 0.6f);
		}
		if (v != null && !kind.flies) {
			BlockPos s = CityStreets.pavement(level, g.at, 4, 22);
			if (s != null && level.isPositionEntityTicking(s) && level.canSeeSky(s)) {
				v.leapTo(Vec3.atBottomCenterOf(s));
			}
		}
	}

	private boolean squadGone(ServerLevel level, AttackGoal g) {
		for (UUID id : g.squad) {
			if (level.getEntity(id) instanceof Mob m && m.isAlive() && !Arrests.arrested(m)) {
				return false;
			}
		}
		return true;
	}

	private void hostages(ServerLevel level, AttackGoal g) {
		for (int i = 0; i < 4; i++) {
			double a = Math.PI / 2 * i + 0.4;
			BlockPos at = CrimeVillages.groundAt(level, g.at.getX() + (int) Math.round(Math.cos(a) * 1.4), g.at.getZ() + (int) Math.round(Math.sin(a) * 1.4), g.at.getY(), 1);
			Villager v = EntityType.VILLAGER.create(level);
			place(level, v, at == null ? g.at : at);
			int who = Citizens.snatch(level, city, 6000);
			Citizen c = who < 0 ? null : Citizens.byId(level, city, who);
			if (c != null) {
				g.people.add(who);
				v.setCustomName(Component.literal(c.name()));
				v.setVillagerData(v.getVillagerData().setProfession(c.profession()));
			}
			v.addTag(CityAttacks.TAG);
			v.addTag(CrimeAI.VICTIM_TAG);
			v.setPersistenceRequired();
			CityAttacks.HELD.add(v.getUUID());
			CityCrimes.lead(v, true);
			g.things.add(v.getUUID());
			level.addFreshEntity(v);
		}
	}

	private void plant(ServerLevel level, AttackGoal g) {
		List<BlockPos> at = new ArrayList<>();
		for (BlockPos s : g.spots) {
			if (at.size() < config().bombs && at.stream().noneMatch(o -> o.distSqr(s) < 16)) {
				at.add(s);
			}
		}
		for (int i = 0; at.size() < config().bombs && i < 20; i++) {
			BlockPos s = CrimeVillages.spotNear(level, g.at, 3, 12, level.random);
			if (s != null && Math.abs(s.getY() - g.at.getY()) < 3 && at.stream().noneMatch(o -> o.distSqr(s) < 9)) {
				at.add(s);
			}
		}
		for (BlockPos s : at) {
			TimeBombEntity b = CityCrimes.BOMB.create(level);
			b.moveTo(s.getX() + 0.5, s.getY(), s.getZ() + 0.5, level.random.nextInt(4) * 90, 0);
			b.left(g.left);
			level.addFreshEntity(b);
			g.things.add(b.getUUID());
		}
	}

	private List<TimeBombEntity> bombsOf(ServerLevel level, AttackGoal g) {
		return g.things.stream().map(level::getEntity).filter(TimeBombEntity.class::isInstance).map(TimeBombEntity.class::cast).toList();
	}

	/** Are all of them safe? The clock goes by the bombs'. */
	private boolean bombs(ServerLevel level, AttackGoal g) {
		boolean all = true;
		for (TimeBombEntity b : bombsOf(level, g)) {
			if (!b.safe()) {
				all = false;
				g.left = Math.min(g.left, Math.max(0, b.left()));
			} else if (b.defusedBy() != null && b.addTag("counted")) {
				helped.merge(b.defusedBy().getUUID(), 30f, Float::sum);
			}
		}
		return all;
	}

	/** What can be heard of it while it goes on. */
	private void work(ServerLevel level, AttackGoal g) {
		if (g.type == AttackGoal.Type.BANK) {
			sound(level, g.at, g.left % 60 < 20 ? SoundEvents.ANVIL_LAND : SoundEvents.GRINDSTONE_USE, 1.2f, 0.6f);
			level.sendParticles(ParticleTypes.LAVA, g.at.getX() + 0.5, g.at.getY() + 1, g.at.getZ() + 0.5, 3, 0.4, 0.3, 0.4, 0);
		} else if (g.type == AttackGoal.Type.HOSTAGES && g.left % 80 < 20) {
			sound(level, g.at, SoundEvents.VILLAGER_HURT, 1, 1.1f);
		}
	}

	private void stopped(ServerLevel level, AttackGoal g, CityVillain v) {
		g.state = AttackGoal.State.STOPPED;
		pause = 60;
		if (g.type == AttackGoal.Type.HOSTAGES) {
			for (UUID id : g.things) {
				if (level.getEntity(id) instanceof Villager w) {
					CityCrimes.release(id);
					w.removeTag(CrimeAI.VICTIM_TAG);
					w.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 1));
					level.sendParticles(ParticleTypes.HEART, w.getX(), w.getY() + 2, w.getZ(), 5, 0.4, 0.3, 0.4, 0);
					sound(level, w.blockPosition(), SoundEvents.VILLAGER_CELEBRATE, 1.2f, 1);
				}
			}
			g.people.forEach(who -> Citizens.giveBack(level, city, who));
			g.people.clear();
			CityAttacks.freed(level, List.copyOf(g.things));
			g.things.clear();
		} else {
			clear(level, g);
		}
		tell(level, Component.translatable("event.projecthero.attack.goal." + g.type.key() + ".stopped", kind.title()).withStyle(ChatFormatting.GREEN));
		sound(level, g.at, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1, 1.2f);
		if (v != null) {
			sound(level, v.blockPosition(), SoundEvents.RAVAGER_HURT, 2, 0.7f);
		}
	}

	private void carriedOut(ServerLevel level, AttackGoal g, CityVillain v) {
		g.state = AttackGoal.State.DONE;
		pause = 60;
		tell(level, Component.translatable("event.projecthero.attack.goal." + g.type.key() + ".done", kind.title()).withStyle(ChatFormatting.RED));
		switch (g.type) {
			case BOMBS -> {
				for (TimeBombEntity b : bombsOf(level, g)) {
					if (!b.safe()) {
						Vec3 at = b.position().add(0, 0.5, 0);
						b.discard();
						broke(CityBlast.at(level, at, 4.4, 24, v));
					}
				}
			}
			case BANK -> {
				Vec3 at = Vec3.atCenterOf(g.at).add(0, 0.5, 0);
				broke(CityBlast.at(level, at, 3.4, 18, v));
			}
			case HOSTAGES -> {
				for (UUID id : g.things) {
					if (level.getEntity(id) instanceof Villager w) {
						poof(level, w);
					}
				}
				for (int who : g.people) { // a hidden base takes them, if there is one; or they are let go in a day
					if (!Lairs.jail(level, city, who)) {
						Citizens.keep(level, city, who, 24000);
					}
				}
				g.people.clear();
			}
			case RAMPAGE -> {
				BlockPos at = weakSpot(level, Vec3.atCenterOf(g.at), 9, null);
				if (at != null) {
					broke(CityBlast.at(level, Vec3.atCenterOf(at), 5, 20, v));
				}
			}
		}
		clear(level, g);
		if (v != null) {
			v.heal(v.getMaxHealth() * 0.12f);
		}
	}

	/** What is left of one step: its bombs, its hostages. (Its soldiers join the others.) */
	private void clear(ServerLevel level, AttackGoal g) {
		for (UUID id : g.things) {
			CityCrimes.release(id);
			CityAttacks.HELD.remove(id);
			Entity e = level.getEntity(id);
			if (e != null) {
				e.discard();
			}
		}
		g.things.clear();
		for (int who : g.people) {
			Citizens.giveBack(level, city, who);
		}
		g.people.clear();
		g.squad.clear();
	}

	private void showdown(ServerLevel level, CityVillain v) {
		stage(Stage.SHOWDOWN);
		if (v != null) {
			v.mode(CityVillain.Mode.SHOWDOWN);
		}
		say(level, kind.line("last"));
		for (ServerPlayer p : near(level)) {
			CityAttacks.banner(p, Component.translatable("event.projecthero.attack.last.title"), Component.translatable("event.projecthero.attack.last.text", kind.title(), stopped(), goals.size()), 100);
		}
	}

	private void beaten(ServerLevel level) {
		AttackGoal g = goal();
		if (g != null && !g.over()) {
			g.state = AttackGoal.State.STOPPED;
			if (g.type == AttackGoal.Type.HOSTAGES) {
				stopped(level, g, null);
			}
		}
		for (AttackGoal o : goals) {
			if (o.state != AttackGoal.State.DONE) {
				o.state = AttackGoal.State.STOPPED;
			}
		}
		stage(Stage.BEATEN);
		say(level, kind.line("beaten"));
		for (Mob m : liveOwnedMobs(level)) { // the army has seen enough
			if (!m.getUUID().equals(villain)) {
				poof(level, m);
				disown(m.getUUID());
				m.discard();
			}
		}
		if (!told) {
			told = true;
			CityAttacks.over(level, this, true);
		}
	}

	private void leave(ServerLevel level, CityVillain v) {
		stage(Stage.LEAVING);
		say(level, kind.line("won"));
		if (v != null) {
			v.mode(CityVillain.Mode.LEAVE);
		}
		if (!told) {
			told = true;
			CityAttacks.over(level, this, false);
		}
	}

	// ---------------------------------------------------------------- for the villain

	CityVillain villain(ServerLevel level) {
		return villain != null && level.getEntity(villain) instanceof CityVillain v ? v : null;
	}

	/** Around where they stay: the step of the plan that is on, or the middle of the district. */
	Vec3 anchor() {
		AttackGoal g = goal();
		return Vec3.atBottomCenterOf(g == null || g.over() ? center() : g.at);
	}

	/** How much of what hits them counts: every step that was stopped makes it more. */
	float weakness() {
		return (float) (stage == Stage.PLAN ? config().hurtDuringPlan : config().hurtBase + config().hurtPerGoal * stopped());
	}

	/** Before anything is taken off: this is what a player hit them for. */
	void struck(ServerPlayer p, float amount) {
		float a = Math.min(amount, 400);
		helped.merge(p.getUUID(), a, Float::sum);
		AttackGoal g = goal();
		if (g != null && g.type == AttackGoal.Type.RAMPAGE) {
			g.taken += a;
		}
	}

	void helped(UUID who, float amount) {
		helped.merge(who, amount, Float::sum);
	}

	boolean mayBreak() {
		return broken < config().mostBlocks;
	}

	void broke(int n) {
		broken += n;
	}

	int smashEvery() {
		AttackGoal g = goal();
		return g != null && g.type == AttackGoal.Type.RAMPAGE ? 90 : stage == Stage.SHOWDOWN ? 260 : 220;
	}

	/** What they throw at next. */
	BlockPos smashTarget(ServerLevel level, Vec3 eye) {
		AttackGoal g = goal();
		if (g != null && g.type == AttackGoal.Type.RAMPAGE) {
			BlockPos p = weakSpot(level, Vec3.atCenterOf(g.at), 12, eye);
			if (p != null) {
				return p;
			}
		}
		return weakSpot(level, anchor().add(0, 4, 0), 34, eye);
	}

	/** An outer wall of one of the City's own buildings, not too close to a shelter. {@code eye}: in sight from there, if there is one. */
	private BlockPos weakSpot(ServerLevel level, Vec3 around, double reach, Vec3 eye) {
		BlockPos second = null;
		for (int i = 0; i < 220; i++) {
			double a = level.random.nextDouble() * Math.PI * 2;
			double r = Math.sqrt(level.random.nextDouble()) * reach;
			int x = Mth.floor(around.x + Math.cos(a) * r);
			int z = Mth.floor(around.z + Math.sin(a) * r);
			if (!level.isPositionEntityTicking(new BlockPos(x, 0, z))) {
				continue;
			}
			int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
			int low = center().getY() + 3;
			if (top < low + 1) {
				continue; // a street
			}
			BlockPos p = new BlockPos(x, low + level.random.nextInt(Math.max(1, Math.min(18, top - low))), z);
			if (shelters.stream().anyMatch(s -> s.distSqr(p) < 14 * 14) || !CityBlast.ours(level, p)) {
				continue;
			}
			boolean outside = false;
			for (Direction d : Direction.Plane.HORIZONTAL) {
				BlockPos o = p.relative(d);
				outside |= level.getBlockState(o).isAir() && level.canSeeSky(o);
			}
			if (!outside) {
				continue;
			}
			if (eye == null || clear(level, eye.add(0, 2, 0), p)) {
				return p;
			}
			second = p;
		}
		return second;
	}

	private static boolean clear(ServerLevel level, Vec3 eye, BlockPos p) {
		var h = level.clip(new net.minecraft.world.level.ClipContext(eye, Vec3.atCenterOf(p), net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE,
				net.minecraft.world.phys.shapes.CollisionContext.empty()));
		return h.getBlockPos().distManhattan(p) < 4;
	}

	// ---------------------------------------------------------------- who is told what

	List<ServerPlayer> near(ServerLevel level) {
		return level.players().stream().filter(p -> !p.isSpectator() && p.distanceToSqr(center().getX(), p.getY(), center().getZ()) < 150 * 150).toList();
	}

	void say(ServerLevel level, Component line) {
		tell(level, line.copy().withStyle(ChatFormatting.LIGHT_PURPLE));
	}

	// ---------------------------------------------------------------- showing the way (v0.18.11, user)

	@Override
	protected List<ServerPlayer> guided(ServerLevel level) {
		return near(level);
	}

	/** Every bomb, hostage and captor of the step that is on, and always the villain. */
	@Override
	protected void guide(ServerLevel level, Guide g) {
		AttackGoal a = goal();
		boolean on = a != null && a.state == AttackGoal.State.RUNNING;
		if (on) {
			switch (a.type) {
				case BANK -> {
					int left = captors(level, a, g);
					g.mark(SoftMark.at(SoftMark.Icon.PLACE, a.at, Component.translatable("event.projecthero.attack.mark.safe")).beyond(20));
					g.step(Component.translatable("event.projecthero.attack.step.bank", left));
				}
				case HOSTAGES -> {
					for (Villager v : hostagesOf(level, a)) {
						if (!a.untied.contains(v.getUUID())) {
							g.mark(SoftMark.on(SoftMark.Icon.CAPTIVE, v, Component.translatable("event.projecthero.attack.mark.hostage")));
						}
					}
					int left = captors(level, a, g);
					g.step(Component.translatable("event.projecthero.attack.step.hostages", a.untied.size(), hostagesOf(level, a).size(), left));
				}
				case BOMBS -> {
					List<TimeBombEntity> all = bombsOf(level, a);
					int done = 0;
					for (TimeBombEntity b : all) {
						if (b.safe()) {
							done++;
						} else {
							g.on(SoftMark.Icon.BOMB, b, Component.translatable("event.projecthero.crime.mark.bomb"));
						}
					}
					g.step(Component.translatable("event.projecthero.attack.step.bombs", done, all.size(), CrimeConfig.city().defuseSeconds));
				}
				case RAMPAGE -> g.step(Component.translatable("event.projecthero.attack.step.rampage", kind.title(), (int) Math.min(100, Math.round(a.taken * 100 / Math.max(1, a.need)))));
			}
		} else if (stage == Stage.ARRIVAL || stage == Stage.PLAN) {
			g.step(Component.translatable("event.projecthero.attack.step.wait", kind.title()));
		} else if (stage == Stage.SHOWDOWN) {
			g.step(Component.translatable("event.projecthero.attack.step.last", kind.title()));
		}
		CityVillain v = villain(level);
		if (v != null && v.isAlive() && stage != Stage.BEATEN && stage != Stage.LEAVING) {
			g.on(SoftMark.Icon.VILLAIN, v, kind.title());
		}
	}

	/** Marks those of the step's squad who are still up; how many. */
	private static int captors(ServerLevel level, AttackGoal a, Guide g) {
		int n = 0;
		for (UUID id : a.squad) {
			if (level.getEntity(id) instanceof Mob m && m.isAlive() && !Arrests.arrested(m)) {
				g.on(SoftMark.Icon.CROOK, m, m.getDisplayName());
				n++;
			}
		}
		return n;
	}

	private static List<Villager> hostagesOf(ServerLevel level, AttackGoal a) {
		return a.things.stream().map(level::getEntity).filter(Villager.class::isInstance).map(Villager.class::cast).filter(Villager::isAlive).toList();
	}

	/** Seconds of holding use to cut a hostage loose. */
	public static final float UNTIE_SECONDS = 1.5f;

	/** A player holds use on somebody: a hostage of this step is cut loose after {@link #UNTIE_SECONDS}. False if it is none. */
	boolean untie(ServerLevel level, ServerPlayer p, Villager v) {
		AttackGoal a = goal();
		if (a == null || a.type != AttackGoal.Type.HOSTAGES || a.state != AttackGoal.State.RUNNING || !a.things.contains(v.getUUID())) {
			return false;
		}
		if (a.untied.contains(v.getUUID())) {
			return true;
		}
		long now = level.getGameTime();
		float[] cut = a.cutting.computeIfAbsent(v.getUUID(), k -> new float[1]);
		long last = a.lastCut.getOrDefault(v.getUUID(), Long.MIN_VALUE / 2);
		if (now == last) {
			return true;
		}
		if (now - last > 12) {
			cut[0] = 0; // let go: from the start
		}
		a.lastCut.put(v.getUUID(), now);
		cut[0] += Math.min(6, now - last) / (UNTIE_SECONDS * 20);
		int bars = Math.round(Math.min(1, cut[0]) * 12);
		p.displayClientMessage(Component.translatable("event.projecthero.attack.untying").append(" ").append(Component.literal("|".repeat(bars)).withStyle(ChatFormatting.GREEN))
				.append(Component.literal("|".repeat(12 - bars)).withStyle(ChatFormatting.DARK_GRAY)), true);
		if (cut[0] < 1) {
			if (now % 3 == 0) {
				sound(level, v.blockPosition(), SoundEvents.SHEEP_SHEAR, 0.4f, 1.4f);
			}
			return true;
		}
		a.untied.add(v.getUUID());
		helped.merge(p.getUUID(), 20f, Float::sum);
		level.sendParticles(ParticleTypes.HEART, v.getX(), v.getY() + 2, v.getZ(), 5, 0.4, 0.3, 0.4, 0);
		sound(level, v.blockPosition(), SoundEvents.LEASH_KNOT_BREAK, 1, 1);
		sound(level, v.blockPosition(), SoundEvents.VILLAGER_YES, 1, 1);
		return true;
	}

	private void tell(ServerLevel level, Component c) {
		near(level).forEach(p -> p.sendSystemMessage(c));
	}

	private static void sound(ServerLevel level, BlockPos at, SoundEvent s, float volume, float pitch) {
		level.playSound(null, at, s, SoundSource.HOSTILE, volume, pitch);
	}

	private void show(ServerLevel level) {
		if (bar == null) {
			bar = new EventBossBar(id(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS, false);
		}
		AttackGoal g = goal();
		Component name;
		float fill;
		if (g != null && !g.over() && pause <= 0) {
			Component what = switch (g.type) {
				case RAMPAGE -> Component.translatable("event.projecthero.attack.goal.rampage.bar", (int) Math.min(100, Math.round(g.taken * 100 / Math.max(1, g.need))));
				case BOMBS -> Component.translatable("event.projecthero.attack.goal.bombs.bar", bombsOf(level, g).stream().filter(b -> !b.safe()).count());
				default -> Component.translatable("event.projecthero.attack.goal." + g.type.key() + ".bar", g.squad.stream().filter(u -> level.getEntity(u) instanceof Mob m && m.isAlive() && !Arrests.arrested(m)).count());
			};
			name = Component.translatable("event.projecthero.attack.bar.plan", current + 1, goals.size(), what, g.left / 20);
			fill = g.left / (float) Math.max(1, g.total);
		} else if (stage == Stage.SHOWDOWN) {
			int left = Math.max(0, config().showdownSeconds - ticks / 20);
			name = Component.translatable("event.projecthero.attack.bar.last", kind.title(), left / 60, String.format(java.util.Locale.ROOT, "%02d", left % 60));
			fill = left / (float) Math.max(1, config().showdownSeconds);
		} else {
			bar.clear(level);
			bar = null;
			return;
		}
		bar.update(level, center(), 130, name.copy().withStyle(ChatFormatting.RED), fill);
	}

	/** Everybody who did something for it, who did the most first. */
	List<UUID> heroes() {
		return helped.entrySet().stream().sorted(Map.Entry.<UUID, Float>comparingByValue(Comparator.reverseOrder())).map(Map.Entry::getKey).toList();
	}

}
