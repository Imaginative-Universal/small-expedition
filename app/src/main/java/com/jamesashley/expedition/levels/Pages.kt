package com.jamesashley.expedition.levels

import com.jamesashley.expedition.sim.*

/**
 * The eight expeditions, one page of design/levels/ each, numbers in centimetres as there. The numbers here and in the
 * pages' tables are the same; [Check] judges them (LevelsTest). `red`: must be too steep; `pays` and `dear`: other ways the
 * coil does and does not pay for.
 */
internal object Pages {
    val first = draw(1, "First Rope", Sky.Dawn) {
        seed = 23
        ledge("camp", -28, 8, 17); ledge("knee", 8, 14, 20); ledge("east", 33, 32, 11); ledge("shelf", -24, 29, 10); ledge("nose", -9, 41, 22); ledge("top", -1, 54, 5)
        peak(-1, 58, -8, -1, -6, 36); peak(30, 34, -4, 32, -4, 18)
        leg(0.60f, "knee"); leg(1.00f, "east top")
        red("knee-top shelf-top"); shut("knee-nose"); pays(2, "shelf nose top")
        find = Find("mitten", "top"); diary = "Hob left before breakfast. He dropped a mitten. We follow."
    }
    val down = draw(2, "The Long Way Down", Sky.Noon, Idea.Zip) {
        seed = 237
        ledge("camp", -36, 31, 12); ledge("meadow", 10, 15, 24); ledge("rib", 11, 27, 7); ledge("nest", -4, 44, 5); ledge("crown", -30, 51, 8); ledge("top", 15, 58, 4)
        peak(15, 71, -10, 15, -8, 26); peak(-31, 58, -7, -31, -5, 22)
        leg(0.88f, "meadow"); leg(0.41f, "rib"); leg(0.82f, "crown nest"); leg(0.46f, "top")
        zip("camp-meadow crown-nest"); red("rib-nest"); shut("meadow-nest rib-top"); dear(3, "camp nest")
        find = Find("campfire", "top"); diary = "His campfire is cold. He never even finished his tea."
    }
    val hand = draw(3, "A Helping Hand", Sky.Dusk, Idea.Palm, Idea.Zip) {
        seed = 303
        ledge("camp", -31, 12, 20); ledge("turret", 14, 16, 21); ledge("knob", 36, 28, 12); ledge("crown", 22, 51, 11); ledge("bell", -25, 55, 12)
        peak(-29, 70, -6, -29, -4, 24); peak(24, 64, -8, 25, -6, 20)
        leg(0.05f, "turret"); leg(0.40f, "knob crown"); leg(0.25f, "bell")
        palm("camp-turret knob-crown crown-bell"); shut("knob-crown turret-crown")
        find = Find("mitten", "bell"); diary = "His other mitten, with half a pancake in it. We hurried."
    }
    val ridge = draw(4, "The Windy Ridge", Sky.Noon, Idea.Wind, Idea.Zip, Idea.Palm) {
        seed = 123
        ledge("camp", -32, 8, 19); ledge("gap", 14, 15, 20); ledge("fang", 30, 30, 10); ledge("saddle", -21, 43, 10); ledge("summit", 24, 55, 7)
        peak(-21, 58, -11, -21, -9, 24); peak(25, 72, -10, 25, -8, 26); peak(4, 56, -11, 4, -9, 20)
        leg(0.62f, "gap"); leg(0.40f, "fang"); leg(0.78f, "saddle"); leg(0.62f, "summit")
        windy("camp-gap fang-saddle saddle-summit"); shut("gap-saddle fang-summit")
        find = Find("rope end", "summit"); diary = "His rope, cut. Something is wrong. Nobody said it out loud."
    }
    val night = draw(5, "The Night Climb", Sky.Night, Idea.Night, Idea.Zip, Idea.Palm) {
        seed = 171
        ledge("camp", -32, 8, 19); ledge("porch", 13, 13, 21); ledge("step", 35, 25, 14); ledge("hook", 14, 40, 8); ledge("well", -17, 30, 19); ledge("chin", -36, 44, 12); ledge("tip", 3, 59, 5)
        peak(3, 72, -9, 3, -7, 26); peak(-34, 55, -8, -34, -6, 22); peak(26, 53, -9, 26, -7, 22)
        leg(0.58f, "porch"); leg(0.68f, "step hook"); leg(0.50f, "well"); leg(0.86f, "chin tip")
        zip("hook-well"); red("well-tip"); shut("porch-hook hook-tip")
        find = Find("lantern", "tip"); diary = "His lantern, still lit. He is out there in the dark."
    }
    val ice = draw(6, "The Icefall", Sky.Dawn, Idea.Ice, Idea.Zip, Idea.Palm) {
        seed = 29
        ledge("camp", -28, 9, 19); ice("ice1", 0, 16, 23); ledge("r1", 24, 29, 22); ice("ice2", 7, 33, 12); ice("ice3", -15, 37, 23)
        ledge("r2", -30, 51, 8); ice("ice4", -1, 53, 15); ledge("summit", 19, 57, 6)
        peak(-26, 59, -12, -24, -10, 24); peak(1, 57, -13, 1, -11, 24); peak(21, 67, -10, 21, -8, 24)
        leg(0.47f, "ice1 r1"); leg(0.41f, "ice2 ice3 r2"); leg(0.37f, "ice4 summit")
        pays(2, "ice3 r2"); dear(1, "r1"); dear(2, "r2"); dear(3, "summit")
        find = Find("ski", "summit"); diary = "Half of Hob's ski. We did not say much."
    }
    val load = draw(7, "The Heavy Load", Sky.Dusk, Idea.Haul, Idea.Palm) {
        seed = 132
        ledge("camp", -31, 9, 20); ledge("porch", 7, 15, 22); ledge("stair", 29, 28, 12); ledge("lip", -18, 41, 12); ledge("crown", 3, 58, 4)
        peak(3, 67, -10, 3, -8, 26); peak(26, 31, -6, 26, -4, 22)
        leg(0.85f, "porch stair"); leg(0.68f, "lip", basket = true); leg(0.42f, "crown")
        red("camp-lip stair-crown"); shut("porch-lip"); pays(1, "stair"); haul = Haul("lip", "camp")
        find = Find("campfire", "crown"); diary = "Warm fire. He forgot the kettle again. We are bringing it."
    }
    val seventh = draw(8, "The Seventh Climber", Sky.Storm, *Idea.values()) {
        seed = 206
        ledge("camp", -13, 12, 19); ledge("hut", 18, 15, 22); ice("ice", 29, 27, 10); ledge("nook", 6, 33, 15); ledge("ridge", 35, 47, 10); ledge("summit", -11, 56, 4)
        peak(-8, 78, -10, -8, -8, 26); peak(34, 61, -5, 34, -3, 22); peak(-38, 48, -13, -36, -11, 22)
        leg(0.42f, "hut"); leg(0.28f, "ice nook", sky = Sky.Night); leg(1.03f, "ridge summit", basket = true, sky = Sky.Storm); leg(0.61f, "camp", flag = false, sky = Sky.Dawn)
        // The pulley hangs at the goal: the six are there when Hob comes up, in the middle of the view.
        zip("summit-camp"); windy("ridge-summit"); red("hut-nook nook-summit"); haul = Haul("summit", "nook")
        find = Find("ski", "nook"); diary = "Found Hob. Very sorry about the ski. Seven cups of tea."
    }
    val all = listOf(first, down, hand, ridge, night, ice, load, seventh)
}

/** What Hob writes under Ada's lines once he is home (design/story.md 1), expedition 1 first. */
val HOB_SAYS = listOf(
    "I hung it there. The thumb points up.",
    "I was practicing. It was not good.",
    "The pancake was for whoever came last.",
    "Half for me, half for Evan. He likes a second rope.",
    "I left it on for Dot.",
    "That one I did drop.",
    "I had a feeling there was something.",
    "Seven cups. I counted them twice.",
)
