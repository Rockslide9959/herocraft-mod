package com.projecthero.mod.ironman;

import com.projecthero.mod.network.IronManPosePayload;

import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.server.level.ServerPlayer;

/**
 * v0.14.26: the server side of the Iron Man attack animations -- each ability tells every client watching which pose to
 * play and for how long ({@link IronManPosePayload}). One-shot attacks call {@link #play}; held ones (charging a
 * repulsor, the shield, the Unibeam, the flamethrower, the wrist laser) call {@link #hold} every tick and it re-sends a
 * short window every few ticks, so the pose drops the moment the ability stops.
 */
public final class IronManAbilityFx {
	public static final int REPULSOR = 1;
	public static final int CHARGED = 2;
	public static final int CHARGING = 3;
	public static final int BARRIER = 4;
	public static final int UNIBEAM = 5;
	public static final int FLAME = 6;
	public static final int LASER = 7;
	public static final int PUNCH = 8;
	public static final int FLARE = 9;
	public static final int MISSILES = 10;
	public static final int ROCKET = 11;
	/** v0.17.7 (user): {@link #REPULSOR} fired from the LEFT palm (hands alternate per shot, ability.RepulsorArm). */
	public static final int REPULSOR_LEFT = 12;
	/** v0.14.27 (agent C): the Shift+R repulsor dash ({@code IronManDash}). */
	public static final int DASH = 20;
	/** v0.14.27 (agent C): the sonic clap ({@code IronManSonicClap}). */
	public static final int SONIC_CLAP = 21;
	/** v0.14.27 (agent D): Mark III shoulder miniguns -- numbered high to stay clear of other new poses. */
	public static final int MINIGUN = 22;
	/** v0.15.11: the Mark 1 Shift+R ground pound ({@code IronManGroundPound}) -- fists overhead, then slammed down. */
	public static final int GROUND_POUND = 60;
	// v0.16.1 comic kit poses (IronManAbilityPose): numbered 80+ to stay clear of every other pose id
	/** Both palms thrown forward and wide (magnets, pressor, tractor, gravity tether). */
	public static final int COMIC_MAGNET = 80;
	/** A crouch then both arms flung down and back (rocket hop, booster launch, rocket skates). */
	public static final int COMIC_LAUNCH = 81;
	/** Arms spread wide, body level (glide). */
	public static final int COMIC_GLIDE = 82;
	/** A full-turn spin with one leg out (skate spin-kick). */
	public static final int COMIC_SPIN = 83;
	/** Both forearms crossed in front of the face (Hydraulic Brace, cloak). */
	public static final int COMIC_GUARD = 84;
	/** Both hands out in front at chest height, holding something (grab, tractor hold). */
	public static final int COMIC_GRAB = 85;
	/** A big overhead throw with the right arm (grab and throw, depth charge, oil slick). */
	public static final int COMIC_THROW = 86;
	/** The right arm raised straight up at the sky (orbital strike, replacement pod). */
	public static final int COMIC_SKY = 87;
	/** Head and arms tucked down, diving (meteor dive). */
	public static final int COMIC_DIVE = 88;
	/** Knee lifted high, then a stomp (earthquake stomp, pressure crush). */
	public static final int COMIC_STOMP = 89;
	/** Alternating hammer fists (grab and pound, punch combo). */
	public static final int COMIC_POUND = 90;
	/** Arms out to the sides, chest thrust out (lamp flash, floodlight, solar flare, overload burst, sonar pulse). */
	public static final int COMIC_FLARE = 91;
	// v0.16.7 (user) Era II C rework: the new attacks' poses
	/** Right arm locked out on the aim, the left hand clamped round the right wrist to steady it (Mk VI Wrist Laser). */
	public static final int COMIC_LASER = 92;
	/** A low lunge, then a full body spin with both arms flung out level, the blades leading (Mk VII Blade Whirl). */
	public static final int COMIC_BLADE_WHIRL = 93;
	/** The right hand cupped high over the shoulder, then an overhand pitch, the left arm pointing (Mk VIII Singularity). */
	public static final int COMIC_SINGULARITY = 94;
	/** Both forearms snapped up in front, fists clenched, then flicked out to the sides as the blades slide out (Mk VII). */
	public static final int COMIC_BLADE_DEPLOY = 95;
	// v0.16.7 (user) Era II stage 3: the Mk IX Inferno's own poses (client IronManAbilityPose / IronManAbilityVisuals)
	/** Right palm thrust out with a hard recoil, the left hand braced back (Fire Blast). */
	public static final int MK9_FIRE_BLAST = 120;
	/** A wind-up, then a rising straight with a body twist; a burst of heat at the fist (Magma Fist). */
	public static final int MK9_MAGMA_FIST = 121;
	/** Both fists raised overhead, then slammed into the ground, hunched (Eruption); an expanding ground ring. */
	public static final int MK9_ERUPTION = 122;
	/** An underarm lob (Magma Bomb). */
	public static final int MK9_LOB = 123;
	/**
	 * Crouch in, then the arms and chest flung open (Heat Dump); expanding nova rings. The nova radius rides in the pose
	 * length: {@code ticks = MK9_HEAT_DUMP_BASE_TICKS + round(radius)}.
	 */
	public static final int MK9_HEAT_DUMP = 124;
	public static final int MK9_HEAT_DUMP_BASE_TICKS = 14;
	/** Arms spread low, palms down, drawing the heat in (Thermal Siphon). */
	public static final int MK9_SIPHON = 125;
	/** v0.16.7 (user): the right arm cocked high behind, then whipped across the body (Molten Lash). */
	public static final int MK9_LASH = 126;
	// v0.16.1: the Hulkbuster body's clips (client IronManHulkbusterAnimatable plays them while the full Mark 8 is worn);
	// numbered 100+ (the body never uses the humanoid poses)
	// v0.17.7 (user-approved Hulkbuster moveset, EraTwoHulkbusterMoves): the Hulkbuster body clips (client
	// IronManHulkbusterAnimatable plays them while the full Mark 8 is worn); 360+ (the old comic-kit 100-111 are gone).
	/** R Palm Repulsor from the right palm (palm_blast_r). */
	public static final int HBM_PALM_R = 360;
	/** R Palm Repulsor from the left palm (palm_blast_l). */
	public static final int HBM_PALM_L = 361;
	/** Shift+R held: both palms forward, charging (palm_cannon_charge, held). */
	public static final int HBM_CANNON_CHARGE = 362;
	/** Shift+R: the Palm Cannon blast and its recoil (palm_cannon_fire). */
	public static final int HBM_CANNON_FIRE = 363;
	/** G Hammer Combo: right jab (combo_jab_r). */
	public static final int HBM_JAB_R = 364;
	/** G Hammer Combo: left jab (combo_jab_l). */
	public static final int HBM_JAB_L = 365;
	/** G Hammer Combo: the overhead hammer-fist (combo_hammer). */
	public static final int HBM_HAMMER = 366;
	/** Shift+G: reach, the hand closes, the mob up by the shoulder (grab_seize, held). */
	public static final int HBM_GRAB = 367;
	/** Shift+G: holding the mob (grab_hold, loop). */
	public static final int HBM_GRAB_HOLD = 368;
	/** G while holding: the shoulder pound into the ground (grab_pound). */
	public static final int HBM_POUND = 369;
	/** G held while holding: the throw wind-up (throw_windup, held). */
	public static final int HBM_THROW_WINDUP = 370;
	/** G released: the throw (grab_throw). */
	public static final int HBM_THROW = 371;
	/** Z Ground Pound: both fists into the ground, the crouch and rise (ground_pound). */
	public static final int HBM_GROUND_POUND = 372;
	/** Shift+Z Missile Swarm: the shoulder pods open (missile_swarm). */
	public static final int HBM_MISSILES = 373;
	/** X Thruster Charge: the shoulder-first ram (thruster_charge, held). */
	public static final int HBM_CHARGE = 374;
	/** Shift+X: rocketing up (thruster_rise, held). */
	public static final int HBM_SLAM_RISE = 375;
	/** Shift+X: crashing down at the aim (thruster_dive, held). */
	public static final int HBM_SLAM_DIVE = 376;
	/** Ground Pound / Thruster Slam landing: the crouch and the rise (slam_land). */
	public static final int HBM_SLAM_LAND = 377;
	/** a part blowing off: the jolt (part_eject). */
	public static final int HBM_EJECT = 378;
	/** a replacement part docking (part_dock). */
	public static final int HBM_DOCK = 379;
	/** Shift+V Hydraulic Brace: arms crossed, feet planted (hydraulic_brace, held). */
	public static final int HBM_BRACE = 380;
	/** C tap Chest Mega-Beam: the plates open, the sweep (mega_beam). */
	public static final int HBM_MEGA_BEAM = 381;
	/** hold C: the Reactor Overload charge (overload_charge, held). */
	public static final int HBM_OVERLOAD = 382;
	public static final int HBM_LAST = 382;

	/** v0.18.11 Mk XV Hulkbuster V2 ({@code HulkbusterPose}): Piledriver, Wrecking Ball, Freight Train, Fault Line (up, then the stomp), Broadside. */
	public static final int HB2_PILE = 383, HB2_BALL = 384, HB2_TRAIN = 385, HB2_FAULT_LEAP = 386, HB2_FAULT_STOMP = 387, HB2_BROADSIDE = 388;
	/** ... and its own weapons: Jackhammer Arm, Containment Cage, Veronica Drop. */
	public static final int HB2_JACK = 389, HB2_CAGE = 390, HB2_DROP = 391;

	public static boolean isHulkbusterTwoPose(int anim) {
		return anim >= HB2_PILE && anim <= HB2_DROP;
	}
	/** Clip lengths (ticks) the server plays them for. */
	public static final int HBM_PALM_TICKS = 12, HBM_CANNON_FIRE_TICKS = 16, HBM_JAB_TICKS = 14, HBM_HAMMER_TICKS = 24,
			HBM_POUND_TICKS = 16, HBM_THROW_TICKS = 14, HBM_GROUND_POUND_TICKS = 30, HBM_MISSILES_TICKS = 40, HBM_SLAM_LAND_TICKS = 28,
			HBM_EJECT_TICKS = 16, HBM_DOCK_TICKS = 30, HBM_MEGA_BEAM_TICKS = 90;
	/** v0.16.7 (user): the heavy three-point superhero landing after a hard flight landing / big fall ({@code HulkbusterLanding}). */
	public static final int HB_LAND_HEAVY = 112;
	/** v0.16.7 (user): the light touchdown (a gentle hover landing) -- the knees soak it up. */
	public static final int HB_LAND_LIGHT = 113;
	/**
	 * v0.16.7 (user): a long fall landed in any (non-Hulkbuster) Iron Man suit -- the three-point landing pose on the player
	 * model. Ids {@code IM_LAND_BASE + 0..10}: the fall's intensity in tenths (light touchdown .. full slam).
	 */
	public static final int IM_LAND_BASE = 130;
	public static final int IM_LAND_MAX = IM_LAND_BASE + 10;
	/** Ticks the fall landing pose runs (the flight landing's {@code IronManFlightLook.LANDING_END}). */
	public static final int IM_LAND_TICKS = 19;

	// v0.17.7 (user) Mk I Cave-Forged moveset: its own poses (client IronManAbilityPose / IronManAbilityVisuals / IronManMk1FirstPerson);
	// numbered 141+ (130..140 are the fall landings)
	/** Held: both fists locked together high over the head, the body arched back, trembling (the Gauntlet Smash wind-up). */
	public static final int MK1_SMASH_WINDUP = 141;
	/** Both fists hammered down from overhead into the ground in front, hunched over, knees bent (Gauntlet Smash). */
	public static final int MK1_GAUNTLET_SMASH = 142;
	/** The right forearm raised on the aim, the left hand bracing under it, a hard kick back (Arm Rocket). */
	public static final int MK1_ARM_ROCKET = 143;
	/** Both palms punched out together on the aim, then a big recoil that rocks the body back (Scrap Shotgun). */
	public static final int MK1_SCRAP_SHOTGUN = 144;
	/** Curled in, arms crossed low, then flung open wide and down, chest out -- the reactor vents (Fire Nova). */
	public static final int MK1_FIRE_NOVA = 145;
	/** Held: a low wide stance, both forearms crossed in front of the face, hunched behind them (Iron Shell). */
	public static final int MK1_IRON_SHELL = 146;
	/** v0.17.7 (user): crouched, the right hand setting the scrap mine down ahead, the left arm out for balance (Scrap Mine; was Scrap Repair). */
	public static final int MK1_SCRAP_MINE = 147;
	/** Held: the right hand pressed to the chest reactor, the left arm out and back, head tipped back (Reactor Overload charge). */
	public static final int MK1_OVERLOAD_CHARGE = 148;
	/** Ticks the Mk I one-shot poses run. */
	public static final int MK1_SMASH_TICKS = 16;
	public static final int MK1_ROCKET_TICKS = 12;
	public static final int MK1_SHOTGUN_TICKS = 12;
	public static final int MK1_NOVA_TICKS = 18;
	public static final int MK1_MINE_TICKS = 14;
	public static final int MK1_REPAIR_TICKS = 24;
	// v0.17.7 (user) Mk II Golden Avenger moveset: its own poses (client IronManMk2Pose / IronManMk2FirstPerson), numbered 160+
	// to stay clear of the Mk I's range
	/** Held: the right palm out on the aim, the left hand clamped round the wrist, crouched in, trembling (Charged Repulsor). */
	public static final int MK2_CHARGING = 160;
	/** Both palms punched out together on the aim, a big recoil (the Charged Repulsor going off). */
	public static final int MK2_CHARGED_BLAST = 161;
	/** Low and tucked, the right shoulder leading, arms swept back (Skate Charge). */
	public static final int MK2_SKATE_CHARGE = 162;
	/** A deep crouch, then arms flung down and back as the boots fire (Boot Jets). */
	public static final int MK2_BOOT_JETS = 163;
	/** Arms out wide and a little back, legs together, leaning into the drift (the Boot Jets' glide). */
	public static final int MK2_GLIDE = 164;
	/** Chest thrust out, shoulders back, the right hand flicking the lamp on at the reactor (Chest Searchlight). */
	public static final int MK2_SEARCHLIGHT = 165;
	/** Both hands at the reactor, then swept out to the sides (Image Reproducer). */
	public static final int MK2_IMAGE_REPRODUCER = 166;
	/** Forearms crossed in front, then flung out wide, palms out (Reverse Magnetism). */
	public static final int MK2_REVERSE_MAGNET = 167;
	/** Diving straight down: fists locked together overhead, legs together (the Ground Pound from the air). */
	public static final int MK2_POUND_DIVE = 168;
	/** The landing: one knee down, the right fist driven into the ground, the left arm out (the Ground Pound slam). */
	public static final int MK2_POUND_SLAM = 169;
	/** Held: the right hand pressed to the reactor, the left arm out and back (the C hold, Reactor Overload). */
	public static final int MK2_OVERLOAD_CHARGE = 170;
	/** A quick heel click, one knee up then the other (the Jet Skates folding out). */
	public static final int MK2_SKATES_TOGGLE = 171;
	/** v0.17.7 round 2 (user) held: Shift+X held toward the skates toggle -- crouched, one hand reaching to the boot. */
	public static final int MK2_SKATES_HOLD = 172;
	/** v0.17.7 round 2 (user) held: on the Magnetic Swing's tether -- the right arm up at the anchor, legs swung together. */
	public static final int MK2_SWING = 173;
	/** v0.17.7 round 2 (user): letting go of the tether -- knees tucked, arms in, then opening out. */
	public static final int MK2_SWING_RELEASE = 174;
	public static final int MK2_SWING_RELEASE_TICKS = 12;
	public static final int MK2_BLAST_TICKS = 12;
	public static final int MK2_SKATE_CHARGE_TICKS = 12;
	public static final int MK2_BOOT_JETS_TICKS = 12;
	public static final int MK2_IMAGE_TICKS = 16;
	public static final int MK2_REVERSE_TICKS = 14;
	public static final int MK2_SLAM_TICKS = 16;
	public static final int MK2_TOGGLE_TICKS = 10;

	/** v0.17.7 (user): is {@code anim} one of the Mk II moveset poses ({@link #MK2_CHARGING}..{@link #MK2_SWING_RELEASE})? */
	public static boolean isMkTwoPose(int anim) {
		return anim >= MK2_CHARGING && anim <= MK2_SWING_RELEASE;
	}

	// v0.17.7 (user) the Mk III Classic moveset (client IronManMk3Pose / IronManMk3FirstPerson / IronManMk3Visuals), 180+
	/** Repulsor Ray: the right palm snapped out on the aim. */
	public static final int MK3_REPULSOR = 180;
	/** Repulsor Barrage (held): both palms out, firing in turn. */
	public static final int MK3_BARRAGE = 181;
	/** Servo Punch: a short wind-up and a straight right. */
	public static final int MK3_SERVO_PUNCH = 182;
	/** Servo Punch in the air: the whole body behind the fist, flying into the target. */
	public static final int MK3_FLYING_PUNCH = 183;
	/** Dive Strike (held while diving): fist down, legs together. */
	public static final int MK3_DIVE = 184;
	/** Dive Strike impact: one-knee landing, the fist on the ground. */
	public static final int MK3_DIVE_SLAM = 185;
	/** Oil Slick (held, round 3): the right palm aimed down ahead spraying, the left arm out for balance, knees bent. */
	public static final int MK3_OIL_SLICK = 186;
	/** Unibeam (held, round 3; was the Radar Pulse): chest thrust out, arms swept back and down, head up. */
	public static final int MK3_UNIBEAM = 187;
	/** Jet Boost: arms locked down and back, body leaning into it. */
	public static final int MK3_JET_BOOST = 188;
	/** Hover Strike's hover (held, round 3; was the Hover Lock): palms down at the hips, legs together, rising. */
	public static final int MK3_HOVER_STRIKE = 189;
	/** Magnetic Pull (round 3; was the Grapple): both palms thrown out on the aim, then hauled back to the chest. */
	public static final int MK3_MAGNETIC_PULL = 190;
	/** Power Tap (held): both palms down to the ground / out, drawing the arcs in. */
	public static final int MK3_POWER_TAP = 191;
	/** Turbo Ram: right shoulder first, head tucked, arms back. */
	public static final int MK3_TURBO_RAM = 192;
	/** Reactor Overload charge (held C): the right hand on the chest reactor. */
	public static final int MK3_OVERLOAD_CHARGE = 193;
	/** Attache Fold / unfold (held): the case in the right hand, the left hand on the latches. */
	public static final int MK3_ATTACHE = 194;
	/** v0.17.7 (user): {@link #MK3_REPULSOR} fired from the LEFT palm (ability.RepulsorArm). */
	public static final int MK3_REPULSOR_LEFT = 195;
	public static final int MK3_SHOT_TICKS = 10;
	public static final int MK3_PUNCH_TICKS = 10;
	public static final int MK3_SLAM_TICKS = 16;
	public static final int MK3_OIL_TICKS = 12;
	public static final int MK3_UNIBEAM_POSE_TICKS = 8;
	public static final int MK3_BOOST_TICKS = 12;
	public static final int MK3_PULL_TICKS = 14;
	public static final int MK3_RAM_TICKS = 14;
	public static final int MK3_FOLD_TICKS = 20;

	/** v0.17.7 (user): is {@code anim} one of the Mk III moveset poses ({@link #MK3_REPULSOR}..{@link #MK3_ATTACHE})? */
	public static boolean isMkThreePose(int anim) {
		return anim >= MK3_REPULSOR && anim <= MK3_REPULSOR_LEFT; // v0.17.7: the left-hand Repulsor Ray is the last one
	}

	// v0.17.7 (user) the Mk IV Hydro moveset (client IronManMk4Pose / IronManMk4FirstPerson / IronManMk4Visuals), 200+
	/** Repulsor Blast (air): the right palm thrust out flat on the aim, a short shove-recoil. */
	public static final int MK4_AIR_BLAST = 200;
	/** The same from the LEFT palm (ability.RepulsorArm). */
	public static final int MK4_AIR_BLAST_LEFT = 201;
	/** Pressure Cannon charge (held): both palms cupped together at the hip, drawing air in, crouched. */
	public static final int MK4_CANNON_CHARGE = 202;
	/** Pressure Cannon: both palms driven out together on the aim, a heavy recoil back onto the rear foot. */
	public static final int MK4_CANNON_BLAST = 203;
	/** Underwater Missile (round 2, was Eel Lash): the right forearm raised level on the aim, the launcher kicking the arm back. */
	public static final int MK4_MISSILE = 204;
	/** Whirlpool (round 2, was Eel Discharge): the right palm down and out, circling, the left arm sweeping round with it. */
	public static final int MK4_WHIRLPOOL = 205;
	/** Harpoon: the right forearm snapped up level on the aim, the left hand under it, a kick. */
	public static final int MK4_HARPOON = 206;
	/** Harpoon reel (held): both fists hauling the cable in hand over hand. */
	public static final int MK4_HARPOON_REEL = 207;
	/** Abyssal Crush charge (held): fists drawn up to the chest, knees bending, rising on the toes. */
	public static final int MK4_CRUSH_CHARGE = 208;
	/** Abyssal Crush: both fists hammered down to the ground in a deep crouch. */
	public static final int MK4_CRUSH_SLAM = 209;
	/** Hydro Jets: arms swept back and down, palms jetting, leaning into the burst. */
	public static final int MK4_HYDRO_JETS = 210;
	/** Depth Dive (held): both arms locked forward together over the head, legs together, a torpedo. */
	public static final int MK4_DEPTH_DIVE = 211;
	/** Depth Dive impact: a one-knee landing, both fists on the ground. */
	public static final int MK4_DIVE_SLAM = 212;
	/** Ink Screen: the left forearm across the face, the right palm venting the ink out low. */
	public static final int MK4_INK = 213;
	/** Tractor Beam (held): the right palm locked out on the target, the left hand on the right wrist. */
	public static final int MK4_TRACTOR = 214;
	/** Sonar Ping: two fingers to the side of the dome, the left palm out flat, a sweep. */
	public static final int MK4_SONAR = 215;
	/** Reactor Overload charge (held C): the right hand on the chest reactor. */
	public static final int MK4_OVERLOAD_CHARGE = 216;
	/** v0.17.7 (user) round 3, the Mk IV eject: both hands up to the glass dome, pushing it up and back off the helmet (EraOneEject). */
	public static final int MK4_DOME_OFF = 230;
	/** v0.17.7 (user) round 3, back in the Mk IV: both hands reaching back over the head, drawing the dome over and down. */
	public static final int MK4_DOME_ON = 231;
	public static final int MK4_SHOT_TICKS = 10;
	public static final int MK4_BLAST_TICKS = 14;
	public static final int MK4_MISSILE_TICKS = 12;
	public static final int MK4_WHIRLPOOL_TICKS = 18;
	public static final int MK4_HARPOON_TICKS = 10;
	public static final int MK4_CRUSH_TICKS = 18;
	public static final int MK4_JETS_TICKS = 12;
	public static final int MK4_SLAM_TICKS = 16;
	public static final int MK4_INK_TICKS = 16;
	public static final int MK4_SONAR_TICKS = 16;

	/** v0.17.7 (user): is {@code anim} one of the Mk IV moveset poses ({@link #MK4_AIR_BLAST}..{@link #MK4_OVERLOAD_CHARGE})? */
	public static boolean isMkFourPose(int anim) {
		return anim >= MK4_AIR_BLAST && anim <= MK4_OVERLOAD_CHARGE
				|| anim == MK4_DOME_OFF || anim == MK4_DOME_ON; // v0.17.7 round 3: the dome off / on
	}

	// v0.17.7 (user) Mk V Stealth moveset (ability.era1.EraOneMk5Moves): quiet, low, close -- client IronManMk5Pose /
	// IronManMk5Visuals / IronManMk5FirstPerson. Ids 240+ (well clear of the other suits' blocks).
	/** R Air Repulsor: a quick open-palm puff from the right hand (the left: {@link #MK5_AIR_REPULSOR_LEFT}). */
	public static final int MK5_AIR_REPULSOR = 240;
	public static final int MK5_AIR_REPULSOR_LEFT = 241;
	/** Shift+R Repulsor Blast: a full palm snap with a kick (the left: {@link #MK5_BLAST_LEFT}). */
	public static final int MK5_BLAST = 242;
	public static final int MK5_BLAST_LEFT = 243;
	/** G Silent Takedown: the left hand reaching, the right a downward chop to the neck. */
	public static final int MK5_TAKEDOWN = 244;
	/** Shift+G Silenced Darts: the right forearm levelled, wrist flicked three times. */
	public static final int MK5_DARTS = 245;
	/** Z Holo Decoy: the right hand sweeping out, projecting. */
	public static final int MK5_DECOY = 246;
	/** Shift+Z Phantom Strike: the strike between blinks (held while it runs). */
	public static final int MK5_PHANTOM = 247;
	/** X Shadow Dash: low, leaning, arms swept back. */
	public static final int MK5_DASH = 248;
	/** Shift+X Active Camo: both hands drawn down the chest (the light bending over the suit). */
	public static final int MK5_CAMO = 249;
	/** V Surveillance Scan: two fingers to the temple. */
	public static final int MK5_SCAN = 250;
	/** Shift+V Signal Jammer: the left palm up, a field spread from it. */
	public static final int MK5_JAMMER = 251;
	/** C Smoke Pellet: a pellet flicked down at the feet. */
	public static final int MK5_SMOKE = 252;
	/** hold C: the Reactor Overload charge (held). */
	public static final int MK5_OVERLOAD_CHARGE = 253;
	public static final int MK5_SHOT_TICKS = 8;
	public static final int MK5_BLAST_TICKS = 10;
	public static final int MK5_TAKEDOWN_TICKS = 12;
	public static final int MK5_DARTS_TICKS = 12;
	public static final int MK5_DECOY_TICKS = 14;
	public static final int MK5_DASH_TICKS = 8;
	public static final int MK5_CAMO_TICKS = 12;
	public static final int MK5_SCAN_TICKS = 16;
	public static final int MK5_JAMMER_TICKS = 16;
	public static final int MK5_SMOKE_TICKS = 10;

	// v0.17.7 (user) Mk VI Suitcase moveset (ability.era1.EraTwoMk6Moves): an upgraded Mk III -- client IronManMk6Pose /
	// IronManMk6Visuals / IronManMk6FirstPerson. Numbered 260+ to stay clear of every other pose id.
	/** R: a sharp palm snap on the aim (right / left -- hands alternate per shot). */
	public static final int MK6_REPULSOR = 260;
	public static final int MK6_REPULSOR_LEFT = 261;
	/** Shift+R held: both palms forward together, spinning up (held). */
	public static final int MK6_CHARGING = 262;
	/** The charged release: both palms thrown out, a big kick. */
	public static final int MK6_CHARGED_BLAST = 263;
	/** G held: both forearms levelled on the aim, wrists cocked (held). */
	public static final int MK6_WRIST_LASERS = 264;
	/** Shift+G: a spin with both arms out wide, the lasers sweeping a 120-degree arc. */
	public static final int MK6_LASER_SLICE = 265;
	/** Z held: chest out, arms swept back (held). */
	public static final int MK6_UNIBEAM = 266;
	/** Shift+Z: arms flung wide, head back, the reactor bursting. */
	public static final int MK6_OVERCHARGE = 267;
	/** X: palms back like thrusters, body leaning into the burst. */
	public static final int MK6_JET_BOOST = 268;
	/** Shift+X: arms tucked, body rolled to the side (right / left). */
	public static final int MK6_BARREL_ROLL = 269;
	public static final int MK6_BARREL_ROLL_LEFT = 270;
	/** V: shoulders squared, both hands low and back while the shoulder pods fire. */
	public static final int MK6_MINI_ROCKETS = 271;
	/** Shift+V: two fingers to the temple, the head sweeping. */
	public static final int MK6_TARGETING = 272;
	/** C tap: shoulder-first ram. */
	public static final int MK6_TURBO_RAM = 273;
	/** Hold C: the hand to the reactor, charging the overload (held). */
	public static final int MK6_OVERLOAD_CHARGE = 274;
	public static final int MK6_SHOT_TICKS = 8;
	public static final int MK6_BLAST_TICKS = 14;
	public static final int MK6_SLICE_TICKS = 12;
	public static final int MK6_OVERCHARGE_TICKS = 20;
	public static final int MK6_BOOST_TICKS = 12;
	public static final int MK6_ROCKETS_TICKS = 12;
	public static final int MK6_TARGETING_TICKS = 16;
	public static final int MK6_RAM_TICKS = 12;

	/** v0.17.7 (user): is {@code anim} one of the Mk VI moveset poses ({@link #MK6_REPULSOR}..{@link #MK6_OVERLOAD_CHARGE})? */
	public static boolean isMkSixPose(int anim) {
		return anim >= MK6_REPULSOR && anim <= MK6_OVERLOAD_CHARGE;
	}

	/** v0.17.7 (user): is {@code anim} one of the Mk V moveset poses ({@link #MK5_AIR_REPULSOR}..{@link #MK5_OVERLOAD_CHARGE})? */
	public static boolean isMkFivePose(int anim) {
		return anim >= MK5_AIR_REPULSOR && anim <= MK5_OVERLOAD_CHARGE;
	}

	// ---- v0.17.7 (user-approved) Mk VII Silver Centurion moveset (ability.era1.EraOneMk7Moves); client IronManMk7Pose. 290-303 (260-274 are the Mk VI's).
	/** R Repulsor Blast: a hard palm snap from the right hand (the left: {@link #MK7_REPULSOR_LEFT}). */
	public static final int MK7_REPULSOR = 290;
	public static final int MK7_REPULSOR_LEFT = 291;
	/** Shift+R Pulse Bolt: the right palm drawn back to the shoulder, then pushed out (a slow lob of plasma). */
	public static final int MK7_PULSE = 292;
	/** G Tri-Beam Unibeam (held): chest thrust forward, arms swept back and braced, legs planted. */
	public static final int MK7_TRI_BEAM = 293;
	/** Shift+G Energy Redirect: both palms together at the chest, then thrust out. */
	public static final int MK7_REDIRECT = 294;
	/** Z Pressor Burst: both palms shoved forward low. */
	public static final int MK7_PRESSOR = 295;
	/** Shift+Z Pulse Barrage: both arms sweeping across, palms flaring one after another. */
	public static final int MK7_BARRAGE = 296;
	/** X Afterburner Dash: shoulder-first, fists back. */
	public static final int MK7_DASH = 297;
	/** Shift+X Chameleon Effect: hands drawn down the chest plate. */
	public static final int MK7_CHAMELEON = 298;
	/** V / Shift+V: the module deploy / swap flourish (forearms crossed, then snapped apart). */
	public static final int MK7_MODULE = 299;
	/** Energy Shield raised (held): the left forearm up across the face, the right fist back. */
	public static final int MK7_SHIELD_BLOCK = 300;
	/** Shield Bash: the left forearm driven forward. */
	public static final int MK7_SHIELD_BASH = 301;
	/** Tractor Beam held: the right palm locked out (the Mk IV's {@link #MK4_TRACTOR} pose is used while the beam holds). */
	public static final int MK7_THROW = 302;
	/** hold C: the Reactor Overload charge (drawn like the Mk I's). */
	public static final int MK7_OVERLOAD_CHARGE = 303;
	public static final int MK7_SHOT_TICKS = 9;
	public static final int MK7_PULSE_TICKS = 12;
	public static final int MK7_REDIRECT_TICKS = 14;
	public static final int MK7_PRESSOR_TICKS = 12;
	public static final int MK7_BARRAGE_TICKS = 16;
	public static final int MK7_DASH_TICKS = 10;
	public static final int MK7_CHAMELEON_TICKS = 12;
	public static final int MK7_MODULE_TICKS = 10;
	public static final int MK7_BASH_TICKS = 10;
	public static final int MK7_THROW_TICKS = 10;

	/** v0.17.7 (user): is {@code anim} one of the Mk VII Silver Centurion poses ({@link #MK7_REPULSOR}..{@link #MK7_OVERLOAD_CHARGE})? */
	public static boolean isMkSevenPose(int anim) {
		return anim >= MK7_REPULSOR && anim <= MK7_OVERLOAD_CHARGE;
	}

	// ---- v0.17.7 (user-approved) Mk VIII Space moveset (ability.era1.EraTwoMk8Moves); client IronManSpacePose. 310-330 (290-303 are the
	// Mk VII's, 260-274 the Mk VI's).
	/** R Repulsor Blast: a straight-arm palm snap (the left: {@link #MK8S_REPULSOR_LEFT}). */
	public static final int MK8S_REPULSOR = 310;
	public static final int MK8S_REPULSOR_LEFT = 311;
	/** Shift+R Solar Lance (held): one arm locked out on the aim, the other hand steadying the wrist. */
	public static final int MK8S_LANCE = 312;
	public static final int MK8S_LANCE_LEFT = 313;
	/** G Unibeam (held): chest out, arms spread back. */
	public static final int MK8S_UNIBEAM = 314;
	/** Shift+G Solar Flare: arms flung wide from a crouch. */
	public static final int MK8S_FLARE = 315;
	/** X Thruster Dash: streamlined, arms back. */
	public static final int MK8S_DASH = 316;
	/** Shift+X Meteor Dive (held): fists down, legs together, diving. */
	public static final int MK8S_DIVE = 317;
	/** The Meteor Dive's landing: a three-point crouch. */
	public static final int MK8S_DIVE_LAND = 318;
	/** Z weapons: the shoulder pods / forearm launcher kick. */
	public static final int MK8S_WEAPON = 319;
	/** Orbital Strike mark / Satellite Drone launch: one arm raised to the sky. */
	public static final int MK8S_SKY = 320;
	/** Particle Cannon charging (held): both palms cupped at the hip. */
	public static final int MK8S_CANNON_CHARGE = 321;
	/** Particle Cannon fired: both palms thrust out. */
	public static final int MK8S_CANNON_FIRE = 322;
	/** Coolant Spray (held): the right forearm levelled, the left bracing it. */
	public static final int MK8S_COOLANT = 323;
	/** Mag-Mines: an underarm toss. */
	public static final int MK8S_THROW = 324;
	/** Flares: shoulders shrugged back, arms out low (the pods pop behind). */
	public static final int MK8S_FLARES = 325;
	/** Shift+Z Solar Supernova charging (held): curled in, fists to the chest. */
	public static final int MK8S_NOVA_CHARGE = 326;
	/** The Supernova charged and waiting (held): spread wide, trembling. */
	public static final int MK8S_NOVA_READY = 327;
	/** The Supernova's release: everything thrown open. */
	public static final int MK8S_NOVA_BLAST = 328;
	/** C Zero-G Field: both palms pushed up and out. */
	public static final int MK8S_ZERO_G = 329;
	/** hold C: the Reactor Overload charge (drawn like the Mk I's). */
	public static final int MK8S_OVERLOAD_CHARGE = 330;
	public static final int MK8S_SHOT_TICKS = 9;
	public static final int MK8S_FLARE_TICKS = 14;
	public static final int MK8S_DASH_TICKS = 10;
	public static final int MK8S_DIVE_LAND_TICKS = 14;
	public static final int MK8S_WEAPON_TICKS = 12;
	public static final int MK8S_SKY_TICKS = 16;
	public static final int MK8S_CANNON_FIRE_TICKS = 12;
	public static final int MK8S_THROW_TICKS = 10;
	public static final int MK8S_FLARES_TICKS = 12;
	public static final int MK8S_NOVA_BLAST_TICKS = 18;
	public static final int MK8S_ZERO_G_TICKS = 14;

	/** v0.17.7 (user): is {@code anim} one of the Mk VIII Space poses ({@link #MK8S_REPULSOR}..{@link #MK8S_OVERLOAD_CHARGE})? */
	public static boolean isMkEightSpacePose(int anim) {
		return anim >= MK8S_REPULSOR && anim <= MK8S_OVERLOAD_CHARGE;
	}

	// ---- v0.17.7 (user-approved) Mk IX Inferno moveset (ability.era1.EraTwoMk9Moves); client IronManInfernoPose. 340-350 (310-330 are
	// the Mk VIII's). The Magma Fist / Molten Lash / Magma Bomb lob / Thermal Siphon / slam landing reuse MK9_* 120-126.
	/** R Fire Blast: a palm thrust with a hard recoil (the left: {@link #MK9I_BLAST_LEFT}). */
	public static final int MK9I_BLAST = 340;
	public static final int MK9I_BLAST_LEFT = 341;
	/** Shift+R Inferno Stream (held): the right forearm levelled like a flamethrower, the left hand bracing the elbow. */
	public static final int MK9I_STREAM = 342;
	/** Shift+Z Hellfire Nova (held while the tornado spins): arms spread low, palms up, the body turning. */
	public static final int MK9I_NOVA_CHARGE = 343;
	/** The Nova's explosion: everything thrown open, head back. */
	public static final int MK9I_NOVA_BURST = 344;
	/** X Afterburner: streamlined, arms swept back. */
	public static final int MK9I_DASH = 345;
	/** Shift+X Eruption Leap launch: arms down at the sides, palms blasting the ground. */
	public static final int MK9I_LEAP = 346;
	/** The Eruption Leap's slam (held while falling): both fists driven down overhead-first. */
	public static final int MK9I_SLAM_DIVE = 347;
	/** Shift+V Heat Dump: both palms pushed forward, venting steam. */
	public static final int MK9I_STEAM = 348;
	/** hold C: the Reactor Overload charge (drawn like the Mk I's). */
	public static final int MK9I_OVERLOAD_CHARGE = 349;
	/** (spare) */
	public static final int MK9I_LAST = 350;
	public static final int MK9I_SHOT_TICKS = 9;
	public static final int MK9I_NOVA_BURST_TICKS = 18;
	public static final int MK9I_DASH_TICKS = 10;
	public static final int MK9I_LEAP_TICKS = 10;
	public static final int MK9I_STEAM_TICKS = 14;

	/** v0.17.7 (user): is {@code anim} one of the Mk IX Inferno moveset poses ({@link #MK9I_BLAST}..{@link #MK9I_LAST})? */
	public static boolean isMkNineInfernoPose(int anim) {
		return anim >= MK9I_BLAST && anim <= MK9I_LAST;
	}

	/** v0.17.7 (user): is {@code anim} one of the Mk I moveset poses ({@link #MK1_SMASH_WINDUP}..{@link #MK1_OVERLOAD_CHARGE})? */
	public static boolean isMkOnePose(int anim) {
		return anim >= MK1_SMASH_WINDUP && anim <= MK1_OVERLOAD_CHARGE;
	}

	/** v0.16.7 (user): is {@code anim} a fall landing ({@link #IM_LAND_BASE}..{@link #IM_LAND_MAX})? */
	public static boolean isFallLanding(int anim) {
		return anim >= IM_LAND_BASE && anim <= IM_LAND_MAX;
	}

	/** v0.16.1: the Hulkbuster body clip name for a HB_* pose id, or null. */
	public static String hulkbusterClip(int anim) {
		return switch (anim) {
			case HBM_PALM_R -> "palm_blast_r";
			case HBM_PALM_L -> "palm_blast_l";
			case HBM_CANNON_CHARGE -> "palm_cannon_charge";
			case HBM_CANNON_FIRE -> "palm_cannon_fire";
			case HBM_JAB_R -> "combo_jab_r";
			case HBM_JAB_L -> "combo_jab_l";
			case HBM_HAMMER -> "combo_hammer";
			case HBM_GRAB -> "grab_seize";
			case HBM_GRAB_HOLD -> "grab_hold";
			case HBM_POUND -> "grab_pound";
			case HBM_THROW_WINDUP -> "throw_windup";
			case HBM_THROW -> "grab_throw";
			case HBM_GROUND_POUND -> "ground_pound";
			case HBM_MISSILES -> "missile_swarm";
			case HBM_CHARGE -> "thruster_charge";
			case HBM_SLAM_RISE -> "thruster_rise";
			case HBM_SLAM_DIVE -> "thruster_dive";
			case HBM_SLAM_LAND -> "slam_land";
			case HBM_EJECT -> "part_eject";
			case HBM_DOCK -> "part_dock";
			case HBM_BRACE -> "hydraulic_brace";
			case HBM_MEGA_BEAM -> "mega_beam";
			case HBM_OVERLOAD -> "overload_charge";
			case HB_LAND_HEAVY -> "superhero_land";
			case HB_LAND_LIGHT -> "touchdown_land";
			default -> null;
		};
	}

	private IronManAbilityFx() {
	}

	public static void play(ServerPlayer player, int anim, int ticks) {
		IronManPosePayload p = new IronManPosePayload(player.getId(), anim, ticks);
		ServerPlayNetworking.send(player, p);
		for (ServerPlayer other : PlayerLookup.tracking(player)) {
			if (other != player) {
				ServerPlayNetworking.send(other, p);
			}
		}
	}

	/** For a held ability: call every tick it is active. */
	public static void hold(ServerPlayer player, int anim) {
		if (player.tickCount % 3 == 0) {
			play(player, anim, 6);
		}
	}
}
