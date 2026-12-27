package com.projecthero.mod.crime;

import java.util.UUID;
import java.util.function.Function;

/** v0.16.2: the kinds of street crime. Each is its own world-event type ({@code crime_<id>}). */
public enum CrimeType {
	MUGGING("mugging", MuggingCrime::new),
	BREAK_IN("break_in", BreakInCrime::new),
	GETAWAY("getaway", GetawayCrime::new),
	ARSON("arson", ArsonCrime::new),
	// v0.18.11 City v2 part 6: only in a City
	BANK_ROBBERY("bank_robbery", com.projecthero.mod.city.crime.RobberyCrime::bank, true),
	SHOP_ROBBERY("shop_robbery", com.projecthero.mod.city.crime.RobberyCrime::shop, true),
	KIDNAPPING("kidnapping", com.projecthero.mod.city.crime.KidnappingCrime::new, true),
	CAR_CHASE("car_chase", com.projecthero.mod.city.crime.CarChaseCrime::new, true),
	GANG_FIGHT("gang_fight", com.projecthero.mod.city.crime.GangFightCrime::new, true),
	SABOTAGE("sabotage", com.projecthero.mod.city.crime.SabotageCrime::new, true),
	TRAIN_HEIST("train_heist", com.projecthero.mod.city.crime.RobberyCrime::train, true);

	private final String id;
	private final Function<UUID, CrimeEvent> factory;

	private final boolean city;

	CrimeType(String id, Function<UUID, CrimeEvent> factory) {
		this(id, factory, false);
	}

	CrimeType(String id, Function<UUID, CrimeEvent> factory, boolean city) {
		this.id = id;
		this.factory = factory;
		this.city = city;
	}

	/** v0.18.11: happens in Cities only. */
	public boolean cityOnly() {
		return city;
	}

	/** The command / lang id: {@code mugging}, {@code break_in}, ... */
	public String id() {
		return id;
	}

	/** The world-event type id saved with the event. */
	public String typeId() {
		return "crime_" + id;
	}

	public String nameKey() {
		return "event.projecthero.crime." + id;
	}

	public CrimeEvent create(UUID uuid) {
		return factory.apply(uuid);
	}

	/** Natural-trigger weight from the config. */
	public int weight() {
		CrimeConfig.Trigger t = CrimeConfig.trigger();
		return Math.max(0, switch (this) {
			case MUGGING -> t.weightMugging;
			case BREAK_IN -> t.weightBreakIn;
			case GETAWAY -> t.weightGetaway;
			case ARSON -> t.weightArson;
			case BANK_ROBBERY -> t.weightBankRobbery;
			case SHOP_ROBBERY -> t.weightShopRobbery;
			case KIDNAPPING -> t.weightKidnapping;
			case CAR_CHASE -> t.weightCarChase;
			case GANG_FIGHT -> t.weightGangFight;
			case SABOTAGE -> t.weightSabotage;
			case TRAIN_HEIST -> t.weightTrainHeist;
		});
	}

	public static CrimeType byId(String id) {
		for (CrimeType t : values()) {
			if (t.id.equals(id)) {
				return t;
			}
		}
		return null;
	}
}
