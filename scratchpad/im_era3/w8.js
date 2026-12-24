const P='com.projecthero.mod.ironman.ability.',S='src/main/java/com/projecthero/mod/ironman/entity/IronManSentryEntity.java';
module.exports=[[S,`				if (distanceTo(t) > 10.0 || !canSee(level, t)) {
					Vec3 off = Vec3.directionFromRotation(0f, command.slot() * 120f).scale(3.0);
					flyTowards(t.position().add(off.x, 2.5, off.z), 1.1);
				} else if (flying) {
					Vec3 ground = ${P}EraOneMk34Access.groundAt(owner, position().add(0, 0.5, 0));
					if (getY() - ground.y < 6.0 && t.getY() - ground.y < 6.0) {
						settle(ground, t.position());
					} else {
						swim(position(), null); // it fights a flier in the air
					}
				} else {
					walk(Vec3.ZERO);
				}`,`				boolean sees = canSee(level, t);
				if (sees && !flying && distanceTo(t) <= 11.0) {
					walk(Vec3.ZERO); // near enough: it stands and fires
				} else if (!sees && distanceTo(t) <= 11.0) {
					flyTowards(t.position().add(0, 3.5, 0), 0.8); // up and over what hides it
				} else {
					Vec3 stand = ${P}era1.EraThreeLegion.standoff(chief, t, command.slot());
					Vec3 ground = ${P}EraOneMk34Access.groundAt(owner, stand.add(0, 1.0, 0));
					if (t.getY() - ground.y > 6.0) {
						flyTowards(stand, 1.2); // it fights a flier in the air
					} else {
						goTo(ground, t.position());
					}
				}`],
['src/main/java/com/projecthero/mod/ironman/ability/era1/EraThreeLegion.java','	/** The place behind their commander',`	/** Where suit {@code slot} fights {@code t} from: seven blocks off it on the commander's side, the three fanned out. */
	public static Vec3 standoff(Entity chief, LivingEntity t, int slot) {
		Vec3 d = chief.position().subtract(t.position()).multiply(1, 0, 1);
		d = d.lengthSqr() < 1.0e-4 ? new Vec3(0, 0, 1) : d.normalize();
		return t.position().add(d.yRot((float) Math.toRadians(slot == 0 ? 0 : slot == 1 ? 40 : -40)).scale(7.0));
	}

	/** The place behind their commander`]];
