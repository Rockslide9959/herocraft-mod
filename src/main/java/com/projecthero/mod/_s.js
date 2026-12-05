module.exports=[{file:'stand/item/StandArrowItem.java',edits:[[`		if (Stands.isStandUser(player) || com.projecthero.mod.hero.UniquePowers.refuse(player, Stands.KEY)) {
			return false;
		}
		player.hurt(player.damageSources().generic(), STAB_DAMAGE);
		if (!player.isAlive()) {
			return false;
		}
		var pool = StandType.pool();
		StandType type = pool.get(player.getRandom().nextInt(pool.size()));`,`		if (Stands.isStandUser(player)) {
			return false;
		}
		// v0.18.2: the pool is Star Platinum, The World, Tusk and Mandom -- minus any another player holds (unique-powers rule)
		var pool = new java.util.ArrayList<StandType>();
		for (StandType t : StandType.pool()) {
			if (com.projecthero.mod.hero.UniquePowers.blockingHolder(player, Stands.keyFor(t)) == null) {
				pool.add(t);
			}
		}
		if (pool.isEmpty()) {
			com.projecthero.mod.hero.UniquePowers.refuse(player, Stands.KEY);
			return false;
		}
		player.hurt(player.damageSources().generic(), STAB_DAMAGE);
		if (!player.isAlive()) {
			return false;
		}
		StandType type = pool.get(player.getRandom().nextInt(pool.size()));`]]}];
