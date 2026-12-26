package com.jamesashley.expedition.sim

/**
 * Every number the rules use, with the names, values and safe ranges of design/gdd/rope-and-party.md, "Tuning Knobs".
 * Metres, seconds, degrees. A test or a tuning session passes its own copy.
 */
data class Tuning(
    /** Slope (48 degrees) a climber can manage; everything in the solver. Safe: 0.9-1.3. */
    val climbLimit: Float = 1.11f,
    /** Sag, and how soon distance gets too steep. Safe: 0.15-0.35. */
    val droop: Float = 0.25f,
    /** Guards division by zero. Safe: 0.01-0.05. */
    val minRun: Float = 0.02f,
    /** Room for six to stand. Safe: 0.10-0.16, 0.06-0.10. */
    val ledgeW: Float = 0.12f,
    val ledgeD: Float = 0.08f,
    /** Hand decides instead of gaze. Safe: 0.12-0.20. */
    val handZone: Float = 0.15f,
    /** Ease of rescue by hand. Safe: 0.06-0.10. */
    val grabClimber: Float = 0.08f,
    /** Anchors against ropes when crowded. Safe: 0.03-0.06. */
    val grabAnchorTight: Float = 0.05f,
    /** Ease of holding and taking back. Safe: 0.04-0.08. */
    val grabRope: Float = 0.06f,
    /** Ease of starting a rope. Safe: 0.08-0.12. */
    val grabAnchor: Float = 0.10f,
    /** Gaze picking (targets are at least 11 apart). Safe: 3-5, 5-10. */
    val gazeTight: Float = 4f,
    val gazeWide: Float = 7f,
    /** The same without eye tracking, where the face points beside what the eyes are on. Safe: 10-14. */
    val gazeFace: Float = 12f,
    /** Seconds after a pause in which wind, ice, the basket and whoever hangs hold still, or until a hand has taken something. Safe: 1.5-4. */
    val breath: Float = 2.5f,
    /** Forgiveness of a rope end. Safe: 0.06-0.14. */
    val catchR: Float = 0.10f,
    /** Same, first rope only. Safe: 0.10-0.18. */
    val catchFirst: Float = 0.15f,
    /** Letting go near the start. Safe: 0.05-0.10. */
    val cancelR: Float = 0.08f,
    /** Speed against accidents of the ghost rope. Safe: 0.2-0.5. */
    val ghostDwell: Float = 0.3f,
    /** What counts as out of reach. Safe: 0.50-0.70. */
    val ghostMin: Float = 0.50f,
    /** Feel of a far end. Safe: 0.05-0.30. */
    val farGlide: Float = 0.15f,
    /** Furthest real surface by gaze. Safe: 1.5-4. */
    val lookMax: Float = 2.5f,
    /** Which surfaces count as tops. Safe: 0.6-0.9. */
    val upFacing: Float = 0.7f,
    /** Which overhangs are refused. Safe: -0.5 to 0. */
    val underLimit: Float = -0.3f,
    /** Cancels the jerk of opening the pinch. Safe: 0.05-0.20. */
    val releaseBack: Float = 0.15f,
    /** Forgiveness of lost tracking. Safe: 0.3-0.8. */
    val lossGrace: Float = 0.5f,
    /** Effort to remove a rope. Safe: 0.10-0.20. */
    val takeBack: Float = 0.14f,
    /** Delay when a tugged rope is removed. Safe: 0.5-1.5. */
    val scurry: Float = 1.0f,
    /** Value of real surfaces and stones. Safe: 0.05-0.20. */
    val pegCost: Float = 0.15f,
    /** How the meter reads. Safe: 0.05-0.15. */
    val coilLoop: Float = 0.10f,
    /** Slack in the lesson. Safe: 0.60-0.90. */
    val coil1: Float = 0.75f,
    /** Cost of waste; `coilF3` over 1.25 lets both long ropes be halved. Safe: 1.1-1.8. */
    val coilF2: Float = 1.30f,
    val coilF3: Float = 1.15f,
    /** Pace of the whole run. Safe: 0.03-0.06. */
    val speed: Float = 0.04f,
    /** Pace before flag 1. Safe: 1-2. */
    val firstBoost: Float = 1.5f,
    /** How much steepness slows. Safe: 0.3-0.8. */
    val slopeSlow: Float = 0.6f,
    /** Look of the roped party; when the last arrives. Safe: 0.035-0.06. */
    val spacing: Float = 0.045f,
    /** Reading "too steep". Safe: 0.5-2. */
    val tugTime: Float = 1.0f,
    /** Opening. Safe: 2-6. */
    val campTime: Float = 4f,
    /** Pause at a flag. Safe: 1-3. */
    val cheer: Float = 2f,
    /** Help for a stranded climber. Safe: 2-5, 10-25. */
    val strayPulse: Float = 3f,
    val strandTime: Float = 15f,
    /** Camp distance ahead. Safe: 0.35-0.80. */
    val campNear: Float = 0.40f,
    val campFar: Float = 0.70f,
    /** Camp height from the eye. Safe: -0.80 to -0.30. */
    val campLow: Float = -0.70f,
    val campHigh: Float = -0.35f,
    /** Sideways search for camp. Safe: 0.05-0.25. */
    val campSide: Float = 0.15f,
    /** Keeps flag 1 in reach of the hand. Safe: 0.60-0.75. */
    val flag1Reach: Float = 0.70f,
    /** How far anchors move to real surfaces. Safe: 0.05-0.15, 0.15-0.40. */
    val snap2: Float = 0.12f,
    val snap3: Float = 0.30f,
    /** Solver effort. Safe: 1-20. */
    val snapTries: Int = 8,
    /** Number of stones. Safe: 0.20-0.30, 0.40-0.60. */
    val hopRise: Float = 0.25f,
    val hopRun: Float = 0.50f,
    /** Zigzag width; rope length in the wind. Safe: 0.20-0.35, 0.48-0.60. */
    val leg2: Float = 0.25f,
    val leg3: Float = 0.50f,
    /** How clearly one rope fails. Safe: 1.15-1.29. */
    val directMin: Float = 1.25f,
    /** Stops straight peg chains to flag 2. Safe: 1.11-1.17. */
    val chainMin: Float = 1.15f,
    /** Rotation search. Safe: 0-30. */
    val turnMax: Float = 30f,
    /** Calm after flag 2. Safe: 2-10. */
    val gustFirst: Float = 3f,
    /** Latest first gust when every rope is short. Safe: 10-40. */
    val gustForce: Float = 20f,
    /** When climbers look up at a hand. Safe: 0.12-0.30. */
    val noticeR: Float = 0.20f,
    /** First gust falls on a rope that can teach. Safe: 0.52-0.8. */
    val firstE: Float = 0.6f,
    /** Wind pressure, start to start. Safe: 10-25. */
    val gustGap: Float = 14f,
    /** Time to react; length of a hold. Safe: 2-4, 2.5-5. */
    val gustWarn: Float = 2.5f,
    val gustBlow: Float = 3.5f,
    /** Which ropes the wind takes. Safe: 0.2-0.4. */
    val swayFree: Float = 0.30f,
    val swaySpan: Float = 0.30f,
    /** Ignores a trace of sway. Safe: 0.02-0.1. */
    val swayMin: Float = 0.05f,
    /** Look of the sway. Safe: 0.03-0.08. */
    val swayMax: Float = 0.06f,
    /** Speed in a blow. Safe: 0.1-0.5. */
    val crouch: Float = 0.3f,
    /** How soon they slip. Safe: 1.2-3. */
    val gripTime: Float = 1.8f,
    /** Recovery between gusts. Safe: 0.2-1. */
    val gripBack: Float = 0.5f,
    /** Grip of those spared. Safe: 0.05-0.3. */
    val gripFloor: Float = 0.1f,
    /** Rescues at once. Safe: 1-3. */
    val maxDangle: Int = 2,
    /** How far apart two who hang are, seen from the player. Safe: 0.045-0.08. */
    val hangApart: Float = 0.055f,
    /** Time to rescue. Safe: 6-12, 10-20. */
    val dangleTime: Float = 8f,
    val dangleFirst: Float = 15f,
    /** Effort of a rescue. Safe: 0.02-0.06. */
    val lift: Float = 0.03f,
    /** Cost of a fall. Safe: 2-6. */
    val respawn: Float = 4f,
    /** When the ghost hand helps. Safe: 4-10. */
    val idleHint: Float = 6f,
    /** The same on expedition 1, where nobody knows yet where to begin: at once, until the first rope is tied. Safe: 0-2. */
    val firstHint: Float = 0f,
    /** Recovery in the lesson. Safe: 2-5. */
    val autoRecoil: Float = 3f,
    /** Threat of dusk. Safe: 120-240. */
    val daylight: Float = 150f,
    /** Warning of dusk. Safe: 15-45. */
    val duskWarn: Float = 30f,
    /** How long the eyes must rest on Cora before she waves (rule 16). Safe: 0.5-2. */
    val waveDwell: Float = 1f,
    /** Length of a wave. Safe: 1-3. */
    val waveTime: Float = 1.5f,

    // ---- the full game (full-game-rules.md) ----

    /** Fall over run from which a rope is a zip line. Safe: 0.15-0.3. */
    val zipFall: Float = 0.2f,
    /** How deep a rope may dip into rock between its ends, and how near its ends that is not asked (the ledge's own rim). Safe: 0.01-0.03, 0.08-0.12. */
    val rockDip: Float = 0.015f,
    val rockEnds: Float = 0.10f,
    /** Where ropes leave a ledge of the rock: half its width and depth to the rim, the camp's, and how far over the lip. As terrain/Shape.kt builds them. */
    val rimW: Float = 0.072f,
    val rimD: Float = 0.050f,
    val campW: Float = 0.086f,
    val campD: Float = 0.055f,
    val rimUp: Float = 0.0045f,
    /** The same of a peg's small ledge, and how many stand on it: the others queue on the rope. */
    val pegW: Float = 0.037f,
    val pegD: Float = 0.027f,
    val pegRoom: Int = 3,
    /** How near its seen ends a rope may touch rock. Safe: 0.015-0.03. */
    val rimRock: Float = 0.02f,
    /** A peg in bare rock: seconds the eyes must have rested on the spot, or how near the fingers must be. Safe: 0.3-0.6, 0.04-0.08. */
    val pegDwell: Float = 0.4f,
    val pegNear: Float = 0.06f,
    /** No peg in bare rock nearer than this to where the rope begins, metres: a short pull that comes to nothing is to spring back, not to eat the coil. Safe: 0.15-0.3. */
    val pegLeast: Float = 0.25f,
    /** Seconds a rope that spoils every way pulses before it comes off by itself. Safe: 5-9. */
    val wasteTime: Float = 8f,
    /**
     * Pace of the full game's party against `speed`: on the way; and once the way to the flag is whole as quick as it takes for the
     * last of them to be there in `trekSoon` seconds, but no quicker than `trekHurry`. Safe: 1-2, 2.5-6, 5-9.
     */
    val trekPace: Float = 1.5f,
    val trekHurry: Float = 5f,
    /** Pace of those still behind while others wait at the front. Safe: 1.5-3. */
    val trekBehind: Float = 2.6f,
    val trekSoon: Float = 6f,
    /** The same once the way to the flag is whole and all wait for them, where no palm could fetch them. Safe: 2-5. */
    val strandLast: Float = 3f,
    /** How much steepness slows them there, against `slopeSlow`. Safe: 0.2-0.6. */
    val trekSlow: Float = 0.3f,
    /** Seconds until a climber cut off from the others comes back to them. Safe: 4-8. */
    val trekStrand: Float = 6f,
    /** Seconds without a pinch until the ghost hand shows the next rope. Safe: 5-9. */
    val trekIdle: Float = 8f,
    /** The same at night, where the eyes are busy with the light and the hands try less. Safe: 4-8. */
    val nightIdle: Float = 5f,
    /** Each try in a stretch that comes to nothing takes so many seconds off that, down to the second. A rope that had to come back counts twice. Safe: 1.5-4, 1.5-3. */
    val trekFail: Float = 2.5f,
    val trekLeast: Float = 2f,
    /** Seconds of trying, from the first pinch after a rope, until the hint is there whatever the hands do in between: a rope held out from ledge to ledge, a climber or a rope pinched. Safe: 4-8. */
    val trekTry: Float = 6f,
    /** How strongly a hint begins, what each failed try adds, and seconds in view until it is at its strongest by itself. Safe: 0.2-0.5, 0.1-0.25, 10-30. */
    val hintFrom: Float = 0.35f,
    val hintTry: Float = 0.13f,
    val hintGrow: Float = 20f,
    /** How near the ghost palm an open hand counts as the right way, metres. Safe: 0.2-0.4. */
    val palmNear: Float = 0.30f,
    /** The same on a stretch without a flag, the way home: nothing else says where to. Safe: 1.5-4. */
    val homeIdle: Float = 2.5f,
    /** Seconds somebody stands on a hand that does nothing until the ghost palm shows where to. Safe: 3-6. */
    val palmHint: Float = 4f,
    /** Zip lines: pull along the slope and what the air takes of the speed, the slowest and fastest ride, metres between riders. Safe: 0.8-2, 1-2.5, 0.1-0.2, 0.4-0.8, 0.10-0.25. */
    val zipPull: Float = 1.7f,
    val zipDrag: Float = 1.4f,
    val zipLeast: Float = 0.20f,
    val zipMost: Float = 0.55f,
    val zipGap: Float = 0.12f,
    /** The last rider's flight: seconds, metres out and up, and seconds until he has trotted back from the snow. Safe: 3.5-6, 0.10-0.25, 0.03-0.08, 0.3-3. */
    val flyTime: Float = 3.8f,
    val flyFar: Float = 0.16f,
    val flyUp: Float = 0.05f,
    val flyBack: Float = 0.5f,
    /** Nobody caught him: how fast he drops from the end of the arc, metres a second squared, and seconds he sits where he came down before he trots back. Safe: 0.6-3, 0.8-2. */
    val flyDrop: Float = 1f,
    val sits: Float = 1.2f,
    /** A palm: how near a ledge's middle it counts as beside it, and for how long; seconds between two who step on, and off. Safe: 0.10-0.14, 0.2-0.6, 0.3-0.7. */
    val palmTouch: Float = 0.12f,
    val palmDwell: Float = 0.35f,
    val palmOn: Float = 0.45f,
    val palmOff: Float = 0.30f,
    /** Speed at which they still stand, and from which they all sit. Safe: 0.25-0.4, 0.45-0.8. */
    val palmCalm: Float = 0.32f,
    val palmFast: Float = 0.60f,
    /** How flat (open x level) a hand must be for them to stand, and at which they all sit. Safe: 0.3-0.6, 0.05-0.2. */
    val palmFlat: Float = 0.45f,
    val palmTilt: Float = 0.10f,
    /** Seconds after stepping off before they step on again at the same ledge, once a new stretch begins. Safe: 1.5-4. */
    val palmPause: Float = 2.5f,
    /** How far apart two ledges may be for the solver to count on the palm. Safe: 0.6-1. */
    val palmFar: Float = 0.75f,
    /** Seconds a climber cut off from the others waits for a hand before coming to them alone. Once the last flag is planted, `trekStrand`. Safe: 8-20. */
    val palmStrand: Float = 10f,
    /** The carved hand: metres a second, how far off a ledge's middle it lies, seconds until it leaves unused. Safe: 0.15-0.3, 0.07-0.1, 4-10. */
    val woodSpeed: Float = 0.24f,
    val woodOff: Float = 0.085f,
    val woodRest: Float = 6f,
    /** Seconds it stays once the last of them has stepped off it. Safe: 0.5-1.5. */
    val woodDone: Float = 0.8f,
    /** Seconds at the end of the way home until the carved hand comes by itself. Safe: 4-12. */
    val woodComes: Float = 5f,
    /** The same for whoever plays with the hands, while no open hand is held out. Safe: 15-40. */
    val woodLate: Float = 20f,
    /** Seconds all stands still when Hob is found. Safe: 2-4. */
    val hobStill: Float = 3f,
    /** Seconds the first with him waits at most for the others before it begins. Safe: 3-5. */
    val hobWait: Float = 4f,
    /** Seconds a gust is certain, and heard, before it shows (full game). Safe: 0.5-2. */
    val gustAhead: Float = 1f,
    /** The lantern: half its angle, degrees; metres of light round a planted flag; seconds in the dark before they stop. Safe: 5-8, 0.08-0.15, 0.2-0.6. */
    val lampWide: Float = 6f,
    /** Half its angle while only the head is known, not the eyes. Safe: 9-14. */
    val lampFace: Float = 12f,
    val lampPool: Float = 0.11f,
    val lampGrace: Float = 0.3f,
    /** Seconds somebody stands in the dark before a mark shows where to look; the first time in a run. Safe: 2-6, 0.5-2. */
    val lampHint: Float = 3f,
    val lampFirst: Float = 1f,
    /** Seconds somebody stands in the dark before the light widens, while nothing but light is wanted of the player (by the eyes up to `lampFace`); else `lampHint`, and only by the head. Safe: 0.5-3. */
    val lampWiden: Float = 1f,
    /** Seconds somebody hangs before the pulse shows where a hand is wanted. Safe: 3-8. */
    val hangHint: Float = 4f,
    /** By gaze: degrees a rope must be nearer to the look than a ledge to be taken. Safe: 0.5-2. */
    val gazeRing: Float = 1f,
    /** Ice: seconds from the first boot until it cracks and falls, and until it has frozen back. Safe: 3-8, 12-22, 5-10. */
    val iceCrack: Float = 4f,
    val iceFall: Float = 20f,
    val iceBack: Float = 8f,
    /** Seconds with idle hands until the ghost hand shows the next rope, on ice. Safe: 1.5-5. */
    val iceIdle: Float = 3f,
    /** Their pace once ice has groaned under somebody. Safe: 1.5-3. */
    val iceRun: Float = 2.4f,
    /** Seconds a rope behind them pulses until it comes off by itself, on ice. Safe: 3-7. */
    val iceWaste: Float = 5f,
    /** The same until a hand has taken one back in this run: time to see what the sign means. Safe: 6-10. */
    val iceFirst: Float = 8f,
    /** Seconds in which a rope taken back runs onto the coil. For the picture only. Safe: 0.4-1.2. */
    val reelTime: Float = 0.8f,
    /** The first seconds of a night: how long the light answers the look, how long it runs from the camp to it, how long the look must rest, and how long an answer lasts. Safe: 2-5, 0.5-1.2, 0.15-0.4, 0.8-2. */
    val nightBeat: Float = 3f,
    val nightRun: Float = 0.8f,
    val nightRest: Float = 0.25f,
    val nightAnswer: Float = 1.2f,
    /** Seconds the storm still rests after a hand has let go of the haul. Safe: 2-6. */
    val haulCalm: Float = 4f,
    /** Seconds one of them tries a rope that is too steep, at its foot, until it comes off. Safe: 1.5-3. */
    val tryTime: Float = 2f,
    /** The haul: metres of rope through the hands for the whole way, notches, how much of the way slips back a second, ease of the grip. Safe: 1-1.8, 4-8, 0.05-0.2, 0.06-0.10. */
    val haulPull: Float = 1.3f,
    val haulNotches: Int = 6,
    val haulSlip: Float = 0.10f,
    val haulGrab: Float = 0.08f,
)
