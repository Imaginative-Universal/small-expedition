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
    /** Forgiveness of a rope end. Safe: 0.06-0.14. */
    val catchR: Float = 0.10f,
    /** Same, first rope only. Safe: 0.10-0.18. */
    val catchFirst: Float = 0.15f,
    /** Letting go near the start. Safe: 0.05-0.10. */
    val cancelR: Float = 0.08f,
    /** Speed against accidents of the ghost rope. Safe: 0.2-0.5. */
    val ghostDwell: Float = 0.3f,
    /** What counts as out of reach. Safe: 0.50-0.70. */
    val ghostMin: Float = 0.60f,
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
)
