# Flight speeds (v0.18.2)

Every free flight has three speeds: cruise (15 to 20 b/s, slow and controlled), sprint (hold Sprint) and boost. The numbers live in one
place, `flight/FlightSpeeds.java`, and `FlightSpeedsGameTests` checks them against the user's table.

**The boost** (`flight/FlightBoost`, `client/flight/FlightBoostClient`): press the sprint key twice within 7 ticks while sprint-flying. It
reads the bound key itself, so it follows a rebind, works with toggle-sprint and never fires from a double-tap of W. It ends when the
sprint flight does. A flight that costs energy costs double; a free one stays free. The synced flag is `ModAttachments.FLIGHT_BOOSTING`.

| b/s (cruise / sprint / boost) | Flights |
|---|---|
| 20 / 110 / 150 | Silver Surfer |
| 20 / 65 / 100 | Kryptonian, Sentry, Nova, Shazam, Jetray |
| 18 / 55 / 80 | Thor, Green Lantern, Adam Warlock, the Flight power, Ryuko's dragon |
| 17 / 45 / 65 | Vision, Starfire, Doctor Fate, Max Steel, Blue Beetle, Iron Man Mk VI and IX |
| 17 / 40 / 58 | Iron Man Mk VII |
| 20 / 60 / 120 | Iron Man Mk VIII |
| 16 / 36 / 50 | Falcon, Cyborg, Raven, Hawk Moth, Queen Bee, Heatblast, Stinkfly, Big Chill, Ghostfreak, Hellflame, Beast Boy's hawk and pterodactyl, lent Thor weapons, the other mutation flights, Iron Man Mk III and V |
| 15 / 25 / 35 | Undead (just a head: no boost), Iron Man Mk IV and Hulkbuster (the Mk II's numbers are stored but it only glides) |
| 15 / 20 / 25 | Beast Boy's bat and fly |
| 15 / 45-70 / 65-110 | Saiyan, by form |

**On top of the table.** Short bursts (Mercury Burst x1.6, Afterburner x1.6, Slipstream x1.5, Jetray's Streamline x2, a lent weapon's X x1.5,
the Mk III Jet Boost x1.8) lift cruise and sprint only; boosting, the faster of the two counts. State factors apply to all three speeds:
Starfire's Joy (up to x1.4) and Fury (down to x0.7), Stinkfly in rain x0.7, broken Hulkbuster legs, the Mk VIII above y 200 x1.2.

**Not in the table** (own speeds, no shared boost): Buzzshock, Feedback and Explosion's held thrusts, Symbiote wings and glides, Repulsor
Boots, the magnetic hover, the Mk I, the Mk IV underwater (15 / 35 / 55), Jetray's Supersonic, the Surfer's Light-Speed, Star Platinum's
10 b/s inside stopped time, rides and vehicles.

**Safety.** `DirectionalFlight.edgeLimit` eases anyone over 20 b/s down before unloaded chunks. `FlightChunks` loads a 3-chunk-wide strip ahead of anyone flying over 50 b/s (over new land the Surfer's boost went from about 36 to 100+ b/s). The server's "moved too quickly" check skips
hero fliers (`SpeedForceMoveCheckMixin`). Landing strength counts at most the old top speeds (`HeroLanding.STRENGTH_SPEED_CAP`,
`HulkbusterLanding`), so faster flight never adds damage.
